package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Centralized Firestore page sizes and safety caps.
 * Every list query in BizQuote uses these bounds to prevent unbounded collection scans
 * and remain compatible with Firestore security-rule query limits (<= 50).
 */
object FirestoreQueryDefaults {
    const val MAX_RULES_QUERY_LIMIT = 50
    const val QUOTATIONS_PAGE_SIZE = 20
    const val CUSTOMERS_PAGE_SIZE = 30
    const val PRODUCTS_PAGE_SIZE = 30
    const val WARRANTIES_PAGE_SIZE = 20
    const val TERMS_LIMIT = 50
    const val PAYMENTS_PAGE_SIZE = 25
    const val BACKUPS_PAGE_SIZE = 15
    const val RESTORE_SCAN_PAGE_SIZE = 50
    const val EXPORT_PAGE_SIZE = 50
}

/**
 * Reusable cursor-pagination result returned by repository page fetch methods.
 */
data class FirestorePage<T>(
    val items: List<T>,
    val lastVisible: DocumentSnapshot?,
    val hasMore: Boolean
)

/**
 * Compact UI pagination state shared by paginated lists.
 */
data class PaginationUiState(
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val loadMoreError: String? = null
)

/**
 * Single-document dashboard aggregate stored at `users/{uid}/dashboard_stats/current`.
 * Eliminates scanning historical quotations/warranties to render accurate filter pill counts.
 */
