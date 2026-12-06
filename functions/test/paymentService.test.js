"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");

const {
  computePaymentSignature,
  verifyPaymentSignature,
  verifyWebhookSignature,
} = require("../src/razorpayCrypto");
const {
  PLAN_MONTHLY_PREMIUM,
  PLAN_PER_QUOTATION,
  THIRTY_DAYS_MS,
  createPaymentService,
} = require("../src/paymentService");
const { createHttpHandler } = require("../src/httpRouter");

const TEST_KEY_ID = "rzp_test_1DP5mmOlF5G5ag";
const TEST_KEY_SECRET = "test_secret_not_real_1234567890";
const TEST_WEBHOOK_SECRET = "test_webhook_secret_not_real_0987654321";

function createInMemoryStore() {
  const ordersByUser = new Map(); // `${uid}:${orderId}` -> doc
  const ownerByOrder = new Map(); // orderId -> uid
  const users = new Map();        // uid -> profile
  const webhookEvents = new Set();

  return {
    ordersByUser,
    ownerByOrder,
    users,
    webhookEvents,

    async createOrderRecord(uid, orderId, data) {
      ordersByUser.set(`${uid}:${orderId}`, { ...data });
      ownerByOrder.set(orderId, uid);
    },

    async getOrderRecord(uid, orderId) {
      const doc = ordersByUser.get(`${uid}:${orderId}`);
      return doc ? { ...doc } : null;
    },

    async lookupOrderOwner(orderId) {
      return ownerByOrder.get(orderId) || null;
    },

    async markOrderVerificationFailed(uid, orderId, details) {
      const key = `${uid}:${orderId}`;
      const existing = ordersByUser.get(key);
      if (existing) {
        ordersByUser.set(key, { ...existing, lastVerificationError: details.failureReason });
      }
    },

    async markOrderPending(uid, orderId, details) {
      const key = `${uid}:${orderId}`;
      const existing = ordersByUser.get(key);
      if (existing) {
        ordersByUser.set(key, {
          ...existing,
          status: "PENDING",
          razorpayPaymentId: details.razorpayPaymentId,
          providerStatus: details.providerStatus,
        });
      }
    },

    async markOrderFailed(uid, orderId, details) {
      const key = `${uid}:${orderId}`;
      const existing = ordersByUser.get(key);
      if (existing && existing.status !== "VERIFIED") {
        ordersByUser.set(key, {
          ...existing,
          status: "FAILED",
          razorpayPaymentId: details.razorpayPaymentId || existing.razorpayPaymentId,
          providerStatus: details.providerStatus,
          lastVerificationError: details.failureReason,
        });
      }
    },

    async markOrderVerifiedAndActivate({
      uid,
      orderId,
      paymentId,
      providerStatus,
      nowMillis,
      thirtyDaysMs,
    }) {
      const key = `${uid}:${orderId}`;
      const order = ordersByUser.get(key);
      const user = users.get(uid) || {
        subscriptionPlan: "FREE",
        subscriptionExpiresAtMillis: 0,
        paidQuotationCredits: 0,
      };
      if (order.status === "VERIFIED") {
        return {
          alreadyProcessed: true,
          subscriptionPlan: user.subscriptionPlan,
          subscriptionExpiresAtMillis: user.subscriptionExpiresAtMillis,
          paidQuotationCredits: user.paidQuotationCredits,
        };
      }
      const isMonthly = order.planType === PLAN_MONTHLY_PREMIUM;
      const existingMonthlyActive =
        user.subscriptionPlan === PLAN_MONTHLY_PREMIUM && user.subscriptionExpiresAtMillis > nowMillis;
      const nextPlan = isMonthly || existingMonthlyActive ? PLAN_MONTHLY_PREMIUM : "PER_QUOTATION";
      const nextExpires = isMonthly
        ? Math.max(nowMillis, user.subscriptionExpiresAtMillis) + thirtyDaysMs
        : user.subscriptionExpiresAtMillis;
      const nextCredits = user.paidQuotationCredits + order.creditsAdded;

      ordersByUser.set(key, {
        ...order,
        status: "VERIFIED",
        razorpayPaymentId: paymentId,
        providerStatus,
        verifiedAtMillis: nowMillis,
      });
      users.set(uid, {
        subscriptionPlan: nextPlan,
        subscriptionExpiresAtMillis: nextExpires,
        paidQuotationCredits: nextCredits,
      });

      return {
        alreadyProcessed: false,
        subscriptionPlan: nextPlan,
        subscriptionExpiresAtMillis: nextExpires,
        paidQuotationCredits: nextCredits,
      };
    },

    async recordWebhookEventIfNew(eventId) {
      if (webhookEvents.has(eventId)) return false;
      webhookEvents.add(eventId);
      return true;
    },
  };
}

