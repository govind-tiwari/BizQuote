"use strict";

const crypto = require("node:crypto");

const HEX_64_REGEX = /^[a-f0-9]{64}$/i;

/**
 * Generates Razorpay Standard Checkout expected signature:
 * HMAC_SHA256(order_id + "|" + razorpay_payment_id, RAZORPAY_KEY_SECRET)
 */
function computePaymentSignature(orderId, paymentId, keySecret) {
  if (!orderId || !paymentId || !keySecret) {
    throw new Error("Missing parameters for signature computation");
  }
  return crypto
    .createHmac("sha256", String(keySecret))
    .update(`${orderId}|${paymentId}`)
    .digest("hex");
}

/**
 * Constant-time comparison of two hex HMAC-SHA256 signatures.
 */
function safeCompareHexSignature(expectedHex, providedHex) {
  if (
    typeof expectedHex !== "string" ||
    typeof providedHex !== "string" ||
    !HEX_64_REGEX.test(expectedHex) ||
    !HEX_64_REGEX.test(providedHex.trim())
  ) {
    return false;
  }
  const expectedBuf = Buffer.from(expectedHex.toLowerCase(), "hex");
  const providedBuf = Buffer.from(providedHex.trim().toLowerCase(), "hex");
  if (expectedBuf.length !== providedBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(expectedBuf, providedBuf);
}

/**
 * Verifies a Razorpay Standard Checkout payment signature in constant time.
 */
function verifyPaymentSignature(orderId, paymentId, providedSignature, keySecret) {
  if (!orderId || !paymentId || !providedSignature || !keySecret) {
    return false;
  }
  const expected = computePaymentSignature(orderId, paymentId, keySecret);
  return safeCompareHexSignature(expected, providedSignature);
}

/**
 * Verifies a Razorpay webhook X-Razorpay-Signature header against raw body bytes in constant time.
 */
function verifyWebhookSignature(rawBody, providedSignature, webhookSecret) {
  if (
    (typeof rawBody !== "string" && !Buffer.isBuffer(rawBody)) ||
    !providedSignature ||
    !webhookSecret
  ) {
    return false;
  }
  const expected = crypto
    .createHmac("sha256", String(webhookSecret))
    .update(rawBody)
    .digest("hex");
  return safeCompareHexSignature(expected, providedSignature);
}

/**
 * Constructs an HTTP Basic Auth header for Razorpay server-side REST calls.
 */
function buildBasicAuthHeader(keyId, keySecret) {
  const credentials = Buffer.from(`${keyId}:${keySecret}`, "utf8").toString("base64");
  return `Basic ${credentials}`;
}

module.exports = {
  computePaymentSignature,
  safeCompareHexSignature,
  verifyPaymentSignature,
  verifyWebhookSignature,
  buildBasicAuthHeader,
};
