"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const { Readable } = require("node:stream");

const { createFirestorePaymentStore } = require("../src/firestoreStore");
const { createPaymentService, PLAN_PER_QUOTATION } = require("../src/paymentService");
const { createEntitlementService, sanitizeQuotationPayload } = require("../src/entitlementService");
const { createAccountService } = require("../src/accountService");
const { createHttpHandler } = require("../src/httpRouter");

const WEBHOOK_SECRET = "test_webhook_secret_not_real_store";
const NOW = 1_770_000_000_000;
const UID = "user_alice";

/** Map-backed Firestore fake: enough of the Admin API to run the real store. */
function createFakeDb() {
  const docs = new Map(); // full path -> data
  let autoId = 0;
  const snap = (ref) => {
    const data = docs.get(ref.path);
    return { exists: data !== undefined, id: ref.id, ref, data: () => data };
  };
  const doc = (path) => ({
    path,
    id: path.split("/").pop(),
    collection: (name) => collection(`${path}/${name}`),
    get: async function () { return snap(this); },
    delete: async () => { docs.delete(path); },
    create: async (data) => {
      if (docs.has(path)) throw Object.assign(new Error("ALREADY_EXISTS"), { code: 6 });
      docs.set(path, data);
    },
    listCollections: async () => {
      const names = new Set();
      for (const key of docs.keys()) {
        if (key.startsWith(`${path}/`)) names.add(key.slice(path.length + 1).split("/")[0]);
      }
      return [...names].map((name) => collection(`${path}/${name}`));
    },
  });
  const collection = (path) => ({
    path,
    id: path.split("/").pop(),
    doc: (id) => doc(`${path}/${id || `auto_${++autoId}`}`),
    where: (field, _op, value) => ({
      isQuery: true,
      run: () => {
        const found = [...docs.keys()]
          .filter((key) => key.startsWith(`${path}/`) && docs.get(key)[field] > value)
          .map((key) => snap(doc(key)));
        return { empty: found.length === 0, docs: found };
      },
    }),
  });
  const writer = () => {
    const ops = [];
    return {
      ops,
      set: (ref, data, opts) =>
        ops.push(() => docs.set(ref.path, opts?.merge ? { ...docs.get(ref.path), ...data } : data)),
      update: (ref, data) =>
        ops.push(() => {
          assert.ok(docs.has(ref.path), `update of missing ${ref.path}`);
          docs.set(ref.path, { ...docs.get(ref.path), ...data });
        }),
      delete: (ref) => ops.push(() => docs.delete(ref.path)),
    };
  };
  const db = {
    docs,
    collection,
    failNextTransaction: false,
    batch() {
      const w = writer();
      return { ...w, commit: async () => w.ops.forEach((op) => op()) };
    },
    async runTransaction(fn) {
      if (db.failNextTransaction) {
        db.failNextTransaction = false;
        throw new Error("UNAVAILABLE");
      }
      const w = writer();
      const result = await fn({
        ...w,
        get: async (target) => {
          assert.equal(w.ops.length, 0, "transaction reads must come before writes");
          return target.isQuery ? target.run() : snap(target);
        },
      });
      w.ops.forEach((op) => op());
      return result;
    },
    async recursiveDelete(ref) {
      for (const key of [...docs.keys()]) {
        if (key.startsWith(`${ref.path}/`)) docs.delete(key);
      }
    },
  };
  return db;
}

function createMockRes() {
  return {
    statusCode: 200,
    body: null,
    setHeader() {},
    set() {},
    status(code) { this.statusCode = code; return this; },
    json(payload) { this.body = payload; return this; },
  };
}

