"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");

const {
  createPaymentService,
  PLAN_MONTHLY_PREMIUM,
  PLAN_PER_QUOTATION,
  THIRTY_DAYS_MS,
} = require("../src/paymentService");
const {
  FREE_MONTHLY_QUOTA,
  FREE_MONTHLY_WARRANTY_QUOTA,
  SEVEN_DAYS_MS,
  ENTITLEMENT_TYPE_PREMIUM,
  ENTITLEMENT_TYPE_FREE,
  ENTITLEMENT_TYPE_CREDIT,
  QUOTA_EXCEEDED_MESSAGE,
  WARRANTY_QUOTA_EXCEEDED_MESSAGE,
  WARRANTY_EDIT_WINDOW_EXPIRED_MESSAGE,
  getIstMonthlyPeriod,
  calculateWarrantyExpiryIso,
  createEntitlementService,
} = require("../src/entitlementService");
const { createHttpHandler } = require("../src/httpRouter");
const nodeCrypto = require("node:crypto");
const { computePaymentSignature } = require("../src/razorpayCrypto");

const TEST_KEY_ID = "rzp_test_entitlement123";
const TEST_KEY_SECRET = "test_secret_entitlement_xyz";
const TEST_WEBHOOK_SECRET = "test_webhook_secret_entitlement";

/**
 * Atomic in-memory store faithfully mirroring functions/src/firestoreStore.js
 * including serialized transactions (for concurrency tests), credit_grants,
 * monthly_usage, usage_history, and quotations collections.
 */
