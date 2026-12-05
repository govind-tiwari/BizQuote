package com.example.util

import android.app.Activity
import com.example.BuildConfig
import com.example.data.BusinessProfile
import com.razorpay.Checkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class RazorpayOrderResponse(
    val orderId: String,
    val amountPaise: Long,
    val amountInr: Double,
    val currency: String,
    val receipt: String,
    val planType: String,
    val planTitle: String,
    val quantity: Int,
    val creditsAdded: Int,
    val keyId: String,
    val mode: String
)

data class RazorpayCheckoutPayload(
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String
)

data class RazorpayVerifyResponse(
    val verified: Boolean,
    val pending: Boolean,
    val alreadyProcessed: Boolean,
    val status: String,
    val orderId: String,
    val paymentId: String,
    val planType: String,
    val amountInr: Double,
    val creditsAdded: Int,
    val subscriptionPlan: String?,
    val subscriptionExpiresAtMillis: Long?,
    val paidQuotationCredits: Int?,
    val message: String
)

class RazorpayApiException(
    val httpStatus: Int,
    val errorCode: String,
    override val message: String
) : Exception(message)

enum class RazorpayEnvironmentMode {
    LIVE,
    TEST,
    UNCONFIGURED
}

/**
 * Native Android Razorpay Standard Checkout client & authenticated Cloud Functions API bridge.
 *
 * Security invariants:
 * - Uses only the public RAZORPAY_KEY_ID and HTTPS PAYMENT_API_BASE_URL on Android.
 * - Always requests server-created orders (`POST /api/create-order`) using Firebase Auth Bearer token.
 * - Always verifies payment signatures & capture status server-side (`POST /api/verify-payment`).
 * - Never independently marks an order or subscription as paid on the device.
 */
class RazorpayPaymentClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val baseUrlProvider: () -> String = { configuredApiBaseUrl() }
) {

    suspend fun createOrder(
        firebaseIdToken: String,
        planType: String,
        quantity: Int = 1,
        checkoutRef: String = ""
    ): Result<RazorpayOrderResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again before starting checkout.")
            }

            val reqJson = JSONObject().apply {
                put("planType", planType.trim().uppercase())
                put("quantity", quantity.coerceIn(1, 20))
                if (checkoutRef.isNotBlank()) {
                    put("checkoutRef", checkoutRef.take(64))
                }
            }

            val request = Request.Builder()
                .url("$baseUrl/api/create-order")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .post(reqJson.toString().toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            executeJsonRequest(request) { json ->
                val orderId = json.optString("orderId").trim()
                val amountPaise = json.optLong("amountPaise", 0L)
                val keyId = json.optString("keyId").trim().ifBlank { configuredPublicKeyId() }
                if (orderId.isBlank() || amountPaise < MIN_AMOUNT_PAISE) {
                    throw RazorpayApiException(502, "INVALID_ORDER_RESPONSE", "Server returned an invalid Razorpay order.")
                }
                RazorpayOrderResponse(
                    orderId = orderId,
                    amountPaise = amountPaise,
                    amountInr = json.optDouble("amountInr", amountPaise / 100.0),
                    currency = json.optString("currency", "INR").ifBlank { "INR" },
                    receipt = json.optString("receipt"),
                    planType = json.optString("planType", planType),
                    planTitle = json.optString("planTitle", defaultPlanTitle(planType, quantity)),
                    quantity = json.optInt("quantity", quantity),
                    creditsAdded = json.optInt("creditsAdded", 0),
                    keyId = keyId,
                    mode = json.optString("mode", if (isTestModeKey(keyId)) "TEST" else "LIVE")
                )
            }
        }
    }

    suspend fun verifyPayment(
        firebaseIdToken: String,
        payload: RazorpayCheckoutPayload
    ): Result<RazorpayVerifyResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again to verify your payment.")
            }
            if (
                payload.razorpayOrderId.isBlank() ||
                payload.razorpayPaymentId.isBlank() ||
                payload.razorpaySignature.isBlank()
            ) {
                throw RazorpayApiException(
                    400,
                    "MISSING_VERIFICATION_FIELDS",
                    "Incomplete payment callback details received from Razorpay."
                )
            }

            val reqJson = JSONObject().apply {
                put("razorpay_order_id", payload.razorpayOrderId.trim())
                put("razorpay_payment_id", payload.razorpayPaymentId.trim())
                put("razorpay_signature", payload.razorpaySignature.trim())
            }

            val request = Request.Builder()
                .url("$baseUrl/api/verify-payment")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .post(reqJson.toString().toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            executeJsonRequest(request) { json ->
                RazorpayVerifyResponse(
                    verified = json.optBoolean("verified", false),
                    pending = json.optBoolean("pending", false),
                    alreadyProcessed = json.optBoolean("alreadyProcessed", false),
                    status = json.optString("status", "PENDING"),
                    orderId = json.optString("orderId", payload.razorpayOrderId),
                    paymentId = json.optString("paymentId", payload.razorpayPaymentId),
                    planType = json.optString("planType"),
                    amountInr = json.optDouble("amountInr", 0.0),
                    creditsAdded = json.optInt("creditsAdded", 0),
                    subscriptionPlan = json.optString("subscriptionPlan").takeIf { it.isNotBlank() },
                    subscriptionExpiresAtMillis = if (json.has("subscriptionExpiresAtMillis")) {
                        json.optLong("subscriptionExpiresAtMillis")
                    } else {
                        null
                    },
                    paidQuotationCredits = if (json.has("paidQuotationCredits")) {
                        json.optInt("paidQuotationCredits")
                    } else {
                        null
                    },
                    message = json.optString("message", "Payment verification complete.")
                )
            }
        }
    }

    private fun <T> executeJsonRequest(request: Request, parser: (JSONObject) -> T): T {
        val response = try {
            httpClient.newCall(request).execute()
        } catch (ioe: IOException) {
            throw RazorpayApiException(
                0,
                "NETWORK_ERROR",
                "Could not reach payment server. Check your internet connection and retry."
            )
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            val trimmedBody = rawBody.trim()
            val contentType = res.header("Content-Type").orEmpty()
            val host = request.url.host
            val parsedJson = if (trimmedBody.startsWith("{")) {
                runCatching { JSONObject(trimmedBody) }.getOrNull()
            } else {
                null
            }

            if (!res.isSuccessful) {
                val errorObj = parsedJson?.optJSONObject("error")
                val code = errorObj?.optString("code").orEmpty().ifBlank { "HTTP_${res.code}" }
                val message = errorObj?.optString("message").orEmpty().ifBlank {
                    when (res.code) {
                        401 -> "Session expired. Please sign in again."
                        400 -> "Invalid payment request."
                        404 -> "Payment endpoint not found on $host (HTTP 404). Verify PAYMENT_API_BASE_URL points to your deployed Firebase Cloud Functions paymentApi URL."
                        406 -> "Payment request rejected by $host (HTTP 406 Not Acceptable). PAYMENT_API_BASE_URL must point directly to your deployed Firebase Cloud Functions paymentApi HTTPS URL (not a website domain)."
                        503 -> "Payment gateway is not configured on the backend yet."
                        else -> "Payment server error (HTTP ${res.code}). Please try again."
                    }
                }
                throw RazorpayApiException(res.code, code, message)
            }

            if (parsedJson == null) {
                val hint = if (contentType.contains("html", ignoreCase = true) || trimmedBody.startsWith("<")) {
                    "Received HTML instead of JSON from $host. Verify PAYMENT_API_BASE_URL points to your deployed Firebase Cloud Functions paymentApi URL."
                } else {
                    "Unexpected non-JSON response from payment server ($host)."
                }
                throw RazorpayApiException(502, "INVALID_BACKEND_RESPONSE", hint)
            }

            return parser(parsedJson)
        }
    }

    companion object {
        const val PLAN_MONTHLY_PREMIUM = "MONTHLY_PREMIUM"
        const val PLAN_PER_QUOTATION = "PER_QUOTATION"
        const val MIN_AMOUNT_PAISE = 100L
        const val MONTHLY_PRICE_INR = 100
        const val PER_QUOTATION_PRICE_INR = 10

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
        private const val ACCEPT_HEADER = "application/json, */*;q=0.8"
        private const val USER_AGENT_HEADER = "BizQuote-Android/1.0"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        fun configuredApiBaseUrl(): String {
            return runCatching { BuildConfig.PAYMENT_API_BASE_URL }
                .getOrDefault("")
                .trim()
                .trimEnd('/')
        }

        fun configuredPublicKeyId(): String {
            return runCatching { BuildConfig.RAZORPAY_KEY_ID }
                .getOrDefault("")
                .trim()
        }

        fun detectEnvironmentMode(keyId: String): RazorpayEnvironmentMode {
            val cleaned = keyId.trim()
            if (cleaned.isBlank() || cleaned.contains("REPLACE_WITH_YOUR", ignoreCase = true)) {
                return RazorpayEnvironmentMode.UNCONFIGURED
            }
            return when {
                cleaned.startsWith("rzp_live_") -> RazorpayEnvironmentMode.LIVE
                cleaned.startsWith("rzp_test_") -> RazorpayEnvironmentMode.TEST
                else -> RazorpayEnvironmentMode.UNCONFIGURED
            }
        }

        fun isTestModeKey(keyId: String): Boolean {
            return detectEnvironmentMode(keyId) != RazorpayEnvironmentMode.LIVE
        }

        fun validateApiBaseUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isBlank() || trimmed.contains("REPLACE_WITH_YOUR_FIREBASE_PROJECT", ignoreCase = true)) {
                throw RazorpayApiException(
                    503,
                    "BACKEND_URL_NOT_CONFIGURED",
                    "Deploy the Firebase Cloud Functions payment backend and set PAYMENT_API_BASE_URL in the Secrets panel."
                )
            }
            val isLocalEmulator = trimmed.startsWith("http://10.0.2.2:") ||
                trimmed.startsWith("http://127.0.0.1:") ||
                trimmed.startsWith("http://localhost:")
            if (!trimmed.startsWith("https://") && !isLocalEmulator) {
                throw RazorpayApiException(
                    400,
                    "INSECURE_BACKEND_URL",
                    "PAYMENT_API_BASE_URL must use HTTPS."
                )
            }
            // Strip accidental endpoint path suffixes if copied with /api/create-order or /api
            val normalized = listOf(
                "/api/create-order",
                "/api/verify-payment",
                "/api/health",
                "/api"
            ).fold(trimmed) { acc, suffix ->
                if (acc.endsWith(suffix, ignoreCase = true)) {
                    acc.dropLast(suffix.length).trimEnd('/')
                } else {
                    acc
                }
            }
            return normalized
        }

        fun defaultPlanTitle(planType: String, quantity: Int): String {
            return if (planType.equals(PLAN_MONTHLY_PREMIUM, ignoreCase = true)) {
                "Monthly Premium Subscription (₹100 / Month)"
            } else {
                val safeQty = quantity.coerceIn(1, 20)
                if (safeQty == 1) "Pay-Per-Quotation Pass (₹10 / Quotation)"
                else "$safeQty Quotation Passes (₹${safeQty * PER_QUOTATION_PRICE_INR})"
            }
        }

        /**
         * Builds trusted Razorpay Android Standard Checkout options JSON using server-generated order details.
         */
        fun buildCheckoutOptions(
            order: RazorpayOrderResponse,
            businessProfile: BusinessProfile?,
            userEmail: String
        ): JSONObject {
            val safeEmail = businessProfile?.email?.trim().orEmpty().ifBlank { userEmail.trim() }
            val safeContact = businessProfile?.phone?.filter { it.isDigit() || it == '+' }.orEmpty()

            return JSONObject().apply {
                put("name", "BizQuote")
                put("description", order.planTitle)
                put("order_id", order.orderId)
                put("currency", order.currency)
                put("amount", order.amountPaise)
                put("send_sms_hash", true)
                put(
                    "retry",
                    JSONObject().apply {
                        put("enabled", true)
                        put("max_count", 3)
                    }
                )
                put(
                    "theme",
                    JSONObject().apply {
                        put("color", "#1E3A8A")
                    }
                )
                put(
                    "prefill",
                    JSONObject().apply {
                        if (safeEmail.isNotBlank()) put("email", safeEmail)
                        if (safeContact.length >= 10) put("contact", safeContact)
                    }
                )
                put(
                    "notes",
                    JSONObject().apply {
                        put("planType", order.planType)
                        put("receipt", order.receipt)
                    }
                )
            }
        }

        /**
         * Launches the official native Razorpay Standard Checkout SDK Activity.
         */
        fun launchNativeCheckout(
            activity: Activity,
            order: RazorpayOrderResponse,
            businessProfile: BusinessProfile?,
            userEmail: String
        ): Result<Unit> {
            return runCatching {
                val resolvedKey = order.keyId.trim().ifBlank { configuredPublicKeyId() }
                if (resolvedKey.isBlank() || resolvedKey.contains("REPLACE_WITH_YOUR_TEST_KEY_ID", ignoreCase = true)) {
                    throw RazorpayApiException(
                        503,
                        "RAZORPAY_KEY_MISSING",
                        "Razorpay public Key ID is not configured."
                    )
                }
                val checkout = Checkout()
                checkout.setKeyID(resolvedKey)
                val options = buildCheckoutOptions(order, businessProfile, userEmail)
                checkout.open(activity, options)
            }
        }

        /**
         * Maps Razorpay SDK `onPaymentError(code, response)` into (wasUserCancelled, userMessage).
         */
        fun mapRazorpaySdkError(code: Int, rawResponse: String?): Pair<Boolean, String> {
            val parsedDescription = runCatching {
                if (!rawResponse.isNullOrBlank() && rawResponse.trim().startsWith("{")) {
                    val root = JSONObject(rawResponse)
                    val err = root.optJSONObject("error")
                    err?.optString("description")?.takeIf { it.isNotBlank() }
                        ?: err?.optString("reason")?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }.getOrNull()

            return when (code) {
                Checkout.PAYMENT_CANCELED ->
                    true to "Checkout was cancelled before payment completed. No charges were made."
                Checkout.NETWORK_ERROR ->
                    false to "Network interruption during Razorpay checkout. Check your connection and try again."
                Checkout.INVALID_OPTIONS ->
                    false to "Invalid checkout configuration: ${parsedDescription ?: "Please retry."}"
                Checkout.TLS_ERROR ->
                    false to "Secure TLS connection could not be established with Razorpay."
                else -> {
                    val detail = parsedDescription
                        ?: rawResponse?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("{") }
                        ?: "Payment could not be completed (code $code)."
                    false to detail
                }
            }
        }
    }
}
