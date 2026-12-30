package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ads.AdsManager
import com.example.ads.findActivity
import com.example.data.AccentPalette
import com.example.data.BusinessProfile
import com.example.data.CloudBackupSnapshot
import com.example.data.CurrencyConfig
import com.example.data.Customer
import com.example.data.EntitlementSummary
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuotaPolicyHelper
import com.example.data.RazorpayPayment
import com.example.data.TermCondition
import com.example.data.UiState
import com.example.data.WarrantyTerm
import com.example.ui.components.DestructiveConfirmationDialog
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.ui.components.FieldErrorText
import com.example.ui.components.LeftEdgeBackSwipeBox
import com.example.ui.components.PremiumExpiredBadge
import com.example.ui.components.PremiumIdentityBadge
import com.example.ui.components.ValidationErrorBanner
import com.example.ui.components.doneFieldKeyboardActions
import com.example.ui.components.doneFieldKeyboardOptions
import com.example.ui.components.nextFieldKeyboardActions
import com.example.ui.components.nextFieldKeyboardOptions
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.FontOption
import com.example.ui.theme.Ink950
import com.example.ui.theme.LocalSemanticStatusColors
import com.example.ui.theme.UserAppearanceState
import com.example.util.AppErrorHandler
import com.example.util.FormValidators
import com.example.util.ImageBrandingHelper
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.SupportCategory
import com.example.util.SupportHelper
import com.example.util.SupportRequestDraft

private object SupportContact {
    const val WHATSAPP_DISPLAY = SupportHelper.WHATSAPP_DISPLAY
    const val WHATSAPP_URL = SupportHelper.WHATSAPP_BASE_URL
    const val PHONE_DISPLAY = SupportHelper.PHONE_DISPLAY
    const val PHONE_TEL_URL = SupportHelper.PHONE_TEL_URL
    const val EMAIL = "Govindtiwari1998@gmail.com"
    const val PRIVACY_POLICY_URL = "https://quote.whishpertales.store/privacy-policy"
}

/** What the form shows when the account has no profile yet. */
private val BLANK_PROFILE = BusinessProfile(quotePrefix = "BQ-")

private enum class BrandingSlot(
    val displayTitle: String,
    val defaultPreset: CropAspectPreset,
    val maxOutputDim: Int
) {
    LOGO("Business Logo", CropAspectPreset.SQUARE, 360),
    SIGNATURE("Authorized Signature", CropAspectPreset.SIGNATURE, 380),
    HEADER("Quotation Header Image", CropAspectPreset.BANNER, 640),
    FOOTER("Quotation Footer Image", CropAspectPreset.BANNER, 640)
}

