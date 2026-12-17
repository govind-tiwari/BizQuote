package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode

/** Converts a rupee amount to words with the Indian system (thousand, lakh, crore). */
object AmountInWords {

    private val SMALL = listOf(
        "Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
        "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
    )
    private val TENS = listOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )
    private val UNITS = listOf(
        10_000_000L to "Crore",
        100_000L to "Lakh",
        1_000L to "Thousand",
        100L to "Hundred"
    )

    fun rupees(amount: Double): String {
        val safe = if (amount.isFinite() && amount > 0.0) BigDecimal.valueOf(amount) else BigDecimal.ZERO
        // Larger amounts do not fit in a Long of paise
        if (safe >= BigDecimal("1E16")) return "Rupees ${safe.setScale(2, RoundingMode.HALF_UP).toPlainString()} Only"
        val totalPaise = safe.setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong()
        val paise = totalPaise % 100
        val paisePart = if (paise > 0) " and ${words(paise)} Paise" else ""
        return "Rupees ${words(totalPaise / 100)}$paisePart Only"
    }

    private fun words(value: Long): String {
        if (value < 20) return SMALL[value.toInt()]
        if (value < 100) {
            val unit = (value % 10).toInt()
            return TENS[(value / 10).toInt()] + if (unit > 0) " ${SMALL[unit]}" else ""
        }
        val (size, name) = UNITS.first { value >= it.first }
        val rest = value % size
        return "${words(value / size)} $name" + if (rest > 0) " ${words(rest)}" else ""
    }
}