function createFullInMemoryStore() {
  const users = new Map();
  const orders = new Map();
  const orderOwners = new Map();
  const webhookEvents = new Set();
  const monthlyUsages = new Map(); // `${uid}/${periodId}` -> doc
  const quotations = new Map(); // `${uid}/${quoteId}` -> doc
  const creditGrants = new Map(); // `${uid}/${orderId}` -> doc
  const usageHistory = [];
  const warrantyMonthlyUsages = new Map(); // `${uid}/${periodId}` -> doc
  const warranties = new Map(); // `${uid}/${warrantyId}` -> doc
  const warrantyUsageHistory = new Map(); // `${uid}/${key}` -> doc
  let quoteSeq = 0;
  let warrantySeq = 0;

  // Simple async mutex to mirror Firestore transaction serialization on a user doc
  let txChain = Promise.resolve();
  function runSerialized(fn) {
    const next = txChain.then(fn, fn);
    txChain = next.catch(() => {});
    return next;
  }

  return {
    users,
    orders,
    monthlyUsages,
    quotations,
    creditGrants,
    usageHistory,
    warrantyMonthlyUsages,
    warranties,
    warrantyUsageHistory,

    // Helper simulating client deleting a quotation (only removes quotation doc, NEVER touches usage/credits)
    deleteQuotationDocument(uid, quotationId) {
      return quotations.delete(`${uid}/${quotationId}`);
    },

    deleteWarrantyDocument(uid, warrantyId) {
      return warranties.delete(`${uid}/${warrantyId}`);
    },

    listUserQuotations(uid) {
      const prefix = `${uid}/`;
      const result = [];
      for (const [k, v] of quotations.entries()) {
        if (k.startsWith(prefix)) result.push(v);
      }
      return result;
    },

    listUserWarranties(uid) {
      const prefix = `${uid}/`;
      const result = [];
      for (const [k, v] of warranties.entries()) {
        if (k.startsWith(prefix)) result.push(v);
      }
      return result;
    },

    async createOrderRecord(uid, orderId, orderData) {
      orders.set(`${uid}/${orderId}`, {
        ...orderData,
        entitlementGrantStatus: "PENDING",
        entitlementGrantedAtMillis: 0,
      });
      orderOwners.set(orderId, uid);
    },

    async getOrderRecord(uid, orderId) {
      return orders.get(`${uid}/${orderId}`) || null;
    },

    async lookupOrderOwner(orderId) {
      return orderOwners.get(orderId) || null;
    },

    async markOrderVerificationFailed(uid, orderId, details) {
      const existing = orders.get(`${uid}/${orderId}`);
      if (existing) {
        orders.set(`${uid}/${orderId}`, {
          ...existing,
          lastVerificationError: details.failureReason,
        });
      }
    },

    async markOrderPending(uid, orderId, details) {
      const existing = orders.get(`${uid}/${orderId}`);
      if (existing) {
        orders.set(`${uid}/${orderId}`, {
          ...existing,
          status: "PENDING",
          entitlementGrantStatus: "PENDING",
          razorpayPaymentId: details.razorpayPaymentId,
          providerStatus: details.providerStatus,
        });
      }
    },

    async markOrderFailed(uid, orderId, details) {
      const existing = orders.get(`${uid}/${orderId}`);
      if (existing && existing.status !== "VERIFIED") {
        orders.set(`${uid}/${orderId}`, {
          ...existing,
          status: "FAILED",
          entitlementGrantStatus: "FAILED",
          razorpayPaymentId: details.razorpayPaymentId || existing.razorpayPaymentId,
          providerStatus: details.providerStatus,
          lastVerificationError: details.failureReason,
        });
      }
    },

    async markOrderVerifiedAndActivate({
      uid,
      orderId,
      paymentId,
      providerStatus,
      nowMillis,
      thirtyDaysMs,
    }) {
      return runSerialized(async () => {
        const orderKey = `${uid}/${orderId}`;
        const order = orders.get(orderKey);
        if (!order) throw new Error("Order missing");
        const user = users.get(uid) || {};

        if (order.status === "VERIFIED") {
          const remaining = Number(user.paidQuotationCredits || 0);
          const consumed = Number(user.purchasedCreditsConsumed || 0);
          return {
            alreadyProcessed: true,
            subscriptionPlan: user.subscriptionPlan || "FREE",
            subscriptionStartedAtMillis: Number(user.subscriptionStartedAtMillis || 0),
            subscriptionExpiresAtMillis: Number(user.subscriptionExpiresAtMillis || 0),
            paidQuotationCredits: remaining,
            purchasedCreditsTotal: Math.max(remaining + consumed, Number(user.purchasedCreditsTotal || 0)),
            purchasedCreditsConsumed: consumed,
            entitlementGrantStatus: "GRANTED",
          };
        }

        const isMonthly = order.planType === PLAN_MONTHLY_PREMIUM;
        const existingStarted = Number(user.subscriptionStartedAtMillis || 0);
        const existingExpires = Number(user.subscriptionExpiresAtMillis || 0);
        const existingCredits = Number(user.paidQuotationCredits || 0);
        const existingConsumed = Number(user.purchasedCreditsConsumed || 0);
        const existingTotal = Math.max(
          existingCredits + existingConsumed,
          Number(user.purchasedCreditsTotal || 0)
        );
        const existingMonthlyActive =
          String(user.subscriptionPlan || "").toUpperCase() === PLAN_MONTHLY_PREMIUM &&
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
        const creditsAdded = Number(order.creditsAdded || 0);
        const nextCredits = existingCredits + creditsAdded;
        const nextTotal = existingTotal + creditsAdded;

        orders.set(orderKey, {
          ...order,
          status: "VERIFIED",
          entitlementGrantStatus: "GRANTED",
          entitlementGrantedAtMillis: nowMillis,
          membershipStartsAtMillis: isMonthly ? nextStarted : 0,
          membershipExpiresAtMillis: isMonthly ? nextExpires : 0,
          razorpayPaymentId: paymentId,
          providerStatus,
          verifiedAtMillis: nowMillis,
        });

        if (!isMonthly && creditsAdded > 0) {
          creditGrants.set(`${uid}/${orderId}`, {
            userId: uid,
            orderId,
            razorpayPaymentId: paymentId,
            planType: order.planType,
            creditsPurchased: creditsAdded,
            creditsConsumed: 0,
            creditsRemaining: creditsAdded,
            expiresAtMillis: 0,
            purchasedAtMillis: nowMillis,
          });
        }

        users.set(uid, {
          ...user,
          userId: uid,
          subscriptionPlan: nextPlan,
          subscriptionStartedAtMillis: nextStarted,
          subscriptionExpiresAtMillis: nextExpires,
          paidQuotationCredits: nextCredits,
          purchasedCreditsTotal: nextTotal,
          purchasedCreditsConsumed: existingConsumed,
          entitlementUpdatedAtMillis: nowMillis,
        });

        return {
          alreadyProcessed: false,
          subscriptionPlan: nextPlan,
          subscriptionStartedAtMillis: nextStarted,
          subscriptionExpiresAtMillis: nextExpires,
          paidQuotationCredits: nextCredits,
          purchasedCreditsTotal: nextTotal,
          purchasedCreditsConsumed: existingConsumed,
          entitlementGrantStatus: "GRANTED",
        };
      });
    },

    async getEntitlementState(uid, periodId) {
      return {
        userData: users.get(uid) || {},
        monthlyUsage: monthlyUsages.get(`${uid}/${periodId}`) || null,
        warrantyMonthlyUsage: warrantyMonthlyUsages.get(`${uid}/${periodId}`) || null,
      };
    },

    async consumeEntitlementAndCreateQuotation({
      uid,
      quotationData,
      period,
      nowMillis,
      freeQuotaLimit = FREE_MONTHLY_QUOTA,
    }) {
      return runSerialized(async () => {
        // Yield once to exercise real concurrent interleaving
        await Promise.resolve();

        const user = users.get(uid) || {};
        const usageKey = `${uid}/${period.periodId}`;
        const usage = monthlyUsages.get(usageKey) || {};

        const isPremiumActive =
          String(user.subscriptionPlan || "").toUpperCase() === PLAN_MONTHLY_PREMIUM &&
          Number(user.subscriptionExpiresAtMillis || 0) > nowMillis;
        const currentFreeUsed = Number(usage.freeUsed || 0);
        const existingCredits = Number(user.paidQuotationCredits || 0);
        const existingConsumed = Number(user.purchasedCreditsConsumed || 0);
        const existingTotal = Math.max(
          existingCredits + existingConsumed,
          Number(user.purchasedCreditsTotal || 0)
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
            userData: user,
            monthlyUsage: monthlyUsages.get(usageKey) || null,
          };
        }

        const nextFreeUsed =
          entitlementTypeUsed === ENTITLEMENT_TYPE_FREE ? currentFreeUsed + 1 : currentFreeUsed;
        const nextMonthlyUsage = {
          userId: uid,
          periodId: period.periodId,
          timezone: period.timezone,
          periodStartMillis: period.periodStartMillis,
          periodEndMillis: period.periodEndMillis,
          freeAllowance: freeQuotaLimit,
          freeUsed: nextFreeUsed,
          freeRemaining: Math.max(0, freeQuotaLimit - nextFreeUsed),
          totalCreatedInPeriod: Number(usage.totalCreatedInPeriod || 0) + 1,
          premiumCreatedInPeriod:
            Number(usage.premiumCreatedInPeriod || 0) +
            (entitlementTypeUsed === ENTITLEMENT_TYPE_PREMIUM ? 1 : 0),
          creditCreatedInPeriod:
            Number(usage.creditCreatedInPeriod || 0) +
            (entitlementTypeUsed === ENTITLEMENT_TYPE_CREDIT ? 1 : 0),
        };
        monthlyUsages.set(usageKey, nextMonthlyUsage);

        let updatedUser = { ...user };
        let consumedGrantOrderId = "";
        if (entitlementTypeUsed === ENTITLEMENT_TYPE_CREDIT) {
          updatedUser = {
            ...user,
            paidQuotationCredits: Math.max(0, existingCredits - 1),
            purchasedCreditsTotal: existingTotal,
            purchasedCreditsConsumed: existingConsumed + 1,
            entitlementUpdatedAtMillis: nowMillis,
          };
          users.set(uid, updatedUser);

          // FIFO credit grant deduction
          const matchingGrants = [];
          for (const [k, g] of creditGrants.entries()) {
            if (k.startsWith(`${uid}/`) && g.creditsRemaining > 0) {
              matchingGrants.push({ key: k, grant: g });
            }
          }
          matchingGrants.sort((a, b) => a.grant.purchasedAtMillis - b.grant.purchasedAtMillis);
          if (matchingGrants.length > 0) {
            const oldest = matchingGrants[0];
            consumedGrantOrderId = oldest.grant.orderId;
            creditGrants.set(oldest.key, {
              ...oldest.grant,
              creditsRemaining: oldest.grant.creditsRemaining - 1,
              creditsConsumed: oldest.grant.creditsConsumed + 1,
            });
          }
        }

        quoteSeq += 1;
        const quotationId = `quote_${quoteSeq}`;
        const savedQuotation = {
          ...quotationData,
          id: quotationId,
          userId: uid,
          entitlementType: entitlementTypeUsed,
          entitlementPeriodId: period.periodId,
          createdAtMillis: nowMillis,
        };
        quotations.set(`${uid}/${quotationId}`, savedQuotation);
        usageHistory.push({
          userId: uid,
          quotationId,
          quoteNumber: quotationData.quoteNumber,
          entitlementType: entitlementTypeUsed,
          periodId: period.periodId,
          creditGrantOrderId: consumedGrantOrderId,
          consumedAtMillis: nowMillis,
        });

        return {
          allowed: true,
          entitlementTypeUsed,
          quotation: savedQuotation,
          userData: updatedUser,
          monthlyUsage: nextMonthlyUsage,
          warrantyMonthlyUsage: warrantyMonthlyUsages.get(`${uid}/${period.periodId}`) || null,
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
      return runSerialized(async () => {
        await Promise.resolve();

        const user = users.get(uid) || {};
        const usageKey = `${uid}/${period.periodId}`;
        const usage = warrantyMonthlyUsages.get(usageKey) || {};
        const quoteUsage = monthlyUsages.get(usageKey) || null;
        const cleanKey = String(idempotencyKey || "").trim().replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 80);

        if (cleanKey) {
          const existingHistory = warrantyUsageHistory.get(`${uid}/${cleanKey}`);
          if (existingHistory && existingHistory.warrantyId) {
            const existingWarranty = warranties.get(`${uid}/${existingHistory.warrantyId}`) || {
              ...warrantyData,
              id: existingHistory.warrantyId,
              userId: uid,
              entitlementType: existingHistory.entitlementType,
              entitlementPeriodId: existingHistory.periodId,
            };
            return {
              allowed: true,
              alreadyExisted: true,
              entitlementTypeUsed: existingHistory.entitlementType,
              warranty: existingWarranty,
              userData: user,
              monthlyUsage: quoteUsage,
              warrantyMonthlyUsage: warrantyMonthlyUsages.get(usageKey) || null,
            };
          }
        }

        const isPremiumActive =
          String(user.subscriptionPlan || "").toUpperCase() === PLAN_MONTHLY_PREMIUM &&
          Number(user.subscriptionExpiresAtMillis || 0) > nowMillis;
        const currentFreeUsed = Number(usage.freeUsed || 0);

        // Strictly independent from quotation credits (paidQuotationCredits is NEVER consulted or deducted)
        let entitlementTypeUsed = null;
        if (isPremiumActive) {
          entitlementTypeUsed = ENTITLEMENT_TYPE_PREMIUM;
        } else if (currentFreeUsed < freeWarrantyLimit) {
          entitlementTypeUsed = ENTITLEMENT_TYPE_FREE;
        } else {
          return {
            allowed: false,
            userData: user,
            monthlyUsage: quoteUsage,
            warrantyMonthlyUsage: warrantyMonthlyUsages.get(usageKey) || null,
          };
        }

        const nextFreeUsed =
          entitlementTypeUsed === ENTITLEMENT_TYPE_FREE ? currentFreeUsed + 1 : currentFreeUsed;
        const nextWarrantyUsage = {
          userId: uid,
          periodId: period.periodId,
          timezone: period.timezone,
          periodStartMillis: period.periodStartMillis,
          periodEndMillis: period.periodEndMillis,
          freeAllowance: freeWarrantyLimit,
          freeUsed: nextFreeUsed,
          freeRemaining: Math.max(0, freeWarrantyLimit - nextFreeUsed),
          totalCreatedInPeriod: Number(usage.totalCreatedInPeriod || 0) + 1,
          premiumCreatedInPeriod:
            Number(usage.premiumCreatedInPeriod || 0) +
            (entitlementTypeUsed === ENTITLEMENT_TYPE_PREMIUM ? 1 : 0),
        };
        warrantyMonthlyUsages.set(usageKey, nextWarrantyUsage);

        warrantySeq += 1;
        const warrantyId = `warranty_${warrantySeq}`;
        const savedWarranty = {
          ...warrantyData,
          id: warrantyId,
          userId: uid,
          entitlementType: entitlementTypeUsed,
          entitlementPeriodId: period.periodId,
          createdAtMillis: nowMillis,
        };
        warranties.set(`${uid}/${warrantyId}`, savedWarranty);
        const historyKey = cleanKey || `hist_${warrantySeq}`;
        warrantyUsageHistory.set(`${uid}/${historyKey}`, {
          userId: uid,
          warrantyId,
          certificateNumber: warrantyData.certificateNumber,
          entitlementType: entitlementTypeUsed,
          periodId: period.periodId,
          idempotencyKey: cleanKey,
          consumedAtMillis: nowMillis,
        });

        return {
          allowed: true,
          alreadyExisted: false,
          entitlementTypeUsed,
          warranty: savedWarranty,
          userData: user,
          monthlyUsage: quoteUsage,
          warrantyMonthlyUsage: nextWarrantyUsage,
        };
      });
    },

    async getWarranty(uid, warrantyId) {
      return warranties.get(`${uid}/${warrantyId}`) || null;
    },

    async updateWarranty({
      uid,
      warrantyId,
      updates,
      calculateExpiryIso,
      extractTimestampMillis,
      sevenDaysMs = SEVEN_DAYS_MS,
      todayIso,
      nowMillis,
    }) {
      return runSerialized(async () => {
        const key = `${uid}/${warrantyId}`;
        const existing = warranties.get(key);
        if (!existing) {
          return { found: false };
        }
        const createdAtMillis = extractTimestampMillis(existing.createdAtMillis ?? existing.createdAt, existing.issueDate);
        const editDeadlineMillis = createdAtMillis !== null ? createdAtMillis + sevenDaysMs : null;
        if (editDeadlineMillis !== null && nowMillis > editDeadlineMillis) {
          return {
            found: true,
            expired: true,
            createdAtMillis,
            editDeadlineMillis,
          };
        }

        const merged = { ...existing };
        const optionalDeleteKeys = [
          "sourceInvoiceLineIndex",
          "coveredQuantity",
          "originalUnitRate",
          "originalInvoiceAmount",
          "invoiceTaxPercent",
        ];
        for (const [k, v] of Object.entries(updates || {})) {
          if (v === undefined) continue;
          if (optionalDeleteKeys.includes(k) && v === null) {
            delete merged[k];
          } else {
            merged[k] = v;
          }
        }

        const effectiveIssueDate = String(merged.issueDate || todayIso).trim();
        const effectiveStartDate = String(merged.startDate || effectiveIssueDate || todayIso).trim();
        const effectiveDuration = Number(merged.durationYears || 1);
        const expiryDate = calculateExpiryIso(effectiveStartDate, effectiveDuration);
        const status = todayIso > expiryDate ? "EXPIRED" : "ACTIVE";

        const updated = {
          ...merged,
          id: existing.id,
          userId: existing.userId,
          entitlementType: existing.entitlementType,
          entitlementPeriodId: existing.entitlementPeriodId,
          idempotencyKey: existing.idempotencyKey,
          createdAtMillis: existing.createdAtMillis,
          ...(editDeadlineMillis !== null ? { editDeadlineMillis } : {}),
          issueDate: effectiveIssueDate,
          startDate: effectiveStartDate,
          durationYears: effectiveDuration,
          expiryDate,
          status,
          updatedAtMillis: nowMillis,
        };
        warranties.set(key, updated);
        return { found: true, expired: false, warranty: updated };
      });
    },

    async recordWebhookEventIfNew(eventId) {
      if (webhookEvents.has(eventId)) return false;
      webhookEvents.add(eventId);
      return true;
    },
  };
}

function createSampleQuotation(seq = 1) {
  return {
    quoteNumber: `BQ-2026-${String(seq).padStart(3, "0")}`,
    customerId: "cust_1",
    customerName: "Acme Corp",
    customerPhone: "+919876543210",
    status: "SENT",
    validUntil: "2027-01-15",
    items: [
      {
        productId: "prod_1",
        productName: "Modular Paneling",
        quantity: 2,
        rate: 500,
        taxPercent: 18,
      },
    ],
    selectedTerms: ["50% advance"],
  };
}

function createMockRes() {
  return {
    statusCode: 200,
    headers: {},
    body: null,
    set(k, v) {
      this.headers[k] = v;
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

test("IST calendar month period boundary transitions cleanly at 00:00 IST (18:30 UTC)", () => {
  // 2026-12-31 23:59:59.999 IST == 2026-12-31T18:29:59.999Z
  const beforeMidnightIst = Date.UTC(2026, 11, 31, 18, 29, 59, 999);
  const pDec = getIstMonthlyPeriod(beforeMidnightIst);
  assert.equal(pDec.periodId, "2026-12");
  assert.equal(pDec.timezone, "Asia/Kolkata");

  // 2027-01-01 00:00:00.000 IST == 2026-12-31T18:30:00.000Z
  const atMidnightIst = Date.UTC(2026, 11, 31, 18, 30, 0, 0);
  const pJan = getIstMonthlyPeriod(atMidnightIst);
  assert.equal(pJan.periodId, "2027-01");
  assert.equal(pDec.periodEndMillis, pJan.periodStartMillis);
});

test("Free monthly quota (10 quotes), 11th blocked, buying 1 credit unlocks 11th, 12th blocked, deleting quotes NEVER restores quota", async () => {
  const store = createFullInMemoryStore();
  let currentNow = Date.UTC(2026, 11, 10, 10, 0, 0); // Dec 2026 IST
  let orderCounter = 0;

  const mockRzpClient = {
    async createOrder({ amountPaise, currency }) {
      orderCounter += 1;
      return { id: `order_ent_${orderCounter}`, amount: amountPaise, currency, status: "created" };
    },
    async fetchPayment(paymentId) {
      return {
        id: paymentId,
        order_id: `order_ent_${orderCounter}`,
        amount: 1000,
        currency: "INR",
        status: "captured",
      };
    },
  };

  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: mockRzpClient,
    nowMs: () => currentNow,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => currentNow });

  const uid = "uid_quota_flow";

  // 1. New user initial entitlement: 10 free remaining, 0 used
  const initial = await entitlementService.getEntitlements({ uid });
  assert.equal(initial.monthlyFree.allowance, 10);
  assert.equal(initial.monthlyFree.used, 0);
  assert.equal(initial.monthlyFree.remaining, 10);
  assert.equal(initial.purchasedCredits.remaining, 0);
  assert.equal(initial.canCreateQuotation, true);

  // 2. Create 10 free quotations
  const createdIds = [];
  for (let i = 1; i <= 10; i++) {
    const res = await entitlementService.createAuthorizedQuotation({
      uid,
      quotation: createSampleQuotation(i),
    });
    assert.equal(res.entitlementTypeUsed, ENTITLEMENT_TYPE_FREE);
    assert.equal(res.entitlement.monthlyFree.used, i);
    assert.equal(res.entitlement.monthlyFree.remaining, 10 - i);
    createdIds.push(res.quotation.id);
  }
  assert.equal(store.listUserQuotations(uid).length, 10);

  // 3. 11th quotation blocked with 403 QUOTA_EXCEEDED
  await assert.rejects(
    () =>
      entitlementService.createAuthorizedQuotation({
        uid,
        quotation: createSampleQuotation(11),
      }),
    (err) => {
      assert.equal(err.status, 403);
      assert.equal(err.code, "QUOTA_EXCEEDED");
      assert.equal(err.message, QUOTA_EXCEEDED_MESSAGE);
      assert.equal(err.details.entitlement.monthlyFree.remaining, 0);
      assert.equal(err.details.entitlement.canCreateQuotation, false);
      return true;
    }
  );

  // 4. Delete 5 quotations from Dashboard — Dashboard drops to 5, but monthly usage remains 10/10!
  for (let i = 0; i < 5; i++) {
    store.deleteQuotationDocument(uid, createdIds[i]);
  }
  assert.equal(store.listUserQuotations(uid).length, 5);
  const afterDelete = await entitlementService.getEntitlements({ uid });
  assert.equal(afterDelete.monthlyFree.used, 10);
  assert.equal(afterDelete.monthlyFree.remaining, 0);
  assert.equal(afterDelete.canCreateQuotation, false);

  // Still blocked after deleting quotations
  await assert.rejects(
    () =>
      entitlementService.createAuthorizedQuotation({
        uid,
        quotation: createSampleQuotation(11),
      }),
    (err) => err.code === "QUOTA_EXCEEDED"
  );

  // 5. Purchase 1 credit via Razorpay
  const order = await paymentService.createOrder({
    uid,
    planType: PLAN_PER_QUOTATION,
    quantity: 1,
  });
  const paymentId = "pay_credit_001";
  const sig = computePaymentSignature(order.orderId, paymentId, TEST_KEY_SECRET);
  const verified = await paymentService.verifyPayment({
    uid,
    razorpayOrderId: order.orderId,
    razorpayPaymentId: paymentId,
    razorpaySignature: sig,
  });
  assert.equal(verified.verified, true);
  assert.equal(verified.paidQuotationCredits, 1);
  assert.equal(verified.purchasedCreditsTotal, 1);
  assert.equal(verified.purchasedCreditsConsumed, 0);

  // 6. 11th quotation now succeeds using PURCHASED_CREDIT
  const q11 = await entitlementService.createAuthorizedQuotation({
    uid,
    quotation: createSampleQuotation(11),
  });
  assert.equal(q11.entitlementTypeUsed, ENTITLEMENT_TYPE_CREDIT);
  assert.equal(q11.entitlement.purchasedCredits.total, 1);
  assert.equal(q11.entitlement.purchasedCredits.consumed, 1);
  assert.equal(q11.entitlement.purchasedCredits.remaining, 0);
  assert.equal(q11.entitlement.monthlyFree.used, 10);

  // Deleting q11 NEVER restores the purchased credit
  store.deleteQuotationDocument(uid, q11.quotation.id);
  const afterDeleteCreditQuote = await entitlementService.getEntitlements({ uid });
  assert.equal(afterDeleteCreditQuote.purchasedCredits.remaining, 0);
  assert.equal(afterDeleteCreditQuote.purchasedCredits.consumed, 1);

  // 7. 12th quotation is blocked again
  await assert.rejects(
    () =>
      entitlementService.createAuthorizedQuotation({
        uid,
        quotation: createSampleQuotation(12),
      }),
    (err) => err.code === "QUOTA_EXCEEDED"
  );
});

test("Monthly reset in IST restores 10 free quotations while preserving unconsumed purchased credits forever", async () => {
  const store = createFullInMemoryStore();
  let currentNow = Date.UTC(2026, 11, 20, 12, 0, 0); // Dec 2026 IST

  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      async createOrder({ amountPaise, currency }) {
        return { id: "order_pack_5", amount: amountPaise, currency, status: "created" };
      },
      async fetchPayment(paymentId) {
        return { id: paymentId, order_id: "order_pack_5", amount: 5000, currency: "INR", status: "captured" };
      },
    },
    nowMs: () => currentNow,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => currentNow });
  const uid = "uid_monthly_reset";

  // Buy 5 credits and use 10 free + 2 credits in December -> 3 credits remain
  const order = await paymentService.createOrder({ uid, planType: PLAN_PER_QUOTATION, quantity: 5 });
  const sig = computePaymentSignature(order.orderId, "pay_pack_5", TEST_KEY_SECRET);
  await paymentService.verifyPayment({
    uid,
    razorpayOrderId: order.orderId,
    razorpayPaymentId: "pay_pack_5",
    razorpaySignature: sig,
  });

  for (let i = 1; i <= 12; i++) {
    await entitlementService.createAuthorizedQuotation({ uid, quotation: createSampleQuotation(i) });
  }
  const decSnap = await entitlementService.getEntitlements({ uid });
  assert.equal(decSnap.period.periodId, "2026-12");
  assert.equal(decSnap.monthlyFree.used, 10);
  assert.equal(decSnap.monthlyFree.remaining, 0);
  assert.equal(decSnap.purchasedCredits.remaining, 3);

  // Advance clock into Jan 2027 IST
  currentNow = Date.UTC(2027, 0, 2, 6, 0, 0);
  const janSnap = await entitlementService.getEntitlements({ uid });
  assert.equal(janSnap.period.periodId, "2027-01");
  assert.equal(janSnap.monthlyFree.used, 0);
  assert.equal(janSnap.monthlyFree.remaining, 10);
  assert.equal(janSnap.purchasedCredits.remaining, 3); // Survived reset!
  assert.equal(janSnap.totalAvailableQuotations, 13);

  // Creating a quotation in Jan consumes FREE_MONTHLY first, leaving 3 credits untouched
  const janQ1 = await entitlementService.createAuthorizedQuotation({
    uid,
    quotation: createSampleQuotation(101),
  });
  assert.equal(janQ1.entitlementTypeUsed, ENTITLEMENT_TYPE_FREE);
  assert.equal(janQ1.entitlement.monthlyFree.used, 1);
  assert.equal(janQ1.entitlement.purchasedCredits.remaining, 3);
});