// ============================================================================
// BUSINESS & SETTINGS — 4 Focused Sub-Tabs, Auto-Saved Branding, Unsaved Guard
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessProfileScreen(
    userId: String = "",
    profileState: UiState<BusinessProfile?>,
    userEmailOrPhone: String,
    customers: List<Customer> = emptyList(),
    products: List<Product> = emptyList(),
    terms: List<TermCondition> = emptyList(),
    termsState: UiState<List<TermCondition>> = UiState.Success(terms),
    quotations: List<Quotation> = emptyList(),
    payments: List<RazorpayPayment> = emptyList(),
    cloudBackups: List<CloudBackupSnapshot> = emptyList(),
    entitlementSummary: EntitlementSummary = QuotaPolicyHelper.computeEntitlementSummary((profileState as? UiState.Success)?.data, null),
    isBusy: Boolean = false,
    appearanceState: UserAppearanceState = UserAppearanceState.DEFAULT,
    requestedSection: String? = null,
    openedDirectlyFromHome: Boolean = false,
    hubResetSignal: Int = 0,
    onSectionConsumed: () -> Unit = {},
    onReturnToHome: () -> Unit = {},
    onSaveTerm: (TermCondition) -> Unit = {},
    onDeleteTerm: (String) -> Unit = {},
    warrantyTermsState: UiState<List<WarrantyTerm>> = UiState.Success(emptyList()),
    onSaveWarrantyTerm: (WarrantyTerm, (Boolean) -> Unit) -> Unit = { _, done -> done(true) },
    onDeleteWarrantyTerm: (String, (Result<Unit>) -> Unit) -> Unit = { _, done -> done(Result.success(Unit)) },
    onSeedDefaultWarrantyTerms: () -> Unit = {},
    onSeedSampleData: () -> Unit = {},
    onRetrySync: () -> Unit = {},
    onOpenPlansAndBilling: () -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onSelectTheme: (String) -> Unit = {},
    onSaveCustomTheme: (AppThemeSpec) -> Result<Unit> = { Result.success(Unit) },
    onDeleteCustomTheme: (String) -> Unit = {},
    onSelectFont: (String) -> Unit = {},
    onImportCustomFontUri: (Uri) -> Result<FontOption> = { Result.failure(UnsupportedOperationException("Not connected")) },
    onDeleteCustomFont: (String) -> Unit = {},
    onChangeFontScale: (Float) -> Unit = {},
    onResetAppearanceDefaults: () -> Unit = {},
    onRestartOnboardingTour: () -> Unit = {},
    onCreateCloudBackup: (String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteCloudBackup: (String) -> Unit = {},
    onRestoreFromJson: (String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _ -> },
    onShowMessage: (String) -> Unit = {},
    onSaveProfile: (BusinessProfile, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onUnsavedChangesChanged: (Boolean) -> Unit = {},
    isBackupDataLoaded: Boolean = true,
    onActiveSectionChanged: (String?) -> Unit = {},
    onFetchCloudBackupPayload: ((CloudBackupSnapshot, onLoaded: (String) -> Unit, onError: (String) -> Unit) -> Unit)? = null,
    onDeleteAccount: ((onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit)? = null,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val semanticColors = LocalSemanticStatusColors.current
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val currentProfile = (profileState as? UiState.Success)?.data
    // Success with null is a new account. In Loading and Error, a save could overwrite the real profile.
    val isProfileLoaded = profileState is UiState.Success

    // Vertical Settings Hub (null = Hub Overview, non-null = focused sub-screen).
    // Synchronously seeded from requestedSection so direct Home -> Business Profile navigation
    // NEVER renders an intermediate Settings Hub frame before transitioning.
    var activeSubTab by remember {
        mutableStateOf<String?>(requestedSection?.takeIf { it.isNotBlank() })
    }
    var pendingSubTabSwitch by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestedSection) {
        if (!requestedSection.isNullOrBlank()) {
            if (activeSubTab != requestedSection) {
                activeSubTab = requestedSection
            }
            onSectionConsumed()
        }
    }

    var businessName by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var taxId by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var bankDetails by remember { mutableStateOf("") }
    var upiId by remember { mutableStateOf("") }
    var quotePrefix by remember { mutableStateOf("BQ-") }
    var logoBase64 by remember { mutableStateOf("") }
    var signatureBase64 by remember { mutableStateOf("") }
    var headerBase64 by remember { mutableStateOf("") }
    var footerBase64 by remember { mutableStateOf("") }
    var onlyShowHeaderFooter by remember { mutableStateOf(true) }
    var accentColorHex by remember { mutableStateOf("") }

    var activePickerSlot by rememberSaveable { mutableStateOf(BrandingSlot.LOGO) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingClearSlot by remember { mutableStateOf<BrandingSlot?>(null) }
    var showSignaturePadDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var profileErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var brandingUploadError by remember { mutableStateOf<String?>(null) }
    var profileSaveError by remember { mutableStateOf<String?>(null) }

    var lastSyncedProfileSnapshot by remember { mutableStateOf<BusinessProfile?>(null) }

    fun syncBrandingFromProfile(profile: BusinessProfile) {
        logoBase64 = profile.logoBase64
        signatureBase64 = profile.signatureBase64
        headerBase64 = profile.headerBase64
        footerBase64 = profile.footerBase64
        onlyShowHeaderFooter = profile.onlyShowHeaderFooter
        accentColorHex = profile.accentColorHex
    }

    fun syncFieldsFromProfile(profile: BusinessProfile) {
        businessName = profile.businessName
        tagline = profile.tagline
        email = profile.email
        phone = profile.phone
        address = profile.address
        taxId = profile.taxId
        website = profile.website
        bankDetails = profile.bankDetails
        upiId = profile.upiId
        quotePrefix = profile.quotePrefix.ifBlank { "BQ-" }
        syncBrandingFromProfile(profile)
        lastSyncedProfileSnapshot = profile
    }

    fun isFormTextChanged(): Boolean {
        val base = lastSyncedProfileSnapshot ?: BLANK_PROFILE
        return businessName != base.businessName ||
            tagline != base.tagline ||
            email != base.email ||
            phone != base.phone ||
            address != base.address ||
            taxId != base.taxId ||
            website != base.website ||
            bankDetails != base.bankDetails ||
            upiId != base.upiId ||
            quotePrefix != base.quotePrefix.ifBlank { "BQ-" }
    }

    LaunchedEffect(currentProfile) {
        if (currentProfile == null) return@LaunchedEffect
        if (isFormTextChanged()) {
            // Keep unsaved text edits while the branding still follows the stored profile
            syncBrandingFromProfile(currentProfile)
        } else {
            syncFieldsFromProfile(currentProfile)
        }
    }

    val hasUnsavedInfoChanges = isFormTextChanged()

    val currentOnUnsavedChangesChanged by rememberUpdatedState(onUnsavedChangesChanged)
    LaunchedEffect(hasUnsavedInfoChanges) {
        currentOnUnsavedChangesChanged(hasUnsavedInfoChanges)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnUnsavedChangesChanged(false) }
    }

    fun buildProfilePayload(): BusinessProfile {
        val effectiveName = businessName.trim()
            .ifBlank { currentProfile?.businessName?.ifBlank { "My Business" } ?: "My Business" }
        return BusinessProfile(
            id = currentProfile?.id.orEmpty(),
            userId = currentProfile?.userId?.ifBlank { userId } ?: userId,
            businessName = effectiveName,
            tagline = tagline.trim(),
            email = email.trim(),
            phone = phone.trim(),
            address = address.trim(),
            taxId = taxId.trim(),
            website = website.trim(),
            bankDetails = bankDetails.trim(),
            upiId = upiId.trim(),
            quotePrefix = quotePrefix.trim().ifBlank { "BQ-" },
            currency = CurrencyConfig.CODE_INR,
            currencySymbol = CurrencyConfig.SYMBOL_INR,
            passwordPin = currentProfile?.passwordPin.orEmpty(),
            logoBase64 = logoBase64,
            signatureBase64 = signatureBase64,
            headerBase64 = headerBase64,
            footerBase64 = footerBase64,
            onlyShowHeaderFooter = onlyShowHeaderFooter,
            accentColorHex = accentColorHex,
            subscriptionPlan = currentProfile?.subscriptionPlan ?: "FREE",
            subscriptionExpiresAtMillis = currentProfile?.subscriptionExpiresAtMillis ?: 0L,
            paidQuotationCredits = currentProfile?.paidQuotationCredits ?: 0
        )
    }

    fun saveBusinessInfo() {
        profileSaveError = null
        val submitted = buildProfilePayload()
        onSaveProfile(
            submitted,
            {
                if (buildProfilePayload() == submitted) {
                    syncFieldsFromProfile(submitted)
                } else {
                    // The user typed during the save, so that text stays unsaved
                    lastSyncedProfileSnapshot = submitted
                }
            },
            { message -> profileSaveError = message }
        )
    }

    fun autoSaveBranding(
        newLogo: String = logoBase64,
        newSignature: String = signatureBase64,
        newHeader: String = headerBase64,
        newFooter: String = footerBase64,
        newOnlyHeaderFooter: Boolean = onlyShowHeaderFooter,
        newAccentColor: String = accentColorHex,
        feedback: String
    ) {
        if (!isProfileLoaded) {
            brandingUploadError = "Your business profile has not loaded yet, so the change was not saved. Try again in a moment."
            return
        }
        brandingUploadError = null
        val previous = buildProfilePayload()
        // Start from the stored profile: unsaved text edits are not validated and must not be saved here
        val base = currentProfile ?: BLANK_PROFILE.copy(userId = userId, businessName = "My Business")
        val updated = base.copy(
            quotePrefix = base.quotePrefix.ifBlank { "BQ-" },
            logoBase64 = newLogo,
            signatureBase64 = newSignature,
            headerBase64 = newHeader,
            footerBase64 = newFooter,
            onlyShowHeaderFooter = newOnlyHeaderFooter,
            accentColorHex = newAccentColor
        )
        syncBrandingFromProfile(updated)
        onSaveProfile(
            updated,
            { onShowMessage(feedback) },
            { message ->
                syncBrandingFromProfile(previous)
                brandingUploadError = message
            }
        )
    }

    fun openExternalApp(action: String, uri: String, messageIfMissing: String) {
        try {
            context.startActivity(Intent(action, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            onShowMessage(messageIfMissing)
        }
    }

    fun handlePickedImageUri(uri: Uri?) {
        if (uri != null) {
            brandingUploadError = null
            ImageBrandingHelper.validateAndDecodeImageUri(context, uri, 1280)
                .onSuccess { decoded ->
                    pendingCropBitmap = decoded
                }
                .onFailure { err ->
                    val mapped = AppErrorHandler.mapException(err, "upload branding image")
                    brandingUploadError = mapped.userSummary
                    onShowMessage(mapped.userSummary)
                }
        }
    }

    // Zero-permission Android Photo Picker -> validates format/size, opens ImageCropperDialog
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedImageUri(uri) }

    // Zero-permission Storage Access Framework image file picker (Downloads, Drive, Files)
    val documentImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedImageUri(uri) }

    fun launchSignaturePhotoUpload() {
        activePickerSlot = BrandingSlot.SIGNATURE
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun launchSignatureFileUpload() {
        activePickerSlot = BrandingSlot.SIGNATURE
        documentImagePickerLauncher.launch(arrayOf("image/*"))
    }

    val logoBitmap = remember(logoBase64) { ImageBrandingHelper.base64ToImageBitmap(logoBase64) }
    val sigBitmap = remember(signatureBase64) { ImageBrandingHelper.base64ToImageBitmap(signatureBase64) }
    val headerBitmap = remember(headerBase64) { ImageBrandingHelper.base64ToImageBitmap(headerBase64) }
    val footerBitmap = remember(footerBase64) { ImageBrandingHelper.base64ToImageBitmap(footerBase64) }

    val dashedOutlineColor = MaterialTheme.colorScheme.outline

    fun requestNavigateToSubTab(target: String?) {
        if (target == activeSubTab) return
        if (activeSubTab == "INFO" && hasUnsavedInfoChanges) {
            pendingSubTabSwitch = target ?: "HUB"
        } else {
            activeSubTab = target
        }
    }

    fun requestNavigateBack() {
        if (openedDirectlyFromHome && activeSubTab == "INFO") {
            if (hasUnsavedInfoChanges) {
                pendingSubTabSwitch = "HOME"
            } else {
                activeSubTab = null
                onReturnToHome()
            }
        } else {
            requestNavigateToSubTab(null)
        }
    }

    var lastHandledHubReset by remember { mutableStateOf(hubResetSignal) }
    LaunchedEffect(hubResetSignal) {
        if (hubResetSignal != lastHandledHubReset) {
            lastHandledHubReset = hubResetSignal
            if (activeSubTab != null) {
                requestNavigateToSubTab(null)
            }
        }
    }

    LaunchedEffect(activeSubTab) {
        onActiveSectionChanged(activeSubTab)
    }

    BackHandler(enabled = activeSubTab != null) {
        requestNavigateBack()
    }

    // A blank form must not look like the real data, so it stays hidden until the first load
    val canShowProfileForms = isProfileLoaded || lastSyncedProfileSnapshot != null

    val subScreenTitle = when (activeSubTab) {
        "INFO" -> strings.settings.businessProfile
        "BRANDING" -> strings.settings.pdfBranding
        "TERMS" -> strings.settings.termsConditions
        "WARRANTY_TERMS" -> strings.settings.warrantyTerms
        "APPEARANCE" -> strings.settings.appearance
        "BACKUP" -> strings.settings.backupRestore
        "BILLING" -> strings.settings.plansBilling
        "SUPPORT" -> strings.support.title
        else -> strings.settings.title
    }

    LeftEdgeBackSwipeBox(
        enabled = activeSubTab != null && activeSubTab != "SUPPORT",
        onBack = { requestNavigateBack() }
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (activeSubTab == "SUPPORT") {
            ContactSupportScreen(
                appVersion = BuildConfig.VERSION_NAME,
                onBack = { requestNavigateToSubTab(null) },
                onOpenExternalUrl = { action, url, fallback ->
                    openExternalApp(action, url, fallback)
                },
                onNotify = { msg -> onShowMessage(msg) }
            )
            return@Column
        }

        // Top Header Bar (Hub vs Sub-Screen with Back button)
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
                if (activeSubTab != null) {
                    IconButton(
                        onClick = { requestNavigateBack() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_to_hub_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (openedDirectlyFromHome && activeSubTab == "INFO") {
                                "Back to Home"
                            } else {
                                "Back to Settings"
                            },
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = subScreenTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (activeSubTab == null && entitlementSummary.isPremiumActive) {
                            PremiumIdentityBadge(
                                label = "PREMIUM",
                                compact = true,
                                testTagValue = "settings_hub_premium_badge"
                            )
                        } else if (activeSubTab == null && entitlementSummary.isPremiumExpired) {
                            PremiumExpiredBadge(
                                compact = true,
                                testTagValue = "settings_hub_expired_badge"
                            )
                        }
                    }
                    if (activeSubTab == null && userEmailOrPhone.isNotBlank()) {
                        Text(
                            text = userEmailOrPhone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        if (activeSubTab == "TERMS") {
            Box(modifier = Modifier.weight(1f)) {
                TermsCrudScreen(
                    termsState = termsState,
                    isBusy = isBusy,
                    onSaveTerm = onSaveTerm,
                    onDeleteTerm = onDeleteTerm,
                    onSeedSampleData = onSeedSampleData,
                    onRetrySync = onRetrySync
                )
            }
        } else if (activeSubTab == "WARRANTY_TERMS") {
            Box(modifier = Modifier.weight(1f)) {
                WarrantyTermsCrudScreen(
                    warrantyTermsState = warrantyTermsState,
                    onSaveWarrantyTerm = onSaveWarrantyTerm,
                    onDeleteWarrantyTerm = onDeleteWarrantyTerm,
                    onSeedDefaultWarrantyTerms = onSeedDefaultWarrantyTerms,
                    onRetry = onRetrySync
                )
            }
        } else {
            // Scrollable Settings Body (Hub Overview OR Focused Sub-Screen)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeSubTab == null) {
                    val configuredAssetsCount = listOf(logoBase64, signatureBase64, headerBase64, footerBase64)
                        .count { it.isNotBlank() }
                    val planSummary = entitlementSummary.shortStatusLabel()

                    SettingsGroupSection(title = strings.settings.workspaceGroup) {
                        SettingsHubRow(
                            icon = Icons.Rounded.Business,
                            title = strings.settings.businessProfile,
                            subtitle = businessName.ifBlank { strings.settings.businessProfileSubtitleEmpty },
                            testTagValue = "settings_subtab_info",
                            onClick = { requestNavigateToSubTab("INFO") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.Brush,
                            title = strings.settings.pdfBranding,
                            subtitle = if (configuredAssetsCount > 0) {
                                strings.settings.pdfBrandingConfigured
                            } else {
                                strings.settings.pdfBrandingEmpty
                            },
                            testTagValue = "settings_subtab_branding",
                            onClick = { requestNavigateToSubTab("BRANDING") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.Description,
                            title = strings.settings.termsConditions,
                            subtitle = String.format(strings.settings.termsCount, terms.size),
                            testTagValue = "settings_subtab_terms",
                            onClick = { requestNavigateToSubTab("TERMS") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val savedWarrantyTermsCount = (warrantyTermsState as? UiState.Success)?.data?.size ?: 0
                        SettingsHubRow(
                            icon = Icons.Rounded.VerifiedUser,
                            title = strings.settings.warrantyTerms,
                            subtitle = String.format(strings.settings.warrantyTermsCount, savedWarrantyTermsCount),
                            testTagValue = "settings_subtab_warranty_terms",
                            onClick = { requestNavigateToSubTab("WARRANTY_TERMS") }
                        )
                    }

                    SettingsGroupSection(title = strings.settings.preferencesGroup) {
                        // Inline Karobar-style Language Selector (English / हिन्दी / Hinglish)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = strings.settings.languageTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = strings.settings.languageSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    val isSelected = currentLanguage == lang
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            onSelectLanguage(lang)
                                            val targetStrings = com.example.ui.i18n.AppLocalization.forLanguage(lang)
                                            onShowMessage(String.format(targetStrings.settings.languageChangedToast, lang.nativeName))
                                        },
                                        label = {
                                            Text(
                                                text = lang.nativeName,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                            )
                                        },
                                        leadingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = String.format(strings.settings.languageSelected, lang.nativeName),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("settings_language_${lang.code}")
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.Palette,
                            title = strings.settings.appearance,
                            subtitle = "${appearanceState.themeMode.label} · ${appearanceState.activeTheme.name} · ${appearanceState.activeFont.displayName}",
                            testTagValue = "settings_subtab_appearance",
                            onClick = { requestNavigateToSubTab("APPEARANCE") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.CloudUpload,
                            title = strings.settings.backupRestore,
                            subtitle = if (cloudBackups.isEmpty()) {
                                strings.settings.backupEmpty
                            } else {
                                String.format(strings.settings.backupCount, cloudBackups.size)
                            },
                            testTagValue = "settings_subtab_backup",
                            onClick = { requestNavigateToSubTab("BACKUP") }
                        )
                    }

                    SettingsGroupSection(title = strings.settings.accountGroup) {
                        SettingsHubRow(
                            icon = Icons.Rounded.WorkspacePremium,
                            title = strings.settings.plansBilling,
                            subtitle = planSummary,
                            testTagValue = "settings_subtab_billing",
                            onClick = { requestNavigateToSubTab("BILLING") }
                        )
                    }

                    SettingsGroupSection(title = strings.settings.helpGroup) {
                        SettingsHubRow(
                            icon = Icons.Rounded.SupportAgent,
                            title = strings.settings.contactSupport,
                            subtitle = strings.settings.contactSupportSubtitle,
                            testTagValue = "settings_subtab_support",
                            onClick = { requestNavigateToSubTab("SUPPORT") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            title = strings.settings.whatsappSupport,
                            subtitle = SupportContact.WHATSAPP_DISPLAY,
                            testTagValue = "settings_support_whatsapp",
                            onClick = {
                                val waUrl = SupportHelper.buildWhatsAppUrl(
                                    draft = SupportRequestDraft(category = SupportCategory.GENERAL_QUERY),
                                    strings = strings,
                                    appVersion = BuildConfig.VERSION_NAME
                                )
                                openExternalApp(
                                    Intent.ACTION_VIEW,
                                    waUrl,
                                    strings.support.whatsappUnavailable.ifBlank {
                                        "WhatsApp could not be opened. Message us at ${SupportContact.WHATSAPP_DISPLAY}."
                                    }
                                )
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.Phone,
                            title = strings.settings.callSupport,
                            subtitle = SupportContact.PHONE_DISPLAY,
                            testTagValue = "settings_support_call",
                            onClick = {
                                openExternalApp(
                                    Intent.ACTION_DIAL,
                                    SupportHelper.buildTelUrl(),
                                    strings.support.callUnavailable.ifBlank {
                                        "No phone app was found. Call us at ${SupportContact.PHONE_DISPLAY}."
                                    }
                                )
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.Email,
                            title = strings.settings.emailSupport,
                            subtitle = SupportContact.EMAIL,
                            testTagValue = "settings_support_email",
                            onClick = {
                                openExternalApp(
                                    Intent.ACTION_SENDTO,
                                    "mailto:${SupportContact.EMAIL}?subject=" +
                                        Uri.encode("BizQuote support (version ${BuildConfig.VERSION_NAME})"),
                                    "No email app was found. Write to ${SupportContact.EMAIL}."
                                )
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = strings.settings.privacyPolicy,
                            subtitle = strings.settings.privacyPolicySubtitle,
                            testTagValue = "settings_privacy_policy",
                            onClick = {
                                openExternalApp(
                                    Intent.ACTION_VIEW,
                                    SupportContact.PRIVACY_POLICY_URL,
                                    "No browser was found. Open ${SupportContact.PRIVACY_POLICY_URL}"
                                )
                            }
                        )
                        if (AdsManager.privacyOptionsRequired) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsHubRow(
                                icon = Icons.Rounded.PrivacyTip,
                                title = stringResource(R.string.ads_privacy_options_title),
                                subtitle = stringResource(R.string.ads_privacy_options_subtitle),
                                testTagValue = "settings_ad_privacy_options",
                                onClick = {
                                    context.findActivity()?.let { AdsManager.showPrivacyOptions(it) }
                                }
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsHubRow(
                            icon = Icons.Rounded.Info,
                            title = strings.settings.appVersion,
                            subtitle = BuildConfig.VERSION_NAME,
                            testTagValue = "settings_app_version",
                            onClick = null
                        )
                    }

                    Surface(
                        onClick = { showSignOutConfirm = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("sign_out_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = strings.settings.signOut,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.settings.signOut,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (onDeleteAccount != null) {
                        SettingsGroupSection(title = "Danger Zone") {
                            SettingsHubRow(
                                icon = Icons.Rounded.DeleteForever,
                                title = "Delete Account",
                                subtitle = "Permanently delete your account and business data",
                                testTagValue = "settings_delete_account",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { showDeleteAccountDialog = true }
                            )
                        }
                    }
                }

                if (!isProfileLoaded && (activeSubTab == "INFO" || activeSubTab == "BRANDING")) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semanticColors.infoContainer,
                        border = BorderStroke(1.dp, semanticColors.infoBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_not_loaded_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (profileState is UiState.Error) {
                                    "Your business profile could not be loaded. You can save changes after it loads."
                                } else {
                                    "Loading your business profile. You can save changes after it loads."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = semanticColors.onInfoContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onRetrySync,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_retry_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }

                if (!brandingUploadError.isNullOrBlank()) {
                    ValidationErrorBanner(
                        message = brandingUploadError,
                        testTagValue = "branding_upload_error_banner"
                    )
                }

            // ================================================================
            // TAB 1: BUSINESS INFO
            // ================================================================
            if (activeSubTab == "INFO" && canShowProfileForms) {
                if (hasUnsavedInfoChanges) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semanticColors.infoContainer,
                        border = BorderStroke(1.dp, semanticColors.infoBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unsaved_business_info_banner")
                    ) {
                        Text(
                            text = "You have unsaved changes. Tap 'Save Business Info' below to keep them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semanticColors.onInfoContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Business Details on Documents",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (entitlementSummary.isPremiumActive) {
                                    PremiumIdentityBadge(
                                        label = "PREMIUM MEMBER",
                                        compact = true,
                                        testTagValue = "business_info_premium_badge"
                                    )
                                } else if (entitlementSummary.isPremiumExpired) {
                                    PremiumExpiredBadge(
                                        compact = true,
                                        testTagValue = "business_info_expired_badge"
                                    )
                                }
                            }
                            Text(
                                text = "Contact details are optional. When 'Only Show Header & Footer' is on in Branding and a header image exists, the image replaces these details. An invoice still prints your name, GSTIN, address and phone in one line.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (profileErrors.isNotEmpty()) {
                            ValidationErrorBanner(
                                message = "Please correct ${profileErrors.size} highlighted field(s) before saving your business profile.",
                                testTagValue = "business_profile_error_banner"
                            )
                        }

                        val profileFocusManager = LocalFocusManager.current
                        Column {
                            OutlinedTextField(
                                value = businessName,
                                onValueChange = {
                                    businessName = it
                                    profileErrors = profileErrors - "businessName"
                                },
                                label = { Text("Business / Company Name") },
                                leadingIcon = { Icon(Icons.Rounded.Business, contentDescription = null) },
                                isError = profileErrors.containsKey("businessName"),
                                singleLine = true,
                                keyboardOptions = nextFieldKeyboardOptions(),
                                keyboardActions = nextFieldKeyboardActions(profileFocusManager),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_name_input")
                            )
                            FieldErrorText(profileErrors["businessName"], testTagValue = "business_name_error")
                        }

                        Column {
                            OutlinedTextField(
                                value = tagline,
                                onValueChange = {
                                    tagline = it
                                    profileErrors = profileErrors - "tagline"
                                },
                                label = { Text("Business Tagline / Subtitle (Optional)") },
                                isError = profileErrors.containsKey("tagline"),
                                singleLine = true,
                                keyboardOptions = nextFieldKeyboardOptions(),
                                keyboardActions = nextFieldKeyboardActions(profileFocusManager),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            FieldErrorText(profileErrors["tagline"])
                        }

                        Column {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = {
                                    phone = it
                                    profileErrors = profileErrors - "phone"
                                },
                                label = { Text("Phone (Optional)") },
                                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                                keyboardOptions = nextFieldKeyboardOptions(KeyboardType.Phone),
                                keyboardActions = nextFieldKeyboardActions(profileFocusManager),
                                isError = profileErrors.containsKey("phone"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_phone_input")
                            )
                            FieldErrorText(profileErrors["phone"], testTagValue = "business_phone_error")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = quotePrefix,
                                    onValueChange = {
                                        quotePrefix = it
                                        profileErrors = profileErrors - "quotePrefix"
                                    },
                                    label = { Text("Quotation Prefix *") },
                                    isError = profileErrors.containsKey("quotePrefix"),
                                    singleLine = true,
                                    keyboardOptions = nextFieldKeyboardOptions(),
                                    keyboardActions = nextFieldKeyboardActions(profileFocusManager),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("business_quote_prefix_input")
                                )
                                FieldErrorText(profileErrors["quotePrefix"], testTagValue = "business_quote_prefix_error")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .padding(top = 8.dp)
                                        .testTag("business_currency_inr_display")
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Currency",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${CurrencyConfig.CODE_INR} (${CurrencyConfig.SYMBOL_INR})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Column {
                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    profileErrors = profileErrors - "email"
                                },
                                label = { Text("Business Email (Optional)") },
                                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                keyboardOptions = nextFieldKeyboardOptions(KeyboardType.Email),
                                keyboardActions = nextFieldKeyboardActions(profileFocusManager),
                                isError = profileErrors.containsKey("email"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_email_input")
                            )
                            FieldErrorText(profileErrors["email"], testTagValue = "business_email_error")
                        }

                        Column {
                            OutlinedTextField(
                                value = address,
                                onValueChange = {
                                    address = it
                                    profileErrors = profileErrors - "address"
                                },
                                label = { Text("Business Address (Optional)") },
                                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                                isError = profileErrors.containsKey("address"),
                                maxLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            FieldErrorText(profileErrors["address"])
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = taxId,
                                    onValueChange = {
                                        taxId = it
                                        profileErrors = profileErrors - "taxId"
                                    },
                                    label = { Text("GSTIN / Tax ID (Optional)") },
                                    isError = profileErrors.containsKey("taxId"),
                                    singleLine = true,
                                    keyboardOptions = nextFieldKeyboardOptions(),
                                    keyboardActions = nextFieldKeyboardActions(profileFocusManager),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FieldErrorText(profileErrors["taxId"])
                                if (!profileErrors.containsKey("taxId")) {
                                    FormValidators.gstinWarning(taxId)?.let { warning ->
                                        Text(
                                            text = warning,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("business_gstin_warning")
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = website,
                                    onValueChange = {
                                        website = it
                                        profileErrors = profileErrors - "website"
                                    },
                                    label = { Text("Website (Optional)") },
                                    isError = profileErrors.containsKey("website"),
                                    singleLine = true,
                                    keyboardOptions = nextFieldKeyboardOptions(),
                                    keyboardActions = nextFieldKeyboardActions(profileFocusManager),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("business_website_input")
                                )
                                FieldErrorText(profileErrors["website"], testTagValue = "business_website_error")
                            }
                        }

                        Column {
                            OutlinedTextField(
                                value = bankDetails,
                                onValueChange = {
                                    bankDetails = it
                                    profileErrors = profileErrors - "bankDetails"
                                },
                                label = { Text("Bank Account Details (Optional)") },
                                leadingIcon = { Icon(Icons.Rounded.AccountBalance, contentDescription = null) },
                                isError = profileErrors.containsKey("bankDetails"),
                                maxLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            FieldErrorText(profileErrors["bankDetails"])
                        }

                        Column {
                            OutlinedTextField(
                                value = upiId,
                                onValueChange = {
                                    upiId = it
                                    profileErrors = profileErrors - "upiId"
                                },
                                label = { Text("UPI ID (Optional)") },
                                placeholder = { Text("yourshop@okhdfcbank") },
                                supportingText = {
                                    Text("Customers pay this ID when they scan the QR code on your documents. Check it carefully.")
                                },
                                leadingIcon = { Icon(Icons.Rounded.QrCode, contentDescription = null) },
                                keyboardOptions = doneFieldKeyboardOptions(KeyboardType.Email),
                                keyboardActions = doneFieldKeyboardActions(profileFocusManager),
                                isError = profileErrors.containsKey("upiId"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_upi_id_input")
                            )
                            FieldErrorText(profileErrors["upiId"], testTagValue = "business_upi_id_error")
                        }

                        // Quick Authorized Signature Upload / Draw Card right inside Business Profile
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "Authorized Signature",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Upload an image (PNG/JPG) or draw on screen for PDFs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (sigBitmap != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            BrandingActionPill(
                                                label = "Crop",
                                                containerColor = semanticColors.successContainer,
                                                contentColor = semanticColors.onSuccessContainer,
                                                testTagValue = "info_signature_crop_button",
                                                onClick = {
                                                    ImageBrandingHelper.base64ToBitmap(signatureBase64)?.let { bmp ->
                                                        activePickerSlot = BrandingSlot.SIGNATURE
                                                        pendingCropBitmap = bmp
                                                    }
                                                }
                                            )
                                            BrandingActionPill(
                                                label = "Remove",
                                                containerColor = semanticColors.dangerContainer,
                                                contentColor = semanticColors.onDangerContainer,
                                                testTagValue = "info_signature_clear",
                                                onClick = { pendingClearSlot = BrandingSlot.SIGNATURE }
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(72.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sigBitmap != null) Color.White else MaterialTheme.colorScheme.surface)
                                        .drawBehind {
                                            drawRoundRect(
                                                color = dashedOutlineColor,
                                                style = Stroke(
                                                    width = 1.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                                ),
                                                cornerRadius = CornerRadius(10.dp.toPx())
                                            )
                                        }
                                        .clickable { launchSignaturePhotoUpload() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (sigBitmap != null) {
                                        Image(
                                            bitmap = sigBitmap,
                                            contentDescription = "Authorized Signature Preview",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(6.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "Tap to upload signature image",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = { launchSignaturePhotoUpload() },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("info_signature_upload_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Upload,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (sigBitmap != null) "Replace" else "Upload",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { launchSignatureFileUpload() },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("info_signature_file_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FolderOpen,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Files",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { showSignaturePadDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("info_signature_draw_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Draw",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ValidationErrorBanner(
                            message = profileSaveError,
                            testTagValue = "business_profile_save_error"
                        )

                        Button(
                            onClick = {
                                val effectiveBusinessName = businessName.trim().ifBlank { "My Business" }
                                val validationErrors = FormValidators.validateBusinessProfileForm(
                                    businessName = effectiveBusinessName,
                                    tagline = tagline,
                                    phone = phone,
                                    email = email,
                                    address = address,
                                    taxId = taxId,
                                    website = website,
                                    bankDetails = bankDetails,
                                    quotePrefix = quotePrefix,
                                    currencySymbol = CurrencyConfig.SYMBOL_INR
                                ) + listOfNotNull(
                                    FormValidators.validateUpiId(upiId).errorMessage?.let { "upiId" to it }
                                )
                                profileErrors = validationErrors
                                if (validationErrors.isEmpty()) {
                                    saveBusinessInfo()
                                }
                            },
                            enabled = !isBusy && isProfileLoaded,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_business_profile_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isBusy) "Saving..." else "Save Business Info",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }

            // ================================================================
            // TAB 2: BRANDING ASSETS (Auto-Saved Immediately to Workspace)
            // ================================================================
            if (activeSubTab == "BRANDING" && canShowProfileForms) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semanticColors.successContainer,
                    border = BorderStroke(1.dp, semanticColors.successBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("branding_autosave_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = semanticColors.onSuccessContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Each branding change is saved automatically. A message confirms when it is saved.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = semanticColors.onSuccessContainer
                        )
                    }
                }

                // Business Logo Card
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
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Business Logo",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (logoBitmap != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BrandingActionPill(
                                        label = "Crop",
                                        containerColor = semanticColors.successContainer,
                                        contentColor = semanticColors.onSuccessContainer,
                                        testTagValue = "branding_logo_crop_button",
                                        onClick = {
                                            ImageBrandingHelper.base64ToBitmap(logoBase64)?.let { bmp ->
                                                activePickerSlot = BrandingSlot.LOGO
                                                pendingCropBitmap = bmp
                                            }
                                        }
                                    )
                                    BrandingActionPill(
                                        label = "Remove",
                                        containerColor = semanticColors.dangerContainer,
                                        contentColor = semanticColors.onDangerContainer,
                                        testTagValue = "branding_logo_clear",
                                        onClick = { pendingClearSlot = BrandingSlot.LOGO }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashedOutlineColor,
                                        style = Stroke(
                                            width = 1.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                        ),
                                        cornerRadius = CornerRadius(12.dp.toPx())
                                    )
                                }
                                .clickable {
                                    activePickerSlot = BrandingSlot.LOGO
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (logoBitmap != null) {
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = "Business Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = businessName.trim().take(2).ifBlank { "BQ" }.uppercase(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = {
                                    activePickerSlot = BrandingSlot.LOGO
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("branding_logo_pick_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (logoBitmap != null) "Replace Logo" else "Upload Logo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    val generated = ImageBrandingHelper.generateMonogramLogoBase64(
                                        businessName.ifBlank { "BizQuote" }
                                    )
                                    autoSaveBranding(
                                        newLogo = generated,
                                        feedback = "Auto-generated logo saved."
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("branding_logo_secondary_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Auto Logo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Signature Card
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
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Authorized Signature",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (sigBitmap != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BrandingActionPill(
                                        label = "Crop",
                                        containerColor = semanticColors.successContainer,
                                        contentColor = semanticColors.onSuccessContainer,
                                        testTagValue = "branding_signature_crop_button",
                                        onClick = {
                                            ImageBrandingHelper.base64ToBitmap(signatureBase64)?.let { bmp ->
                                                activePickerSlot = BrandingSlot.SIGNATURE
                                                pendingCropBitmap = bmp
                                            }
                                        }
                                    )
                                    BrandingActionPill(
                                        label = "Remove",
                                        containerColor = semanticColors.dangerContainer,
                                        contentColor = semanticColors.onDangerContainer,
                                        testTagValue = "branding_signature_clear",
                                        onClick = { pendingClearSlot = BrandingSlot.SIGNATURE }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sigBitmap != null) Color.White else MaterialTheme.colorScheme.surfaceVariant)
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashedOutlineColor,
                                        style = Stroke(
                                            width = 1.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                        ),
                                        cornerRadius = CornerRadius(12.dp.toPx())
                                    )
                                }
                                .clickable { launchSignaturePhotoUpload() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (sigBitmap != null) {
                                Image(
                                    bitmap = sigBitmap,
                                    contentDescription = "Authorized Signature",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                )
                            } else {
                                Text(
                                    text = "Tap to upload signature image or draw below",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { launchSignaturePhotoUpload() },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("branding_signature_pick_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Upload,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (sigBitmap != null) "Replace Sign" else "Upload Sign",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            Surface(
                                onClick = { launchSignatureFileUpload() },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("branding_signature_file_pick_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Files",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Surface(
                                onClick = { showSignaturePadDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("branding_signature_secondary_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Draw",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Header Banner Card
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
                            text = "Quotation Header Image",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashedOutlineColor,
                                        style = Stroke(
                                            width = 1.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                        ),
                                        cornerRadius = CornerRadius(12.dp.toPx())
                                    )
                                }
                                .clickable {
                                    activePickerSlot = BrandingSlot.HEADER
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (headerBitmap != null) {
                                Image(
                                    bitmap = headerBitmap,
                                    contentDescription = "Quotation Header Image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = "Tap to upload header banner (1200×200)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BrandingActionPill(
                                label = if (headerBitmap != null) "Replace" else "Upload",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                testTagValue = "branding_header_pick_button",
                                onClick = {
                                    activePickerSlot = BrandingSlot.HEADER
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            BrandingActionPill(
                                label = "Auto Banner",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                testTagValue = "branding_header_secondary_button",
                                onClick = {
                                    val generated = ImageBrandingHelper.generateHeaderBannerBase64(
                                        businessName.ifBlank { "My Business" },
                                        tagline.ifBlank { "OFFICIAL COMMERCIAL QUOTATION" }
                                    )
                                    autoSaveBranding(
                                        newHeader = generated,
                                        feedback = "Auto-generated header banner saved."
                                    )
                                }
                            )
                            if (headerBitmap != null) {
                                BrandingActionPill(
                                    label = "Crop",
                                    containerColor = semanticColors.successContainer,
                                    contentColor = semanticColors.onSuccessContainer,
                                    testTagValue = "branding_header_crop_button",
                                    onClick = {
                                        ImageBrandingHelper.base64ToBitmap(headerBase64)?.let { bmp ->
                                            activePickerSlot = BrandingSlot.HEADER
                                            pendingCropBitmap = bmp
                                        }
                                    }
                                )
                                BrandingActionPill(
                                    label = "Remove",
                                    containerColor = semanticColors.dangerContainer,
                                    contentColor = semanticColors.onDangerContainer,
                                    testTagValue = "branding_header_clear",
                                    onClick = { pendingClearSlot = BrandingSlot.HEADER }
                                )
                            }
                        }
                    }
                }

                // Footer Banner Card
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
                            text = "Quotation Footer Image",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashedOutlineColor,
                                        style = Stroke(
                                            width = 1.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                        ),
                                        cornerRadius = CornerRadius(12.dp.toPx())
                                    )
                                }
                                .clickable {
                                    activePickerSlot = BrandingSlot.FOOTER
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (footerBitmap != null) {
                                Image(
                                    bitmap = footerBitmap,
                                    contentDescription = "Quotation Footer Image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = "+ Tap to add footer banner image",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BrandingActionPill(
                                label = if (footerBitmap != null) "Replace" else "Upload",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                testTagValue = "branding_footer_pick_button",
                                onClick = {
                                    activePickerSlot = BrandingSlot.FOOTER
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            BrandingActionPill(
                                label = "Auto Footer",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                testTagValue = "branding_footer_secondary_button",
                                onClick = {
                                    val generated = ImageBrandingHelper.generateFooterBannerBase64(
                                        businessName.ifBlank { "My Business" },
                                        website.ifBlank { email }
                                    )
                                    autoSaveBranding(
                                        newFooter = generated,
                                        feedback = "Auto-generated footer banner saved."
                                    )
                                }
                            )
                            if (footerBitmap != null) {
                                BrandingActionPill(
                                    label = "Crop",
                                    containerColor = semanticColors.successContainer,
                                    contentColor = semanticColors.onSuccessContainer,
                                    testTagValue = "branding_footer_crop_button",
                                    onClick = {
                                        ImageBrandingHelper.base64ToBitmap(footerBase64)?.let { bmp ->
                                            activePickerSlot = BrandingSlot.FOOTER
                                            pendingCropBitmap = bmp
                                        }
                                    }
                                )
                                BrandingActionPill(
                                    label = "Remove",
                                    containerColor = semanticColors.dangerContainer,
                                    contentColor = semanticColors.onDangerContainer,
                                    testTagValue = "branding_footer_clear",
                                    onClick = { pendingClearSlot = BrandingSlot.FOOTER }
                                )
                            }
                        }
                    }
                }

                // Document Accent Colour (Auto-Saved)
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
                            text = "Document Accent Colour",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Used for the title and the coloured bands on your PDF documents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (listOf("Default" to "") + AccentPalette.colors).forEach { (name, hex) ->
                                val isSelected = accentColorHex.trim().equals(hex, ignoreCase = true)
                                val swatch = Color(PdfAndWhatsAppHelper.accentColorOf(BusinessProfile(accentColorHex = hex)))
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (!isSelected) {
                                            autoSaveBranding(
                                                newAccentColor = hex,
                                                feedback = "Document accent colour saved: $name."
                                            )
                                        }
                                    },
                                    label = { Text(name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        )
                                    },
                                    modifier = Modifier.testTag("accent_color_${name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Header/Footer Display Mode Toggle (Auto-Saved)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Only Show Header & Footer",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (onlyShowHeaderFooter) {
                                    "On: a header image replaces your business details on the document. An invoice still prints one line with your business name, GSTIN, address and phone. A footer image alone hides nothing."
                                } else {
                                    "Off: your business details print below the header image."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = onlyShowHeaderFooter,
                            onCheckedChange = { checked ->
                                autoSaveBranding(
                                    newOnlyHeaderFooter = checked,
                                    feedback = if (checked) {
                                        "Saved: a header image replaces your business details."
                                    } else {
                                        "Saved: your business details print below the header image."
                                    }
                                )
                            },
                            modifier = Modifier.testTag("only_show_header_footer_switch")
                        )
                    }
                }
            }

            // ================================================================
            // TAB 3: APPEARANCE, THEMES, FONTS & GUIDED TOUR
            // ================================================================
            if (activeSubTab == "APPEARANCE") {
                AppearanceSettingsSection(
                    appearanceState = appearanceState,
                    onSelectLanguage = onSelectLanguage,
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectTheme = onSelectTheme,
                    onSaveCustomTheme = onSaveCustomTheme,
                    onDeleteCustomTheme = onDeleteCustomTheme,
                    onSelectFont = onSelectFont,
                    onImportCustomFontUri = onImportCustomFontUri,
                    onDeleteCustomFont = onDeleteCustomFont,
                    onChangeFontScale = onChangeFontScale,
                    onResetAppearanceDefaults = onResetAppearanceDefaults,
                    onRestartOnboardingTour = onRestartOnboardingTour,
                    onNotify = onShowMessage
                )
            }

            // ================================================================
            // TAB 4: BACKUP & DATA
            // ================================================================
            if (activeSubTab == "BACKUP") {
                DataBackupAndCloudSectionCard(
                    userId = userId.ifBlank { currentProfile?.userId.orEmpty() },
                    businessProfile = currentProfile,
                    customers = customers,
                    products = products,
                    terms = terms,
                    quotations = quotations,
                    cloudBackups = cloudBackups,
                    onCreateCloudBackup = onCreateCloudBackup,
                    onDeleteCloudBackup = onDeleteCloudBackup,
                    onRestoreFromJson = onRestoreFromJson,
                    onShowMessage = onShowMessage,
                    warrantyTerms = (warrantyTermsState as? UiState.Success)?.data.orEmpty(),
                    isDataLoaded = isBackupDataLoaded,
                    onFetchCloudBackupPayload = onFetchCloudBackupPayload
                )
            }

            // ================================================================
            // TAB 5: PLANS & BILLING (Razorpay Standard Checkout)
            // ================================================================
            if (activeSubTab == "BILLING") {
                BillingPlanSummaryCard(
                    businessProfile = currentProfile,
                    payments = payments,
                    entitlementSummary = entitlementSummary,
                    onOpenPlansAndBilling = onOpenPlansAndBilling
                )
            }

            Spacer(Modifier.height(80.dp))
            }
        }
    }
    }

    if (pendingCropBitmap != null) {
        ImageCropperDialog(
            title = activePickerSlot.displayTitle,
            sourceBitmap = pendingCropBitmap!!,
            initialAspectPreset = activePickerSlot.defaultPreset,
            maxOutputDimension = activePickerSlot.maxOutputDim,
            onDismiss = { pendingCropBitmap = null },
            onCropConfirmed = { croppedBase64 ->
                when (activePickerSlot) {
                    BrandingSlot.LOGO -> autoSaveBranding(newLogo = croppedBase64, feedback = "Business logo saved.")
                    BrandingSlot.SIGNATURE -> autoSaveBranding(newSignature = croppedBase64, feedback = "Signature saved.")
                    BrandingSlot.HEADER -> autoSaveBranding(newHeader = croppedBase64, feedback = "Header banner saved.")
                    BrandingSlot.FOOTER -> autoSaveBranding(newFooter = croppedBase64, feedback = "Footer banner saved.")
                }
                pendingCropBitmap = null
            }
        )
    }

    pendingClearSlot?.let { slot ->
        DestructiveConfirmationDialog(
            title = "Remove ${slot.displayTitle}?",
            message = "This will remove the uploaded ${slot.displayTitle.lowercase()} from your workspace and future PDF documents.",
            affectedItemLabel = slot.displayTitle,
            confirmButtonText = "Remove",
            onConfirm = {
                when (slot) {
                    BrandingSlot.LOGO -> autoSaveBranding(newLogo = "", feedback = "Business logo removed.")
                    BrandingSlot.SIGNATURE -> autoSaveBranding(newSignature = "", feedback = "Signature removed.")
                    BrandingSlot.HEADER -> autoSaveBranding(newHeader = "", feedback = "Header banner removed.")
                    BrandingSlot.FOOTER -> autoSaveBranding(newFooter = "", feedback = "Footer banner removed.")
                }
                pendingClearSlot = null
            },
            onDismiss = { pendingClearSlot = null }
        )
    }

    pendingSubTabSwitch?.let { targetTab ->
        DestructiveConfirmationDialog(
            title = "Discard unsaved changes?",
            message = "You have unsaved edits in Business Profile. If you leave now, those changes will be discarded.",
            confirmButtonText = "Discard & Leave",
            cancelButtonText = "Keep Editing",
            onConfirm = {
                syncFieldsFromProfile(currentProfile ?: lastSyncedProfileSnapshot ?: BLANK_PROFILE)
                profileErrors = emptyMap()
                profileSaveError = null
                pendingSubTabSwitch = null
                if (targetTab == "HOME") {
                    activeSubTab = null
                    onReturnToHome()
                } else {
                    activeSubTab = if (targetTab == "HUB") null else targetTab
                }
            },
            onDismiss = { pendingSubTabSwitch = null }
        )
    }

    if (showSignaturePadDialog) {
        SignaturePadDialog(
            onDismiss = { showSignaturePadDialog = false },
            onUploadImageRequested = {
                showSignaturePadDialog = false
                launchSignaturePhotoUpload()
            },
            onSignatureCaptured = { base64Sig ->
                autoSaveBranding(
                    newSignature = base64Sig,
                    feedback = "Drawn signature saved."
                )
                showSignaturePadDialog = false
            }
        )
    }

    if (showSignOutConfirm) {
        DestructiveConfirmationDialog(
            title = strings.auth.signOutConfirmTitle,
            message = strings.auth.signOutConfirmMessage,
            affectedItemLabel = userEmailOrPhone.ifBlank { null },
            confirmButtonText = strings.settings.signOut,
            cancelButtonText = strings.common.cancel,
            isDestructive = true,
            isProcessing = isBusy,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }

    if (showDeleteAccountDialog && onDeleteAccount != null) {
        DeleteAccountDialog(
            accountLabel = userEmailOrPhone,
            onDeleteAccount = onDeleteAccount,
            onDismiss = { showDeleteAccountDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteAccountDialog(
    accountLabel: String,
    onDeleteAccount: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var confirmText by remember { mutableStateOf("") }
    var isDeleting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("delete_account_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Delete account permanently?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (accountLabel.isNotBlank()) {
                Text(
                    text = accountLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "This deletes:\n" +
                    "• your business profile, logo, signature and banners\n" +
                    "• customers and products\n" +
                    "• quotations, invoices and warranty certificates\n" +
                    "• terms and warranty terms\n" +
                    "• cloud backups and the backups in app storage\n" +
                    "• your sign-in account",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Payment records are kept.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "An active Premium plan and unused credits are lost without a refund. You cannot undo this.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
            OutlinedTextField(
                value = confirmText,
                onValueChange = { confirmText = it },
                label = { Text("Type DELETE to confirm") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done
                ),
                keyboardActions = doneFieldKeyboardActions(focusManager),
                enabled = !isDeleting,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_account_confirm_input")
            )
            ValidationErrorBanner(message = errorMessage, testTagValue = "delete_account_error")
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    errorMessage = null
                    isDeleting = true
                    onDeleteAccount(
                        {
                            isDeleting = false
                            onDismiss()
                        },
                        { message ->
                            isDeleting = false
                            errorMessage = message
                        }
                    )
                },
                enabled = !isDeleting && confirmText.trim() == "DELETE",
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("delete_account_confirm_button")
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (isDeleting) "Deleting..." else "Delete Account", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Text("Cancel", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsHubRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTagValue: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTagValue),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun BrandingActionPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    testTagValue: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTagValue)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Composable
private fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onUploadImageRequested: () -> Unit,
    onSignatureCaptured: (String) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                "Authorized Signature",
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Sign inside the white pad below or upload a signature image from your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Crisp white paper drawing canvas so captured signature prints cleanly on white A4 PDFs
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentStroke = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.size > 1) {
                                        strokes.add(currentStroke)
                                    }
                                    currentStroke = emptyList()
                                }
                            )
                        }
                        .testTag("signature_canvas")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val allStrokes = strokes + listOf(currentStroke)
                        val strokePx = 2.5.dp.toPx()
                        allStrokes.forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x, pts[i].y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Ink950,
                                    style = Stroke(
                                        width = strokePx,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            strokes.clear()
                            currentStroke = emptyList()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            "Clear Pad",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(
                        onClick = onUploadImageRequested,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("signature_pad_upload_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Upload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Upload Image",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bmp = Bitmap.createBitmap(420, 180, Bitmap.Config.ARGB_8888)
                    val androidCanvas = AndroidCanvas(bmp)
                    androidCanvas.drawColor(AndroidColor.WHITE)
                    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.parseColor("#09090B")
                        style = AndroidPaint.Style.STROKE
                        strokeWidth = 4.5f
                        strokeCap = AndroidPaint.Cap.ROUND
                        strokeJoin = AndroidPaint.Join.ROUND
                    }
                    val padWidth = canvasSize.width.coerceAtLeast(1).toFloat()
                    val padHeight = canvasSize.height.coerceAtLeast(1).toFloat()
                    // One scale factor keeps the proportions of the drawn signature
                    val scale = minOf(420f / padWidth, 180f / padHeight)
                    val offsetX = (420f - padWidth * scale) / 2f
                    val offsetY = (180f - padHeight * scale) / 2f
                    fun outX(x: Float) = x.coerceIn(0f, padWidth) * scale + offsetX
                    fun outY(y: Float) = y.coerceIn(0f, padHeight) * scale + offsetY
                    strokes.forEach { pts ->
                        if (pts.size > 1) {
                            val p = AndroidPath().apply {
                                moveTo(outX(pts.first().x), outY(pts.first().y))
                                for (i in 1 until pts.size) {
                                    lineTo(outX(pts[i].x), outY(pts[i].y))
                                }
                            }
                            androidCanvas.drawPath(p, paint)
                        }
                    }
                    onSignatureCaptured(ImageBrandingHelper.bitmapToCompactBase64(bmp, 360))
                },
                enabled = strokes.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_signature_button")
            ) {
                Text("Use Signature")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
