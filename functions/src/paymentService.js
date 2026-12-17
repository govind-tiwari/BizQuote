"use strict";

const crypto = require("node:crypto");
const {
  verifyPaymentSignature,
  verifyWebhookSignature,
  buildBasicAuthHeader,
} = require("./razorpayCrypto");

const RAZORPAY_API_BASE = "https://api.razorpay.com/v1";
const MIN_AMOUNT_PAISE = 100;
const THIRTY_DAYS_MS = 30 * 24 * 60 * 60 * 1000;
const ORDER_REUSE_WINDOW_MS = 10 * 60 * 1000;

const PLAN_MONTHLY_PREMIUM = "MONTHLY_PREMIUM";
const PLAN_PER_QUOTATION = "PER_QUOTATION";

const PLAN_PRICING_PAISE = Object.freeze({
  [PLAN_MONTHLY_PREMIUM]: 10000, // ₹100.00
  [PLAN_PER_QUOTATION]: 1000,    // ₹10.00 per quotation/invoice credit
});

class PaymentHttpError extends Error {
  constructor(status, code, message, details = undefined) {
    super(message);
    this.name = "PaymentHttpError";
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

/**
 * Resolves trusted server-side pricing for a BizQuote plan.
 * Never trusts client-supplied amounts.
 */
function resolveServerOrderSpec({ planType, quantity = 1, clientAmountPaise }) {
  const normalizedPlan = typeof planType === "string" ? planType.trim().toUpperCase() : "";
  if (normalizedPlan !== PLAN_MONTHLY_PREMIUM && normalizedPlan !== PLAN_PER_QUOTATION) {
    throw new PaymentHttpError(
      400,
      "INVALID_PLAN_TYPE",
      "Unsupported planType. Expected MONTHLY_PREMIUM or PER_QUOTATION."
    );
  }

  let parsedQty = 1;
  if (normalizedPlan === PLAN_PER_QUOTATION) {
    if (!Number.isInteger(quantity) || quantity < 1 || quantity > 20) {
      throw new PaymentHttpError(
        400,
        "INVALID_QUANTITY",
        "Quantity must be an integer between 1 and 20 for PER_QUOTATION plans."
      );
    }
    parsedQty = quantity;
  }

  const amountPaise = PLAN_PRICING_PAISE[normalizedPlan] * parsedQty;
  if (!Number.isInteger(amountPaise) || amountPaise < MIN_AMOUNT_PAISE) {
    throw new PaymentHttpError(
      400,
      "AMOUNT_TOO_LOW",
      `Payable amount must be at least ${MIN_AMOUNT_PAISE} paise.`
    );
  }

  // If client optionally sent an expected amount, reject tampering or sub-100 paise inputs
  if (clientAmountPaise !== undefined && clientAmountPaise !== null) {
    if (!Number.isInteger(clientAmountPaise) || clientAmountPaise < MIN_AMOUNT_PAISE) {
      throw new PaymentHttpError(
        400,
        "AMOUNT_TOO_LOW",
        `Payable amount must be at least ${MIN_AMOUNT_PAISE} paise.`
      );
    }
    if (clientAmountPaise !== amountPaise) {
      throw new PaymentHttpError(
        400,
        "AMOUNT_MISMATCH",
        "Client amount does not match server-calculated plan pricing."
      );
    }
  }

  const amountInr = amountPaise / 100;
  const creditsAdded = normalizedPlan === PLAN_MONTHLY_PREMIUM ? 0 : parsedQty;
  const planTitle =
    normalizedPlan === PLAN_MONTHLY_PREMIUM
      ? "Monthly Premium Subscription (₹100 / Month)"
      : parsedQty === 1
        ? "Pay-Per-Quotation Pass (₹10 / Quotation)"
        : `${parsedQty} Quotation Passes (₹${amountInr} @ ₹10/Quotation)`;

  return {
    planType: normalizedPlan,
    quantity: parsedQty,
    amountPaise,
    amountInr,
    currency: "INR",
    creditsAdded,
    planTitle,
  };
}

function generateUniqueReceipt(uid) {
  const safeUid = String(uid || "user").replace(/[^a-zA-Z0-9]/g, "").slice(0, 10) || "user";
  const ts = Date.now().toString(36);
  const rand = crypto.randomBytes(4).toString("hex");
  // Razorpay receipt max length is 40 characters
  return `bq_${safeUid}_${ts}_${rand}`.slice(0, 40);
}

function detectMode(keyId) {
  return String(keyId || "").startsWith("rzp_live_") ? "LIVE" : "TEST";
}

function createRazorpayRestClient({ keyId, keySecret, fetchImpl = globalThis.fetch }) {
  const authHeader = buildBasicAuthHeader(keyId, keySecret);

  return {
    async createOrder({ amountPaise, currency, receipt, notes }) {
      let response;
      try {
        response = await fetchImpl(`${RAZORPAY_API_BASE}/orders`, {
          method: "POST",
          headers: {
            Authorization: authHeader,
            "Content-Type": "application/json",
            Accept: "application/json, */*",
            "User-Agent": "BizQuote-CloudFunctions/1.0",
          },
          body: JSON.stringify({
            amount: amountPaise,
            currency,
            receipt,
            notes,
          }),
          signal: AbortSignal.timeout(10000),
        });
      } catch (err) {
        throw new PaymentHttpError(
          502,
          "RAZORPAY_NETWORK_ERROR",
          "Could not reach Razorpay Orders API. Please retry."
        );
      }

      let payload = null;
      try {
        payload = await response.json();
      } catch (_) {
        payload = null;
      }

      if (!response.ok || !payload || !payload.id) {
        const providerMsg =
          payload && payload.error && typeof payload.error.description === "string"
            ? payload.error.description
            : `Failed to create Razorpay order (upstream HTTP ${response.status}).`;
        throw new PaymentHttpError(502, "RAZORPAY_ORDER_FAILED", providerMsg);
      }

      return payload;
    },

    async fetchPayment(paymentId) {
      let response;
      try {
        response = await fetchImpl(
          `${RAZORPAY_API_BASE}/payments/${encodeURIComponent(paymentId)}`,
          {
            method: "GET",
            headers: {
              Authorization: authHeader,
              Accept: "application/json, */*",
              "User-Agent": "BizQuote-CloudFunctions/1.0",
            },
            signal: AbortSignal.timeout(10000),
          }
        );
      } catch (err) {
        throw new PaymentHttpError(
          502,
          "RAZORPAY_NETWORK_ERROR",
          "Could not reach Razorpay Payments API to confirm status. Please retry verification."
        );
      }

      let payload = null;
      try {
        payload = await response.json();
      } catch (_) {
        payload = null;
      }

      if (!response.ok || !payload || !payload.id) {
        const providerMsg =
          payload && payload.error && typeof payload.error.description === "string"
            ? payload.error.description
            : "Could not verify payment status with Razorpay.";
        throw new PaymentHttpError(502, "RAZORPAY_STATUS_FETCH_FAILED", providerMsg);
      }

      return payload;
    },

    async fetchOrderPayments(orderId) {
      let response;
      try {
        response = await fetchImpl(
          `${RAZORPAY_API_BASE}/orders/${encodeURIComponent(orderId)}/payments`,
          {
            method: "GET",
            headers: {
              Authorization: authHeader,
              Accept: "application/json, */*",
              "User-Agent": "BizQuote-CloudFunctions/1.0",
            },
            signal: AbortSignal.timeout(8000),
          }
        );
      } catch (err) {
        throw new PaymentHttpError(
          502,
          "RAZORPAY_NETWORK_ERROR",
          "Could not reach Razorpay Orders API to check payment status. Please retry."
        );
      }

      let payload = null;
      try {
        payload = await response.json();
      } catch (_) {
        payload = null;
      }

      if (!response.ok || !payload || !Array.isArray(payload.items)) {
        const providerMsg =
          payload && payload.error && typeof payload.error.description === "string"
            ? payload.error.description
            : "Could not inspect order payment status with Razorpay.";
        throw new PaymentHttpError(502, "RAZORPAY_STATUS_FETCH_FAILED", providerMsg);
      }

      return payload.items;
    },
  };
}

/**
 * Core Razorpay payment service with injectable store, Razorpay client, and clock for full testability.
 */
function createPaymentService({
  config,
  store,
  razorpayClient = null,
  nowMs = () => Date.now(),
}) {
  function requireRazorpayConfig() {
    const keyId = (config.razorpayKeyId || "").trim();
    const keySecret = (config.razorpayKeySecret || "").trim();
    if (!keyId || !keySecret) {
      throw new PaymentHttpError(
        503,
        "RAZORPAY_NOT_CONFIGURED",
        "Payment gateway is not configured on the server."
      );
    }
    return { keyId, keySecret };
  }

  function getClient() {
    const { keyId, keySecret } = requireRazorpayConfig();
    return {
      keyId,
      keySecret,
      client: razorpayClient || createRazorpayRestClient({ keyId, keySecret }),
    };
  }

  /**
   * POST /api/create-order
   */
  async function createOrder({ uid, planType, quantity = 1, clientAmountPaise, checkoutRef }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }

    const spec = resolveServerOrderSpec({ planType, quantity, clientAmountPaise });
    const { keyId, client } = getClient();
    const mode = detectMode(keyId);
    const cleanCheckoutRef =
      typeof checkoutRef === "string"
        ? checkoutRef.trim().replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 64)
        : "";
    const nowMillis = nowMs();

    if (typeof store.assertAccountActive === "function") {
      await store.assertAccountActive(uid);
    }

    // Idempotent order reuse: if the same checkout attempt retries within 10 minutes while still CREATED,
    // reuse the existing Razorpay order instead of creating duplicate unpaid orders and waiting on Razorpay API.
    if (cleanCheckoutRef && typeof store.findReusableOrderByCheckoutRef === "function") {
      const reusable = await store.findReusableOrderByCheckoutRef(uid, cleanCheckoutRef, {
        planType: spec.planType,
        quantity: spec.quantity,
        amountPaise: spec.amountPaise,
        minCreatedAtMillis: nowMillis - ORDER_REUSE_WINDOW_MS,
      });
      if (reusable && reusable.razorpayOrderId && reusable.status === "CREATED") {
        return {
          orderId: reusable.razorpayOrderId,
          amountPaise: spec.amountPaise,
          amountInr: spec.amountInr,
          currency: spec.currency,
          receipt: reusable.receipt || "",
          planType: spec.planType,
          planTitle: spec.planTitle,
          quantity: spec.quantity,
          creditsAdded: spec.creditsAdded,
          keyId,
          mode,
          reusedExistingOrder: true,
        };
      }
    }

    const receipt = generateUniqueReceipt(uid);

    const rzpOrder = await client.createOrder({
      amountPaise: spec.amountPaise,
      currency: spec.currency,
      receipt,
      notes: {
        userId: uid,
        planType: spec.planType,
        quantity: String(spec.quantity),
        checkoutRef: cleanCheckoutRef,
      },
    });

    if (rzpOrder.amount !== spec.amountPaise || rzpOrder.currency !== spec.currency) {
      throw new PaymentHttpError(
        502,
        "RAZORPAY_ORDER_MISMATCH",
        "Razorpay returned an order that does not match expected pricing."
      );
    }

    const orderRecord = {
      userId: uid,
      razorpayOrderId: rzpOrder.id,
      razorpayPaymentId: "",
      receipt,
      checkoutRef: cleanCheckoutRef,
      createdAtMillis: nowMillis,
      planType: spec.planType,
      planTitle: spec.planTitle,
      quantity: spec.quantity,
      amountPaise: spec.amountPaise,
      amountInr: spec.amountInr,
      currency: spec.currency,
      creditsAdded: spec.creditsAdded,
      mode,
      status: "CREATED",
      providerStatus: rzpOrder.status || "created",
    };

    await store.createOrderRecord(uid, rzpOrder.id, orderRecord);

    return {
      orderId: rzpOrder.id,
      amountPaise: spec.amountPaise,
      amountInr: spec.amountInr,
      currency: spec.currency,
      receipt,
      planType: spec.planType,
      planTitle: spec.planTitle,
      quantity: spec.quantity,
      creditsAdded: spec.creditsAdded,
      keyId,
      mode,
      reusedExistingOrder: false,
    };
  }

