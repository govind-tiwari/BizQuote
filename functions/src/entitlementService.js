"use strict";

const { PaymentHttpError, PLAN_MONTHLY_PREMIUM } = require("./paymentService");

const FREE_MONTHLY_QUOTA = 10;
const FREE_MONTHLY_WARRANTY_QUOTA = 5;
const CURRENCY_INR = "INR";
const IST_TIMEZONE = "Asia/Kolkata";
const IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000; // UTC+05:30 (India has no DST)
const ONE_DAY_MS = 24 * 60 * 60 * 1000;
const SEVEN_DAYS_MS = 7 * ONE_DAY_MS;
const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const ENTITLEMENT_TYPE_PREMIUM = "PREMIUM_MEMBERSHIP";
const ENTITLEMENT_TYPE_FREE = "FREE_MONTHLY";
const ENTITLEMENT_TYPE_CREDIT = "PURCHASED_CREDIT";

const QUOTA_EXCEEDED_MESSAGE =
  "You have used all 10 free quotations for this month. Purchase additional quotation credits or upgrade to Monthly Premium to continue creating quotations.";

const WARRANTY_QUOTA_EXCEEDED_MESSAGE =
  "You have used all 5 free warranty certificates for this month. Upgrade to Monthly Premium for unlimited warranty certificates.";

const WARRANTY_EDIT_WINDOW_EXPIRED_MESSAGE =
  "Warranty certificates can only be edited within 7 days of creation. Editing is no longer permitted for this certificate.";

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
 * Extracts authoritative creation epoch millis from a Firestore Timestamp, Date,
 * serialized `{ _seconds, _nanoseconds }` / `{ seconds, nanoseconds }`, numeric millis,
 * or (only for legacy docs missing `createdAt`) start-of-day IST of `fallbackIssueDateIso`.
 */
function extractTimestampMillis(rawTimestamp, fallbackIssueDateIso = "") {
  if (rawTimestamp !== null && rawTimestamp !== undefined) {
    if (typeof rawTimestamp === "number" && Number.isFinite(rawTimestamp) && rawTimestamp > 0) {
      return Math.floor(rawTimestamp);
    }
    if (rawTimestamp instanceof Date && Number.isFinite(rawTimestamp.getTime())) {
      return rawTimestamp.getTime();
    }
    if (typeof rawTimestamp === "object") {
      if (typeof rawTimestamp.toMillis === "function") {
        const ms = rawTimestamp.toMillis();
        if (Number.isFinite(ms) && ms > 0) return Math.floor(ms);
      }
      const secs =
        typeof rawTimestamp._seconds === "number"
          ? rawTimestamp._seconds
          : typeof rawTimestamp.seconds === "number"
            ? rawTimestamp.seconds
            : null;
      const nanos =
        typeof rawTimestamp._nanoseconds === "number"
          ? rawTimestamp._nanoseconds
          : typeof rawTimestamp.nanoseconds === "number"
            ? rawTimestamp.nanoseconds
            : 0;
      if (secs !== null && Number.isFinite(secs)) {
        return Math.floor(secs * 1000 + Math.floor(nanos / 1e6));
      }
    }
    if (typeof rawTimestamp === "string" && rawTimestamp.trim()) {
      const parsed = Date.parse(rawTimestamp.trim());
      if (Number.isFinite(parsed) && parsed > 0) return Math.floor(parsed);
    }
  }
  const parts = parseIsoDateParts(fallbackIssueDateIso);
  if (parts) {
    return Date.UTC(parts.year, parts.month - 1, parts.day, 0, 0, 0, 0) - IST_OFFSET_MS;
  }
  return null;
}

/**
 * Evaluates the 7-day warranty edit window anchored on creation timestamp.
 * The 7th day boundary is inclusive (`nowMillis <= createdAtMillis + 7 days`).
 */
