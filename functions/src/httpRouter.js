"use strict";

const { PaymentHttpError } = require("./paymentService");

/**
 * Extracts and verifies Firebase ID token from `Authorization: Bearer <token>`.
 */
async function authenticateRequest(req, verifyIdToken) {
  const authHeader =
    (req.headers && (req.headers.authorization || req.headers.Authorization)) || "";
  if (typeof authHeader !== "string" || !authHeader.startsWith("Bearer ")) {
    throw new PaymentHttpError(401, "MISSING_AUTH_TOKEN", "Authorization Bearer token is required.");
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken) {
    throw new PaymentHttpError(401, "MISSING_AUTH_TOKEN", "Authorization Bearer token is empty.");
  }
  try {
    const decoded = await verifyIdToken(idToken);
    if (!decoded || !decoded.uid) {
      throw new Error("Decoded token missing uid");
    }
    return decoded;
  } catch (_) {
    throw new PaymentHttpError(401, "INVALID_AUTH_TOKEN", "Invalid or expired authentication token.");
  }
}

function safeDecodePathParam(rawSegment, paramLabel) {
  try {
    const decoded = decodeURIComponent(String(rawSegment || "")).trim();
    if (!decoded) {
      throw new PaymentHttpError(
        400,
        "INVALID_PATH_PARAMETER",
        `${paramLabel} path parameter is required.`
      );
    }
    return decoded;
  } catch (err) {
    if (err instanceof PaymentHttpError) {
      throw err;
    }
    throw new PaymentHttpError(
      400,
      "INVALID_PATH_PARAMETER",
      `Malformed URL encoding in ${paramLabel} path parameter.`
    );
  }
}

function sendJson(res, statusCode, body, startedAtMs = null, includeBodyTiming = false) {
  const durationMs = startedAtMs !== null ? Math.max(0, Date.now() - startedAtMs) : null;
  if (typeof res.set === "function") {
    res.set("Content-Type", "application/json; charset=utf-8");
    if (durationMs !== null) {
      res.set("X-Response-Time-Ms", String(durationMs));
    }
  }
  const finalBody =
    includeBodyTiming &&
    durationMs !== null &&
    body &&
    typeof body === "object" &&
    !Array.isArray(body) &&
    !body.error &&
    body.serverTimingMs === undefined
      ? { ...body, serverTimingMs: durationMs }
      : body;
  res.status(statusCode).json(finalBody);
}

function parseJsonBody(req) {
  if (req.body && typeof req.body === "object" && !Buffer.isBuffer(req.body)) {
    return req.body;
  }
  const raw =
    typeof req.body === "string"
      ? req.body
      : Buffer.isBuffer(req.body)
        ? req.body.toString("utf8")
        : Buffer.isBuffer(req.rawBody)
          ? req.rawBody.toString("utf8")
          : typeof req.rawBody === "string"
            ? req.rawBody
            : "";
  if (!raw.trim()) {
    return {};
  }
  try {
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === "object" ? parsed : {};
  } catch (_) {
    throw new PaymentHttpError(400, "INVALID_JSON_BODY", "Request body must be valid JSON.");
  }
}

/**
 * Framework-agnostic HTTP handler for Firebase Cloud Functions v2 `onRequest` and Vercel.
 * Supports:
 * - GET  /api/health
 * - GET  /api/entitlements
 * - POST /api/quotations
 * - POST /api/create-order
 * - POST /api/verify-payment
 * - POST /api/razorpay-webhook
 * - POST /api/account/delete
 */
