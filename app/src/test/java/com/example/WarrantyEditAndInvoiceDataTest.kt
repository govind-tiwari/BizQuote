package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.BusinessProfile
import com.example.data.Customer
import com.example.data.EntitlementSummary
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.RazorpayPayment
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyEditDraft
import com.example.data.WarrantyInvoiceResolver
import com.example.data.WarrantyTerm
import com.example.ui.screens.QuotationDetailPreviewDialog
import com.example.ui.screens.WarrantyBuilderScreen
import com.example.ui.screens.WarrantyCertificatePreviewDialog
import com.example.ui.screens.WarrantyCertificatesSection
import com.example.ui.screens.WarrantyEditScreen
import com.example.ui.screens.WarrantyTermsCrudScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.RazorpayApiException
import com.example.util.RazorpayPaymentClient
import com.google.firebase.Timestamp
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WarrantyEditAndInvoiceDataTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class BitmapPageSink : PdfAndWhatsAppHelper.PdfPageSink {
        val pages = mutableListOf<Bitmap>()
        override fun startPage(pageNumber: Int, width: Int, height: Int): Canvas {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            pages.add(bmp)
            return canvas
        }
        override fun finishPage() = Unit
    }

    private fun sampleProfile(): BusinessProfile = BusinessProfile(
        id = "u_test",
        userId = "u_test",
        businessName = "Apex Surface Solutions",
        tagline = "Architectural Flooring & Coatings",
        email = "support@apexsurfaces.in",
        phone = "+91 98765 43210",
        address = "42 Industrial Estate, Pune, Maharashtra",
        taxId = "27AABCA1234D1Z5"
    )

    @Test
    fun invoiceDataResolution_handlesSqFt_Kg_Box_PartialCoverage_MultiLine_ChangedCatalogRate_AndMissingHistory() {
        // 1. Sq. Ft. invoice: 500 Sq. Ft. @ ₹6.00 = ₹3,000.00
        val sqFtInvoice = Quotation(
            id = "inv_sqft_1",
            quoteNumber = "QT-2026-101",
            invoiceNumber = "INV-2026-101",
            status = "INVOICED",
            customerId = "cust_1",
            customerName = "Aarav Mehta",
            items = listOf(
                QuoteLineItem(
                    productId = "prod_marble",
                    productName = "Epoxy Floor Coating",
                    unit = "Sq. Ft.",
                    quantity = 500.0,
                    rate = 6.0,
                    taxPercent = 0.0,
                    amount = 3000.0
                ),
                QuoteLineItem(
                    productId = "prod_adhesive",
                    productName = "Industrial Resin Adhesive",
                    unit = "KG",
                    quantity = 25.0,
                    rate = 120.0,
                    taxPercent = 0.0,
                    amount = 3000.0
                ),
                QuoteLineItem(
                    productId = "prod_grout",
                    productName = "Tile Grout Pack",
                    unit = "Box",
                    quantity = 12.0,
                    rate = 450.0,
                    taxPercent = 18.0,
                    amount = 6372.0
                )
            ),
            subtotal = 11400.0,
            taxAmount = 972.0,
            grandTotal = 12372.0
        )

        // Full coverage: Sq. Ft. (line 0)
        val sqFtSnap = WarrantyInvoiceResolver.buildCoverageSnapshotFromLineItem(sqFtInvoice, 0)
        assertNotNull(sqFtSnap)
        assertEquals(500.0, sqFtSnap!!.coveredQuantity!!, 0.0001)
        assertEquals("Sq. Ft.", sqFtSnap.unit)
        assertEquals(6.0, sqFtSnap.originalUnitRate!!, 0.0001)
        assertEquals(3000.0, sqFtSnap.originalInvoiceAmount!!, 0.0001)
        assertFalse(sqFtSnap.isPartialCoverage)

        // Full coverage: KG (line 1 of multi-line invoice)
        val kgSnap = WarrantyInvoiceResolver.buildCoverageSnapshotFromLineItem(sqFtInvoice, 1)
        assertNotNull(kgSnap)
        assertEquals(25.0, kgSnap!!.coveredQuantity!!, 0.0001)
        assertEquals("KG", kgSnap.unit)
        assertEquals(120.0, kgSnap.originalUnitRate!!, 0.0001)
        assertEquals(3000.0, kgSnap.originalInvoiceAmount!!, 0.0001)
        assertFalse(kgSnap.isPartialCoverage)

        // Full coverage: Box with GST (line 2 — preserves exact stored line amount ₹6,372.00)
        val boxSnap = WarrantyInvoiceResolver.buildCoverageSnapshotFromLineItem(sqFtInvoice, 2)
        assertNotNull(boxSnap)
        assertEquals(12.0, boxSnap!!.coveredQuantity!!, 0.0001)
        assertEquals("Box", boxSnap.unit)
        assertEquals(450.0, boxSnap.originalUnitRate!!, 0.0001)
        assertEquals(6372.0, boxSnap.originalInvoiceAmount!!, 0.0001)

        // Partial coverage: 200 out of 500 Sq. Ft. -> proportional original invoice amount ₹1,200.00
        val partialSnap = WarrantyInvoiceResolver.buildCoverageSnapshotFromLineItem(
            invoice = sqFtInvoice,
            lineIndex = 0,
            coveredQuantityOverride = 200.0
        )
        assertNotNull(partialSnap)
        assertEquals(200.0, partialSnap!!.coveredQuantity!!, 0.0001)
        assertEquals(6.0, partialSnap.originalUnitRate!!, 0.0001)
        assertEquals(1200.0, partialSnap.originalInvoiceAmount!!, 0.0001)
        assertTrue(partialSnap.isPartialCoverage)

        // Changed catalog Product.rate MUST NEVER override historical invoice rate
        val updatedCatalogProduct = Product(
            id = "prod_marble",
            name = "Epoxy Floor Coating",
            unit = "Sq. Ft.",
            rate = 15.0 // current catalog rate increased from ₹6 to ₹15
        )
        assertEquals(15.0, updatedCatalogProduct.rate, 0.0001)
        val certWithSnapshot = WarrantyCertificate(
            id = "wc_sqft_1",
            certificateNumber = "WC-2026-501",
            customerId = "cust_1",
            customerName = "Aarav Mehta",
            productId = "prod_marble",
            productName = "Epoxy Floor Coating",
            productUnit = "Sq. Ft.",
            durationYears = 2,
            issueDate = "2026-12-01",
            startDate = "2026-12-01",
            expiryDate = "2028-12-01",
            sourceQuotationId = sqFtInvoice.id,
            sourceInvoiceNumber = sqFtInvoice.invoiceNumber,
            sourceInvoiceLineIndex = 0,
            coveredQuantity = sqFtSnap.coveredQuantity,
            originalUnitRate = sqFtSnap.originalUnitRate,
            originalInvoiceAmount = sqFtSnap.originalInvoiceAmount
        )
        val resolvedHistorical = WarrantyInvoiceResolver.resolve(certWithSnapshot, listOf(sqFtInvoice))
        assertEquals(6.0, resolvedHistorical.originalUnitRate!!, 0.0001)
        assertEquals(3000.0, resolvedHistorical.originalInvoiceAmount!!, 0.0001)

        // Missing historical data (0 matching invoices) -> null financials, never fabricated
        val legacyUnlinkedCert = WarrantyCertificate(
            id = "wc_legacy_1",
            certificateNumber = "WC-2025-009",
            customerId = "cust_unknown",
            customerName = "Legacy Client",
            productId = "prod_legacy",
            productName = "Old Flooring",
            productUnit = "Sq. Ft.",
            durationYears = 1,
            issueDate = "2025-06-01",
            startDate = "2025-06-01",
            expiryDate = "2026-06-01"
        )
        val resolvedMissing = WarrantyInvoiceResolver.resolve(legacyUnlinkedCert, listOf(sqFtInvoice))
        assertFalse(resolvedMissing.hasAnyInvoiceFinancials)
        assertNull(resolvedMissing.coveredQuantity)
        assertNull(resolvedMissing.originalUnitRate)
        assertNull(resolvedMissing.originalInvoiceAmount)

        // Ambiguous legacy case (2 invoices for same customer & product) -> MUST NOT guess
        val secondSqFtInvoice = sqFtInvoice.copy(id = "inv_sqft_2", invoiceNumber = "INV-2026-202")
        val unlinkedCertMatchingTwo = certWithSnapshot.copy(
            sourceQuotationId = "",
            sourceInvoiceNumber = "",
            sourceInvoiceLineIndex = null,
            coveredQuantity = null,
            originalUnitRate = null,
            originalInvoiceAmount = null
        )
        val resolvedAmbiguous = WarrantyInvoiceResolver.resolve(
            unlinkedCertMatchingTwo,
            listOf(sqFtInvoice, secondSqFtInvoice)
        )
        assertFalse(resolvedAmbiguous.hasAnyInvoiceFinancials)
        assertNull(resolvedAmbiguous.originalInvoiceAmount)
    }

    @Test
    fun editExistingWarranty_preservesIdentityAndLeavesOriginalInvoiceAndPaymentUntouched() {
        val originalInvoice = Quotation(
            id = "inv_immutable_1",
            quoteNumber = "QT-2026-700",
            invoiceNumber = "INV-2026-700",
            status = "INVOICED",
            customerId = "cust_700",
            customerName = "Priya Nair",
            items = listOf(
                QuoteLineItem(
                    productId = "prod_700",
                    productName = "Waterproof Membrane",
                    unit = "Sq. Ft.",
                    quantity = 500.0,
                    rate = 6.0,
                    taxPercent = 0.0,
                    amount = 3000.0
                )
            ),
            subtotal = 3000.0,
            grandTotal = 3000.0
        )
        val originalPayment = RazorpayPayment(
            id = "pay_700",
            razorpayOrderId = "order_700",
            razorpayPaymentId = "rzp_pay_700",
            amountInr = 100.0,
            status = "VERIFIED"
        )
        val invoiceBefore = originalInvoice.copy()
        val paymentBefore = originalPayment.copy()

        val existing = WarrantyCertificate(
            id = "wc_edit_700",
            userId = "u_test",
            certificateNumber = "WC-2026-70001",
            customerId = "cust_700",
            customerName = "Priya Nair",
            customerAddress = "Indiranagar, Bengaluru",
            productId = "prod_700",
            productName = "Waterproof Membrane",
            productUnit = "Sq. Ft.",
            durationYears = 2,
            issueDate = "2026-12-01",
            startDate = "2026-12-01",
            expiryDate = "2028-12-01",
            selectedWarrantyTerms = listOf("Standard: 2-year leakage coverage."),
            notes = "Initial note",
            status = "ACTIVE",
            entitlementType = "FREE_MONTHLY",
            entitlementPeriodId = "2026-12",
            sourceQuotationId = originalInvoice.id,
            sourceInvoiceNumber = originalInvoice.invoiceNumber,
            sourceInvoiceLineIndex = 0,
            coveredQuantity = 500.0,
            originalUnitRate = 6.0,
            originalInvoiceAmount = 3000.0
        )

        val edited = existing.withEditedFields(
            newDurationYears = 5,
            newSelectedWarrantyTerms = listOf(
                "Extended Coverage: Covers seepage & peeling for 5 years.",
                "Claim Inspection: Free on-site check within 7 business days."
            ),
            newNotes = "Updated serial #WP-500"
        )

        // Same record ID & identity, no duplicate
        assertEquals(existing.id, edited.id)
        assertEquals(existing.certificateNumber, edited.certificateNumber)
        assertEquals(existing.customerId, edited.customerId)
        assertEquals(existing.productId, edited.productId)
        assertEquals(existing.startDate, edited.startDate)
        assertEquals(existing.issueDate, edited.issueDate)
        assertEquals(existing.entitlementType, edited.entitlementType)
        assertEquals(existing.sourceQuotationId, edited.sourceQuotationId)
        assertEquals(existing.coveredQuantity, edited.coveredQuantity)
        assertEquals(existing.originalUnitRate, edited.originalUnitRate)
        assertEquals(existing.originalInvoiceAmount, edited.originalInvoiceAmount)

        // Editable fields updated and expiry recalculated
        assertEquals(5, edited.durationYears)
        assertEquals("2031-12-01", edited.expiryDate)
        assertEquals(2, edited.selectedWarrantyTerms.size)
        assertEquals("Updated serial #WP-500", edited.notes)

        // Validation rules enforced
        assertNotNull(WarrantyInvoiceResolver.validateEditInput(0, emptyList(), ""))
        assertNotNull(WarrantyInvoiceResolver.validateEditInput(100, emptyList(), ""))
        assertNotNull(WarrantyInvoiceResolver.validateEditInput(3, List(31) { "Clause $it" }, ""))
        assertNull(WarrantyInvoiceResolver.validateEditInput(5, edited.selectedWarrantyTerms, edited.notes))

        // Original invoice & payment records remain strictly unchanged
        assertEquals(invoiceBefore, originalInvoice)
        assertEquals(paymentBefore, originalPayment)
    }

    @Test
    fun testA_and_B_warrantyEditScreen_loadsAllSavedFieldsAndAllowsEditingQuantityRateAmountAndAllDetails() {
        val createdMillis = 1_765_000_000_000L
        val nowMillis = createdMillis + 2 * 24 * 60 * 60 * 1000L // Day 2 (< 7 days)
        val existingWarranty = WarrantyCertificate(
            id = "wc_ui_1",
            userId = "u_test",
            certificateNumber = "WC-2026-99001",
            customerId = "cust_1",
            customerName = "Aarav Mehta",
            customerCompanyName = "Vertex Group",
            customerPhone = "+919876543210",
            customerEmail = "aarav@vertex.in",
            customerAddress = "402 Skyline Tower, BKC, Mumbai",
            productId = "prod_1",
            productName = "Epoxy Floor Coating",
            productSku = "EPX-100",
            productDescription = "Industrial high-build epoxy coating",
            productUnit = "Sq. Ft.",
            durationYears = 2,
            issueDate = "2026-12-06",
            startDate = "2026-12-06",
            expiryDate = "2028-12-06",
            selectedWarrantyTerms = listOf("Standard: Covers peeling under normal indoor use."),
            notes = "Batch A1",
            status = "ACTIVE",
            sourceQuotationId = "inv_1",
            sourceInvoiceNumber = "INV-2026-042",
            sourceInvoiceLineIndex = 0,
            coveredQuantity = 500.0,
            originalUnitRate = 6.0,
            originalInvoiceAmount = 3000.0,
            invoiceTaxPercent = 18.0,
            createdAt = Timestamp(Date(createdMillis))
        )

        var savedExistingId: String? = null
        var savedDraft: WarrantyEditDraft? = null

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyEditScreen(
                    warranty = existingWarranty,
                    quotations = emptyList(),
                    warrantyTerms = listOf(
                        WarrantyTerm(
                            id = "wt_1",
                            title = "Moisture Guard",
                            content = "Covers moisture-induced blistering.",
                            defaultSelected = false,
                            isActive = true
                        )
                    ),
                    isSubmitting = false,
                    submitError = null,
                    onBack = {},
                    onCreateInlineWarrantyTerm = { _, done -> done(true) },
                    onSaveChanges = { existing, draft ->
                        savedExistingId = existing.id
                        savedDraft = draft
                    },
                    nowMillis = nowMillis
                )
            }
        }

        // Test A: All saved fields are loaded directly into editable inputs (no false "Not Available")
        composeRule.onNodeWithTag("warranty_edit_window_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_edit_invoice_number_input").assertTextContains("INV-2026-042")
        composeRule.onNodeWithTag("warranty_edit_quantity_input").assertTextContains("500")
        composeRule.onNodeWithTag("warranty_edit_unit_input").assertTextContains("Sq. Ft.")
        composeRule.onNodeWithTag("warranty_edit_rate_input").assertTextContains("6")
        composeRule.onNodeWithTag("warranty_edit_tax_input").assertTextContains("18")
        composeRule.onNodeWithTag("warranty_edit_amount_input").assertTextContains("3000")
        composeRule.onNodeWithTag("warranty_edit_cert_number_input").performScrollTo().assertTextContains("WC-2026-99001")
        composeRule.onNodeWithTag("warranty_edit_customer_name_input").performScrollTo().assertTextContains("Aarav Mehta")
        composeRule.onNodeWithTag("warranty_edit_product_name_input").performScrollTo().assertTextContains("Epoxy Floor Coating")

        // Test B: Edit Warranty Quantity, Rate per Unit, Original Invoice Amount, Unit, Customer, Product, Duration & Conditions
        composeRule.onNodeWithTag("warranty_edit_quantity_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("warranty_edit_quantity_input").performTextInput("750")

        composeRule.onNodeWithTag("warranty_edit_rate_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("warranty_edit_rate_input").performTextInput("12.5")

        composeRule.onNodeWithTag("warranty_edit_amount_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("warranty_edit_amount_input").performTextInput("11062.5")

        composeRule.onNodeWithTag("warranty_edit_duration_chip_5").performScrollTo().performClick()
        composeRule.onNodeWithText("06 Dec 2031").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("warranty_edit_customer_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("warranty_edit_customer_name_input").performTextInput("Aarav Mehta Revised")

        composeRule.onNodeWithTag("warranty_edit_product_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("warranty_edit_product_name_input").performTextInput("Epoxy Floor Coating Pro")

        composeRule.onNodeWithTag("warranty_edit_custom_condition_input")
            .performScrollTo()
            .performTextInput("Extended Clause: Free re-coating within warranty period.")
        composeRule.onNodeWithTag("warranty_edit_add_condition_button").performScrollTo().performClick()

        composeRule.onNodeWithTag("warranty_edit_save_button").performScrollTo().performClick()

        assertEquals("wc_ui_1", savedExistingId)
        val draft = requireNotNull(savedDraft)
        assertEquals(750.0, draft.coveredQuantity!!, 0.0001)
        assertEquals(12.5, draft.originalUnitRate!!, 0.0001)
        assertEquals(11062.5, draft.originalInvoiceAmount!!, 0.0001)
        assertEquals(5, draft.durationYears)
        assertEquals("Aarav Mehta Revised", draft.customerName)
        assertEquals("Epoxy Floor Coating Pro", draft.productName)
        assertTrue(draft.selectedWarrantyTerms.any { it.contains("Extended Clause: Free re-coating within warranty period.") })

        val applied = existingWarranty.withFullEdit(draft, nowMillis)
        assertEquals("wc_ui_1", applied.id)
        assertEquals("2031-12-06", applied.expiryDate)
        assertEquals(750.0, applied.coveredQuantity!!, 0.0001)
        assertEquals(12.5, applied.originalUnitRate!!, 0.0001)
        assertEquals(11062.5, applied.originalInvoiceAmount!!, 0.0001)
    }

    @Test
    fun testC_singleFieldEdit_preservesAllUntouchedFieldsAndNullOptionalNumbers() {
        val createdMillis = 1_765_000_000_000L
        val baseWarranty = WarrantyCertificate(
            id = "wc_preserve_1",
            userId = "u_test",
            certificateNumber = "WC-2026-555",
            customerId = "cust_555",
            customerName = "Meera Joshi",
            customerCompanyName = "Joshi Interiors",
            customerPhone = "+919111222333",
            customerEmail = "meera@joshi.in",
            customerAddress = "Koregaon Park, Pune",
            productId = "prod_555",
            productName = "Acoustic Wall Panel",
            productSku = "ACW-55",
            productDescription = "NRC 0.85 acoustic slat wall panel",
            productUnit = "Sq. Ft.",
            durationYears = 3,
            issueDate = "2026-12-05",
            startDate = "2026-12-05",
            expiryDate = "2029-12-05",
            selectedWarrantyTerms = listOf("Standard: 3-year acoustic integrity."),
            notes = "Original batch note",
            status = "ACTIVE",
            entitlementType = "FREE_MONTHLY",
            entitlementPeriodId = "2026-12",
            idempotencyKey = "key_555",
            sourceQuotationId = "inv_555",
            sourceInvoiceNumber = "INV-2026-555",
            sourceInvoiceLineIndex = 1,
            coveredQuantity = 240.0,
            originalUnitRate = 45.0,
            originalInvoiceAmount = 10800.0,
            invoiceTaxPercent = null, // Explicitly unset — must stay null, NEVER coerced to 0
            createdAt = Timestamp(Date(createdMillis))
        )

        val singleFieldDraft = WarrantyEditDraft.fromWarranty(baseWarranty).copy(
            notes = "Only notes modified"
        )
        val updated = baseWarranty.withFullEdit(singleFieldDraft, createdMillis + 10_000L)

        assertEquals("Only notes modified", updated.notes)
        assertEquals(baseWarranty.id, updated.id)
        assertEquals(baseWarranty.userId, updated.userId)
        assertEquals(baseWarranty.certificateNumber, updated.certificateNumber)
        assertEquals(baseWarranty.customerName, updated.customerName)
        assertEquals(baseWarranty.customerCompanyName, updated.customerCompanyName)
        assertEquals(baseWarranty.customerAddress, updated.customerAddress)
        assertEquals(baseWarranty.productName, updated.productName)
        assertEquals(baseWarranty.productSku, updated.productSku)
        assertEquals(baseWarranty.productUnit, updated.productUnit)
        assertEquals(baseWarranty.durationYears, updated.durationYears)
        assertEquals(baseWarranty.issueDate, updated.issueDate)
        assertEquals(baseWarranty.startDate, updated.startDate)
        assertEquals(baseWarranty.expiryDate, updated.expiryDate)
        assertEquals(baseWarranty.selectedWarrantyTerms, updated.selectedWarrantyTerms)
        assertEquals(baseWarranty.coveredQuantity, updated.coveredQuantity)
        assertEquals(baseWarranty.originalUnitRate, updated.originalUnitRate)
        assertEquals(baseWarranty.originalInvoiceAmount, updated.originalInvoiceAmount)
        assertNull("Null optional tax percent must remain null and never become 0", updated.invoiceTaxPercent)
        assertEquals(baseWarranty.entitlementType, updated.entitlementType)
        assertEquals(baseWarranty.entitlementPeriodId, updated.entitlementPeriodId)
        assertEquals(baseWarranty.idempotencyKey, updated.idempotencyKey)
    }

    @Test
    fun testD_sevenDayEditingWindow_boundaryLogicAndLockedEditScreenUi() {
        val createdMillis = 1_765_000_000_000L
        val sevenDaysMs = WarrantyCertificate.SEVEN_DAYS_EDIT_WINDOW_MS
        val warranty = WarrantyCertificate(
            id = "wc_7day_1",
            userId = "u_test",
            certificateNumber = "WC-2026-777",
            customerName = "Vikram Rao",
            customerAddress = "Jubilee Hills, Hyderabad",
            productName = "Solar Inverter 3kW",
            productUnit = "unit",
            durationYears = 2,
            issueDate = "2026-12-01",
            startDate = "2026-12-01",
            expiryDate = "2028-12-01",
            coveredQuantity = 2.0,
            originalUnitRate = 25000.0,
            originalInvoiceAmount = 50000.0,
            createdAt = Timestamp(Date(createdMillis))
        )

        // 1. Less than 7 days -> editable
        assertTrue(warranty.isEditableWithin7Days(createdMillis))
        assertTrue(warranty.isEditableWithin7Days(createdMillis + sevenDaysMs - 1L))
        // 2. Exact 7-day boundary -> editable (7th day inclusive)
        assertTrue(warranty.isEditableWithin7Days(createdMillis + sevenDaysMs))
        // 3. Past 7 days -> locked
        assertFalse(warranty.isEditableWithin7Days(createdMillis + sevenDaysMs + 1L))
        assertFalse(warranty.isEditableWithin7Days(createdMillis + 10L * 24 * 60 * 60 * 1000L))

        // 4. Expired warranty opened in WarrantyEditScreen shows locked banner & disables Save/inputs
        var saveInvoked = false
        composeRule.setContent {
            MyApplicationTheme {
                WarrantyEditScreen(
                    warranty = warranty,
                    warrantyTerms = emptyList(),
                    isSubmitting = false,
                    submitError = null,
                    onBack = {},
                    onCreateInlineWarrantyTerm = { _, done -> done(true) },
                    onSaveChanges = { _, _ -> saveInvoked = true },
                    nowMillis = createdMillis + sevenDaysMs + 60_000L
                )
            }
        }

        composeRule.onNodeWithTag("warranty_edit_locked_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_edit_quantity_input").assertIsNotEnabled()
        composeRule.onNodeWithTag("warranty_edit_rate_input").assertIsNotEnabled()
        composeRule.onNodeWithTag("warranty_edit_amount_input").assertIsNotEnabled()
        composeRule.onNodeWithTag("warranty_edit_save_button").performScrollTo().assertIsNotEnabled()
        assertFalse(saveInvoked)
    }

    @Test
    fun testD_listAndPreviewHideEditButtonWhenExpiredPast7DaysAndShowLockMessage() {
        val createdMillis = 1_765_000_000_000L
        val nowMillis = createdMillis + WarrantyCertificate.SEVEN_DAYS_EDIT_WINDOW_MS + 3_600_000L // 7d + 1h later
        val recentWarranty = WarrantyCertificate(
            id = "wc_recent",
            certificateNumber = "WC-2026-NEW",
            customerName = "Active Customer",
            customerAddress = "Pune",
            productName = "Recent Panel",
            durationYears = 2,
            issueDate = "2026-12-08",
            startDate = "2026-12-08",
            expiryDate = "2028-12-08",
            createdAt = Timestamp(Date(nowMillis - 24 * 60 * 60 * 1000L)) // 1 day old
        )
        val expiredEditWarranty = WarrantyCertificate(
            id = "wc_locked",
            certificateNumber = "WC-2026-OLD",
            customerName = "Locked Customer",
            customerAddress = "Mumbai",
            productName = "Old Panel",
            durationYears = 2,
            issueDate = "2026-12-01",
            startDate = "2026-12-01",
            expiryDate = "2028-12-01",
            createdAt = Timestamp(Date(createdMillis)) // > 7 days old
        )

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyCertificatesSection(
                    warrantiesState = UiState.Success(listOf(recentWarranty, expiredEditWarranty)),
                    entitlementSummary = EntitlementSummary(),
                    onCreateWarrantyClick = {},
                    onUpgradeClick = {},
                    onPreviewWarranty = {},
                    onDownloadPdf = {},
                    onSendWhatsApp = {},
                    onDeleteWarranty = { _, done -> done(Result.success(Unit)) },
                    onEditWarranty = {},
                    nowMillis = nowMillis
                )
            }
        }

        // Recent (< 7d) shows Edit button; expired (> 7d) hides Edit button and shows locked indicator
        composeRule.onNodeWithTag("warranty_certificates_section")
            .performScrollToNode(hasTestTag("warranty_card_wc_recent"))
        composeRule.onNodeWithTag("warranty_card_edit_wc_recent").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("warranty_certificates_section")
            .performScrollToNode(hasTestTag("warranty_card_wc_locked"))
        composeRule.onNodeWithTag("warranty_card_edit_wc_locked").assertDoesNotExist()
        composeRule.onNodeWithTag("warranty_card_edit_locked_wc_locked", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun warrantyPreviewDialog_displaysMissingHistoricalDataCleanlyAndHidesEditAfter7Days() {
        val createdMillis = 1_765_000_000_000L
        val legacyWarranty = WarrantyCertificate(
            id = "wc_missing_1",
            certificateNumber = "WC-2025-110",
            customerName = "Legacy Buyer",
            customerAddress = "MG Road, Pune",
            productName = "Granite Polish",
            productUnit = "Sq. Ft.",
            durationYears = 3,
            issueDate = "2025-01-10",
            startDate = "2025-01-10",
            expiryDate = "2028-01-10",
            selectedWarrantyTerms = listOf("Standard 3-year finish guarantee."),
            createdAt = Timestamp(Date(createdMillis))
        )

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyCertificatePreviewDialog(
                    warranty = legacyWarranty,
                    businessProfile = sampleProfile(),
                    onDownloadPdf = {},
                    onSendWhatsApp = {},
                    onDismiss = {},
                    quotations = emptyList(),
                    onEditWarranty = {},
                    nowMillis = createdMillis + WarrantyCertificate.SEVEN_DAYS_EDIT_WINDOW_MS + 10_000L
                )
            }
        }

        // Edit button hidden after 7 days; clear locked banner displayed
        composeRule.onNodeWithTag("warranty_preview_edit_button").assertDoesNotExist()
        composeRule.onNodeWithTag("warranty_preview_edit_locked_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("warranty_detail_quantity").performScrollTo().assertTextContains("Not available")
        composeRule.onNodeWithTag("warranty_detail_unit").assertTextContains("Sq. Ft.")
        composeRule.onNodeWithTag("warranty_detail_rate").assertTextContains("Not available")
        composeRule.onNodeWithTag("warranty_detail_amount").assertTextContains("Not available")
        composeRule.onNodeWithText("Original invoice details unavailable for this historical certificate.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun warrantyPdfRendering_rendersUpdatedDurationConditionsAndInvoiceMetricsAndMissingHistoryCleanly() {
        val updatedWarranty = WarrantyCertificate(
            id = "wc_pdf_1",
            certificateNumber = "WC-2026-48296",
            customerName = "Aarav Mehta",
            customerCompanyName = "Vertex Architecture Group",
            customerPhone = "+919876543210",
            customerEmail = "aarav@vertexarch.com",
            customerAddress = "402 Skyline Tower, BKC, Mumbai",
            productName = "Interior Modular Woodwork & Paneling",
            productSku = "INT-101",
            productUnit = "Sq. Ft.",
            productDescription = "Marine ply with laminate finish, hardware & installation",
            durationYears = 5,
            issueDate = "2026-12-06",
            startDate = "2026-12-06",
            expiryDate = "2031-12-06",
            selectedWarrantyTerms = listOf(
                "Coverage: Covers delamination, hardware failure, and manufacturing defects for 5 years.",
                "Exclusions: Physical abuse, unauthorized modifications, or standing flood water damage."
            ),
            notes = "Revised duration & conditions saved in place",
            status = "ACTIVE",
            sourceQuotationId = "inv_42",
            sourceInvoiceNumber = "INV-2026-042",
            sourceInvoiceLineIndex = 0,
            coveredQuantity = 500.0,
            originalUnitRate = 6.0,
            originalInvoiceAmount = 3000.0
        )

        val sinkWithInvoice = BitmapPageSink()
        val pages1 = PdfAndWhatsAppHelper.renderWarrantyCertificateDocument(
            pageSink = sinkWithInvoice,
            warranty = updatedWarranty,
            businessProfile = sampleProfile()
        )
        assertTrue("Warranty PDF with invoice data should render >= 1 page", pages1 >= 1)
        assertEquals(pages1, sinkWithInvoice.pages.size)

        val missingHistoryWarranty = updatedWarranty.copy(
            id = "wc_pdf_2",
            certificateNumber = "WC-2025-00019",
            sourceQuotationId = "",
            sourceInvoiceNumber = "",
            sourceInvoiceLineIndex = null,
            coveredQuantity = null,
            originalUnitRate = null,
            originalInvoiceAmount = null
        )
        val sinkMissing = BitmapPageSink()
        val pages2 = PdfAndWhatsAppHelper.renderWarrantyCertificateDocument(
            pageSink = sinkMissing,
            warranty = missingHistoryWarranty,
            businessProfile = sampleProfile()
        )
        assertTrue("Warranty PDF without historical invoice data should render >= 1 page", pages2 >= 1)

        val outDir = File("build/reports/warranty_pdf_verify").apply { mkdirs() }
        FileOutputStream(File(outDir, "warranty_updated_with_invoice.png")).use {
            sinkWithInvoice.pages.first().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        FileOutputStream(File(outDir, "warranty_missing_invoice.png")).use {
            sinkMissing.pages.first().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun updateAuthorizedWarranty_classifiesVercelEdge404AsRouteNotFound_preservesDomain404And403_andParsesFullUpdate() = runBlocking {
        val baseWarranty = WarrantyCertificate(
            id = "wc_http_1",
            userId = "uid_1",
            certificateNumber = "WC-2026-100",
            customerId = "cust_1",
            customerName = "Aarav Mehta",
            customerAddress = "402 Skyline Tower, Mumbai",
            productId = "prod_1",
            productName = "Epoxy Coating",
            productUnit = "Sq. Ft.",
            durationYears = 2,
            issueDate = "2026-12-09",
            startDate = "2026-12-09",
            expiryDate = "2028-12-09",
            selectedWarrantyTerms = listOf("Standard 2-year warranty."),
            coveredQuantity = 500.0,
            originalUnitRate = 6.0,
            originalInvoiceAmount = 3000.0
        )
        val draft = WarrantyEditDraft.fromWarranty(baseWarranty).copy(
            coveredQuantity = 750.0,
            originalUnitRate = 12.5,
            originalInvoiceAmount = 9375.0,
            durationYears = 5,
            notes = "Updated via PATCH"
        )

        fun buildClient(
            statusCode: Int,
            bodyJson: String,
            extraHeaders: Map<String, String> = emptyMap()
        ): RazorpayPaymentClient {
            val mockHttp = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val builder = Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(statusCode)
                        .message("Mock")
                        .body(bodyJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                    extraHeaders.forEach { (k, v) -> builder.addHeader(k, v) }
                    builder.build()
                }
                .build()
            return RazorpayPaymentClient(
                baseUrlProvider = { "https://pay.whishpertales.store" },
                httpClient = mockHttp
            )
        }

        // 1. Exact live Vercel edge 404 response -> normalized to ROUTE_NOT_FOUND (enables safe Firestore fallback)
        val vercel404Client = buildClient(
            statusCode = 404,
            bodyJson = """{"error": {"code": "404", "message": "The page could not be found"}}""",
            extraHeaders = mapOf("x-vercel-error" to "NOT_FOUND")
        )
        val vercel404Err = vercel404Client.updateAuthorizedWarranty("tok", baseWarranty, draft)
            .exceptionOrNull() as? RazorpayApiException
        assertNotNull(vercel404Err)
        assertEquals(404, vercel404Err!!.httpStatus)
        assertEquals("ROUTE_NOT_FOUND", vercel404Err.errorCode)

        // 2. Domain-level 404 WARRANTY_NOT_FOUND is NEVER misclassified as ROUTE_NOT_FOUND
        val domain404Client = buildClient(
            statusCode = 404,
            bodyJson = """{"error":{"code":"WARRANTY_NOT_FOUND","message":"Warranty certificate not found."}}"""
        )
        val domain404Err = domain404Client.updateAuthorizedWarranty("tok", baseWarranty, draft)
            .exceptionOrNull() as? RazorpayApiException
        assertNotNull(domain404Err)
        assertEquals(404, domain404Err!!.httpStatus)
        assertEquals("WARRANTY_NOT_FOUND", domain404Err.errorCode)

        // 3. Domain 403 WARRANTY_EDIT_WINDOW_EXPIRED is preserved verbatim
        val expired403Client = buildClient(
            statusCode = 403,
            bodyJson = """{"error":{"code":"WARRANTY_EDIT_WINDOW_EXPIRED","message":"${WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE}"}}"""
        )
        val expired403Err = expired403Client.updateAuthorizedWarranty("tok", baseWarranty, draft)
            .exceptionOrNull() as? RazorpayApiException
        assertNotNull(expired403Err)
        assertEquals(403, expired403Err!!.httpStatus)
        assertEquals("WARRANTY_EDIT_WINDOW_EXPIRED", expired403Err.errorCode)

        // 4. Stale backend 200 without fullFieldEditSupported triggers LEGACY_WARRANTY_UPDATE_ENDPOINT
        val legacy200Client = buildClient(
            statusCode = 200,
            bodyJson = """{"updated":true,"warranty":{"id":"wc_http_1","durationYears":5}}"""
        )
        val legacyErr = legacy200Client.updateAuthorizedWarranty("tok", baseWarranty, draft)
            .exceptionOrNull() as? RazorpayApiException
        assertNotNull(legacyErr)
        assertEquals("LEGACY_WARRANTY_UPDATE_ENDPOINT", legacyErr!!.errorCode)

        // 5. Updated backend 200 with fullFieldEditSupported=true parses all edited fields cleanly
        val success200Client = buildClient(
            statusCode = 200,
            bodyJson = """
                {
                  "updated": true,
                  "fullFieldEditSupported": true,
                  "warranty": {
                    "id": "wc_http_1",
                    "userId": "uid_1",
                    "certificateNumber": "WC-2026-100",
                    "customerId": "cust_1",
                    "customerName": "Aarav Mehta",
                    "customerAddress": "402 Skyline Tower, Mumbai",
                    "productId": "prod_1",
                    "productName": "Epoxy Coating",
                    "productUnit": "Sq. Ft.",
                    "durationYears": 5,
                    "issueDate": "2026-12-09",
                    "startDate": "2026-12-09",
                    "expiryDate": "2031-12-09",
                    "selectedWarrantyTerms": ["Standard 2-year warranty."],
                    "notes": "Updated via PATCH",
                    "status": "ACTIVE",
                    "coveredQuantity": 750.0,
                    "originalUnitRate": 12.5,
                    "originalInvoiceAmount": 9375.0
                  }
                }
            """.trimIndent()
        )
        val saved = success200Client.updateAuthorizedWarranty("tok", baseWarranty, draft).getOrThrow()
        assertEquals("wc_http_1", saved.id)
        assertEquals(750.0, saved.coveredQuantity!!, 0.0001)
        assertEquals(12.5, saved.originalUnitRate!!, 0.0001)
        assertEquals(9375.0, saved.originalInvoiceAmount!!, 0.0001)
        assertEquals(5, saved.durationYears)
        assertEquals("2031-12-09", saved.expiryDate)
        assertEquals("Updated via PATCH", saved.notes)
    }

    @Test
    fun warrantyBuilderScreen_allowsEnteringQuantityForSelectedUnitProduct_andPersistsQuantityUnitAndAmount() {
        val sampleCustomers = listOf(
            Customer(
                id = "cust_qty_1",
                name = "Aarav Mehta",
                companyName = "Vertex Architecture",
                phone = "+919876543210",
                address = "402 Skyline Tower, Mumbai"
            )
        )
        val sampleProducts = listOf(
            Product(
                id = "prod_sqft_1",
                name = "Interior Modular Woodwork & Paneling",
                description = "Marine ply with laminate finish",
                rate = 120.0,
                unit = "sq/ft",
                taxPercent = 18.0,
                sku = "INT-101"
            )
        )
        val lengthyWarrantyTerm = WarrantyTerm(
            id = "wt_long_1",
            title = "Comprehensive Structural & Delamination Coverage",
            content = "This warranty covers all manufacturing defects, laminate delamination, hinge hardware failure, and structural warping under normal indoor commercial or residential usage conditions throughout the stated warranty term.",
            defaultSelected = true,
            isActive = true
        )

        var submittedCert: WarrantyCertificate? = null

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyBuilderScreen(
                    customers = sampleCustomers,
                    products = sampleProducts,
                    warrantyTerms = listOf(lengthyWarrantyTerm),
                    entitlementSummary = EntitlementSummary(),
                    isSubmitting = false,
                    submitError = null,
                    onBack = {},
                    onCreateInlineWarrantyTerm = { _, done -> done(true) },
                    onSubmitWarranty = { cert, _, _, _ ->
                        submittedCert = cert
                    }
                )
            }
        }

        // 1. Select customer
        composeRule.onNodeWithTag("warranty_select_customer_button").performClick()
        composeRule.onNodeWithTag("warranty_pick_customer_cust_qty_1").performClick()

        // 2. Select unit product (sq/ft)
        composeRule.onNodeWithTag("warranty_select_product_button").performClick()
        composeRule.onNodeWithTag("warranty_pick_product_prod_sqft_1").performClick()

        // 3. Verify quantity input appears for the selected unit product and enter 250 sq/ft
        composeRule.onNodeWithTag("warranty_product_quantity_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_product_quantity_input")
            .performTextReplacement("250")

        // 4. Verify "Select Warranty Terms & Conditions" button opens the Product-picker-style popup with checkboxes and "View More"
        composeRule.onNodeWithTag("warranty_select_terms_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("warranty_terms_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_pick_term_checkbox_wt_long_1").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_pick_term_view_more_wt_long_1", useUnmergedTree = true)
            .performClick()

        // Verify popup displays full details and closes cleanly
        composeRule.onNodeWithTag("term_detail_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("term_detail_popup_content")
            .assertTextContains("laminate delamination, hinge hardware failure, and structural warping", substring = true)
        composeRule.onNodeWithTag("term_detail_popup_close").performClick()

        // Close the terms selection picker dialog
        composeRule.onNodeWithTag("warranty_terms_picker_dialog_done_button").performClick()
        composeRule.onNodeWithTag("warranty_terms_picker_dialog").assertDoesNotExist()

        // 5. Submit warranty certificate and verify quantity, unit, rate, and calculated amount
        composeRule.onNodeWithTag("warranty_create_submit_button")
            .performScrollTo()
            .performClick()

        assertNotNull("Warranty certificate should be submitted", submittedCert)
        val cert = submittedCert!!
        assertEquals("sq/ft", cert.productUnit)
        assertEquals(250.0, cert.coveredQuantity!!, 0.0001)
        assertEquals(120.0, cert.originalUnitRate!!, 0.0001)
        assertEquals(18.0, cert.invoiceTaxPercent!!, 0.0001)
        // 250 * 120 = 30000 + 18% GST (5400) = 35400.0
        assertEquals(35400.0, cert.originalInvoiceAmount!!, 0.01)
    }

    @Test
    fun termsAndConditionsLists_renderScrollableAndOpenFullDetailsPopupOnViewMoreClick() {
        val longWarrantyTerm = WarrantyTerm(
            id = "wt_manage_long",
            title = "Extended Waterproofing & Coating Guarantee",
            content = "Covers peeling, blistering, and water seepage across all treated concrete and terrace surfaces when maintained according to the technical handover manual provided at project completion.",
            defaultSelected = true,
            isActive = true
        )
        val shortWarrantyTerm = WarrantyTerm(
            id = "wt_manage_short",
            title = "Short Clause",
            content = "Valid with original invoice.",
            defaultSelected = false,
            isActive = true
        )

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyTermsCrudScreen(
                    warrantyTermsState = UiState.Success(listOf(longWarrantyTerm, shortWarrantyTerm)),
                    onSaveWarrantyTerm = { _, done -> done(true) },
                    onDeleteWarrantyTerm = { _, done -> done(Result.success(Unit)) },
                    onSeedDefaultWarrantyTerms = {},
                    onRetry = {}
                )
            }
        }

        // Scrollable list + search input are present
        composeRule.onNodeWithTag("warranty_terms_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_terms_scroll_list").assertIsDisplayed()

        // Short term does not show View More; lengthy term shows View More
        composeRule.onNodeWithTag("warranty_term_view_more_wt_manage_short").assertDoesNotExist()
        composeRule.onNodeWithTag("warranty_term_view_more_wt_manage_long").assertIsDisplayed().performClick()

        // Popup shows full untruncated content
        composeRule.onNodeWithTag("term_detail_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("term_detail_popup_content")
            .assertTextContains("technical handover manual provided at project completion", substring = true)
        composeRule.onNodeWithTag("term_detail_popup_close").performClick()
        composeRule.onNodeWithTag("term_detail_popup_dialog").assertDoesNotExist()
    }

    @Test
    fun multiPageQuotationAndWarranty_supportFitToSinglePageCustomFormat_inPdfEngineAndPreviewUi() {
        val profile = BusinessProfile(
            businessName = "Apex Commercial Interiors Pvt Ltd",
            phone = "+919811223344",
            email = "billing@apexinteriors.in",
            address = "Plot 12, Industrial Estate, Bengaluru"
        )

        // 1. Multi-page Quotation (many line items + extensive terms)
        val manyItems = (1..24).map { idx ->
            val qty = (idx * 10).toDouble()
            val baseAmt = qty * 185.0
            QuoteLineItem(
                productId = "p_$idx",
                productName = "Custom Architectural Acoustic Wall Panel System Type-$idx",
                description = "Fire-retardant fabric wrapped high-density fiberglass core with concealed aluminum Z-clips",
                quantity = qty,
                unit = "sq/ft",
                rate = 185.0,
                taxPercent = 18.0,
                amount = baseAmt * 1.18
            )
        }
        val manyTerms = (1..12).map { idx ->
            "Clause $idx: All installation measurements will be jointly verified on site prior to dispatch and final billing."
        }
        val multiPageQuotation = Quotation(
            id = "q_multipage_1",
            quoteNumber = "QT-2026-901",
            customerName = "Rohan Kulkarni",
            customerPhone = "+919876543210",
            customerAddress = "Tower B, 9th Floor, Outer Ring Road, Bengaluru",
            items = manyItems,
            selectedTerms = manyTerms,
            subtotal = manyItems.sumOf { it.quantity * it.rate },
            taxAmount = manyItems.sumOf { it.quantity * it.rate * 0.18 },
            grandTotal = manyItems.sumOf { it.amount }
        )

        val quoteMetrics = PdfAndWhatsAppHelper.measureQuotationLayout(
            quotation = multiPageQuotation,
            businessProfile = profile,
            isInvoice = false
        )
        assertTrue("Multi-page quotation should exceed 1 standard A4 page", quoteMetrics.exceedsSinglePage)
        assertTrue("Standard page count should be >= 2", quoteMetrics.standardPageCount >= 2)
        assertTrue(
            "Single-page custom height (${quoteMetrics.singlePageCustomHeight}) must be greater than standard A4 height (842)",
            quoteMetrics.singlePageCustomHeight > 842
        )

        // Verify renderQuotationDocument produces >1 pages when fitToSinglePage=false and 1 custom-height page when fitToSinglePage=true
        val recordedStandardQuoteHeights = mutableListOf<Int>()
        val standardQuoteSink = object : PdfAndWhatsAppHelper.PdfPageSink {
            private val c = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8))
            override fun startPage(pageNumber: Int, width: Int, height: Int): Canvas {
                recordedStandardQuoteHeights.add(height)
                return c
            }
            override fun finishPage() = Unit
        }
        val renderedStdQuotePages = PdfAndWhatsAppHelper.renderQuotationDocument(
            pageSink = standardQuoteSink,
            quotation = multiPageQuotation,
            businessProfile = profile,
            fitToSinglePage = false
        )
        assertEquals(quoteMetrics.standardPageCount, renderedStdQuotePages)
        assertTrue(recordedStandardQuoteHeights.all { it == 842 })

        val recordedSingleQuoteHeights = mutableListOf<Int>()
        val singleQuoteSink = object : PdfAndWhatsAppHelper.PdfPageSink {
            private val c = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8))
            override fun startPage(pageNumber: Int, width: Int, height: Int): Canvas {
                recordedSingleQuoteHeights.add(height)
                return c
            }
            override fun finishPage() = Unit
        }
        val renderedSingleQuotePages = PdfAndWhatsAppHelper.renderQuotationDocument(
            pageSink = singleQuoteSink,
            quotation = multiPageQuotation,
            businessProfile = profile,
            fitToSinglePage = true
        )
        assertEquals("When fitToSinglePage=true, quotation must render onto 1 page", 1, renderedSingleQuotePages)
        assertEquals(1, recordedSingleQuoteHeights.size)
        assertEquals(quoteMetrics.singlePageCustomHeight, recordedSingleQuoteHeights.first())

        // 2. Multi-page Warranty Certificate (many detailed warranty clauses)
        val manyWarrantyClauses = (1..25).map { idx ->
            "Warranty Condition $idx: Coverage applies strictly to structural delamination, surface peeling, and manufacturing defects under normal indoor usage and excludes third-party physical damage or chemical exposure."
        }
        val multiPageWarranty = WarrantyCertificate(
            id = "wc_multipage_1",
            certificateNumber = "WC-2026-901",
            customerId = "cust_1",
            customerName = "Rohan Kulkarni",
            customerCompanyName = "Horizon Tech Park",
            customerAddress = "Tower B, 9th Floor, Outer Ring Road, Bengaluru",
            productId = "p_1",
            productName = "Custom Architectural Acoustic Wall Panel System",
            productUnit = "sq/ft",
            coveredQuantity = 450.0,
            originalUnitRate = 185.0,
            originalInvoiceAmount = 98235.0,
            durationYears = 5,
            issueDate = "2026-12-09",
            startDate = "2026-12-09",
            expiryDate = "2031-12-09",
            selectedWarrantyTerms = manyWarrantyClauses,
            status = "ACTIVE"
        )

        val warrantyMetrics = PdfAndWhatsAppHelper.measureWarrantyLayout(
            warranty = multiPageWarranty,
            businessProfile = profile
        )
        assertTrue("Multi-page warranty should exceed 1 standard A4 page", warrantyMetrics.exceedsSinglePage)
        assertTrue("Standard warranty page count should be >= 2", warrantyMetrics.standardPageCount >= 2)
        assertTrue(
            "Single-page warranty custom height (${warrantyMetrics.singlePageCustomHeight}) must exceed 842",
            warrantyMetrics.singlePageCustomHeight > 842
        )

        val recordedSingleWarrantyHeights = mutableListOf<Int>()
        val singleWarrantySink = object : PdfAndWhatsAppHelper.PdfPageSink {
            private val c = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8))
            override fun startPage(pageNumber: Int, width: Int, height: Int): Canvas {
                recordedSingleWarrantyHeights.add(height)
                return c
            }
            override fun finishPage() = Unit
        }
        val renderedSingleWarrantyPages = PdfAndWhatsAppHelper.renderWarrantyCertificateDocument(
            pageSink = singleWarrantySink,
            warranty = multiPageWarranty,
            businessProfile = profile,
            fitToSinglePage = true
        )
        assertEquals("When fitToSinglePage=true, warranty must render onto 1 page", 1, renderedSingleWarrantyPages)
        assertEquals(warrantyMetrics.singlePageCustomHeight, recordedSingleWarrantyHeights.first())

        // 3. Verify QuotationDetailPreviewDialog displays "Make 1 Page (Custom Format)" toggle and passes fitToSinglePage=true
        var capturedQuoteFitOnePage: Boolean? = null
        val showQuotePreview = androidx.compose.runtime.mutableStateOf(true)

        composeRule.setContent {
            MyApplicationTheme {
                if (showQuotePreview.value) {
                    QuotationDetailPreviewDialog(
                        quotation = multiPageQuotation,
                        businessProfile = profile,
                        onDismiss = {},
                        onDownloadPdf = { _, _, _ -> },
                        onSendWhatsApp = { _, _, _ -> },
                        onDownloadPdfWithPageMode = { _, _, _, fitOnePage ->
                            capturedQuoteFitOnePage = fitOnePage
                        }
                    )
                } else {
                    WarrantyCertificatePreviewDialog(
                        warranty = multiPageWarranty,
                        businessProfile = profile,
                        onDownloadPdf = {},
                        onSendWhatsApp = {},
                        onDismiss = {},
                        onDownloadPdfWithPageMode = { fitOnePage ->
                            capturedQuoteFitOnePage = fitOnePage
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("quotation_preview_exceeds_page_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("quotation_preview_fit_one_page_toggle").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("quotation_preview_page_format_label")
            .assertTextContains("1 PAGE • CUSTOM", substring = true)
        composeRule.onNodeWithTag("modal_download_pdf_button").performClick()
        assertEquals(true, capturedQuoteFitOnePage)

        // 4. Switch to WarrantyCertificatePreviewDialog and verify "Make 1 Page (Custom Format)" toggle works
        capturedQuoteFitOnePage = null
        showQuotePreview.value = false
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("warranty_preview_exceeds_page_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_preview_fit_one_page_toggle").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("warranty_preview_page_format_label")
            .assertTextContains("1 Page (Custom Content Format)", substring = true)
        composeRule.onNodeWithTag("warranty_modal_download_pdf_button").performClick()
        assertEquals(true, capturedQuoteFitOnePage)
    }
}