function createMockRes() {
  return {
    statusCode: 200,
    body: null,
    status(code) {
      this.statusCode = code;
      return this;
    },
    json(payload) {
      this.body = payload;
      return this;
    },
  };
}

function buildTestHarness({
  razorpayOrderResponder,
  razorpayPaymentResponder,
  now = 1_770_000_000_000,
} = {}) {
  const store = createInMemoryStore();
  let orderCounter = 1;

  const razorpayClient = {
    async createOrder(params) {
      if (razorpayOrderResponder) return razorpayOrderResponder(params);
      return {
        id: `order_Test000${orderCounter++}`,
        amount: params.amountPaise,
        currency: params.currency,
        receipt: params.receipt,
        status: "created",
      };
    },
    async fetchPayment(paymentId) {
      if (razorpayPaymentResponder) return razorpayPaymentResponder(paymentId);
      return {
        id: paymentId,
        order_id: "order_Test0001",
        amount: 10000,
        currency: "INR",
        status: "captured",
      };
    },
  };

  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient,
    nowMs: () => now,
  });

  const handler = createHttpHandler({
    paymentService,
    verifyIdToken: async (token) => {
      if (token === "valid_alice_token") return { uid: "user_alice" };
      if (token === "valid_bob_token") return { uid: "user_bob" };
      throw new Error("Invalid token");
    },
  });

  return { store, paymentService, handler };
}

test("POST /api/create-order succeeds for Monthly Premium (₹100 = 10000 paise) and persists trusted order", async () => {
  const { handler, store } = buildTestHarness();
  const res = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    res
  );

  assert.equal(res.statusCode, 200);
  assert.equal(res.body.orderId, "order_Test0001");
  assert.equal(res.body.amountPaise, 10000);
  assert.equal(res.body.currency, "INR");
  assert.equal(res.body.keyId, TEST_KEY_ID);
  assert.equal(res.body.mode, "TEST");
  assert.equal(res.body.secret, undefined);

  const stored = await store.getOrderRecord("user_alice", "order_Test0001");
  assert.equal(stored.status, "CREATED");
  assert.equal(stored.amountPaise, 10000);
});

test("POST /api/create-order rejects amount below 100 paise and rejects client amount tampering", async () => {
  const { handler } = buildTestHarness();

  const resLow = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_PER_QUOTATION, quantity: 1, amountPaise: 50 },
    },
    resLow
  );
  assert.equal(resLow.statusCode, 400);
  assert.equal(resLow.body.error.code, "AMOUNT_TOO_LOW");

  const resTamper = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM, amountPaise: 100 },
    },
    resTamper
  );
  assert.equal(resTamper.statusCode, 400);
  assert.equal(resTamper.body.error.code, "AMOUNT_MISMATCH");
});

test("POST /api/create-order rejects missing or invalid authentication with 401", async () => {
  const { handler } = buildTestHarness();

  const resMissing = createMockRes();
  await handler(
    { method: "POST", path: "/api/create-order", headers: {}, body: { planType: PLAN_MONTHLY_PREMIUM } },
    resMissing
  );
  assert.equal(resMissing.statusCode, 401);

  const resBad = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer forged_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    resBad
  );
  assert.equal(resBad.statusCode, 401);
});

test("POST /api/create-order handles Razorpay API failure safely without leaking credentials", async () => {
  const { handler } = buildTestHarness({
    razorpayOrderResponder: async () => {
      const { PaymentHttpError } = require("../src/paymentService");
      throw new PaymentHttpError(502, "RAZORPAY_ORDER_FAILED", "Upstream gateway timeout");
    },
  });

  const res = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    res
  );

  assert.equal(res.statusCode, 502);
  assert.equal(res.body.error.code, "RAZORPAY_ORDER_FAILED");
  assert.equal(JSON.stringify(res.body).includes(TEST_KEY_SECRET), false);
});

