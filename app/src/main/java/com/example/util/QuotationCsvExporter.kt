package com.example.util

import com.example.data.PaymentStatus
import com.example.data.Quotation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds a spreadsheet-safe CSV of quotations and invoices.
 */
object QuotationCsvExporter {
    private const val UTF8_BOM = "﻿"
    private const val LINE_END = "\r\n"

    private val HEADERS = listOf(
        "Quotation Number", "Quotation Date", "Status", "Valid Until",
        "Customer", "Customer Phone", "Customer Email", "Customer GSTIN",
        "Invoice Number", "Invoice Date", "Due Date",
        "Subtotal", "Discount", "Tax", "Round Off", "Grand Total",
        "Received", "Balance Due", "Payment Status"
    )

    fun buildFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        return "BizQuote-Quotations-$date.csv"
    }

    fun buildCsv(quotations: List<Quotation>): String = buildString {
        append(UTF8_BOM)
        append(HEADERS.joinToString(",") { textCell(it) }).append(LINE_END)
        quotations.forEach { append(buildRow(it)).append(LINE_END) }
    }

    private fun buildRow(quotation: Quotation): String {
        val isInvoice = quotation.isConvertedToInvoice()
        return listOf(
            textCell(quotation.quoteNumber),
            textCell(
                quotation.createdAt?.toDate()
                    ?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it) }
                    .orEmpty()
            ),
            textCell(statusLabel(quotation)),
            textCell(quotation.validUntil),
            textCell(quotation.customerName),
            textCell(quotation.customerPhone),
            textCell(quotation.customerEmail),
            textCell(quotation.customerTaxId),
            textCell(quotation.invoiceNumber),
            textCell(quotation.invoiceDate),
            textCell(quotation.dueDate),
            numberCell(quotation.subtotal),
            numberCell(quotation.discountAmount),
            numberCell(quotation.taxAmount),
            numberCell(quotation.roundOffAmount()),
            numberCell(quotation.grandTotal),
            if (isInvoice) numberCell(quotation.amountReceived) else "",
            if (isInvoice) numberCell(quotation.balanceDue()) else "",
            if (isInvoice) textCell(paymentLabel(quotation.paymentStatus())) else ""
        ).joinToString(",")
    }

    fun paymentLabel(status: PaymentStatus): String = when (status) {
        PaymentStatus.UNPAID -> "Unpaid"
        PaymentStatus.PARTIALLY_PAID -> "Partly paid"
        PaymentStatus.PAID -> "Paid"
    }

    private fun statusLabel(quotation: Quotation): String = when {
        quotation.isConvertedToInvoice() -> "Invoiced"
        quotation.isAutoExpired() -> "Expired"
        else -> when (quotation.effectiveStatus().uppercase(Locale.US)) {
            "DRAFT" -> "Draft"
            "ACCEPTED" -> "Approved"
            "REJECTED" -> "Declined"
            else -> "Sent"
        }
    }

    // A leading = + - @ makes a spreadsheet run the cell as a formula.
    internal fun textCell(value: String): String {
        val isFormula = value.trimStart().firstOrNull()?.let { it in "=+-@" } == true
        val safe = if (isFormula) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    private fun numberCell(value: Double): String = String.format(Locale.US, "%.2f", value)
}
