package com.example.ui.screens

import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import com.example.data.BusinessProfile
import com.example.data.CurrencyConfig
import com.example.data.Customer
import com.example.data.EntitlementSummary
import com.example.data.Product
import com.example.data.QuotaPolicyHelper
import com.example.data.Quotation
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyDateHelper
import com.example.data.WarrantyInvoiceResolver
import com.example.data.WarrantyTerm
import com.example.util.PdfAndWhatsAppHelper
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalFocusManager
import com.example.ui.components.ActionableErrorCard
import com.example.ui.components.BackToTopButton
import com.example.ui.components.ButtonMorphState
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.FilterOptionsBottomSheet
import com.example.ui.components.LeftEdgeBackSwipeBox
import com.example.ui.components.MorphingProgressButton
import com.example.ui.components.SelectableOptionRow
import com.example.ui.components.SkeletonHandoff
import com.example.ui.components.SquashSwitch
import com.example.ui.components.ThumbZoneSearchDock
import com.example.ui.components.WarrantyDurationSelectorField
import com.example.ui.components.WarrantyTermsSelectorField
import com.example.ui.components.FieldErrorText
import com.example.ui.components.KeyboardSafeFormDialog
import com.example.ui.components.CardExpandReveal
import com.example.ui.components.SkeletonCardList
import com.example.ui.components.UndoDeleteBanner
import com.example.ui.components.ValidationErrorBanner
import com.example.ui.components.bizQuoteOutlinedTextFieldColors
import com.example.ui.components.doneFieldKeyboardActions
import com.example.ui.components.doneFieldKeyboardOptions
import com.example.ui.components.elasticEndBounce
import com.example.ui.components.magneticPress
import com.example.ui.components.rememberUndoDeleteController
import com.example.ui.components.shakeOnError
import com.example.ui.components.staggeredListItem
import com.example.ui.theme.AppSpacing
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalSemanticStatusColors
import com.example.util.ImageBrandingHelper
import java.util.UUID

// =========================================================================
// 1. SEPARATE WARRANTY TERMS & CONDITIONS MANAGEMENT SCREEN
// =========================================================================

