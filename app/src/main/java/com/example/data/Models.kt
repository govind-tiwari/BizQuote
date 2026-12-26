package com.example.data

import androidx.annotation.Keep
import com.example.util.FormValidators
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Single standardized currency configuration for BizQuote (INR only).
 * Keeps monetary values strictly numeric with 2-decimal HALF_UP rounding while keeping
 * ISO currency code ("INR") and display symbol ("₹") cleanly separated from stored numbers.
 */
object CurrencyConfig {
    const val CODE_INR = "INR"
    const val SYMBOL_INR = "₹"

    fun normalizeCode(raw: String?): String {
        val cleaned = raw?.trim()?.uppercase(Locale.US).orEmpty()
        return if (cleaned.isEmpty() || cleaned == CODE_INR) CODE_INR else CODE_INR
    }

    fun isSupportedCode(raw: String?): Boolean {
        val cleaned = raw?.trim()?.uppercase(Locale.US).orEmpty()
        return cleaned.isEmpty() || cleaned == CODE_INR
    }

    fun roundAmount(value: Double): Double {
        if (!value.isFinite() || value <= 0.0) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun roundQuantity(value: Double): Double {
        if (!value.isFinite() || value <= 0.0) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(4, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toDouble()
    }

    fun computeLineBase(quantity: Double, rate: Double): BigDecimal {
        val safeQty = if (quantity.isFinite() && quantity > 0.0) BigDecimal.valueOf(quantity) else BigDecimal.ZERO
        val safeRate = if (rate.isFinite() && rate > 0.0) BigDecimal.valueOf(rate) else BigDecimal.ZERO
        return safeQty.multiply(safeRate).setScale(2, RoundingMode.HALF_UP)
    }

    fun computeLineTax(quantity: Double, rate: Double, taxPercent: Double): BigDecimal {
        val base = computeLineBase(quantity, rate)
        val clampedTax = if (taxPercent.isFinite()) taxPercent.coerceIn(0.0, 100.0) else 0.0
        return base.multiply(BigDecimal.valueOf(clampedTax))
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
    }

    fun computeLineAmount(quantity: Double, rate: Double, taxPercent: Double): Double {
        val base = computeLineBase(quantity, rate)
        val tax = computeLineTax(quantity, rate, taxPercent)
        return base.add(tax).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    data class QuotationTotals(
        val subtotal: Double,
        val taxAmount: Double,
        val discountAmount: Double,
        val grandTotal: Double
    )

    /** Line value (quantity x rate) without tax, rounded to 2 decimals. */
    fun computeLineBaseAmount(quantity: Double, rate: Double): Double = computeLineBase(quantity, rate).toDouble()

    /**
     * GST is charged after the discount: the discount is capped to the subtotal and spread over the
     * lines in proportion to their base value, then each line is taxed on what is left.
     */
    fun computeQuotationTotals(
        items: List<QuoteLineItem>,
        rawDiscount: Double = 0.0,
        roundToRupee: Boolean = false
    ): QuotationTotals {
        val bases = items.map { computeLineBase(it.quantity, it.rate) }
        val subtotalBd = bases.fold(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)) { sum, base -> sum.add(base) }
        val discountBd = if (rawDiscount.isFinite() && rawDiscount > 0.0) {
            BigDecimal.valueOf(rawDiscount).setScale(2, RoundingMode.HALF_UP).min(subtotalBd)
        } else {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        }
        val lastPricedIndex = bases.indexOfLast { it.signum() > 0 }
        var taxBd = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var discountLeft = discountBd
        items.forEachIndexed { index, item ->
            val base = bases[index]
            val share = when {
                base.signum() == 0 || discountLeft.signum() == 0 -> BigDecimal.ZERO
                index == lastPricedIndex -> discountLeft.min(base)
                else -> discountBd.multiply(base).divide(subtotalBd, 2, RoundingMode.HALF_UP)
                    .min(discountLeft)
            }
            discountLeft = discountLeft.subtract(share)
            val clampedTax = if (item.taxPercent.isFinite()) item.taxPercent.coerceIn(0.0, 100.0) else 0.0
            taxBd = taxBd.add(
                base.subtract(share).multiply(BigDecimal.valueOf(clampedTax))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
            )
        }
        val exactGrandBd = subtotalBd.subtract(discountBd).add(taxBd)
        val grandBd = if (roundToRupee) exactGrandBd.setScale(0, RoundingMode.HALF_UP) else exactGrandBd
        return QuotationTotals(
            subtotal = subtotalBd.toDouble(),
            taxAmount = taxBd.toDouble(),
            discountAmount = discountBd.toDouble(),
            grandTotal = grandBd.toDouble()
        )
    }

    /**
     * Safely coerces Firestore/JSON numeric fields — including legacy string-encoded values
     * (e.g. "1250.50" or "₹1,250.50") — into clean finite Doubles without mutating historical data.
     */
    fun parseNumericSafely(raw: Any?, fallback: Double = 0.0): Double {
        val parsed = when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.trim()
                .replace("₹", "")
                .replace("INR", "", ignoreCase = true)
                .replace(",", "")
                .trim()
                .toDoubleOrNull()
            else -> null
        }
        return if (parsed != null && parsed.isFinite()) parsed else fallback
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class BusinessProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val tagline: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val taxId: String = "",
    val website: String = "",
    val bankDetails: String = "",
    val quotePrefix: String = "QT-",
    val currency: String = CurrencyConfig.CODE_INR,
    val currencySymbol: String = CurrencyConfig.SYMBOL_INR,
    val passwordPin: String = "",
    val logoBase64: String = "",
    val signatureBase64: String = "",
    val headerBase64: String = "",
    val footerBase64: String = "",
    val onlyShowHeaderFooter: Boolean = true,
    val upiId: String = "",
    val accentColorHex: String = "",
    val subscriptionPlan: String = "FREE",
    val subscriptionStartedAtMillis: Long = 0L,
    val subscriptionExpiresAtMillis: Long = 0L,
    val paidQuotationCredits: Int = 0,
    val purchasedCreditsTotal: Int = 0,
    val purchasedCreditsConsumed: Int = 0,
    val entitlementUpdatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasHeaderOrFooter(): Boolean {
        return headerBase64.isNotBlank() || footerBase64.isNotBlank()
    }

    /** Only a header image can replace the seller details; a footer image alone never hides them. */
    fun shouldHideCompanyIdentityBlock(onlyShowOverride: Boolean? = null): Boolean {
        return headerBase64.isNotBlank() && (onlyShowOverride ?: onlyShowHeaderFooter)
    }

    fun isMonthlyPremiumActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return subscriptionPlan.equals("MONTHLY_PREMIUM", ignoreCase = true) &&
            subscriptionExpiresAtMillis > nowMillis
    }

    fun isMonthlyPremiumExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return !isMonthlyPremiumActive(nowMillis) &&
            subscriptionExpiresAtMillis > 0L &&
            subscriptionExpiresAtMillis <= nowMillis
    }

    fun premiumMembershipStatus(nowMillis: Long = System.currentTimeMillis()): String {
        return when {
            isMonthlyPremiumActive(nowMillis) -> "ACTIVE"
            isMonthlyPremiumExpired(nowMillis) -> "EXPIRED"
            else -> "NONE"
        }
    }

