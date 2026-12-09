package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.example.data.BusinessProfile
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.WarrantyCertificate
import com.example.util.ImageBrandingHelper
import com.example.util.PdfAndWhatsAppHelper
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfHeaderFullWidthRegressionTest {

    private class BitmapPageSink : PdfAndWhatsAppHelper.PdfPageSink {
        val pages = mutableListOf<Bitmap>()

        override fun startPage(pageNumber: Int, width: Int, height: Int): Canvas {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            pages.add(bitmap)
            return Canvas(bitmap)
        }

        override fun finishPage() = Unit
    }

    private fun createCustomBannerBase64(width: Int, height: Int, label: String): String {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Deep navy left half + emerald right accent strip so left, center, and right edges are clearly distinct from white
        paint.color = Color.parseColor("#0F172A")
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        paint.color = Color.parseColor("#059669")
        c.drawRect(width * 0.68f, 0f, width.toFloat(), height.toFloat(), paint)

        // Accent bottom divider inside the banner
        paint.color = Color.parseColor("#10B981")
        c.drawRect(0f, height - 8f, width.toFloat(), height.toFloat(), paint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = height * 0.28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(label, width * 0.04f, height * 0.58f, textPaint)

        return ImageBrandingHelper.bitmapToCompactBase64(bmp, maxDimension = maxOf(width, height))
    }

    private fun sampleInvoice(): Quotation = Quotation(
        id = "inv_full_width_1",
        quoteNumber = "QT-2026-009",
        invoiceNumber = "INV-2026-009",
        invoiceDate = "08 Dec 2026",
        status = "INVOICED",
        customerName = "Elena Rostova",
        customerPhone = "+919876543210",
        customerEmail = "elena@nordicretail.io",
        customerAddress = "742 Evergreen Terrace, Suite 200, Mumbai",
        items = listOf(
            QuoteLineItem(
                productName = "Structural Steel Fabrication",
                description = "Heavy-duty MS fabrication with primer coating",
                quantity = 25.0,
                unit = "kg",
                rate = 125.0,
                taxPercent = 18.0,
                amount = 3687.50
            ),
            QuoteLineItem(
                productName = "Powder Coating & Finishing",
                description = "Weather-resistant industrial matte finish",
                quantity = 25.0,
                unit = "sq/ft",
                rate = 40.0,
                taxPercent = 18.0,
                amount = 1180.00
            )
        ),
        subtotal = 4125.00,
        taxAmount = 742.50,
        grandTotal = 4867.50,
        notes = "Thank you for your business. Payment due within 15 days.",
        selectedTerms = listOf("Goods once sold are covered under standard quality assurance terms.")
    )

    private fun sampleWarranty(): WarrantyCertificate = WarrantyCertificate(
        id = "wc_full_width_1",
        certificateNumber = "WC-2026-48296",
        customerName = "Aarav Mehta",
        customerCompanyName = "Vertex Architecture Group",
        customerAddress = "402 Skyline Tower, BKC, Mumbai",
        customerPhone = "+919876543210",
        customerEmail = "aarav@vertexarch.com",
        productName = "Interior Modular Woodwork & Paneling",
        productSku = "INT-101",
        productUnit = "sq/ft",
        productDescription = "Marine ply with laminate finish, hardware & installation per sq/ft",
        issueDate = "2026-12-08",
        startDate = "2026-12-08",
        durationYears = 5,
        expiryDate = "2031-12-08",
        selectedWarrantyTerms = listOf(
            "Manufacturing Defects: Covers delamination, hardware failure, and structural defects for 5 years.",
            "Claim Process: Present this certificate number with invoice proof for prompt on-site inspection."
        )
    )

    private fun saveVerificationPng(bitmap: Bitmap, fileName: String) {
        val outDir = File("build/outputs/pdf-verification").apply { mkdirs() }
        val file = File(outDir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
    }

    private fun assertHeaderSpansFullWidthEdgeToEdge(
        pageBitmap: Bitmap,
        expectedHeaderHeightPx: Int,
        label: String
    ) {
        val w = pageBitmap.width
        assertEquals(PdfAndWhatsAppHelper.PDF_PAGE_WIDTH, w)
        assertEquals(PdfAndWhatsAppHelper.PDF_PAGE_HEIGHT, pageBitmap.height)

        // 1. Top and bottom horizontal strips must span 0..594 continuously with zero side/top white gaps
        val stripYs = listOf(1, (expectedHeaderHeightPx - 2).coerceAtLeast(2))
        val stripXs = listOf(0, 4, 24, w / 4, w / 2, (w * 3) / 4, w - 25, w - 5, w - 1)
        for (y in stripYs) {
            for (x in stripXs) {
                val pixel = pageBitmap.getPixel(x, y)
                assertNotEquals(
                    "$label: expected non-white header pixel at ($x, $y) — side/top white gap detected!",
                    Color.WHITE,
                    pixel
                )
            }
        }

        // 2. Left and right outer page borders must remain non-white along the entire height of the header
        val edgeYs = listOf(1, (expectedHeaderHeightPx / 2).coerceAtLeast(2), (expectedHeaderHeightPx - 2).coerceAtLeast(2))
        val edgeXs = listOf(0, 2, 5, w - 6, w - 3, w - 1)
        for (y in edgeYs) {
            for (x in edgeXs) {
                val pixel = pageBitmap.getPixel(x, y)
                assertNotEquals(
                    "$label: expected non-white edge pixel at ($x, $y) — horizontal margin gap detected!",
                    Color.WHITE,
                    pixel
                )
            }
        }

        // 3. Verify clean separation immediately below the header banner in the left margin area
        val belowHeaderY = (expectedHeaderHeightPx + 5).coerceAtMost(pageBitmap.height - 1)
        assertEquals(
            "$label: left page margin below header should return cleanly to white paper background",
            Color.WHITE,
            pageBitmap.getPixel(4, belowHeaderY)
        )
    }

    private fun assertFooterSpansFullWidthEdgeToEdge(
        pageBitmap: Bitmap,
        expectedFooterTopPx: Int,
        label: String
    ) {
        val w = pageBitmap.width
        val h = pageBitmap.height
        assertEquals(PdfAndWhatsAppHelper.PDF_PAGE_WIDTH, w)
        assertEquals(PdfAndWhatsAppHelper.PDF_PAGE_HEIGHT, h)

        val topY = (expectedFooterTopPx + 2).coerceIn(0, h - 1)
        val midY = ((expectedFooterTopPx + h) / 2).coerceIn(0, h - 1)
        val bottomY = h - 2

        // 1. Top and bottom horizontal strips of the footer must span 0..594 with zero side/bottom white gaps
        val stripYs = listOf(topY, bottomY)
        val stripXs = listOf(0, 4, 24, w / 4, w / 2, (w * 3) / 4, w - 25, w - 5, w - 1)
        for (y in stripYs) {
            for (x in stripXs) {
                val pixel = pageBitmap.getPixel(x, y)
                assertNotEquals(
                    "$label: expected non-white footer pixel at ($x, $y) — side/bottom white gap detected!",
                    Color.WHITE,
                    pixel
                )
            }
        }

        // 2. Left and right outer page borders must remain non-white along the entire height of the footer
        val edgeYs = listOf(topY, midY, bottomY)
        val edgeXs = listOf(0, 2, 5, w - 6, w - 3, w - 1)
        for (y in edgeYs) {
            for (x in edgeXs) {
                val pixel = pageBitmap.getPixel(x, y)
                assertNotEquals(
                    "$label: expected non-white footer edge pixel at ($x, $y) — horizontal margin gap detected!",
                    Color.WHITE,
                    pixel
                )
            }
        }

        // 3. Verify clean white separation immediately above the footer in the left margin area
        val aboveFooterY = (expectedFooterTopPx - 5).coerceAtLeast(0)
        assertEquals(
            "$label: left page margin above footer should be white paper background",
            Color.WHITE,
            pageBitmap.getPixel(4, aboveFooterY)
        )
    }

    @Test
    fun `computeFullWidthHeaderLayout spans full 0 to 595 page width at top across all banner ratios`() {
        // 1. Built-in BizQuote header (600x110 = 5.45:1)
        val builtIn = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(600, 110)
        assertEquals(0f, builtIn.destRect.left, 0.01f)
        assertEquals(0f, builtIn.destRect.top, 0.01f)
        assertEquals(595f, builtIn.destRect.right, 0.01f)
        assertEquals(595f * (110f / 600f), builtIn.destRect.bottom, 0.05f)
        assertEquals(Rect(0, 0, 600, 110), builtIn.srcRect)

        // 2. Standard 4:1 uploaded letterhead (1200x300)
        val fourToOne = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(1200, 300)
        assertEquals(0f, fourToOne.destRect.left, 0.01f)
        assertEquals(0f, fourToOne.destRect.top, 0.01f)
        assertEquals(595f, fourToOne.destRect.right, 0.01f)
        assertEquals(148.75f, fourToOne.destRect.bottom, 0.05f)
        assertEquals(Rect(0, 0, 1200, 300), fourToOne.srcRect)

        // 3. Tall 3:1 uploaded letterhead (900x300)
        val threeToOne = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(900, 300)
        assertEquals(0f, threeToOne.destRect.left, 0.01f)
        assertEquals(0f, threeToOne.destRect.top, 0.01f)
        assertEquals(595f, threeToOne.destRect.right, 0.01f)
        assertEquals(595f / 3f, threeToOne.destRect.bottom, 0.05f)
        assertEquals(Rect(0, 0, 900, 300), threeToOne.srcRect)

        // 4. Wide 8:1 strip (1200x150)
        val wideStrip = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(1200, 150)
        assertEquals(0f, wideStrip.destRect.left, 0.01f)
        assertEquals(595f, wideStrip.destRect.right, 0.01f)
        assertEquals(74.375f, wideStrip.destRect.bottom, 0.05f)
        assertEquals(Rect(0, 0, 1200, 150), wideStrip.srcRect)

        // 5. Unusually tall 2:1 upload (800x400) stays full-width with vertical center-crop at max height
        val tallUpload = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(800, 400)
        assertEquals(0f, tallUpload.destRect.left, 0.01f)
        assertEquals(0f, tallUpload.destRect.top, 0.01f)
        assertEquals(595f, tallUpload.destRect.right, 0.01f)
        assertEquals(PdfAndWhatsAppHelper.PDF_HEADER_MAX_HEIGHT, tallUpload.destRect.bottom, 0.01f)
        assertEquals(0, tallUpload.srcRect.left)
        assertEquals(800, tallUpload.srcRect.right)
        assertTrue(tallUpload.srcRect.top > 0 && tallUpload.srcRect.bottom < 400)
    }

    @Test
    fun `computeFullWidthFooterLayout spans full 0 to 595 page width flush at bottom across all banner ratios`() {
        // 1. Built-in BizQuote footer (600x74 = 8.1:1)
        val builtIn = PdfAndWhatsAppHelper.computeFullWidthFooterLayout(600, 74)
        val expectedBuiltInH = 595f * (74f / 600f)
        assertEquals(0f, builtIn.destRect.left, 0.01f)
        assertEquals(595f, builtIn.destRect.right, 0.01f)
        assertEquals(842f, builtIn.destRect.bottom, 0.01f)
        assertEquals(842f - expectedBuiltInH, builtIn.destRect.top, 0.05f)
        assertEquals(Rect(0, 0, 600, 74), builtIn.srcRect)

        // 2. Custom 4:1 footer (800x200)
        val fourToOne = PdfAndWhatsAppHelper.computeFullWidthFooterLayout(800, 200)
        assertEquals(0f, fourToOne.destRect.left, 0.01f)
        assertEquals(595f, fourToOne.destRect.right, 0.01f)
        assertEquals(842f, fourToOne.destRect.bottom, 0.01f)
        assertEquals(842f - 148.75f, fourToOne.destRect.top, 0.05f)
        assertEquals(Rect(0, 0, 800, 200), fourToOne.srcRect)

        // 3. Unusually tall 2:1 upload (800x400) stays full-width flush at bottom with vertical center-crop
        val tallUpload = PdfAndWhatsAppHelper.computeFullWidthFooterLayout(800, 400)
        assertEquals(0f, tallUpload.destRect.left, 0.01f)
        assertEquals(595f, tallUpload.destRect.right, 0.01f)
        assertEquals(842f, tallUpload.destRect.bottom, 0.01f)
        assertEquals(842f - PdfAndWhatsAppHelper.PDF_FOOTER_MAX_HEIGHT, tallUpload.destRect.top, 0.01f)
        assertEquals(0, tallUpload.srcRect.left)
        assertEquals(800, tallUpload.srcRect.right)
        assertTrue(tallUpload.srcRect.top > 0 && tallUpload.srcRect.bottom < 400)
    }

    @Test
    fun `rendered Invoice PDF covers full page width at top with built-in and custom 4-to-1 banners`() {
        // Case A: Built-in generated BizQuote header (600x110)
        val builtInHeader = ImageBrandingHelper.generateHeaderBannerBase64("Shashwat Industries", "OFFICIAL TAX INVOICE")
        val builtInFooter = ImageBrandingHelper.generateFooterBannerBase64("Thank you for your business", "sales@shashwat.in")
        val profileBuiltIn = BusinessProfile(
            businessName = "Shashwat Industries",
            tagline = "Precision Structural Fabrication",
            address = "Plot 14, MIDC Industrial Estate, Pune",
            phone = "+91 98200 11223",
            email = "sales@shashwat.in",
            taxId = "27AABCS1234F1Z5",
            headerBase64 = builtInHeader,
            footerBase64 = builtInFooter,
            onlyShowHeaderFooter = false
        )
        val sinkBuiltIn = BitmapPageSink()
        val builtInPages = PdfAndWhatsAppHelper.renderQuotationDocument(
            pageSink = sinkBuiltIn,
            quotation = sampleInvoice(),
            businessProfile = profileBuiltIn,
            isInvoice = true
        )
        assertTrue(builtInPages >= 1)
        val builtInExpectedH = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(600, 110).destRect.bottom.toInt()
        val builtInFooterTop = PdfAndWhatsAppHelper.computeFullWidthFooterLayout(600, 74).destRect.top.toInt()
        assertHeaderSpansFullWidthEdgeToEdge(sinkBuiltIn.pages.first(), builtInExpectedH, "Invoice (built-in 600x110)")
        assertFooterSpansFullWidthEdgeToEdge(sinkBuiltIn.pages.last(), builtInFooterTop, "Invoice footer (built-in 600x74)")
        saveVerificationPng(sinkBuiltIn.pages.first(), "invoice_builtin_header_page1.png")

        // Case B: Custom 4:1 uploaded header & footer (800x200)
        val custom4to1 = createCustomBannerBase64(800, 200, "SHASHWAT FABRICATIONS")
        val customFooter4to1 = createCustomBannerBase64(800, 140, "THANK YOU FOR YOUR BUSINESS")
        val profile4to1 = profileBuiltIn.copy(
            headerBase64 = custom4to1,
            footerBase64 = customFooter4to1,
            onlyShowHeaderFooter = true
        )
        val sink4to1 = BitmapPageSink()
        val customPages = PdfAndWhatsAppHelper.renderQuotationDocument(
            pageSink = sink4to1,
            quotation = sampleInvoice(),
            businessProfile = profile4to1,
            isInvoice = true
        )
        assertTrue(customPages >= 1)
        val customExpectedH = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(800, 200).destRect.bottom.toInt()
        val customFooterTop = PdfAndWhatsAppHelper.computeFullWidthFooterLayout(800, 140).destRect.top.toInt()
        assertHeaderSpansFullWidthEdgeToEdge(sink4to1.pages.first(), customExpectedH, "Invoice (custom 4:1)")
        assertFooterSpansFullWidthEdgeToEdge(sink4to1.pages.last(), customFooterTop, "Invoice footer (custom 800x140)")
        saveVerificationPng(sink4to1.pages.first(), "invoice_4to1_header_page1.png")
    }

    @Test
    fun `rendered Warranty PDF covers full page width at top with built-in, custom 4-to-1, and fallback accent bar`() {
        // Case A: Built-in generated BizQuote header (600x110) and footer (600x74)
        val builtInHeader = ImageBrandingHelper.generateHeaderBannerBase64("Shashwat Industries", "OFFICIAL WARRANTY CERTIFICATE")
        val builtInFooter = ImageBrandingHelper.generateFooterBannerBase64("Official Warranty Support", "support@shashwat.in")
        val profileBuiltIn = BusinessProfile(
            businessName = "Shashwat Industries",
            tagline = "Precision Modular Solutions",
            address = "Plot 14, MIDC Industrial Estate, Pune",
            phone = "+91 98200 11223",
            email = "support@shashwat.in",
            taxId = "27AABCS1234F1Z5",
            headerBase64 = builtInHeader,
            footerBase64 = builtInFooter,
            onlyShowHeaderFooter = false
        )
        val sinkBuiltIn = BitmapPageSink()
        val builtInPages = PdfAndWhatsAppHelper.renderWarrantyCertificateDocument(
            pageSink = sinkBuiltIn,
            warranty = sampleWarranty(),
            businessProfile = profileBuiltIn
        )
        assertTrue(builtInPages >= 1)
        val builtInExpectedH = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(600, 110).destRect.bottom.toInt()
        val builtInFooterTop = PdfAndWhatsAppHelper.computeFullWidthFooterLayout(600, 74).destRect.top.toInt()
        assertHeaderSpansFullWidthEdgeToEdge(sinkBuiltIn.pages.first(), builtInExpectedH, "Warranty (built-in 600x110)")
        assertFooterSpansFullWidthEdgeToEdge(sinkBuiltIn.pages.last(), builtInFooterTop, "Warranty footer (built-in 600x74)")
        saveVerificationPng(sinkBuiltIn.pages.first(), "warranty_builtin_header_page1.png")

        // Case B: Custom 4:1 uploaded header & footer
        val custom4to1 = createCustomBannerBase64(800, 200, "SHASHWAT WARRANTY CARE")
        val customFooter = createCustomBannerBase64(800, 140, "WARRANTY HELPLINE: +91 98200 11223")
        val profile4to1 = profileBuiltIn.copy(
            headerBase64 = custom4to1,
            footerBase64 = customFooter,
            onlyShowHeaderFooter = true
        )
        val sink4to1 = BitmapPageSink()
        val customPages = PdfAndWhatsAppHelper.renderWarrantyCertificateDocument(
            pageSink = sink4to1,
            warranty = sampleWarranty(),
            businessProfile = profile4to1
        )
        assertTrue(customPages >= 1)
        val customExpectedH = PdfAndWhatsAppHelper.computeFullWidthHeaderLayout(800, 200).destRect.bottom.toInt()
        val customFooterTop = PdfAndWhatsAppHelper.computeFullWidthFooterLayout(800, 140).destRect.top.toInt()
        assertHeaderSpansFullWidthEdgeToEdge(sink4to1.pages.first(), customExpectedH, "Warranty (custom 4:1)")
        assertFooterSpansFullWidthEdgeToEdge(sink4to1.pages.last(), customFooterTop, "Warranty footer (custom 800x140)")
        saveVerificationPng(sink4to1.pages.first(), "warranty_4to1_header_page1.png")

        // Case C: Fallback accent bar when no header image is configured — also spans full 0..595 top width
        val profileNoHeader = profileBuiltIn.copy(headerBase64 = "", footerBase64 = "")
        val sinkFallback = BitmapPageSink()
        val fallbackPages = PdfAndWhatsAppHelper.renderWarrantyCertificateDocument(
            pageSink = sinkFallback,
            warranty = sampleWarranty(),
            businessProfile = profileNoHeader
        )
        assertTrue(fallbackPages >= 1)
        assertHeaderSpansFullWidthEdgeToEdge(
            sinkFallback.pages.first(),
            PdfAndWhatsAppHelper.PDF_FALLBACK_BAR_HEIGHT.toInt(),
            "Warranty (fallback accent bar)"
        )
    }
}