test("Premium membership grants unlimited quotations without consuming free quota or credits, stacks on renewal, and auto-expires", async () => {
  const store = createFullInMemoryStore();
  let currentNow = Date.UTC(2026, 11, 1, 10, 0, 0);
  let orderSeq = 0;

  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      async createOrder({ amountPaise, currency }) {
        orderSeq += 1;
        return { id: `order_prem_${orderSeq}`, amount: amountPaise, currency, status: "created" };
      },
      async fetchPayment(paymentId) {
        return {
          id: paymentId,
          order_id: `order_prem_${orderSeq}`,
          amount: 10000,
          currency: "INR",
          status: "captured",
        };
      },
    },
    nowMs: () => currentNow,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => currentNow });
  const uid = "uid_premium_lifecycle";

  // Seed 2 purchased credits first to verify Premium does NOT consume them
  store.users.set(uid, {
    userId: uid,
    subscriptionPlan: "PER_QUOTATION",
    paidQuotationCredits: 2,
    purchasedCreditsTotal: 2,
    purchasedCreditsConsumed: 0,
  });

  // Activate 30-day Monthly Premium
  const o1 = await paymentService.createOrder({ uid, planType: PLAN_MONTHLY_PREMIUM, quantity: 1 });
  const sig1 = computePaymentSignature(o1.orderId, "pay_prem_1", TEST_KEY_SECRET);
  const v1 = await paymentService.verifyPayment({
    uid,
    razorpayOrderId: o1.orderId,
    razorpayPaymentId: "pay_prem_1",
    razorpaySignature: sig1,
  });
  assert.equal(v1.subscriptionPlan, PLAN_MONTHLY_PREMIUM);
  assert.equal(v1.subscriptionExpiresAtMillis, currentNow + THIRTY_DAYS_MS);

  // Create 15 quotations while Premium -> all succeed via PREMIUM_MEMBERSHIP, freeUsed stays 0, credits stay 2
  for (let i = 1; i <= 15; i++) {
    const res = await entitlementService.createAuthorizedQuotation({
      uid,
      quotation: createSampleQuotation(i),
    });
    assert.equal(res.entitlementTypeUsed, ENTITLEMENT_TYPE_PREMIUM);
    assert.equal(res.entitlement.unlimited, true);
    assert.equal(res.entitlement.monthlyFree.used, 0);
    assert.equal(res.entitlement.purchasedCredits.remaining, 2);
  }

  // Renew after 10 days -> stacks +30 days onto original expiry (total 60 days from start)
  currentNow += 10 * 24 * 60 * 60 * 1000;
  const o2 = await paymentService.createOrder({ uid, planType: PLAN_MONTHLY_PREMIUM, quantity: 1 });
  const sig2 = computePaymentSignature(o2.orderId, "pay_prem_2", TEST_KEY_SECRET);
  const v2 = await paymentService.verifyPayment({
    uid,
    razorpayOrderId: o2.orderId,
    razorpayPaymentId: "pay_prem_2",
    razorpaySignature: sig2,
  });
  const originalStart = Date.UTC(2026, 11, 1, 10, 0, 0);
  assert.equal(v2.subscriptionExpiresAtMillis, originalStart + 2 * THIRTY_DAYS_MS);

  // Advance clock past expiry -> automatically reverts to EXPIRED without opening app
  currentNow = originalStart + 2 * THIRTY_DAYS_MS + 1000;
  const expiredSnap = await entitlementService.getEntitlements({ uid });
  assert.equal(expiredSnap.premium.active, false);
  assert.equal(expiredSnap.premium.status, "EXPIRED");
  assert.equal(expiredSnap.unlimited, false);
  assert.equal(expiredSnap.monthlyFree.remaining, 10);
  assert.equal(expiredSnap.purchasedCredits.remaining, 2);

  // Next quote consumes FREE_MONTHLY again
  const postExpiryQuote = await entitlementService.createAuthorizedQuotation({
    uid,
    quotation: createSampleQuotation(99),
  });
  assert.equal(postExpiryQuote.entitlementTypeUsed, ENTITLEMENT_TYPE_FREE);
});

