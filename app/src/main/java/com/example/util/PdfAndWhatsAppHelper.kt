package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.Quotation
import com.example.data.TermStyleHelper
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyDateHelper
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PdfAndWhatsAppHelper {

    data class PdfExportResult(
        val file: File,
        val contentUri: Uri,
        val savedToDownloadsPath: String
    )

    /**
     * Wraps arbitrary multi-line or long text into lines that fit within [maxWidth] pixels
     * according to [paint]. Preserves explicit newline characters ('\n') and breaks extra-long
     * unbroken tokens at character boundaries so text never gets truncated to 1 line or overflows.
     */
    fun wrapTextToLines(text: String, paint: Paint, maxWidth: Float): List<String> {
        val cleaned = text.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (cleaned.isEmpty()) return emptyList()
        val safeMaxWidth = maxWidth.coerceAtLeast(40f)
        val result = mutableListOf<String>()

        val paragraphs = cleaned.split("\n")
        for (paragraph in paragraphs) {
            val trimmedPara = paragraph.trim()
            if (trimmedPara.isEmpty()) {
                result.add("")
                continue
            }

            val words = trimmedPara.split(Regex("\\s+"))
            var currentLine = StringBuilder()

            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(candidate) <= safeMaxWidth) {
                    currentLine.clear()
                    currentLine.append(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result.add(currentLine.toString())
                        currentLine = StringBuilder()
                    }
                    if (paint.measureText(word) <= safeMaxWidth) {
                        currentLine.append(word)
                    } else {
                        var start = 0
                        while (start < word.length) {
                            val count = paint.breakText(
                                word,
                                start,
                                word.length,
                                true,
                                safeMaxWidth,
                                null
                            ).coerceAtLeast(1)
                            val chunk = word.substring(start, start + count)
                            if (start + count < word.length) {
                                result.add(chunk)
                            } else {
                                currentLine.append(chunk)
                            }
                            start += count
                        }
                    }
                }
            }
            if (currentLine.isNotEmpty()) {
                result.add(currentLine.toString())
            }
        }
        return result
    }

    /**
     * Generates a complete A4 PDF quotation or tax invoice:
     * - Header Banner is rendered ONLY on the 1st page of the document.
     * - Business Details (automatically hidden when Header/Footer is present and onlyShowHeaderFooter is enabled).
     * - Customer Details, Line Items Table, Notes/Bank Details, and Financial Totals.
     * - Selected Terms & Conditions (full-width multi-line wrapping across pages if needed).
     * - Salutation & Authorized Signature placed at the end AFTER all Terms & Conditions.
     * - Footer Banner is rendered ONLY on the LAST page of the document.
     */
    /**
     * Off-main-thread wrapper around [generateQuotationPdf] so PDF rendering, Base64 decoding,
     * and MediaStore/file writes never block Compose UI frames.
     */
    suspend fun generateQuotationPdfAsync(
        context: Context,
        quotation: Quotation,
        businessProfile: BusinessProfile?,
        isInvoice: Boolean = false,
        onlyShowHeaderFooterOverride: Boolean? = null
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        generateQuotationPdf(
            context = context,
            quotation = quotation,
            businessProfile = businessProfile,
            isInvoice = isInvoice,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride
        )
    }

    fun generateQuotationPdf(
        context: Context,
        quotation: Quotation,
        businessProfile: BusinessProfile?,
        isInvoice: Boolean = false,
        onlyShowHeaderFooterOverride: Boolean? = null
    ): Result<PdfExportResult> {
        return try {
            val pdfDoc = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 32f
            val rightEdge = pageWidth - margin

            val navyColor = Color.parseColor("#09090B")
            val slateColor = Color.parseColor("#52525B")
            val lightSlateBg = Color.parseColor("#F4F4F5")
            val borderGray = Color.parseColor("#E4E4E7")

            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navyColor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 14f
            }
            val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slateColor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textSize = 10f
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = borderGray
            }

            val headerBmp = businessProfile?.headerBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
            val footerBmp = businessProfile?.footerBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
            val hasHeaderOrFooter = headerBmp != null || footerBmp != null
            val onlyShowHeaderFooter = onlyShowHeaderFooterOverride ?: (businessProfile?.onlyShowHeaderFooter ?: true)
            val hideCompanyIdentity = hasHeaderOrFooter && onlyShowHeaderFooter

            val bizName = businessProfile?.businessName?.ifBlank { "BizQuote Studio" } ?: "BizQuote Studio"
            val docHeading = if (isInvoice) "TAX INVOICE" else "QUOTATION"
            val dateFormatted = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(
                quotation.createdAt?.toDate() ?: Date()
            )

            // Reserve space at the bottom so content never collides with the bottom margin or last-page footer
            val lastPageFooterReservedHeight = if (footerBmp != null) 74f else 38f
            val regularPageBottomLimit = pageHeight - 32f

            var currentPageNumber = 1
            var currentPage = pdfDoc.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
            )
            var canvas: Canvas = currentPage.canvas
            var currentY = 24f

            /**
             * Draws the Footer ONLY on the last page of the document.
             */
            fun drawLastPageFooter(targetCanvas: Canvas, totalPages: Int) {
                if (footerBmp != null) {
                    val footerRect = RectF(margin, pageHeight - 66f, rightEdge, pageHeight - 20f)
                    targetCanvas.drawBitmap(footerBmp, null, footerRect, null)
                } else {
                    val footerPaint = Paint(regularPaint).apply {
                        textSize = 8f
                        color = slateColor
                    }
                    val genText = if (hideCompanyIdentity) {
                        "Generated via BizQuote"
                    } else {
                        "Generated via BizQuote  •  $bizName"
                    }
                    targetCanvas.drawText(genText, margin, pageHeight - 22f, footerPaint)
                    if (totalPages > 1) {
                        val pageNumPaint = Paint(footerPaint).apply {
                            textAlign = Paint.Align.RIGHT
                        }
                        targetCanvas.drawText("Page $totalPages of $totalPages", rightEdge, pageHeight - 22f, pageNumPaint)
                    }
                }
            }

            /**
             * Starts a continuation page when content exceeds [bottomLimit].
             * NOTE: Does NOT draw the Footer on the old page (Footer is strictly for the LAST page),
             * and does NOT draw the Header Banner on the new page (Header is strictly for the 1ST page).
             */
            fun startNewPageIfNeeded(requiredHeight: Float, bottomLimit: Float = regularPageBottomLimit) {
                if (currentY + requiredHeight > bottomLimit) {
                    pdfDoc.finishPage(currentPage)
                    currentPageNumber++
                    currentPage = pdfDoc.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
                    )
                    canvas = currentPage.canvas
                    currentY = 28f
                }
            }

            // 1. Header Image Banner — Drawn ONLY on the 1st Page of the Document
            if (headerBmp != null) {
                val destRect = RectF(margin, currentY, rightEdge, currentY + 66f)
                canvas.drawBitmap(headerBmp, null, destRect, null)
                currentY += 76f
            } else {
                fillPaint.color = navyColor
                canvas.drawRect(margin, currentY, rightEdge, currentY + 5f, fillPaint)
                currentY += 16f
            }

            // 2. Company Details (only when NOT in Header/Footer-only mode) + QUOTATION / TAX INVOICE Metadata
            val topBlockY = currentY

            if (hideCompanyIdentity) {
                val leftHeadingPaint = Paint(boldPaint).apply {
                    textAlign = Paint.Align.LEFT
                    textSize = 18f
                    color = navyColor
                }
                canvas.drawText(docHeading, margin, topBlockY + 16f, leftHeadingPaint)

                regularPaint.textSize = 9.5f
                regularPaint.color = slateColor
                val statusLabel = if (isInvoice) "Status: INVOICED" else "Status: ${quotation.effectiveStatus()}"
                canvas.drawText(statusLabel, margin, topBlockY + 31f, regularPaint)

                val rightMetaPaint = Paint(regularPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 9.5f
                    color = navyColor
                }
                if (isInvoice) {
                    val invNo = quotation.invoiceNumber.ifBlank { "INV-${quotation.quoteNumber.removePrefix("QT-")}" }
                    val invDate = quotation.invoiceDate.ifBlank { dateFormatted }
                    canvas.drawText("Invoice #: $invNo  •  Date: $invDate", rightEdge, topBlockY + 15f, rightMetaPaint)
                    canvas.drawText("Ref Quote #: ${quotation.quoteNumber}", rightEdge, topBlockY + 30f, rightMetaPaint)
                } else {
                    canvas.drawText("Quote #: ${quotation.quoteNumber}  •  Date: $dateFormatted", rightEdge, topBlockY + 15f, rightMetaPaint)
                    if (quotation.validUntil.isNotBlank()) {
                        canvas.drawText("Valid Until: ${quotation.validUntil}", rightEdge, topBlockY + 30f, rightMetaPaint)
                    }
                }
                currentY = topBlockY + 42f
            } else {
                var leftX = margin
                val logoBmp = businessProfile?.logoBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
                if (logoBmp != null) {
                    val logoRect = RectF(leftX, topBlockY, leftX + 54f, topBlockY + 54f)
                    canvas.drawBitmap(logoBmp, null, logoRect, null)
                    leftX += 64f
                }

                // Leave 170f on the right for the QUOTATION / TAX INVOICE metadata column
                val leftCompanyMaxWidth = (rightEdge - leftX - 170f).coerceAtLeast(150f)

                boldPaint.textSize = 15f
                boldPaint.color = navyColor
                var leftInfoY = currentY + 14f
                val bizNameLines = wrapTextToLines(bizName, boldPaint, leftCompanyMaxWidth)
                for (line in bizNameLines) {
                    canvas.drawText(line, leftX, leftInfoY, boldPaint)
                    leftInfoY += 16f
                }

                regularPaint.textSize = 9.2f
                regularPaint.color = slateColor

                if (!businessProfile?.tagline.isNullOrBlank()) {
                    val taglineLines = wrapTextToLines(businessProfile!!.tagline, regularPaint, leftCompanyMaxWidth)
                    for (line in taglineLines) {
                        canvas.drawText(line, leftX, leftInfoY, regularPaint)
                        leftInfoY += 12.5f
                    }
                }
                if (!businessProfile?.address.isNullOrBlank()) {
                    val addressLines = wrapTextToLines(businessProfile!!.address, regularPaint, leftCompanyMaxWidth)
                    for (line in addressLines) {
                        canvas.drawText(line, leftX, leftInfoY, regularPaint)
                        leftInfoY += 12.5f
                    }
                }
                val contactLine = listOfNotNull(
                    businessProfile?.phone?.takeIf { it.isNotBlank() },
                    businessProfile?.email?.takeIf { it.isNotBlank() },
                    businessProfile?.website?.takeIf { it.isNotBlank() }
                ).joinToString("  |  ")
                if (contactLine.isNotBlank()) {
                    val contactLines = wrapTextToLines(contactLine, regularPaint, leftCompanyMaxWidth)
                    for (line in contactLines) {
                        canvas.drawText(line, leftX, leftInfoY, regularPaint)
                        leftInfoY += 12.5f
                    }
                }
                if (!businessProfile?.taxId.isNullOrBlank()) {
                    boldPaint.textSize = 9.2f
                    val taxLines = wrapTextToLines("Tax / GST ID: ${businessProfile!!.taxId}", boldPaint, leftCompanyMaxWidth)
                    for (line in taxLines) {
                        canvas.drawText(line, leftX, leftInfoY, boldPaint)
                        leftInfoY += 12.5f
                    }
                }

                // Right Side: QUOTATION or TAX INVOICE Header & Number
                val rightAlignPaint = Paint(boldPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 17f
                    color = navyColor
                }
                canvas.drawText(docHeading, rightEdge, topBlockY + 16f, rightAlignPaint)

                val rightMetaPaint = Paint(regularPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 9.5f
                    color = navyColor
                }
                if (isInvoice) {
                    val invNo = quotation.invoiceNumber.ifBlank { "INV-${quotation.quoteNumber.removePrefix("QT-")}" }
                    val invDate = quotation.invoiceDate.ifBlank { dateFormatted }
                    canvas.drawText("Invoice #: $invNo", rightEdge, topBlockY + 32f, rightMetaPaint)
                    canvas.drawText("Ref Quote #: ${quotation.quoteNumber}", rightEdge, topBlockY + 45f, rightMetaPaint)
                    canvas.drawText("Invoice Date: $invDate", rightEdge, topBlockY + 58f, rightMetaPaint)
                    canvas.drawText("Status: INVOICED", rightEdge, topBlockY + 71f, rightMetaPaint)
                } else {
                    canvas.drawText("Quote #: ${quotation.quoteNumber}", rightEdge, topBlockY + 32f, rightMetaPaint)
                    canvas.drawText("Date: $dateFormatted", rightEdge, topBlockY + 45f, rightMetaPaint)
                    if (quotation.validUntil.isNotBlank()) {
                        canvas.drawText("Valid Until: ${quotation.validUntil}", rightEdge, topBlockY + 58f, rightMetaPaint)
                    }
                    canvas.drawText("Status: ${quotation.effectiveStatus()}", rightEdge, topBlockY + 71f, rightMetaPaint)
                }

                currentY = maxOf(leftInfoY, topBlockY + 80f) + 10f
            }

            // Divider
            canvas.drawLine(margin, currentY, rightEdge, currentY, strokePaint)
            currentY += 12f

            // 3. Customer ("Quotation Prepared For" / "Invoice Billed To") Box with Full Multi-Line Wrapping
            val customerInnerMaxWidth = (rightEdge - margin) - 24f
            val custNamePaint = Paint(boldPaint).apply {
                textSize = 11.5f
                color = navyColor
            }
            val custDetailPaint = Paint(regularPaint).apply {
                textSize = 9.2f
                color = slateColor
            }

            val custNameLines = wrapTextToLines(
                quotation.customerName.ifBlank { "Valued Customer" },
                custNamePaint,
                customerInnerMaxWidth
            )
            val custDetailsRaw = buildString {
                val contactParts = listOfNotNull(
                    quotation.customerPhone.takeIf { it.isNotBlank() }?.let { "Tel: $it" },
                    quotation.customerEmail.takeIf { it.isNotBlank() }
                ).joinToString("   •   ")
                if (contactParts.isNotBlank()) {
                    append(contactParts)
                }
                if (quotation.customerAddress.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(quotation.customerAddress.trim())
                }
            }
            val custDetailLines = wrapTextToLines(custDetailsRaw, custDetailPaint, customerInnerMaxWidth)

            val customerBoxHeight = 22f +
                (custNameLines.size * 14f) +
                (if (custDetailLines.isNotEmpty()) 4f + (custDetailLines.size * 12.5f) else 0f) +
                10f

            startNewPageIfNeeded(customerBoxHeight + 16f)

            fillPaint.color = lightSlateBg
            val customerBoxRect = RectF(margin, currentY, rightEdge, currentY + customerBoxHeight)
            canvas.drawRoundRect(customerBoxRect, 8f, 8f, fillPaint)

            boldPaint.textSize = 8.5f
            boldPaint.color = slateColor
            val preparedForLabel = if (isInvoice) "INVOICE BILLED TO" else "QUOTATION PREPARED FOR"
            canvas.drawText(preparedForLabel, margin + 12f, currentY + 14f, boldPaint)

            var custTextY = currentY + 28f
            for (line in custNameLines) {
                canvas.drawText(line, margin + 12f, custTextY, custNamePaint)
                custTextY += 14f
            }
            if (custDetailLines.isNotEmpty()) {
                custTextY += 2f
                for (line in custDetailLines) {
                    canvas.drawText(line, margin + 12f, custTextY, custDetailPaint)
                    custTextY += 12.5f
                }
            }

            currentY += customerBoxHeight + 14f

            // 4. Products Line Items Table Header & Multi-Line Wrapped Rows
            val colNoX = margin + 10f
            val colItemX = margin + 34f
            val colQtyX = margin + 275f
            val colRateX = margin + 350f
            val colTaxX = margin + 425f
            val colTotalRightX = rightEdge - 10f
            val itemColMaxWidth = (colQtyX - colItemX - 10f).coerceAtLeast(120f)

            fun drawTableHeader() {
                fillPaint.color = navyColor
                val tableHeaderRect = RectF(margin, currentY, rightEdge, currentY + 24f)
                canvas.drawRoundRect(tableHeaderRect, 4f, 4f, fillPaint)

                val headerTextPaint = Paint(boldPaint).apply {
                    color = Color.WHITE
                    textSize = 9.2f
                }
                canvas.drawText("#", colNoX, currentY + 15f, headerTextPaint)
                canvas.drawText("ITEM / DESCRIPTION", colItemX, currentY + 15f, headerTextPaint)
                canvas.drawText("QTY", colQtyX, currentY + 15f, headerTextPaint)
                canvas.drawText("RATE", colRateX, currentY + 15f, headerTextPaint)
                canvas.drawText("TAX %", colTaxX, currentY + 15f, headerTextPaint)
                headerTextPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("AMOUNT", colTotalRightX, currentY + 15f, headerTextPaint)
                currentY += 26f
            }

            startNewPageIfNeeded(54f)
            drawTableHeader()

            val currency = CurrencyConfig.SYMBOL_INR
            val itemTitlePaint = Paint(boldPaint).apply {
                color = navyColor
                textSize = 9.5f
            }
            val itemDescPaint = Paint(regularPaint).apply {
                color = slateColor
                textSize = 8.4f
            }

            quotation.items.forEachIndexed { index, item ->
                val nameLines = wrapTextToLines(
                    item.productName.ifBlank { "Item ${index + 1}" },
                    itemTitlePaint,
                    itemColMaxWidth
                )
                val descLines = if (item.description.isNotBlank()) {
                    wrapTextToLines(item.description, itemDescPaint, itemColMaxWidth)
                } else {
                    emptyList()
                }

                val nameBlockHeight = nameLines.size * 12.5f
                val descBlockHeight = if (descLines.isNotEmpty()) 2f + (descLines.size * 11f) else 0f
                val rowHeight = maxOf(24f, 10f + nameBlockHeight + descBlockHeight)

                if (currentY + rowHeight > regularPageBottomLimit) {
                    startNewPageIfNeeded(rowHeight + 30f)
                    drawTableHeader()
                }

                if (index % 2 == 1) {
                    fillPaint.color = Color.parseColor("#FAFAFA")
                    canvas.drawRect(margin, currentY, rightEdge, currentY + rowHeight, fillPaint)
                }

                regularPaint.color = navyColor
                regularPaint.textSize = 9.5f
                canvas.drawText("${index + 1}", colNoX, currentY + 14f, regularPaint)

                var itemTextY = currentY + 13.5f
                for (line in nameLines) {
                    canvas.drawText(line, colItemX, itemTextY, itemTitlePaint)
                    itemTextY += 12.5f
                }
                if (descLines.isNotEmpty()) {
                    itemTextY += 1f
                    for (line in descLines) {
                        canvas.drawText(line, colItemX, itemTextY, itemDescPaint)
                        itemTextY += 11f
                    }
                }

                regularPaint.color = navyColor
                regularPaint.textSize = 9.5f
                canvas.drawText("${formatNumber(item.quantity)} ${item.unit}", colQtyX, currentY + 14f, regularPaint)
                canvas.drawText(formatCurrency(item.rate, currency), colRateX, currentY + 14f, regularPaint)
                canvas.drawText("${formatNumber(item.taxPercent)}%", colTaxX, currentY + 14f, regularPaint)

                val amountPaint = Paint(boldPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 9.5f
                    color = navyColor
                }
                canvas.drawText(formatCurrency(item.amount, currency), colTotalRightX, currentY + 14f, amountPaint)

                currentY += rowHeight
                canvas.drawLine(margin, currentY, rightEdge, currentY, strokePaint)
            }

            currentY += 12f

            // 5. Financial Totals Summary (Right) & Multi-Line Wrapped Notes/Bank Info (Left)
            val labelX = rightEdge - 175f
            val notesMaxWidth = (labelX - margin - 20f).coerceAtLeast(140f)
            val noteBodyPaint = Paint(regularPaint).apply {
                textSize = 8.8f
                color = slateColor
            }
            val noteLines = if (quotation.notes.isNotBlank()) {
                wrapTextToLines(quotation.notes, noteBodyPaint, notesMaxWidth)
            } else {
                emptyList()
            }
            val bankLines = if (!businessProfile?.bankDetails.isNullOrBlank()) {
                wrapTextToLines(businessProfile!!.bankDetails, noteBodyPaint, notesMaxWidth)
            } else {
                emptyList()
            }

            val estimatedNotesHeight =
                (if (noteLines.isNotEmpty()) 16f + noteLines.size * 11.5f + 8f else 0f) +
                (if (bankLines.isNotEmpty()) 16f + bankLines.size * 11.5f + 8f else 0f)
            val estimatedSummaryHeight = maxOf(estimatedNotesHeight, 90f)

            startNewPageIfNeeded(estimatedSummaryHeight)

            val summaryStartY = currentY

            // Left: Multi-line Notes & Bank Details
            var notesY = summaryStartY + 10f
            if (noteLines.isNotEmpty()) {
                boldPaint.textSize = 9.5f
                boldPaint.color = navyColor
                canvas.drawText("Notes:", margin, notesY, boldPaint)
                notesY += 13f
                for (line in noteLines) {
                    canvas.drawText(line, margin, notesY, noteBodyPaint)
                    notesY += 11.5f
                }
                notesY += 6f
            }
            if (bankLines.isNotEmpty()) {
                boldPaint.textSize = 9.5f
                boldPaint.color = navyColor
                canvas.drawText("Bank / Payment Info:", margin, notesY, boldPaint)
                notesY += 13f
                for (line in bankLines) {
                    canvas.drawText(line, margin, notesY, noteBodyPaint)
                    notesY += 11.5f
                }
                notesY += 6f
            }

            // Right: Subtotal, Tax, Discount, Grand Total
            var totalsY = summaryStartY + 12f
            regularPaint.textSize = 9.5f
            regularPaint.color = slateColor

            val rightValPaint = Paint(boldPaint).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 9.5f
                color = navyColor
            }

            canvas.drawText("Subtotal:", labelX, totalsY, regularPaint)
            canvas.drawText(formatCurrency(quotation.subtotal, currency), rightEdge, totalsY, rightValPaint)
            totalsY += 15f

            canvas.drawText("Total Tax:", labelX, totalsY, regularPaint)
            canvas.drawText(formatCurrency(quotation.taxAmount, currency), rightEdge, totalsY, rightValPaint)
            totalsY += 15f

            if (quotation.discountAmount > 0.0) {
                canvas.drawText("Discount:", labelX, totalsY, regularPaint)
                canvas.drawText("- ${formatCurrency(quotation.discountAmount, currency)}", rightEdge, totalsY, rightValPaint)
                totalsY += 15f
            }

            fillPaint.color = navyColor
            val totalBox = RectF(labelX - 10f, totalsY - 4f, rightEdge, totalsY + 22f)
            canvas.drawRoundRect(totalBox, 6f, 6f, fillPaint)

            boldPaint.color = Color.WHITE
            boldPaint.textSize = 10.5f
            canvas.drawText("GRAND TOTAL", labelX, totalsY + 13f, boldPaint)
            rightValPaint.color = Color.WHITE
            rightValPaint.textSize = 11.5f
            canvas.drawText(formatCurrency(quotation.grandTotal, currency), rightEdge - 8f, totalsY + 13f, rightValPaint)

            currentY = maxOf(notesY, totalsY + 34f) + 10f
            canvas.drawLine(margin, currentY, rightEdge, currentY, strokePaint)
            currentY += 14f

            // 6. Selected Terms & Conditions (Full-Width Multi-Line Wrapped FIRST)
            val activeTermsList = if (isInvoice && quotation.invoiceTerms.isNotEmpty()) {
                quotation.invoiceTerms
            } else {
                quotation.selectedTerms
            }

            if (activeTermsList.isNotEmpty()) {
                startNewPageIfNeeded(36f)
                boldPaint.color = navyColor
                boldPaint.textSize = 10f
                val termsHeading = if (isInvoice) "INVOICE TERMS & CONDITIONS" else "TERMS & CONDITIONS"
                canvas.drawText(termsHeading, margin, currentY + 8f, boldPaint)
                currentY += 22f

                activeTermsList.forEachIndexed { idx, rawTerm ->
                    val parsed = TermStyleHelper.parseStyledTerm(rawTerm)
                    val termColor = try {
                        Color.parseColor(parsed.fontColor.ifBlank { "#52525B" })
                    } catch (_: Exception) {
                        slateColor
                    }
                    val termTypeface = when (parsed.fontStyle.uppercase()) {
                        "BOLD" -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        "ITALIC" -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                        "BOLD_ITALIC" -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                        "SERIF" -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                        "MONOSPACE" -> Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                        else -> Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    }
                    val termPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = termColor
                        typeface = termTypeface
                        textSize = 9f
                    }

                    val prefix = "${idx + 1}. "
                    val prefixWidth = termPaint.measureText(prefix)
                    val clauseMaxWidth = (rightEdge - (margin + prefixWidth)).coerceAtLeast(200f)
                    val wrappedClauseLines = wrapTextToLines(parsed.text, termPaint, clauseMaxWidth)

                    if (wrappedClauseLines.isNotEmpty()) {
                        wrappedClauseLines.forEachIndexed { lineIdx, clauseLine ->
                            startNewPageIfNeeded(16f)
                            if (lineIdx == 0) {
                                canvas.drawText(prefix, margin, currentY, termPaint)
                            }
                            canvas.drawText(clauseLine, margin + prefixWidth, currentY, termPaint)
                            currentY += 12.5f
                        }
                        currentY += 4f
                    }
                }
                currentY += 8f
            }

            // 7. Salutation & Authorized Signature Block — Placed at the END AFTER all Terms & Conditions
            val sigBmp = businessProfile?.signatureBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
            val salutationAndSignatureHeight = 96f
            val finalPageBottomLimit = pageHeight - lastPageFooterReservedHeight
            // Ensure Salutation + Signature AND the Last-Page Footer fit together on the final page
            startNewPageIfNeeded(salutationAndSignatureHeight, bottomLimit = finalPageBottomLimit)

            val salutationTopY = currentY + 6f
            val sigBoxLeft = rightEdge - 150f

            // Left: Salutation ("Thank you for your business!" & Warm Regards)
            val salutationHeadingPaint = Paint(boldPaint).apply {
                textSize = 9.5f
                color = navyColor
            }
            val salutationBodyPaint = Paint(regularPaint).apply {
                textSize = 8.8f
                color = slateColor
            }
            val salutationTitle = businessProfile?.tagline?.takeIf { it.isNotBlank() }
                ?: "Thank you for your business!"
            val salutationLines = wrapTextToLines(salutationTitle, salutationHeadingPaint, (sigBoxLeft - margin - 20f).coerceAtLeast(160f))
            var salutationY = salutationTopY + 14f
            for (line in salutationLines.take(2)) {
                canvas.drawText(line, margin, salutationY, salutationHeadingPaint)
                salutationY += 13f
            }
            canvas.drawText(
                if (isInvoice) "We appreciate your prompt payment." else "We look forward to working with you.",
                margin,
                salutationY + 2f,
                salutationBodyPaint
            )
            if (!hideCompanyIdentity) {
                canvas.drawText("Warm regards, $bizName", margin, salutationY + 15f, salutationBodyPaint)
            }

            // Right: Salutation ("For <Business Name>"), Signature Image, and "Authorized Signatory"
            val sigCenterX = (sigBoxLeft + rightEdge) / 2f
            if (!hideCompanyIdentity) {
                val forBizPaint = Paint(boldPaint).apply {
                    textSize = 8.8f
                    color = navyColor
                    textAlign = Paint.Align.CENTER
                }
                val forBizLines = wrapTextToLines("For $bizName", forBizPaint, 146f)
                var forBizY = salutationTopY + 10f
                for (line in forBizLines.take(2)) {
                    canvas.drawText(line, sigCenterX, forBizY, forBizPaint)
                    forBizY += 10.5f
                }
            }

            if (sigBmp != null) {
                val sigRect = RectF(sigBoxLeft + 6f, salutationTopY + 22f, rightEdge - 6f, salutationTopY + 66f)
                canvas.drawBitmap(sigBmp, null, sigRect, null)
            }
            canvas.drawLine(sigBoxLeft, salutationTopY + 70f, rightEdge, salutationTopY + 70f, strokePaint)

            val sigLabelPaint = Paint(boldPaint).apply {
                textSize = 8.8f
                color = navyColor
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Authorized Signatory", sigCenterX, salutationTopY + 82f, sigLabelPaint)

            currentY = salutationTopY + salutationAndSignatureHeight

            // 8. Footer Image Banner — Drawn ONLY on the LAST Page of the Document
            drawLastPageFooter(canvas, currentPageNumber)
            pdfDoc.finishPage(currentPage)

            // Save to cacheDir/quotations/ for FileProvider sharing
            val rawBaseName = if (isInvoice) {
                quotation.invoiceNumber.ifBlank { "INV_${quotation.quoteNumber}" }
            } else {
                quotation.quoteNumber
            }
            val safeFileName = rawBaseName.replace("[^a-zA-Z0-9_\\-]".toRegex(), "_")
                .ifBlank { if (isInvoice) "Invoice" else "Quotation" } + ".pdf"
            val quotesDir = File(context.cacheDir, "quotations").apply { mkdirs() }
            val pdfFile = File(quotesDir, safeFileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
            }
            pdfDoc.close()

            // Also save a copy to public Downloads on Android 10+ via MediaStore (zero permission!)
            val savedPath = savePdfToPublicDownloads(context, pdfFile, safeFileName)

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            Result.success(
                PdfExportResult(
                    file = pdfFile,
                    contentUri = contentUri,
                    savedToDownloadsPath = savedPath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun savePdfToPublicDownloads(context: Context, sourceFile: File, fileName: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BizQuote")
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    "Downloads/BizQuote/$fileName"
                } else {
                    sourceFile.absolutePath
                }
            } else {
                val appFilesDir = File(context.filesDir, "quotations").apply { mkdirs() }
                val dest = File(appFilesDir, fileName)
                sourceFile.copyTo(dest, overwrite = true)
                dest.absolutePath
            }
        } catch (_: Exception) {
            sourceFile.absolutePath
        }
    }

    /**
     * Opens the generated PDF in an installed PDF viewer or system share sheet.
     */
    fun openOrSharePdf(context: Context, exportResult: PdfExportResult) {
        try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(exportResult.contentUri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(viewIntent, "View or Save Quotation PDF"))
        } catch (_: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, exportResult.contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Quotation PDF"))
        }
    }

    /**
     * Shares the generated Quotation PDF and summary directly to WhatsApp (or system share sheet fallback).
     */
    fun sendQuotationToWhatsApp(
        context: Context,
        quotation: Quotation,
        businessProfile: BusinessProfile?,
        exportResult: PdfExportResult,
        isInvoice: Boolean = false
    ) {
        val bizName = businessProfile?.businessName?.ifBlank { "BizQuote" } ?: "BizQuote"
        val currency = CurrencyConfig.SYMBOL_INR
        val invNo = quotation.invoiceNumber.ifBlank { "INV-${quotation.quoteNumber.removePrefix("QT-")}" }
        val messageBody = buildString {
            append("Hello *${quotation.customerName}*,\n\n")
            if (isInvoice) {
                append("Please find attached your official Tax Invoice *$invNo* (against Quotation *${quotation.quoteNumber}*) from *$bizName*.\n\n")
            } else {
                append("Please find attached your official quotation *${quotation.quoteNumber}* from *$bizName*.\n\n")
            }
            append("• *Items:* ${quotation.items.size}\n")
            append("• *Grand Total:* ${formatCurrency(quotation.grandTotal, currency)}\n")
            if (isInvoice && quotation.invoiceDate.isNotBlank()) {
                append("• *Invoice Date:* ${quotation.invoiceDate}\n")
            } else if (quotation.validUntil.isNotBlank()) {
                append("• *Valid Until:* ${quotation.validUntil}\n")
            }
            append("\nThank you for your business!")
        }

        val cleanDigits = quotation.customerPhone.filter { it.isDigit() }
        val pm = context.packageManager
        val whatsappPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }

        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, exportResult.contentUri)
                putExtra(Intent.EXTRA_TEXT, messageBody)
                if (cleanDigits.isNotBlank()) {
                    putExtra("jid", "$cleanDigits@s.whatsapp.net")
                }
                if (whatsappPackage != null) {
                    setPackage(whatsappPackage)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Send Quotation via WhatsApp"))
        } catch (_: Exception) {
            val fallbackShare = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, exportResult.contentUri)
                putExtra(Intent.EXTRA_TEXT, messageBody)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallbackShare, "Share Quotation PDF"))
        }
    }

    /**
     * Off-main-thread wrapper around [generateWarrantyCertificatePdf].
     */
    suspend fun generateWarrantyCertificatePdfAsync(
        context: Context,
        warranty: WarrantyCertificate,
        businessProfile: BusinessProfile?,
        onlyShowHeaderFooterOverride: Boolean? = null
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        generateWarrantyCertificatePdf(
            context = context,
            warranty = warranty,
            businessProfile = businessProfile,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride
        )
    }

    /**
     * Generates a formal A4 Warranty Certificate PDF matching BizQuote branding:
     * - Header Banner (page 1 only) & Company identity / logo.
     * - Formal WARRANTY CERTIFICATE heading, unique certificate number, issue date, status.
     * - Customer details + certificate-specific address snapshot.
     * - Covered single product snapshot (name, SKU, unit, description).
     * - Warranty coverage summary strip (Duration in years, Start Date, Expiry Date).
     * - Immutable Warranty Terms & Conditions snapshot with multi-line wrapping & page breaks.
     * - Authorized Signatory + Footer Banner (last page only).
     */
    fun generateWarrantyCertificatePdf(
        context: Context,
        warranty: WarrantyCertificate,
        businessProfile: BusinessProfile?,
        onlyShowHeaderFooterOverride: Boolean? = null
    ): Result<PdfExportResult> {
        val pdfDoc = PdfDocument()
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 32f
            val rightEdge = pageWidth - margin

            val navyColor = Color.parseColor("#09090B")
            val emeraldColor = Color.parseColor("#047857")
            val slateColor = Color.parseColor("#52525B")
            val lightSlateBg = Color.parseColor("#F4F4F5")
            val borderGray = Color.parseColor("#E4E4E7")

            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navyColor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 14f
            }
            val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slateColor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textSize = 10f
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = borderGray
            }

            val headerBmp = businessProfile?.headerBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
            val footerBmp = businessProfile?.footerBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
            val hasHeaderOrFooter = headerBmp != null || footerBmp != null
            val onlyShowHeaderFooter = onlyShowHeaderFooterOverride ?: (businessProfile?.onlyShowHeaderFooter ?: true)
            val hideCompanyIdentity = hasHeaderOrFooter && onlyShowHeaderFooter

            val bizName = businessProfile?.businessName?.ifBlank { "BizQuote Studio" } ?: "BizQuote Studio"
            val issueDisplay = WarrantyDateHelper.formatDisplayDate(
                warranty.issueDate.ifBlank { WarrantyDateHelper.todayIsoIst() }
            )
            val startDisplay = WarrantyDateHelper.formatDisplayDate(
                warranty.startDate.ifBlank { warranty.issueDate }
            )
            val expiryDisplay = WarrantyDateHelper.formatDisplayDate(warranty.expiryDate)
            val statusLabel = warranty.effectiveStatus()

            val lastPageFooterReservedHeight = if (footerBmp != null) 74f else 38f
            val regularPageBottomLimit = pageHeight - 32f

            var currentPageNumber = 1
            var currentPage = pdfDoc.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
            )
            var canvas: Canvas = currentPage.canvas
            var currentY = 24f

            fun drawLastPageFooter(targetCanvas: Canvas, totalPages: Int) {
                if (footerBmp != null) {
                    val footerRect = RectF(margin, pageHeight - 66f, rightEdge, pageHeight - 20f)
                    targetCanvas.drawBitmap(footerBmp, null, footerRect, null)
                } else {
                    val footerPaint = Paint(regularPaint).apply {
                        textSize = 8f
                        color = slateColor
                    }
                    val genText = if (hideCompanyIdentity) {
                        "Warranty Certificate • Generated via BizQuote"
                    } else {
                        "Warranty Certificate • $bizName"
                    }
                    targetCanvas.drawText(genText, margin, pageHeight - 22f, footerPaint)
                    if (totalPages > 1) {
                        val pageNumPaint = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
                        targetCanvas.drawText("Page $totalPages of $totalPages", rightEdge, pageHeight - 22f, pageNumPaint)
                    }
                }
            }

            fun startNewPageIfNeeded(requiredHeight: Float, bottomLimit: Float = regularPageBottomLimit) {
                if (currentY + requiredHeight > bottomLimit) {
                    pdfDoc.finishPage(currentPage)
                    currentPageNumber++
                    currentPage = pdfDoc.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
                    )
                    canvas = currentPage.canvas
                    currentY = 28f
                }
            }

            // 1. Header Banner or Accent Bar
            if (headerBmp != null) {
                val destRect = RectF(margin, currentY, rightEdge, currentY + 66f)
                canvas.drawBitmap(headerBmp, null, destRect, null)
                currentY += 76f
            } else {
                fillPaint.color = navyColor
                canvas.drawRect(margin, currentY, rightEdge, currentY + 5f, fillPaint)
                currentY += 16f
            }

            // 2. Company Details + WARRANTY CERTIFICATE Header
            val topBlockY = currentY
            if (hideCompanyIdentity) {
                val headingPaint = Paint(boldPaint).apply {
                    textSize = 17f
                    color = navyColor
                }
                canvas.drawText("WARRANTY CERTIFICATE", margin, topBlockY + 16f, headingPaint)

                regularPaint.textSize = 9.5f
                regularPaint.color = emeraldColor
                canvas.drawText("Status: $statusLabel", margin, topBlockY + 31f, regularPaint)

                val rightMetaPaint = Paint(regularPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 9.5f
                    color = navyColor
                }
                canvas.drawText("Certificate #: ${warranty.certificateNumber}", rightEdge, topBlockY + 15f, rightMetaPaint)
                canvas.drawText("Issue Date: $issueDisplay", rightEdge, topBlockY + 30f, rightMetaPaint)
                currentY = topBlockY + 42f
            } else {
                var leftX = margin
                val logoBmp = businessProfile?.logoBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
                if (logoBmp != null) {
                    val logoRect = RectF(leftX, topBlockY, leftX + 54f, topBlockY + 54f)
                    canvas.drawBitmap(logoBmp, null, logoRect, null)
                    leftX += 64f
                }

                val leftMaxWidth = (rightEdge - leftX - 185f).coerceAtLeast(150f)
                boldPaint.textSize = 15f
                boldPaint.color = navyColor
                var leftInfoY = currentY + 14f
                wrapTextToLines(bizName, boldPaint, leftMaxWidth).forEach { line ->
                    canvas.drawText(line, leftX, leftInfoY, boldPaint)
                    leftInfoY += 16f
                }

                regularPaint.textSize = 9.2f
                regularPaint.color = slateColor
                if (!businessProfile?.tagline.isNullOrBlank()) {
                    wrapTextToLines(businessProfile!!.tagline, regularPaint, leftMaxWidth).forEach { line ->
                        canvas.drawText(line, leftX, leftInfoY, regularPaint)
                        leftInfoY += 12.5f
                    }
                }
                if (!businessProfile?.address.isNullOrBlank()) {
                    wrapTextToLines(businessProfile!!.address, regularPaint, leftMaxWidth).forEach { line ->
                        canvas.drawText(line, leftX, leftInfoY, regularPaint)
                        leftInfoY += 12.5f
                    }
                }
                val contactLine = listOfNotNull(
                    businessProfile?.phone?.takeIf { it.isNotBlank() },
                    businessProfile?.email?.takeIf { it.isNotBlank() },
                    businessProfile?.website?.takeIf { it.isNotBlank() }
                ).joinToString("  |  ")
                if (contactLine.isNotBlank()) {
                    wrapTextToLines(contactLine, regularPaint, leftMaxWidth).forEach { line ->
                        canvas.drawText(line, leftX, leftInfoY, regularPaint)
                        leftInfoY += 12.5f
                    }
                }
                if (!businessProfile?.taxId.isNullOrBlank()) {
                    boldPaint.textSize = 9f
                    wrapTextToLines("Tax / GST ID: ${businessProfile!!.taxId}", boldPaint, leftMaxWidth).forEach { line ->
                        canvas.drawText(line, leftX, leftInfoY, boldPaint)
                        leftInfoY += 12.5f
                    }
                }

                val rightTitlePaint = Paint(boldPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 15.5f
                    color = navyColor
                }
                canvas.drawText("WARRANTY CERTIFICATE", rightEdge, topBlockY + 16f, rightTitlePaint)

                val rightMetaPaint = Paint(regularPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 9.5f
                    color = navyColor
                }
                canvas.drawText("Certificate #: ${warranty.certificateNumber}", rightEdge, topBlockY + 32f, rightMetaPaint)
                canvas.drawText("Issue Date: $issueDisplay", rightEdge, topBlockY + 45f, rightMetaPaint)
                canvas.drawText("Status: $statusLabel", rightEdge, topBlockY + 58f, rightMetaPaint)

                currentY = maxOf(leftInfoY, topBlockY + 72f) + 10f
            }

            canvas.drawLine(margin, currentY, rightEdge, currentY, strokePaint)
            currentY += 14f

            // 3. Warranty Coverage Highlight Strip (Duration | Start Date | Expiry Date)
            val bandHeight = 52f
            startNewPageIfNeeded(bandHeight + 12f)
            fillPaint.color = navyColor
            canvas.drawRoundRect(RectF(margin, currentY, rightEdge, currentY + bandHeight), 8f, 8f, fillPaint)

            val colWidth = (rightEdge - margin) / 3f
            val bandLabelPaint = Paint(boldPaint).apply {
                color = Color.parseColor("#A1A1AA")
                textSize = 8f
            }
            val bandValuePaint = Paint(boldPaint).apply {
                color = Color.WHITE
                textSize = 12f
            }
            val cols = listOf(
                "WARRANTY PERIOD" to warranty.durationLabel(),
                "START DATE" to startDisplay,
                "EXPIRY DATE" to expiryDisplay
            )
            cols.forEachIndexed { idx, (label, value) ->
                val x = margin + 14f + (idx * colWidth)
                canvas.drawText(label, x, currentY + 18f, bandLabelPaint)
                canvas.drawText(value, x, currentY + 36f, bandValuePaint)
            }
            currentY += bandHeight + 14f

            // 4. Customer Details Box (Snapshot including certificate-specific address)
            val boxInnerWidth = (rightEdge - margin) - 24f
            val sectionTitlePaint = Paint(boldPaint).apply {
                textSize = 8.5f
                color = slateColor
            }
            val mainValuePaint = Paint(boldPaint).apply {
                textSize = 11.5f
                color = navyColor
            }
            val detailPaint = Paint(regularPaint).apply {
                textSize = 9.2f
                color = slateColor
            }

            val custNameLines = wrapTextToLines(
                buildString {
                    append(warranty.customerName.ifBlank { "Valued Customer" })
                    if (warranty.customerCompanyName.isNotBlank()) {
                        append(" (${warranty.customerCompanyName.trim()})")
                    }
                },
                mainValuePaint,
                boxInnerWidth
            )
            val custDetailsRaw = buildString {
                val contacts = listOfNotNull(
                    warranty.customerPhone.takeIf { it.isNotBlank() }?.let { "Tel: $it" },
                    warranty.customerEmail.takeIf { it.isNotBlank() }
                ).joinToString("   •   ")
                if (contacts.isNotBlank()) append(contacts)
                if (warranty.customerAddress.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("Address: ${warranty.customerAddress.trim()}")
                }
            }
            val custDetailLines = wrapTextToLines(custDetailsRaw, detailPaint, boxInnerWidth)
            val customerBoxHeight = 22f +
                (custNameLines.size * 14f) +
                (if (custDetailLines.isNotEmpty()) 4f + (custDetailLines.size * 12.5f) else 0f) +
                10f

            startNewPageIfNeeded(customerBoxHeight + 14f)
            fillPaint.color = lightSlateBg
            canvas.drawRoundRect(RectF(margin, currentY, rightEdge, currentY + customerBoxHeight), 8f, 8f, fillPaint)
            canvas.drawText("ISSUED TO (CUSTOMER)", margin + 12f, currentY + 14f, sectionTitlePaint)

            var cy = currentY + 28f
            custNameLines.forEach { line ->
                canvas.drawText(line, margin + 12f, cy, mainValuePaint)
                cy += 14f
            }
            if (custDetailLines.isNotEmpty()) {
                cy += 2f
                custDetailLines.forEach { line ->
                    canvas.drawText(line, margin + 12f, cy, detailPaint)
                    cy += 12.5f
                }
            }
            currentY += customerBoxHeight + 12f

            // 5. Covered Product Details Box (Immutable Snapshot)
            val prodNameLines = wrapTextToLines(
                warranty.productName.ifBlank { "Covered Product" },
                mainValuePaint,
                boxInnerWidth
            )
            val prodMetaRaw = buildString {
                val metaParts = listOfNotNull(
                    warranty.productSku.takeIf { it.isNotBlank() }?.let { "SKU / Code: $it" },
                    warranty.productUnit.takeIf { it.isNotBlank() }?.let { "Unit: $it" }
                ).joinToString("   •   ")
                if (metaParts.isNotBlank()) append(metaParts)
                if (warranty.productDescription.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(warranty.productDescription.trim())
                }
                if (warranty.notes.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("Notes / Serial Ref: ${warranty.notes.trim()}")
                }
            }
            val prodMetaLines = wrapTextToLines(prodMetaRaw, detailPaint, boxInnerWidth)
            val productBoxHeight = 22f +
                (prodNameLines.size * 14f) +
                (if (prodMetaLines.isNotEmpty()) 4f + (prodMetaLines.size * 12.5f) else 0f) +
                10f

            startNewPageIfNeeded(productBoxHeight + 14f)
            fillPaint.color = Color.WHITE
            val prodRect = RectF(margin, currentY, rightEdge, currentY + productBoxHeight)
            canvas.drawRoundRect(prodRect, 8f, 8f, fillPaint)
            canvas.drawRoundRect(prodRect, 8f, 8f, strokePaint)
            canvas.drawText("COVERED PRODUCT DETAILS", margin + 12f, currentY + 14f, sectionTitlePaint)

            var py = currentY + 28f
            prodNameLines.forEach { line ->
                canvas.drawText(line, margin + 12f, py, mainValuePaint)
                py += 14f
            }
            if (prodMetaLines.isNotEmpty()) {
                py += 2f
                prodMetaLines.forEach { line ->
                    canvas.drawText(line, margin + 12f, py, detailPaint)
                    py += 12.5f
                }
            }
            currentY += productBoxHeight + 16f

            // 6. Selected Warranty Terms & Conditions Snapshot
            if (warranty.selectedWarrantyTerms.isNotEmpty()) {
                startNewPageIfNeeded(36f)
                boldPaint.color = navyColor
                boldPaint.textSize = 10f
                canvas.drawText("WARRANTY TERMS & CONDITIONS", margin, currentY + 8f, boldPaint)
                currentY += 22f

                val termPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = slateColor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    textSize = 9.2f
                }
                warranty.selectedWarrantyTerms.forEachIndexed { idx, clause ->
                    val prefix = "${idx + 1}. "
                    val prefixWidth = termPaint.measureText(prefix)
                    val clauseWidth = (rightEdge - (margin + prefixWidth)).coerceAtLeast(200f)
                    val wrapped = wrapTextToLines(clause, termPaint, clauseWidth)
                    wrapped.forEachIndexed { lineIdx, line ->
                        startNewPageIfNeeded(16f)
                        if (lineIdx == 0) {
                            canvas.drawText(prefix, margin, currentY, termPaint)
                        }
                        canvas.drawText(line, margin + prefixWidth, currentY, termPaint)
                        currentY += 13f
                    }
                    currentY += 4f
                }
                currentY += 10f
            }

            // 7. Declaration & Authorized Signature Block
            val sigBmp = businessProfile?.signatureBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
            val sigHeight = 96f
            val finalPageBottomLimit = pageHeight - lastPageFooterReservedHeight
            startNewPageIfNeeded(sigHeight, bottomLimit = finalPageBottomLimit)

            val sigTopY = currentY + 6f
            val sigBoxLeft = rightEdge - 150f
            val declHeadingPaint = Paint(boldPaint).apply {
                textSize = 9.5f
                color = navyColor
            }
            val declBodyPaint = Paint(regularPaint).apply {
                textSize = 8.6f
                color = slateColor
            }
            canvas.drawText("Certificate Verification", margin, sigTopY + 14f, declHeadingPaint)
            val declText = "This certificate confirms warranty coverage for ${warranty.productName} from $startDisplay through $expiryDisplay (${warranty.durationLabel()})."
            var declY = sigTopY + 28f
            wrapTextToLines(declText, declBodyPaint, (sigBoxLeft - margin - 20f).coerceAtLeast(160f))
                .take(4)
                .forEach { line ->
                    canvas.drawText(line, margin, declY, declBodyPaint)
                    declY += 12f
                }

            val sigCenterX = (sigBoxLeft + rightEdge) / 2f
            if (!hideCompanyIdentity) {
                val forBizPaint = Paint(boldPaint).apply {
                    textSize = 8.8f
                    color = navyColor
                    textAlign = Paint.Align.CENTER
                }
                var fy = sigTopY + 10f
                wrapTextToLines("For $bizName", forBizPaint, 146f).take(2).forEach { line ->
                    canvas.drawText(line, sigCenterX, fy, forBizPaint)
                    fy += 10.5f
                }
            }
            if (sigBmp != null) {
                val sigRect = RectF(sigBoxLeft + 6f, sigTopY + 22f, rightEdge - 6f, sigTopY + 66f)
                canvas.drawBitmap(sigBmp, null, sigRect, null)
            }
            canvas.drawLine(sigBoxLeft, sigTopY + 70f, rightEdge, sigTopY + 70f, strokePaint)
            val sigLabelPaint = Paint(boldPaint).apply {
                textSize = 8.8f
                color = navyColor
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Authorized Signatory", sigCenterX, sigTopY + 82f, sigLabelPaint)

            // 8. Footer Banner on last page only
            drawLastPageFooter(canvas, currentPageNumber)
            pdfDoc.finishPage(currentPage)

            val safeFileName = warranty.certificateNumber
                .replace("[^a-zA-Z0-9_\\-]".toRegex(), "_")
                .ifBlank { "Warranty_Certificate" } + ".pdf"
            val warrantiesDir = File(context.cacheDir, "quotations").apply { mkdirs() }
            val pdfFile = File(warrantiesDir, safeFileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
            }

            val savedPath = savePdfToPublicDownloads(context, pdfFile, safeFileName)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            Result.success(
                PdfExportResult(
                    file = pdfFile,
                    contentUri = contentUri,
                    savedToDownloadsPath = savedPath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { pdfDoc.close() }
        }
    }

    /**
     * Shares a generated Warranty Certificate PDF and coverage summary directly to WhatsApp (or fallback chooser).
     */
    fun sendWarrantyToWhatsApp(
        context: Context,
        warranty: WarrantyCertificate,
        businessProfile: BusinessProfile?,
        exportResult: PdfExportResult
    ) {
        val bizName = businessProfile?.businessName?.ifBlank { "BizQuote" } ?: "BizQuote"
        val startDisplay = WarrantyDateHelper.formatDisplayDate(warranty.startDate)
        val expiryDisplay = WarrantyDateHelper.formatDisplayDate(warranty.expiryDate)
        val messageBody = buildString {
            append("Hello *${warranty.customerName}*,\n\n")
            append("Please find attached your official Warranty Certificate *${warranty.certificateNumber}* from *$bizName*.\n\n")
            append("• *Product:* ${warranty.productName}\n")
            append("• *Warranty Duration:* ${warranty.durationLabel()}\n")
            append("• *Valid From:* $startDisplay\n")
            append("• *Valid Until:* $expiryDisplay\n")
            append("\nPlease keep this certificate safe for future warranty support.")
        }

        val cleanDigits = warranty.customerPhone.filter { it.isDigit() }
        val pm = context.packageManager
        val whatsappPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }

        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, exportResult.contentUri)
                putExtra(Intent.EXTRA_TEXT, messageBody)
                if (cleanDigits.isNotBlank()) {
                    putExtra("jid", "$cleanDigits@s.whatsapp.net")
                }
                if (whatsappPackage != null) {
                    setPackage(whatsappPackage)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Send Warranty Certificate via WhatsApp"))
        } catch (_: Exception) {
            val fallbackShare = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, exportResult.contentUri)
                putExtra(Intent.EXTRA_TEXT, messageBody)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallbackShare, "Share Warranty Certificate PDF"))
        }
    }

    fun formatCurrency(amount: Double, currencySymbol: String = CurrencyConfig.SYMBOL_INR): String {
        val sym = CurrencyConfig.SYMBOL_INR
        val rounded = CurrencyConfig.roundAmount(amount)
        return String.format(Locale.US, "%s%,.2f", sym, rounded)
    }

    fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value)
        }
    }
}
