package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.unit.dp
import com.example.data.BusinessProfile
import com.example.data.EntitlementSummary
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.RazorpayPayment
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.ui.screens.QuotationDetailPreviewDialog
import com.example.ui.screens.QuotationsDashboardScreen
import com.example.ui.screens.RazorpayCheckoutUiState
import com.example.ui.screens.RazorpayPlansAndCheckoutDialog
import com.example.ui.screens.WarrantyCertificatesSection
import com.example.ui.screens.WarrantyTermsCrudScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AnalyticsEvent
import com.example.util.ProductAnalytics
import com.example.util.RazorpayPaymentClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProductUxAndFixesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        ProductAnalytics.clearForTests()
    }

    @After
    fun tearDown() {
        ProductAnalytics.clearForTests()
    }

    /**
     * Screenshot 1 Regression Test:
     * Empty state in WarrantyTermsCrudScreen must render Create Clause and Load Standard Templates
     * as full-width stacked buttons so "Create Clause" is never crushed into vertical 2-letter lines.
     */
    @Test
    fun warrantyTermsEmptyState_buttonsStackFullWidthWithoutHorizontalCrushing() {
        var seedTapped = false
        composeRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 740.dp)) {
                    WarrantyTermsCrudScreen(
                        warrantyTermsState = UiState.Success(emptyList()),
                        onSaveWarrantyTerm = { _, done -> done(true) },
                        onDeleteWarrantyTerm = { _, done -> done(Result.success(Unit)) },
                        onSeedDefaultWarrantyTerms = { seedTapped = true }
                    )
                }
            }
        }

        val createBtn = composeRule.onNodeWithTag("empty_create_warranty_term_button")
        val seedBtn = composeRule.onNodeWithTag("seed_warranty_terms_button")

        createBtn.assertIsDisplayed()
        seedBtn.assertIsDisplayed()

        val createBounds = createBtn.getUnclippedBoundsInRoot()
        val seedBounds = seedBtn.getUnclippedBoundsInRoot()
        val createWidth = createBounds.right - createBounds.left
        val seedWidth = seedBounds.right - seedBounds.left

        assertTrue("Create Clause button should be full-width (>= 220dp), was $createWidth", createWidth >= 220.dp)
        assertTrue("Load Standard Templates button should be full-width (>= 220dp), was $seedWidth", seedWidth >= 220.dp)
        assertTrue(
            "Create Clause button should stack above Load Standard Templates (createBottom=${createBounds.bottom}, seedTop=${seedBounds.top})",
            createBounds.bottom <= seedBounds.top
        )

        seedBtn.performClick()
        assertTrue("Load Standard Templates callback should fire", seedTapped)
    }

    /**
     * Screenshot 2 Regression Test:
     * QuotationDetailPreviewDialog on a standard 360dp phone viewport must render
     * Download PDF and WhatsApp side-by-side cleanly without clipping off the bottom edge.
     */
    @Test
    fun quotationPreviewDialog_standard360dpPhone_rendersSideBySideBottomActionsUnclipped() {
        var downloadTriggered = false
        var whatsappTriggered = false
        val quote = Quotation(
            id = "q_preview_1",
            quoteNumber = "QT-2026-004",
            customerName = "Elena Rostova",
            items = listOf(
                QuoteLineItem(
                    productName = "Structural Steel Fabrication",
                    quantity = 1.0,
                    unit = "kg",
                    rate = 125.0,
                    taxPercent = 18.0
                )
            ),
            subtotal = 125.0,
            taxAmount = 22.5,
            grandTotal = 147.5
        )
        val profile = BusinessProfile(businessName = "Shashwat Steel Works")

        composeRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 740.dp)) {
                    QuotationDetailPreviewDialog(
                        quotation = quote,
                        businessProfile = profile,
                        onDismiss = {},
                        onDownloadPdf = { _, _, _ -> downloadTriggered = true },
                        onSendWhatsApp = { _, _, _ -> whatsappTriggered = true }
                    )
                }
            }
        }

        val pdfNode = composeRule.onNodeWithTag("modal_download_pdf_button")
        val waNode = composeRule.onNodeWithTag("modal_send_whatsapp_button")

        pdfNode.assertIsDisplayed()
        waNode.assertIsDisplayed()

        val pdfBounds = pdfNode.getUnclippedBoundsInRoot()
        val waBounds = waNode.getUnclippedBoundsInRoot()

        assertTrue("PDF button height must meet >= 48dp touch target, was ${pdfBounds.bottom - pdfBounds.top}", (pdfBounds.bottom - pdfBounds.top) >= 48.dp)
        assertTrue("WhatsApp button height must meet >= 48dp touch target, was ${waBounds.bottom - waBounds.top}", (waBounds.bottom - waBounds.top) >= 48.dp)
        assertTrue("Buttons should be side-by-side on 360dp width (pdfRight=${pdfBounds.right}, waLeft=${waBounds.left})", pdfBounds.right <= waBounds.left)

        pdfNode.performClick()
        waNode.performClick()
        assertTrue(downloadTriggered)
        assertTrue(whatsappTriggered)
    }

    /**
     * Verified UX Fix Test:
     * WarrantyCertificatesSection must use a scrollable LazyColumn so large lists can be scrolled cleanly.
     */
    @Test
    fun warrantyCertificatesSection_scrollableLazyColumn_reachesLastItem() {
        val warranties = (1..8).map { i ->
            WarrantyCertificate(
                id = "w$i",
                certificateNumber = "WC-2026-00$i",
                customerName = "Customer $i",
                productName = "Inverter Battery Pack $i",
                durationYears = 2,
                startDate = "2026-06-01",
                expiryDate = "2028-06-01"
            )
        }

        composeRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    WarrantyCertificatesSection(
                        warrantiesState = UiState.Success(warranties),
                        entitlementSummary = EntitlementSummary(isPremiumActive = true, canCreateWarranty = true),
                        onCreateWarrantyClick = {},
                        onUpgradeClick = {},
                        onPreviewWarranty = {},
                        onDownloadPdf = {},
                        onSendWhatsApp = {},
                        onDeleteWarranty = { _, done -> done(Result.success(Unit)) }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("warranty_certificates_section")
            .performScrollToNode(hasTestTag("warranty_card_w8"))
        composeRule.onNodeWithTag("warranty_card_w8").assertIsDisplayed()
    }

    /**
     * Ethical Pricing Clarity + Peak-End Confirmation + Analytics Funnel Test:
     * Verifies transparent comparison card, untruncated history, plan-selection analytics, and Continue CTA.
     */
    @Test
    fun pricingModal_showsTransparentComparison_tracksPlanSelection_andDisplaysVerifiedContinueCta() {
        val recordedEvents = mutableListOf<AnalyticsEvent>()
        ProductAnalytics.setSink { recordedEvents.add(it) }
        var dismissed = false

        val payments = (1..7).map { idx ->
            RazorpayPayment(
                id = "order_$idx",
                razorpayOrderId = "order_$idx",
                razorpayPaymentId = "pay_$idx",
                planType = RazorpayPaymentClient.PLAN_PER_QUOTATION,
                planTitle = "2 Quotation Credits",
                amountInr = 20.0,
                status = "VERIFIED"
            )
        }

        composeRule.setContent {
            MyApplicationTheme {
                RazorpayPlansAndCheckoutDialog(
                    businessProfile = BusinessProfile(businessName = "Apex Hardware"),
                    payments = payments,
                    checkoutState = RazorpayCheckoutUiState.Verified(
                        orderId = "order_99",
                        paymentId = "pay_99",
                        message = "Monthly Premium active for 30 days."
                    ),
                    entitlementSummary = EntitlementSummary(isPremiumActive = true, premiumRemainingDays = 30),
                    onStartCheckout = { _, _ -> },
                    onRetryVerification = {},
                    onResetState = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("pricing_comparison_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("How Plans & Expiry Work", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("select_plan_per_quotation_10").performScrollTo().performClick()

        assertTrue(
            "Expected PLAN_SELECTED event when choosing credit packs",
            recordedEvents.any {
                it.name == ProductAnalytics.Event.PLAN_SELECTED &&
                    it.stage == ProductAnalytics.Stage.CONSIDERATION &&
                    it.params["plan_type"] == RazorpayPaymentClient.PLAN_PER_QUOTATION
            }
        )

        // Verify untruncated payment history renders the 7th item (previously capped at 6)
        composeRule.onNodeWithTag("payment_history_item_order_7").performScrollTo().assertIsDisplayed()

        // Verify Peak-End Continue CTA
        composeRule.onNodeWithTag("razorpay_verified_continue_button").performScrollTo().performClick()
        assertTrue("Continue button on Verified state should dismiss modal", dismissed)
    }

    /**
     * Behavioral Design (Zeigarnik Progress Bar) Test:
     * QuickStartChecklistCard displays progress bar and tracks step clicks cleanly.
     */
    @Test
    fun quickStartChecklist_rendersProgressBar_andTracksStepInteraction() {
        var profileOpened = false
        composeRule.setContent {
            MyApplicationTheme {
                QuotationsDashboardScreen(
                    quotationsState = UiState.Success(emptyList()),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "My Business"),
                    quotaStatus = com.example.data.QuotaUsageStatus(
                        dailyInvoicesCount = 0,
                        monthlyInvoicesCount = 0,
                        dailyQuotationsCount = 0,
                        monthlyQuotationsCount = 0,
                        effectiveDailyUsed = 0,
                        effectiveMonthlyUsed = 0,
                        isDailyLimitReached = false,
                        isMonthlyLimitReached = false,
                        isMonthlyPremiumActive = false,
                        premiumRemainingDays = 0,
                        paidQuotationCredits = 0,
                        requiresPaymentToCreate = false,
                        willConsumePaidCredit = false
                    ),
                    showQuickStartChecklist = true,
                    onOpenBusinessProfile = { profileOpened = true },
                    onCreateNewQuotation = {},
                    onConvertToInvoice = { _, _, _, _, _ -> },
                    onQuickAddTerm = {},
                    onUpdateStatus = { _, _ -> },
                    onDeleteQuotation = {},
                    onSeedSampleData = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithTag("quick_start_checklist_card").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_start_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_start_step_profile").performClick()

        assertTrue(profileOpened)
        val tracked = ProductAnalytics.recentEvents().firstOrNull {
            it.name == ProductAnalytics.Event.QUICK_START_STEP_CLICKED
        }
        assertEquals("profile", tracked?.params?.get("step"))
    }
}