  /**
   * POST /api/verify-payment
   */
  async function verifyPayment({
    uid,
    razorpayOrderId,
    razorpayPaymentId,
    razorpaySignature,
  }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }

    const cleanOrderId = typeof razorpayOrderId === "string" ? razorpayOrderId.trim() : "";
    const cleanPaymentId = typeof razorpayPaymentId === "string" ? razorpayPaymentId.trim() : "";
    const cleanSignature = typeof razorpaySignature === "string" ? razorpaySignature.trim() : "";

    if (!cleanOrderId || !cleanPaymentId || !cleanSignature) {
      throw new PaymentHttpError(
        400,
        "MISSING_VERIFICATION_FIELDS",
        "razorpay_order_id, razorpay_payment_id, and razorpay_signature are all required."
      );
    }

    const { keySecret, client } = getClient();

    // 1. Fetch trusted server order record (never blindly trust client order ID)
    const trustedOrder = await store.getOrderRecord(uid, cleanOrderId);
    if (!trustedOrder) {
      throw new PaymentHttpError(
        404,
        "ORDER_NOT_FOUND",
        "Order not found for the authenticated user."
      );
    }
    if (trustedOrder.userId !== uid) {
      throw new PaymentHttpError(
        403,
        "ORDER_OWNERSHIP_MISMATCH",
        "Order does not belong to the authenticated user."
      );
    }

