package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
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
import com.example.data.ResolvedWarrantyInvoiceDetails
import com.example.data.TermStyleHelper
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyDateHelper
import com.example.data.WarrantyInvoiceResolver
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PdfAndWhatsAppHelper {

    internal const val PDF_PAGE_WIDTH = 595
    internal const val PDF_PAGE_HEIGHT = 842
    internal const val PDF_CONTENT_MARGIN = 32f
    internal const val PDF_HEADER_MAX_HEIGHT = 200f
    internal const val PDF_HEADER_BOTTOM_SPACING = 14f
    internal const val PDF_FALLBACK_BAR_HEIGHT = 8f
    internal const val PDF_FOOTER_MAX_HEIGHT = 150f
    internal const val PDF_FOOTER_TOP_SPACING = 12f

    internal const val PDF_UNBOUNDED_MEASURE_HEIGHT = 100_000

    private const val PDF_QR_SIZE = 90f
    private const val PDF_QR_COLUMN_WIDTH = 110f
    private const val DEFAULT_ACCENT_HEX = "#09090B"
    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
    private val UNSAFE_FILE_CHARS = Regex("[^a-zA-Z0-9_\\-]")

    data class PdfExportResult(
        val file: File,
        val contentUri: Uri,
        val savedToDownloadsPath: String,
        val pageCount: Int = 1,
        val pageHeightPt: Int = PDF_PAGE_HEIGHT
    )

    data class PdfLayoutMetrics(
        val standardPageCount: Int,
        val singlePageCustomHeight: Int
    ) {
        val exceedsSinglePage: Boolean
            get() = standardPageCount > 1
    }

    data class FullWidthHeaderLayout(
        val srcRect: Rect,
        val destRect: RectF
    )

    internal interface PdfPageSink {
        fun startPage(pageNumber: Int, width: Int, height: Int): Canvas
        fun finishPage()
    }

    private class NoOpMeasurePageSink : PdfPageSink {
        private val scratchCanvas = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8))
        var lastStartedPageHeight: Int = PDF_PAGE_HEIGHT
            private set

        override fun startPage(pageNumber: Int, width: Int, height: Int): Canvas {
            lastStartedPageHeight = height
            return scratchCanvas
        }

        override fun finishPage() = Unit
    }

    private class PdfDocumentPageSink(private val pdfDoc: PdfDocument) : PdfPageSink {
        private var currentPage: PdfDocument.Page? = null
        var lastStartedPageHeight: Int = PDF_PAGE_HEIGHT
            private set

        override fun startPage(pageNumber: Int, width: Int, height: Int): Canvas {
            lastStartedPageHeight = height
            val page = pdfDoc.startPage(
                PdfDocument.PageInfo.Builder(width, height, pageNumber).create()
            )
            currentPage = page
            return page.canvas
        }

        override fun finishPage() {
            currentPage?.let { pdfDoc.finishPage(it) }
            currentPage = null
        }
    }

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
     * Computes an aspect-ratio-preserving destination rectangle inside [bounds] so branding images
     * (logo, header, footer, signature) are never stretched or distorted in exported PDFs.
     */
    fun computeAspectFitRect(
        srcWidth: Int,
        srcHeight: Int,
        bounds: RectF,
        alignLeft: Boolean = false
    ): RectF {
        if (srcWidth <= 0 || srcHeight <= 0 || bounds.width() <= 0f || bounds.height() <= 0f) {
            return RectF(bounds)
        }
        val scale = minOf(bounds.width() / srcWidth.toFloat(), bounds.height() / srcHeight.toFloat())
        val drawW = srcWidth * scale
        val drawH = srcHeight * scale
        val left = if (alignLeft) bounds.left else bounds.left + (bounds.width() - drawW) / 2f
        val top = bounds.top + (bounds.height() - drawH) / 2f
        return RectF(left, top, left + drawW, top + drawH)
    }

    private fun drawBitmapAspectFit(
        canvas: Canvas,
        bitmap: Bitmap,
        bounds: RectF,
        alignLeft: Boolean = false
    ) {
        val fitted = computeAspectFitRect(bitmap.width, bitmap.height, bounds, alignLeft)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, fitted, bmpPaint)
    }

    /**
     * Computes a full-bleed top-of-page header layout that ALWAYS spans the entire PDF page width
     * (x = 0f .. pageWidth, y = 0f .. height) with zero horizontal margins or centered side gaps.
     *
     * - For all standard letterhead/banner ratios (>= ~3:1, including the built-in 600x110 header
     *   and 4:1 / 3:1 custom uploads), the full source bitmap is rendered proportionally from left
     *   edge to right edge with zero clipping and zero distortion.
     * - Only if an uploaded image is taller than [maxHeaderHeight] at full width does it vertically
     *   center-crop to [maxHeaderHeight] so the header stays full-width and distortion-free without
     *   crowding out the A4 document body.
     */
    fun computeFullWidthHeaderLayout(
        srcWidth: Int,
        srcHeight: Int,
        pageWidth: Float = PDF_PAGE_WIDTH.toFloat(),
        maxHeaderHeight: Float = PDF_HEADER_MAX_HEIGHT
    ): FullWidthHeaderLayout {
        if (srcWidth <= 0 || srcHeight <= 0 || pageWidth <= 0f) {
            val fallbackHeight = 64f
            return FullWidthHeaderLayout(
                srcRect = Rect(0, 0, srcWidth.coerceAtLeast(1), srcHeight.coerceAtLeast(1)),
                destRect = RectF(0f, 0f, pageWidth.coerceAtLeast(1f), fallbackHeight)
            )
        }
        val naturalHeight = pageWidth * (srcHeight.toFloat() / srcWidth.toFloat())
        return if (naturalHeight <= maxHeaderHeight) {
            FullWidthHeaderLayout(
                srcRect = Rect(0, 0, srcWidth, srcHeight),
                destRect = RectF(0f, 0f, pageWidth, naturalHeight)
            )
        } else {
            val visibleSrcHeight = ((maxHeaderHeight / pageWidth) * srcWidth)
                .toInt()
                .coerceIn(1, srcHeight)
            val cropTop = ((srcHeight - visibleSrcHeight) / 2).coerceAtLeast(0)
            FullWidthHeaderLayout(
                srcRect = Rect(0, cropTop, srcWidth, (cropTop + visibleSrcHeight).coerceAtMost(srcHeight)),
                destRect = RectF(0f, 0f, pageWidth, maxHeaderHeight)
            )
        }
    }

    /**
     * Shared top-of-page header renderer for BOTH Quotation/Tax Invoice PDFs and Warranty
     * Certificate PDFs. Draws the header banner (or fallback top accent strip when no banner image
     * is set) edge-to-edge across the entire page width starting at y = 0f, and returns the Y
     * coordinate where the document body section should begin.
     */
    internal fun drawFullWidthPageHeader(
        canvas: Canvas,
        headerBmp: Bitmap?,
        pageWidth: Int,
        accentColor: Int,
        fillPaint: Paint
    ): Float {
        val fullWidth = pageWidth.toFloat()
        return if (headerBmp != null) {
            val layout = computeFullWidthHeaderLayout(
                srcWidth = headerBmp.width,
                srcHeight = headerBmp.height,
                pageWidth = fullWidth
            )
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(headerBmp, layout.srcRect, layout.destRect, bmpPaint)
            layout.destRect.bottom + PDF_HEADER_BOTTOM_SPACING
        } else {
            fillPaint.color = accentColor
            canvas.drawRect(0f, 0f, fullWidth, PDF_FALLBACK_BAR_HEIGHT, fillPaint)
            PDF_FALLBACK_BAR_HEIGHT + 16f
        }
    }

    /**
     * Computes a full-bleed bottom-of-page footer layout that ALWAYS spans the entire PDF page
     * width (x = 0f .. pageWidth, y = (pageHeight - height) .. pageHeight) flush with the bottom
     * and both left/right edges, with zero horizontal margins or centered side gaps.
     *
     * - For all standard footer/banner ratios (>= ~4:1, including the built-in 600x74 footer and
     *   custom 4:1 / 6:1 / 8:1 uploads), the full source bitmap renders proportionally edge-to-edge
     *   with zero clipping and zero distortion.
     * - Only if an uploaded image is taller than [maxFooterHeight] at full width does it vertically
     *   center-crop to [maxFooterHeight] so the footer stays full-width without crowding the body.
     */
    fun computeFullWidthFooterLayout(
        srcWidth: Int,
        srcHeight: Int,
        pageWidth: Float = PDF_PAGE_WIDTH.toFloat(),
        pageHeight: Float = PDF_PAGE_HEIGHT.toFloat(),
        maxFooterHeight: Float = PDF_FOOTER_MAX_HEIGHT
    ): FullWidthHeaderLayout {
        val topAligned = computeFullWidthHeaderLayout(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            pageWidth = pageWidth,
            maxHeaderHeight = maxFooterHeight
        )
        val footerHeight = topAligned.destRect.height()
        val footerTop = (pageHeight - footerHeight).coerceAtLeast(0f)
        return FullWidthHeaderLayout(
            srcRect = topAligned.srcRect,
            destRect = RectF(0f, footerTop, pageWidth.coerceAtLeast(1f), pageHeight)
        )
    }

    /**
     * Shared bottom-of-page footer renderer for BOTH Quotation/Tax Invoice PDFs and Warranty
     * Certificate PDFs. Draws the custom footer banner edge-to-edge flush with the bottom of the
     * last page (or fallback text footer when no banner image is set).
     */
    internal fun drawFullWidthPageFooter(
        canvas: Canvas,
        footerBmp: Bitmap?,
        footerLayout: FullWidthHeaderLayout?,
        pageHeight: Int,
        margin: Float,
        rightEdge: Float,
        totalPages: Int,
        fallbackText: String,
        regularPaint: Paint,
        slateColor: Int
    ) {
        val footerPaint = Paint(regularPaint).apply {
            textSize = 8f
            color = slateColor
        }
        if (footerBmp != null && footerLayout != null) {
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(footerBmp, footerLayout.srcRect, footerLayout.destRect, bmpPaint)
            if (totalPages > 1) {
                val pageNumPaint = Paint(footerPaint).apply {
                    textAlign = Paint.Align.RIGHT
                }
                val labelY = (footerLayout.destRect.top - 6f).coerceAtLeast(12f)
                canvas.drawText("Page $totalPages of $totalPages", rightEdge, labelY, pageNumPaint)
            }
        } else {
            canvas.drawText(fallbackText, margin, pageHeight - 22f, footerPaint)
            if (totalPages > 1) {
                val pageNumPaint = Paint(footerPaint).apply {
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText("Page $totalPages of $totalPages", rightEdge, pageHeight - 22f, pageNumPaint)
            }
        }
    }

    /**
     * Draws single-line text while smoothly reducing font size down to [minTextSize] if needed
     * so large INR totals or long units never overlap adjacent table columns.
     */
    private fun drawAutoFitText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        basePaint: Paint,
        minTextSize: Float = 6.5f
    ) {
        val safeMax = maxWidth.coerceAtLeast(16f)
        val measured = basePaint.measureText(text)
        if (measured <= safeMax) {
            canvas.drawText(text, x, y, basePaint)
            return
        }
        val fittedPaint = Paint(basePaint).apply {
            textSize = (basePaint.textSize * (safeMax / measured)).coerceAtLeast(minTextSize)
        }
        canvas.drawText(text, x, y, fittedPaint)
    }

    /** Colour of the document title, table header band and grand total band. */
    fun accentColorOf(profile: BusinessProfile?): Int {
        val hex = profile?.accentColorHex?.trim().orEmpty()
        return Color.parseColor(if (HEX_COLOR_REGEX.matches(hex)) hex else DEFAULT_ACCENT_HEX)
    }

    /** "number_customer.pdf", or "number.pdf" when no Latin letter or digit is left in the name. */
    private fun buildPdfFileName(number: String, customerName: String, fallback: String): String {
        val numberPart = number.replace(UNSAFE_FILE_CHARS, "_").ifBlank { fallback }
        val namePart = customerName.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').take(40).trimEnd('_')
        return (if (namePart.isEmpty()) numberPart else "${numberPart}_$namePart") + ".pdf"
    }

    /**
     * Generates a complete A4 PDF quotation or tax invoice:
     * - Header Banner is rendered ONLY on the 1st page of the document.
     * - Business Details (hidden when a Header image is present and onlyShowHeaderFooter is enabled; an invoice
     *   then still prints one compact seller line).
     * - Customer Details, Line Items Table, Notes/Bank Details, and Financial Totals.
     * - Selected Terms & Conditions (full-width multi-line wrapping across pages if needed).
     * - Salutation & Authorized Signature placed at the end AFTER all Terms & Conditions.
     * - Footer Banner is rendered ONLY on the LAST page of the document.
     */
    /**
     * Measures how many standard A4 pages a Quotation/Invoice requires and calculates the exact
     * custom single-page height required to fit all content onto 1 page without splitting.
     */
    fun measureQuotationLayout(
        quotation: Quotation,
        businessProfile: BusinessProfile?,
        isInvoice: Boolean = false,
        onlyShowHeaderFooterOverride: Boolean? = null
    ): PdfLayoutMetrics {
        val standardSink = NoOpMeasurePageSink()
        val standardPages = renderQuotationDocument(
            pageSink = standardSink,
            quotation = quotation,
            businessProfile = businessProfile,
            isInvoice = isInvoice,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
            fitToSinglePage = false
        )
        if (standardPages <= 1) {
            return PdfLayoutMetrics(
                standardPageCount = 1,
                singlePageCustomHeight = PDF_PAGE_HEIGHT
            )
        }
        var measuredSingleHeight = PDF_PAGE_HEIGHT
        val singleSink = NoOpMeasurePageSink()
        renderQuotationDocument(
            pageSink = singleSink,
            quotation = quotation,
            businessProfile = businessProfile,
            isInvoice = isInvoice,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
            fitToSinglePage = false,
            customPageHeightOverride = PDF_UNBOUNDED_MEASURE_HEIGHT,
            onMeasuredSinglePageHeight = { h -> measuredSingleHeight = h }
        )
        return PdfLayoutMetrics(
            standardPageCount = standardPages,
            singlePageCustomHeight = measuredSingleHeight.coerceAtLeast(PDF_PAGE_HEIGHT + 1)
        )
    }

    /**
     * Off-main-thread wrapper around [generateQuotationPdf] so PDF rendering, Base64 decoding,
     * and MediaStore/file writes never block Compose UI frames.
     */
    suspend fun generateQuotationPdfAsync(
        context: Context,
        quotation: Quotation,
        businessProfile: BusinessProfile?,
        isInvoice: Boolean = false,
        onlyShowHeaderFooterOverride: Boolean? = null,
        fitToSinglePage: Boolean = false
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        generateQuotationPdf(
            context = context,
            quotation = quotation,
            businessProfile = businessProfile,
            isInvoice = isInvoice,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
            fitToSinglePage = fitToSinglePage
        )
    }

    fun generateQuotationPdf(
        context: Context,
        quotation: Quotation,
        businessProfile: BusinessProfile?,
        isInvoice: Boolean = false,
        onlyShowHeaderFooterOverride: Boolean? = null,
        fitToSinglePage: Boolean = false
    ): Result<PdfExportResult> {
        val pdfDoc = PdfDocument()
        return try {
            val sink = PdfDocumentPageSink(pdfDoc)
            val totalPages = renderQuotationDocument(
                pageSink = sink,
                quotation = quotation,
                businessProfile = businessProfile,
                isInvoice = isInvoice,
                onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
                fitToSinglePage = fitToSinglePage
            )

            // Save to cacheDir/quotations/ for FileProvider sharing
            val rawBaseName = if (isInvoice) {
                quotation.invoiceNumber.ifBlank { "INV_${quotation.quoteNumber}" }
            } else {
                quotation.quoteNumber
            }
            val safeFileName = buildPdfFileName(
                number = rawBaseName,
                customerName = quotation.customerName,
                fallback = if (isInvoice) "Invoice" else "Quotation"
            )
            val quotesDir = File(context.cacheDir, "quotations").apply { mkdirs() }
            val pdfFile = File(quotesDir, safeFileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
                out.flush()
            }
            check(pdfFile.exists() && pdfFile.length() > 0L) {
                "Generated PDF file is empty."
            }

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
                    savedToDownloadsPath = savedPath,
                    pageCount = totalPages,
                    pageHeightPt = sink.lastStartedPageHeight
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { pdfDoc.close() }
        }
    }

    internal fun renderQuotationDocument(
        pageSink: PdfPageSink,
        quotation: Quotation,
        businessProfile: BusinessProfile?,
        isInvoice: Boolean = false,
        onlyShowHeaderFooterOverride: Boolean? = null,
        fitToSinglePage: Boolean = false,
        customPageHeightOverride: Int? = null,
        onMeasuredSinglePageHeight: ((Int) -> Unit)? = null
    ): Int {
        val pageWidth = PDF_PAGE_WIDTH
        val pageHeight = when {
            customPageHeightOverride != null -> customPageHeightOverride
            fitToSinglePage -> measureQuotationLayout(
                quotation = quotation,
                businessProfile = businessProfile,
                isInvoice = isInvoice,
                onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride
            ).singlePageCustomHeight
            else -> PDF_PAGE_HEIGHT
        }
        val margin = PDF_CONTENT_MARGIN
        val rightEdge = pageWidth - margin

        val navyColor = Color.parseColor("#09090B")
        val accentColor = accentColorOf(businessProfile)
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
        // A header image that cannot be decoded prints nothing, so it must not hide the seller details.
        val hideCompanyIdentity = headerBmp != null &&
            businessProfile?.shouldHideCompanyIdentityBlock(onlyShowHeaderFooterOverride) == true

        val bizName = businessProfile?.businessName?.ifBlank { "BizQuote Studio" } ?: "BizQuote Studio"
        val docHeading = if (isInvoice) "TAX INVOICE" else "QUOTATION"
        val dateFormatted = SimpleDateFormat("dd MMM yyyy", Locale.US).format(
            quotation.createdAt?.toDate() ?: Date()
        )

        // Reserve space at the bottom so content never collides with the bottom margin or full-width last-page footer
        val footerLayout = footerBmp?.let {
            computeFullWidthFooterLayout(
                srcWidth = it.width,
                srcHeight = it.height,
                pageWidth = pageWidth.toFloat(),
                pageHeight = pageHeight.toFloat()
            )
        }
        val lastPageFooterReservedHeight = if (footerLayout != null) {
            footerLayout.destRect.height() + PDF_FOOTER_TOP_SPACING + 12f
        } else {
            40f
        }
        val regularPageBottomLimit = pageHeight - 40f

        var currentPageNumber = 1
        var canvas: Canvas = pageSink.startPage(currentPageNumber, pageWidth, pageHeight)
        var currentY = 0f

        fun drawIntermediatePageNumber(targetCanvas: Canvas, pageNum: Int) {
            val pageNumPaint = Paint(regularPaint).apply {
                textSize = 8f
                color = slateColor
                textAlign = Paint.Align.RIGHT
            }
            targetCanvas.drawText("Page $pageNum", rightEdge, pageHeight - 18f, pageNumPaint)
        }

        /**
         * Draws the Full-Width Footer ONLY on the last page of the document.
         */
        fun drawLastPageFooter(targetCanvas: Canvas, totalPages: Int) {
            val fallbackText = if (hideCompanyIdentity) {
                "Generated via BizQuote"
            } else {
                "Generated via BizQuote  •  $bizName"
            }
            drawFullWidthPageFooter(
                canvas = targetCanvas,
                footerBmp = footerBmp,
                footerLayout = footerLayout,
                pageHeight = pageHeight,
                margin = margin,
                rightEdge = rightEdge,
                totalPages = totalPages,
                fallbackText = fallbackText,
                regularPaint = regularPaint,
                slateColor = slateColor
            )
        }

        /**
         * Starts a continuation page when content exceeds [bottomLimit].
         * NOTE: Does NOT draw the Footer on the old page (Footer is strictly for the LAST page),
         * and does NOT draw the Header Banner on the new page (Header is strictly for the 1ST page).
         */
        fun startNewPageIfNeeded(requiredHeight: Float, bottomLimit: Float = regularPageBottomLimit) {
            if (currentY + requiredHeight > bottomLimit) {
                drawIntermediatePageNumber(canvas, currentPageNumber)
                pageSink.finishPage()
                currentPageNumber++
                canvas = pageSink.startPage(currentPageNumber, pageWidth, pageHeight)
                currentY = 28f
            }
        }

        // 1. Full-Width Top Header Banner — Drawn ONLY on Page 1, edge-to-edge (x = 0 .. pageWidth, y = 0)
        currentY = drawFullWidthPageHeader(
            canvas = canvas,
            headerBmp = headerBmp,
            pageWidth = pageWidth,
            accentColor = navyColor,
            fillPaint = fillPaint
        )

            // 2. Company Details (only when NOT in Header/Footer-only mode) + QUOTATION / TAX INVOICE Metadata
            val topBlockY = currentY

            if (hideCompanyIdentity) {
                val leftHeadingPaint = Paint(boldPaint).apply {
                    textAlign = Paint.Align.LEFT
                    textSize = 18f
                    color = accentColor
                }
                canvas.drawText(docHeading, margin, topBlockY + 16f, leftHeadingPaint)

                val rightMetaPaint = Paint(regularPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 9.5f
                    color = navyColor
                }
                if (isInvoice) {
                    val invNo = quotation.invoiceNumber.ifBlank { "INV-${quotation.quoteNumber.removePrefix("QT-")}" }
                    val invDate = FormValidators.formatDisplayDate(quotation.invoiceDate.ifBlank { dateFormatted })
                    canvas.drawText("Invoice #: $invNo  •  Date: $invDate", rightEdge, topBlockY + 15f, rightMetaPaint)
                    val dueSuffix = if (quotation.dueDate.isNotBlank()) {
                        "  •  Due Date: ${FormValidators.formatDisplayDate(quotation.dueDate)}"
                    } else {
                        ""
                    }
                    canvas.drawText("Ref Quote #: ${quotation.quoteNumber}$dueSuffix", rightEdge, topBlockY + 30f, rightMetaPaint)
                } else {
                    canvas.drawText("Quote #: ${quotation.quoteNumber}  •  Date: $dateFormatted", rightEdge, topBlockY + 15f, rightMetaPaint)
                    if (quotation.validUntil.isNotBlank()) {
                        canvas.drawText("Valid Until: ${FormValidators.formatDisplayDate(quotation.validUntil)}", rightEdge, topBlockY + 30f, rightMetaPaint)
                    }
                }
                currentY = topBlockY + 42f

                // A tax invoice must name the seller even when the letterhead image replaces the details block.
                if (isInvoice) {
                    val sellerPaint = Paint(regularPaint).apply {
                        textSize = 9.2f
                        color = navyColor
                    }
                    val sellerLine = listOfNotNull(
                        businessProfile?.businessName?.trim()?.takeIf { it.isNotEmpty() },
                        businessProfile?.taxId?.trim()?.takeIf { it.isNotEmpty() }?.let { "GSTIN: $it" },
                        businessProfile?.address?.trim()?.replace(Regex("\\s*[\\r\\n]+\\s*"), ", ")?.takeIf { it.isNotEmpty() },
                        businessProfile?.phone?.trim()?.takeIf { it.isNotEmpty() }
                    ).joinToString("  •  ")
                    val sellerLines = wrapTextToLines(sellerLine, sellerPaint, rightEdge - margin)
                    for (line in sellerLines) {
                        canvas.drawText(line, margin, currentY + 6f, sellerPaint)
                        currentY += 12.5f
                    }
                    if (sellerLines.isNotEmpty()) currentY += 4f
                }
            } else {
                var leftX = margin
                val logoBmp = businessProfile?.logoBase64?.let { ImageBrandingHelper.base64ToBitmap(it) }
                if (logoBmp != null) {
                    val logoRect = RectF(leftX, topBlockY, leftX + 54f, topBlockY + 54f)
                    drawBitmapAspectFit(canvas, logoBmp, logoRect, alignLeft = true)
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
                    color = accentColor
                }
                canvas.drawText(docHeading, rightEdge, topBlockY + 16f, rightAlignPaint)

                val rightMetaPaint = Paint(regularPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 9.5f
                    color = navyColor
                }
                if (isInvoice) {
                    val invNo = quotation.invoiceNumber.ifBlank { "INV-${quotation.quoteNumber.removePrefix("QT-")}" }
                    val invDate = FormValidators.formatDisplayDate(quotation.invoiceDate.ifBlank { dateFormatted })
                    canvas.drawText("Invoice #: $invNo", rightEdge, topBlockY + 32f, rightMetaPaint)
                    canvas.drawText("Ref Quote #: ${quotation.quoteNumber}", rightEdge, topBlockY + 45f, rightMetaPaint)
                    canvas.drawText("Invoice Date: $invDate", rightEdge, topBlockY + 58f, rightMetaPaint)
                    if (quotation.dueDate.isNotBlank()) {
                        canvas.drawText(
                            "Due Date: ${FormValidators.formatDisplayDate(quotation.dueDate)}",
                            rightEdge,
                            topBlockY + 71f,
                            rightMetaPaint
                        )
                    }
                } else {
                    canvas.drawText("Quote #: ${quotation.quoteNumber}", rightEdge, topBlockY + 32f, rightMetaPaint)
                    canvas.drawText("Date: $dateFormatted", rightEdge, topBlockY + 45f, rightMetaPaint)
                    if (quotation.validUntil.isNotBlank()) {
                        canvas.drawText("Valid Until: ${FormValidators.formatDisplayDate(quotation.validUntil)}", rightEdge, topBlockY + 58f, rightMetaPaint)
                    }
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
                if (quotation.customerTaxId.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("GSTIN: ${quotation.customerTaxId.trim()}")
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

            // 4. Products Line Items Table Header & Multi-Line Wrapped Rows (right-aligned numeric columns)
            val colNoX = margin + 8f
            val colItemX = margin + 30f
            val showTaxColumn = quotation.items.any { it.taxPercent > 0.0 }
            val unusedTaxWidth = if (showTaxColumn) 0f else 46f
            val colQtyRightX = margin + 306f + unusedTaxWidth
            val colRateRightX = margin + 382f + unusedTaxWidth
            val colTaxRightX = margin + 428f
            val colTotalRightX = rightEdge - 8f
            val itemColMaxWidth = (colQtyRightX - 60f - colItemX - 8f).coerceAtLeast(140f)

            fun drawTableHeader() {
                fillPaint.color = accentColor
                val tableHeaderRect = RectF(margin, currentY, rightEdge, currentY + 24f)
                canvas.drawRoundRect(tableHeaderRect, 4f, 4f, fillPaint)

                val headerLeftPaint = Paint(boldPaint).apply {
                    color = Color.WHITE
                    textSize = 9f
                    textAlign = Paint.Align.LEFT
                }
                val headerRightPaint = Paint(boldPaint).apply {
                    color = Color.WHITE
                    textSize = 9f
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText("#", colNoX, currentY + 15f, headerLeftPaint)
                canvas.drawText("ITEM / DESCRIPTION", colItemX, currentY + 15f, headerLeftPaint)
                canvas.drawText("QTY", colQtyRightX, currentY + 15f, headerRightPaint)
                canvas.drawText("RATE", colRateRightX, currentY + 15f, headerRightPaint)
                if (showTaxColumn) {
                    canvas.drawText("TAX %", colTaxRightX, currentY + 15f, headerRightPaint)
                }
                canvas.drawText("AMOUNT", colTotalRightX, currentY + 15f, headerRightPaint)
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
            val cellNumericPaint = Paint(regularPaint).apply {
                color = navyColor
                textSize = 9.2f
                textAlign = Paint.Align.RIGHT
            }
            val amountPaint = Paint(boldPaint).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 9.2f
                color = navyColor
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
                regularPaint.textSize = 9.2f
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

                val qtyLabel = "${formatQuantity(item.quantity)} ${item.unit}".trim()
                drawAutoFitText(canvas, qtyLabel, colQtyRightX, currentY + 14f, 58f, cellNumericPaint)
                drawAutoFitText(canvas, formatCurrency(item.rate, currency), colRateRightX, currentY + 14f, 70f, cellNumericPaint)
                if (showTaxColumn) {
                    drawAutoFitText(canvas, "${formatNumber(item.taxPercent)}%", colTaxRightX, currentY + 14f, 40f, cellNumericPaint)
                }
                // Without tax, so that the lines add up to the Subtotal
                val lineBase = CurrencyConfig.computeLineBaseAmount(item.quantity, item.rate)
                drawAutoFitText(canvas, formatCurrency(lineBase, currency), colTotalRightX, currentY + 14f, 88f, amountPaint)

                currentY += rowHeight
                canvas.drawLine(margin, currentY, rightEdge, currentY, strokePaint)
            }

            currentY += 12f

            // 5. Financial Totals Summary (Right, widened to 210f) & Paginated Multi-Line Notes/Bank Info (Left)
            val labelX = rightEdge - 210f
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

            // UPI QR: an invoice carries the open balance, a quotation carries no amount
            val upiId = businessProfile?.upiId?.trim().orEmpty()
            val showUpiQr = upiId.isNotEmpty() &&
                FormValidators.validateUpiId(upiId).isValid &&
                (!isInvoice || quotation.balanceDue() > 0.0)
            val qrBmp = if (showUpiQr) {
                UpiQr.bitmap(
                    content = UpiQr.uri(
                        upiId = upiId,
                        payeeName = businessProfile?.businessName.orEmpty(),
                        amount = if (isInvoice) quotation.balanceDue() else null,
                        note = if (isInvoice) {
                            "Invoice ${quotation.invoiceNumber.ifBlank { quotation.quoteNumber }}"
                        } else {
                            "Quotation ${quotation.quoteNumber}"
                        }
                    ),
                    sizePx = 360
                )
            } else {
                null
            }
            val upiIdPaint = Paint(regularPaint).apply {
                textSize = 7.5f
                color = navyColor
            }
            val upiIdLines = if (qrBmp != null) {
                wrapTextToLines("UPI: $upiId", upiIdPaint, PDF_QR_COLUMN_WIDTH)
            } else {
                emptyList()
            }
            val qrBlockHeight = if (qrBmp != null) PDF_QR_SIZE + 2f + upiIdLines.size * 9f else 0f
            val qrReservedWidth = if (qrBmp != null) PDF_QR_COLUMN_WIDTH + 10f else 0f

            // Draws the QR with the UPI ID below it and returns the bottom edge.
            fun drawUpiQr(left: Float, top: Float): Float {
                if (qrBmp == null) return top
                drawBitmapAspectFit(canvas, qrBmp, RectF(left, top, left + PDF_QR_SIZE, top + PDF_QR_SIZE))
                upiIdLines.forEachIndexed { idx, line ->
                    canvas.drawText(line, left, top + PDF_QR_SIZE + 8f + idx * 9f, upiIdPaint)
                }
                return top + qrBlockHeight
            }

            val bankDetailsText = businessProfile?.bankDetails.orEmpty()
            val bankLines = wrapTextToLines(bankDetailsText, noteBodyPaint, notesMaxWidth - qrReservedWidth)
            val hasPaymentBlock = bankLines.isNotEmpty() || qrBmp != null

            val totalRows = buildList<Pair<String, String>> {
                add("Subtotal:" to formatCurrency(quotation.subtotal, currency))
                if (quotation.discountAmount > 0.0) {
                    add("Discount:" to "- ${formatCurrency(quotation.discountAmount, currency)}")
                }
                if (showTaxColumn || quotation.taxAmount > 0.0) {
                    add("Total Tax:" to formatCurrency(quotation.taxAmount, currency))
                }
                val roundOff = quotation.roundOffAmount()
                if (roundOff != 0.0) {
                    // formatCurrency prints a negative value as zero, so the sign is separate
                    val sign = if (roundOff < 0.0) "-" else "+"
                    add("Round Off:" to "$sign ${formatCurrency(kotlin.math.abs(roundOff), currency)}")
                }
            }
            val paymentRows = if (isInvoice && quotation.amountReceived > 0.0) {
                listOf(
                    "Received:" to formatCurrency(quotation.amountReceived, currency),
                    "Balance Due:" to formatCurrency(quotation.balanceDue(), currency)
                )
            } else {
                emptyList()
            }
            val wordsPaint = Paint(regularPaint).apply {
                textSize = 8.6f
                color = slateColor
            }
            val amountWordLines = wrapTextToLines(
                "Amount in words: ${AmountInWords.rupees(quotation.grandTotal)}",
                wordsPaint,
                rightEdge - labelX
            )

            // Same steps as the drawing code below, so the block is never cut at a page break
            val totalsBlockHeight = 12f + totalRows.size * 15f + 24f + paymentRows.size * 15f +
                4f + amountWordLines.size * 11f + 10f
            val estimatedNotesHeight =
                (if (noteLines.isNotEmpty()) 16f + noteLines.size * 11.5f + 8f else 0f) +
                (if (hasPaymentBlock) 16f + maxOf(bankLines.size * 11.5f, qrBlockHeight) + 8f else 0f)

            // Ensure the Totals block never splits across pages
            startNewPageIfNeeded(totalsBlockHeight + 12f)
            val summaryStartY = currentY

            // Right: Subtotal, Discount, Tax, Round Off, Grand Total, Received, Balance (always on summaryStartY page)
            var totalsY = summaryStartY + 12f
            regularPaint.textSize = 9.5f
            regularPaint.color = slateColor

            val rightValPaint = Paint(boldPaint).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 9.5f
                color = navyColor
            }

            for ((label, value) in totalRows) {
                canvas.drawText(label, labelX, totalsY, regularPaint)
                drawAutoFitText(canvas, value, rightEdge, totalsY, 120f, rightValPaint)
                totalsY += 15f
            }

            fillPaint.color = accentColor
            val totalBox = RectF(labelX - 10f, totalsY - 4f, rightEdge, totalsY + 24f)
            canvas.drawRoundRect(totalBox, 6f, 6f, fillPaint)

            boldPaint.color = Color.WHITE
            boldPaint.textSize = 10f
            canvas.drawText("GRAND TOTAL", labelX, totalsY + 14f, boldPaint)
            rightValPaint.color = Color.WHITE
            rightValPaint.textSize = 11.2f
            drawAutoFitText(
                canvas,
                formatCurrency(quotation.grandTotal, currency),
                rightEdge - 8f,
                totalsY + 14f,
                114f,
                rightValPaint,
                minTextSize = 7.5f
            )
            totalsY += 24f

            rightValPaint.color = navyColor
            rightValPaint.textSize = 9.5f
            for ((label, value) in paymentRows) {
                totalsY += 15f
                canvas.drawText(label, labelX, totalsY, regularPaint)
                drawAutoFitText(canvas, value, rightEdge, totalsY, 120f, rightValPaint)
            }
            totalsY += 4f
            for (line in amountWordLines) {
                totalsY += 11f
                canvas.drawText(line, labelX, totalsY, wordsPaint)
            }
            val totalsEndY = totalsY + 10f

            // Left: Multi-line Notes & Bank Details — side-by-side when compact, paginated cleanly if long
            val notesCanFitSideBySide = (summaryStartY + estimatedNotesHeight) <= regularPageBottomLimit
            if (notesCanFitSideBySide) {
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
                if (hasPaymentBlock) {
                    boldPaint.textSize = 9.5f
                    boldPaint.color = navyColor
                    canvas.drawText("Bank / Payment Info:", margin, notesY, boldPaint)
                    notesY += 13f
                    val qrLeft = if (bankLines.isEmpty()) margin else margin + notesMaxWidth - PDF_QR_COLUMN_WIDTH
                    val qrBottom = drawUpiQr(qrLeft, notesY - 8f)
                    for (line in bankLines) {
                        canvas.drawText(line, margin, notesY, noteBodyPaint)
                        notesY += 11.5f
                    }
                    notesY = maxOf(notesY, qrBottom) + 6f
                }
                currentY = maxOf(notesY, totalsEndY) + 10f
            } else {
                // Render long Notes & Bank Details full-width below Totals with clean page-break pagination
                currentY = totalsEndY + 8f
                val fullNotesWidth = (rightEdge - margin).coerceAtLeast(200f)
                if (quotation.notes.isNotBlank()) {
                    startNewPageIfNeeded(28f)
                    boldPaint.textSize = 9.5f
                    boldPaint.color = navyColor
                    canvas.drawText("Notes:", margin, currentY, boldPaint)
                    currentY += 13f
                    for (line in wrapTextToLines(quotation.notes, noteBodyPaint, fullNotesWidth)) {
                        startNewPageIfNeeded(14f)
                        canvas.drawText(line, margin, currentY, noteBodyPaint)
                        currentY += 11.5f
                    }
                    currentY += 8f
                }
                if (hasPaymentBlock) {
                    // The QR stays in one piece with its heading
                    startNewPageIfNeeded(28f + qrBlockHeight)
                    boldPaint.textSize = 9.5f
                    boldPaint.color = navyColor
                    canvas.drawText("Bank / Payment Info:", margin, currentY, boldPaint)
                    currentY += 13f
                    val qrPageNumber = currentPageNumber
                    val qrLeft = if (bankLines.isEmpty()) margin else rightEdge - PDF_QR_COLUMN_WIDTH
                    val qrBottom = drawUpiQr(qrLeft, currentY - 8f)
                    for (line in wrapTextToLines(bankDetailsText, noteBodyPaint, fullNotesWidth - qrReservedWidth)) {
                        startNewPageIfNeeded(14f)
                        canvas.drawText(line, margin, currentY, noteBodyPaint)
                        currentY += 11.5f
                    }
                    if (currentPageNumber == qrPageNumber) currentY = maxOf(currentY, qrBottom)
                    currentY += 8f
                }
            }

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
                drawBitmapAspectFit(canvas, sigBmp, sigRect)
            }
            canvas.drawLine(sigBoxLeft, salutationTopY + 70f, rightEdge, salutationTopY + 70f, strokePaint)

            val sigLabelPaint = Paint(boldPaint).apply {
                textSize = 8.8f
                color = navyColor
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Authorized Signatory", sigCenterX, salutationTopY + 82f, sigLabelPaint)

            currentY = salutationTopY + salutationAndSignatureHeight
            onMeasuredSinglePageHeight?.invoke(
                kotlin.math.ceil(currentY + lastPageFooterReservedHeight + 16f).toInt().coerceAtLeast(PDF_PAGE_HEIGHT)
            )

            // 8. Footer Image Banner — Drawn ONLY on the LAST Page of the Document
            drawLastPageFooter(canvas, currentPageNumber)
            pageSink.finishPage()
            return currentPageNumber
        }

    private fun savePdfToPublicDownloads(context: Context, sourceFile: File, fileName: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BizQuote")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    try {
                        val outStream = resolver.openOutputStream(uri)
                            ?: throw IllegalStateException("Could not open MediaStore output stream.")
                        outStream.use { out ->
                            sourceFile.inputStream().use { input -> input.copyTo(out) }
                            out.flush()
                        }
                        val publishValues = ContentValues().apply {
                            put(MediaStore.MediaColumns.IS_PENDING, 0)
                        }
                        resolver.update(uri, publishValues, null, null)
                        "Downloads/BizQuote/$fileName"
                    } catch (writeErr: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        sourceFile.absolutePath
                    }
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
     * Opens the system share sheet with the PDF. Mail apps use the subject and the e-mail address.
     */
    fun sharePdf(
        context: Context,
        exportResult: PdfExportResult,
        subject: String,
        body: String = "",
        email: String = ""
    ) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, exportResult.contentUri)
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            if (email.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(email.trim()))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share PDF"))
    }

    /** Digits only. Adds the India code 91 to exactly 10 digits without a "+"; other numbers keep their own code. */
    fun normalizeWhatsAppPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 10 && !raw.trim().startsWith("+")) "91$digits" else digits
    }

    private fun sendPdfToWhatsApp(
        context: Context,
        exportResult: PdfExportResult,
        phone: String,
        messageBody: String,
        chooserTitle: String,
        fallbackSubject: String
    ) {
        val whatsAppPhone = normalizeWhatsAppPhone(phone)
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
                if (whatsAppPhone.isNotBlank()) {
                    putExtra("jid", "$whatsAppPhone@s.whatsapp.net")
                }
                if (whatsappPackage != null) {
                    setPackage(whatsappPackage)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        } catch (_: Exception) {
            sharePdf(context, exportResult, subject = fallbackSubject, body = messageBody)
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
                append("• *Invoice Date:* ${FormValidators.formatDisplayDate(quotation.invoiceDate)}\n")
            } else if (quotation.validUntil.isNotBlank()) {
                append("• *Valid Until:* ${FormValidators.formatDisplayDate(quotation.validUntil)}\n")
            }
            append("\nThank you for your business!")
        }

        sendPdfToWhatsApp(
            context = context,
            exportResult = exportResult,
            phone = quotation.customerPhone,
            messageBody = messageBody,
            chooserTitle = "Send Quotation via WhatsApp",
            fallbackSubject = if (isInvoice) "Invoice $invNo" else "Quotation ${quotation.quoteNumber}"
        )
    }

    /**
     * Measures how many standard A4 pages a Warranty Certificate requires and calculates the exact
     * custom single-page height required to fit all content onto 1 page without splitting.
     */
    fun measureWarrantyLayout(
        warranty: WarrantyCertificate,
        businessProfile: BusinessProfile?,
        onlyShowHeaderFooterOverride: Boolean? = null,
        resolvedInvoiceDetails: ResolvedWarrantyInvoiceDetails? = null
    ): PdfLayoutMetrics {
        val standardSink = NoOpMeasurePageSink()
        val standardPages = renderWarrantyCertificateDocument(
            pageSink = standardSink,
            warranty = warranty,
            businessProfile = businessProfile,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
            resolvedInvoiceDetails = resolvedInvoiceDetails,
            fitToSinglePage = false
        )
        if (standardPages <= 1) {
            return PdfLayoutMetrics(
                standardPageCount = 1,
                singlePageCustomHeight = PDF_PAGE_HEIGHT
            )
        }
        var measuredSingleHeight = PDF_PAGE_HEIGHT
        val singleSink = NoOpMeasurePageSink()
        renderWarrantyCertificateDocument(
            pageSink = singleSink,
            warranty = warranty,
            businessProfile = businessProfile,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
            resolvedInvoiceDetails = resolvedInvoiceDetails,
            fitToSinglePage = false,
            customPageHeightOverride = PDF_UNBOUNDED_MEASURE_HEIGHT,
            onMeasuredSinglePageHeight = { h -> measuredSingleHeight = h }
        )
        return PdfLayoutMetrics(
            standardPageCount = standardPages,
            singlePageCustomHeight = measuredSingleHeight.coerceAtLeast(PDF_PAGE_HEIGHT + 1)
        )
    }

    /**
     * Off-main-thread wrapper around [generateWarrantyCertificatePdf].
     */
    suspend fun generateWarrantyCertificatePdfAsync(
        context: Context,
        warranty: WarrantyCertificate,
        businessProfile: BusinessProfile?,
        onlyShowHeaderFooterOverride: Boolean? = null,
        resolvedInvoiceDetails: ResolvedWarrantyInvoiceDetails? = null,
        fitToSinglePage: Boolean = false
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        generateWarrantyCertificatePdf(
            context = context,
            warranty = warranty,
            businessProfile = businessProfile,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
            resolvedInvoiceDetails = resolvedInvoiceDetails,
            fitToSinglePage = fitToSinglePage
        )
    }

    /**
     * Generates a formal A4 Warranty Certificate PDF matching BizQuote branding:
     * - Header Banner (page 1 only) & Company identity / logo.
     * - Formal WARRANTY CERTIFICATE heading, unique certificate number, issue date, status.
     * - Customer details + certificate-specific address snapshot.
     * - Covered single product snapshot (name, SKU, unit, description) + Warranty Quantity,
     *   Unit, Original Rate per Unit, and Original Invoice Amount.
     * - Warranty coverage summary strip (Duration in years, Start Date, Expiry Date).
     * - Warranty Terms & Conditions snapshot with multi-line wrapping & page breaks.
     * - Authorized Signatory + Footer Banner (last page only).
     */
    fun generateWarrantyCertificatePdf(
        context: Context,
        warranty: WarrantyCertificate,
        businessProfile: BusinessProfile?,
        onlyShowHeaderFooterOverride: Boolean? = null,
        resolvedInvoiceDetails: ResolvedWarrantyInvoiceDetails? = null,
        fitToSinglePage: Boolean = false
    ): Result<PdfExportResult> {
        val pdfDoc = PdfDocument()
        return try {
            val sink = PdfDocumentPageSink(pdfDoc)
            val totalPages = renderWarrantyCertificateDocument(
                pageSink = sink,
                warranty = warranty,
                businessProfile = businessProfile,
                onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
                resolvedInvoiceDetails = resolvedInvoiceDetails,
                fitToSinglePage = fitToSinglePage
            )

            val safeFileName = buildPdfFileName(
                number = warranty.certificateNumber,
                customerName = warranty.customerName,
                fallback = "Warranty_Certificate"
            )
            val warrantiesDir = File(context.cacheDir, "quotations").apply { mkdirs() }
            val pdfFile = File(warrantiesDir, safeFileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
                out.flush()
            }
            check(pdfFile.exists() && pdfFile.length() > 0L) {
                "Generated Warranty Certificate PDF file is empty."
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
                    savedToDownloadsPath = savedPath,
                    pageCount = totalPages,
                    pageHeightPt = sink.lastStartedPageHeight
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { pdfDoc.close() }
        }
    }

    internal fun renderWarrantyCertificateDocument(
        pageSink: PdfPageSink,
        warranty: WarrantyCertificate,
        businessProfile: BusinessProfile?,
        onlyShowHeaderFooterOverride: Boolean? = null,
        resolvedInvoiceDetails: ResolvedWarrantyInvoiceDetails? = null,
        fitToSinglePage: Boolean = false,
        customPageHeightOverride: Int? = null,
        onMeasuredSinglePageHeight: ((Int) -> Unit)? = null
    ): Int {
        val pageWidth = PDF_PAGE_WIDTH
        val pageHeight = when {
            customPageHeightOverride != null -> customPageHeightOverride
            fitToSinglePage -> measureWarrantyLayout(
                warranty = warranty,
                businessProfile = businessProfile,
                onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
                resolvedInvoiceDetails = resolvedInvoiceDetails
            ).singlePageCustomHeight
            else -> PDF_PAGE_HEIGHT
        }
        val margin = PDF_CONTENT_MARGIN
        val rightEdge = pageWidth - margin

        val navyColor = Color.parseColor("#09090B")
        val accentColor = accentColorOf(businessProfile)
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
        // A header image that cannot be decoded prints nothing, so it must not hide the seller details.
        val hideCompanyIdentity = headerBmp != null &&
            businessProfile?.shouldHideCompanyIdentityBlock(onlyShowHeaderFooterOverride) == true

        val bizName = businessProfile?.businessName?.ifBlank { "BizQuote Studio" } ?: "BizQuote Studio"
        val issueDisplay = FormValidators.formatDisplayDate(
            warranty.issueDate.ifBlank { WarrantyDateHelper.todayIsoIst() }
        )
        val startDisplay = FormValidators.formatDisplayDate(
            warranty.startDate.ifBlank { warranty.issueDate }
        )
        val expiryDisplay = FormValidators.formatDisplayDate(warranty.expiryDate)
        val statusLabel = warranty.effectiveStatus()

        val footerLayout = footerBmp?.let {
            computeFullWidthFooterLayout(
                srcWidth = it.width,
                srcHeight = it.height,
                pageWidth = pageWidth.toFloat(),
                pageHeight = pageHeight.toFloat()
            )
        }
        val lastPageFooterReservedHeight = if (footerLayout != null) {
            footerLayout.destRect.height() + PDF_FOOTER_TOP_SPACING + 12f
        } else {
            40f
        }
        val regularPageBottomLimit = pageHeight - 40f

        var currentPageNumber = 1
        var canvas: Canvas = pageSink.startPage(currentPageNumber, pageWidth, pageHeight)
        var currentY = 0f

        fun drawIntermediatePageNumber(targetCanvas: Canvas, pageNum: Int) {
            val pageNumPaint = Paint(regularPaint).apply {
                textSize = 8f
                color = slateColor
                textAlign = Paint.Align.RIGHT
            }
            targetCanvas.drawText("Page $pageNum", rightEdge, pageHeight - 18f, pageNumPaint)
        }

        fun drawLastPageFooter(targetCanvas: Canvas, totalPages: Int) {
            val fallbackText = if (hideCompanyIdentity) {
                "Warranty Certificate • Generated via BizQuote"
            } else {
                "Warranty Certificate • $bizName"
            }
            drawFullWidthPageFooter(
                canvas = targetCanvas,
                footerBmp = footerBmp,
                footerLayout = footerLayout,
                pageHeight = pageHeight,
                margin = margin,
                rightEdge = rightEdge,
                totalPages = totalPages,
                fallbackText = fallbackText,
                regularPaint = regularPaint,
                slateColor = slateColor
            )
        }

        fun startNewPageIfNeeded(requiredHeight: Float, bottomLimit: Float = regularPageBottomLimit) {
            if (currentY + requiredHeight > bottomLimit) {
                drawIntermediatePageNumber(canvas, currentPageNumber)
                pageSink.finishPage()
                currentPageNumber++
                canvas = pageSink.startPage(currentPageNumber, pageWidth, pageHeight)
                currentY = 28f
            }
        }

        // 1. Full-Width Top Header Banner — Drawn ONLY on Page 1, edge-to-edge (x = 0 .. pageWidth, y = 0)
        currentY = drawFullWidthPageHeader(
            canvas = canvas,
            headerBmp = headerBmp,
            pageWidth = pageWidth,
            accentColor = navyColor,
            fillPaint = fillPaint
        )

            // 2. Company Details + WARRANTY CERTIFICATE Header
            val topBlockY = currentY
            if (hideCompanyIdentity) {
                val headingPaint = Paint(boldPaint).apply {
                    textSize = 17f
                    color = accentColor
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
                    drawBitmapAspectFit(canvas, logoBmp, logoRect, alignLeft = true)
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
                    color = accentColor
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
            fillPaint.color = accentColor
            canvas.drawRoundRect(RectF(margin, currentY, rightEdge, currentY + bandHeight), 8f, 8f, fillPaint)

            val colWidth = (rightEdge - margin) / 3f
            val bandLabelPaint = Paint(boldPaint).apply {
                color = Color.parseColor(if (accentColor == navyColor) "#A1A1AA" else "#E4E4E7")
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

            // 5. Covered Product Details Box (Snapshot + Warranty Quantity, Unit, Original Rate & Invoice Amount)
            val invoiceDetails = resolvedInvoiceDetails ?: WarrantyInvoiceResolver.resolve(warranty)
            val displayUnit = invoiceDetails.unit.ifBlank { warranty.productUnit.ifBlank { "pcs" } }
            val displayQuantity = if (invoiceDetails.hasQuantity) {
                WarrantyInvoiceResolver.formatQuantity(invoiceDetails.coveredQuantity!!)
            } else {
                "Not available"
            }
            val displayRate = if (invoiceDetails.hasOriginalRate) {
                formatCurrency(invoiceDetails.originalUnitRate!!, CurrencyConfig.SYMBOL_INR)
            } else {
                "Not available"
            }
            val displayInvoiceAmount = if (invoiceDetails.hasOriginalAmount) {
                formatCurrency(invoiceDetails.originalInvoiceAmount!!, CurrencyConfig.SYMBOL_INR)
            } else {
                "Not available"
            }
            val invoiceCaptionText = when {
                !invoiceDetails.hasAnyInvoiceFinancials ->
                    "Original invoice details unavailable for this historical certificate."
                invoiceDetails.isPartialCoverage &&
                    invoiceDetails.coveredQuantity != null &&
                    invoiceDetails.originalLineQuantity != null -> {
                    val refPart = invoiceDetails.invoiceNumber.takeIf { it.isNotBlank() }?.let { "Original Invoice Ref: $it   •   " }.orEmpty()
                    "${refPart}Partial coverage (${WarrantyInvoiceResolver.formatQuantity(invoiceDetails.coveredQuantity)} of ${WarrantyInvoiceResolver.formatQuantity(invoiceDetails.originalLineQuantity)} $displayUnit)"
                }
                invoiceDetails.invoiceNumber.isNotBlank() ->
                    "Original Invoice Ref: ${invoiceDetails.invoiceNumber}"
                else -> ""
            }

            val prodNameLines = wrapTextToLines(
                warranty.productName.ifBlank { "Covered Product" },
                mainValuePaint,
                boxInnerWidth
            )
            val prodMetaRaw = buildString {
                val metaParts = listOfNotNull(
                    warranty.productSku.takeIf { it.isNotBlank() }?.let { "SKU / Code: $it" },
                    displayUnit.takeIf { it.isNotBlank() }?.let { "Unit: $it" }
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
            val captionLines = if (invoiceCaptionText.isNotBlank()) {
                wrapTextToLines(invoiceCaptionText, detailPaint, boxInnerWidth)
            } else {
                emptyList()
            }
            val metricsStripHeight = 42f
            val metricsBlockHeight = 8f + metricsStripHeight + (if (captionLines.isNotEmpty()) 6f + (captionLines.size * 11.5f) else 0f)
            val productBoxHeight = 22f +
                (prodNameLines.size * 14f) +
                (if (prodMetaLines.isNotEmpty()) 4f + (prodMetaLines.size * 12.5f) else 0f) +
                metricsBlockHeight +
                12f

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

            // 4-Column Warranty Quantity, Unit, Original Rate & Original Invoice Amount Strip
            py += 4f
            val stripLeft = margin + 12f
            val stripRight = rightEdge - 12f
            val stripRect = RectF(stripLeft, py, stripRight, py + metricsStripHeight)
            fillPaint.color = lightSlateBg
            canvas.drawRoundRect(stripRect, 6f, 6f, fillPaint)
            canvas.drawRoundRect(stripRect, 6f, 6f, strokePaint)

            val metricColWidth = (stripRight - stripLeft) / 4f
            val metricLabelPaint = Paint(boldPaint).apply {
                textSize = 7.4f
                color = slateColor
            }
            val metricValuePaint = Paint(boldPaint).apply {
                textSize = 10.2f
                color = navyColor
            }
            val metricUnavailablePaint = Paint(regularPaint).apply {
                textSize = 9.2f
                color = slateColor
            }
            val metricColumns = listOf(
                Triple("WARRANTY QTY", displayQuantity, invoiceDetails.hasQuantity),
                Triple("UNIT", displayUnit, true),
                Triple("RATE / UNIT", displayRate, invoiceDetails.hasOriginalRate),
                Triple("ORIGINAL INVOICE AMT", displayInvoiceAmount, invoiceDetails.hasOriginalAmount)
            )
            metricColumns.forEachIndexed { idx, (label, value, isAvailable) ->
                val colX = stripLeft + 8f + (idx * metricColWidth)
                if (idx > 0) {
                    val divX = stripLeft + (idx * metricColWidth)
                    canvas.drawLine(divX, py + 6f, divX, py + metricsStripHeight - 6f, strokePaint)
                }
                canvas.drawText(label, colX, py + 14f, metricLabelPaint)
                val valPaint = if (isAvailable) metricValuePaint else metricUnavailablePaint
                val maxCellTextWidth = (metricColWidth - 14f).coerceAtLeast(30f)
                val clippedValue = if (valPaint.measureText(value) <= maxCellTextWidth) {
                    value
                } else {
                    val count = valPaint.breakText(value, true, maxCellTextWidth - valPaint.measureText("…"), null)
                    value.take(count.coerceAtLeast(1)) + "…"
                }
                canvas.drawText(clippedValue, colX, py + 31f, valPaint)
            }
            py += metricsStripHeight
            if (captionLines.isNotEmpty()) {
                py += 12f
                captionLines.forEach { line ->
                    canvas.drawText(line, margin + 12f, py, detailPaint)
                    py += 11.5f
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
                drawBitmapAspectFit(canvas, sigBmp, sigRect)
            }
            canvas.drawLine(sigBoxLeft, sigTopY + 70f, rightEdge, sigTopY + 70f, strokePaint)
            val sigLabelPaint = Paint(boldPaint).apply {
                textSize = 8.8f
                color = navyColor
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Authorized Signatory", sigCenterX, sigTopY + 82f, sigLabelPaint)
            currentY = sigTopY + sigHeight
            onMeasuredSinglePageHeight?.invoke(
                kotlin.math.ceil(currentY + lastPageFooterReservedHeight + 16f).toInt().coerceAtLeast(PDF_PAGE_HEIGHT)
            )

            // 8. Footer Banner on last page only
            drawLastPageFooter(canvas, currentPageNumber)
            pageSink.finishPage()
            return currentPageNumber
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
        val startDisplay = FormValidators.formatDisplayDate(warranty.startDate)
        val expiryDisplay = FormValidators.formatDisplayDate(warranty.expiryDate)
        val messageBody = buildString {
            append("Hello *${warranty.customerName}*,\n\n")
            append("Please find attached your official Warranty Certificate *${warranty.certificateNumber}* from *$bizName*.\n\n")
            append("• *Product:* ${warranty.productName}\n")
            append("• *Warranty Duration:* ${warranty.durationLabel()}\n")
            append("• *Valid From:* $startDisplay\n")
            append("• *Valid Until:* $expiryDisplay\n")
            append("\nPlease keep this certificate safe for future warranty support.")
        }

        sendPdfToWhatsApp(
            context = context,
            exportResult = exportResult,
            phone = warranty.customerPhone,
            messageBody = messageBody,
            chooserTitle = "Send Warranty Certificate via WhatsApp",
            fallbackSubject = "Warranty Certificate ${warranty.certificateNumber}"
        )
    }

    /** Indian digit grouping, for example ₹1,23,45,678.90. The JVM en-IN format does not group in lakh. */
    fun formatCurrency(amount: Double, currencySymbol: String = CurrencyConfig.SYMBOL_INR): String {
        val sym = CurrencyConfig.SYMBOL_INR
        val plain = BigDecimal.valueOf(CurrencyConfig.roundAmount(amount))
            .setScale(2, RoundingMode.HALF_UP)
            .toPlainString()
        val whole = plain.substringBefore('.')
        val grouped = if (whole.length > 3) {
            whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
        } else {
            whole
        }
        return "$sym$grouped.${plain.substringAfter('.')}"
    }

    /** Up to 4 decimals, the precision that is stored, without trailing zeros. */
    fun formatQuantity(value: Double): String = WarrantyInvoiceResolver.formatQuantity(value)

    fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value)
        }
    }
}