function isWarrantyEditableAt(createdAtMillis, nowMillis = Date.now()) {
  if (!Number.isFinite(createdAtMillis) || createdAtMillis <= 0) {
    return true;
  }
  const safeNow = Number.isFinite(nowMillis) ? nowMillis : Date.now();
  return safeNow <= createdAtMillis + SEVEN_DAYS_MS;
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

/**
 * GST after discount: the discount is capped to the subtotal and spread over the lines in proportion
 * to their base; the last non-zero line takes the remainder. Same rule as the app.
 */
function computeTaxAfterDiscount(items, discount) {
  const bases = items.map((item) => roundInr(item.quantity * item.rate));
  const subtotal = roundInr(bases.reduce((sum, base) => sum + base, 0));
  const cappedDiscount = Math.min(discount, subtotal);
  const lastNonZero = bases.findLastIndex((base) => base > 0);
  let remaining = cappedDiscount;
  return roundInr(
    items.reduce((sum, item, idx) => {
      const share =
        idx === lastNonZero
          ? remaining
          : Math.min(remaining, roundInr((cappedDiscount * bases[idx]) / (subtotal || 1)));
      remaining = roundInr(remaining - share);
      return sum + roundInr((roundInr(bases[idx] - share) * item.taxPercent) / 100);
    }, 0)
  );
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
  const subtotal = roundInr(
    raw.subtotal !== undefined ? toFiniteNonNegative(raw.subtotal, computedSubtotal) : computedSubtotal
  );
  const rawDiscount = roundInr(toFiniteNonNegative(raw.discountAmount, 0));
  const computedTax = computeTaxAfterDiscount(items, rawDiscount);
  const taxAmount = roundInr(
    raw.taxAmount !== undefined ? toFiniteNonNegative(raw.taxAmount, computedTax) : computedTax
  );
  // The app sends its own grandTotal (it can include a whole-rupee round-off), so its totals are stored as sent.
  const discountAmount =
    raw.grandTotal !== undefined ? rawDiscount : Math.min(rawDiscount, subtotal);
  const computedGrandTotal = roundInr(Math.max(0, subtotal + taxAmount - discountAmount));
  const grandTotal = roundInr(
    raw.grandTotal !== undefined
      ? toFiniteNonNegative(raw.grandTotal, computedGrandTotal)
      : computedGrandTotal
  );

  // Left out when blank: a stored empty value would make later client updates fail under the old Firestore rules.
  const optionalFields = {};
  const customerTaxId = String(raw.customerTaxId || "").trim().slice(0, 60);
  if (customerTaxId) optionalFields.customerTaxId = customerTaxId;
  const dueDate = String(raw.dueDate || "").trim().slice(0, 40);
  if (dueDate) optionalFields.dueDate = dueDate;
  const amountReceived = roundInr(toFiniteNonNegative(raw.amountReceived, 0));
  if (amountReceived > 0) optionalFields.amountReceived = amountReceived;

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
    ...optionalFields,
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

  const sourceQuotationId = String(raw.sourceQuotationId || "").trim().slice(0, 128);
  const sourceInvoiceNumber = String(raw.sourceInvoiceNumber || "").trim().slice(0, 50);

  const invoiceSnapshotFields = {};
  if (sourceQuotationId) {
    invoiceSnapshotFields.sourceQuotationId = sourceQuotationId;
  }
  if (sourceInvoiceNumber) {
    invoiceSnapshotFields.sourceInvoiceNumber = sourceInvoiceNumber;
  }
  if (raw.sourceInvoiceLineIndex !== undefined && raw.sourceInvoiceLineIndex !== null && raw.sourceInvoiceLineIndex !== "") {
    const parsedIndex = Number(raw.sourceInvoiceLineIndex);
    if (!Number.isInteger(parsedIndex) || parsedIndex < 0 || parsedIndex > 500) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Invalid source invoice line index.");
    }
    invoiceSnapshotFields.sourceInvoiceLineIndex = parsedIndex;
  }
  if (raw.coveredQuantity !== undefined && raw.coveredQuantity !== null && raw.coveredQuantity !== "") {
    const parsedQty = Number(raw.coveredQuantity);
    if (!Number.isFinite(parsedQty) || parsedQty <= 0) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Warranty covered quantity must be greater than zero.");
    }
    invoiceSnapshotFields.coveredQuantity = roundQuantity(parsedQty);
  }
  if (raw.originalUnitRate !== undefined && raw.originalUnitRate !== null && raw.originalUnitRate !== "") {
    const parsedRate = Number(raw.originalUnitRate);
    if (!Number.isFinite(parsedRate) || parsedRate < 0) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Original unit rate cannot be negative.");
    }
    invoiceSnapshotFields.originalUnitRate = roundInr(parsedRate);
  }
  if (raw.originalInvoiceAmount !== undefined && raw.originalInvoiceAmount !== null && raw.originalInvoiceAmount !== "") {
    const parsedAmt = Number(raw.originalInvoiceAmount);
    if (!Number.isFinite(parsedAmt) || parsedAmt < 0) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Original invoice amount cannot be negative.");
    }
    invoiceSnapshotFields.originalInvoiceAmount = roundInr(parsedAmt);
  }
  if (raw.invoiceTaxPercent !== undefined && raw.invoiceTaxPercent !== null && raw.invoiceTaxPercent !== "") {
    const parsedTax = Number(raw.invoiceTaxPercent);
    if (!Number.isFinite(parsedTax) || parsedTax < 0 || parsedTax > 100) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_PAYLOAD", "Invoice tax percent must be between 0 and 100.");
    }
    invoiceSnapshotFields.invoiceTaxPercent = roundInr(parsedTax);
  }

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
    ...invoiceSnapshotFields,
  };
}