function createHttpHandler({
  paymentService,
  entitlementService = null,
  accountService = null,
  verifyIdToken,
}) {
  return async function handleRequest(req, res) {
    const startedAtMs = Date.now();
    const method = String(req.method || "GET").toUpperCase();
    const rawPath = String(req.path || req.url || "/").split("?")[0];
    const normalizedPath =
      rawPath
        .replace(/^\/paymentApi(?=\/|$)/i, "")
        .replace(/^(\/api)+(?=\/|$)/i, "/api")
        .replace(/\/+$/, "") || "/";

    try {
      if (method === "OPTIONS") {
        if (typeof res.send === "function") {
          return res.status(204).send("");
        }
        return sendJson(res, 200, { ok: true }, startedAtMs);
      }

      if (method === "GET" && (normalizedPath === "/api/health" || normalizedPath === "/health")) {
        return sendJson(res, 200, { ok: true, service: "bizquote-razorpay-payments" }, startedAtMs);
      }

      if (
        method === "GET" &&
        (normalizedPath === "/api/entitlements" || normalizedPath === "/entitlements")
      ) {
        if (!entitlementService) {
          throw new PaymentHttpError(
            503,
            "ENTITLEMENT_SERVICE_UNAVAILABLE",
            "Entitlement service is not configured on this endpoint."
          );
        }
        const user = await authenticateRequest(req, verifyIdToken);
        const result = await entitlementService.getEntitlements({ uid: user.uid });
        return sendJson(res, 200, result);
      }

      if (
        method === "POST" &&
        (normalizedPath === "/api/quotations" || normalizedPath === "/quotations")
      ) {
        if (!entitlementService) {
          throw new PaymentHttpError(
            503,
            "ENTITLEMENT_SERVICE_UNAVAILABLE",
            "Entitlement service is not configured on this endpoint."
          );
        }
        const user = await authenticateRequest(req, verifyIdToken);
        const body = parseJsonBody(req);
        const payload = body && typeof body.quotation === "object" ? body.quotation : body;
        const headerKey =
          (req.headers && (req.headers["x-idempotency-key"] || req.headers["X-Idempotency-Key"])) ||
          "";
        const idempotencyKey = String(
          headerKey || body.idempotencyKey || payload?.idempotencyKey || ""
        ).trim();
        const result = await entitlementService.createAuthorizedQuotation({
          uid: user.uid,
          quotation: payload,
          idempotencyKey,
        });
        return sendJson(res, result.alreadyExisted ? 200 : 201, result);
      }

      if (
        method === "POST" &&
        (normalizedPath === "/api/account/delete" || normalizedPath === "/account/delete")
      ) {
        if (!accountService) {
          throw new PaymentHttpError(
            503,
            "ACCOUNT_SERVICE_UNAVAILABLE",
            "Account deletion is not configured on this endpoint."
          );
        }
        const user = await authenticateRequest(req, verifyIdToken);
        const body = parseJsonBody(req);
        const result = await accountService.deleteAccount({ uid: user.uid, confirm: body.confirm });
        return sendJson(res, 200, result, startedAtMs);
      }

      if (
        method === "POST" &&
        (normalizedPath === "/api/warranties" || normalizedPath === "/warranties")
      ) {
        if (!entitlementService || typeof entitlementService.createAuthorizedWarranty !== "function") {
          throw new PaymentHttpError(
            503,
            "ENTITLEMENT_SERVICE_UNAVAILABLE",
            "Warranty entitlement service is not configured on this endpoint."
          );
        }
        const user = await authenticateRequest(req, verifyIdToken);
        const body = parseJsonBody(req);
        const payload = body && typeof body.warranty === "object" ? body.warranty : body;
        const headerKey =
          (req.headers && (req.headers["x-idempotency-key"] || req.headers["X-Idempotency-Key"])) ||
          "";
        const idempotencyKey = String(headerKey || body.idempotencyKey || payload.idempotencyKey || "").trim();
        const result = await entitlementService.createAuthorizedWarranty({
          uid: user.uid,
          warranty: payload,
          idempotencyKey,
        });
        return sendJson(res, result.alreadyExisted ? 200 : 201, result);
      }

      const extractQueryParam = (name) => {
        if (req.query && typeof req.query[name] === "string" && req.query[name].trim()) {
          return req.query[name].trim();
        }
        const rawUrl = String(req.url || "");
        const qIndex = rawUrl.indexOf("?");
        if (qIndex >= 0) {
          try {
            const params = new URLSearchParams(rawUrl.slice(qIndex + 1));
            const val = params.get(name);
            if (val && val.trim()) return val.trim();
          } catch (_) {
            // Ignore malformed query string
          }
        }
        return "";
      };

      const warrantyItemMatch = normalizedPath.match(/^\/(?:api\/)?warranties\/([^/]+)$/);
      const isWarrantyCollectionPath =
        normalizedPath === "/api/warranties" || normalizedPath === "/warranties";
      const queryWarrantyId = isWarrantyCollectionPath
        ? extractQueryParam("id") || extractQueryParam("warrantyId")
        : "";

      if (method === "GET" && (warrantyItemMatch || queryWarrantyId)) {
        if (!entitlementService || typeof entitlementService.getAuthorizedWarranty !== "function") {
          throw new PaymentHttpError(
            503,
            "WARRANTY_READ_UNAVAILABLE",
            "Warranty read service is not configured on this endpoint."
          );
        }
        const user = await authenticateRequest(req, verifyIdToken);
        const warrantyId = warrantyItemMatch
          ? safeDecodePathParam(warrantyItemMatch[1], "warrantyId")
          : queryWarrantyId;
        const result = await entitlementService.getAuthorizedWarranty({
          uid: user.uid,
          warrantyId,
        });
        return sendJson(res, 200, result, startedAtMs);
      }

      if ((method === "PATCH" || method === "PUT") && (warrantyItemMatch || isWarrantyCollectionPath)) {
        if (!entitlementService || typeof entitlementService.updateAuthorizedWarranty !== "function") {
          throw new PaymentHttpError(
            503,
            "WARRANTY_UPDATE_UNAVAILABLE",
            "Warranty update service is not configured on this endpoint."
          );
        }
        const user = await authenticateRequest(req, verifyIdToken);
        const body = parseJsonBody(req);
        const payload = body && typeof body.warranty === "object" ? body.warranty : body;
        const warrantyId = warrantyItemMatch
          ? safeDecodePathParam(warrantyItemMatch[1], "warrantyId")
          : queryWarrantyId ||
            String((body && (body.warrantyId || body.id)) || (payload && payload.id) || "").trim();
        const result = await entitlementService.updateAuthorizedWarranty({
          uid: user.uid,
          warrantyId,
          updates: payload,
        });
        return sendJson(res, 200, result, startedAtMs);
      }

      if (
        method === "POST" &&
        (normalizedPath === "/api/create-order" || normalizedPath === "/create-order")
      ) {
        const user = await authenticateRequest(req, verifyIdToken);
        const body = parseJsonBody(req);
        const result = await paymentService.createOrder({
          uid: user.uid,
          planType: body.planType,
          quantity: body.quantity === undefined ? 1 : body.quantity,
          clientAmountPaise: body.amountPaise,
          checkoutRef: body.checkoutRef,
        });
        return sendJson(res, 200, result, startedAtMs, true);
      }

      if (
        method === "POST" &&
        (normalizedPath === "/api/verify-payment" || normalizedPath === "/verify-payment")
      ) {
        const user = await authenticateRequest(req, verifyIdToken);
        const body = parseJsonBody(req);
        const result = await paymentService.verifyPayment({
          uid: user.uid,
          razorpayOrderId: body.razorpay_order_id,
          razorpayPaymentId: body.razorpay_payment_id,
          razorpaySignature: body.razorpay_signature,
        });
        if (
          result &&
          result.verified &&
          !result.entitlement &&
          entitlementService &&
          typeof entitlementService.getEntitlements === "function"
        ) {
          try {
            result.entitlement = await entitlementService.getEntitlements({ uid: user.uid });
          } catch (_) {
            // Never fail a verified payment response if optional inline entitlement summary fails
          }
        }
        const statusCode = result.pending ? 202 : 200;
        return sendJson(res, statusCode, result, startedAtMs, true);
      }

      const paymentStatusMatch = normalizedPath.match(/^\/(?:api\/)?payment-status\/([^/]+)$/);
      if (method === "GET" && paymentStatusMatch) {
        if (typeof paymentService.getPaymentStatus !== "function") {
          throw new PaymentHttpError(
            503,
            "PAYMENT_STATUS_UNAVAILABLE",
            "Payment status reconciliation endpoint is not configured."
          );
        }
        const user = await authenticateRequest(req, verifyIdToken);
        const orderId = safeDecodePathParam(paymentStatusMatch[1], "orderId");
        const result = await paymentService.getPaymentStatus({
          uid: user.uid,
          orderId,
        });
        if (
          result &&
          result.verified &&
          !result.entitlement &&
          entitlementService &&
          typeof entitlementService.getEntitlements === "function"
        ) {
          try {
            result.entitlement = await entitlementService.getEntitlements({ uid: user.uid });
          } catch (_) {
            // Keep reconciliation response intact
          }
        }
        const statusCode = result.pending ? 202 : 200;
        return sendJson(res, statusCode, result, startedAtMs, true);
      }

      if (
        method === "POST" &&
        (normalizedPath === "/api/razorpay-webhook" || normalizedPath === "/razorpay-webhook")
      ) {
        const signature =
          (req.headers && (req.headers["x-razorpay-signature"] || req.headers["X-Razorpay-Signature"])) || "";
        const eventId =
          (req.headers && (req.headers["x-razorpay-event-id"] || req.headers["X-Razorpay-Event-id"])) || "";
        const rawBody = req.rawBody || (typeof req.body === "string" ? req.body : JSON.stringify(req.body || {}));
        const result = await paymentService.handleWebhook({
          rawBody,
          signature: String(signature),
          eventId: String(eventId),
        });
        return sendJson(res, 200, result, startedAtMs);
      }

      return sendJson(res, 404, {
        error: {
          code: "ROUTE_NOT_FOUND",
          message: `Unsupported endpoint: ${method} ${normalizedPath}`,
        },
      });
    } catch (err) {
      if (err instanceof PaymentHttpError) {
        return sendJson(res, err.status, {
          error: {
            code: err.code,
            message: err.message,
            ...(err.details ? { details: err.details } : {}),
          },
        });
      }
      // Never leak internal stack traces or secrets in HTTP error responses
      return sendJson(res, 500, {
        error: {
          code: "INTERNAL_SERVER_ERROR",
          message: "An unexpected payment processing error occurred.",
        },
      });
    }
  };
}

module.exports = {
  authenticateRequest,
  createHttpHandler,
};