function setup() {
  const db = createFakeDb();
  const store = createFirestorePaymentStore(db);
  const authUsers = new Set([UID]);
  const authFailure = { error: null };
  const deleteAuthUser = async (uid) => {
    if (authFailure.error) throw authFailure.error;
    if (!authUsers.delete(uid)) {
      throw Object.assign(new Error("no user"), { code: "auth/user-not-found" });
    }
  };
  const capturedPayments = [];
  let orderSeq = 0;
  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: "rzp_test_store",
      razorpayKeySecret: "test_secret_not_real_store",
      razorpayWebhookSecret: WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      createOrder: async ({ amountPaise, currency }) => ({
        id: `order_S${++orderSeq}`, amount: amountPaise, currency, status: "created",
      }),
      fetchOrderPayments: async () => capturedPayments,
    },
    nowMs: () => NOW,
  });
  const verifyIdToken = async (token) => {
    if (token !== "valid") throw new Error("bad token");
    return { uid: UID };
  };
  const handler = createHttpHandler({
    paymentService,
    entitlementService: createEntitlementService({ store, nowMs: () => NOW }),
    accountService: createAccountService({ store, deleteAuthUser }),
    verifyIdToken,
  });
  const call = async (method, path, body, headers = {}) => {
    const res = createMockRes();
    await handler({ method, path, body, headers: { authorization: "Bearer valid", ...headers } }, res);
    return res;
  };
  const webhook = async (event, orderId, eventId) => {
    const rawBody = JSON.stringify({
      event,
      payload: {
        payment: { entity: { id: `pay_${orderId}`, order_id: orderId, amount: 2000, currency: "INR" } },
      },
    });
    const signature = crypto.createHmac("sha256", WEBHOOK_SECRET).update(rawBody).digest("hex");
    const res = createMockRes();
    await handler(
      {
        method: "POST",
        path: "/api/razorpay-webhook",
        headers: { "x-razorpay-signature": signature, "x-razorpay-event-id": eventId },
        rawBody,
      },
      res
    );
    return res;
  };
  const buyTwoCredits = () =>
    paymentService.createOrder({ uid: UID, planType: PLAN_PER_QUOTATION, quantity: 2 });
  return {
    db, store, handler, call, webhook, buyTwoCredits, authUsers, authFailure, deleteAuthUser,
    verifyIdToken, capturedPayments,
  };
}

const sampleQuotation = (overrides = {}) => ({
  quoteNumber: "QT-2026-001",
  customerName: "Acme Corp",
  items: [{ productName: "Panel", quantity: 1, rate: 1000, taxPercent: 18 }],
  ...overrides,
});

const pathsUnder = (db, prefix) => [...db.docs.keys()].filter((key) => key.startsWith(prefix));

test("Webhook retry after a failed activation is processed, and duplicates never grant twice", async () => {
  const { db, webhook, buyTwoCredits } = setup();
  const { orderId } = await buyTwoCredits();

  db.failNextTransaction = true;
  const failed = await webhook("payment.captured", orderId, "evt_1");
  assert.equal(failed.statusCode, 500);
  assert.equal(pathsUnder(db, "razorpay_webhook_events/").length, 0);

  const retry = await webhook("payment.captured", orderId, "evt_1");
  assert.equal(retry.statusCode, 200);
  assert.equal(retry.body.processed, true);
  assert.equal(db.docs.get(`users/${UID}`).paidQuotationCredits, 2);

  const duplicate = await webhook("payment.captured", orderId, "evt_1");
  assert.deepEqual(duplicate.body, { received: true, duplicate: true });
  await webhook("order.paid", orderId, "evt_2");
  assert.equal(db.docs.get(`users/${UID}`).paidQuotationCredits, 2);
});

test("POST /api/quotations with the same idempotency key creates one quotation and uses quota once", async () => {
  const { db, call } = setup();
  const body = { quotation: sampleQuotation() };

  const first = await call("POST", "/api/quotations", body, { "x-idempotency-key": "qt_key_1" });
  assert.equal(first.statusCode, 201);
  assert.equal(first.body.alreadyExisted, false);

  const replay = await call("POST", "/api/quotations", { ...body, idempotencyKey: "qt_key_1" });
  assert.equal(replay.statusCode, 200);
  assert.equal(replay.body.alreadyExisted, true);
  assert.deepEqual(replay.body.quotation, first.body.quotation);
  assert.equal(replay.body.entitlement.monthlyFree.used, 1);
  assert.equal(pathsUnder(db, `users/${UID}/quotations/`).length, 1);

  // No key: every request creates a quotation, as before
  await call("POST", "/api/quotations", body);
  const noKey = await call("POST", "/api/quotations", body);
  assert.equal(noKey.statusCode, 201);
  assert.equal(noKey.body.entitlement.monthlyFree.used, 3);
  assert.equal(pathsUnder(db, `users/${UID}/quotations/`).length, 3);

  const nullPayload = await call("POST", "/api/quotations", { quotation: null });
  assert.equal(nullPayload.statusCode, 400);
});

