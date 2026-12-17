package com.example

import android.net.Uri
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.DocumentNumbering
import com.example.data.PaymentStatus
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.ui.screens.dashboardDateRange
import com.example.util.AmountInWords
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.QuotationCsvExporter
import com.example.util.UpiQr
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Money, numbering, expiry and text rules. Robolectric is here only for android.net.Uri. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DocumentRulesTest {

    private fun line(quantity: Double, rate: Double, taxPercent: Double) =
        QuoteLineItem(productName = "Item", quantity = quantity, rate = rate, taxPercent = taxPercent)

    private fun assertTotals(
        totals: CurrencyConfig.QuotationTotals,
        subtotal: Double,
        discount: Double,
        tax: Double,
        grand: Double
    ) {
        assertEquals("subtotal", subtotal, totals.subtotal, 0.0001)
        assertEquals("discount", discount, totals.discountAmount, 0.0001)
        assertEquals("tax", tax, totals.taxAmount, 0.0001)
        assertEquals("grand total", grand, totals.grandTotal, 0.0001)
    }

    private fun localMillis(year: Int, month: Int, day: Int, hour: Int = 0): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, 0)
        }.timeInMillis

    // =========================================================================
    // Totals
    // =========================================================================

    @Test
    fun `totals without a discount equal the sum of the line taxes`() {
        val items = listOf(line(3.0, 19.99, 18.0), line(2.5, 33.33, 5.0), line(1.0, 100.0, 0.0))
        val expectedTax = items.sumOf { CurrencyConfig.computeLineTax(it.quantity, it.rate, it.taxPercent).toDouble() }
        val expectedSubtotal = items.sumOf { CurrencyConfig.computeLineBaseAmount(it.quantity, it.rate) }

        assertTotals(
            CurrencyConfig.computeQuotationTotals(items),
            subtotal = expectedSubtotal,
            discount = 0.0,
            tax = expectedTax,
            grand = expectedSubtotal + expectedTax
        )
        // The line amount excludes tax
        assertEquals(59.97, CurrencyConfig.computeLineBaseAmount(3.0, 19.99), 0.0001)
    }

    @Test
    fun `GST is calculated after the discount`() {
        assertTotals(
            CurrencyConfig.computeQuotationTotals(listOf(line(1.0, 1000.0, 18.0)), rawDiscount = 100.0),
            subtotal = 1000.0,
            discount = 100.0,
            tax = 162.0,
            grand = 1062.0
        )
    }

    @Test
    fun `discount is spread in proportion over mixed tax rates and the last priced line takes the remainder`() {
        // Shares 100 and 50: 900 x 18% + 450 x 5%
        assertTotals(
            CurrencyConfig.computeQuotationTotals(
                listOf(line(1.0, 1000.0, 18.0), line(1.0, 500.0, 5.0)),
                rawDiscount = 150.0
            ),
            subtotal = 1500.0,
            discount = 150.0,
            tax = 184.5,
            grand = 1534.5
        )
        // Shares 3.33, 3.33 and 3.34. A zero line at the end must not take the remainder.
        assertTotals(
            CurrencyConfig.computeQuotationTotals(
                listOf(line(1.0, 10.0, 0.0), line(1.0, 10.0, 0.0), line(1.0, 10.0, 100.0), line(1.0, 0.0, 18.0)),
                rawDiscount = 10.0
            ),
            subtotal = 30.0,
            discount = 10.0,
            tax = 6.66,
            grand = 26.66
        )
    }

    @Test
    fun `discount is capped to the subtotal`() {
        assertTotals(
            CurrencyConfig.computeQuotationTotals(listOf(line(1.0, 100.0, 18.0)), rawDiscount = 500.0),
            subtotal = 100.0,
            discount = 100.0,
            tax = 0.0,
            grand = 0.0
        )
    }

    @Test
    fun `round to rupee goes up and down and the document can show the difference`() {
        fun roundedQuote(item: QuoteLineItem): Quotation {
            val totals = CurrencyConfig.computeQuotationTotals(listOf(item), roundToRupee = true)
            return Quotation(
                subtotal = totals.subtotal,
                taxAmount = totals.taxAmount,
                discountAmount = totals.discountAmount,
                grandTotal = totals.grandTotal
            )
        }

        val up = roundedQuote(line(3.0, 19.99, 18.0)) // 70.76
        assertEquals(71.0, up.grandTotal, 0.0001)
        assertEquals(0.24, up.roundOffAmount(), 0.0001)

        val down = roundedQuote(line(1.0, 100.4, 0.0))
        assertEquals(100.0, down.grandTotal, 0.0001)
        assertEquals(-0.40, down.roundOffAmount(), 0.0001)

        assertEquals(11.0, roundedQuote(line(1.0, 10.5, 0.0)).grandTotal, 0.0001)
        // A large mismatch in an old document is not a round-off
        assertEquals(0.0, Quotation(subtotal = 100.0, grandTotal = 150.0).roundOffAmount(), 0.0001)
    }

    // =========================================================================
    // Document numbers
    // =========================================================================

    @Test
    fun `next number follows the highest number of the series and not the count`() {
        assertEquals("BQ-2026-001", DocumentNumbering.next(emptyList(), "BQ-", 2026))
        assertEquals("BQ-2026-006", DocumentNumbering.next(listOf("BQ-2026-003", "BQ-2026-005"), "BQ-", 2026))
        assertEquals("BQ-2026-003", DocumentNumbering.next(listOf("", "BQ-2026-002"), "BQ-", 2026))
        assertEquals("BQ-2026-001", DocumentNumbering.next(listOf("BQ-2025-040"), "BQ-", 2026))
    }

    @Test
    fun `next number continues a custom series with its width`() {
        assertEquals("2026-27/23", DocumentNumbering.next(listOf("2026-27/22", "BQ-2026-009"), "BQ-", 2026))
        assertEquals("2026-27/100", DocumentNumbering.next(listOf("2026-27/099"), "BQ-", 2026))
        assertEquals("INV/10", DocumentNumbering.next(listOf("INV/9"), "BQ-", 2026))
    }

    @Test
    fun `duplicate check ignores case and outer spaces`() {
        assertTrue(DocumentNumbering.isDuplicate(" bq-2026-001 ", listOf("BQ-2026-001")))
        assertFalse(DocumentNumbering.isDuplicate("BQ-2026-002", listOf("BQ-2026-001")))
    }

    // =========================================================================
    // Expiry, payment state and seller identity
    // =========================================================================

    @Test
    fun `expiry is the later of 30 days and the end of the valid until day`() {
        val created = localMillis(2026, Calendar.JANUARY, 1, hour = 10)
        val thirtyDays: Long? = created + Quotation.THIRTY_DAYS_MS
        val quote = Quotation(status = "SENT", createdAt = Timestamp(Date(created)))

        assertNull(Quotation(validUntil = "2026-03-15").expiryMillis())
        listOf("", "soon", "2026-01-10").forEach { validUntil ->
            assertEquals(validUntil, thirtyDays, quote.copy(validUntil = validUntil).expiryMillis())
        }

        val endOfDay = localMillis(2026, Calendar.MARCH, 16)
        listOf("2026-03-15", "15/03/2026", "15 Mar 2026").forEach { validUntil ->
            val expiry = requireNotNull(quote.copy(validUntil = validUntil).expiryMillis())
            assertTrue("$validUntil -> $expiry", expiry in (endOfDay - 1000L)..endOfDay)
        }
    }

    @Test
    fun `only a sent quotation expires, and a longer validity keeps it open`() {
        val created = localMillis(2026, Calendar.JANUARY, 1)
        val quote = Quotation(status = "SENT", createdAt = Timestamp(Date(created)))
        val day29 = created + 29L * Quotation.ONE_DAY_MS
        val day31 = created + 31L * Quotation.ONE_DAY_MS

        assertFalse(quote.isAutoExpired(day29))
        assertTrue(quote.isAutoExpired(day31))
        assertEquals("REJECTED", quote.effectiveStatus(day31))
        assertEquals(0, quote.daysRemainingToInvoice(day31) ?: -1)

        val longer = quote.copy(validUntil = "2026-03-15")
        assertFalse(longer.isAutoExpired(day31))
        assertEquals("SENT", longer.effectiveStatus(day31))

        assertFalse(quote.copy(status = "DRAFT").isAutoExpired(day31))
        assertFalse(quote.copy(invoiceNumber = "INV-1").isAutoExpired(day31))
        assertNull(quote.copy(status = "DRAFT").daysRemainingToInvoice(day31))
    }

    @Test
    fun `payment state and overdue follow the balance and the due date`() {
        val invoice = Quotation(status = "INVOICED", invoiceNumber = "INV-1", grandTotal = 1062.0, dueDate = "2026-03-15")
        val nextDay = localMillis(2026, Calendar.MARCH, 16, hour = 1)

        assertEquals(PaymentStatus.UNPAID, invoice.paymentStatus())
        assertEquals(PaymentStatus.PARTIALLY_PAID, invoice.copy(amountReceived = 62.0).paymentStatus())
        assertEquals(1000.0, invoice.copy(amountReceived = 62.0).balanceDue(), 0.0001)
        assertEquals(PaymentStatus.PAID, invoice.copy(amountReceived = 1062.0).paymentStatus())
        assertEquals(0.0, invoice.copy(amountReceived = 2000.0).balanceDue(), 0.0001)

        assertFalse(invoice.isOverdue(localMillis(2026, Calendar.MARCH, 15, hour = 23)))
        assertTrue(invoice.isOverdue(nextDay))
        assertFalse(invoice.copy(amountReceived = 1062.0).isOverdue(nextDay))
        assertFalse(invoice.copy(dueDate = "").isOverdue(nextDay))
    }

    @Test
    fun `seller identity is hidden only with a header image and the switch on`() {
        val header = BusinessProfile(headerBase64 = "abc", onlyShowHeaderFooter = true)
        assertTrue(header.shouldHideCompanyIdentityBlock())
        assertFalse(header.shouldHideCompanyIdentityBlock(false))
        assertFalse(header.copy(onlyShowHeaderFooter = false).shouldHideCompanyIdentityBlock())
        assertTrue(header.copy(onlyShowHeaderFooter = false).shouldHideCompanyIdentityBlock(true))
        assertFalse(BusinessProfile(footerBase64 = "abc", onlyShowHeaderFooter = true).shouldHideCompanyIdentityBlock())
    }

    // =========================================================================
    // Text on the document
    // =========================================================================

    @Test
    fun `amount in words uses lakh and crore`() {
        mapOf(
            0.0 to "Rupees Zero Only",
            0.75 to "Rupees Zero and Seventy Five Paise Only",
            102000.50 to "Rupees One Lakh Two Thousand and Fifty Paise Only",
            1234567.89 to "Rupees Twelve Lakh Thirty Four Thousand Five Hundred Sixty Seven and Eighty Nine Paise Only",
            10000000.0 to "Rupees One Crore Only",
            1000000000.0 to "Rupees One Hundred Crore Only"
        ).forEach { (amount, words) -> assertEquals(words, AmountInWords.rupees(amount)) }
        assertEquals("Rupees 120000000000000000.00 Only", AmountInWords.rupees(1.2e17))
    }

    @Test
    fun `currency uses Indian digit groups`() {
        mapOf(
            0.0 to "₹0.00",
            999.0 to "₹999.00",
            1000.0 to "₹1,000.00",
            99999.99 to "₹99,999.99",
            100000.0 to "₹1,00,000.00",
            12345678.9 to "₹1,23,45,678.90"
        ).forEach { (amount, text) -> assertEquals(text, PdfAndWhatsAppHelper.formatCurrency(amount)) }
    }

    @Test
    fun `quantity keeps up to 4 decimals without trailing zeros`() {
        mapOf(12.0 to "12", 2.5 to "2.5", 0.1234 to "0.1234")
            .forEach { (value, text) -> assertEquals(text, PdfAndWhatsAppHelper.formatQuantity(value)) }
    }

    @Test
    fun `WhatsApp phone gets 91 only for exactly 10 digits`() {
        assertEquals("919820012345", PdfAndWhatsAppHelper.normalizeWhatsAppPhone("98200 12345"))
        assertEquals("919820012345", PdfAndWhatsAppHelper.normalizeWhatsAppPhone("+91 98200-12345"))
        assertEquals("971501234567", PdfAndWhatsAppHelper.normalizeWhatsAppPhone("+971 50 123 4567"))
        assertEquals("6591234567", PdfAndWhatsAppHelper.normalizeWhatsAppPhone("+65 9123 4567"))
        assertEquals("", PdfAndWhatsAppHelper.normalizeWhatsAppPhone(""))
    }

    @Test
    fun `UPI link keeps special characters and leaves out an open amount`() {
        val withAmount = Uri.parse(UpiQr.uri("shop@okhdfcbank", "Shree & Sons", 1062.0, "INV-2026-001"))
        assertEquals("upi", withAmount.scheme)
        assertEquals("pay", withAmount.host)
        assertEquals("shop@okhdfcbank", withAmount.getQueryParameter("pa"))
        assertEquals("Shree & Sons", withAmount.getQueryParameter("pn"))
        assertEquals("1062.00", withAmount.getQueryParameter("am"))
        assertEquals("INR", withAmount.getQueryParameter("cu"))
        assertEquals("INV-2026-001", withAmount.getQueryParameter("tn"))

        assertNull(Uri.parse(UpiQr.uri("shop@okhdfcbank", "Shree", null, "QT-1")).getQueryParameter("am"))
    }

    // =========================================================================
    // Dashboard dates and CSV export
    // =========================================================================

    @Test
    fun `dashboard date presets cover whole local days, across the year end and the April start`() {
        fun assertRange(preset: String, now: Long, start: Long, endExclusive: Long) {
            val range = requireNotNull(dashboardDateRange(preset, now))
            assertEquals("$preset start", start, range.first)
            assertEquals("$preset end", endExclusive - 1, range.last)
        }

        val january = localMillis(2026, Calendar.JANUARY, 15, hour = 10)
        assertRange("THIS_MONTH", january, localMillis(2026, Calendar.JANUARY, 1), localMillis(2026, Calendar.FEBRUARY, 1))
        assertRange("LAST_MONTH", january, localMillis(2025, Calendar.DECEMBER, 1), localMillis(2026, Calendar.JANUARY, 1))
        assertRange("LAST_30_DAYS", january, localMillis(2025, Calendar.DECEMBER, 17), localMillis(2026, Calendar.JANUARY, 16))
        assertRange("THIS_FY", january, localMillis(2025, Calendar.APRIL, 1), localMillis(2026, Calendar.APRIL, 1))
        assertRange(
            "THIS_FY",
            localMillis(2026, Calendar.APRIL, 1),
            localMillis(2026, Calendar.APRIL, 1),
            localMillis(2027, Calendar.APRIL, 1)
        )
        assertNull(dashboardDateRange("ALL", january))
    }

    @Test
    fun `CSV quotes text, blocks formulas and leaves payment columns empty for a quotation`() {
        val invoice = Quotation(
            quoteNumber = "BQ-1",
            status = "INVOICED",
            customerName = "=Shree, \"A\"",
            customerPhone = "+91 98200 12345",
            invoiceNumber = "INV-1",
            invoiceDate = "2026-03-01",
            dueDate = "2026-03-15",
            subtotal = 100.4,
            grandTotal = 100.0,
            amountReceived = 40.0
        )
        val lines = QuotationCsvExporter.buildCsv(listOf(invoice, Quotation(quoteNumber = "BQ-2", status = "DRAFT")))
            .split("\r\n")

        assertEquals(4, lines.size) // header, two rows and the end of the last line
        assertTrue(lines[0].startsWith("\uFEFF\"Quotation Number\","))
        assertEquals(
            "\"BQ-1\",\"\",\"Invoiced\",\"\",\"'=Shree, \"\"A\"\"\",\"'+91 98200 12345\",\"\",\"\"," +
                "\"INV-1\",\"2026-03-01\",\"2026-03-15\",100.40,0.00,0.00,-0.40,100.00,40.00,60.00,\"Partly paid\"",
            lines[1]
        )
        assertTrue(lines[2].endsWith(",0.00,0.00,0.00,0.00,0.00,,,"))
        assertEquals("", lines[3])
    }
}
