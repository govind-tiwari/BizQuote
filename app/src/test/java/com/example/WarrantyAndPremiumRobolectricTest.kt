package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.BusinessProfile
import com.example.data.Customer
import com.example.data.Product
import com.example.data.QuotaPolicyHelper
import com.example.data.RazorpayPayment
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyDateHelper
import com.example.data.WarrantyMonthlyUsageRecord
import com.example.data.WarrantyTerm
import com.example.ui.components.PlanEntitlementOverviewCard
import com.example.ui.components.QuotaLimitReachedDialog
import com.example.ui.screens.BillingPlanSummaryCard
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.QuotationsDashboardScreen
import com.example.ui.screens.WarrantyBuilderScreen
import com.example.ui.screens.WarrantyCertificatePreviewDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.RazorpayPaymentClient
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WarrantyAndPremiumRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // 1. Home -> Business Profile Direct Navigation (Zero Settings Hub Flash)
    // =========================================================================

    @Test
    fun `opening BusinessProfileScreen directly from Home renders Business Profile on Frame 1 with zero Settings Hub flash`() {
        val profile = BusinessProfile(
            id = "uid_nav",
            userId = "uid_nav",
            businessName = "Shakti Solar Systems",
            email = "info@shaktisolar.in"
        )
        var returnedHome = false

        composeRule.setContent {
            MyApplicationTheme {
                BusinessProfileScreen(
                    userId = "uid_nav",
                    profileState = UiState.Success(profile),
                    userEmailOrPhone = "info@shaktisolar.in",
                    requestedSection = "INFO",
                    openedDirectlyFromHome = true,
                    onReturnToHome = { returnedHome = true },
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }

        // Frame 1 MUST already display Business Profile input and NEVER Settings Hub rows
        composeRule.onNodeWithTag("business_name_input").assertExists()
        assertEquals(0, composeRule.onAllNodesWithTag("settings_subtab_info").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_subtab_warranty_terms").fetchSemanticsNodes().size)

        // Back button returns cleanly directly to Home
        composeRule.onNodeWithTag("settings_back_to_hub_button").performClick()
        assertTrue(returnedHome)
    }

    @Test
    fun `opening Settings tab without requestedSection renders Settings Hub including Warranty Terms entry`() {
        val profile = BusinessProfile(
            id = "uid_hub",
            userId = "uid_hub",
            businessName = "Shakti Solar Systems"
        )
        composeRule.setContent {
            MyApplicationTheme {
                BusinessProfileScreen(
                    userId = "uid_hub",
                    profileState = UiState.Success(profile),
                    userEmailOrPhone = "owner@shaktisolar.in",
                    requestedSection = null,
                    openedDirectlyFromHome = false,
                    warrantyTermsState = UiState.Success(
                        listOf(
                            WarrantyTerm(id = "wt1", title = "Parts Coverage", content = "Covers defects.")
                        )
                    ),
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_subtab_info").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_subtab_warranty_terms").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_subtab_warranty_terms").performClick()
        composeRule.onNodeWithTag("add_warranty_term_button").assertIsDisplayed()
    }

    // =========================================================================
    // 2. Premium Identity Differentiation (Free / Active / Expired / Renewed)
    // =========================================================================

    @Test
    fun `Free, Active Premium, Expired Premium, and Renewed Premium render distinct badges and complete purchase history`() {
        val now = 1_800_000_000_000L
        val oneDay = 86_400_000L

        // Active Premium preserves real company name and displays active badge
        val activeProfile = BusinessProfile(
            id = "uid_p1",
            userId = "uid_p1",
            businessName = "Kaveri Industrial Drives",
            subscriptionPlan = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
            subscriptionStartedAtMillis = now - 5 * oneDay,
            subscriptionExpiresAtMillis = now + 25 * oneDay
        )
        val activeEntitlement = QuotaPolicyHelper.computeEntitlementSummary(
            profile = activeProfile,
            monthlyUsage = null,
            nowMillis = now
        )

        val payments = listOf(
            RazorpayPayment(
                id = "order_renew_2",
                razorpayOrderId = "order_renew_2",
                razorpayPaymentId = "pay_renew_2",
                planType = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
                planTitle = "Monthly Premium Subscription (₹100 / Month)",
                amountInr = 100.0,
                status = "VERIFIED",
                membershipStartsAtMillis = now - 5 * oneDay,
                membershipExpiresAtMillis = now + 25 * oneDay,
                verifiedAtMillis = now - 5 * oneDay
            ),
            RazorpayPayment(
                id = "order_orig_1",
                razorpayOrderId = "order_orig_1",
                razorpayPaymentId = "pay_orig_1",
                planType = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
                planTitle = "Monthly Premium Subscription (₹100 / Month)",
                amountInr = 100.0,
                status = "VERIFIED",
                membershipStartsAtMillis = now - 35 * oneDay,
                membershipExpiresAtMillis = now - 5 * oneDay,
                verifiedAtMillis = now - 35 * oneDay
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                BillingPlanSummaryCard(
                    businessProfile = activeProfile,
                    payments = payments,
                    entitlementSummary = activeEntitlement,
                    onOpenPlansAndBilling = {}
                )
            }
        }

        // Real company name preserved + Active Premium badge + full history preserved
        composeRule.onNodeWithText("Kaveri Industrial Drives").assertExists()
        composeRule.onNodeWithTag("billing_premium_badge").assertExists()
        composeRule.onNodeWithTag("premium_purchase_history_section").assertExists()
        composeRule.onNodeWithTag("payment_history_item_order_renew_2").assertExists()
        composeRule.onNodeWithTag("payment_history_item_order_orig_1").assertExists()
        composeRule.onNodeWithTag("plan_warranty_allowance_card").assertExists()
    }

    @Test
    fun `Expired Premium shows expired badge instead of active badge and Free user shows empty history state`() {
        val now = 1_800_000_000_000L
        val oneDay = 86_400_000L
        val expiredProfile = BusinessProfile(
            id = "uid_exp",
            userId = "uid_exp",
            businessName = "Meera Electricals",
            subscriptionPlan = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
            subscriptionStartedAtMillis = now - 40 * oneDay,
            subscriptionExpiresAtMillis = now - 10 * oneDay
        )
        val expiredEntitlement = QuotaPolicyHelper.computeEntitlementSummary(
            profile = expiredProfile,
            monthlyUsage = null,
            nowMillis = now
        )
        assertFalse(expiredEntitlement.isPremiumActive)
        assertTrue(expiredEntitlement.isPremiumExpired)

        composeRule.setContent {
            MyApplicationTheme {
                BillingPlanSummaryCard(
                    businessProfile = expiredProfile,
                    payments = emptyList(),
                    entitlementSummary = expiredEntitlement,
                    onOpenPlansAndBilling = {}
                )
            }
        }

        assertEquals(0, composeRule.onAllNodesWithTag("billing_premium_badge").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("billing_expired_badge").assertExists()
        composeRule.onNodeWithTag("purchase_history_empty_state").assertExists()
    }

    // =========================================================================
    // 3. Warranty Date & Entitlement Policy Logic
    // =========================================================================

    @Test
    fun `WarrantyDateHelper computes exact expiry dates including presets, custom years, and leap-day clamping`() {
        assertEquals("2027-06-15", WarrantyDateHelper.calculateExpiryIso("2026-06-15", 1))
        assertEquals("2028-06-15", WarrantyDateHelper.calculateExpiryIso("2026-06-15", 2))
        assertEquals("2029-06-15", WarrantyDateHelper.calculateExpiryIso("2026-06-15", 3))
        assertEquals("2031-06-15", WarrantyDateHelper.calculateExpiryIso("2026-06-15", 5))
        assertEquals("2033-06-15", WarrantyDateHelper.calculateExpiryIso("2026-06-15", 7))
        // Leap day clamps to Feb 28 in non-leap year, stays Feb 29 in leap year
        assertEquals("2025-02-28", WarrantyDateHelper.calculateExpiryIso("2024-02-29", 1))
        assertEquals("2028-02-29", WarrantyDateHelper.calculateExpiryIso("2024-02-29", 4))
    }

    @Test
    fun `QuotaPolicyHelper enforces 5 free warranties per month independent of quotation credits and unlimited for Premium`() {
        val now = 1_800_000_000_000L
        val freeWithCreditsProfile = BusinessProfile(
            id = "uid_w1",
            userId = "uid_w1",
            subscriptionPlan = "PER_QUOTATION",
            paidQuotationCredits = 10,
            purchasedCreditsTotal = 10,
            purchasedCreditsConsumed = 0
        )
        val exhaustedWarrantyUsage = WarrantyMonthlyUsageRecord(
            periodId = QuotaPolicyHelper.currentIstPeriodId(now),
            freeAllowance = 5,
            freeUsed = 5,
            freeRemaining = 0,
            totalCreatedInPeriod = 5
        )

        val summary = QuotaPolicyHelper.computeEntitlementSummary(
            profile = freeWithCreditsProfile,
            monthlyUsage = null,
            warrantyMonthlyUsage = exhaustedWarrantyUsage,
            nowMillis = now
        )
        assertTrue(summary.canCreateQuotation) // Quotation credits allow quotes
        assertFalse(summary.canCreateWarranty) // Quotation credits NEVER unlock warranties
        assertEquals(0, summary.warrantyFreeRemaining)
        assertEquals(5, summary.warrantyFreeUsed)

        // Active Monthly Premium unlocks unlimited warranties
        val premiumProfile = freeWithCreditsProfile.copy(
            subscriptionPlan = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
            subscriptionStartedAtMillis = now - 1_000L,
            subscriptionExpiresAtMillis = now + 20 * 86_400_000L
        )
        val premiumSummary = QuotaPolicyHelper.computeEntitlementSummary(
            profile = premiumProfile,
            monthlyUsage = null,
            warrantyMonthlyUsage = exhaustedWarrantyUsage,
            nowMillis = now
        )
        assertTrue(premiumSummary.canCreateWarranty)
        assertTrue(premiumSummary.isPremiumActive)
    }

    @Test
    fun `QuotaLimitReachedDialog hides Buy Quotation Credits when shown for Warranty limit`() {
        val entitlement = QuotaPolicyHelper.computeEntitlementSummary(
            profile = BusinessProfile(id = "u1", userId = "u1", paidQuotationCredits = 5),
            monthlyUsage = null,
            warrantyMonthlyUsage = WarrantyMonthlyUsageRecord(freeAllowance = 5, freeUsed = 5, freeRemaining = 0)
        )
        composeRule.setContent {
            MyApplicationTheme {
                QuotaLimitReachedDialog(
                    message = QuotaPolicyHelper.WARRANTY_QUOTA_EXCEEDED_MESSAGE,
                    entitlement = entitlement,
                    onUpgradePremium = {},
                    onBuyCredits = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("quota_dialog_upgrade_premium_button").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("quota_dialog_buy_credits_button").fetchSemanticsNodes().size)
    }

    // =========================================================================
    // 4. Warranty Builder: Address Prefill, Non-Mutating Edit, Single Product, Custom Years
    // =========================================================================

    @Test
    fun `WarrantyBuilderScreen prefills customer address, allows non-destructive certificate address edit, custom years, and submits immutable snapshot`() {
        val customers = listOf(
            Customer(
                id = "c1",
                name = "Ananya Verma",
                companyName = "Verma Textiles",
                phone = "+919900112233",
                email = "ananya@vermatextiles.in",
                address = "Plot 12, MIDC, Surat"
            ),
            Customer(
                id = "c2",
                name = "Walk-in Buyer",
                phone = "+919800000001",
                address = ""
            )
        )
        val products = listOf(
            Product(
                id = "p1",
                name = "Industrial Stabilizer 10kVA",
                description = "Copper wound servo stabilizer",
                unit = "unit",
                rate = 18500.0,
                sku = "STB-10K"
            )
        )
        val warrantyTerms = listOf(
            WarrantyTerm(
                id = "wt_1",
                title = "Core Warranty Coverage",
                content = "Covers transformer and relay defects.",
                defaultSelected = true,
                isActive = true
            ),
            WarrantyTerm(
                id = "wt_inactive",
                title = "Archived Clause",
                content = "Should not appear in active builder.",
                defaultSelected = true,
                isActive = false
            )
        )

        var submittedWarranty: WarrantyCertificate? = null
        var submittedUpdateMaster = true
        var submittedIdempotencyKey = ""

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyBuilderScreen(
                    customers = customers,
                    products = products,
                    warrantyTerms = warrantyTerms,
                    entitlementSummary = QuotaPolicyHelper.computeEntitlementSummary(null, null),
                    isSubmitting = false,
                    submitError = null,
                    onBack = {},
                    onCreateInlineWarrantyTerm = { _, done -> done(true) },
                    onSubmitWarranty = { w, key, updateMaster, _ ->
                        submittedWarranty = w
                        submittedIdempotencyKey = key
                        submittedUpdateMaster = updateMaster
                    }
                )
            }
        }

        // Select customer -> address prefills automatically
        composeRule.onNodeWithTag("warranty_select_customer_button").performClick()
        composeRule.onNodeWithTag("warranty_pick_customer_c1").performClick()
        composeRule.onNodeWithTag("warranty_customer_address_input").assertTextContains("Plot 12, MIDC, Surat")

        // Edit certificate-specific address without enabling opt-in master update checkbox
        composeRule.onNodeWithTag("warranty_customer_address_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("warranty_customer_address_input").performTextInput("Site B, Warehouse 9, Surat")

        // Select single product
        composeRule.onNodeWithTag("warranty_select_product_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("warranty_pick_product_p1").performClick()

        // Choose Custom duration (4 years) via selectable duration dropdown
        composeRule.onNodeWithTag("warranty_duration_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("warranty_duration_option_custom").performScrollTo().performClick()
        composeRule.onNodeWithTag("warranty_custom_years_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("warranty_custom_years_input").performTextInput("4")

        // Submit certificate (scroll submit button into viewport first)
        composeRule.onNodeWithTag("warranty_create_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val created = requireNotNull(submittedWarranty)
        assertEquals("c1", created.customerId)
        assertEquals("Site B, Warehouse 9, Surat", created.customerAddress)
        assertEquals("p1", created.productId)
        assertEquals("Industrial Stabilizer 10kVA", created.productName)
        assertEquals(4, created.durationYears)
        assertEquals(1, created.selectedWarrantyTerms.size) // Inactive term excluded
        assertTrue(created.selectedWarrantyTerms.first().contains("Core Warranty Coverage"))
        assertFalse(submittedUpdateMaster) // Master customer address NOT silently overwritten
        assertTrue(submittedIdempotencyKey.startsWith("wc_"))
    }

    // =========================================================================
    // 5. Warranty Preview Dialog & PDF Export / API Client Verification
    // =========================================================================

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun `WarrantyCertificatePreviewDialog displays PDF and WhatsApp bottom buttons cleanly on narrow screens`() {
        var downloadClicks = 0
        var whatsappClicks = 0
        val warranty = WarrantyCertificate(
            id = "wc_preview_1",
            certificateNumber = "WC-2026-007",
            issueDate = "2026-12-10",
            customerName = "Ananya Verma",
            customerAddress = "Plot 12, MIDC, Surat",
            productName = "Industrial Stabilizer 10kVA",
            productSku = "STB-10K",
            durationYears = 3,
            startDate = "2026-12-10",
            expiryDate = "2029-12-10",
            selectedWarrantyTerms = listOf(
                "Standard: 3 years parts and service warranty."
            )
        )
        val profile = BusinessProfile(businessName = "Shakti Solar Systems", phone = "+919811112222")

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyCertificatePreviewDialog(
                    warranty = warranty,
                    businessProfile = profile,
                    onDownloadPdf = { downloadClicks += 1 },
                    onSendWhatsApp = { whatsappClicks += 1 },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("warranty_modal_download_pdf_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("warranty_modal_send_whatsapp_button").assertIsDisplayed().performClick()
        assertEquals(1, downloadClicks)
        assertEquals(1, whatsappClicks)
    }

    @Test
    fun `WarrantyCertificate snapshot helpers and PdfAndWhatsAppHelper never crash on JVM runtime`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val warranty = WarrantyCertificate(
            id = "wc_pdf_1",
            certificateNumber = "WC-2026-011",
            issueDate = "2026-12-10",
            customerName = "Ananya Verma",
            customerPhone = "+919900112233",
            customerAddress = "Plot 12, MIDC, Surat",
            productName = "Industrial Stabilizer 10kVA",
            productDescription = "Copper wound servo stabilizer",
            productSku = "STB-10K",
            durationYears = 2,
            startDate = "2026-12-10",
            expiryDate = "2028-12-10",
            selectedWarrantyTerms = listOf(
                "Coverage: Covers manufacturing defects under normal operating voltage."
            ),
            notes = "Authorized dealer stamp verified."
        )
        assertEquals("2 Years", warranty.durationLabel())
        assertEquals("10 Dec 2026", WarrantyDateHelper.formatDisplayDate(warranty.startDate))
        assertEquals("10 Dec 2028", WarrantyDateHelper.formatDisplayDate(warranty.expiryDate))
        assertFalse(warranty.isExpired(nowMillis = WarrantyDateHelper.isoToUtcMillis("2027-01-01")!!))
        assertTrue(warranty.isExpired(nowMillis = WarrantyDateHelper.isoToUtcMillis("2029-01-01")!!))

        val profile = BusinessProfile(
            businessName = "Shakti Solar Systems",
            tagline = "Powering Industry",
            phone = "+919811112222",
            email = "support@shaktisolar.in",
            address = "101 Tech Park, Pune"
        )

        // Native Skia PdfDocument is stubbed on JVM Robolectric, so verify safe Result return (no uncaught crash)
        val result = PdfAndWhatsAppHelper.generateWarrantyCertificatePdf(context, warranty, profile)
        if (result.isSuccess) {
            val export = result.getOrThrow()
            assertTrue(export.file.exists())
            assertTrue(export.file.name.endsWith(".pdf"))
        } else {
            assertNotNull(result.exceptionOrNull())
        }
    }

    @Test
    fun `RazorpayPaymentClient createAuthorizedWarranty sends X-Idempotency-Key and parses warranty entitlement response`() {
        var capturedPath = ""
        var capturedIdempotencyHeader = ""

        val mockHttpClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedPath = req.url.encodedPath
                capturedIdempotencyHeader = req.header("X-Idempotency-Key").orEmpty()
                val json = JSONObject().apply {
                    put("created", true)
                    put("alreadyExisted", false)
                    put("entitlementTypeUsed", "FREE_MONTHLY")
                    put("warranty", JSONObject().apply {
                        put("id", "wc_srv_1")
                        put("certificateNumber", "WC-2026-099")
                        put("issueDate", "2026-12-10")
                        put("customerId", "c1")
                        put("customerName", "Ananya Verma")
                        put("customerAddress", "Surat")
                        put("productId", "p1")
                        put("productName", "Stabilizer")
                        put("durationYears", 3)
                        put("startDate", "2026-12-10")
                        put("expiryDate", "2029-12-10")
                    })
                    put("entitlement", JSONObject().apply {
                        put("period", JSONObject().put("periodId", "2026-12"))
                        put("effectivePlan", "FREE")
                        put("canCreateQuotation", true)
                        put("monthlyFree", JSONObject().put("allowance", 10).put("used", 0).put("remaining", 10))
                        put("purchasedCredits", JSONObject().put("total", 0).put("consumed", 0).put("remaining", 0))
                        put("warranty", JSONObject().apply {
                            put("unlimited", false)
                            put("canCreateWarranty", true)
                            put("monthlyFree", JSONObject().put("allowance", 5).put("used", 1).put("remaining", 4))
                        })
                    })
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(201)
                    .message("Created")
                    .body(json.toString().toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val client = RazorpayPaymentClient(
            httpClient = mockHttpClient,
            baseUrlProvider = { "https://bizquote-api.example.com" }
        )

        val result = runBlocking {
            client.createAuthorizedWarranty(
                firebaseIdToken = "fake_token",
                warranty = WarrantyCertificate(
                    certificateNumber = "WC-2026-099",
                    customerId = "c1",
                    customerName = "Ananya Verma",
                    customerAddress = "Surat",
                    productId = "p1",
                    productName = "Stabilizer",
                    durationYears = 3,
                    startDate = "2026-12-10"
                ),
                idempotencyKey = "wc_idemp_client_1"
            )
        }

        assertTrue(result.isSuccess)
        assertEquals("/api/warranties", capturedPath)
        assertEquals("wc_idemp_client_1", capturedIdempotencyHeader)
        val res = result.getOrThrow()
        assertEquals("wc_srv_1", res.warranty.id)
        assertEquals("2029-12-10", res.warranty.expiryDate)
        assertEquals(1, res.entitlement.warrantyFreeUsed)
        assertEquals(4, res.entitlement.warrantyFreeRemaining)
    }
}
