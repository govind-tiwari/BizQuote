package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyConfig
import com.example.data.Customer
import com.example.data.Product
import com.example.data.QuotaPolicyHelper
import com.example.data.Quotation
import com.example.data.ResolvedWarrantyInvoiceDetails
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyDateHelper
import com.example.data.WarrantyEditDraft
import com.example.data.WarrantyInvoiceResolver
import com.example.data.WarrantyTerm
import com.example.ui.components.FieldErrorText
import com.example.ui.components.KeyboardSafeFormDialog
import com.example.ui.components.ValidationErrorBanner
import com.example.ui.components.bizQuoteOutlinedTextFieldColors
import com.example.ui.theme.LocalSemanticStatusColors
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

private fun formatWarrantyCurrency(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return "${CurrencyConfig.SYMBOL_INR}${nf.format(CurrencyConfig.roundAmount(amount))}"
}

private fun formatDecimalForInput(value: Double?, isQuantity: Boolean = false): String {
    if (value == null || !value.isFinite()) return ""
    val rounded = if (isQuantity) CurrencyConfig.roundQuantity(value) else CurrencyConfig.roundAmount(value)
    return BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString()
}

private fun sanitizeDecimalInput(raw: String, maxLength: Int = 16): String {
    var dotSeen = false
    val sb = StringBuilder()
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !dotSeen) {
            dotSeen = true
            sb.append(ch)
        }
        if (sb.length >= maxLength) break
    }
    return sb.toString()
}

/**
 * Reusable structured grid displaying historical invoice & coverage metrics on a warranty certificate:
 * 1. Warranty Quantity
 * 2. Unit
 * 3. Rate per Unit (original invoice rate)
 * 4. Original Invoice Amount (exact or proportional original transaction amount)
 *
 * Displays "Not available" cleanly whenever historical invoice data is absent without fabricating values.
 */
@Composable
fun WarrantyInvoiceDetailsGrid(
    details: ResolvedWarrantyInvoiceDetails,
    modifier: Modifier = Modifier
) {
    val quantityText = if (details.hasQuantity) {
        WarrantyInvoiceResolver.formatQuantity(details.coveredQuantity!!)
    } else {
        "Not available"
    }
    val unitText = details.unit.ifBlank { "pcs" }
    val rateText = if (details.hasOriginalRate) {
        formatWarrantyCurrency(details.originalUnitRate!!)
    } else {
        "Not available"
    }
    val amountText = if (details.hasOriginalAmount) {
        formatWarrantyCurrency(details.originalInvoiceAmount!!)
    } else {
        "Not available"
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("warranty_invoice_details_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "WARRANTY QUANTITY & ORIGINAL INVOICE DETAILS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.5.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Warranty Quantity",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = quantityText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (details.hasQuantity) FontWeight.Bold else FontWeight.Medium,
                        color = if (details.hasQuantity) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("warranty_detail_quantity")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = unitText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("warranty_detail_unit")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rate per Unit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = rateText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (details.hasOriginalRate) FontWeight.Bold else FontWeight.Medium,
                        color = if (details.hasOriginalRate) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("warranty_detail_rate")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Original Invoice Amount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = amountText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (details.hasOriginalAmount) FontWeight.Bold else FontWeight.Medium,
                        color = if (details.hasOriginalAmount) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("warranty_detail_amount")
                    )
                }
            }

            val caption = when {
                !details.hasAnyInvoiceFinancials ->
                    "Original invoice details unavailable for this historical certificate."
                details.isPartialCoverage && details.coveredQuantity != null && details.originalLineQuantity != null -> {
                    val invPrefix = details.invoiceNumber.takeIf { it.isNotBlank() }?.let { "Invoice $it • " }.orEmpty()
                    "${invPrefix}Partial coverage (${WarrantyInvoiceResolver.formatQuantity(details.coveredQuantity)} of ${WarrantyInvoiceResolver.formatQuantity(details.originalLineQuantity)} $unitText)"
                }
                details.invoiceNumber.isNotBlank() ->
                    "Original Invoice Ref: ${details.invoiceNumber}"
                else -> ""
            }
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("warranty_detail_invoice_caption")
                )
            }
        }
    }
}

