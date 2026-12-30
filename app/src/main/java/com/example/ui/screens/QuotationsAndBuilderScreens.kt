package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import com.example.ads.AdsManager
import com.example.ads.isFreeForAds
import com.example.ads.rememberRewardedExportGate
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.Customer
import com.example.data.DocumentNumbering
import com.example.data.EntitlementSummary
import com.example.data.PaymentStatus
import com.example.data.Product
import com.example.data.QuotaPolicyHelper
import com.example.data.QuotaUsageStatus
import com.example.data.Quotation
import com.example.data.QuoteLineItem
import com.example.data.TermCondition
import com.example.data.TermStyleHelper
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyDateHelper
import com.example.data.WarrantyInvoiceResolver
import com.example.ui.components.ActionableErrorCard
import com.example.ui.components.AsyncExportProgressBanner
import com.example.ui.components.CompanyIdentityAvatar
import com.example.ui.components.BackToTopButton
import com.example.ui.components.DashboardPlanStatusStrip
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.DueDatePickerField
import com.example.ui.components.FieldErrorText
import com.example.ui.components.FilterOptionsBottomSheet
import com.example.ui.components.KeyboardSafeFormDialog
import com.example.ui.components.LeftEdgeBackSwipeBox
import com.example.ui.components.PremiumExpiredBadge
import com.example.ui.components.PremiumIdentityBadge
import com.example.ui.components.ProductPickerDialog
import com.example.ui.components.QuotationCustomerPickerDialog
import com.example.ui.components.RecordPaymentDialog
import com.example.ui.components.SelectableOptionRow
import com.example.ui.components.SkeletonCardList
import com.example.ui.components.CardExpandReveal
import com.example.ui.components.GlidingSegmentedTabs
import com.example.ui.components.GlidingTabItem
import com.example.ui.components.OriginAwareDropdownMenu
import com.example.ui.components.RollingCurrencyText
import com.example.ui.components.SkeletonHandoff
import com.example.ui.components.SquashSwitch
import com.example.ui.components.ThumbZoneSearchDock
import com.example.ui.components.UndoDeleteBanner
import com.example.ui.components.ValidationErrorBanner
import com.example.ui.components.bizQuoteOutlinedTextFieldColors
import com.example.ui.components.doneFieldKeyboardActions
import com.example.ui.components.doneFieldKeyboardOptions
import com.example.ui.components.elasticEndBounce
import com.example.ui.components.nextFieldKeyboardActions
import com.example.ui.components.nextFieldKeyboardOptions
import com.example.ui.components.rememberIsImeVisible
import com.example.ui.components.rememberUndoDeleteController
import com.example.ui.components.shakeOnError
import com.example.ui.components.staggeredListItem
import com.example.ui.components.successPulse
import com.example.ui.components.tiltOnTouch
import com.example.ui.components.touchFollowGlow
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppSpacing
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
import com.example.ui.theme.tabular
import com.example.util.AmountInWords
import com.example.util.AppErrorHandler
import com.example.util.DataBackupHelper
import com.example.util.FormValidators
import com.example.util.ImageBrandingHelper
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.ProductAnalytics
import com.example.util.QuotationCsvExporter
import com.example.util.UpiQr
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val dashboardDatePresets = listOf(
    "ALL" to "All dates",
    "THIS_MONTH" to "This month",
    "LAST_MONTH" to "Last month",
    "LAST_30_DAYS" to "Last 30 days",
    "THIS_FY" to "This financial year"
)

private val dashboardSortOptions = listOf(
    "NEWEST" to "Newest first",
    "HIGHEST" to "Highest amount"
)

/** Days covered by a date preset in local time, or null when all dates match. */
internal fun dashboardDateRange(preset: String, nowMillis: Long = System.currentTimeMillis()): LongRange? {
    val start = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = start.clone() as Calendar
    when (preset) {
        "THIS_MONTH", "LAST_MONTH" -> {
            start.set(Calendar.DAY_OF_MONTH, 1)
            if (preset == "LAST_MONTH") start.add(Calendar.MONTH, -1)
            end.timeInMillis = start.timeInMillis
            end.add(Calendar.MONTH, 1)
        }
        "LAST_30_DAYS" -> {
            start.add(Calendar.DAY_OF_YEAR, -29)
            end.add(Calendar.DAY_OF_YEAR, 1)
        }
        "THIS_FY" -> {
            start.set(Calendar.DAY_OF_MONTH, 1)
            if (start.get(Calendar.MONTH) < Calendar.APRIL) start.add(Calendar.YEAR, -1)
            start.set(Calendar.MONTH, Calendar.APRIL)
            end.timeInMillis = start.timeInMillis
            end.add(Calendar.YEAR, 1)
        }
        else -> return null
    }
    return start.timeInMillis until end.timeInMillis
}

