package com.example.data

import android.content.Context
import com.example.R
import com.example.util.FormValidators
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Result of a restore: [failedCount] is above 0 when [summary] names records that were not saved. */
data class RestoreOutcome(
    val summary: String,
    val failedCount: Int
)

class BizQuoteRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireVerifiedUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId && uid.isNotBlank()) {
            "Authenticated user mismatch; refusing cross-user operation."
        }
        return uid
    }

    // The optional fields must never be stored as an empty default: rules that do not know a key
    // reject it, but a delete of an absent key is always accepted.
    private fun valueOrDelete(value: String): Any =
        value.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()

    private fun valueOrDelete(value: Double): Any =
        CurrencyConfig.roundAmount(value).takeIf { it > 0.0 } ?: FieldValue.delete()

    private fun toIsoDueDate(raw: String): String {
        if (raw.isBlank()) return ""
        val millis = requireNotNull(FormValidators.parseFlexibleDateMillis(raw)) {
            "Due date format is not recognized. Use YYYY-MM-DD, for example, 2026-12-31."
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    // 1. Observe Business Profile
    fun observeBusinessProfile(userId: String): Flow<BusinessProfile?> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots(MetadataChanges.INCLUDE)
                // Offline, an uncached profile looks absent. Wait for the server, or the form opens
                // blank and a save overwrites the real profile.
                .filterNot { !it.exists() && it.metadata.isFromCache }
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "users",
                        operation = "snapshot_get",
                        docCount = if (snapshot.exists()) 1 else 0,
                        estimatedBytes = if (snapshot.exists()) 4_096L else 0L,
                        isListenerEmission = true
                    )
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        BusinessProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    private fun mapCustomerDoc(doc: DocumentSnapshot): Customer? {
        val data = doc.data ?: return null
        return Customer(
            id = doc.id,
            userId = (data["userId"]?.toString()).orEmpty().trim(),
            name = (data["name"]?.toString()).orEmpty().trim(),
            companyName = (data["companyName"]?.toString()).orEmpty().trim(),
            phone = (data["phone"]?.toString()).orEmpty().trim(),
            email = (data["email"]?.toString()).orEmpty().trim(),
            address = (data["address"]?.toString()).orEmpty().trim(),
            taxId = (data["taxId"]?.toString()).orEmpty().trim(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun mapProductDoc(doc: DocumentSnapshot): Product? {
        val data = doc.data ?: return null
        return Product(
            id = doc.id,
            userId = (data["userId"] as? String).orEmpty(),
            name = (data["name"] as? String).orEmpty(),
            description = (data["description"] as? String).orEmpty(),
            unit = (data["unit"] as? String).orEmpty().ifBlank { "pcs" },
            rate = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(data["rate"], 0.0)),
            taxPercent = CurrencyConfig.roundAmount(
                CurrencyConfig.parseNumericSafely(data["taxPercent"], 0.0).coerceIn(0.0, 100.0)
            ),
            currency = CurrencyConfig.normalizeCode(data["currency"] as? String),
            sku = (data["sku"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun mapQuotationDoc(doc: DocumentSnapshot): Quotation? {
        val data = doc.data ?: return null
        val rawItems = (data["items"] as? List<*>)
            ?.mapNotNull { it as? Map<*, *> }
            ?.map { QuoteLineItem.fromMap(it) }
            ?: emptyList()
        val rawTerms = (data["selectedTerms"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        val rawInvoiceTerms = (data["invoiceTerms"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        val rawStatus = (data["status"] as? String).orEmpty().ifBlank { "SENT" }
        val invNo = (data["invoiceNumber"] as? String).orEmpty()
        val invDate = (data["invoiceDate"] as? String).orEmpty()
        val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val resolvedStatus = if (invNo.isNotBlank()) "INVOICED" else rawStatus

        return Quotation(
            id = doc.id,
            userId = (data["userId"] as? String).orEmpty(),
            quoteNumber = (data["quoteNumber"] as? String).orEmpty(),
            customerId = (data["customerId"] as? String).orEmpty(),
            customerName = (data["customerName"] as? String).orEmpty(),
            customerPhone = (data["customerPhone"] as? String).orEmpty(),
            customerEmail = (data["customerEmail"] as? String).orEmpty(),
            customerAddress = (data["customerAddress"] as? String).orEmpty(),
            status = resolvedStatus,
            validUntil = (data["validUntil"] as? String).orEmpty(),
            items = rawItems,
            selectedTerms = rawTerms,
            invoiceNumber = invNo,
            invoiceDate = invDate,
            invoiceTerms = rawInvoiceTerms,
            currency = CurrencyConfig.normalizeCode(data["currency"] as? String),
            subtotal = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(data["subtotal"], 0.0)),
            taxAmount = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(data["taxAmount"], 0.0)),
            discountAmount = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(data["discountAmount"], 0.0)),
            grandTotal = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(data["grandTotal"], 0.0)),
            notes = (data["notes"] as? String).orEmpty(),
            customerTaxId = (data["customerTaxId"] as? String).orEmpty(),
            amountReceived = CurrencyConfig.roundAmount(CurrencyConfig.parseNumericSafely(data["amountReceived"], 0.0)),
            dueDate = (data["dueDate"] as? String).orEmpty(),
            entitlementType = (data["entitlementType"] as? String).orEmpty(),
            entitlementPeriodId = (data["entitlementPeriodId"] as? String).orEmpty(),
            createdAt = createdTs,
            updatedAt = updatedTs
        )
    }

    private fun mapPaymentDoc(doc: DocumentSnapshot): RazorpayPayment? {
        val data = doc.data ?: return null
        val amountPaise = (data["amountPaise"] as? Number)?.toLong() ?: 0L
        val amountInr = (data["amountInr"] as? Number)?.toDouble()
            ?: (amountPaise / 100.0)
        return RazorpayPayment(
            id = doc.id,
            userId = (data["userId"] as? String).orEmpty(),
            razorpayOrderId = (data["razorpayOrderId"] as? String).orEmpty(),
            razorpayPaymentId = (data["razorpayPaymentId"] as? String).orEmpty(),
            receipt = (data["receipt"] as? String).orEmpty(),
            planType = (data["planType"] as? String).orEmpty().ifBlank { "MONTHLY_PREMIUM" },
            planTitle = (data["planTitle"] as? String).orEmpty(),
            quantity = (data["quantity"] as? Number)?.toInt() ?: 1,
            amountPaise = amountPaise,
            amountInr = amountInr,
            currency = (data["currency"] as? String).orEmpty().ifBlank { "INR" },
            creditsAdded = (data["creditsAdded"] as? Number)?.toInt() ?: 0,
            mode = (data["mode"] as? String).orEmpty().ifBlank { "TEST" },
            status = (data["status"] as? String).orEmpty().ifBlank { "CREATED" },
            entitlementGrantStatus = (data["entitlementGrantStatus"] as? String).orEmpty(),
            entitlementGrantedAtMillis = (data["entitlementGrantedAtMillis"] as? Number)?.toLong() ?: 0L,
            membershipStartsAtMillis = (data["membershipStartsAtMillis"] as? Number)?.toLong() ?: 0L,
            membershipExpiresAtMillis = (data["membershipExpiresAtMillis"] as? Number)?.toLong() ?: 0L,
            providerStatus = (data["providerStatus"] as? String).orEmpty(),
            lastVerificationError = (data["lastVerificationError"] as? String).orEmpty(),
            verifiedAtMillis = (data["verifiedAtMillis"] as? Number)?.toLong() ?: 0L,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    // 1b. Observe single-document dashboard aggregate (1 read instead of full collection scans)
    fun observeDashboardStats(userId: String): Flow<DashboardStats?> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/dashboard_stats/${DashboardStats.DOC_ID}"
        emitAll(
            db.collection("users").document(uid)
                .collection("dashboard_stats").document(DashboardStats.DOC_ID)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "dashboard_stats",
                        operation = "snapshot_get",
                        docCount = if (snapshot.exists()) 1 else 0,
                        estimatedBytes = if (snapshot.exists()) 512L else 0L,
                        isListenerEmission = true
                    )
                    val data = snapshot.data
                    if (!snapshot.exists() || data == null) null
                    else DashboardStats.fromMap(
                        data,
                        snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    // Non-fatal: legacy accounts may not have dashboard_stats/current yet.
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(null)
                    } else {
                        if (firestoreError != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(firestoreError, OperationType.GET, path)
                        }
                        emit(null)
                    }
                }
        )
    }

    // 2. Observe Customers (server-ordered and bounded)
    fun observeCustomers(
        userId: String,
        limit: Int = FirestoreQueryDefaults.CUSTOMERS_PAGE_SIZE
    ): Flow<List<Customer>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/customers"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("customers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "customers",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 512L,
                        isListenerEmission = true
                    )
                    snapshot.documents.mapNotNull(::mapCustomerDoc).sortedWith(
                        compareByDescending<Customer> { it.createdAt ?: Timestamp(0, 0) }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchCustomersPage(
        userId: String,
        pageSize: Int = FirestoreQueryDefaults.CUSTOMERS_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<Customer>> = try {
        val uid = requireVerifiedUid(userId)
        val safeLimit = pageSize.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        var query: Query = db.collection("users").document(uid).collection("customers")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(safeLimit)
        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc)
        }
        val snapshot = query.get().await()
        FirestoreReadMonitor.recordRead("customers", "page_get", snapshot.size(), snapshot.size().toLong() * 512L)
        Result.success(
            FirestorePage(
                items = snapshot.documents.mapNotNull(::mapCustomerDoc),
                lastVisible = snapshot.documents.lastOrNull(),
                hasMore = snapshot.size() >= safeLimit.toInt()
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/$userId/customers")
        Result.failure(e)
    }

    // 3. Observe Products (server-ordered and bounded)
    fun observeProducts(
        userId: String,
        limit: Int = FirestoreQueryDefaults.PRODUCTS_PAGE_SIZE
    ): Flow<List<Product>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/products"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("products")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "products",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 512L,
                        isListenerEmission = true
                    )
                    snapshot.documents.mapNotNull(::mapProductDoc)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchProductsPage(
        userId: String,
        pageSize: Int = FirestoreQueryDefaults.PRODUCTS_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<Product>> = try {
        val uid = requireVerifiedUid(userId)
        val safeLimit = pageSize.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        var query: Query = db.collection("users").document(uid).collection("products")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(safeLimit)
        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc)
        }
        val snapshot = query.get().await()
        FirestoreReadMonitor.recordRead("products", "page_get", snapshot.size(), snapshot.size().toLong() * 512L)
        Result.success(
            FirestorePage(
                items = snapshot.documents.mapNotNull(::mapProductDoc),
                lastVisible = snapshot.documents.lastOrNull(),
                hasMore = snapshot.size() >= safeLimit.toInt()
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/$userId/products")
        Result.failure(e)
    }

    // 4. Observe Terms & Conditions (server-ordered and bounded)
    fun observeTerms(
        userId: String,
        limit: Int = FirestoreQueryDefaults.TERMS_LIMIT
    ): Flow<List<TermCondition>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/terms"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("terms")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "terms",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 384L,
                        isListenerEmission = true
                    )
                    snapshot.toObjects(
                        TermCondition::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // 5. Observe Quotations (server-ordered head page with bounded limit)
    fun observeQuotations(
        userId: String,
        limit: Int = FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE
    ): Flow<List<Quotation>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/quotations"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("quotations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "quotations",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 1_536L,
                        isListenerEmission = true
                    )
                    snapshot.documents.mapNotNull(::mapQuotationDoc)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchQuotationsPage(
        userId: String,
        pageSize: Int = FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<Quotation>> = try {
        val uid = requireVerifiedUid(userId)
        val safeLimit = pageSize.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        var query: Query = db.collection("users").document(uid).collection("quotations")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(safeLimit)
        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc)
        }
        val snapshot = query.get().await()
        FirestoreReadMonitor.recordRead("quotations", "page_get", snapshot.size(), snapshot.size().toLong() * 1_536L)
        Result.success(
            FirestorePage(
                items = snapshot.documents.mapNotNull(::mapQuotationDoc),
                lastVisible = snapshot.documents.lastOrNull(),
                hasMore = snapshot.size() >= safeLimit.toInt()
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/$userId/quotations")
        Result.failure(e)
    }

    suspend fun fetchQuotationById(userId: String, quotationId: String): Result<Quotation?> = try {
        val uid = requireVerifiedUid(userId)
        require(quotationId.isNotBlank()) { "Quotation ID is required." }
        val doc = db.collection("users").document(uid).collection("quotations")
            .document(quotationId).get().await()
        FirestoreReadMonitor.recordRead("quotations", "get_by_id", if (doc.exists()) 1 else 0, 1_536L)
        Result.success(if (doc.exists()) mapQuotationDoc(doc) else null)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$userId/quotations/$quotationId")
        Result.failure(e)
    }

    /**
     * One-shot bounded paginated fetch for CSV export (never opens a live listener).
     * Caps max pages to avoid runaway reads on exceptionally large accounts.
     */
    suspend fun fetchAllQuotationsForExport(
        userId: String,
        maxPages: Int = 20
    ): Result<List<Quotation>> = try {
        val uid = requireVerifiedUid(userId)
        val collected = mutableListOf<Quotation>()
        var cursor: DocumentSnapshot? = null
        var page = 0
        while (page < maxPages) {
            val res = fetchQuotationsPage(
                userId = uid,
                pageSize = FirestoreQueryDefaults.EXPORT_PAGE_SIZE,
                startAfterDoc = cursor
            ).getOrThrow()
            collected.addAll(res.items)
            cursor = res.lastVisible
            page++
            if (!res.hasMore || cursor == null) break
        }
        Result.success(collected)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // 6. Observe Server-Verified Razorpay Payments (server-ordered and bounded)
    fun observePayments(
        userId: String,
        limit: Int = FirestoreQueryDefaults.PAYMENTS_PAGE_SIZE
    ): Flow<List<RazorpayPayment>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/payments"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("payments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "payments",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 512L,
                        isListenerEmission = true
                    )
                    snapshot.documents.mapNotNull(::mapPaymentDoc)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // 6b. Observe Current IST Month Usage Counter (/users/{uid}/monthly_usage/{YYYY-MM})
    fun observeMonthlyUsage(userId: String, periodId: String): Flow<MonthlyUsageRecord?> = flow {
        val uid = requireVerifiedUid(userId)
        val cleanPeriodId = periodId.trim().ifBlank { QuotaPolicyHelper.currentIstPeriodId() }
        val path = "users/$uid/monthly_usage/$cleanPeriodId"
        emitAll(
            db.collection("users").document(uid)
                .collection("monthly_usage").document(cleanPeriodId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else {
                        val data = snapshot.data ?: return@map null
                        MonthlyUsageRecord(
                            id = snapshot.id,
                            userId = (data["userId"] as? String).orEmpty(),
                            periodId = (data["periodId"] as? String).orEmpty().ifBlank { cleanPeriodId },
                            timezone = (data["timezone"] as? String).orEmpty().ifBlank { QuotaPolicyHelper.IST_TIMEZONE },
                            periodStartMillis = (data["periodStartMillis"] as? Number)?.toLong() ?: 0L,
                            periodEndMillis = (data["periodEndMillis"] as? Number)?.toLong() ?: 0L,
                            freeAllowance = (data["freeAllowance"] as? Number)?.toInt() ?: QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
                            freeUsed = (data["freeUsed"] as? Number)?.toInt() ?: 0,
                            freeRemaining = (data["freeRemaining"] as? Number)?.toInt() ?: QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
                            totalCreatedInPeriod = (data["totalCreatedInPeriod"] as? Number)?.toInt() ?: 0,
                            premiumCreatedInPeriod = (data["premiumCreatedInPeriod"] as? Number)?.toInt() ?: 0,
                            creditCreatedInPeriod = (data["creditCreatedInPeriod"] as? Number)?.toInt() ?: 0,
                            createdAt = snapshot.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // 6c. Observe Separate Warranty Terms & Conditions (server-ordered and bounded)
    fun observeWarrantyTerms(
        userId: String,
        limit: Int = FirestoreQueryDefaults.TERMS_LIMIT
    ): Flow<List<WarrantyTerm>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/warranty_terms"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("warranty_terms")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "warranty_terms",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 384L,
                        isListenerEmission = true
                    )
                    snapshot.documents.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        WarrantyTerm(
                            id = doc.id,
                            userId = (data["userId"] as? String).orEmpty(),
                            title = (data["title"] as? String).orEmpty(),
                            content = (data["content"] as? String).orEmpty(),
                            defaultSelected = (data["defaultSelected"] as? Boolean) ?: true,
                            isActive = (data["isActive"] as? Boolean) ?: true,
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveWarrantyTerm(userId: String, term: WarrantyTerm): Result<Unit> {
        var docPath = "users/$userId/warranty_terms"
        return try {
            val uid = requireVerifiedUid(userId)
            val errors = FormValidators.validateTermForm(
                title = term.title,
                content = term.content
            )
            if (errors.isNotEmpty()) {
                return Result.failure(IllegalArgumentException(errors.values.first()))
            }
            val cleanTitle = term.title.trim().take(120)
            val cleanContent = term.content.trim().take(1000)

            val colRef = db.collection("users").document(uid).collection("warranty_terms")
            val mutableMap = mapOf<String, Any>(
                "title" to cleanTitle,
                "content" to cleanContent,
                "defaultSelected" to term.defaultSelected,
                "isActive" to term.isActive,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (term.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val createMap = mutableMap + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            } else {
                val docRef = colRef.document(term.id)
                docPath = docRef.path
                docRef.update(mutableMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (term.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteWarrantyTerm(userId: String, termId: String): Result<Unit> {
        var docPath = "users/$userId/warranty_terms/$termId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(termId.isNotBlank()) { "Warranty term ID is required." }
            val docRef = db.collection("users").document(uid).collection("warranty_terms").document(termId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultWarrantyTerms(userId: String): Result<Unit> {
        return try {
            val uid = requireVerifiedUid(userId)
            saveWarrantyTerm(
                uid,
                WarrantyTerm(
                    title = "Manufacturing Defect Coverage",
                    content = "Covers defects in materials and workmanship under normal intended use during the stated warranty period.",
                    defaultSelected = true,
                    isActive = true
                )
            )
            saveWarrantyTerm(
                uid,
                WarrantyTerm(
                    title = "Exclusions",
                    content = "Does not cover physical impact damage, water/fire exposure, unauthorized repair, or normal wear and tear.",
                    defaultSelected = true,
                    isActive = true
                )
            )
            saveWarrantyTerm(
                uid,
                WarrantyTerm(
                    title = "Warranty Claim Process",
                    content = "Present this warranty certificate along with proof of purchase to request inspection, repair, or replacement.",
                    defaultSelected = true,
                    isActive = true
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseOptionalDouble(raw: Any?): Double? {
        return when (raw) {
            null -> null
            is Number -> raw.toDouble().takeIf { it.isFinite() }
            is String -> raw.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it.isFinite() }
            else -> null
        }
    }

    private fun parseOptionalInt(raw: Any?): Int? {
        return when (raw) {
            null -> null
            is Number -> raw.toInt()
            is String -> raw.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
            else -> null
        }
    }

    private fun mapWarrantyDoc(doc: DocumentSnapshot): WarrantyCertificate? {
        val data = doc.data ?: return null
        val termsList = (data["selectedWarrantyTerms"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        return WarrantyCertificate(
            id = doc.id,
            userId = (data["userId"] as? String).orEmpty(),
            certificateNumber = (data["certificateNumber"] as? String).orEmpty(),
            customerId = (data["customerId"] as? String).orEmpty(),
            customerName = (data["customerName"] as? String).orEmpty(),
            customerCompanyName = (data["customerCompanyName"] as? String).orEmpty(),
            customerPhone = (data["customerPhone"] as? String).orEmpty(),
            customerEmail = (data["customerEmail"] as? String).orEmpty(),
            customerAddress = (data["customerAddress"] as? String).orEmpty(),
            productId = (data["productId"] as? String).orEmpty(),
            productName = (data["productName"] as? String).orEmpty(),
            productDescription = (data["productDescription"] as? String).orEmpty(),
            productSku = (data["productSku"] as? String).orEmpty(),
            productUnit = (data["productUnit"] as? String).orEmpty().ifBlank { "pcs" },
            durationYears = parseOptionalInt(data["durationYears"])?.coerceIn(1, 99) ?: 1,
            issueDate = (data["issueDate"] as? String).orEmpty(),
            startDate = (data["startDate"] as? String).orEmpty(),
            expiryDate = (data["expiryDate"] as? String).orEmpty(),
            selectedWarrantyTerms = termsList,
            notes = (data["notes"] as? String).orEmpty(),
            status = (data["status"] as? String).orEmpty().ifBlank { "ACTIVE" },
            entitlementType = (data["entitlementType"] as? String).orEmpty(),
            entitlementPeriodId = (data["entitlementPeriodId"] as? String).orEmpty(),
            idempotencyKey = (data["idempotencyKey"] as? String).orEmpty(),
            sourceQuotationId = (data["sourceQuotationId"] as? String).orEmpty(),
            sourceInvoiceNumber = (data["sourceInvoiceNumber"] as? String).orEmpty(),
            sourceInvoiceLineIndex = parseOptionalInt(data["sourceInvoiceLineIndex"])
                ?.takeIf { it in 0..500 },
            coveredQuantity = parseOptionalDouble(data["coveredQuantity"])
                ?.takeIf { it > 0.0 },
            originalUnitRate = parseOptionalDouble(data["originalUnitRate"])
                ?.takeIf { it >= 0.0 },
            originalInvoiceAmount = parseOptionalDouble(data["originalInvoiceAmount"])
                ?.takeIf { it >= 0.0 },
            invoiceTaxPercent = parseOptionalDouble(data["invoiceTaxPercent"])
                ?.takeIf { it in 0.0..100.0 },
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    // 6d. Observe Issued Warranty Certificates (server-ordered and bounded)
    fun observeWarranties(
        userId: String,
        limit: Int = FirestoreQueryDefaults.WARRANTIES_PAGE_SIZE
    ): Flow<List<WarrantyCertificate>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/warranties"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("warranties")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "warranties",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 1_024L,
                        isListenerEmission = true
                    )
                    snapshot.documents.mapNotNull(::mapWarrantyDoc)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchWarrantiesPage(
        userId: String,
        pageSize: Int = FirestoreQueryDefaults.WARRANTIES_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<WarrantyCertificate>> = try {
        val uid = requireVerifiedUid(userId)
        val safeLimit = pageSize.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        var query: Query = db.collection("users").document(uid).collection("warranties")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(safeLimit)
        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc)
        }
        val snapshot = query.get().await()
        FirestoreReadMonitor.recordRead("warranties", "page_get", snapshot.size(), snapshot.size().toLong() * 1_024L)
        Result.success(
            FirestorePage(
                items = snapshot.documents.mapNotNull(::mapWarrantyDoc),
                lastVisible = snapshot.documents.lastOrNull(),
                hasMore = snapshot.size() >= safeLimit.toInt()
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/$userId/warranties")
        Result.failure(e)
    }

    /**
     * Updates all user-editable fields of an existing warranty certificate in place within the
     * 7-day editing window anchored on `createdAt`.
     * Preserves immutable identity/system fields (`id`, `userId`, `createdAt`, `entitlementType`,
     * `entitlementPeriodId`, `idempotencyKey`) and NEVER modifies original quotation, invoice,
     * customer/product catalog, or payment records.
     * Enforced server-side by `firestore.rules` (`request.time <= existing().createdAt + duration.value(7, 'd')`).
     */
    suspend fun updateWarranty(
        userId: String,
        existingWarranty: WarrantyCertificate,
        draft: WarrantyEditDraft,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<WarrantyCertificate> {
        var docPath = "users/$userId/warranties/${existingWarranty.id}"
        return try {
            val uid = requireVerifiedUid(userId)
            val warrantyId = existingWarranty.id.trim()
            require(warrantyId.isNotBlank()) { "Warranty certificate ID is required." }

            if (!existingWarranty.isEditableWithin7Days(nowMillis)) {
                return Result.failure(IllegalStateException(WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE))
            }

            val validationError = WarrantyInvoiceResolver.validateFullEdit(draft)
            if (validationError != null) {
                return Result.failure(IllegalArgumentException(validationError))
            }

            val updated = existingWarranty.withFullEdit(draft, nowMillis)
            val docRef = db.collection("users").document(uid)
                .collection("warranties").document(warrantyId)
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "certificateNumber" to updated.certificateNumber,
                "customerId" to updated.customerId,
                "customerName" to updated.customerName,
                "customerCompanyName" to updated.customerCompanyName,
                "customerPhone" to updated.customerPhone,
                "customerEmail" to updated.customerEmail,
                "customerAddress" to updated.customerAddress,
                "productId" to updated.productId,
                "productName" to updated.productName,
                "productDescription" to updated.productDescription,
                "productSku" to updated.productSku,
                "productUnit" to updated.productUnit,
                "durationYears" to updated.durationYears,
                "issueDate" to updated.issueDate,
                "startDate" to updated.startDate,
                "expiryDate" to updated.expiryDate,
                "selectedWarrantyTerms" to updated.selectedWarrantyTerms,
                "notes" to updated.notes,
                "status" to updated.status,
                "sourceQuotationId" to updated.sourceQuotationId,
                "sourceInvoiceNumber" to updated.sourceInvoiceNumber,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // Handle optional numeric fields cleanly: never coerce missing values to 0.
            // Use FieldValue.delete() ONLY when an existing saved value was explicitly cleared.
            if (updated.sourceInvoiceLineIndex != null) {
                payload["sourceInvoiceLineIndex"] = updated.sourceInvoiceLineIndex
            } else if (existingWarranty.sourceInvoiceLineIndex != null) {
                payload["sourceInvoiceLineIndex"] = FieldValue.delete()
            }

            if (updated.coveredQuantity != null) {
                payload["coveredQuantity"] = updated.coveredQuantity
            } else if (existingWarranty.coveredQuantity != null) {
                payload["coveredQuantity"] = FieldValue.delete()
            }

            if (updated.originalUnitRate != null) {
                payload["originalUnitRate"] = updated.originalUnitRate
            } else if (existingWarranty.originalUnitRate != null) {
                payload["originalUnitRate"] = FieldValue.delete()
            }

            if (updated.originalInvoiceAmount != null) {
                payload["originalInvoiceAmount"] = updated.originalInvoiceAmount
            } else if (existingWarranty.originalInvoiceAmount != null) {
                payload["originalInvoiceAmount"] = FieldValue.delete()
            }

            if (updated.invoiceTaxPercent != null) {
                payload["invoiceTaxPercent"] = updated.invoiceTaxPercent
            } else if (existingWarranty.invoiceTaxPercent != null) {
                payload["invoiceTaxPercent"] = FieldValue.delete()
            }

            docRef.update(payload).await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            val isPermissionDenied = e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            if (isPermissionDenied && !existingWarranty.isEditableWithin7Days(System.currentTimeMillis())) {
                Result.failure(IllegalStateException(WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE))
            } else {
                Result.failure(e)
            }
        }
    }

    /**
     * Convenience overload delegating to full-draft update when a full updated certificate is passed.
     */
    suspend fun updateWarranty(
        userId: String,
        updatedWarranty: WarrantyCertificate
    ): Result<WarrantyCertificate> {
        return updateWarranty(
            userId = userId,
            existingWarranty = updatedWarranty,
            draft = WarrantyEditDraft.fromWarranty(updatedWarranty)
        )
    }

    /**
     * One-time fallback attach of historical invoice snapshot fields on a newly created warranty
     * certificate if an older backend deployment did not persist them during POST /api/warranties.
     */
    suspend fun attachInitialWarrantyInvoiceSnapshot(
        userId: String,
        warrantyId: String,
        warranty: WarrantyCertificate
    ): Result<Unit> {
        var docPath = "users/$userId/warranties/$warrantyId"
        return try {
            val uid = requireVerifiedUid(userId)
            if (warrantyId.isBlank() || !warranty.hasStoredInvoiceSnapshot()) {
                return Result.success(Unit)
            }
            val docRef = db.collection("users").document(uid)
                .collection("warranties").document(warrantyId)
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "sourceQuotationId" to warranty.sourceQuotationId.trim().take(128),
                "sourceInvoiceNumber" to warranty.sourceInvoiceNumber.trim().take(50),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            warranty.sourceInvoiceLineIndex?.takeIf { it >= 0 }?.let {
                payload["sourceInvoiceLineIndex"] = it
            }
            warranty.coveredQuantity?.takeIf { it.isFinite() && it > 0.0 }?.let {
                payload["coveredQuantity"] = CurrencyConfig.roundQuantity(it)
            }
            warranty.originalUnitRate?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                payload["originalUnitRate"] = CurrencyConfig.roundAmount(it)
            }
            warranty.originalInvoiceAmount?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                payload["originalInvoiceAmount"] = CurrencyConfig.roundAmount(it)
            }
            warranty.invoiceTaxPercent?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                payload["invoiceTaxPercent"] = CurrencyConfig.roundAmount(it)
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWarranty(userId: String, warrantyId: String): Result<Unit> {
        var docPath = "users/$userId/warranties/$warrantyId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(warrantyId.isNotBlank()) { "Warranty certificate ID is required." }
            val docRef = db.collection("users").document(uid).collection("warranties").document(warrantyId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // 6e. Observe Current IST Month Warranty Usage Counter (/users/{uid}/warranty_monthly_usage/{YYYY-MM})
    fun observeWarrantyMonthlyUsage(userId: String, periodId: String): Flow<WarrantyMonthlyUsageRecord?> = flow {
        val uid = requireVerifiedUid(userId)
        val cleanPeriodId = periodId.trim().ifBlank { QuotaPolicyHelper.currentIstPeriodId() }
        val path = "users/$uid/warranty_monthly_usage/$cleanPeriodId"
        emitAll(
            db.collection("users").document(uid)
                .collection("warranty_monthly_usage").document(cleanPeriodId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else {
                        val data = snapshot.data ?: return@map null
                        WarrantyMonthlyUsageRecord(
                            id = snapshot.id,
                            userId = (data["userId"] as? String).orEmpty(),
                            periodId = (data["periodId"] as? String).orEmpty().ifBlank { cleanPeriodId },
                            timezone = (data["timezone"] as? String).orEmpty().ifBlank { QuotaPolicyHelper.IST_TIMEZONE },
                            periodStartMillis = (data["periodStartMillis"] as? Number)?.toLong() ?: 0L,
                            periodEndMillis = (data["periodEndMillis"] as? Number)?.toLong() ?: 0L,
                            freeAllowance = (data["freeAllowance"] as? Number)?.toInt()
                                ?: QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT,
                            freeUsed = (data["freeUsed"] as? Number)?.toInt() ?: 0,
                            freeRemaining = (data["freeRemaining"] as? Number)?.toInt()
                                ?: QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT,
                            totalCreatedInPeriod = (data["totalCreatedInPeriod"] as? Number)?.toInt() ?: 0,
                            premiumCreatedInPeriod = (data["premiumCreatedInPeriod"] as? Number)?.toInt() ?: 0,
                            createdAt = snapshot.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // Save or Update Business Profile (subscription entitlements are strictly server-managed)
    suspend fun saveBusinessProfile(
        userId: String,
        profile: BusinessProfile
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireVerifiedUid(userId)
            val profileErrors = FormValidators.validateBusinessProfileForm(
                businessName = profile.businessName.trim().ifBlank { "My Business" },
                tagline = profile.tagline,
                phone = profile.phone,
                email = profile.email,
                address = profile.address,
                taxId = profile.taxId,
                website = profile.website,
                bankDetails = profile.bankDetails,
                quotePrefix = profile.quotePrefix.trim().ifBlank { "QT-" },
                currencySymbol = CurrencyConfig.SYMBOL_INR
            )
            if (profileErrors.isNotEmpty()) {
                return Result.failure(IllegalArgumentException(profileErrors.values.first()))
            }
            FormValidators.validateUpiId(profile.upiId).errorMessage?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            val cleanUpiId = profile.upiId.trim()
            val cleanAccentColor = profile.accentColorHex.trim().take(9)
            val cleanName = profile.businessName.trim().ifBlank { "My Business" }.take(120)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()

            val mutableFields = mapOf<String, Any?>(
                "businessName" to cleanName,
                "tagline" to profile.tagline.trim().take(150),
                "email" to profile.email.trim().take(120),
                "phone" to profile.phone.trim().take(40),
                "address" to profile.address.trim().take(300),
                "taxId" to profile.taxId.trim().take(60),
                "website" to profile.website.trim().take(120),
                "bankDetails" to profile.bankDetails.trim().take(400),
                "quotePrefix" to profile.quotePrefix.trim().ifBlank { "QT-" }.take(20),
                "currency" to CurrencyConfig.CODE_INR,
                "currencySymbol" to CurrencyConfig.SYMBOL_INR,
                "passwordPin" to profile.passwordPin.trim().take(120),
                "logoBase64" to profile.logoBase64.take(120000),
                "signatureBase64" to profile.signatureBase64.take(120000),
                "headerBase64" to profile.headerBase64.take(120000),
                "footerBase64" to profile.footerBase64.take(120000),
                "onlyShowHeaderFooter" to profile.onlyShowHeaderFooter,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (snapshot.exists()) {
                docRef.update(
                    mutableFields + mapOf(
                        "upiId" to valueOrDelete(cleanUpiId),
                        "accentColorHex" to valueOrDelete(cleanAccentColor)
                    )
                ).await()
            } else {
                val optionalFields = mapOf(
                    "upiId" to cleanUpiId,
                    "accentColorHex" to cleanAccentColor
                ).filterValues { it.isNotEmpty() }
                val createPayload = mutableFields + optionalFields + mapOf(
                    "userId" to uid,
                    "subscriptionPlan" to "FREE",
                    "subscriptionStartedAtMillis" to 0L,
                    "subscriptionExpiresAtMillis" to 0L,
                    "paidQuotationCredits" to 0,
                    "purchasedCreditsTotal" to 0,
                    "purchasedCreditsConsumed" to 0,
                    "entitlementUpdatedAtMillis" to 0L,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // Change Password / Account Security PIN
    suspend fun changePasswordPin(
        userId: String,
        currentProfile: BusinessProfile?,
        oldPasswordInput: String,
        newPasswordInput: String
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireVerifiedUid(userId)
            val existingPin = currentProfile?.passwordPin.orEmpty()
            if (existingPin.isNotBlank() && existingPin != oldPasswordInput.trim()) {
                return Result.failure(IllegalArgumentException("Current password does not match."))
            }
            val cleanNewPin = newPasswordInput.trim()
            require(cleanNewPin.length in 4..60) {
                "New password must be between 4 and 60 characters."
            }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "passwordPin" to cleanNewPin,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "businessName" to (auth.currentUser?.displayName?.take(120) ?: "My Business"),
                        "email" to (auth.currentUser?.email?.take(120).orEmpty()),
                        "passwordPin" to cleanNewPin,
                        "quotePrefix" to "QT-",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // Customer CRUD
    suspend fun saveCustomer(userId: String, customer: Customer): Result<Unit> {
        var docPath = "users/$userId/customers"
        return try {
            val uid = requireVerifiedUid(userId)
            val customerErrors = FormValidators.validateCustomerForm(
                name = customer.name,
                companyName = customer.companyName,
                phone = customer.phone,
                email = customer.email,
                address = customer.address,
                taxId = customer.taxId
            )
            if (customerErrors.isNotEmpty()) {
                return Result.failure(IllegalArgumentException(customerErrors.values.first()))
            }
            val cleanName = customer.name.trim().take(120)
            val cleanPhone = customer.phone.trim().take(40)

            val colRef = db.collection("users").document(uid).collection("customers")
            val mutableMap = mapOf<String, Any?>(
                "name" to cleanName,
                "companyName" to customer.companyName.trim().take(120),
                "phone" to cleanPhone,
                "email" to customer.email.trim().take(120),
                "address" to customer.address.trim().take(300),
                "taxId" to customer.taxId.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (customer.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val createMap = mutableMap + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            } else {
                val docRef = colRef.document(customer.id)
                docPath = docRef.path
                docRef.update(mutableMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (customer.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(userId: String, customerId: String): Result<Unit> {
        var docPath = "users/$userId/customers/$customerId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(customerId.isNotBlank()) { "Customer ID is required." }
            val docRef = db.collection("users").document(uid).collection("customers").document(customerId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Product CRUD
    suspend fun saveProduct(userId: String, product: Product): Result<Unit> {
        var docPath = "users/$userId/products"
        return try {
            val uid = requireVerifiedUid(userId)
            val productErrors = FormValidators.validateProductForm(
                name = product.name,
                unit = product.unit.ifBlank { "pcs" },
                rateText = product.rate.toString(),
                taxText = product.taxPercent.toString(),
                sku = product.sku,
                description = product.description
            )
            if (productErrors.isNotEmpty()) {
                return Result.failure(IllegalArgumentException(productErrors.values.first()))
            }
            val cleanName = product.name.trim().take(120)
            val cleanUnit = product.unit.trim().ifBlank { "pcs" }.take(30)
            val safeRate = CurrencyConfig.roundAmount(product.rate)
            val safeTax = CurrencyConfig.roundAmount(product.taxPercent.coerceIn(0.0, 100.0))

            val colRef = db.collection("users").document(uid).collection("products")
            val mutableMap = mapOf<String, Any?>(
                "name" to cleanName,
                "description" to product.description.trim().take(400),
                "unit" to cleanUnit,
                "rate" to safeRate,
                "taxPercent" to safeTax,
                "currency" to CurrencyConfig.CODE_INR,
                "sku" to product.sku.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (product.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val createMap = mutableMap + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            } else {
                val docRef = colRef.document(product.id)
                docPath = docRef.path
                docRef.update(mutableMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (product.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        var docPath = "users/$userId/products/$productId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(productId.isNotBlank()) { "Product ID is required." }
            val docRef = db.collection("users").document(uid).collection("products").document(productId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Term & Condition CRUD
    suspend fun saveTerm(userId: String, term: TermCondition): Result<Unit> {
        var docPath = "users/$userId/terms"
        return try {
            val uid = requireVerifiedUid(userId)
            val termErrors = FormValidators.validateTermForm(
                title = term.title,
                content = term.content
            )
            if (termErrors.isNotEmpty()) {
                return Result.failure(IllegalArgumentException(termErrors.values.first()))
            }
            val cleanTitle = term.title.trim().take(120)
            val cleanContent = term.content.trim().take(1000)

            val colRef = db.collection("users").document(uid).collection("terms")
            val cleanTermType = if (term.termType.equals("INVOICE", ignoreCase = true)) "INVOICE" else "QUOTATION"
            val mutableMap = mapOf<String, Any?>(
                "title" to cleanTitle,
                "content" to cleanContent,
                "defaultSelected" to term.defaultSelected,
                "termType" to cleanTermType,
                "fontStyle" to term.fontStyle.trim().ifBlank { "NORMAL" }.take(30),
                "fontColor" to term.fontColor.trim().ifBlank { "#0F172A" }.take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (term.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val createMap = mutableMap + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            } else {
                val docRef = colRef.document(term.id)
                docPath = docRef.path
                docRef.update(mutableMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (term.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteTerm(userId: String, termId: String): Result<Unit> {
        var docPath = "users/$userId/terms/$termId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(termId.isNotBlank()) { "Term ID is required." }
            val docRef = db.collection("users").document(uid).collection("terms").document(termId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Quotation CRUD
    /**
     * Saves an edit. The payment fields are written only with [includePayment] (restore), because an
     * edit started before a payment was recorded on another device would otherwise undo it.
     */
    suspend fun saveQuotation(
        userId: String,
        quotation: Quotation,
        includePayment: Boolean = false
    ): Result<Quotation> {
        var docPath = "users/$userId/quotations"
        return try {
            val uid = requireVerifiedUid(userId)
            val quoteErrors = FormValidators.validateQuotationForm(
                hasCustomer = quotation.customerName.isNotBlank(),
                quoteNumber = quotation.quoteNumber.ifBlank { "QT-${System.currentTimeMillis() % 100000}" },
                validUntil = quotation.validUntil,
                itemsCount = quotation.items.size,
                discountText = quotation.discountAmount.toString(),
                subtotalPlusTax = (quotation.subtotal + quotation.taxAmount).coerceAtLeast(0.0),
                notes = quotation.notes
            )
            if (quoteErrors.isNotEmpty()) {
                return Result.failure(IllegalArgumentException(quoteErrors.values.first()))
            }

            val colRef = db.collection("users").document(uid).collection("quotations")
            val cleanQuoteNo = quotation.quoteNumber.trim().ifBlank { "QT-${System.currentTimeMillis() % 100000}" }.take(50)
            val cleanStatus = if (quotation.status in listOf("DRAFT", "SENT", "ACCEPTED", "INVOICED", "REJECTED", "DECLINED")) {
                quotation.status
            } else {
                "SENT"
            }

            val serializedItems = quotation.items.take(50).map { it.toMap() }
            val serializedTerms = quotation.selectedTerms.take(30).map { it.trim().take(1000) }.filter { it.isNotBlank() }
            val serializedInvoiceTerms = quotation.invoiceTerms.take(30).map { it.trim().take(1000) }.filter { it.isNotBlank() }

            val mutableMap = mapOf<String, Any?>(
                "quoteNumber" to cleanQuoteNo,
                "customerId" to quotation.customerId.ifBlank { "custom_client" }.take(128),
                "customerName" to quotation.customerName.trim().take(120),
                "customerPhone" to quotation.customerPhone.trim().take(40),
                "customerEmail" to quotation.customerEmail.trim().take(120),
                "customerAddress" to quotation.customerAddress.trim().take(300),
                "status" to cleanStatus,
                "validUntil" to quotation.validUntil.trim().take(40),
                "items" to serializedItems,
                "selectedTerms" to serializedTerms,
                "invoiceNumber" to quotation.invoiceNumber.trim().take(50),
                "invoiceDate" to quotation.invoiceDate.trim().take(40),
                "invoiceTerms" to serializedInvoiceTerms,
                "currency" to CurrencyConfig.CODE_INR,
                "subtotal" to CurrencyConfig.roundAmount(quotation.subtotal),
                "taxAmount" to CurrencyConfig.roundAmount(quotation.taxAmount),
                "discountAmount" to CurrencyConfig.roundAmount(quotation.discountAmount),
                "grandTotal" to CurrencyConfig.roundAmount(quotation.grandTotal),
                "notes" to quotation.notes.trim().take(500),
                "customerTaxId" to valueOrDelete(quotation.customerTaxId.trim().take(60)),
                "amountReceived" to if (includePayment) valueOrDelete(quotation.amountReceived) else null,
                "dueDate" to if (includePayment) valueOrDelete(quotation.dueDate.trim().take(40)) else null,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (quotation.id.isBlank()) {
                return Result.failure(
                    IllegalStateException(
                        "New quotations must be created through the authenticated BizQuote entitlement API."
                    )
                )
            }
            val docRef = colRef.document(quotation.id)
            docPath = docRef.path
            val savedId = quotation.id
            val taxIdStored = updateQuotationDocument(docRef, mutableMap)

            Result.success(
                quotation.copy(
                    id = savedId,
                    userId = uid,
                    quoteNumber = cleanQuoteNo,
                    status = cleanStatus,
                    selectedTerms = serializedTerms,
                    invoiceTerms = serializedInvoiceTerms,
                    customerTaxId = if (taxIdStored) quotation.customerTaxId else ""
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (quotation.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    /**
     * The app fills customerTaxId by itself, and Firestore rules deployed before that field reject the whole write.
     * In that case the update runs again without it. Returns false when the GSTIN was left out.
     */
    private suspend fun updateQuotationDocument(docRef: DocumentReference, payload: Map<String, Any?>): Boolean {
        try {
            docRef.update(payload).await()
            return true
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED || payload["customerTaxId"] !is String) throw e
            docRef.update(payload - "customerTaxId").await()
            return false
        }
    }

    suspend fun convertQuotationToInvoice(
        userId: String,
        quotation: Quotation,
        invoiceNumber: String,
        invoiceDate: String,
        invoiceTerms: List<String>,
        dueDate: String = "",
        customerTaxId: String? = null
    ): Result<Quotation> {
        var docPath = "users/$userId/quotations/${quotation.id}"
        return try {
            val uid = requireVerifiedUid(userId)
            require(quotation.id.isNotBlank()) { "Quotation ID is required to convert to an invoice." }
            val resolvedInvNo = invoiceNumber.trim().ifBlank {
                "INV-${quotation.quoteNumber.removePrefix("QT-")}"
            }
            val invErrors = FormValidators.validateInvoiceConversionForm(
                invoiceNumber = resolvedInvNo,
                invoiceDate = invoiceDate
            )
            if (invErrors.isNotEmpty()) {
                return Result.failure(IllegalArgumentException(invErrors.values.first()))
            }
            val cleanInvNo = resolvedInvNo.take(50)
            val cleanInvDate = invoiceDate.trim().take(40)
            val cleanInvTerms = invoiceTerms.take(30).map { it.trim().take(1000) }.filter { it.isNotBlank() }
            val cleanDueDate = toIsoDueDate(dueDate)
            val cleanTaxId = customerTaxId?.trim()?.take(60)

            val docRef = db.collection("users").document(uid).collection("quotations").document(quotation.id)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "status" to "INVOICED",
                "invoiceNumber" to cleanInvNo,
                "invoiceDate" to cleanInvDate,
                "invoiceTerms" to cleanInvTerms,
                "dueDate" to valueOrDelete(cleanDueDate),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanTaxId != null) payload["customerTaxId"] = valueOrDelete(cleanTaxId)
            val taxIdStored = updateQuotationDocument(docRef, payload)

            Result.success(
                quotation.copy(
                    status = "INVOICED",
                    invoiceNumber = cleanInvNo,
                    invoiceDate = cleanInvDate,
                    invoiceTerms = cleanInvTerms,
                    dueDate = cleanDueDate,
                    customerTaxId = if (taxIdStored) cleanTaxId ?: quotation.customerTaxId else ""
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateQuotationStatus(userId: String, quotationId: String, status: String): Result<Unit> {
        var docPath = "users/$userId/quotations/$quotationId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(quotationId.isNotBlank()) { "Quotation ID is required." }
            require(status in listOf("DRAFT", "SENT", "ACCEPTED", "INVOICED", "REJECTED", "DECLINED")) { "Invalid status." }
            val docRef = db.collection("users").document(uid).collection("quotations").document(quotationId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /** Stores the total amount received so far, not an extra payment. Blank [dueDate] removes the date. */
    suspend fun recordPayment(
        userId: String,
        quotationId: String,
        amountReceived: Double,
        dueDate: String
    ): Result<Unit> {
        var docPath = "users/$userId/quotations/$quotationId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(quotationId.isNotBlank()) { "Quotation ID is required." }
            require(amountReceived.isFinite() && amountReceived >= 0.0) { "Amount received cannot be negative." }
            val cleanDueDate = toIsoDueDate(dueDate)
            val docRef = db.collection("users").document(uid).collection("quotations").document(quotationId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "amountReceived" to valueOrDelete(amountReceived),
                    "dueDate" to valueOrDelete(cleanDueDate),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /** Adds optional fields that the backend dropped while it created a restored quotation. */
    private suspend fun attachRestoredFields(uid: String, quotationId: String, source: Quotation): Result<Unit> {
        val docRef = db.collection("users").document(uid).collection("quotations").document(quotationId)
        return try {
            docRef.update(
                mapOf(
                    "customerTaxId" to valueOrDelete(source.customerTaxId.trim().take(60)),
                    "amountReceived" to valueOrDelete(source.amountReceived),
                    "dueDate" to valueOrDelete(source.dueDate.trim().take(40)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuotation(userId: String, quotationId: String): Result<Unit> {
        var docPath = "users/$userId/quotations/$quotationId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(quotationId.isNotBlank()) { "Quotation ID is required." }
            val docRef = db.collection("users").document(uid).collection("quotations").document(quotationId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Seed Starter Sample Catalog, Customers, and Terms so user can explore immediately
    suspend fun seedStarterData(userId: String): Result<Unit> {
        return try {
            val uid = requireVerifiedUid(userId)
            // Seed 2 Customers
            saveCustomer(
                uid,
                Customer(
                    name = "Aarav Mehta",
                    companyName = "Vertex Architecture Group",
                    phone = "+919876543210",
                    email = "aarav@vertexarch.com",
                    address = "402 Skyline Tower, BKC, Mumbai",
                    taxId = "27AAACV1234F1Z2"
                )
            )
            saveCustomer(
                uid,
                Customer(
                    name = "Elena Rostova",
                    companyName = "Nordic Retail Systems",
                    phone = "+14158901234",
                    email = "elena@nordicretail.io",
                    address = "742 Evergreen Terrace, Suite 200",
                    taxId = "US-99-410283"
                )
            )

            // Seed 3 Products (including sq/ft, kg, and hrs/service in INR)
            saveProduct(
                uid,
                Product(
                    name = "Interior Modular Woodwork & Paneling",
                    description = "Marine ply with laminate finish, hardware & installation per sq/ft",
                    unit = "sq/ft",
                    rate = 1450.0,
                    taxPercent = 18.0,
                    sku = "INT-101"
                )
            )
            saveProduct(
                uid,
                Product(
                    name = "Italian Marble Flooring & Polishing",
                    description = "Supply, laying, and mirror finish diamond polishing per sq/ft",
                    unit = "sq/ft",
                    rate = 680.0,
                    taxPercent = 18.0,
                    sku = "FLR-204"
                )
            )
            saveProduct(
                uid,
                Product(
                    name = "Structural Steel Fabrication",
                    description = "Heavy-duty MS fabrication with primer coating",
                    unit = "kg",
                    rate = 125.0,
                    taxPercent = 18.0,
                    sku = "STL-309"
                )
            )

            // Seed 3 Quotation Terms & Conditions
            saveTerm(
                uid,
                TermCondition(
                    title = "Payment Milestones",
                    content = "50% advance payment upon quotation acceptance; remaining 50% prior to final production release.",
                    defaultSelected = true,
                    termType = "QUOTATION",
                    fontStyle = "BOLD",
                    fontColor = "#1E3A8A"
                )
            )
            saveTerm(
                uid,
                TermCondition(
                    title = "Quotation Validity",
                    content = "This quotation is valid for 30 calendar days from the issue date, or until the valid-until date if that date is later.",
                    defaultSelected = true,
                    termType = "QUOTATION",
                    fontStyle = "ITALIC",
                    fontColor = "#B91C1C"
                )
            )
            saveTerm(
                uid,
                TermCondition(
                    title = "Change Requests & Warranty",
                    content = "Includes 30 days of post-delivery warranty support. Additional scope changes billed at standard rates.",
                    defaultSelected = true,
                    termType = "QUOTATION",
                    fontStyle = "NORMAL",
                    fontColor = "#0F172A"
                )
            )

            // Seed 3 Invoice Terms & Conditions
            saveTerm(
                uid,
                TermCondition(
                    title = "Invoice Payment Due",
                    content = "100% of the billed invoice amount is due within 7 calendar days of invoice date via NEFT/RTGS/UPI.",
                    defaultSelected = true,
                    termType = "INVOICE",
                    fontStyle = "BOLD",
                    fontColor = "#047857"
                )
            )
            saveTerm(
                uid,
                TermCondition(
                    title = "Late Payment Interest",
                    content = "Overdue invoices beyond the due date will attract late payment interest at 1.5% per month.",
                    defaultSelected = true,
                    termType = "INVOICE",
                    fontStyle = "ITALIC",
                    fontColor = "#B91C1C"
                )
            )
            saveTerm(
                uid,
                TermCondition(
                    title = "Tax & Jurisdiction",
                    content = "GST/Taxes charged as applicable. All disputes are subject to local commercial jurisdiction.",
                    defaultSelected = true,
                    termType = "INVOICE",
                    fontStyle = "NORMAL",
                    fontColor = "#0F172A"
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 7. Observe Cloud Backup Snapshots (bounded metadata list; payload fetched only on restore!)
    fun observeCloudBackups(
        userId: String,
        limit: Int = FirestoreQueryDefaults.BACKUPS_PAGE_SIZE
    ): Flow<List<CloudBackupSnapshot>> = flow {
        val uid = requireVerifiedUid(userId)
        val path = "users/$uid/backups"
        val safeLimit = limit.coerceIn(1, FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT).toLong()
        emitAll(
            db.collection("users").document(uid).collection("backups")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots()
                .map { snapshot ->
                    FirestoreReadMonitor.recordRead(
                        collection = "backups",
                        operation = "snapshot_list",
                        docCount = snapshot.size(),
                        estimatedBytes = snapshot.size().toLong() * 384L,
                        isListenerEmission = true
                    )
                    snapshot.documents.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val storageMode = (data["payloadStorage"] as? String).orEmpty()
                            .ifBlank {
                                val inline = (data["backupJson"] as? String).orEmpty()
                                if (inline.isNotBlank()) BackupMetadataHelper.STORAGE_INLINE
                                else BackupMetadataHelper.STORAGE_SUBCOLLECTION
                            }
                        val rawInline = if (storageMode == BackupMetadataHelper.STORAGE_INLINE) {
                            (data["backupJson"] as? String).orEmpty()
                        } else {
                            ""
                        }
                        val hasImagesMeta = data["hasImages"] as? Boolean
                            ?: if (rawInline.isNotBlank()) {
                                !("\"businessProfile\"" in rawInline && "\"logoBase64\"" !in rawInline)
                            } else {
                                null
                            }
                        val payloadBytes = (data["payloadSizeBytes"] as? Number)?.toLong()
                            ?: rawInline.toByteArray(Charsets.UTF_8).size.toLong()
                        CloudBackupSnapshot(
                            id = doc.id,
                            userId = (data["userId"] as? String).orEmpty(),
                            backupLabel = (data["backupLabel"] as? String).orEmpty().ifBlank { "Cloud Backup" },
                            customersCount = (data["customersCount"] as? Number)?.toInt() ?: 0,
                            productsCount = (data["productsCount"] as? Number)?.toInt() ?: 0,
                            termsCount = (data["termsCount"] as? Number)?.toInt() ?: 0,
                            quotationsCount = (data["quotationsCount"] as? Number)?.toInt() ?: 0,
                            backupJson = rawInline,
                            hasImages = hasImagesMeta,
                            payloadSizeBytes = payloadBytes,
                            payloadStorage = storageMode,
                            schemaVersion = (data["schemaVersion"] as? Number)?.toInt() ?: 1,
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Fetches a backup JSON payload strictly on demand when the user requests restore.
     * Supports both new offloaded `backup_payloads/{id}` documents and legacy inline `backupJson`.
     */
    suspend fun fetchCloudBackupPayload(
        userId: String,
        snapshot: CloudBackupSnapshot
    ): Result<String> = try {
        val uid = requireVerifiedUid(userId)
        require(snapshot.id.isNotBlank()) { "Backup ID is required." }
        if (snapshot.payloadStorage == BackupMetadataHelper.STORAGE_SUBCOLLECTION) {
            val payloadDoc = db.collection("users").document(uid)
                .collection("backup_payloads").document(snapshot.id)
                .get().await()
            val json = (payloadDoc.getString("backupJson")).orEmpty()
            FirestoreReadMonitor.recordRead(
                collection = "backup_payloads",
                operation = "get_on_demand",
                docCount = if (payloadDoc.exists()) 1 else 0,
                estimatedBytes = json.toByteArray(Charsets.UTF_8).size.toLong()
            )
            if (json.isNotBlank()) {
                Result.success(json)
            } else if (snapshot.backupJson.isNotBlank()) {
                Result.success(snapshot.backupJson)
            } else {
                Result.failure(IllegalStateException("This backup snapshot has no stored data to restore."))
            }
        } else if (snapshot.backupJson.isNotBlank()) {
            Result.success(snapshot.backupJson)
        } else {
            // Legacy fallback: check parent doc directly
            val metaDoc = db.collection("users").document(uid)
                .collection("backups").document(snapshot.id)
                .get().await()
            val inlineJson = metaDoc.getString("backupJson").orEmpty()
            FirestoreReadMonitor.recordRead(
                collection = "backups",
                operation = "get_legacy_payload",
                docCount = if (metaDoc.exists()) 1 else 0,
                estimatedBytes = inlineJson.toByteArray(Charsets.UTF_8).size.toLong()
            )
            if (inlineJson.isNotBlank()) {
                Result.success(inlineJson)
            } else {
                Result.failure(IllegalStateException("This backup snapshot has no stored data to restore."))
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$userId/backup_payloads/${snapshot.id}")
        Result.failure(e)
    }

    // Create Cloud Backup Snapshot: metadata in /backups/{id}, heavy payload in /backup_payloads/{id}
    suspend fun createCloudBackupSnapshot(
        userId: String,
        backupLabel: String,
        businessProfile: BusinessProfile?,
        customers: List<Customer>,
        products: List<Product>,
        terms: List<TermCondition>,
        quotations: List<Quotation>,
        warrantyTerms: List<WarrantyTerm> = emptyList()
    ): Result<CloudBackupSnapshot> {
        var docPath = "users/$userId/backups"
        return try {
            val uid = requireVerifiedUid(userId)
            fun serialize(includeImages: Boolean) = com.example.util.DataBackupHelper.serializeWorkspaceToJson(
                userId = uid,
                businessProfile = businessProfile,
                customers = customers,
                products = products,
                terms = terms,
                quotations = quotations,
                includeBannerImages = includeImages,
                warrantyTerms = warrantyTerms
            )
            // The rules limit the characters; Firestore limits the document to 1 MiB of UTF-8 bytes
            fun fits(json: String) = json.length <= 440_000 && json.toByteArray(Charsets.UTF_8).size <= 1_000_000
            // Never cut the text: cut JSON cannot be restored
            var includedImages = true
            val safeJson = serialize(includeImages = true).takeIf { fits(it) }
                ?: run {
                    includedImages = false
                    serialize(includeImages = false).takeIf { fits(it) }
                }
                ?: return Result.failure(
                    com.example.util.BackupTooLargeException(
                        "Your data does not fit in one cloud backup, so nothing was saved to the cloud. Use Save Backup to Device instead."
                    )
                )

            val payloadSizeBytes = safeJson.toByteArray(Charsets.UTF_8).size.toLong()
            val hasImagesInPayload = includedImages &&
                ("\"logoBase64\"" in safeJson || "\"signatureBase64\"" in safeJson ||
                    "\"headerBase64\"" in safeJson || "\"footerBase64\"" in safeJson)
            val cleanLabel = backupLabel.trim().ifBlank { "Cloud Backup Snapshot" }.take(150)
            val metaRef = db.collection("users").document(uid).collection("backups").document()
            val payloadRef = db.collection("users").document(uid).collection("backup_payloads").document(metaRef.id)
            docPath = metaRef.path

            val metadata = mapOf(
                "userId" to uid,
                "backupLabel" to cleanLabel,
                "customersCount" to customers.size.coerceAtLeast(0),
                "productsCount" to products.size.coerceAtLeast(0),
                "termsCount" to terms.size.coerceAtLeast(0),
                "quotationsCount" to quotations.size.coerceAtLeast(0),
                "backupJson" to "",
                "hasImages" to hasImagesInPayload,
                "payloadSizeBytes" to payloadSizeBytes,
                "payloadStorage" to BackupMetadataHelper.STORAGE_SUBCOLLECTION,
                "schemaVersion" to BackupMetadataHelper.CURRENT_SCHEMA_VERSION,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val payloadDoc = mapOf(
                "userId" to uid,
                "backupId" to metaRef.id,
                "backupJson" to safeJson,
                "payloadSizeBytes" to payloadSizeBytes,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.batch()
                .set(metaRef, metadata)
                .set(payloadRef, payloadDoc)
                .commit()
                .await()

            Result.success(
                CloudBackupSnapshot(
                    id = metaRef.id,
                    userId = uid,
                    backupLabel = cleanLabel,
                    customersCount = customers.size,
                    productsCount = products.size,
                    termsCount = terms.size,
                    quotationsCount = quotations.size,
                    backupJson = "",
                    hasImages = hasImagesInPayload,
                    payloadSizeBytes = payloadSizeBytes,
                    payloadStorage = BackupMetadataHelper.STORAGE_SUBCOLLECTION,
                    schemaVersion = BackupMetadataHelper.CURRENT_SCHEMA_VERSION
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackupSnapshot(userId: String, backupId: String): Result<Unit> {
        var docPath = "users/$userId/backups/$backupId"
        return try {
            val uid = requireVerifiedUid(userId)
            require(backupId.isNotBlank()) { "Backup ID is required." }
            val metaRef = db.collection("users").document(uid).collection("backups").document(backupId)
            val payloadRef = db.collection("users").document(uid).collection("backup_payloads").document(backupId)
            docPath = metaRef.path
            db.batch()
                .delete(metaRef)
                .delete(payloadRef)
                .commit()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Bounded paginated scan used exclusively during backup restore deduplication.
     * Prevents unbounded full-collection reads and stays compatible with query.limit <= 50 rules.
     */
    private suspend fun fetchAllDocumentsPaged(
        uid: String,
        collectionName: String,
        maxPages: Int = 25
    ): List<DocumentSnapshot> {
        val colRef = db.collection("users").document(uid).collection(collectionName)
        val collected = mutableListOf<DocumentSnapshot>()
        var cursor: DocumentSnapshot? = null
        val pageSize = FirestoreQueryDefaults.RESTORE_SCAN_PAGE_SIZE.toLong()
        repeat(maxPages) {
            var query: Query = colRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize)
            if (cursor != null) {
                query = query.startAfter(cursor!!)
            }
            val snap = query.get().await()
            FirestoreReadMonitor.recordRead(
                collection = collectionName,
                operation = "restore_scan_page",
                docCount = snap.size(),
                estimatedBytes = snap.size().toLong() * 512L
            )
            collected.addAll(snap.documents)
            cursor = snap.documents.lastOrNull()
            if (snap.size() < pageSize.toInt() || cursor == null) return collected
        }
        return collected
    }

    // Restore Full Workspace Bundle (from Local Storage JSON or Cloud Backup Snapshot)
    suspend fun restoreWorkspaceBundle(
        userId: String,
        bundle: com.example.util.WorkspaceBackupBundle,
        onCreateQuotation: (suspend (Quotation) -> Result<Quotation>)? = null
    ): Result<RestoreOutcome> {
        return try {
            val uid = requireVerifiedUid(userId)
            val restored = linkedMapOf("customer(s)" to 0, "product(s)" to 0, "T&C(s)" to 0, "quotation(s)/invoice(s)" to 0)
            val failed = linkedMapOf<String, Int>()
            fun count(label: String, isSuccess: Boolean) {
                val target = if (isSuccess) restored else failed
                target[label] = (target[label] ?: 0) + 1
            }

            // 1. Restore Business Profile if included. A blank image, PIN, UPI ID or colour means that
            // the backup does not hold it, so the present value stays.
            bundle.businessProfile?.let { backup ->
                val present = db.collection("users").document(uid).get().await()
                    .toObject(BusinessProfile::class.java)
                val merged = backup.copy(
                    userId = uid,
                    passwordPin = backup.passwordPin.ifBlank { present?.passwordPin.orEmpty() },
                    logoBase64 = backup.logoBase64.ifBlank { present?.logoBase64.orEmpty() },
                    signatureBase64 = backup.signatureBase64.ifBlank { present?.signatureBase64.orEmpty() },
                    headerBase64 = backup.headerBase64.ifBlank { present?.headerBase64.orEmpty() },
                    footerBase64 = backup.footerBase64.ifBlank { present?.footerBase64.orEmpty() },
                    upiId = backup.upiId.ifBlank { present?.upiId.orEmpty() },
                    accentColorHex = backup.accentColorHex.ifBlank { present?.accentColorHex.orEmpty() }
                )
                count("business profile", saveBusinessProfile(uid, merged).isSuccess)
            }

            // 2. Restore Customers (bounded paged scan to match by ID or name)
            val existingCustDocs = fetchAllDocumentsPaged(uid, "customers")
            val existingCustIds = existingCustDocs.map { it.id }.toSet()
            val existingCustByName = existingCustDocs.associate {
                (it.getString("name") ?: "").trim().lowercase() to it.id
            }
            bundle.customers.forEach { c ->
                val targetId = when {
                    c.id.isNotBlank() && c.id in existingCustIds -> c.id
                    else -> existingCustByName[c.name.trim().lowercase()].orEmpty()
                }
                count("customer(s)", saveCustomer(uid, c.copy(id = targetId, userId = uid)).isSuccess)
            }

            // 3. Restore Products (bounded paged scan)
            val existingProdDocs = fetchAllDocumentsPaged(uid, "products")
            val existingProdIds = existingProdDocs.map { it.id }.toSet()
            val existingProdByName = existingProdDocs.associate {
                (it.getString("name") ?: "").trim().lowercase() to it.id
            }
            bundle.products.forEach { p ->
                val targetId = when {
                    p.id.isNotBlank() && p.id in existingProdIds -> p.id
                    else -> existingProdByName[p.name.trim().lowercase()].orEmpty()
                }
                count("product(s)", saveProduct(uid, p.copy(id = targetId, userId = uid)).isSuccess)
            }

            // 4. Restore Terms & Conditions (bounded paged scan)
            val existingTermDocs = fetchAllDocumentsPaged(uid, "terms")
            val existingTermIds = existingTermDocs.map { it.id }.toSet()
            val existingTermByKey = existingTermDocs.associate {
                val k = "${(it.getString("termType") ?: "QUOTATION").uppercase()}|${(it.getString("title") ?: "").trim().lowercase()}"
                k to it.id
            }
            bundle.terms.forEach { t ->
                val lookupKey = "${t.termType.uppercase()}|${t.title.trim().lowercase()}"
                val targetId = when {
                    t.id.isNotBlank() && t.id in existingTermIds -> t.id
                    else -> existingTermByKey[lookupKey].orEmpty()
                }
                count("T&C(s)", saveTerm(uid, t.copy(id = targetId, userId = uid)).isSuccess)
            }

            // 5. Restore Warranty Terms (bounded paged scan)
            if (bundle.warrantyTerms.isNotEmpty()) {
                val existingDocs = fetchAllDocumentsPaged(uid, "warranty_terms")
                val existingIds = existingDocs.map { it.id }.toSet()
                val existingByTitle = existingDocs.associate {
                    (it.getString("title") ?: "").trim().lowercase() to it.id
                }
                bundle.warrantyTerms.forEach { t ->
                    val targetId = when {
                        t.id.isNotBlank() && t.id in existingIds -> t.id
                        else -> existingByTitle[t.title.trim().lowercase()].orEmpty()
                    }
                    count("warranty term(s)", saveWarrantyTerm(uid, t.copy(id = targetId, userId = uid)).isSuccess)
                }
            }

            // 6. Restore Quotations & Invoices (bounded paged scan)
            val existingQuoteDocs = fetchAllDocumentsPaged(uid, "quotations")
            val existingQuotesById = existingQuoteDocs.associateBy { it.id }
            val existingQuoteByNumber = existingQuoteDocs.associate {
                (it.getString("quoteNumber") ?: "").trim().lowercase() to it.id
            }
            var createFailed = false
            bundle.quotations.forEach { q ->
                val targetId = when {
                    q.id.isNotBlank() && q.id in existingQuotesById -> q.id
                    else -> existingQuoteByNumber[q.quoteNumber.trim().lowercase()].orEmpty()
                }
                if (targetId.isNotBlank()) {
                    // The backup holds these fields only when they were set, so blank keeps the present value
                    val present = existingQuotesById[targetId]
                    val merged = q.copy(
                        id = targetId,
                        userId = uid,
                        customerTaxId = q.customerTaxId.ifBlank { present?.getString("customerTaxId").orEmpty() },
                        amountReceived = q.amountReceived.takeIf { it > 0.0 }
                            ?: CurrencyConfig.parseNumericSafely(present?.get("amountReceived"), 0.0),
                        dueDate = q.dueDate.ifBlank { present?.getString("dueDate").orEmpty() }
                    )
                    count("quotation(s)/invoice(s)", saveQuotation(uid, merged, includePayment = true).isSuccess)
                } else {
                    val created = onCreateQuotation?.invoke(q.copy(id = "", userId = uid))?.getOrNull()
                    count("quotation(s)/invoice(s)", created != null)
                    if (created == null) {
                        createFailed = true
                    } else if (created.customerTaxId != q.customerTaxId.trim() ||
                        created.amountReceived != q.amountReceived ||
                        created.dueDate != q.dueDate.trim()
                    ) {
                        if (attachRestoredFields(uid, created.id, q).isFailure) {
                            count("GSTIN, payment or due date of quotation(s)/invoice(s)", false)
                        }
                    }
                }
            }

            fun describe(counts: Map<String, Int>) = counts.entries.joinToString(", ") { "${it.value} ${it.key}" }
            val summary = buildString {
                append("Restored ${describe(restored)}.")
                if (failed.isNotEmpty()) append(" Not restored: ${describe(failed)}.")
                if (createFailed) append(" New quotations use your plan quota and need a connection to the server.")
            }
            Result.success(RestoreOutcome(summary = summary, failedCount = failed.values.sum()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
