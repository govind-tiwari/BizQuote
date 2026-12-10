package com.example.ui.screens

import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.view.WindowManager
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import com.example.data.CurrencyConfig
import androidx.compose.ui.semantics.selected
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
import com.example.data.EntitlementSummary
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.QuotaPolicyHelper
import com.example.data.QuotaUsageStatus
import com.example.data.TermCondition
import com.example.data.TermStyleHelper
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyInvoiceResolver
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
import com.example.ui.components.CompanyIdentityAvatar
import com.example.ui.components.DashboardPlanStatusStrip
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.FieldErrorText
import com.example.ui.components.PremiumExpiredBadge
import com.example.ui.components.PremiumIdentityBadge
import com.example.ui.components.SkeletonCardList
import com.example.ui.components.ValidationErrorBanner
import com.example.ui.components.bizQuoteOutlinedTextFieldColors
import com.example.ui.components.rememberIsImeVisible
import com.example.util.AppErrorHandler
import com.example.util.FormValidators
import com.example.util.ImageBrandingHelper
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.ProductAnalytics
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
    entitlementSummary: EntitlementSummary = QuotaPolicyHelper.computeEntitlementSummary(businessProfile, null),
    isBusy: Boolean = false,
    showQuickStartChecklist: Boolean = false,
    onDismissQuickStart: () -> Unit = {},
    onOpenBusinessProfile: () -> Unit = {},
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
    @Suppress("UNUSED_PARAMETER")
    onOpenBackupCenter: () -> Unit = {},
    onRetrySync: () -> Unit = {},
    warrantiesState: UiState<List<WarrantyCertificate>> = UiState.Success(emptyList()),
    homeDocumentMode: String = "QUOTATIONS",
    onChangeHomeDocumentMode: (String) -> Unit = {},
    onCreateNewWarranty: () -> Unit = {},
    onEditWarranty: (WarrantyCertificate) -> Unit = {},
    onDeleteWarranty: (String, (Result<Unit>) -> Unit) -> Unit = { _, done -> done(Result.success(Unit)) },
    onOpenQuotationPreview: ((Quotation, Boolean, (Quotation) -> Unit) -> Unit)? = null,
    onOpenWarrantyPreview: ((WarrantyCertificate) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val statusColors = LocalSemanticStatusColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") }
    var previewQuotation by remember { mutableStateOf<Quotation?>(null) }
    var previewAsInvoice by remember { mutableStateOf(false) }
    var previewWarranty by remember { mutableStateOf<WarrantyCertificate?>(null) }
    var convertingQuotation by remember { mutableStateOf<Quotation?>(null) }
    var quotationPendingDelete by remember { mutableStateOf<Quotation?>(null) }
    var exportingPdfLabel by remember { mutableStateOf<String?>(null) }

    fun exportWarrantyAsync(
        warranty: WarrantyCertificate,
        shareToWhatsApp: Boolean,
        fitToSinglePage: Boolean = false
    ) {
        if (exportingPdfLabel != null) return
        exportingPdfLabel = "Preparing Warranty Certificate PDF..."
        val latestQuotations = (quotationsState as? UiState.Success)?.data ?: emptyList()
        val resolvedInvoiceDetails = WarrantyInvoiceResolver.resolve(warranty, latestQuotations)
        scope.launch {
            val res = PdfAndWhatsAppHelper.generateWarrantyCertificatePdfAsync(
                context = context,
                warranty = warranty,
                businessProfile = businessProfile,
                resolvedInvoiceDetails = resolvedInvoiceDetails,
                fitToSinglePage = fitToSinglePage
            )
            exportingPdfLabel = null
            res.onSuccess { export ->
                if (shareToWhatsApp) {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.WARRANTY_WHATSAPP_SHARED,
                        stage = ProductAnalytics.Stage.CORE_WORKFLOW
                    )
                    PdfAndWhatsAppHelper.sendWarrantyToWhatsApp(
                        context = context,
                        warranty = warranty,
                        businessProfile = businessProfile,
                        exportResult = export
                    )
                } else {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.WARRANTY_PDF_EXPORTED,
                        stage = ProductAnalytics.Stage.CORE_WORKFLOW
                    )
                    onShowMessage("Warranty Certificate PDF saved to ${export.savedToDownloadsPath}")
                    PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                }
            }.onFailure { err ->
                val action = if (shareToWhatsApp) "share warranty via WhatsApp" else "export warranty PDF"
                onShowMessage(AppErrorHandler.mapException(err, action).userSummary)
            }
        }
    }

    fun exportQuotationAsync(
        quotation: Quotation,
        isInvoice: Boolean,
        shareToWhatsApp: Boolean,
        onlyShowHeaderFooterOverride: Boolean? = null,
        fitToSinglePage: Boolean = false
    ) {
        if (exportingPdfLabel != null) return
        exportingPdfLabel = if (isInvoice) "Preparing Invoice PDF..." else "Preparing Quotation PDF..."
        scope.launch {
            val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                context = context,
                quotation = quotation,
                businessProfile = businessProfile,
                isInvoice = isInvoice,
                onlyShowHeaderFooterOverride = onlyShowHeaderFooterOverride,
                fitToSinglePage = fitToSinglePage
            )
            exportingPdfLabel = null
            res.onSuccess { export ->
                if (shareToWhatsApp) {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.QUOTATION_WHATSAPP_SHARED,
                        stage = ProductAnalytics.Stage.CORE_WORKFLOW,
                        params = mapOf("is_invoice" to isInvoice.toString())
                    )
                    PdfAndWhatsAppHelper.sendQuotationToWhatsApp(
                        context = context,
                        quotation = quotation,
                        businessProfile = businessProfile,
                        exportResult = export,
                        isInvoice = isInvoice
                    )
                } else {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.QUOTATION_PDF_EXPORTED,
                        stage = ProductAnalytics.Stage.CORE_WORKFLOW,
                        params = mapOf("is_invoice" to isInvoice.toString())
                    )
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
        // Calm Dashboard Header: "Quotations" + Clickable Company Identity (Name + Logo + Premium Badge)
        val businessName = businessProfile?.businessName?.trim().orEmpty()
        val hasCustomBusinessName = businessName.isNotBlank() && !businessName.equals("My Business", ignoreCase = true)
        val businessInitials = remember(businessName, hasCustomBusinessName) {
            if (!hasCustomBusinessName) ""
            else businessName.split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
        }
        val headerLogoBitmap = remember(businessProfile?.logoBase64) {
            businessProfile?.logoBase64?.takeIf { it.isNotBlank() }?.let {
                ImageBrandingHelper.base64ToImageBitmap(it)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp)
            ) {
                Text(
                    text = if (homeDocumentMode == "WARRANTIES") "Warranties" else "Quotations",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenBusinessProfile)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (hasCustomBusinessName) businessName else "Set up your business profile",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            fontWeight = if (entitlementSummary.isPremiumActive) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (entitlementSummary.isPremiumActive) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenBusinessProfile)
                            .testTag("dashboard_business_identity_area")
                    )
                    if (entitlementSummary.isPremiumActive) {
                        PremiumIdentityBadge(
                            label = "PREMIUM",
                            compact = true,
                            testTagValue = "dashboard_premium_badge",
                            modifier = Modifier.clickable(onClick = onOpenBusinessProfile)
                        )
                    } else if (entitlementSummary.isPremiumExpired) {
                        PremiumExpiredBadge(
                            compact = true,
                            testTagValue = "dashboard_expired_badge",
                            modifier = Modifier.clickable(onClick = onOpenBusinessProfile)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            CompanyIdentityAvatar(
                initials = businessInitials,
                logoBitmap = headerLogoBitmap,
                isPremiumActive = entitlementSummary.isPremiumActive,
                onClick = onOpenBusinessProfile
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        DashboardPlanStatusStrip(
            entitlement = entitlementSummary,
            onOpenPlansAndBilling = onOpenPlansAndBilling,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        val warrantiesCount = (warrantiesState as? UiState.Success)?.data?.size ?: 0
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isQuotesMode = homeDocumentMode != "WARRANTIES"
            Surface(
                onClick = { onChangeHomeDocumentMode("QUOTATIONS") },
                shape = RoundedCornerShape(10.dp),
                color = if (isQuotesMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isQuotesMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .testTag("home_mode_quotations_tab")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (allQuotations.isNotEmpty()) "Quotations (${allQuotations.size})" else "Quotations",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isQuotesMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                onClick = { onChangeHomeDocumentMode("WARRANTIES") },
                shape = RoundedCornerShape(10.dp),
                color = if (!isQuotesMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (!isQuotesMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .testTag("home_mode_warranties_tab")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (warrantiesCount > 0) "Warranties ($warrantiesCount)" else "Warranties",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (!isQuotesMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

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

        if (homeDocumentMode == "WARRANTIES") {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                WarrantyCertificatesSection(
                    warrantiesState = warrantiesState,
                    entitlementSummary = entitlementSummary,
                    onCreateWarrantyClick = onCreateNewWarranty,
                    onUpgradeClick = onOpenPlansAndBilling,
                    onPreviewWarranty = { target ->
                        if (onOpenWarrantyPreview != null) {
                            onOpenWarrantyPreview(target)
                        } else {
                            previewWarranty = target
                        }
                    },
                    onDownloadPdf = { exportWarrantyAsync(it, shareToWhatsApp = false) },
                    onSendWhatsApp = { exportWarrantyAsync(it, shareToWhatsApp = true) },
                    onDeleteWarranty = onDeleteWarranty,
                    onRetry = onRetrySync,
                    quotations = allQuotations,
                    onEditWarranty = onEditWarranty
                )
            }
        } else {

        val filteredQuotations = remember(allQuotations, selectedStatusFilter, searchQuery) {
            allQuotations.filter { q ->
                val effStatus = q.effectiveStatus()
                val matchesStatus = when (selectedStatusFilter) {
                    "ALL" -> true
                    "APPROVED_OR_INVOICED" -> effStatus == "ACCEPTED" || effStatus == "INVOICED"
                    else -> effStatus == selectedStatusFilter
                }
                matchesStatus &&
                    (searchQuery.isBlank() ||
                        q.quoteNumber.contains(searchQuery, ignoreCase = true) ||
                        q.invoiceNumber.contains(searchQuery, ignoreCase = true) ||
                        q.customerName.contains(searchQuery, ignoreCase = true))
            }
        }

        val showDataChrome = quotationsState !is UiState.Success || allQuotations.isNotEmpty()
        val profileConfigured = hasCustomBusinessName || !businessProfile?.logoBase64.isNullOrBlank()
        val hasAnyQuotation = allQuotations.isNotEmpty()
        val hasSharedOrProgressedQuote = allQuotations.any { it.effectiveStatus() != "DRAFT" }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showQuickStartChecklist && quotationsState is UiState.Success) {
                item(key = "quick_start_checklist") {
                    QuickStartChecklistCard(
                        profileDone = profileConfigured,
                        firstQuoteDone = hasAnyQuotation,
                        sharedDone = hasSharedOrProgressedQuote,
                        onOpenProfile = onOpenBusinessProfile,
                        onCreateQuote = handleStartNewQuotation,
                        onPreviewOrCreate = {
                            val first = allQuotations.firstOrNull()
                            if (first != null) {
                                previewAsInvoice = first.isConvertedToInvoice()
                                previewQuotation = first
                            } else {
                                handleStartNewQuotation()
                            }
                        },
                        onDismiss = onDismissQuickStart
                    )
                }
            }

            if (showDataChrome) {
                // Interactive 2-Column KPI Summary Row (shown once user has quotations)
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
                    val isApprovedFilterActive = selectedStatusFilter == "APPROVED_OR_INVOICED"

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
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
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

                        // KPI Card 2: Approved & Invoiced (tap to toggle matching Approved + Invoiced filter)
                        Surface(
                            onClick = {
                                selectedStatusFilter = if (isApprovedFilterActive) "ALL" else "APPROVED_OR_INVOICED"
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
                                    text = if (isApprovedFilterActive) "Approved & Invoiced · Filtered" else "Approved & Invoiced",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = if (isApprovedFilterActive) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$approvedOrInvoicedCount Quotes",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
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

                // Search Input + Status Filter Pills
                item(key = "dashboard_search_and_filters") {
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
                        colors = bizQuoteOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_quotations_input")
                    )

                    Spacer(Modifier.height(10.dp))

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
                                    .semantics {
                                        role = Role.Tab
                                        selected = isSelected
                                    }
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quotations_empty_state_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(56.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Default.ReceiptLong,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = if (!isTrulyEmpty && hasActiveFilters) {
                                            "No Matching Quotations"
                                        } else {
                                            "Create Your First Quotation"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (!isTrulyEmpty && hasActiveFilters) {
                                            "No quotations match your current search or status filter."
                                        } else {
                                            "Pick a customer, add items with automatic GST totals, and share a branded PDF or WhatsApp quote in seconds."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(18.dp))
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
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = handleStartNewQuotation,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("empty_create_quotation_button")
                                            ) {
                                                Icon(
                                                    Icons.Default.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Create First Quotation")
                                            }
                                            TextButton(
                                                onClick = onSeedSampleData,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("seed_sample_data_button")
                                            ) {
                                                Text(
                                                    text = "Try with sample data",
                                                    color = MaterialTheme.colorScheme.primary
                                                )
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
                                    if (onOpenQuotationPreview != null) {
                                        onOpenQuotationPreview(quotation, isConverted) { qToConvert ->
                                            handleStartConvertToInvoice(qToConvert)
                                        }
                                    } else {
                                        previewAsInvoice = isConverted
                                        previewQuotation = quotation
                                    }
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
    }

    if (previewWarranty != null) {
        val targetWarranty = previewWarranty!!
        WarrantyCertificatePreviewDialog(
            warranty = targetWarranty,
            businessProfile = businessProfile,
            onDownloadPdf = { exportWarrantyAsync(targetWarranty, shareToWhatsApp = false) },
            onSendWhatsApp = { exportWarrantyAsync(targetWarranty, shareToWhatsApp = true) },
            onDownloadPdfWithPageMode = { fitOnePage ->
                exportWarrantyAsync(targetWarranty, shareToWhatsApp = false, fitToSinglePage = fitOnePage)
            },
            onSendWhatsAppWithPageMode = { fitOnePage ->
                exportWarrantyAsync(targetWarranty, shareToWhatsApp = true, fitToSinglePage = fitOnePage)
            },
            onDismiss = { previewWarranty = null },
            quotations = allQuotations,
            onEditWarranty = {
                previewWarranty = null
                onEditWarranty(targetWarranty)
            }
        )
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
            },
            onDownloadPdfWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                exportQuotationAsync(
                    quotation = q,
                    isInvoice = asInvoice,
                    shareToWhatsApp = false,
                    onlyShowHeaderFooterOverride = onlyShowHeaderFooter,
                    fitToSinglePage = fitOnePage
                )
            },
            onSendWhatsAppWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                exportQuotationAsync(
                    quotation = q,
                    isInvoice = asInvoice,
                    shareToWhatsApp = true,
                    onlyShowHeaderFooterOverride = onlyShowHeaderFooter,
                    fitToSinglePage = fitOnePage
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
// INLINE DISMISSIBLE QUICK START CHECKLIST (REPLACES BLOCKING ONBOARDING MODAL)
// ============================================================================
@Composable
private fun QuickStartChecklistCard(
    profileDone: Boolean,
    firstQuoteDone: Boolean,
    sharedDone: Boolean,
    onOpenProfile: () -> Unit,
    onCreateQuote: () -> Unit,
    onPreviewOrCreate: () -> Unit,
    onDismiss: () -> Unit
) {
    val statusColors = LocalSemanticStatusColors.current
    val completedCount = listOf(profileDone, firstQuoteDone, sharedDone).count { it }
    val allDone = completedCount == 3

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (allDone) statusColors.successContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (allDone) statusColors.successBorder else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_start_checklist_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (allDone) "Workspace Ready · 3/3 done" else "Quick Start · $completedCount/3 done",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (allDone) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (allDone) {
                            "Your business identity and first quotation are set up."
                        } else {
                            "Finish these 3 quick steps so every PDF looks like your company"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (allDone) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dismiss_quick_start_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss quick start checklist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { completedCount / 3f },
                color = if (allDone) statusColors.onSuccessContainer else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .testTag("quick_start_progress_bar")
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            QuickStartStepRow(
                label = "Add your business name & logo for branded PDFs",
                completed = profileDone,
                onClick = {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.QUICK_START_STEP_CLICKED,
                        stage = ProductAnalytics.Stage.ACTIVATION,
                        params = mapOf("step" to "profile")
                    )
                    onOpenProfile()
                },
                testTagValue = "quick_start_step_profile",
                successTint = statusColors.onSuccessContainer
            )
            QuickStartStepRow(
                label = "Create your first GST-ready quotation",
                completed = firstQuoteDone,
                onClick = {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.QUICK_START_STEP_CLICKED,
                        stage = ProductAnalytics.Stage.ACTIVATION,
                        params = mapOf("step" to "first_quote")
                    )
                    onCreateQuote()
                },
                testTagValue = "quick_start_step_quote",
                successTint = statusColors.onSuccessContainer
            )
            QuickStartStepRow(
                label = "Preview & share PDF or WhatsApp with a client",
                completed = sharedDone,
                onClick = {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.QUICK_START_STEP_CLICKED,
                        stage = ProductAnalytics.Stage.ACTIVATION,
                        params = mapOf("step" to "share")
                    )
                    onPreviewOrCreate()
                },
                testTagValue = "quick_start_step_share",
                successTint = statusColors.onSuccessContainer
            )
        }
    }
}

@Composable
private fun QuickStartStepRow(
    label: String,
    completed: Boolean,
    onClick: () -> Unit,
    testTagValue: String,
    successTint: Color
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTagValue)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (completed) "Completed" else "Pending",
                tint = if (completed) successTint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ============================================================================
// QUOTATION CARD COMPONENT (DECLUTTERED 4-CONTROL LAYOUT)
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
    var overflowMenuExpanded by remember { mutableStateOf(false) }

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
                        .padding(end = 8.dp),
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

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Box {
                        IconButton(
                            onClick = { overflowMenuExpanded = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("quotation_more_menu_${quotation.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More actions for ${quotation.quoteNumber}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Quotation") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    onEdit()
                                },
                                modifier = Modifier.testTag("edit_quotation_button_${quotation.id}")
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    onDuplicate()
                                },
                                modifier = Modifier.testTag("duplicate_quotation_button_${quotation.id}")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (isInvoiced) "View Tax Invoice" else "Convert to Tax Invoice")
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    onConvertToInvoice()
                                },
                                modifier = Modifier.testTag("convert_to_invoice_${quotation.id}")
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Delete",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    onDelete()
                                },
                                modifier = Modifier.testTag("delete_quotation_button_${quotation.id}")
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

            // Crisp 2-Button Primary Share Bar: Download PDF | WhatsApp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = statusColors.onSuccessContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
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
                .heightIn(min = 48.dp)
                .testTag("status_badge_$quotationId")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg
                )
                if (isEditable) {
                    Text(
                        text = "▾",
                        style = MaterialTheme.typography.labelMedium,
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

                    var showInvoiceTermsPicker by remember { mutableStateOf(false) }

                    OutlinedButton(
                        onClick = { showInvoiceTermsPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("invoice_conversion_select_terms_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (selectedInvoiceTerms.isNotEmpty()) {
                                "Select Invoice Terms & Conditions (${selectedInvoiceTerms.size} selected)"
                            } else {
                                "Select Invoice Terms & Conditions"
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showInvoiceTermsPicker) {
                        TermsAndConditionsPickerDialog(
                            title = "Select Invoice Terms & Conditions",
                            dialogTestTag = "invoice_conversion_terms_picker_dialog",
                            terms = invoiceTermsCatalog,
                            selectedCount = selectedInvoiceTerms.size,
                            isTermChecked = { term ->
                                val plain = TermStyleHelper.plainClauseText(term)
                                selectedInvoiceTerms.any {
                                    TermStyleHelper.parseStyledTerm(it).text == plain
                                }
                            },
                            onToggleTerm = { term, checked ->
                                val serialized = TermStyleHelper.serializeTerm(term)
                                val plain = TermStyleHelper.plainClauseText(term)
                                selectedInvoiceTerms.removeAll {
                                    TermStyleHelper.parseStyledTerm(it).text == plain
                                }
                                if (checked) {
                                    selectedInvoiceTerms.add(serialized)
                                }
                            },
                            onEditTermInline = { term ->
                                inlineEditingInvoiceTerm = term
                            },
                            onDismiss = { showInvoiceTermsPicker = false }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                            .testTag("invoice_conversion_terms_scroll_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
    entitlementSummary: EntitlementSummary = QuotaPolicyHelper.computeEntitlementSummary(businessProfile, null),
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

    // Step 2: Select Product, Qty, Unit & Rate (Standardized INR)
    val currencySymbol = CurrencyConfig.SYMBOL_INR
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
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

    // Real-time financial calculations (BigDecimal 2-decimal HALF_UP precision in INR)
    val computedTotals = CurrencyConfig.computeQuotationTotals(
        items = lineItems,
        rawDiscount = (discountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    )
    val subtotal = computedTotals.subtotal
    val taxTotal = computedTotals.taxAmount
    val discountAmount = computedTotals.discountAmount
    val grandTotal = computedTotals.grandTotal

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
            currency = CurrencyConfig.CODE_INR,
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
    val isImeVisible = rememberIsImeVisible()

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
                .padding(horizontal = 16.dp, vertical = if (isImeVisible) 8.dp else 12.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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
                        if (entitlementSummary.isPremiumActive) {
                            PremiumIdentityBadge(
                                label = "PREMIUM",
                                compact = true,
                                testTagValue = "builder_premium_badge"
                            )
                        }
                    }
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

        // Compact Step Readiness Summary Strip (collapses while typing so form viewport stays generous)
        if (!isImeVisible) {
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
        }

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
                                        colors = bizQuoteOutlinedTextFieldColors(),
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
                                        colors = bizQuoteOutlinedTextFieldColors(),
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
                                        colors = bizQuoteOutlinedTextFieldColors(),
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
                                        colors = bizQuoteOutlinedTextFieldColors(),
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

                                        val qty = CurrencyConfig.roundQuantity(itemQtyText.trim().toDouble())
                                        val rate = CurrencyConfig.roundAmount(effectiveRateStr.trim().toDouble())
                                        val tax = CurrencyConfig.roundAmount((effectiveTaxStr.trim().toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0))
                                        val lineTotal = CurrencyConfig.computeLineAmount(qty, rate, tax)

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
                    var showBuilderTermsPicker by remember { mutableStateOf(false) }

                    OutlinedButton(
                        onClick = { showBuilderTermsPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("builder_select_terms_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (builderTermTab == "INVOICE") {
                                "Select Invoice Terms & Conditions (${activeSelectedList.size} selected)"
                            } else {
                                "Select Quotation Terms & Conditions (${activeSelectedList.size} selected)"
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showBuilderTermsPicker) {
                        TermsAndConditionsPickerDialog(
                            title = if (builderTermTab == "INVOICE") {
                                "Select Invoice Terms & Conditions"
                            } else {
                                "Select Quotation Terms & Conditions"
                            },
                            dialogTestTag = "builder_terms_picker_dialog",
                            terms = activeTermsList,
                            selectedCount = activeSelectedList.size,
                            isTermChecked = { term ->
                                val plainClause = TermStyleHelper.plainClauseText(term)
                                activeSelectedList.any {
                                    TermStyleHelper.parseStyledTerm(it).text == plainClause
                                }
                            },
                            onToggleTerm = { term, checked ->
                                val serializedClause = TermStyleHelper.serializeTerm(term)
                                val plainClause = TermStyleHelper.plainClauseText(term)
                                activeSelectedList.removeAll {
                                    TermStyleHelper.parseStyledTerm(it).text == plainClause
                                }
                                if (checked) {
                                    activeSelectedList.add(serializedClause)
                                }
                            },
                            onEditTermInline = { term ->
                                inlineEditingTerm = term
                            },
                            onDismiss = { showBuilderTermsPicker = false }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                            .testTag("builder_terms_scroll_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                .padding(horizontal = 16.dp, vertical = if (isImeVisible) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isImeVisible) 6.dp else 10.dp)
        ) {
            if (quoteErrors.isNotEmpty()) {
                ValidationErrorBanner(
                    message = quoteErrors.values.first(),
                    testTagValue = "quote_builder_error_banner"
                )
            }
            if (!isImeVisible) {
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
            }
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
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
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
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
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
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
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
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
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
                        onShowMessage(AppErrorHandler.mapException(err, "export PDF").userSummary)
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
                        onShowMessage(AppErrorHandler.mapException(err, "share via WhatsApp").userSummary)
                    }
                }
            },
            onDownloadPdfWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                exportingBuilderPdfLabel = if (asInvoice) "Generating Tax Invoice PDF..." else "Generating Quotation PDF..."
                builderScope.launch {
                    val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                        context = context,
                        quotation = q,
                        businessProfile = businessProfile,
                        isInvoice = asInvoice,
                        onlyShowHeaderFooterOverride = onlyShowHeaderFooter,
                        fitToSinglePage = fitOnePage
                    )
                    exportingBuilderPdfLabel = null
                    res.onSuccess { export ->
                        onShowMessage("PDF saved to ${export.savedToDownloadsPath}")
                        PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                    }.onFailure { err ->
                        onShowMessage(AppErrorHandler.mapException(err, "export PDF").userSummary)
                    }
                }
            },
            onSendWhatsAppWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                exportingBuilderPdfLabel = "Preparing WhatsApp PDF..."
                builderScope.launch {
                    val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                        context = context,
                        quotation = q,
                        businessProfile = businessProfile,
                        isInvoice = asInvoice,
                        onlyShowHeaderFooterOverride = onlyShowHeaderFooter,
                        fitToSinglePage = fitOnePage
                    )
                    exportingBuilderPdfLabel = null
                    res.onSuccess { export ->
                        PdfAndWhatsAppHelper.sendQuotationToWhatsApp(context, q, businessProfile, export, isInvoice = asInvoice)
                    }.onFailure { err ->
                        onShowMessage(AppErrorHandler.mapException(err, "share via WhatsApp").userSummary)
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
    onSendWhatsApp: (Quotation, Boolean, Boolean) -> Unit,
    useDialogWindow: Boolean = false,
    onDownloadPdfWithPageMode: ((Quotation, Boolean, Boolean, Boolean) -> Unit)? = null,
    onSendWhatsAppWithPageMode: ((Quotation, Boolean, Boolean, Boolean) -> Unit)? = null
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
    val layoutMetrics = remember(quotation, businessProfile, showAsInvoice, onlyShowHeaderFooter) {
        PdfAndWhatsAppHelper.measureQuotationLayout(
            quotation = quotation,
            businessProfile = businessProfile,
            isInvoice = showAsInvoice,
            onlyShowHeaderFooterOverride = onlyShowHeaderFooter
        )
    }
    var fitToSinglePage by remember(quotation.id, showAsInvoice) { mutableStateOf(false) }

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
    val currencySymbol = CurrencyConfig.SYMBOL_INR
    val statusColors = LocalSemanticStatusColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceArgb = surfaceColor.toArgb()
    val surfaceIsLight = surfaceColor.luminance() > 0.5f

    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    BackHandler(enabled = !useDialogWindow, onBack = onDismiss)

    val previewScaffold: @Composable () -> Unit = {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("quotation_preview_screen"),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .displayCutoutPadding()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("preview_close_button")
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

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (businessProfile?.isMonthlyPremiumActive() == true) {
                                        PremiumIdentityBadge(
                                            label = "PREMIUM",
                                            compact = true,
                                            testTagValue = "preview_premium_badge"
                                        )
                                    }
                                    Text(
                                        text = when {
                                            layoutMetrics.exceedsSinglePage && fitToSinglePage -> "1 PAGE • CUSTOM"
                                            layoutMetrics.exceedsSinglePage -> "${layoutMetrics.standardPageCount} PAGES • A4"
                                            else -> "A4 READY"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.testTag("quotation_preview_page_format_label")
                                    )
                                }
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
                                            label = { Text("Tax Invoice (${quotation.invoiceNumber})", fontSize = 12.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                        FilterChip(
                                            selected = !showAsInvoice,
                                            onClick = { showAsInvoice = false },
                                            label = { Text("Quotation (${quotation.quoteNumber})", fontSize = 12.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                    if (hasHeaderOrFooter) {
                                        FilterChip(
                                            selected = onlyShowHeaderFooter,
                                            onClick = { onlyShowHeaderFooter = true },
                                            label = { Text("Only Header & Footer", fontSize = 12.sp) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("preview_only_header_footer_chip")
                                        )
                                        FilterChip(
                                            selected = !onlyShowHeaderFooter,
                                            onClick = { onlyShowHeaderFooter = false },
                                            label = { Text("Show Company Name", fontSize = 12.sp) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("preview_show_company_name_chip")
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quotation_preview_bottom_bar")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .imePadding()
                                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!isConverted && onConvertToInvoice != null) {
                                OutlinedButton(
                                    onClick = { onConvertToInvoice(quotation) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("modal_convert_to_invoice_button")
                                ) {
                                    Icon(
                                        Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Convert Quotation to Tax Invoice",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                            val pdfLabel = if (showAsInvoice) "Invoice PDF" else "Download PDF"
                            val whatsappLabel = "Send WhatsApp"

                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val availableWidth = maxWidth
                                val stackVertically = availableWidth < 290.dp || fontScale >= 1.35f

                                val pdfButton: @Composable (Modifier) -> Unit = { btnModifier ->
                                    Button(
                                        onClick = {
                                            val callback = onDownloadPdfWithPageMode
                                            if (callback != null) {
                                                callback(quotation, showAsInvoice, onlyShowHeaderFooter, fitToSinglePage)
                                            } else {
                                                onDownloadPdf(quotation, showAsInvoice, onlyShowHeaderFooter)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                        modifier = btnModifier
                                            .heightIn(min = 50.dp)
                                            .testTag("modal_download_pdf_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = pdfLabel,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 13.5.sp,
                                                lineHeight = 18.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = 0.1.sp
                                            ),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                val whatsappButton: @Composable (Modifier) -> Unit = { btnModifier ->
                                    Button(
                                        onClick = {
                                            val callback = onSendWhatsAppWithPageMode
                                            if (callback != null) {
                                                callback(quotation, showAsInvoice, onlyShowHeaderFooter, fitToSinglePage)
                                            } else {
                                                onSendWhatsApp(quotation, showAsInvoice, onlyShowHeaderFooter)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = statusColors.whatsappContainer,
                                            contentColor = statusColors.onWhatsappContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                        modifier = btnModifier
                                            .heightIn(min = 50.dp)
                                            .testTag("modal_send_whatsapp_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (stackVertically || availableWidth >= 375.dp) whatsappLabel else "WhatsApp",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 13.5.sp,
                                                lineHeight = 18.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = 0.1.sp
                                            ),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (stackVertically) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        whatsappButton(Modifier.fillMaxWidth())
                                        pdfButton(Modifier.fillMaxWidth())
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        pdfButton(Modifier.weight(1f))
                                        whatsappButton(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            // Center Mini A4 Quotation Sheet cleanly bounded between TopBar & BottomBar
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .displayCutoutPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 24.dp)
                    .testTag("quotation_preview_scroll_container"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (layoutMetrics.exceedsSinglePage) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (fitToSinglePage) 1.5.dp else 1.dp,
                            color = if (fitToSinglePage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .testTag("quotation_preview_exceeds_page_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (fitToSinglePage) {
                                    "1 Page (Custom Content Format)"
                                } else {
                                    "Exceeds 1 Page (${layoutMetrics.standardPageCount} Pages • Standard A4)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (fitToSinglePage) {
                                    "Page format is adjusted to fit all content onto 1 single continuous page (${PdfAndWhatsAppHelper.PDF_PAGE_WIDTH} × ${layoutMetrics.singlePageCustomHeight} pt)."
                                } else {
                                    "This document spans ${layoutMetrics.standardPageCount} pages. Select \"Make 1 Page\" to adjust the page format to fit all content on a single page."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = fitToSinglePage,
                                    onClick = { fitToSinglePage = !fitToSinglePage },
                                    label = {
                                        Text(
                                            text = "Make 1 Page (Custom Format)",
                                            fontSize = 12.sp,
                                            fontWeight = if (fitToSinglePage) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("quotation_preview_fit_one_page_toggle")
                                )
                                FilterChip(
                                    selected = !fitToSinglePage,
                                    onClick = { fitToSinglePage = false },
                                    label = {
                                        Text(
                                            text = "${layoutMetrics.standardPageCount} Pages (A4)",
                                            fontSize = 12.sp,
                                            fontWeight = if (!fitToSinglePage) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("quotation_preview_standard_pages_toggle")
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Ink200),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Custom Header Banner Image Strip — full-width edge-to-edge matching exported PDF
                        if (headerImg != null) {
                            val bannerAspect = (
                                headerImg.width.toFloat() / headerImg.height.toFloat().coerceAtLeast(1f)
                                ).coerceAtLeast(3f)
                            Image(
                                bitmap = headerImg,
                                contentDescription = "Custom Header Banner Image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(bannerAspect)
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .background(Ink950)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = businessProfile?.businessName?.ifBlank { "OFFICIAL COMMERCIAL DOCUMENT" }?.uppercase()
                                        ?: "OFFICIAL COMMERCIAL DOCUMENT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 1.2.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = if (showAsInvoice) "TAX INVOICE" else "QUOTATION",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = PureWhite.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    softWrap = false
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
                            // Business Logo & Details + Quotation Number/Date
                            if (!hideCompanyIdentity) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (logoImg != null) {
                                            Image(
                                                bitmap = logoImg,
                                                contentDescription = "Business Logo",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Ink950,
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = (businessProfile?.businessName?.take(4)?.ifBlank { "BQ" } ?: "BQ").uppercase(),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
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
                                                    fontSize = 13.sp,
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
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                    color = Ink600
                                                )
                                            }
                                            if (!businessProfile?.taxId.isNullOrBlank()) {
                                                Text(
                                                    text = "GSTIN: ${businessProfile?.taxId}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                    color = Ink500
                                                )
                                            }
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (showAsInvoice) "TAX INVOICE" else "QUOTATION",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                letterSpacing = 0.8.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink500
                                        )
                                        Text(
                                            text = docNumber,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Ink950
                                        )
                                        Text(
                                            text = dateStr,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            color = Ink500
                                        )
                                    }
                                }

                                HorizontalDivider(color = Ink100, thickness = 1.dp)
                            }

                            // Bill To Box
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Ink50,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = if (showAsInvoice) "INVOICE FOR" else "QUOTATION FOR",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                letterSpacing = 0.8.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink500
                                        )
                                        Text(
                                            text = quotation.customerName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 12.sp,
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
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                color = Ink600
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "TOTAL (INR)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = Ink500
                                        )
                                        Text(
                                            text = PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Ink950
                                        )
                                    }
                                }
                            }

                            // Items Table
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
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink500,
                                        modifier = Modifier.weight(0.52f)
                                    )
                                    Text(
                                        text = "QTY",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink500,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.20f)
                                    )
                                    Text(
                                        text = "AMOUNT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink500,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.28f)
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
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(0.52f).padding(end = 6.dp)) {
                                            Text(
                                                text = item.productName,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = Ink900
                                            )
                                            if (item.description.isNotBlank()) {
                                                Text(
                                                    text = item.description,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                                    color = Ink600
                                                )
                                            }
                                            Text(
                                                text = "${PdfAndWhatsAppHelper.formatCurrency(item.rate, currencySymbol)} / ${item.unit}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                                color = Ink500
                                            )
                                        }
                                        Text(
                                            text = "${PdfAndWhatsAppHelper.formatNumber(item.quantity)} ${item.unit}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                            color = Ink800,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.20f)
                                        )
                                        Text(
                                            text = PdfAndWhatsAppHelper.formatCurrency(item.amount, currencySymbol),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink950,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.28f)
                                        )
                                    }
                                }
                            }

                            // Totals & Notes / Bank Info Block
                            HorizontalDivider(color = Ink200, thickness = 1.dp)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Subtotal: ${PdfAndWhatsAppHelper.formatCurrency(quotation.subtotal, currencySymbol)}  ·  GST: ${PdfAndWhatsAppHelper.formatCurrency(quotation.taxAmount, currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                        color = Ink600,
                                        textAlign = TextAlign.End
                                    )
                                    if (quotation.discountAmount > 0.0) {
                                        Text(
                                            text = "Discount: -${PdfAndWhatsAppHelper.formatCurrency(quotation.discountAmount, currencySymbol)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                            color = Ink600
                                        )
                                    }
                                    Text(
                                        text = "Grand Total: ${PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol)}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Ink950
                                    )
                                }

                                if (quotation.notes.isNotBlank() || !businessProfile?.bankDetails.isNullOrBlank()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (quotation.notes.isNotBlank()) {
                                            Text(
                                                text = "Notes: ${quotation.notes}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                color = Ink600
                                            )
                                        }
                                        if (!businessProfile?.bankDetails.isNullOrBlank()) {
                                            Text(
                                                text = "Bank / Payment: ${businessProfile?.bankDetails}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                color = Ink600
                                            )
                                        }
                                    }
                                }
                            }

                            // Terms & Conditions Section
                            HorizontalDivider(color = Ink100, thickness = 1.dp)
                            val activeTerms = if (showAsInvoice && quotation.invoiceTerms.isNotEmpty()) {
                                quotation.invoiceTerms
                            } else {
                                quotation.selectedTerms
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (showAsInvoice) "INVOICE TERMS & CONDITIONS" else "TERMS & CONDITIONS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = Ink800
                                )
                                if (activeTerms.isEmpty()) {
                                    Text(
                                        text = "Standard commercial terms apply.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = Ink600
                                    )
                                } else {
                                    activeTerms.forEachIndexed { idx, rawClause ->
                                        val parsed = TermStyleHelper.parseStyledTerm(rawClause)
                                        Text(
                                            text = "${idx + 1}. ${parsed.text}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            color = resolveTermComposeColor(parsed.fontColor),
                                            fontWeight = resolveTermFontWeight(parsed.fontStyle),
                                            fontStyle = resolveTermFontStyle(parsed.fontStyle),
                                            fontFamily = resolveTermFontFamily(parsed.fontStyle)
                                        )
                                    }
                                }
                            }

                            // Salutation & Authorized Signature Section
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
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink900
                                    )
                                    Text(
                                        text = if (showAsInvoice) "We appreciate your prompt payment." else "We look forward to working with you.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                        color = Ink600
                                    )
                                    if (!hideCompanyIdentity) {
                                        Text(
                                            text = "Warm regards, $bizDisplayName",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                            color = Ink600
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    if (!hideCompanyIdentity) {
                                        Text(
                                            text = "For $bizDisplayName",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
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
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink600
                                    )
                                }
                            }
                        }

                        // Custom Footer Banner Image Strip — full-width edge-to-edge matching exported PDF
                        if (footerImg != null) {
                            val footerAspect = (
                                footerImg.width.toFloat() / footerImg.height.toFloat().coerceAtLeast(1f)
                                ).coerceAtLeast(4f)
                            Image(
                                bitmap = footerImg,
                                contentDescription = "Custom Footer Banner Image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(footerAspect)
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 32.dp)
                                    .background(Ink100)
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = businessProfile?.tagline?.ifBlank { "Thank you for your business" }
                                        ?: "Thank you for your business",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                    color = Ink600,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = businessProfile?.website?.ifBlank { businessProfile.email } ?: "",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                    color = Ink600,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (useDialogWindow) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogView = LocalView.current
            SideEffect {
                val window = (dialogView.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                    window.setDimAmount(0f)
                    window.setBackgroundDrawable(ColorDrawable(surfaceArgb))
                    @Suppress("DEPRECATION")
                    window.statusBarColor = surfaceArgb
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = surfaceArgb
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = surfaceIsLight
                    controller.isAppearanceLightNavigationBars = surfaceIsLight
                    ViewCompat.requestApplyInsets(window.decorView)
                }
            }
            previewScaffold()
        }
    } else {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            previewScaffold()
        }
    }
}
