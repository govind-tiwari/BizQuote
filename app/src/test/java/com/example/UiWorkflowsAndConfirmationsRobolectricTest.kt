package com.example

import android.app.Application
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.BusinessProfile
import com.example.data.CloudBackupSnapshot
import com.example.data.Customer
import com.example.data.Product
import com.example.data.QuotaUsageStatus
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.TermCondition
import com.example.data.UiState
import com.example.ui.components.ActionableErrorCard
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.screens.AppearanceSettingsSection
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.CustomerEditorDialog
import com.example.ui.screens.CustomersCrudScreen
import com.example.ui.screens.DataBackupAndCloudSectionCard
import com.example.ui.screens.InlineTermStudioCard
import com.example.ui.screens.OnboardingTourOverlay
import com.example.ui.screens.ProductEditorDialog
import com.example.ui.screens.ProductsCrudScreen
import com.example.ui.screens.QuotationBuilderScreen
import com.example.ui.screens.QuotationsDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.UserAppearanceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiWorkflowsAndConfirmationsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // 1. Reusable Destructive Confirmation Dialog
    // =========================================================================

    @Test
    fun `destructive confirmation dialog prevents execution on cancel, runs on confirm, and blocks double execution while processing`() {
        var confirmCalls = 0
        var dismissCalls = 0
        var processing by mutableStateOf(false)

        composeRule.setContent {
            MyApplicationTheme {
                DestructiveConfirmationDialog(
                    title = "Confirm deletion",
                    message = "Are you sure you want to delete this item?",
                    affectedItemLabel = "BQ-2026-001",
                    isProcessing = processing,
                    errorMessage = null,
                    onConfirm = { confirmCalls++ },
                    onDismiss = { dismissCalls++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_dialog_affected_item").assertTextContains("BQ-2026-001")
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, confirmCalls)
        assertEquals(1, dismissCalls)

        composeRule.onNodeWithTag("confirm_dialog_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, confirmCalls)

        // When processing, buttons are disabled to prevent accidental double execution
        processing = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_dialog_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").assertIsNotEnabled()
    }

    // =========================================================================
    // 2. Customer & Quotation Delete Confirmation Workflows
    // =========================================================================

    @Test
    fun `customer deletion asks for confirmation, cancel preserves record, confirm deletes`() {
        val sampleCustomer = Customer(id = "cust_1", name = "Rohan Kulkarni", companyName = "Kulkarni Build")
        val deletedIds = mutableListOf<String>()

        composeRule.setContent {
            MyApplicationTheme {
                CustomersCrudScreen(
                    customersState = UiState.Success(listOf(sampleCustomer)),
                    productsCount = 2,
                    onSaveCustomer = { _, _, _ -> },
                    onDeleteCustomer = { deletedIds.add(it) },
                    onSeedSampleData = {},
                    onSwitchToProducts = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Tap delete -> dialog appears, nothing deleted yet
        composeRule.onNodeWithTag("delete_customer_button_cust_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destructive_confirmation_dialog").assertIsDisplayed()
        assertTrue(deletedIds.isEmpty())

        // Cancel -> dialog closes, customer not deleted
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").performClick()
        composeRule.waitForIdle()
        assertTrue(deletedIds.isEmpty())

        // Tap delete again -> Confirm -> customer deleted once
        composeRule.onNodeWithTag("delete_customer_button_cust_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_dialog_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("cust_1"), deletedIds)
    }

    @Test
    fun `quotation deletion asks for confirmation before deleting`() {
        val quote = Quotation(
            id = "q_101",
            quoteNumber = "BQ-2026-101",
            customerName = "Aarav Mehta",
            grandTotal = 45000.0
        )
        val deletedIds = mutableListOf<String>()

        composeRule.setContent {
            MyApplicationTheme {
                QuotationsDashboardScreen(
                    quotationsState = UiState.Success(listOf(quote)),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "Apex Studio"),
                    quotaStatus = QuotaUsageStatus(
                        dailyQuotationsCount = 1,
                        monthlyQuotationsCount = 1,
                        dailyInvoicesCount = 0,
                        monthlyInvoicesCount = 0,
                        effectiveDailyUsed = 1,
                        effectiveMonthlyUsed = 1,
                        isDailyLimitReached = false,
                        isMonthlyLimitReached = false,
                        isMonthlyPremiumActive = false,
                        premiumRemainingDays = 0,
                        paidQuotationCredits = 0,
                        requiresPaymentToCreate = false,
                        willConsumePaidCredit = false
                    ),
                    onCreateNewQuotation = {},
                    onConvertToInvoice = { _, _, _, _, _ -> },
                    onQuickAddTerm = {},
                    onUpdateStatus = { _, _ -> },
                    onDeleteQuotation = { deletedIds.add(it) },
                    onSeedSampleData = {},
                    onShowMessage = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("quotation_card_q_101"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quotation_more_menu_q_101").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_quotation_button_q_101").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destructive_confirmation_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_dialog_affected_item").assertTextContains("BQ-2026-101", substring = true)

        // Cancel does not delete
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").performClick()
        composeRule.waitForIdle()
        assertTrue(deletedIds.isEmpty())

        // Confirm deletes once
        composeRule.onNodeWithTag("quotation_more_menu_q_101").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_quotation_button_q_101").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_dialog_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("q_101"), deletedIds)
    }

    // =========================================================================
    // 3. Sign-Out Confirmation Workflow
    // =========================================================================

    @Test
    fun `sign out requires explicit confirmation before ending session`() {
        var signOutCount = 0

        composeRule.setContent {
            MyApplicationTheme {
                BusinessProfileScreen(
                    userId = "uid_1",
                    profileState = UiState.Success(BusinessProfile(businessName = "Apex Studio")),
                    userEmailOrPhone = "owner@apex.in",
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = { signOutCount++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sign_out_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destructive_confirmation_dialog").assertIsDisplayed()
        assertEquals(0, signOutCount)

        // Cancel keeps user signed in
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, signOutCount)

        // Confirm invokes onSignOut
        composeRule.onNodeWithTag("sign_out_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_dialog_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, signOutCount)
    }

    // =========================================================================
    // 4. Form Validation UI & Preservation of Valid Input
    // =========================================================================

    @Test
    fun `customer editor blocks invalid email, preserves valid name, and saves after fix`() {
        val savedCustomers = mutableListOf<Customer>()

        composeRule.setContent {
            MyApplicationTheme {
                CustomerEditorDialog(
                    initial = Customer(),
                    onDismiss = {},
                    onSave = { savedCustomers.add(it) }
                )
            }
        }
        composeRule.waitForIdle()

        // Submit empty -> blocked, name error displayed
        composeRule.onNodeWithTag("save_customer_button").performClick()
        composeRule.waitForIdle()
        assertTrue(savedCustomers.isEmpty())
        composeRule.onNodeWithText("Customer name is required", substring = true).assertIsDisplayed()

        // Enter valid name + invalid email -> blocked, valid name preserved
        composeRule.onNodeWithTag("customer_name_input").performScrollTo().performTextInput("Meera Nair")
        composeRule.onNodeWithTag("customer_email_input").performScrollTo().performTextInput("bad-email")
        composeRule.onNodeWithTag("save_customer_button").performClick()
        composeRule.waitForIdle()
        assertTrue(savedCustomers.isEmpty())
        composeRule.onNodeWithText("valid email address", substring = true).performScrollTo().assertIsDisplayed()

        // Fix email -> succeeds with preserved valid name
        composeRule.onNodeWithTag("customer_email_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("customer_email_input").performScrollTo().performTextInput("meera@nair.in")
        composeRule.onNodeWithTag("save_customer_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedCustomers.size)
        assertEquals("Meera Nair", savedCustomers.first().name)
        assertEquals("meera@nair.in", savedCustomers.first().email)
    }

    @Test
    fun `product editor blocks invalid numeric rate and tax, then saves when corrected`() {
        val savedProducts = mutableListOf<Product>()

        composeRule.setContent {
            MyApplicationTheme {
                ProductEditorDialog(
                    initial = Product(unit = "sq/ft"),
                    onDismiss = {},
                    onSave = { savedProducts.add(it) }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("product_name_input").performTextInput("Teak Door")
        composeRule.onNodeWithTag("product_rate_input").performTextInput("-200")
        composeRule.onNodeWithTag("product_tax_input").performTextClearance()
        composeRule.onNodeWithTag("product_tax_input").performTextInput("150")
        composeRule.onNodeWithTag("save_product_button").performClick()
        composeRule.waitForIdle()
        assertTrue(savedProducts.isEmpty())

        composeRule.onNodeWithTag("product_rate_input").performTextClearance()
        composeRule.onNodeWithTag("product_rate_input").performTextInput("12500")
        composeRule.onNodeWithTag("product_tax_input").performTextClearance()
        composeRule.onNodeWithTag("product_tax_input").performTextInput("18")
        composeRule.onNodeWithTag("save_product_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedProducts.size)
        assertEquals(12500.0, savedProducts.first().rate, 0.01)
    }

    @Test
    fun `inline term studio validates heading and details before saving`() {
        val savedTerms = mutableListOf<TermCondition>()

        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    InlineTermStudioCard(
                        initial = TermCondition(),
                        onCancel = {},
                        onSave = { savedTerms.add(it) }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("save_term_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(savedTerms.isEmpty())

        composeRule.onNodeWithTag("term_title_input").performScrollTo().performTextInput("Delivery Timeline")
        composeRule.onNodeWithTag("term_content_input").performScrollTo().performTextInput("Materials delivered within 7 business days.")
        composeRule.onNodeWithTag("save_term_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedTerms.size)
        assertEquals("Delivery Timeline", savedTerms.first().title)
    }

    // =========================================================================
    // 5. Guided Onboarding Tour
    // =========================================================================

    @Test
    fun `onboarding tour navigates forward, backward, finishes, and supports skip`() {
        var finished = false
        var skipped = false

        composeRule.setContent {
            MyApplicationTheme {
                OnboardingTourOverlay(
                    onFinish = { finished = true },
                    onSkip = { skipped = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Step 1
        composeRule.onNodeWithTag("onboarding_step_title").assertTextContains("Welcome to BizQuote")
        // Go to Step 2
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_step_title").assertTextContains("Quotations", substring = true)

        // Back to Step 1
        composeRule.onNodeWithTag("onboarding_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_step_title").assertTextContains("Welcome to BizQuote")

        // Walk to Step 5 and click Get Started
        repeat(4) {
            composeRule.onNodeWithTag("onboarding_next_button").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("onboarding_finish_button").performClick()
        composeRule.waitForIdle()
        assertTrue(finished)
        assertFalse(skipped)
    }

    // =========================================================================
    // 6. Appearance Settings (Theme Preview & Apply, Font Size Presets, Tour)
    // =========================================================================

    @Test
    fun `appearance settings previews and applies theme, updates font size preset, and triggers guided tour`() {
        var selectedTheme = "studio_light"
        var selectedFontScale = 1.0f
        var tourRestarted = false

        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AppearanceSettingsSection(
                        appearanceState = UserAppearanceState.DEFAULT,
                        onSelectTheme = { selectedTheme = it },
                        onSaveCustomTheme = { Result.success(Unit) },
                        onDeleteCustomTheme = {},
                        onSelectFont = {},
                        onImportCustomFontUri = { Result.failure(UnsupportedOperationException()) },
                        onDeleteCustomFont = {},
                        onChangeFontScale = { selectedFontScale = it },
                        onResetAppearanceDefaults = {},
                        onRestartOnboardingTour = { tourRestarted = true },
                        onNotify = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Preview Midnight Dark theme and apply
        composeRule.onNodeWithTag("theme_card_midnight_dark").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("apply_theme_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("midnight_dark", selectedTheme)

        // Change font size preset to Large (1.15f)
        composeRule.onNodeWithTag("font_size_preset_large").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1.15f, selectedFontScale, 0.001f)

        // Trigger Guided Tour restart
        composeRule.onNodeWithTag("restart_onboarding_tour_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(tourRestarted)
    }

    // =========================================================================
    // 7. Actionable Error Card with Retry
    // =========================================================================

    @Test
    fun `actionable error card renders message and triggers retry`() {
        var retryClicks = 0
        composeRule.setContent {
            MyApplicationTheme {
                ActionableErrorCard(
                    errorMessage = "You appear to be offline. Reconnect and tap Retry.",
                    onRetry = { retryClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("You appear to be offline", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("retry_sync_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, retryClicks)
    }

    // =========================================================================
    // 8. Phase 1 UX Fixes — Honest Auth, Branding Auto-Save & Guard, Restore Guard
    // =========================================================================

    @Test
    fun `auth screen presents honest google sign-in without deceptive password fields`() {
        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Continue with Google", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("login_password_input").assertDoesNotExist()
    }

    @Test
    fun `business profile branding auto-saves logo immediately and confirms before removing it`() {
        val savedProfiles = mutableListOf<BusinessProfile>()

        composeRule.setContent {
            MyApplicationTheme {
                BusinessProfileScreen(
                    userId = "uid_branding",
                    profileState = UiState.Success(BusinessProfile(businessName = "Studio Nova")),
                    userEmailOrPhone = "owner@novastudio.in",
                    onSaveProfile = { profile, onSuccess, _ ->
                        savedProfiles.add(profile)
                        onSuccess()
                    },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Open Branding from Settings Hub
        composeRule.onNodeWithTag("settings_subtab_branding").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("branding_autosave_notice").assertIsDisplayed()

        // Tap Auto Logo -> immediately persists without pressing Save Business Details
        composeRule.onNodeWithTag("branding_logo_secondary_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedProfiles.size)
        assertTrue(savedProfiles.last().logoBase64.isNotBlank())

        // Tap Remove -> opens confirmation dialog; Cancel preserves logo
        composeRule.onNodeWithTag("branding_logo_clear").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destructive_confirmation_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedProfiles.size)

        // Tap Remove again -> Confirm clears logo and auto-saves
        composeRule.onNodeWithTag("branding_logo_clear").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_dialog_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, savedProfiles.size)
        assertTrue(savedProfiles.last().logoBase64.isBlank())
    }

    @Test
    fun `backup center confirms before restoring cloud snapshot and toggles overflow snapshots`() {
        val restoredPayloads = mutableListOf<String>()
        val snapshots = (1..6).map { i ->
            CloudBackupSnapshot(
                id = "snap_$i",
                userId = "uid_backup",
                backupLabel = "Cloud Snapshot #$i",
                customersCount = i,
                productsCount = 2,
                termsCount = 3,
                quotationsCount = 4,
                backupJson = """{"version":1,"id":"snap_$i"}"""
            )
        }

        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DataBackupAndCloudSectionCard(
                        userId = "uid_backup",
                        businessProfile = BusinessProfile(businessName = "Studio Nova"),
                        customers = emptyList(),
                        products = emptyList(),
                        terms = emptyList(),
                        quotations = emptyList(),
                        cloudBackups = snapshots,
                        onCreateCloudBackup = { _, _, _ -> },
                        onDeleteCloudBackup = {},
                        onRestoreFromJson = { json, onSuccess, _ ->
                            restoredPayloads.add(json)
                            onSuccess()
                        },
                        onShowMessage = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Only first 5 snapshots shown initially; 6th hidden behind Show all (6)
        composeRule.onNodeWithTag("restore_cloud_backup_snap_6").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_all_cloud_backups_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_all_cloud_backups_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("restore_cloud_backup_snap_6").performScrollTo().assertIsDisplayed()

        // Tap Restore on snap_1 -> confirmation dialog shown, Cancel aborts restore
        composeRule.onNodeWithTag("restore_cloud_backup_snap_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destructive_confirmation_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").performClick()
        composeRule.waitForIdle()
        assertTrue(restoredPayloads.isEmpty())

        // Tap Restore again -> Confirm executes restore with snapshot payload
        composeRule.onNodeWithTag("restore_cloud_backup_snap_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_dialog_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("""{"version":1,"id":"snap_1"}"""), restoredPayloads)
    }

    // =========================================================================
    // 9. Phase 2 UX — Dashboard Status Menu, Edit/Copy, Smart Filters,
    //    Builder Edit/Draft/Item-Edit/Unsaved Guard, Customer Quick-Quote
    // =========================================================================

    @Test
    fun `dashboard supports explicit status dropdown, edit and duplicate actions, and smart clear filters`() {
        val quote = Quotation(
            id = "q_201",
            quoteNumber = "BQ-2026-201",
            customerName = "Kavya Deshmukh",
            status = "SENT",
            grandTotal = 28500.0
        )
        val statusUpdates = mutableListOf<Pair<String, String>>()
        val editedQuotes = mutableListOf<String>()
        val duplicatedQuotes = mutableListOf<String>()

        composeRule.setContent {
            MyApplicationTheme {
                QuotationsDashboardScreen(
                    quotationsState = UiState.Success(listOf(quote)),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "Apex Studio"),
                    quotaStatus = QuotaUsageStatus(
                        dailyQuotationsCount = 1,
                        monthlyQuotationsCount = 1,
                        dailyInvoicesCount = 0,
                        monthlyInvoicesCount = 0,
                        effectiveDailyUsed = 1,
                        effectiveMonthlyUsed = 1,
                        isDailyLimitReached = false,
                        isMonthlyLimitReached = false,
                        isMonthlyPremiumActive = false,
                        premiumRemainingDays = 0,
                        paidQuotationCredits = 0,
                        requiresPaymentToCreate = false,
                        willConsumePaidCredit = false
                    ),
                    onCreateNewQuotation = {},
                    onEditQuotation = { editedQuotes.add(it.id) },
                    onDuplicateQuotation = { duplicatedQuotes.add(it.id) },
                    onConvertToInvoice = { _, _, _, _, _ -> },
                    onQuickAddTerm = {},
                    onUpdateStatus = { id, status -> statusUpdates.add(id to status) },
                    onDeleteQuotation = {},
                    onSeedSampleData = {},
                    onShowMessage = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Scroll to card and select Approved from explicit StatusBadge dropdown
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("quotation_card_q_201"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("status_badge_q_201").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("status_option_ACCEPTED").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("q_201" to "ACCEPTED"), statusUpdates)

        // Open overflow menu for Edit & Duplicate actions
        composeRule.onNodeWithTag("quotation_more_menu_q_201").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_quotation_button_q_201").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quotation_more_menu_q_201").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("duplicate_quotation_button_q_201").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("q_201"), editedQuotes)
        assertEquals(listOf("q_201"), duplicatedQuotes)

        // Search with no match -> shows No Matching Quotations + Clear Filters button (not Load Sample Data)
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("search_quotations_input"))
        composeRule.onNodeWithTag("search_quotations_input").performTextInput("zzzzz_nonexistent")
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("clear_quotation_filters_button"))
        composeRule.onNodeWithTag("clear_quotation_filters_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // After clearing filters, the quotation card is visible again
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("quotation_card_q_201"))
        composeRule.onNodeWithTag("quotation_card_q_201").assertIsDisplayed()
    }

    @Test
    fun `quotation builder supports edit mode, line item editing, draft saving, and unsaved changes discard guard`() {
        val customer = Customer(id = "cust_9", name = "Vikram Joshi", companyName = "Joshi Infra")
        val product = Product(id = "prod_9", name = "Italian Marble", unit = "sq/ft", rate = 500.0, taxPercent = 18.0)
        val existingQuote = Quotation(
            id = "quote_edit_1",
            userId = "u_1",
            quoteNumber = "BQ-2026-099",
            customerId = "cust_9",
            customerName = "Vikram Joshi · Joshi Infra",
            status = "SENT",
            validUntil = "2026-12-31",
            items = listOf(
                QuoteLineItem(
                    productId = "prod_9",
                    productName = "Italian Marble",
                    unit = "sq/ft",
                    quantity = 10.0,
                    rate = 500.0,
                    taxPercent = 18.0,
                    amount = 5900.0
                )
            ),
            subtotal = 5000.0,
            taxAmount = 900.0,
            grandTotal = 5900.0
        )
        val savedQuotations = mutableListOf<Quotation>()
        var backCalls = 0

        composeRule.setContent {
            MyApplicationTheme {
                QuotationBuilderScreen(
                    customers = listOf(customer),
                    products = listOf(product),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "Apex Studio"),
                    existingQuotesCount = 5,
                    initialQuotation = existingQuote,
                    onQuickAddCustomer = { _, done, _ -> done() },
                    onQuickAddProduct = { _, done, _ -> done() },
                    onQuickAddTerm = {},
                    onSaveQuotation = { q, after ->
                        savedQuotations.add(q)
                        after(q)
                    },
                    onBack = { backCalls++ },
                    onShowMessage = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Live breakdown is shown in sticky footer
        composeRule.onNodeWithTag("builder_price_breakdown").assertIsDisplayed()

        // Edit existing line item #0: change qty from 10 to 20 and tap Update Item
        composeRule.onNodeWithTag("edit_line_item_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("line_item_qty_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("line_item_qty_input").performScrollTo().performTextInput("20")
        composeRule.onNodeWithTag("add_line_item_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Pressing back with unsaved changes prompts confirmation; Keep Editing cancels
        composeRule.onNodeWithTag("builder_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destructive_confirmation_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_dialog_cancel_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, backCalls)

        // Save Draft preserves ID, sets status = DRAFT, and persists updated quantity (20)
        composeRule.onNodeWithTag("save_draft_quotation_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedQuotations.size)
        val saved = savedQuotations.first()
        assertEquals("quote_edit_1", saved.id)
        assertEquals("DRAFT", saved.status)
        assertEquals(1, saved.items.size)
        assertEquals(20.0, saved.items.first().quantity, 0.01)
        assertEquals(1, backCalls)
    }

    @Test
    fun `customers screen supports one-tap quick quote and smart clear search state`() {
        val sampleCustomer = Customer(id = "cust_1", name = "Rohan Kulkarni", companyName = "Kulkarni Build")
        val quickQuoteCustomers = mutableListOf<String>()

        composeRule.setContent {
            MyApplicationTheme {
                CustomersCrudScreen(
                    customersState = UiState.Success(listOf(sampleCustomer)),
                    productsCount = 2,
                    onCreateQuoteForCustomer = { quickQuoteCustomers.add(it.id) },
                    onSaveCustomer = { _, _, _ -> },
                    onDeleteCustomer = {},
                    onSeedSampleData = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Tap + Quote shortcut on customer card
        composeRule.onNodeWithTag("create_quote_for_customer_cust_1").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("cust_1"), quickQuoteCustomers)

        // Search with no match -> shows Clear Search button instead of Load Sample Data
        composeRule.onNodeWithTag("search_customers_input").performTextInput("nobody_matches")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_customers_empty_search_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customer_card_cust_1").assertIsDisplayed()
    }

    @Test
    fun `customer editor keeps the input and shows the error when the save fails, and closes after success`() {
        var attempts = 0
        composeRule.setContent {
            MyApplicationTheme {
                CustomersCrudScreen(
                    customersState = UiState.Success(emptyList()),
                    onSaveCustomer = { _, onSuccess, onError ->
                        attempts++
                        if (attempts == 1) onError("You appear to be offline.") else onSuccess()
                    },
                    onDeleteCustomer = {},
                    onSeedSampleData = {}
                )
            }
        }
        composeRule.onNodeWithTag("add_customer_fab").performClick()
        composeRule.onNodeWithTag("customer_name_input").performTextInput("Meera Nair")
        composeRule.onNodeWithTag("save_customer_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("customer_save_error").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_name_input").assertTextContains("Meera Nair")

        composeRule.onNodeWithTag("save_customer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customer_editor_dialog").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun `product editor keeps the input and shows the error when the save fails, and closes after success`() {
        var attempts = 0
        composeRule.setContent {
            MyApplicationTheme {
                ProductsCrudScreen(
                    productsState = UiState.Success(emptyList()),
                    onSaveProduct = { _, onSuccess, onError ->
                        attempts++
                        if (attempts == 1) onError("You appear to be offline.") else onSuccess()
                    },
                    onDeleteProduct = {},
                    onSeedSampleData = {}
                )
            }
        }
        composeRule.onNodeWithTag("add_product_fab").performClick()
        composeRule.onNodeWithTag("product_name_input").performTextInput("Teak Door")
        composeRule.onNodeWithTag("product_rate_input").performTextInput("12500")
        composeRule.onNodeWithTag("save_product_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("product_save_error").assertIsDisplayed()
        composeRule.onNodeWithTag("product_name_input").assertTextContains("Teak Door")

        composeRule.onNodeWithTag("save_product_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("product_editor_dialog").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun `customer card opens the dialler and history, and search covers email, address and tax ID`() {
        val customer = Customer(
            id = "cust_1",
            name = "Rohan Kulkarni",
            phone = "+91 98200 12345",
            email = "rohan@kulkarni.in",
            address = "MG Road, Pune",
            taxId = "27AABCU9603R1ZM"
        )
        val historyFor = mutableListOf<String>()
        composeRule.setContent {
            MyApplicationTheme {
                CustomersCrudScreen(
                    customersState = UiState.Success(listOf(customer, Customer(id = "cust_2", name = "No Phone"))),
                    onSaveCustomer = { _, _, _ -> },
                    onDeleteCustomer = {},
                    onSeedSampleData = {},
                    onViewCustomerHistory = { historyFor.add(it.id) }
                )
            }
        }

        composeRule.onNodeWithTag("call_customer_cust_2").assertDoesNotExist()
        composeRule.onNodeWithTag("customer_history_cust_1").performClick()
        assertEquals(listOf("cust_1"), historyFor)

        composeRule.onNodeWithTag("call_customer_cust_1").performClick()
        composeRule.waitForIdle()
        val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, started.action)
        assertEquals("+91 98200 12345", started.data?.schemeSpecificPart)

        listOf("rohan@", "mg road", "27aabcu").forEach { query ->
            composeRule.onNodeWithTag("search_customers_input").performTextClearance()
            composeRule.onNodeWithTag("search_customers_input").performTextInput(query)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("customer_card_cust_1").assertExists()
            composeRule.onNodeWithTag("customer_card_cust_2").assertDoesNotExist()
        }
    }

    // =========================================================================
    // 10. Phase 3 UX — Shimmer Loading Skeletons, Interactive KPI & Counts,
    //     Builder Readiness Chips & Validity/Discount Presets
    // =========================================================================

    @Test
    fun `loading states render shimmer skeletons on quotations and customers screens`() {
        var showCustomers by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            MyApplicationTheme {
                if (!showCustomers) {
                    QuotationsDashboardScreen(
                        quotationsState = UiState.Loading,
                        terms = emptyList(),
                        businessProfile = BusinessProfile(businessName = "Apex Studio"),
                        quotaStatus = QuotaUsageStatus(
                            dailyQuotationsCount = 0,
                            monthlyQuotationsCount = 0,
                            dailyInvoicesCount = 0,
                            monthlyInvoicesCount = 0,
                            effectiveDailyUsed = 0,
                            effectiveMonthlyUsed = 0,
                            isDailyLimitReached = false,
                            isMonthlyLimitReached = false,
                            isMonthlyPremiumActive = false,
                            premiumRemainingDays = 0,
                            paidQuotationCredits = 0,
                            requiresPaymentToCreate = false,
                            willConsumePaidCredit = false
                        ),
                        onCreateNewQuotation = {},
                        onConvertToInvoice = { _, _, _, _, _ -> },
                        onQuickAddTerm = {},
                        onUpdateStatus = { _, _ -> },
                        onDeleteQuotation = {},
                        onSeedSampleData = {},
                        onShowMessage = {}
                    )
                } else {
                    CustomersCrudScreen(
                        customersState = UiState.Loading,
                        productsCount = 0,
                        onSaveCustomer = { _, _, _ -> },
                        onDeleteCustomer = {},
                        onSeedSampleData = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onAllNodes(hasScrollAction())[0].performSemanticsAction(SemanticsActions.ScrollToIndex) {
            it(2)
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithTag("quotations_loading_skeleton").assertIsDisplayed()

        showCustomers = true
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithTag("customers_loading_skeleton").assertIsDisplayed()
    }

    @Test
    fun `dashboard kpi cards filter quotations interactively and status pills show live counts`() {
        val sentQuote = Quotation(
            id = "q_sent",
            quoteNumber = "BQ-2026-301",
            customerName = "Nikhil Verma",
            status = "SENT",
            grandTotal = 12000.0
        )
        val approvedQuote = Quotation(
            id = "q_acc",
            quoteNumber = "BQ-2026-302",
            customerName = "Priya Sharma",
            status = "ACCEPTED",
            grandTotal = 34000.0
        )

        composeRule.setContent {
            MyApplicationTheme {
                QuotationsDashboardScreen(
                    quotationsState = UiState.Success(listOf(sentQuote, approvedQuote)),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "Apex Studio"),
                    quotaStatus = QuotaUsageStatus(
                        dailyQuotationsCount = 2,
                        monthlyQuotationsCount = 2,
                        dailyInvoicesCount = 0,
                        monthlyInvoicesCount = 0,
                        effectiveDailyUsed = 2,
                        effectiveMonthlyUsed = 2,
                        isDailyLimitReached = false,
                        isMonthlyLimitReached = false,
                        isMonthlyPremiumActive = false,
                        premiumRemainingDays = 0,
                        paidQuotationCredits = 0,
                        requiresPaymentToCreate = false,
                        willConsumePaidCredit = false
                    ),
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

        // Verify live counts on status filter pills (same list item as the search field)
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("search_quotations_input"))
        composeRule.onNodeWithTag("status_filter_ALL").assertTextContains("All (2)")
        composeRule.onNodeWithTag("status_filter_SENT").assertTextContains("Sent (1)")
        composeRule.onNodeWithTag("status_filter_ACCEPTED").assertTextContains("Approved (1)")

        // Tap Approved KPI card -> filters down to only ACCEPTED quotations
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("kpi_approved_card"))
        composeRule.onNodeWithTag("kpi_approved_card").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("quotation_card_q_acc"))
        composeRule.onNodeWithTag("quotation_card_q_acc").assertIsDisplayed()
        composeRule.onNodeWithTag("quotation_card_q_sent").assertDoesNotExist()

        // Tap Total Quoted KPI card -> resets back to ALL quotations
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("kpi_total_quoted_card"))
        composeRule.onNodeWithTag("kpi_total_quoted_card").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("quotation_card_q_sent"))
        composeRule.onNodeWithTag("quotation_card_q_sent").assertIsDisplayed()
    }

    @Test
    fun `quotation builder displays step readiness strip and applies validity and discount quick presets`() {
        val customer = Customer(id = "cust_12", name = "Ananya Rao", companyName = "Rao Interiors")
        val product = Product(id = "prod_12", name = "Quartz Slab", unit = "sq/ft", rate = 500.0, taxPercent = 18.0)
        val initialQuote = Quotation(
            id = "q_preset_1",
            userId = "u_1",
            quoteNumber = "BQ-2026-401",
            customerId = "cust_12",
            customerName = "Ananya Rao · Rao Interiors",
            status = "DRAFT",
            validUntil = "2026-12-31",
            items = listOf(
                QuoteLineItem(
                    productId = "prod_12",
                    productName = "Quartz Slab",
                    unit = "sq/ft",
                    quantity = 10.0,
                    rate = 500.0,
                    taxPercent = 18.0,
                    amount = 5900.0
                )
            ),
            subtotal = 5000.0,
            taxAmount = 900.0,
            grandTotal = 5900.0
        )
        val expectedPlus30Date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 30) }.time
        )

        composeRule.setContent {
            MyApplicationTheme {
                QuotationBuilderScreen(
                    customers = listOf(customer),
                    products = listOf(product),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "Apex Studio"),
                    existingQuotesCount = 3,
                    initialQuotation = initialQuote,
                    onQuickAddCustomer = { _, done, _ -> done() },
                    onQuickAddProduct = { _, done, _ -> done() },
                    onQuickAddTerm = {},
                    onSaveQuotation = { q, after -> after(q) },
                    onBack = {},
                    onShowMessage = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Step readiness strip is visible
        composeRule.onNodeWithTag("builder_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("step_chip_client").assertIsDisplayed()
        composeRule.onNodeWithTag("step_chip_items").assertTextContains("Items (1)", substring = true)

        // Tap +30d validity preset -> updates validUntil input
        composeRule.onNodeWithTag("validity_preset_30").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quote_valid_until_input").assertTextContains(expectedPlus30Date)

        // Tap 10% quick discount preset -> 10% of the 5000 subtotal (before GST) = 500, reflected in input & sticky footer breakdown
        composeRule.onNodeWithTag("discount_preset_10").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quote_discount_input").assertTextContains("500")
        composeRule.onNodeWithTag("builder_price_breakdown").assertTextContains("Disc -₹500", substring = true)

        // Tap None discount preset -> resets discount to 0
        composeRule.onNodeWithTag("discount_preset_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quote_discount_input").assertTextContains("0")
    }

    // =========================================================================
    // 10. Phase B UX — Vertical Settings Hub, Decluttered Empty Dashboard,
    //     Inline Quick Start Checklist & Approved/Invoiced KPI Filter Parity
    // =========================================================================

    @Test
    fun `settings hub exposes all six destinations and navigates into terms and back`() {
        val sampleTerms = listOf(
            TermCondition(id = "t_1", title = "Payment Schedule", content = "50% advance")
        )

        composeRule.setContent {
            MyApplicationTheme {
                BusinessProfileScreen(
                    userId = "uid_hub",
                    profileState = UiState.Success(BusinessProfile(businessName = "Apex Studio")),
                    userEmailOrPhone = "owner@apex.in",
                    termsState = UiState.Success(sampleTerms),
                    onSaveProfile = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        // All 6 Settings Hub destinations are discoverable vertically
        listOf(
            "settings_subtab_info",
            "settings_subtab_branding",
            "settings_subtab_terms",
            "settings_subtab_appearance",
            "settings_subtab_backup",
            "settings_subtab_billing"
        ).forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }

        // Open Terms & Conditions sub-screen
        composeRule.onNodeWithTag("settings_subtab_terms").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_back_to_hub_button").assertIsDisplayed()
        composeRule.onNodeWithText("Payment Schedule", substring = true).assertIsDisplayed()

        // Navigate back to Settings Hub
        composeRule.onNodeWithTag("settings_back_to_hub_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_subtab_info").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `empty dashboard hides zeroed chrome, shows dismissible quick start, and opens business profile`() {
        var dismissed = false
        var profileOpened = false
        var createClicked = false

        composeRule.setContent {
            MyApplicationTheme {
                QuotationsDashboardScreen(
                    quotationsState = UiState.Success(emptyList()),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "My Business"),
                    quotaStatus = QuotaUsageStatus(
                        dailyQuotationsCount = 0,
                        monthlyQuotationsCount = 0,
                        dailyInvoicesCount = 0,
                        monthlyInvoicesCount = 0,
                        effectiveDailyUsed = 0,
                        effectiveMonthlyUsed = 0,
                        isDailyLimitReached = false,
                        isMonthlyLimitReached = false,
                        isMonthlyPremiumActive = false,
                        premiumRemainingDays = 0,
                        paidQuotationCredits = 0,
                        requiresPaymentToCreate = false,
                        willConsumePaidCredit = false
                    ),
                    showQuickStartChecklist = !dismissed,
                    onDismissQuickStart = { dismissed = true },
                    onOpenBusinessProfile = { profileOpened = true },
                    onCreateNewQuotation = { createClicked = true },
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

        // Zeroed KPI, search, and removed backup banner are hidden
        composeRule.onNodeWithTag("kpi_total_quoted_card").assertDoesNotExist()
        composeRule.onNodeWithTag("search_quotations_input").assertDoesNotExist()
        composeRule.onNodeWithTag("dashboard_backup_quick_card").assertDoesNotExist()

        // Calm header profile button & inline Quick Start checklist work
        composeRule.onNodeWithTag("dashboard_business_profile_button").assertIsDisplayed().performClick()
        assertTrue(profileOpened)

        composeRule.onNodeWithTag("quick_start_checklist_card").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_quick_start_button").performClick()
        assertTrue(dismissed)

        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("empty_create_quotation_button"))
        composeRule.onNodeWithTag("empty_create_quotation_button").performClick()
        assertTrue(createClicked)
    }

    @Test
    fun `approved and invoiced KPI card filters both accepted and invoiced quotations`() {
        val quotes = listOf(
            Quotation(id = "q_draft", quoteNumber = "BQ-01", customerName = "Draft Co", status = "DRAFT", grandTotal = 1000.0),
            Quotation(id = "q_accepted", quoteNumber = "BQ-02", customerName = "Approved Co", status = "ACCEPTED", grandTotal = 2000.0),
            Quotation(
                id = "q_invoiced",
                quoteNumber = "BQ-03",
                customerName = "Invoiced Co",
                status = "INVOICED",
                invoiceNumber = "INV-01",
                grandTotal = 3000.0
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                QuotationsDashboardScreen(
                    quotationsState = UiState.Success(quotes),
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "Apex Studio"),
                    quotaStatus = QuotaUsageStatus(
                        dailyQuotationsCount = 3,
                        monthlyQuotationsCount = 3,
                        dailyInvoicesCount = 1,
                        monthlyInvoicesCount = 1,
                        effectiveDailyUsed = 3,
                        effectiveMonthlyUsed = 3,
                        isDailyLimitReached = false,
                        isMonthlyLimitReached = false,
                        isMonthlyPremiumActive = false,
                        premiumRemainingDays = 0,
                        paidQuotationCredits = 0,
                        requiresPaymentToCreate = false,
                        willConsumePaidCredit = false
                    ),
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

        // Tap Approved & Invoiced KPI card -> keeps ACCEPTED + INVOICED, hides DRAFT
        composeRule.onNodeWithTag("kpi_approved_card").performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("quotation_card_q_accepted"))
        composeRule.onNodeWithTag("quotation_card_q_accepted").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("quotation_card_q_invoiced"))
        composeRule.onNodeWithTag("quotation_card_q_invoiced").assertIsDisplayed()
        composeRule.onNodeWithTag("quotation_card_q_draft").assertDoesNotExist()
    }
}