    // 2. Idempotent check if already verified
    if (trustedOrder.status === "VERIFIED") {
      if (trustedOrder.razorpayPaymentId === cleanPaymentId) {
        return {
          verified: true,
          alreadyProcessed: true,
          status: "VERIFIED",
          orderId: trustedOrder.razorpayOrderId,
          paymentId: cleanPaymentId,
          planType: trustedOrder.planType,
          amountInr: trustedOrder.amountInr,
          creditsAdded: trustedOrder.creditsAdded,
          message: "Payment already verified and plan is active.",
        };
      }
      throw new PaymentHttpError(
        409,
        "ORDER_ALREADY_PAID",
        "This order was already settled with a different payment ID."
      );
    }

    // 3. Constant-time HMAC-SHA256 verification using TRUSTED server order ID
    const signatureValid = verifyPaymentSignature(
      trustedOrder.razorpayOrderId,
      cleanPaymentId,
      cleanSignature,
      keySecret
    );
    if (!signatureValid) {
      await store.markOrderVerificationFailed(uid, trustedOrder.razorpayOrderId, {
        failureReason: "SIGNATURE_MISMATCH",
        attemptedPaymentId: cleanPaymentId,
      });
      throw new PaymentHttpError(
        400,
        "INVALID_SIGNATURE",
        "Payment signature verification failed."
      );
    }

