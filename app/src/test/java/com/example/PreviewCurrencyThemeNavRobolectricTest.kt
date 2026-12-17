package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.UiState
import com.example.data.UserPreferencesStore
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.QuotationDetailPreviewDialog
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.UserAppearanceState
import com.example.util.RazorpayApiException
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
class PreviewCurrencyThemeNavRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLongQuotation(): Quotation {
        val items = (1..12).map { idx ->
            val rate = 199.99 * idx
            val amount = CurrencyConfig.computeLineAmount(quantity = 2.0, rate = rate, taxPercent = 18.0)
            QuoteLineItem(
                productId = "prod_$idx",
                productName = "Industrial Precision Component #$idx",
                quantity = 2.0,
                rate = CurrencyConfig.roundAmount(rate),
                taxPercent = 18.0,
                amount = amount
            )
        }
        val totals = CurrencyConfig.computeQuotationTotals(items)
        return Quotation(
            id = "quote_long_001",
            userId = "uid_preview",
            quoteNumber = "BQ-2026-099",
            customerId = "cust_1",
            customerName = "Apex Engineering Pvt Ltd",
            customerPhone = "+919876543210",
            status = "SENT",
            validUntil = "2027-01-31",
            items = items,
            currency = CurrencyConfig.CODE_INR,
            subtotal = totals.subtotal,
            taxAmount = totals.taxAmount,
            grandTotal = totals.grandTotal,
            selectedTerms = listOf(
                "50% advance payment with purchase order.",
                "Balance payment before dispatch.",
                "Prices inclusive of applicable GST."
            )
        )
    }

    // =========================================================================
    // 1. Quotation Preview UI — Small Screen & Normal Screen Non-Overlap
    // =========================================================================

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun `quotation preview dialog on small screen keeps scroll body clear of bottom action buttons and triggers callbacks`() {
        verifyPreviewDialogLayoutAndActions()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun `quotation preview dialog on normal screen keeps scroll body clear of bottom action buttons and triggers callbacks`() {
        verifyPreviewDialogLayoutAndActions()
    }

    private fun verifyPreviewDialogLayoutAndActions() {
        var downloadCalls = 0
        var whatsappCalls = 0
        var dismissCalls = 0
        val quote = sampleLongQuotation()
        val profile = BusinessProfile(
            id = "uid_preview",
            userId = "uid_preview",
            businessName = "Shree Ganesh Fabricators",
            phone = "+919811112222",
            email = "sales@shreeganesh.in",
            currency = CurrencyConfig.CODE_INR,
            currencySymbol = CurrencyConfig.SYMBOL_INR
        )

        composeRule.setContent {
            MyApplicationTheme(appearanceState = UserAppearanceState.DEFAULT) {
                QuotationDetailPreviewDialog(
                    quotation = quote,
                    businessProfile = profile,
                    onDismiss = { dismissCalls++ },
                    onDownloadPdf = { _, _, _ -> downloadCalls++ },
                    onSendWhatsApp = { _, _, _ -> whatsappCalls++ }
                )
            }
        }
        composeRule.waitForIdle()

        val scrollNode = composeRule.onNodeWithTag("quotation_preview_scroll_container")
        val bottomBarNode = composeRule.onNodeWithTag("quotation_preview_bottom_bar")
        val pdfButton = composeRule.onNodeWithTag("modal_download_pdf_button")
        val whatsappButton = composeRule.onNodeWithTag("modal_send_whatsapp_button")

        scrollNode.assertIsDisplayed()
        bottomBarNode.assertIsDisplayed()
        pdfButton.assertIsDisplayed()
        whatsappButton.assertIsDisplayed()

        val scrollBounds = scrollNode.getUnclippedBoundsInRoot()
        val bottomBarBounds = bottomBarNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Scrollable preview body bottom (${scrollBounds.bottom}) must not overlap bottom action bar top (${bottomBarBounds.top})",
            scrollBounds.bottom <= bottomBarBounds.top + 1.dpTolerance()
        )

        pdfButton.performClick()
        whatsappButton.performClick()
        composeRule.waitForIdle()
        assertEquals(1, downloadCalls)
        assertEquals(1, whatsappCalls)

        composeRule.onNodeWithTag("preview_close_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCalls)
    }

    private fun androidx.compose.ui.unit.Dp.dpTolerance() = this // helper unused
    private fun Float.dpTolerance() = androidx.compose.ui.unit.Dp(this)
    private fun Int.dpTolerance() = androidx.compose.ui.unit.Dp(this.toFloat())

    // =========================================================================
    // 2. Quotation API Contract — INR + Strict Numeric JSON + 404 Guidance
    // =========================================================================

    @Test
    fun `createAuthorizedQuotation sends strict INR currency and numeric totals and surfaces actionable 404 guidance`() = runBlocking {
        var capturedBodyText = ""
        var capturedPath = ""

        val successInterceptor = Interceptor { chain ->
            val req = chain.request()
            capturedPath = req.url.encodedPath
            val buffer = Buffer()
            req.body?.writeTo(buffer)
            capturedBodyText = buffer.readUtf8()

            val responseJson = """
                {
                  "created": true,
                  "entitlementTypeUsed": "FREE_MONTHLY",
                  "quotation": {
                    "id": "quote_srv_101",
                    "userId": "uid_api",
                    "quoteNumber": "BQ-2026-007",
                    "customerId": "cust_1",
                    "customerName": "Acme Corp",
                    "customerPhone": "+919876543210",
                    "status": "SENT",
                    "validUntil": "2027-01-15",
                    "currency": "INR",
                    "subtotal": 59.97,
                    "taxAmount": 10.79,
                    "grandTotal": 70.76,
                    "createdAtMillis": 1770000000000,
                    "items": [
                      {
                        "productId": "prod_1",
                        "productName": "Precision Bolt",
                        "quantity": 3,
                        "rate": 19.99,
                        "taxPercent": 18,
                        "amount": 70.76
                      }
                    ],
                    "selectedTerms": ["50% advance"]
                  },
                  "entitlement": {
                    "period": { "periodId": "2026-12", "timezone": "Asia/Kolkata" },
                    "premium": { "active": false, "status": "FREE" },
                    "monthlyFree": { "allowance": 10, "used": 1, "remaining": 9 },
                    "purchasedCredits": { "total": 0, "consumed": 0, "remaining": 0 },
                    "unlimited": false,
                    "canCreateQuotation": true,
                    "totalAvailableQuotations": 9
                  }
                }
            """.trimIndent()

            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(201)
                .message("Created")
                .body(responseJson.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val client = RazorpayPaymentClient(
            httpClient = OkHttpClient.Builder().addInterceptor(successInterceptor).build(),
            baseUrlProvider = { "https://bizquote-api.example.com" }
        )

        val item = QuoteLineItem(
            productId = "prod_1",
            productName = "Precision Bolt",
            quantity = 3.0,
            rate = 19.99,
            taxPercent = 18.0,
            amount = CurrencyConfig.computeLineAmount(3.0, 19.99, 18.0)
        )
        val totals = CurrencyConfig.computeQuotationTotals(listOf(item))
        val result = client.createAuthorizedQuotation(
            firebaseIdToken = "fake_firebase_token",
            quotation = Quotation(
                quoteNumber = "BQ-2026-007",
                customerId = "cust_1",
                customerName = "Acme Corp",
                customerPhone = "+919876543210",
                status = "SENT",
                validUntil = "2027-01-15",
                items = listOf(item),
                currency = "USD", // Should be normalized to INR by client
                subtotal = totals.subtotal,
                taxAmount = totals.taxAmount,
                grandTotal = totals.grandTotal
            )
        )

        assertTrue("Expected success: ${result.exceptionOrNull()}", result.isSuccess)
        assertEquals("/api/quotations", capturedPath)

        val sentJson = JSONObject(capturedBodyText).getJSONObject("quotation")
        assertEquals("INR", sentJson.getString("currency"))
        assertTrue("subtotal must be numeric", sentJson.get("subtotal") is Number)
        assertTrue("taxAmount must be numeric", sentJson.get("taxAmount") is Number)
        assertTrue("grandTotal must be numeric", sentJson.get("grandTotal") is Number)
        assertEquals(59.97, sentJson.getDouble("subtotal"), 0.001)
        assertEquals(10.79, sentJson.getDouble("taxAmount"), 0.001)
        assertEquals(70.76, sentJson.getDouble("grandTotal"), 0.001)

        val sentItem = sentJson.getJSONArray("items").getJSONObject(0)
        assertTrue("rate must be numeric", sentItem.get("rate") is Number)
        assertTrue("quantity must be numeric", sentItem.get("quantity") is Number)
        assertTrue("amount must be numeric", sentItem.get("amount") is Number)

        val parsed = result.getOrThrow()
        assertEquals("quote_srv_101", parsed.quotation.id)
        assertEquals("INR", parsed.quotation.currency)
        assertEquals(70.76, parsed.quotation.grandTotal, 0.001)

        // Verify 404 ROUTE_NOT_FOUND gives actionable backend redeploy guidance
        val notFoundInterceptor = Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(404)
                .message("Not Found")
                .body(
                    """{"error":{"code":"ROUTE_NOT_FOUND","message":"Unsupported endpoint: POST /api/quotations"}}"""
                        .toResponseBody("application/json".toMediaType())
                )
                .build()
        }
        val staleBackendClient = RazorpayPaymentClient(
            httpClient = OkHttpClient.Builder().addInterceptor(notFoundInterceptor).build(),
            baseUrlProvider = { "https://stale-backend.example.com" }
        )
        val err = staleBackendClient.createAuthorizedQuotation(
            firebaseIdToken = "fake_token",
            quotation = parsed.quotation
        ).exceptionOrNull() as? RazorpayApiException
        assertNotNull(err)
        assertEquals(404, err!!.httpStatus)
        assertEquals("ROUTE_NOT_FOUND", err.errorCode)
        assertTrue(err.message.contains("redeploy", ignoreCase = true))
    }

    // =========================================================================
    // 3. Currency Standardization (BigDecimal Math + INR-only UI)
    // =========================================================================

    @Test
    fun `CurrencyConfig computes exact 2-decimal BigDecimal totals and coerces legacy string amounts safely`() {
        val item = QuoteLineItem(
            productName = "Widget",
            quantity = 3.0,
            rate = 19.99,
            taxPercent = 18.0,
            amount = CurrencyConfig.computeLineAmount(3.0, 19.99, 18.0)
        )
        val totals = CurrencyConfig.computeQuotationTotals(listOf(item))
        assertEquals(59.97, totals.subtotal, 0.0001)
        assertEquals(10.79, totals.taxAmount, 0.0001)
        assertEquals(70.76, totals.grandTotal, 0.0001)
        assertEquals(70.76, item.amount, 0.0001)

        // Safe coercion of legacy string-encoded values without crashing
        assertEquals(1250.5, CurrencyConfig.parseNumericSafely("₹1,250.50"), 0.0001)
        assertEquals(0.0, CurrencyConfig.parseNumericSafely("invalid_num"), 0.0001)
        assertEquals(CurrencyConfig.CODE_INR, CurrencyConfig.normalizeCode("USD"))
        assertTrue(CurrencyConfig.isSupportedCode("INR"))
        assertFalse(CurrencyConfig.isSupportedCode("USD"))
    }

    @Test
    fun `BusinessProfileScreen displays INR only without multi-currency input or foreign currency chips`() {
        composeRule.setContent {
            MyApplicationTheme(appearanceState = UserAppearanceState.DEFAULT) {
                BusinessProfileScreen(
                    profileState = UiState.Success(
                        BusinessProfile(
                            id = "u1",
                            userId = "u1",
                            businessName = "Indus Crafts",
                            currency = CurrencyConfig.CODE_INR,
                            currencySymbol = CurrencyConfig.SYMBOL_INR
                        )
                    ),
                    userEmailOrPhone = "owner@induscrafts.in",
                    requestedSection = "INFO",
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("business_currency_inr_display").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("INR (₹)").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("business_currency_input").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("currency_chip_$").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("currency_chip_€").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("currency_chip_£").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("currency_chip_AED").fetchSemanticsNodes().size)
    }

    // =========================================================================
    // 4. First-Launch Defaults (Minimalist Ink + INR) Without Overwriting Saved
    // =========================================================================

    @Test
    fun `fresh install persists Minimalist Ink light theme and INR currency and preserves existing user theme on restart`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("bizquote_user_appearance_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val uid = "uid_first_launch_test"
        val store = UserPreferencesStore(context)

        // Fresh install: defaults to Minimalist Ink (LIGHT mode) + INR
        val initial = store.loadState(uid)
        assertEquals(BuiltInThemes.MinimalistLight.id, initial.selectedThemeId)
        assertEquals("Minimalist Ink", initial.activeTheme.name)
        assertEquals(AppThemeMode.LIGHT, initial.themeMode)
        assertEquals(CurrencyConfig.CODE_INR, initial.currencyCode)
        // Even on a dark-mode Android device, first-launch Minimalist Ink stays Minimalist Ink
        assertEquals(
            BuiltInThemes.MinimalistLight.id,
            initial.resolveTheme(systemIsDark = true).id
        )

        // Verify persisted on first launch
        assertNotNull(prefs.getString("appearance_$uid", null))

        // Existing user picks Midnight Carbon (dark) -> must be preserved across restart
        store.selectTheme(uid, BuiltInThemes.MidnightDark.id)
        val reloaded = UserPreferencesStore(context).loadState(uid)
        assertEquals(BuiltInThemes.MidnightDark.id, reloaded.selectedThemeId)
        assertEquals(AppThemeMode.DARK, reloaded.themeMode)
        assertEquals(CurrencyConfig.CODE_INR, reloaded.currencyCode)
    }

    // =========================================================================
    // 5. Home Logo Direct Navigation & Settings Hub Reset
    // =========================================================================

    @Test
    fun `BusinessProfileScreen opened directly from Home returns directly to Home on Back and resets to Hub on Settings tab tap`() {
        var returnToHomeCalls = 0
        var hubResetSignal by mutableIntStateOf(0)
        var openedFromHome by mutableStateOf(true)
        var requestedSection by mutableStateOf<String?>("INFO")

        composeRule.setContent {
            MyApplicationTheme(appearanceState = UserAppearanceState.DEFAULT) {
                BusinessProfileScreen(
                    profileState = UiState.Success(
                        BusinessProfile(id = "u_nav", userId = "u_nav", businessName = "Nav Co")
                    ),
                    userEmailOrPhone = "nav@co.in",
                    requestedSection = requestedSection,
                    openedDirectlyFromHome = openedFromHome,
                    hubResetSignal = hubResetSignal,
                    onSectionConsumed = { requestedSection = null },
                    onReturnToHome = { returnToHomeCalls++ },
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Currently on Business Profile opened directly from Home
        composeRule.onNodeWithTag("business_name_input").assertIsDisplayed()

        // Pressing Back returns directly to Home (does NOT stop at intermediate Settings Hub)
        composeRule.onNodeWithTag("settings_back_to_hub_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, returnToHomeCalls)

        // Now open Business Profile again from Home, then simulate tapping Settings tab (hubResetSignal++)
        requestedSection = "INFO"
        openedFromHome = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("business_name_input").assertIsDisplayed()

        openedFromHome = false
        hubResetSignal += 1
        composeRule.waitForIdle()

        // Should now display the Settings Hub cleanly without duplicate screens
        composeRule.onNodeWithTag("settings_subtab_info").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_subtab_appearance").performScrollTo().assertIsDisplayed()
    }
}
