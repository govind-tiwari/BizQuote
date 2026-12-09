"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const { Readable } = require("node:stream");

const TEST_KEY_ID = "rzp_test_vercel_adapter01";
const TEST_KEY_SECRET = "test_vercel_key_secret_not_real_1234";
const TEST_WEBHOOK_SECRET = "test_vercel_webhook_secret_not_real_5678";

function createMockIncomingMessage({ method = "GET", url = "/", headers = {}, chunks = [] }) {
  const stream = Readable.from(chunks);
  stream.method = method;
  stream.url = url;
  stream.headers = headers;
  return stream;
}

function createMockVercelRes() {
  const headers = {};
  return {
    statusCode: 200,
    headers,
    body: null,
    rawEnded: null,
    setHeader(name, value) {
      headers[String(name).toLowerCase()] = value;
      return this;
    },
    set(name, value) {
      return this.setHeader(name, value);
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
      this.rawEnded = payload;
      return this;
    },
    end(payload) {
      this.rawEnded = payload;
      return this;
    },
  };
}

function generateThrowawayServiceAccountJson() {
  const { privateKey } = crypto.generateKeyPairSync("rsa", {
    modulusLength: 2048,
    privateKeyEncoding: { type: "pkcs8", format: "pem" },
    publicKeyEncoding: { type: "spki", format: "pem" },
  });
  return JSON.stringify({
    type: "service_account",
    project_id: "bizquote-smoke-test-local",
    private_key_id: "throwaway_key_id_01",
    private_key: privateKey,
    client_email: "firebase-adminsdk-test@bizquote-smoke-test-local.iam.gserviceaccount.com",
    client_id: "123456789012345678901",
    auth_uri: "https://accounts.google.com/o/oauth2/auth",
    token_uri: "https://oauth2.googleapis.com/token",
  });
}

test("Vercel adapter exports bodyParser:false, maxDuration:10 and handles health, auth 401, OPTIONS, and invalid webhook via default export with throwaway service account", async () => {
  const admin = require("firebase-admin");
  const prevEnv = {
    FIREBASE_SERVICE_ACCOUNT: process.env.FIREBASE_SERVICE_ACCOUNT,
    FIRESTORE_DATABASE_ID: process.env.FIRESTORE_DATABASE_ID,
    RAZORPAY_KEY_ID: process.env.RAZORPAY_KEY_ID,
    RAZORPAY_KEY_SECRET: process.env.RAZORPAY_KEY_SECRET,
    RAZORPAY_WEBHOOK_SECRET: process.env.RAZORPAY_WEBHOOK_SECRET,
  };

  process.env.FIREBASE_SERVICE_ACCOUNT = generateThrowawayServiceAccountJson();
  process.env.FIRESTORE_DATABASE_ID = "ai-studio-android-bizquote-1f2701de-e927-414e-ba9f-8cc50ceb2086";
  process.env.RAZORPAY_KEY_ID = TEST_KEY_ID;
  process.env.RAZORPAY_KEY_SECRET = TEST_KEY_SECRET;
  process.env.RAZORPAY_WEBHOOK_SECRET = TEST_WEBHOOK_SECRET;

  try {
    const adapter = await import("../api/[...path].mjs");

    assert.equal(adapter.config.api.bodyParser, false);
    assert.equal(adapter.config.maxDuration, 10);

    // 1. GET /api/health -> 200 JSON + CORS headers
    const healthReq = createMockIncomingMessage({
      method: "GET",
      url: "/api/health?probe=1",
    });
    const healthRes = createMockVercelRes();
    await adapter.default(healthReq, healthRes);

    assert.equal(healthRes.statusCode, 200);
    assert.deepEqual(healthRes.body, {
      ok: true,
      service: "bizquote-razorpay-payments",
    });
    assert.equal(healthRes.headers["access-control-allow-origin"], "*");
    assert.equal(admin.apps.length, 1);

    // 2. OPTIONS /api/create-order -> 204 CORS preflight
    const optReq = createMockIncomingMessage({
      method: "OPTIONS",
      url: "/api/create-order",
    });
    const optRes = createMockVercelRes();
    await adapter.default(optReq, optRes);
    assert.equal(optRes.statusCode, 204);
    assert.equal(optRes.headers["access-control-allow-origin"], "*");

    // 3. POST /api/create-order without Authorization -> 401 MISSING_AUTH_TOKEN
    const unauthReq = createMockIncomingMessage({
      method: "POST",
      url: "/api/create-order",
      headers: { "content-type": "application/json" },
      chunks: [Buffer.from(JSON.stringify({ planType: "MONTHLY_PREMIUM" }), "utf8")],
    });
    const unauthRes = createMockVercelRes();
    await adapter.default(unauthReq, unauthRes);

    assert.equal(unauthRes.statusCode, 401);
    assert.equal(unauthRes.body.error.code, "MISSING_AUTH_TOKEN");

    // 4. POST /api/razorpay-webhook with invalid signature -> 400 INVALID_WEBHOOK_SIGNATURE
    const badWebhookReq = createMockIncomingMessage({
      method: "POST",
      url: "/api/razorpay-webhook",
      headers: {
        "content-type": "application/json",
        "x-razorpay-signature": "f".repeat(64),
        "x-razorpay-event-id": "evt_bad_sig_01",
      },
      chunks: [Buffer.from('{"event":"payment.captured"}', "utf8")],
    });
    const badWebhookRes = createMockVercelRes();
    await adapter.default(badWebhookReq, badWebhookRes);

    assert.equal(badWebhookRes.statusCode, 400);
    assert.equal(badWebhookRes.body.error.code, "INVALID_WEBHOOK_SIGNATURE");

    // Warm instance reused the same single firebase-admin app
    assert.equal(admin.apps.length, 1);
  } finally {
    await Promise.all(admin.apps.map((app) => app.delete().catch(() => {})));
    for (const [k, v] of Object.entries(prevEnv)) {
      if (v === undefined) delete process.env[k];
      else process.env[k] = v;
    }
  }
});