    fun subscriptionRemainingDays(nowMillis: Long = System.currentTimeMillis()): Int {
        if (!isMonthlyPremiumActive(nowMillis)) return 0
        val diff = (subscriptionExpiresAtMillis - nowMillis).coerceAtLeast(0L)
        return maxOf(1, ceil(diff.toDouble() / Quotation.ONE_DAY_MS.toDouble()).toInt())
    }
}

/** Dark document accent colours that keep white text readable. A blank stored value means the current look. */
object AccentPalette {
    val colors: List<Pair<String, String>> = listOf(
        "Blue" to "#1E3A8A",
        "Teal" to "#115E59",
        "Green" to "#166534",
        "Maroon" to "#7F1D1D",
        "Purple" to "#581C87",
        "Charcoal" to "#1F2937"
    )
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val companyName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val taxId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val unit: String = "pcs",
    val rate: Double = 0.0,
    val taxPercent: Double = 0.0,
    val currency: String = CurrencyConfig.CODE_INR,
    val sku: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TermCondition(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val defaultSelected: Boolean = true,
    val termType: String = "QUOTATION",
    val fontStyle: String = "NORMAL",
    val fontColor: String = "#0F172A",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isInvoiceTerm(): Boolean = termType.equals("INVOICE", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class WarrantyTerm(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val defaultSelected: Boolean = true,
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedClause(): String {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        return if (cleanTitle.isBlank()) cleanContent else "$cleanTitle: $cleanContent"
    }
}

object WarrantyDateHelper {
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun todayIsoIst(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(QuotaPolicyHelper.IST_TIMEZONE)
        }
        return fmt.format(Date(nowMillis))
    }

    fun isValidIsoDate(isoDate: String): Boolean {
        val trimmed = isoDate.trim()
        if (!ISO_DATE_REGEX.matches(trimmed)) return false
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(trimmed) != null
        }.getOrDefault(false)
    }

    fun calculateExpiryIso(startDateIso: String, durationYears: Int): String {
        val safeYears = durationYears.coerceIn(1, 99)
        val cleanStart = startDateIso.trim().takeIf { isValidIsoDate(it) } ?: todayIsoIst()
        val parts = cleanStart.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt()
        val day = parts[2].toInt()
        val targetYear = year + safeYears
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, targetYear)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDayInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val clampedDay = day.coerceAtMost(maxDayInMonth)
        return String.format(Locale.US, "%04d-%02d-%02d", targetYear, month, clampedDay)
    }

    fun formatDisplayDate(isoDate: String): String {
        val trimmed = isoDate.trim()
        if (!isValidIsoDate(trimmed)) return trimmed
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = parser.parse(trimmed) ?: return trimmed
            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            formatter.format(parsed)
        }.getOrDefault(trimmed)
    }

    fun isExpired(expiryDateIso: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val trimmed = expiryDateIso.trim()
        if (!isValidIsoDate(trimmed)) return false
        return todayIsoIst(nowMillis) > trimmed
    }

    fun isoToUtcMillis(isoDate: String): Long? {
        val trimmed = isoDate.trim()
        if (!isValidIsoDate(trimmed)) return null
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            parser.parse(trimmed)?.time
        }.getOrNull()
    }

    fun utcMillisToIso(utcMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(utcMillis))
    }

    fun isoStartOfDayIstMillis(isoDate: String): Long? {
        val trimmed = isoDate.trim()
        if (!isValidIsoDate(trimmed)) return null
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone(QuotaPolicyHelper.IST_TIMEZONE)
            }
            parser.parse(trimmed)?.time
        }.getOrNull()
    }

    fun formatDateTimeIst(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a 'IST'", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone(QuotaPolicyHelper.IST_TIMEZONE)
        }
        return fmt.format(Date(epochMillis))
    }

    fun formatDateIst(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone(QuotaPolicyHelper.IST_TIMEZONE)
        }
        return fmt.format(Date(epochMillis))
    }

    fun defaultCertificateNumber(nowMillis: Long = System.currentTimeMillis()): String {
        val year = todayIsoIst(nowMillis).take(4)
        val suffix = ((nowMillis / 1000L) % 100000L).toString().padStart(5, '0')
        return "WC-$year-$suffix"
    }
}

