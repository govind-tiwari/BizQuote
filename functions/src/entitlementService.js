"use strict";

const { PaymentHttpError, PLAN_MONTHLY_PREMIUM } = require("./paymentService");

const FREE_MONTHLY_QUOTA = 10;
const FREE_MONTHLY_WARRANTY_QUOTA = 5;
const CURRENCY_INR = "INR";
const IST_TIMEZONE = "Asia/Kolkata";
const IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000; // UTC+05:30 (India has no DST)
const ONE_DAY_MS = 24 * 60 * 60 * 1000;
const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const ENTITLEMENT_TYPE_PREMIUM = "PREMIUM_MEMBERSHIP";
const ENTITLEMENT_TYPE_FREE = "FREE_MONTHLY";
const ENTITLEMENT_TYPE_CREDIT = "PURCHASED_CREDIT";

const QUOTA_EXCEEDED_MESSAGE =
  "You have used all 10 free quotations for this month. Purchase additional quotation credits or upgrade to Monthly Premium to continue creating quotations.";

const WARRANTY_QUOTA_EXCEEDED_MESSAGE =
  "You have used all 5 free warranty certificates for this month. Upgrade to Monthly Premium for unlimited warranty certificates.";

const ALLOWED_QUOTATION_STATUSES = new Set([
  "DRAFT",
  "SENT",
  "ACCEPTED",
  "INVOICED",
  "REJECTED",
  "DECLINED",
]);

/**
 * Computes the server-authoritative calendar month period in Asia/Kolkata (IST).
 * Period resets at 00:00:00.000 IST on the 1st of every month.
 */
function getIstMonthlyPeriod(nowMillis = Date.now()) {
  const safeNow = Number.isFinite(nowMillis) ? Math.floor(nowMillis) : Date.now();
  const istShifted = new Date(safeNow + IST_OFFSET_MS);
  const year = istShifted.getUTCFullYear();
  const monthIndex = istShifted.getUTCMonth(); // 0..11
  const periodId = `${year}-${String(monthIndex + 1).padStart(2, "0")}`;
  const periodStartMillis = Date.UTC(year, monthIndex, 1, 0, 0, 0, 0) - IST_OFFSET_MS;
  const periodEndMillis = Date.UTC(year, monthIndex + 1, 1, 0, 0, 0, 0) - IST_OFFSET_MS;

  return {
    periodId,
    timezone: IST_TIMEZONE,
    periodStartMillis,
    periodEndMillis,
  };
}