test("Vercel adapter preserves exact raw body bytes across streamed chunks for webhook HMAC verification and dedupe", async () => {
  const adapter = await import("../api/[...path].mjs");

  const webhookEvents = new Set();
  const orderRecord = {
    userId: "uid_alice",
    razorpayOrderId: "order_RawBytes01",
    razorpayPaymentId: "",
    planType: "MONTHLY_PREMIUM",
    amountPaise: 10000,
    amountInr: 100,
    currency: "INR",
    creditsAdded: 0,
    status: "CREATED",
  };
  let activatedUser = null;

  const mockStore = {
    async recordWebhookEventIfNew(eventId) {
      if (webhookEvents.has(eventId)) return false;
      webhookEvents.add(eventId);
      return true;
    },
    async lookupOrderOwner(orderId) {
      return orderId === orderRecord.razorpayOrderId ? orderRecord.userId : null;
    },
    async getOrderRecord(uid, orderId) {
      return uid === orderRecord.userId && orderId === orderRecord.razorpayOrderId
        ? { ...orderRecord }
        : null;
    },
    async markOrderVerifiedAndActivate({ uid, paymentId, nowMillis, thirtyDaysMs }) {
      orderRecord.status = "VERIFIED";
      orderRecord.razorpayPaymentId = paymentId;
      activatedUser = {
        uid,
        subscriptionPlan: "MONTHLY_PREMIUM",
        subscriptionExpiresAtMillis: nowMillis + thirtyDaysMs,
      };
      return {
        alreadyProcessed: false,
        subscriptionPlan: activatedUser.subscriptionPlan,
        subscriptionExpiresAtMillis: activatedUser.subscriptionExpiresAtMillis,
        paidQuotationCredits: 0,
      };
    },
  };

  const handler = adapter.createVercelHandler({
    store: mockStore,
    verifyIdToken: async () => ({ uid: "uid_alice" }),
    env: {
      RAZORPAY_KEY_ID: TEST_KEY_ID,
      RAZORPAY_KEY_SECRET: TEST_KEY_SECRET,
      RAZORPAY_WEBHOOK_SECRET: TEST_WEBHOOK_SECRET,
    },
    nowMs: () => 1_770_000_000_000,
  });

  // Deliberately non-canonical formatting + UTF-8 rupee symbol: re-serializing JSON would invalidate HMAC!
  const rawPayload =
    '{\n  "event":  "payment.captured",\n  "created_at": 1770000000,\n  "note": "₹100 Monthly Plan",\n  "payload": {\n    "payment": {\n      "entity": {\n        "id": "pay_RawBytes01",\n        "order_id": "order_RawBytes01",\n        "amount": 10000,\n        "currency": "INR",\n        "status": "captured"\n      }\n    }\n  }\n}\n';
  const rawBuf = Buffer.from(rawPayload, "utf8");
  const validSig = crypto
    .createHmac("sha256", TEST_WEBHOOK_SECRET)
    .update(rawBuf)
    .digest("hex");

  // Stream in 3 chunks (splitting multi-byte payload across chunk boundaries)
  const chunk1 = rawBuf.subarray(0, 45);
  const chunk2 = rawBuf.subarray(45, 110);
  const chunk3 = rawBuf.subarray(110);

  const req = createMockIncomingMessage({
    method: "POST",
    url: "/api/razorpay-webhook",
    headers: {
      "content-type": "application/json",
      "x-razorpay-signature": validSig,
      "x-razorpay-event-id": "evt_raw_bytes_01",
    },
    chunks: [chunk1, chunk2, chunk3],
  });
  const res = createMockVercelRes();

  await handler(req, res);

  assert.equal(req.rawBody, rawPayload);
  assert.equal(res.statusCode, 200);
  assert.deepEqual(res.body, {
    received: true,
    processed: true,
    event: "payment.captured",
  });
  assert.equal(webhookEvents.has("evt_raw_bytes_01"), true);
  assert.equal(activatedUser.subscriptionPlan, "MONTHLY_PREMIUM");

  // Replay same event ID -> deduplicated cleanly
  const replayReq = createMockIncomingMessage({
    method: "POST",
    url: "/api/razorpay-webhook",
    headers: {
      "content-type": "application/json",
      "x-razorpay-signature": validSig,
      "x-razorpay-event-id": "evt_raw_bytes_01",
    },
    chunks: [rawBuf],
  });
  const replayRes = createMockVercelRes();
  await handler(replayReq, replayRes);

  assert.equal(replayRes.statusCode, 200);
  assert.deepEqual(replayRes.body, { received: true, duplicate: true });
});