@Composable
fun WarrantyTermsCrudScreen(
    warrantyTermsState: UiState<List<WarrantyTerm>>,
    onSaveWarrantyTerm: (WarrantyTerm, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteWarrantyTerm: (String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onSeedDefaultWarrantyTerms: () -> Unit,
    onRetry: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var editingTerm by remember { mutableStateOf<WarrantyTerm?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var termToDelete by remember { mutableStateOf<WarrantyTerm?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dedicated Warranty Clauses",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Managed separately from Quotation & Invoice terms. Selected clauses are snapshotted permanently on each issued certificate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = {
                        editingTerm = null
                        showAddDialog = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_warranty_term_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.common.add, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        SkeletonHandoff(
            isLoading = warrantyTermsState is UiState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            skeleton = { SkeletonCardList(count = 3) },
            content = {
                when (warrantyTermsState) {
                    is UiState.Loading -> Unit
                    is UiState.Error -> ActionableErrorCard(
                        errorMessage = warrantyTermsState.message,
                        onRetry = onRetry
                    )
                    is UiState.Success -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                val terms = warrantyTermsState.data
                if (terms.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_terms_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Warranty terms",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No Warranty Terms Yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Create reusable warranty coverage, exclusion, and claim process clauses for your certificates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Button(
                                    onClick = {
                                        editingTerm = null
                                        showAddDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("empty_create_warranty_term_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Create Clause",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = onSeedDefaultWarrantyTerms,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("seed_warranty_terms_button")
                                ) {
                                    Text(
                                        text = "Load Standard Templates",
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    var searchQuery by remember { mutableStateOf("") }
                    val filteredTerms = remember(terms, searchQuery) {
                        val q = searchQuery.trim().lowercase()
                        if (q.isBlank()) terms
                        else terms.filter {
                            it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search warranty terms...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = bizQuoteOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_terms_search_input")
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("warranty_terms_scroll_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(filteredTerms, key = { _, term -> term.id }) { index, term ->
                            val semantic = LocalSemanticStatusColors.current
                            var hasVisualOverflow by remember(term.content) { mutableStateOf(false) }
                            var showTermPopup by remember { mutableStateOf(false) }
                            val showViewMore = isTermContentLengthy(term.content, hasVisualOverflow)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staggeredListItem(index = index, maxAnimated = 8)
                                    .testTag("warranty_term_card_${term.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = term.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (term.isActive) semantic.successContainer else semantic.neutralContainer,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (term.isActive) semantic.successBorder else semantic.neutralBorder
                                                    )
                                                ) {
                                                    Text(
                                                        text = if (term.isActive) "Active" else "Inactive",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (term.isActive) semantic.onSuccessContainer else semantic.onNeutralContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                                if (term.defaultSelected) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = semantic.infoContainer,
                                                        border = BorderStroke(1.dp, semantic.infoBorder)
                                                    ) {
                                                        Text(
                                                            text = "Default",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = semantic.onInfoContainer,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingTerm = term
                                                    showAddDialog = true
                                                },
                                                modifier = Modifier.testTag("edit_warranty_term_${term.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = strings.common.edit,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    deleteError = null
                                                    termToDelete = term
                                                },
                                                modifier = Modifier.testTag("delete_warranty_term_${term.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = strings.common.delete,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = { showTermPopup = true },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 36.dp)
                                                    .testTag("warranty_term_view_more_${term.id}")
                                            ) {
                                                Text(
                                                    text = "View More",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                    if (showTermPopup) {
                                        TermConditionDetailDialog(
                                            title = term.title.ifBlank { "Warranty Term Details" },
                                            content = term.content,
                                            badgeLabel = if (term.isActive) "Active Warranty Term" else "Inactive Warranty Term",
                                            isDefault = term.defaultSelected,
                                            onDismiss = { showTermPopup = false }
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
        )
    }

    if (showAddDialog) {
        WarrantyTermEditorDialog(
            initialTerm = editingTerm,
            onSave = { updated ->
                onSaveWarrantyTerm(updated) { ok ->
                    if (ok) {
                        showAddDialog = false
                        editingTerm = null
                    }
                }
            },
            onDismiss = {
                showAddDialog = false
                editingTerm = null
            }
        )
    }

    termToDelete?.let { target ->
        DestructiveConfirmationDialog(
            title = "Delete Warranty Term?",
            message = "This removes the reusable clause template. Previously issued warranty certificates keep their original snapshotted terms.",
            affectedItemLabel = target.title,
            confirmButtonText = strings.common.delete,
            isProcessing = isDeleting,
            errorMessage = deleteError,
            onConfirm = {
                isDeleting = true
                deleteError = null
                onDeleteWarrantyTerm(target.id) { result ->
                    isDeleting = false
                    if (result.isSuccess) {
                        termToDelete = null
                    } else {
                        deleteError = result.exceptionOrNull()?.message ?: "Could not delete warranty term."
                    }
                }
            },
            onDismiss = {
                if (!isDeleting) {
                    termToDelete = null
                    deleteError = null
                }
            }
        )
    }
}

@Composable
fun WarrantyTermEditorDialog(
    initialTerm: WarrantyTerm?,
    onSave: (WarrantyTerm) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember(initialTerm?.id) { mutableStateOf(initialTerm?.title.orEmpty()) }
    var content by remember(initialTerm?.id) { mutableStateOf(initialTerm?.content.orEmpty()) }
    var defaultSelected by remember(initialTerm?.id) { mutableStateOf(initialTerm?.defaultSelected ?: true) }
    var isActive by remember(initialTerm?.id) { mutableStateOf(initialTerm?.isActive ?: true) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var contentError by remember { mutableStateOf<String?>(null) }

    val fieldColors = bizQuoteOutlinedTextFieldColors()

    KeyboardSafeFormDialog(
        title = if (initialTerm == null) "Add Warranty Term" else "Edit Warranty Term",
        onDismissRequest = onDismiss,
        testTagValue = "warranty_term_editor_dialog",
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(strings.common.cancel)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanContent = content.trim()
                    if (cleanTitle.isEmpty()) {
                        titleError = strings.validation.requiredField
                        return@Button
                    }
                    if (cleanContent.isEmpty()) {
                        contentError = strings.validation.requiredField
                        return@Button
                    }
                    onSave(
                        (initialTerm ?: WarrantyTerm()).copy(
                            title = cleanTitle,
                            content = cleanContent,
                            defaultSelected = defaultSelected,
                            isActive = isActive
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_warranty_term_button")
            ) {
                Text("Save Clause", fontWeight = FontWeight.SemiBold)
            }
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it.take(120)
                titleError = null
            },
            label = { Text("Clause Title *") },
            placeholder = { Text("e.g., Manufacturing Defect Coverage") },
            singleLine = true,
            isError = titleError != null,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("warranty_term_title_input")
        )
        FieldErrorText(titleError)

        OutlinedTextField(
            value = content,
            onValueChange = {
                content = it.take(1000)
                contentError = null
            },
            label = { Text("Warranty Clause Text *") },
            placeholder = { Text("Describe coverage scope, exclusions, or claim instructions...") },
            minLines = 3,
            maxLines = 6,
            isError = contentError != null,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("warranty_term_content_input")
        )
        FieldErrorText(contentError)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pre-select by default",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Auto-checked on new warranty certificates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SquashSwitch(
                checked = defaultSelected,
                onCheckedChange = { defaultSelected = it },
                modifier = Modifier.testTag("warranty_term_default_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Active template",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Show this clause in the warranty builder",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SquashSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                modifier = Modifier.testTag("warranty_term_active_switch")
            )
        }
    }
}

// =========================================================================
// 2. WARRANTY CERTIFICATES LIST & MANAGEMENT SECTION
// =========================================================================

@Composable
fun WarrantyCertificatesSection(
    warrantiesState: UiState<List<WarrantyCertificate>>,
    entitlementSummary: EntitlementSummary,
    onCreateWarrantyClick: () -> Unit,
    onUpgradeClick: () -> Unit,
    onPreviewWarranty: (WarrantyCertificate) -> Unit,
    onDownloadPdf: (WarrantyCertificate) -> Unit,
    onSendWhatsApp: (WarrantyCertificate) -> Unit,
    onDeleteWarranty: (String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onRetry: () -> Unit = {},
    quotations: List<Quotation> = emptyList(),
    onEditWarranty: ((WarrantyCertificate) -> Unit)? = null,
    nowMillis: Long = System.currentTimeMillis()
) {
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var showFiltersSheet by remember { mutableStateOf(false) }
    val warrantyUndoController = rememberUndoDeleteController<WarrantyCertificate>(
        idOf = { it.id },
        labelOf = { it.certificateNumber.ifBlank { it.customerName } },
        onCommitDelete = { cert ->
            onDeleteWarranty(cert.id) { }
        }
    )
    val semantic = LocalSemanticStatusColors.current
    val listState = rememberLazyListState()
    var hasPlayedListEntrance by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(warrantiesState) {
        if (warrantiesState is UiState.Success && !hasPlayedListEntrance) {
            kotlinx.coroutines.delay(500L)
            hasPlayedListEntrance = true
        }
    }

    val query = searchQuery.trim().lowercase()
    val filteredWarranties = remember(warrantiesState, query, statusFilter, nowMillis, warrantyUndoController.pendingId) {
        val list = (warrantiesState as? UiState.Success)?.data.orEmpty()
        list.filter { w ->
            val notPendingDelete = w.id != warrantyUndoController.pendingId
            val matchesQuery = query.isBlank() ||
                w.certificateNumber.lowercase().contains(query) ||
                w.customerName.lowercase().contains(query) ||
                w.productName.lowercase().contains(query) ||
                w.customerAddress.lowercase().contains(query)
            val isExpired = runCatching {
                w.isExpired(nowMillis)
            }.getOrDefault(false)
            val matchesStatus = when (statusFilter) {
                "ACTIVE" -> !isExpired
                "EXPIRED" -> isExpired
                else -> true
            }
            notPendingDelete && matchesQuery && matchesStatus
        }
    }

    val activeFilterCount = if (statusFilter != "ALL") 1 else 0

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .elasticEndBounce()
            .testTag("warranty_certificates_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Independent Warranty Allowance Status Card
        item(key = "warranty_allowance_header") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (!entitlementSummary.canCreateWarranty) semantic.dangerBorder else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("warranty_allowance_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WARRANTY CERTIFICATES ALLOWANCE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (entitlementSummary.isPremiumActive) {
                                "Unlimited · Monthly Premium"
                            } else {
                                "${entitlementSummary.warrantyFreeRemaining}/${entitlementSummary.warrantyFreeAllowance} free left this month (IST)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!entitlementSummary.canCreateWarranty) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (!entitlementSummary.isPremiumActive) {
                            Text(
                                text = "Separate from quotation allowance & credits • Resets ${entitlementSummary.formattedResetDate()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (!entitlementSummary.canCreateWarranty) {
                        Button(
                            onClick = onUpgradeClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("warranty_upgrade_button")
                        ) {
                            Text("Upgrade", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(
                            onClick = onCreateWarrantyClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("create_warranty_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Active filter chip only when filtered (search & filters live in the bottom thumb zone)
        if (activeFilterCount > 0) {
            item(key = "warranty_active_filter") {
                FilterChip(
                    selected = true,
                    onClick = { statusFilter = "ALL" },
                    label = { Text(if (statusFilter == "ACTIVE") "Active only" else "Expired only") },
                    trailingIcon = {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear filter", modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        item(key = "warranties_state_handoff") {
            SkeletonHandoff(
                isLoading = warrantiesState is UiState.Loading,
                skeleton = { SkeletonCardList(count = 3, showActionBar = true) },
                content = {
                    if (warrantiesState is UiState.Error) {
                        ActionableErrorCard(
                            errorMessage = warrantiesState.message,
                            onRetry = onRetry
                        )
                    } else if (warrantiesState is UiState.Success && filteredWarranties.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("warranties_empty_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "No warranty certificates",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (query.isBlank()) strings.warranty.emptyTitle else strings.common.noResults,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (query.isBlank()) {
                                        strings.warranty.emptySubtitle
                                    } else {
                                        "\"$searchQuery\""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (query.isBlank() && statusFilter == "ALL") {
                                    Spacer(Modifier.height(AppSpacing.xs))
                                    Button(
                                        onClick = if (entitlementSummary.canCreateWarranty) onCreateWarrantyClick else onUpgradeClick,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (entitlementSummary.canCreateWarranty) {
                                                strings.warranty.createCertificate
                                            } else {
                                                "Upgrade to Monthly Premium"
                                            },
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.height(AppSpacing.xs))
                                    Button(
                                        onClick = {
                                            searchQuery = ""
                                            statusFilter = "ALL"
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("clear_warranty_filters_button")
                                    ) {
                                        Text(
                                            text = "Clear Search & Filters",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }

        if (warrantiesState is UiState.Success && filteredWarranties.isNotEmpty()) {
            itemsIndexed(filteredWarranties, key = { _, w -> w.id }) { index, warranty ->
                        val expired = warranty.isExpired()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredListItem(
                                    index = index,
                                    maxAnimated = 8,
                                    playAnimation = !hasPlayedListEntrance
                                )
                                .clickable { onPreviewWarranty(warranty) }
                                .testTag("warranty_card_${warranty.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = warranty.certificateNumber,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (expired) semantic.dangerContainer else semantic.successContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            if (expired) semantic.dangerBorder else semantic.successBorder
                                        )
                                    ) {
                                        Text(
                                            text = if (expired) "EXPIRED" else "ACTIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (expired) semantic.onDangerContainer else semantic.onSuccessContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = warranty.productName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = "${warranty.customerName} • ${warranty.durationLabel()} (${WarrantyDateHelper.formatDisplayDate(warranty.startDate)} → ${WarrantyDateHelper.formatDisplayDate(warranty.expiryDate)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                val cardInvoiceDetails = remember(warranty, quotations) {
                                    WarrantyInvoiceResolver.resolve(warranty, quotations)
                                }
                                if (cardInvoiceDetails.hasAnyInvoiceFinancials) {
                                    val summaryParts = buildList {
                                        if (cardInvoiceDetails.hasQuantity) {
                                            add("Qty: ${WarrantyInvoiceResolver.formatQuantity(cardInvoiceDetails.coveredQuantity!!)} ${cardInvoiceDetails.unit}")
                                        }
                                        if (cardInvoiceDetails.hasOriginalRate) {
                                            add("Rate: ${PdfAndWhatsAppHelper.formatCurrency(cardInvoiceDetails.originalUnitRate!!)}")
                                        }
                                        if (cardInvoiceDetails.hasOriginalAmount) {
                                            add("Inv Amt: ${PdfAndWhatsAppHelper.formatCurrency(cardInvoiceDetails.originalInvoiceAmount!!)}")
                                        }
                                    }
                                    if (summaryParts.isNotEmpty()) {
                                        Text(
                                            text = summaryParts.joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (warranty.customerAddress.isNotBlank()) {
                                    Text(
                                        text = warranty.customerAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onDownloadPdf(warranty) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("warranty_card_pdf_${warranty.id}")
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("PDF", fontSize = 13.sp, maxLines = 1, softWrap = false)
                                    }

                                    Button(
                                        onClick = { onSendWhatsApp(warranty) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = semantic.whatsappContainer,
                                            contentColor = semantic.onWhatsappContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("warranty_card_whatsapp_${warranty.id}")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("WhatsApp", fontSize = 13.sp, maxLines = 1, softWrap = false)
                                    }

                                    val canEditCard = warranty.isEditableWithin7Days(nowMillis)
                                    if (onEditWarranty != null && canEditCard) {
                                        IconButton(
                                            onClick = { onEditWarranty(warranty) },
                                            modifier = Modifier.testTag("warranty_card_edit_${warranty.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = strings.warranty.editCertificate,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            warrantyUndoController.scheduleDelete(warranty)
                                        },
                                        modifier = Modifier.testTag("warranty_card_delete_${warranty.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = strings.warranty.deleteCertificate,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                if (onEditWarranty != null && !warranty.isEditableWithin7Days(nowMillis)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.testTag("warranty_card_edit_locked_${warranty.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Editing locked",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Editing locked (7-day edit window ended)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
            }
        }
    }

    // Bottom thumb-zone controls: Back-to-top + Search & Filters dock
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .imePadding()
    ) {
        UndoDeleteBanner(
            controller = warrantyUndoController,
            testTagValue = "warranty_undo_delete_banner",
            modifier = Modifier.padding(bottom = AppSpacing.sm)
        )
        BackToTopButton(
            listState = listState,
            testTagValue = "warranties_back_to_top_button",
            modifier = Modifier
                .align(Alignment.Start)
                .padding(start = 16.dp, bottom = 6.dp)
        )
        ThumbZoneSearchDock(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search certificate #, customer, or product...",
            searchInputTestTag = "warranty_search_input",
            focusManager = focusManager,
            activeFilterCount = activeFilterCount,
            onOpenFilters = { showFiltersSheet = true },
            filterButtonTestTag = "warranties_open_filters_button",
            filterContentDescription = "Filter warranties",
            modifier = Modifier.padding(bottom = 78.dp)
        )
    }
    }

    if (showFiltersSheet) {
        FilterOptionsBottomSheet(
            title = "Filter Warranties",
            onDismiss = { showFiltersSheet = false },
            onReset = if (activeFilterCount > 0) { { statusFilter = "ALL" } } else null,
            testTagValue = "warranties_filter_sheet"
        ) {
            SelectableOptionRow(
                label = "All certificates",
                selected = statusFilter == "ALL",
                onClick = { statusFilter = "ALL" },
                testTagValue = "warranty_filter_ALL"
            )
            SelectableOptionRow(
                label = "Active only",
                selected = statusFilter == "ACTIVE",
                onClick = { statusFilter = "ACTIVE" },
                testTagValue = "warranty_filter_ACTIVE"
            )
            SelectableOptionRow(
                label = "Expired only",
                selected = statusFilter == "EXPIRED",
                onClick = { statusFilter = "EXPIRED" },
                testTagValue = "warranty_filter_EXPIRED"
            )
        }
    }

}

// =========================================================================
// 3. WARRANTY CERTIFICATE BUILDER SCREEN
// =========================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WarrantyBuilderScreen(
    customers: List<Customer>,
    products: List<Product>,
    warrantyTerms: List<WarrantyTerm>,
    entitlementSummary: EntitlementSummary,
    isSubmitting: Boolean,
    submitError: String?,
    onBack: () -> Unit,
    onCreateInlineWarrantyTerm: (WarrantyTerm, onDone: (Boolean) -> Unit) -> Unit,
    onSubmitWarranty: (
        warranty: WarrantyCertificate,
        idempotencyKey: String,
        alsoUpdateCustomerMasterAddress: Boolean,
        selectedCustomer: Customer?
    ) -> Unit,
    quotations: List<Quotation> = emptyList()
) {
    BackHandler(enabled = !isSubmitting) { onBack() }

    val keyboardController = LocalSoftwareKeyboardController.current
    val strings = LocalAppStrings.current
    val todayIso = remember { WarrantyDateHelper.todayIsoIst() }
    val idempotencyKey = remember { "wc_${UUID.randomUUID().toString().replace("-", "").take(24)}" }

    val convertedInvoices = remember(quotations) {
        quotations.filter { it.isConvertedToInvoice() && it.items.isNotEmpty() }
    }
    var linkedInvoice by remember { mutableStateOf<Quotation?>(null) }
    var linkedLineIndex by remember { mutableStateOf<Int?>(null) }
    var coveredQuantityText by remember { mutableStateOf("") }
    var coveredQuantityError by remember { mutableStateOf<String?>(null) }
    var showInvoicePicker by remember { mutableStateOf(false) }

    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerAddressInput by remember { mutableStateOf("") }
    var alsoUpdateMasterAddress by remember { mutableStateOf(false) }

    var selectedProduct by remember { mutableStateOf<Product?>(null) }

    var selectedDurationYears by remember { mutableIntStateOf(1) }
    var isCustomDuration by remember { mutableStateOf(false) }
    var customYearsText by remember { mutableStateOf("") }

    var startDateIso by remember { mutableStateOf(todayIso) }
    var showStartDatePicker by remember { mutableStateOf(false) }

    var certificateNumber by remember { mutableStateOf(WarrantyDateHelper.defaultCertificateNumber()) }
    var notes by remember { mutableStateOf("") }

    val activeWarrantyTerms = remember(warrantyTerms) { warrantyTerms.filter { it.isActive } }
    val selectedTermIds = remember { mutableStateListOf<String>() }
    var didInitDefaultTerms by remember { mutableStateOf(false) }

    LaunchedEffect(activeWarrantyTerms) {
        if (!didInitDefaultTerms && activeWarrantyTerms.isNotEmpty()) {
            selectedTermIds.clear()
            selectedTermIds.addAll(activeWarrantyTerms.filter { it.defaultSelected }.map { it.id })
            didInitDefaultTerms = true
        }
    }

    var showCustomerPicker by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    var showAddTermDialog by remember { mutableStateOf(false) }

    var customerError by remember { mutableStateOf<String?>(null) }
    var addressError by remember { mutableStateOf<String?>(null) }
    var productError by remember { mutableStateOf<String?>(null) }
    var durationError by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var errorShakeTrigger by remember { mutableIntStateOf(0) }

    val activeInvoiceSnapshot = remember(linkedInvoice, linkedLineIndex, coveredQuantityText) {
        val inv = linkedInvoice
        val idx = linkedLineIndex
        if (inv == null || idx == null || idx !in inv.items.indices) {
            null
        } else {
            val parsedQty = coveredQuantityText.trim().toDoubleOrNull()
            WarrantyInvoiceResolver.buildCoverageSnapshotFromLineItem(
                invoice = inv,
                lineIndex = idx,
                coveredQuantityOverride = parsedQty?.takeIf { it.isFinite() && it > 0.0 }
            )
        }
    }

    val effectiveDurationYears = if (isCustomDuration) {
        customYearsText.trim().toIntOrNull() ?: 0
    } else {
        selectedDurationYears
    }
    val computedExpiryIso = remember(startDateIso, effectiveDurationYears) {
        if (effectiveDurationYears in 1..99 && WarrantyDateHelper.isValidIsoDate(startDateIso)) {
            WarrantyDateHelper.calculateExpiryIso(startDateIso, effectiveDurationYears)
        } else {
            ""
        }
    }

    LeftEdgeBackSwipeBox(
        enabled = !isSubmitting,
        onBack = onBack
    ) {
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
                        modifier = Modifier.testTag("warranty_builder_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.common.back)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.warranty.createCertificate,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = entitlementSummary.warrantyShortStatusLabel(),
                            style = MaterialTheme.typography.bodySmall,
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
            ValidationErrorBanner(message = formError ?: submitError)

            // Optional Original Invoice Link (Captures historical quantity, unit, rate & invoice amount)
            if (convertedInvoices.isNotEmpty()) {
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
                                text = "Original Invoice Reference (Optional)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (linkedInvoice != null) {
                                TextButton(
                                    onClick = {
                                        linkedInvoice = null
                                        linkedLineIndex = null
                                        coveredQuantityText = ""
                                        coveredQuantityError = null
                                    },
                                    modifier = Modifier.testTag("warranty_clear_invoice_link_button")
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                        Text(
                            text = "Link an original invoice line item to show exact warranty quantity, unit, original rate per unit, and original invoice amount.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showInvoicePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("warranty_select_invoice_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = activeInvoiceSnapshot?.let { snap ->
                                    val lineName = linkedInvoice?.items?.getOrNull(linkedLineIndex ?: -1)?.productName.orEmpty()
                                    "${snap.invoiceNumber} • $lineName"
                                } ?: "Select Original Invoice Line Item",
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (linkedInvoice != null && linkedLineIndex != null && activeInvoiceSnapshot != null) {
                            val sourceLine = linkedInvoice!!.items[linkedLineIndex!!]
                            OutlinedTextField(
                                value = coveredQuantityText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '.' }.take(12)
                                    coveredQuantityText = filtered
                                    val parsed = filtered.toDoubleOrNull()
                                    coveredQuantityError = when {
                                        parsed == null || parsed <= 0.0 -> "Enter a quantity greater than 0."
                                        parsed > sourceLine.quantity + 0.00005 ->
                                            "Covered quantity cannot exceed invoiced quantity (${WarrantyInvoiceResolver.formatQuantity(sourceLine.quantity)} ${sourceLine.unit})."
                                        else -> null
                                    }
                                },
                                label = { Text("Warranty Covered Quantity (${sourceLine.unit}) *") },
                                supportingText = {
                                    Text("Invoiced quantity: ${WarrantyInvoiceResolver.formatQuantity(sourceLine.quantity)} ${sourceLine.unit}. Edit for partial warranty coverage.")
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = coveredQuantityError != null,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("warranty_covered_qty_input")
                            )
                            FieldErrorText(coveredQuantityError)
                            WarrantyInvoiceDetailsGrid(details = activeInvoiceSnapshot)
                        }
                    }
                }
            }

            // 1. Customer & Certificate-Specific Address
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
                        text = "1. Customer & Certificate Address",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = { showCustomerPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("warranty_select_customer_button")
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = selectedCustomer?.let { c ->
                                if (c.companyName.isNotBlank()) "${c.name} (${c.companyName})" else c.name
                            } ?: "Select Existing Customer *",
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FieldErrorText(customerError)

                    OutlinedTextField(
                        value = customerAddressInput,
                        onValueChange = {
                            customerAddressInput = it.take(300)
                            addressError = null
                        },
                        label = { Text("Customer Address for Certificate *") },
                        placeholder = {
                            Text(
                                if (selectedCustomer != null && selectedCustomer!!.address.isBlank()) {
                                    "No saved address — enter address for this certificate"
                                } else {
                                    "Enter or edit customer address"
                                }
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        isError = addressError != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_customer_address_input")
                    )
                    FieldErrorText(addressError)

                    Text(
                        text = "Editing the address here applies only to this warranty certificate and will not silently modify the customer's saved profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (selectedCustomer != null &&
                        customerAddressInput.trim() != selectedCustomer!!.address.trim() &&
                        customerAddressInput.isNotBlank()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alsoUpdateMasterAddress = !alsoUpdateMasterAddress }
                        ) {
                            Checkbox(
                                checked = alsoUpdateMasterAddress,
                                onCheckedChange = { alsoUpdateMasterAddress = it },
                                modifier = Modifier.testTag("warranty_update_master_address_checkbox")
                            )
                            Text(
                                text = "Also update customer's master address",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 2. Single Covered Product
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
                        text = "2. Covered Product (Single Product)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = { showProductPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("warranty_select_product_button")
                    ) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = selectedProduct?.name ?: "Select Existing Product *",
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FieldErrorText(productError)

                    selectedProduct?.let { prod ->
                        val unitLabel = prod.unit.ifBlank { "pcs" }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = prod.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val meta = listOfNotNull(
                                    prod.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                                    "Unit: $unitLabel"
                                ).joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (prod.description.isNotBlank()) {
                                    Text(
                                        text = prod.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        val sourceLine = if (linkedInvoice != null && linkedLineIndex != null) {
                            linkedInvoice!!.items.getOrNull(linkedLineIndex!!)
                        } else null

                        OutlinedTextField(
                            value = coveredQuantityText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }.take(12)
                                coveredQuantityText = filtered
                                val parsed = filtered.toDoubleOrNull()
                                coveredQuantityError = when {
                                    parsed == null || parsed <= 0.0 -> "Enter a quantity greater than 0."
                                    sourceLine != null && parsed > sourceLine.quantity + 0.00005 ->
                                        "Covered quantity cannot exceed invoiced quantity (${WarrantyInvoiceResolver.formatQuantity(sourceLine.quantity)} ${sourceLine.unit})."
                                    else -> null
                                }
                            },
                            label = { Text("No. of Quantity ($unitLabel) *") },
                            placeholder = { Text("Enter quantity in $unitLabel (e.g., 1 or 100)") },
                            supportingText = {
                                val parsedQty = coveredQuantityText.trim().toDoubleOrNull()
                                if (sourceLine != null) {
                                    Text("Invoiced quantity: ${WarrantyInvoiceResolver.formatQuantity(sourceLine.quantity)} ${sourceLine.unit}. Edit for partial warranty coverage.")
                                } else if (parsedQty != null && parsedQty > 0.0) {
                                    Text("Warranty coverage: ${WarrantyInvoiceResolver.formatQuantity(parsedQty)} $unitLabel")
                                } else {
                                    Text("Specify the quantity of $unitLabel covered under this warranty.")
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = coveredQuantityError != null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("warranty_product_quantity_input")
                        )
                        FieldErrorText(coveredQuantityError)
                    }
                }
            }

            // 3. Warranty Duration & Dates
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
                        text = "3. Warranty Duration & Dates",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    WarrantyDurationSelectorField(
                        selectedDurationYears = selectedDurationYears,
                        isCustomDuration = isCustomDuration,
                        customYearsText = customYearsText,
                        isError = durationError != null,
                        onSelectPresetYears = { yrs ->
                            isCustomDuration = false
                            selectedDurationYears = yrs
                            durationError = null
                        },
                        onSelectCustom = {
                            isCustomDuration = true
                            durationError = null
                        },
                        fieldTestTag = "warranty_duration_dropdown",
                        dialogTestTag = "warranty_duration_picker_dialog",
                        optionTagPrefix = "warranty_duration_option_"
                    )

                    if (isCustomDuration) {
                        OutlinedTextField(
                            value = customYearsText,
                            onValueChange = { raw ->
                                customYearsText = raw.filter { it.isDigit() }.take(2)
                                durationError = null
                            },
                            label = { Text("Custom Duration (Years) *") },
                            placeholder = { Text("e.g., 4 or 10") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = durationError != null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("warranty_custom_years_input")
                        )
                    }
                    FieldErrorText(durationError)

                    OutlinedButton(
                        onClick = { showStartDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("warranty_start_date_button")
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Warranty Start Date: ${WarrantyDateHelper.formatDisplayDate(startDateIso)}",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Live computed dates summary
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_expiry_preview")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "ISSUE DATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = WarrantyDateHelper.formatDisplayDate(todayIso),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "CALCULATED EXPIRY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (computedExpiryIso.isNotBlank()) {
                                        WarrantyDateHelper.formatDisplayDate(computedExpiryIso)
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

            // 4. Separate Warranty Terms & Conditions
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
                            text = "4. ${strings.warranty.warrantyTermsTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { showAddTermDialog = true },
                            modifier = Modifier.testTag("warranty_inline_add_term_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Term")
                        }
                    }

                    var showWarrantyTermsPicker by remember { mutableStateOf(false) }
                    val selectedTerms = remember(activeWarrantyTerms, selectedTermIds.toList()) {
                        activeWarrantyTerms.filter { selectedTermIds.contains(it.id) }
                    }

                    WarrantyTermsSelectorField(
                        selectedLabels = selectedTerms.map { it.title.ifBlank { it.content } },
                        totalAvailableCount = activeWarrantyTerms.size,
                        onClick = { showWarrantyTermsPicker = true },
                        testTagValue = "warranty_select_terms_button"
                    )

                    if (showWarrantyTermsPicker) {
                        WarrantyTermsPickerDialog(
                            title = "Select Warranty Terms & Conditions",
                            dialogTestTag = "warranty_terms_picker_dialog",
                            terms = activeWarrantyTerms,
                            selectedCount = selectedTermIds.size,
                            isTermChecked = { term -> selectedTermIds.contains(term.id) },
                            onToggleTerm = { term, checked ->
                                if (checked && !selectedTermIds.contains(term.id)) {
                                    selectedTermIds.add(term.id)
                                } else if (!checked) {
                                    selectedTermIds.remove(term.id)
                                }
                            },
                            onAddNewTermClick = {
                                showWarrantyTermsPicker = false
                                showAddTermDialog = true
                            },
                            onDismiss = { showWarrantyTermsPicker = false }
                        )
                    }

                    if (activeWarrantyTerms.isEmpty()) {
                        Text(
                            text = "No active warranty terms configured yet. Tap \"Add Term\" to create warranty-specific terms.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (selectedTerms.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("warranty_builder_selected_terms_summary"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedTerms.forEach { term ->
                                var hasVisualOverflow by remember(term.content) { mutableStateOf(false) }
                                var showTermPopup by remember { mutableStateOf(false) }
                                val showViewMore = isTermContentLengthy(term.content, hasVisualOverflow)

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("warranty_builder_selected_term_${term.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = term.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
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
                                                        .clickable { showTermPopup = true }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        .testTag("warranty_builder_term_view_more_${term.id}")
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { selectedTermIds.remove(term.id) },
                                            modifier = Modifier.testTag("warranty_builder_remove_term_${term.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove selected warranty term",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                if (showTermPopup) {
                                    TermConditionDetailDialog(
                                        title = term.title.ifBlank { "Warranty Term Details" },
                                        content = term.content,
                                        badgeLabel = "Warranty Term",
                                        isDefault = term.defaultSelected,
                                        onDismiss = { showTermPopup = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Certificate Number & Optional Serial / Notes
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
                        text = "5. Certificate Reference & Notes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = certificateNumber,
                        onValueChange = { certificateNumber = it.take(50) },
                        label = { Text("Certificate Number") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_cert_number_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(500) },
                        label = { Text("Serial Number / Notes (Optional)") },
                        placeholder = { Text("e.g., Serial #SN-88421, Batch B2") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_notes_input")
                    )
                }
            }

            // Submit Button
            MorphingProgressButton(
                state = if (isSubmitting) ButtonMorphState.LOADING else ButtonMorphState.IDLE,
                idleLabel = strings.warranty.createCertificate,
                loadingLabel = "Issuing Warranty Certificate...",
                idleIcon = Icons.Rounded.VerifiedUser,
                onClick = {
                    keyboardController?.hide()
                    formError = null
                    customerError = null
                    addressError = null
                    productError = null
                    durationError = null

                    val cust = selectedCustomer
                    val prod = selectedProduct
                    val cleanAddr = customerAddressInput.trim()

                    var hasError = false
                    if (cust == null) {
                        customerError = "Please select a customer."
                        hasError = true
                    }
                    if (cleanAddr.isEmpty()) {
                        addressError = "Customer address is required for the warranty certificate."
                        hasError = true
                    }
                    if (prod == null) {
                        productError = "Please select a covered product."
                        hasError = true
                    }
                    if (effectiveDurationYears !in 1..99) {
                        durationError = "Enter a valid warranty duration between 1 and 99 years."
                        hasError = true
                    }
                    val parsedProductQty = coveredQuantityText.trim().toDoubleOrNull()
                    if (linkedInvoice != null && linkedLineIndex != null) {
                        val line = linkedInvoice!!.items[linkedLineIndex!!]
                        if (parsedProductQty == null || parsedProductQty <= 0.0 || parsedProductQty > line.quantity + 0.00005) {
                            coveredQuantityError = "Covered quantity must be between 0 and ${WarrantyInvoiceResolver.formatQuantity(line.quantity)} ${line.unit}."
                            hasError = true
                        }
                    } else if (prod != null) {
                        if (parsedProductQty == null || parsedProductQty <= 0.0) {
                            coveredQuantityError = "Enter a valid quantity greater than 0 for ${prod.unit.ifBlank { "pcs" }}."
                            hasError = true
                        }
                    }
                    if (hasError || cust == null || prod == null) {
                        formError = "Please complete all required fields above."
                        errorShakeTrigger++
                        return@MorphingProgressButton
                    }

                    val chosenClauses = activeWarrantyTerms
                        .filter { selectedTermIds.contains(it.id) }
                        .map { it.formattedClause() }

                    val resolvedCoveredQty = activeInvoiceSnapshot?.coveredQuantity
                        ?: parsedProductQty?.takeIf { it.isFinite() && it > 0.0 }?.let { CurrencyConfig.roundQuantity(it) }
                    val resolvedUnitRate = activeInvoiceSnapshot?.originalUnitRate
                        ?: prod.rate.takeIf { it.isFinite() && it > 0.0 }?.let { CurrencyConfig.roundAmount(it) }
                    val resolvedTaxPercent = activeInvoiceSnapshot?.invoiceTaxPercent
                        ?: prod.taxPercent.takeIf { it.isFinite() && it in 0.0..100.0 }?.let { CurrencyConfig.roundAmount(it) }
                    val resolvedOriginalAmount = activeInvoiceSnapshot?.originalInvoiceAmount
                        ?: if (resolvedCoveredQty != null && resolvedUnitRate != null) {
                            CurrencyConfig.computeLineAmount(resolvedCoveredQty, resolvedUnitRate, resolvedTaxPercent ?: 0.0)
                        } else null

                    val expiryIso = WarrantyDateHelper.calculateExpiryIso(startDateIso, effectiveDurationYears)
                    val cert = WarrantyCertificate(
                        certificateNumber = certificateNumber.trim().ifBlank {
                            WarrantyDateHelper.defaultCertificateNumber()
                        },
                        customerId = cust.id.ifBlank { "custom_client" },
                        customerName = cust.name.trim(),
                        customerCompanyName = cust.companyName.trim(),
                        customerPhone = cust.phone.trim(),
                        customerEmail = cust.email.trim(),
                        customerAddress = cleanAddr,
                        productId = prod.id.ifBlank { "custom_product" },
                        productName = prod.name.trim(),
                        productDescription = prod.description.trim(),
                        productSku = prod.sku.trim(),
                        productUnit = activeInvoiceSnapshot?.unit?.ifBlank { prod.unit }?.ifBlank { "pcs" }
                            ?: prod.unit.ifBlank { "pcs" },
                        durationYears = effectiveDurationYears,
                        issueDate = todayIso,
                        startDate = startDateIso,
                        expiryDate = expiryIso,
                        selectedWarrantyTerms = chosenClauses,
                        notes = notes.trim(),
                        status = "ACTIVE",
                        idempotencyKey = idempotencyKey,
                        sourceQuotationId = activeInvoiceSnapshot?.sourceQuotationId.orEmpty(),
                        sourceInvoiceNumber = activeInvoiceSnapshot?.invoiceNumber.orEmpty(),
                        sourceInvoiceLineIndex = activeInvoiceSnapshot?.sourceInvoiceLineIndex,
                        coveredQuantity = resolvedCoveredQty,
                        originalUnitRate = resolvedUnitRate,
                        originalInvoiceAmount = resolvedOriginalAmount,
                        invoiceTaxPercent = resolvedTaxPercent
                    )
                    onSubmitWarranty(cert, idempotencyKey, alsoUpdateMasterAddress, cust)
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .magneticPress(enabled = !isSubmitting)
                    .shakeOnError(errorShakeTrigger)
                    .testTag("warranty_create_submit_button")
            )

            Spacer(Modifier.height(16.dp))
        }
    }
    }

    // Customer Picker Dialog
    if (showCustomerPicker) {
        var customerSearch by remember { mutableStateOf("") }
        val matchingCustomers = remember(customers, customerSearch) {
            val q = customerSearch.trim().lowercase()
            if (q.isBlank()) customers
            else customers.filter {
                it.name.lowercase().contains(q) ||
                    it.companyName.lowercase().contains(q) ||
                    it.phone.lowercase().contains(q)
            }
        }
        KeyboardSafeFormDialog(
            title = "Select Customer",
            onDismissRequest = { showCustomerPicker = false },
            testTagValue = "warranty_customer_picker_dialog",
            dismissButton = {},
            confirmButton = {
                TextButton(
                    onClick = { showCustomerPicker = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Close") }
            }
        ) {
            OutlinedTextField(
                value = customerSearch,
                onValueChange = { customerSearch = it },
                placeholder = { Text("Search customer...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            if (matchingCustomers.isEmpty()) {
                Text(
                    text = "No customers found. Add a customer in the Customers tab first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                matchingCustomers.forEach { cust ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedCustomer?.id == cust.id) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedCustomer = cust
                                customerAddressInput = cust.address.trim()
                                alsoUpdateMasterAddress = false
                                customerError = null
                                addressError = null
                                showCustomerPicker = false
                            }
                            .testTag("warranty_pick_customer_${cust.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = cust.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (cust.address.isNotBlank()) {
                                Text(
                                    text = cust.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = "No address saved (can be entered on certificate)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Product Picker Dialog
    if (showProductPicker) {
        var productSearch by remember { mutableStateOf("") }
        val matchingProducts = remember(products, productSearch) {
            val q = productSearch.trim().lowercase()
            if (q.isBlank()) products
            else products.filter {
                it.name.lowercase().contains(q) ||
                    it.sku.lowercase().contains(q) ||
                    it.description.lowercase().contains(q)
            }
        }
        KeyboardSafeFormDialog(
            title = "Select Product",
            onDismissRequest = { showProductPicker = false },
            testTagValue = "warranty_product_picker_dialog",
            dismissButton = {},
            confirmButton = {
                TextButton(
                    onClick = { showProductPicker = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Close") }
            }
        ) {
            OutlinedTextField(
                value = productSearch,
                onValueChange = { productSearch = it },
                placeholder = { Text("Search product or SKU...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            if (matchingProducts.isEmpty()) {
                Text(
                    text = "No products found. Add a product in the Products tab first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                matchingProducts.forEach { prod ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedProduct?.id == prod.id) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedProduct = prod
                                linkedInvoice = null
                                linkedLineIndex = null
                                coveredQuantityText = "1"
                                coveredQuantityError = null
                                productError = null
                                showProductPicker = false
                            }
                            .testTag("warranty_pick_product_${prod.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = prod.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = listOfNotNull(
                                    "Unit: ${prod.unit.ifBlank { "pcs" }}",
                                    prod.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                                    prod.description.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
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
    }

    // Start Date Picker Dialog
    if (showStartDatePicker) {
        val initialMillis = remember(startDateIso) {
            WarrantyDateHelper.isoToUtcMillis(startDateIso) ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            shape = RoundedCornerShape(20.dp),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            startDateIso = WarrantyDateHelper.utcMillisToIso(millis)
                        }
                        showStartDatePicker = false
                    },
                    modifier = Modifier.testTag("warranty_date_picker_confirm")
                ) {
                    Text("Set Start Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Original Invoice Line Item Picker Dialog
    if (showInvoicePicker) {
        var invoiceSearch by remember { mutableStateOf("") }
        val matchingInvoices = remember(convertedInvoices, invoiceSearch) {
            val q = invoiceSearch.trim().lowercase()
            if (q.isBlank()) convertedInvoices
            else convertedInvoices.filter { inv ->
                inv.invoiceNumber.lowercase().contains(q) ||
                    inv.quoteNumber.lowercase().contains(q) ||
                    inv.customerName.lowercase().contains(q) ||
                    inv.items.any { it.productName.lowercase().contains(q) }
            }
        }
        KeyboardSafeFormDialog(
            title = "Select Original Invoice Item",
            onDismissRequest = { showInvoicePicker = false },
            testTagValue = "warranty_invoice_picker_dialog",
            dismissButton = {},
            confirmButton = {
                TextButton(
                    onClick = { showInvoicePicker = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Close") }
            }
        ) {
            OutlinedTextField(
                value = invoiceSearch,
                onValueChange = { invoiceSearch = it },
                placeholder = { Text("Search invoice #, customer, or item...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            if (matchingInvoices.isEmpty()) {
                Text(
                    text = "No matching converted invoices found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                matchingInvoices.forEach { inv ->
                    val invLabel = inv.invoiceNumber.ifBlank { inv.quoteNumber }
                    inv.items.forEachIndexed { lineIdx, line ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (linkedInvoice?.id == inv.id && linkedLineIndex == lineIdx) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    linkedInvoice = inv
                                    linkedLineIndex = lineIdx
                                    coveredQuantityText = WarrantyInvoiceResolver.formatQuantity(line.quantity)
                                    coveredQuantityError = null
                                    // Pre-fill customer & product snapshots from original invoice
                                    val matchedCust = customers.firstOrNull {
                                        (inv.customerId.isNotBlank() && it.id == inv.customerId) ||
                                            it.name.equals(inv.customerName, ignoreCase = true)
                                    } ?: Customer(
                                        id = inv.customerId.ifBlank { "custom_client" },
                                        name = inv.customerName,
                                        phone = inv.customerPhone,
                                        email = inv.customerEmail,
                                        address = inv.customerAddress
                                    )
                                    selectedCustomer = matchedCust
                                    customerAddressInput = inv.customerAddress.ifBlank { matchedCust.address }.trim()
                                    alsoUpdateMasterAddress = false
                                    customerError = null
                                    addressError = null

                                    val matchedProd = products.firstOrNull {
                                        (line.productId.isNotBlank() && line.productId != "custom" && it.id == line.productId) ||
                                            it.name.equals(line.productName, ignoreCase = true)
                                    }
                                    selectedProduct = Product(
                                        id = line.productId.ifBlank { matchedProd?.id.orEmpty() }.ifBlank { "custom_product" },
                                        name = line.productName,
                                        description = line.description.ifBlank { matchedProd?.description.orEmpty() },
                                        unit = line.unit.ifBlank { matchedProd?.unit.orEmpty() }.ifBlank { "pcs" },
                                        sku = matchedProd?.sku.orEmpty()
                                    )
                                    productError = null
                                    showInvoicePicker = false
                                }
                                .testTag("warranty_pick_invoice_${inv.id}_$lineIdx")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "$invLabel • ${inv.customerName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = line.productName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Qty: ${WarrantyInvoiceResolver.formatQuantity(line.quantity)} ${line.unit} • Rate: ${PdfAndWhatsAppHelper.formatCurrency(line.rate)} • Amount: ${PdfAndWhatsAppHelper.formatCurrency(line.amount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Inline Quick-Add Warranty Term Dialog
    if (showAddTermDialog) {
        WarrantyTermEditorDialog(
            initialTerm = null,
            onSave = { newTerm ->
                onCreateInlineWarrantyTerm(newTerm) { ok ->
                    if (ok) showAddTermDialog = false
                }
            },
            onDismiss = { showAddTermDialog = false }
        )
    }
}

/**
 * Product-picker-style Popup Dialog for selecting Warranty Terms & Conditions with checkboxes,
 * search bar, and "View More" full-details popup for lengthy warranty clauses.
 */
@Composable
fun WarrantyTermsPickerDialog(
    title: String,
    dialogTestTag: String,
    terms: List<WarrantyTerm>,
    selectedCount: Int,
    isTermChecked: (WarrantyTerm) -> Boolean,
    onToggleTerm: (WarrantyTerm, Boolean) -> Unit,
    onAddNewTermClick: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    val matchingTerms = remember(terms, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) terms
        else terms.filter {
            it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
        }
    }

    KeyboardSafeFormDialog(
        title = title,
        onDismissRequest = onDismiss,
        testTagValue = dialogTestTag,
        dismissButton = {
            if (onAddNewTermClick != null) {
                TextButton(
                    onClick = onAddNewTermClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${dialogTestTag}_add_term_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Term")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${dialogTestTag}_done_button")
            ) {
                Text(
                    text = if (selectedCount > 0) "${strings.common.done} ($selectedCount)" else strings.common.done,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search warranty terms & conditions...") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = bizQuoteOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${dialogTestTag}_search_input")
        )


        if (matchingTerms.isEmpty()) {
            Text(
                text = if (terms.isEmpty()) {
                    "No active warranty terms configured yet. Tap \"Add Term\" to create a warranty clause."
                } else {
                    "No matching warranty terms found."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            matchingTerms.forEach { term ->
                val checked = isTermChecked(term)
                var hasVisualOverflow by remember(term.content) { mutableStateOf(false) }
                var showDetailDialog by remember { mutableStateOf(false) }
                val showViewMore = isTermContentLengthy(term.content, hasVisualOverflow)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (checked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = if (checked) 1.5.dp else 1.dp,
                        color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleTerm(term, !checked) }
                        .testTag("warranty_pick_term_${term.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isNowChecked ->
                                onToggleTerm(term, isNowChecked)
                            },
                            modifier = Modifier.testTag("warranty_pick_term_checkbox_${term.id}")
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 6.dp)
                        ) {
                            Text(
                                text = term.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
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
                                        .clickable { showDetailDialog = true }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("warranty_pick_term_view_more_${term.id}")
                                )
                            }
                        }
                    }
                }

                if (showDetailDialog) {
                    TermConditionDetailDialog(
                        title = term.title.ifBlank { "Warranty Term Details" },
                        content = term.content,
                        badgeLabel = "Warranty Term",
                        isDefault = term.defaultSelected,
                        onDismiss = { showDetailDialog = false }
                    )
                }
            }
        }
        val termsFocusManager = LocalFocusManager.current
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search warranty terms & conditions...") },
            singleLine = true,
            keyboardOptions = doneFieldKeyboardOptions(),
            keyboardActions = doneFieldKeyboardActions(termsFocusManager),
            colors = bizQuoteOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${dialogTestTag}_search_input")
        )
    }
}

// =========================================================================
// 4. WARRANTY CERTIFICATE PREVIEW DIALOG (ADAPTIVE BOTTOM BAR)
// =========================================================================

@Composable
fun WarrantyCertificatePreviewDialog(
    warranty: WarrantyCertificate,
    businessProfile: BusinessProfile?,
    onDownloadPdf: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onDismiss: () -> Unit,
    useDialogWindow: Boolean = false,
    quotations: List<Quotation> = emptyList(),
    onEditWarranty: (() -> Unit)? = null,
    nowMillis: Long = System.currentTimeMillis(),
    onDownloadPdfWithPageMode: ((Boolean) -> Unit)? = null,
    onSendWhatsAppWithPageMode: ((Boolean) -> Unit)? = null,
    onShare: ((Boolean) -> Unit)? = null
) {
    val accentColor = Color(PdfAndWhatsAppHelper.accentColorOf(businessProfile))
    val semantic = LocalSemanticStatusColors.current
    val strings = LocalAppStrings.current
    val canEditWarranty = remember(warranty, nowMillis) {
        warranty.isEditableWithin7Days(nowMillis)
    }
    val resolvedInvoiceDetails = remember(warranty, quotations) {
        WarrantyInvoiceResolver.resolve(warranty, quotations)
    }
    val layoutMetrics = remember(warranty, businessProfile, resolvedInvoiceDetails) {
        PdfAndWhatsAppHelper.measureWarrantyLayout(
            warranty = warranty,
            businessProfile = businessProfile,
            resolvedInvoiceDetails = resolvedInvoiceDetails
        )
    }
    var fitToSinglePage by remember(warranty.id) { mutableStateOf(false) }

    val logoBitmap = remember(businessProfile?.logoBase64) {
        businessProfile?.logoBase64?.takeIf { it.isNotBlank() }?.let {
            ImageBrandingHelper.base64ToBitmap(it)?.asImageBitmap()
        }
    }
    val headerBitmap = remember(businessProfile?.headerBase64) {
        businessProfile?.headerBase64?.takeIf { it.isNotBlank() }?.let {
            ImageBrandingHelper.base64ToBitmap(it)?.asImageBitmap()
        }
    }
    val footerBitmap = remember(businessProfile?.footerBase64) {
        businessProfile?.footerBase64?.takeIf { it.isNotBlank() }?.let {
            ImageBrandingHelper.base64ToBitmap(it)?.asImageBitmap()
        }
    }
    val signatureBitmap = remember(businessProfile?.signatureBase64) {
        businessProfile?.signatureBase64?.takeIf { it.isNotBlank() }?.let {
            ImageBrandingHelper.base64ToBitmap(it)?.asImageBitmap()
        }
    }
    val hideCompanyIdentity = headerBitmap != null && businessProfile?.shouldHideCompanyIdentityBlock() == true
    val expired = warranty.isExpired()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceArgb = surfaceColor.toArgb()
    val surfaceIsLight = surfaceColor.luminance() > 0.5f

    BackHandler(enabled = !useDialogWindow, onBack = onDismiss)

    val previewScaffold: @Composable () -> Unit = {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("warranty_preview_dialog"),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .displayCutoutPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("warranty_preview_close_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.common.close)
                            }
                            Column {
                                Text(
                                    text = strings.warranty.previewCertificate,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = warranty.certificateNumber,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onEditWarranty != null && canEditWarranty) {
                                OutlinedButton(
                                    onClick = onEditWarranty,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("warranty_preview_edit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.common.edit, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (expired) semantic.dangerContainer else semantic.successContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (expired) semantic.dangerBorder else semantic.successBorder
                                )
                            ) {
                                Text(
                                    text = if (expired) "EXPIRED" else "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (expired) semantic.onDangerContainer else semantic.onSuccessContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("warranty_preview_bottom_action_bar")
                ) {
                    val density = LocalDensity.current
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)
                    ) {
                        val availableWidth = maxWidth
                        val stackVertically = availableWidth < 290.dp || density.fontScale >= 1.35f

                        @Composable
                        fun DownloadPdfActionButton(modifier: Modifier) {
                            Button(
                                onClick = {
                                    val callback = onDownloadPdfWithPageMode
                                    if (callback != null) {
                                        callback(fitToSinglePage)
                                    } else {
                                        onDownloadPdf()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = modifier
                                    .heightIn(min = 50.dp)
                                    .testTag("warranty_modal_download_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (onShare != null && !stackVertically && availableWidth < 345.dp) "PDF" else "Download PDF",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        @Composable
                        fun WhatsAppActionButton(modifier: Modifier) {
                            Button(
                                onClick = {
                                    val callback = onSendWhatsAppWithPageMode
                                    if (callback != null) {
                                        callback(fitToSinglePage)
                                    } else {
                                        onSendWhatsApp()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.whatsappContainer,
                                    contentColor = semantic.onWhatsappContainer
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = modifier
                                    .heightIn(min = 50.dp)
                                    .testTag("warranty_modal_send_whatsapp_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (stackVertically || availableWidth >= 375.dp) "Send WhatsApp" else "WhatsApp",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        @Composable
                        fun ShareActionButton() {
                            if (onShare != null) {
                                OutlinedButton(
                                    onClick = { onShare(fitToSinglePage) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(50.dp)
                                        .testTag("warranty_modal_share_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = strings.warranty.sharePdf,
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DownloadPdfActionButton(Modifier.weight(1f))
                                    ShareActionButton()
                                }
                                WhatsAppActionButton(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DownloadPdfActionButton(Modifier.weight(1f))
                                ShareActionButton()
                                WhatsAppActionButton(Modifier.weight(1f))
                            }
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Multi-page detection: Give user option to make it 1 custom-height page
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
                            .testTag("warranty_preview_exceeds_page_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (fitToSinglePage) {
                                        "1 Page (Custom Content Format)"
                                    } else {
                                        "Exceeds 1 Page (${layoutMetrics.standardPageCount} Pages • Standard A4)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("warranty_preview_page_format_label")
                                )
                            }
                            Text(
                                text = if (fitToSinglePage) {
                                    "Page format is adjusted to fit all warranty content onto 1 single continuous page (${PdfAndWhatsAppHelper.PDF_PAGE_WIDTH} × ${layoutMetrics.singlePageCustomHeight} pt)."
                                } else {
                                    "This warranty certificate spans ${layoutMetrics.standardPageCount} pages. Select \"Make 1 Page\" to adjust the page format to fit all content on a single page."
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
                                        .testTag("warranty_preview_fit_one_page_toggle")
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
                                        .testTag("warranty_preview_standard_pages_toggle")
                                )
                            }
                        }
                    }
                }

                // 7-Day Edit Window Status / Locked Notice
                if (onEditWarranty != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (canEditWarranty) semantic.infoContainer else semantic.neutralContainer,
                        border = BorderStroke(
                            1.dp,
                            if (canEditWarranty) semantic.infoBorder else semantic.neutralBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(
                                if (canEditWarranty) "warranty_preview_edit_window_banner"
                                else "warranty_preview_edit_locked_banner"
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (canEditWarranty) Icons.Rounded.Schedule else Icons.Rounded.Lock,
                                contentDescription = if (canEditWarranty) "Edit window open" else "Editing locked",
                                tint = if (canEditWarranty) semantic.onInfoContainer else semantic.onNeutralContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (canEditWarranty) {
                                    warranty.editWindowStatusLabel(nowMillis)
                                } else {
                                    "Editing unavailable — warranty certificates can only be edited within 7 days of creation."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (canEditWarranty) semantic.onInfoContainer else semantic.onNeutralContainer
                            )
                        }
                    }
                }

                // Formal Document Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Optional Custom Header Banner — full-width edge-to-edge at top matching exported PDF
                        if (headerBitmap != null) {
                            val bannerAspect = (
                                headerBitmap.width.toFloat() / headerBitmap.height.toFloat().coerceAtLeast(1f)
                                ).coerceAtLeast(3f)
                            Image(
                                bitmap = headerBitmap,
                                contentDescription = "Warranty header banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(bannerAspect)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {

                        // Issuer Company Header
                        if (hideCompanyIdentity) {
                            Column {
                                Text(
                                    text = "WARRANTY CERTIFICATE",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    // The accents are dark, so they are not readable on a dark sheet
                                    color = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) accentColor else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Certificate #: ${warranty.certificateNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (logoBitmap != null) {
                                    Image(
                                        bitmap = logoBitmap,
                                        contentDescription = "Business logo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = businessProfile?.businessName?.ifBlank { "BizQuote Studio" } ?: "BizQuote Studio",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val subLine = listOfNotNull(
                                        businessProfile?.phone?.takeIf { it.isNotBlank() },
                                        businessProfile?.email?.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    if (subLine.isNotBlank()) {
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Coverage Highlight Strip
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accentColor,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "DURATION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = warranty.durationLabel(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "START DATE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = WarrantyDateHelper.formatDisplayDate(warranty.startDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "EXPIRY DATE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = WarrantyDateHelper.formatDisplayDate(warranty.expiryDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Customer Snapshot
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "ISSUED TO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = buildString {
                                        append(warranty.customerName)
                                        if (warranty.customerCompanyName.isNotBlank()) {
                                            append(" (${warranty.customerCompanyName})")
                                        }
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (warranty.customerAddress.isNotBlank()) {
                                    Text(
                                        text = warranty.customerAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                val contactLine = listOfNotNull(
                                    warranty.customerPhone.takeIf { it.isNotBlank() },
                                    warranty.customerEmail.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (contactLine.isNotBlank()) {
                                    Text(
                                        text = contactLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Covered Product Snapshot
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "COVERED PRODUCT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = warranty.productName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                val prodMeta = listOfNotNull(
                                    warranty.productSku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                                    warranty.productUnit.takeIf { it.isNotBlank() }?.let { "Unit: $it" },
                                    "Issued: ${WarrantyDateHelper.formatDisplayDate(warranty.issueDate)}"
                                ).joinToString(" • ")
                                Text(
                                    text = prodMeta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (warranty.productDescription.isNotBlank()) {
                                    Text(
                                        text = warranty.productDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (warranty.notes.isNotBlank()) {
                                    Text(
                                        text = "Notes: ${warranty.notes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                WarrantyInvoiceDetailsGrid(details = resolvedInvoiceDetails)
                            }
                        }

                        // Snapshotted Warranty Terms
                        if (warranty.selectedWarrantyTerms.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "WARRANTY TERMS & CONDITIONS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                                warranty.selectedWarrantyTerms.forEachIndexed { idx, clause ->
                                    Text(
                                        text = "${idx + 1}. $clause",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Signature
                        if (signatureBitmap != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(
                                        bitmap = signatureBitmap,
                                        contentDescription = "Authorized signature",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .width(120.dp)
                                            .height(44.dp)
                                    )
                                    Text(
                                        text = "Authorized Signatory",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        }

                        // Optional Custom Footer Banner — full-width edge-to-edge at bottom matching exported PDF
                        if (footerBitmap != null) {
                            val footerAspect = (
                                footerBitmap.width.toFloat() / footerBitmap.height.toFloat().coerceAtLeast(1f)
                                ).coerceAtLeast(4f)
                            Image(
                                bitmap = footerBitmap,
                                contentDescription = "Warranty footer banner",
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
