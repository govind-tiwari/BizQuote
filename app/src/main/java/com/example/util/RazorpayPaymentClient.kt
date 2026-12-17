package com.example.util

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.example.BuildConfig
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.EntitlementSummary
import com.example.data.Quotation
import com.example.data.QuotaPolicyHelper
import com.example.data.QuoteLineItem
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyEditDraft
import com.google.firebase.Timestamp
import com.razorpay.Checkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Date
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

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
    val mode: String,
    val reusedExistingOrder: Boolean = false,
    val serverTimingMs: Long = 0L,
    val clientDurationMs: Long = 0L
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
    val entitlementGrantStatus: String = "",
    val orderId: String,
    val paymentId: String,
    val planType: String,
    val amountInr: Double,
    val creditsAdded: Int,
    val subscriptionPlan: String?,
    val subscriptionStartedAtMillis: Long? = null,
    val subscriptionExpiresAtMillis: Long?,
    val paidQuotationCredits: Int?,
    val purchasedCreditsTotal: Int? = null,
    val purchasedCreditsConsumed: Int? = null,
    val message: String,
    val entitlement: EntitlementSummary? = null,
    val serverTimingMs: Long = 0L,
    val clientDurationMs: Long = 0L
)

data class CreateQuotationApiResponse(
    val quotation: Quotation,
    val entitlementTypeUsed: String,
    val entitlement: EntitlementSummary
)

data class CreateWarrantyApiResponse(
    val warranty: WarrantyCertificate,
    val entitlementTypeUsed: String,
    val entitlement: EntitlementSummary,
    val alreadyExisted: Boolean = false,
    val serverPersistedInvoiceSnapshot: Boolean = false
)

class RazorpayApiException(
    val httpStatus: Int,
    val errorCode: String,
    override val message: String,
    val entitlement: EntitlementSummary? = null
) : Exception(message)

enum class RazorpayEnvironmentMode {
    LIVE,
    TEST,
    UNCONFIGURED
}

/**
 * Native Android Razorpay Standard Checkout client & authenticated backend API bridge.
 *
 * Security invariants:
 * - Uses only the public RAZORPAY_KEY_ID and HTTPS PAYMENT_API_BASE_URL on Android.
 * - Requests server-created orders (`POST /api/create-order`) using Firebase Auth Bearer token.
 * - Verifies payment signatures & capture status server-side (`POST /api/verify-payment`).
 * - Fetches server-authoritative entitlements (`GET /api/entitlements`).
 * - Creates new/duplicated quotations atomically server-side (`POST /api/quotations`).
 */