test("Concurrent quotation requests competing for 1 last remaining slot allow strictly 1 and reject the rest", async () => {
  const store = createFullInMemoryStore();
  const nowMillis = Date.UTC(2026, 11, 15, 10, 0, 0);
  const entitlementService = createEntitlementService({ store, nowMs: () => nowMillis });
  const uid = "uid_concurrency";

  // Exhaust 9 of 10 free quotations -> only 1 slot left
  for (let i = 1; i <= 9; i++) {
    await entitlementService.createAuthorizedQuotation({ uid, quotation: createSampleQuotation(i) });
  }

  // Fire 4 concurrent requests simultaneously
  const results = await Promise.allSettled([
    entitlementService.createAuthorizedQuotation({ uid, quotation: createSampleQuotation(101) }),
    entitlementService.createAuthorizedQuotation({ uid, quotation: createSampleQuotation(102) }),
    entitlementService.createAuthorizedQuotation({ uid, quotation: createSampleQuotation(103) }),
    entitlementService.createAuthorizedQuotation({ uid, quotation: createSampleQuotation(104) }),
  ]);

  const fulfilled = results.filter((r) => r.status === "fulfilled");
  const rejected = results.filter((r) => r.status === "rejected");
  assert.equal(fulfilled.length, 1);
  assert.equal(rejected.length, 3);
  for (const r of rejected) {
    assert.equal(r.reason.status, 403);
    assert.equal(r.reason.code, "QUOTA_EXCEEDED");
  }

  const finalSnap = await entitlementService.getEntitlements({ uid });
  assert.equal(finalSnap.monthlyFree.used, 10);
  assert.equal(finalSnap.monthlyFree.remaining, 0);
  assert.equal(store.listUserQuotations(uid).length, 10);
});