/**
 * Validates and sanitizes edits to an existing warranty certificate.
 * Supports partial updates (omitted keys preserve existing database values) and full edits
 * across all user-editable warranty certificate fields.
 * System identity/audit fields (`userId`, `createdAt`, `entitlementType`, `entitlementPeriodId`,
 * `idempotencyKey`) are never accepted from client payloads.
 */
function sanitizeWarrantyUpdatePayload(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
    throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Warranty update payload is required.");
  }

  const sanitized = {};

  if (Object.prototype.hasOwnProperty.call(raw, "certificateNumber") && raw.certificateNumber !== undefined) {
    const val = String(raw.certificateNumber || "").trim().slice(0, 50);
    if (!val) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Certificate number is required.");
    }
    sanitized.certificateNumber = val;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "customerId") && raw.customerId !== undefined) {
    sanitized.customerId = String(raw.customerId || "custom_client").trim().slice(0, 128) || "custom_client";
  }

  if (Object.prototype.hasOwnProperty.call(raw, "customerName") && raw.customerName !== undefined) {
    const val = String(raw.customerName || "").trim().slice(0, 120);
    if (!val) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Customer name is required.");
    }
    sanitized.customerName = val;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "customerCompanyName") && raw.customerCompanyName !== undefined) {
    sanitized.customerCompanyName = String(raw.customerCompanyName || "").trim().slice(0, 120);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "customerPhone") && raw.customerPhone !== undefined) {
    sanitized.customerPhone = String(raw.customerPhone || "").trim().slice(0, 40);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "customerEmail") && raw.customerEmail !== undefined) {
    sanitized.customerEmail = String(raw.customerEmail || "").trim().slice(0, 120);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "customerAddress") && raw.customerAddress !== undefined) {
    const val = String(raw.customerAddress || "").trim().slice(0, 300);
    if (!val) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Customer address is required.");
    }
    sanitized.customerAddress = val;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "productId") && raw.productId !== undefined) {
    sanitized.productId = String(raw.productId || "custom_product").trim().slice(0, 128) || "custom_product";
  }

  if (Object.prototype.hasOwnProperty.call(raw, "productName") && raw.productName !== undefined) {
    const val = String(raw.productName || "").trim().slice(0, 120);
    if (!val) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Product name is required.");
    }
    sanitized.productName = val;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "productDescription") && raw.productDescription !== undefined) {
    sanitized.productDescription = String(raw.productDescription || "").trim().slice(0, 400);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "productSku") && raw.productSku !== undefined) {
    sanitized.productSku = String(raw.productSku || "").trim().slice(0, 60);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "productUnit") && raw.productUnit !== undefined) {
    const val = String(raw.productUnit || "").trim().slice(0, 30);
    if (!val) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Product unit is required.");
    }
    sanitized.productUnit = val;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "durationYears") && raw.durationYears !== undefined) {
    const rawDuration = Number(raw.durationYears);
    if (!Number.isInteger(rawDuration) || rawDuration < 1 || rawDuration > 99) {
      throw new PaymentHttpError(
        400,
        "INVALID_WARRANTY_UPDATE",
        "Warranty duration must be a whole number between 1 and 99 years."
      );
    }
    sanitized.durationYears = rawDuration;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "issueDate") && raw.issueDate !== undefined) {
    const val = String(raw.issueDate || "").trim();
    if (!parseIsoDateParts(val)) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Issue date must be in YYYY-MM-DD format.");
    }
    sanitized.issueDate = val;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "startDate") && raw.startDate !== undefined) {
    const val = String(raw.startDate || "").trim();
    if (!parseIsoDateParts(val)) {
      throw new PaymentHttpError(
        400,
        "INVALID_WARRANTY_UPDATE",
        "Warranty start date must be in YYYY-MM-DD format."
      );
    }
    sanitized.startDate = val;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "selectedWarrantyTerms") && raw.selectedWarrantyTerms !== undefined) {
    if (!Array.isArray(raw.selectedWarrantyTerms)) {
      throw new PaymentHttpError(
        400,
        "INVALID_WARRANTY_UPDATE",
        "Warranty conditions must be provided as a list."
      );
    }
    if (raw.selectedWarrantyTerms.length > 30) {
      throw new PaymentHttpError(
        400,
        "INVALID_WARRANTY_UPDATE",
        "A maximum of 30 warranty conditions is allowed."
      );
    }
    sanitized.selectedWarrantyTerms = raw.selectedWarrantyTerms
      .map((t) => String(t || "").trim().slice(0, 1000))
      .filter(Boolean);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "notes") && raw.notes !== undefined) {
    const notes = String(raw.notes || "").trim();
    if (notes.length > 500) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Notes must be 500 characters or fewer.");
    }
    sanitized.notes = notes;
  }

  if (Object.prototype.hasOwnProperty.call(raw, "sourceQuotationId") && raw.sourceQuotationId !== undefined) {
    sanitized.sourceQuotationId = String(raw.sourceQuotationId || "").trim().slice(0, 128);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "sourceInvoiceNumber") && raw.sourceInvoiceNumber !== undefined) {
    sanitized.sourceInvoiceNumber = String(raw.sourceInvoiceNumber || "").trim().slice(0, 50);
  }

  if (Object.prototype.hasOwnProperty.call(raw, "sourceInvoiceLineIndex") && raw.sourceInvoiceLineIndex !== undefined) {
    if (raw.sourceInvoiceLineIndex === null || raw.sourceInvoiceLineIndex === "") {
      sanitized.sourceInvoiceLineIndex = null;
    } else {
      const parsedIndex = Number(raw.sourceInvoiceLineIndex);
      if (!Number.isInteger(parsedIndex) || parsedIndex < 0 || parsedIndex > 500) {
        throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Invalid source invoice line index.");
      }
      sanitized.sourceInvoiceLineIndex = parsedIndex;
    }
  }

  if (Object.prototype.hasOwnProperty.call(raw, "coveredQuantity") && raw.coveredQuantity !== undefined) {
    if (raw.coveredQuantity === null || raw.coveredQuantity === "") {
      sanitized.coveredQuantity = null;
    } else {
      const parsedQty = Number(raw.coveredQuantity);
      if (!Number.isFinite(parsedQty) || parsedQty <= 0) {
        throw new PaymentHttpError(
          400,
          "INVALID_WARRANTY_UPDATE",
          "Warranty covered quantity must be greater than zero."
        );
      }
      sanitized.coveredQuantity = roundQuantity(parsedQty);
    }
  }

  if (Object.prototype.hasOwnProperty.call(raw, "originalUnitRate") && raw.originalUnitRate !== undefined) {
    if (raw.originalUnitRate === null || raw.originalUnitRate === "") {
      sanitized.originalUnitRate = null;
    } else {
      const parsedRate = Number(raw.originalUnitRate);
      if (!Number.isFinite(parsedRate) || parsedRate < 0) {
        throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Original unit rate cannot be negative.");
      }
      sanitized.originalUnitRate = roundInr(parsedRate);
    }
  }

  if (Object.prototype.hasOwnProperty.call(raw, "originalInvoiceAmount") && raw.originalInvoiceAmount !== undefined) {
    if (raw.originalInvoiceAmount === null || raw.originalInvoiceAmount === "") {
      sanitized.originalInvoiceAmount = null;
    } else {
      const parsedAmt = Number(raw.originalInvoiceAmount);
      if (!Number.isFinite(parsedAmt) || parsedAmt < 0) {
        throw new PaymentHttpError(400, "INVALID_WARRANTY_UPDATE", "Original invoice amount cannot be negative.");
      }
      sanitized.originalInvoiceAmount = roundInr(parsedAmt);
    }
  }

  if (Object.prototype.hasOwnProperty.call(raw, "invoiceTaxPercent") && raw.invoiceTaxPercent !== undefined) {
    if (raw.invoiceTaxPercent === null || raw.invoiceTaxPercent === "") {
      sanitized.invoiceTaxPercent = null;
    } else {
      const parsedTax = Number(raw.invoiceTaxPercent);
      if (!Number.isFinite(parsedTax) || parsedTax < 0 || parsedTax > 100) {
        throw new PaymentHttpError(
          400,
          "INVALID_WARRANTY_UPDATE",
          "Invoice tax percent must be between 0 and 100."
        );
      }
      sanitized.invoiceTaxPercent = roundInr(parsedTax);
    }
  }

  if (Object.keys(sanitized).length === 0) {
    throw new PaymentHttpError(
      400,
      "INVALID_WARRANTY_UPDATE",
      "At least one editable warranty field must be provided."
    );
  }

  return sanitized;
}