test("POST /api/verify-payment rejects missing verification fields with 400", async () => {
  const { handler } = buildTestHarness();
  const res = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/verify-payment",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { razorpay_order_id: "order_Test0001", razorpay_payment_id: "" },
    },
    res
  );
  assert.equal(res.statusCode, 400);
  assert.equal(res.body.error.code, "MISSING_VERIFICATION_FIELDS");
});

test("POST /api/verify-payment rejects invalid HMAC signature with 400 and NEVER marks order paid", async () => {
  const { handler, store } = buildTestHarness();
  const createRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    createRes
  );

  const verifyRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/verify-payment",
      headers: { authorization: "Bearer valid_alice_token" },
      body: {
        razorpay_order_id: "order_Test0001",
        razorpay_payment_id: "pay_Test0001",
        razorpay_signature: "0".repeat(64),
      },
    },
    verifyRes
  );

  assert.equal(verifyRes.statusCode, 400);
  assert.equal(verifyRes.body.error.code, "INVALID_SIGNATURE");

  const storedOrder = await store.getOrderRecord("user_alice", "order_Test0001");
  assert.equal(storedOrder.status, "CREATED");
  assert.equal(store.users.get("user_alice"), undefined);
});

test("POST /api/verify-payment accepts valid signature, confirms captured status, activates plan, and handles duplicate verify idempotently", async () => {
  const now = 1_770_000_000_000;
  const { handler, store } = buildTestHarness({
    now,
    razorpayPaymentResponder: async (paymentId) => ({
      id: paymentId,
      order_id: "order_Test0001",
      amount: 3000,
      currency: "INR",
      status: "captured",
    }),
  });

  // Create 3x ₹10 Quotation Passes (3000 paise)
  const createRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_PER_QUOTATION, quantity: 3 },
    },
    createRes
  );
  assert.equal(createRes.statusCode, 200);
  assert.equal(createRes.body.amountPaise, 3000);

  const validSig = computePaymentSignature("order_Test0001", "pay_Captured01", TEST_KEY_SECRET);
  assert.equal(
    verifyPaymentSignature("order_Test0001", "pay_Captured01", validSig, TEST_KEY_SECRET),
    true
  );

  // First verification -> grants 3 credits
  const verifyRes1 = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/verify-payment",
      headers: { authorization: "Bearer valid_alice_token" },
      body: {
        razorpay_order_id: "order_Test0001",
        razorpay_payment_id: "pay_Captured01",
        razorpay_signature: validSig,
      },
    },
    verifyRes1
  );
  assert.equal(verifyRes1.statusCode, 200);
  assert.equal(verifyRes1.body.verified, true);
  assert.equal(verifyRes1.body.alreadyProcessed, false);
  assert.equal(store.users.get("user_alice").paidQuotationCredits, 3);

  // Duplicate verification callback -> returns 200 idempotently WITHOUT double-granting credits
  const verifyRes2 = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/verify-payment",
      headers: { authorization: "Bearer valid_alice_token" },
      body: {
        razorpay_order_id: "order_Test0001",
        razorpay_payment_id: "pay_Captured01",
        razorpay_signature: validSig,
      },
    },
    verifyRes2
  );
  assert.equal(verifyRes2.statusCode, 200);
  assert.equal(verifyRes2.body.verified, true);
  assert.equal(verifyRes2.body.alreadyProcessed, true);
  assert.equal(store.users.get("user_alice").paidQuotationCredits, 3);
});

test("POST /api/verify-payment rejects cross-user order verification with 404", async () => {
  const { handler } = buildTestHarness();

  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    createMockRes()
  );

  const validSig = computePaymentSignature("order_Test0001", "pay_BobSteal", TEST_KEY_SECRET);
  const bobVerifyRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/verify-payment",
      headers: { authorization: "Bearer valid_bob_token" },
      body: {
        razorpay_order_id: "order_Test0001",
        razorpay_payment_id: "pay_BobSteal",
        razorpay_signature: validSig,
      },
    },
    bobVerifyRes
  );

  assert.equal(bobVerifyRes.statusCode, 404);
  assert.equal(bobVerifyRes.body.error.code, "ORDER_NOT_FOUND");
});

