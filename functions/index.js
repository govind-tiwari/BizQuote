"use strict";

const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");

const { createPaymentService, PLAN_MONTHLY_PREMIUM } = require("./src/paymentService");
const { createHttpHandler } = require("./src/httpRouter");

if (!admin.apps.length) {
  admin.initializeApp();
}

const DEFAULT_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-bizquote-1f2701de-e927-414e-ba9f-8cc50ceb2086";

const razorpayKeySecretParam = defineSecret("RAZORPAY_KEY_SECRET");
const razorpayWebhookSecretParam = defineSecret("RAZORPAY_WEBHOOK_SECRET");

/**
 * Firestore Admin persistence adapter targeting the named BizQuote database.
 */
function createFirestorePaymentStore(db) {
  return {
    async createOrderRecord(uid, orderId, orderData) {
      const paymentRef = db.collection("users").doc(uid).collection("payments").doc(orderId);
      const lookupRef = db.collection("payment_orders").doc(orderId);
      const batch = db.batch();
      batch.set(paymentRef, {
        ...orderData,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      batch.set(lookupRef, {
        userId: uid,
        razorpayOrderId: orderId,
        createdAt: FieldValue.serverTimestamp(),
      });
      await batch.commit();
    },

    async getOrderRecord(uid, orderId) {
      const snap = await db.collection("users").doc(uid).collection("payments").doc(orderId).get();
      return snap.exists ? snap.data() : null;
    },

    async lookupOrderOwner(orderId) {
      const snap = await db.collection("payment_orders").doc(orderId).get();
      return snap.exists ? snap.data().userId : null;
    },

    async markOrderVerificationFailed(uid, orderId, details) {
      const paymentRef = db.collection("users").doc(uid).collection("payments").doc(orderId);
      await paymentRef.set(
        {
          lastVerificationError: String(details.failureReason || "VERIFICATION_FAILED").slice(0, 120),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    },

    async markOrderPending(uid, orderId, details) {
      const paymentRef = db.collection("users").doc(uid).collection("payments").doc(orderId);
      await paymentRef.set(
        {
          status: "PENDING",
          razorpayPaymentId: String(details.razorpayPaymentId || "").slice(0, 80),
          providerStatus: String(details.providerStatus || "authorized").slice(0, 40),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    },

    async markOrderFailed(uid, orderId, details) {
      const paymentRef = db.collection("users").doc(uid).collection("payments").doc(orderId);
      await db.runTransaction(async (tx) => {
        const snap = await tx.get(paymentRef);
        if (!snap.exists || snap.data().status === "VERIFIED") {
          return;
        }
        tx.update(paymentRef, {
          status: "FAILED",
          razorpayPaymentId: String(details.razorpayPaymentId || snap.data().razorpayPaymentId || "").slice(0, 80),
          providerStatus: String(details.providerStatus || "failed").slice(0, 40),
          lastVerificationError: String(details.failureReason || "PAYMENT_FAILED").slice(0, 120),
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
    },

    async markOrderVerifiedAndActivate({
      uid,
      orderId,
      paymentId,
      providerStatus,
      nowMillis,
      thirtyDaysMs,
    }) {
      const paymentRef = db.collection("users").doc(uid).collection("payments").doc(orderId);
      const userRef = db.collection("users").doc(uid);

      return db.runTransaction(async (tx) => {
        const [paySnap, userSnap] = await Promise.all([tx.get(paymentRef), tx.get(userRef)]);
        if (!paySnap.exists) {
          throw new Error("Order missing inside transaction");
        }
        const order = paySnap.data();
        const userData = userSnap.exists ? userSnap.data() : {};

        if (order.status === "VERIFIED") {
          return {
            alreadyProcessed: true,
            subscriptionPlan: userData.subscriptionPlan || "FREE",
            subscriptionExpiresAtMillis: userData.subscriptionExpiresAtMillis || 0,
            paidQuotationCredits: userData.paidQuotationCredits || 0,
          };
        }

        const isMonthly = order.planType === PLAN_MONTHLY_PREMIUM;
        const existingExpires = Number(userData.subscriptionExpiresAtMillis || 0);
        const existingCredits = Number(userData.paidQuotationCredits || 0);
        const existingMonthlyActive =
          String(userData.subscriptionPlan || "").toUpperCase() === PLAN_MONTHLY_PREMIUM &&
          existingExpires > nowMillis;

        const nextPlan =
          isMonthly || existingMonthlyActive ? PLAN_MONTHLY_PREMIUM : "PER_QUOTATION";
        const nextExpires = isMonthly
          ? Math.max(nowMillis, existingExpires) + thirtyDaysMs
          : existingExpires;
        const nextCredits = Math.max(0, existingCredits + Number(order.creditsAdded || 0));

        tx.update(paymentRef, {
          status: "VERIFIED",
          razorpayPaymentId: String(paymentId).slice(0, 80),
          providerStatus: String(providerStatus || "captured").slice(0, 40),
          verifiedAtMillis: nowMillis,
          updatedAt: FieldValue.serverTimestamp(),
        });

        const subFields = {
          subscriptionPlan: nextPlan,
          subscriptionExpiresAtMillis: nextExpires,
          paidQuotationCredits: nextCredits,
          updatedAt: FieldValue.serverTimestamp(),
        };

        if (userSnap.exists) {
          tx.update(userRef, subFields);
        } else {
          tx.set(userRef, {
            userId: uid,
            businessName: "My Business",
            quotePrefix: "QT-",
            currencySymbol: "₹",
            ...subFields,
            createdAt: FieldValue.serverTimestamp(),
          });
        }

        return {
          alreadyProcessed: false,
          subscriptionPlan: nextPlan,
          subscriptionExpiresAtMillis: nextExpires,
          paidQuotationCredits: nextCredits,
        };
      });
    },

    async recordWebhookEventIfNew(eventId, metadata) {
      const eventRef = db.collection("razorpay_webhook_events").doc(eventId.replace(/[^a-zA-Z0-9_.-]/g, "_").slice(0, 128));
      try {
        await eventRef.create({
          ...metadata,
          createdAt: FieldValue.serverTimestamp(),
        });
        return true;
      } catch (err) {
        // Code 6 = ALREADY_EXISTS in Firestore gRPC status
        if (err && (err.code === 6 || String(err.message || "").includes("ALREADY_EXISTS"))) {
          return false;
        }
        throw err;
      }
    },
  };
}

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
    const handler = createHttpHandler({
      paymentService,
      verifyIdToken: (token) => admin.auth().verifyIdToken(token),
    });
    return handler(req, res);
  }
);
