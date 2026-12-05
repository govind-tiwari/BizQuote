"use strict";

const { FieldValue } = require("firebase-admin/firestore");
const { PLAN_MONTHLY_PREMIUM, PLAN_PER_QUOTATION } = require("./paymentService");
const {
  FREE_MONTHLY_QUOTA,
  ENTITLEMENT_TYPE_PREMIUM,
  ENTITLEMENT_TYPE_FREE,
  ENTITLEMENT_TYPE_CREDIT,
} = require("./entitlementService");

/**
 * Firestore Admin persistence adapter targeting the named BizQuote database.
 * Handles:
 * - Payment order records & payment_orders lookup
 * - Razorpay webhook idempotency deduplication
 * - Transactional entitlement grants (Premium membership + non-expiring credit grants)
 * - Transactional quotation creation with atomic quota consumption & usage history
 */
function createFirestorePaymentStore(db) {
  return {
    async createOrderRecord(uid, orderId, orderData) {
      const paymentRef = db.collection("users").doc(uid).collection("payments").doc(orderId);
      const lookupRef = db.collection("payment_orders").doc(orderId);
      const batch = db.batch();
      batch.set(paymentRef, {
        ...orderData,
        entitlementGrantStatus: "PENDING",
        entitlementGrantedAtMillis: 0,
        membershipStartsAtMillis: 0,
        membershipExpiresAtMillis: 0,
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
          entitlementGrantStatus: "PENDING",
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
          entitlementGrantStatus: "FAILED",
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
      const creditGrantRef = db.collection("users").doc(uid).collection("credit_grants").doc(orderId);

      return db.runTransaction(async (tx) => {
        const [paySnap, userSnap] = await Promise.all([tx.get(paymentRef), tx.get(userRef)]);
        if (!paySnap.exists) {
          throw new Error("Order missing inside transaction");
        }
        const order = paySnap.data();
        const userData = userSnap.exists ? userSnap.data() : {};

        if (order.status === "VERIFIED") {
          const existingRemaining = Math.max(0, Number(userData.paidQuotationCredits || 0));
          const existingConsumed = Math.max(0, Number(userData.purchasedCreditsConsumed || 0));
          const existingTotal = Math.max(
            existingRemaining + existingConsumed,
            Number(userData.purchasedCreditsTotal || 0)
          );
          return {
            alreadyProcessed: true,
            subscriptionPlan: userData.subscriptionPlan || "FREE",
            subscriptionStartedAtMillis: Number(userData.subscriptionStartedAtMillis || 0),
            subscriptionExpiresAtMillis: Number(userData.subscriptionExpiresAtMillis || 0),
            paidQuotationCredits: existingRemaining,
            purchasedCreditsTotal: existingTotal,
            purchasedCreditsConsumed: existingConsumed,
            entitlementGrantStatus: "GRANTED",
          };
        }

        const isMonthly = order.planType === PLAN_MONTHLY_PREMIUM;
        const existingStarted = Number(userData.subscriptionStartedAtMillis || 0);
        const existingExpires = Number(userData.subscriptionExpiresAtMillis || 0);
        const existingCredits = Math.max(0, Number(userData.paidQuotationCredits || 0));
        const existingConsumed = Math.max(0, Number(userData.purchasedCreditsConsumed || 0));
        const existingTotal = Math.max(
          existingCredits + existingConsumed,
          Number(userData.purchasedCreditsTotal || 0)
        );
        const existingMonthlyActive =
          String(userData.subscriptionPlan || "").toUpperCase() === PLAN_MONTHLY_PREMIUM &&
          existingExpires > nowMillis;

        const nextPlan =
          isMonthly || existingMonthlyActive ? PLAN_MONTHLY_PREMIUM : PLAN_PER_QUOTATION;
        const nextStarted = isMonthly
          ? existingMonthlyActive && existingStarted > 0
            ? existingStarted
            : nowMillis
          : existingStarted;
        const nextExpires = isMonthly
          ? Math.max(nowMillis, existingExpires) + thirtyDaysMs
          : existingExpires;

        const creditsAdded = Math.max(0, Number(order.creditsAdded || 0));
        const nextCredits = existingCredits + creditsAdded;
        const nextCreditsTotal = existingTotal + creditsAdded;

        tx.update(paymentRef, {
          status: "VERIFIED",
          entitlementGrantStatus: "GRANTED",
          entitlementGrantedAtMillis: nowMillis,
          membershipStartsAtMillis: isMonthly ? nextStarted : 0,
          membershipExpiresAtMillis: isMonthly ? nextExpires : 0,
          razorpayPaymentId: String(paymentId).slice(0, 80),
          providerStatus: String(providerStatus || "captured").slice(0, 40),
          verifiedAtMillis: nowMillis,
          updatedAt: FieldValue.serverTimestamp(),
        });

        if (!isMonthly && creditsAdded > 0) {
          tx.set(creditGrantRef, {
            userId: uid,
            orderId,
            razorpayPaymentId: String(paymentId).slice(0, 80),
            planType: order.planType || PLAN_PER_QUOTATION,
            creditsPurchased: creditsAdded,
            creditsConsumed: 0,
            creditsRemaining: creditsAdded,
            amountPaise: Number(order.amountPaise || 0),
            amountInr: Number(order.amountInr || 0),
            expiresAtMillis: 0, // Purchased credits never expire
            purchasedAtMillis: nowMillis,
            createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp(),
          });
        }

        const subFields = {
          subscriptionPlan: nextPlan,
          subscriptionStartedAtMillis: nextStarted,
          subscriptionExpiresAtMillis: nextExpires,
          paidQuotationCredits: nextCredits,
          purchasedCreditsTotal: nextCreditsTotal,
          purchasedCreditsConsumed: existingConsumed,
          entitlementUpdatedAtMillis: nowMillis,
          updatedAt: FieldValue.serverTimestamp(),
        };

        if (userSnap.exists) {
          tx.update(userRef, subFields);
        } else {
          tx.set(userRef, {
            userId: uid,
            businessName: "My Business",
            quotePrefix: "QT-",
            currency: "INR",
            currencySymbol: "₹",
            ...subFields,
            createdAt: FieldValue.serverTimestamp(),
          });
        }

        return {
          alreadyProcessed: false,
          subscriptionPlan: nextPlan,
          subscriptionStartedAtMillis: nextStarted,
          subscriptionExpiresAtMillis: nextExpires,
          paidQuotationCredits: nextCredits,
          purchasedCreditsTotal: nextCreditsTotal,
          purchasedCreditsConsumed: existingConsumed,
          entitlementGrantStatus: "GRANTED",
        };
      });
    },

    async getEntitlementState(uid, periodId) {
      const userRef = db.collection("users").doc(uid);
      const usageRef = userRef.collection("monthly_usage").doc(periodId);
      const [userSnap, usageSnap] = await Promise.all([userRef.get(), usageRef.get()]);
      return {
        userData: userSnap.exists ? userSnap.data() : {},
        monthlyUsage: usageSnap.exists ? usageSnap.data() : null,
      };
    },

    async consumeEntitlementAndCreateQuotation({
      uid,
      quotationData,
      period,
      nowMillis,
      freeQuotaLimit = FREE_MONTHLY_QUOTA,
    }) {
      const userRef = db.collection("users").doc(uid);
      const usageRef = userRef.collection("monthly_usage").doc(period.periodId);
      const quotationsCol = userRef.collection("quotations");
      const creditGrantsCol = userRef.collection("credit_grants");
      const usageHistoryCol = userRef.collection("usage_history");

      return db.runTransaction(async (tx) => {
        const [userSnap, usageSnap] = await Promise.all([tx.get(userRef), tx.get(usageRef)]);
        const userData = userSnap.exists ? userSnap.data() : {};
        const usageData = usageSnap.exists ? usageSnap.data() : {};

        const subscriptionPlan = String(userData.subscriptionPlan || "FREE").toUpperCase();
        const subscriptionExpiresAtMillis = Number(userData.subscriptionExpiresAtMillis || 0);
        const isPremiumActive =
          subscriptionPlan === PLAN_MONTHLY_PREMIUM && subscriptionExpiresAtMillis > nowMillis;

        const currentFreeUsed = Math.max(0, Math.floor(Number(usageData.freeUsed || 0)));
        const currentTotalInPeriod = Math.max(
          currentFreeUsed,
          Math.floor(Number(usageData.totalCreatedInPeriod || 0))
        );
        const currentPremiumInPeriod = Math.max(
          0,
          Math.floor(Number(usageData.premiumCreatedInPeriod || 0))
        );
        const currentCreditInPeriod = Math.max(
          0,
          Math.floor(Number(usageData.creditCreatedInPeriod || 0))
        );

        const existingCredits = Math.max(0, Math.floor(Number(userData.paidQuotationCredits || 0)));
        const existingConsumed = Math.max(
          0,
          Math.floor(Number(userData.purchasedCreditsConsumed || 0))
        );
        const existingTotal = Math.max(
          existingCredits + existingConsumed,
          Math.floor(Number(userData.purchasedCreditsTotal || 0))
        );

        let entitlementTypeUsed = null;
        if (isPremiumActive) {
          entitlementTypeUsed = ENTITLEMENT_TYPE_PREMIUM;
        } else if (currentFreeUsed < freeQuotaLimit) {
          entitlementTypeUsed = ENTITLEMENT_TYPE_FREE;
        } else if (existingCredits > 0) {
          entitlementTypeUsed = ENTITLEMENT_TYPE_CREDIT;
        } else {
          return {
            allowed: false,
            userData,
            monthlyUsage: usageSnap.exists
              ? usageData
              : {
                  userId: uid,
                  periodId: period.periodId,
                  timezone: period.timezone,
                  periodStartMillis: period.periodStartMillis,
                  periodEndMillis: period.periodEndMillis,
                  freeAllowance: freeQuotaLimit,
                  freeUsed: currentFreeUsed,
                  freeRemaining: Math.max(0, freeQuotaLimit - currentFreeUsed),
                  totalCreatedInPeriod: currentTotalInPeriod,
                  premiumCreatedInPeriod: currentPremiumInPeriod,
                  creditCreatedInPeriod: currentCreditInPeriod,
                },
          };
        }

        // If consuming a purchased credit, also decrement the oldest active credit grant (FIFO)
        let consumedGrantOrderId = "";
        let targetGrantRef = null;
        let targetGrantData = null;
        if (entitlementTypeUsed === ENTITLEMENT_TYPE_CREDIT) {
          const grantsSnap = await tx.get(creditGrantsCol.where("creditsRemaining", ">", 0));
          if (!grantsSnap.empty) {
            const sortedDocs = grantsSnap.docs.slice().sort((a, b) => {
              const ta = Number(a.data().purchasedAtMillis || 0);
              const tb = Number(b.data().purchasedAtMillis || 0);
              return ta - tb;
            });
            targetGrantRef = sortedDocs[0].ref;
            targetGrantData = sortedDocs[0].data();
            consumedGrantOrderId = String(targetGrantData.orderId || sortedDocs[0].id);
          }
        }

        const nextFreeUsed =
          entitlementTypeUsed === ENTITLEMENT_TYPE_FREE ? currentFreeUsed + 1 : currentFreeUsed;
        const nextFreeRemaining = Math.max(0, freeQuotaLimit - nextFreeUsed);
        const nextTotalInPeriod = currentTotalInPeriod + 1;
        const nextPremiumInPeriod =
          entitlementTypeUsed === ENTITLEMENT_TYPE_PREMIUM
            ? currentPremiumInPeriod + 1
            : currentPremiumInPeriod;
        const nextCreditInPeriod =
          entitlementTypeUsed === ENTITLEMENT_TYPE_CREDIT
            ? currentCreditInPeriod + 1
            : currentCreditInPeriod;

        const nextMonthlyUsage = {
          userId: uid,
          periodId: period.periodId,
          timezone: period.timezone,
          periodStartMillis: period.periodStartMillis,
          periodEndMillis: period.periodEndMillis,
          freeAllowance: freeQuotaLimit,
          freeUsed: nextFreeUsed,
          freeRemaining: nextFreeRemaining,
          totalCreatedInPeriod: nextTotalInPeriod,
          premiumCreatedInPeriod: nextPremiumInPeriod,
          creditCreatedInPeriod: nextCreditInPeriod,
          updatedAt: FieldValue.serverTimestamp(),
        };
        if (!usageSnap.exists) {
          nextMonthlyUsage.createdAt = FieldValue.serverTimestamp();
        }
        tx.set(usageRef, nextMonthlyUsage, { merge: true });

        let updatedUserData = { ...userData };
        if (entitlementTypeUsed === ENTITLEMENT_TYPE_CREDIT) {
          const nextCredits = Math.max(0, existingCredits - 1);
          const nextConsumed = existingConsumed + 1;
          const userUpdate = {
            paidQuotationCredits: nextCredits,
            purchasedCreditsTotal: existingTotal,
            purchasedCreditsConsumed: nextConsumed,
            entitlementUpdatedAtMillis: nowMillis,
            updatedAt: FieldValue.serverTimestamp(),
          };
          if (userSnap.exists) {
            tx.update(userRef, userUpdate);
          } else {
            tx.set(userRef, {
              userId: uid,
              businessName: "My Business",
              quotePrefix: "QT-",
              currency: "INR",
              currencySymbol: "₹",
              subscriptionPlan: "FREE",
              subscriptionStartedAtMillis: 0,
              subscriptionExpiresAtMillis: 0,
              ...userUpdate,
              createdAt: FieldValue.serverTimestamp(),
            });
          }
          updatedUserData = {
            ...updatedUserData,
            paidQuotationCredits: nextCredits,
            purchasedCreditsTotal: existingTotal,
            purchasedCreditsConsumed: nextConsumed,
            entitlementUpdatedAtMillis: nowMillis,
          };

          if (targetGrantRef && targetGrantData) {
            const grantRemaining = Math.max(0, Number(targetGrantData.creditsRemaining || 0) - 1);
            const grantConsumed = Math.max(0, Number(targetGrantData.creditsConsumed || 0) + 1);
            tx.update(targetGrantRef, {
              creditsRemaining: grantRemaining,
              creditsConsumed: grantConsumed,
              updatedAt: FieldValue.serverTimestamp(),
            });
          }
        }

        const quotationRef = quotationsCol.doc();
        const quotationDoc = {
          ...quotationData,
          currency: "INR",
          userId: uid,
          entitlementType: entitlementTypeUsed,
          entitlementPeriodId: period.periodId,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        };
        tx.set(quotationRef, quotationDoc);

        const usageHistoryRef = usageHistoryCol.doc();
        tx.set(usageHistoryRef, {
          userId: uid,
          quotationId: quotationRef.id,
          quoteNumber: quotationData.quoteNumber,
          entitlementType: entitlementTypeUsed,
          periodId: period.periodId,
          creditGrantOrderId: consumedGrantOrderId,
          consumedAtMillis: nowMillis,
          createdAt: FieldValue.serverTimestamp(),
        });

        return {
          allowed: true,
          entitlementTypeUsed,
          quotation: {
            ...quotationData,
            currency: "INR",
            id: quotationRef.id,
            userId: uid,
            entitlementType: entitlementTypeUsed,
            entitlementPeriodId: period.periodId,
            createdAtMillis: nowMillis,
          },
          userData: updatedUserData,
          monthlyUsage: {
            ...nextMonthlyUsage,
            freeUsed: nextFreeUsed,
            freeRemaining: nextFreeRemaining,
            totalCreatedInPeriod: nextTotalInPeriod,
            premiumCreatedInPeriod: nextPremiumInPeriod,
            creditCreatedInPeriod: nextCreditInPeriod,
          },
        };
      });
    },

    async recordWebhookEventIfNew(eventId, metadata) {
      const eventRef = db
        .collection("razorpay_webhook_events")
        .doc(eventId.replace(/[^a-zA-Z0-9_.-]/g, "_").slice(0, 128));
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

module.exports = {
  createFirestorePaymentStore,
};