@Keep
@IgnoreExtraProperties
data class WarrantyCertificate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val certificateNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerCompanyName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerAddress: String = "",
    val productId: String = "",
    val productName: String = "",
    val productDescription: String = "",
    val productSku: String = "",
    val productUnit: String = "pcs",
    val durationYears: Int = 1,
    val issueDate: String = "",
    val startDate: String = "",
    val expiryDate: String = "",
    val selectedWarrantyTerms: List<String> = emptyList(),
    val notes: String = "",
    val status: String = "ACTIVE",
    val entitlementType: String = "",
    val entitlementPeriodId: String = "",
    val idempotencyKey: String = "",
    val sourceQuotationId: String = "",
    val sourceInvoiceNumber: String = "",
    val sourceInvoiceLineIndex: Int? = null,
    val coveredQuantity: Double? = null,
    val originalUnitRate: Double? = null,
    val originalInvoiceAmount: Double? = null,
    val invoiceTaxPercent: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (expiryDate.isBlank()) return false
        return WarrantyDateHelper.isExpired(expiryDate, nowMillis)
    }

    fun effectiveStatus(nowMillis: Long = System.currentTimeMillis()): String {
        return if (isExpired(nowMillis)) "EXPIRED" else "ACTIVE"
    }

    fun durationLabel(): String {
        val years = durationYears.coerceAtLeast(1)
        return if (years == 1) "1 Year" else "$years Years"
    }

    fun hasStoredInvoiceSnapshot(): Boolean {
        return sourceQuotationId.isNotBlank() ||
            sourceInvoiceNumber.isNotBlank() ||
            coveredQuantity != null ||
            originalUnitRate != null ||
            originalInvoiceAmount != null
    }

    companion object {
        const val SEVEN_DAYS_EDIT_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L
        const val EDIT_WINDOW_EXPIRED_MESSAGE =
            "Warranty certificates can only be edited within 7 days of creation. Editing is no longer permitted for this certificate."
    }

    fun createdAtMillisOrFallback(): Long? {
        createdAt?.toDate()?.time?.let { if (it > 0L) return it }
        return WarrantyDateHelper.isoStartOfDayIstMillis(issueDate)
    }

    fun editDeadlineMillis(): Long? {
        return createdAtMillisOrFallback()?.plus(SEVEN_DAYS_EDIT_WINDOW_MS)
    }

    /**
     * Enforces the 7-day editing window anchored on the creation timestamp (`createdAt`).
     * The 7th day boundary is inclusive (`nowMillis <= createdAtMillis + 7 days`).
     */
    fun isEditableWithin7Days(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val deadline = editDeadlineMillis() ?: return true
        return nowMillis <= deadline
    }

    fun remainingEditDays(nowMillis: Long = System.currentTimeMillis()): Int {
        val deadline = editDeadlineMillis() ?: return 7
        val remainingMs = deadline - nowMillis
        if (remainingMs < 0L) return 0
        if (remainingMs == 0L) return 0
        return ceil(remainingMs.toDouble() / Quotation.ONE_DAY_MS.toDouble()).toInt().coerceIn(1, 7)
    }

    fun editWindowStatusLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val deadline = editDeadlineMillis() ?: return "Editable for 7 days after creation"
        return if (nowMillis <= deadline) {
            val remainingMs = (deadline - nowMillis).coerceAtLeast(0L)
            val deadlineLabel = WarrantyDateHelper.formatDateTimeIst(deadline)
            if (remainingMs == 0L) {
                "Editable until $deadlineLabel (final moment of 7-day window)"
            } else {
                val days = remainingEditDays(nowMillis)
                val unit = if (days == 1) "day" else "days"
                "Editable until $deadlineLabel ($days $unit left)"
            }
        } else {
            "Editing locked — 7-day editing window ended on ${WarrantyDateHelper.formatDateTimeIst(deadline)}."
        }
    }

    /**
     * Produces an updated copy of this existing warranty certificate by updating duration,
     * terms, and notes while preserving all other fields.
     */
    fun withEditedFields(
        newDurationYears: Int,
        newSelectedWarrantyTerms: List<String>,
        newNotes: String,
        nowMillis: Long = System.currentTimeMillis()
    ): WarrantyCertificate {
        val safeYears = newDurationYears.coerceIn(1, 99)
        val anchorStartDate = startDate.ifBlank { issueDate }.ifBlank { WarrantyDateHelper.todayIsoIst(nowMillis) }
        val recalculatedExpiry = WarrantyDateHelper.calculateExpiryIso(anchorStartDate, safeYears)
        val cleanedTerms = newSelectedWarrantyTerms
            .map { it.trim().take(1000) }
            .filter { it.isNotBlank() }
            .take(30)
        val cleanedNotes = newNotes.trim().take(500)
        val recalculatedStatus = if (WarrantyDateHelper.isExpired(recalculatedExpiry, nowMillis)) {
            "EXPIRED"
        } else {
            "ACTIVE"
        }
        return copy(
            durationYears = safeYears,
            expiryDate = recalculatedExpiry,
            selectedWarrantyTerms = cleanedTerms,
            notes = cleanedNotes,
            status = recalculatedStatus
        )
    }

    /**
     * Produces an updated copy of this existing warranty certificate applying all user-editable
     * fields from [draft] while strictly preserving `id`, `userId`, `createdAt`, `entitlementType`,
     * `entitlementPeriodId`, and `idempotencyKey`.
     */
    fun withFullEdit(
        draft: WarrantyEditDraft,
        nowMillis: Long = System.currentTimeMillis()
    ): WarrantyCertificate {
        val safeYears = draft.durationYears.coerceIn(1, 99)
        val cleanIssueDate = draft.issueDate.trim().takeIf { WarrantyDateHelper.isValidIsoDate(it) }
            ?: issueDate.ifBlank { WarrantyDateHelper.todayIsoIst(nowMillis) }
        val cleanStartDate = draft.startDate.trim().takeIf { WarrantyDateHelper.isValidIsoDate(it) }
            ?: startDate.ifBlank { cleanIssueDate }
        val recalculatedExpiry = WarrantyDateHelper.calculateExpiryIso(cleanStartDate, safeYears)
        val cleanedTerms = draft.selectedWarrantyTerms
            .map { it.trim().take(1000) }
            .filter { it.isNotBlank() }
            .take(30)
        val cleanedNotes = draft.notes.trim().take(500)
        val recalculatedStatus = if (WarrantyDateHelper.isExpired(recalculatedExpiry, nowMillis)) {
            "EXPIRED"
        } else {
            "ACTIVE"
        }
        return copy(
            certificateNumber = draft.certificateNumber.trim().ifBlank { certificateNumber }.take(50),
            customerId = draft.customerId.trim().ifBlank { customerId.ifBlank { "custom_client" } }.take(128),
            customerName = draft.customerName.trim().take(120),
            customerCompanyName = draft.customerCompanyName.trim().take(120),
            customerPhone = draft.customerPhone.trim().take(40),
            customerEmail = draft.customerEmail.trim().take(120),
            customerAddress = draft.customerAddress.trim().take(300),
            productId = draft.productId.trim().ifBlank { productId.ifBlank { "custom_product" } }.take(128),
            productName = draft.productName.trim().take(120),
            productDescription = draft.productDescription.trim().take(400),
            productSku = draft.productSku.trim().take(60),
            productUnit = draft.productUnit.trim().ifBlank { "pcs" }.take(30),
            durationYears = safeYears,
            issueDate = cleanIssueDate,
            startDate = cleanStartDate,
            expiryDate = recalculatedExpiry,
            selectedWarrantyTerms = cleanedTerms,
            notes = cleanedNotes,
            status = recalculatedStatus,
            sourceQuotationId = draft.sourceQuotationId.trim().take(128),
            sourceInvoiceNumber = draft.sourceInvoiceNumber.trim().take(50),
            sourceInvoiceLineIndex = draft.sourceInvoiceLineIndex?.takeIf { it in 0..500 },
            coveredQuantity = draft.coveredQuantity?.takeIf { it.isFinite() && it > 0.0 }
                ?.let { CurrencyConfig.roundQuantity(it) },
            originalUnitRate = draft.originalUnitRate?.takeIf { it.isFinite() && it >= 0.0 }
                ?.let { CurrencyConfig.roundAmount(it) },
            originalInvoiceAmount = draft.originalInvoiceAmount?.takeIf { it.isFinite() && it >= 0.0 }
                ?.let { CurrencyConfig.roundAmount(it) },
            invoiceTaxPercent = draft.invoiceTaxPercent?.takeIf { it.isFinite() && it in 0.0..100.0 }
                ?.let { CurrencyConfig.roundAmount(it) }
        )
    }
}

/**
 * Typed edit payload covering every user-editable field of an existing WarrantyCertificate.
 */
data class WarrantyEditDraft(
    val certificateNumber: String,
    val customerId: String,
    val customerName: String,
    val customerCompanyName: String,
    val customerPhone: String,
    val customerEmail: String,
    val customerAddress: String,
    val productId: String,
    val productName: String,
    val productDescription: String,
    val productSku: String,
    val productUnit: String,
    val durationYears: Int,
    val issueDate: String,
    val startDate: String,
    val selectedWarrantyTerms: List<String>,
    val notes: String,
    val sourceQuotationId: String = "",
    val sourceInvoiceNumber: String = "",
    val sourceInvoiceLineIndex: Int? = null,
    val coveredQuantity: Double? = null,
    val originalUnitRate: Double? = null,
    val originalInvoiceAmount: Double? = null,
    val invoiceTaxPercent: Double? = null
) {
    companion object {
        fun fromWarranty(
            warranty: WarrantyCertificate,
            resolvedInvoiceDetails: ResolvedWarrantyInvoiceDetails? = null
        ): WarrantyEditDraft {
            val details = resolvedInvoiceDetails
            return WarrantyEditDraft(
                certificateNumber = warranty.certificateNumber,
                customerId = warranty.customerId,
                customerName = warranty.customerName,
                customerCompanyName = warranty.customerCompanyName,
                customerPhone = warranty.customerPhone,
                customerEmail = warranty.customerEmail,
                customerAddress = warranty.customerAddress,
                productId = warranty.productId,
                productName = warranty.productName,
                productDescription = warranty.productDescription,
                productSku = warranty.productSku,
                productUnit = warranty.productUnit.ifBlank { details?.unit.orEmpty() }.ifBlank { "pcs" },
                durationYears = warranty.durationYears,
                issueDate = warranty.issueDate,
                startDate = warranty.startDate.ifBlank { warranty.issueDate },
                selectedWarrantyTerms = warranty.selectedWarrantyTerms,
                notes = warranty.notes,
                sourceQuotationId = warranty.sourceQuotationId.ifBlank { details?.sourceQuotationId.orEmpty() },
                sourceInvoiceNumber = warranty.sourceInvoiceNumber.ifBlank { details?.invoiceNumber.orEmpty() },
                sourceInvoiceLineIndex = warranty.sourceInvoiceLineIndex ?: details?.sourceInvoiceLineIndex,
                coveredQuantity = warranty.coveredQuantity ?: details?.coveredQuantity,
                originalUnitRate = warranty.originalUnitRate ?: details?.originalUnitRate,
                originalInvoiceAmount = warranty.originalInvoiceAmount ?: details?.originalInvoiceAmount,
                invoiceTaxPercent = warranty.invoiceTaxPercent ?: details?.invoiceTaxPercent
            )
        }
    }
}