test("POST /api/verify-payment returns 202 PENDING when Razorpay payment is authorized but not yet captured", async () => {
  const { handler, store } = buildTestHarness({
    razorpayPaymentResponder: async (paymentId) => ({
      id: paymentId,
      order_id: "order_Test0001",
      amount: 10000,
      currency: "INR",
      status: "authorized",
    }),
  });

  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    createMockRes()
  );

  const validSig = computePaymentSignature("order_Test0001", "pay_AuthPending", TEST_KEY_SECRET);
  const verifyRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/verify-payment",
      headers: { authorization: "Bearer valid_alice_token" },
      body: {
        razorpay_order_id: "order_Test0001",
        razorpay_payment_id: "pay_AuthPending",
        razorpay_signature: validSig,
      },
    },
    verifyRes
  );

  assert.equal(verifyRes.statusCode, 202);
  assert.equal(verifyRes.body.verified, false);
  assert.equal(verifyRes.body.pending, true);
  assert.equal((await store.getOrderRecord("user_alice", "order_Test0001")).status, "PENDING");
  assert.equal(store.users.get("user_alice"), undefined);
});

test("POST /api/razorpay-webhook verifies signature, deduplicates events, and activates Monthly Premium on payment.captured", async () => {
  const now = 1_770_000_000_000;
  const { handler, store } = buildTestHarness({ now });

  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    createMockRes()
  );

  const rawWebhookBody = JSON.stringify({
    event: "payment.captured",
    created_at: 1770000000,
    payload: {
      payment: {
        entity: {
          id: "pay_Webhook001",
          order_id: "order_Test0001",
          amount: 10000,
          currency: "INR",
          status: "captured",
        },
      },
    },
  });

  // Invalid webhook signature -> 400
  const badRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/razorpay-webhook",
      headers: {
        "x-razorpay-signature": "f".repeat(64),
        "x-razorpay-event-id": "evt_100",
      },
      rawBody: Buffer.from(rawWebhookBody, "utf8"),
    },
    badRes
  );
  assert.equal(badRes.statusCode, 400);

  // Valid webhook signature -> activates 30-day Monthly Premium
  const goodSig = crypto
    .createHmac("sha256", TEST_WEBHOOK_SECRET)
    .update(rawWebhookBody)
    .digest("hex");
  assert.equal(verifyWebhookSignature(rawWebhookBody, goodSig, TEST_WEBHOOK_SECRET), true);

  const okRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/razorpay-webhook",
      headers: {
        "x-razorpay-signature": goodSig,
        "x-razorpay-event-id": "evt_100",
      },
      rawBody: Buffer.from(rawWebhookBody, "utf8"),
    },
    okRes
  );
  assert.equal(okRes.statusCode, 200);
  assert.equal(okRes.body.processed, true);
  assert.equal(store.users.get("user_alice").subscriptionPlan, PLAN_MONTHLY_PREMIUM);
  assert.equal(store.users.get("user_alice").subscriptionExpiresAtMillis, now + THIRTY_DAYS_MS);

  // Replay of same event ID -> deduplicated cleanly
  const dupRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/razorpay-webhook",
      headers: {
        "x-razorpay-signature": goodSig,
        "x-razorpay-event-id": "evt_100",
      },
      rawBody: Buffer.from(rawWebhookBody, "utf8"),
    },
    dupRes
  );
  assert.equal(dupRes.statusCode, 200);
  assert.equal(dupRes.body.duplicate, true);
  assert.equal(store.users.get("user_alice").subscriptionExpiresAtMillis, now + THIRTY_DAYS_MS);
});

