package com.example

import com.example.util.AppErrorHandler
import com.example.util.FormValidators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class FormValidatorsAndErrorHandlerTest {

    // =========================================================================
    // Customer Form Validation
    // =========================================================================

    @Test
    fun `customer validation rejects empty or too-short name with actionable guidance`() {
        val emptyErrors = FormValidators.validateCustomerForm(
            name = "   ",
            companyName = "",
            phone = "",
            email = "",
            address = "",
            taxId = ""
        )
        assertTrue(emptyErrors.containsKey("name"))
        assertTrue(emptyErrors["name"]!!.contains("required", ignoreCase = true))

        val shortErrors = FormValidators.validateCustomerForm(
            name = "A",
            companyName = "",
            phone = "",
            email = "",
            address = "",
            taxId = ""
        )
        assertTrue(shortErrors.containsKey("name"))
        assertTrue(shortErrors["name"]!!.contains("at least 2", ignoreCase = true))
    }

    @Test
    fun `customer validation allows optional blank contact details and validates format when entered`() {
        val minimalValid = FormValidators.validateCustomerForm(
            name = "Priya Sharma",
            companyName = "",
            phone = "",
            email = "",
            address = "",
            taxId = ""
        )
        assertTrue("Blank optional contact fields must remain valid", minimalValid.isEmpty())

        val badContacts = FormValidators.validateCustomerForm(
            name = "Priya Sharma",
            companyName = "Apex Interiors",
            phone = "123",
            email = "not-an-email",
            address = "",
            taxId = ""
        )
        assertTrue(badContacts.containsKey("phone"))
        assertTrue(badContacts["phone"]!!.contains("7 and 15 digits"))
        assertTrue(badContacts.containsKey("email"))
        assertTrue(badContacts["email"]!!.contains("user@example.com"))

        val goodContacts = FormValidators.validateCustomerForm(
            name = "Priya Sharma",
            companyName = "Apex Interiors",
            phone = "+91 98765 43210",
            email = "priya@apex.co.in",
            address = "12 MG Road, Bengaluru",
            taxId = "29ABCDE1234F1Z5"
        )
        assertTrue(goodContacts.isEmpty())
    }

    // =========================================================================
    // Product & Line Item Form Validation
    // =========================================================================

    @Test
    fun `product validation checks required fields, numeric rate, and GST bounds`() {
        val errors = FormValidators.validateProductForm(
            name = "",
            unit = "",
            rateText = "abc",
            taxText = "120",
            sku = "",
            description = ""
        )
        assertTrue(errors.containsKey("name"))
        assertTrue(errors.containsKey("unit"))
        assertTrue(errors.containsKey("rate"))
        assertTrue(errors.containsKey("taxPercent"))

        val negativeRate = FormValidators.validateProductForm(
            name = "Italian Marble",
            unit = "sq/ft",
            rateText = "-50",
            taxText = "18",
            sku = "",
            description = ""
        )
        assertTrue(negativeRate.containsKey("rate"))
        assertFalse(negativeRate.containsKey("taxPercent"))

        val validProduct = FormValidators.validateProductForm(
            name = "Italian Marble",
            unit = "sq/ft",
            rateText = "1450.50",
            taxText = "18",
            sku = "HSN-6802",
            description = "Premium polished slabs"
        )
        assertTrue(validProduct.isEmpty())
    }

    @Test
    fun `line item validation rejects zero or negative quantity`() {
        val zeroQty = FormValidators.validateLineItemForm(
            productName = "Modular Wardrobe",
            quantityText = "0",
            unit = "sq/ft",
            rateText = "1800",
            taxText = "18"
        )
        assertTrue(zeroQty.containsKey("quantity"))
        assertTrue(zeroQty["quantity"]!!.contains("greater than", ignoreCase = true))

        val validLine = FormValidators.validateLineItemForm(
            productName = "Modular Wardrobe",
            quantityText = "12.5",
            unit = "sq/ft",
            rateText = "1800",
            taxText = "18"
        )
        assertTrue(validLine.isEmpty())
    }

    // =========================================================================
    // Dependent Fields: Quotation & Invoice Validation
    // =========================================================================

    @Test
    fun `quotation validation rejects discount exceeding subtotal and missing items`() {
        val errors = FormValidators.validateQuotationForm(
            hasCustomer = false,
            quoteNumber = "",
            validUntil = "not-a-date",
            itemsCount = 0,
            discountText = "5000",
            subtotalPlusTax = 2500.0,
            notes = ""
        )
        assertTrue(errors.containsKey("customer"))
        assertTrue(errors.containsKey("quoteNumber"))
        assertTrue(errors.containsKey("validUntil"))
        assertTrue(errors.containsKey("items"))
        assertTrue(errors.containsKey("discount"))

        val validQuote = FormValidators.validateQuotationForm(
            hasCustomer = true,
            quoteNumber = "BQ-2026-001",
            validUntil = "2026-12-31",
            itemsCount = 2,
            discountText = "500",
            subtotalPlusTax = 2500.0,
            notes = "Includes site delivery."
        )
        assertTrue(validQuote.isEmpty())
    }

    @Test
    fun `quotation validation accepts 50 line items and blocks 51`() {
        fun errorsFor(itemsCount: Int) = FormValidators.validateQuotationForm(
            hasCustomer = true,
            quoteNumber = "BQ-2026-001",
            validUntil = "2026-12-31",
            itemsCount = itemsCount,
            discountText = "0",
            subtotalPlusTax = 2500.0,
            notes = ""
        )
        assertTrue(errorsFor(FormValidators.MAX_LINE_ITEMS).isEmpty())
        assertTrue(errorsFor(FormValidators.MAX_LINE_ITEMS + 1).containsKey("items"))
    }

    @Test
    fun `GSTIN warning appears for a value that does not match, and never blocks the form`() {
        assertNull(FormValidators.gstinWarning(""))
        assertNull(FormValidators.gstinWarning("27AABCU9603R1ZM"))
        assertNotNull(FormValidators.gstinWarning("27AABCU9603R1Z"))
        assertTrue(
            FormValidators.validateCustomerForm(
                name = "Priya Sharma",
                companyName = "",
                phone = "",
                email = "",
                address = "",
                taxId = "27AABCU9603R1Z"
            ).isEmpty()
        )
    }

    @Test
    fun `invoice conversion validation requires valid invoice number and date`() {
        val bad = FormValidators.validateInvoiceConversionForm(
            invoiceNumber = " ",
            invoiceDate = "bad-date"
        )
        assertTrue(bad.containsKey("invoiceNumber"))
        assertTrue(bad.containsKey("invoiceDate"))

        val good = FormValidators.validateInvoiceConversionForm(
            invoiceNumber = "INV-2026-001",
            invoiceDate = "03 Dec 2026"
        )
        assertTrue(good.isEmpty())
    }

    // =========================================================================
    // Business Profile & Password Change Validation
    // =========================================================================

    @Test
    fun `business profile validation checks URL, email, phone, and required prefix`() {
        val bad = FormValidators.validateBusinessProfileForm(
            businessName = "Apex Studio",
            tagline = "",
            phone = "invalid-phone",
            email = "bad@",
            address = "",
            taxId = "",
            website = "not a url",
            bankDetails = "",
            quotePrefix = "",
            currencySymbol = ""
        )
        assertTrue(bad.containsKey("phone"))
        assertTrue(bad.containsKey("email"))
        assertTrue(bad.containsKey("website"))
        assertTrue(bad.containsKey("quotePrefix"))
        assertTrue(bad.containsKey("currencySymbol"))

        val good = FormValidators.validateBusinessProfileForm(
            businessName = "Apex Studio",
            tagline = "Design & Build",
            phone = "+91 98200 12345",
            email = "hello@apexstudio.in",
            address = "Mumbai",
            taxId = "27AABCU9603R1ZM",
            website = "https://apexstudio.in",
            bankDetails = "HDFC Bank",
            quotePrefix = "BQ-",
            currencySymbol = "₹"
        )
        assertTrue(good.isEmpty())
    }

    @Test
    fun `password change validation enforces current password, min length, difference, and match`() {
        val missingCurrent = FormValidators.validatePasswordChangeForm(
            hasExistingPassword = true,
            oldPassword = "",
            newPassword = "123",
            confirmPassword = "456"
        )
        assertTrue(missingCurrent.containsKey("oldPassword"))
        assertTrue(missingCurrent.containsKey("newPassword"))
        assertTrue(missingCurrent.containsKey("confirmPassword"))

        val sameAsOld = FormValidators.validatePasswordChangeForm(
            hasExistingPassword = true,
            oldPassword = "secret123",
            newPassword = "secret123",
            confirmPassword = "secret123"
        )
        assertTrue(sameAsOld.containsKey("newPassword"))
        assertTrue(sameAsOld["newPassword"]!!.contains("different", ignoreCase = true))

        val valid = FormValidators.validatePasswordChangeForm(
            hasExistingPassword = true,
            oldPassword = "oldpass",
            newPassword = "newpass99",
            confirmPassword = "newpass99"
        )
        assertTrue(valid.isEmpty())
    }

    @Test
    fun `term validation requires heading and minimum clause length`() {
        val bad = FormValidators.validateTermForm(title = "T", content = "Hi")
        assertTrue(bad.containsKey("title"))
        assertTrue(bad.containsKey("content"))

        val good = FormValidators.validateTermForm(
            title = "Payment Schedule",
            content = "50% advance payment upon order confirmation."
        )
        assertTrue(good.isEmpty())
    }

    // =========================================================================
    // File Upload Validation (Images, Backups, Custom Fonts)
    // =========================================================================

    @Test
    fun `image upload validation rejects unsupported formats and files over 5MB`() {
        val badMime = FormValidators.validateImageUpload("doc.pdf", "application/pdf", 1024L)
        assertFalse(badMime.isValid)
        assertTrue(badMime.errorMessage!!.contains("PNG, JPG, or WEBP"))

        val tooBig = FormValidators.validateImageUpload(
            "banner.png",
            "image/png",
            FormValidators.MAX_IMAGE_FILE_BYTES + 1024L
        )
        assertFalse(tooBig.isValid)
        assertTrue(tooBig.errorMessage!!.contains("5 MB"))

        val ok = FormValidators.validateImageUpload("logo.png", "image/png", 120_000L)
        assertTrue(ok.isValid)
    }

    @Test
    fun `backup file validation accepts json under 10MB and rejects non-json or oversized`() {
        assertFalse(FormValidators.validateBackupFileUpload("data.zip", "application/zip", 1024L).isValid)
        assertFalse(FormValidators.validateBackupFileUpload("backup.json", "application/json", 0L).isValid)
        assertFalse(
            FormValidators.validateBackupFileUpload(
                "backup.json",
                "application/json",
                FormValidators.MAX_BACKUP_FILE_BYTES + 1L
            ).isValid
        )
        assertTrue(FormValidators.validateBackupFileUpload("bizquote_backup.json", "application/json", 4096L).isValid)
    }

    @Test
    fun `font upload validation accepts valid ttf and otf headers and rejects woff, scripts, oversized, and bad magic bytes`() {
        val validTtfHeader = byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x00, 0x10, 0x00, 0x00)
        val validOtfHeader = "OTTO\u0000\u000C\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val fakeScriptHeader = "#!/bin/sh\nrm -rf /".toByteArray(Charsets.US_ASCII)

        assertTrue(FormValidators.validateFontUpload("Brand.ttf", "font/ttf", 64_000L, validTtfHeader).isValid)
        assertTrue(FormValidators.validateFontUpload("Brand.otf", "font/otf", 64_000L, validOtfHeader).isValid)

        val woffRes = FormValidators.validateFontUpload("web.woff2", "font/woff2", 32_000L, validTtfHeader)
        assertFalse(woffRes.isValid)
        assertTrue(woffRes.errorMessage!!.contains(".ttf or .otf"))

        val exeRes = FormValidators.validateFontUpload("evil.exe", "application/octet-stream", 10_000L, fakeScriptHeader)
        assertFalse(exeRes.isValid)

        val spoofedTtf = FormValidators.validateFontUpload("spoofed.ttf", "font/ttf", 10_000L, fakeScriptHeader)
        assertFalse(spoofedTtf.isValid)
        assertTrue(spoofedTtf.errorMessage!!.contains("Invalid font file signature"))

        val tooLarge = FormValidators.validateFontUpload(
            "huge.ttf",
            "font/ttf",
            FormValidators.MAX_FONT_FILE_BYTES + 10L,
            validTtfHeader
        )
        assertFalse(tooLarge.isValid)
        assertTrue(tooLarge.errorMessage!!.contains("5 MB"))
    }

    @Test
    fun `optional auth identifier allows empty and validates email or phone when filled`() {
        assertTrue(FormValidators.validateOptionalAuthIdentifier("").isValid)
        assertTrue(FormValidators.validateOptionalAuthIdentifier("founder@studio.com").isValid)
        assertTrue(FormValidators.validateOptionalAuthIdentifier("+91 98765 43210").isValid)
        assertFalse(FormValidators.validateOptionalAuthIdentifier("bad@domain").isValid)
        assertFalse(FormValidators.validateOptionalAuthIdentifier("123").isValid)
    }

    // =========================================================================
    // Centralized Error Handling
    // =========================================================================

    @Test
    fun `AppErrorHandler maps network, timeout, session, file, and unexpected errors without leaking stack traces`() {
        val offline = AppErrorHandler.mapException(UnknownHostException("firestore.googleapis.com"), "save quotation")
        assertEquals("No internet connection", offline.title)
        assertTrue(offline.canRetry)
        assertFalse(offline.message.contains("UnknownHostException"))

        val timeout = AppErrorHandler.mapException(SocketTimeoutException("Read timed out"), "load data")
        assertEquals("Connection timed out", timeout.title)
        assertTrue(timeout.canRetry)

        val session = AppErrorHandler.mapException(
            IllegalStateException("User must be signed in before accessing Firestore."),
            "save customer"
        )
        assertEquals("Session required", session.title)
        assertFalse(session.canRetry)

        val missingFile = AppErrorHandler.mapException(FileNotFoundException("/data/missing.json"), "import backup")
        assertEquals("File not found", missingFile.title)

        val validation = AppErrorHandler.mapException(
            IllegalArgumentException("Customer name is required. Please enter a value."),
            "save customer"
        )
        assertEquals("Check your input", validation.title)
        assertTrue(validation.message.contains("Customer name is required"))

        val unexpected = AppErrorHandler.mapException(
            RuntimeException("java.lang.NullPointerException at com.example.Internal:42"),
            "export PDF"
        )
        assertEquals("Unable to export PDF", unexpected.title)
        assertFalse("Must not expose raw Java exception class names", unexpected.message.contains("NullPointerException"))
        assertNotNull(unexpected.technicalDetails)
        assertNull(FormValidators.validateHexColor("#0F172A", "Primary").errorMessage)
    }
}