/**
 * Resolved historical invoice & warranty coverage snapshot for display in UI and PDF.
 * Never fabricates values and never substitutes current catalog product rates.
 */
data class ResolvedWarrantyInvoiceDetails(
    val sourceQuotationId: String = "",
    val invoiceNumber: String = "",
    val sourceInvoiceLineIndex: Int? = null,
    val coveredQuantity: Double? = null,
    val unit: String = "pcs",
    val originalUnitRate: Double? = null,
    val originalInvoiceAmount: Double? = null,
    val invoiceTaxPercent: Double? = null,
    val originalLineQuantity: Double? = null,
    val isPartialCoverage: Boolean = false,
    val resolvedFromHistoricalInvoice: Boolean = false
) {
    val hasQuantity: Boolean
        get() = coveredQuantity != null && coveredQuantity.isFinite() && coveredQuantity > 0.0

    val hasOriginalRate: Boolean
        get() = originalUnitRate != null && originalUnitRate.isFinite() && originalUnitRate >= 0.0

    val hasOriginalAmount: Boolean
        get() = originalInvoiceAmount != null && originalInvoiceAmount.isFinite() && originalInvoiceAmount >= 0.0

    val hasAnyInvoiceFinancials: Boolean
        get() = hasQuantity || hasOriginalRate || hasOriginalAmount
}

object WarrantyInvoiceResolver {
    fun formatQuantity(quantity: Double): String {
        val rounded = CurrencyConfig.roundQuantity(quantity)
        return BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString()
    }

    fun validateEditInput(
        durationYears: Int?,
        selectedWarrantyTerms: List<String>,
        notes: String
    ): String? {
        if (durationYears == null || durationYears !in 1..99) {
            return "Warranty duration must be between 1 and 99 years."
        }
        if (selectedWarrantyTerms.size > 30) {
            return "A maximum of 30 warranty conditions is allowed."
        }
        if (selectedWarrantyTerms.any { it.trim().length > 1000 }) {
            return "Each warranty condition must be 1000 characters or fewer."
        }
        if (notes.trim().length > 500) {
            return "Notes must be 500 characters or fewer."
        }
        return null
    }

    fun validateFullEdit(draft: WarrantyEditDraft): String? {
        if (draft.certificateNumber.trim().isEmpty()) {
            return "Certificate number is required."
        }
        if (draft.certificateNumber.trim().length > 50) {
            return "Certificate number must be 50 characters or fewer."
        }
        if (draft.customerName.trim().isEmpty()) {
            return "Customer name is required."
        }
        if (draft.customerAddress.trim().isEmpty()) {
            return "Customer address is required."
        }
        if (draft.productName.trim().isEmpty()) {
            return "Covered product name is required."
        }
        if (draft.productUnit.trim().isEmpty()) {
            return "Product unit is required."
        }
        if (!WarrantyDateHelper.isValidIsoDate(draft.issueDate)) {
            return "Valid issue date (YYYY-MM-DD) is required."
        }
        if (!WarrantyDateHelper.isValidIsoDate(draft.startDate)) {
            return "Valid warranty start date (YYYY-MM-DD) is required."
        }
        if (draft.coveredQuantity != null && (!draft.coveredQuantity.isFinite() || draft.coveredQuantity <= 0.0)) {
            return "Warranty quantity must be greater than 0."
        }
        if (draft.originalUnitRate != null && (!draft.originalUnitRate.isFinite() || draft.originalUnitRate < 0.0)) {
            return "Rate per unit cannot be negative."
        }
        if (draft.originalInvoiceAmount != null && (!draft.originalInvoiceAmount.isFinite() || draft.originalInvoiceAmount < 0.0)) {
            return "Original invoice amount cannot be negative."
        }
        if (draft.invoiceTaxPercent != null && (!draft.invoiceTaxPercent.isFinite() || draft.invoiceTaxPercent !in 0.0..100.0)) {
            return "Tax percent must be between 0 and 100."
        }
        if (draft.sourceInvoiceLineIndex != null && draft.sourceInvoiceLineIndex !in 0..500) {
            return "Invalid source invoice line index."
        }
        return validateEditInput(
            durationYears = draft.durationYears,
            selectedWarrantyTerms = draft.selectedWarrantyTerms,
            notes = draft.notes
        )
    }

    /**
     * Builds an exact historical warranty coverage snapshot from an original invoice line item.
     * - Full coverage (`coveredQuantity == line.quantity`): uses the stored `line.amount` directly.
     * - Partial coverage (`coveredQuantity < line.quantity`): computes the proportional share of
     *   `line.amount` using HALF_UP 2-decimal precision while preserving the original `line.rate`.
     */
    fun buildCoverageSnapshotFromLineItem(
        invoice: Quotation,
        lineIndex: Int,
        coveredQuantityOverride: Double? = null
    ): ResolvedWarrantyInvoiceDetails? {
        if (lineIndex !in invoice.items.indices) return null
        val line = invoice.items[lineIndex]
        val lineQty = CurrencyConfig.roundQuantity(line.quantity)
        if (!lineQty.isFinite() || lineQty <= 0.0) return null

        val requestedQty = coveredQuantityOverride?.let { CurrencyConfig.roundQuantity(it) } ?: lineQty
        val safeCoveredQty = requestedQty.coerceIn(0.0001, lineQty)
        val isFullCoverage = kotlin.math.abs(safeCoveredQty - lineQty) < 0.00005

        val storedLineAmount = CurrencyConfig.roundAmount(line.amount)
        val coveredAmount = if (isFullCoverage) {
            storedLineAmount
        } else {
            BigDecimal.valueOf(storedLineAmount)
                .multiply(BigDecimal.valueOf(safeCoveredQty))
                .divide(BigDecimal.valueOf(lineQty), 2, RoundingMode.HALF_UP)
                .toDouble()
        }

        return ResolvedWarrantyInvoiceDetails(
            sourceQuotationId = invoice.id,
            invoiceNumber = invoice.invoiceNumber.ifBlank { invoice.quoteNumber },
            sourceInvoiceLineIndex = lineIndex,
            coveredQuantity = safeCoveredQty,
            unit = line.unit.ifBlank { "pcs" },
            originalUnitRate = CurrencyConfig.roundAmount(line.rate),
            originalInvoiceAmount = coveredAmount,
            invoiceTaxPercent = CurrencyConfig.roundAmount(line.taxPercent),
            originalLineQuantity = lineQty,
            isPartialCoverage = !isFullCoverage,
            resolvedFromHistoricalInvoice = true
        )
    }