test("Router supports /paymentApi path prefix, stringified JSON bodies, Content-Type header, and OPTIONS preflight", async () => {
  const { handler } = buildTestHarness();

  const headersMap = {};
  const res = {
    statusCode: 200,
    body: null,
    set(k, v) {
      headersMap[k.toLowerCase()] = v;
      return this;
    },
    status(code) {
      this.statusCode = code;
      return this;
    },
    json(payload) {
      this.body = payload;
      return this;
    },
    send(payload) {
      this.body = payload;
      return this;
    },
  };

  await handler(
    {
      method: "POST",
      path: "/paymentApi/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: JSON.stringify({ planType: PLAN_MONTHLY_PREMIUM }),
    },
    res
  );

  assert.equal(res.statusCode, 200);
  assert.equal(res.body.orderId, "order_Test0001");
  assert.equal(headersMap["content-type"], "application/json; charset=utf-8");

  const optionsRes = {
    statusCode: 0,
    body: null,
    status(code) {
      this.statusCode = code;
      return this;
    },
    send(payload) {
      this.body = payload;
      return this;
    },
  };
  await handler({ method: "OPTIONS", path: "/api/create-order", headers: {} }, optionsRes);
  assert.equal(optionsRes.statusCode, 204);
});

test("createOrder reuses recent CREATED order for matching checkoutRef and avoids duplicate Razorpay calls", async () => {
  const store = createInMemoryStore();
  store.findReusableOrderByCheckoutRef = async (
    uid,
    checkoutRef,
    { planType, quantity, amountPaise, minCreatedAtMillis }
  ) => {
    for (const [k, doc] of store.ordersByUser.entries()) {
      if (
        k.startsWith(`${uid}:`) &&
        doc.checkoutRef === checkoutRef &&
        doc.status === "CREATED" &&
        doc.planType === planType &&
        doc.quantity === quantity &&
        doc.amountPaise === amountPaise &&
        Number(doc.createdAtMillis || 0) >= minCreatedAtMillis
      ) {
        return { ...doc };
      }
    }
    return null;
  };

  let createCalls = 0;
  let now = 1_750_000_000_000;
  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      async createOrder({ amountPaise, currency, receipt }) {
        createCalls += 1;
        return { id: `order_Reuse00${createCalls}`, amount: amountPaise, currency, receipt, status: "created" };
      },
      async fetchPayment() {
        throw new Error("Unexpected fetchPayment");
      },
    },
    nowMs: () => now,
  });

  const first = await paymentService.createOrder({
    uid: "user_alice",
    planType: PLAN_MONTHLY_PREMIUM,
    quantity: 1,
    checkoutRef: "ref_retry_123",
  });
  assert.equal(first.orderId, "order_Reuse001");
  assert.equal(first.reusedExistingOrder, false);
  assert.equal(createCalls, 1);

  // Retry 15 seconds later with same checkoutRef & plan -> reuses existing order without hitting Razorpay API
  now += 15_000;
  const second = await paymentService.createOrder({
    uid: "user_alice",
    planType: PLAN_MONTHLY_PREMIUM,
    quantity: 1,
    checkoutRef: "ref_retry_123",
  });
  assert.equal(second.orderId, "order_Reuse001");
  assert.equal(second.reusedExistingOrder, true);
  assert.equal(createCalls, 1);

  // Different plan with same ref -> creates a new order
  const differentPlan = await paymentService.createOrder({
    uid: "user_alice",
    planType: PLAN_PER_QUOTATION,
    quantity: 5,
    checkoutRef: "ref_retry_123",
  });
  assert.equal(differentPlan.orderId, "order_Reuse002");
  assert.equal(differentPlan.reusedExistingOrder, false);
  assert.equal(createCalls, 2);
});