data class DashboardStats(
    val totalCount: Int = 0,
    val draftCount: Int = 0,
    val sentCount: Int = 0,
    val acceptedCount: Int = 0,
    val invoicedCount: Int = 0,
    val unpaidCount: Int = 0,
    val rejectedCount: Int = 0,
    val warrantiesCount: Int = 0,
    val totalInvoiced: Double = 0.0,
    val totalReceived: Double = 0.0,
    val totalOutstanding: Double = 0.0,
    val updatedAt: Timestamp? = null
) {
    fun toStatusCountsMap(): Map<String, Int> = mapOf(
        "ALL" to totalCount.coerceAtLeast(0),
        "DRAFT" to draftCount.coerceAtLeast(0),
        "SENT" to sentCount.coerceAtLeast(0),
        "ACCEPTED" to acceptedCount.coerceAtLeast(0),
        "INVOICED" to invoicedCount.coerceAtLeast(0),
        "UNPAID" to unpaidCount.coerceAtLeast(0),
        "REJECTED" to rejectedCount.coerceAtLeast(0)
    )

    companion object {
        const val DOC_ID = "current"

        fun fromMap(data: Map<String, Any?>, updatedAt: Timestamp? = null): DashboardStats {
            fun intVal(key: String) = (data[key] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
            fun doubleVal(key: String) = CurrencyConfig.roundAmount(
                CurrencyConfig.parseNumericSafely(data[key], 0.0).coerceAtLeast(0.0)
            )
            return DashboardStats(
                totalCount = intVal("totalCount"),
                draftCount = intVal("draftCount"),
                sentCount = intVal("sentCount"),
                acceptedCount = intVal("acceptedCount"),
                invoicedCount = intVal("invoicedCount"),
                unpaidCount = intVal("unpaidCount"),
                rejectedCount = intVal("rejectedCount"),
                warrantiesCount = intVal("warrantiesCount"),
                totalInvoiced = doubleVal("totalInvoiced"),
                totalReceived = doubleVal("totalReceived"),
                totalOutstanding = doubleVal("totalOutstanding"),
                updatedAt = updatedAt
            )
        }
    }
}

/**
 * Lightweight list/filter projection for quotations stored at
 * `users/{uid}/quotation_summaries/{quotationId}`.
 */
data class QuotationSummary(
    val id: String = "",
    val quoteNumber: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val status: String = "SENT",
    val grandTotal: Double = 0.0,
    val amountReceived: Double = 0.0,
    val balanceDue: Double = 0.0,
    val isUnpaid: Boolean = false,
    val currency: String = CurrencyConfig.CODE_INR,
    val validUntil: String = "",
    val dueDate: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

/**
 * Helpers for backup payload offloading and legacy inline compatibility.
 */
object BackupMetadataHelper {
    const val STORAGE_INLINE = "INLINE"
    const val STORAGE_SUBCOLLECTION = "SUBCOLLECTION"
    const val STORAGE_CLOUD_STORAGE = "STORAGE"
    const val CURRENT_SCHEMA_VERSION = 2

    /**
     * Determines whether banner/logo/signature images were omitted from a backup snapshot
     * without downloading or scanning the full JSON payload.
     */
    fun areImagesLeftOut(snapshot: CloudBackupSnapshot): Boolean {
        snapshot.hasImages?.let { return !it }
        if (snapshot.backupJson.isNotBlank()) {
            return "\"businessProfile\"" in snapshot.backupJson && "\"logoBase64\"" !in snapshot.backupJson
        }
        return false
    }

    /**
     * Estimates human-readable payload size for display in Backup Center metadata rows.
     */
    fun formattedSizeLabel(snapshot: CloudBackupSnapshot): String {
        val bytes = when {
            snapshot.payloadSizeBytes > 0L -> snapshot.payloadSizeBytes
            snapshot.backupJson.isNotBlank() -> snapshot.backupJson.toByteArray(Charsets.UTF_8).size.toLong()
            else -> 0L
        }
        if (bytes <= 0L) return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${(bytes / 1024.0).toInt().coerceAtLeast(1)} KB"
            else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}

/**
 * PII-free read/write telemetry snapshot for measuring Firestore usage reductions.
 * Never stores user IDs, document IDs, customer data, phone numbers, or query values.
 */
data class CollectionReadCounter(
    val collection: String,
    val reads: Long,
    val estimatedBytes: Long,
    val listenerEmissions: Long
)

data class ReadMonitorSnapshot(
    val totalReads: Long = 0L,
    val totalEstimatedBytes: Long = 0L,
    val byCollection: Map<String, CollectionReadCounter> = emptyMap()
)

object FirestoreReadMonitor {
    private const val TAG = "FirestoreReadMonitor"
    private val totalReads = AtomicLong(0L)
    private val totalBytes = AtomicLong(0L)
    private val collectionReads = ConcurrentHashMap<String, AtomicLong>()
    private val collectionBytes = ConcurrentHashMap<String, AtomicLong>()
    private val collectionEmissions = ConcurrentHashMap<String, AtomicLong>()

    private val _snapshot = MutableStateFlow(ReadMonitorSnapshot())
    val snapshot: StateFlow<ReadMonitorSnapshot> = _snapshot.asStateFlow()

    fun recordRead(
        collection: String,
        operation: String,
        docCount: Int,
        estimatedBytes: Long = docCount.toLong().coerceAtLeast(0L) * 512L,
        isListenerEmission: Boolean = false
    ) {
        val safeDocs = docCount.coerceAtLeast(0).toLong()
        val safeBytes = estimatedBytes.coerceAtLeast(0L)
        val total = totalReads.addAndGet(safeDocs)
        val bytes = totalBytes.addAndGet(safeBytes)
        val cReads = collectionReads.computeIfAbsent(collection) { AtomicLong(0L) }.addAndGet(safeDocs)
        val cBytes = collectionBytes.computeIfAbsent(collection) { AtomicLong(0L) }.addAndGet(safeBytes)
        val cEmit = collectionEmissions.computeIfAbsent(collection) { AtomicLong(0L) }
            .let { if (isListenerEmission) it.incrementAndGet() else it.get() }

        _snapshot.update { current ->
            val updatedMap = current.byCollection.toMutableMap()
            updatedMap[collection] = CollectionReadCounter(
                collection = collection,
                reads = cReads,
                estimatedBytes = cBytes,
                listenerEmissions = cEmit
            )
            ReadMonitorSnapshot(
                totalReads = total,
                totalEstimatedBytes = bytes,
                byCollection = updatedMap
            )
        }

        if (BuildConfig.DEBUG) {
            runCatching {
                Log.d(
                    TAG,
                    "op=$operation col=$collection docs=$safeDocs estBytes=$safeBytes sessionReads=$total"
                )
            }
        }
    }

    fun resetForTest() {
        totalReads.set(0L)
        totalBytes.set(0L)
        collectionReads.clear()
        collectionBytes.clear()
        collectionEmissions.clear()
        _snapshot.value = ReadMonitorSnapshot()
    }
}

/**
 * Pure helper to merge a live head page with previously fetched older cursor pages.
 * Keeps newest server-side updates authoritative while preserving loaded pagination history.
 */
fun <T> mergeHeadAndOlderPages(
    liveHead: List<T>,
    olderPages: List<T>,
    idSelector: (T) -> String,
    sortComparator: Comparator<T>
): List<T> {
    if (olderPages.isEmpty()) return liveHead.sortedWith(sortComparator)
    val merged = LinkedHashMap<String, T>(liveHead.size + olderPages.size)
    // Add older pages first so liveHead overwrites any stale copy of the same document ID.
    for (item in olderPages) {
        val id = idSelector(item)
        if (id.isNotBlank()) merged[id] = item
    }
    for (item in liveHead) {
        val id = idSelector(item)
        if (id.isNotBlank()) merged[id] = item
    }
    return merged.values.sortedWith(sortComparator)
}