    /**
     * Resolves warranty quantity, unit, original rate per unit, and original invoice amount.
     * Priority:
     * 1. Stored immutable snapshot fields on the warranty certificate (supplemented by the linked
     *    invoice line if linked by `sourceQuotationId` and a field was missing).
     * 2. Legacy unlinked certificates: ONLY when there is exactly ONE unambiguous converted invoice
     *    line matching both customer and product. If 0 or >1 matches exist, returns unavailable
     *    (`null` financials) without guessing or substituting current catalog `Product.rate`.
     */
    fun resolve(
        warranty: WarrantyCertificate,
        quotations: List<Quotation> = emptyList()
    ): ResolvedWarrantyInvoiceDetails {
        val fallbackUnit = warranty.productUnit.ifBlank { "pcs" }

        val linkedInvoice = warranty.sourceQuotationId
            .takeIf { it.isNotBlank() }
            ?.let { id -> quotations.firstOrNull { it.id == id } }

        val linkedLinePair: Pair<Int, QuoteLineItem>? = linkedInvoice?.let { inv ->
            val idx = warranty.sourceInvoiceLineIndex
            if (idx != null && idx in inv.items.indices) {
                idx to inv.items[idx]
            } else {
                val matchingLines = inv.items.mapIndexedNotNull { i, item ->
                    if (lineMatchesWarrantyProduct(item, warranty)) i to item else null
                }
                if (matchingLines.size == 1) matchingLines.first() else null
            }
        }

        val storedQty = warranty.coveredQuantity?.takeIf { it.isFinite() && it > 0.0 }
        val storedRate = warranty.originalUnitRate?.takeIf { it.isFinite() && it >= 0.0 }
        val storedAmount = warranty.originalInvoiceAmount?.takeIf { it.isFinite() && it >= 0.0 }

        if (storedQty != null || storedRate != null || storedAmount != null) {
            val lineFallback = linkedInvoice?.let { inv ->
                linkedLinePair?.let { (idx, _) ->
                    buildCoverageSnapshotFromLineItem(inv, idx, storedQty)
                }
            }
            val effectiveQty = storedQty ?: lineFallback?.coveredQuantity
            val originalLineQty = linkedLinePair?.second?.quantity?.let { CurrencyConfig.roundQuantity(it) }
            val isPartial = originalLineQty != null &&
                effectiveQty != null &&
                effectiveQty < (originalLineQty - 0.00005)
            return ResolvedWarrantyInvoiceDetails(
                sourceQuotationId = warranty.sourceQuotationId.ifBlank { linkedInvoice?.id.orEmpty() },
                invoiceNumber = warranty.sourceInvoiceNumber
                    .ifBlank { linkedInvoice?.invoiceNumber.orEmpty() }
                    .ifBlank { linkedInvoice?.quoteNumber.orEmpty() },
                sourceInvoiceLineIndex = warranty.sourceInvoiceLineIndex ?: linkedLinePair?.first,
                coveredQuantity = effectiveQty,
                unit = warranty.productUnit.ifBlank { linkedLinePair?.second?.unit.orEmpty() }.ifBlank { fallbackUnit },
                originalUnitRate = storedRate ?: lineFallback?.originalUnitRate,
                originalInvoiceAmount = storedAmount ?: lineFallback?.originalInvoiceAmount,
                invoiceTaxPercent = warranty.invoiceTaxPercent ?: lineFallback?.invoiceTaxPercent,
                originalLineQuantity = originalLineQty,
                isPartialCoverage = isPartial,
                resolvedFromHistoricalInvoice = true
            )
        }

        if (linkedInvoice != null && linkedLinePair != null) {
            buildCoverageSnapshotFromLineItem(linkedInvoice, linkedLinePair.first)?.let { return it }
        }

        // Legacy unlinked certificate fallback: only resolve if there is ONE unambiguous converted invoice line
        if (warranty.sourceQuotationId.isBlank() && quotations.isNotEmpty()) {
            val candidateMatches = mutableListOf<Pair<Quotation, Int>>()
            quotations.filter { it.isConvertedToInvoice() }.forEach { inv ->
                val customerMatches = (warranty.customerId.isNotBlank() &&
                    warranty.customerId != "custom_client" &&
                    inv.customerId == warranty.customerId) ||
                    (warranty.customerName.isNotBlank() &&
                        inv.customerName.trim().equals(warranty.customerName.trim(), ignoreCase = true))
                if (customerMatches) {
                    inv.items.forEachIndexed { idx, line ->
                        if (lineMatchesWarrantyProduct(line, warranty)) {
                            candidateMatches += inv to idx
                        }
                    }
                }
            }
            if (candidateMatches.size == 1) {
                val (matchedInvoice, matchedIdx) = candidateMatches.first()
                buildCoverageSnapshotFromLineItem(matchedInvoice, matchedIdx)?.let { return it }
            }
        }

        return ResolvedWarrantyInvoiceDetails(
            sourceQuotationId = warranty.sourceQuotationId,
            invoiceNumber = warranty.sourceInvoiceNumber,
            sourceInvoiceLineIndex = warranty.sourceInvoiceLineIndex,
            coveredQuantity = null,
            unit = fallbackUnit,
            originalUnitRate = null,
            originalInvoiceAmount = null,
            invoiceTaxPercent = null,
            originalLineQuantity = null,
            isPartialCoverage = false,
            resolvedFromHistoricalInvoice = false
        )
    }

    private fun lineMatchesWarrantyProduct(line: QuoteLineItem, warranty: WarrantyCertificate): Boolean {
        val byId = warranty.productId.isNotBlank() &&
            warranty.productId != "custom_product" &&
            line.productId.isNotBlank() &&
            line.productId != "custom" &&
            line.productId == warranty.productId
        val byName = warranty.productName.isNotBlank() &&
            line.productName.trim().equals(warranty.productName.trim(), ignoreCase = true)
        return byId || byName
    }
}

@Keep
@IgnoreExtraProperties
data class WarrantyMonthlyUsageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val periodId: String = "",
    val timezone: String = QuotaPolicyHelper.IST_TIMEZONE,
    val periodStartMillis: Long = 0L,
    val periodEndMillis: Long = 0L,
    val freeAllowance: Int = QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT,
    val freeUsed: Int = 0,
    val freeRemaining: Int = QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT,
    val totalCreatedInPeriod: Int = 0,
    val premiumCreatedInPeriod: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ParsedTermClause(
    val text: String,
    val fontStyle: String = "NORMAL",
    val fontColor: String = "#0F172A"
)

object TermStyleHelper {
    val fontStyles: List<Pair<String, String>> = listOf(
        "NORMAL" to "Regular",
        "BOLD" to "Bold",
        "ITALIC" to "Italic",
        "BOLD_ITALIC" to "Bold Italic",
        "SERIF" to "Serif",
        "MONOSPACE" to "Mono"
    )

    val fontColors: List<Pair<String, String>> = listOf(
        "#0F172A" to "Slate Navy",
        "#1E3A8A" to "Royal Blue",
        "#047857" to "Emerald",
        "#B91C1C" to "Crimson Red",
        "#B45309" to "Amber Gold",
        "#6D28D9" to "Purple",
        "#475569" to "Charcoal"
    )

    fun styleLabel(styleCode: String): String {
        return fontStyles.firstOrNull { it.first.equals(styleCode, ignoreCase = true) }?.second ?: "Regular"
    }

