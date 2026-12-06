package com.example.data

import androidx.annotation.Keep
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

    fun computeQuotationTotals(
        items: List<QuoteLineItem>,
        rawDiscount: Double = 0.0
    ): QuotationTotals {
        var subtotalBd = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var taxBd = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        for (item in items) {
            subtotalBd = subtotalBd.add(computeLineBase(item.quantity, item.rate))
            taxBd = taxBd.add(computeLineTax(item.quantity, item.rate, item.taxPercent))
        }
        val discountBd = if (rawDiscount.isFinite() && rawDiscount > 0.0) {
            BigDecimal.valueOf(rawDiscount).setScale(2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        }
        val grandBd = subtotalBd.add(taxBd).subtract(discountBd).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)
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

    fun shouldHideCompanyIdentityBlock(): Boolean {
        return hasHeaderOrFooter() && onlyShowHeaderFooter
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
            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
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

    fun isAutoRejectedBy30DayRule(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isConvertedToInvoice()) return false
        if (!status.equals("SENT", ignoreCase = true)) return false
        val createdMillis = createdAt?.toDate()?.time ?: return false
        return (nowMillis - createdMillis) >= THIRTY_DAYS_MS
    }

    fun daysRemainingToInvoice(nowMillis: Long = System.currentTimeMillis()): Int? {
        if (isConvertedToInvoice() || !status.equals("SENT", ignoreCase = true)) return null
        val createdMillis = createdAt?.toDate()?.time ?: nowMillis
        val elapsedDays = ((nowMillis - createdMillis).coerceAtLeast(0L) / ONE_DAY_MS).toInt()
        return (30 - elapsedDays).coerceAtLeast(0)
    }

    fun effectiveStatus(nowMillis: Long = System.currentTimeMillis()): String {
        return when {
            isConvertedToInvoice() -> "INVOICED"
            isAutoRejectedBy30DayRule(nowMillis) -> "REJECTED"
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