test("POST /api/verify-payment returns inline entitlement + X-Response-Time-Ms header", async () => {
  const store = createInMemoryStore();
  const paymentsById = new Map();
  let seq = 0;
  const now = 1_750_000_000_000;
  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      async createOrder({ amountPaise, currency, receipt }) {
        seq += 1;
        return { id: `order_Fast00${seq}`, amount: amountPaise, currency, receipt, status: "created" };
      },
      async fetchPayment(paymentId) {
        return paymentsById.get(paymentId);
      },
    },
    nowMs: () => now,
  });

  const mockEntitlementService = {
    async getEntitlements({ uid }) {
      const user = store.users.get(uid) || {};
      return {
        periodId: "2026-12",
        effectivePlan: user.subscriptionPlan || "FREE",
        isPremiumActive: user.subscriptionPlan === PLAN_MONTHLY_PREMIUM,
        premiumExpiresAtMillis: user.subscriptionExpiresAtMillis || 0,
        purchasedCreditsRemaining: user.paidQuotationCredits || 0,
      };
    },
  };

  const handler = createHttpHandler({
    paymentService,
    entitlementService: mockEntitlementService,
    verifyIdToken: async (tok) => (tok === "valid_alice_token" ? { uid: "user_alice" } : Promise.reject(new Error("bad"))),
  });

  const orderRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    orderRes
  );
  assert.equal(orderRes.statusCode, 200);
  const orderId = orderRes.body.orderId;

  const paymentId = "pay_Fast001";
  paymentsById.set(paymentId, {
    id: paymentId,
    order_id: orderId,
    amount: 10000,
    currency: "INR",
    status: "captured",
  });
  const sig = computePaymentSignature(orderId, paymentId, TEST_KEY_SECRET);

  const headersMap = {};
  const verifyRes = {
    statusCode: 200,
    body: null,
    set(k, v) {
      headersMap[k.toLowerCase()] = v;
      return this;
    },
    status(c) {
      this.statusCode = c;
      return this;
    },
    json(b) {
      this.body = b;
      return this;
    },
  };
  await handler(
    {
      method: "POST",
      path: "/api/verify-payment",
      headers: { authorization: "Bearer valid_alice_token" },
      body: {
        razorpay_order_id: orderId,
        razorpay_payment_id: paymentId,
        razorpay_signature: sig,
      },
    },
    verifyRes
  );

  assert.equal(verifyRes.statusCode, 200);
  assert.equal(verifyRes.body.verified, true);
  assert.ok(verifyRes.body.entitlement, "verify-payment should embed inline entitlement summary");
  assert.equal(verifyRes.body.entitlement.isPremiumActive, true);
  assert.equal(typeof verifyRes.body.serverTimingMs, "number");
  assert.ok(headersMap["x-response-time-ms"] !== undefined);
});

test("GET /api/payment-status/:orderId reconciles interrupted order captured at Razorpay and blocks non-owners", async () => {
  const store = createInMemoryStore();
  const orderPayments = new Map();
  const now = 1_750_000_000_000;
  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      async createOrder({ amountPaise, currency, receipt }) {
        return { id: "order_Reconcile01", amount: amountPaise, currency, receipt, status: "created" };
      },
      async fetchPayment() {
        throw new Error("Unused");
      },
      async fetchOrderPayments(orderId) {
        return orderPayments.get(orderId) || [];
      },
    },
    nowMs: () => now,
  });

  const handler = createHttpHandler({
    paymentService,
    verifyIdToken: async (tok) => {
      if (tok === "valid_alice_token") return { uid: "user_alice" };
      if (tok === "valid_bob_token") return { uid: "user_bob" };
      throw new Error("bad token");
    },
  });

  const createRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_alice_token" },
      body: { planType: PLAN_PER_QUOTATION, quantity: 5 },
    },
    createRes
  );
  assert.equal(createRes.statusCode, 200);

  // Bob cannot inspect Alice's order
  const bobRes = createMockRes();
  await handler(
    {
      method: "GET",
      path: "/api/payment-status/order_Reconcile01",
      headers: { authorization: "Bearer valid_bob_token" },
    },
    bobRes
  );
  assert.equal(bobRes.statusCode, 404);

  // Razorpay has captured payment while app callback was dropped
  orderPayments.set("order_Reconcile01", [
    {
      id: "pay_CapturedOffline01",
      order_id: "order_Reconcile01",
      amount: 5000,
      currency: "INR",
      status: "captured",
    },
  ]);

  const statusRes = createMockRes();
  await handler(
    {
      method: "GET",
      path: "/api/payment-status/order_Reconcile01",
      headers: { authorization: "Bearer valid_alice_token" },
    },
    statusRes
  );
  assert.equal(statusRes.statusCode, 200);
  assert.equal(statusRes.body.verified, true);
  assert.equal(statusRes.body.paymentId, "pay_CapturedOffline01");
  assert.equal(store.users.get("user_alice").paidQuotationCredits, 5);
});

