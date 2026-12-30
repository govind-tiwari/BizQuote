package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackupMetadataHelper
import com.example.data.BusinessProfile
import com.example.data.CloudBackupSnapshot
import com.example.data.Customer
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.TermCondition
import com.example.data.WarrantyTerm
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.ValidationErrorBanner
import com.example.ui.theme.LocalSemanticStatusColors
import com.example.util.AppErrorHandler
import com.example.util.DataBackupHelper
import com.example.util.LocalBackupExportResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PendingRestoreRequest(
    val sourceLabel: String,
    val jsonPayload: String
)

// DataBackupHelper returns an app storage path when it could not write to Downloads
private fun LocalBackupExportResult.savedLocationText(): String =
    if (savedDisplayPath.startsWith("Downloads/")) {
        "Saved: $savedDisplayPath"
    } else {
        "Saved in app storage only. If you uninstall the app, this backup is lost. Use Save As or Share File to keep a copy."
    }

@Composable
fun DataBackupCenterDialog(
    userId: String,
    businessProfile: BusinessProfile?,
    customers: List<Customer>,
    products: List<Product>,
    terms: List<TermCondition>,
    quotations: List<Quotation>,
    cloudBackups: List<CloudBackupSnapshot>,
    onCreateCloudBackup: (String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onRestoreFromJson: (String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    warrantyTerms: List<WarrantyTerm> = emptyList(),
    onFetchCloudBackupPayload: ((CloudBackupSnapshot, onLoaded: (String) -> Unit, onError: (String) -> Unit) -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Data Backup & Restore",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Save a copy of your data on this device or in your account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DataBackupAndCloudSectionCard(
                    userId = userId,
                    businessProfile = businessProfile,
                    customers = customers,
                    products = products,
                    terms = terms,
                    quotations = quotations,
                    cloudBackups = cloudBackups,
                    onCreateCloudBackup = onCreateCloudBackup,
                    onDeleteCloudBackup = onDeleteCloudBackup,
                    onRestoreFromJson = onRestoreFromJson,
                    onShowMessage = onShowMessage,
                    warrantyTerms = warrantyTerms,
                    onFetchCloudBackupPayload = onFetchCloudBackupPayload
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("close_backup_dialog_button")
            ) {
                Text("Done")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataBackupAndCloudSectionCard(
    userId: String,
    businessProfile: BusinessProfile?,
    customers: List<Customer>,
    products: List<Product>,
    terms: List<TermCondition>,
    quotations: List<Quotation>,
    cloudBackups: List<CloudBackupSnapshot>,
    onCreateCloudBackup: (String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onRestoreFromJson: (String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    warrantyTerms: List<WarrantyTerm> = emptyList(),
    isDataLoaded: Boolean = true,
    onFetchCloudBackupPayload: ((CloudBackupSnapshot, onLoaded: (String) -> Unit, onError: (String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val semanticColors = LocalSemanticStatusColors.current
    val defaultCloudLabel = remember {
        val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        "Cloud Backup • $stamp"
    }
    var cloudBackupLabel by remember { mutableStateOf(defaultCloudLabel) }
    var lastLocalExport by remember(userId) { mutableStateOf<LocalBackupExportResult?>(null) }
    var localBackupStatusInfo by remember(userId) {
        mutableStateOf(DataBackupHelper.getLatestLocalBackupInfo(context, userId))
    }
    var pendingDeleteSnapshot by remember { mutableStateOf<CloudBackupSnapshot?>(null) }
    var pendingRestoreRequest by remember { mutableStateOf<PendingRestoreRequest?>(null) }
    var localError by remember(userId) { mutableStateOf<String?>(null) }
    var cloudError by remember(userId) { mutableStateOf<String?>(null) }
    var emptySnapshotId by remember(userId) { mutableStateOf<String?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var isCreatingCloudBackup by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var loadingSnapshotId by remember { mutableStateOf<String?>(null) }
    var showAllCloudSnapshots by remember { mutableStateOf(false) }

    fun isReadyToExport(): Boolean {
        localError = if (isDataLoaded) null else "Your data has not loaded completely. Check your internet connection and try again."
        return isDataLoaded
    }

    // SAF Launcher 1: Save Backup File As... (.json) to user-selected folder in Local Storage
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri ->
        if (targetUri != null) {
            localError = null
            val json = DataBackupHelper.serializeWorkspaceToJson(
                userId = userId,
                businessProfile = businessProfile,
                customers = customers,
                products = products,
                terms = terms,
                quotations = quotations,
                includeBannerImages = true,
                warrantyTerms = warrantyTerms
            )
            val res = DataBackupHelper.writeBackupToDocumentUri(context, targetUri, json)
            res.onSuccess {
                onShowMessage("Backup saved to the file that you selected.")
            }.onFailure { err ->
                localError = AppErrorHandler.mapException(err, "save backup file").userSummary
            }
        }
    }

    // SAF Launcher 2: Restore Backup from Local Storage (.json file picker) — gated by confirmation
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri != null) {
            localError = null
            val readRes = DataBackupHelper.readBackupFromDocumentUri(context, sourceUri)
            readRes.onSuccess { jsonContent ->
                pendingRestoreRequest = PendingRestoreRequest(
                    sourceLabel = sourceUri.lastPathSegment?.substringAfterLast('/') ?: "Selected backup file (.json)",
                    jsonPayload = jsonContent
                )
            }.onFailure { err ->
                localError = AppErrorHandler.mapException(err, "import backup file").userSummary
            }
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("data_backup_center_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header & Whole Workspace Summary Counts
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Data Backup & Restore",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Included: business info, customers, products, quotation and invoice terms, warranty terms (${warrantyTerms.size}), and quotations and invoices with their received amounts and due dates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Not included: issued warranty certificates, plan and payment history, original creation dates, and appearance settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("backup_not_included_text")
                )
            }

            // Live Dataset Summary Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BackupCountStat("Customers", customers.size)
                    BackupCountStat("Products", products.size)
                    BackupCountStat("Terms", terms.size)
                    BackupCountStat("Quotes", quotations.size)
                }
            }

            // =========================================================================
            // 1. LOCAL STORAGE BACKUP & RESTORE
            // =========================================================================
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Local Device Backup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Save a JSON file to Downloads or to a folder that you select. It includes your logo, signature, header and footer images.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ValidationErrorBanner(message = localError, testTagValue = "local_backup_error")

                    // Primary Local Backup Action
                    Button(
                        onClick = {
                            if (!isReadyToExport()) return@Button
                            val res = DataBackupHelper.exportBackupToLocalStorage(
                                context = context,
                                userId = userId,
                                businessProfile = businessProfile,
                                customers = customers,
                                products = products,
                                terms = terms,
                                quotations = quotations,
                                warrantyTerms = warrantyTerms
                            )
                            res.onSuccess { export ->
                                lastLocalExport = export
                                localBackupStatusInfo = DataBackupHelper.getLatestLocalBackupInfo(context, userId)
                                onShowMessage("${export.savedLocationText()} (${export.summaryText}, ${warrantyTerms.size} Warranty Terms)")
                            }.onFailure { err ->
                                localError = AppErrorHandler.mapException(err, "save local backup").userSummary
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("backup_to_local_storage_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Backup to Device")
                    }

                    // Secondary Local Actions: Choose Folder ("Save As") & Import File
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!isReadyToExport()) return@OutlinedButton
                                createDocumentLauncher.launch(DataBackupHelper.buildBackupFileName())
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_local_backup_as_button")
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save As...", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("restore_from_local_file_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Quick Share + Restore Latest Local Backup
                    if (lastLocalExport != null || localBackupStatusInfo != null) {
                        Surface(
                            color = semanticColors.successContainer,
                            border = BorderStroke(1.dp, semanticColors.successBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = semanticColors.onSuccessContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = lastLocalExport?.savedLocationText()
                                            ?: localBackupStatusInfo.orEmpty(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semanticColors.onSuccessContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (lastLocalExport != null) {
                                        TextButton(
                                            onClick = {
                                                DataBackupHelper.shareBackupFile(context, lastLocalExport!!)
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Share File", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            localError = null
                                            val latestRes = DataBackupHelper.readLatestLocalBackup(context, userId)
                                            latestRes.onSuccess { json ->
                                                pendingRestoreRequest = PendingRestoreRequest(
                                                    sourceLabel = localBackupStatusInfo ?: "Latest local backup",
                                                    jsonPayload = json
                                                )
                                            }.onFailure { err ->
                                                localError = AppErrorHandler.mapException(err, "read local backup").userSummary
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("quick_restore_latest_local_button")
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restore Latest Local", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 2. CLOUD BACKUP & RESTORE (FIREBASE CLOUD SNAPSHOT VAULT)
            // =========================================================================
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cloud Snapshot Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Save a copy of your data in your account and restore it on any device where you sign in. This needs an internet connection. If the copy is too large, the logo, signature, header and footer images are left out.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = cloudBackupLabel,
                        onValueChange = { cloudBackupLabel = it },
                        label = { Text("Snapshot Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_backup_label_input")
                    )

                    ValidationErrorBanner(message = cloudError, testTagValue = "cloud_backup_error")

                    Button(
                        onClick = {
                            val labelToUse = cloudBackupLabel.trim().ifBlank {
                                val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                "Cloud Backup • $stamp"
                            }
                            cloudError = null
                            isCreatingCloudBackup = true
                            onCreateCloudBackup(
                                labelToUse,
                                {
                                    isCreatingCloudBackup = false
                                    val nextStamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                    cloudBackupLabel = "Cloud Backup • $nextStamp"
                                },
                                { message ->
                                    isCreatingCloudBackup = false
                                    cloudError = message
                                }
                            )
                        },
                        enabled = !isCreatingCloudBackup,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("create_cloud_backup_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isCreatingCloudBackup) "Saving..." else "Save Cloud Snapshot")
                    }

                    if (cloudBackups.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Saved Snapshots (${cloudBackups.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (cloudBackups.size > 5) {
                                TextButton(
                                    onClick = { showAllCloudSnapshots = !showAllCloudSnapshots },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("toggle_all_cloud_backups_button")
                                ) {
                                    Text(
                                        text = if (showAllCloudSnapshots) "Show recent 5" else "Show all (${cloudBackups.size})",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        val visibleSnapshots = if (showAllCloudSnapshots) cloudBackups else cloudBackups.take(5)
                        visibleSnapshots.forEach { snap ->
                            val dateStr = remember(snap.createdAt) {
                                snap.createdAt?.toDate()?.let {
                                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(it)
                                } ?: "Just now"
                            }
                            val imagesLeftOut = remember(snap.id, snap.hasImages, snap.backupJson) {
                                BackupMetadataHelper.areImagesLeftOut(snap)
                            }
                            val sizeLabel = remember(snap.id, snap.payloadSizeBytes, snap.backupJson) {
                                BackupMetadataHelper.formattedSizeLabel(snap)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = snap.backupLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${snap.customersCount} Customers • ${snap.productsCount} Products • ${snap.termsCount} Terms • ${snap.quotationsCount} Quotes",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semanticColors.onSuccessContainer
                                        )
                                        Text(
                                            text = buildString {
                                                append(dateStr)
                                                if (sizeLabel.isNotBlank()) append(" • $sizeLabel")
                                                if (imagesLeftOut) append(" • Without images")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val isLoadingThis = loadingSnapshotId == snap.id
                                        OutlinedButton(
                                            enabled = loadingSnapshotId == null,
                                            onClick = {
                                                cloudError = null
                                                emptySnapshotId = null
                                                if (snap.backupJson.isNotBlank()) {
                                                    pendingRestoreRequest = PendingRestoreRequest(
                                                        sourceLabel = snap.backupLabel,
                                                        jsonPayload = snap.backupJson
                                                    )
                                                } else if (onFetchCloudBackupPayload != null) {
                                                    loadingSnapshotId = snap.id
                                                    onFetchCloudBackupPayload(
                                                        snap,
                                                        { json ->
                                                            loadingSnapshotId = null
                                                            pendingRestoreRequest = PendingRestoreRequest(
                                                                sourceLabel = snap.backupLabel,
                                                                jsonPayload = json
                                                            )
                                                        },
                                                        { err ->
                                                            loadingSnapshotId = null
                                                            cloudError = err
                                                        }
                                                    )
                                                } else {
                                                    emptySnapshotId = snap.id
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("restore_cloud_backup_${snap.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.CloudDownload,
                                                contentDescription = "Restore Cloud Backup",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isLoadingThis) "Loading..." else "Restore",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }

                                        IconButton(
                                            onClick = { pendingDeleteSnapshot = snap },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("delete_cloud_backup_${snap.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete Cloud Backup",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (emptySnapshotId == snap.id) {
                                Text(
                                    text = "This cloud snapshot is empty and cannot be restored.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("restore_cloud_backup_error_${snap.id}")
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No cloud snapshots saved yet. Tap 'Save Cloud Snapshot' to create a restore point.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    pendingRestoreRequest?.let { restoreReq ->
        DestructiveConfirmationDialog(
            title = "Confirm workspace restore",
            message = "Your business info and all records that match the backup are replaced, so later changes to them are lost. Missing records are added, and new quotations use your plan quota. Other records stay. Keep the phone online. This action cannot be undone.",
            affectedItemLabel = restoreReq.sourceLabel,
            confirmButtonText = "Restore",
            isProcessing = isRestoring,
            errorMessage = restoreError,
            onConfirm = {
                restoreError = null
                isRestoring = true
                onRestoreFromJson(
                    restoreReq.jsonPayload,
                    {
                        isRestoring = false
                        pendingRestoreRequest = null
                    },
                    { message ->
                        isRestoring = false
                        restoreError = message
                    }
                )
            },
            onDismiss = {
                restoreError = null
                pendingRestoreRequest = null
            }
        )
    }

    pendingDeleteSnapshot?.let { snap ->
        DestructiveConfirmationDialog(
            title = "Confirm deletion",
            message = "Are you sure you want to permanently delete this cloud backup snapshot? This action cannot be undone.",
            affectedItemLabel = snap.backupLabel,
            confirmButtonText = "Delete",
            onConfirm = {
                onDeleteCloudBackup(snap.id)
                pendingDeleteSnapshot = null
            },
            onDismiss = { pendingDeleteSnapshot = null }
        )
    }
}

@Composable
private fun BackupCountStat(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