test("Failed/pending payment grants zero entitlements and duplicate webhook/verify is idempotent", async () => {
  const store = createFullInMemoryStore();
  const nowMillis = Date.UTC(2026, 11, 15, 10, 0, 0);
  let providerStatus = "authorized";

  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {
      async createOrder({ amountPaise, currency }) {
        return { id: "order_idemp_1", amount: amountPaise, currency, status: "created" };
      },
      async fetchPayment(paymentId) {
        return {
          id: paymentId,
          order_id: "order_idemp_1",
          amount: 2000,
          currency: "INR",
          status: providerStatus,
        };
      },
    },
    nowMs: () => nowMillis,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => nowMillis });
  const uid = "uid_idemp";

  const order = await paymentService.createOrder({ uid, planType: PLAN_PER_QUOTATION, quantity: 2 });
  const sig = computePaymentSignature(order.orderId, "pay_idemp_1", TEST_KEY_SECRET);

  // Pending -> 0 credits granted
  const pendingRes = await paymentService.verifyPayment({
    uid,
    razorpayOrderId: order.orderId,
    razorpayPaymentId: "pay_idemp_1",
    razorpaySignature: sig,
  });
  assert.equal(pendingRes.pending, true);
  assert.equal((await entitlementService.getEntitlements({ uid })).purchasedCredits.remaining, 0);

  // Failed -> 0 credits granted
  providerStatus = "failed";
  await assert.rejects(
    () =>
      paymentService.verifyPayment({
        uid,
        razorpayOrderId: order.orderId,
        razorpayPaymentId: "pay_idemp_1",
        razorpaySignature: sig,
      }),
    (err) => err.code === "PAYMENT_NOT_CAPTURED"
  );
  assert.equal((await entitlementService.getEntitlements({ uid })).purchasedCredits.remaining, 0);

  // Now captured -> grants +2 once; repeated verify + webhook grant 0 additional credits
  providerStatus = "captured";
  await paymentService.verifyPayment({
    uid,
    razorpayOrderId: order.orderId,
    razorpayPaymentId: "pay_idemp_1",
    razorpaySignature: sig,
  });
  const secondVerify = await paymentService.verifyPayment({
    uid,
    razorpayOrderId: order.orderId,
    razorpayPaymentId: "pay_idemp_1",
    razorpaySignature: sig,
  });
  assert.equal(secondVerify.alreadyProcessed, true);

  const webhookBody = JSON.stringify({
    event: "payment.captured",
    created_at: 1700000000,
    payload: {
      payment: {
        entity: { id: "pay_idemp_1", order_id: order.orderId, amount: 2000, currency: "INR" },
      },
    },
  });
  const webhookSig = nodeCrypto
    .createHmac("sha256", TEST_WEBHOOK_SECRET)
    .update(webhookBody)
    .digest("hex");
  await paymentService.handleWebhook({
    rawBody: webhookBody,
    signature: webhookSig,
    eventId: "evt_idemp_1",
  });

  const finalEnt = await entitlementService.getEntitlements({ uid });
  assert.equal(finalEnt.purchasedCredits.total, 2);
  assert.equal(finalEnt.purchasedCredits.remaining, 2);
});

test("HTTP router enforces Bearer auth on GET /api/entitlements and POST /api/quotations and returns structured 403 QUOTA_EXCEEDED", async () => {
  const store = createFullInMemoryStore();
  const nowMillis = Date.UTC(2026, 11, 15, 10, 0, 0);
  const paymentService = createPaymentService({
    config: { razorpayKeyId: TEST_KEY_ID, razorpayKeySecret: TEST_KEY_SECRET },
    store,
    nowMs: () => nowMillis,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => nowMillis });
  const handler = createHttpHandler({
    paymentService,
    entitlementService,
    verifyIdToken: async (token) => {
      if (token === "valid_token_a") return { uid: "uid_http_a" };
      throw new Error("Invalid");
    },
  });

  // Unauthenticated rejected with 401
  const res401 = createMockRes();
  await handler({ method: "GET", path: "/api/entitlements", headers: {} }, res401);
  assert.equal(res401.statusCode, 401);

  // Authenticated GET /api/entitlements succeeds
  const res200 = createMockRes();
  await handler(
    { method: "GET", path: "/api/entitlements", headers: { Authorization: "Bearer valid_token_a" } },
    res200
  );
  assert.equal(res200.statusCode, 200);
  assert.equal(res200.body.monthlyFree.allowance, 10);

  // Authenticated POST /api/quotations succeeds with 201
  const res201 = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/quotations",
      headers: { Authorization: "Bearer valid_token_a" },
      body: { quotation: createSampleQuotation(1) },
    },
    res201
  );
  assert.equal(res201.statusCode, 201);
  assert.equal(res201.body.created, true);
  assert.equal(res201.body.entitlement.monthlyFree.used, 1);

  // Exhaust remaining 9 quotes, then verify HTTP 403 response shape
  for (let i = 2; i <= 10; i++) {
    const r = createMockRes();
    await handler(
      {
        method: "POST",
        path: "/api/quotations",
        headers: { Authorization: "Bearer valid_token_a" },
        body: { quotation: createSampleQuotation(i) },
      },
      r
    );
    assert.equal(r.statusCode, 201);
  }

  const res403 = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/quotations",
      headers: { Authorization: "Bearer valid_token_a" },
      body: { quotation: createSampleQuotation(11) },
    },
    res403
  );
  assert.equal(res403.statusCode, 403);
  assert.equal(res403.body.error.code, "QUOTA_EXCEEDED");
  assert.equal(res403.body.error.message, QUOTA_EXCEEDED_MESSAGE);
  assert.equal(res403.body.error.details.entitlement.monthlyFree.remaining, 0);
});

