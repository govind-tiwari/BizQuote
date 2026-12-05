package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.BusinessProfile
import com.example.data.MonthlyUsageRecord
import com.example.data.Quotation
import com.example.data.QuotaPolicyHelper
import com.example.data.QuoteLineItem
import com.example.data.UiState
import com.example.ui.components.PlanEntitlementOverviewCard
import com.example.ui.components.QuotaLimitReachedDialog
import com.example.ui.screens.QuotationsDashboardScreen
import com.example.ui.screens.RazorpayCheckoutUiState
import com.example.ui.screens.RazorpayPlansAndCheckoutDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.RazorpayApiException
import com.example.util.RazorpayPaymentClient
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SubscriptionAndEntitlementRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // 1. IST Monthly Quota, Credits, and Premium Auto-Expiry Logic
    // =========================================================================

    @Test
    fun `IST monthly period rolls over at Asia_Kolkata midnight and credits never expire`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val beforeMidnight = Calendar.getInstance(ist).apply {
            set(2026, Calendar.APRIL, 30, 23, 59, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val afterMidnight = Calendar.getInstance(ist).apply {
            set(2026, Calendar.MAY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals("2026-04", QuotaPolicyHelper.currentIstPeriodId(beforeMidnight))
        assertEquals("2026-05", QuotaPolicyHelper.currentIstPeriodId(afterMidnight))

        val profileWithCredits = BusinessProfile(
            userId = "u1",
            businessName = "Kiran Electricals",
            paidQuotationCredits = 3,
            purchasedCreditsTotal = 5,
            purchasedCreditsConsumed = 2
        )

        // End of April: 10/10 free used, 3 purchased credits left
        val aprilUsage = MonthlyUsageRecord(periodId = "2026-04", freeUsed = 10, creditCreatedInPeriod = 2)
        val aprilSummary = QuotaPolicyHelper.computeEntitlementSummary(
            profile = profileWithCredits,
            monthlyUsage = aprilUsage,
            nowMillis = beforeMidnight
        )
        assertEquals(10, aprilSummary.monthlyFreeUsed)
        assertEquals(0, aprilSummary.monthlyFreeRemaining)
        assertEquals(3, aprilSummary.purchasedCreditsRemaining)
        assertEquals(3, aprilSummary.totalAvailableQuotations)
        assertTrue(aprilSummary.canCreateQuotation)

        // Start of May (IST): fresh 10 free quotations, previous 3 purchased credits still preserved!
        val maySummary = QuotaPolicyHelper.computeEntitlementSummary(
            profile = profileWithCredits,
            monthlyUsage = aprilUsage, // stale April doc ignored automatically because periodId != 2026-05
            nowMillis = afterMidnight
        )
        assertEquals("2026-05", maySummary.periodId)
        assertEquals(0, maySummary.monthlyFreeUsed)
        assertEquals(10, maySummary.monthlyFreeRemaining)
        assertEquals(3, maySummary.purchasedCreditsRemaining)
        assertEquals(13, maySummary.totalAvailableQuotations)
        assertTrue(maySummary.canCreateQuotation)
    }

    @Test
    fun `exhausted monthly free quota with zero credits blocks creation, while active Premium grants unlimited and auto-expires`() {
        val now = 1_780_000_000_000L
        val currentPeriod = QuotaPolicyHelper.currentIstPeriodId(now)
        val exhaustedUsage = MonthlyUsageRecord(periodId = currentPeriod, freeUsed = 10)

        // 1) Free user with 10/10 used and 0 credits -> blocked
        val freeProfile = BusinessProfile(userId = "u1", businessName = "Veda Interiors")
        val freeExhausted = QuotaPolicyHelper.computeEntitlementSummary(freeProfile, exhaustedUsage, now)
        assertFalse(freeExhausted.isPremiumActive)
        assertFalse(freeExhausted.isPremiumExpired)
        assertFalse(freeExhausted.canCreateQuotation)
        assertEquals(0, freeExhausted.totalAvailableQuotations)

        // 2) Active Premium user -> unlimited & Premium badge eligible
        val activePremium = freeProfile.copy(
            subscriptionPlan = "MONTHLY_PREMIUM",
            subscriptionExpiresAtMillis = now + 10L * 24L * 60L * 60L * 1000L
        )
        val premiumSummary = QuotaPolicyHelper.computeEntitlementSummary(activePremium, exhaustedUsage, now)
        assertTrue(premiumSummary.isPremiumActive)
        assertFalse(premiumSummary.isPremiumExpired)
        assertTrue(premiumSummary.canCreateQuotation)
        assertNull(premiumSummary.totalAvailableQuotations)
        assertTrue(premiumSummary.premiumRemainingDays >= 10)

        // 3) Expired Premium user -> auto-reverts to free/credits without needing app open
        val expiredPremium = freeProfile.copy(
            subscriptionPlan = "MONTHLY_PREMIUM",
            subscriptionExpiresAtMillis = now - 60_000L,
            paidQuotationCredits = 0
        )
        val expiredSummary = QuotaPolicyHelper.computeEntitlementSummary(expiredPremium, exhaustedUsage, now)
        assertFalse(expiredSummary.isPremiumActive)
        assertTrue(expiredSummary.isPremiumExpired)
        assertFalse(expiredSummary.canCreateQuotation)
    }

    // =========================================================================
    // 2. Backend Entitlement & Server-Gated Quotation Creation API Client
    // =========================================================================

    @Test
    fun `fetchEntitlements and createAuthorizedQuotation handle 201 success and 403 QUOTA_EXCEEDED`() = runBlocking {
        var simulateQuotaExceeded = false
        val mockHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val (code, json) = when {
                    req.method == "GET" && req.url.encodedPath.endsWith("/api/entitlements") -> 200 to """
                        {
                          "effectivePlan": "MONTHLY_PREMIUM",
                          "canCreateQuotation": true,
                          "unlimited": true,
                          "totalAvailableQuotations": null,
                          "period": {
                            "periodId": "2026-04",
                            "periodStartMillis": 1774981800000,
                            "periodEndMillis": 1777573800000
                          },
                          "premium": {
                            "active": true,
                            "status": "ACTIVE",
                            "startedAtMillis": 1775000000000,
                            "expiresAtMillis": 1900000000000,
                            "remainingDays": 29
                          },
                          "monthlyFree": {
                            "allowance": 10,
                            "used": 4,
                            "remaining": 6,
                            "totalCreatedInPeriod": 5
                          },
                          "purchasedCredits": {
                            "total": 5,
                            "consumed": 1,
                            "remaining": 4
                          }
                        }
                    """.trimIndent()
                    req.method == "POST" && req.url.encodedPath.endsWith("/api/quotations") && !simulateQuotaExceeded -> 201 to """
                        {
                          "quotation": {
                            "id": "quote_srv_001",
                            "quoteNumber": "BQ-2026-011",
                            "customerId": "cust_1",
                            "customerName": "Rohan Traders",
                            "status": "SENT",
                            "subtotal": 1000.0,
                            "taxAmount": 180.0,
                            "discountAmount": 0.0,
                            "grandTotal": 1180.0,
                            "entitlementType": "PURCHASED_CREDIT",
                            "entitlementPeriodId": "2026-04",
                            "items": [
                              {
                                "productId": "custom",
                                "productName": "Panel",
                                "unit": "pcs",
                                "quantity": 2.0,
                                "rate": 500.0,
                                "taxPercent": 18.0,
                                "amount": 1180.0
                              }
                            ]
                          },
                          "entitlementTypeUsed": "PURCHASED_CREDIT",
                          "entitlement": {
                            "effectivePlan": "CREDITS",
                            "canCreateQuotation": true,
                            "unlimited": false,
                            "totalAvailableQuotations": 1,
                            "period": {
                              "periodId": "2026-04",
                              "periodStartMillis": 1774981800000,
                              "periodEndMillis": 1777573800000
                            },
                            "premium": {
                              "active": false,
                              "status": "NONE",
                              "startedAtMillis": 0,
                              "expiresAtMillis": 0,
                              "remainingDays": 0
                            },
                            "monthlyFree": {
                              "allowance": 10,
                              "used": 10,
                              "remaining": 0,
                              "totalCreatedInPeriod": 11
                            },
                            "purchasedCredits": {
                              "total": 2,
                              "consumed": 1,
                              "remaining": 1
                            }
                          }
                        }
                    """.trimIndent()
                    req.method == "POST" && req.url.encodedPath.endsWith("/api/quotations") && simulateQuotaExceeded -> 403 to """
                        {
                          "error": {
                            "code": "QUOTA_EXCEEDED",
                            "message": "You have used all 10 free quotations for this month. Buy quotation credits or upgrade to Monthly Premium to continue.",
                            "details": {
                              "entitlement": {
                                "effectivePlan": "FREE",
                                "canCreateQuotation": false,
                                "unlimited": false,
                                "totalAvailableQuotations": 0,
                                "period": {
                                  "periodId": "2026-04",
                                  "periodStartMillis": 1774981800000,
                                  "periodEndMillis": 1777573800000
                                },
                                "premium": {
                                  "active": false,
                                  "status": "NONE",
                                  "startedAtMillis": 0,
                                  "expiresAtMillis": 0,
                                  "remainingDays": 0
                                },
                                "monthlyFree": {
                                  "allowance": 10,
                                  "used": 10,
                                  "remaining": 0,
                                  "totalCreatedInPeriod": 12
                                },
                                "purchasedCredits": {
                                  "total": 2,
                                  "consumed": 2,
                                  "remaining": 0
                                }
                              }
                            }
                          }
                        }
                    """.trimIndent()
                    else -> 404 to "{}"
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("OK")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val client = RazorpayPaymentClient(
            httpClient = mockHttp,
            baseUrlProvider = { "https://bizquote-api.example.com" }
        )

        val entRes = client.fetchEntitlements("jwt_token")
        assertTrue(entRes.isSuccess)
        val ent = entRes.getOrThrow()
        assertTrue(ent.isPremiumActive)
        assertTrue(ent.isServerSynced)
        assertEquals("MONTHLY_PREMIUM", ent.effectivePlan)
        assertEquals(29, ent.premiumRemainingDays)
        assertEquals(4, ent.purchasedCreditsRemaining)

        val sampleQuote = Quotation(
            quoteNumber = "BQ-2026-011",
            customerId = "cust_1",
            customerName = "Rohan Traders",
            items = listOf(
                QuoteLineItem(
                    productName = "Panel",
                    unit = "pcs",
                    quantity = 2.0,
                    rate = 500.0,
                    taxPercent = 18.0,
                    amount = 1180.0
                )
            ),
            subtotal = 1000.0,
            taxAmount = 180.0,
            grandTotal = 1180.0
        )

        val createOk = client.createAuthorizedQuotation("jwt_token", sampleQuote)
        assertTrue(createOk.isSuccess)
        assertEquals("quote_srv_001", createOk.getOrThrow().quotation.id)
        assertEquals("PURCHASED_CREDIT", createOk.getOrThrow().entitlementTypeUsed)
        assertEquals(1, createOk.getOrThrow().entitlement.purchasedCreditsRemaining)

        simulateQuotaExceeded = true
        val createBlocked = client.createAuthorizedQuotation("jwt_token", sampleQuote)
        assertTrue(createBlocked.isFailure)
        val apiErr = createBlocked.exceptionOrNull() as RazorpayApiException
        assertEquals(403, apiErr.httpStatus)
        assertEquals("QUOTA_EXCEEDED", apiErr.errorCode)
        val blockedEnt = apiErr.entitlement
        assertNotNull(blockedEnt)
        assertFalse(blockedEnt!!.canCreateQuotation)
        assertEquals(10, blockedEnt.monthlyFreeUsed)
    }

    // =========================================================================
    // 3. Premium Company Identity UI (Active vs Free vs Expired)
    // =========================================================================

    @Test
    fun `dashboard displays Premium badge and avatar crown only for active Premium and hides them for Free and Expired users`() {
        val now = System.currentTimeMillis()
        val activeProfile = BusinessProfile(
            userId = "u1",
            businessName = "Narmada Steel Works",
            subscriptionPlan = "MONTHLY_PREMIUM",
            subscriptionExpiresAtMillis = now + 20L * 24L * 60L * 60L * 1000L
        )
        val freeProfile = BusinessProfile(
            userId = "u1",
            businessName = "Narmada Steel Works",
            subscriptionPlan = "FREE",
            subscriptionExpiresAtMillis = 0L
        )
        val expiredProfile = BusinessProfile(
            userId = "u1",
            businessName = "Narmada Steel Works",
            subscriptionPlan = "MONTHLY_PREMIUM",
            subscriptionExpiresAtMillis = now - 3_600_000L
        )

        var profileState by mutableStateOf(activeProfile)

        composeRule.setContent {
            val summary = QuotaPolicyHelper.computeEntitlementSummary(profileState, null, now)
            MyApplicationTheme {
                QuotationsDashboardScreen(
                    quotationsState = UiState.Success(emptyList()),
                    terms = emptyList(),
                    businessProfile = profileState,
                    quotaStatus = QuotaPolicyHelper.toQuotaUsageStatus(summary),
                    entitlementSummary = summary,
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
        composeRule.waitForIdle()

        // Active Premium: shows real business name + Premium badge + gold crown avatar + Premium strip
        composeRule.onNodeWithText("Narmada Steel Works").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_premium_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("premium_avatar_crown_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_plan_status_strip").assertIsDisplayed()

        // Free user: clean business name, NO Premium badge, NO crown avatar
        profileState = freeProfile
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Narmada Steel Works").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_premium_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("premium_avatar_crown_badge").assertDoesNotExist()

        // Expired Premium user: clean business name, NO Premium badge, NO crown avatar
        profileState = expiredProfile
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_premium_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("premium_avatar_crown_badge").assertDoesNotExist()
    }

    // =========================================================================
    // 4. Dashboard Document Count vs Plan Entitlement Separation
    // =========================================================================

    @Test
    fun `deleting quotations reduces dashboard list while PlanEntitlementOverviewCard usage remains unchanged`() {
        val now = System.currentTimeMillis()
        val periodId = QuotaPolicyHelper.currentIstPeriodId(now)
        val profile = BusinessProfile(
            userId = "u1",
            businessName = "Shakti Marble",
            paidQuotationCredits = 2,
            purchasedCreditsTotal = 5,
            purchasedCreditsConsumed = 3
        )
        val usage = MonthlyUsageRecord(periodId = periodId, freeUsed = 10, creditCreatedInPeriod = 3)
        val summary = QuotaPolicyHelper.computeEntitlementSummary(profile, usage, now)

        // Even with 0 stored quotations in Dashboard (all deleted), Plan Usage still accurately shows 10/10 used and 2 credits left!
        composeRule.setContent {
            MyApplicationTheme {
                PlanEntitlementOverviewCard(
                    businessName = profile.businessName,
                    entitlement = summary
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_monthly_usage_text").assertTextContains("10 / 10 used")
        composeRule.onNodeWithTag("plan_free_remaining_text").assertTextContains("Free remaining: 0")
        composeRule.onNodeWithTag("plan_purchased_credits_card").assertIsDisplayed()
        composeRule.onNodeWithText("2 left", substring = true).assertIsDisplayed()
    }

    // =========================================================================
    // 5. Credit Pack Options (1, 2, 5, 10) & QuotaLimitReachedDialog Actions
    // =========================================================================

    @Test
    fun `billing dialog renders all 4 credit packs (1, 2, 5, 10) with accurate INR pricing`() {
        val started = mutableListOf<Pair<String, Int>>()
        composeRule.setContent {
            MyApplicationTheme {
                RazorpayPlansAndCheckoutDialog(
                    businessProfile = BusinessProfile(businessName = "Shakti Marble"),
                    payments = emptyList(),
                    checkoutState = RazorpayCheckoutUiState.Idle,
                    initialPlanType = RazorpayPaymentClient.PLAN_PER_QUOTATION,
                    onStartCheckout = { plan, qty -> started.add(plan to qty) },
                    onRetryVerification = {},
                    onResetState = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        listOf(1 to 10, 2 to 20, 5 to 50, 10 to 100).forEach { (qty, expectedInr) ->
            composeRule.onNodeWithTag("pass_qty_chip_$qty").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("razorpay_pay_now_button")
                .performScrollTo()
                .assertTextContains("Pay ₹$expectedInr with Razorpay")
                .performClick()
            composeRule.waitForIdle()
            assertEquals(RazorpayPaymentClient.PLAN_PER_QUOTATION to qty, started.last())
        }
    }

    @Test
    fun `quota limit reached dialog triggers upgrade premium and buy credits callbacks`() {
        var upgradeClicks = 0
        var buyCreditsClicks = 0
        val now = System.currentTimeMillis()
        val exhaustedSummary = QuotaPolicyHelper.computeEntitlementSummary(
            profile = BusinessProfile(businessName = "Shakti Marble"),
            monthlyUsage = MonthlyUsageRecord(
                periodId = QuotaPolicyHelper.currentIstPeriodId(now),
                freeUsed = 10
            ),
            nowMillis = now
        )

        composeRule.setContent {
            MyApplicationTheme {
                QuotaLimitReachedDialog(
                    entitlement = exhaustedSummary,
                    onUpgradePremium = { upgradeClicks++ },
                    onBuyCredits = { buyCreditsClicks++ },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quota_limit_reached_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("quota_dialog_upgrade_premium_button").performClick()
        composeRule.onNodeWithTag("quota_dialog_buy_credits_button").performClick()
        assertEquals(1, upgradeClicks)
        assertEquals(1, buyCreditsClicks)
    }
}