    fun colorLabel(hexCode: String): String {
        return fontColors.firstOrNull { it.first.equals(hexCode, ignoreCase = true) }?.second ?: hexCode
    }

    fun plainClauseText(term: TermCondition): String = "${term.title.trim()}: ${term.content.trim()}"

    fun serializeTerm(term: TermCondition): String {
        val safeStyle = term.fontStyle.trim().ifBlank { "NORMAL" }.uppercase()
        val safeColor = term.fontColor.trim().ifBlank { "#0F172A" }
        return "[STYLE:$safeStyle|$safeColor]${plainClauseText(term)}"
    }

    fun parseStyledTerm(raw: String): ParsedTermClause {
        val trimmed = raw.trim()
        if (trimmed.startsWith("[STYLE:")) {
            val endBracket = trimmed.indexOf(']')
            if (endBracket > 7) {
                val meta = trimmed.substring(7, endBracket)
                val body = trimmed.substring(endBracket + 1).trim()
                val parts = meta.split("|")
                val style = parts.getOrNull(0)?.ifBlank { "NORMAL" } ?: "NORMAL"
                val color = parts.getOrNull(1)?.ifBlank { "#0F172A" } ?: "#0F172A"
                return ParsedTermClause(text = body, fontStyle = style, fontColor = color)
            }
        }
        return ParsedTermClause(text = trimmed, fontStyle = "NORMAL", fontColor = "#0F172A")
    }

    fun isTermSelected(selectedList: List<String>, term: TermCondition): Boolean {
        val targetPlain = plainClauseText(term)
        return selectedList.any { parseStyledTerm(it).text == targetPlain }
    }
}

@Keep
@IgnoreExtraProperties
data class QuoteLineItem(
    val productId: String = "",
    val productName: String = "",
    val description: String = "",
    val unit: String = "pcs",
    val quantity: Double = 1.0,
    val rate: Double = 0.0,
    val taxPercent: Double = 0.0,
    val amount: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId.ifBlank { "custom" },
        "productName" to productName.take(120),
        "description" to description.take(400),
        "unit" to unit.ifBlank { "pcs" }.take(30),
        "quantity" to CurrencyConfig.roundQuantity(quantity),
        "rate" to CurrencyConfig.roundAmount(rate),
        "taxPercent" to CurrencyConfig.roundAmount(taxPercent.coerceIn(0.0, 100.0)),
        "amount" to CurrencyConfig.roundAmount(amount)
    )

    companion object {
        fun fromMap(map: Map<*, *>): QuoteLineItem {
            val qty = CurrencyConfig.parseNumericSafely(map["quantity"], 1.0).coerceAtLeast(0.0001)
            val r = CurrencyConfig.parseNumericSafely(map["rate"], 0.0).coerceAtLeast(0.0)
            val tax = CurrencyConfig.parseNumericSafely(map["taxPercent"], 0.0).coerceIn(0.0, 100.0)
            val fallbackAmount = CurrencyConfig.computeLineAmount(qty, r, tax)
            val computedAmount = if (map.containsKey("amount")) {
                CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(map["amount"], fallbackAmount))
            } else {
                fallbackAmount
            }
            return QuoteLineItem(
                productId = (map["productId"] as? String).orEmpty(),
                productName = (map["productName"] as? String).orEmpty(),
                description = (map["description"] as? String).orEmpty(),
                unit = (map["unit"] as? String).orEmpty().ifBlank { "pcs" },
                quantity = qty,
                rate = CurrencyConfig.roundAmount(r),
                taxPercent = CurrencyConfig.roundAmount(tax),
                amount = computedAmount
            )
        }
    }
}

enum class PaymentStatus { UNPAID, PARTIALLY_PAID, PAID }

@Keep
@IgnoreExtraProperties
data class Quotation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quoteNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerAddress: String = "",
    val status: String = "SENT",
    val validUntil: String = "",
    val items: List<QuoteLineItem> = emptyList(),
    val selectedTerms: List<String> = emptyList(),
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val invoiceTerms: List<String> = emptyList(),
    val currency: String = CurrencyConfig.CODE_INR,
    val subtotal: Double = 0.0,
    val taxAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val notes: String = "",
    val customerTaxId: String = "",
    val amountReceived: Double = 0.0,
    val dueDate: String = "",
    val entitlementType: String = "",
    val entitlementPeriodId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
        const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    }

    fun isConvertedToInvoice(): Boolean {
        return status.equals("INVOICED", ignoreCase = true) || invoiceNumber.isNotBlank()
    }

    private fun expiryMillisFrom(createdMillis: Long): Long {
        val thirtyDayLimit = createdMillis + THIRTY_DAYS_MS
        val validUntilEnd = FormValidators.parseFlexibleDateMillis(validUntil)?.plus(ONE_DAY_MS)
        return maxOf(thirtyDayLimit, validUntilEnd ?: thirtyDayLimit)
    }

    /** Later of createdAt + 30 days and the end of the validUntil day. Null until createdAt is known. */
    fun expiryMillis(): Long? = createdAt?.toDate()?.time?.let { expiryMillisFrom(it) }

    fun isAutoExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isConvertedToInvoice() || !status.equals("SENT", ignoreCase = true)) return false
        val expiry = expiryMillis() ?: return false
        return nowMillis >= expiry
    }

    fun daysRemainingToInvoice(nowMillis: Long = System.currentTimeMillis()): Int? {
        if (isConvertedToInvoice() || !status.equals("SENT", ignoreCase = true)) return null
        val remainingMs = (expiryMillis() ?: expiryMillisFrom(nowMillis)) - nowMillis
        return ceil(remainingMs.toDouble() / ONE_DAY_MS.toDouble()).toInt().coerceAtLeast(0)
    }

    /** Rupee rounding that is included in grandTotal. 0.0 when the total is not a rounded one. */
    fun roundOffAmount(): Double {
        val exactTotal = subtotal + taxAmount - discountAmount
        val difference = grandTotal - exactTotal
        if (!difference.isFinite() || abs(difference) < 0.005 || abs(difference) >= 1.0) return 0.0
        return BigDecimal.valueOf(difference).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun balanceDue(): Double = CurrencyConfig.roundAmount((grandTotal - amountReceived).coerceAtLeast(0.0))

    fun paymentStatus(): PaymentStatus = when {
        balanceDue() <= 0.0 -> PaymentStatus.PAID
        amountReceived > 0.0 -> PaymentStatus.PARTIALLY_PAID
        else -> PaymentStatus.UNPAID
    }

    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isConvertedToInvoice() || balanceDue() <= 0.0) return false
        val dueDayStart = FormValidators.parseFlexibleDateMillis(dueDate) ?: return false
        return nowMillis >= dueDayStart + ONE_DAY_MS
    }

    fun effectiveStatus(nowMillis: Long = System.currentTimeMillis()): String {
        return when {
            isConvertedToInvoice() -> "INVOICED"
            isAutoExpired(nowMillis) -> "REJECTED"
            status.equals("DECLINED", ignoreCase = true) -> "REJECTED"
            else -> status
        }
    }
}

