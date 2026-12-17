"use strict";

const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");
const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");

const { createPaymentService } = require("./src/paymentService");
const { createEntitlementService } = require("./src/entitlementService");
const { createFirestorePaymentStore } = require("./src/firestoreStore");
const { createAccountService } = require("./src/accountService");
const { createHttpHandler } = require("./src/httpRouter");

if (!admin.apps.length) {
  admin.initializeApp();
}

const DEFAULT_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-bizquote-1f2701de-e927-414e-ba9f-8cc50ceb2086";

const FUNCTION_REGION = (process.env.FUNCTION_REGION || "asia-south1").trim();

const razorpayKeySecretParam = defineSecret("RAZORPAY_KEY_SECRET");
const razorpayWebhookSecretParam = defineSecret("RAZORPAY_WEBHOOK_SECRET");

// Reuse Firestore client, store, services, and HTTP handler across warm Cloud Function invocations
// to avoid per-request initialization overhead.
let cachedHandler = null;
let cachedConfigSignature = "";

function getOrCreateCachedHandler() {
  const databaseId = process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID;
  const razorpayKeyId = (process.env.RAZORPAY_KEY_ID || "").trim();
  const razorpayKeySecret = razorpayKeySecretParam.value().trim();
  const razorpayWebhookSecret = razorpayWebhookSecretParam.value().trim();
  const signature = `${databaseId}|${razorpayKeyId}|${razorpayKeySecret.length}|${razorpayWebhookSecret.length}`;

  if (cachedHandler && cachedConfigSignature === signature) {
    return cachedHandler;
  }

  const db = getFirestore(admin.app(), databaseId);
  const store = createFirestorePaymentStore(db);
  const paymentService = createPaymentService({
    config: {
      razorpayKeyId,
      razorpayKeySecret,
      razorpayWebhookSecret,
    },
    store,
  });
  const entitlementService = createEntitlementService({ store });
  const auth = admin.auth();
  cachedHandler = createHttpHandler({
    paymentService,
    entitlementService,
    accountService: createAccountService({ store, deleteAuthUser: (uid) => auth.deleteUser(uid) }),
    verifyIdToken: (token) => auth.verifyIdToken(token),
  });
  cachedConfigSignature = signature;
  return cachedHandler;
}

exports.paymentApi = onRequest(
  {
    region: FUNCTION_REGION,
    invoker: "public",
    cors: true,
    secrets: [razorpayKeySecretParam, razorpayWebhookSecretParam],
  },
  async (req, res) => {
    const handler = getOrCreateCachedHandler();
    return handler(req, res);
  }
);
