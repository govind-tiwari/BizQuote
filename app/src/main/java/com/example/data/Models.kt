package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
    val currencySymbol: String = "₹",
    val passwordPin: String = "",
    val logoBase64: String = "",
    val signatureBase64: String = "",
    val headerBase64: String = "",
    val footerBase64: String = "",
    val onlyShowHeaderFooter: Boolean = true,
    val subscriptionPlan: String = "FREE",
    val subscriptionExpiresAtMillis: Long = 0L,
    val paidQuotationCredits: Int = 0,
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

    fun subscriptionRemainingDays(nowMillis: Long = System.currentTimeMillis()): Int {
        if (!isMonthlyPremiumActive(nowMillis)) return 0
        val diff = (subscriptionExpiresAtMillis - nowMillis).coerceAtLeast(0L)
        return ((diff / Quotation.ONE_DAY_MS) + 1L).toInt()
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
        "quantity" to quantity,
        "rate" to rate,
        "taxPercent" to taxPercent,
        "amount" to amount
    )

    companion object {
        fun fromMap(map: Map<*, *>): QuoteLineItem {
            val qty = (map["quantity"] as? Number)?.toDouble() ?: 1.0
            val r = (map["rate"] as? Number)?.toDouble() ?: 0.0
            val tax = (map["taxPercent"] as? Number)?.toDouble() ?: 0.0
            val base = qty * r
            val computedAmount = (map["amount"] as? Number)?.toDouble() ?: (base + (base * tax / 100.0))
            return QuoteLineItem(
                productId = (map["productId"] as? String).orEmpty(),
                productName = (map["productName"] as? String).orEmpty(),
                description = (map["description"] as? String).orEmpty(),
                unit = (map["unit"] as? String).orEmpty().ifBlank { "pcs" },
                quantity = qty,
                rate = r,
                taxPercent = tax,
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
    val subtotal: Double = 0.0,
    val taxAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val notes: String = "",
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
    val providerStatus: String = "",
    val lastVerificationError: String = "",
    val verifiedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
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

data class QuotaUsageStatus(
    val dailyInvoicesCount: Int,
    val monthlyInvoicesCount: Int,
    val dailyQuotationsCount: Int,
    val monthlyQuotationsCount: Int,
    val effectiveDailyUsed: Int,
    val effectiveMonthlyUsed: Int,
    val dailyLimit: Int = QuotaPolicyHelper.FREE_DAILY_LIMIT,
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
            isDailyLimitReached && isMonthlyLimitReached ->
                "Free tier limit reached: $effectiveDailyUsed/$dailyLimit today and $effectiveMonthlyUsed/$monthlyLimit this month."
            isDailyLimitReached ->
                "Daily limit reached: $effectiveDailyUsed/$dailyLimit invoices/quotations created today (Max 3/day on Free plan)."
            isMonthlyLimitReached ->
                "Monthly limit reached: $effectiveMonthlyUsed/$monthlyLimit invoices/quotations created this month (Max 5/month on Free plan)."
            else ->
                "Free quota used: $effectiveDailyUsed/$dailyLimit today • $effectiveMonthlyUsed/$monthlyLimit this month."
        }
    }
}

object QuotaPolicyHelper {
    const val FREE_DAILY_LIMIT = 3
    const val FREE_MONTHLY_LIMIT = 5
    const val MONTHLY_PREMIUM_PRICE_INR = 100.0
    const val PER_QUOTATION_PRICE_INR = 10.0

    fun evaluateQuota(
        quotations: List<Quotation>,
        profile: BusinessProfile?,
        simulateQuotaExceeded: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): QuotaUsageStatus {
        val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentYear = nowCal.get(java.util.Calendar.YEAR)
        val currentMonth = nowCal.get(java.util.Calendar.MONTH)
        val currentDayOfYear = nowCal.get(java.util.Calendar.DAY_OF_YEAR)

        var dailyInv = 0
        var monthlyInv = 0
        var dailyQuotes = 0
        var monthlyQuotes = 0

        val itemCal = java.util.Calendar.getInstance()
        quotations.forEach { q ->
            val createdMs = q.createdAt?.toDate()?.time ?: nowMillis
            itemCal.timeInMillis = createdMs
            val isSameYear = itemCal.get(java.util.Calendar.YEAR) == currentYear
            val isSameMonth = isSameYear && itemCal.get(java.util.Calendar.MONTH) == currentMonth
            val isSameDay = isSameYear && itemCal.get(java.util.Calendar.DAY_OF_YEAR) == currentDayOfYear

            if (isSameDay) dailyQuotes++
            if (isSameMonth) monthlyQuotes++

            if (q.isConvertedToInvoice()) {
                val updatedMs = (q.updatedAt ?: q.createdAt)?.toDate()?.time ?: createdMs
                itemCal.timeInMillis = updatedMs
                val invSameYear = itemCal.get(java.util.Calendar.YEAR) == currentYear
                val invSameMonth = invSameYear && itemCal.get(java.util.Calendar.MONTH) == currentMonth
                val invSameDay = invSameYear && itemCal.get(java.util.Calendar.DAY_OF_YEAR) == currentDayOfYear

                if (invSameDay) dailyInv++
                if (invSameMonth) monthlyInv++
            }
        }

        val effectiveDaily = if (simulateQuotaExceeded) maxOf(dailyInv, dailyQuotes, FREE_DAILY_LIMIT) else maxOf(dailyInv, dailyQuotes)
        val effectiveMonthly = if (simulateQuotaExceeded) maxOf(monthlyInv, monthlyQuotes, FREE_MONTHLY_LIMIT) else maxOf(monthlyInv, monthlyQuotes)

        val premiumActive = profile?.isMonthlyPremiumActive(nowMillis) == true
        val remainingDays = profile?.subscriptionRemainingDays(nowMillis) ?: 0
        val paidCredits = profile?.paidQuotationCredits ?: 0

        /*
         * NOTE: Premium charges & quota limits are commented out for future use so quotations and
         * invoices remain 100% free and unlimited for all users right now.
         *
         * val dailyReached = effectiveDaily >= FREE_DAILY_LIMIT
         * val monthlyReached = effectiveMonthly >= FREE_MONTHLY_LIMIT
         * val overFreeQuota = dailyReached || monthlyReached
         * val requiresPayment = overFreeQuota && !premiumActive && paidCredits <= 0
         * val consumesCredit = overFreeQuota && !premiumActive && paidCredits > 0
         */
        val dailyReached = false
        val monthlyReached = false
        val requiresPayment = false
        val consumesCredit = false

        return QuotaUsageStatus(
            dailyInvoicesCount = dailyInv,
            monthlyInvoicesCount = monthlyInv,
            dailyQuotationsCount = dailyQuotes,
            monthlyQuotationsCount = monthlyQuotes,
            effectiveDailyUsed = effectiveDaily,
            effectiveMonthlyUsed = effectiveMonthly,
            isDailyLimitReached = dailyReached,
            isMonthlyLimitReached = monthlyReached,
            isMonthlyPremiumActive = premiumActive,
            premiumRemainingDays = remainingDays,
            paidQuotationCredits = paidCredits,
            requiresPaymentToCreate = requiresPayment,
            willConsumePaidCredit = consumesCredit
        )
    }
}


