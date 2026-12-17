package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.BusinessProfile
import com.example.data.Customer
import com.example.data.Product
import com.example.data.QuotaPolicyHelper
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyEditDraft
import com.example.data.WarrantyTerm
import com.example.ui.screens.ProductsCrudScreen
import com.example.ui.screens.QuotationBuilderScreen
import com.example.ui.screens.WarrantyBuilderScreen
import com.example.ui.screens.WarrantyEditScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuotationProductWarrantyFixesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLargeCustomers(count: Int = 60): List<Customer> =
        (1..count).map { idx ->
            val padded = idx.toString().padStart(2, '0')
            if (idx == 42) {
                Customer(
                    id = "cust_42",
                    name = "Apex Interiors",
                    companyName = "Apex Design Studio Pvt Ltd",
                    phone = "9876543042",
                    email = "billing@apexinteriors.in",
                    address = "Suite 42, Bandra Kurla Complex, Mumbai"
                )
            } else if (idx == 55) {
                Customer(
                    id = "cust_55",
                    name = "Zenith Builders",
                    companyName = "Zenith Infra LLP",
                    phone = "9876543055",
                    email = "procurement@zenithbuilders.in",
                    address = "Plot 55, Hinjewadi Phase 2, Pune"
                )
            } else {
                Customer(
                    id = "cust_$padded",
                    name = "Customer Account $padded",
                    companyName = "Enterprise Corp $padded",
                    phone = "98000000$padded",
                    email = "client$padded@example.com",
                    address = "Sector $padded, Industrial Area"
                )
            }
        }

    private fun sampleProductsForResponsiveness(): List<Product> = listOf(
        Product(
            id = "prod_long_1",
            name = "Commercial Anti-Static Self-Leveling Epoxy Flooring System (3mm Heavy Duty)",
            description = "Includes diamond grinding surface preparation, moisture barrier primer, and UV-resistant polyurethane topcoat.",
            unit = "sq/ft",
            rate = 185.50,
            taxPercent = 18.0,
            sku = "EPX-HD-3000-PRO"
        ),
        Product(
            id = "prod_long_2",
            name = "Industrial Three-Phase Servo Voltage Stabilizer 25kVA Oil Cooled",
            description = "Digital micro-controller protection with overload cutoff and bypass switch.",
            unit = "pcs",
            rate = 42500.0,
            taxPercent = 18.0,
            sku = "SRV-25KVA-IND"
        ),
        Product(
            id = "prod_short_3",
            name = "Site Consultation",
            description = "",
            unit = "hrs",
            rate = 1200.0,
            taxPercent = 18.0,
            sku = ""
        )
    )

    private fun sampleWarrantyTermsNoneDefault(): List<WarrantyTerm> = listOf(
        WarrantyTerm(
            id = "wt_1",
            title = "Standard 1-Year Manufacturing Coverage",
            content = "Covers defects in materials and workmanship under normal indoor operating conditions.",
            defaultSelected = false,
            isActive = true
        ),
        WarrantyTerm(
            id = "wt_2",
            title = "Extended Waterproofing & Peeling Protection",
            content = "Covers blistering, delamination, and seepage across all treated concrete surfaces.",
            defaultSelected = false,
            isActive = true
        ),
        WarrantyTerm(
            id = "wt_3",
            title = "Annual Preventive Maintenance Clause",
            content = "Requires yearly inspection by an authorized service engineer to remain valid.",
            defaultSelected = false,
            isActive = true
        ),
        WarrantyTerm(
            id = "wt_4",
            title = "On-Site Replacement Guarantee",
            content = "Defective hardware components are replaced on-site within 7 business days.",
            defaultSelected = false,
            isActive = true
        )
    )

    // =========================================================================
    // PHASE 2: CUSTOMER SELECTION IN QUOTATIONS
    // =========================================================================

    @Test
    @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun quotationBuilder_mobileViewport_showsAllCustomersSupportsSearchAndSavesSelectedCustomer() {
        val customers = sampleLargeCustomers(60)
        val products = sampleProductsForResponsiveness()
        var savedQuotation: Quotation? = null

        composeRule.setContent {
            MyApplicationTheme {
                QuotationBuilderScreen(
                    customers = customers,
                    products = products,
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "BizQuote Demo Co"),
                    existingQuotesCount = 4,
                    onQuickAddCustomer = { _, done, _ -> done() },
                    onQuickAddProduct = { _, done, _ -> done() },
                    onQuickAddTerm = {},
                    onSaveQuotation = { draft, afterSave ->
                        val persisted = draft.copy(id = "quote_saved_42")
                        savedQuotation = persisted
                        afterSave(persisted)
                    },
                    onBack = {},
                    onShowMessage = {}
                )
            }
        }

        // No customer is preselected, so a quotation cannot go to the wrong customer by accident
        composeRule.onNodeWithTag("select_customer_dropdown")
            .assertIsDisplayed()
            .assertTextContains("Tap to choose a customer", substring = true)

        // Single tap MUST open the searchable customer picker (verifies double-toggle bug is fixed)
        composeRule.onNodeWithTag("select_customer_dropdown").performClick()
        composeRule.onNodeWithTag("quotation_customer_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("quotation_customer_picker_count")
            .assertTextContains("60 customers available", substring = true)

        // Search for customer #42 in the 60-customer list
        composeRule.onNodeWithTag("quotation_customer_search_input")
            .performTextInput("Apex Interiors")
        composeRule.onNodeWithTag("quotation_customer_picker_count")
            .assertTextContains("Showing 1 of 60 customers", substring = true)

        // Select customer #42
        composeRule.onNodeWithTag("quotation_pick_customer_cust_42")
            .assertIsDisplayed()
            .performClick()

        // Picker closes and quotation displays the newly selected customer
        composeRule.onNodeWithTag("quotation_customer_picker_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("select_customer_dropdown")
            .assertTextContains("Apex Interiors", substring = true)

        // No product is preselected either: choose one, add the line item and submit
        composeRule.onNodeWithTag("select_product_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("pick_product_prod_short_3").performClick()
        composeRule.onNodeWithTag("add_line_item_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("create_quotation_submit_button").performClick()
        composeRule.waitForIdle()

        val saved = requireNotNull(savedQuotation)
        assertEquals("cust_42", saved.customerId)
        assertEquals("Apex Interiors · Apex Design Studio Pvt Ltd", saved.customerName)
        assertEquals("9876543042", saved.customerPhone)
        assertEquals("billing@apexinteriors.in", saved.customerEmail)
        assertEquals(1, saved.items.size)
        assertEquals("Site Consultation", saved.items.first().productName)
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun quotationBuilder_reopeningSavedQuotation_displaysPersistedCustomerAndAllowsChanging() {
        val customers = sampleLargeCustomers(60)
        val products = sampleProductsForResponsiveness()
        val existingQuote = Quotation(
            id = "quote_existing_1",
            quoteNumber = "BQ-2026-042",
            customerId = "cust_42",
            customerName = "Apex Interiors",
            customerPhone = "9876543042",
            customerEmail = "billing@apexinteriors.in",
            customerAddress = "Suite 42, Bandra Kurla Complex, Mumbai",
            items = listOf(
                QuoteLineItem(
                    productId = "prod_long_1",
                    productName = products.first().name,
                    unit = "sq/ft",
                    quantity = 10.0,
                    rate = 185.50,
                    taxPercent = 18.0,
                    amount = 2188.90
                )
            )
        )
        var updatedQuotation: Quotation? = null

        composeRule.setContent {
            MyApplicationTheme {
                QuotationBuilderScreen(
                    customers = customers,
                    products = products,
                    terms = emptyList(),
                    businessProfile = BusinessProfile(businessName = "BizQuote Demo Co"),
                    existingQuotesCount = 5,
                    initialQuotation = existingQuote,
                    onQuickAddCustomer = { _, done, _ -> done() },
                    onQuickAddProduct = { _, done, _ -> done() },
                    onQuickAddTerm = {},
                    onSaveQuotation = { draft, _ -> updatedQuotation = draft },
                    onBack = {},
                    onShowMessage = {}
                )
            }
        }

        // Reopened quotation shows persisted customer #42 (NOT customer #1)
        composeRule.onNodeWithTag("select_customer_dropdown")
            .assertIsDisplayed()
            .assertTextContains("Apex Interiors", substring = true)

        // Change customer via search to customer #55
        composeRule.onNodeWithTag("select_customer_dropdown").performClick()
        composeRule.onNodeWithTag("quotation_customer_search_input").performTextInput("9876543055")
        composeRule.onNodeWithTag("quotation_pick_customer_cust_55").performClick()

        composeRule.onNodeWithTag("select_customer_dropdown")
            .assertTextContains("Zenith Builders", substring = true)

        composeRule.onNodeWithTag("create_quotation_submit_button").performClick()
        composeRule.waitForIdle()

        val saved = requireNotNull(updatedQuotation)
        assertEquals("quote_existing_1", saved.id)
        assertEquals("cust_55", saved.customerId)
        assertEquals("Zenith Builders · Zenith Infra LLP", saved.customerName)
    }

    // =========================================================================
    // PHASE 3: PRODUCT & SERVICES PAGE RESPONSIVENESS ACROSS SCREEN SIZES
    // =========================================================================

    private fun assertProductsLayoutFitsViewport(expectTwoColumnGrid: Boolean) {
        val rootBounds = composeRule.onNodeWithTag("products_screen_root").getUnclippedBoundsInRoot()
        val addBtnBounds = composeRule.onNodeWithTag("add_product_fab").getUnclippedBoundsInRoot()
        val searchBounds = composeRule.onNodeWithTag("search_products_input").getUnclippedBoundsInRoot()
        val card1Bounds = composeRule.onNodeWithTag("product_card_prod_long_1").getUnclippedBoundsInRoot()
        val card2Bounds = composeRule.onNodeWithTag("product_card_prod_long_2").getUnclippedBoundsInRoot()
        val edit1Bounds = composeRule.onNodeWithTag("edit_product_button_prod_long_1").getUnclippedBoundsInRoot()
        val del1Bounds = composeRule.onNodeWithTag("delete_product_button_prod_long_1").getUnclippedBoundsInRoot()

        // No horizontal overflow outside root bounds
        assertTrue("Add button must not overflow right edge", addBtnBounds.right <= rootBounds.right + 1.dp)
        assertTrue("Search bar must not overflow right edge", searchBounds.right <= rootBounds.right + 1.dp)
        assertTrue("Card 1 must not overflow right edge", card1Bounds.right <= rootBounds.right + 1.dp)
        assertTrue("Card 2 must not overflow right edge", card2Bounds.right <= rootBounds.right + 1.dp)
        assertTrue("Edit button must stay inside Card 1", edit1Bounds.right <= card1Bounds.right + 1.dp)
        assertTrue("Delete button must stay inside Card 1", del1Bounds.right <= card1Bounds.right + 1.dp)
        assertTrue("Edit and Delete buttons must not overlap", edit1Bounds.right <= del1Bounds.left + 1.dp)

        // Minimum 48dp accessible touch target height on primary actions
        assertTrue("Add button height >= 48dp", (addBtnBounds.bottom - addBtnBounds.top) >= 47.dp)
        assertTrue("Edit button height >= 48dp", (edit1Bounds.bottom - edit1Bounds.top) >= 47.dp)
        assertTrue("Delete button height >= 48dp", (del1Bounds.bottom - del1Bounds.top) >= 47.dp)

        if (expectTwoColumnGrid) {
            assertTrue(
                "Wide screen should arrange Card 1 and Card 2 side-by-side (left1=${card1Bounds.left}, left2=${card2Bounds.left})",
                card1Bounds.right <= card2Bounds.left + 1.dp
            )
            assertTrue(
                "Wide screen cards in row 1 should align at top",
                abs((card1Bounds.top - card2Bounds.top).value) <= 2f
            )
        } else {
            assertTrue(
                "Compact mobile screen should stack Card 2 below Card 1",
                card2Bounds.top >= card1Bounds.bottom - 1.dp
            )
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun productsScreen_smallMobile320dp_rendersWithoutOverflowAndEditorFits() {
        val products = sampleProductsForResponsiveness()
        composeRule.setContent {
            MyApplicationTheme {
                ProductsCrudScreen(
                    productsState = UiState.Success(products),
                    onSaveProduct = { _, _, _ -> },
                    onDeleteProduct = {},
                    onSeedSampleData = {}
                )
            }
        }

        assertProductsLayoutFitsViewport(expectTwoColumnGrid = false)

        // Verify GST badge is visible on all 3 products even when descriptions are non-blank
        composeRule.onAllNodesWithText("GST 18%").assertCountEquals(3)

        // Verify ProductEditorDialog opens and rate/tax inputs fit cleanly on 320dp width
        composeRule.onNodeWithTag("edit_product_button_prod_long_1").performClick()
        composeRule.onNodeWithTag("product_editor_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("product_rate_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("product_tax_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun productsScreen_mediumMobile360dp_rendersCleanVerticalCards() {
        val products = sampleProductsForResponsiveness()
        composeRule.setContent {
            MyApplicationTheme {
                ProductsCrudScreen(
                    productsState = UiState.Success(products),
                    onSaveProduct = { _, _, _ -> },
                    onDeleteProduct = {},
                    onSeedSampleData = {}
                )
            }
        }

        assertProductsLayoutFitsViewport(expectTwoColumnGrid = false)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun productsScreen_largeMobile411dp_rendersCleanVerticalCards() {
        val products = sampleProductsForResponsiveness()
        composeRule.setContent {
            MyApplicationTheme {
                ProductsCrudScreen(
                    productsState = UiState.Success(products),
                    onSaveProduct = { _, _, _ -> },
                    onDeleteProduct = {},
                    onSeedSampleData = {}
                )
            }
        }

        assertProductsLayoutFitsViewport(expectTwoColumnGrid = false)
    }

    @Test
    @Config(qualifiers = "w768dp-h1024dp-xhdpi")
    fun productsScreen_tablet768dp_switchesToTwoColumnResponsiveGrid() {
        val products = sampleProductsForResponsiveness()
        composeRule.setContent {
            MyApplicationTheme {
                ProductsCrudScreen(
                    productsState = UiState.Success(products),
                    onSaveProduct = { _, _, _ -> },
                    onDeleteProduct = {},
                    onSeedSampleData = {}
                )
            }
        }

        assertProductsLayoutFitsViewport(expectTwoColumnGrid = true)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-mdpi")
    fun productsScreen_desktop1280dp_centersConstrainedTwoColumnGrid() {
        val products = sampleProductsForResponsiveness()
        composeRule.setContent {
            MyApplicationTheme {
                ProductsCrudScreen(
                    productsState = UiState.Success(products),
                    onSaveProduct = { _, _, _ -> },
                    onDeleteProduct = {},
                    onSeedSampleData = {}
                )
            }
        }

        assertProductsLayoutFitsViewport(expectTwoColumnGrid = true)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun productsScreen_smallMobileWithLargeFontScale130Percent_noOverflowOrClipping() {
        val products = sampleProductsForResponsiveness()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                MyApplicationTheme {
                    ProductsCrudScreen(
                        productsState = UiState.Success(products),
                        onSaveProduct = { _, _, _ -> },
                        onDeleteProduct = {},
                        onSeedSampleData = {}
                    )
                }
            }
        }

        val rootBounds = composeRule.onNodeWithTag("products_screen_root").getUnclippedBoundsInRoot()
        val addBtnBounds = composeRule.onNodeWithTag("add_product_fab").getUnclippedBoundsInRoot()
        val card1Bounds = composeRule.onNodeWithTag("product_card_prod_long_1").getUnclippedBoundsInRoot()
        val edit1Bounds = composeRule.onNodeWithTag("edit_product_button_prod_long_1").getUnclippedBoundsInRoot()
        val del1Bounds = composeRule.onNodeWithTag("delete_product_button_prod_long_1").getUnclippedBoundsInRoot()

        assertTrue("Add button stays within 320dp viewport at 1.3x fontScale", addBtnBounds.right <= rootBounds.right + 1.dp)
        assertTrue("Card 1 stays within 320dp viewport at 1.3x fontScale", card1Bounds.right <= rootBounds.right + 1.dp)
        assertTrue("Edit and Del buttons do not collide at 1.3x fontScale", edit1Bounds.right <= del1Bounds.left + 1.dp)
    }

    // =========================================================================
    // PHASE 4: WARRANTY SELECTABLE DROPDOWN & PERSISTENCE
    // =========================================================================

    @Test
    @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun warrantyBuilder_hidesUnselectedWarrantiesByDefault_opensDropdownAndSavesSelection() {
        val customers = listOf(
            Customer(id = "c_w1", name = "Meera Nair", phone = "9820011223", address = "MG Road, Kochi")
        )
        val products = sampleProductsForResponsiveness()
        val terms = sampleWarrantyTermsNoneDefault()
        var submittedWarranty: WarrantyCertificate? = null

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyBuilderScreen(
                    customers = customers,
                    products = products,
                    warrantyTerms = terms,
                    entitlementSummary = QuotaPolicyHelper.computeEntitlementSummary(BusinessProfile(), null),
                    isSubmitting = false,
                    submitError = null,
                    onBack = {},
                    onCreateInlineWarrantyTerm = { _, done -> done(true) },
                    onSubmitWarranty = { cert, _, _, _ -> submittedWarranty = cert }
                )
            }
        }

        // 1. Duration shows ONLY currently selected value ("1 Year") in dropdown; other options NOT permanently rendered
        composeRule.onNodeWithTag("warranty_duration_dropdown")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("1 Year", substring = true)
        composeRule.onNodeWithTag("warranty_duration_option_3").assertDoesNotExist()
        composeRule.onNodeWithTag("warranty_duration_option_5").assertDoesNotExist()

        // Tap duration dropdown -> selectable list opens -> choose 3 Years
        composeRule.onNodeWithTag("warranty_duration_dropdown").performClick()
        composeRule.onNodeWithTag("warranty_duration_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_duration_option_3").performClick()
        composeRule.onNodeWithTag("warranty_duration_picker_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("warranty_duration_dropdown")
            .assertTextContains("3 Years", substring = true)

        // 2. Warranty Terms shows ONLY "No warranty selected"; NONE of the 4 unselected warranties appear permanently
        composeRule.onNodeWithTag("warranty_select_terms_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("No warranty selected", substring = true)
        composeRule.onNodeWithTag("warranty_builder_terms_scroll_list").assertDoesNotExist()
        composeRule.onNodeWithText("Standard 1-Year Manufacturing Coverage").assertDoesNotExist()
        composeRule.onNodeWithText("Extended Waterproofing & Peeling Protection").assertDoesNotExist()
        composeRule.onNodeWithText("Annual Preventive Maintenance Clause").assertDoesNotExist()
        composeRule.onNodeWithText("On-Site Replacement Guarantee").assertDoesNotExist()

        // Tap warranty selector -> picker dialog opens showing all 4 available warranties -> select wt_2
        composeRule.onNodeWithTag("warranty_select_terms_button").performClick()
        composeRule.onNodeWithTag("warranty_terms_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_pick_term_checkbox_wt_2").performClick()
        composeRule.onNodeWithTag("warranty_terms_picker_dialog_done_button").performClick()
        composeRule.onNodeWithTag("warranty_terms_picker_dialog").assertDoesNotExist()

        // After selection: field shows selected warranty, unselected warranties remain hidden
        composeRule.onNodeWithTag("warranty_select_terms_button")
            .assertTextContains("Extended Waterproofing & Peeling Protection", substring = true)
        composeRule.onNodeWithTag("warranty_builder_selected_term_wt_2").assertIsDisplayed()
        composeRule.onNodeWithText("Standard 1-Year Manufacturing Coverage").assertDoesNotExist()
        composeRule.onNodeWithText("Annual Preventive Maintenance Clause").assertDoesNotExist()
        composeRule.onNodeWithText("On-Site Replacement Guarantee").assertDoesNotExist()

        // Select customer + product and submit
        composeRule.onNodeWithTag("warranty_select_customer_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("warranty_pick_customer_c_w1").performClick()
        composeRule.onNodeWithTag("warranty_select_product_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("warranty_pick_product_prod_long_2").performClick()

        composeRule.onNodeWithTag("warranty_create_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val saved = requireNotNull(submittedWarranty)
        assertEquals(3, saved.durationYears)
        assertEquals(1, saved.selectedWarrantyTerms.size)
        assertEquals(terms[1].formattedClause(), saved.selectedWarrantyTerms.first())
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun warrantyEditScreen_reopensWithSavedWarrantyOnly_changesSelectionWithoutDuplicates() {
        val nowMillis = 1_765_000_000_000L
        val terms = sampleWarrantyTermsNoneDefault()
        val savedCert = WarrantyCertificate(
            id = "wc_saved_101",
            certificateNumber = "WC-2026-101",
            issueDate = "2026-12-06",
            createdAt = Timestamp(Date(nowMillis - 1000L)),
            customerId = "c_w1",
            customerName = "Meera Nair",
            customerAddress = "MG Road, Kochi",
            productId = "prod_long_2",
            productName = "Industrial Three-Phase Servo Voltage Stabilizer 25kVA Oil Cooled",
            durationYears = 3,
            startDate = "2026-12-06",
            expiryDate = "2029-12-06",
            selectedWarrantyTerms = listOf(terms[1].formattedClause())
        )
        var savedId: String? = null
        var savedDraft: WarrantyEditDraft? = null

        composeRule.setContent {
            MyApplicationTheme {
                WarrantyEditScreen(
                    warranty = savedCert,
                    quotations = emptyList(),
                    warrantyTerms = terms,
                    isSubmitting = false,
                    submitError = null,
                    nowMillis = nowMillis,
                    onBack = {},
                    onCreateInlineWarrantyTerm = { _, done -> done(true) },
                    onSaveChanges = { existing, draft ->
                        savedId = existing.id
                        savedDraft = draft
                    }
                )
            }
        }

        // Reopened edit screen displays ONLY the saved duration (3 Years) and saved warranty (wt_2)
        composeRule.onNodeWithTag("warranty_edit_duration_dropdown")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("3 Years", substring = true)

        composeRule.onNodeWithTag("warranty_edit_select_terms_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Extended Waterproofing & Peeling Protection", substring = true)

        // Permanently expanded templates list MUST NOT exist; unselected warranties stay hidden
        composeRule.onNodeWithTag("warranty_edit_templates_scroll_list").assertDoesNotExist()
        composeRule.onNodeWithText("Standard 1-Year Manufacturing Coverage").assertDoesNotExist()
        composeRule.onNodeWithText("On-Site Replacement Guarantee").assertDoesNotExist()

        // Change duration from 3 Years -> 5 Years via selectable dropdown
        composeRule.onNodeWithTag("warranty_edit_duration_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("warranty_edit_duration_option_5").performClick()
        composeRule.onNodeWithTag("warranty_edit_duration_dropdown")
            .assertTextContains("5 Years", substring = true)

        // Change warranty selection: uncheck wt_2 and select wt_4 via picker dialog
        composeRule.onNodeWithTag("warranty_edit_select_terms_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("warranty_edit_terms_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_pick_term_checkbox_wt_2").performClick()
        composeRule.onNodeWithTag("warranty_pick_term_checkbox_wt_4").performClick()
        composeRule.onNodeWithTag("warranty_edit_terms_picker_dialog_done_button").performClick()

        composeRule.onNodeWithTag("warranty_edit_select_terms_button")
            .assertTextContains("On-Site Replacement Guarantee", substring = true)

        // Save edits and verify existing certificate ID is updated (no duplicates)
        composeRule.onNodeWithTag("warranty_edit_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("wc_saved_101", savedId)
        val draft = requireNotNull(savedDraft)
        assertEquals(5, draft.durationYears)
        assertEquals(1, draft.selectedWarrantyTerms.size)
        assertEquals(terms[3].formattedClause(), draft.selectedWarrantyTerms.first())
    }
}