/**
 * Core server-authoritative entitlement, quotation creation, and warranty creation/update service.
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

  async function createAuthorizedQuotation({ uid, quotation, idempotencyKey = "" }) {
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
      idempotencyKey,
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
      alreadyExisted: Boolean(outcome.alreadyExisted),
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

  async function getAuthorizedWarranty({ uid, warrantyId }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }
    const cleanWarrantyId = String(warrantyId || "").trim();
    if (!cleanWarrantyId || !/^[a-zA-Z0-9_-]{1,128}$/.test(cleanWarrantyId)) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_ID", "A valid warranty certificate ID is required.");
    }
    if (typeof store.getWarranty !== "function") {
      throw new PaymentHttpError(
        503,
        "WARRANTY_READ_UNAVAILABLE",
        "Warranty read storage is not configured on this endpoint."
      );
    }
    const nowMillis = nowMs();
    const record = await store.getWarranty(uid, cleanWarrantyId);
    if (!record) {
      throw new PaymentHttpError(404, "WARRANTY_NOT_FOUND", "Warranty certificate not found.");
    }
    const createdAtMillis = extractTimestampMillis(
      record.createdAt !== undefined ? record.createdAt : record.createdAtMillis,
      record.issueDate
    );
    const editDeadlineMillis = createdAtMillis !== null ? createdAtMillis + SEVEN_DAYS_MS : null;
    const isEditable = isWarrantyEditableAt(createdAtMillis, nowMillis);
    return {
      warranty: {
        ...record,
        createdAtMillis,
        editDeadlineMillis,
        isEditable,
      },
      isEditable,
      editDeadlineMillis,
      serverTimeMillis: nowMillis,
    };
  }

  async function updateAuthorizedWarranty({ uid, warrantyId, updates }) {
    if (!uid || typeof uid !== "string") {
      throw new PaymentHttpError(401, "UNAUTHENTICATED", "Valid user authentication is required.");
    }
    const cleanWarrantyId = String(warrantyId || "").trim();
    if (!cleanWarrantyId || !/^[a-zA-Z0-9_-]{1,128}$/.test(cleanWarrantyId)) {
      throw new PaymentHttpError(400, "INVALID_WARRANTY_ID", "A valid warranty certificate ID is required.");
    }
    const sanitized = sanitizeWarrantyUpdatePayload(updates);
    const nowMillis = nowMs();
    const todayIso = formatIstDateIso(nowMillis);

    if (typeof store.updateWarranty !== "function") {
      throw new PaymentHttpError(
        503,
        "WARRANTY_UPDATE_UNAVAILABLE",
        "Warranty update storage is not configured on this endpoint."
      );
    }

    const outcome = await store.updateWarranty({
      uid,
      warrantyId: cleanWarrantyId,
      updates: sanitized,
      calculateExpiryIso: calculateWarrantyExpiryIso,
      extractTimestampMillis,
      todayIso,
      nowMillis,
      sevenDaysMs: SEVEN_DAYS_MS,
    });

    if (!outcome || outcome.found === false) {
      throw new PaymentHttpError(404, "WARRANTY_NOT_FOUND", "Warranty certificate not found.");
    }

    if (outcome.expired) {
      throw new PaymentHttpError(
        403,
        "WARRANTY_EDIT_WINDOW_EXPIRED",
        WARRANTY_EDIT_WINDOW_EXPIRED_MESSAGE,
        {
          createdAtMillis: outcome.createdAtMillis,
          editDeadlineMillis: outcome.editDeadlineMillis,
          serverTimeMillis: nowMillis,
        }
      );
    }

    const savedWarranty = outcome.warranty || outcome;
    return {
      updated: true,
      fullFieldEditSupported: true,
      warranty: savedWarranty,
    };
  }

  return {
    getEntitlements,
    createAuthorizedQuotation,
    createAuthorizedWarranty,
    getAuthorizedWarranty,
    updateAuthorizedWarranty,
  };
}

module.exports = {
  FREE_MONTHLY_QUOTA,
  FREE_MONTHLY_WARRANTY_QUOTA,
  CURRENCY_INR,
  IST_TIMEZONE,
  IST_OFFSET_MS,
  ONE_DAY_MS,
  SEVEN_DAYS_MS,
  ENTITLEMENT_TYPE_PREMIUM,
  ENTITLEMENT_TYPE_FREE,
  ENTITLEMENT_TYPE_CREDIT,
  QUOTA_EXCEEDED_MESSAGE,
  WARRANTY_QUOTA_EXCEEDED_MESSAGE,
  WARRANTY_EDIT_WINDOW_EXPIRED_MESSAGE,
  roundInr,
  roundQuantity,
  formatIstDateIso,
  parseIsoDateParts,
  calculateWarrantyExpiryIso,
  extractTimestampMillis,
  isWarrantyEditableAt,
  getIstMonthlyPeriod,
  computeEntitlementSnapshot,
  sanitizeQuotationPayload,
  sanitizeWarrantyPayload,
  sanitizeWarrantyUpdatePayload,
  createEntitlementService,
};