test("POST /api/quotations enforces INR currency, computes exact 2-decimal numeric totals, rejects non-INR, and normalizes duplicate /api paths", async () => {
  const store = createFullInMemoryStore();
  const nowMillis = Date.UTC(2026, 11, 15, 10, 0, 0);
  const paymentService = createPaymentService({
    config: { razorpayKeyId: TEST_KEY_ID, razorpayKeySecret: TEST_KEY_SECRET },
    store,
    nowMs: () => nowMillis,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => nowMillis });
  const handler = createHttpHandler({
    paymentService,
    entitlementService,
    verifyIdToken: async (token) => {
      if (token === "valid_token_inr") return { uid: "uid_http_inr" };
      throw new Error("Invalid");
    },
  });

  // 1. Non-INR currency rejected with 400 UNSUPPORTED_CURRENCY
  const badCurrencyRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/quotations",
      headers: { Authorization: "Bearer valid_token_inr" },
      body: {
        quotation: {
          ...createSampleQuotation(1),
          currency: "USD",
        },
      },
    },
    badCurrencyRes
  );
  assert.equal(badCurrencyRes.statusCode, 400);
  assert.equal(badCurrencyRes.body.error.code, "UNSUPPORTED_CURRENCY");

  // 2. Duplicate /api/api/quotations/ path normalized cleanly + exact 2-decimal numeric totals (no floating-point drift)
  const numericRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/api/quotations/",
      headers: { Authorization: "Bearer valid_token_inr" },
      body: {
        quotation: {
          ...createSampleQuotation(2),
          currency: "INR",
          items: [
            {
              productId: "prod_decimal",
              productName: "Precision Bolt",
              quantity: 3,
              rate: 19.99,
              taxPercent: 18,
            },
          ],
        },
      },
    },
    numericRes
  );
  assert.equal(numericRes.statusCode, 201);
  assert.equal(numericRes.body.quotation.currency, "INR");
  assert.equal(typeof numericRes.body.quotation.subtotal, "number");
  assert.equal(typeof numericRes.body.quotation.taxAmount, "number");
  assert.equal(typeof numericRes.body.quotation.grandTotal, "number");
  assert.equal(numericRes.body.quotation.subtotal, 59.97);
  assert.equal(numericRes.body.quotation.taxAmount, 10.79);
  assert.equal(numericRes.body.quotation.grandTotal, 70.76);
  assert.equal(typeof numericRes.body.quotation.items[0].rate, "number");
  assert.equal(typeof numericRes.body.quotation.items[0].amount, "number");
  assert.equal(numericRes.body.quotation.items[0].amount, 70.76);
});

function createSampleWarranty(seq = 1, overrides = {}) {
  return {
    certificateNumber: `WC-2026-${String(seq).padStart(3, "0")}`,
    issueDate: "2026-12-10",
    customerId: "cust_1",
    customerName: "Acme Corp",
    customerPhone: "+919876543210",
    customerEmail: "acme@example.com",
    customerAddress: "42 Industrial Estate, Pune",
    productId: "prod_1",
    productName: "Heavy Duty Inverter 5kVA",
    productDescription: "Pure sine wave industrial inverter",
    productUnit: "unit",
    productSku: "INV-5K",
    durationYears: 2,
    startDate: "2026-12-10",
    selectedWarrantyTerms: [
      "Standard Manufacturing Coverage: Covers manufacturing defects during warranty period.",
    ],
    notes: "Keep original invoice for warranty service.",
    ...overrides,
  };
}

test("Warranty expiry calculation handles standard years and leap-day Feb 29 clamping deterministically", () => {
  assert.equal(calculateWarrantyExpiryIso("2026-06-15", 3), "2029-06-15");
  assert.equal(calculateWarrantyExpiryIso("2024-02-29", 1), "2025-02-28");
  assert.equal(calculateWarrantyExpiryIso("2024-02-29", 4), "2028-02-29");
  assert.equal(calculateWarrantyExpiryIso("2026-01-01", 5), "2031-01-01");
});

test("Warranty entitlements: Free 5/month IST, 6th blocked even with purchased quotation credits, delete never restores, Premium unlimited, IST reset", async () => {
  const store = createFullInMemoryStore();
  let currentNow = Date.UTC(2026, 11, 10, 10, 0, 0); // Dec 2026 IST
  const entitlementService = createEntitlementService({ store, nowMs: () => currentNow });
  const uid = "uid_warranty_ent";

  // Give user 10 purchased quotation credits to prove they NEVER unlock warranty certificates
  store.users.set(uid, {
    userId: uid,
    subscriptionPlan: "PER_QUOTATION",
    paidQuotationCredits: 10,
    purchasedCreditsTotal: 10,
    purchasedCreditsConsumed: 0,
  });

  // 1. Create 5 free warranty certificates
  const createdIds = [];
  for (let i = 1; i <= 5; i++) {
    const res = await entitlementService.createAuthorizedWarranty({
      uid,
      warranty: createSampleWarranty(i),
      idempotencyKey: `key_free_${i}`,
    });
    assert.equal(res.alreadyExisted, false);
    assert.equal(res.entitlementTypeUsed, ENTITLEMENT_TYPE_FREE);
    assert.equal(res.warranty.expiryDate, "2028-12-10");
    assert.equal(res.entitlement.warranty.monthlyFree.used, i);
    assert.equal(res.entitlement.warranty.monthlyFree.remaining, 5 - i);
    assert.equal(res.entitlement.purchasedCredits.remaining, 10); // Quotation credits untouched!
    createdIds.push(res.warranty.id);
  }

  // 2. 6th warranty blocked with 403 WARRANTY_QUOTA_EXCEEDED even with 10 quotation credits
  await assert.rejects(
    () =>
      entitlementService.createAuthorizedWarranty({
        uid,
        warranty: createSampleWarranty(6),
        idempotencyKey: "key_free_6",
      }),
    (err) => {
      assert.equal(err.status, 403);
      assert.equal(err.code, "WARRANTY_QUOTA_EXCEEDED");
      assert.equal(err.message, WARRANTY_QUOTA_EXCEEDED_MESSAGE);
      assert.equal(err.details.entitlement.warranty.canCreateWarranty, false);
      assert.equal(err.details.entitlement.purchasedCredits.remaining, 10);
      return true;
    }
  );

  // 3. Deleting all 5 certificates NEVER restores warranty monthly usage
  for (const wid of createdIds) {
    store.deleteWarrantyDocument(uid, wid);
  }
  assert.equal(store.listUserWarranties(uid).length, 0);
  const afterDelete = await entitlementService.getEntitlements({ uid });
  assert.equal(afterDelete.warranty.monthlyFree.used, 5);
  assert.equal(afterDelete.warranty.monthlyFree.remaining, 0);
  assert.equal(afterDelete.warranty.canCreateWarranty, false);

  // 4. Activate Monthly Premium -> unlocks unlimited warranties without consuming free slots
  store.users.set(uid, {
    ...store.users.get(uid),
    subscriptionPlan: PLAN_MONTHLY_PREMIUM,
    subscriptionStartedAtMillis: currentNow,
    subscriptionExpiresAtMillis: currentNow + THIRTY_DAYS_MS,
  });
  const premW = await entitlementService.createAuthorizedWarranty({
    uid,
    warranty: createSampleWarranty(7, { durationYears: 5, startDate: "2026-12-15" }),
    idempotencyKey: "key_prem_7",
  });
  assert.equal(premW.entitlementTypeUsed, ENTITLEMENT_TYPE_PREMIUM);
  assert.equal(premW.warranty.expiryDate, "2031-12-15");
  assert.equal(premW.entitlement.warranty.unlimited, true);
  assert.equal(premW.entitlement.warranty.monthlyFree.used, 5);

  // 5. Advance into Jan 2027 IST after Premium expires -> Free 5/month resets cleanly
  currentNow = Date.UTC(2027, 0, 15, 10, 0, 0);
  const janSnap = await entitlementService.getEntitlements({ uid });
  assert.equal(janSnap.period.periodId, "2027-01");
  assert.equal(janSnap.premium.active, false);
  assert.equal(janSnap.warranty.monthlyFree.used, 0);
  assert.equal(janSnap.warranty.monthlyFree.remaining, 5);
  assert.equal(janSnap.warranty.canCreateWarranty, true);
});

