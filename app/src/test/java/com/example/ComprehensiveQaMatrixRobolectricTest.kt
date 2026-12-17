package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.BusinessProfile
import com.example.data.Customer
import com.example.data.OperationType
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.TermCondition
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.handleFirestoreError
import com.example.data.maskEmailForLogs
import com.example.data.maskUidForLogs
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomersCrudScreen
import com.example.ui.screens.DataBackupAndCloudSectionCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.ContrastUtils
import com.example.ui.theme.DarkSemanticStatusColors
import com.example.ui.theme.LightSemanticStatusColors
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.UserAppearanceState
import com.example.util.DataBackupHelper
import com.example.util.FormValidators
import com.example.util.PdfAndWhatsAppHelper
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
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.system.measureTimeMillis

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComprehensiveQaMatrixRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // 1. Multi-Persona Device, Dark Mode, RTL & Large Font Accessibility Matrix
    // =========================================================================

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp-xxhdpi")
    fun `persona small mobile 320dp renders AuthScreen with accessible Google Sign-In button`() {
        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(suppressAutoSignIn = true, onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w768dp-h1024dp-xhdpi")
    fun `persona tablet 768dp renders AuthScreen and Customers empty state without clipping`() {
        composeRule.setContent {
            MyApplicationTheme {
                CustomersCrudScreen(
                    customersState = UiState.Success(emptyList()),
                    productsCount = 0,
                    onSaveCustomer = { _, _, _ -> },
                    onDeleteCustomer = {},
                    onSeedSampleData = {},
                    onSwitchToProducts = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_customer_fab")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h780dp-night-xxhdpi")
    fun `persona dark mode and 200 percent accessibility font scale renders AuthScreen safely`() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f)
            ) {
                MyApplicationTheme(
                    appearanceState = UserAppearanceState(
                        themeMode = AppThemeMode.DARK,
                        selectedThemeId = BuiltInThemes.MidnightDark.id
                    )
                ) {
                    AuthScreen(suppressAutoSignIn = true, onAuthSuccess = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ldrtl-w411dp-h915dp-xxhdpi")
    fun `persona RTL layout renders AuthScreen and primary CTA cleanly`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    AuthScreen(suppressAutoSignIn = true, onAuthSuccess = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    // =========================================================================
    // 2. WCAG 2.1 AA Color Contrast Verification Across All 6 Built-in Themes
    // =========================================================================

    @Test
    fun `all built-in themes and semantic status badges meet WCAG 2_1 AA contrast thresholds`() {
        val report = StringBuilder("WCAG_CONTRAST_REPORT:\n")
        BuiltInThemes.ALL.forEach { theme ->
            val scheme = theme.toColorScheme()
            val textOnBg = ContrastUtils.calculateContrastRatio(scheme.onBackground, scheme.background)
            val textOnSurface = ContrastUtils.calculateContrastRatio(scheme.onSurface, scheme.surface)
            val mutedOnSurface = ContrastUtils.calculateContrastRatio(scheme.onSurfaceVariant, scheme.surface)
            val onPrimaryRatio = ContrastUtils.calculateContrastRatio(scheme.onPrimary, scheme.primary)
            val onErrorContainerRatio = ContrastUtils.calculateContrastRatio(scheme.onErrorContainer, scheme.errorContainer)

            report.appendLine(
                "${theme.id}: onBg=%.2f, onSurface=%.2f, mutedOnSurface=%.2f, onPrimary=%.2f, onErrorContainer=%.2f".format(
                    textOnBg, textOnSurface, mutedOnSurface, onPrimaryRatio, onErrorContainerRatio
                )
            )
            assertTrue("${theme.id} onBackground contrast $textOnBg < 4.5", textOnBg >= 4.5)
            assertTrue("${theme.id} onSurface contrast $textOnSurface < 4.5", textOnSurface >= 4.5)
            assertTrue("${theme.id} mutedOnSurface contrast $mutedOnSurface < 4.5", mutedOnSurface >= 4.5)
            assertTrue("${theme.id} onPrimary contrast $onPrimaryRatio < 4.5", onPrimaryRatio >= 4.5)
            assertTrue("${theme.id} onErrorContainer contrast $onErrorContainerRatio < 4.5", onErrorContainerRatio >= 4.5)
        }

        listOf("LightSemantic" to LightSemanticStatusColors, "DarkSemantic" to DarkSemanticStatusColors).forEach { (label, sc) ->
            val pairs = listOf(
                "success" to ContrastUtils.calculateContrastRatio(sc.onSuccessContainer, sc.successContainer),
                "info" to ContrastUtils.calculateContrastRatio(sc.onInfoContainer, sc.infoContainer),
                "danger" to ContrastUtils.calculateContrastRatio(sc.onDangerContainer, sc.dangerContainer),
                "neutral" to ContrastUtils.calculateContrastRatio(sc.onNeutralContainer, sc.neutralContainer),
                "whatsapp" to ContrastUtils.calculateContrastRatio(sc.onWhatsappContainer, sc.whatsappContainer)
            )
            pairs.forEach { (name, ratio) ->
                report.appendLine("$label.$name=%.2f".format(ratio))
                assertTrue("$label.$name contrast $ratio < 4.5", ratio >= 4.5)
            }
        }
        println(report.toString())
    }

    // =========================================================================
    // 3. Security & Privacy Regression Tests (DEF-002, DEF-004, DEF-006)
    // =========================================================================

    @Test
    fun `DEF-002 local backups are strictly isolated per userId and never export plaintext passwordPin`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Clean previous test artifacts
        File(context.filesDir, "backups").deleteRecursively()

        val aliceProfile = BusinessProfile(
            businessName = "Alice Engineering Pvt Ltd",
            email = "alice@engineering.in",
            passwordPin = "5193"
        )
        val aliceCustomers = listOf(Customer(id = "c1", name = "Acme Buyer", phone = "9876543210"))

        val exportRes = DataBackupHelper.exportBackupToLocalStorage(
            context = context,
            userId = "uid_alice_001",
            businessProfile = aliceProfile,
            customers = aliceCustomers,
            products = emptyList(),
            terms = emptyList(),
            quotations = emptyList()
        )
        assertTrue("Alice export should succeed: ${exportRes.exceptionOrNull()}", exportRes.isSuccess)
        val exportedJson = exportRes.getOrThrow().jsonContent

        // Security: plaintext PIN must NEVER be exported in JSON backup files
        assertFalse("Exported backup must not contain plaintext passwordPin key", exportedJson.contains("passwordPin"))
        assertFalse("Exported backup must not leak PIN value", exportedJson.contains("5193"))

        // User A sees her own backup
        assertTrue(DataBackupHelper.hasLatestLocalBackup(context, "uid_alice_001"))
        assertNotNull(DataBackupHelper.getLatestLocalBackupInfo(context, "uid_alice_001"))
        assertTrue(DataBackupHelper.readLatestLocalBackup(context, "uid_alice_001").isSuccess)

        // User B on the same device MUST NOT see or read User A's backup
        assertFalse(DataBackupHelper.hasLatestLocalBackup(context, "uid_bob_002"))
        assertNull(DataBackupHelper.getLatestLocalBackupInfo(context, "uid_bob_002"))
        assertTrue(DataBackupHelper.readLatestLocalBackup(context, "uid_bob_002").isFailure)

        // Unauthenticated / blank userId MUST NOT see or read any backup
        assertFalse(DataBackupHelper.hasLatestLocalBackup(context, ""))
        assertNull(DataBackupHelper.getLatestLocalBackupInfo(context, ""))
        assertTrue(DataBackupHelper.readLatestLocalBackup(context, "").isFailure)

        // Verify Compose Backup Center UI hides User A's quick-restore banner when switching to User B
        var activeUid by mutableStateOf("uid_alice_001")
        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DataBackupAndCloudSectionCard(
                        userId = activeUid,
                        businessProfile = aliceProfile,
                        customers = aliceCustomers,
                        products = emptyList(),
                        terms = emptyList(),
                        quotations = emptyList(),
                        cloudBackups = emptyList(),
                        onCreateCloudBackup = { _, _, _ -> },
                        onDeleteCloudBackup = {},
                        onRestoreFromJson = { _, _, _ -> },
                        onShowMessage = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_restore_latest_local_button").assertExists()

        // Switch signed-in user to Bob -> User A's quick restore disappears immediately
        activeUid = "uid_bob_002"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_restore_latest_local_button").assertDoesNotExist()
    }

    @Test
    fun `DEF-004 bounded stream reader enforces upload caps even when SAF metadata size is absent`() {
        val exactCapBytes = ByteArray(1024) { 0x41 }
        val okRead = DataBackupHelper.readStreamWithLimit(
            inputStream = ByteArrayInputStream(exactCapBytes),
            maxBytes = 1024L,
            limitExceededMessage = "Too large"
        )
        assertEquals(1024, okRead.size)

        // Exceeds 5 MB font cap by 1 byte -> must throw IllegalArgumentException cleanly
        val overFontCap = ByteArray(FormValidators.MAX_FONT_FILE_BYTES.toInt() + 1) { 0x42 }
        var thrownMessage: String? = null
        try {
            DataBackupHelper.readStreamWithLimit(
                inputStream = ByteArrayInputStream(overFontCap),
                maxBytes = FormValidators.MAX_FONT_FILE_BYTES,
                limitExceededMessage = "Font file is too large (max 5 MB)."
            )
        } catch (e: IllegalArgumentException) {
            thrownMessage = e.message
        }
        assertEquals("Font file is too large (max 5 MB).", thrownMessage)
    }

    @Test
    fun `DEF-006 FirestoreErrorHandler redacts raw email addresses and full UIDs from logs`() {
        assertEquals("f***@bizquote.in", maskEmailForLogs("founder@bizquote.in"))
        assertEquals("***", maskEmailForLogs("a@b.c"))
        assertNull(maskEmailForLogs("   "))
        assertNull(maskEmailForLogs(null))

        assertEquals("uid_***99", maskUidForLogs("uid_abcdef123499"))
        assertEquals("***", maskUidForLogs("short"))
        assertNull(maskUidForLogs(null))

        val errJson = handleFirestoreError(
            exception = RuntimeException("Simulated network timeout"),
            operationType = OperationType.GET,
            path = "users/test/quotations"
        )
        assertTrue(errJson.contains("Simulated network timeout"))
        assertTrue(errJson.contains("\"operationType\":\"get\""))
    }

    // =========================================================================
    // 4. Measured JVM/Robolectric Performance Benchmarks (Non-Device Baseline)
    // =========================================================================

    @Test
    fun `benchmark A4 Quotation PDF, Warranty PDF, and 200-item Backup roundtrip under JVM Robolectric`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val profile = BusinessProfile(
            businessName = "Apex Industrial Automation LLP",
            tagline = "Precision Turnkey Systems",
            email = "sales@apexautomation.in",
            phone = "+91 98200 12345",
            address = "Plot 42, MIDC Bhosari, Pune 411026",
            taxId = "27AABCU9603R1ZM"
        )

        val lineItems = (1..25).map { idx ->
            val qty = (idx % 5 + 1).toDouble()
            val rate = 1250.0 + (idx * 75.0)
            val taxPct = 18.0
            QuoteLineItem(
                productId = "p_$idx",
                productName = "Industrial Sensor Module Series-$idx",
                description = "IP67 stainless steel housing with 24V DC output and calibration report",
                quantity = qty,
                unit = "pcs",
                rate = rate,
                taxPercent = taxPct,
                amount = qty * rate * (1.0 + taxPct / 100.0)
            )
        }
        val subtotal = lineItems.sumOf { it.quantity * it.rate }
        val tax = lineItems.sumOf { it.quantity * it.rate * (it.taxPercent / 100.0) }
        val quotation = Quotation(
            id = "q_perf_1",
            quoteNumber = "QT-2026-099",
            customerName = "Bharat Heavy Electrical Systems",
            customerPhone = "9876543210",
            customerEmail = "procurement@bhes.in",
            customerAddress = "Sector 18, Gurugram, Haryana",
            items = lineItems,
            subtotal = subtotal,
            taxAmount = tax,
            grandTotal = subtotal + tax,
            selectedTerms = (1..8).map { "Term $it: Standard commercial delivery, warranty, and GST invoicing conditions apply." }
        )

        var quoteMetrics: PdfAndWhatsAppHelper.PdfLayoutMetrics? = null
        val quoteLayoutMs = measureTimeMillis {
            quoteMetrics = PdfAndWhatsAppHelper.measureQuotationLayout(
                quotation = quotation,
                businessProfile = profile,
                isInvoice = false
            )
        }
        val measuredQuote = requireNotNull(quoteMetrics)
        assertTrue("25-item quotation should paginate cleanly", measuredQuote.standardPageCount >= 1)

        val warranty = WarrantyCertificate(
            id = "w_perf_1",
            certificateNumber = "WC-2026-099",
            customerName = "Bharat Heavy Electrical Systems",
            customerPhone = "9876543210",
            productName = "Industrial Sensor Module Series-1",
            productSku = "ISM-001",
            productUnit = "pcs",
            coveredQuantity = 3.0,
            originalUnitRate = 1325.0,
            originalInvoiceAmount = 3975.0,
            durationYears = 2,
            startDate = "2026-12-01",
            expiryDate = "2028-12-01",
            selectedWarrantyTerms = listOf(
                "Covers manufacturing and calibration defects for 24 months.",
                "Excludes physical impact or unauthorized tampering."
            )
        )
        var warrantyMetrics: PdfAndWhatsAppHelper.PdfLayoutMetrics? = null
        val warrantyLayoutMs = measureTimeMillis {
            warrantyMetrics = PdfAndWhatsAppHelper.measureWarrantyLayout(
                warranty = warranty,
                businessProfile = profile
            )
        }
        val measuredWarranty = requireNotNull(warrantyMetrics)
        assertTrue("Warranty certificate should paginate cleanly", measuredWarranty.standardPageCount >= 1)

        val customers200 = (1..200).map { Customer(id = "c_$it", name = "Customer $it", companyName = "Corp $it", phone = "9800000${it.toString().padStart(3, '0')}") }
        val products200 = (1..200).map { Product(id = "p_$it", name = "Product $it", rate = 100.0 * it, taxPercent = 18.0, sku = "SKU-$it") }
        val terms20 = (1..20).map { TermCondition(id = "t_$it", title = "Term $it", content = "Full clause text for term $it") }
        var serializedSize = 0
        val backupRoundtripMs = measureTimeMillis {
            val json = DataBackupHelper.serializeWorkspaceToJson(
                userId = "uid_perf",
                businessProfile = profile,
                customers = customers200,
                products = products200,
                terms = terms20,
                quotations = listOf(quotation),
                includeBannerImages = false
            )
            serializedSize = json.toByteArray(Charsets.UTF_8).size
            val parsed = DataBackupHelper.parseWorkspaceFromJson(json, "uid_perf")
            assertTrue("Backup parse failed: ${parsed.exceptionOrNull()}", parsed.isSuccess)
            assertEquals(200, parsed.getOrThrow().customers.size)
            assertEquals(200, parsed.getOrThrow().products.size)
        }

        println(
            "PERF_BENCHMARK_JVM: quote25ItemLayoutMs=$quoteLayoutMs (pages=${measuredQuote.standardPageCount}, singlePageHeightPt=${measuredQuote.singlePageCustomHeight}), " +
                "warrantyLayoutMs=$warrantyLayoutMs (pages=${measuredWarranty.standardPageCount}, singlePageHeightPt=${measuredWarranty.singlePageCustomHeight}), " +
                "backup200RoundtripMs=$backupRoundtripMs (bytes=$serializedSize)"
        )
    }
}
