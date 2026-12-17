package com.example

import android.content.Context
import android.graphics.RectF
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.Customer
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyTerm
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.CustomersCrudScreen
import com.example.ui.screens.QuotationDetailPreviewDialog
import com.example.ui.screens.WarrantyCertificatePreviewDialog
import com.example.ui.screens.WarrantyTermsCrudScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.RazorpayCheckoutPayload
import com.example.util.RazorpayPaymentClient
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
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
class CriticalBugRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildMockClient(
        handler: (okhttp3.Request, String) -> Pair<Int, String>
    ): RazorpayPaymentClient {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val bodyStr = Buffer().apply { request.body?.writeTo(this) }.readUtf8()
            val (code, json) = handler(request, bodyStr)
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "ERR")
                .header("X-Response-Time-Ms", "18")
                .body(json.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val okHttp = OkHttpClient.Builder().addInterceptor(interceptor).build()
        return RazorpayPaymentClient(
            baseUrlProvider = { "https://example.test/api" },
            httpClient = okHttp
        )
    }

    // =========================================================================
    // PHASE 2: Keyboard-Safe Dialogs & Unsaved BusinessProfile Edit Preservation
    // =========================================================================

    @Test
    fun `customer editor dialog via KeyboardSafeFormDialog accepts visible typed input and saves`() {
        var savedCustomer: Customer? = null

        composeRule.setContent {
            MyApplicationTheme {
                CustomersCrudScreen(
                    customersState = UiState.Success(emptyList()),
                    productsCount = 0,
                    isBusy = false,
                    onSaveCustomer = { customer, _, _ -> savedCustomer = customer },
                    onDeleteCustomer = {},
                    onSeedSampleData = {},
                    onSwitchToProducts = {}
                )
            }
        }

        composeRule.onNodeWithTag("add_customer_fab").performClick()
        composeRule.onNodeWithTag("customer_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_name_input").performTextInput("Rohan Enterprises")
        composeRule.onNodeWithTag("customer_name_input").assertTextContains("Rohan Enterprises")
        composeRule.onNodeWithTag("customer_phone_input").performTextInput("+919820012345")
        composeRule.onNodeWithTag("save_customer_button").performClick()

        assertNotNull(savedCustomer)
        assertEquals("Rohan Enterprises", savedCustomer?.name)
        assertEquals("+919820012345", savedCustomer?.phone)
    }

    @Test
    fun `warranty term editor dialog accepts visible typed input and submits cleanly`() {
        var savedTerm: WarrantyTerm? = null

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyTermsCrudScreen(
                    warrantyTermsState = UiState.Success(emptyList()),
                    onSaveWarrantyTerm = { term, done ->
                        savedTerm = term
                        done(true)
                    },
                    onDeleteWarrantyTerm = { _, done -> done(Result.success(Unit)) },
                    onSeedDefaultWarrantyTerms = {}
                )
            }
        }

        composeRule.onNodeWithTag("add_warranty_term_button").performClick()
        composeRule.onNodeWithTag("warranty_term_title_input").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_term_title_input").performTextInput("Compressor Coverage")
        composeRule.onNodeWithTag("warranty_term_content_input").performTextInput("Covers manufacturing defects for 5 years.")
        composeRule.onNodeWithTag("save_warranty_term_button").performClick()

        assertNotNull(savedTerm)
        assertEquals("Compressor Coverage", savedTerm?.title)
        assertEquals("Covers manufacturing defects for 5 years.", savedTerm?.content)
    }

    @Test
    fun `business profile form preserves unsaved user edits across background Firestore snapshot updates`() {
        var profileState by mutableStateOf<UiState<BusinessProfile?>>(
            UiState.Success(
                BusinessProfile(
                    id = "u1",
                    userId = "u1",
                    businessName = "Old Corp",
                    email = "old@corp.in"
                )
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                BusinessProfileScreen(
                    profileState = profileState,
                    userEmailOrPhone = "old@corp.in",
                    userId = "u1",
                    customers = emptyList(),
                    products = emptyList(),
                    terms = emptyList(),
                    quotations = emptyList(),
                    requestedSection = "INFO",
                    openedDirectlyFromHome = true,
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithTag("business_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("business_name_input").performTextClearance()
        composeRule.onNodeWithTag("business_name_input").performTextInput("Shashwat Industries Pvt Ltd")
        composeRule.onNodeWithTag("business_name_input").assertTextContains("Shashwat Industries Pvt Ltd")

        // Simulate a background Firestore snapshot arriving (e.g., entitlement/logo update) while typing
        profileState = UiState.Success(
            BusinessProfile(
                id = "u1",
                userId = "u1",
                businessName = "Old Corp",
                email = "old@corp.in",
                subscriptionPlan = "MONTHLY_PREMIUM"
            )
        )
        composeRule.waitForIdle()

        // Unsaved user input must NOT be clobbered by background snapshot emissions
        composeRule.onNodeWithTag("business_name_input").assertTextContains("Shashwat Industries Pvt Ltd")
    }

    // =========================================================================
    // PHASE 3: Post-Sign-Out AuthScreen Renders Cleanly Without Auto-Relogin
    // =========================================================================

    @Test
    fun `auth screen with suppressAutoSignIn after sign-out shows Google Sign-In button cleanly`() {
        var signedInTriggered = false
        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(
                    suppressAutoSignIn = true,
                    onAuthSuccess = { signedInTriggered = true }
                )
            }
        }

        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        assertFalse("Explicitly signed-out user must not be silently re-signed-in", signedInTriggered)
    }

    // =========================================================================
    // PHASE 4: Razorpay Client Optimization, Idempotency & Reconciliation
    // =========================================================================

    @Test
    fun `razorpay client sends checkoutRef, parses inline entitlement on verify, and supports payment-status reconciliation`() = runBlocking {
        var capturedCheckoutRef = ""
        val client = buildMockClient { req, body ->
            when {
                req.url.encodedPath.endsWith("/health") -> {
                    200 to """{"ok":true,"serverTimingMs":5}"""
                }
                req.url.encodedPath.endsWith("/create-order") -> {
                    val json = JSONObject(body)
                    capturedCheckoutRef = json.optString("checkoutRef")
                    200 to """
                        {
                          "orderId": "order_Opt123",
                          "amountPaise": 10000,
                          "amountInr": 100.0,
                          "currency": "INR",
                          "receipt": "bq_test_1",
                          "planType": "MONTHLY_PREMIUM",
                          "planTitle": "Monthly Premium Subscription",
                          "quantity": 1,
                          "creditsAdded": 0,
                          "keyId": "rzp_test_1234567890",
                          "mode": "TEST",
                          "reusedExistingOrder": true,
                          "serverTimingMs": 42
                        }
                    """.trimIndent()
                }
                req.url.encodedPath.endsWith("/verify-payment") -> {
                    200 to """
                        {
                          "verified": true,
                          "alreadyProcessed": false,
                          "pending": false,
                          "status": "VERIFIED",
                          "orderId": "order_Opt123",
                          "paymentId": "pay_Opt999",
                          "planType": "MONTHLY_PREMIUM",
                          "amountInr": 100.0,
                          "creditsAdded": 0,
                          "subscriptionPlan": "MONTHLY_PREMIUM",
                          "subscriptionExpiresAtMillis": 1893456000000,
                          "paidQuotationCredits": 0,
                          "message": "Monthly Premium Subscription activated for 30 days.",
                          "serverTimingMs": 65,
                          "entitlement": {
                            "period": {
                              "periodId": "2026-12",
                              "periodStartMillis": 1796063400000,
                              "periodEndMillis": 1798741800000
                            },
                            "effectivePlan": "MONTHLY_PREMIUM",
                            "unlimited": true,
                            "premium": {
                              "active": true,
                              "status": "ACTIVE",
                              "expiresAtMillis": 1893456000000,
                              "remainingDays": 30
                            },
                            "monthlyFree": {
                              "allowance": 10,
                              "used": 2,
                              "remaining": 8
                            },
                            "purchasedCredits": {
                              "total": 0,
                              "consumed": 0,
                              "remaining": 0
                            },
                            "warranty": {
                              "monthlyFree": {
                                "allowance": 5,
                                "used": 1,
                                "remaining": 4
                              },
                              "canCreateWarranty": true
                            },
                            "totalAvailableQuotations": null,
                            "canCreateQuotation": true
                          }
                        }
                    """.trimIndent()
                }
                req.url.encodedPath.endsWith("/payment-status/order_Opt123") -> {
                    200 to """
                        {
                          "verified": true,
                          "pending": false,
                          "status": "VERIFIED",
                          "orderId": "order_Opt123",
                          "paymentId": "pay_Opt999",
                          "planType": "MONTHLY_PREMIUM",
                          "amountInr": 100.0,
                          "creditsAdded": 0,
                          "message": "Payment verified and plan is active.",
                          "serverTimingMs": 29
                        }
                    """.trimIndent()
                }
                else -> 404 to """{"error":{"code":"NOT_FOUND","message":"Unknown"}}"""
            }
        }

        val warm = client.warmUpBackend()
        assertTrue(warm.isSuccess)

        val orderRes = client.createOrder(
            firebaseIdToken = "tok_abc",
            planType = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
            quantity = 1,
            checkoutRef = "chk_ref_777"
        ).getOrThrow()
        assertEquals("chk_ref_777", capturedCheckoutRef)
        assertTrue(orderRes.reusedExistingOrder)
        assertEquals(42L, orderRes.serverTimingMs)

        val verifyRes = client.verifyPayment(
            firebaseIdToken = "tok_abc",
            payload = RazorpayCheckoutPayload(
                razorpayOrderId = "order_Opt123",
                razorpayPaymentId = "pay_Opt999",
                razorpaySignature = "sig_abc"
            )
        ).getOrThrow()
        assertTrue(verifyRes.verified)
        val entitlement = verifyRes.entitlement
        assertNotNull(entitlement)
        assertTrue(entitlement!!.isPremiumActive)
        assertEquals(30, entitlement.premiumRemainingDays)
        assertEquals(8, entitlement.monthlyFreeRemaining)
        assertTrue(entitlement.canCreateWarranty)
        assertEquals(65L, verifyRes.serverTimingMs)

        val statusRes = client.checkPaymentStatus("tok_abc", "order_Opt123").getOrThrow()
        assertTrue(statusRes.verified)
        assertEquals("pay_Opt999", statusRes.paymentId)
    }

    // =========================================================================
    // PHASE 5: Preview Overlay Alignment on Narrow Screen & High Font Scale
    // =========================================================================

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun `quotation preview in Activity overlay mode keeps Download PDF and WhatsApp fully visible at 1_35x font scale`() {
        val quote = Quotation(
            id = "q_align_1",
            quoteNumber = "QT-2026-006",
            customerName = "Elena Rostova",
            customerPhone = "+919876543210",
            status = "SENT",
            items = listOf(
                QuoteLineItem(
                    productName = "Structural Steel Fabrication",
                    description = "Heavy-duty MS fabrication with primer coating",
                    quantity = 1.0,
                    unit = "kg",
                    rate = 125.55,
                    taxPercent = 18.0,
                    amount = 148.15
                )
            ),
            subtotal = 125.55,
            taxAmount = 22.60,
            discountAmount = 14.82,
            grandTotal = 133.33,
            selectedTerms = listOf("Standard commercial terms apply.")
        )
        var downloadClicked = false
        var whatsappClicked = false

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.35f)) {
                MyApplicationTheme {
                    QuotationDetailPreviewDialog(
                        quotation = quote,
                        businessProfile = BusinessProfile(businessName = "Shashwat"),
                        onDismiss = {},
                        onConvertToInvoice = {},
                        onDownloadPdf = { _, _, _ -> downloadClicked = true },
                        onSendWhatsApp = { _, _, _ -> whatsappClicked = true },
                        useDialogWindow = false
                    )
                }
            }
        }

        val downloadNode = composeRule.onNodeWithTag("modal_download_pdf_button")
        val whatsappNode = composeRule.onNodeWithTag("modal_send_whatsapp_button")
        downloadNode.assertIsDisplayed()
        whatsappNode.assertIsDisplayed()

        val dlBounds = downloadNode.getUnclippedBoundsInRoot()
        val waBounds = whatsappNode.getUnclippedBoundsInRoot()
        assertTrue("Download button height must meet 48dp touch target", (dlBounds.bottom - dlBounds.top).value >= 47.5f)
        assertTrue("WhatsApp button height must meet 48dp touch target", (waBounds.bottom - waBounds.top).value >= 47.5f)
        assertTrue("Bottom action buttons must stay inside 640dp viewport without clipping", dlBounds.bottom.value <= 640.5f && waBounds.bottom.value <= 640.5f)

        downloadNode.performClick()
        whatsappNode.performClick()
        assertTrue(downloadClicked)
        assertTrue(whatsappClicked)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun `warranty preview in Activity overlay mode keeps Download PDF and WhatsApp fully visible without clipping`() {
        val warranty = WarrantyCertificate(
            id = "w_align_1",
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
            issueDate = "2026-12-06",
            startDate = "2026-12-06",
            durationYears = 5,
            expiryDate = "2031-12-06",
            selectedWarrantyTerms = listOf("Coverage: Full structural warranty for 5 years.")
        )
        var downloadClicked = false
        var whatsappClicked = false

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyCertificatePreviewDialog(
                    warranty = warranty,
                    businessProfile = BusinessProfile(businessName = "Shashwat"),
                    onDownloadPdf = { downloadClicked = true },
                    onSendWhatsApp = { whatsappClicked = true },
                    onDismiss = {},
                    useDialogWindow = false
                )
            }
        }

        val dlNode = composeRule.onNodeWithTag("warranty_modal_download_pdf_button")
        val waNode = composeRule.onNodeWithTag("warranty_modal_send_whatsapp_button")
        dlNode.assertIsDisplayed()
        waNode.assertIsDisplayed()

        val dlBounds = dlNode.getUnclippedBoundsInRoot()
        val waBounds = waNode.getUnclippedBoundsInRoot()
        assertTrue("Warranty bottom buttons must remain unclipped inside 640dp viewport", dlBounds.bottom.value <= 640.5f && waBounds.bottom.value <= 640.5f)

        dlNode.performClick()
        waNode.performClick()
        assertTrue(downloadClicked)
        assertTrue(whatsappClicked)
    }

    // =========================================================================
    // PHASE 6: PDF Aspect-Ratio Fit, Currency Formatting & Failure-Safe Close
    // =========================================================================

    @Test
    fun `computeAspectFitRect preserves exact aspect ratio for wide, tall, square, and zero-dim bitmaps`() {
        // Wide 4:1 banner inside 531x66 container (centered)
        val wideFit = PdfAndWhatsAppHelper.computeAspectFitRect(800, 200, RectF(32f, 24f, 563f, 90f))
        assertEquals(4.0f, wideFit.width() / wideFit.height(), 0.02f)
        assertTrue(wideFit.width() <= 531.01f && wideFit.height() <= 66.01f)

        // Tall 1:2 logo inside 54x54 container aligned left
        val tallFit = PdfAndWhatsAppHelper.computeAspectFitRect(100, 200, RectF(32f, 100f, 86f, 154f), alignLeft = true)
        assertEquals(0.5f, tallFit.width() / tallFit.height(), 0.02f)
        assertEquals(32f, tallFit.left, 0.01f)
        assertEquals(54f, tallFit.height(), 0.01f)

        // Square 1:1 logo inside 140x44 signature box (centered)
        val sqFit = PdfAndWhatsAppHelper.computeAspectFitRect(200, 200, RectF(400f, 500f, 540f, 544f))
        assertEquals(1.0f, sqFit.width() / sqFit.height(), 0.02f)
        assertEquals(44f, sqFit.height(), 0.01f)
        assertTrue(sqFit.left > 400f && sqFit.right < 540f)

        // Degenerate 0x0 input safely returns bounds without NaN/div-by-zero
        val safeFallback = PdfAndWhatsAppHelper.computeAspectFitRect(0, 0, RectF(10f, 20f, 110f, 70f))
        assertEquals(10f, safeFallback.left, 0.01f)
        assertEquals(70f, safeFallback.bottom, 0.01f)
    }

    @Test
    fun `PDF formatting and generator handle 8-digit totals and unavailable native PdfDocument without crashing`() {
        assertEquals("₹1,23,45,678.90", PdfAndWhatsAppHelper.formatCurrency(12345678.9))
        assertEquals("₹0.00", PdfAndWhatsAppHelper.formatCurrency(0.0))
        assertEquals("12", PdfAndWhatsAppHelper.formatNumber(12.0))
        assertEquals("12.50", PdfAndWhatsAppHelper.formatNumber(12.5))

        // Under JVM Robolectric SDK 36, Android's native Skia PdfDocument is unshadowed;
        // verify generateQuotationPdf and generateWarrantyCertificatePdf catch native errors
        // cleanly and close resources in finally without throwing uncaught exceptions.
        val context = ApplicationProvider.getApplicationContext<Context>()
        val quote = Quotation(
            id = "q_safe_1",
            quoteNumber = "QT-2026-100",
            customerName = "Test Client",
            items = listOf(
                QuoteLineItem(
                    productName = "Steel Plate",
                    quantity = 2.0,
                    unit = "kg",
                    rate = 100.0,
                    taxPercent = 18.0,
                    amount = 236.0
                )
            ),
            subtotal = 200.0,
            taxAmount = 36.0,
            grandTotal = 236.0
        )
        val quoteRes = PdfAndWhatsAppHelper.generateQuotationPdf(context, quote, BusinessProfile(businessName = "Biz"))
        assertNotNull("generateQuotationPdf must always return a Result without crashing", quoteRes)

        val warranty = WarrantyCertificate(
            id = "w_safe_1",
            certificateNumber = "WC-2026-10001",
            customerName = "Test Client",
            productName = "Modular Panel",
            issueDate = "2026-12-06",
            startDate = "2026-12-06",
            durationYears = 2,
            expiryDate = "2028-12-06"
        )
        val warrantyRes = PdfAndWhatsAppHelper.generateWarrantyCertificatePdf(context, warranty, BusinessProfile(businessName = "Biz"))
        assertNotNull("generateWarrantyCertificatePdf must always return a Result without crashing", warrantyRes)
    }
}