@Keep
@IgnoreExtraProperties
data class RazorpayPayment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val razorpayOrderId: String = "",
    val razorpayPaymentId: String = "",
    val receipt: String = "",
    val planType: String = "MONTHLY_PREMIUM",
    val planTitle: String = "",
    val quantity: Int = 1,
    val amountPaise: Long = 10000L,
    val amountInr: Double = 100.0,
    val currency: String = "INR",
    val creditsAdded: Int = 0,
    val mode: String = "TEST",
    val status: String = "CREATED", // CREATED, PENDING, VERIFIED, FAILED
    val entitlementGrantStatus: String = "", // PENDING, GRANTED, FAILED
    val entitlementGrantedAtMillis: Long = 0L,
    val membershipStartsAtMillis: Long = 0L,
    val membershipExpiresAtMillis: Long = 0L,
    val providerStatus: String = "",
    val lastVerificationError: String = "",
    val verifiedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyUsageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val periodId: String = "",
    val timezone: String = QuotaPolicyHelper.IST_TIMEZONE,
    val periodStartMillis: Long = 0L,
    val periodEndMillis: Long = 0L,
    val freeAllowance: Int = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
    val freeUsed: Int = 0,
    val freeRemaining: Int = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
    val totalCreatedInPeriod: Int = 0,
    val premiumCreatedInPeriod: Int = 0,
    val creditCreatedInPeriod: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreditGrantRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val razorpayPaymentId: String = "",
    val planType: String = "PER_QUOTATION",
    val creditsPurchased: Int = 0,
    val creditsConsumed: Int = 0,
    val creditsRemaining: Int = 0,
    val amountPaise: Long = 0L,
    val amountInr: Double = 0.0,
    val expiresAtMillis: Long = 0L,
    val purchasedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageHistoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quotationId: String = "",
    val quoteNumber: String = "",
    val entitlementType: String = "",
    val periodId: String = "",
    val creditGrantOrderId: String = "",
    val consumedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBackupSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val backupLabel: String = "",
    val customersCount: Int = 0,
    val productsCount: Int = 0,
    val termsCount: Int = 0,
    val quotationsCount: Int = 0,
    val backupJson: String = "",
    val hasImages: Boolean? = null,
    val payloadSizeBytes: Long = 0L,
    val payloadStorage: String = "INLINE",
    val schemaVersion: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Authoritative entitlement snapshot used across Dashboard, Settings, Plans & Billing, and Builder.
 * Strictly separated from stored Quotation document counts so deleting quotations NEVER restores quota.
 */
data class EntitlementSummary(
    val periodId: String = QuotaPolicyHelper.currentIstPeriodId(),
    val periodStartMillis: Long = 0L,
    val periodEndMillis: Long = 0L,
    val effectivePlan: String = "FREE", // MONTHLY_PREMIUM, CREDITS, FREE
    val isPremiumActive: Boolean = false,
    val isPremiumExpired: Boolean = false,
    val premiumStatus: String = "NONE", // ACTIVE, EXPIRED, NONE
    val premiumStartedAtMillis: Long = 0L,
    val premiumExpiresAtMillis: Long = 0L,
    val premiumRemainingDays: Int = 0,
    val monthlyFreeAllowance: Int = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
    val monthlyFreeUsed: Int = 0,
    val monthlyFreeRemaining: Int = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
    val totalCreatedInPeriod: Int = 0,
    val purchasedCreditsTotal: Int = 0,
    val purchasedCreditsConsumed: Int = 0,
    val purchasedCreditsRemaining: Int = 0,
    val totalAvailableQuotations: Int? = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
    val canCreateQuotation: Boolean = true,
    val warrantyFreeAllowance: Int = QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT,
    val warrantyFreeUsed: Int = 0,
    val warrantyFreeRemaining: Int = QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT,
    val warrantyTotalCreatedInPeriod: Int = 0,
    val canCreateWarranty: Boolean = true,
    val isServerSynced: Boolean = false
) {
    val isMonthlyFreeExhausted: Boolean
        get() = monthlyFreeRemaining <= 0

    val isWarrantyMonthlyFreeExhausted: Boolean
        get() = warrantyFreeRemaining <= 0

    fun formattedExpiryDate(): String {
        if (premiumExpiresAtMillis <= 0L) return ""
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(premiumExpiresAtMillis))
    }

    fun formattedResetDate(): String {
        if (periodEndMillis <= 0L) return "1st of next month"
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone(QuotaPolicyHelper.IST_TIMEZONE)
        }.format(Date(periodEndMillis))
    }

    fun limitReachedMessage(): String = QuotaPolicyHelper.QUOTA_EXCEEDED_MESSAGE

    fun warrantyLimitReachedMessage(): String = QuotaPolicyHelper.WARRANTY_QUOTA_EXCEEDED_MESSAGE

    fun warrantyShortStatusLabel(): String {
        return when {
            isPremiumActive -> "Unlimited · Premium"
            else -> "$warrantyFreeRemaining/$warrantyFreeAllowance free left this month"
        }
    }

    fun shortStatusLabel(): String {
        return when {
            isPremiumActive -> "Premium · ${premiumRemainingDays}d left · Unlimited"
            isPremiumExpired && purchasedCreditsRemaining > 0 ->
                "Premium Expired · $monthlyFreeRemaining free + $purchasedCreditsRemaining credit(s)"
            isPremiumExpired ->
                "Premium Expired · $monthlyFreeRemaining/$monthlyFreeAllowance free left"
            purchasedCreditsRemaining > 0 ->
                "$monthlyFreeRemaining/$monthlyFreeAllowance free + $purchasedCreditsRemaining credit(s)"
            else ->
                "$monthlyFreeRemaining/$monthlyFreeAllowance free left this month"
        }
    }
}

data class QuotaUsageStatus(
    val dailyInvoicesCount: Int,
    val monthlyInvoicesCount: Int,
    val dailyQuotationsCount: Int,
    val monthlyQuotationsCount: Int,
    val effectiveDailyUsed: Int,
    val effectiveMonthlyUsed: Int,
    val dailyLimit: Int = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
    val monthlyLimit: Int = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
    val isDailyLimitReached: Boolean,
    val isMonthlyLimitReached: Boolean,
    val isMonthlyPremiumActive: Boolean,
    val premiumRemainingDays: Int,
    val paidQuotationCredits: Int,
    val requiresPaymentToCreate: Boolean,
    val willConsumePaidCredit: Boolean
) {
    fun limitReasonMessage(): String {
        return when {
            isMonthlyLimitReached && !isMonthlyPremiumActive && paidQuotationCredits <= 0 ->
                QuotaPolicyHelper.QUOTA_EXCEEDED_MESSAGE
            isMonthlyLimitReached && !isMonthlyPremiumActive && paidQuotationCredits > 0 ->
                "Monthly free allowance used ($effectiveMonthlyUsed/$monthlyLimit). Next quotation will use 1 purchased credit ($paidQuotationCredits remaining)."
            else ->
                "Monthly free quota: $effectiveMonthlyUsed/$monthlyLimit used this month."
        }
    }
}

object QuotaPolicyHelper {
    const val FREE_MONTHLY_LIMIT = 10
    const val FREE_MONTHLY_WARRANTY_LIMIT = 5
    const val MONTHLY_PREMIUM_PRICE_INR = 100.0
    const val PER_QUOTATION_PRICE_INR = 10.0
    const val IST_TIMEZONE = "Asia/Kolkata"
    val CREDIT_PACK_OPTIONS: List<Int> = listOf(1, 2, 5, 10)
    val WARRANTY_DURATION_PRESETS: List<Int> = listOf(1, 2, 3, 5)
    const val QUOTA_EXCEEDED_MESSAGE =
        "You have used all 10 free quotations for this month. Purchase additional quotation credits or upgrade to Monthly Premium to continue creating quotations."
    const val WARRANTY_QUOTA_EXCEEDED_MESSAGE =
        "You have used all 5 free warranty certificates for this month. Upgrade to Monthly Premium for unlimited warranty certificates."