function formatIstDateIso(nowMillis = Date.now()) {
  const safeNow = Number.isFinite(nowMillis) ? Math.floor(nowMillis) : Date.now();
  const istShifted = new Date(safeNow + IST_OFFSET_MS);
  const year = istShifted.getUTCFullYear();
  const month = String(istShifted.getUTCMonth() + 1).padStart(2, "0");
  const day = String(istShifted.getUTCDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function parseIsoDateParts(isoDate) {
  const trimmed = String(isoDate || "").trim();
  if (!ISO_DATE_REGEX.test(trimmed)) return null;
  const [yStr, mStr, dStr] = trimmed.split("-");
  const year = Number(yStr);
  const month = Number(mStr);
  const day = Number(dStr);
  if (month < 1 || month > 12 || day < 1 || day > 31) return null;
  const check = new Date(Date.UTC(year, month - 1, day));
  if (
    check.getUTCFullYear() !== year ||
    check.getUTCMonth() !== month - 1 ||
    check.getUTCDate() !== day
  ) {
    return null;
  }
  return { year, month, day };
}

function calculateWarrantyExpiryIso(startDateIso, durationYears) {
  const parts = parseIsoDateParts(startDateIso);
  if (!parts) {
    throw new PaymentHttpError(
      400,
      "INVALID_WARRANTY_PAYLOAD",
      "Valid warranty start date (YYYY-MM-DD) is required."
    );
  }
  const safeYears = Math.floor(Number(durationYears));
  if (!Number.isFinite(safeYears) || safeYears < 1 || safeYears > 99) {
    throw new PaymentHttpError(
      400,
      "INVALID_WARRANTY_PAYLOAD",
      "Warranty duration must be an integer between 1 and 99 years."
    );
  }
  const targetYear = parts.year + safeYears;
  const lastDayOfTargetMonth = new Date(Date.UTC(targetYear, parts.month, 0)).getUTCDate();
  const clampedDay = Math.min(parts.day, lastDayOfTargetMonth);
  return `${String(targetYear).padStart(4, "0")}-${String(parts.month).padStart(2, "0")}-${String(
    clampedDay
  ).padStart(2, "0")}`;
}

/**
 * Pure entitlement state calculator shared by GET /api/entitlements, POST /api/quotations,
 * and POST /api/warranties. Never derives usage counts from document collections.
 */
function computeEntitlementSnapshot({
  userData = {},
  monthlyUsage = null,
  warrantyMonthlyUsage = null,
  nowMillis = Date.now(),
  period = getIstMonthlyPeriod(nowMillis),
}) {
  const safeUser = userData && typeof userData === "object" ? userData : {};
  const safeUsage =
    monthlyUsage && typeof monthlyUsage === "object" && monthlyUsage.periodId === period.periodId
      ? monthlyUsage
      : {};
  const safeWarrantyUsage =
    warrantyMonthlyUsage &&
    typeof warrantyMonthlyUsage === "object" &&
    warrantyMonthlyUsage.periodId === period.periodId
      ? warrantyMonthlyUsage
      : {};

  const subscriptionPlan = String(safeUser.subscriptionPlan || "FREE").trim().toUpperCase() || "FREE";
  const subscriptionStartedAtMillis = Math.max(0, Number(safeUser.subscriptionStartedAtMillis || 0));
  const subscriptionExpiresAtMillis = Math.max(0, Number(safeUser.subscriptionExpiresAtMillis || 0));

  const isPremiumActive =
    subscriptionPlan === PLAN_MONTHLY_PREMIUM && subscriptionExpiresAtMillis > nowMillis;
  const isPremiumExpired =
    !isPremiumActive && subscriptionExpiresAtMillis > 0 && subscriptionExpiresAtMillis <= nowMillis;
  const premiumStatus = isPremiumActive ? "ACTIVE" : isPremiumExpired ? "EXPIRED" : "NONE";
  const premiumRemainingMillis = isPremiumActive
    ? Math.max(0, subscriptionExpiresAtMillis - nowMillis)
    : 0;
  const premiumRemainingDays = isPremiumActive
    ? Math.max(1, Math.ceil(premiumRemainingMillis / ONE_DAY_MS))
    : 0;

  const freeAllowance = FREE_MONTHLY_QUOTA;
  const freeUsed = Math.max(0, Math.floor(Number(safeUsage.freeUsed || 0)));
  const freeRemaining = Math.max(0, freeAllowance - freeUsed);
  const totalCreatedInPeriod = Math.max(
    freeUsed,
    Math.floor(Number(safeUsage.totalCreatedInPeriod || 0))
  );
  const premiumCreatedInPeriod = Math.max(
    0,
    Math.floor(Number(safeUsage.premiumCreatedInPeriod || 0))
  );
  const creditCreatedInPeriod = Math.max(
    0,
    Math.floor(Number(safeUsage.creditCreatedInPeriod || 0))
  );

  const warrantyFreeAllowance = FREE_MONTHLY_WARRANTY_QUOTA;
  const warrantyFreeUsed = Math.max(0, Math.floor(Number(safeWarrantyUsage.freeUsed || 0)));
  const warrantyFreeRemaining = Math.max(0, warrantyFreeAllowance - warrantyFreeUsed);
  const warrantyTotalCreatedInPeriod = Math.max(
    warrantyFreeUsed,
    Math.floor(Number(safeWarrantyUsage.totalCreatedInPeriod || 0))
  );
  const warrantyPremiumCreatedInPeriod = Math.max(
    0,
    Math.floor(Number(safeWarrantyUsage.premiumCreatedInPeriod || 0))
  );
  // Quotation credits NEVER unlock warranty certificates.
  const canCreateWarranty = isPremiumActive || warrantyFreeRemaining > 0;

  const purchasedCreditsRemaining = Math.max(
    0,
    Math.floor(Number(safeUser.paidQuotationCredits || 0))
  );
  const purchasedCreditsConsumed = Math.max(
    0,
    Math.floor(Number(safeUser.purchasedCreditsConsumed || 0))
  );
  const purchasedCreditsTotal = Math.max(
    purchasedCreditsRemaining + purchasedCreditsConsumed,
    Math.floor(Number(safeUser.purchasedCreditsTotal || 0))
  );

  const canCreateQuotation = isPremiumActive || freeRemaining > 0 || purchasedCreditsRemaining > 0;
  const totalAvailableQuotations = isPremiumActive
    ? null
    : freeRemaining + purchasedCreditsRemaining;
  const effectivePlan = isPremiumActive
    ? PLAN_MONTHLY_PREMIUM
    : purchasedCreditsRemaining > 0
      ? "CREDITS"
      : "FREE";

  return {
    serverTimeMillis: nowMillis,
    period,
    effectivePlan,
    subscriptionPlan,
    subscriptionStartedAtMillis,
    subscriptionExpiresAtMillis,
    paidQuotationCredits: purchasedCreditsRemaining,
    canCreateQuotation,
    unlimited: isPremiumActive,
    totalAvailableQuotations,
    premium: {
      active: isPremiumActive,
      status: premiumStatus,
      startedAtMillis: subscriptionStartedAtMillis,
      expiresAtMillis: subscriptionExpiresAtMillis,
      remainingMillis: premiumRemainingMillis,
      remainingDays: premiumRemainingDays,
    },
    monthlyFree: {
      allowance: freeAllowance,
      used: freeUsed,
      remaining: freeRemaining,
      totalCreatedInPeriod,
      premiumCreatedInPeriod,
      creditCreatedInPeriod,
    },
    purchasedCredits: {
      total: purchasedCreditsTotal,
      consumed: purchasedCreditsConsumed,
      remaining: purchasedCreditsRemaining,
    },
    warranty: {
      unlimited: isPremiumActive,
      canCreateWarranty,
      monthlyFree: {
        allowance: warrantyFreeAllowance,
        used: warrantyFreeUsed,
        remaining: warrantyFreeRemaining,
        totalCreatedInPeriod: warrantyTotalCreatedInPeriod,
        premiumCreatedInPeriod: warrantyPremiumCreatedInPeriod,
      },
    },
  };
}

function roundInr(value) {
  const num = Number(value);
  if (!Number.isFinite(num) || num <= 0) return 0;
  return Math.round((num + Number.EPSILON) * 100) / 100;
}

function roundQuantity(value) {
  const num = Number(value);
  if (!Number.isFinite(num) || num <= 0) return 0;
  return Math.round((num + Number.EPSILON) * 10000) / 10000;
}

function toFiniteNonNegative(value, fallback = 0) {
  if (typeof value === "string") {
    const cleaned = value.trim().replace(/[₹,]/g, "").replace(/^INR\s*/i, "").trim();
    if (!cleaned) return fallback;
    const parsed = Number(cleaned);
    if (!Number.isFinite(parsed) || parsed < 0) return fallback;
    return parsed;
  }
  const num = Number(value);
  if (!Number.isFinite(num) || num < 0) return fallback;
  return num;
}

function sanitizeLineItem(item, index) {
  if (!item || typeof item !== "object") {
    throw new PaymentHttpError(
      400,
      "INVALID_QUOTATION_PAYLOAD",
      `Line item #${index + 1} must be an object.`
    );
  }
  const productName = String(item.productName || "").trim().slice(0, 120);
  if (!productName) {
    throw new PaymentHttpError(
      400,
      "INVALID_QUOTATION_PAYLOAD",
      `Line item #${index + 1} requires a productName.`
    );
  }
  const quantity = roundQuantity(toFiniteNonNegative(item.quantity, -1));
  if (quantity <= 0) {
    throw new PaymentHttpError(
      400,
      "INVALID_QUOTATION_PAYLOAD",
      `Line item #${index + 1} quantity must be greater than 0.`
    );
  }
  const rate = roundInr(toFiniteNonNegative(item.rate, 0));
  const taxPercent = roundInr(Math.min(100, toFiniteNonNegative(item.taxPercent, 0)));
  const base = roundInr(quantity * rate);
  const lineTax = roundInr((base * taxPercent) / 100);
  const computedAmount = roundInr(base + lineTax);
  const parsedAmount =
    item.amount !== undefined ? toFiniteNonNegative(item.amount, -1) : -1;
  const amount = parsedAmount >= 0 ? roundInr(parsedAmount) : computedAmount;

  return {
    productId: String(item.productId || "custom").trim().slice(0, 128) || "custom",
    productName,
    description: String(item.description || "").trim().slice(0, 400),
    unit: String(item.unit || "pcs").trim().slice(0, 30) || "pcs",
    quantity,
    rate,
    taxPercent,
    amount,
  };
}

/**
 * Validates and sanitizes an incoming quotation payload before creating it on the backend.
 * Standardizes currency to INR and preserves strict finite numeric types rounded to 2 decimals.
 */
function sanitizeQuotationPayload(raw, nowMillis = Date.now()) {
  if (!raw || typeof raw !== "object") {
    throw new PaymentHttpError(400, "INVALID_QUOTATION_PAYLOAD", "Quotation payload is required.");
  }

  const rawCurrency = String(raw.currency || "").trim().toUpperCase();
  if (rawCurrency && rawCurrency !== CURRENCY_INR) {
    throw new PaymentHttpError(
      400,
      "UNSUPPORTED_CURRENCY",
      `Unsupported currency '${rawCurrency}'. BizQuote supports INR only.`
    );
  }

  const customerName = String(raw.customerName || "").trim().slice(0, 120);
  if (!customerName) {
    throw new PaymentHttpError(400, "INVALID_QUOTATION_PAYLOAD", "Customer name is required.");
  }

  const rawItems = Array.isArray(raw.items) ? raw.items : [];
  if (rawItems.length < 1 || rawItems.length > 50) {
    throw new PaymentHttpError(
      400,
      "INVALID_QUOTATION_PAYLOAD",
      "Quotation must contain between 1 and 50 line items."
    );
  }
  const items = rawItems.map((item, idx) => sanitizeLineItem(item, idx));

  const quoteNumber =
    String(raw.quoteNumber || "").trim().slice(0, 50) || `QT-${nowMillis % 100000}`;

  const rawStatus = String(raw.status || "SENT").trim().toUpperCase();
  const status = ALLOWED_QUOTATION_STATUSES.has(rawStatus) ? rawStatus : "SENT";

  const selectedTerms = (Array.isArray(raw.selectedTerms) ? raw.selectedTerms : [])
    .slice(0, 30)
    .map((t) => String(t || "").trim().slice(0, 1000))
    .filter(Boolean);

  const invoiceTerms = (Array.isArray(raw.invoiceTerms) ? raw.invoiceTerms : [])
    .slice(0, 30)
    .map((t) => String(t || "").trim().slice(0, 1000))
    .filter(Boolean);

  const computedSubtotal = roundInr(
    items.reduce((sum, item) => sum + roundInr(item.quantity * item.rate), 0)
  );
  const computedTax = roundInr(
    items.reduce(
      (sum, item) => sum + roundInr((roundInr(item.quantity * item.rate) * item.taxPercent) / 100),
      0
    )
  );
  const subtotal = roundInr(
    raw.subtotal !== undefined ? toFiniteNonNegative(raw.subtotal, computedSubtotal) : computedSubtotal
  );
  const taxAmount = roundInr(
    raw.taxAmount !== undefined ? toFiniteNonNegative(raw.taxAmount, computedTax) : computedTax
  );
  const discountAmount = roundInr(toFiniteNonNegative(raw.discountAmount, 0));
  const computedGrandTotal = roundInr(Math.max(0, subtotal + taxAmount - discountAmount));
  const grandTotal = roundInr(
    raw.grandTotal !== undefined
      ? toFiniteNonNegative(raw.grandTotal, computedGrandTotal)
      : computedGrandTotal
  );

  return {
    quoteNumber,
    currency: CURRENCY_INR,
    customerId: String(raw.customerId || "custom_client").trim().slice(0, 128) || "custom_client",
    customerName,
    customerPhone: String(raw.customerPhone || "").trim().slice(0, 40),
    customerEmail: String(raw.customerEmail || "").trim().slice(0, 120),
    customerAddress: String(raw.customerAddress || "").trim().slice(0, 300),
    status,
    validUntil: String(raw.validUntil || "").trim().slice(0, 40),
    items,
    selectedTerms,
    invoiceNumber: String(raw.invoiceNumber || "").trim().slice(0, 50),
    invoiceDate: String(raw.invoiceDate || "").trim().slice(0, 40),
    invoiceTerms,
    subtotal,
    taxAmount,
    discountAmount,
    grandTotal,
    notes: String(raw.notes || "").trim().slice(0, 500),
  };
}

/**
 * Validates and sanitizes an incoming warranty certificate payload.
 * Server-computes expiryDate deterministically from startDate + durationYears.
 */
function sanitizeWarrantyPayload(raw, nowMillis = Date.now()) {
  if (!raw || typeof raw !== "object") {
    throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Warranty payload is required.");
  }

  const customerName = String(raw.customerName || "").trim().slice(0, 120);
  if (!customerName) {
    throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Customer name is required.");
  }

  const customerAddress = String(raw.customerAddress || "").trim().slice(0, 300);
  if (!customerAddress) {
    throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Customer address is required.");
  }

  const productName = String(raw.productName || "").trim().slice(0, 120);
  if (!productName) {
    throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Product name is required.");
  }

  const rawDuration = Number(raw.durationYears);
  if (!Number.isInteger(rawDuration) || rawDuration < 1 || rawDuration > 99) {
    throw new PaymentHttpError(
      400,
      "INVALID_WARRANTY_PAYLOAD",
      "Warranty duration must be a whole number between 1 and 99 years."
    );
  }

  const todayIso = formatIstDateIso(nowMillis);
  const issueDate = String(raw.issueDate || "").trim() || todayIso;
  if (!parseIsoDateParts(issueDate)) {
    throw new PaymentHttpError(
      400,
      "INVALID_WARRANTY_PAYLOAD",
      "Issue date must be in YYYY-MM-DD format."
    );
  }

  const startDate = String(raw.startDate || "").trim() || issueDate;
  if (!parseIsoDateParts(startDate)) {
    throw new PaymentHttpError(
      400,
      "INVALID_WARRANTY_PAYLOAD",
      "Warranty start date must be in YYYY-MM-DD format."
    );
  }

  const expiryDate = calculateWarrantyExpiryIso(startDate, rawDuration);
  const yearPrefix = issueDate.slice(0, 4);
  const fallbackNumber = `WC-${yearPrefix}-${String(Math.floor(nowMillis / 1000) % 100000).padStart(
    5,
    "0"
  )}`;
  const certificateNumber = String(raw.certificateNumber || "").trim().slice(0, 50) || fallbackNumber;

  const selectedWarrantyTerms = (
    Array.isArray(raw.selectedWarrantyTerms) ? raw.selectedWarrantyTerms : []
  )
    .slice(0, 30)
    .map((t) => String(t || "").trim().slice(0, 1000))
    .filter(Boolean);

  const idempotencyKey = String(raw.idempotencyKey || "")
    .trim()
    .replace(/[^a-zA-Z0-9_-]/g, "")
    .slice(0, 80);

  return {
    certificateNumber,
    customerId: String(raw.customerId || "custom_client").trim().slice(0, 128) || "custom_client",
    customerName,
    customerCompanyName: String(raw.customerCompanyName || "").trim().slice(0, 120),
    customerPhone: String(raw.customerPhone || "").trim().slice(0, 40),
    customerEmail: String(raw.customerEmail || "").trim().slice(0, 120),
    customerAddress,
    productId: String(raw.productId || "custom_product").trim().slice(0, 128) || "custom_product",
    productName,
    productDescription: String(raw.productDescription || "").trim().slice(0, 400),
    productSku: String(raw.productSku || "").trim().slice(0, 60),
    productUnit: String(raw.productUnit || "pcs").trim().slice(0, 30) || "pcs",
    durationYears: rawDuration,
    issueDate,
    startDate,
    expiryDate,
    selectedWarrantyTerms,
    notes: String(raw.notes || "").trim().slice(0, 500),
    status: "ACTIVE",
    idempotencyKey,
  };
}

/**
 * Core server-authoritative entitlement, quotation creation, and warranty creation service.
 */
function createEntitlementService({ store, nowMs = () => Date.now() }) {
  async function getEntitlements({ uid }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }
    const nowMillis = nowMs();
    const period = getIstMonthlyPeriod(nowMillis);
    const { userData, monthlyUsage, warrantyMonthlyUsage = null } = await store.getEntitlementState(
      uid,
      period.periodId
    );
    return computeEntitlementSnapshot({
      userData,
      monthlyUsage,
      warrantyMonthlyUsage,
      nowMillis,
      period,
    });
  }

  async function createAuthorizedQuotation({ uid, quotation }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }
    const nowMillis = nowMs();
    const period = getIstMonthlyPeriod(nowMillis);
    const quotationData = sanitizeQuotationPayload(quotation, nowMillis);

    const outcome = await store.consumeEntitlementAndCreateQuotation({
      uid,
      quotationData,
      period,
      nowMillis,
      freeQuotaLimit: FREE_MONTHLY_QUOTA,
    });

    const entitlement = computeEntitlementSnapshot({
      userData: outcome.userData,
      monthlyUsage: outcome.monthlyUsage,
      warrantyMonthlyUsage: outcome.warrantyMonthlyUsage || null,
      nowMillis,
      period,
    });

    if (!outcome.allowed) {
      throw new PaymentHttpError(403, "QUOTA_EXCEEDED", QUOTA_EXCEEDED_MESSAGE, {
        entitlement,
      });
    }

    return {
      created: true,
      entitlementTypeUsed: outcome.entitlementTypeUsed,
      quotation: outcome.quotation,
      entitlement,
    };
  }

  async function createAuthorizedWarranty({ uid, warranty, idempotencyKey = "" }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }
    const nowMillis = nowMs();
    const period = getIstMonthlyPeriod(nowMillis);
    const warrantyData = sanitizeWarrantyPayload(warranty, nowMillis);
    const effectiveIdempotencyKey = String(idempotencyKey || warrantyData.idempotencyKey || "")
      .trim()
      .replace(/[^a-zA-Z0-9_-]/g, "")
      .slice(0, 80);

    const outcome = await store.consumeEntitlementAndCreateWarranty({
      uid,
      warrantyData: {
        ...warrantyData,
        idempotencyKey: effectiveIdempotencyKey,
      },
      period,
      nowMillis,
      freeWarrantyLimit: FREE_MONTHLY_WARRANTY_QUOTA,
      idempotencyKey: effectiveIdempotencyKey,
    });

    const entitlement = computeEntitlementSnapshot({
      userData: outcome.userData,
      monthlyUsage: outcome.monthlyUsage || null,
      warrantyMonthlyUsage: outcome.warrantyMonthlyUsage || null,
      nowMillis,
      period,
    });

    if (!outcome.allowed) {
      throw new PaymentHttpError(403, "WARRANTY_QUOTA_EXCEEDED", WARRANTY_QUOTA_EXCEEDED_MESSAGE, {
        entitlement,
      });
    }

    return {
      created: true,
      alreadyExisted: Boolean(outcome.alreadyExisted),
      entitlementTypeUsed: outcome.entitlementTypeUsed,
      warranty: outcome.warranty,
      entitlement,
    };
  }

  return {
    getEntitlements,
    createAuthorizedQuotation,
    createAuthorizedWarranty,
  };
}

module.exports = {
  FREE_MONTHLY_QUOTA,
  FREE_MONTHLY_WARRANTY_QUOTA,
  CURRENCY_INR,
  IST_TIMEZONE,
  IST_OFFSET_MS,
  ENTITLEMENT_TYPE_PREMIUM,
  ENTITLEMENT_TYPE_FREE,
  ENTITLEMENT_TYPE_CREDIT,
  QUOTA_EXCEEDED_MESSAGE,
  WARRANTY_QUOTA_EXCEEDED_MESSAGE,
  roundInr,
  roundQuantity,
  formatIstDateIso,
  parseIsoDateParts,
  calculateWarrantyExpiryIso,
  getIstMonthlyPeriod,
  computeEntitlementSnapshot,
  sanitizeQuotationPayload,
  sanitizeWarrantyPayload,
  createEntitlementService,
};