    // 4. Confirm actual payment status directly with Razorpay Payments API
    const rzpPayment = await client.fetchPayment(cleanPaymentId);
    if (rzpPayment.order_id !== trustedOrder.razorpayOrderId) {
      throw new PaymentHttpError(
        400,
        "PAYMENT_ORDER_MISMATCH",
        "Payment does not correspond to the expected Razorpay order."
      );
    }
    if (
      rzpPayment.amount !== trustedOrder.amountPaise ||
      String(rzpPayment.currency || "").toUpperCase() !== trustedOrder.currency
    ) {
      throw new PaymentHttpError(
        400,
        "PAYMENT_AMOUNT_MISMATCH",
        "Confirmed payment amount or currency does not match the order."
      );
    }

    const providerStatus = String(rzpPayment.status || "").toLowerCase();

    if (providerStatus === "authorized" || providerStatus === "created") {
      await store.markOrderPending(uid, trustedOrder.razorpayOrderId, {
        razorpayPaymentId: cleanPaymentId,
        providerStatus,
      });
      return {
        verified: false,
        pending: true,
        status: "PENDING",
        orderId: trustedOrder.razorpayOrderId,
        paymentId: cleanPaymentId,
        planType: trustedOrder.planType,
        amountInr: trustedOrder.amountInr,
        creditsAdded: trustedOrder.creditsAdded,
        message: "Payment is authorized and awaiting capture confirmation. Check again shortly.",
      };
    }

