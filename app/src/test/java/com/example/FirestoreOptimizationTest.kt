package com.example

import com.example.data.BackupMetadataHelper
import com.example.data.CloudBackupSnapshot
import com.example.data.DashboardStats
import com.example.data.FirestoreQueryDefaults
import com.example.data.FirestoreReadMonitor
import com.example.data.Quotation
import com.example.data.mergeHeadAndOlderPages
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FirestoreOptimizationTest {

    @Before
    fun setUp() {
        FirestoreReadMonitor.resetForTest()
    }

    @Test
    fun allDefaultQueryLimitsRespectSecurityRuleCap() {
        val limits = listOf(
            FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE,
            FirestoreQueryDefaults.CUSTOMERS_PAGE_SIZE,
            FirestoreQueryDefaults.PRODUCTS_PAGE_SIZE,
            FirestoreQueryDefaults.WARRANTIES_PAGE_SIZE,
            FirestoreQueryDefaults.TERMS_LIMIT,
            FirestoreQueryDefaults.PAYMENTS_PAGE_SIZE,
            FirestoreQueryDefaults.BACKUPS_PAGE_SIZE,
            FirestoreQueryDefaults.RESTORE_SCAN_PAGE_SIZE,
            FirestoreQueryDefaults.EXPORT_PAGE_SIZE
        )
        assertTrue(limits.all { it in 1..FirestoreQueryDefaults.MAX_RULES_QUERY_LIMIT })
    }

    @Test
    fun readMonitorTracksCountsBytesAndEmissionsByCollection() {
        FirestoreReadMonitor.recordRead("quotations", "snapshot_list", docCount = 20, estimatedBytes = 30_720L, isListenerEmission = true)
        FirestoreReadMonitor.recordRead("quotations", "page_get", docCount = 20, estimatedBytes = 30_720L, isListenerEmission = false)
        FirestoreReadMonitor.recordRead("dashboard_stats", "snapshot_get", docCount = 1, estimatedBytes = 512L, isListenerEmission = true)

        val snap = FirestoreReadMonitor.snapshot.value
        assertEquals(41L, snap.totalReads)
        assertEquals(61_952L, snap.totalEstimatedBytes)
        assertEquals(40L, snap.byCollection["quotations"]?.reads)
        assertEquals(1L, snap.byCollection["quotations"]?.listenerEmissions)
        assertEquals(1L, snap.byCollection["dashboard_stats"]?.reads)
    }

    @Test
    fun dashboardStatsMapsAllFilterPillsAndClampsNegatives() {
        val stats = DashboardStats.fromMap(
            mapOf(
                "totalCount" to 120,
                "draftCount" to 10,
                "sentCount" to 25,
                "acceptedCount" to 30,
                "invoicedCount" to 45,
                "unpaidCount" to 12,
                "rejectedCount" to -3,
                "warrantiesCount" to 18,
                "totalInvoiced" to 250000.456,
                "totalReceived" to 180000.0,
                "totalOutstanding" to 70000.456
            )
        )
        val pills = stats.toStatusCountsMap()
        assertEquals(120, pills["ALL"])
        assertEquals(10, pills["DRAFT"])
        assertEquals(25, pills["SENT"])
        assertEquals(30, pills["ACCEPTED"])
        assertEquals(45, pills["INVOICED"])
        assertEquals(12, pills["UNPAID"])
        assertEquals(0, pills["REJECTED"])
        assertEquals(18, stats.warrantiesCount)
    }

    @Test
    fun backupMetadataHelperSupportsOffloadedAndLegacySnapshots() {
        val offloadedWithImages = CloudBackupSnapshot(
            id = "b1",
            hasImages = true,
            payloadSizeBytes = 204_800L,
            payloadStorage = BackupMetadataHelper.STORAGE_SUBCOLLECTION,
            backupJson = ""
        )
        assertFalse(BackupMetadataHelper.areImagesLeftOut(offloadedWithImages))
        assertEquals("200 KB", BackupMetadataHelper.formattedSizeLabel(offloadedWithImages))

        val offloadedWithoutImages = offloadedWithImages.copy(hasImages = false, payloadSizeBytes = 1_572_864L)
        assertTrue(BackupMetadataHelper.areImagesLeftOut(offloadedWithoutImages))
        assertEquals("1.5 MB", BackupMetadataHelper.formattedSizeLabel(offloadedWithoutImages))

        val legacyWithoutImages = CloudBackupSnapshot(
            id = "b2",
            hasImages = null,
            backupJson = """{"businessProfile":{"businessName":"Acme"}}"""
        )
        assertTrue(BackupMetadataHelper.areImagesLeftOut(legacyWithoutImages))

        val legacyWithImages = CloudBackupSnapshot(
            id = "b3",
            hasImages = null,
            backupJson = """{"businessProfile":{"businessName":"Acme","logoBase64":"abc"}}"""
        )
        assertFalse(BackupMetadataHelper.areImagesLeftOut(legacyWithImages))
    }

    @Test
    fun mergeHeadAndOlderPagesKeepsLiveHeadFreshAndDeduplicates() {
        val comparator = compareByDescending<Quotation> { it.createdAt ?: Timestamp(0, 0) }
        val q3 = Quotation(id = "q3", quoteNumber = "QT-3", status = "SENT", createdAt = Timestamp(300, 0))
        val q2Fresh = Quotation(id = "q2", quoteNumber = "QT-2", status = "ACCEPTED", createdAt = Timestamp(200, 0))
        val q2Stale = Quotation(id = "q2", quoteNumber = "QT-2", status = "SENT", createdAt = Timestamp(200, 0))
        val q1 = Quotation(id = "q1", quoteNumber = "QT-1", status = "DRAFT", createdAt = Timestamp(100, 0))

        val merged = mergeHeadAndOlderPages(
            liveHead = listOf(q3, q2Fresh),
            olderPages = listOf(q2Stale, q1),
            idSelector = { it.id },
            sortComparator = comparator
        )
        assertEquals(listOf("q3", "q2", "q1"), merged.map { it.id })
        assertEquals("ACCEPTED", merged.first { it.id == "q2" }.status)
    }
}
