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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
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
import com.example.data.BusinessProfile
import com.example.data.CloudBackupSnapshot
import com.example.data.Customer
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.TermCondition
import com.example.ui.components.DestructiveConfirmationDialog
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

@Composable
fun DataBackupCenterDialog(
    userId: String,
    businessProfile: BusinessProfile?,
    customers: List<Customer>,
    products: List<Product>,
    terms: List<TermCondition>,
    quotations: List<Quotation>,
    cloudBackups: List<CloudBackupSnapshot>,
    onCreateCloudBackup: (String) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onRestoreFromJson: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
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
                        text = "Save or restore your workspace locally or via Cloud Vault",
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
                    onShowMessage = onShowMessage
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
    onCreateCloudBackup: (String) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onRestoreFromJson: (String) -> Unit,
    onShowMessage: (String) -> Unit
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
    var showAllCloudSnapshots by remember { mutableStateOf(false) }

    // SAF Launcher 1: Save Backup File As... (.json) to user-selected folder in Local Storage
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri ->
        if (targetUri != null) {
            val json = DataBackupHelper.serializeWorkspaceToJson(
                userId = userId,
                businessProfile = businessProfile,
                customers = customers,
                products = products,
                terms = terms,
                quotations = quotations,
                includeBannerImages = true
            )
            val res = DataBackupHelper.writeBackupToDocumentUri(context, targetUri, json)
            res.onSuccess {
                onShowMessage("Full data backup saved to selected local storage file!")
            }.onFailure { err ->
                onShowMessage(AppErrorHandler.mapException(err, "save backup file").userSummary)
            }
        }
    }

    // SAF Launcher 2: Restore Backup from Local Storage (.json file picker) — gated by confirmation
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri != null) {
            val readRes = DataBackupHelper.readBackupFromDocumentUri(context, sourceUri)
            readRes.onSuccess { jsonContent ->
                pendingRestoreRequest = PendingRestoreRequest(
                    sourceLabel = sourceUri.lastPathSegment?.substringAfterLast('/') ?: "Selected backup file (.json)",
                    jsonPayload = jsonContent
                )
            }.onFailure { err ->
                onShowMessage(AppErrorHandler.mapException(err, "import backup file").userSummary)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Full Data Backup & Restore",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Back up or restore your Business Info, Customers, Products, Terms & Quotations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = semanticColors.successContainer,
                    border = BorderStroke(1.dp, semanticColors.successBorder),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = semanticColors.onSuccessContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Cloud Synced",
                            style = MaterialTheme.typography.labelSmall,
                            color = semanticColors.onSuccessContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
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
                                Icons.Default.Storage,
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
                                text = "Save a JSON backup file to Downloads or pick a folder.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Primary Local Backup Action
                    Button(
                        onClick = {
                            val res = DataBackupHelper.exportBackupToLocalStorage(
                                context = context,
                                userId = userId,
                                businessProfile = businessProfile,
                                customers = customers,
                                products = products,
                                terms = terms,
                                quotations = quotations
                            )
                            res.onSuccess { export ->
                                lastLocalExport = export
                                localBackupStatusInfo = DataBackupHelper.getLatestLocalBackupInfo(context, userId)
                                onShowMessage("Full backup saved to ${export.savedDisplayPath}")
                            }.onFailure { err ->
                                onShowMessage(AppErrorHandler.mapException(err, "save local backup").userSummary)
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
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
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
                                createDocumentLauncher.launch(DataBackupHelper.buildBackupFileName())
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_local_backup_as_button")
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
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
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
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
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = semanticColors.onSuccessContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = lastLocalExport?.let { "Saved: ${it.savedDisplayPath}" }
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
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Share File", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            val latestRes = DataBackupHelper.readLatestLocalBackup(context, userId)
                                            latestRes.onSuccess { json ->
                                                pendingRestoreRequest = PendingRestoreRequest(
                                                    sourceLabel = localBackupStatusInfo ?: "Latest local backup",
                                                    jsonPayload = json
                                                )
                                            }.onFailure { err ->
                                                onShowMessage(AppErrorHandler.mapException(err, "read local backup").userSummary)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("quick_restore_latest_local_button")
                                    ) {
                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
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
                                Icons.Default.CloudUpload,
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
                                text = "Save point-in-time cloud snapshots and restore anytime across devices.",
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

                    Button(
                        onClick = {
                            val labelToUse = cloudBackupLabel.trim().ifBlank {
                                val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                "Cloud Backup • $stamp"
                            }
                            onCreateCloudBackup(labelToUse)
                            val nextStamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                            cloudBackupLabel = "Cloud Backup • $nextStamp"
                        },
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
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Cloud Snapshot")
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
                                    Icons.Default.History,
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
                                            text = dateStr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = {
                                                if (snap.backupJson.isNotBlank()) {
                                                    pendingRestoreRequest = PendingRestoreRequest(
                                                        sourceLabel = snap.backupLabel,
                                                        jsonPayload = snap.backupJson
                                                    )
                                                } else {
                                                    onShowMessage("This cloud snapshot payload is empty.")
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("restore_cloud_backup_${snap.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.CloudDownload,
                                                contentDescription = "Restore Cloud Backup",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restore", style = MaterialTheme.typography.labelMedium)
                                        }

                                        IconButton(
                                            onClick = { pendingDeleteSnapshot = snap },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("delete_cloud_backup_${snap.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete Cloud Backup",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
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
            message = "Restoring this backup will overwrite your current business profile, customers, products, terms, and quotations with the saved snapshot. This action cannot be undone.",
            affectedItemLabel = restoreReq.sourceLabel,
            confirmButtonText = "Restore",
            onConfirm = {
                onRestoreFromJson(restoreReq.jsonPayload)
                pendingRestoreRequest = null
            },
            onDismiss = { pendingRestoreRequest = null }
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
