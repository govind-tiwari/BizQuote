"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { Readable } = require("node:stream");

const { createHttpHandler } = require("../src/httpRouter");
const { createPaymentService, PLAN_MONTHLY_PREMIUM } = require("../src/paymentService");

const TEST_KEY_ID = "rzp_test_1DP5mmOlF5G5ag";
const TEST_KEY_SECRET = "test_secret_not_real_1234567890";
const TEST_WEBHOOK_SECRET = "test_webhook_secret_not_real_0987654321";

function createMockRes() {
  const headers = {};
  return {
    statusCode: 200,
    body: null,
    headers,
    set(k, v) {
      headers[k.toLowerCase()] = v;
      return this;
    },
    setHeader(k, v) {
      headers[k.toLowerCase()] = v;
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
}

function buildMinimalHandler() {
  const orders = new Map();
  const store = {
    async createOrderRecord(uid, orderId, data) {
      orders.set(`${uid}:${orderId}`, { ...data });
    },
    async getOrderRecord(uid, orderId) {
      return orders.get(`${uid}:${orderId}`) || null;
    },
    async lookupOrderOwner() {
      return null;
    },
    async recordWebhookEventIfNew() {
      return true;
    },
  };

  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      async createOrder({ amountPaise, currency, receipt }) {
        return { id: "order_Qa001", amount: amountPaise, currency, receipt, status: "created" };
      },
      async fetchPayment() {
        return null;
      },
      async fetchOrderPayments() {
        return [];
      },
    },
    nowMs: () => 1_770_000_000_000,
  });

  const entitlementService = {
    async getAuthorizedWarranty({ warrantyId }) {
      return { id: warrantyId };
    },
    async updateAuthorizedWarranty({ warrantyId }) {
      return { id: warrantyId };
    },
  };

  const handler = createHttpHandler({
    paymentService,
    entitlementService,
    verifyIdToken: async (tok) => {
      if (tok === "valid_qa_token") return { uid: "user_qa" };
      throw new Error("bad token");
    },
  });

  return { handler };
}

test("DEF-001 contract: GET /api/health preserves exact payload while still emitting X-Response-Time-Ms header", async () => {
  const { handler } = buildMinimalHandler();
  const res = createMockRes();
  await handler({ method: "GET", path: "/api/health", headers: {} }, res);

  assert.equal(res.statusCode, 200);
  assert.deepEqual(res.body, { ok: true, service: "bizquote-razorpay-payments" });
  assert.ok(res.headers["x-response-time-ms"] !== undefined);
});

test("DEF-001 contract: POST /api/create-order includes serverTimingMs in body and X-Response-Time-Ms header", async () => {
  const { handler } = buildMinimalHandler();
  const res = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/create-order",
      headers: { authorization: "Bearer valid_qa_token" },
      body: { planType: PLAN_MONTHLY_PREMIUM },
    },
    res
  );

  assert.equal(res.statusCode, 200);
  assert.equal(typeof res.body.serverTimingMs, "number");
  assert.ok(res.headers["x-response-time-ms"] !== undefined);
});

test("DEF-005 input validation: malformed percent-encoding in payment-status and warranties path params returns 400 instead of 500", async () => {
  const { handler } = buildMinimalHandler();

  const resPaymentStatus = createMockRes();
  await handler(
    {
      method: "GET",
      path: "/api/payment-status/%E0%A4%A",
      headers: { authorization: "Bearer valid_qa_token" },
    },
    resPaymentStatus
  );
  assert.equal(resPaymentStatus.statusCode, 400);
  assert.equal(resPaymentStatus.body.error.code, "INVALID_PATH_PARAMETER");

  const resWarrantyGet = createMockRes();
  await handler(
    {
      method: "GET",
      path: "/api/warranties/%ZZ",
      headers: { authorization: "Bearer valid_qa_token" },
    },
    resWarrantyGet
  );
  assert.equal(resWarrantyGet.statusCode, 400);
  assert.equal(resWarrantyGet.body.error.code, "INVALID_PATH_PARAMETER");

  const resWarrantyPatch = createMockRes();
  await handler(
    {
      method: "PATCH",
      path: "/api/warranties/%ZZ",
      headers: { authorization: "Bearer valid_qa_token" },
      body: { notes: "test" },
    },
    resWarrantyPatch
  );
  assert.equal(resWarrantyPatch.statusCode, 400);
  assert.equal(resWarrantyPatch.body.error.code, "INVALID_PATH_PARAMETER");
});

test("DEF-003 DoS protection: Vercel adapter rejects request bodies exceeding MAX_REQUEST_BODY_BYTES with HTTP 413", async () => {
  const { createVercelHandler, MAX_REQUEST_BODY_BYTES } = await import("../api/[...path].mjs");
  assert.equal(typeof MAX_REQUEST_BODY_BYTES, "number");
  assert.ok(MAX_REQUEST_BODY_BYTES > 0 && MAX_REQUEST_BODY_BYTES <= 2 * 1024 * 1024);

  const oversizedPayload = Buffer.alloc(MAX_REQUEST_BODY_BYTES + 1024, 0x61); // 'a'
  const reqStream = Readable.from([oversizedPayload]);
  reqStream.method = "POST";
  reqStream.url = "/api/create-order";
  reqStream.headers = { "content-type": "application/json" };

  const res = createMockRes();
  const handler = createVercelHandler({
    store: {
      async createOrderRecord() {},
      async getOrderRecord() { return null; },
      async lookupOrderOwner() { return null; },
      async recordWebhookEventIfNew() { return true; },
    },
    verifyIdToken: async () => ({ uid: "user_qa" }),
    env: {
      RAZORPAY_KEY_ID: TEST_KEY_ID,
      RAZORPAY_KEY_SECRET: TEST_KEY_SECRET,
      RAZORPAY_WEBHOOK_SECRET: TEST_WEBHOOK_SECRET,
    },
  });

  await handler(reqStream, res);
  assert.equal(res.statusCode, 413);
  assert.equal(res.body.error.code, "PAYLOAD_TOO_LARGE");
});
