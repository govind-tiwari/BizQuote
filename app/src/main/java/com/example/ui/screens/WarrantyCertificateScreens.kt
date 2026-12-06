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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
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
import com.example.data.Customer
import com.example.data.EntitlementSummary
import com.example.data.Product
import com.example.data.QuotaPolicyHelper
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyDateHelper
import com.example.data.WarrantyTerm
import com.example.ui.components.ActionableErrorCard
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.FieldErrorText
import com.example.ui.components.SkeletonCardList
import com.example.ui.components.ValidationErrorBanner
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
            shape = RoundedCornerShape(14.dp),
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
                    Text("Add", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when (warrantyTermsState) {
            is UiState.Loading -> SkeletonCardList(count = 3)
            is UiState.Error -> ActionableErrorCard(
                errorMessage = warrantyTermsState.message,
                onRetry = onRetry
            )
            is UiState.Success -> {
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
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(terms, key = { it.id }) { term ->
                            val semantic = LocalSemanticStatusColors.current
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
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
                                                    shape = RoundedCornerShape(50),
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
                                                        shape = RoundedCornerShape(50),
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
                                                    contentDescription = "Edit warranty term",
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
                                                    contentDescription = "Delete warranty term",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = term.content,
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
            confirmButtonText = "Delete",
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
    var title by remember(initialTerm?.id) { mutableStateOf(initialTerm?.title.orEmpty()) }
    var content by remember(initialTerm?.id) { mutableStateOf(initialTerm?.content.orEmpty()) }
    var defaultSelected by remember(initialTerm?.id) { mutableStateOf(initialTerm?.defaultSelected ?: true) }
    var isActive by remember(initialTerm?.id) { mutableStateOf(initialTerm?.isActive ?: true) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var contentError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialTerm == null) "Add Warranty Term" else "Edit Warranty Term",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Switch(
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
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        modifier = Modifier.testTag("warranty_term_active_switch")
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanContent = content.trim()
                    if (cleanTitle.isEmpty()) {
                        titleError = "Title is required."
                        return@Button
                    }
                    if (cleanContent.isEmpty()) {
                        contentError = "Clause text is required."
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
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_warranty_term_button")
            ) {
                Text("Save Clause", fontWeight = FontWeight.SemiBold)
            }
        }
    )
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
    onRetry: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var warrantyToDelete by remember { mutableStateOf<WarrantyCertificate?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val semantic = LocalSemanticStatusColors.current

    val query = searchQuery.trim().lowercase()
    val filteredWarranties = remember(warrantiesState, query) {
        val list = (warrantiesState as? UiState.Success)?.data.orEmpty()
        if (query.isBlank()) list
        else list.filter { w ->
            w.certificateNumber.lowercase().contains(query) ||
                w.customerName.lowercase().contains(query) ||
                w.productName.lowercase().contains(query) ||
                w.customerAddress.lowercase().contains(query)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("warranty_certificates_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Independent Warranty Allowance Status Card
        item(key = "warranty_allowance_header") {
            Surface(
                shape = RoundedCornerShape(14.dp),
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

        // Search box
        item(key = "warranty_search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search certificate #, customer, or product...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("warranty_search_input")
            )
        }

        when (warrantiesState) {
            is UiState.Loading -> {
                item(key = "warranties_loading") {
                    SkeletonCardList(count = 3, showActionBar = true)
                }
            }
            is UiState.Error -> {
                item(key = "warranties_error") {
                    ActionableErrorCard(
                        errorMessage = warrantiesState.message,
                        onRetry = onRetry
                    )
                }
            }
            is UiState.Success -> {
                if (filteredWarranties.isEmpty()) {
                    item(key = "warranties_empty") {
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
                                    text = if (query.isBlank()) "No Warranty Certificates Yet" else "No Matching Certificates",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (query.isBlank()) {
                                        "Issue branded warranty certificates for any customer and product with custom duration and warranty terms."
                                    } else {
                                        "Try searching with a different certificate number, customer, or product name."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (query.isBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = if (entitlementSummary.canCreateWarranty) onCreateWarrantyClick else onUpgradeClick,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (entitlementSummary.canCreateWarranty) {
                                                "Create Warranty Certificate"
                                            } else {
                                                "Upgrade to Monthly Premium"
                                            },
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredWarranties, key = { it.id }) { warranty ->
                        val expired = warranty.isExpired()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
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
                                        shape = RoundedCornerShape(50),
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

                                    IconButton(
                                        onClick = {
                                            deleteError = null
                                            warrantyToDelete = warranty
                                        },
                                        modifier = Modifier.testTag("warranty_card_delete_${warranty.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete warranty certificate",
                                            tint = MaterialTheme.colorScheme.error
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

    warrantyToDelete?.let { target ->
        DestructiveConfirmationDialog(
            title = "Delete Warranty Certificate?",
            message = "Deleting this certificate removes it from your list permanently. Deleting a certificate does not restore monthly warranty usage.",
            affectedItemLabel = "${target.certificateNumber} — ${target.customerName}",
            confirmButtonText = "Delete",
            isProcessing = isDeleting,
            errorMessage = deleteError,
            onConfirm = {
                isDeleting = true
                deleteError = null
                onDeleteWarranty(target.id) { res ->
                    isDeleting = false
                    if (res.isSuccess) {
                        warrantyToDelete = null
                    } else {
                        deleteError = res.exceptionOrNull()?.message ?: "Could not delete warranty certificate."
                    }
                }
            },
            onDismiss = {
                if (!isDeleting) {
                    warrantyToDelete = null
                    deleteError = null
                }
            }
        )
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
    ) -> Unit
) {
    BackHandler(enabled = !isSubmitting) { onBack() }

    val keyboardController = LocalSoftwareKeyboardController.current
    val todayIso = remember { WarrantyDateHelper.todayIsoIst() }
    val idempotencyKey = remember { "wc_${UUID.randomUUID().toString().replace("-", "").take(24)}" }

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
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "New Warranty Certificate",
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
                                    prod.unit.takeIf { it.isNotBlank() }?.let { "Unit: $it" }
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

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuotaPolicyHelper.WARRANTY_DURATION_PRESETS.forEach { yrs ->
                            val selected = !isCustomDuration && selectedDurationYears == yrs
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    isCustomDuration = false
                                    selectedDurationYears = yrs
                                    durationError = null
                                },
                                label = { Text(if (yrs == 1) "1 Year" else "$yrs Years") },
                                modifier = Modifier.testTag("warranty_duration_chip_$yrs")
                            )
                        }
                        FilterChip(
                            selected = isCustomDuration,
                            onClick = {
                                isCustomDuration = true
                                durationError = null
                            },
                            label = { Text("Custom") },
                            modifier = Modifier.testTag("warranty_duration_chip_custom")
                        )
                    }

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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "4. Warranty Terms & Conditions",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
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

                    if (activeWarrantyTerms.isEmpty()) {
                        Text(
                            text = "No active warranty terms configured yet. Tap \"Add Term\" to create warranty-specific terms (separate from quotation terms).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        activeWarrantyTerms.forEach { term ->
                            val isChecked = selectedTermIds.contains(term.id)
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (isChecked) selectedTermIds.remove(term.id)
                                        else selectedTermIds.add(term.id)
                                    }
                                    .padding(vertical = 4.dp)
                                    .testTag("warranty_builder_term_${term.id}")
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked && !selectedTermIds.contains(term.id)) selectedTermIds.add(term.id)
                                        else if (!checked) selectedTermIds.remove(term.id)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f).padding(top = 10.dp)) {
                                    Text(
                                        text = term.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = term.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_notes_input")
                    )
                }
            }

            // Submit Button
            Button(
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
                    if (hasError || cust == null || prod == null) {
                        formError = "Please complete all required fields above."
                        return@Button
                    }

                    val chosenClauses = activeWarrantyTerms
                        .filter { selectedTermIds.contains(it.id) }
                        .map { it.formattedClause() }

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
                        productUnit = prod.unit.ifBlank { "pcs" },
                        durationYears = effectiveDurationYears,
                        issueDate = todayIso,
                        startDate = startDateIso,
                        expiryDate = expiryIso,
                        selectedWarrantyTerms = chosenClauses,
                        notes = notes.trim(),
                        status = "ACTIVE",
                        idempotencyKey = idempotencyKey
                    )
                    onSubmitWarranty(cert, idempotencyKey, alsoUpdateMasterAddress, cust)
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("warranty_create_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Issuing Warranty Certificate...", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Create Warranty Certificate", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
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
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Select Customer", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customerSearch,
                        onValueChange = { customerSearch = it },
                        placeholder = { Text("Search customer...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (matchingCustomers.isEmpty()) {
                        Text(
                            text = "No customers found. Add a customer in the Customers tab first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(matchingCustomers, key = { it.id }) { cust ->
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
                                            // Prefill customer's saved address (or empty for entry)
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
                                            fontWeight = FontWeight.SemiBold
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
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) { Text("Close") }
            }
        )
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
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Select Product", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = productSearch,
                        onValueChange = { productSearch = it },
                        placeholder = { Text("Search product or SKU...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (matchingProducts.isEmpty()) {
                        Text(
                            text = "No products found. Add a product in the Products tab first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(matchingProducts, key = { it.id }) { prod ->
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
                                            productError = null
                                            showProductPicker = false
                                        }
                                        .testTag("warranty_pick_product_${prod.id}")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = prod.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (prod.sku.isNotBlank() || prod.description.isNotBlank()) {
                                            Text(
                                                text = listOfNotNull(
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
                }
            },
            confirmButton = {
                TextButton(onClick = { showProductPicker = false }) { Text("Close") }
            }
        )
    }

    // Start Date Picker Dialog
    if (showStartDatePicker) {
        val initialMillis = remember(startDateIso) {
            WarrantyDateHelper.isoToUtcMillis(startDateIso) ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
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

// =========================================================================
// 4. WARRANTY CERTIFICATE PREVIEW DIALOG (ADAPTIVE BOTTOM BAR)
// =========================================================================

@Composable
fun WarrantyCertificatePreviewDialog(
    warranty: WarrantyCertificate,
    businessProfile: BusinessProfile?,
    onDownloadPdf: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticStatusColors.current
    val logoBitmap = remember(businessProfile?.logoBase64) {
        businessProfile?.logoBase64?.takeIf { it.isNotBlank() }?.let {
            ImageBrandingHelper.base64ToBitmap(it)?.asImageBitmap()
        }
    }
    val signatureBitmap = remember(businessProfile?.signatureBase64) {
        businessProfile?.signatureBase64?.takeIf { it.isNotBlank() }?.let {
            ImageBrandingHelper.base64ToBitmap(it)?.asImageBitmap()
        }
    }
    val expired = warranty.isExpired()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceArgb = surfaceColor.toArgb()
    val surfaceIsLight = surfaceColor.luminance() > 0.5f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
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
                                Icon(Icons.Rounded.Close, contentDescription = "Close warranty preview")
                            }
                            Column {
                                Text(
                                    text = "Warranty Certificate",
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
                        Surface(
                            shape = RoundedCornerShape(50),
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
                                onClick = onDownloadPdf,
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
                                    text = "Download PDF",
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
                                onClick = onSendWhatsApp,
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
                                    imageVector = Icons.Rounded.Share,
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

                        if (stackVertically) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DownloadPdfActionButton(Modifier.fillMaxWidth())
                                WhatsAppActionButton(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DownloadPdfActionButton(Modifier.weight(1f))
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
                // Formal Document Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Issuer Company Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (logoBitmap != null) {
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = "Business logo",
                                    contentScale = ContentScale.Crop,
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Coverage Highlight Strip
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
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
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = warranty.durationLabel(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "START DATE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = WarrantyDateHelper.formatDisplayDate(warranty.startDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "EXPIRY DATE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = WarrantyDateHelper.formatDisplayDate(warranty.expiryDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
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
                }
            }
        }
    }
}