class RazorpayPaymentClient(
    private val httpClient: OkHttpClient = sharedHttpClient,
    private val baseUrlProvider: () -> String = { configuredApiBaseUrl() },
    private val retryDelayMs: Long = 1_000L
) {

    /**
     * Runs an idempotent payment-confirmation call (verify / status) on a fresh connection and retries
     * transport or gateway failures. Server verification is idempotent, so a repeat never double-grants.
     */
    private suspend fun <T> withPaymentConfirmationRetry(block: () -> T): T {
        var attempt = 1
        while (true) {
            // The user just spent 20-80 s in the Razorpay/UPI app; pooled connections may be silently dead
            // and would hang until the 20 s read timeout instead of failing fast.
            httpClient.connectionPool.evictAll()
            try {
                return block()
            } catch (e: RazorpayApiException) {
                val transient = e.httpStatus == 0 || e.httpStatus == 500 || e.httpStatus == 502 || e.httpStatus == 504
                if (!transient || attempt >= CONFIRMATION_MAX_ATTEMPTS) throw e
            }
            delay(retryDelayMs * attempt)
            attempt++
        }
    }

    /**
     * Lightweight unauthenticated GET /api/health warm-up call triggered when the Plans & Billing
     * screen opens so TLS connection pooling and serverless cold starts complete before the user
     * taps "Pay".
     */
    suspend fun warmUpBackend(): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            val startMs = SystemClock.elapsedRealtime()
            val request = Request.Builder()
                .url("$baseUrl/api/health")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .get()
                .build()
            httpClient.newCall(request).execute().use { res ->
                res.body?.close()
            }
            (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
        }
    }

    suspend fun fetchEntitlements(
        firebaseIdToken: String
    ): Result<EntitlementSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again to sync your plan.")
            }

            val request = Request.Builder()
                .url("$baseUrl/api/entitlements")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .get()
                .build()

            executeJsonRequest(request) { json ->
                parseEntitlementJson(json)
            }
        }
    }

    suspend fun createAuthorizedQuotation(
        firebaseIdToken: String,
        quotation: Quotation,
        idempotencyKey: String = ""
    ): Result<CreateQuotationApiResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again before creating a quotation.")
            }
            val cleanKey = idempotencyKey.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(80)

            val itemsArray = JSONArray()
            quotation.items.take(50).forEach { item ->
                val cleanQty = CurrencyConfig.roundQuantity(item.quantity)
                val cleanRate = CurrencyConfig.roundAmount(item.rate)
                val cleanTax = CurrencyConfig.roundAmount(item.taxPercent.coerceIn(0.0, 100.0))
                val cleanAmt = CurrencyConfig.roundAmount(item.amount)
                itemsArray.put(
                    JSONObject().apply {
                        put("productId", item.productId.ifBlank { "custom" })
                        put("productName", item.productName.take(120))
                        put("description", item.description.take(400))
                        put("unit", item.unit.ifBlank { "pcs" }.take(30))
                        put("quantity", cleanQty)
                        put("rate", cleanRate)
                        put("taxPercent", cleanTax)
                        put("amount", cleanAmt)
                    }
                )
            }

            val termsArray = JSONArray()
            quotation.selectedTerms.take(30).forEach { term ->
                if (term.isNotBlank()) termsArray.put(term.trim().take(1000))
            }

            val invoiceTermsArray = JSONArray()
            quotation.invoiceTerms.take(30).forEach { term ->
                if (term.isNotBlank()) invoiceTermsArray.put(term.trim().take(1000))
            }

            val quoteJson = JSONObject().apply {
                put("quoteNumber", quotation.quoteNumber.trim().take(50))
                put("currency", CurrencyConfig.CODE_INR)
                put("customerId", quotation.customerId.ifBlank { "custom_client" }.take(128))
                put("customerName", quotation.customerName.trim().take(120))
                put("customerPhone", quotation.customerPhone.trim().take(40))
                put("customerEmail", quotation.customerEmail.trim().take(120))
                put("customerAddress", quotation.customerAddress.trim().take(300))
                put("status", quotation.status.ifBlank { "SENT" })
                put("validUntil", quotation.validUntil.trim().take(40))
                put("items", itemsArray)
                put("selectedTerms", termsArray)
                put("invoiceNumber", quotation.invoiceNumber.trim().take(50))
                put("invoiceDate", quotation.invoiceDate.trim().take(40))
                put("invoiceTerms", invoiceTermsArray)
                put("subtotal", CurrencyConfig.roundAmount(quotation.subtotal))
                put("taxAmount", CurrencyConfig.roundAmount(quotation.taxAmount))
                put("discountAmount", CurrencyConfig.roundAmount(quotation.discountAmount))
                put("grandTotal", CurrencyConfig.roundAmount(quotation.grandTotal))
                put("notes", quotation.notes.trim().take(500))
                if (quotation.customerTaxId.isNotBlank()) {
                    put("customerTaxId", quotation.customerTaxId.trim().take(60))
                }
                if (quotation.amountReceived > 0.0) {
                    put("amountReceived", CurrencyConfig.roundAmount(quotation.amountReceived))
                }
                if (quotation.dueDate.isNotBlank()) {
                    put("dueDate", quotation.dueDate.trim().take(40))
                }
            }

            val reqJson = JSONObject().apply {
                put("quotation", quoteJson)
                if (cleanKey.isNotBlank()) {
                    put("idempotencyKey", cleanKey)
                }
            }

            val reqBuilder = Request.Builder()
                .url("$baseUrl/api/quotations")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
            if (cleanKey.isNotBlank()) {
                reqBuilder.addHeader("X-Idempotency-Key", cleanKey)
            }
            val request = reqBuilder
                .post(reqJson.toString().toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            executeJsonRequest(request) { json ->
                val savedObj = json.optJSONObject("quotation")
                    ?: throw RazorpayApiException(502, "INVALID_QUOTATION_RESPONSE", "Server returned an invalid quotation response.")
                val savedId = savedObj.optString("id").trim()
                if (savedId.isBlank()) {
                    throw RazorpayApiException(502, "INVALID_QUOTATION_RESPONSE", "Server quotation response missing document ID.")
                }

                val parsedItems = mutableListOf<QuoteLineItem>()
                val savedItemsArr = savedObj.optJSONArray("items")
                if (savedItemsArr != null) {
                    for (i in 0 until savedItemsArr.length()) {
                        val itemObj = savedItemsArr.optJSONObject(i) ?: continue
                        parsedItems.add(
                            QuoteLineItem(
                                productId = itemObj.optString("productId", "custom"),
                                productName = itemObj.optString("productName"),
                                description = itemObj.optString("description"),
                                unit = itemObj.optString("unit", "pcs").ifBlank { "pcs" },
                                quantity = CurrencyConfig.parseNumericSafely(itemObj.opt("quantity"), 1.0),
                                rate = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(itemObj.opt("rate"), 0.0)),
                                taxPercent = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(itemObj.opt("taxPercent"), 0.0)),
                                amount = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(itemObj.opt("amount"), 0.0))
                            )
                        )
                    }
                }

                val savedTerms = buildList {
                    val arr = savedObj.optJSONArray("selectedTerms")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                val savedInvoiceTerms = buildList {
                    val arr = savedObj.optJSONArray("invoiceTerms")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }

                val createdMs = savedObj.optLong("createdAtMillis", System.currentTimeMillis())
                val createdTs = Timestamp(Date(createdMs))
                val savedQuotation = quotation.copy(
                    id = savedId,
                    userId = savedObj.optString("userId", quotation.userId),
                    quoteNumber = savedObj.optString("quoteNumber", quotation.quoteNumber),
                    customerId = savedObj.optString("customerId", quotation.customerId),
                    customerName = savedObj.optString("customerName", quotation.customerName),
                    customerPhone = savedObj.optString("customerPhone", quotation.customerPhone),
                    customerEmail = savedObj.optString("customerEmail", quotation.customerEmail),
                    customerAddress = savedObj.optString("customerAddress", quotation.customerAddress),
                    status = savedObj.optString("status", quotation.status),
                    validUntil = savedObj.optString("validUntil", quotation.validUntil),
                    items = parsedItems.ifEmpty { quotation.items },
                    selectedTerms = savedTerms.ifEmpty { quotation.selectedTerms },
                    invoiceNumber = savedObj.optString("invoiceNumber", quotation.invoiceNumber),
                    invoiceDate = savedObj.optString("invoiceDate", quotation.invoiceDate),
                    invoiceTerms = savedInvoiceTerms.ifEmpty { quotation.invoiceTerms },
                    currency = CurrencyConfig.normalizeCode(savedObj.optString("currency", CurrencyConfig.CODE_INR)),
                    subtotal = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(savedObj.opt("subtotal"), quotation.subtotal)),
                    taxAmount = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(savedObj.opt("taxAmount"), quotation.taxAmount)),
                    discountAmount = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(savedObj.opt("discountAmount"), quotation.discountAmount)),
                    grandTotal = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(savedObj.opt("grandTotal"), quotation.grandTotal)),
                    notes = savedObj.optString("notes", quotation.notes),
                    // No fallback to the request: an older backend drops these, and restore must see that
                    customerTaxId = savedObj.optString("customerTaxId", ""),
                    amountReceived = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(savedObj.opt("amountReceived"), 0.0)),
                    dueDate = savedObj.optString("dueDate", ""),
                    entitlementType = savedObj.optString("entitlementType", json.optString("entitlementTypeUsed")),
                    entitlementPeriodId = savedObj.optString("entitlementPeriodId"),
                    createdAt = createdTs,
                    updatedAt = createdTs
                )

                val entitlementObj = json.optJSONObject("entitlement")
                val entitlement = if (entitlementObj != null) {
                    parseEntitlementJson(entitlementObj)
                } else {
                    EntitlementSummary(isServerSynced = true)
                }

                CreateQuotationApiResponse(
                    quotation = savedQuotation,
                    entitlementTypeUsed = json.optString("entitlementTypeUsed"),
                    entitlement = entitlement
                )
            }
        }
    }

    suspend fun createAuthorizedWarranty(
        firebaseIdToken: String,
        warranty: WarrantyCertificate,
        idempotencyKey: String
    ): Result<CreateWarrantyApiResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again before creating a warranty certificate.")
            }

            val cleanKey = idempotencyKey.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(80)
            val termsArray = JSONArray()
            warranty.selectedWarrantyTerms.take(30).forEach { term ->
                if (term.isNotBlank()) termsArray.put(term.trim().take(1000))
            }

            val warrantyJson = JSONObject().apply {
                put("certificateNumber", warranty.certificateNumber.trim().take(50))
                put("customerId", warranty.customerId.ifBlank { "custom_client" }.take(128))
                put("customerName", warranty.customerName.trim().take(120))
                put("customerCompanyName", warranty.customerCompanyName.trim().take(120))
                put("customerPhone", warranty.customerPhone.trim().take(40))
                put("customerEmail", warranty.customerEmail.trim().take(120))
                put("customerAddress", warranty.customerAddress.trim().take(300))
                put("productId", warranty.productId.ifBlank { "custom_product" }.take(128))
                put("productName", warranty.productName.trim().take(120))
                put("productDescription", warranty.productDescription.trim().take(400))
                put("productSku", warranty.productSku.trim().take(60))
                put("productUnit", warranty.productUnit.ifBlank { "pcs" }.take(30))
                put("durationYears", warranty.durationYears.coerceIn(1, 99))
                put("issueDate", warranty.issueDate.trim().take(20))
                put("startDate", warranty.startDate.trim().take(20))
                put("expiryDate", warranty.expiryDate.trim().take(20))
                put("selectedWarrantyTerms", termsArray)
                put("notes", warranty.notes.trim().take(500))
                if (warranty.sourceQuotationId.isNotBlank()) {
                    put("sourceQuotationId", warranty.sourceQuotationId.trim().take(128))
                }
                if (warranty.sourceInvoiceNumber.isNotBlank()) {
                    put("sourceInvoiceNumber", warranty.sourceInvoiceNumber.trim().take(50))
                }
                warranty.sourceInvoiceLineIndex?.takeIf { it >= 0 }?.let {
                    put("sourceInvoiceLineIndex", it)
                }
                warranty.coveredQuantity?.takeIf { it.isFinite() && it > 0.0 }?.let {
                    put("coveredQuantity", CurrencyConfig.roundQuantity(it))
                }
                warranty.originalUnitRate?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                    put("originalUnitRate", CurrencyConfig.roundAmount(it))
                }
                warranty.originalInvoiceAmount?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                    put("originalInvoiceAmount", CurrencyConfig.roundAmount(it))
                }
                warranty.invoiceTaxPercent?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                    put("invoiceTaxPercent", CurrencyConfig.roundAmount(it))
                }
                if (cleanKey.isNotBlank()) {
                    put("idempotencyKey", cleanKey)
                }
            }

            val reqJson = JSONObject().apply {
                put("warranty", warrantyJson)
                if (cleanKey.isNotBlank()) {
                    put("idempotencyKey", cleanKey)
                }
            }

            val reqBuilder = Request.Builder()
                .url("$baseUrl/api/warranties")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
            if (cleanKey.isNotBlank()) {
                reqBuilder.addHeader("X-Idempotency-Key", cleanKey)
            }
            val request = reqBuilder
                .post(reqJson.toString().toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            executeJsonRequest(request) { json ->
                val savedObj = json.optJSONObject("warranty")
                    ?: throw RazorpayApiException(502, "INVALID_WARRANTY_RESPONSE", "Server returned an invalid warranty certificate response.")
                val savedId = savedObj.optString("id").trim()
                if (savedId.isBlank()) {
                    throw RazorpayApiException(502, "INVALID_WARRANTY_RESPONSE", "Server warranty response missing document ID.")
                }

                val savedTerms = buildList {
                    val arr = savedObj.optJSONArray("selectedWarrantyTerms")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }

                val createdMs = savedObj.optLong("createdAtMillis", System.currentTimeMillis())
                val createdTs = Timestamp(Date(createdMs))
                val serverHasInvoiceFields = savedObj.has("sourceQuotationId") ||
                    savedObj.has("coveredQuantity") ||
                    savedObj.has("originalInvoiceAmount")
                val savedWarranty = warranty.copy(
                    id = savedId,
                    userId = savedObj.optString("userId", warranty.userId),
                    certificateNumber = savedObj.optString("certificateNumber", warranty.certificateNumber),
                    customerId = savedObj.optString("customerId", warranty.customerId),
                    customerName = savedObj.optString("customerName", warranty.customerName),
                    customerCompanyName = savedObj.optString("customerCompanyName", warranty.customerCompanyName),
                    customerPhone = savedObj.optString("customerPhone", warranty.customerPhone),
                    customerEmail = savedObj.optString("customerEmail", warranty.customerEmail),
                    customerAddress = savedObj.optString("customerAddress", warranty.customerAddress),
                    productId = savedObj.optString("productId", warranty.productId),
                    productName = savedObj.optString("productName", warranty.productName),
                    productDescription = savedObj.optString("productDescription", warranty.productDescription),
                    productSku = savedObj.optString("productSku", warranty.productSku),
                    productUnit = savedObj.optString("productUnit", warranty.productUnit),
                    durationYears = savedObj.optInt("durationYears", warranty.durationYears),
                    issueDate = savedObj.optString("issueDate", warranty.issueDate),
                    startDate = savedObj.optString("startDate", warranty.startDate),
                    expiryDate = savedObj.optString("expiryDate", warranty.expiryDate),
                    selectedWarrantyTerms = savedTerms.ifEmpty { warranty.selectedWarrantyTerms },
                    notes = savedObj.optString("notes", warranty.notes),
                    status = savedObj.optString("status", "ACTIVE"),
                    entitlementType = savedObj.optString("entitlementType", json.optString("entitlementTypeUsed")),
                    entitlementPeriodId = savedObj.optString("entitlementPeriodId"),
                    idempotencyKey = savedObj.optString("idempotencyKey", cleanKey),
                    sourceQuotationId = if (serverHasInvoiceFields) {
                        savedObj.optString("sourceQuotationId", warranty.sourceQuotationId)
                    } else {
                        warranty.sourceQuotationId
                    },
                    sourceInvoiceNumber = if (serverHasInvoiceFields) {
                        savedObj.optString("sourceInvoiceNumber", warranty.sourceInvoiceNumber)
                    } else {
                        warranty.sourceInvoiceNumber
                    },
                    sourceInvoiceLineIndex = if (savedObj.has("sourceInvoiceLineIndex") && !savedObj.isNull("sourceInvoiceLineIndex")) {
                        savedObj.optInt("sourceInvoiceLineIndex")
                    } else {
                        warranty.sourceInvoiceLineIndex
                    },
                    coveredQuantity = if (savedObj.has("coveredQuantity") && !savedObj.isNull("coveredQuantity")) {
                        savedObj.optDouble("coveredQuantity").takeIf { it.isFinite() && it > 0.0 }
                    } else {
                        warranty.coveredQuantity
                    },
                    originalUnitRate = if (savedObj.has("originalUnitRate") && !savedObj.isNull("originalUnitRate")) {
                        savedObj.optDouble("originalUnitRate").takeIf { it.isFinite() && it >= 0.0 }
                    } else {
                        warranty.originalUnitRate
                    },
                    originalInvoiceAmount = if (savedObj.has("originalInvoiceAmount") && !savedObj.isNull("originalInvoiceAmount")) {
                        savedObj.optDouble("originalInvoiceAmount").takeIf { it.isFinite() && it >= 0.0 }
                    } else {
                        warranty.originalInvoiceAmount
                    },
                    invoiceTaxPercent = if (savedObj.has("invoiceTaxPercent") && !savedObj.isNull("invoiceTaxPercent")) {
                        savedObj.optDouble("invoiceTaxPercent").takeIf { it.isFinite() && it >= 0.0 }
                    } else {
                        warranty.invoiceTaxPercent
                    },
                    createdAt = createdTs,
                    updatedAt = createdTs
                )

                val entitlementObj = json.optJSONObject("entitlement")
                val entitlement = if (entitlementObj != null) {
                    parseEntitlementJson(entitlementObj)
                } else {
                    EntitlementSummary(isServerSynced = true)
                }

                CreateWarrantyApiResponse(
                    warranty = savedWarranty,
                    entitlementTypeUsed = json.optString("entitlementTypeUsed"),
                    entitlement = entitlement,
                    alreadyExisted = json.optBoolean("alreadyExisted", false),
                    serverPersistedInvoiceSnapshot = serverHasInvoiceFields
                )
            }
        }
    }

    suspend fun getAuthorizedWarranty(
        firebaseIdToken: String,
        warrantyId: String
    ): Result<WarrantyCertificate> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again before loading a warranty certificate.")
            }
            val cleanId = warrantyId.trim()
            if (cleanId.isBlank()) {
                throw RazorpayApiException(400, "INVALID_WARRANTY_ID", "Warranty certificate ID is required.")
            }

            val request = Request.Builder()
                .url("$baseUrl/api/warranties/$cleanId")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .get()
                .build()

            executeJsonRequest(request) { json ->
                val savedObj = json.optJSONObject("warranty")
                    ?: throw RazorpayApiException(502, "INVALID_WARRANTY_RESPONSE", "Server returned an invalid warranty response.")
                parseWarrantyFromServerJson(savedObj, fallback = null)
            }
        }
    }

    suspend fun updateAuthorizedWarranty(
        firebaseIdToken: String,
        existingWarranty: WarrantyCertificate,
        draft: WarrantyEditDraft
    ): Result<WarrantyCertificate> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again before updating a warranty certificate.")
            }
            val warrantyId = existingWarranty.id.trim()
            if (warrantyId.isBlank()) {
                throw RazorpayApiException(400, "INVALID_WARRANTY_ID", "Warranty certificate ID is required.")
            }

            val termsArray = JSONArray()
            draft.selectedWarrantyTerms.take(30).forEach { term ->
                if (term.isNotBlank()) termsArray.put(term.trim().take(1000))
            }

            val reqJson = JSONObject().apply {
                put("certificateNumber", draft.certificateNumber.trim().take(50))
                put("customerId", draft.customerId.trim().ifBlank { existingWarranty.customerId.ifBlank { "custom_client" } }.take(128))
                put("customerName", draft.customerName.trim().take(120))
                put("customerCompanyName", draft.customerCompanyName.trim().take(120))
                put("customerPhone", draft.customerPhone.trim().take(40))
                put("customerEmail", draft.customerEmail.trim().take(120))
                put("customerAddress", draft.customerAddress.trim().take(300))
                put("productId", draft.productId.trim().ifBlank { existingWarranty.productId.ifBlank { "custom_product" } }.take(128))
                put("productName", draft.productName.trim().take(120))
                put("productDescription", draft.productDescription.trim().take(400))
                put("productSku", draft.productSku.trim().take(60))
                put("productUnit", draft.productUnit.trim().ifBlank { "pcs" }.take(30))
                put("durationYears", draft.durationYears.coerceIn(1, 99))
                put("issueDate", draft.issueDate.trim().take(20))
                put("startDate", draft.startDate.trim().take(20))
                put("selectedWarrantyTerms", termsArray)
                put("notes", draft.notes.trim().take(500))
                put("sourceQuotationId", draft.sourceQuotationId.trim().take(128))
                put("sourceInvoiceNumber", draft.sourceInvoiceNumber.trim().take(50))

                if (draft.sourceInvoiceLineIndex != null) {
                    put("sourceInvoiceLineIndex", draft.sourceInvoiceLineIndex)
                } else {
                    put("sourceInvoiceLineIndex", JSONObject.NULL)
                }
                if (draft.coveredQuantity != null && draft.coveredQuantity.isFinite() && draft.coveredQuantity > 0.0) {
                    put("coveredQuantity", CurrencyConfig.roundQuantity(draft.coveredQuantity))
                } else {
                    put("coveredQuantity", JSONObject.NULL)
                }
                if (draft.originalUnitRate != null && draft.originalUnitRate.isFinite() && draft.originalUnitRate >= 0.0) {
                    put("originalUnitRate", CurrencyConfig.roundAmount(draft.originalUnitRate))
                } else {
                    put("originalUnitRate", JSONObject.NULL)
                }
                if (draft.originalInvoiceAmount != null && draft.originalInvoiceAmount.isFinite() && draft.originalInvoiceAmount >= 0.0) {
                    put("originalInvoiceAmount", CurrencyConfig.roundAmount(draft.originalInvoiceAmount))
                } else {
                    put("originalInvoiceAmount", JSONObject.NULL)
                }
                if (draft.invoiceTaxPercent != null && draft.invoiceTaxPercent.isFinite() && draft.invoiceTaxPercent in 0.0..100.0) {
                    put("invoiceTaxPercent", CurrencyConfig.roundAmount(draft.invoiceTaxPercent))
                } else {
                    put("invoiceTaxPercent", JSONObject.NULL)
                }
            }

            val request = Request.Builder()
                .url("$baseUrl/api/warranties/$warrantyId")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .patch(reqJson.toString().toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            executeJsonRequest(request) { json ->
                if (!json.optBoolean("fullFieldEditSupported", false)) {
                    throw RazorpayApiException(
                        503,
                        "LEGACY_WARRANTY_UPDATE_ENDPOINT",
                        "Deployed backend endpoint does not yet support full-field warranty updates."
                    )
                }
                val savedObj = json.optJSONObject("warranty")
                    ?: throw RazorpayApiException(502, "INVALID_WARRANTY_RESPONSE", "Server returned an invalid warranty update response.")
                parseWarrantyFromServerJson(savedObj, fallback = existingWarranty)
            }
        }
    }

    private fun parseWarrantyFromServerJson(
        savedObj: JSONObject,
        fallback: WarrantyCertificate?
    ): WarrantyCertificate {
        val savedTerms = buildList {
            val arr = savedObj.optJSONArray("selectedWarrantyTerms")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }
        val createdMs = savedObj.optLong("createdAtMillis", 0L)
        val createdTs = when {
            createdMs > 0L -> Timestamp(Date(createdMs))
            fallback?.createdAt != null -> fallback.createdAt
            else -> null
        }
        val updatedMs = savedObj.optLong("updatedAtMillis", System.currentTimeMillis())
        val updatedTs = Timestamp(Date(updatedMs))

        val parsedLineIndex = if (savedObj.has("sourceInvoiceLineIndex") && !savedObj.isNull("sourceInvoiceLineIndex")) {
            savedObj.optInt("sourceInvoiceLineIndex", -1).takeIf { it in 0..500 }
        } else {
            null
        }
        val parsedQty = if (savedObj.has("coveredQuantity") && !savedObj.isNull("coveredQuantity")) {
            savedObj.optDouble("coveredQuantity", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
        } else {
            null
        }
        val parsedRate = if (savedObj.has("originalUnitRate") && !savedObj.isNull("originalUnitRate")) {
            savedObj.optDouble("originalUnitRate", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
        } else {
            null
        }
        val parsedAmount = if (savedObj.has("originalInvoiceAmount") && !savedObj.isNull("originalInvoiceAmount")) {
            savedObj.optDouble("originalInvoiceAmount", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
        } else {
            null
        }
        val parsedTax = if (savedObj.has("invoiceTaxPercent") && !savedObj.isNull("invoiceTaxPercent")) {
            savedObj.optDouble("invoiceTaxPercent", Double.NaN).takeIf { it.isFinite() && it in 0.0..100.0 }
        } else {
            null
        }

        val base = fallback ?: WarrantyCertificate()
        return base.copy(
            id = savedObj.optString("id", base.id).ifBlank { base.id },
            userId = savedObj.optString("userId", base.userId),
            certificateNumber = savedObj.optString("certificateNumber", base.certificateNumber),
            customerId = savedObj.optString("customerId", base.customerId),
            customerName = savedObj.optString("customerName", base.customerName),
            customerCompanyName = savedObj.optString("customerCompanyName", base.customerCompanyName),
            customerPhone = savedObj.optString("customerPhone", base.customerPhone),
            customerEmail = savedObj.optString("customerEmail", base.customerEmail),
            customerAddress = savedObj.optString("customerAddress", base.customerAddress),
            productId = savedObj.optString("productId", base.productId),
            productName = savedObj.optString("productName", base.productName),
            productDescription = savedObj.optString("productDescription", base.productDescription),
            productSku = savedObj.optString("productSku", base.productSku),
            productUnit = savedObj.optString("productUnit", base.productUnit).ifBlank { "pcs" },
            durationYears = savedObj.optInt("durationYears", base.durationYears).coerceIn(1, 99),
            issueDate = savedObj.optString("issueDate", base.issueDate),
            startDate = savedObj.optString("startDate", base.startDate),
            expiryDate = savedObj.optString("expiryDate", base.expiryDate),
            selectedWarrantyTerms = if (savedObj.has("selectedWarrantyTerms")) savedTerms else base.selectedWarrantyTerms,
            notes = if (savedObj.has("notes")) savedObj.optString("notes", "") else base.notes,
            status = savedObj.optString("status", base.status).ifBlank { "ACTIVE" },
            entitlementType = savedObj.optString("entitlementType", base.entitlementType),
            entitlementPeriodId = savedObj.optString("entitlementPeriodId", base.entitlementPeriodId),
            idempotencyKey = savedObj.optString("idempotencyKey", base.idempotencyKey),
            sourceQuotationId = if (savedObj.has("sourceQuotationId")) savedObj.optString("sourceQuotationId", "") else base.sourceQuotationId,
            sourceInvoiceNumber = if (savedObj.has("sourceInvoiceNumber")) savedObj.optString("sourceInvoiceNumber", "") else base.sourceInvoiceNumber,
            sourceInvoiceLineIndex = parsedLineIndex,
            coveredQuantity = parsedQty,
            originalUnitRate = parsedRate,
            originalInvoiceAmount = parsedAmount,
            invoiceTaxPercent = parsedTax,
            createdAt = createdTs,
            updatedAt = updatedTs
        )
    }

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

            val startMs = SystemClock.elapsedRealtime()
            executeJsonRequest(request) { json ->
                val elapsedMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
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
                    mode = json.optString("mode", if (isTestModeKey(keyId)) "TEST" else "LIVE"),
                    reusedExistingOrder = json.optBoolean("reusedExistingOrder", false),
                    serverTimingMs = json.optLong("serverTimingMs", 0L),
                    clientDurationMs = elapsedMs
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

            val startMs = SystemClock.elapsedRealtime()
            withPaymentConfirmationRetry { executeJsonRequest(request) { json ->
                parseVerifyResponseJson(
                    json = json,
                    fallbackOrderId = payload.razorpayOrderId,
                    fallbackPaymentId = payload.razorpayPaymentId,
                    elapsedMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                )
            } }
        }
    }

    /**
     * Reconciles a pending or interrupted order directly with the backend (`GET /api/payment-status/:orderId`)
     * without requiring the Android SDK callback payload (server verifies capture status directly with Razorpay API).
     */
    suspend fun checkPaymentStatus(
        firebaseIdToken: String,
        orderId: String
    ): Result<RazorpayVerifyResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            val cleanOrderId = orderId.trim()
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again to check payment status.")
            }
            if (cleanOrderId.isBlank()) {
                throw RazorpayApiException(400, "MISSING_ORDER_ID", "Order ID is required to check payment status.")
            }

            val request = Request.Builder()
                .url("$baseUrl/api/payment-status/$cleanOrderId")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .get()
                .build()

            val startMs = SystemClock.elapsedRealtime()
            withPaymentConfirmationRetry { executeJsonRequest(request) { json ->
                parseVerifyResponseJson(
                    json = json,
                    fallbackOrderId = cleanOrderId,
                    fallbackPaymentId = "",
                    elapsedMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                )
            } }
        }
    }

    /**
     * Permanently deletes the signed-in account and its data (`POST /api/account/delete`).
     * The server call is safe to repeat after a lost response.
     */
    suspend fun deleteAccount(firebaseIdToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateApiBaseUrl(baseUrlProvider())
            if (firebaseIdToken.isBlank()) {
                throw RazorpayApiException(401, "UNAUTHENTICATED", "Please sign in again before deleting your account.")
            }
            val reqJson = JSONObject().apply { put("confirm", "DELETE") }
            val request = Request.Builder()
                .url("$baseUrl/api/account/delete")
                .addHeader("Authorization", "Bearer ${firebaseIdToken.trim()}")
                .addHeader("Accept", ACCEPT_HEADER)
                .addHeader("User-Agent", USER_AGENT_HEADER)
                .post(reqJson.toString().toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            // A large workspace takes longer to delete than the normal 20 s read timeout
            val patientClient = httpClient.newBuilder().readTimeout(60, TimeUnit.SECONDS).build()
            executeJsonRequest(request, patientClient) { json ->
                if (!json.optBoolean("deleted", false)) {
                    throw RazorpayApiException(502, "ACCOUNT_DELETE_NOT_CONFIRMED", "The server did not confirm the deletion. Please try again.")
                }
            }
        }
    }

    private fun parseVerifyResponseJson(
        json: JSONObject,
        fallbackOrderId: String,
        fallbackPaymentId: String,
        elapsedMs: Long
    ): RazorpayVerifyResponse {
        val parsedEntitlement = json.optJSONObject("entitlement")?.let {
            runCatching { parseEntitlementJson(it) }.getOrNull()
        }
        return RazorpayVerifyResponse(
            verified = json.optBoolean("verified", false),
            pending = json.optBoolean("pending", false),
            alreadyProcessed = json.optBoolean("alreadyProcessed", false),
            status = json.optString("status", "PENDING"),
            entitlementGrantStatus = json.optString("entitlementGrantStatus"),
            orderId = json.optString("orderId", fallbackOrderId),
            paymentId = json.optString("paymentId", fallbackPaymentId),
            planType = json.optString("planType"),
            amountInr = json.optDouble("amountInr", 0.0),
            creditsAdded = json.optInt("creditsAdded", 0),
            subscriptionPlan = json.optString("subscriptionPlan").takeIf { it.isNotBlank() },
            subscriptionStartedAtMillis = if (json.has("subscriptionStartedAtMillis")) {
                json.optLong("subscriptionStartedAtMillis")
            } else {
                null
            },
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
            purchasedCreditsTotal = if (json.has("purchasedCreditsTotal")) {
                json.optInt("purchasedCreditsTotal")
            } else {
                null
            },
            purchasedCreditsConsumed = if (json.has("purchasedCreditsConsumed")) {
                json.optInt("purchasedCreditsConsumed")
            } else {
                null
            },
            message = json.optString("message", "Payment verification complete."),
            entitlement = parsedEntitlement,
            serverTimingMs = json.optLong("serverTimingMs", 0L),
            clientDurationMs = elapsedMs
        )
    }

    private fun <T> executeJsonRequest(
        request: Request,
        client: OkHttpClient = httpClient,
        parser: (JSONObject) -> T
    ): T {
        val response = try {
            client.newCall(request).execute()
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
                val rawCode = errorObj?.optString("code").orEmpty().ifBlank { "HTTP_${res.code}" }
                val rawMessage = errorObj?.optString("message").orEmpty()
                val vercelErrorHeader = res.header("x-vercel-error").orEmpty()
                val isDomainNotFound = rawCode.equals("WARRANTY_NOT_FOUND", ignoreCase = true) ||
                    rawCode.equals("ORDER_NOT_FOUND", ignoreCase = true)
                val isRouteNotFound = res.code == 404 && !isDomainNotFound && (
                    rawCode.equals("ROUTE_NOT_FOUND", ignoreCase = true) ||
                        rawCode == "404" ||
                        rawCode.equals("HTTP_404", ignoreCase = true) ||
                        vercelErrorHeader.equals("NOT_FOUND", ignoreCase = true) ||
                        rawMessage.contains("Unsupported endpoint", ignoreCase = true) ||
                        rawMessage.contains("page could not be found", ignoreCase = true)
                    )
                val code = if (isRouteNotFound) "ROUTE_NOT_FOUND" else rawCode
                val message = when {
                    isRouteNotFound ->
                        "Backend endpoint ${request.method} ${request.url.encodedPath} is not available on $host (HTTP 404). Redeploy the updated functions/ backend to $host and retry."
                    rawMessage.isNotBlank() -> rawMessage
                    else -> when (res.code) {
                        401 -> "Session expired. Please sign in again."
                        403 -> QuotaPolicyHelper.QUOTA_EXCEEDED_MESSAGE
                        400 -> "Invalid request."
                        404 -> "Backend endpoint not found on $host (HTTP 404). Verify PAYMENT_API_BASE_URL points to your deployed BizQuote backend URL and redeploy functions/."
                        406 -> "Request rejected by $host (HTTP 406 Not Acceptable). PAYMENT_API_BASE_URL must point directly to your deployed BizQuote backend HTTPS URL."
                        503 -> "Backend service is not configured yet."
                        else -> "Server error (HTTP ${res.code}). Please try again."
                    }
                }
                val entitlementObj = errorObj?.optJSONObject("details")?.optJSONObject("entitlement")
                val parsedEntitlement = entitlementObj?.let { runCatching { parseEntitlementJson(it) }.getOrNull() }
                throw RazorpayApiException(res.code, code, message, entitlement = parsedEntitlement)
            }

            if (parsedJson == null) {
                val hint = if (contentType.contains("html", ignoreCase = true) || trimmedBody.startsWith("<")) {
                    "Received HTML instead of JSON from $host. Verify PAYMENT_API_BASE_URL points to your deployed BizQuote backend URL."
                } else {
                    "Unexpected non-JSON response from server ($host)."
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
        const val CONFIRMATION_MAX_ATTEMPTS = 3
        const val MONTHLY_PRICE_INR = 100
        const val PER_QUOTATION_PRICE_INR = 10

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
        private const val ACCEPT_HEADER = "application/json, */*;q=0.8"
        private const val USER_AGENT_HEADER = "BizQuote-Android/1.0"

        fun parseEntitlementJson(json: JSONObject): EntitlementSummary {
            val periodObj = json.optJSONObject("period")
            val premiumObj = json.optJSONObject("premium")
            val freeObj = json.optJSONObject("monthlyFree")
            val creditsObj = json.optJSONObject("purchasedCredits")

            val isPremiumActive = premiumObj?.optBoolean("active", false)
                ?: (json.optBoolean("unlimited", false) || json.optBoolean("isPremiumActive", false))
            val premiumStatus = premiumObj?.optString("status", if (isPremiumActive) "ACTIVE" else "NONE")
                ?: if (isPremiumActive) "ACTIVE" else "NONE"
            val freeAllowance = freeObj?.optInt("allowance", QuotaPolicyHelper.FREE_MONTHLY_LIMIT)
                ?: QuotaPolicyHelper.FREE_MONTHLY_LIMIT
            val freeUsed = freeObj?.optInt("used", 0) ?: 0
            val freeRemaining = freeObj?.optInt("remaining", (freeAllowance - freeUsed).coerceAtLeast(0))
                ?: (freeAllowance - freeUsed).coerceAtLeast(0)
            val creditsRemaining = creditsObj?.optInt("remaining", json.optInt("paidQuotationCredits", 0))
                ?: json.optInt("paidQuotationCredits", 0)
            val creditsConsumed = creditsObj?.optInt("consumed", 0) ?: 0
            val creditsTotal = creditsObj?.optInt("total", creditsRemaining + creditsConsumed)
                ?: (creditsRemaining + creditsConsumed)
            val totalAvailable = if (isPremiumActive || json.isNull("totalAvailableQuotations")) {
                null
            } else {
                json.optInt("totalAvailableQuotations", freeRemaining + creditsRemaining)
            }

            val warrantyObj = json.optJSONObject("warranty")
            val warrantyFreeObj = warrantyObj?.optJSONObject("monthlyFree")
            val warrantyAllowance = warrantyFreeObj?.optInt("allowance", QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT)
                ?: QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT
            val warrantyFreeUsed = warrantyFreeObj?.optInt("used", 0) ?: 0
            val warrantyFreeRemaining = warrantyFreeObj?.optInt("remaining", (warrantyAllowance - warrantyFreeUsed).coerceAtLeast(0))
                ?: (warrantyAllowance - warrantyFreeUsed).coerceAtLeast(0)
            val warrantyTotalCreated = warrantyFreeObj?.optInt("totalCreatedInPeriod", warrantyFreeUsed) ?: warrantyFreeUsed
            val canCreateWarranty = warrantyObj?.optBoolean("canCreateWarranty", isPremiumActive || warrantyFreeRemaining > 0)
                ?: (isPremiumActive || warrantyFreeRemaining > 0)

            return EntitlementSummary(
                periodId = periodObj?.optString("periodId").orEmpty().ifBlank { QuotaPolicyHelper.currentIstPeriodId() },
                periodStartMillis = periodObj?.optLong("periodStartMillis", 0L) ?: 0L,
                periodEndMillis = periodObj?.optLong("periodEndMillis", 0L) ?: 0L,
                effectivePlan = json.optString("effectivePlan", if (isPremiumActive) PLAN_MONTHLY_PREMIUM else "FREE"),
                isPremiumActive = isPremiumActive,
                isPremiumExpired = premiumStatus.equals("EXPIRED", ignoreCase = true),
                premiumStatus = premiumStatus,
                premiumStartedAtMillis = premiumObj?.optLong("startedAtMillis", json.optLong("subscriptionStartedAtMillis", 0L))
                    ?: json.optLong("subscriptionStartedAtMillis", 0L),
                premiumExpiresAtMillis = premiumObj?.optLong("expiresAtMillis", json.optLong("subscriptionExpiresAtMillis", 0L))
                    ?: json.optLong("subscriptionExpiresAtMillis", 0L),
                premiumRemainingDays = premiumObj?.optInt("remainingDays", 0) ?: 0,
                monthlyFreeAllowance = freeAllowance,
                monthlyFreeUsed = freeUsed,
                monthlyFreeRemaining = freeRemaining,
                totalCreatedInPeriod = freeObj?.optInt("totalCreatedInPeriod", freeUsed) ?: freeUsed,
                purchasedCreditsTotal = creditsTotal,
                purchasedCreditsConsumed = creditsConsumed,
                purchasedCreditsRemaining = creditsRemaining,
                totalAvailableQuotations = totalAvailable,
                canCreateQuotation = json.optBoolean("canCreateQuotation", isPremiumActive || freeRemaining > 0 || creditsRemaining > 0),
                warrantyFreeAllowance = warrantyAllowance,
                warrantyFreeUsed = warrantyFreeUsed,
                warrantyFreeRemaining = warrantyFreeRemaining,
                warrantyTotalCreatedInPeriod = warrantyTotalCreated,
                canCreateWarranty = canCreateWarranty,
                isServerSynced = true
            )
        }

        private val checkoutPreloaded = AtomicBoolean(false)

        val sharedHttpClient: OkHttpClient by lazy { defaultHttpClient() }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        /**
         * Lazily preloads Razorpay Standard Checkout WebView assets once per process when the
         * user opens Plans & Billing (not at cold app startup, avoiding Chromium startup crashes).
         */
        fun preloadCheckout(applicationContext: Context) {
            if (checkoutPreloaded.compareAndSet(false, true)) {
                runCatching {
                    Checkout.preload(applicationContext.applicationContext)
                }.onFailure {
                    checkoutPreloaded.set(false)
                }
            }
        }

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
                    "Deploy the BizQuote payment backend and set PAYMENT_API_BASE_URL in the Secrets panel."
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
            val normalized = listOf(
                "/api/create-order",
                "/api/verify-payment",
                "/api/entitlements",
                "/api/quotations",
                "/api/warranties",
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
                "Monthly Premium Subscription (₹100 / 30 Days)"
            } else {
                val safeQty = quantity.coerceIn(1, 20)
                if (safeQty == 1) "1 Quotation Credit (₹10)"
                else "$safeQty Quotation Credits (₹${safeQty * PER_QUOTATION_PRICE_INR})"
            }
        }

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