/**
 * Full in-place editor for an existing Warranty Certificate (editable within 7 days of creation).
 * Loads and allows editing ALL user-editable warranty certificate fields:
 * - Warranty Quantity, Unit, Rate per Unit, Tax %, Original Invoice Amount, Invoice Ref #
 * - Certificate Number, Issue Date, Start Date, Duration (Years) with live Expiry Date recalculation
 * - Customer snapshot details (Name, Company, Phone, Email, Address)
 * - Covered Product snapshot details (Name, SKU, Description)
 * - Warranty Conditions & Notes
 *
 * Strictly preserves untouched fields, handles missing/null optional numbers without turning them
 * into 0, enforces the 7-day editing window (7th day inclusive), and never mutates original
 * invoices, customer/product catalog records, or payment records.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WarrantyEditScreen(
    warranty: WarrantyCertificate,
    quotations: List<Quotation> = emptyList(),
    warrantyTerms: List<WarrantyTerm>,
    isSubmitting: Boolean,
    submitError: String?,
    onBack: () -> Unit,
    onCreateInlineWarrantyTerm: (WarrantyTerm, onDone: (Boolean) -> Unit) -> Unit,
    onSaveChanges: (
        existingWarranty: WarrantyCertificate,
        draft: WarrantyEditDraft
    ) -> Unit,
    customers: List<Customer> = emptyList(),
    products: List<Product> = emptyList(),
    nowMillis: Long = System.currentTimeMillis()
) {
    BackHandler(enabled = !isSubmitting) { onBack() }

    val semantic = LocalSemanticStatusColors.current
    val fieldColors = bizQuoteOutlinedTextFieldColors()
    val keyboardController = LocalSoftwareKeyboardController.current

    val isEditable = remember(warranty, nowMillis) {
        warranty.isEditableWithin7Days(nowMillis)
    }
    val inputsEnabled = isEditable && !isSubmitting

    val resolvedInvoiceDetails = remember(warranty, quotations) {
        WarrantyInvoiceResolver.resolve(warranty, quotations)
    }
    val initialDraft = remember(warranty.id, resolvedInvoiceDetails) {
        WarrantyEditDraft.fromWarranty(warranty, resolvedInvoiceDetails)
    }

    // Invoice reference & coverage fields
    var sourceQuotationId by remember(warranty.id) { mutableStateOf(initialDraft.sourceQuotationId) }
    var sourceInvoiceNumber by remember(warranty.id) { mutableStateOf(initialDraft.sourceInvoiceNumber) }
    var sourceInvoiceLineIndex by remember(warranty.id) { mutableStateOf(initialDraft.sourceInvoiceLineIndex) }
    var quantityInput by remember(warranty.id) {
        mutableStateOf(formatDecimalForInput(initialDraft.coveredQuantity, isQuantity = true))
    }
    var productUnit by remember(warranty.id) { mutableStateOf(initialDraft.productUnit) }
    var unitRateInput by remember(warranty.id) {
        mutableStateOf(formatDecimalForInput(initialDraft.originalUnitRate))
    }
    var taxPercentInput by remember(warranty.id) {
        mutableStateOf(formatDecimalForInput(initialDraft.invoiceTaxPercent))
    }
    var invoiceAmountInput by remember(warranty.id) {
        mutableStateOf(formatDecimalForInput(initialDraft.originalInvoiceAmount))
    }

    // Certificate identity, dates & duration
    var certificateNumber by remember(warranty.id) { mutableStateOf(initialDraft.certificateNumber) }
    var issueDate by remember(warranty.id) {
        mutableStateOf(initialDraft.issueDate.ifBlank { WarrantyDateHelper.todayIsoIst(nowMillis) })
    }
    var startDate by remember(warranty.id) {
        mutableStateOf(initialDraft.startDate.ifBlank { issueDate })
    }
    val isInitialPreset = remember(warranty.id, initialDraft.durationYears) {
        initialDraft.durationYears in QuotaPolicyHelper.WARRANTY_DURATION_PRESETS
    }
    var selectedDurationYears by remember(warranty.id) {
        mutableIntStateOf(if (isInitialPreset) initialDraft.durationYears else 1)
    }
    var isCustomDuration by remember(warranty.id) {
        mutableStateOf(!isInitialPreset)
    }
    var customYearsText by remember(warranty.id) {
        mutableStateOf(if (!isInitialPreset) initialDraft.durationYears.toString() else "")
    }

    // Customer snapshot fields
    var customerId by remember(warranty.id) { mutableStateOf(initialDraft.customerId) }
    var customerName by remember(warranty.id) { mutableStateOf(initialDraft.customerName) }
    var customerCompanyName by remember(warranty.id) { mutableStateOf(initialDraft.customerCompanyName) }
    var customerPhone by remember(warranty.id) { mutableStateOf(initialDraft.customerPhone) }
    var customerEmail by remember(warranty.id) { mutableStateOf(initialDraft.customerEmail) }
    var customerAddress by remember(warranty.id) { mutableStateOf(initialDraft.customerAddress) }

    // Covered product snapshot fields
    var productId by remember(warranty.id) { mutableStateOf(initialDraft.productId) }
    var productName by remember(warranty.id) { mutableStateOf(initialDraft.productName) }
    var productSku by remember(warranty.id) { mutableStateOf(initialDraft.productSku) }
    var productDescription by remember(warranty.id) { mutableStateOf(initialDraft.productDescription) }

    // Warranty conditions & notes
    val editableClauses = remember(warranty.id) {
        mutableStateListOf<String>().apply { addAll(initialDraft.selectedWarrantyTerms) }
    }
    var newCustomClauseInput by remember(warranty.id) { mutableStateOf("") }
    var editingClauseIndex by remember { mutableStateOf<Int?>(null) }
    var editingClauseDraft by remember { mutableStateOf("") }
    var notes by remember(warranty.id) { mutableStateOf(initialDraft.notes) }

    // Dialog states
    var showIssueDatePicker by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showInvoicePicker by remember { mutableStateOf(false) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    var showAddTermDialog by remember { mutableStateOf(false) }

    // Inline field errors
    var certNumberError by remember { mutableStateOf<String?>(null) }
    var quantityError by remember { mutableStateOf<String?>(null) }
    var unitError by remember { mutableStateOf<String?>(null) }
    var rateError by remember { mutableStateOf<String?>(null) }
    var taxError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var customerNameError by remember { mutableStateOf<String?>(null) }
    var customerAddressError by remember { mutableStateOf<String?>(null) }
    var productNameError by remember { mutableStateOf<String?>(null) }
    var durationError by remember { mutableStateOf<String?>(null) }
    var termsError by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    val activeWarrantyTerms = remember(warrantyTerms) { warrantyTerms.filter { it.isActive } }
    val convertedInvoices = remember(quotations) {
        quotations.filter { it.isConvertedToInvoice() && it.items.isNotEmpty() }
    }

    val effectiveDurationYears = if (isCustomDuration) {
        customYearsText.trim().toIntOrNull() ?: 0
    } else {
        selectedDurationYears
    }
    val recalculatedExpiryIso = remember(startDate, effectiveDurationYears) {
        if (effectiveDurationYears in 1..99 && WarrantyDateHelper.isValidIsoDate(startDate)) {
            WarrantyDateHelper.calculateExpiryIso(startDate, effectiveDurationYears)
        } else {
            ""
        }
    }

    val parsedQtyPreview = quantityInput.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val parsedRatePreview = unitRateInput.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val parsedTaxPreview = taxPercentInput.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull() ?: 0.0
    val canRecalculateAmount = inputsEnabled &&
        parsedQtyPreview != null && parsedQtyPreview > 0.0 &&
        parsedRatePreview != null && parsedRatePreview >= 0.0 &&
        parsedTaxPreview in 0.0..100.0

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (!isSubmitting) onBack() },
                        modifier = Modifier.testTag("warranty_edit_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit Warranty Certificate",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = certificateNumber.ifBlank { warranty.certificateNumber },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 7-Day Edit Window Status / Lock Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isEditable) semantic.infoContainer else semantic.dangerContainer,
                border = BorderStroke(1.dp, if (isEditable) semantic.infoBorder else semantic.dangerBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (isEditable) "warranty_edit_window_banner" else "warranty_edit_locked_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isEditable) Icons.Rounded.Schedule else Icons.Rounded.Lock,
                        contentDescription = if (isEditable) "Edit window active" else "Editing locked",
                        tint = if (isEditable) semantic.onInfoContainer else semantic.onDangerContainer,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isEditable) "7-Day Edit Window Active" else "Editing Locked",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isEditable) semantic.onInfoContainer else semantic.onDangerContainer
                        )
                        Text(
                            text = if (isEditable) {
                                "${warranty.editWindowStatusLabel(nowMillis)}. Changes update this certificate only and never modify original invoices or payments."
                            } else {
                                "${WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE} ${warranty.editWindowStatusLabel(nowMillis)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isEditable) semantic.onInfoContainer else semantic.onDangerContainer
                        )
                    }
                }
            }

            ValidationErrorBanner(message = formError ?: submitError)

            // Section 1: Warranty Quantity, Rate & Original Invoice Details
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("warranty_edit_invoice_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "1. Invoice & Coverage Details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (convertedInvoices.isNotEmpty()) {
                            TextButton(
                                onClick = { showInvoicePicker = true },
                                enabled = inputsEnabled,
                                modifier = Modifier.testTag("warranty_edit_link_invoice_button")
                            ) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Link Invoice", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = sourceInvoiceNumber,
                        onValueChange = { sourceInvoiceNumber = it.take(50) },
                        enabled = inputsEnabled,
                        label = { Text("Original Invoice Number") },
                        placeholder = { Text("e.g., INV-2026-001 (Optional)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_invoice_number_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = quantityInput,
                                onValueChange = {
                                    quantityInput = sanitizeDecimalInput(it, 12)
                                    quantityError = null
                                },
                                enabled = inputsEnabled,
                                label = { Text("Warranty Quantity") },
                                placeholder = { Text("Not set") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = quantityError != null,
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("warranty_edit_quantity_input")
                            )
                            FieldErrorText(quantityError)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = productUnit,
                                onValueChange = {
                                    productUnit = it.take(30)
                                    unitError = null
                                },
                                enabled = inputsEnabled,
                                label = { Text("Unit *") },
                                placeholder = { Text("pcs, kg, sq/ft") },
                                singleLine = true,
                                isError = unitError != null,
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("warranty_edit_unit_input")
                            )
                            FieldErrorText(unitError)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.3f)) {
                            OutlinedTextField(
                                value = unitRateInput,
                                onValueChange = {
                                    unitRateInput = sanitizeDecimalInput(it, 14)
                                    rateError = null
                                },
                                enabled = inputsEnabled,
                                label = { Text("Rate per Unit (${CurrencyConfig.SYMBOL_INR})") },
                                placeholder = { Text("Not set") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = rateError != null,
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("warranty_edit_rate_input")
                            )
                            FieldErrorText(rateError)
                        }
                        Column(modifier = Modifier.weight(0.7f)) {
                            OutlinedTextField(
                                value = taxPercentInput,
                                onValueChange = {
                                    taxPercentInput = sanitizeDecimalInput(it, 6)
                                    taxError = null
                                },
                                enabled = inputsEnabled,
                                label = { Text("Tax %") },
                                placeholder = { Text("e.g., 18") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = taxError != null,
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("warranty_edit_tax_input")
                            )
                            FieldErrorText(taxError)
                        }
                    }

                    OutlinedTextField(
                        value = invoiceAmountInput,
                        onValueChange = {
                            invoiceAmountInput = sanitizeDecimalInput(it, 16)
                            amountError = null
                        },
                        enabled = inputsEnabled,
                        label = { Text("Original Invoice Amount (${CurrencyConfig.SYMBOL_INR})") },
                        placeholder = { Text("Not set") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = amountError != null,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_amount_input")
                    )
                    FieldErrorText(amountError)

                    if (canRecalculateAmount) {
                        val computedPreview = CurrencyConfig.computeLineAmount(
                            parsedQtyPreview,
                            parsedRatePreview,
                            parsedTaxPreview
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Calculated (Qty × Rate + Tax): ${formatWarrantyCurrency(computedPreview)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    invoiceAmountInput = formatDecimalForInput(computedPreview)
                                    amountError = null
                                },
                                modifier = Modifier.testTag("warranty_edit_recalculate_amount_button")
                            ) {
                                Text("Apply", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Section 2: Certificate Identity, Dates & Warranty Duration
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2. Certificate Identity, Dates & Duration",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    OutlinedTextField(
                        value = certificateNumber,
                        onValueChange = {
                            certificateNumber = it.take(50)
                            certNumberError = null
                        },
                        enabled = inputsEnabled,
                        label = { Text("Certificate Number *") },
                        singleLine = true,
                        isError = certNumberError != null,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_cert_number_input")
                    )
                    FieldErrorText(certNumberError)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showIssueDatePicker = true },
                            enabled = inputsEnabled,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("warranty_edit_issue_date_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.Start) {
                                Text("Issue Date", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = WarrantyDateHelper.formatDisplayDate(issueDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showStartDatePicker = true },
                            enabled = inputsEnabled,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("warranty_edit_start_date_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.Start) {
                                Text("Start Date", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = WarrantyDateHelper.formatDisplayDate(startDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text(
                        text = "Warranty Duration (Years)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuotaPolicyHelper.WARRANTY_DURATION_PRESETS.forEach { yrs ->
                            val selected = !isCustomDuration && selectedDurationYears == yrs
                            FilterChip(
                                selected = selected,
                                enabled = inputsEnabled,
                                onClick = {
                                    isCustomDuration = false
                                    selectedDurationYears = yrs
                                    durationError = null
                                },
                                label = { Text(if (yrs == 1) "1 Year" else "$yrs Years") },
                                modifier = Modifier.testTag("warranty_edit_duration_chip_$yrs")
                            )
                        }
                        FilterChip(
                            selected = isCustomDuration,
                            enabled = inputsEnabled,
                            onClick = {
                                isCustomDuration = true
                                durationError = null
                            },
                            label = { Text("Custom") },
                            modifier = Modifier.testTag("warranty_edit_duration_chip_custom")
                        )
                    }

                    if (isCustomDuration) {
                        OutlinedTextField(
                            value = customYearsText,
                            onValueChange = { raw ->
                                customYearsText = raw.filter { it.isDigit() }.take(2)
                                durationError = null
                            },
                            enabled = inputsEnabled,
                            label = { Text("Custom Duration (Years) *") },
                            placeholder = { Text("e.g., 4 or 10") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = durationError != null,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("warranty_edit_custom_years_input")
                        )
                    }
                    FieldErrorText(durationError)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_expiry_preview")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "START DATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = WarrantyDateHelper.formatDisplayDate(startDate),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "UPDATED EXPIRY DATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (recalculatedExpiryIso.isNotBlank()) {
                                        WarrantyDateHelper.formatDisplayDate(recalculatedExpiryIso)
                                    } else {
                                        "Enter valid years"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Section 3: Customer Details (Certificate Snapshot)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "3. Customer Details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (customers.isNotEmpty()) {
                            TextButton(
                                onClick = { showCustomerPicker = true },
                                enabled = inputsEnabled,
                                modifier = Modifier.testTag("warranty_edit_pick_customer_button")
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pick Customer", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = {
                            customerName = it.take(120)
                            customerNameError = null
                        },
                        enabled = inputsEnabled,
                        label = { Text("Customer Name *") },
                        singleLine = true,
                        isError = customerNameError != null,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_customer_name_input")
                    )
                    FieldErrorText(customerNameError)

                    OutlinedTextField(
                        value = customerCompanyName,
                        onValueChange = { customerCompanyName = it.take(120) },
                        enabled = inputsEnabled,
                        label = { Text("Company Name (Optional)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_customer_company_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it.take(40) },
                            enabled = inputsEnabled,
                            label = { Text("Phone") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("warranty_edit_customer_phone_input")
                        )
                        OutlinedTextField(
                            value = customerEmail,
                            onValueChange = { customerEmail = it.take(120) },
                            enabled = inputsEnabled,
                            label = { Text("Email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("warranty_edit_customer_email_input")
                        )
                    }

                    OutlinedTextField(
                        value = customerAddress,
                        onValueChange = {
                            customerAddress = it.take(300)
                            customerAddressError = null
                        },
                        enabled = inputsEnabled,
                        label = { Text("Customer Address *") },
                        minLines = 2,
                        maxLines = 4,
                        isError = customerAddressError != null,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_customer_address_input")
                    )
                    FieldErrorText(customerAddressError)
                }
            }

            // Section 4: Covered Product Details (Certificate Snapshot)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "4. Covered Product Details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (products.isNotEmpty()) {
                            TextButton(
                                onClick = { showProductPicker = true },
                                enabled = inputsEnabled,
                                modifier = Modifier.testTag("warranty_edit_pick_product_button")
                            ) {
                                Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pick Product", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = productName,
                        onValueChange = {
                            productName = it.take(120)
                            productNameError = null
                        },
                        enabled = inputsEnabled,
                        label = { Text("Product Name *") },
                        singleLine = true,
                        isError = productNameError != null,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_product_name_input")
                    )
                    FieldErrorText(productNameError)

                    OutlinedTextField(
                        value = productSku,
                        onValueChange = { productSku = it.take(60) },
                        enabled = inputsEnabled,
                        label = { Text("SKU / Model Code (Optional)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_product_sku_input")
                    )

                    OutlinedTextField(
                        value = productDescription,
                        onValueChange = { productDescription = it.take(400) },
                        enabled = inputsEnabled,
                        label = { Text("Product Description (Optional)") },
                        minLines = 2,
                        maxLines = 4,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_product_description_input")
                    )
                }
            }

            // Section 5: Warranty Conditions
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "5. Warranty Conditions (${editableClauses.size}/30)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = { showAddTermDialog = true },
                            enabled = inputsEnabled,
                            modifier = Modifier.testTag("warranty_edit_add_library_term_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Template")
                        }
                    }

                    var showEditTermsPicker by remember { mutableStateOf(false) }

                    OutlinedButton(
                        onClick = { showEditTermsPicker = true },
                        enabled = inputsEnabled,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("warranty_edit_select_terms_button")
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (editableClauses.isNotEmpty()) {
                                "Select Warranty Terms & Conditions (${editableClauses.size} selected)"
                            } else {
                                "Select Warranty Terms & Conditions"
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showEditTermsPicker) {
                        WarrantyTermsPickerDialog(
                            title = "Select Warranty Terms & Conditions",
                            dialogTestTag = "warranty_edit_terms_picker_dialog",
                            terms = activeWarrantyTerms,
                            selectedCount = editableClauses.size,
                            isTermChecked = { term ->
                                val formatted = term.formattedClause().trim()
                                editableClauses.any { it.trim() == formatted }
                            },
                            onToggleTerm = { term, checked ->
                                val formatted = term.formattedClause()
                                if (checked) {
                                    if (editableClauses.none { it.trim() == formatted.trim() }) {
                                        if (editableClauses.size < 30) {
                                            editableClauses.add(formatted)
                                            termsError = null
                                        } else {
                                            termsError = "A maximum of 30 warranty conditions is allowed."
                                        }
                                    }
                                } else {
                                    editableClauses.removeAll { it.trim() == formatted.trim() }
                                }
                            },
                            onAddNewTermClick = {
                                showEditTermsPicker = false
                                showAddTermDialog = true
                            },
                            onDismiss = { showEditTermsPicker = false }
                        )
                    }

                    if (editableClauses.isEmpty()) {
                        Text(
                            text = "No warranty conditions on this certificate yet. Add a condition below or pick from your reusable templates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                                .testTag("warranty_edit_clauses_scroll_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            editableClauses.forEachIndexed { idx, clause ->
                                var hasVisualOverflow by remember(clause) { mutableStateOf(false) }
                                var showClausePopup by remember { mutableStateOf(false) }
                                val showViewMore = isTermContentLengthy(clause, hasVisualOverflow)

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("warranty_edit_clause_item_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${idx + 1}. $clause",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                onTextLayout = { result ->
                                                    if (result.hasVisualOverflow != hasVisualOverflow) {
                                                        hasVisualOverflow = result.hasVisualOverflow
                                                    }
                                                }
                                            )
                                            if (showViewMore) {
                                                Text(
                                                    text = "View More",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .padding(top = 4.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { showClausePopup = true }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        .testTag("warranty_edit_clause_view_more_$idx")
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                editingClauseIndex = idx
                                                editingClauseDraft = clause
                                            },
                                            enabled = inputsEnabled,
                                            modifier = Modifier.testTag("warranty_edit_clause_edit_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit warranty condition",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editableClauses.removeAt(idx)
                                                termsError = null
                                            },
                                            enabled = inputsEnabled,
                                            modifier = Modifier.testTag("warranty_edit_clause_delete_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Remove warranty condition",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                if (showClausePopup) {
                                    TermConditionDetailDialog(
                                        title = "Warranty Condition #${idx + 1}",
                                        content = clause,
                                        badgeLabel = "Certificate Clause",
                                        onDismiss = { showClausePopup = false }
                                    )
                                }
                            }
                        }
                    }

                    // Add a custom condition directly to this certificate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newCustomClauseInput,
                            onValueChange = {
                                newCustomClauseInput = it.take(1000)
                                termsError = null
                            },
                            enabled = inputsEnabled,
                            label = { Text("Add Warranty Condition") },
                            placeholder = { Text("Enter warranty condition...") },
                            maxLines = 3,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("warranty_edit_custom_condition_input")
                        )
                        OutlinedButton(
                            onClick = {
                                val cleaned = newCustomClauseInput.trim()
                                if (cleaned.isNotEmpty()) {
                                    if (editableClauses.size >= 30) {
                                        termsError = "A maximum of 30 warranty conditions is allowed."
                                    } else {
                                        editableClauses.add(cleaned)
                                        newCustomClauseInput = ""
                                        termsError = null
                                    }
                                }
                            },
                            enabled = inputsEnabled,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("warranty_edit_add_condition_button")
                        ) {
                            Text("Add", maxLines = 1, softWrap = false)
                        }
                    }
                    FieldErrorText(termsError)

                    if (activeWarrantyTerms.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Reusable Warranty Term Templates",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                                .testTag("warranty_edit_templates_scroll_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeWarrantyTerms.forEach { term ->
                                val formatted = term.formattedClause()
                                val isSelected = editableClauses.any { it.trim() == formatted.trim() }
                                var hasVisualOverflow by remember(term.content) { mutableStateOf(false) }
                                var showTemplatePopup by remember { mutableStateOf(false) }
                                val showViewMore = isTermContentLengthy(term.content, hasVisualOverflow)

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = inputsEnabled) {
                                            if (isSelected) {
                                                editableClauses.removeAll { it.trim() == formatted.trim() }
                                            } else if (editableClauses.size < 30) {
                                                editableClauses.add(formatted)
                                                termsError = null
                                            } else {
                                                termsError = "A maximum of 30 warranty conditions is allowed."
                                            }
                                        }
                                        .testTag("warranty_edit_template_term_${term.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Checkbox(
                                            checked = isSelected,
                                            enabled = inputsEnabled,
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    if (!isSelected && editableClauses.size < 30) {
                                                        editableClauses.add(formatted)
                                                        termsError = null
                                                    }
                                                } else {
                                                    editableClauses.removeAll { it.trim() == formatted.trim() }
                                                }
                                            }
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(top = 8.dp, end = 6.dp)
                                        ) {
                                            Text(
                                                text = term.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = term.content,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                onTextLayout = { result ->
                                                    if (result.hasVisualOverflow != hasVisualOverflow) {
                                                        hasVisualOverflow = result.hasVisualOverflow
                                                    }
                                                }
                                            )
                                            if (showViewMore) {
                                                Text(
                                                    text = "View More",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .padding(top = 4.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { showTemplatePopup = true }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        .testTag("warranty_edit_template_view_more_${term.id}")
                                                )
                                            }
                                        }
                                    }
                                }

                                if (showTemplatePopup) {
                                    TermConditionDetailDialog(
                                        title = term.title.ifBlank { "Warranty Term Template" },
                                        content = term.content,
                                        badgeLabel = "Warranty Term Template",
                                        isDefault = term.defaultSelected,
                                        onDismiss = { showTemplatePopup = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 6: Notes
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "6. Serial Number / Notes (Optional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(500) },
                        enabled = inputsEnabled,
                        label = { Text("Serial Number / Notes") },
                        minLines = 2,
                        maxLines = 4,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_edit_notes_input")
                    )
                }
            }

            // Save Changes Button
            Button(
                onClick = {
                    keyboardController?.hide()
                    formError = null
                    certNumberError = null
                    quantityError = null
                    unitError = null
                    rateError = null
                    taxError = null
                    amountError = null
                    customerNameError = null
                    customerAddressError = null
                    productNameError = null
                    durationError = null
                    termsError = null

                    if (!isEditable) {
                        formError = WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE
                        return@Button
                    }

                    // Parse optional numeric fields strictly (empty -> null, invalid -> field error, NEVER 0)
                    val trimmedQty = quantityInput.trim()
                    val parsedQty = if (trimmedQty.isEmpty()) null else trimmedQty.toDoubleOrNull()
                    if (trimmedQty.isNotEmpty() && (parsedQty == null || !parsedQty.isFinite() || parsedQty <= 0.0)) {
                        quantityError = "Enter a valid quantity greater than 0."
                        formError = quantityError
                        return@Button
                    }

                    val trimmedRate = unitRateInput.trim()
                    val parsedRate = if (trimmedRate.isEmpty()) null else trimmedRate.toDoubleOrNull()
                    if (trimmedRate.isNotEmpty() && (parsedRate == null || !parsedRate.isFinite() || parsedRate < 0.0)) {
                        rateError = "Enter a valid non-negative rate."
                        formError = rateError
                        return@Button
                    }

                    val trimmedTax = taxPercentInput.trim()
                    val parsedTax = if (trimmedTax.isEmpty()) null else trimmedTax.toDoubleOrNull()
                    if (trimmedTax.isNotEmpty() && (parsedTax == null || !parsedTax.isFinite() || parsedTax !in 0.0..100.0)) {
                        taxError = "Tax % must be between 0 and 100."
                        formError = taxError
                        return@Button
                    }

                    val trimmedAmount = invoiceAmountInput.trim()
                    val parsedAmount = if (trimmedAmount.isEmpty()) null else trimmedAmount.toDoubleOrNull()
                    if (trimmedAmount.isNotEmpty() && (parsedAmount == null || !parsedAmount.isFinite() || parsedAmount < 0.0)) {
                        amountError = "Enter a valid non-negative invoice amount."
                        formError = amountError
                        return@Button
                    }

                    val pendingClause = newCustomClauseInput.trim()
                    if (pendingClause.isNotEmpty() && editableClauses.size < 30) {
                        editableClauses.add(pendingClause)
                        newCustomClauseInput = ""
                    }

                    val finalTerms = editableClauses.map { it.trim() }.filter { it.isNotBlank() }
                    val draft = WarrantyEditDraft(
                        certificateNumber = certificateNumber.trim(),
                        customerId = customerId.trim(),
                        customerName = customerName.trim(),
                        customerCompanyName = customerCompanyName.trim(),
                        customerPhone = customerPhone.trim(),
                        customerEmail = customerEmail.trim(),
                        customerAddress = customerAddress.trim(),
                        productId = productId.trim(),
                        productName = productName.trim(),
                        productDescription = productDescription.trim(),
                        productSku = productSku.trim(),
                        productUnit = productUnit.trim(),
                        durationYears = effectiveDurationYears,
                        issueDate = issueDate.trim(),
                        startDate = startDate.trim(),
                        selectedWarrantyTerms = finalTerms,
                        notes = notes.trim(),
                        sourceQuotationId = sourceQuotationId.trim(),
                        sourceInvoiceNumber = sourceInvoiceNumber.trim(),
                        sourceInvoiceLineIndex = sourceInvoiceLineIndex,
                        coveredQuantity = parsedQty?.let { CurrencyConfig.roundQuantity(it) },
                        originalUnitRate = parsedRate?.let { CurrencyConfig.roundAmount(it) },
                        originalInvoiceAmount = parsedAmount?.let { CurrencyConfig.roundAmount(it) },
                        invoiceTaxPercent = parsedTax?.let { CurrencyConfig.roundAmount(it) }
                    )

                    val validationError = WarrantyInvoiceResolver.validateFullEdit(draft)
                    if (validationError != null) {
                        when {
                            draft.certificateNumber.isBlank() || draft.certificateNumber.length > 50 ->
                                certNumberError = validationError
                            draft.customerName.isBlank() -> customerNameError = validationError
                            draft.customerAddress.isBlank() -> customerAddressError = validationError
                            draft.productName.isBlank() -> productNameError = validationError
                            draft.productUnit.isBlank() -> unitError = validationError
                            draft.durationYears !in 1..99 -> durationError = validationError
                            finalTerms.size > 30 -> termsError = validationError
                        }
                        formError = validationError
                        return@Button
                    }

                    onSaveChanges(warranty, draft)
                },
                enabled = isEditable && !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("warranty_edit_save_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Saving Changes...", fontWeight = FontWeight.SemiBold)
                } else if (!isEditable) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Editing Locked (7-Day Window Ended)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                } else {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Changes", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // Issue Date Picker Dialog
    if (showIssueDatePicker && inputsEnabled) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = WarrantyDateHelper.isoStartOfDayIstMillis(issueDate) ?: nowMillis
        )
        DatePickerDialog(
            onDismissRequest = { showIssueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            issueDate = WarrantyDateHelper.todayIsoIst(millis)
                        }
                        showIssueDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showIssueDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Start Date Picker Dialog
    if (showStartDatePicker && inputsEnabled) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = WarrantyDateHelper.isoStartOfDayIstMillis(startDate) ?: nowMillis
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            startDate = WarrantyDateHelper.todayIsoIst(millis)
                        }
                        showStartDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Link From Converted Invoice Picker Dialog
    if (showInvoicePicker && inputsEnabled) {
        AlertDialog(
            onDismissRequest = { showInvoicePicker = false },
            title = { Text("Link Original Invoice Item", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    convertedInvoices.forEach { invoice ->
                        val invNo = invoice.invoiceNumber.ifBlank { invoice.quoteNumber }
                        invoice.items.forEachIndexed { lineIdx, item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val snap = WarrantyInvoiceResolver.buildCoverageSnapshotFromLineItem(invoice, lineIdx)
                                        if (snap != null) {
                                            sourceQuotationId = snap.sourceQuotationId
                                            sourceInvoiceNumber = snap.invoiceNumber
                                            sourceInvoiceLineIndex = snap.sourceInvoiceLineIndex
                                            quantityInput = formatDecimalForInput(snap.coveredQuantity, isQuantity = true)
                                            productUnit = snap.unit.ifBlank { productUnit }
                                            unitRateInput = formatDecimalForInput(snap.originalUnitRate)
                                            taxPercentInput = formatDecimalForInput(snap.invoiceTaxPercent)
                                            invoiceAmountInput = formatDecimalForInput(snap.originalInvoiceAmount)
                                            quantityError = null
                                            rateError = null
                                            taxError = null
                                            amountError = null
                                        }
                                        showInvoicePicker = false
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "$invNo • ${item.productName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${invoice.customerName} • Qty: ${WarrantyInvoiceResolver.formatQuantity(item.quantity)} ${item.unit} • Rate: ${formatWarrantyCurrency(item.rate)} • Amt: ${formatWarrantyCurrency(item.amount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInvoicePicker = false }) { Text("Close") }
            }
        )
    }

    // Pick Existing Customer Dialog
    if (showCustomerPicker && inputsEnabled) {
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text("Select Customer", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    customers.forEach { customer ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    customerId = customer.id.ifBlank { "custom_client" }
                                    customerName = customer.name
                                    customerCompanyName = customer.companyName
                                    customerPhone = customer.phone
                                    customerEmail = customer.email
                                    customerAddress = customer.address
                                    customerNameError = null
                                    customerAddressError = null
                                    showCustomerPicker = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = buildString {
                                        append(customer.name)
                                        if (customer.companyName.isNotBlank()) append(" (${customer.companyName})")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (customer.address.isNotBlank()) {
                                    Text(
                                        text = customer.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) { Text("Close") }
            }
        )
    }

    // Pick Existing Product Dialog
    if (showProductPicker && inputsEnabled) {
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("Select Product", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    products.forEach { product ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    productId = product.id.ifBlank { "custom_product" }
                                    productName = product.name
                                    productSku = product.sku
                                    productDescription = product.description
                                    if (productUnit.isBlank() && product.unit.isNotBlank()) {
                                        productUnit = product.unit
                                    }
                                    productNameError = null
                                    showProductPicker = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val meta = listOfNotNull(
                                    product.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                                    product.unit.takeIf { it.isNotBlank() }?.let { "Unit: $it" }
                                ).joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProductPicker = false }) { Text("Close") }
            }
        )
    }

    // Inline Clause Editor Dialog
    editingClauseIndex?.let { index ->
        var draftError by remember(index) { mutableStateOf<String?>(null) }
        KeyboardSafeFormDialog(
            title = "Edit Warranty Condition",
            onDismissRequest = { editingClauseIndex = null },
            testTagValue = "warranty_edit_clause_dialog",
            dismissButton = {
                TextButton(
                    onClick = { editingClauseIndex = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = editingClauseDraft.trim()
                        if (cleaned.isEmpty()) {
                            draftError = "Warranty condition cannot be empty."
                        } else {
                            if (index in editableClauses.indices) {
                                editableClauses[index] = cleaned
                            }
                            editingClauseIndex = null
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("warranty_edit_clause_dialog_save")
                ) { Text("Update") }
            }
        ) {
            OutlinedTextField(
                value = editingClauseDraft,
                onValueChange = {
                    editingClauseDraft = it.take(1000)
                    draftError = null
                },
                label = { Text("Condition Text *") },
                minLines = 3,
                maxLines = 6,
                isError = draftError != null,
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("warranty_edit_clause_dialog_input")
            )
            FieldErrorText(draftError)
        }
    }

    if (showAddTermDialog && inputsEnabled) {
        WarrantyTermEditorDialog(
            initialTerm = null,
            onDismiss = { showAddTermDialog = false },
            onSave = { newTerm ->
                onCreateInlineWarrantyTerm(newTerm) { ok ->
                    if (ok) {
                        val formatted = newTerm.formattedClause()
                        if (editableClauses.size < 30 && editableClauses.none { it.trim() == formatted.trim() }) {
                            editableClauses.add(formatted)
                        }
                        showAddTermDialog = false
                    }
                }
            }
        )
    }
}