    if (providerStatus !== "captured") {
      await store.markOrderFailed(uid, trustedOrder.razorpayOrderId, {
        razorpayPaymentId: cleanPaymentId,
        providerStatus,
        failureReason: rzpPayment.error_description || `PROVIDER_STATUS_${providerStatus.toUpperCase()}`,
      });
      throw new PaymentHttpError(
        400,
        "PAYMENT_NOT_CAPTURED",
        `Payment was not completed (status: ${providerStatus || "unknown"}).`
      );
    }

    // 5. Atomically mark order VERIFIED and grant entitlement (idempotent inside transaction)
    const activation = await store.markOrderVerifiedAndActivate({
      uid,
      orderId: trustedOrder.razorpayOrderId,
      paymentId: cleanPaymentId,
      providerStatus,
      nowMillis: nowMs(),
      thirtyDaysMs: THIRTY_DAYS_MS,
    });

    return {
      verified: true,
      alreadyProcessed: activation.alreadyProcessed,
      status: "VERIFIED",
      entitlementGrantStatus: activation.entitlementGrantStatus || "GRANTED",
      orderId: trustedOrder.razorpayOrderId,
      paymentId: cleanPaymentId,
      planType: trustedOrder.planType,
      amountInr: trustedOrder.amountInr,
      creditsAdded: trustedOrder.creditsAdded,
      subscriptionPlan: activation.subscriptionPlan,
      subscriptionStartedAtMillis: activation.subscriptionStartedAtMillis || 0,
      subscriptionExpiresAtMillis: activation.subscriptionExpiresAtMillis,
      paidQuotationCredits: activation.paidQuotationCredits,
      purchasedCreditsTotal:
        activation.purchasedCreditsTotal !== undefined
          ? activation.purchasedCreditsTotal
          : activation.paidQuotationCredits,
      purchasedCreditsConsumed: activation.purchasedCreditsConsumed || 0,
      message:
        trustedOrder.planType === PLAN_MONTHLY_PREMIUM
          ? "Monthly Premium Subscription activated for 30 days."
          : `+${trustedOrder.creditsAdded} Quotation credit(s) added to your account.`,
    };
  }

  /**
   * POST /api/razorpay-webhook
   */
  async function handleWebhook({ rawBody, signature, eventId }) {
    const webhookSecret = (config.razorpayWebhookSecret || "").trim();
    if (!webhookSecret) {
      throw new PaymentHttpError(
        503,
        "WEBHOOK_NOT_CONFIGURED",
        "Razorpay webhook secret is not configured."
      );
    }

    if (!verifyWebhookSignature(rawBody, signature, webhookSecret)) {
      throw new PaymentHttpError(400, "INVALID_WEBHOOK_SIGNATURE", "Webhook signature verification failed.");
    }

    let eventPayload;
    try {
      const bodyStr = Buffer.isBuffer(rawBody) ? rawBody.toString("utf8") : String(rawBody);
      eventPayload = JSON.parse(bodyStr);
    } catch (_) {
      throw new PaymentHttpError(400, "INVALID_WEBHOOK_JSON", "Malformed webhook JSON payload.");
    }

    // Process first, record second: if processing throws, Razorpay's retry of the event must run again.
    // A duplicate cannot grant twice because activation checks the order status in its transaction.
    const result = await processWebhookEvent(eventPayload);

    const dedupeKey =
      (typeof eventId === "string" && eventId.trim()) ||
      `${eventPayload.event || "unknown"}_${eventPayload.created_at || 0}`;

    const firstTime = await store.recordWebhookEventIfNew(dedupeKey, {
      event: eventPayload.event || "unknown",
      receivedAtMillis: nowMs(),
    });
    return firstTime ? result : { received: true, duplicate: true };
  }

  async function processWebhookEvent(eventPayload) {
    const eventName = String(eventPayload.event || "");
    const paymentEntity = eventPayload?.payload?.payment?.entity || null;
    const orderEntity = eventPayload?.payload?.order?.entity || null;
    const orderId = paymentEntity?.order_id || orderEntity?.id || "";
    const paymentId = paymentEntity?.id || "";

    if (!orderId) {
      return { received: true, ignored: true };
    }

    const ownerUid = await store.lookupOrderOwner(orderId);
    if (!ownerUid) {
      return { received: true, ignored: true };
    }

    if (eventName === "payment.captured" || eventName === "order.paid") {
      const trustedOrder = await store.getOrderRecord(ownerUid, orderId);
      if (
        trustedOrder &&
        (!paymentEntity ||
          (paymentEntity.amount === trustedOrder.amountPaise &&
            String(paymentEntity.currency || "").toUpperCase() === trustedOrder.currency))
      ) {
        await store.markOrderVerifiedAndActivate({
          uid: ownerUid,
          orderId,
          paymentId: paymentId || trustedOrder.razorpayPaymentId || "webhook_captured",
          providerStatus: "captured",
          nowMillis: nowMs(),
          thirtyDaysMs: THIRTY_DAYS_MS,
        });
      }
      return { received: true, processed: true, event: eventName };
    }

    if (eventName === "payment.failed") {
      await store.markOrderFailed(ownerUid, orderId, {
        razorpayPaymentId: paymentId,
        providerStatus: "failed",
        failureReason: paymentEntity?.error_description || "WEBHOOK_PAYMENT_FAILED",
      });
      return { received: true, processed: true, event: eventName };
    }

    return { received: true, ignored: true, event: eventName };
  }

  /**
   * GET /api/payment-status/:orderId
   * Safely reconciles interrupted or delayed Razorpay payments using server-to-server Razorpay Order Payments lookup.
   */
  async function getPaymentStatus({ uid, orderId }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }
    const cleanOrderId = typeof orderId === "string" ? orderId.trim() : "";
    if (!cleanOrderId) {
      throw new PaymentHttpError(400, "MISSING_ORDER_ID", "Razorpay order ID is required.");
    }

    const trustedOrder = await store.getOrderRecord(uid, cleanOrderId);
    if (!trustedOrder) {
      throw new PaymentHttpError(404, "ORDER_NOT_FOUND", "Order not found for the authenticated user.");
    }
    if (trustedOrder.userId !== uid) {
      throw new PaymentHttpError(403, "ORDER_OWNERSHIP_MISMATCH", "Order does not belong to the authenticated user.");
    }

    if (trustedOrder.status === "VERIFIED") {
      return {
        verified: true,
        alreadyProcessed: true,
        pending: false,
        status: "VERIFIED",
        orderId: trustedOrder.razorpayOrderId,
        paymentId: trustedOrder.razorpayPaymentId || "",
        planType: trustedOrder.planType,
        amountInr: trustedOrder.amountInr,
        creditsAdded: trustedOrder.creditsAdded,
        message: "Payment verified and plan is active.",
      };
    }

    // Reconcile CREATED / PENDING / FAILED order directly with Razorpay server-to-server API.
    // FAILED is re-checked because Razorpay checkout retries can capture a later payment on the same order.
    const { client } = getClient();
    if (typeof client.fetchOrderPayments === "function") {
      const payments = await client.fetchOrderPayments(trustedOrder.razorpayOrderId);
      const capturedPayment = payments.find(
        (p) =>
          p &&
          p.order_id === trustedOrder.razorpayOrderId &&
          p.amount === trustedOrder.amountPaise &&
          String(p.currency || "").toUpperCase() === trustedOrder.currency &&
          String(p.status || "").toLowerCase() === "captured"
      );
      if (capturedPayment && capturedPayment.id) {
        const activation = await store.markOrderVerifiedAndActivate({
          uid,
          orderId: trustedOrder.razorpayOrderId,
          paymentId: capturedPayment.id,
          providerStatus: "captured",
          nowMillis: nowMs(),
          thirtyDaysMs: THIRTY_DAYS_MS,
        });
        return {
          verified: true,
          alreadyProcessed: activation.alreadyProcessed,
          pending: false,
          status: "VERIFIED",
          entitlementGrantStatus: activation.entitlementGrantStatus || "GRANTED",
          orderId: trustedOrder.razorpayOrderId,
          paymentId: capturedPayment.id,
          planType: trustedOrder.planType,
          amountInr: trustedOrder.amountInr,
          creditsAdded: trustedOrder.creditsAdded,
          subscriptionPlan: activation.subscriptionPlan,
          subscriptionStartedAtMillis: activation.subscriptionStartedAtMillis || 0,
          subscriptionExpiresAtMillis: activation.subscriptionExpiresAtMillis,
          paidQuotationCredits: activation.paidQuotationCredits,
          purchasedCreditsTotal:
            activation.purchasedCreditsTotal !== undefined
              ? activation.purchasedCreditsTotal
              : activation.paidQuotationCredits,
          purchasedCreditsConsumed: activation.purchasedCreditsConsumed || 0,
          message:
            trustedOrder.planType === PLAN_MONTHLY_PREMIUM
              ? "Monthly Premium Subscription confirmed and activated for 30 days."
              : `+${trustedOrder.creditsAdded} Quotation credit(s) confirmed and added to your account.`,
        };
      }

      const authorizedPayment = payments.find(
        (p) =>
          p &&
          p.order_id === trustedOrder.razorpayOrderId &&
          (String(p.status || "").toLowerCase() === "authorized" ||
            String(p.status || "").toLowerCase() === "created")
      );
      if (authorizedPayment && authorizedPayment.id) {
        await store.markOrderPending(uid, trustedOrder.razorpayOrderId, {
          razorpayPaymentId: authorizedPayment.id,
          providerStatus: String(authorizedPayment.status || "authorized").toLowerCase(),
        });
        return {
          verified: false,
          pending: true,
          status: "PENDING",
          orderId: trustedOrder.razorpayOrderId,
          paymentId: authorizedPayment.id,
          planType: trustedOrder.planType,
          amountInr: trustedOrder.amountInr,
          creditsAdded: trustedOrder.creditsAdded,
          message: "Payment is authorized and awaiting capture confirmation. Check again shortly.",
        };
      }
    }

    if (trustedOrder.status === "FAILED") {
      return {
        verified: false,
        pending: false,
        status: "FAILED",
        orderId: trustedOrder.razorpayOrderId,
        paymentId: trustedOrder.razorpayPaymentId || "",
        planType: trustedOrder.planType,
        amountInr: trustedOrder.amountInr,
        creditsAdded: trustedOrder.creditsAdded,
        message: trustedOrder.lastVerificationError || "Payment failed or was cancelled.",
      };
    }

    return {
      verified: false,
      pending: true,
      status: trustedOrder.status || "PENDING",
      orderId: trustedOrder.razorpayOrderId,
      paymentId: trustedOrder.razorpayPaymentId || "",
      planType: trustedOrder.planType,
      amountInr: trustedOrder.amountInr,
      creditsAdded: trustedOrder.creditsAdded,
      message: "No captured payment found for this order yet.",
    };
  }

  return {
    createOrder,
    verifyPayment,
    handleWebhook,
    getPaymentStatus,
  };
}

module.exports = {
  MIN_AMOUNT_PAISE,
  THIRTY_DAYS_MS,
  PLAN_MONTHLY_PREMIUM,
  PLAN_PER_QUOTATION,
  PLAN_PRICING_PAISE,
  PaymentHttpError,
  resolveServerOrderSpec,
  generateUniqueReceipt,
  createRazorpayRestClient,
  createPaymentService,
};