test("Vercel adapter extractPathname resolves catch-all /api/[...path] with req.query.path to /api/quotations", async () => {
  const adapter = await import("../api/[...path].mjs");

  assert.equal(
    adapter.extractPathname({
      url: "/api/[...path]?path=quotations",
      query: { path: ["quotations"] },
    }),
    "/api/quotations"
  );
  assert.equal(
    adapter.extractPathname({
      url: "/api/quotations?debug=1",
    }),
    "/api/quotations"
  );
  assert.equal(
    adapter.extractPathname({
      url: "/api/[...path]?path=entitlements",
      query: { path: "entitlements" },
    }),
    "/api/entitlements"
  );
  assert.equal(
    adapter.extractPathname({
      url: "/api/[...path]?path=warranties&path=wc_123",
      query: { path: ["warranties", "wc_123"] },
    }),
    "/api/warranties/wc_123"
  );
});

test("Vercel config rewrites multi-segment /api/* routes and Vercel adapter handles GET/PATCH /api/warranties/:id and query fallback with PATCH CORS", async () => {
  const fs = require("node:fs");
  const path = require("node:path");
  const vercelCfg = JSON.parse(
    fs.readFileSync(path.join(__dirname, "..", "vercel.json"), "utf8")
  );
  assert.ok(Array.isArray(vercelCfg.rewrites), "vercel.json must define rewrites");
  assert.ok(
    vercelCfg.rewrites.some(
      (r) => r.source === "/api/(.*)" && r.destination === "/api/[...path]"
    ),
    "vercel.json must rewrite /api/(.*) to /api/[...path]"
  );

  const adapter = await import("../api/[...path].mjs");
  const createdAtMillis = 1_770_000_000_000;
  let nowMillis = createdAtMillis + 24 * 60 * 60 * 1000; // Day 1
  const warranties = new Map([
    [
      "uid_alice/wc_vercel_1",
      {
        id: "wc_vercel_1",
        userId: "uid_alice",
        certificateNumber: "WC-2026-001",
        customerId: "c1",
        customerName: "Aarav Mehta",
        customerAddress: "BKC, Mumbai",
        productId: "p1",
        productName: "Epoxy Coating",
        productUnit: "Sq. Ft.",
        durationYears: 2,
        issueDate: "2026-12-09",
        startDate: "2026-12-09",
        expiryDate: "2028-12-09",
        selectedWarrantyTerms: ["Standard 2-year warranty."],
        notes: "",
        status: "ACTIVE",
        coveredQuantity: 500,
        originalUnitRate: 6,
        originalInvoiceAmount: 3000,
        createdAtMillis,
      },
    ],
  ]);

  const mockStore = {
    async getWarranty(uid, warrantyId) {
      return warranties.get(`${uid}/${warrantyId}`) || null;
    },
    async updateWarranty({
      uid,
      warrantyId,
      updates,
      calculateExpiryIso,
      extractTimestampMillis,
      todayIso,
      nowMillis: ts,
      sevenDaysMs,
    }) {
      const key = `${uid}/${warrantyId}`;
      const existing = warranties.get(key);
      if (!existing) return { found: false };
      const cMs = extractTimestampMillis(existing.createdAtMillis, existing.issueDate);
      const editDeadlineMillis = cMs + sevenDaysMs;
      if (ts > editDeadlineMillis) {
        return { found: true, expired: true, createdAtMillis: cMs, editDeadlineMillis };
      }
      const merged = { ...existing, ...updates };
      const expiryDate = calculateExpiryIso(merged.startDate, merged.durationYears);
      const updated = {
        ...merged,
        expiryDate,
        status: todayIso > expiryDate ? "EXPIRED" : "ACTIVE",
        updatedAtMillis: ts,
      };
      warranties.set(key, updated);
      return { found: true, expired: false, warranty: updated };
    },
  };

  const handler = adapter.createVercelHandler({
    store: mockStore,
    verifyIdToken: async () => ({ uid: "uid_alice" }),
    env: {
      RAZORPAY_KEY_ID: TEST_KEY_ID,
      RAZORPAY_KEY_SECRET: TEST_KEY_SECRET,
      RAZORPAY_WEBHOOK_SECRET: TEST_WEBHOOK_SECRET,
    },
    nowMs: () => nowMillis,
  });

  // 1. PATCH /api/warranties/wc_vercel_1 updates all fields and sets PATCH/PUT CORS header
  const patchReq = createMockIncomingMessage({
    method: "PATCH",
    url: "/api/warranties/wc_vercel_1",
    headers: {
      authorization: "Bearer valid_token",
      "content-type": "application/json",
    },
    chunks: [
      Buffer.from(
        JSON.stringify({
          coveredQuantity: 750,
          originalUnitRate: 12.5,
          originalInvoiceAmount: 9375,
          durationYears: 5,
          notes: "Updated via Vercel PATCH",
        }),
        "utf8"
      ),
    ],
  });
  const patchRes = createMockVercelRes();
  await handler(patchReq, patchRes);

  assert.equal(patchRes.statusCode, 200);
  assert.ok(
    patchRes.headers["access-control-allow-methods"].includes("PATCH"),
    "CORS must include PATCH"
  );
  assert.equal(patchRes.body.updated, true);
  assert.equal(patchRes.body.fullFieldEditSupported, true);
  assert.equal(patchRes.body.warranty.coveredQuantity, 750);
  assert.equal(patchRes.body.warranty.originalUnitRate, 12.5);
  assert.equal(patchRes.body.warranty.originalInvoiceAmount, 9375);
  assert.equal(patchRes.body.warranty.expiryDate, "2031-12-09");

  // 2. Query-targeted PATCH /api/warranties?id=wc_vercel_1 also works
  const queryPatchReq = createMockIncomingMessage({
    method: "PATCH",
    url: "/api/warranties?id=wc_vercel_1",
    headers: {
      authorization: "Bearer valid_token",
      "content-type": "application/json",
    },
    chunks: [Buffer.from(JSON.stringify({ notes: "Updated via query id" }), "utf8")],
  });
  const queryPatchRes = createMockVercelRes();
  await handler(queryPatchReq, queryPatchRes);
  assert.equal(queryPatchRes.statusCode, 200);
  assert.equal(queryPatchRes.body.warranty.notes, "Updated via query id");
  assert.equal(queryPatchRes.body.warranty.coveredQuantity, 750);

  // 3. Missing warranty ID returns 404 WARRANTY_NOT_FOUND
  const missingReq = createMockIncomingMessage({
    method: "PATCH",
    url: "/api/warranties/nonexistent_id",
    headers: {
      authorization: "Bearer valid_token",
      "content-type": "application/json",
    },
    chunks: [Buffer.from(JSON.stringify({ notes: "Should fail" }), "utf8")],
  });
  const missingRes = createMockVercelRes();
  await handler(missingReq, missingRes);
  assert.equal(missingRes.statusCode, 404);
  assert.equal(missingRes.body.error.code, "WARRANTY_NOT_FOUND");
});