test("Quotation sanitizer keeps the new fields, leaves blank ones out and rejects bad amounts", () => {
  const full = sanitizeQuotationPayload(
    sampleQuotation({ customerTaxId: ` ${"A".repeat(70)} `, dueDate: "2026-12-31", amountReceived: 250.456 })
  );
  assert.equal(full.customerTaxId, "A".repeat(60));
  assert.equal(full.dueDate, "2026-12-31");
  assert.equal(full.amountReceived, 250.46);

  for (const amountReceived of [0, -5, NaN, Infinity, "abc", undefined]) {
    const blank = sanitizeQuotationPayload(sampleQuotation({ customerTaxId: "", amountReceived }));
    for (const key of ["customerTaxId", "dueDate", "amountReceived"]) {
      assert.equal(key in blank, false, `${key} for ${amountReceived}`);
    }
  }
});

test("Quotation totals: client totals with round-off are kept; server totals charge GST after discount", () => {
  const sent = { subtotal: 999.5, discountAmount: 100, taxAmount: 161.91, grandTotal: 1061 };
  const kept = sanitizeQuotationPayload(sampleQuotation(sent));
  for (const [key, value] of Object.entries(sent)) assert.equal(kept[key], value);

  const computed = sanitizeQuotationPayload(sampleQuotation({ discountAmount: 100 }));
  assert.equal(computed.taxAmount, 162);
  assert.equal(computed.grandTotal, 1062);

  // 10 over three equal lines: 3.33 + 3.33 + 3.34; the zero-rate last line takes nothing
  const line = { productName: "A", quantity: 1, rate: 100, taxPercent: 18 };
  const spread = sanitizeQuotationPayload(
    sampleQuotation({
      items: [line, line, { ...line, taxPercent: 0 }, { ...line, rate: 0 }],
      discountAmount: 10,
    })
  );
  assert.equal(spread.taxAmount, 34.8);
  assert.equal(spread.grandTotal, 324.8);

  const capped = sanitizeQuotationPayload(sampleQuotation({ discountAmount: 5000 }));
  assert.equal(capped.discountAmount, 1000);
  assert.equal(capped.taxAmount, 0);
  assert.equal(capped.grandTotal, 0);

  assert.equal(sanitizeQuotationPayload(sampleQuotation()).grandTotal, 1180);
});

test("POST /api/account/delete needs a token and the confirm value, keeps only payments, and can be repeated", async () => {
  const { db, call, buyTwoCredits, webhook, authUsers } = setup();
  const { orderId } = await buyTwoCredits();
  await webhook("payment.captured", orderId, "evt_1");
  await call("POST", "/api/quotations", sampleQuotation());
  for (const name of ["customers", "products", "terms", "warranties", "backups", "future_collection"]) {
    db.docs.set(`users/${UID}/${name}/x1`, { userId: UID });
  }
  db.docs.set("users/user_bob/customers/b1", { userId: "user_bob" });
  const before = new Map(db.docs);

  const noToken = await call("POST", "/api/account/delete", { confirm: "DELETE" }, { authorization: "" });
  assert.equal(noToken.statusCode, 401);
  for (const body of [{}, { confirm: "delete" }, { confirm: true }]) {
    const res = await call("POST", "/api/account/delete", body);
    assert.equal(res.statusCode, 400);
    assert.equal(res.body.error.code, "CONFIRMATION_REQUIRED");
  }
  assert.deepEqual(db.docs, before);
  assert.equal(authUsers.has(UID), true);

  for (let i = 0; i < 2; i++) {
    const res = await call("POST", "/api/account/delete", { confirm: "DELETE" });
    assert.equal(res.statusCode, 200);
    assert.deepEqual(res.body, { deleted: true });
    assert.deepEqual(pathsUnder(db, `users/${UID}`), [`users/${UID}/payments/${orderId}`]);
    assert.equal(authUsers.has(UID), false);
  }
  assert.equal(db.docs.has("users/user_bob/customers/b1"), true);
});