test("HTTP POST /api/warranties enforces Bearer auth, supports idempotent replay (200) without double consumption, and returns 403 when exhausted", async () => {
  const store = createFullInMemoryStore();
  const nowMillis = Date.UTC(2026, 11, 15, 10, 0, 0);
  const paymentService = createPaymentService({
    config: { razorpayKeyId: TEST_KEY_ID, razorpayKeySecret: TEST_KEY_SECRET },
    store,
    nowMs: () => nowMillis,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => nowMillis });
  const handler = createHttpHandler({
    paymentService,
    entitlementService,
    verifyIdToken: async (token) => {
      if (token === "valid_warranty_token") return { uid: "uid_http_warranty" };
      throw new Error("Invalid");
    },
  });

  // Unauthenticated rejected with 401
  const res401 = createMockRes();
  await handler({ method: "POST", path: "/api/warranties", headers: {}, body: {} }, res401);
  assert.equal(res401.statusCode, 401);

  // First creation with X-Idempotency-Key returns 201 and consumes 1 slot
  const res201 = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/warranties",
      headers: {
        Authorization: "Bearer valid_warranty_token",
        "X-Idempotency-Key": "wc_idemp_retry_01",
      },
      body: { warranty: createSampleWarranty(1, { startDate: "2024-02-29", durationYears: 1 }) },
    },
    res201
  );
  assert.equal(res201.statusCode, 201);
  assert.equal(res201.body.created, true);
  assert.equal(res201.body.alreadyExisted, false);
  assert.equal(res201.body.warranty.expiryDate, "2025-02-28");
  assert.equal(res201.body.entitlement.warranty.monthlyFree.used, 1);

  // Duplicate retry with same X-Idempotency-Key returns 200, same warranty ID, and STILL 1 slot used
  const resReplay = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/warranties",
      headers: {
        Authorization: "Bearer valid_warranty_token",
        "X-Idempotency-Key": "wc_idemp_retry_01",
      },
      body: { warranty: createSampleWarranty(1, { startDate: "2024-02-29", durationYears: 1 }) },
    },
    resReplay
  );
  assert.equal(resReplay.statusCode, 200);
  assert.equal(resReplay.body.alreadyExisted, true);
  assert.equal(resReplay.body.warranty.id, res201.body.warranty.id);
  assert.equal(resReplay.body.entitlement.warranty.monthlyFree.used, 1);

  // Create remaining 4 warranties (total 5), then 6th returns 403 WARRANTY_QUOTA_EXCEEDED
  for (let i = 2; i <= 5; i++) {
    const r = createMockRes();
    await handler(
      {
        method: "POST",
        path: "/api/warranties",
        headers: {
          Authorization: "Bearer valid_warranty_token",
          "X-Idempotency-Key": `wc_idemp_${i}`,
        },
        body: { warranty: createSampleWarranty(i) },
      },
      r
    );
    assert.equal(r.statusCode, 201);
  }

  const res403 = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/warranties",
      headers: {
        Authorization: "Bearer valid_warranty_token",
        "X-Idempotency-Key": "wc_idemp_6",
      },
      body: { warranty: createSampleWarranty(6) },
    },
    res403
  );
  assert.equal(res403.statusCode, 403);
  assert.equal(res403.body.error.code, "WARRANTY_QUOTA_EXCEEDED");
  assert.equal(res403.body.error.details.entitlement.warranty.monthlyFree.remaining, 0);
});

