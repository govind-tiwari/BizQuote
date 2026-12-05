package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BusinessProfile
import com.example.data.Customer
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.QuotaUsageStatus
import com.example.data.TermCondition
import com.example.data.TermStyleHelper
import com.example.data.UiState
import com.example.ui.theme.Ink100
import com.example.ui.theme.Ink200
import com.example.ui.theme.Ink400
import com.example.ui.theme.Ink50
import com.example.ui.theme.Ink500
import com.example.ui.theme.Ink600
import com.example.ui.theme.Ink800
import com.example.ui.theme.Ink900
import com.example.ui.theme.Ink950
import com.example.ui.theme.LocalSemanticStatusColors
import com.example.ui.theme.PureWhite
import com.example.ui.components.ActionableErrorCard
import com.example.ui.components.AsyncExportProgressBanner
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.FieldErrorText
import com.example.ui.components.SkeletonCardList
import com.example.ui.components.ValidationErrorBanner
import com.example.util.AppErrorHandler
import com.example.util.FormValidators
import com.example.util.ImageBrandingHelper
import com.example.util.PdfAndWhatsAppHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

// ============================================================================
// ARTBOARD 03: DASHBOARD & QUOTATIONS LIST SCREEN
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuotationsDashboardScreen(
    quotationsState: UiState<List<Quotation>>,
    terms: List<TermCondition>,
    businessProfile: BusinessProfile?,
    @Suppress("UNUSED_PARAMETER")
    quotaStatus: QuotaUsageStatus,
    isBusy: Boolean = false,
    onOpenPlansAndBilling: () -> Unit = {},
    onCreateNewQuotation: () -> Unit,
    onEditQuotation: (Quotation) -> Unit = {},
    onDuplicateQuotation: (Quotation) -> Unit = {},
    onConvertToInvoice: (Quotation, String, String, List<String>, (Quotation) -> Unit) -> Unit,
    onQuickAddTerm: (TermCondition) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
    onDeleteQuotation: (String) -> Unit,
    onSeedSampleData: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenBackupCenter: () -> Unit = {},
    onRetrySync: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val statusColors = LocalSemanticStatusColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") }
    var previewQuotation by remember { mutableStateOf<Quotation?>(null) }
    var previewAsInvoice by remember { mutableStateOf(false) }
    var convertingQuotation by remember { mutableStateOf<Quotation?>(null) }
    var quotationPendingDelete by remember { mutableStateOf<Quotation?>(null) }
    var exportingPdfLabel by remember { mutableStateOf<String?>(null) }

    fun exportQuotationAsync(
        quotation: Quotation,
        isInvoice: Boolean,
        shareToWhatsApp: Boolean,
        onlyShowHeaderFooterOverride: Boolean? = null
    ) {
        if (exportingPdfLabel != null) return
        exportingPdfLabel = if (isInvoice) "Preparing Invoice PDF..." else "Preparing Quotation PDF..."
        scope.launch {
            val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                context = context,
                quotation = quotation,
                businessProfile = businessProfile,
                isInvoice = isInvoice,
                onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride
            )
            exportingPdfLabel = null
            res.onSuccess { export ->
                if (shareToWhatsApp) {
                    PdfAndWhatsAppHelper.sendQuotationToWhatsApp(
                        context = context,
                        quotation = quotation,
                        businessProfile = businessProfile,
                        exportResult = export,
                        isInvoice = isInvoice
                    )
                } else {
                    onShowMessage("${if (isInvoice) "Invoice" else "Quotation"} PDF saved to ${export.savedToDownloadsPath}")
                    PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                }
            }.onFailure { err ->
                val action = if (shareToWhatsApp) "share via WhatsApp" else "export PDF"
                onShowMessage(AppErrorHandler.mapException(err, action).userSummary)
            }
        }
    }

    val allQuotations = (quotationsState as? UiState.Success)?.data ?: emptyList()
    val statusCounts = remember(allQuotations) {
        val counts = mutableMapOf<String, Int>()
        counts["ALL"] = allQuotations.size
        allQuotations.forEach { q ->
            val eff = q.effectiveStatus()
            counts[eff] = (counts[eff] ?: 0) + 1
        }
        counts.toMap()
    }

    // Filter pills matching Artboard 03 + Invoiced & 30-day Rejected support
    val statusFilters = listOf(
        "ALL" to "All",
        "DRAFT" to "Draft",
        "SENT" to "Sent",
        "ACCEPTED" to "Approved",
        "INVOICED" to "Invoiced",
        "REJECTED" to "Declined"
    )

    val handleStartNewQuotation = {
        onCreateNewQuotation()
    }

    val handleStartConvertToInvoice: (Quotation) -> Unit = { targetQuote ->
        convertingQuotation = targetQuote
    }

    if (convertingQuotation != null) {
        val allQuotes = (quotationsState as? UiState.Success)?.data ?: emptyList()
        val existingInvCount = allQuotes.count { it.isConvertedToInvoice() }
        ConvertToInvoiceWorkspaceScreen(
            quotation = convertingQuotation!!,
            invoiceTermsCatalog = terms.filter { it.isInvoiceTerm() },
            existingInvoicesCount = existingInvCount,
            currencySymbol = businessProfile?.currencySymbol?.ifBlank { "₹" } ?: "₹",
            isBusy = isBusy,
            onQuickAddInvoiceTerm = onQuickAddTerm,
            onBack = { convertingQuotation = null },
            onConfirmConvert = { invNo, invDate, selectedInvTerms, afterConvertMode ->
                val targetQuote = convertingQuotation!!
                convertingQuotation = null
                onConvertToInvoice(targetQuote, invNo, invDate, selectedInvTerms) { converted ->
                    when (afterConvertMode) {
                        "PREVIEW" -> {
                            previewAsInvoice = true
                            previewQuotation = converted
                        }
                        "PDF" -> {
                            exportQuotationAsync(
                                quotation = converted,
                                isInvoice = true,
                                shareToWhatsApp = false
                            )
                        }
                        "WHATSAPP" -> {
                            exportQuotationAsync(
                                quotation = converted,
                                isInvoice = true,
                                shareToWhatsApp = true
                            )
                        }
                    }
                }
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Artboard 03 Top Header Bar: "Quotations" + Business Name + "+ New Quote"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Quotations",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = businessProfile?.businessName?.ifBlank { "Set up your business profile" }
                        ?: "Set up your business profile",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onOpenPlansAndBilling,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_plans_billing_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = "Plans & Billing",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Plans",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Surface(
                    onClick = onOpenBackupCenter,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_bar_backup_center_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = "Local & Cloud Backup",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Exact Artboard 03 "+ New Quote" Primary Button
                Surface(
                    onClick = handleStartNewQuotation,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("make_quotation_fab")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "+ New Quote",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        AnimatedVisibility(
            visible = exportingPdfLabel != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            exportingPdfLabel?.let { label ->
                AsyncExportProgressBanner(
                    label = label,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        val filteredQuotations = remember(allQuotations, selectedStatusFilter, searchQuery) {
            allQuotations.filter { q ->
                val effStatus = q.effectiveStatus()
                (selectedStatusFilter == "ALL" || effStatus == selectedStatusFilter) &&
                    (searchQuery.isBlank() ||
                        q.quoteNumber.contains(searchQuery, ignoreCase = true) ||
                        q.invoiceNumber.contains(searchQuery, ignoreCase = true) ||
                        q.customerName.contains(searchQuery, ignoreCase = true))
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Artboard 03 Interactive 2-Column KPI Summary Row (memoized)
            item(key = "dashboard_kpi_row") {
                val kpiSummary = remember(allQuotations) {
                    val totalValue = allQuotations.sumOf { it.grandTotal }
                    val invoicedCount = allQuotations.count { it.isConvertedToInvoice() }
                    val approvedOrInvoicedCount = allQuotations.count {
                        val eff = it.effectiveStatus()
                        eff == "ACCEPTED" || eff == "INVOICED"
                    }
                    val rejectedCount = allQuotations.count { it.effectiveStatus() == "REJECTED" }
                    val conversionPct = if (allQuotations.isNotEmpty()) {
                        ((approvedOrInvoicedCount.toDouble() / allQuotations.size.toDouble()) * 100).toInt()
                    } else {
                        0
                    }
                    listOf(totalValue, invoicedCount, approvedOrInvoicedCount, rejectedCount, conversionPct)
                }
                val totalValue = kpiSummary[0] as Double
                val invoicedCount = kpiSummary[1] as Int
                val approvedOrInvoicedCount = kpiSummary[2] as Int
                val rejectedCount = kpiSummary[3] as Int
                val conversionPct = kpiSummary[4] as Int
                val currencySymbol = businessProfile?.currencySymbol?.ifBlank { "₹" } ?: "₹"
                val isApprovedFilterActive = selectedStatusFilter == "ACCEPTED"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // KPI Card 1: Total Quoted (tap to view All)
                    Surface(
                        onClick = { selectedStatusFilter = "ALL" },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_total_quoted_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Total Quoted",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = PdfAndWhatsAppHelper.formatCurrency(totalValue, currencySymbol),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${allQuotations.size} quotations · $rejectedCount declined",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // KPI Card 2: Approved & Invoiced (tap to toggle Approved filter)
                    Surface(
                        onClick = {
                            selectedStatusFilter = if (isApprovedFilterActive) "ALL" else "ACCEPTED"
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isApprovedFilterActive) statusColors.successContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isApprovedFilterActive) 1.5.dp else 1.dp,
                            color = if (isApprovedFilterActive) statusColors.successBorder else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_approved_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isApprovedFilterActive) "Approved · Filtered" else "Approved",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = if (isApprovedFilterActive) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$approvedOrInvoicedCount Quotes",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = statusColors.onSuccessContainer
                            )
                            Text(
                                text = "$conversionPct% conversion · $invoicedCount invoiced",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = if (isApprovedFilterActive) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Minimalist Local Storage & Cloud Backup Strip (100% Free Mode)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_backup_quick_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = "Local & Cloud Data Backup",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Local & Cloud Backup",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        color = statusColors.successContainer,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, statusColors.successBorder)
                                    ) {
                                        Text(
                                            text = "Free Unlimited",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                            color = statusColors.onSuccessContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Export or restore all data to device Downloads or Cloud Vault",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = onOpenBackupCenter,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_backup_center_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Backup Data",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Artboard 03 Search Input + Filter Pills
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search quote # or customer...",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clear_quotations_search_button")
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_quotations_input")
                )

                Spacer(Modifier.height(10.dp))

                // Artboard 03 Horizontal Status Filter Pills with live counts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    statusFilters.forEach { (statusKey, statusLabel) ->
                        val isSelected = selectedStatusFilter == statusKey
                        val count = statusCounts[statusKey] ?: 0
                        val pillText = if (allQuotations.isNotEmpty()) "$statusLabel ($count)" else statusLabel
                        Surface(
                            onClick = { selectedStatusFilter = statusKey },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("status_filter_$statusKey")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = pillText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            when (quotationsState) {
                is UiState.Loading -> {
                    item(key = "quotations_loading_skeleton") {
                        SkeletonCardList(
                            count = 3,
                            showActionBar = true,
                            testTagValue = "quotations_loading_skeleton"
                        )
                    }
                }
                is UiState.Error -> {
                    item {
                        ActionableErrorCard(
                            errorMessage = quotationsState.message,
                            onRetry = onRetrySync
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = filteredQuotations

                    if (filtered.isEmpty()) {
                        val hasActiveFilters = searchQuery.isNotBlank() || selectedStatusFilter != "ALL"
                        val isTrulyEmpty = quotationsState.data.isEmpty()
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = if (!isTrulyEmpty && hasActiveFilters) {
                                            "No Matching Quotations"
                                        } else {
                                            "No Quotations Found"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (!isTrulyEmpty && hasActiveFilters) {
                                            "No quotations match your current search or status filter."
                                        } else {
                                            "Tap '+ New Quote' to select a customer, add products with quantity & rate, pick T&Cs, and export to PDF or WhatsApp."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    if (!isTrulyEmpty && hasActiveFilters) {
                                        Button(
                                            onClick = {
                                                searchQuery = ""
                                                selectedStatusFilter = "ALL"
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("clear_quotation_filters_button")
                                        ) {
                                            Text("Clear Filters")
                                        }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(
                                                onClick = onSeedSampleData,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("seed_sample_data_button")
                                            ) {
                                                Text("Load Sample Data", color = MaterialTheme.colorScheme.onSurface)
                                            }
                                            Button(
                                                onClick = handleStartNewQuotation,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("+ New Quote")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { quotation ->
                            val isConverted = quotation.isConvertedToInvoice()
                            QuotationListCard(
                                quotation = quotation,
                                currencySymbol = businessProfile?.currencySymbol?.ifBlank { "₹" } ?: "₹",
                                onPreview = {
                                    previewAsInvoice = isConverted
                                    previewQuotation = quotation
                                },
                                onEdit = { onEditQuotation(quotation) },
                                onDuplicate = { onDuplicateQuotation(quotation) },
                                onConvertToInvoice = {
                                    handleStartConvertToInvoice(quotation)
                                },
                                onDownloadPdf = {
                                    exportQuotationAsync(
                                        quotation = quotation,
                                        isInvoice = isConverted,
                                        shareToWhatsApp = false
                                    )
                                },
                                onSendWhatsApp = {
                                    exportQuotationAsync(
                                        quotation = quotation,
                                        isInvoice = isConverted,
                                        shareToWhatsApp = true
                                    )
                                },
                                onSelectStatus = { newStatus ->
                                    if (quotation.effectiveStatus() != "INVOICED" && newStatus != quotation.effectiveStatus()) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpdateStatus(quotation.id, newStatus)
                                    }
                                },
                                onDelete = { quotationPendingDelete = quotation }
                            )
                        }
                    }
                }
            }
        }
    }

    if (previewQuotation != null) {
        QuotationDetailPreviewDialog(
            quotation = previewQuotation!!,
            businessProfile = businessProfile,
            initialShowAsInvoice = previewAsInvoice,
            onDismiss = { previewQuotation = null },
            onConvertToInvoice = { q ->
                previewQuotation = null
                handleStartConvertToInvoice(q)
            },
            onDownloadPdf = { q, asInvoice, onlyShowHeaderFooter ->
                exportQuotationAsync(
                    quotation = q,
                    isInvoice = asInvoice,
                    shareToWhatsApp = false,
                    onlyShowHeaderFooterOverride = onlyShowHeaderFooter
                )
            },
            onSendWhatsApp = { q, asInvoice, onlyShowHeaderFooter ->
                exportQuotationAsync(
                    quotation = q,
                    isInvoice = asInvoice,
                    shareToWhatsApp = true,
                    onlyShowHeaderFooterOverride = onlyShowHeaderFooter
                )
            }
        )
    }

    quotationPendingDelete?.let { target ->
        val docLabel = if (target.isConvertedToInvoice()) {
            "${target.quoteNumber} / ${target.invoiceNumber} · ${target.customerName}"
        } else {
            "${target.quoteNumber} · ${target.customerName}"
        }
        DestructiveConfirmationDialog(
            title = "Confirm deletion",
            message = "Are you sure you want to delete this quotation? This action cannot be undone.",
            affectedItemLabel = docLabel,
            confirmButtonText = "Delete",
            cancelButtonText = "Cancel",
            isDestructive = true,
            isProcessing = isBusy,
            onConfirm = {
                val idToDelete = target.id
                quotationPendingDelete = null
                onDeleteQuotation(idToDelete)
            },
            onDismiss = { quotationPendingDelete = null }
        )
    }
}

// ============================================================================
// ARTBOARD 03 QUOTATION CARD COMPONENT
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuotationListCard(
    quotation: Quotation,
    currencySymbol: String = "₹",
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onConvertToInvoice: () -> Unit,
    onDownloadPdf: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onSelectStatus: (String) -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalSemanticStatusColors.current
    val dateStr = remember(quotation.createdAt) {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(
            quotation.createdAt?.toDate() ?: Date()
        )
    }
    val effectiveStatus = quotation.effectiveStatus()
    val isInvoiced = quotation.isConvertedToInvoice()
    val daysLeft = quotation.daysRemainingToInvoice()

    Surface(
        onClick = onPreview,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quotation_card_${quotation.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = quotation.quoteNumber,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )

                        StatusBadge(
                            quotationId = quotation.id,
                            status = effectiveStatus,
                            onSelectStatus = onSelectStatus
                        )

                        if (isInvoiced && quotation.invoiceNumber.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = quotation.invoiceNumber,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = quotation.customerName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val statusHint = when {
                        isInvoiced -> "Converted to Invoice ${quotation.invoiceNumber}"
                        effectiveStatus == "REJECTED" && quotation.isAutoRejectedBy30DayRule() -> "Auto-declined (>30 days)"
                        daysLeft != null -> "${daysLeft}d left to convert"
                        else -> null
                    }

                    Text(
                        text = buildString {
                            append("$dateStr · ${quotation.items.size} items")
                            if (statusHint != null) {
                                append(" · $statusHint")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = if (effectiveStatus == "REJECTED") {
                            statusColors.onDangerContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Text(
                    text = PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Secondary Workflow Row: View | Edit | Copy | Del
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onPreview,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.Default.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "View",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_quotation_button_${quotation.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    onClick = onDuplicate,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("duplicate_quotation_button_${quotation.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Copy",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    onClick = onDelete,
                    shape = RoundedCornerShape(8.dp),
                    color = statusColors.dangerContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_quotation_button_${quotation.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Del",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = statusColors.onDangerContainer
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

            // Bottom Action Row matching Artboard 03: Download PDF | WhatsApp | Convert to Invoice
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onDownloadPdf,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("download_pdf_${quotation.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (isInvoiced) "Invoice PDF" else "Download PDF",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onSendWhatsApp,
                    shape = RoundedCornerShape(10.dp),
                    color = statusColors.successContainer,
                    border = BorderStroke(1.dp, statusColors.successBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("send_whatsapp_${quotation.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "WhatsApp",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = statusColors.onSuccessContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onConvertToInvoice,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("convert_to_invoice_${quotation.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (isInvoiced) "Invoice" else "→ Invoice",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(
    quotationId: String,
    status: String,
    onSelectStatus: (String) -> Unit
) {
    val statusColors = LocalSemanticStatusColors.current
    val isEditable = status != "INVOICED"
    var menuExpanded by remember { mutableStateOf(false) }

    val (bg, fg, stroke, displayLabel) = when (status) {
        "ACCEPTED" -> Quadruple(statusColors.successContainer, statusColors.onSuccessContainer, statusColors.successBorder, "Approved")
        "INVOICED" -> Quadruple(statusColors.successContainer, statusColors.onSuccessContainer, statusColors.successBorder, "Invoiced")
        "REJECTED", "DECLINED" -> Quadruple(statusColors.dangerContainer, statusColors.onDangerContainer, statusColors.dangerBorder, "Declined")
        "DRAFT" -> Quadruple(statusColors.neutralContainer, statusColors.onNeutralContainer, statusColors.neutralBorder, "Draft")
        else -> Quadruple(statusColors.infoContainer, statusColors.onInfoContainer, statusColors.infoBorder, "Sent")
    }

    val statusChoices = listOf(
        "DRAFT" to "Draft",
        "SENT" to "Sent",
        "ACCEPTED" to "Approved",
        "REJECTED" to "Declined"
    )

    Box {
        Surface(
            onClick = { if (isEditable) menuExpanded = true },
            enabled = isEditable,
            color = bg,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, stroke),
            modifier = Modifier
                .heightIn(min = 32.dp)
                .testTag("status_badge_$quotationId")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = fg
                )
                if (isEditable) {
                    Text(
                        text = "▾",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = fg
                    )
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            statusChoices.forEach { (statusKey, statusLabel) ->
                val isCurrent = status == statusKey || (statusKey == "REJECTED" && status == "DECLINED")
                DropdownMenuItem(
                    text = {
                        Text(
                            text = statusLabel,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    trailingIcon = {
                        if (isCurrent) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Current status",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    onClick = {
                        menuExpanded = false
                        onSelectStatus(statusKey)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("status_option_$statusKey")
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

// ============================================================================
// CONVERT TO INVOICE WORKSPACE SCREEN (Minimalist Figma Reference Style)
// ============================================================================
@Composable
fun ConvertToInvoiceWorkspaceScreen(
    quotation: Quotation,
    invoiceTermsCatalog: List<TermCondition>,
    existingInvoicesCount: Int,
    currencySymbol: String,
    isBusy: Boolean = false,
    onQuickAddInvoiceTerm: (TermCondition) -> Unit,
    onBack: () -> Unit,
    onConfirmConvert: (invoiceNumber: String, invoiceDate: String, invoiceTerms: List<String>, afterConvertMode: String) -> Unit
) {
    BackHandler { onBack() }

    val defaultInvNo = remember(quotation.invoiceNumber, quotation.quoteNumber, existingInvoicesCount) {
        if (quotation.invoiceNumber.isNotBlank()) {
            quotation.invoiceNumber
        } else {
            val suffix = quotation.quoteNumber
                .removePrefix("QT-")
                .removePrefix("BQ-")
                .ifBlank {
                    val year = Calendar.getInstance().get(Calendar.YEAR)
                    "$year-${(existingInvoicesCount + 1).toString().padStart(3, '0')}"
                }
            "INV-$suffix"
        }
    }
    val todayFormatted = remember(quotation.invoiceDate) {
        quotation.invoiceDate.ifBlank {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
        }
    }

    var invoiceNumber by remember { mutableStateOf(defaultInvNo) }
    var invoiceDate by remember { mutableStateOf(todayFormatted) }
    var invoiceErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val selectedInvoiceTerms = remember { mutableStateListOf<String>() }
    var initializedTerms by remember { mutableStateOf(false) }
    var inlineEditingInvoiceTerm by remember { mutableStateOf<TermCondition?>(null) }

    fun submitInvoiceConversion(mode: String) {
        val errors = FormValidators.validateInvoiceConversionForm(
            invoiceNumber = invoiceNumber,
            invoiceDate = invoiceDate
        )
        invoiceErrors = errors
        if (errors.isEmpty()) {
            onConfirmConvert(
                invoiceNumber.trim(),
                invoiceDate.trim(),
                selectedInvoiceTerms.toList(),
                mode
            )
        }
    }

    LaunchedEffect(invoiceTermsCatalog, quotation.invoiceTerms) {
        if (!initializedTerms) {
            selectedInvoiceTerms.clear()
            if (quotation.invoiceTerms.isNotEmpty()) {
                selectedInvoiceTerms.addAll(quotation.invoiceTerms)
                initializedTerms = true
            } else if (invoiceTermsCatalog.isNotEmpty()) {
                invoiceTermsCatalog.filter { it.defaultSelected }.forEach {
                    selectedInvoiceTerms.add(TermStyleHelper.serializeTerm(it))
                }
                initializedTerms = true
            }
        }
    }

    val statusColors = LocalSemanticStatusColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("convert_invoice_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Convert to Tax Invoice",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${quotation.quoteNumber} · ${quotation.customerName}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = statusColors.successContainer,
                border = BorderStroke(1.dp, statusColors.successBorder)
            ) {
                Text(
                    text = "Tax Invoice",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = statusColors.onSuccessContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Step 1: Invoice Details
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
                        text = "1. Invoice Number & Date",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1.1f)) {
                            OutlinedTextField(
                                value = invoiceNumber,
                                onValueChange = {
                                    invoiceNumber = it
                                    invoiceErrors = invoiceErrors - "invoiceNumber"
                                },
                                label = { Text("Invoice Number *") },
                                isError = invoiceErrors.containsKey("invoiceNumber"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("invoice_number_input")
                            )
                            FieldErrorText(invoiceErrors["invoiceNumber"], testTagValue = "invoice_number_error")
                        }
                        Column(modifier = Modifier.weight(0.9f)) {
                            OutlinedTextField(
                                value = invoiceDate,
                                onValueChange = {
                                    invoiceDate = it
                                    invoiceErrors = invoiceErrors - "invoiceDate"
                                },
                                label = { Text("Invoice Date *") },
                                isError = invoiceErrors.containsKey("invoiceDate"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("invoice_date_input")
                            )
                            FieldErrorText(invoiceErrors["invoiceDate"], testTagValue = "invoice_date_error")
                        }
                    }
                }
            }

            // Step 2: Dedicated Invoice Terms & Conditions Section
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2. Invoice Terms & Conditions (${selectedInvoiceTerms.size})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (inlineEditingInvoiceTerm == null) {
                            Surface(
                                onClick = {
                                    inlineEditingInvoiceTerm = TermCondition(termType = "INVOICE")
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_add_invoice_term_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "+ New Invoice T&C",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = inlineEditingInvoiceTerm != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        inlineEditingInvoiceTerm?.let { draftTerm ->
                            val oldPlain = if (draftTerm.title.isNotBlank()) TermStyleHelper.plainClauseText(draftTerm) else null
                            InlineTermStudioCard(
                                initial = draftTerm,
                                lockTermType = "INVOICE",
                                onCancel = { inlineEditingInvoiceTerm = null },
                                onSave = { savedTerm ->
                                    val invoiceTerm = savedTerm.copy(termType = "INVOICE")
                                    onQuickAddInvoiceTerm(invoiceTerm)
                                    if (oldPlain != null) {
                                        selectedInvoiceTerms.removeAll {
                                            TermStyleHelper.parseStyledTerm(it).text == oldPlain
                                        }
                                    }
                                    val serialized = TermStyleHelper.serializeTerm(invoiceTerm)
                                    val newPlain = TermStyleHelper.plainClauseText(invoiceTerm)
                                    selectedInvoiceTerms.removeAll {
                                        TermStyleHelper.parseStyledTerm(it).text == newPlain
                                    }
                                    selectedInvoiceTerms.add(serialized)
                                    inlineEditingInvoiceTerm = null
                                }
                            )
                        }
                    }

                    invoiceTermsCatalog.forEach { term ->
                        val serialized = TermStyleHelper.serializeTerm(term)
                        val plain = TermStyleHelper.plainClauseText(term)
                        val isChecked = selectedInvoiceTerms.any {
                            TermStyleHelper.parseStyledTerm(it).text == plain
                        }

                        SelectableTermClauseCard(
                            term = term,
                            isChecked = isChecked,
                            isEditingInline = inlineEditingInvoiceTerm?.id == term.id && term.id.isNotBlank(),
                            onToggleChecked = { checked ->
                                selectedInvoiceTerms.removeAll {
                                    TermStyleHelper.parseStyledTerm(it).text == plain
                                }
                                if (checked) {
                                    selectedInvoiceTerms.add(serialized)
                                }
                            },
                            onEditInline = {
                                inlineEditingInvoiceTerm = term
                            }
                        )
                    }
                }
            }
        }

        // Sticky Bottom Bar
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tax Invoice Total",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = { submitInvoiceConversion("PREVIEW") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_convert_to_invoice_button")
                ) {
                    Text(
                        text = if (isBusy) "Converting..." else "Generate Invoice →",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { submitInvoiceConversion("PDF") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Invoice PDF", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { submitInvoiceConversion("WHATSAPP") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusColors.whatsappContainer,
                        contentColor = statusColors.onWhatsappContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

// ============================================================================
// ARTBOARD 04: CREATE QUOTATION BUILDER SCREEN
// ============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotationBuilderScreen(
    customers: List<Customer>,
    products: List<Product>,
    terms: List<TermCondition>,
    businessProfile: BusinessProfile?,
    existingQuotesCount: Int,
    isBusy: Boolean = false,
    initialQuotation: Quotation? = null,
    duplicateFromQuotation: Quotation? = null,
    preselectedCustomerId: String? = null,
    onQuickAddCustomer: (Customer) -> Unit,
    onQuickAddProduct: (Product) -> Unit,
    onQuickAddTerm: (TermCondition) -> Unit,
    onSaveQuotation: (Quotation, afterSaveAction: (Quotation) -> Unit) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalSemanticStatusColors.current
    val sourceQuote = initialQuotation ?: duplicateFromQuotation
    val isEditMode = initialQuotation != null
    val isDuplicateMode = !isEditMode && duplicateFromQuotation != null
    val builderKey = remember(initialQuotation?.id, duplicateFromQuotation?.id, preselectedCustomerId) {
        "${initialQuotation?.id.orEmpty()}_${duplicateFromQuotation?.id.orEmpty()}_${preselectedCustomerId.orEmpty()}"
    }

    val prefix = businessProfile?.quotePrefix?.ifBlank { "BQ-" } ?: "BQ-"
    val defaultQuoteNo = remember(existingQuotesCount, prefix) {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val seq = (existingQuotesCount + 1).toString().padStart(3, '0')
        "${prefix}${year}-$seq"
    }
    val todayFormatted = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    }
    val defaultValidUntil = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 15) }
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
    }

    val initialQuoteNumber = remember(builderKey, defaultQuoteNo) {
        if (isEditMode) initialQuotation!!.quoteNumber.ifBlank { defaultQuoteNo } else defaultQuoteNo
    }
    val initialValidUntil = remember(builderKey, defaultValidUntil) {
        sourceQuote?.validUntil?.ifBlank { defaultValidUntil } ?: defaultValidUntil
    }
    val initialDiscountText = remember(builderKey) {
        sourceQuote?.discountAmount?.takeIf { it > 0.0 }?.let { PdfAndWhatsAppHelper.formatNumber(it) } ?: "0"
    }
    val initialNotesText = remember(builderKey) {
        sourceQuote?.notes?.ifBlank { "Thank you for the opportunity to submit this quotation." }
            ?: "Thank you for the opportunity to submit this quotation."
    }

    fun resolveInitialCustomer(): Customer? {
        if (!preselectedCustomerId.isNullOrBlank()) {
            customers.firstOrNull { it.id == preselectedCustomerId }?.let { return it }
        }
        if (sourceQuote != null) {
            customers.firstOrNull {
                (sourceQuote.customerId.isNotBlank() && it.id == sourceQuote.customerId) ||
                    it.name.equals(sourceQuote.customerName, ignoreCase = true)
            }?.let { return it }
            if (sourceQuote.customerName.isNotBlank()) {
                return Customer(
                    id = sourceQuote.customerId,
                    name = sourceQuote.customerName,
                    phone = sourceQuote.customerPhone,
                    email = sourceQuote.customerEmail,
                    address = sourceQuote.customerAddress
                )
            }
        }
        return customers.firstOrNull()
    }

    val initialCustomerSnapshot = remember(builderKey) { resolveInitialCustomer() }
    val initialItemsSnapshot = remember(builderKey) { sourceQuote?.items.orEmpty() }

    var quoteNumber by remember(builderKey) { mutableStateOf(initialQuoteNumber) }
    var validUntil by remember(builderKey) { mutableStateOf(initialValidUntil) }

    // Step 1: Select Customer
    var selectedCustomer by remember(builderKey) { mutableStateOf<Customer?>(initialCustomerSnapshot) }
    var customerDropdownExpanded by remember { mutableStateOf(false) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(customers, preselectedCustomerId) {
        if (!preselectedCustomerId.isNullOrBlank()) {
            customers.firstOrNull { it.id == preselectedCustomerId }?.let {
                if (selectedCustomer?.id != it.id) selectedCustomer = it
            }
        } else if (selectedCustomer == null && customers.isNotEmpty()) {
            selectedCustomer = customers.first()
        }
    }

    // Step 2: Select Product, Qty, Unit & Rate
    val currencySymbol = businessProfile?.currencySymbol?.ifBlank { "₹" } ?: "₹"
    var selectedCatalogProduct by remember { mutableStateOf<Product?>(products.firstOrNull()) }
    var productDropdownExpanded by remember { mutableStateOf(false) }
    var itemQtyText by remember { mutableStateOf("1") }
    var itemUnitText by remember { mutableStateOf(products.firstOrNull()?.unit?.ifBlank { "sq/ft" } ?: "sq/ft") }
    var itemRateText by remember { mutableStateOf(products.firstOrNull()?.let { PdfAndWhatsAppHelper.formatNumber(it.rate) } ?: "") }
    var itemTaxText by remember { mutableStateOf(products.firstOrNull()?.let { PdfAndWhatsAppHelper.formatNumber(it.taxPercent) } ?: "18") }
    var editingLineItemIndex by remember { mutableStateOf<Int?>(null) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    val builderUnitOptions = listOf("sq/ft", "kg", "hrs", "pcs", "sq.m", "rft", "mtr", "box", "service", "project")

    LaunchedEffect(products) {
        if (selectedCatalogProduct == null && products.isNotEmpty()) {
            selectedCatalogProduct = products.first()
            itemUnitText = products.first().unit.ifBlank { "sq/ft" }
            itemRateText = PdfAndWhatsAppHelper.formatNumber(products.first().rate)
            itemTaxText = PdfAndWhatsAppHelper.formatNumber(products.first().taxPercent)
        }
    }

    val lineItems = remember(builderKey) {
        mutableStateListOf<QuoteLineItem>().apply { addAll(initialItemsSnapshot) }
    }

    // Step 3: Select T&C
    val quotationTerms = remember(terms) { terms.filter { !it.isInvoiceTerm() } }
    val invoiceTerms = remember(terms) { terms.filter { it.isInvoiceTerm() } }
    val selectedTermContents = remember(builderKey) {
        mutableStateListOf<String>().apply {
            if (sourceQuote != null) addAll(sourceQuote.selectedTerms)
        }
    }
    val selectedInvoiceTermContents = remember(builderKey) {
        mutableStateListOf<String>().apply {
            if (sourceQuote != null) addAll(sourceQuote.invoiceTerms)
        }
    }
    var initializedDefaultQuoteTerms by remember(builderKey) { mutableStateOf(sourceQuote != null) }
    var initializedDefaultInvoiceTerms by remember(builderKey) { mutableStateOf(sourceQuote != null) }
    var builderTermTab by remember { mutableStateOf("QUOTATION") }
    var inlineEditingTerm by remember { mutableStateOf<TermCondition?>(null) }

    LaunchedEffect(quotationTerms) {
        if (!initializedDefaultQuoteTerms && quotationTerms.isNotEmpty()) {
            selectedTermContents.clear()
            quotationTerms.filter { it.defaultSelected }.forEach {
                selectedTermContents.add(TermStyleHelper.serializeTerm(it))
            }
            initializedDefaultQuoteTerms = true
        }
    }

    LaunchedEffect(invoiceTerms) {
        if (!initializedDefaultInvoiceTerms && invoiceTerms.isNotEmpty()) {
            selectedInvoiceTermContents.clear()
            invoiceTerms.filter { it.defaultSelected }.forEach {
                selectedInvoiceTermContents.add(TermStyleHelper.serializeTerm(it))
            }
            initializedDefaultInvoiceTerms = true
        }
    }

    var discountText by remember(builderKey) { mutableStateOf(initialDiscountText) }
    var notes by remember(builderKey) { mutableStateOf(initialNotesText) }

    // Real-time financial calculations
    val subtotal = lineItems.sumOf { it.quantity * it.rate }
    val taxTotal = lineItems.sumOf { (it.quantity * it.rate) * (it.taxPercent / 100.0) }
    val discountAmount = (discountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val grandTotal = (subtotal + taxTotal - discountAmount).coerceAtLeast(0.0)

    var createdQuotationForExport by remember { mutableStateOf<Quotation?>(null) }
    var quoteErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var lineItemErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges =
        quoteNumber.trim() != initialQuoteNumber.trim() ||
            validUntil.trim() != initialValidUntil.trim() ||
            selectedCustomer?.id != initialCustomerSnapshot?.id ||
            lineItems.toList() != initialItemsSnapshot ||
            discountText.trim() != initialDiscountText.trim() ||
            notes.trim() != initialNotesText.trim() ||
            (sourceQuote != null && (
                selectedTermContents.toList() != sourceQuote.selectedTerms ||
                    selectedInvoiceTermContents.toList() != sourceQuote.invoiceTerms
                ))

    fun requestNavigateBack() {
        if (hasUnsavedChanges && !isBusy) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    BackHandler { requestNavigateBack() }

    fun buildQuotationModel(targetStatus: String = "PRIMARY"): Quotation? {
        val validationErrors = FormValidators.validateQuotationForm(
            hasCustomer = selectedCustomer != null,
            quoteNumber = quoteNumber,
            validUntil = validUntil,
            itemsCount = lineItems.size,
            discountText = discountText,
            subtotalPlusTax = subtotal + taxTotal,
            notes = notes
        )
        quoteErrors = validationErrors
        if (validationErrors.isNotEmpty()) {
            onShowMessage(validationErrors.values.first())
            return null
        }
        val cust = selectedCustomer ?: return null
        val resolvedStatus = when {
            targetStatus == "DRAFT" -> "DRAFT"
            isEditMode && initialQuotation!!.status !in listOf("", "DRAFT") -> initialQuotation.status
            else -> "SENT"
        }
        val resolvedCustomerName = if (cust.companyName.isNotBlank() && !cust.name.contains(" · ")) {
            "${cust.name} · ${cust.companyName}"
        } else {
            cust.name
        }
        return Quotation(
            id = if (isEditMode) initialQuotation!!.id else "",
            userId = if (isEditMode) initialQuotation!!.userId else "",
            quoteNumber = quoteNumber.trim(),
            invoiceNumber = if (isEditMode) initialQuotation!!.invoiceNumber else "",
            invoiceDate = if (isEditMode) initialQuotation!!.invoiceDate else "",
            customerId = cust.id,
            customerName = resolvedCustomerName,
            customerPhone = cust.phone,
            customerEmail = cust.email,
            customerAddress = cust.address,
            status = resolvedStatus,
            validUntil = validUntil.trim(),
            items = lineItems.toList(),
            selectedTerms = selectedTermContents.toList(),
            invoiceTerms = selectedInvoiceTermContents.toList(),
            subtotal = subtotal,
            taxAmount = taxTotal,
            discountAmount = discountAmount,
            grandTotal = grandTotal,
            notes = notes.trim(),
            createdAt = if (isEditMode) initialQuotation!!.createdAt else null
        )
    }

    val builderScope = rememberCoroutineScope()
    val builderHaptic = LocalHapticFeedback.current
    var exportingBuilderPdfLabel by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Artboard 04 Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    onClick = { requestNavigateBack() },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("builder_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isEditMode -> "Edit Quotation"
                            isDuplicateMode -> "Duplicate Quotation"
                            else -> "New Quotation"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$quoteNumber · $todayFormatted",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = when {
                        isEditMode -> "Editing"
                        isDuplicateMode -> "Copy"
                        else -> "Draft"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        // Compact Step Readiness Summary Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("builder_step_progress_bar"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val stepChips = listOf(
                Triple("1. Client", selectedCustomer != null, "step_chip_client"),
                Triple("2. Items (${lineItems.size})", lineItems.isNotEmpty(), "step_chip_items"),
                Triple("3. T&Cs (${selectedTermContents.size})", selectedTermContents.isNotEmpty(), "step_chip_terms")
            )
            stepChips.forEach { (label, completed, tag) ->
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (completed) statusColors.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (completed) statusColors.successBorder else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag(tag)
                ) {
                    Text(
                        text = if (completed) "✓ $label" else label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (completed) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

        AnimatedVisibility(
            visible = exportingBuilderPdfLabel != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            exportingBuilderPdfLabel?.let { label ->
                AsyncExportProgressBanner(
                    label = label,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Scrollable Builder Form Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ================================================================
            // STEP 1: SELECT CUSTOMER (Exact Artboard 04 Card)
            // ================================================================
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1. Customer",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            onClick = { showAddCustomerDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_add_customer_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "+ New Customer",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = customerDropdownExpanded,
                        onExpandedChange = { customerDropdownExpanded = !customerDropdownExpanded }
                    ) {
                        // Artboard 04 Styled Customer Box
                        Surface(
                            onClick = { customerDropdownExpanded = !customerDropdownExpanded },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("select_customer_dropdown")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedCustomer?.name ?: "Tap to choose a customer...",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val subLine = selectedCustomer?.let { c ->
                                        listOfNotNull(
                                            c.companyName.takeIf { it.isNotBlank() },
                                            c.phone.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ").ifBlank { "Contact details optional" }
                                    } ?: "Select or add a customer"
                                    Text(
                                        text = subLine,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "▾",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        ExposedDropdownMenu(
                            expanded = customerDropdownExpanded,
                            onDismissRequest = { customerDropdownExpanded = false }
                        ) {
                            customers.forEach { cust ->
                                val subInfo = listOfNotNull(
                                    cust.companyName.takeIf { it.isNotBlank() },
                                    cust.phone.takeIf { it.isNotBlank() },
                                    cust.email.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(cust.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                            if (subInfo.isNotBlank()) {
                                                Text(subInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedCustomer = cust
                                        quoteErrors = quoteErrors - "customer"
                                        customerDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    FieldErrorText(quoteErrors["customer"], testTagValue = "quote_customer_error")

                    // Quote # & Valid Until Compact Row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = quoteNumber,
                                onValueChange = {
                                    quoteNumber = it
                                    quoteErrors = quoteErrors - "quoteNumber"
                                },
                                label = { Text("Quotation # *") },
                                isError = quoteErrors.containsKey("quoteNumber"),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quote_number_input")
                            )
                            FieldErrorText(quoteErrors["quoteNumber"], testTagValue = "quote_number_error")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = validUntil,
                                onValueChange = {
                                    validUntil = it
                                    quoteErrors = quoteErrors - "validUntil"
                                },
                                label = { Text("Valid Until") },
                                isError = quoteErrors.containsKey("validUntil"),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quote_valid_until_input")
                            )
                            FieldErrorText(quoteErrors["validUntil"], testTagValue = "quote_valid_until_error")
                        }
                    }

                    // Quick Validity Presets (+7d, +15d, +30d)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Validity:",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(7, 15, 30).forEach { days ->
                            val targetDate = remember(days) {
                                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }
                                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
                            }
                            val isSelected = validUntil.trim() == targetDate
                            Surface(
                                onClick = {
                                    validUntil = targetDate
                                    quoteErrors = quoteErrors - "validUntil"
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("validity_preset_$days")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "+${days}d",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ================================================================
            // STEP 2: PRODUCTS & PRICING (Exact Artboard 04 Card & Item Grid)
            // ================================================================
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2. Products & Pricing",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            onClick = { showAddProductDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_add_product_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "+ New Product",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Product Picker + 3-Col Qty / Rate / Unit Input Card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = productDropdownExpanded,
                                onExpandedChange = { productDropdownExpanded = !productDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedCatalogProduct?.name ?: "Tap to choose product...",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Select Product / Service") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = productDropdownExpanded)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .testTag("select_product_dropdown")
                                )

                                ExposedDropdownMenu(
                                    expanded = productDropdownExpanded,
                                    onDismissRequest = { productDropdownExpanded = false }
                                ) {
                                    products.forEach { prod ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(prod.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                                    Text(
                                                        "Rate: ${PdfAndWhatsAppHelper.formatCurrency(prod.rate, currencySymbol)} / ${prod.unit} · GST ${PdfAndWhatsAppHelper.formatNumber(prod.taxPercent)}%",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            onClick = {
                                                selectedCatalogProduct = prod
                                                itemUnitText = prod.unit.ifBlank { "sq/ft" }
                                                itemRateText = PdfAndWhatsAppHelper.formatNumber(prod.rate)
                                                itemTaxText = PdfAndWhatsAppHelper.formatNumber(prod.taxPercent)
                                                productDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Unit Preset Pills (sq/ft, kg, hrs, pcs...)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                builderUnitOptions.forEach { u ->
                                    val selected = itemUnitText.equals(u, ignoreCase = true)
                                    Surface(
                                        onClick = { itemUnitText = u },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = u,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = itemQtyText,
                                        onValueChange = {
                                            itemQtyText = it
                                            lineItemErrors = lineItemErrors - "quantity"
                                        },
                                        label = { Text("Qty *") },
                                        isError = lineItemErrors.containsKey("quantity"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("line_item_qty_input")
                                    )
                                    FieldErrorText(lineItemErrors["quantity"], testTagValue = "line_item_qty_error")
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = itemUnitText,
                                        onValueChange = {
                                            itemUnitText = it
                                            lineItemErrors = lineItemErrors - "unit"
                                        },
                                        label = { Text("Unit *") },
                                        isError = lineItemErrors.containsKey("unit"),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("line_item_unit_input")
                                    )
                                    FieldErrorText(lineItemErrors["unit"], testTagValue = "line_item_unit_error")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1.15f)) {
                                    OutlinedTextField(
                                        value = itemRateText,
                                        onValueChange = {
                                            itemRateText = it
                                            lineItemErrors = lineItemErrors - "rate"
                                        },
                                        label = { Text("Rate ($currencySymbol) *") },
                                        isError = lineItemErrors.containsKey("rate"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("line_item_rate_input")
                                    )
                                    FieldErrorText(lineItemErrors["rate"], testTagValue = "line_item_rate_error")
                                }
                                Column(modifier = Modifier.weight(0.85f)) {
                                    OutlinedTextField(
                                        value = itemTaxText,
                                        onValueChange = {
                                            itemTaxText = it
                                            lineItemErrors = lineItemErrors - "taxPercent"
                                        },
                                        label = { Text("GST %") },
                                        isError = lineItemErrors.containsKey("taxPercent"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("line_item_tax_input")
                                    )
                                    FieldErrorText(lineItemErrors["taxPercent"], testTagValue = "line_item_tax_error")
                                }
                            }

                            FieldErrorText(lineItemErrors["productName"], testTagValue = "line_item_product_error")

                            if (editingLineItemIndex != null) {
                                Text(
                                    text = "Editing item #${editingLineItemIndex!! + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (editingLineItemIndex != null) {
                                    OutlinedButton(
                                        onClick = {
                                            editingLineItemIndex = null
                                            lineItemErrors = emptyMap()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("cancel_edit_line_item_button")
                                    ) {
                                        Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }

                                Button(
                                    onClick = {
                                        val prod = selectedCatalogProduct
                                        if (prod == null) {
                                            lineItemErrors = mapOf("productName" to "Please select a product from the list or tap '+ New Product' to add one.")
                                            return@Button
                                        }
                                        val effectiveRateStr = itemRateText.ifBlank { PdfAndWhatsAppHelper.formatNumber(prod.rate) }
                                        val effectiveTaxStr = itemTaxText.ifBlank { PdfAndWhatsAppHelper.formatNumber(prod.taxPercent) }
                                        val effectiveUnitStr = itemUnitText.trim().ifBlank { prod.unit.ifBlank { "sq/ft" } }
                                        val errs = FormValidators.validateLineItemForm(
                                            productName = prod.name,
                                            quantityText = itemQtyText,
                                            unit = effectiveUnitStr,
                                            rateText = effectiveRateStr,
                                            taxText = effectiveTaxStr
                                        )
                                        lineItemErrors = errs
                                        if (errs.isNotEmpty()) return@Button

                                        val qty = itemQtyText.trim().toDouble()
                                        val rate = effectiveRateStr.trim().toDouble()
                                        val tax = effectiveTaxStr.trim().toDoubleOrNull() ?: 0.0
                                        val base = qty * rate
                                        val lineTotal = base + (base * tax / 100.0)

                                        val builtLineItem = QuoteLineItem(
                                            productId = prod.id,
                                            productName = prod.name,
                                            description = prod.description,
                                            unit = effectiveUnitStr,
                                            quantity = qty,
                                            rate = rate,
                                            taxPercent = tax,
                                            amount = lineTotal
                                        )
                                        val editIdx = editingLineItemIndex
                                        if (editIdx != null && editIdx in lineItems.indices) {
                                            lineItems[editIdx] = builtLineItem
                                            editingLineItemIndex = null
                                        } else {
                                            lineItems.add(builtLineItem)
                                        }
                                        quoteErrors = quoteErrors - "items"
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("add_line_item_button")
                                ) {
                                    Text(
                                        text = if (editingLineItemIndex != null) "Update Item" else "+ Add Item to Quotation",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    FieldErrorText(quoteErrors["items"], testTagValue = "quote_items_error")

                    // Added Line Items Rendered in 3-Column Item Card Style
                    lineItems.forEachIndexed { index, item ->
                        val isBeingEdited = editingLineItemIndex == index
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (isBeingEdited) 1.5.dp else 1.dp,
                                color = if (isBeingEdited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("line_item_card_$index")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                        Text(
                                            text = item.productName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "GST ${PdfAndWhatsAppHelper.formatNumber(item.taxPercent)}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            onClick = {
                                                val matchedProd = products.firstOrNull {
                                                    (item.productId.isNotBlank() && it.id == item.productId) ||
                                                        it.name.equals(item.productName, ignoreCase = true)
                                                } ?: Product(
                                                    id = item.productId,
                                                    name = item.productName,
                                                    description = item.description,
                                                    unit = item.unit,
                                                    rate = item.rate,
                                                    taxPercent = item.taxPercent
                                                )
                                                selectedCatalogProduct = matchedProd
                                                itemQtyText = PdfAndWhatsAppHelper.formatNumber(item.quantity)
                                                itemUnitText = item.unit.ifBlank { "sq/ft" }
                                                itemRateText = PdfAndWhatsAppHelper.formatNumber(item.rate)
                                                itemTaxText = PdfAndWhatsAppHelper.formatNumber(item.taxPercent)
                                                lineItemErrors = emptyMap()
                                                editingLineItemIndex = index
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("edit_line_item_$index")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = "Edit",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = {
                                                lineItems.removeAt(index)
                                                editingLineItemIndex = when {
                                                    editingLineItemIndex == index -> null
                                                    editingLineItemIndex != null && editingLineItemIndex!! > index -> editingLineItemIndex!! - 1
                                                    else -> editingLineItemIndex
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = statusColors.dangerContainer,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("delete_line_item_$index")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = "Del",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = statusColors.onDangerContainer
                                                )
                                            }
                                        }
                                    }
                                }

                                // 3-Column Grid: Qty | Rate | Total
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "Qty (${item.unit})",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = PdfAndWhatsAppHelper.formatNumber(item.quantity),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "Rate ($currencySymbol)",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = PdfAndWhatsAppHelper.formatNumber(item.rate),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "Total",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = PdfAndWhatsAppHelper.formatCurrency(item.amount, currencySymbol),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ================================================================
            // STEP 3: TERMS & CONDITIONS (Exact Artboard 04 Step 3 + Inline Studio)
            // ================================================================
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "3. Terms & Conditions",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (inlineEditingTerm == null) {
                            Surface(
                                onClick = {
                                    inlineEditingTerm = TermCondition(termType = builderTermTab)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_add_term_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (builderTermTab == "INVOICE") "+ New Invoice T&C" else "+ New Quote T&C",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Segmented 2-Tab Switcher: Quotation T&Cs vs Invoice T&Cs
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val builderTabs = listOf(
                                Triple("QUOTATION", "Quotation T&Cs (${selectedTermContents.size})", "builder_term_tab_quotation"),
                                Triple("INVOICE", "Invoice T&Cs (${selectedInvoiceTermContents.size})", "builder_term_tab_invoice")
                            )
                            builderTabs.forEach { (tabKey, tabLabel, tag) ->
                                val isSelected = builderTermTab == tabKey
                                Surface(
                                    onClick = { builderTermTab = tabKey },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag(tag)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = tabLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Inline Expandable T&C Composer & Style Studio (No Pop-up Dialog!)
                    AnimatedVisibility(
                        visible = inlineEditingTerm != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        inlineEditingTerm?.let { draftTerm ->
                            val oldPlainClause = if (draftTerm.title.isNotBlank()) TermStyleHelper.plainClauseText(draftTerm) else null
                            InlineTermStudioCard(
                                initial = draftTerm,
                                onCancel = { inlineEditingTerm = null },
                                onSave = { savedTerm ->
                                    onQuickAddTerm(savedTerm)
                                    val targetList = if (savedTerm.isInvoiceTerm()) {
                                        selectedInvoiceTermContents
                                    } else {
                                        selectedTermContents
                                    }
                                    if (oldPlainClause != null) {
                                        targetList.removeAll {
                                            TermStyleHelper.parseStyledTerm(it).text == oldPlainClause
                                        }
                                    }
                                    val newSerialized = TermStyleHelper.serializeTerm(savedTerm)
                                    val newPlain = TermStyleHelper.plainClauseText(savedTerm)
                                    targetList.removeAll {
                                        TermStyleHelper.parseStyledTerm(it).text == newPlain
                                    }
                                    targetList.add(newSerialized)
                                    builderTermTab = if (savedTerm.isInvoiceTerm()) "INVOICE" else "QUOTATION"
                                    inlineEditingTerm = null
                                }
                            )
                        }
                    }

                    val activeTermsList = if (builderTermTab == "INVOICE") invoiceTerms else quotationTerms
                    val activeSelectedList = if (builderTermTab == "INVOICE") selectedInvoiceTermContents else selectedTermContents

                    activeTermsList.forEach { term ->
                        val serializedClause = TermStyleHelper.serializeTerm(term)
                        val plainClause = TermStyleHelper.plainClauseText(term)
                        val isChecked = activeSelectedList.any {
                            TermStyleHelper.parseStyledTerm(it).text == plainClause
                        }

                        SelectableTermClauseCard(
                            term = term,
                            isChecked = isChecked,
                            isEditingInline = inlineEditingTerm?.id == term.id && term.id.isNotBlank(),
                            onToggleChecked = { checked ->
                                activeSelectedList.removeAll {
                                    TermStyleHelper.parseStyledTerm(it).text == plainClause
                                }
                                if (checked) {
                                    activeSelectedList.add(serializedClause)
                                }
                            },
                            onEditInline = {
                                inlineEditingTerm = term
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

                    // Quick Discount Presets (None, 5%, 10%)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quick discount:",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(0 to "None", 5 to "5%", 10 to "10%").forEach { (pct, label) ->
                            Surface(
                                onClick = {
                                    val baseTotal = subtotal + taxTotal
                                    discountText = if (pct == 0 || baseTotal <= 0.0) {
                                        "0"
                                    } else {
                                        val computed = Math.round(baseTotal * (pct / 100.0) * 100.0) / 100.0
                                        PdfAndWhatsAppHelper.formatNumber(computed)
                                    }
                                    quoteErrors = quoteErrors - "discount"
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("discount_preset_$pct")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(0.85f)) {
                            OutlinedTextField(
                                value = discountText,
                                onValueChange = {
                                    discountText = it
                                    quoteErrors = quoteErrors - "discount"
                                },
                                label = { Text("Discount ($currencySymbol)") },
                                isError = quoteErrors.containsKey("discount"),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quote_discount_input")
                            )
                            FieldErrorText(quoteErrors["discount"], testTagValue = "quote_discount_error")
                        }
                        Column(modifier = Modifier.weight(1.35f)) {
                            OutlinedTextField(
                                value = notes,
                                onValueChange = {
                                    notes = it
                                    quoteErrors = quoteErrors - "notes"
                                },
                                label = { Text("Customer Note") },
                                isError = quoteErrors.containsKey("notes"),
                                minLines = 1,
                                maxLines = 4,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quote_notes_input")
                            )
                            FieldErrorText(quoteErrors["notes"], testTagValue = "quote_notes_error")
                        }
                    }
                }
            }
        }

        // ================================================================
        // ARTBOARD 04 STICKY BOTTOM TOTAL & "Create Quote →" BAR
        // ================================================================
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (quoteErrors.isNotEmpty()) {
                ValidationErrorBanner(
                    message = quoteErrors.values.first(),
                    testTagValue = "quote_builder_error_banner"
                )
            }
            Text(
                text = buildString {
                    append("Subtotal ${PdfAndWhatsAppHelper.formatCurrency(subtotal, currencySymbol)}")
                    append(" · GST ${PdfAndWhatsAppHelper.formatCurrency(taxTotal, currencySymbol)}")
                    if (discountAmount > 0.0) {
                        append(" · Disc -${PdfAndWhatsAppHelper.formatCurrency(discountAmount, currencySymbol)}")
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("builder_price_breakdown")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Grand Total (Incl. GST)",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PdfAndWhatsAppHelper.formatCurrency(grandTotal, currencySymbol),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val actionsEnabled = !isBusy && exportingBuilderPdfLabel == null
                Button(
                    onClick = {
                        val draft = buildQuotationModel("PRIMARY") ?: return@Button
                        builderHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSaveQuotation(draft) { saved ->
                            createdQuotationForExport = saved
                        }
                    },
                    enabled = actionsEnabled,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("create_quotation_submit_button")
                ) {
                    Text(
                        text = when {
                            isBusy -> "Saving..."
                            isEditMode -> "Update Quote →"
                            else -> "Create Quote →"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            val secondaryEnabled = !isBusy && exportingBuilderPdfLabel == null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val draft = buildQuotationModel("DRAFT") ?: return@OutlinedButton
                        builderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSaveQuotation(draft) {
                            onBack()
                        }
                    },
                    enabled = secondaryEnabled,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("save_draft_quotation_button")
                ) {
                    Text(
                        text = "Save Draft",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        val draft = buildQuotationModel("PRIMARY") ?: return@OutlinedButton
                        onSaveQuotation(draft) { saved ->
                            exportingBuilderPdfLabel = "Generating Quotation PDF..."
                            builderScope.launch {
                                val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                                    context = context,
                                    quotation = saved,
                                    businessProfile = businessProfile
                                )
                                exportingBuilderPdfLabel = null
                                res.onSuccess { export ->
                                    onShowMessage("PDF saved to ${export.savedToDownloadsPath}")
                                    PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                                }.onFailure { err ->
                                    onShowMessage(AppErrorHandler.mapException(err, "export PDF").userSummary)
                                }
                                onBack()
                            }
                        }
                    },
                    enabled = secondaryEnabled,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("create_and_download_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Save & PDF",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        val draft = buildQuotationModel("PRIMARY") ?: return@Button
                        onSaveQuotation(draft) { saved ->
                            exportingBuilderPdfLabel = "Preparing WhatsApp PDF..."
                            builderScope.launch {
                                val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                                    context = context,
                                    quotation = saved,
                                    businessProfile = businessProfile
                                )
                                exportingBuilderPdfLabel = null
                                res.onSuccess { export ->
                                    PdfAndWhatsAppHelper.sendQuotationToWhatsApp(
                                        context,
                                        saved,
                                        businessProfile,
                                        export
                                    )
                                }.onFailure { err ->
                                    onShowMessage(AppErrorHandler.mapException(err, "share via WhatsApp").userSummary)
                                }
                                onBack()
                            }
                        }
                    },
                    enabled = secondaryEnabled,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusColors.whatsappContainer,
                        contentColor = statusColors.onWhatsappContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("create_and_whatsapp_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "WhatsApp",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showAddCustomerDialog) {
        CustomerEditorDialog(
            initial = Customer(),
            onDismiss = { showAddCustomerDialog = false },
            onSave = { newCust ->
                onQuickAddCustomer(newCust)
                selectedCustomer = newCust
                showAddCustomerDialog = false
            }
        )
    }

    if (showAddProductDialog) {
        ProductEditorDialog(
            initial = Product(unit = "sq/ft"),
            currencySymbol = currencySymbol,
            onDismiss = { showAddProductDialog = false },
            onSave = { newProd ->
                onQuickAddProduct(newProd)
                selectedCatalogProduct = newProd
                itemUnitText = newProd.unit.ifBlank { "sq/ft" }
                itemRateText = PdfAndWhatsAppHelper.formatNumber(newProd.rate)
                itemTaxText = PdfAndWhatsAppHelper.formatNumber(newProd.taxPercent)
                showAddProductDialog = false
            }
        )
    }

    if (createdQuotationForExport != null) {
        QuotationDetailPreviewDialog(
            quotation = createdQuotationForExport!!,
            businessProfile = businessProfile,
            initialShowAsInvoice = false,
            onDismiss = {
                createdQuotationForExport = null
                onBack()
            },
            onConvertToInvoice = null,
            onDownloadPdf = { q, asInvoice, onlyShowHeaderFooter ->
                exportingBuilderPdfLabel = if (asInvoice) "Generating Tax Invoice PDF..." else "Generating Quotation PDF..."
                builderScope.launch {
                    val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                        context = context,
                        quotation = q,
                        businessProfile = businessProfile,
                        isInvoice = asInvoice,
                        onlyShowHeaderFooterOverride = onlyShowHeaderFooter
                    )
                    exportingBuilderPdfLabel = null
                    res.onSuccess { export ->
                        onShowMessage("PDF saved to ${export.savedToDownloadsPath}")
                        PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                    }.onFailure { err ->
                        onShowMessage("PDF export failed: ${err.localizedMessage ?: "Unknown error"}")
                    }
                }
            },
            onSendWhatsApp = { q, asInvoice, onlyShowHeaderFooter ->
                exportingBuilderPdfLabel = "Preparing WhatsApp PDF..."
                builderScope.launch {
                    val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                        context = context,
                        quotation = q,
                        businessProfile = businessProfile,
                        isInvoice = asInvoice,
                        onlyShowHeaderFooterOverride = onlyShowHeaderFooter
                    )
                    exportingBuilderPdfLabel = null
                    res.onSuccess { export ->
                        PdfAndWhatsAppHelper.sendQuotationToWhatsApp(context, q, businessProfile, export, isInvoice = asInvoice)
                    }.onFailure { err ->
                        onShowMessage("WhatsApp export failed: ${err.localizedMessage ?: "Unknown error"}")
                    }
                }
            }
        )
    }

    if (showDiscardDialog) {
        DestructiveConfirmationDialog(
            title = "Discard unsaved changes?",
            message = "You have unsaved changes in this quotation. Leaving now will discard them.",
            affectedItemLabel = quoteNumber.trim().ifBlank { null },
            confirmButtonText = "Discard",
            cancelButtonText = "Keep Editing",
            isDestructive = true,
            onConfirm = {
                showDiscardDialog = false
                onBack()
            },
            onDismiss = { showDiscardDialog = false }
        )
    }
}

// ============================================================================
// ARTBOARD 05: PDF PREVIEW, DOWNLOAD & WHATSAPP SHEET
// ============================================================================
@Composable
fun QuotationDetailPreviewDialog(
    quotation: Quotation,
    businessProfile: BusinessProfile?,
    initialShowAsInvoice: Boolean = false,
    onDismiss: () -> Unit,
    onConvertToInvoice: ((Quotation) -> Unit)? = null,
    onDownloadPdf: (Quotation, Boolean, Boolean) -> Unit,
    onSendWhatsApp: (Quotation, Boolean, Boolean) -> Unit
) {
    val isConverted = quotation.isConvertedToInvoice()
    var showAsInvoice by remember(quotation.id, isConverted, initialShowAsInvoice) {
        mutableStateOf(isConverted && initialShowAsInvoice)
    }

    val headerImg = remember(businessProfile?.headerBase64) {
        businessProfile?.headerBase64?.let { ImageBrandingHelper.base64ToImageBitmap(it) }
    }
    val logoImg = remember(businessProfile?.logoBase64) {
        businessProfile?.logoBase64?.let { ImageBrandingHelper.base64ToImageBitmap(it) }
    }
    val sigImg = remember(businessProfile?.signatureBase64) {
        businessProfile?.signatureBase64?.let { ImageBrandingHelper.base64ToImageBitmap(it) }
    }
    val footerImg = remember(businessProfile?.footerBase64) {
        businessProfile?.footerBase64?.let { ImageBrandingHelper.base64ToImageBitmap(it) }
    }

    val hasHeaderOrFooter = headerImg != null || footerImg != null
    var onlyShowHeaderFooter by remember(businessProfile?.onlyShowHeaderFooter, hasHeaderOrFooter) {
        mutableStateOf(businessProfile?.onlyShowHeaderFooter ?: true)
    }
    val hideCompanyIdentity = hasHeaderOrFooter && onlyShowHeaderFooter
    val docNumber = if (showAsInvoice) {
        quotation.invoiceNumber.ifBlank { quotation.quoteNumber }
    } else {
        quotation.quoteNumber
    }
    val dateStr = remember(quotation.createdAt, quotation.invoiceDate, showAsInvoice) {
        if (showAsInvoice && quotation.invoiceDate.isNotBlank()) {
            quotation.invoiceDate
        } else {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(
                quotation.createdAt?.toDate() ?: Date()
            )
        }
    }
    val currencySymbol = businessProfile?.currencySymbol?.ifBlank { "₹" } ?: "₹"

    val statusColors = LocalSemanticStatusColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Artboard 05 Top Bar: "←" + "BQ-2026-003.pdf" + "A4 READY"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Close Preview",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "$docNumber.pdf",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "A4 READY",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Optional Document Mode & Header/Footer Mode Chips
                if (isConverted || hasHeaderOrFooter) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isConverted) {
                            FilterChip(
                                selected = showAsInvoice,
                                onClick = { showAsInvoice = true },
                                label = { Text("Tax Invoice (${quotation.invoiceNumber})", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = !showAsInvoice,
                                onClick = { showAsInvoice = false },
                                label = { Text("Quotation (${quotation.quoteNumber})", fontSize = 12.sp) }
                            )
                        }
                        if (hasHeaderOrFooter) {
                            FilterChip(
                                selected = onlyShowHeaderFooter,
                                onClick = { onlyShowHeaderFooter = true },
                                label = { Text("Only Header & Footer", fontSize = 12.sp) },
                                modifier = Modifier.testTag("preview_only_header_footer_chip")
                            )
                            FilterChip(
                                selected = !onlyShowHeaderFooter,
                                onClick = { onlyShowHeaderFooter = false },
                                label = { Text("Show Company Name", fontSize = 12.sp) },
                                modifier = Modifier.testTag("preview_show_company_name_chip")
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

            // Center Mini A4 Quotation Sheet (Exact Artboard 05 Layout)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Ink200),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Custom Header Banner Image Strip (Artboard 05 top dark banner or user image)
                        if (headerImg != null) {
                            Image(
                                bitmap = headerImg,
                                contentDescription = "Custom Header Banner Image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .background(Ink950)
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = businessProfile?.businessName?.ifBlank { "OFFICIAL COMMERCIAL DOCUMENT" }?.uppercase()
                                        ?: "OFFICIAL COMMERCIAL DOCUMENT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        letterSpacing = 1.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = PureWhite
                                )
                                Text(
                                    text = if (showAsInvoice) "TAX INVOICE" else "QUOTATION",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = Ink400
                                )
                            }
                        }

                        // A4 Sheet Inner Body
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Business Logo & Details + Quotation Number/Date (Hidden if Only Header & Footer mode is active)
                            if (!hideCompanyIdentity) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (logoImg != null) {
                                            Image(
                                                bitmap = logoImg,
                                                contentDescription = "Business Logo",
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Ink950,
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = (businessProfile?.businessName?.take(4)?.ifBlank { "BQ" } ?: "BQ").uppercase(),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = PureWhite
                                                    )
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = businessProfile?.businessName?.ifBlank { "My Business" }
                                                    ?: "My Business",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = Ink950
                                            )
                                            val contactLine = listOfNotNull(
                                                businessProfile?.address?.takeIf { it.isNotBlank() },
                                                businessProfile?.phone?.takeIf { it.isNotBlank() },
                                                businessProfile?.email?.takeIf { it.isNotBlank() }
                                            ).joinToString(" · ")
                                            if (contactLine.isNotBlank()) {
                                                Text(
                                                    text = contactLine,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                                    color = Ink500
                                                )
                                            }
                                            if (!businessProfile?.taxId.isNullOrBlank()) {
                                                Text(
                                                    text = "GSTIN: ${businessProfile?.taxId}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                                    color = Ink400
                                                )
                                            }
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (showAsInvoice) "TAX INVOICE" else "QUOTATION",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                letterSpacing = 1.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink400
                                        )
                                        Text(
                                            text = docNumber,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Ink950
                                        )
                                        Text(
                                            text = dateStr,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                            color = Ink400
                                        )
                                    }
                                }

                                HorizontalDivider(color = Ink100, thickness = 1.dp)
                            }

                            // Bill To Box (Exact Artboard 05: bg-ink-50 rounded-lg p-2.5 flex justify-between)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Ink50,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (showAsInvoice) "INVOICE FOR" else "QUOTATION FOR",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                letterSpacing = 0.8.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink400
                                        )
                                        Text(
                                            text = quotation.customerName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink950
                                        )
                                        val custSub = listOfNotNull(
                                            quotation.customerPhone.takeIf { it.isNotBlank() },
                                            quotation.customerEmail.takeIf { it.isNotBlank() },
                                            quotation.customerAddress.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ")
                                        if (custSub.isNotBlank()) {
                                            Text(
                                                text = custSub,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                                color = Ink500
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "TOTAL",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = Ink400
                                        )
                                        Text(
                                            text = PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Ink950
                                        )
                                    }
                                }
                            }

                            // Items Table (Artboard 05: ITEM | QTY | AMOUNT with border-b border-ink-900)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "ITEM",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink400,
                                        modifier = Modifier.weight(0.55f)
                                    )
                                    Text(
                                        text = "QTY",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink400,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.2f)
                                    )
                                    Text(
                                        text = "AMOUNT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink400,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.25f)
                                    )
                                }
                                HorizontalDivider(color = Ink900, thickness = 1.dp)

                                quotation.items.forEachIndexed { idx, item ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = Ink100, thickness = 1.dp)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(0.55f)) {
                                            Text(
                                                text = item.productName,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = Ink900
                                            )
                                            if (item.description.isNotBlank()) {
                                                Text(
                                                    text = item.description,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.5.sp),
                                                    color = Ink500
                                                )
                                            }
                                            Text(
                                                text = "${PdfAndWhatsAppHelper.formatCurrency(item.rate, currencySymbol)} / ${item.unit}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp),
                                                color = Ink400
                                            )
                                        }
                                        Text(
                                            text = "${PdfAndWhatsAppHelper.formatNumber(item.quantity)} ${item.unit}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            color = Ink800,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.2f)
                                        )
                                        Text(
                                            text = PdfAndWhatsAppHelper.formatCurrency(item.amount, currencySymbol),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink950,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.25f)
                                        )
                                    }
                                }
                            }

                            // Totals & Multi-line Notes / Bank Info Block
                            HorizontalDivider(color = Ink200, thickness = 1.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (quotation.notes.isNotBlank()) {
                                        Text(
                                            text = "Notes: ${quotation.notes}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.5.sp),
                                            color = Ink500
                                        )
                                    }
                                    if (!businessProfile?.bankDetails.isNullOrBlank()) {
                                        Text(
                                            text = "Bank / Payment: ${businessProfile?.bankDetails}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.5.sp),
                                            color = Ink500
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Subtotal: ${PdfAndWhatsAppHelper.formatCurrency(quotation.subtotal, currencySymbol)}  ·  GST: ${PdfAndWhatsAppHelper.formatCurrency(quotation.taxAmount, currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                        color = Ink500
                                    )
                                    if (quotation.discountAmount > 0.0) {
                                        Text(
                                            text = "Discount: -${PdfAndWhatsAppHelper.formatCurrency(quotation.discountAmount, currencySymbol)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                            color = Ink500
                                        )
                                    }
                                    Text(
                                        text = "Grand Total: ${PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol)}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Ink950
                                    )
                                }
                            }

                            // Terms & Conditions Section (Full-Width FIRST)
                            HorizontalDivider(color = Ink100, thickness = 1.dp)
                            val activeTerms = if (showAsInvoice && quotation.invoiceTerms.isNotEmpty()) {
                                quotation.invoiceTerms
                            } else {
                                quotation.selectedTerms
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (showAsInvoice) "INVOICE TERMS & CONDITIONS" else "TERMS & CONDITIONS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = Ink800
                                )
                                if (activeTerms.isEmpty()) {
                                    Text(
                                        text = "Standard commercial terms apply.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                        color = Ink500
                                    )
                                } else {
                                    activeTerms.forEachIndexed { idx, rawClause ->
                                        val parsed = TermStyleHelper.parseStyledTerm(rawClause)
                                        Text(
                                            text = "${idx + 1}. ${parsed.text}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                            color = resolveTermComposeColor(parsed.fontColor),
                                            fontWeight = resolveTermFontWeight(parsed.fontStyle),
                                            fontStyle = resolveTermFontStyle(parsed.fontStyle),
                                            fontFamily = resolveTermFontFamily(parsed.fontStyle)
                                        )
                                    }
                                }
                            }

                            // Salutation & Authorized Signature Section (Placed at the END AFTER Terms & Conditions)
                            HorizontalDivider(color = Ink100, thickness = 1.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                val bizDisplayName = businessProfile?.businessName?.ifBlank { "My Business" } ?: "My Business"
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = businessProfile?.tagline?.takeIf { it.isNotBlank() }
                                            ?: "Thank you for your business!",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink900
                                    )
                                    Text(
                                        text = if (showAsInvoice) "We appreciate your prompt payment." else "We look forward to working with you.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.5.sp),
                                        color = Ink500
                                    )
                                    if (!hideCompanyIdentity) {
                                        Text(
                                            text = "Warm regards, $bizDisplayName",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.5.sp),
                                            color = Ink500
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    if (!hideCompanyIdentity) {
                                        Text(
                                            text = "For $bizDisplayName",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink900
                                        )
                                    }
                                    if (sigImg != null) {
                                        Image(
                                            bitmap = sigImg,
                                            contentDescription = "Authorized Signature",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .width(84.dp)
                                                .height(32.dp)
                                        )
                                    }
                                    Text(
                                        text = "Authorized Signatory",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink600
                                    )
                                }
                            }
                        }

                        // Custom Footer Banner Image Strip (Exact Artboard 05 bottom strip)
                        if (footerImg != null) {
                            Image(
                                bitmap = footerImg,
                                contentDescription = "Custom Footer Banner Image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(32.dp)
                                    .background(Ink100)
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = businessProfile?.tagline?.ifBlank { "Thank you for your business" }
                                        ?: "Thank you for your business",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp),
                                    color = Ink500
                                )
                                Text(
                                    text = businessProfile?.website?.ifBlank { businessProfile.email } ?: "",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp),
                                    color = Ink500
                                )
                            }
                        }
                    }
                }
            }

            // Artboard 05 Bottom Action Footer: Download PDF | WhatsApp (+ Convert to Invoice if needed)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isConverted && onConvertToInvoice != null) {
                    OutlinedButton(
                        onClick = { onConvertToInvoice(quotation) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("modal_convert_to_invoice_button")
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(6.dp))
                        Text("Convert Quotation to Tax Invoice", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onDownloadPdf(quotation, showAsInvoice, onlyShowHeaderFooter) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("modal_download_pdf_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showAsInvoice) "Invoice PDF" else "Download PDF",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                        )
                    }

                    Button(
                        onClick = { onSendWhatsApp(quotation, showAsInvoice, onlyShowHeaderFooter) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = statusColors.whatsappContainer,
                            contentColor = statusColors.onWhatsappContainer
                        ),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("modal_send_whatsapp_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "WhatsApp",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                        )
                    }
                }
            }
        }
    }
}