    fun currentIstPeriodId(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(IST_TIMEZONE)).apply {
            timeInMillis = nowMillis
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun istPeriodBounds(nowMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val tz = TimeZone.getTimeZone(IST_TIMEZONE)
        val startCal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    /**
     * Computes authoritative EntitlementSummary purely from BusinessProfile + MonthlyUsageRecord + WarrantyMonthlyUsageRecord.
     * NEVER counts stored quotation or warranty documents so deleting records never alters plan usage.
     * Quotation credits NEVER unlock warranty certificates.
     */
    fun computeEntitlementSummary(
        profile: BusinessProfile?,
        monthlyUsage: MonthlyUsageRecord?,
        nowMillis: Long = System.currentTimeMillis(),
        isServerSynced: Boolean = false,
        warrantyMonthlyUsage: WarrantyMonthlyUsageRecord? = null
    ): EntitlementSummary {
        val periodId = currentIstPeriodId(nowMillis)
        val (defaultStart, defaultEnd) = istPeriodBounds(nowMillis)
        val matchingUsage = monthlyUsage?.takeIf {
            it.periodId.isBlank() || it.periodId == periodId
        }
        val matchingWarrantyUsage = warrantyMonthlyUsage?.takeIf {
            it.periodId.isBlank() || it.periodId == periodId
        }

        val isPremiumActive = profile?.isMonthlyPremiumActive(nowMillis) == true
        val isPremiumExpired = profile?.isMonthlyPremiumExpired(nowMillis) == true
        val premiumStatus = profile?.premiumMembershipStatus(nowMillis) ?: "NONE"
        val remainingDays = profile?.subscriptionRemainingDays(nowMillis) ?: 0

        val allowance = FREE_MONTHLY_LIMIT
        val freeUsed = (matchingUsage?.freeUsed ?: 0).coerceAtLeast(0)
        val freeRemaining = (allowance - freeUsed).coerceAtLeast(0)
        val totalCreated = maxOf(freeUsed, matchingUsage?.totalCreatedInPeriod ?: 0)

        val warrantyAllowance = FREE_MONTHLY_WARRANTY_LIMIT
        val warrantyFreeUsed = (matchingWarrantyUsage?.freeUsed ?: 0).coerceAtLeast(0)
        val warrantyFreeRemaining = (warrantyAllowance - warrantyFreeUsed).coerceAtLeast(0)
        val warrantyTotalCreated = maxOf(warrantyFreeUsed, matchingWarrantyUsage?.totalCreatedInPeriod ?: 0)
        val canCreateWarranty = isPremiumActive || warrantyFreeRemaining > 0

        val creditsRemaining = (profile?.paidQuotationCredits ?: 0).coerceAtLeast(0)
        val creditsConsumed = (profile?.purchasedCreditsConsumed ?: 0).coerceAtLeast(0)
        val creditsTotal = maxOf(
            creditsRemaining + creditsConsumed,
            (profile?.purchasedCreditsTotal ?: 0).coerceAtLeast(0)
        )

        val canCreate = isPremiumActive || freeRemaining > 0 || creditsRemaining > 0
        val totalAvailable = if (isPremiumActive) null else (freeRemaining + creditsRemaining)
        val effectivePlan = when {
            isPremiumActive -> "MONTHLY_PREMIUM"
            creditsRemaining > 0 -> "CREDITS"
            else -> "FREE"
        }

        return EntitlementSummary(
            periodId = periodId,
            periodStartMillis = matchingUsage?.periodStartMillis?.takeIf { it > 0L } ?: defaultStart,
            periodEndMillis = matchingUsage?.periodEndMillis?.takeIf { it > 0L } ?: defaultEnd,
            effectivePlan = effectivePlan,
            isPremiumActive = isPremiumActive,
            isPremiumExpired = isPremiumExpired,
            premiumStatus = premiumStatus,
            premiumStartedAtMillis = profile?.subscriptionStartedAtMillis ?: 0L,
            premiumExpiresAtMillis = profile?.subscriptionExpiresAtMillis ?: 0L,
            premiumRemainingDays = remainingDays,
            monthlyFreeAllowance = allowance,
            monthlyFreeUsed = freeUsed,
            monthlyFreeRemaining = freeRemaining,
            totalCreatedInPeriod = totalCreated,
            purchasedCreditsTotal = creditsTotal,
            purchasedCreditsConsumed = creditsConsumed,
            purchasedCreditsRemaining = creditsRemaining,
            totalAvailableQuotations = totalAvailable,
            canCreateQuotation = canCreate,
            warrantyFreeAllowance = warrantyAllowance,
            warrantyFreeUsed = warrantyFreeUsed,
            warrantyFreeRemaining = warrantyFreeRemaining,
            warrantyTotalCreatedInPeriod = warrantyTotalCreated,
            canCreateWarranty = canCreateWarranty,
            isServerSynced = isServerSynced
        )
    }

    fun toQuotaUsageStatus(summary: EntitlementSummary): QuotaUsageStatus {
        val monthlyReached = summary.monthlyFreeRemaining <= 0
        val requiresPayment = !summary.isPremiumActive && monthlyReached && summary.purchasedCreditsRemaining <= 0
        val consumesCredit = !summary.isPremiumActive && monthlyReached && summary.purchasedCreditsRemaining > 0
        return QuotaUsageStatus(
            dailyInvoicesCount = 0,
            monthlyInvoicesCount = 0,
            dailyQuotationsCount = 0,
            monthlyQuotationsCount = summary.monthlyFreeUsed,
            effectiveDailyUsed = 0,
            effectiveMonthlyUsed = summary.monthlyFreeUsed,
            dailyLimit = summary.monthlyFreeAllowance,
            monthlyLimit = summary.monthlyFreeAllowance,
            isDailyLimitReached = false,
            isMonthlyLimitReached = monthlyReached,
            isMonthlyPremiumActive = summary.isPremiumActive,
            premiumRemainingDays = summary.premiumRemainingDays,
            paidQuotationCredits = summary.purchasedCreditsRemaining,
            requiresPaymentToCreate = requiresPayment,
            willConsumePaidCredit = consumesCredit
        )
    }

    /**
     * Backwards-compatible helper delegating to EntitlementSummary (never reads quotations.size).
     */
    fun evaluateQuota(
        @Suppress("UNUSED_PARAMETER") quotations: List<Quotation>,
        profile: BusinessProfile?,
        monthlyUsage: MonthlyUsageRecord? = null,
        simulateQuotaExceeded: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): QuotaUsageStatus {
        val effectiveUsage = if (simulateQuotaExceeded) {
            (monthlyUsage ?: MonthlyUsageRecord(periodId = currentIstPeriodId(nowMillis))).copy(
                freeUsed = FREE_MONTHLY_LIMIT,
                freeRemaining = 0
            )
        } else {
            monthlyUsage
        }
        return toQuotaUsageStatus(
            computeEntitlementSummary(
                profile = profile,
                monthlyUsage = effectiveUsage,
                nowMillis = nowMillis
            )
        )
    }
}
