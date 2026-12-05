"use strict";

const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");
const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");

const { createPaymentService } = require("./src/paymentService");
const { createEntitlementService } = require("./src/entitlementService");
const { createFirestorePaymentStore } = require("./src/firestoreStore");
const { createHttpHandler } = require("./src/httpRouter");

if (!admin.apps.length) {
  admin.initializeApp();
}

const DEFAULT_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-bizquote-1f2701de-e927-414e-ba9f-8cc50ceb2086";

const razorpayKeySecretParam = defineSecret("RAZORPAY_KEY_SECRET");
const razorpayWebhookSecretParam = defineSecret("RAZORPAY_WEBHOOK_SECRET");

exports.paymentApi = onRequest(
  {
    region: "us-central1",
    invoker: "public",
    cors: true,
    secrets: [razorpayKeySecretParam, razorpayWebhookSecretParam],
  },
  async (req, res) => {
    const databaseId = process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID;
    const db = getFirestore(admin.app(), databaseId);
    const store = createFirestorePaymentStore(db);
    const paymentService = createPaymentService({
      config: {
        razorpayKeyId: (process.env.RAZORPAY_KEY_ID || "").trim(),
        razorpayKeySecret: razorpayKeySecretParam.value().trim(),
        razorpayWebhookSecret: razorpayWebhookSecretParam.value().trim(),
      },
      store,
    });
    const entitlementService = createEntitlementService({ store });
    const handler = createHttpHandler({
      paymentService,
      entitlementService,
      verifyIdToken: (token) => admin.auth().verifyIdToken(token),
    });
    return handler(req, res);
  }
);
