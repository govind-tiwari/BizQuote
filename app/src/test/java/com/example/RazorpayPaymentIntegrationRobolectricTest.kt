package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.BusinessProfile
import com.example.data.QuotaUsageStatus
import com.example.data.RazorpayPayment
import com.example.data.UiState
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.QuotationsDashboardScreen
import com.example.ui.screens.RazorpayCheckoutUiState
import com.example.ui.screens.RazorpayPlansAndCheckoutDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.RazorpayApiException
import com.example.util.RazorpayCheckoutPayload
import com.example.util.RazorpayEnvironmentMode
import com.example.util.RazorpayOrderResponse
import com.example.util.RazorpayPaymentClient
import com.razorpay.Checkout
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RazorpayPaymentIntegrationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // 1. RazorpayPaymentClient Unit & Security Tests
    // =========================================================================

    @Test
    fun `detectEnvironmentMode distinguishes rzp_live_, rzp_test_, and unconfigured keys`() {
        assertEquals(RazorpayEnvironmentMode.LIVE, RazorpayPaymentClient.detectEnvironmentMode("rzp_live_ExampleKey123"))
        assertFalse(RazorpayPaymentClient.isTestModeKey("rzp_live_ExampleKey123"))

        assertEquals(RazorpayEnvironmentMode.TEST, RazorpayPaymentClient.detectEnvironmentMode("rzp_test_ExampleKey123"))
        assertTrue(RazorpayPaymentClient.isTestModeKey("rzp_test_ExampleKey123"))

        assertEquals(RazorpayEnvironmentMode.UNCONFIGURED, RazorpayPaymentClient.detectEnvironmentMode(""))
        assertEquals(
            RazorpayEnvironmentMode.UNCONFIGURED,
            RazorpayPaymentClient.detectEnvironmentMode("rzp_test_REPLACE_WITH_YOUR_TEST_KEY_ID")
        )
    }

    @Test
    fun `validateApiBaseUrl rejects blank, placeholder, and non-HTTPS URLs while accepting HTTPS`() {
        val invalidUrls = listOf(
            "",
            "   ",
            "https://us-central1-REPLACE_WITH_YOUR_FIREBASE_PROJECT.cloudfunctions.net/paymentApi",
            "http://example.com/paymentApi"
        )
        invalidUrls.forEach { url ->
            val err = runCatching { RazorpayPaymentClient.validateApiBaseUrl(url) }.exceptionOrNull()
            assertTrue("Expected failure for URL '$url'", err is RazorpayApiException)
        }

        assertEquals(
            "https://us-central1-bizquote-prod.cloudfunctions.net/paymentApi",
            RazorpayPaymentClient.validateApiBaseUrl("https://us-central1-bizquote-prod.cloudfunctions.net/paymentApi/")
        )
        assertEquals(
            "https://us-central1-bizquote-prod.cloudfunctions.net/paymentApi",
            RazorpayPaymentClient.validateApiBaseUrl("https://us-central1-bizquote-prod.cloudfunctions.net/paymentApi/api/create-order")
        )
        assertEquals(
            "https://us-central1-bizquote-prod.cloudfunctions.net/paymentApi",
            RazorpayPaymentClient.validateApiBaseUrl("https://us-central1-bizquote-prod.cloudfunctions.net/paymentApi/api/")
        )
        assertEquals(
            "http://10.0.2.2:5001/demo/us-central1/paymentApi",
            RazorpayPaymentClient.validateApiBaseUrl("http://10.0.2.2:5001/demo/us-central1/paymentApi/")
        )
    }

    @Test
    fun `createOrder sends compatible headers and surfaces actionable error for HTTP 406 or HTML responses`() = runBlocking {
        var capturedAccept = ""
        var capturedUserAgent = ""
        var capturedContentType = ""

        val http406Client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAccept = req.header("Accept").orEmpty()
                capturedUserAgent = req.header("User-Agent").orEmpty()
                capturedContentType = req.body?.contentType()?.toString().orEmpty()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(406)
                    .message("Not Acceptable")
                    .body("<html><body>406 Not Acceptable</body></html>".toResponseBody("text/html".toMediaType()))
                    .build()
            }
            .build()

        val client406 = RazorpayPaymentClient(
            httpClient = http406Client,
            baseUrlProvider = { "https://quote.whishpertales.store/" }
        )
        val res406 = client406.createOrder(
            firebaseIdToken = "valid-jwt",
            planType = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM
        )
        assertTrue(res406.isFailure)
        val err406 = res406.exceptionOrNull() as RazorpayApiException
        assertEquals(406, err406.httpStatus)
        assertTrue(err406.message.contains("quote.whishpertales.store"))
        assertTrue(err406.message.contains("PAYMENT_API_BASE_URL"))
        assertTrue(capturedAccept.contains("*/*"))
        assertEquals("BizQuote-Android/1.0", capturedUserAgent)
        assertEquals("application/json", capturedContentType)

        val html200Client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("<!DOCTYPE html><html><body>Website</body></html>".toResponseBody("text/html".toMediaType()))
                    .build()
            }
            .build()

        val clientHtml = RazorpayPaymentClient(
            httpClient = html200Client,
            baseUrlProvider = { "https://quote.whishpertales.store/" }
        )
        val resHtml = clientHtml.createOrder(
            firebaseIdToken = "valid-jwt",
            planType = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM
        )
        assertTrue(resHtml.isFailure)
        val errHtml = resHtml.exceptionOrNull() as RazorpayApiException
        assertEquals("INVALID_BACKEND_RESPONSE", errHtml.errorCode)
        assertTrue(errHtml.message.contains("HTML instead of JSON"))
    }

    @Test
    fun `buildCheckoutOptions encodes trusted server order details and prefill fields`() {
        val order = RazorpayOrderResponse(
            orderId = "order_Test999",
            amountPaise = 10000L,
            amountInr = 100.0,
            currency = "INR",
            receipt = "bq_rec_01",
            planType = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
            planTitle = "Monthly Premium Subscription (₹100 / Month)",
            quantity = 1,
            creditsAdded = 0,
            keyId = "rzp_test_abc123",
            mode = "TEST"
        )
        val profile = BusinessProfile(
            businessName = "Apex Interiors",
            email = "billing@apex.in",
            phone = "+91 98765-43210"
        )

        val options = RazorpayPaymentClient.buildCheckoutOptions(order, profile, "fallback@apex.in")
        assertEquals("BizQuote", options.getString("name"))
        assertEquals("order_Test999", options.getString("order_id"))
        assertEquals(10000L, options.getLong("amount"))
        assertEquals("INR", options.getString("currency"))
        assertEquals("billing@apex.in", options.getJSONObject("prefill").getString("email"))
        assertEquals("+919876543210", options.getJSONObject("prefill").getString("contact"))
        assertEquals("MONTHLY_PREMIUM", options.getJSONObject("notes").getString("planType"))
        assertTrue(options.getJSONObject("retry").getBoolean("enabled"))
    }

    @Test
    fun `mapRazorpaySdkError distinguishes user cancellation from network and gateway errors`() {
        val (cancelled, cancelMsg) = RazorpayPaymentClient.mapRazorpaySdkError(Checkout.PAYMENT_CANCELED, null)
        assertTrue(cancelled)
        assertTrue(cancelMsg.contains("cancelled", ignoreCase = true))

        val (netCancelled, netMsg) = RazorpayPaymentClient.mapRazorpaySdkError(Checkout.NETWORK_ERROR, null)
        assertFalse(netCancelled)
        assertTrue(netMsg.contains("Network", ignoreCase = true))

        val (gwCancelled, gwMsg) = RazorpayPaymentClient.mapRazorpaySdkError(
            5,
            """{"error":{"description":"Bank declined the card transaction"}}"""
        )
        assertFalse(gwCancelled)
        assertEquals("Bank declined the card transaction", gwMsg)
    }

    @Test
    fun `createOrder and verifyPayment parse server responses and reject signature mismatch`() = runBlocking {
        var capturedAuthHeader = ""
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            capturedAuthHeader = req.header("Authorization").orEmpty()
            val (code, bodyJson) = when {
                req.url.encodedPath.endsWith("/api/create-order") -> 201 to """
                    {
                      "orderId": "order_MockServer01",
                      "amountPaise": 2000,
                      "amountInr": 20,
                      "currency": "INR",
                      "receipt": "bq_rcpt_20",
                      "planType": "PER_QUOTATION",
                      "planTitle": "2 Quotation Passes (₹20)",
                      "quantity": 2,
                      "creditsAdded": 2,
                      "keyId": "rzp_test_mock01",
                      "mode": "TEST"
                    }
                """.trimIndent()
                req.url.encodedPath.endsWith("/api/verify-payment") &&
                    req.header("Authorization") == "Bearer bad-sig-token" -> 400 to """
                    {
                      "error": {
                        "code": "SIGNATURE_MISMATCH",
                        "message": "Payment signature verification failed."
                      }
                    }
                """.trimIndent()
                req.url.encodedPath.endsWith("/api/verify-payment") -> 200 to """
                    {
                      "verified": true,
                      "pending": false,
                      "alreadyProcessed": false,
                      "status": "VERIFIED",
                      "orderId": "order_MockServer01",
                      "paymentId": "pay_MockServer01",
                      "planType": "PER_QUOTATION",
                      "amountInr": 20,
                      "creditsAdded": 2,
                      "paidQuotationCredits": 2,
                      "message": "Payment verified! +2 quotation pass credit(s) added."
                    }
                """.trimIndent()
                else -> 404 to "{}"
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("OK")
                .body(bodyJson.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val mockHttp = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val client = RazorpayPaymentClient(
            httpClient = mockHttp,
            baseUrlProvider = { "https://us-central1-bizquote-test.cloudfunctions.net/paymentApi" }
        )

        val orderRes = client.createOrder(
            firebaseIdToken = "valid-firebase-jwt",
            planType = RazorpayPaymentClient.PLAN_PER_QUOTATION,
            quantity = 2
        )
        assertTrue(orderRes.isSuccess)
        assertEquals("Bearer valid-firebase-jwt", capturedAuthHeader)
        assertEquals("order_MockServer01", orderRes.getOrThrow().orderId)
        assertEquals(2000L, orderRes.getOrThrow().amountPaise)
        assertEquals(2, orderRes.getOrThrow().creditsAdded)

        val verifyOk = client.verifyPayment(
            firebaseIdToken = "valid-firebase-jwt",
            payload = RazorpayCheckoutPayload("order_MockServer01", "pay_MockServer01", "valid_sig")
        )
        assertTrue(verifyOk.isSuccess)
        assertTrue(verifyOk.getOrThrow().verified)
        assertEquals("VERIFIED", verifyOk.getOrThrow().status)

        val verifyMismatch = client.verifyPayment(
            firebaseIdToken = "bad-sig-token",
            payload = RazorpayCheckoutPayload("order_MockServer01", "pay_MockServer01", "tampered_sig")
        )
        assertTrue(verifyMismatch.isFailure)
        val apiErr = verifyMismatch.exceptionOrNull() as RazorpayApiException
        assertEquals(400, apiErr.httpStatus)
        assertEquals("SIGNATURE_MISMATCH", apiErr.errorCode)
    }

    @Test
    fun `verifyPayment retries dropped connections and gateway timeouts but never retries a rejection`() = runBlocking {
        val verifiedJson = """{"verified":true,"pending":false,"status":"VERIFIED","orderId":"order_R1","paymentId":"pay_R1","message":"ok"}"""
        fun respond(req: okhttp3.Request, code: Int, body: String) = Response.Builder()
            .request(req).protocol(Protocol.HTTP_1_1).code(code).message("x")
            .body(body.toResponseBody("application/json".toMediaType())).build()
        val payload = RazorpayCheckoutPayload("order_R1", "pay_R1", "sig")
        val base = { "https://pay.example.test" }

        // 1st call: connection dropped (what produced "Could not reach payment server"), 2nd: Vercel 504, 3rd: verified.
        var calls = 0
        val flaky = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            when (calls) {
                1 -> throw java.net.SocketTimeoutException("timeout")
                2 -> respond(chain.request(), 504, "FUNCTION_INVOCATION_TIMEOUT")
                else -> respond(chain.request(), 200, verifiedJson)
            }
        }.build()
        val ok = RazorpayPaymentClient(flaky, base, retryDelayMs = 0L).verifyPayment("tok", payload)
        assertTrue(ok.isSuccess)
        assertTrue(ok.getOrThrow().verified)
        assertEquals(3, calls)

        // Persistent network failure: bounded attempts, then the existing NETWORK_ERROR surfaces for manual retry.
        var downCalls = 0
        val down = OkHttpClient.Builder().addInterceptor { downCalls++; throw java.io.IOException("unreachable") }.build()
        val failed = RazorpayPaymentClient(down, base, retryDelayMs = 0L).verifyPayment("tok", payload)
        assertEquals("NETWORK_ERROR", (failed.exceptionOrNull() as RazorpayApiException).errorCode)
        assertEquals(RazorpayPaymentClient.CONFIRMATION_MAX_ATTEMPTS, downCalls)

        // A definitive server rejection (bad signature) is returned at once, not retried.
        var rejectCalls = 0
        val reject = OkHttpClient.Builder().addInterceptor { chain ->
            rejectCalls++
            respond(chain.request(), 400, """{"error":{"code":"INVALID_SIGNATURE","message":"bad"}}""")
        }.build()
        val rejected = RazorpayPaymentClient(reject, base, retryDelayMs = 0L).verifyPayment("tok", payload)
        assertEquals("INVALID_SIGNATURE", (rejected.exceptionOrNull() as RazorpayApiException).errorCode)
        assertEquals(1, rejectCalls)
    }

    // =========================================================================
    // 2. RazorpayPlansAndCheckoutDialog Lifecycle & Plan Selection UI Tests
    // =========================================================================

    @Test
    fun `razorpay dialog selects plans and quantities, renders all lifecycle states, and retries verification`() {
        val startedCheckouts = mutableListOf<Pair<String, Int>>()
        var retryCalls = 0
        var uiState by mutableStateOf<RazorpayCheckoutUiState>(RazorpayCheckoutUiState.Idle)
        val sampleHistory = listOf(
            RazorpayPayment(
                id = "order_Hist01",
                razorpayOrderId = "order_Hist01",
                razorpayPaymentId = "pay_Hist01",
                planType = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
                planTitle = "Monthly Premium Subscription (₹100 / Month)",
                amountPaise = 10000L,
                amountInr = 100.0,
                status = "VERIFIED"
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                RazorpayPlansAndCheckoutDialog(
                    businessProfile = BusinessProfile(businessName = "Apex Studio"),
                    payments = sampleHistory,
                    checkoutState = uiState,
                    onStartCheckout = { plan, qty -> startedCheckouts.add(plan to qty) },
                    onRetryVerification = { retryCalls++ },
                    onResetState = { uiState = RazorpayCheckoutUiState.Idle },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Default plan: Monthly Premium ₹100
        composeRule.onNodeWithTag("razorpay_pay_now_button")
            .performScrollTo()
            .assertTextContains("Pay ₹100 with Razorpay")
            .performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM to 1), startedCheckouts)

        // Switch to Pay-Per-Quotation 5x (₹50)
        composeRule.onNodeWithTag("select_plan_per_quotation_10").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pass_qty_chip_5").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("razorpay_pay_now_button")
            .performScrollTo()
            .assertTextContains("Pay ₹50 with Razorpay")
            .performClick()
        composeRule.waitForIdle()
        assertEquals(RazorpayPaymentClient.PLAN_PER_QUOTATION to 5, startedCheckouts.last())

        // Payment history row is visible
        composeRule.onNodeWithTag("payment_history_item_order_Hist01").performScrollTo().assertIsDisplayed()

        // CreatingOrder disables pay button and shows loading status
        uiState = RazorpayCheckoutUiState.CreatingOrder("Monthly Premium")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("razorpay_status_creating_order").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("razorpay_pay_now_button").assertIsNotEnabled()

        // Cancelled state never displays Payment Verified
        uiState = RazorpayCheckoutUiState.Cancelled("Checkout was cancelled before payment completed.")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("razorpay_status_cancelled").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("razorpay_status_verified").assertDoesNotExist()

        // Error with retryPayload displays Retry Server Verification button
        val retryPayload = RazorpayCheckoutPayload("order_Retry01", "pay_Retry01", "sig_Retry01")
        uiState = RazorpayCheckoutUiState.Error(
            message = "Temporary server timeout.",
            retryPayload = retryPayload
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("razorpay_status_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("razorpay_retry_verify_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, retryCalls)

        // PendingConfirmation displays pending card with Re-check button
        uiState = RazorpayCheckoutUiState.PendingConfirmation(
            orderId = "order_Retry01",
            paymentId = "pay_Retry01",
            message = "Payment authorized and awaiting capture.",
            retryPayload = retryPayload
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("razorpay_status_pending").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("razorpay_retry_verify_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(2, retryCalls)

        // Verified state displays order + payment IDs only after server confirmation
        uiState = RazorpayCheckoutUiState.Verified(
            orderId = "order_Retry01",
            paymentId = "pay_Retry01",
            message = "Monthly Premium activated for 30 days!"
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("razorpay_status_verified").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("order_Retry01", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("pay_Retry01", substring = true).assertIsDisplayed()
    }

    // =========================================================================
    // 3. Always-Accessible Entry Point (Settings Hub -> Plans & Billing)
    // =========================================================================

    @Test
    fun `settings hub Plans and Billing destination opens billing flow cleanly`() {
        var settingsClicks = 0

        composeRule.setContent {
            MyApplicationTheme {
                BusinessProfileScreen(
                    userId = "uid_billing",
                    profileState = UiState.Success(BusinessProfile(businessName = "Apex Studio")),
                    userEmailOrPhone = "owner@apex.in",
                    onOpenPlansAndBilling = { settingsClicks++ },
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_subtab_billing").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_billing_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_open_billing_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, settingsClicks)
    }
}