// An invoice counts in the period of its invoice date, because that is the date on the tax document.
private fun Quotation.documentDateMillis(): Long {
    val invoiceMillis = if (isConvertedToInvoice()) FormValidators.parseFlexibleDateMillis(invoiceDate) else null
    return invoiceMillis ?: createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

private fun Quotation.customerFilterKey(): String =
    // "custom_client" is the stored placeholder of every quotation without a saved customer
    customerId.takeUnless { it.isBlank() || it == "custom_client" } ?: "name:${customerName.trim().lowercase()}"

private fun Quotation.matchesSearch(rawQuery: String): Boolean {
    val query = rawQuery.trim()
    if (query.isEmpty()) return true
    val phoneDigits = query.filter { it.isDigit() }
    val isPhoneQuery = phoneDigits.length >= 3 && query.all { it.isDigit() || it in "+-() " }
    return quoteNumber.contains(query, ignoreCase = true) ||
        invoiceNumber.contains(query, ignoreCase = true) ||
        customerName.contains(query, ignoreCase = true) || // also holds the company name
        customerPhone.contains(query, ignoreCase = true) ||
        (isPhoneQuery && customerPhone.filter { it.isDigit() }.contains(phoneDigits)) ||
        items.any { it.productName.contains(query, ignoreCase = true) }
}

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
    onOpenWarrantyPreview: ((WarrantyCertificate) -> Unit)? = null,
    customerFilterId: String? = null,
    onClearCustomerFilter: () -> Unit = {},
    onConvertToInvoiceWithDetails: ((
        quotation: Quotation,
        invoiceNumber: String,
        invoiceDate: String,
        invoiceTerms: List<String>,
        dueDate: String,
        onConverted: (Quotation) -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onRecordPayment: ((
        quotationId: String,
        amountReceived: Double,
        dueDate: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    quotationToConvert: Quotation? = null,
    onQuotationToConvertConsumed: () -> Unit = {},
    dashboardStats: com.example.data.DashboardStats? = null,
    quotationsPaginationState: com.example.data.PaginationUiState = com.example.data.PaginationUiState(),
    onLoadMoreQuotations: () -> Unit = {},
    onExportAllQuotations: ((onReady: (List<Quotation>) -> Unit, onError: (String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val statusColors = LocalSemanticStatusColors.current
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") }
    var selectedDatePreset by remember { mutableStateOf("ALL") }
    var selectedSort by remember { mutableStateOf("NEWEST") }
    var pickedCustomerKey by remember { mutableStateOf<String?>(null) }
    var showCustomerFilterDialog by remember { mutableStateOf(false) }
    var showFiltersSheet by remember { mutableStateOf(false) }
    val activeCustomerKey = customerFilterId?.ifBlank { null } ?: pickedCustomerKey
    val focusManager = LocalFocusManager.current
    var convertError by remember { mutableStateOf<String?>(null) }
    var quotationForPayment by remember { mutableStateOf<Quotation?>(null) }
    var paymentError by remember { mutableStateOf<String?>(null) }
    var quotationsToExport by remember { mutableStateOf<List<Quotation>>(emptyList()) }
    var previewQuotation by remember { mutableStateOf<Quotation?>(null) }
    var previewAsInvoice by remember { mutableStateOf(false) }
    var previewWarranty by remember { mutableStateOf<WarrantyCertificate?>(null) }
    var convertingQuotation by remember { mutableStateOf<Quotation?>(null) }
    val quotationUndoController = rememberUndoDeleteController<Quotation>(
        idOf = { it.id },
        labelOf = { q ->
            if (q.isConvertedToInvoice()) q.invoiceNumber.ifBlank { q.quoteNumber }
            else q.quoteNumber.ifBlank { q.customerName }
        },
        onCommitDelete = { onDeleteQuotation(it.id) }
    )
    var exportingPdfLabel by remember { mutableStateOf<String?>(null) }

    fun applyCustomerFilter(key: String?) {
        pickedCustomerKey = key
        if (customerFilterId != null) onClearCustomerFilter()
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val rows = quotationsToExport
        quotationsToExport = emptyList()
        if (uri != null) {
            if (rows.isEmpty()) {
                onShowMessage("The CSV export was interrupted. Export the list again.")
            } else {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        DataBackupHelper.writeBackupToDocumentUri(context, uri, QuotationCsvExporter.buildCsv(rows))
                    }.onSuccess {
                        onShowMessage("CSV saved with ${rows.size} ${if (rows.size == 1) "document" else "documents"}.")
                    }.onFailure { err ->
                        onShowMessage(AppErrorHandler.mapException(err, "export CSV").userSummary)
                    }
                }
            }
        }
    }

    fun exportCsv(rows: List<Quotation>) {
        quotationsToExport = rows
        try {
            csvLauncher.launch(QuotationCsvExporter.buildFileName())
        } catch (_: ActivityNotFoundException) {
            quotationsToExport = emptyList()
            onShowMessage("No app on this device can save the file.")
        }
    }

    fun callCustomer(phone: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone.trim(), null)))
        } catch (_: ActivityNotFoundException) {
            onShowMessage("No phone app found on this device.")
        }
    }

    val rewardedExportGate = rememberRewardedExportGate(
        entitlementSummary.isFreeForAds(businessProfile != null)
    )

    fun exportWarrantyAsyncInternal(
        warranty: WarrantyCertificate,
        shareToWhatsApp: Boolean,
        fitToSinglePage: Boolean = false,
        shareToOtherApps: Boolean = false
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
                    if (shareToOtherApps) {
                        PdfAndWhatsAppHelper.sharePdf(
                            context = context,
                            exportResult = export,
                            subject = "Warranty Certificate ${warranty.certificateNumber}",
                            email = warranty.customerEmail
                        )
                    } else {
                        onShowMessage("Warranty Certificate PDF saved to ${export.savedToDownloadsPath}")
                        PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                    }
                }
            }.onFailure { err ->
                val action = if (shareToWhatsApp) "share warranty via WhatsApp" else "export warranty PDF"
                onShowMessage(AppErrorHandler.mapException(err, action).userSummary)
            }
        }
    }

    fun exportWarrantyAsync(
        warranty: WarrantyCertificate,
        shareToWhatsApp: Boolean,
        fitToSinglePage: Boolean = false,
        shareToOtherApps: Boolean = false
    ) {
        rewardedExportGate {
            AdsManager.noteExternalIntent()
            exportWarrantyAsyncInternal(warranty, shareToWhatsApp, fitToSinglePage, shareToOtherApps)
        }
    }

    fun exportQuotationAsyncInternal(
        quotation: Quotation,
        isInvoice: Boolean,
        shareToWhatsApp: Boolean,
        onlyShowHeaderFooterOverride: Boolean? = null,
        fitToSinglePage: Boolean = false,
        shareToOtherApps: Boolean = false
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
                    if (shareToOtherApps) {
                        val docName = if (isInvoice) "Invoice ${quotation.invoiceNumber}" else "Quotation ${quotation.quoteNumber}"
                        val sender = businessProfile?.businessName?.trim().orEmpty()
                        PdfAndWhatsAppHelper.sharePdf(
                            context = context,
                            exportResult = export,
                            subject = if (sender.isBlank()) docName else "$docName from $sender",
                            email = quotation.customerEmail
                        )
                    } else {
                        onShowMessage("${if (isInvoice) "Invoice" else "Quotation"} PDF saved to ${export.savedToDownloadsPath}")
                        PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                    }
                }
            }.onFailure { err ->
                val action = if (shareToWhatsApp) "share via WhatsApp" else "export PDF"
                onShowMessage(AppErrorHandler.mapException(err, action).userSummary)
            }
        }
    }

    fun exportQuotationAsync(
        quotation: Quotation,
        isInvoice: Boolean,
        shareToWhatsApp: Boolean,
        onlyShowHeaderFooterOverride: Boolean? = null,
        fitToSinglePage: Boolean = false,
        shareToOtherApps: Boolean = false
    ) {
        rewardedExportGate {
            AdsManager.noteExternalIntent()
            exportQuotationAsyncInternal(
                quotation, isInvoice, shareToWhatsApp,
                onlyShowHeaderFooterOverride, fitToSinglePage, shareToOtherApps
            )
        }
    }

    val allQuotations = (quotationsState as? UiState.Success)?.data ?: emptyList()
    val statusCounts = remember(allQuotations, dashboardStats) {
        if (dashboardStats != null && dashboardStats.totalCount >= allQuotations.size) {
            dashboardStats.toStatusCountsMap()
        } else {
            val counts = mutableMapOf<String, Int>()
            counts["ALL"] = allQuotations.size
            allQuotations.forEach { q ->
                val eff = q.effectiveStatus()
                counts[eff] = (counts[eff] ?: 0) + 1
            }
            counts["UNPAID"] = allQuotations.count { it.isConvertedToInvoice() && it.balanceDue() > 0.0 }
            counts.toMap()
        }
    }

    // Filter pills matching Artboard 03 + Invoiced & 30-day Rejected support
    val statusFilters = listOf(
        "ALL" to strings.dashboard.filterAll,
        "DRAFT" to strings.dashboard.filterDraft,
        "SENT" to strings.dashboard.filterSent,
        "ACCEPTED" to strings.dashboard.filterApproved,
        "INVOICED" to strings.dashboard.filterInvoiced,
        "UNPAID" to strings.quote.unpaid,
        "REJECTED" to "Declined"
    )

    val handleStartNewQuotation = {
        onCreateNewQuotation()
    }

    val handleStartConvertToInvoice: (Quotation) -> Unit = { targetQuote ->
        convertError = null
        convertingQuotation = targetQuote
    }

    LaunchedEffect(quotationToConvert) {
        quotationToConvert?.let {
            handleStartConvertToInvoice(it)
            onQuotationToConvertConsumed()
        }
    }

    if (convertingQuotation != null) {
        val existingInvoiceNumbers = remember(allQuotations, convertingQuotation!!.id) {
            allQuotations
                .filter { it.invoiceNumber.isNotBlank() && it.id != convertingQuotation!!.id }
                .sortedByDescending { it.documentDateMillis() }
                .map { it.invoiceNumber }
        }
        ConvertToInvoiceWorkspaceScreen(
            quotation = convertingQuotation!!,
            invoiceTermsCatalog = terms.filter { it.isInvoiceTerm() },
            existingInvoiceNumbers = existingInvoiceNumbers,
            currencySymbol = businessProfile?.currencySymbol?.ifBlank { "₹" } ?: "₹",
            isBusy = isBusy,
            submitError = convertError,
            onQuickAddInvoiceTerm = onQuickAddTerm,
            onBack = { convertingQuotation = null },
            onConfirmConvert = { invNo, invDate, dueDate, selectedInvTerms, afterConvertMode ->
                val targetQuote = convertingQuotation!!
                convertError = null
                val handleConverted: (Quotation) -> Unit = { converted ->
                    if (convertingQuotation?.id == targetQuote.id) convertingQuotation = null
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
                if (onConvertToInvoiceWithDetails != null) {
                    onConvertToInvoiceWithDetails(
                        targetQuote,
                        invNo,
                        invDate,
                        selectedInvTerms,
                        dueDate,
                        handleConverted
                    ) { message -> convertError = message }
                } else {
                    onConvertToInvoice(targetQuote, invNo, invDate, selectedInvTerms, handleConverted)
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp)
            ) {
                Text(
                    text = if (homeDocumentMode == "WARRANTIES") strings.warranty.title else strings.dashboard.title,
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

        val loadedWarrantiesCount = (warrantiesState as? UiState.Success)?.data?.size ?: 0
        val warrantiesCount = maxOf(loadedWarrantiesCount, dashboardStats?.warrantiesCount ?: 0)
        GlidingSegmentedTabs(
            items = listOf(
                GlidingTabItem(
                    key = "QUOTATIONS",
                    label = if (allQuotations.isNotEmpty()) "${strings.dashboard.title} (${allQuotations.size})" else strings.dashboard.title,
                    testTag = "home_mode_quotations_tab"
                ),
                GlidingTabItem(
                    key = "WARRANTIES",
                    label = if (warrantiesCount > 0) "Warranties ($warrantiesCount)" else "Warranties",
                    testTag = "home_mode_warranties_tab"
                )
            ),
            selectedKey = if (homeDocumentMode == "WARRANTIES") "WARRANTIES" else "QUOTATIONS",
            onSelect = onChangeHomeDocumentMode,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )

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

        val filteredQuotations = remember(
            allQuotations,
            selectedStatusFilter,
            searchQuery,
            selectedDatePreset,
            activeCustomerKey,
            selectedSort,
            quotationUndoController.pendingId
        ) {
            val dateRange = dashboardDateRange(selectedDatePreset)
            val matching = allQuotations.filter { q ->
                val effStatus = q.effectiveStatus()
                val matchesStatus = when (selectedStatusFilter) {
                    "ALL" -> true
                    "APPROVED_OR_INVOICED" -> effStatus == "ACCEPTED" || effStatus == "INVOICED"
                    "UNPAID" -> q.isConvertedToInvoice() && q.balanceDue() > 0.0
                    else -> effStatus == selectedStatusFilter
                }
                q.id != quotationUndoController.pendingId &&
                    matchesStatus &&
                    (activeCustomerKey == null || q.customerFilterKey() == activeCustomerKey) &&
                    (dateRange == null || q.documentDateMillis() in dateRange) &&
                    q.matchesSearch(searchQuery)
            }
            if (selectedSort == "HIGHEST") matching.sortedByDescending { it.grandTotal } else matching
        }

        val showDataChrome = quotationsState !is UiState.Success || allQuotations.isNotEmpty()
        val profileConfigured = hasCustomBusinessName || !businessProfile?.logoBase64.isNullOrBlank()
        val hasAnyQuotation = allQuotations.isNotEmpty()
        val hasSharedOrProgressedQuote = allQuotations.any { it.effectiveStatus() != "DRAFT" }

        val quotesListState = rememberLazyListState()
        val activeFilterCount = listOf(
            selectedStatusFilter != "ALL",
            selectedDatePreset != "ALL",
            selectedSort != "NEWEST",
            activeCustomerKey != null
        ).count { it }

        var hasPlayedListEntrance by rememberSaveable { mutableStateOf(false) }
        val isInitialDashboardLoading = quotationsState is UiState.Loading
        LaunchedEffect(quotationsState) {
            if (quotationsState is UiState.Success && !hasPlayedListEntrance) {
                kotlinx.coroutines.delay(550L)
                hasPlayedListEntrance = true
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
        SkeletonHandoff(
            isLoading = isInitialDashboardLoading,
            modifier = Modifier.fillMaxSize(),
            skeleton = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    SkeletonCardList(
                        count = 3,
                        showActionBar = true,
                        testTagValue = "quotations_loading_skeleton"
                    )
                }
            }
        ) {
        LazyColumn(
            state = quotesListState,
            modifier = Modifier
                .fillMaxSize()
                .elasticEndBounce()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 180.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showQuickStartChecklist && quotationsState is UiState.Success) {
                item(key = "quick_start_checklist") {
                    QuickStartChecklistCard(
                        profileDone = profileConfigured,
                        missingProfileItems = businessProfile?.let { profile ->
                            listOfNotNull(
                                "GSTIN".takeIf { profile.taxId.isBlank() },
                                "address".takeIf { profile.address.isBlank() },
                                "phone".takeIf { profile.phone.isBlank() },
                                "bank details or UPI ID".takeIf { profile.bankDetails.isBlank() && profile.upiId.isBlank() },
                                "signature".takeIf { profile.signatureBase64.isBlank() }
                            )
                        }.orEmpty(),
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
                        val quotedDocuments = allQuotations.filter { it.effectiveStatus() !in setOf("DRAFT", "REJECTED") }
                        val totalValue = quotedDocuments.sumOf { it.grandTotal }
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
                        listOf(totalValue, invoicedCount, approvedOrInvoicedCount, rejectedCount, conversionPct, quotedDocuments.size)
                    }
                    val totalValue = kpiSummary[0] as Double
                    val invoicedCount = kpiSummary[1] as Int
                    val approvedOrInvoicedCount = kpiSummary[2] as Int
                    val rejectedCount = kpiSummary[3] as Int
                    val conversionPct = kpiSummary[4] as Int
                    val quotedCount = kpiSummary[5] as Int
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
                                    text = strings.dashboard.totalValue,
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
                                    text = "$quotedCount quotations · without drafts and $rejectedCount declined",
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
                                    text = if (isApprovedFilterActive) {
                                        "${strings.dashboard.approved} & ${strings.dashboard.filterInvoiced} · ${strings.common.filter}"
                                    } else {
                                        "${strings.dashboard.approved} & ${strings.dashboard.filterInvoiced}"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = if (isApprovedFilterActive) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$approvedOrInvoicedCount ${strings.nav.quotes}",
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

                    if (invoicedCount > 0) {
                        val unpaidInvoices = remember(allQuotations) {
                            allQuotations.filter { it.isConvertedToInvoice() && it.balanceDue() > 0.0 }
                        }
                        val overdueCount = unpaidInvoices.count { it.isOverdue() }
                        val isUnpaidFilterActive = selectedStatusFilter == "UNPAID"
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            onClick = { selectedStatusFilter = if (isUnpaidFilterActive) "ALL" else "UNPAID" },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isUnpaidFilterActive) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isUnpaidFilterActive) 1.5.dp else 1.dp,
                                color = if (isUnpaidFilterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tiltOnTouch(maxTiltDegrees = 4.5f)
                                .touchFollowGlow(glowColor = MaterialTheme.colorScheme.primary)
                                .testTag("kpi_outstanding_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isUnpaidFilterActive) "Outstanding on invoices · Filtered" else "Outstanding on invoices",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                RollingCurrencyText(
                                    amount = unpaidInvoices.sumOf { it.balanceDue() },
                                    currencySymbol = currencySymbol,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${unpaidInvoices.size} unpaid · $overdueCount overdue",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = if (overdueCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Active filter summary strip (search and full filter controls live in the thumb zone / bottom sheet)
                item(key = "dashboard_search_and_filters") {
                    if (activeFilterCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedStatusFilter != "ALL") {
                                val label = statusFilters.firstOrNull { it.first == selectedStatusFilter }?.second ?: selectedStatusFilter
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedStatusFilter = "ALL" },
                                    label = { Text(label) },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear status filter", modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            if (activeCustomerKey != null) {
                                val activeCustomerName = allQuotations
                                    .firstOrNull { it.customerFilterKey() == activeCustomerKey }
                                    ?.customerName ?: "Selected customer"
                                FilterChip(
                                    selected = true,
                                    onClick = { applyCustomerFilter(null) },
                                    label = {
                                        Text(
                                            text = activeCustomerName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 200.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear customer filter", modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("customer_filter_chip")
                                )
                            }
                            if (selectedDatePreset != "ALL") {
                                val label = dashboardDatePresets.firstOrNull { it.first == selectedDatePreset }?.second ?: selectedDatePreset
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedDatePreset = "ALL" },
                                    label = { Text(label) },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear date filter", modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            if (selectedSort != "NEWEST") {
                                val label = dashboardSortOptions.firstOrNull { it.first == selectedSort }?.second ?: selectedSort
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedSort = "NEWEST" },
                                    label = { Text(label) },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Reset sort", modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            when (quotationsState) {
                is UiState.Loading -> Unit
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
                        val hasActiveFilters = searchQuery.isNotBlank() || selectedStatusFilter != "ALL" ||
                            selectedDatePreset != "ALL" || activeCustomerKey != null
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
                                                Icons.Rounded.ReceiptLong,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = if (!isTrulyEmpty && hasActiveFilters) {
                                            strings.common.noResults
                                        } else {
                                            strings.dashboard.emptyTitle
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (!isTrulyEmpty && hasActiveFilters) {
                                            "No quotations match your current search and filters."
                                        } else {
                                            strings.dashboard.emptySubtitle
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
                                                selectedDatePreset = "ALL"
                                                applyCustomerFilter(null)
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
                                            Text("${strings.common.clear} ${strings.common.filter}")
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
                                                    Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(strings.dashboard.createFirstQuote)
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
                        itemsIndexed(filtered, key = { _, it -> it.id }) { index, quotation ->
                            val isConverted = quotation.isConvertedToInvoice()
                            Box(
                                modifier = Modifier.staggeredListItem(
                                    index = index,
                                    playAnimation = !hasPlayedListEntrance
                                )
                            ) {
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
                                onSharePdf = {
                                    exportQuotationAsync(
                                        quotation = quotation,
                                        isInvoice = isConverted,
                                        shareToWhatsApp = false,
                                        shareToOtherApps = true
                                    )
                                },
                                onCallCustomer = { callCustomer(quotation.customerPhone) },
                                onRecordPayment = if (isConverted && onRecordPayment != null) {
                                    {
                                        paymentError = null
                                        quotationForPayment = quotation
                                    }
                                } else {
                                    null
                                },
                                onSelectStatus = { newStatus ->
                                    // An expired quotation already counts as declined, but the owner can still record a real refusal.
                                    if (quotation.effectiveStatus() != "INVOICED" &&
                                        (quotation.isAutoExpired() || newStatus != quotation.effectiveStatus())
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpdateStatus(quotation.id, newStatus)
                                    }
                                },
                                onDelete = { quotationUndoController.scheduleDelete(quotation) }
                            )
                            }
                        }
                        if (quotationsPaginationState.hasMore || quotationsPaginationState.isLoadingMore || quotationsPaginationState.loadMoreError != null) {
                            item(key = "quotations_pagination_footer") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    quotationsPaginationState.loadMoreError?.let { errMsg ->
                                        Text(
                                            text = errMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    OutlinedButton(
                                        enabled = !quotationsPaginationState.isLoadingMore,
                                        onClick = onLoadMoreQuotations,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("load_more_quotations_button")
                                    ) {
                                        if (quotationsPaginationState.isLoadingMore) {
                                            Text("Loading older quotations...")
                                        } else {
                                            Text(
                                                if (quotationsPaginationState.loadMoreError != null) "Retry loading more"
                                                else "Load more quotations"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Bottom thumb-zone controls: Back-to-top pill + Search & Filters dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
        ) {
            UndoDeleteBanner(
                controller = quotationUndoController,
                testTagValue = "quotation_undo_delete_banner",
                modifier = Modifier.padding(bottom = AppSpacing.sm)
            )
            BackToTopButton(
                listState = quotesListState,
                testTagValue = "quotations_back_to_top_button",
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(start = 16.dp, bottom = 6.dp)
            )
            if (showDataChrome) {
                ThumbZoneSearchDock(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = strings.dashboard.searchPlaceholder,
                    searchInputTestTag = "search_quotations_input",
                    clearButtonTestTag = "clear_quotations_search_button",
                    focusManager = focusManager,
                    activeFilterCount = activeFilterCount,
                    onOpenFilters = { showFiltersSheet = true },
                    filterButtonTestTag = "quotations_open_filters_button",
                    filterContentDescription = "Filter quotations",
                    modifier = Modifier.padding(bottom = 78.dp)
                )
            }
        }
        }

        if (showFiltersSheet) {
            FilterOptionsBottomSheet(
                title = "Filter & Sort Quotations",
                onDismiss = { showFiltersSheet = false },
                onReset = if (activeFilterCount > 0) {
                    {
                        selectedStatusFilter = "ALL"
                        selectedDatePreset = "ALL"
                        selectedSort = "NEWEST"
                        applyCustomerFilter(null)
                    }
                } else null,
                testTagValue = "quotations_filter_sheet"
            ) {
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                statusFilters.forEach { (statusKey, statusLabel) ->
                    val count = statusCounts[statusKey] ?: 0
                    val label = if (allQuotations.isNotEmpty()) "$statusLabel ($count)" else statusLabel
                    SelectableOptionRow(
                        label = label,
                        selected = selectedStatusFilter == statusKey,
                        onClick = { selectedStatusFilter = statusKey },
                        testTagValue = "status_filter_$statusKey"
                    )
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Customer",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val activeCustomerName = activeCustomerKey?.let { key ->
                    allQuotations.firstOrNull { it.customerFilterKey() == key }?.customerName ?: "Selected customer"
                }
                SelectableOptionRow(
                    label = activeCustomerName ?: "All customers",
                    subtitle = if (activeCustomerKey != null) "Tap to change customer filter" else "Filter by a specific customer",
                    selected = activeCustomerKey != null,
                    onClick = {
                        showFiltersSheet = false
                        showCustomerFilterDialog = true
                    },
                    testTagValue = "customer_filter_button"
                )

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Date Range",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                dashboardDatePresets.forEach { (key, label) ->
                    SelectableOptionRow(
                        label = label,
                        selected = selectedDatePreset == key,
                        onClick = { selectedDatePreset = key },
                        testTagValue = "date_filter_button_$key"
                    )
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Sort Order",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                dashboardSortOptions.forEach { (key, label) ->
                    SelectableOptionRow(
                        label = label,
                        selected = selectedSort == key,
                        onClick = { selectedSort = key },
                        testTagValue = "sort_button_$key"
                    )
                }

                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    enabled = filteredQuotations.isNotEmpty(),
                    onClick = {
                        showFiltersSheet = false
                        val noFiltersActive = searchQuery.isBlank() &&
                            selectedStatusFilter == "ALL" &&
                            selectedDatePreset == "ALL" &&
                            activeCustomerKey == null
                        if (quotationsPaginationState.hasMore && noFiltersActive && onExportAllQuotations != null) {
                            onExportAllQuotations(
                                { allRows -> exportCsv(allRows) },
                                { err -> onShowMessage(err) }
                            )
                        } else {
                            exportCsv(filteredQuotations)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.dashboard.exportCsv)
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
            },
            onShare = { fitOnePage ->
                exportWarrantyAsync(
                    targetWarranty,
                    shareToWhatsApp = false,
                    fitToSinglePage = fitOnePage,
                    shareToOtherApps = true
                )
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
            },
            onShare = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                exportQuotationAsync(
                    quotation = q,
                    isInvoice = asInvoice,
                    shareToWhatsApp = false,
                    onlyShowHeaderFooterOverride = onlyShowHeaderFooter,
                    fitToSinglePage = fitOnePage,
                    shareToOtherApps = true
                )
            }
        )
    }

    quotationForPayment?.let { target ->
        RecordPaymentDialog(
            quotation = target,
            currencySymbol = businessProfile?.currencySymbol?.ifBlank { "₹" } ?: "₹",
            isBusy = isBusy,
            errorMessage = paymentError,
            onSave = { amountReceived, dueDate ->
                paymentError = null
                onRecordPayment?.invoke(
                    target.id,
                    amountReceived,
                    dueDate,
                    { if (quotationForPayment?.id == target.id) quotationForPayment = null },
                    { message -> paymentError = message }
                )
            },
            onDismiss = { quotationForPayment = null }
        )
    }

    if (showCustomerFilterDialog) {
        CustomerFilterDialog(
            customers = remember(allQuotations) {
                allQuotations
                    .distinctBy { it.customerFilterKey() }
                    .map { it.customerFilterKey() to it.customerName }
                    .sortedBy { it.second.lowercase() }
            },
            onSelect = { key ->
                applyCustomerFilter(key)
                showCustomerFilterDialog = false
            },
            onDismiss = { showCustomerFilterDialog = false }
        )
    }

}

@Composable
private fun DashboardOptionMenu(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    testTagValue: String
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selectedKey != options.first().first,
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp),
            label = { Text("${options.first { it.first == selectedKey }.second} ▾") },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTagValue)
        )
        OriginAwareDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            transformOrigin = TransformOrigin(0f, 0f)
        ) {
            options.forEach { (key, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = {
                        if (key == selectedKey) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(key)
                    },
                    modifier = Modifier.testTag("${testTagValue}_$key")
                )
            }
        }
    }
}

@Composable
private fun CustomerFilterDialog(
    customers: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val matches = customers.filter { it.second.contains(query.trim(), ignoreCase = true) }
    // shortcut: shows 50 rows because the dialog body is not lazy; the search reaches the rest
    val visibleMatches = matches.take(50)
    KeyboardSafeFormDialog(
        title = "Filter by Customer",
        subtitle = if (matches.size > visibleMatches.size) "Showing 50 of ${matches.size}. Search to find more." else null,
        onDismissRequest = onDismiss,
        testTagValue = "customer_filter_dialog",
        dismissButton = {},
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.common.cancel) }
        }
    ) {
        if (visibleMatches.isEmpty()) {
            Text(
                text = "No customer matches.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        visibleMatches.forEach { (key, name) ->
            SelectableOptionRow(
                label = name,
                selected = false,
                onClick = { onSelect(key) },
                testTagValue = "customer_filter_option_$key"
            )
        }
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.customers.searchPlaceholder) },
            singleLine = true,
            keyboardOptions = doneFieldKeyboardOptions(),
            keyboardActions = doneFieldKeyboardActions(focusManager),
            shape = RoundedCornerShape(12.dp),
            colors = bizQuoteOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("customer_filter_search_input")
        )
    }
}

// ============================================================================
// INLINE DISMISSIBLE QUICK START CHECKLIST (REPLACES BLOCKING ONBOARDING MODAL)
// ============================================================================
@Composable
private fun QuickStartChecklistCard(
    profileDone: Boolean,
    missingProfileItems: List<String>,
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
                        imageVector = Icons.Rounded.Close,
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
            if (missingProfileItems.isNotEmpty()) {
                Text(
                    text = "Missing on your PDF: ${missingProfileItems.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 34.dp)
                        .testTag("quick_start_missing_profile_items")
                )
            }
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
                imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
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
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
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
    onSharePdf: () -> Unit,
    onCallCustomer: () -> Unit,
    onRecordPayment: (() -> Unit)?,
    onSelectStatus: (String) -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalSemanticStatusColors.current
    val strings = LocalAppStrings.current
    val dateStr = remember(quotation.createdAt) {
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(
            quotation.createdAt?.toDate() ?: Date()
        )
    }
    val effectiveStatus = quotation.effectiveStatus()
    val isInvoiced = quotation.isConvertedToInvoice()
    val isExpired = quotation.isAutoExpired()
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
                            isExpired = isExpired,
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

                        if (isInvoiced) {
                            PaymentBadge(quotation)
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
                        isInvoiced -> "Converted to Invoice ${quotation.invoiceNumber}" +
                            if (quotation.invoiceDate.isNotBlank()) {
                                " on ${FormValidators.formatDisplayDate(quotation.invoiceDate)}"
                            } else {
                                ""
                            }
                        isExpired -> "Validity has ended"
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

                    if (isInvoiced && quotation.balanceDue() > 0.0) {
                        Text(
                            text = buildString {
                                append("${strings.quote.balanceDue} ${PdfAndWhatsAppHelper.formatCurrency(quotation.balanceDue(), currencySymbol)}")
                                if (quotation.dueDate.isNotBlank()) {
                                    append(" · Due ${FormValidators.formatDisplayDate(quotation.dueDate)}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = if (quotation.isOverdue()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("balance_due_${quotation.id}")
                        )
                    }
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
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More actions for ${quotation.quoteNumber}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        OriginAwareDropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false },
                            transformOrigin = TransformOrigin(1f, 0f)
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.quote.builderTitleEdit) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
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
                                        imageVector = Icons.Rounded.ContentCopy,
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
                            if (isInvoiced) {
                                DropdownMenuItem(
                                    text = { Text("View Tax Invoice") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onPreview()
                                    },
                                    modifier = Modifier.testTag("view_invoice_${quotation.id}")
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(if (isInvoiced) "Edit invoice details" else strings.dashboard.convertToInvoice)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ReceiptLong,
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
                            if (onRecordPayment != null) {
                                DropdownMenuItem(
                                    text = { Text(strings.quote.recordPayment) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Payments,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onRecordPayment()
                                    },
                                    modifier = Modifier.testTag("record_payment_${quotation.id}")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(strings.dashboard.sharePdf) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    onSharePdf()
                                },
                                modifier = Modifier.testTag("share_pdf_${quotation.id}")
                            )
                            if (quotation.customerPhone.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Call customer") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onCallCustomer()
                                    },
                                    modifier = Modifier.testTag("call_customer_${quotation.id}")
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.common.delete,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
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
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isInvoiced) "Invoice PDF" else strings.quote.downloadPdf,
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
                            imageVector = Icons.AutoMirrored.Rounded.Send,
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
private fun PaymentBadge(quotation: Quotation) {
    val statusColors = LocalSemanticStatusColors.current
    val strings = LocalAppStrings.current
    val paymentStatus = quotation.paymentStatus()
    val isOverdue = quotation.isOverdue()
    val (bg, fg, stroke) = when {
        isOverdue -> Triple(statusColors.dangerContainer, statusColors.onDangerContainer, statusColors.dangerBorder)
        paymentStatus == PaymentStatus.PAID -> Triple(statusColors.successContainer, statusColors.onSuccessContainer, statusColors.successBorder)
        else -> Triple(statusColors.neutralContainer, statusColors.onNeutralContainer, statusColors.neutralBorder)
    }
    val paymentLabel = when (paymentStatus) {
        PaymentStatus.PAID -> strings.quote.paid
        PaymentStatus.PARTIALLY_PAID -> strings.quote.partial
        PaymentStatus.UNPAID -> strings.quote.unpaid
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, stroke)
    ) {
        Text(
            text = paymentLabel + if (isOverdue) " · Overdue" else "",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            color = fg,
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .testTag("payment_badge_${quotation.id}")
        )
    }
}

@Composable
private fun StatusBadge(
    quotationId: String,
    status: String,
    isExpired: Boolean,
    onSelectStatus: (String) -> Unit
) {
    val statusColors = LocalSemanticStatusColors.current
    val strings = LocalAppStrings.current
    val isEditable = status != "INVOICED"
    var menuExpanded by remember { mutableStateOf(false) }

    val (bg, fg, stroke, displayLabel) = when (if (isExpired) "EXPIRED" else status) {
        "EXPIRED" -> Quadruple(statusColors.neutralContainer, statusColors.onNeutralContainer, statusColors.neutralBorder, strings.dashboard.expired)
        "ACCEPTED" -> Quadruple(statusColors.successContainer, statusColors.onSuccessContainer, statusColors.successBorder, strings.dashboard.approved)
        "INVOICED" -> Quadruple(statusColors.successContainer, statusColors.onSuccessContainer, statusColors.successBorder, strings.dashboard.filterInvoiced)
        "REJECTED", "DECLINED" -> Quadruple(statusColors.dangerContainer, statusColors.onDangerContainer, statusColors.dangerBorder, "Declined")
        "DRAFT" -> Quadruple(statusColors.neutralContainer, statusColors.onNeutralContainer, statusColors.neutralBorder, strings.dashboard.draft)
        else -> Quadruple(statusColors.infoContainer, statusColors.onInfoContainer, statusColors.infoBorder, strings.dashboard.sent)
    }

    val statusChoices = listOf(
        "DRAFT" to strings.dashboard.draft,
        "SENT" to strings.dashboard.sent,
        "ACCEPTED" to strings.dashboard.approved,
        "REJECTED" to "Declined"
    )

    Box {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    enabled = isEditable,
                    role = Role.Button,
                    onClick = { if (isEditable) menuExpanded = true }
                )
                .testTag("status_badge_$quotationId")
        ) {
            Surface(
                color = bg,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, stroke)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
        }

        OriginAwareDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            transformOrigin = TransformOrigin(0f, 0f)
        ) {
            statusChoices.forEach { (statusKey, statusLabel) ->
                val isCurrent = !isExpired &&
                    (status == statusKey || (statusKey == "REJECTED" && status == "DECLINED"))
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
                                Icons.Rounded.Check,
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
    existingInvoiceNumbers: List<String>,
    currencySymbol: String,
    isBusy: Boolean = false,
    submitError: String? = null,
    onQuickAddInvoiceTerm: (TermCondition) -> Unit,
    onBack: () -> Unit,
    onConfirmConvert: (
        invoiceNumber: String,
        invoiceDate: String,
        dueDate: String,
        invoiceTerms: List<String>,
        afterConvertMode: String
    ) -> Unit
) {
    BackHandler { onBack() }

    val isExistingInvoice = quotation.isConvertedToInvoice()
    val defaultInvNo = remember(quotation.invoiceNumber, existingInvoiceNumbers) {
        quotation.invoiceNumber.ifBlank {
            DocumentNumbering.next(existingInvoiceNumbers, "INV-", Calendar.getInstance().get(Calendar.YEAR))
        }
    }
    val todayFormatted = remember(quotation.invoiceDate) {
        quotation.invoiceDate.ifBlank {
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        }
    }

    // The default follows the invoice list until the user types a number.
    var typedInvoiceNumber by remember { mutableStateOf<String?>(null) }
    val invoiceNumber = typedInvoiceNumber ?: defaultInvNo
    val isDuplicateNumber = invoiceNumber.isNotBlank() &&
        DocumentNumbering.isDuplicate(invoiceNumber, existingInvoiceNumbers)
    var invoiceDate by remember { mutableStateOf(todayFormatted) }
    var dueDate by remember { mutableStateOf(quotation.dueDate) }
    var invoiceErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var invoiceErrorShakeTrigger by remember { mutableIntStateOf(0) }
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
                dueDate,
                selectedInvoiceTerms.toList(),
                mode
            )
        } else {
            invoiceErrorShakeTrigger += 1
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
    val strings = LocalAppStrings.current
    val invoiceFocusManager = LocalFocusManager.current

    LeftEdgeBackSwipeBox(onBack = onBack) {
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
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.common.back,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isExistingInvoice) "Edit Invoice Details" else strings.dashboard.convertToInvoice,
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
                shape = RoundedCornerShape(8.dp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .shakeOnError(invoiceErrorShakeTrigger)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "1. Invoice Number & Dates",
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
                                    typedInvoiceNumber = it
                                    invoiceErrors = invoiceErrors - "invoiceNumber"
                                },
                                label = { Text("Invoice Number *") },
                                isError = invoiceErrors.containsKey("invoiceNumber"),
                                singleLine = true,
                                keyboardOptions = nextFieldKeyboardOptions(),
                                keyboardActions = nextFieldKeyboardActions(invoiceFocusManager),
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
                                keyboardOptions = doneFieldKeyboardOptions(),
                                keyboardActions = doneFieldKeyboardActions(invoiceFocusManager),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("invoice_date_input")
                            )
                            FieldErrorText(invoiceErrors["invoiceDate"], testTagValue = "invoice_date_error")
                        }
                    }
                    if (isDuplicateNumber) {
                        FieldErrorText(
                            "Another invoice already uses this number. Use a different number unless this is intended.",
                            testTagValue = "invoice_number_duplicate_warning"
                        )
                    }
                    DueDatePickerField(dueDate = dueDate, onDueDateChange = { dueDate = it })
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
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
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
                        val libraryTexts = invoiceTermsCatalog.map { TermStyleHelper.plainClauseText(it).trim() }.toSet()
                        selectedInvoiceTerms
                            .filter { TermStyleHelper.parseStyledTerm(it).text !in libraryTexts }
                            .forEach { clause ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("unlisted_invoice_term")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = TermStyleHelper.parseStyledTerm(clause).text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Not in your library now, but it prints on this invoice.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(
                                            onClick = { selectedInvoiceTerms.remove(clause) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("remove_unlisted_invoice_term")
                                        ) {
                                            Text("Remove")
                                        }
                                    }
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
            ValidationErrorBanner(submitError, testTagValue = "convert_invoice_error")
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
                        text = when {
                            isBusy -> strings.common.loading
                            isExistingInvoice -> "${strings.common.save} →"
                            else -> "Generate Invoice →"
                        },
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
    onQuickAddCustomer: (Customer, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onQuickAddProduct: (Product, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onQuickAddTerm: (TermCondition) -> Unit,
    onSaveQuotation: (Quotation, afterSaveAction: (Quotation) -> Unit) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    existingQuotations: List<Quotation> = emptyList(),
    onSaveAndCreateInvoice: ((Quotation) -> Unit)? = null,
    isRetryOfFailedCreate: (Quotation) -> Boolean = { false }
) {
    val context = LocalContext.current
    val statusColors = LocalSemanticStatusColors.current
    val strings = LocalAppStrings.current
    val sourceQuote = initialQuotation ?: duplicateFromQuotation
    val isEditMode = initialQuotation != null
    val isDuplicateMode = !isEditMode && duplicateFromQuotation != null
    val isInvoiceEdit = initialQuotation?.isConvertedToInvoice() == true
    val builderKey = remember(initialQuotation?.id, duplicateFromQuotation?.id, preselectedCustomerId) {
        "${initialQuotation?.id.orEmpty()}_${duplicateFromQuotation?.id.orEmpty()}_${preselectedCustomerId.orEmpty()}"
    }

    val prefix = businessProfile?.quotePrefix?.ifBlank { "BQ-" } ?: "BQ-"
    val defaultQuoteNo = remember(existingQuotations, prefix) {
        DocumentNumbering.next(
            existingQuotations.map { it.quoteNumber },
            prefix,
            Calendar.getInstance().get(Calendar.YEAR)
        )
    }
    val todayFormatted = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
    }
    val defaultValidUntil = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 15) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    val initialQuoteNumber = initialQuotation?.quoteNumber?.ifBlank { defaultQuoteNo } ?: defaultQuoteNo
    val initialValidUntil = remember(builderKey, defaultValidUntil) {
        initialQuotation?.validUntil?.ifBlank { defaultValidUntil } ?: defaultValidUntil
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
            val storedCustomer = customers.firstOrNull { sourceQuote.customerId.isNotBlank() && it.id == sourceQuote.customerId }
                ?: customers.firstOrNull { it.name.equals(sourceQuote.customerName, ignoreCase = true) }
            if (storedCustomer != null) return storedCustomer
            if (sourceQuote.customerName.isNotBlank()) {
                return Customer(
                    id = sourceQuote.customerId,
                    name = sourceQuote.customerName,
                    phone = sourceQuote.customerPhone,
                    email = sourceQuote.customerEmail,
                    address = sourceQuote.customerAddress,
                    taxId = sourceQuote.customerTaxId
                )
            }
        }
        return null
    }

    val initialCustomerSnapshot = remember(builderKey) { resolveInitialCustomer() }
    val initialItemsSnapshot = remember(builderKey) { sourceQuote?.items.orEmpty() }

    // null until the user edits the number, so the default follows the list while it loads
    var editedQuoteNumber by remember(builderKey) { mutableStateOf<String?>(null) }
    var submittedQuoteNumber by remember(builderKey) { mutableStateOf<String?>(null) }
    val quoteNumber = editedQuoteNumber ?: initialQuoteNumber
    val isQuoteNumberTaken = remember(existingQuotations, quoteNumber, initialQuotation?.id) {
        quoteNumber.isNotBlank() && DocumentNumbering.isDuplicate(
            quoteNumber,
            existingQuotations.filter { it.id != initialQuotation?.id }.map { it.quoteNumber }
        )
    }
    val quoteNumberTakenMessage =
        "Number ${quoteNumber.trim()} is already used by another document. Enter a different number."
    var validUntil by remember(builderKey) { mutableStateOf(initialValidUntil) }

    // Step 1: Select Customer
    var selectedCustomer by remember(builderKey) { mutableStateOf<Customer?>(initialCustomerSnapshot) }
    var appliedPreselectedCustomerId by remember(builderKey) { mutableStateOf<String?>(null) }
    var showCustomerPickerDialog by remember { mutableStateOf(false) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(customers, preselectedCustomerId) {
        if (!preselectedCustomerId.isNullOrBlank() && appliedPreselectedCustomerId != preselectedCustomerId) {
            customers.firstOrNull { it.id == preselectedCustomerId }?.let { matched ->
                selectedCustomer = matched
                appliedPreselectedCustomerId = preselectedCustomerId
            }
        } else {
            val current = selectedCustomer
            if (current != null && customers.isNotEmpty()) {
                val refreshed = if (current.id.isNotBlank()) {
                    customers.firstOrNull { it.id == current.id }
                } else {
                    customers.firstOrNull {
                        it.name.equals(current.name, ignoreCase = true) &&
                            it.phone.equals(current.phone, ignoreCase = true)
                    }
                }
                if (refreshed != null && refreshed != current) {
                    selectedCustomer = refreshed
                }
            }
        }
    }

    // Step 2: Select Product, Qty, Unit & Rate (Standardized INR)
    val currencySymbol = CurrencyConfig.SYMBOL_INR
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var selectedCatalogProduct by remember { mutableStateOf<Product?>(null) }
    var showProductPickerDialog by remember { mutableStateOf(false) }
    var itemQtyText by remember { mutableStateOf("1") }
    var itemUnitText by remember { mutableStateOf("sq/ft") }
    var itemRateText by remember { mutableStateOf("") }
    var itemTaxText by remember { mutableStateOf("18") }
    var editingLineItemIndex by remember { mutableStateOf<Int?>(null) }
    var lineItemErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var quickAddError by remember { mutableStateOf<String?>(null) }
    var showOneOffItemDialog by remember { mutableStateOf(false) }
    val builderUnitOptions = listOf("sq/ft", "kg", "hrs", "pcs", "sq.m", "rft", "mtr", "box", "service", "project")

    fun applyProductToItemForm(product: Product) {
        selectedCatalogProduct = product
        itemUnitText = product.unit.ifBlank { "sq/ft" }
        itemRateText = PdfAndWhatsAppHelper.formatNumber(product.rate)
        itemTaxText = PdfAndWhatsAppHelper.formatNumber(product.taxPercent)
        lineItemErrors = emptyMap()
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
    // While this is not blank, the discount is a percentage of the live subtotal
    var discountPercentText by remember(builderKey) { mutableStateOf("") }
    val initialRoundToRupee = remember(builderKey) {
        sourceQuote != null && sourceQuote.roundOffAmount() != 0.0
    }
    var roundToRupee by remember(builderKey) { mutableStateOf(initialRoundToRupee) }
    var notes by remember(builderKey) { mutableStateOf(initialNotesText) }

    // Real-time financial calculations (BigDecimal 2-decimal HALF_UP precision in INR)
    val discountPercent = discountPercentText.trim().toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
    val effectiveDiscountText = if (discountPercentText.isBlank()) {
        discountText
    } else {
        val liveSubtotal = CurrencyConfig.computeQuotationTotals(lineItems).subtotal
        PdfAndWhatsAppHelper.formatNumber(
            CurrencyConfig.roundAmount(liveSubtotal * (discountPercent ?: 0.0) / 100.0)
        )
    }
    val computedTotals = CurrencyConfig.computeQuotationTotals(
        items = lineItems,
        rawDiscount = (effectiveDiscountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
        roundToRupee = roundToRupee
    )
    val subtotal = computedTotals.subtotal
    val taxTotal = computedTotals.taxAmount
    val discountAmount = computedTotals.discountAmount
    val grandTotal = computedTotals.grandTotal
    val roundOff = Quotation(
        subtotal = subtotal,
        taxAmount = taxTotal,
        discountAmount = discountAmount,
        grandTotal = grandTotal
    ).roundOffAmount()

    var createdQuotationForExport by remember { mutableStateOf<Quotation?>(null) }
    var quoteErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var quoteErrorShakeTrigger by remember { mutableIntStateOf(0) }
    var quoteSuccessPulseTrigger by remember { mutableIntStateOf(0) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showValidUntilDatePicker by remember { mutableStateOf(false) }
    var invoiceEditConfirmed by remember(builderKey) { mutableStateOf(!isInvoiceEdit) }

    val hasUnsavedChanges =
        quoteNumber.trim() != initialQuoteNumber.trim() ||
            validUntil.trim() != initialValidUntil.trim() ||
            selectedCustomer?.id != initialCustomerSnapshot?.id ||
            lineItems.toList() != initialItemsSnapshot ||
            effectiveDiscountText.trim() != initialDiscountText.trim() ||
            roundToRupee != initialRoundToRupee ||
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
            selectedCustomer != null,
            quoteNumber,
            validUntil,
            lineItems.size,
            effectiveDiscountText,
            subtotal,
            notes
        ).toMutableMap()
        if (discountPercentText.isNotBlank() && discountPercent == null) {
            validationErrors["discount"] = "Discount % must be a number between 0 and 100."
        }
        quoteErrors = validationErrors
        if (validationErrors.isNotEmpty()) {
            quoteErrorShakeTrigger += 1
            onShowMessage(validationErrors.values.first())
            return null
        }
        val cust = selectedCustomer ?: return null
        // Read the live copy, so a payment or conversion saved after this screen opened is not overwritten
        val storedQuotation = initialQuotation?.let { opened ->
            existingQuotations.firstOrNull { it.id == opened.id } ?: opened
        }
        val isStoredInvoice = storedQuotation?.isConvertedToInvoice() == true
        val resolvedStatus = when {
            isStoredInvoice -> "INVOICED"
            targetStatus == "DRAFT" -> "DRAFT"
            storedQuotation != null && storedQuotation.status !in listOf("", "DRAFT") -> storedQuotation.status
            else -> "SENT"
        }
        val storedTaxId = storedQuotation
            ?.takeIf { cust.id.isNotBlank() && cust.id == initialCustomerSnapshot?.id }
            ?.customerTaxId.orEmpty()
        // An issued invoice keeps the GSTIN that was entered at conversion
        val resolvedTaxId = if (isStoredInvoice) {
            storedTaxId.ifBlank { cust.taxId.trim() }
        } else {
            cust.taxId.trim().ifBlank { if (customers.any { it.id == cust.id }) "" else storedTaxId }
        }
        val resolvedCustomerName = if (cust.companyName.isNotBlank() && !cust.name.contains(" · ")) {
            "${cust.name} · ${cust.companyName}"
        } else {
            cust.name
        }
        // Keeps the number of the first save attempt, so a retry cannot create a second document
        editedQuoteNumber = quoteNumber
        val model = (storedQuotation ?: Quotation()).copy(
            quoteNumber = quoteNumber.trim(),
            customerId = cust.id,
            customerName = resolvedCustomerName,
            customerPhone = cust.phone,
            customerEmail = cust.email,
            customerAddress = cust.address,
            customerTaxId = resolvedTaxId,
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
            notes = notes.trim()
        )
        // Allowed: an unchanged number on an old document, and the retry of a create whose reply was lost
        if (isQuoteNumberTaken && model.quoteNumber != initialQuotation?.quoteNumber?.trim() && !isRetryOfFailedCreate(model)) {
            quoteErrors = mapOf("quoteNumber" to quoteNumberTakenMessage)
            quoteErrorShakeTrigger += 1
            onShowMessage(quoteNumberTakenMessage)
            return null
        }
        submittedQuoteNumber = model.quoteNumber
        return model
    }

    val builderScope = rememberCoroutineScope()
    val builderHaptic = LocalHapticFeedback.current
    var exportingBuilderPdfLabel by remember { mutableStateOf<String?>(null) }
    val isImeVisible = rememberIsImeVisible()

    val builderRewardedGate = rememberRewardedExportGate(
        entitlementSummary.isFreeForAds(businessProfile != null)
    )

    fun saveAndExportInternal(
        progressLabel: String,
        failedAction: String,
        onExported: (Quotation, PdfAndWhatsAppHelper.PdfExportResult) -> Unit
    ) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        val draft = buildQuotationModel("PRIMARY") ?: return
        onSaveQuotation(draft) { saved ->
            exportingBuilderPdfLabel = progressLabel
            builderScope.launch {
                val res = PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                    context = context,
                    quotation = saved,
                    businessProfile = businessProfile,
                    isInvoice = saved.isConvertedToInvoice()
                )
                exportingBuilderPdfLabel = null
                res.onSuccess { export ->
                    onExported(saved, export)
                }.onFailure { err ->
                    onShowMessage(AppErrorHandler.mapException(err, failedAction).userSummary)
                }
                onBack()
            }
        }
    }

    fun saveAndExport(
        progressLabel: String,
        failedAction: String,
        onExported: (Quotation, PdfAndWhatsAppHelper.PdfExportResult) -> Unit
    ) {
        builderRewardedGate {
            AdsManager.noteExternalIntent()
            saveAndExportInternal(progressLabel, failedAction, onExported)
        }
    }

    LeftEdgeBackSwipeBox(onBack = { requestNavigateBack() }) {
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
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.common.back,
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
                                isInvoiceEdit -> "Edit Invoice"
                                isEditMode -> strings.quote.builderTitleEdit
                                isDuplicateMode -> "Duplicate Quotation"
                                else -> strings.quote.builderTitleNew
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
                        isDuplicateMode -> strings.common.copy
                        else -> strings.dashboard.draft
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
                        shape = RoundedCornerShape(8.dp),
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

                    // Mobile-safe single-tap customer selector opening searchable picker dialog
                    Surface(
                        onClick = { showCustomerPickerDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (quoteErrors.containsKey("customer")) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("select_customer_dropdown")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = selectedCustomer?.name?.ifBlank { null }
                                        ?: strings.quote.selectCustomer,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subLine = selectedCustomer?.let { c ->
                                    listOfNotNull(
                                        c.companyName.takeIf { it.isNotBlank() },
                                        c.phone.takeIf { it.isNotBlank() },
                                        c.email.takeIf { it.isNotBlank() }
                                    ).joinToString(" · ").ifBlank { strings.quote.changeCustomer }
                                } ?: if (customers.isEmpty()) {
                                    "No customers yet — tap to add one"
                                } else {
                                    "Select from ${customers.size} customers"
                                }
                                Text(
                                    text = subLine,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (customers.size > 1) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = "${customers.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Text(
                                text = "▾",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (showCustomerPickerDialog) {
                        QuotationCustomerPickerDialog(
                            customers = customers,
                            selectedCustomer = selectedCustomer,
                            onSelectCustomer = { cust ->
                                selectedCustomer = cust
                                quoteErrors = quoteErrors - "customer"
                                showCustomerPickerDialog = false
                            },
                            onAddNewCustomer = {
                                showAddCustomerDialog = true
                            },
                            onDismiss = { showCustomerPickerDialog = false }
                        )
                    }

                    FieldErrorText(quoteErrors["customer"], testTagValue = "quote_customer_error")

                    // Quote # & Valid Until Compact Row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = quoteNumber,
                                onValueChange = {
                                    editedQuoteNumber = it
                                    quoteErrors = quoteErrors - "quoteNumber"
                                },
                                label = { Text("${strings.quote.quoteNumber} *") },
                                isError = quoteErrors.containsKey("quoteNumber"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quote_number_input")
                            )
                            FieldErrorText(
                                quoteErrors["quoteNumber"] ?: quoteNumberTakenMessage.takeIf {
                                    isQuoteNumberTaken && quoteNumber.trim() != submittedQuoteNumber &&
                                        !isBusy && exportingBuilderPdfLabel == null
                                },
                                testTagValue = "quote_number_error"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = validUntil,
                                onValueChange = {
                                    validUntil = it
                                    quoteErrors = quoteErrors - "validUntil"
                                },
                                label = { Text(strings.quote.validUntil) },
                                isError = quoteErrors.containsKey("validUntil"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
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
                                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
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
                        Surface(
                            onClick = { showValidUntilDatePicker = true },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("validity_date_picker_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.DateRange,
                                    contentDescription = "Pick validity date",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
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
                            Surface(
                                onClick = { showProductPickerDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (lineItemErrors.containsKey("productName")) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("select_product_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Select Product / Service",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = selectedCatalogProduct?.name ?: strings.quote.pickProduct,
                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "▾",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { showOneOffItemDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("one_off_item_button")
                            ) {
                                Text(
                                    text = strings.quote.addCustomItem,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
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
                                        label = { Text("${strings.quote.qty} *") },
                                        isError = lineItemErrors.containsKey("quantity"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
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
                                        shape = RoundedCornerShape(12.dp),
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
                                        label = { Text("${strings.quote.rate} ($currencySymbol) *") },
                                        isError = lineItemErrors.containsKey("rate"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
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
                                        label = { Text(strings.quote.taxPercent) },
                                        isError = lineItemErrors.containsKey("taxPercent"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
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
                                        Text(strings.common.cancel, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (editingLineItemIndex == null && lineItems.size >= FormValidators.MAX_LINE_ITEMS) {
                                            val limitMessage = "A document can have up to ${FormValidators.MAX_LINE_ITEMS} items. Remove an item before you add a new one."
                                            quoteErrors = quoteErrors + ("items" to limitMessage)
                                            onShowMessage(limitMessage)
                                            return@Button
                                        }
                                        val prod = selectedCatalogProduct
                                        if (prod == null) {
                                            lineItemErrors = mapOf("productName" to "Please select a product from the list, tap '+ New Product', or add a one-off item.")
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
                                        text = if (editingLineItemIndex != null) strings.common.update else "+ ${strings.quote.addItem}",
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
                                                // Use the line's own data, so an edit cannot pull in changed catalogue text
                                                applyProductToItemForm(
                                                    Product(
                                                        id = item.productId.ifBlank {
                                                            products.firstOrNull {
                                                                it.name.equals(item.productName, ignoreCase = true)
                                                            }?.id.orEmpty()
                                                        },
                                                        name = item.productName,
                                                        description = item.description,
                                                        unit = item.unit,
                                                        rate = item.rate,
                                                        taxPercent = item.taxPercent
                                                    )
                                                )
                                                itemQtyText = PdfAndWhatsAppHelper.formatQuantity(item.quantity)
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
                                                    text = strings.common.edit,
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
                                                quoteErrors = quoteErrors - "items"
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
                                                text = "${strings.quote.qty} (${item.unit})",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = PdfAndWhatsAppHelper.formatQuantity(item.quantity),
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
                                                text = "${strings.quote.rate} ($currencySymbol)",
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
                                                text = strings.quote.amount,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = PdfAndWhatsAppHelper.formatCurrency(
                                                    CurrencyConfig.computeLineBaseAmount(item.quantity, item.rate),
                                                    currencySymbol
                                                ),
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
                            text = "3. ${strings.quote.terms}",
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
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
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

                    val libraryClauses = activeTermsList.map { TermStyleHelper.plainClauseText(it) }
                    val unlistedClauses = activeSelectedList.filter {
                        TermStyleHelper.parseStyledTerm(it).text !in libraryClauses
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                            .testTag("builder_terms_scroll_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        unlistedClauses.forEachIndexed { index, rawClause ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("unlisted_term_$index")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = TermStyleHelper.parseStyledTerm(rawClause).text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Not in your saved terms. It still prints on this document.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { activeSelectedList.remove(rawClause) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("remove_unlisted_term_$index")
                                    ) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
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
                                    discountText = "0"
                                    discountPercentText = if (pct == 0) "" else pct.toString()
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
                        OutlinedTextField(
                            value = effectiveDiscountText,
                            onValueChange = {
                                discountText = it
                                discountPercentText = ""
                                quoteErrors = quoteErrors - "discount"
                            },
                            label = { Text("${strings.quote.discount} ($currencySymbol)") },
                            isError = quoteErrors.containsKey("discount"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quote_discount_input")
                        )
                        OutlinedTextField(
                            value = discountPercentText,
                            onValueChange = {
                                discountText = "0"
                                discountPercentText = it
                                quoteErrors = quoteErrors - "discount"
                            },
                            label = { Text("${strings.quote.discount} %") },
                            isError = quoteErrors.containsKey("discount"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quote_discount_percent_input")
                        )
                    }
                    FieldErrorText(quoteErrors["discount"], testTagValue = "quote_discount_error")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("round_off_switch"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.quote.roundToRupee,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { roundToRupee = !roundToRupee }
                        )
                        SquashSwitch(
                            checked = roundToRupee,
                            onCheckedChange = { roundToRupee = it }
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            notes = it
                            quoteErrors = quoteErrors - "notes"
                        },
                        label = { Text(strings.quote.notes) },
                        isError = quoteErrors.containsKey("notes"),
                        minLines = 1,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quote_notes_input")
                    )
                    FieldErrorText(quoteErrors["notes"], testTagValue = "quote_notes_error")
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
                        append("${strings.quote.subtotal} ${PdfAndWhatsAppHelper.formatCurrency(subtotal, currencySymbol)}")
                        if (discountAmount > 0.0) {
                            append(" · ${strings.quote.discount} -${PdfAndWhatsAppHelper.formatCurrency(discountAmount, currencySymbol)}")
                        }
                        append(" · ${strings.quote.tax} ${PdfAndWhatsAppHelper.formatCurrency(taxTotal, currencySymbol)}")
                        if (roundOff != 0.0) {
                            val sign = if (roundOff < 0.0) "-" else "+"
                            append(" · Round off $sign${PdfAndWhatsAppHelper.formatCurrency(kotlin.math.abs(roundOff), currencySymbol)}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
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
                        text = strings.quote.grandTotal,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    RollingCurrencyText(
                        amount = grandTotal,
                        currencySymbol = currencySymbol,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        durationMs = 320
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
                            quoteSuccessPulseTrigger += 1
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
                        .shakeOnError(quoteErrorShakeTrigger)
                        .successPulse(
                            trigger = quoteSuccessPulseTrigger,
                            pulseColor = MaterialTheme.colorScheme.primary
                        )
                        .testTag("create_quotation_submit_button")
                ) {
                    Text(
                        text = when {
                            isBusy -> strings.common.loading
                            isInvoiceEdit -> "Update Invoice →"
                            isEditMode -> "${strings.common.update} →"
                            else -> strings.quote.saveQuote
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
                if (!isInvoiceEdit) {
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
                            text = strings.quote.saveDraft,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        saveAndExport(
                            progressLabel = if (isInvoiceEdit) "Generating Tax Invoice PDF..." else "Generating Quotation PDF...",
                            failedAction = "export PDF"
                        ) { _, export ->
                            onShowMessage("PDF saved to ${export.savedToDownloadsPath}")
                            PdfAndWhatsAppHelper.openOrSharePdf(context, export)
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
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = strings.quote.downloadPdf,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        saveAndExport("Preparing WhatsApp PDF...", "share via WhatsApp") { saved, export ->
                            PdfAndWhatsAppHelper.sendQuotationToWhatsApp(
                                context,
                                saved,
                                businessProfile,
                                export,
                                isInvoice = saved.isConvertedToInvoice()
                            )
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
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "WhatsApp",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isImeVisible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            saveAndExport("Preparing PDF to share...", "share PDF") { saved, export ->
                                PdfAndWhatsAppHelper.sharePdf(
                                    context = context,
                                    exportResult = export,
                                    subject = if (saved.isConvertedToInvoice()) {
                                        "Tax Invoice ${saved.invoiceNumber.ifBlank { saved.quoteNumber }}"
                                    } else {
                                        "Quotation ${saved.quoteNumber}"
                                    },
                                    email = saved.customerEmail
                                )
                            }
                        },
                        enabled = secondaryEnabled,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("create_and_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = strings.quote.shareOtherApps,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onSaveAndCreateInvoice != null && !isInvoiceEdit) {
                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                val draft = buildQuotationModel("PRIMARY") ?: return@OutlinedButton
                                onSaveQuotation(draft) { saved -> onSaveAndCreateInvoice(saved) }
                            },
                            enabled = secondaryEnabled,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                                .testTag("save_and_create_invoice_button")
                        ) {
                            Text(
                                text = "Save & Create Invoice",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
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

    if (showAddCustomerDialog) {
        CustomerEditorDialog(
            initial = Customer(),
            isSubmitting = isBusy,
            saveError = quickAddError,
            onDismiss = {
                showAddCustomerDialog = false
                quickAddError = null
            },
            onSave = { newCust ->
                quickAddError = null
                onQuickAddCustomer(
                    newCust,
                    {
                        selectedCustomer = newCust
                        showAddCustomerDialog = false
                    },
                    { message -> quickAddError = message }
                )
            }
        )
    }

    if (showAddProductDialog) {
        ProductEditorDialog(
            initial = Product(unit = "sq/ft"),
            currencySymbol = currencySymbol,
            isSubmitting = isBusy,
            saveError = quickAddError,
            onDismiss = {
                showAddProductDialog = false
                quickAddError = null
            },
            onSave = { newProd ->
                quickAddError = null
                onQuickAddProduct(
                    newProd,
                    {
                        applyProductToItemForm(newProd)
                        showAddProductDialog = false
                    },
                    { message -> quickAddError = message }
                )
            }
        )
    }

    if (showOneOffItemDialog) {
        ProductEditorDialog(
            initial = Product(unit = "service"),
            currencySymbol = currencySymbol,
            title = "One-off item or charge",
            confirmText = "Use Item",
            onDismiss = { showOneOffItemDialog = false },
            onSave = { oneOff ->
                applyProductToItemForm(oneOff.copy(id = "custom"))
                itemQtyText = "1"
                showOneOffItemDialog = false
            }
        )
    }

    if (showProductPickerDialog) {
        ProductPickerDialog(
            products = products,
            selectedProductId = selectedCatalogProduct?.id,
            currencySymbol = currencySymbol,
            onSelectProduct = { prod ->
                applyProductToItemForm(prod)
                showProductPickerDialog = false
            },
            onAddNewProduct = { showAddProductDialog = true },
            onDismiss = { showProductPickerDialog = false }
        )
    }

    if (showValidUntilDatePicker) {
        // A typed year such as 31/12/26 is outside the picker range and would crash it
        val initialIso = FormValidators.parseFlexibleDateMillis(validUntil)
            ?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it)) }
            ?.takeIf { it.take(4).toInt() in DatePickerDefaults.YearRange }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialIso?.let { WarrantyDateHelper.isoToUtcMillis(it) }
        )
        DatePickerDialog(
            onDismissRequest = { showValidUntilDatePicker = false },
            shape = RoundedCornerShape(20.dp),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            validUntil = WarrantyDateHelper.utcMillisToIso(millis)
                            quoteErrors = quoteErrors - "validUntil"
                        }
                        showValidUntilDatePicker = false
                    }
                ) { Text(strings.common.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showValidUntilDatePicker = false }) { Text(strings.common.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (createdQuotationForExport != null) {
        QuotationDetailPreviewDialog(
            quotation = createdQuotationForExport!!,
            businessProfile = businessProfile,
            initialShowAsInvoice = createdQuotationForExport!!.isConvertedToInvoice(),
            onDismiss = {
                createdQuotationForExport = null
                onBack()
            },
            onConvertToInvoice = onSaveAndCreateInvoice,
            onDownloadPdf = { q, asInvoice, onlyShowHeaderFooter ->
                builderRewardedGate { AdsManager.noteExternalIntent()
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
                }
            },
            onSendWhatsApp = { q, asInvoice, onlyShowHeaderFooter ->
                builderRewardedGate { AdsManager.noteExternalIntent()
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
                }
            },
            onDownloadPdfWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                builderRewardedGate { AdsManager.noteExternalIntent()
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
                }
            },
            onSendWhatsAppWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                builderRewardedGate { AdsManager.noteExternalIntent()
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
            },
            onShare = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                builderRewardedGate { AdsManager.noteExternalIntent()
                exportingBuilderPdfLabel = "Preparing PDF to share..."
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
                        PdfAndWhatsAppHelper.sharePdf(
                            context = context,
                            exportResult = export,
                            subject = if (asInvoice) {
                                "Tax Invoice ${q.invoiceNumber.ifBlank { q.quoteNumber }}"
                            } else {
                                "Quotation ${q.quoteNumber}"
                            },
                            email = q.customerEmail
                        )
                    }.onFailure { err ->
                        onShowMessage(AppErrorHandler.mapException(err, "share PDF").userSummary)
                    }
                }
                }
            }
        )
    }

    if (!invoiceEditConfirmed) {
        DestructiveConfirmationDialog(
            title = "Edit issued invoice?",
            message = "This invoice is already issued. Your changes replace the saved invoice, and the total is calculated again with GST after the discount. Your customer can have an earlier copy.",
            affectedItemLabel = initialQuotation?.let { it.invoiceNumber.ifBlank { it.quoteNumber } },
            confirmButtonText = "Edit Invoice",
            cancelButtonText = "Go Back",
            isDestructive = false,
            onConfirm = { invoiceEditConfirmed = true },
            onDismiss = onBack
        )
    }

    if (showDiscardDialog) {
        DestructiveConfirmationDialog(
            title = strings.validation.unsavedChangesTitle,
            message = strings.validation.unsavedChangesMessage,
            affectedItemLabel = quoteNumber.trim().ifBlank { null },
            confirmButtonText = strings.validation.discard,
            cancelButtonText = strings.validation.keepEditing,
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
    onSendWhatsAppWithPageMode: ((Quotation, Boolean, Boolean, Boolean) -> Unit)? = null,
    onShare: ((Quotation, Boolean, Boolean, Boolean) -> Unit)? = null
) {
    val isConverted = quotation.isConvertedToInvoice()
    val strings = LocalAppStrings.current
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

    var onlyShowHeaderFooter by remember(businessProfile?.onlyShowHeaderFooter, headerImg != null) {
        mutableStateOf(businessProfile?.onlyShowHeaderFooter ?: true)
    }
    val hideCompanyIdentity = headerImg != null &&
        businessProfile?.shouldHideCompanyIdentityBlock(onlyShowHeaderFooter) == true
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
        quotation.invoiceNumber.ifBlank { "INV-${quotation.quoteNumber.removePrefix("QT-")}" }
    } else {
        quotation.quoteNumber
    }
    val dateStr = remember(quotation.createdAt, quotation.invoiceDate, showAsInvoice) {
        if (showAsInvoice && quotation.invoiceDate.isNotBlank()) {
            FormValidators.formatDisplayDate(quotation.invoiceDate)
        } else {
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(
                quotation.createdAt?.toDate() ?: Date()
            )
        }
    }
    val currencySymbol = CurrencyConfig.SYMBOL_INR
    val bizName = businessProfile?.businessName?.ifBlank { "BizQuote Studio" } ?: "BizQuote Studio"
    val accentColor = Color(PdfAndWhatsAppHelper.accentColorOf(businessProfile))
    val hasTax = quotation.items.any { it.taxPercent > 0.0 }
    val upiId = businessProfile?.upiId.orEmpty().trim()
    val upiQrImage = remember(upiId, businessProfile?.businessName, quotation, showAsInvoice) {
        val balance = if (showAsInvoice) quotation.balanceDue() else null
        if (upiId.isEmpty() || !FormValidators.validateUpiId(upiId).isValid || (balance != null && balance <= 0.0)) {
            null
        } else {
            val note = if (showAsInvoice) {
                "Invoice ${quotation.invoiceNumber.ifBlank { quotation.quoteNumber }}"
            } else {
                "Quotation ${quotation.quoteNumber}"
            }
            UpiQr.bitmap(UpiQr.uri(upiId, businessProfile?.businessName.orEmpty(), balance, note), 360)?.asImageBitmap()
        }
    }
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
                                                Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = strings.common.close,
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
                            if (isConverted || headerImg != null) {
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
                                            shape = RoundedCornerShape(10.dp),
                                            label = { Text("${strings.quote.invoiceView} (${quotation.invoiceNumber})", fontSize = 12.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                        FilterChip(
                                            selected = !showAsInvoice,
                                            onClick = { showAsInvoice = false },
                                            shape = RoundedCornerShape(10.dp),
                                            label = { Text("${strings.quote.quoteView} (${quotation.quoteNumber})", fontSize = 12.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                    if (headerImg != null) {
                                        FilterChip(
                                            selected = onlyShowHeaderFooter,
                                            onClick = { onlyShowHeaderFooter = true },
                                            shape = RoundedCornerShape(10.dp),
                                            label = { Text("Only Header & Footer", fontSize = 12.sp) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("preview_only_header_footer_chip")
                                        )
                                        FilterChip(
                                            selected = !onlyShowHeaderFooter,
                                            onClick = { onlyShowHeaderFooter = false },
                                            shape = RoundedCornerShape(10.dp),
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
                                        Icons.Rounded.ReceiptLong,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = strings.dashboard.convertToInvoice,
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
                            val pdfLabel = if (showAsInvoice) "Invoice PDF" else strings.quote.downloadPdf
                            val whatsappLabel = strings.quote.shareWhatsApp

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
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (onShare != null && !stackVertically && availableWidth < 345.dp) "PDF" else pdfLabel,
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
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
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

                                val pdfAndShare: @Composable (Modifier) -> Unit = { pdfModifier ->
                                    pdfButton(pdfModifier)
                                    if (onShare != null) {
                                        OutlinedButton(
                                            onClick = { onShare(quotation, showAsInvoice, onlyShowHeaderFooter, fitToSinglePage) },
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            contentPadding = PaddingValues(0.dp),
                                            modifier = Modifier
                                                .size(50.dp)
                                                .testTag("modal_share_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = strings.dashboard.sharePdf,
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                if (stackVertically) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        whatsappButton(Modifier.fillMaxWidth())
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            pdfAndShare(Modifier.weight(1f))
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        pdfAndShare(Modifier.weight(1f))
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
                        shape = RoundedCornerShape(16.dp),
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
                                    shape = RoundedCornerShape(10.dp),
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
                                    shape = RoundedCornerShape(10.dp),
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
                    shape = RoundedCornerShape(16.dp),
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .background(Ink950)
                            )
                        }

                        // A4 Sheet Inner Body
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Business identity (or only the title in banner mode) + document number and dates
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                if (hideCompanyIdentity) {
                                    Text(
                                        text = if (showAsInvoice) strings.pdf.invoiceTitle else strings.pdf.quotationTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = accentColor,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                } else {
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
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = bizName,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = Ink950
                                            )
                                            listOf(
                                                businessProfile?.tagline.orEmpty(),
                                                businessProfile?.address.orEmpty(),
                                                listOf(businessProfile?.phone, businessProfile?.email, businessProfile?.website)
                                                    .filterNot { it.isNullOrBlank() }
                                                    .joinToString(" · "),
                                                businessProfile?.taxId.orEmpty().let { if (it.isBlank()) "" else "GSTIN: $it" }
                                            ).filter { it.isNotBlank() }.forEach { line ->
                                                Text(
                                                    text = line,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                    color = Ink600
                                                )
                                            }
                                        }
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier
                                        .widthIn(max = 160.dp)
                                        .testTag("quotation_preview_document_meta")
                                ) {
                                    if (!hideCompanyIdentity) {
                                        Text(
                                            text = if (showAsInvoice) strings.pdf.invoiceTitle else strings.pdf.quotationTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = accentColor
                                        )
                                    }
                                    val metaLines = buildList {
                                        if (showAsInvoice) {
                                            add("Invoice #: $docNumber")
                                            add("Ref Quote #: ${quotation.quoteNumber}")
                                            add("Invoice Date: $dateStr")
                                            if (quotation.dueDate.isNotBlank()) {
                                                add("Due Date: ${FormValidators.formatDisplayDate(quotation.dueDate)}")
                                            }
                                        } else {
                                            add("${strings.quote.quoteNumber} $docNumber")
                                            add("${strings.pdf.quoteDate}: $dateStr")
                                            if (quotation.validUntil.isNotBlank()) {
                                                add("${strings.pdf.validUntil}: ${FormValidators.formatDisplayDate(quotation.validUntil)}")
                                            }
                                        }
                                    }
                                    metaLines.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            color = Ink800,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                }
                            }

                            // A tax invoice must name the seller even when the banner replaces the identity block
                            if (hideCompanyIdentity && showAsInvoice) {
                                val sellerLine = listOf(
                                    businessProfile?.businessName.orEmpty(),
                                    businessProfile?.taxId.orEmpty().let { if (it.isBlank()) "" else "GSTIN: $it" },
                                    businessProfile?.address.orEmpty(),
                                    businessProfile?.phone.orEmpty()
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                if (sellerLine.isNotBlank()) {
                                    Text(
                                        text = sellerLine,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = Ink600,
                                        modifier = Modifier.testTag("quotation_preview_seller_line")
                                    )
                                }
                            }

                            HorizontalDivider(color = Ink100, thickness = 1.dp)

                            // Bill To Box
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Ink50,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = if (showAsInvoice) "INVOICE BILLED TO" else strings.pdf.billTo.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink500
                                    )
                                    Text(
                                        text = quotation.customerName.ifBlank { "Valued Customer" },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink950
                                    )
                                    listOf(
                                        listOf(quotation.customerPhone, quotation.customerEmail)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                        quotation.customerAddress.trim(),
                                        quotation.customerTaxId.trim().let { if (it.isEmpty()) "" else "GSTIN: $it" }
                                    ).filter { it.isNotBlank() }.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            color = Ink600
                                        )
                                    }
                                }
                            }

                            // Items Table
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(accentColor, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = strings.pdf.item.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = PureWhite,
                                        modifier = Modifier.weight(0.42f)
                                    )
                                    Text(
                                        text = strings.pdf.qty.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = PureWhite,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.17f)
                                    )
                                    if (hasTax) {
                                        Text(
                                            text = strings.quote.taxPercent.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = PureWhite,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.13f)
                                        )
                                    }
                                    Text(
                                        text = strings.pdf.amount.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = PureWhite,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.30f)
                                    )
                                }

                                quotation.items.forEachIndexed { idx, item ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = Ink100, thickness = 1.dp)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(0.42f).padding(end = 6.dp)) {
                                            Text(
                                                text = item.productName.ifBlank { "Item ${idx + 1}" },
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
                                            text = "${PdfAndWhatsAppHelper.formatQuantity(item.quantity)} ${item.unit}".trim(),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                            color = Ink800,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.17f)
                                        )
                                        if (hasTax) {
                                            Text(
                                                text = "${PdfAndWhatsAppHelper.formatNumber(item.taxPercent)}%",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                color = Ink800,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(0.13f)
                                            )
                                        }
                                        Text(
                                            text = PdfAndWhatsAppHelper.formatCurrency(
                                                CurrencyConfig.computeLineBaseAmount(item.quantity, item.rate),
                                                currencySymbol
                                            ),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Ink950,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.30f)
                                        )
                                    }
                                }
                                HorizontalDivider(color = Ink200, thickness = 1.dp)
                            }

                            // Totals & Notes / Bank Info Block
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .widthIn(max = 260.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    PreviewTotalRow("${strings.quote.subtotal}:", PdfAndWhatsAppHelper.formatCurrency(quotation.subtotal, currencySymbol))
                                    if (quotation.discountAmount > 0.0) {
                                        PreviewTotalRow("${strings.quote.discount}:", "- ${PdfAndWhatsAppHelper.formatCurrency(quotation.discountAmount, currencySymbol)}")
                                    }
                                    if (hasTax || quotation.taxAmount > 0.0) {
                                        PreviewTotalRow("${strings.quote.tax}:", PdfAndWhatsAppHelper.formatCurrency(quotation.taxAmount, currencySymbol))
                                    }
                                    val roundOff = quotation.roundOffAmount()
                                    if (roundOff != 0.0) {
                                        // formatCurrency clamps negative amounts to zero, so the sign is added here
                                        PreviewTotalRow(
                                            "Round Off:",
                                            "${if (roundOff < 0.0) "-" else "+"} ${PdfAndWhatsAppHelper.formatCurrency(kotlin.math.abs(roundOff), currencySymbol)}"
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(accentColor, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.quote.grandTotal.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = PureWhite
                                        )
                                        Text(
                                            text = PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = PureWhite
                                        )
                                    }
                                    if (showAsInvoice && quotation.amountReceived > 0.0) {
                                        PreviewTotalRow("${strings.quote.amountPaid}:", PdfAndWhatsAppHelper.formatCurrency(quotation.amountReceived, currencySymbol))
                                        PreviewTotalRow("${strings.quote.balanceDue}:", PdfAndWhatsAppHelper.formatCurrency(quotation.balanceDue(), currencySymbol), bold = true)
                                    }
                                }
                                Text(
                                    text = "${strings.quote.amountInWords}: ${AmountInWords.rupees(quotation.grandTotal)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                    color = Ink800
                                )

                                val bankDetails = businessProfile?.bankDetails.orEmpty()
                                if (quotation.notes.isNotBlank() || bankDetails.isNotBlank() || upiQrImage != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (quotation.notes.isNotBlank()) {
                                                Text(
                                                    text = "${strings.quote.notes}: ${quotation.notes}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                    color = Ink600
                                                )
                                            }
                                            if (bankDetails.isNotBlank()) {
                                                Text(
                                                    text = "${strings.pdf.bankDetails}: $bankDetails",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                                    color = Ink600
                                                )
                                            }
                                        }
                                        if (upiQrImage != null) {
                                            Column(
                                                modifier = Modifier.width(96.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Image(
                                                    bitmap = upiQrImage,
                                                    contentDescription = strings.quote.upiQr,
                                                    modifier = Modifier
                                                        .size(88.dp)
                                                        .testTag("quotation_preview_upi_qr")
                                                )
                                                Text(
                                                    text = "UPI: $upiId",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                                    color = Ink800,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Terms & Conditions Section
                            val activeTerms = if (showAsInvoice && quotation.invoiceTerms.isNotEmpty()) {
                                quotation.invoiceTerms
                            } else {
                                quotation.selectedTerms
                            }
                            if (activeTerms.isNotEmpty()) {
                                HorizontalDivider(color = Ink100, thickness = 1.dp)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (showAsInvoice) "INVOICE TERMS & CONDITIONS" else strings.pdf.termsAndConditions.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink800
                                    )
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
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = businessProfile?.tagline?.takeIf { it.isNotBlank() }
                                            ?: strings.pdf.thankYou,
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
                                            text = "Warm regards, $bizName",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                            color = Ink600
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    if (!hideCompanyIdentity) {
                                        Text(
                                            text = "For $bizName",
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
                                        text = strings.pdf.authorizedSignatory,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Ink600
                                    )
                                }
                            }
                        }

                        // Last-page footer: banner image, or the same text line as the exported PDF
                        val pageCount = if (fitToSinglePage) 1 else layoutMetrics.standardPageCount
                        if (footerImg == null || pageCount > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        footerImg != null -> ""
                                        hideCompanyIdentity -> strings.pdf.generatedBy
                                        else -> "${strings.pdf.generatedBy}  •  $bizName"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                    color = Ink600,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                if (pageCount > 1) {
                                    Text(
                                        text = "Page $pageCount of $pageCount",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                        color = Ink600
                                    )
                                }
                            }
                        }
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
            LeftEdgeBackSwipeBox(onBack = onDismiss) {
                CardExpandReveal {
                    previewScaffold()
                }
            }
        }
    } else {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            LeftEdgeBackSwipeBox(onBack = onDismiss) {
                CardExpandReveal {
                    previewScaffold()
                }
            }
        }
    }
}

@Composable
private fun PreviewTotalRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) Ink950 else Ink600
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = Ink950,
            textAlign = TextAlign.End
        )
    }
}
