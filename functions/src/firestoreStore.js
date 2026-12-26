"use strict";

const { FieldValue } = require("firebase-admin/firestore");
const { PLAN_MONTHLY_PREMIUM, PLAN_PER_QUOTATION, PaymentHttpError } = require("./paymentService");
const {
  FREE_MONTHLY_QUOTA,
  FREE_MONTHLY_WARRANTY_QUOTA,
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
 * - Account deletion (payment records are kept)
 */
function createFirestorePaymentStore(db) {
  // An ID token stays valid for up to an hour after its account is deleted.
  async function assertAccountActive(uid) {
    if ((await db.collection("deleted_accounts").doc(uid).get()).exists) {
      throw new PaymentHttpError(409, "ACCOUNT_DELETED", "This account is deleted. Please sign in again.");
    }
  }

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

    async findReusableOrderByCheckoutRef(
      uid,
      checkoutRef,
      { planType, quantity, amountPaise, minCreatedAtMillis }
    ) {
      if (!checkoutRef) return null;
      const snap = await db
        .collection("users")
        .doc(uid)
        .collection("payments")
        .where("checkoutRef", "==", checkoutRef)
        .limit(5)
        .get();
      if (snap.empty) return null;
      for (const doc of snap.docs) {
        const data = doc.data();
        if (
          data &&
          data.status === "CREATED" &&
          data.planType === planType &&
          Number(data.quantity || 1) === quantity &&
          Number(data.amountPaise || 0) === amountPaise &&
          Number(data.createdAtMillis || 0) >= minCreatedAtMillis
        ) {
          return data;
        }
      }
      return null;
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
      // Transactional so a concurrent webhook's VERIFIED is never downgraded (which would allow a second grant).
      await db.runTransaction(async (tx) => {
        const snap = await tx.get(paymentRef);
        if (!snap.exists || snap.data().status === "VERIFIED") {
          return;
        }
        tx.update(paymentRef, {
          status: "PENDING",
          entitlementGrantStatus: "PENDING",
          razorpayPaymentId: String(details.razorpayPaymentId || "").slice(0, 80),
          providerStatus: String(details.providerStatus || "authorized").slice(0, 40),
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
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
      const deletedAccountRef = db.collection("deleted_accounts").doc(uid);

      return db.runTransaction(async (tx) => {
        const [paySnap, userSnap, deletedAccountSnap] = await Promise.all([
          tx.get(paymentRef),
          tx.get(userRef),
          tx.get(deletedAccountRef),
        ]);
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
            entitlementGrantStatus: order.entitlementGrantStatus || "GRANTED",
          };
        }

        // Deleted or deleting account: keep the payment record, but do not grant or recreate a profile.
        if (deletedAccountSnap.exists) {
          tx.update(paymentRef, {
            status: "VERIFIED",
            entitlementGrantStatus: "ACCOUNT_DELETED",
            razorpayPaymentId: String(paymentId).slice(0, 80),
            providerStatus: String(providerStatus || "captured").slice(0, 40),
            verifiedAtMillis: nowMillis,
            updatedAt: FieldValue.serverTimestamp(),
          });
          return {
            alreadyProcessed: false,
            subscriptionPlan: "FREE",
            subscriptionStartedAtMillis: 0,
            subscriptionExpiresAtMillis: 0,
            paidQuotationCredits: 0,
            purchasedCreditsTotal: 0,
            purchasedCreditsConsumed: 0,
            entitlementGrantStatus: "ACCOUNT_DELETED",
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
      const warrantyUsageRef = userRef.collection("warranty_monthly_usage").doc(periodId);
      const [userSnap, usageSnap, warrantyUsageSnap] = await Promise.all([
        userRef.get(),
        usageRef.get(),
        warrantyUsageRef.get(),
      ]);
      return {
        userData: userSnap.exists ? userSnap.data() : {},
        monthlyUsage: usageSnap.exists ? usageSnap.data() : null,
        warrantyMonthlyUsage: warrantyUsageSnap.exists ? warrantyUsageSnap.data() : null,
      };
    },

    async consumeEntitlementAndCreateQuotation({
      uid,
      quotationData,
      period,
      nowMillis,
      freeQuotaLimit = FREE_MONTHLY_QUOTA,
      idempotencyKey = "",
    }) {
      const userRef = db.collection("users").doc(uid);
      const usageRef = userRef.collection("monthly_usage").doc(period.periodId);
      const warrantyUsageRef = userRef.collection("warranty_monthly_usage").doc(period.periodId);
      const quotationsCol = userRef.collection("quotations");
      const quotationSummariesCol = userRef.collection("quotation_summaries");
      const dashboardStatsRef = userRef.collection("dashboard_stats").doc("current");
      const creditGrantsCol = userRef.collection("credit_grants");
      const usageHistoryCol = userRef.collection("usage_history");
      const cleanKey = String(idempotencyKey || "")
        .trim()
        .replace(/[^a-zA-Z0-9_-]/g, "")
        .slice(0, 80);
      const idempotencyRef = cleanKey ? usageHistoryCol.doc(cleanKey) : null;
      const deletedAccountRef = db.collection("deleted_accounts").doc(uid);

      return db.runTransaction(async (tx) => {
        const reads = [
          tx.get(userRef),
          tx.get(usageRef),
          tx.get(warrantyUsageRef),
          tx.get(deletedAccountRef),
          tx.get(dashboardStatsRef),
        ];
        if (idempotencyRef) {
          reads.push(tx.get(idempotencyRef));
        }
        const [
          userSnap,
          usageSnap,
          warrantyUsageSnap,
          deletedAccountSnap,
          dashboardStatsSnap,
          idempotencySnap,
        ] = await Promise.all(reads);
        if (deletedAccountSnap.exists) {
          throw new PaymentHttpError(409, "ACCOUNT_DELETED", "This account is deleted. Please sign in again.");
        }
        const userData = userSnap.exists ? userSnap.data() : {};
        const usageData = usageSnap.exists ? usageSnap.data() : {};
        const warrantyUsageData = warrantyUsageSnap.exists ? warrantyUsageSnap.data() : null;
        const prevStats = dashboardStatsSnap && dashboardStatsSnap.exists ? dashboardStatsSnap.data() || {} : {};

        // Idempotency guard: this submit key was already committed, so return that quotation without using quota
        if (idempotencySnap && idempotencySnap.exists) {
          const hist = idempotencySnap.data() || {};
          const existingQuotationId = String(hist.quotationId || "");
          const existingSnap = existingQuotationId
            ? await tx.get(quotationsCol.doc(existingQuotationId))
            : null;
          const { createdAt, updatedAt, ...existingQuotation } =
            existingSnap && existingSnap.exists ? existingSnap.data() : quotationData;
          const entitlementType = String(hist.entitlementType || ENTITLEMENT_TYPE_FREE);
          return {
            allowed: true,
            alreadyExisted: true,
            entitlementTypeUsed: entitlementType,
            quotation: {
              ...existingQuotation,
              id: existingQuotationId || cleanKey,
              userId: uid,
              entitlementType,
              entitlementPeriodId: String(hist.periodId || period.periodId),
              createdAtMillis: Number(hist.consumedAtMillis || nowMillis),
            },
            userData,
            warrantyMonthlyUsage: warrantyUsageData,
            monthlyUsage: usageSnap.exists ? usageData : null,
          };
        }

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
            warrantyMonthlyUsage: warrantyUsageData,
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

        // Maintain compact summary projection & dashboard aggregate atomically in the same transaction
        const rawStatus = String(quotationData.status || "SENT").toUpperCase();
        const invNo = String(quotationData.invoiceNumber || "").trim();
        const resolvedStatus = invNo ? "INVOICED" : rawStatus;
        const grandTotal = Number(quotationData.grandTotal || 0);
        const amountReceived = Number(quotationData.amountReceived || 0);
        const balanceDue = Math.max(0, grandTotal - amountReceived);
        const isUnpaid = resolvedStatus === "INVOICED" && balanceDue > 0;

        tx.set(quotationSummariesCol.doc(quotationRef.id), {
          userId: uid,
          quoteNumber: String(quotationData.quoteNumber || ""),
          quoteNumberLower: String(quotationData.quoteNumber || "").trim().toLowerCase(),
          invoiceNumber: invNo,
          customerId: String(quotationData.customerId || ""),
          customerName: String(quotationData.customerName || ""),
          customerNameLower: String(quotationData.customerName || "").trim().toLowerCase(),
          status: resolvedStatus,
          grandTotal,
          amountReceived,
          balanceDue,
          isUnpaid,
          currency: "INR",
          validUntil: String(quotationData.validUntil || ""),
          dueDate: String(quotationData.dueDate || ""),
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });

        const nextStats = {
          userId: uid,
          totalCount: Math.max(0, Number(prevStats.totalCount || 0)) + 1,
          draftCount: Math.max(0, Number(prevStats.draftCount || 0)) + (resolvedStatus === "DRAFT" ? 1 : 0),
          sentCount: Math.max(0, Number(prevStats.sentCount || 0)) + (resolvedStatus === "SENT" ? 1 : 0),
          acceptedCount: Math.max(0, Number(prevStats.acceptedCount || 0)) + (resolvedStatus === "ACCEPTED" ? 1 : 0),
          invoicedCount: Math.max(0, Number(prevStats.invoicedCount || 0)) + (resolvedStatus === "INVOICED" ? 1 : 0),
          unpaidCount: Math.max(0, Number(prevStats.unpaidCount || 0)) + (isUnpaid ? 1 : 0),
          rejectedCount: Math.max(0, Number(prevStats.rejectedCount || 0)) + (resolvedStatus === "REJECTED" ? 1 : 0),
          warrantiesCount: Math.max(0, Number(prevStats.warrantiesCount || 0)),
          totalInvoiced: Number(prevStats.totalInvoiced || 0) + (resolvedStatus === "INVOICED" ? grandTotal : 0),
          totalReceived: Number(prevStats.totalReceived || 0) + amountReceived,
          totalOutstanding: Number(prevStats.totalOutstanding || 0) + (isUnpaid ? balanceDue : 0),
          updatedAt: FieldValue.serverTimestamp(),
        };
        tx.set(dashboardStatsRef, nextStats, { merge: true });

        const usageHistoryRef = idempotencyRef || usageHistoryCol.doc();
        tx.set(usageHistoryRef, {
          userId: uid,
          quotationId: quotationRef.id,
          quoteNumber: quotationData.quoteNumber,
          entitlementType: entitlementTypeUsed,
          periodId: period.periodId,
          creditGrantOrderId: consumedGrantOrderId,
          idempotencyKey: cleanKey,
          consumedAtMillis: nowMillis,
          createdAt: FieldValue.serverTimestamp(),
        });

        return {
          allowed: true,
          alreadyExisted: false,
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
          warrantyMonthlyUsage: warrantyUsageData,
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

    async consumeEntitlementAndCreateWarranty({
      uid,
      warrantyData,
      period,
      nowMillis,
      freeWarrantyLimit = FREE_MONTHLY_WARRANTY_QUOTA,
      idempotencyKey = "",
    }) {
      const userRef = db.collection("users").doc(uid);
      const quoteUsageRef = userRef.collection("monthly_usage").doc(period.periodId);
      const warrantyUsageRef = userRef.collection("warranty_monthly_usage").doc(period.periodId);
      const warrantiesCol = userRef.collection("warranties");
      const warrantyHistoryCol = userRef.collection("warranty_usage_history");
      const dashboardStatsRef = userRef.collection("dashboard_stats").doc("current");
      const cleanKey = String(idempotencyKey || "")
        .trim()
        .replace(/[^a-zA-Z0-9_-]/g, "")
        .slice(0, 80);
      const idempotencyRef = cleanKey ? warrantyHistoryCol.doc(cleanKey) : null;
      const deletedAccountRef = db.collection("deleted_accounts").doc(uid);

      return db.runTransaction(async (tx) => {
        const reads = [
          tx.get(userRef),
          tx.get(quoteUsageRef),
          tx.get(warrantyUsageRef),
          tx.get(deletedAccountRef),
          tx.get(dashboardStatsRef),
        ];
        if (idempotencyRef) {
          reads.push(tx.get(idempotencyRef));
        }
        const [
          userSnap,
          quoteUsageSnap,
          warrantyUsageSnap,
          deletedAccountSnap,
          dashboardStatsSnap,
          idempotencySnap,
        ] = await Promise.all(reads);
        if (deletedAccountSnap.exists) {
          throw new PaymentHttpError(409, "ACCOUNT_DELETED", "This account is deleted. Please sign in again.");
        }
        const userData = userSnap.exists ? userSnap.data() : {};
        const quoteUsageData = quoteUsageSnap.exists ? quoteUsageSnap.data() : null;
        const warrantyUsageData = warrantyUsageSnap.exists ? warrantyUsageSnap.data() : {};
        const prevWarrantyStats = dashboardStatsSnap && dashboardStatsSnap.exists ? dashboardStatsSnap.data() || {} : {};

        // Idempotency guard: if this exact client submit key was already committed, return the existing certificate
        if (idempotencySnap && idempotencySnap.exists) {
          const hist = idempotencySnap.data() || {};
          const existingWarrantyId = String(hist.warrantyId || "");
          let existingWarranty = null;
          if (existingWarrantyId) {
            const existingSnap = await tx.get(warrantiesCol.doc(existingWarrantyId));
            if (existingSnap.exists) {
              existingWarranty = { id: existingSnap.id, ...existingSnap.data() };
            }
          }
          return {
            allowed: true,
            alreadyExisted: true,
            entitlementTypeUsed: String(hist.entitlementType || ENTITLEMENT_TYPE_FREE),
            warranty: existingWarranty || {
              ...warrantyData,
              id: existingWarrantyId || cleanKey,
              userId: uid,
              entitlementType: String(hist.entitlementType || ENTITLEMENT_TYPE_FREE),
              entitlementPeriodId: String(hist.periodId || period.periodId),
              createdAtMillis: Number(hist.consumedAtMillis || nowMillis),
            },
            userData,
            monthlyUsage: quoteUsageData,
            warrantyMonthlyUsage: warrantyUsageSnap.exists ? warrantyUsageData : null,
          };
        }

        const subscriptionPlan = String(userData.subscriptionPlan || "FREE").toUpperCase();
        const subscriptionExpiresAtMillis = Number(userData.subscriptionExpiresAtMillis || 0);
        const isPremiumActive =
          subscriptionPlan === PLAN_MONTHLY_PREMIUM && subscriptionExpiresAtMillis > nowMillis;

        const currentFreeUsed = Math.max(0, Math.floor(Number(warrantyUsageData.freeUsed || 0)));
        const currentTotalInPeriod = Math.max(
          currentFreeUsed,
          Math.floor(Number(warrantyUsageData.totalCreatedInPeriod || 0))
        );
        const currentPremiumInPeriod = Math.max(
          0,
          Math.floor(Number(warrantyUsageData.premiumCreatedInPeriod || 0))
        );

        let entitlementTypeUsed = null;
        if (isPremiumActive) {
          entitlementTypeUsed = ENTITLEMENT_TYPE_PREMIUM;
        } else if (currentFreeUsed < freeWarrantyLimit) {
          entitlementTypeUsed = ENTITLEMENT_TYPE_FREE;
        } else {
          // Quotation credits are strictly separate and NEVER unlock warranty certificates.
          return {
            allowed: false,
            alreadyExisted: false,
            userData,
            monthlyUsage: quoteUsageData,
            warrantyMonthlyUsage: warrantyUsageSnap.exists
              ? warrantyUsageData
              : {
                  userId: uid,
                  periodId: period.periodId,
                  timezone: period.timezone,
                  periodStartMillis: period.periodStartMillis,
                  periodEndMillis: period.periodEndMillis,
                  freeAllowance: freeWarrantyLimit,
                  freeUsed: currentFreeUsed,
                  freeRemaining: Math.max(0, freeWarrantyLimit - currentFreeUsed),
                  totalCreatedInPeriod: currentTotalInPeriod,
                  premiumCreatedInPeriod: currentPremiumInPeriod,
                },
          };
        }

        const nextFreeUsed =
          entitlementTypeUsed === ENTITLEMENT_TYPE_FREE ? currentFreeUsed + 1 : currentFreeUsed;
        const nextFreeRemaining = Math.max(0, freeWarrantyLimit - nextFreeUsed);
        const nextTotalInPeriod = currentTotalInPeriod + 1;
        const nextPremiumInPeriod =
          entitlementTypeUsed === ENTITLEMENT_TYPE_PREMIUM
            ? currentPremiumInPeriod + 1
            : currentPremiumInPeriod;

        const nextWarrantyMonthlyUsage = {
          userId: uid,
          periodId: period.periodId,
          timezone: period.timezone,
          periodStartMillis: period.periodStartMillis,
          periodEndMillis: period.periodEndMillis,
          freeAllowance: freeWarrantyLimit,
          freeUsed: nextFreeUsed,
          freeRemaining: nextFreeRemaining,
          totalCreatedInPeriod: nextTotalInPeriod,
          premiumCreatedInPeriod: nextPremiumInPeriod,
          updatedAt: FieldValue.serverTimestamp(),
        };
        if (!warrantyUsageSnap.exists) {
          nextWarrantyMonthlyUsage.createdAt = FieldValue.serverTimestamp();
        }
        tx.set(warrantyUsageRef, nextWarrantyMonthlyUsage, { merge: true });

        const warrantyRef = warrantiesCol.doc();
        const warrantyDoc = {
          ...warrantyData,
          userId: uid,
          entitlementType: entitlementTypeUsed,
          entitlementPeriodId: period.periodId,
          idempotencyKey: cleanKey,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        };
        tx.set(warrantyRef, warrantyDoc);

        const historyRef = idempotencyRef || warrantyHistoryCol.doc();
        tx.set(historyRef, {
          userId: uid,
          warrantyId: warrantyRef.id,
          certificateNumber: warrantyData.certificateNumber,
          entitlementType: entitlementTypeUsed,
          periodId: period.periodId,
          idempotencyKey: cleanKey,
          consumedAtMillis: nowMillis,
          createdAt: FieldValue.serverTimestamp(),
        });

        tx.set(
          dashboardStatsRef,
          {
            userId: uid,
            warrantiesCount: Math.max(0, Number(prevWarrantyStats.warrantiesCount || 0)) + 1,
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );

        return {
          allowed: true,
          alreadyExisted: false,
          entitlementTypeUsed,
          warranty: {
            ...warrantyData,
            id: warrantyRef.id,
            userId: uid,
            entitlementType: entitlementTypeUsed,
            entitlementPeriodId: period.periodId,
            idempotencyKey: cleanKey,
            createdAtMillis: nowMillis,
          },
          userData,
          monthlyUsage: quoteUsageData,
          warrantyMonthlyUsage: {
            ...nextWarrantyMonthlyUsage,
            freeUsed: nextFreeUsed,
            freeRemaining: nextFreeRemaining,
            totalCreatedInPeriod: nextTotalInPeriod,
            premiumCreatedInPeriod: nextPremiumInPeriod,
          },
        };
      });
    },

    async getWarranty(uid, warrantyId) {
      const snap = await db
        .collection("users")
        .doc(uid)
        .collection("warranties")
        .doc(warrantyId)
        .get();
      if (!snap.exists) return null;
      const data = snap.data() || {};
      const createdAtMillis =
        data.createdAt && typeof data.createdAt.toMillis === "function"
          ? data.createdAt.toMillis()
          : Number(data.createdAtMillis || 0) || null;
      const updatedAtMillis =
        data.updatedAt && typeof data.updatedAt.toMillis === "function"
          ? data.updatedAt.toMillis()
          : Number(data.updatedAtMillis || 0) || null;
      return {
        ...data,
        id: snap.id,
        userId: data.userId || uid,
        ...(createdAtMillis ? { createdAtMillis } : {}),
        ...(updatedAtMillis ? { updatedAtMillis } : {}),
      };
    },

    /**
     * Updates an existing warranty certificate in place within 7 days of creation
     * without creating a duplicate, consuming quota, clearing omitted fields, or
     * modifying original invoice or payment documents.
     */
    async updateWarranty({
      uid,
      warrantyId,
      updates,
      calculateExpiryIso,
      extractTimestampMillis,
      todayIso,
      nowMillis,
      sevenDaysMs = 7 * 24 * 60 * 60 * 1000,
    }) {
      const warrantyRef = db
        .collection("users")
        .doc(uid)
        .collection("warranties")
        .doc(warrantyId);

      const NULLABLE_OPTIONAL_FIELDS = new Set([
        "sourceInvoiceLineIndex",
        "coveredQuantity",
        "originalUnitRate",
        "originalInvoiceAmount",
        "invoiceTaxPercent",
      ]);

      return db.runTransaction(async (tx) => {
        const snap = await tx.get(warrantyRef);
        if (!snap.exists) {
          return { found: false };
        }
        const existing = snap.data() || {};
        const createdAtMillis =
          typeof extractTimestampMillis === "function"
            ? extractTimestampMillis(
                existing.createdAt !== undefined ? existing.createdAt : existing.createdAtMillis,
                existing.issueDate
              )
            : null;
        const editDeadlineMillis = createdAtMillis !== null ? createdAtMillis + sevenDaysMs : null;

        // 7th day boundary is inclusive (`nowMillis <= createdAtMillis + 7 days`)
        if (editDeadlineMillis !== null && nowMillis > editDeadlineMillis) {
          return {
            found: true,
            expired: true,
            createdAtMillis,
            editDeadlineMillis,
          };
        }

        const firestorePatch = {};
        const merged = { ...existing };

        for (const [key, val] of Object.entries(updates || {})) {
          if (val === undefined) continue;
          if (val === null && NULLABLE_OPTIONAL_FIELDS.has(key)) {
            firestorePatch[key] = FieldValue.delete();
            delete merged[key];
          } else {
            firestorePatch[key] = val;
            merged[key] = val;
          }
        }

        const effectiveStartDate = String(
          merged.startDate || merged.issueDate || todayIso
        ).trim();
        const effectiveDurationYears = Math.max(
          1,
          Math.min(99, Math.floor(Number(merged.durationYears || existing.durationYears || 1)))
        );
        const expiryDate = calculateExpiryIso(effectiveStartDate, effectiveDurationYears);
        const status = todayIso > expiryDate ? "EXPIRED" : "ACTIVE";

        firestorePatch.durationYears = effectiveDurationYears;
        firestorePatch.expiryDate = expiryDate;
        firestorePatch.status = status;
        firestorePatch.updatedAt = FieldValue.serverTimestamp();

        tx.update(warrantyRef, firestorePatch);

        return {
          found: true,
          expired: false,
          warranty: {
            ...merged,
            id: warrantyRef.id,
            userId: existing.userId || uid,
            durationYears: effectiveDurationYears,
            expiryDate,
            status,
            ...(createdAtMillis !== null ? { createdAtMillis, editDeadlineMillis } : {}),
            updatedAtMillis: nowMillis,
          },
        };
      });
    },

    async deleteAccountData(uid) {
      const userRef = db.collection("users").doc(uid);
      const collections = await userRef.listCollections();
      // Set the marker before deleting anything so concurrent writes see the account as deleted.
      const markerBatch = db.batch();
      markerBatch.set(db.collection("deleted_accounts").doc(uid), {
        deletedAt: FieldValue.serverTimestamp(),
      });
      await markerBatch.commit();
      for (const collection of collections) {
        if (collection.id !== "payments") {
          // Pages through the collection and deletes in batches; rejects if any delete fails.
          await db.recursiveDelete(collection);
        }
      }
      await userRef.delete();
    },

    async clearDeletedAccountMarker(uid) {
      await db.collection("deleted_accounts").doc(uid).delete();
    },

    assertAccountActive,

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