test("HTTP GET & PATCH /api/warranties/:id loads and updates ALL warranty fields (including quantity, rate, invoice amount), preserves untouched fields, and enforces 7-day restriction", async () => {
  const store = createFullInMemoryStore();
  const createdAtMillis = Date.UTC(2026, 11, 10, 10, 0, 0);
  let currentNow = createdAtMillis;
  const paymentService = createPaymentService({
    config: {
      razorpayKeyId: TEST_KEY_ID,
      razorpayKeySecret: TEST_KEY_SECRET,
      razorpayWebhookSecret: TEST_WEBHOOK_SECRET,
    },
    store,
    razorpayClient: {},
    nowMs: () => currentNow,
  });
  const entitlementService = createEntitlementService({ store, nowMs: () => currentNow });
  const handler = createHttpHandler({
    paymentService,
    entitlementService,
    verifyIdToken: async (token) => {
      if (token === "edit_warranty_token") return { uid: "uid_edit_warranty" };
      throw new Error("Invalid");
    },
  });

  // Seed an original quotation/invoice so we can verify it is untouched after warranty creation & edits
  const origQuoteRes = await entitlementService.createAuthorizedQuotation({
    uid: "uid_edit_warranty",
    quotation: createSampleQuotation(1),
  });
  const quotationBefore = JSON.stringify(store.listUserQuotations("uid_edit_warranty"));

  // Create warranty with historical invoice quantity, unit, rate, and original invoice amount
  const createRes = createMockRes();
  await handler(
    {
      method: "POST",
      path: "/api/warranties",
      headers: {
        Authorization: "Bearer edit_warranty_token",
        "X-Idempotency-Key": "wc_edit_case_1",
      },
      body: {
        warranty: createSampleWarranty(1, {
          startDate: "2026-12-10",
          durationYears: 2,
          productUnit: "Sq. Ft.",
          sourceQuotationId: origQuoteRes.quotation.id,
          sourceInvoiceNumber: "INV-2026-001",
          sourceInvoiceLineIndex: 0,
          coveredQuantity: 500,
          originalUnitRate: 6,
          originalInvoiceAmount: 3000,
          invoiceTaxPercent: 0,
        }),
      },
    },
    createRes
  );
  assert.equal(createRes.statusCode, 201);
  const createdId = createRes.body.warranty.id;
  assert.equal(createRes.body.warranty.coveredQuantity, 500);
  assert.equal(createRes.body.warranty.originalUnitRate, 6);
  assert.equal(createRes.body.warranty.originalInvoiceAmount, 3000);
  assert.equal(createRes.body.warranty.expiryDate, "2028-12-10");
  assert.equal(store.listUserWarranties("uid_edit_warranty").length, 1);

  // Test A: GET /api/warranties/:id returns all saved fields and 7-day edit window metadata
  const getRes = createMockRes();
  await handler(
    {
      method: "GET",
      path: `/api/warranties/${createdId}`,
      headers: { Authorization: "Bearer edit_warranty_token" },
    },
    getRes
  );
  assert.equal(getRes.statusCode, 200);
  assert.equal(getRes.body.warranty.id, createdId);
  assert.equal(getRes.body.warranty.coveredQuantity, 500);
  assert.equal(getRes.body.warranty.originalUnitRate, 6);
  assert.equal(getRes.body.warranty.originalInvoiceAmount, 3000);
  assert.equal(getRes.body.warranty.productUnit, "Sq. Ft.");
  assert.equal(getRes.body.isEditable, true);
  assert.equal(getRes.body.editDeadlineMillis, createdAtMillis + SEVEN_DAYS_MS);

  // Test B: Full-field PATCH within 7 days updates quantity, rate, invoice amount, customer, product, dates, duration, terms, and notes
  currentNow = createdAtMillis + 3 * 24 * 60 * 60 * 1000; // Day 3 (< 7 days)
  const patchRes = createMockRes();
  await handler(
    {
      method: "PATCH",
      path: `/api/warranties/${createdId}`,
      headers: { Authorization: "Bearer edit_warranty_token" },
      body: {
        certificateNumber: "WC-2026-001-REV",
        customerName: "Aarav Mehta Updated",
        customerCompanyName: "Vertex Architecture",
        customerPhone: "+919900112233",
        customerEmail: "updated@vertex.in",
        customerAddress: "900 BKC Tower, Mumbai",
        productName: "Epoxy Floor Coating Pro",
        productSku: "EPX-900",
        productUnit: "Sq. M.",
        issueDate: "2026-12-11",
        startDate: "2026-12-12",
        durationYears: 5,
        sourceInvoiceNumber: "INV-2026-001-A",
        coveredQuantity: 750,
        originalUnitRate: 12.5,
        originalInvoiceAmount: 11062.5,
        invoiceTaxPercent: 18,
        selectedWarrantyTerms: ["Updated Clause: 5-year waterproofing warranty."],
        notes: "Revised serial #SN-99",
      },
    },
    patchRes
  );
  assert.equal(patchRes.statusCode, 200);
  assert.equal(patchRes.body.updated, true);
  assert.equal(patchRes.body.fullFieldEditSupported, true);
  assert.equal(patchRes.body.warranty.id, createdId);
  assert.equal(patchRes.body.warranty.certificateNumber, "WC-2026-001-REV");
  assert.equal(patchRes.body.warranty.customerName, "Aarav Mehta Updated");
  assert.equal(patchRes.body.warranty.customerCompanyName, "Vertex Architecture");
  assert.equal(patchRes.body.warranty.customerAddress, "900 BKC Tower, Mumbai");
  assert.equal(patchRes.body.warranty.productName, "Epoxy Floor Coating Pro");
  assert.equal(patchRes.body.warranty.productSku, "EPX-900");
  assert.equal(patchRes.body.warranty.productUnit, "Sq. M.");
  assert.equal(patchRes.body.warranty.issueDate, "2026-12-11");
  assert.equal(patchRes.body.warranty.startDate, "2026-12-12");
  assert.equal(patchRes.body.warranty.durationYears, 5);
  assert.equal(patchRes.body.warranty.expiryDate, "2031-12-12");
  assert.equal(patchRes.body.warranty.sourceInvoiceNumber, "INV-2026-001-A");
  assert.equal(patchRes.body.warranty.coveredQuantity, 750);
  assert.equal(patchRes.body.warranty.originalUnitRate, 12.5);
  assert.equal(patchRes.body.warranty.originalInvoiceAmount, 11062.5);
  assert.equal(patchRes.body.warranty.invoiceTaxPercent, 18);
  assert.deepEqual(patchRes.body.warranty.selectedWarrantyTerms, [
    "Updated Clause: 5-year waterproofing warranty.",
  ]);
  assert.equal(patchRes.body.warranty.notes, "Revised serial #SN-99");
  // Immutable audit fields preserved, no duplicate created, quota unchanged, original quotation untouched
  assert.equal(patchRes.body.warranty.entitlementType, ENTITLEMENT_TYPE_FREE);
  assert.equal(store.listUserWarranties("uid_edit_warranty").length, 1);
  const entAfterEdit = await entitlementService.getEntitlements({ uid: "uid_edit_warranty" });
  assert.equal(entAfterEdit.warranty.monthlyFree.used, 1);
  assert.equal(JSON.stringify(store.listUserQuotations("uid_edit_warranty")), quotationBefore);

  // Test C: Single-field PATCH preserves all other fields AND explicit null clears optional numeric field without coercing to 0
  currentNow = createdAtMillis + SEVEN_DAYS_MS; // Exact 7-day boundary (inclusive)
  const singleFieldRes = createMockRes();
  await handler(
    {
      method: "PATCH",
      path: `/api/warranties/${createdId}`,
      headers: { Authorization: "Bearer edit_warranty_token" },
      body: {
        notes: "Single-field update on exact day 7",
        invoiceTaxPercent: null,
      },
    },
    singleFieldRes
  );
  assert.equal(singleFieldRes.statusCode, 200);
  assert.equal(singleFieldRes.body.warranty.notes, "Single-field update on exact day 7");
  assert.equal(singleFieldRes.body.warranty.coveredQuantity, 750);
  assert.equal(singleFieldRes.body.warranty.originalUnitRate, 12.5);
  assert.equal(singleFieldRes.body.warranty.originalInvoiceAmount, 11062.5);
  assert.equal(singleFieldRes.body.warranty.customerName, "Aarav Mehta Updated");
  assert.equal(singleFieldRes.body.warranty.durationYears, 5);
  assert.equal(singleFieldRes.body.warranty.invoiceTaxPercent, undefined);

  // Test D & E: 1 millisecond past 7 days -> GET reports isEditable=false and direct PATCH is REJECTED with 403 WARRANTY_EDIT_WINDOW_EXPIRED
  currentNow = createdAtMillis + SEVEN_DAYS_MS + 1;
  const expiredGetRes = createMockRes();
  await handler(
    {
      method: "GET",
      path: `/api/warranties/${createdId}`,
      headers: { Authorization: "Bearer edit_warranty_token" },
    },
    expiredGetRes
  );
  assert.equal(expiredGetRes.statusCode, 200);
  assert.equal(expiredGetRes.body.isEditable, false);

  const expiredPatchRes = createMockRes();
  await handler(
    {
      method: "PATCH",
      path: `/api/warranties/${createdId}`,
      headers: { Authorization: "Bearer edit_warranty_token" },
      body: {
        coveredQuantity: 999,
        notes: "Attempted edit after 7 days",
      },
    },
    expiredPatchRes
  );
  assert.equal(expiredPatchRes.statusCode, 403);
  assert.equal(expiredPatchRes.body.error.code, "WARRANTY_EDIT_WINDOW_EXPIRED");
  assert.equal(expiredPatchRes.body.error.message, WARRANTY_EDIT_WINDOW_EXPIRED_MESSAGE);

  // Verify database record was NOT mutated by rejected request
  const afterRejected = await store.getWarranty("uid_edit_warranty", createdId);
  assert.equal(afterRejected.coveredQuantity, 750);
  assert.equal(afterRejected.notes, "Single-field update on exact day 7");

  // Validation rejects invalid duration (0) and unknown warranty ID (404)
  currentNow = createdAtMillis + 1000;
  const badDurRes = createMockRes();
  await handler(
    {
      method: "PATCH",
      path: `/api/warranties/${createdId}`,
      headers: { Authorization: "Bearer edit_warranty_token" },
      body: { durationYears: 0 },
    },
    badDurRes
  );
  assert.equal(badDurRes.statusCode, 400);
  assert.equal(badDurRes.body.error.code, "INVALID_WARRANTY_UPDATE");

  const notFoundRes = createMockRes();
  await handler(
    {
      method: "PATCH",
      path: "/api/warranties/does_not_exist",
      headers: { Authorization: "Bearer edit_warranty_token" },
      body: { durationYears: 3 },
    },
    notFoundRes
  );
  assert.equal(notFoundRes.statusCode, 404);
  assert.equal(notFoundRes.body.error.code, "WARRANTY_NOT_FOUND");

  // Query-targeted GET & PATCH /api/warranties?id=... also work cleanly alongside /api/warranties/:id
  const queryPatchRes = createMockRes();
  await handler(
    {
      method: "PATCH",
      path: "/api/warranties",
      url: `/api/warranties?id=${createdId}`,
      headers: { Authorization: "Bearer edit_warranty_token" },
      body: { notes: "Updated via query id" },
    },
    queryPatchRes
  );
  assert.equal(queryPatchRes.statusCode, 200);
  assert.equal(queryPatchRes.body.fullFieldEditSupported, true);
  assert.equal(queryPatchRes.body.warranty.notes, "Updated via query id");
  assert.equal(queryPatchRes.body.warranty.coveredQuantity, 750);

  // Verify functions/vercel.json defines the catch-all /api/(.*) -> /api/[...path] rewrite
  const fs = require("node:fs");
  const path = require("node:path");
  const vercelConfig = JSON.parse(
    fs.readFileSync(path.join(__dirname, "..", "vercel.json"), "utf8")
  );
  assert.ok(
    Array.isArray(vercelConfig.rewrites) &&
      vercelConfig.rewrites.some(
        (r) => r.source === "/api/(.*)" && r.destination === "/api/[...path]"
      ),
    "functions/vercel.json must rewrite /api/(.*) to /api/[...path]"
  );
});