test("Account deletion that fails at the sign-in account reports an error and succeeds on retry", async () => {
  const { db, call, authUsers, authFailure, buyTwoCredits, webhook } = setup();
  authFailure.error = new Error("network down");
  const failed = await call("POST", "/api/account/delete", { confirm: "DELETE" });
  assert.equal(failed.statusCode, 500);
  assert.equal(failed.body.error.code, "ACCOUNT_DELETE_INCOMPLETE");

  // The account still exists, so a purchase made now must be granted
  const { orderId } = await buyTwoCredits();
  await webhook("payment.captured", orderId, "evt_after_failed_delete");
  assert.equal(db.docs.get(`users/${UID}`).paidQuotationCredits, 2);

  authFailure.error = null;
  const retry = await call("POST", "/api/account/delete", { confirm: "DELETE" });
  assert.deepEqual(retry.body, { deleted: true });
  assert.equal(authUsers.size, 0);
});

test("Late webhook and payment-status for a deleted account succeed without recreating the profile", async () => {
  const { db, call, webhook, buyTwoCredits, capturedPayments } = setup();
  db.docs.set(`users/${UID}`, { userId: UID });
  const first = await buyTwoCredits();
  const second = await buyTwoCredits();
  await call("POST", "/api/account/delete", { confirm: "DELETE" });

  assert.equal((await webhook("payment.failed", first.orderId, "evt_f")).statusCode, 200);
  assert.equal((await webhook("payment.captured", first.orderId, "evt_c")).statusCode, 200);
  assert.equal((await webhook("order.paid", first.orderId, "evt_p")).statusCode, 200);

  capturedPayments.push({
    id: "pay_late", order_id: second.orderId, amount: 2000, currency: "INR", status: "captured",
  });
  const status = await call("GET", `/api/payment-status/${second.orderId}`);
  assert.equal(status.statusCode, 200);
  assert.equal(status.body.entitlementGrantStatus, "ACCOUNT_DELETED");

  assert.deepEqual(pathsUnder(db, `users/${UID}`).sort(), [
    `users/${UID}/payments/${first.orderId}`,
    `users/${UID}/payments/${second.orderId}`,
  ]);
  const order = db.docs.get(`users/${UID}/payments/${first.orderId}`);
  assert.equal(order.status, "VERIFIED");
  assert.equal(order.entitlementGrantStatus, "ACCOUNT_DELETED");
});

test("A token that outlives its deleted account cannot buy a plan or create documents", async () => {
  const { db, call, buyTwoCredits } = setup();
  await call("POST", "/api/account/delete", { confirm: "DELETE" });
  await assert.rejects(buyTwoCredits(), { code: "ACCOUNT_DELETED" });
  const quote = await call("POST", "/api/quotations", sampleQuotation());
  assert.equal(quote.statusCode, 409);
  assert.equal(pathsUnder(db, `users/${UID}`).length, 0);
});

test("A paying user whose profile is not created yet still gets the credits", async () => {
  const { db, webhook, buyTwoCredits } = setup();
  const { orderId } = await buyTwoCredits();
  await webhook("payment.captured", orderId, "evt_1");
  assert.equal(db.docs.get(`users/${UID}`).paidQuotationCredits, 2);
});

test("Vercel adapter serves POST /api/account/delete", async () => {
  const { createVercelHandler } = await import("../api/[...path].mjs");
  const { db, store, verifyIdToken, deleteAuthUser, authUsers } = setup();
  db.docs.set(`users/${UID}/customers/x1`, { userId: UID });
  const handler = createVercelHandler({ store, verifyIdToken, deleteAuthUser, env: {} });

  const req = Readable.from([Buffer.from('{"confirm":"DELETE"}', "utf8")]);
  req.method = "POST";
  req.url = "/api/account/delete";
  req.headers = { authorization: "Bearer valid" };
  const res = createMockRes();
  await handler(req, res);

  assert.equal(res.statusCode, 200);
  assert.deepEqual(res.body, { deleted: true });
  assert.equal(pathsUnder(db, `users/${UID}`).length, 0);
  assert.equal(authUsers.size, 0);
});
