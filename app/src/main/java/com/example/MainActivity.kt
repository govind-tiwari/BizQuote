package com.example

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import com.example.ui.theme.AppHaptics
import com.example.ui.theme.tactilePress
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ads.AdsManager
import com.example.ads.BannerAd
import com.example.ads.isFreeForAds
import com.example.ads.rememberRewardedExportGate
import com.example.data.BizQuoteRepository
import com.example.data.CurrencyConfig
import com.example.data.QuotaPolicyHelper
import com.example.data.Quotation
import com.example.data.UiState
import com.example.data.UserPreferencesStore
import com.example.ui.viewmodel.FirestoreDemand
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyInvoiceResolver
import com.example.ui.components.BlurredIconCrossfade
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.QuotaLimitReachedDialog
import com.example.ui.components.magneticPress
import com.example.ui.components.rememberAnticipationScale
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.rememberAppStrings
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.CustomersCrudScreen
import com.example.ui.screens.OnboardingTourOverlay
import com.example.ui.screens.ProductsCrudScreen
import com.example.ui.screens.QuotationBuilderScreen
import com.example.ui.screens.QuotationDetailPreviewDialog
import com.example.ui.screens.QuotationsDashboardScreen
import com.example.ui.screens.RazorpayCheckoutUiState
import com.example.ui.screens.RazorpayPlansAndCheckoutDialog
import com.example.ui.screens.WarrantyBuilderScreen
import com.example.ui.screens.WarrantyCertificatePreviewDialog
import com.example.ui.screens.WarrantyEditScreen
import com.example.ui.screens.signOutUser
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.FontFamilyResolver
import com.example.ui.theme.FontOption
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.UserAppearanceState
import com.example.ui.viewmodel.BizQuoteViewModel
import com.example.util.AppErrorHandler
import com.example.util.PdfAndWhatsAppHelper
import com.example.util.ProductAnalytics
import com.example.util.RazorpayCheckoutBridge
import com.example.util.RazorpayPaymentClient
import com.example.util.RazorpaySdkCallback
import kotlinx.coroutines.launch
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureFirebaseInitialized(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            BizQuoteRootApp()
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val paymentId = (razorpayPaymentId ?: paymentData?.paymentId).orEmpty()
        val orderId = paymentData?.orderId.orEmpty()
        val signature = paymentData?.signature.orEmpty()
        RazorpayCheckoutBridge.emitSuccess(
            paymentId = paymentId,
            orderId = orderId,
            signature = signature
        )
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        RazorpayCheckoutBridge.emitError(
            code = code,
            rawResponse = response,
            orderId = paymentData?.orderId
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private enum class BizQuoteTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    QUOTATIONS("Quotes", Icons.Rounded.ReceiptLong, Icons.Rounded.ReceiptLong, "nav_tab_quotations"),
    CUSTOMERS("Customers", Icons.Rounded.People, Icons.Rounded.People, "nav_tab_customers"),
    PRODUCTS("Products", Icons.Rounded.Inventory2, Icons.Rounded.Inventory2, "nav_tab_products"),
    BUSINESS("Settings", Icons.Rounded.Settings, Icons.Rounded.Settings, "nav_tab_business")
}

private fun ensureFirebaseInitialized(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    return runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        FirebaseApp.getApps(appContext).isNotEmpty()
    }.onFailure { err ->
        Log.w("BizQuoteStartup", "Firebase initialization deferred or unavailable: ${err.message}", err)
    }.getOrDefault(false)
}

internal class SessionViewModelStoreOwner(
    private val application: Application?
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = if (application != null) {
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        } else {
            ViewModelProvider.NewInstanceFactory()
        }

    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras().apply {
            if (application != null) {
                set(APPLICATION_KEY, application)
            }
        }
}

private data class RootQuotationPreviewState(
    val quotation: Quotation,
    val initialShowAsInvoice: Boolean,
    val onConvertToInvoice: ((Quotation) -> Unit)?
)

private enum class PdfTarget { DOWNLOAD, WHATSAPP, OTHER_APPS }

@Composable
fun BizQuoteRootApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext ?: context
    val application = appContext as? Application
    val prefsStore = remember(appContext) { UserPreferencesStore(appContext) }
    val firebaseReady = remember(appContext) { ensureFirebaseInitialized(appContext) }
    var loginIdentifier by rememberSaveable { mutableStateOf("") }
    var currentUser by remember {
        mutableStateOf(
            if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
    }
    var authSessionEpoch by rememberSaveable { mutableIntStateOf(0) }
    var signedOutExplicitly by rememberSaveable { mutableStateOf(false) }

    val activePrefsUserId = currentUser?.uid ?: "guest"
    var appearanceState by remember(activePrefsUserId) {
        mutableStateOf(prefsStore.loadState(activePrefsUserId))
    }
    val currentLanguage = appearanceState.appLanguage
    val appStrings = rememberAppStrings(currentLanguage)

    DisposableEffect(firebaseReady) {
        val firebaseAuth = if (firebaseReady) runCatching { Firebase.auth }.getOrNull() else null
        var lastObservedUid = firebaseAuth?.currentUser?.uid
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            val nextUid = nextUser?.uid
            if (nextUid != lastObservedUid) {
                authSessionEpoch += 1
                if (nextUid == null) {
                    loginIdentifier = ""
                }
                lastObservedUid = nextUid
            }
            currentUser = nextUser
        }
        firebaseAuth?.addAuthStateListener(listener)
        onDispose {
            firebaseAuth?.removeAuthStateListener(listener)
        }
    }

    MyApplicationTheme(appearanceState = appearanceState) {
        CompositionLocalProvider(
            LocalAppLanguage provides currentLanguage,
            LocalAppStrings provides appStrings
        ) {
            if (currentUser == null) {
                AuthScreen(
                    suppressAutoSignIn = signedOutExplicitly,
                    onAuthSuccess = { enteredId ->
                        signedOutExplicitly = false
                        loginIdentifier = enteredId
                        authSessionEpoch += 1
                        currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                    }
                )
            } else {
                val uid = currentUser!!.uid
                val defaultIdentifier = loginIdentifier.ifBlank { currentUser?.email.orEmpty() }
                key(uid, authSessionEpoch) {
                    val sessionOwner = remember(uid, authSessionEpoch, application) {
                        SessionViewModelStoreOwner(application)
                    }
                    DisposableEffect(sessionOwner) {
                        onDispose {
                            sessionOwner.viewModelStore.clear()
                        }
                    }
                    CompositionLocalProvider(LocalViewModelStoreOwner provides sessionOwner) {
                        BizQuoteAuthenticatedWorkspace(
                            currentUserId = uid,
                            sessionEpoch = authSessionEpoch,
                            userEmailOrPhone = defaultIdentifier,
                            prefsStore = prefsStore,
                            appearanceState = appearanceState,
                            onAppearanceStateChanged = { updated -> appearanceState = updated },
                            onSelectLanguage = { lang ->
                                appearanceState = prefsStore.setLanguage(activePrefsUserId, lang)
                            },
                            onSessionSignedOut = {
                                signedOutExplicitly = true
                                loginIdentifier = ""
                                authSessionEpoch += 1
                                currentUser = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BizQuoteAuthenticatedWorkspace(
    currentUserId: String,
    sessionEpoch: Int = 0,
    userEmailOrPhone: String,
    prefsStore: UserPreferencesStore,
    appearanceState: UserAppearanceState,
    onAppearanceStateChanged: (UserAppearanceState) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = { lang ->
        onAppearanceStateChanged(prefsStore.setLanguage(currentUserId, lang))
    },
    onSessionSignedOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val strings = LocalAppStrings.current
    fun BizQuoteTab.localizedLabel(): String = when (this) {
        BizQuoteTab.QUOTATIONS -> strings.nav.quotes
        BizQuoteTab.CUSTOMERS -> strings.nav.customers
        BizQuoteTab.PRODUCTS -> strings.nav.products
        BizQuoteTab.BUSINESS -> strings.nav.settings
    }

    val viewModel: BizQuoteViewModel = viewModel(
        key = "$currentUserId:$sessionEpoch",
        factory = viewModelFactory {
            initializer {
                val appContext = this[APPLICATION_KEY] ?: (context.applicationContext ?: context)
                ensureFirebaseInitialized(appContext)
                val databaseId = appContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BizQuoteViewModel(
                    repository = BizQuoteRepository(db),
                    currentUserId = currentUserId,
                    initialLoginIdentifier = userEmailOrPhone
                )
            }
        }
    )

    val businessProfileState by viewModel.businessProfileState.collectAsStateWithLifecycle()
    val dashboardStats by viewModel.dashboardStatsState.collectAsStateWithLifecycle()
    val quotationsPaginationState by viewModel.quotationsPaginationState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val termsState by viewModel.termsState.collectAsStateWithLifecycle()
    val warrantyTermsState by viewModel.warrantyTermsState.collectAsStateWithLifecycle()
    val quotationsState by viewModel.quotationsState.collectAsStateWithLifecycle()
    val warrantiesState by viewModel.warrantiesState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val cloudBackupsState by viewModel.cloudBackupsState.collectAsStateWithLifecycle()
    val checkoutUiState by viewModel.checkoutUiState.collectAsStateWithLifecycle()
    val entitlementSummary by viewModel.entitlementSummary.collectAsStateWithLifecycle()
    val quotaLimitPrompt by viewModel.quotaLimitPrompt.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isSubmittingWarranty by viewModel.isSubmittingWarranty.collectAsStateWithLifecycle()
    val warrantySubmitError by viewModel.warrantySubmitError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val activity = context.findActivity()
    val profileLoaded = businessProfileState is UiState.Success
    val isFreeForAds = entitlementSummary.isFreeForAds(profileLoaded)
    val rewardedExportGate = rememberRewardedExportGate(isFreeForAds)
    LaunchedEffect(activity, isFreeForAds) {
        AdsManager.onAppStart()
        AdsManager.setEligible(activity, isFreeForAds)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> AdsManager.onAppBackground()
                Lifecycle.Event.ON_START -> activity?.let { AdsManager.onAppForeground(it) }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var currentTab by rememberSaveable { mutableStateOf(BizQuoteTab.QUOTATIONS) }
    var homeDocumentMode by rememberSaveable { mutableStateOf("QUOTATIONS") }
    var isBuildingQuotation by rememberSaveable { mutableStateOf(false) }
    var isBuildingWarranty by rememberSaveable { mutableStateOf(false) }
    var editingWarranty by remember { mutableStateOf<WarrantyCertificate?>(null) }
    var newlyCreatedWarrantyPreview by remember { mutableStateOf<WarrantyCertificate?>(null) }
    var rootQuotationPreview by remember { mutableStateOf<RootQuotationPreviewState?>(null) }
    var editingQuotation by remember { mutableStateOf<Quotation?>(null) }
    var duplicatingQuotation by remember { mutableStateOf<Quotation?>(null) }
    var preselectedCustomerId by remember { mutableStateOf<String?>(null) }
    var requestedSettingsSection by rememberSaveable { mutableStateOf<String?>(null) }
    var openedSettingsFromHome by rememberSaveable { mutableStateOf(false) }
    var settingsHubResetCounter by rememberSaveable { mutableStateOf(0) }
    var showRazorpayBillingDialog by remember { mutableStateOf(false) }
    var billingDialogInitialPlan by remember { mutableStateOf(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM) }
    var showOnboardingTour by remember(currentUserId) { mutableStateOf(false) }
    var customerHistoryFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var quotationToConvert by remember { mutableStateOf<Quotation?>(null) }
    var hasUnsavedProfileChanges by remember { mutableStateOf(false) }
    var pendingLeaveProfileAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var activeSettingsSection by rememberSaveable { mutableStateOf<String?>(null) }

    // Keep only the active screen's Firestore listeners attached; inactive tabs detach automatically.
    LaunchedEffect(
        currentTab,
        homeDocumentMode,
        isBuildingQuotation,
        isBuildingWarranty,
        editingWarranty != null,
        newlyCreatedWarrantyPreview != null,
        activeSettingsSection,
        showRazorpayBillingDialog
    ) {
        val inSettings = currentTab == BizQuoteTab.BUSINESS
        val inBackup = inSettings && activeSettingsSection == "BACKUP"
        val inBilling = (inSettings && activeSettingsSection == "BILLING") || showRazorpayBillingDialog
        val inTerms = inSettings && activeSettingsSection == "TERMS"
        val inWarrantyTerms = inSettings && activeSettingsSection == "WARRANTY_TERMS"
        val inWarrantyBuilder = isBuildingWarranty || editingWarranty != null
        val inHomeQuotes = currentTab == BizQuoteTab.QUOTATIONS && homeDocumentMode != "WARRANTIES"
        val inHomeWarranties = currentTab == BizQuoteTab.QUOTATIONS && homeDocumentMode == "WARRANTIES"

        viewModel.updateFirestoreDemand(
            FirestoreDemand(
                quotations = inHomeQuotes || isBuildingQuotation || inWarrantyBuilder || inBackup,
                warranties = inHomeWarranties || inWarrantyBuilder || newlyCreatedWarrantyPreview != null,
                customers = currentTab == BizQuoteTab.CUSTOMERS || isBuildingQuotation || inWarrantyBuilder || inBackup,
                products = currentTab == BizQuoteTab.PRODUCTS || isBuildingQuotation || inWarrantyBuilder || inBackup,
                terms = isBuildingQuotation || inHomeQuotes || inTerms || inBackup,
                warrantyTerms = inWarrantyBuilder || inWarrantyTerms || inBackup,
                payments = inBilling,
                backups = inBackup
            )
        )
    }

    // Leaving the Business tab drops its unsaved edits, so ask first
    fun leaveProfileSafely(action: () -> Unit) {
        if (currentTab == BizQuoteTab.BUSINESS && hasUnsavedProfileChanges) {
            pendingLeaveProfileAction = action
        } else {
            action()
        }
    }

    fun selectMainTab(tab: BizQuoteTab) {
        val openTab = {
            openedSettingsFromHome = false
            requestedSettingsSection = null
            if (tab == BizQuoteTab.BUSINESS) {
                settingsHubResetCounter += 1
            }
            currentTab = tab
        }
        // The Business screen asks by itself when it goes back to its own hub.
        // Interstitial only at this logical break, never over the unsaved-changes prompt.
        val willPromptUnsaved = tab != BizQuoteTab.BUSINESS &&
            currentTab == BizQuoteTab.BUSINESS && hasUnsavedProfileChanges
        if (tab != currentTab && !willPromptUnsaved && activity != null) {
            AdsManager.recordUserAction()
            AdsManager.maybeShowInterstitial(activity) {
                if (tab == BizQuoteTab.BUSINESS) openTab() else leaveProfileSafely(openTab)
            }
        } else if (tab == BizQuoteTab.BUSINESS) openTab() else leaveProfileSafely(openTab)
    }

    fun openBillingDialog(
        initialPlan: String = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
        source: String = "app"
    ) {
        AdsManager.noteExternalIntent()
        // Warm Razorpay Checkout SDK + serverless backend TLS/cold-start before user taps Pay
        RazorpayPaymentClient.preloadCheckout(context.applicationContext)
        viewModel.warmUpPaymentBackend()
        ProductAnalytics.track(
            name = ProductAnalytics.Event.PRICING_MODAL_OPENED,
            stage = ProductAnalytics.Stage.CONSIDERATION,
            params = mapOf(
                "source" to source,
                "initial_plan" to initialPlan,
                "is_premium_active" to entitlementSummary.isPremiumActive.toString(),
                "is_premium_expired" to entitlementSummary.isPremiumExpired.toString()
            )
        )
        billingDialogInitialPlan = initialPlan
        showRazorpayBillingDialog = true
    }

    fun requestCreateOrDuplicateQuotation(
        duplicate: Quotation? = null,
        customerId: String? = null
    ) {
        if (!entitlementSummary.canCreateQuotation) {
            viewModel.showQuotaLimitPrompt(entitlementSummary.limitReachedMessage())
            return
        }
        ProductAnalytics.track(
            name = ProductAnalytics.Event.QUOTATION_BUILDER_OPENED,
            stage = ProductAnalytics.Stage.CORE_WORKFLOW,
            params = mapOf("is_duplicate" to (duplicate != null).toString())
        )
        editingQuotation = null
        duplicatingQuotation = duplicate
        preselectedCustomerId = customerId
        isBuildingQuotation = true
    }

    fun requestCreateWarranty() {
        if (!entitlementSummary.canCreateWarranty) {
            viewModel.showQuotaLimitPrompt(entitlementSummary.warrantyLimitReachedMessage())
            return
        }
        ProductAnalytics.track(
            name = ProductAnalytics.Event.WARRANTY_BUILDER_OPENED,
            stage = ProductAnalytics.Stage.CORE_WORKFLOW
        )
        viewModel.clearWarrantySubmitError()
        isBuildingWarranty = true
    }

    fun closeBuilder() {
        isBuildingQuotation = false
        isBuildingWarranty = false
        editingWarranty = null
        editingQuotation = null
        duplicatingQuotation = null
        preselectedCustomerId = null
        // Logical break: returning to the dashboard after the builder.
        if (activity != null) {
            AdsManager.recordUserAction()
            AdsManager.maybeShowInterstitial(activity) {}
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(Unit) {
        RazorpayCheckoutBridge.callbacks.collect { callback ->
            when (callback) {
                is RazorpaySdkCallback.Success -> {
                    showRazorpayBillingDialog = true
                    viewModel.onRazorpaySdkSuccess(
                        paymentId = callback.paymentId,
                        orderId = callback.orderId,
                        signature = callback.signature
                    )
                }
                is RazorpaySdkCallback.Error -> {
                    showRazorpayBillingDialog = true
                    viewModel.onRazorpaySdkError(
                        code = callback.code,
                        rawResponse = callback.rawResponse
                    )
                }
            }
        }
    }

    BackHandler(enabled = !isBuildingQuotation && !isBuildingWarranty && editingWarranty == null && currentTab != BizQuoteTab.QUOTATIONS) {
        leaveProfileSafely {
            openedSettingsFromHome = false
            requestedSettingsSection = null
            currentTab = BizQuoteTab.QUOTATIONS
        }
    }

    val currentBusinessProfile = (businessProfileState as? UiState.Success)?.data
    val customersList = (customersState as? UiState.Success)?.data ?: emptyList()
    val productsList = (productsState as? UiState.Success)?.data ?: emptyList()
    val termsList = (termsState as? UiState.Success)?.data ?: emptyList()
    val warrantyTermsList = (warrantyTermsState as? UiState.Success)?.data ?: emptyList()
    val warrantiesList = (warrantiesState as? UiState.Success)?.data ?: emptyList()
    val quotationsList = (quotationsState as? UiState.Success)?.data ?: emptyList()
    val paymentsList = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val cloudBackupsList = (cloudBackupsState as? UiState.Success)?.data ?: emptyList()

    // Keep open warranty preview synced with latest Firestore document after edits
    LaunchedEffect(warrantiesList) {
        val currentPreview = newlyCreatedWarrantyPreview
        if (currentPreview != null && currentPreview.id.isNotBlank()) {
            warrantiesList.firstOrNull { it.id == currentPreview.id }?.let { fresh ->
                if (fresh != currentPreview) {
                    newlyCreatedWarrantyPreview = fresh
                }
            }
        }
    }

    LaunchedEffect(checkoutUiState) {
        val ready = checkoutUiState as? RazorpayCheckoutUiState.ReadyToLaunch ?: return@LaunchedEffect
        val activity = context.findActivity()
        if (activity == null) {
            viewModel.onRazorpaySdkError(
                code = Checkout.INVALID_OPTIONS,
                rawResponse = "Unable to open Razorpay Checkout because no active screen was found."
            )
            return@LaunchedEffect
        }
        viewModel.markRazorpayCheckoutOpened(ready.order)
        RazorpayPaymentClient.launchNativeCheckout(
            activity = activity,
            order = ready.order,
            businessProfile = currentBusinessProfile,
            userEmail = userEmailOrPhone
        ).onFailure { err ->
            viewModel.onRazorpaySdkError(
                code = Checkout.INVALID_OPTIONS,
                rawResponse = err.message ?: "Failed to launch Razorpay Standard Checkout."
            )
        }
    }

    val quotaStatus = remember(entitlementSummary) {
        QuotaPolicyHelper.toQuotaUsageStatus(entitlementSummary)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            // Use systemBars (not safeDrawing) and consume innerPadding below so inner forms apply
            // imePadding() exactly once instead of double-subtracting keyboard height to a blank screen.
            contentWindowInsets = WindowInsets.systemBars,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                val isInFullScreenBuilder = isBuildingQuotation || isBuildingWarranty || editingWarranty != null
                if (!isWideScreen && !isInFullScreenBuilder && currentTab == BizQuoteTab.QUOTATIONS) {
                    val isWarrantiesMode = homeDocumentMode == "WARRANTIES"
                    val fabView = LocalView.current
                    val fabHaptic = LocalHapticFeedback.current
                    val fabInteraction = remember { MutableInteractionSource() }
                    var fabTapTrigger by remember { mutableIntStateOf(0) }
                    val fabAnticipationScale = rememberAnticipationScale(fabTapTrigger)
                    ExtendedFloatingActionButton(
                        onClick = {
                            fabTapTrigger += 1
                            AppHaptics.success(fabView, fabHaptic)
                            if (isWarrantiesMode) {
                                requestCreateWarranty()
                            } else {
                                requestCreateOrDuplicateQuotation()
                            }
                        },
                        interactionSource = fabInteraction,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null
                            )
                        },
                        text = {
                            Text(
                                text = if (isWarrantiesMode) strings.warranty.createCertificate else strings.nav.newQuote,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .magneticPress(maxShift = 3.dp)
                            .graphicsLayer {
                                scaleX = fabAnticipationScale
                                scaleY = fabAnticipationScale
                            }
                            .tactilePress(fabInteraction, pressedScale = 0.94f)
                            .testTag(
                                if (isWarrantiesMode) "make_warranty_fab" else "make_quotation_fab"
                            )
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen && !isBuildingQuotation && !isBuildingWarranty && editingWarranty == null) {
                    Column {
                        BannerAd()
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            BizQuoteTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val tabLabel = tab.localizedLabel()
                                val navView = LocalView.current
                                val navHaptic = LocalHapticFeedback.current
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        AppHaptics.tick(navView, navHaptic)
                                        selectMainTab(tab)
                                    },
                                    alwaysShowLabel = true,
                                    icon = {
                                        BlurredIconCrossfade(
                                            targetIcon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel,
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            iconSize = 24.dp,
                                            durationMs = 180
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tabLabel,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (isWideScreen && !isBuildingQuotation && !isBuildingWarranty && editingWarranty == null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            val isWarrantiesMode = homeDocumentMode == "WARRANTIES" && currentTab == BizQuoteTab.QUOTATIONS
                            val railFabInteraction = remember { MutableInteractionSource() }
                            var railFabTapTrigger by remember { mutableIntStateOf(0) }
                            val railFabAnticipationScale = rememberAnticipationScale(railFabTapTrigger)
                            FloatingActionButton(
                                onClick = {
                                    railFabTapTrigger += 1
                                    leaveProfileSafely {
                                        if (isWarrantiesMode) {
                                            requestCreateWarranty()
                                        } else {
                                            requestCreateOrDuplicateQuotation()
                                        }
                                    }
                                },
                                interactionSource = railFabInteraction,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .padding(top = 8.dp, bottom = 12.dp)
                                    .magneticPress(maxShift = 3.dp)
                                    .graphicsLayer {
                                        scaleX = railFabAnticipationScale
                                        scaleY = railFabAnticipationScale
                                    }
                                    .tactilePress(railFabInteraction, pressedScale = 0.94f)
                                    .testTag(if (isWarrantiesMode) "rail_new_warranty_button" else "rail_new_quote_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = if (isWarrantiesMode) strings.warranty.createCertificate else strings.nav.newQuote
                                )
                            }
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        BizQuoteTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tabLabel = tab.localizedLabel()
                            val railView = LocalView.current
                            val railHaptic = LocalHapticFeedback.current
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    AppHaptics.tick(railView, railHaptic)
                                    selectMainTab(tab)
                                },
                                icon = {
                                    BlurredIconCrossfade(
                                        targetIcon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        iconSize = 24.dp,
                                        durationMs = 180
                                    )
                                },
                                label = {
                                    Text(
                                        text = tabLabel,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (isWideScreen && !isBuildingQuotation && !isBuildingWarranty && editingWarranty == null) {
                        Box(modifier = Modifier.align(Alignment.BottomCenter)) { BannerAd() }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth()
                            .widthIn(max = 860.dp)
                    ) {
                        if (isBuildingQuotation) {
                            QuotationBuilderScreen(
                                customers = customersList,
                                products = productsList,
                                terms = termsList,
                                businessProfile = currentBusinessProfile,
                                existingQuotesCount = quotationsList.size,
                                entitlementSummary = entitlementSummary,
                                initialQuotation = editingQuotation,
                                duplicateFromQuotation = duplicatingQuotation,
                                preselectedCustomerId = preselectedCustomerId,
                                isBusy = isBusy,
                                onQuickAddCustomer = { customer, onSuccess, onError ->
                                    viewModel.saveCustomer(customer, onSuccess, onError)
                                },
                                onQuickAddProduct = { product, onSuccess, onError ->
                                    viewModel.saveProduct(product, onSuccess, onError)
                                },
                                onQuickAddTerm = { viewModel.saveTerm(it) },
                                onSaveQuotation = { quote, afterSave ->
                                    viewModel.saveQuotation(
                                        quotation = quote,
                                        onSaved = afterSave
                                    )
                                },
                                onBack = { closeBuilder() },
                                onShowMessage = { viewModel.showMessage(it) },
                                existingQuotations = quotationsList,
                                isRetryOfFailedCreate = { viewModel.isRetryOfFailedCreate(it) },
                                onSaveAndCreateInvoice = { saved ->
                                    closeBuilder()
                                    homeDocumentMode = "QUOTATIONS"
                                    currentTab = BizQuoteTab.QUOTATIONS
                                    quotationToConvert = saved
                                }
                            )
                        } else if (editingWarranty != null) {
                            val targetToEdit = editingWarranty!!
                            WarrantyEditScreen(
                                warranty = targetToEdit,
                                quotations = quotationsList,
                                warrantyTerms = warrantyTermsList,
                                isSubmitting = isSubmittingWarranty,
                                submitError = warrantySubmitError,
                                onBack = {
                                    viewModel.clearWarrantySubmitError()
                                    editingWarranty = null
                                },
                                onCreateInlineWarrantyTerm = { term, done ->
                                    viewModel.saveWarrantyTerm(term, done)
                                },
                                onSaveChanges = { existing, draft ->
                                    viewModel.updateWarrantyCertificate(
                                        existingWarranty = existing,
                                        draft = draft,
                                        onUpdated = { updated ->
                                            editingWarranty = null
                                            homeDocumentMode = "WARRANTIES"
                                            newlyCreatedWarrantyPreview = updated
                                        }
                                    )
                                },
                                customers = customersList,
                                products = productsList
                            )
                        } else if (isBuildingWarranty) {
                            WarrantyBuilderScreen(
                                customers = customersList,
                                products = productsList,
                                warrantyTerms = warrantyTermsList,
                                entitlementSummary = entitlementSummary,
                                isSubmitting = isSubmittingWarranty,
                                submitError = warrantySubmitError,
                                onBack = {
                                    viewModel.clearWarrantySubmitError()
                                    isBuildingWarranty = false
                                },
                                onCreateInlineWarrantyTerm = { term, done ->
                                    viewModel.saveWarrantyTerm(term, done)
                                },
                                onSubmitWarranty = { warranty, idempotencyKey, alsoUpdateMasterAddress, selectedCustomer ->
                                    viewModel.createWarrantyCertificate(
                                        warranty = warranty,
                                        idempotencyKey = idempotencyKey,
                                        alsoUpdateCustomerMasterAddress = alsoUpdateMasterAddress,
                                        selectedCustomer = selectedCustomer,
                                        onCreated = { created ->
                                            isBuildingWarranty = false
                                            homeDocumentMode = "WARRANTIES"
                                            newlyCreatedWarrantyPreview = created
                                        }
                                    )
                                },
                                quotations = quotationsList
                            )
                        } else {
                            Crossfade(
                                targetState = currentTab,
                                animationSpec = tween(durationMillis = 150),
                                label = "main_tab_crossfade"
                            ) { activeTab ->
                            when (activeTab) {
                                BizQuoteTab.QUOTATIONS -> {
                                    QuotationsDashboardScreen(
                                        quotationsState = quotationsState,
                                        terms = termsList,
                                        businessProfile = currentBusinessProfile,
                                        quotaStatus = quotaStatus,
                                        entitlementSummary = entitlementSummary,
                                        isBusy = isBusy,
                                        showQuickStartChecklist = !appearanceState.onboardingCompleted,
                                        onDismissQuickStart = {
                                            onAppearanceStateChanged(prefsStore.setOnboardingCompleted(currentUserId, true))
                                        },
                                        onOpenBusinessProfile = {
                                            if (currentTab != BizQuoteTab.BUSINESS || !openedSettingsFromHome || requestedSettingsSection != "INFO") {
                                                openedSettingsFromHome = true
                                                requestedSettingsSection = "INFO"
                                                currentTab = BizQuoteTab.BUSINESS
                                            }
                                        },
                                        onOpenPlansAndBilling = { openBillingDialog() },
                                        onCreateNewQuotation = { requestCreateOrDuplicateQuotation() },
                                        onEditQuotation = { quote ->
                                            editingQuotation = quote
                                            duplicatingQuotation = null
                                            preselectedCustomerId = null
                                            isBuildingQuotation = true
                                        },
                                        onDuplicateQuotation = { quote ->
                                            requestCreateOrDuplicateQuotation(duplicate = quote)
                                        },
                                        onConvertToInvoice = { quote, invNo, invDate, invTerms, afterConvert ->
                                            viewModel.convertQuotationToInvoice(
                                                quotation = quote,
                                                invoiceNumber = invNo,
                                                invoiceDate = invDate,
                                                invoiceTerms = invTerms,
                                                onConverted = afterConvert
                                            )
                                        },
                                        onQuickAddTerm = { viewModel.saveTerm(it) },
                                        onUpdateStatus = { id, status -> viewModel.updateQuotationStatus(id, status) },
                                        onDeleteQuotation = { id -> viewModel.deleteQuotation(id) },
                                        onSeedSampleData = { viewModel.seedStarterData() },
                                        onShowMessage = { viewModel.showMessage(it) },
                                        onRetrySync = { viewModel.retryDataSync() },
                                        warrantiesState = warrantiesState,
                                        homeDocumentMode = homeDocumentMode,
                                        onChangeHomeDocumentMode = { homeDocumentMode = it },
                                        onCreateNewWarranty = { requestCreateWarranty() },
                                        onEditWarranty = { target ->
                                            if (!target.isEditableWithin7Days()) {
                                                viewModel.showMessage(WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE)
                                            } else {
                                                viewModel.clearWarrantySubmitError()
                                                newlyCreatedWarrantyPreview = null
                                                editingWarranty = target
                                            }
                                        },
                                        onDeleteWarranty = { id, done -> viewModel.deleteWarrantyCertificate(id, done) },
                                        onOpenQuotationPreview = { quote, showAsInvoice, onConvert ->
                                            rootQuotationPreview = RootQuotationPreviewState(
                                                quotation = quote,
                                                initialShowAsInvoice = showAsInvoice,
                                                onConvertToInvoice = onConvert
                                            )
                                        },
                                        onOpenWarrantyPreview = { warranty ->
                                            newlyCreatedWarrantyPreview = warranty
                                        },
                                        customerFilterId = customerHistoryFilterId,
                                        onClearCustomerFilter = { customerHistoryFilterId = null },
                                        onConvertToInvoiceWithDetails = { quote, invNo, invDate, invTerms, dueDate, onConverted, onError ->
                                            viewModel.convertQuotationToInvoice(
                                                quotation = quote,
                                                invoiceNumber = invNo,
                                                invoiceDate = invDate,
                                                invoiceTerms = invTerms,
                                                dueDate = dueDate,
                                                onConverted = onConverted,
                                                onError = onError
                                            )
                                        },
                                        onRecordPayment = { id, amountReceived, dueDate, onSuccess, onError ->
                                            viewModel.recordPayment(id, amountReceived, dueDate, onSuccess, onError)
                                        },
                                        quotationToConvert = quotationToConvert,
                                        onQuotationToConvertConsumed = { quotationToConvert = null },
                                        dashboardStats = dashboardStats,
                                        quotationsPaginationState = quotationsPaginationState,
                                        onLoadMoreQuotations = { viewModel.loadMoreQuotations() },
                                        onExportAllQuotations = { onReady, onError ->
                                            viewModel.exportAllQuotationsForCsv(onReady, onError)
                                        }
                                    )
                                }
                                BizQuoteTab.CUSTOMERS -> {
                                    CustomersCrudScreen(
                                        customersState = customersState,
                                        productsCount = productsList.size,
                                        isBusy = isBusy,
                                        onSaveCustomer = { customer, onSuccess, onError ->
                                            viewModel.saveCustomer(customer, onSuccess, onError)
                                        },
                                        onDeleteCustomer = { viewModel.deleteCustomer(it) },
                                        onSeedSampleData = { viewModel.seedStarterData() },
                                        onSwitchToProducts = { selectMainTab(BizQuoteTab.PRODUCTS) },
                                        onCreateQuoteForCustomer = { customer ->
                                            requestCreateOrDuplicateQuotation(customerId = customer.id)
                                        },
                                        onRetrySync = { viewModel.retryDataSync() },
                                        onViewCustomerHistory = { customer ->
                                            customerHistoryFilterId = customer.id
                                            homeDocumentMode = "QUOTATIONS"
                                            selectMainTab(BizQuoteTab.QUOTATIONS)
                                        },
                                        onShowMessage = { viewModel.showMessage(it) }
                                    )
                                }
                                BizQuoteTab.PRODUCTS -> {
                                    ProductsCrudScreen(
                                        productsState = productsState,
                                        customersCount = customersList.size,
                                        currencySymbol = CurrencyConfig.SYMBOL_INR,
                                        isBusy = isBusy,
                                        onSaveProduct = { product, onSuccess, onError ->
                                            viewModel.saveProduct(product, onSuccess, onError)
                                        },
                                        onDeleteProduct = { viewModel.deleteProduct(it) },
                                        onSeedSampleData = { viewModel.seedStarterData() },
                                        onSwitchToCustomers = { selectMainTab(BizQuoteTab.CUSTOMERS) },
                                        onRetrySync = { viewModel.retryDataSync() }
                                    )
                                }
                                BizQuoteTab.BUSINESS -> {
                                    BusinessProfileScreen(
                                        profileState = businessProfileState,
                                        userEmailOrPhone = userEmailOrPhone,
                                        userId = currentUserId,
                                        customers = customersList,
                                        products = productsList,
                                        terms = termsList,
                                        termsState = termsState,
                                        quotations = quotationsList,
                                        payments = paymentsList,
                                        cloudBackups = cloudBackupsList,
                                        entitlementSummary = entitlementSummary,
                                        isBusy = isBusy,
                                        appearanceState = appearanceState,
                                        requestedSection = requestedSettingsSection,
                                        openedDirectlyFromHome = openedSettingsFromHome,
                                        hubResetSignal = settingsHubResetCounter,
                                        onSectionConsumed = { requestedSettingsSection = null },
                                        onReturnToHome = {
                                            openedSettingsFromHome = false
                                            requestedSettingsSection = null
                                            currentTab = BizQuoteTab.QUOTATIONS
                                        },
                                        onSaveTerm = { viewModel.saveTerm(it) },
                                        onDeleteTerm = { viewModel.deleteTerm(it) },
                                        warrantyTermsState = warrantyTermsState,
                                        onSaveWarrantyTerm = { term, done -> viewModel.saveWarrantyTerm(term, done) },
                                        onDeleteWarrantyTerm = { termId, done -> viewModel.deleteWarrantyTerm(termId, done) },
                                        onSeedDefaultWarrantyTerms = { viewModel.seedDefaultWarrantyTerms() },
                                        onSeedSampleData = { viewModel.seedStarterData() },
                                        onRetrySync = { viewModel.retryDataSync() },
                                        onOpenPlansAndBilling = { openBillingDialog() },
                                        onSelectThemeMode = { mode ->
                                            onAppearanceStateChanged(prefsStore.setThemeMode(currentUserId, mode))
                                        },
                                        onSelectTheme = { themeId ->
                                            onAppearanceStateChanged(prefsStore.selectTheme(currentUserId, themeId))
                                        },
                                        onSaveCustomTheme = { spec: AppThemeSpec ->
                                            prefsStore.saveCustomTheme(currentUserId, spec, activateImmediately = true)
                                                .map { updated ->
                                                    onAppearanceStateChanged(updated)
                                                    Unit
                                                }
                                        },
                                        onDeleteCustomTheme = { themeId ->
                                            onAppearanceStateChanged(prefsStore.deleteCustomTheme(currentUserId, themeId))
                                        },
                                        onSelectFont = { fontId ->
                                            onAppearanceStateChanged(prefsStore.selectFont(currentUserId, fontId))
                                        },
                                        onImportCustomFontUri = { uri ->
                                            prefsStore.importCustomFontFromUri(currentUserId, uri)
                                                .map { (imported: FontOption, updated: UserAppearanceState) ->
                                                    onAppearanceStateChanged(updated)
                                                    imported
                                                }
                                        },
                                        onDeleteCustomFont = { fontId ->
                                            appearanceState.customFonts.firstOrNull { it.id == fontId }?.let {
                                                FontFamilyResolver.evict(it.filePath)
                                            }
                                            onAppearanceStateChanged(prefsStore.deleteCustomFont(currentUserId, fontId))
                                        },
                                        onChangeFontScale = { scale ->
                                            onAppearanceStateChanged(prefsStore.setFontScale(currentUserId, scale))
                                        },
                                        onSelectLanguage = onSelectLanguage,
                                        onResetAppearanceDefaults = {
                                            onAppearanceStateChanged(prefsStore.resetAppearanceToDefaults(currentUserId))
                                        },
                                        onRestartOnboardingTour = {
                                            showOnboardingTour = true
                                        },
                                        onSaveProfile = { profile, onSuccess, onError ->
                                            viewModel.saveBusinessProfile(profile, onSuccess, onError)
                                        },
                                        isBackupDataLoaded = listOf(
                                            businessProfileState, customersState, productsState,
                                            termsState, warrantyTermsState, quotationsState
                                        ).all { it is UiState.Success },
                                        onActiveSectionChanged = { section ->
                                            activeSettingsSection = section
                                        },
                                        onFetchCloudBackupPayload = { snap, onLoaded, onError ->
                                            viewModel.fetchCloudBackupPayload(snap, onLoaded, onError)
                                        },
                                        onUnsavedChangesChanged = { hasUnsavedProfileChanges = it },
                                        onCreateCloudBackup = { label, onSuccess, onError ->
                                            viewModel.createCloudBackupSnapshot(
                                                backupLabel = label,
                                                businessProfile = currentBusinessProfile,
                                                customers = customersList,
                                                products = productsList,
                                                terms = termsList,
                                                quotations = quotationsList,
                                                onSuccess = onSuccess,
                                                onError = onError
                                            )
                                        },
                                        onDeleteCloudBackup = { backupId ->
                                            viewModel.deleteCloudBackupSnapshot(backupId)
                                        },
                                        onRestoreFromJson = { jsonStr, onSuccess, onError ->
                                            viewModel.restoreFromJsonString(jsonStr, onSuccess, onError)
                                        },
                                        onShowMessage = { msg ->
                                            viewModel.showMessage(msg)
                                        },
                                        onSignOut = {
                                            signOutUser(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onBeforeSignOut = {
                                                    viewModel.prepareForSignOut()
                                                    onSessionSignedOut()
                                                }
                                            )
                                        },
                                        onDeleteAccount = { onSuccess, onError ->
                                            viewModel.deleteAccount(
                                                onSuccess = {
                                                    onSuccess()
                                                    signOutUser(
                                                        credentialManager = credentialManager,
                                                        scope = scope,
                                                        onBeforeSignOut = {
                                                            viewModel.prepareForSignOut()
                                                            onSessionSignedOut()
                                                        }
                                                    )
                                                    // The scope above is cancelled if the screen rotated during the deletion
                                                    runCatching { Firebase.auth.signOut() }
                                                },
                                                onError = onError
                                            )
                                        }
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }
        }

        pendingLeaveProfileAction?.let { leave ->
            DestructiveConfirmationDialog(
                title = "Discard unsaved changes?",
                message = "You have unsaved changes in your business profile. Leaving now will discard them.",
                confirmButtonText = "Discard",
                cancelButtonText = "Keep Editing",
                isDestructive = true,
                onConfirm = {
                    pendingLeaveProfileAction = null
                    leave()
                },
                onDismiss = { pendingLeaveProfileAction = null }
            )
        }

        if (showOnboardingTour) {
            OnboardingTourOverlay(
                onFinish = {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.ONBOARDING_COMPLETED,
                        stage = ProductAnalytics.Stage.ACTIVATION
                    )
                    showOnboardingTour = false
                    onAppearanceStateChanged(prefsStore.setOnboardingCompleted(currentUserId, true))
                },
                onSkip = {
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.ONBOARDING_SKIPPED,
                        stage = ProductAnalytics.Stage.ACTIVATION
                    )
                    showOnboardingTour = false
                    onAppearanceStateChanged(prefsStore.setOnboardingCompleted(currentUserId, true))
                }
            )
        }

        if (quotaLimitPrompt != null) {
            QuotaLimitReachedDialog(
                message = quotaLimitPrompt.orEmpty(),
                entitlement = entitlementSummary,
                onUpgradePremium = {
                    viewModel.dismissQuotaLimitPrompt()
                    openBillingDialog(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, source = "quota_limit_dialog")
                },
                onBuyCredits = {
                    viewModel.dismissQuotaLimitPrompt()
                    openBillingDialog(RazorpayPaymentClient.PLAN_PER_QUOTATION, source = "quota_limit_dialog")
                },
                onDismiss = {
                    viewModel.dismissQuotaLimitPrompt()
                }
            )
        }

        if (showRazorpayBillingDialog) {
            RazorpayPlansAndCheckoutDialog(
                businessProfile = currentBusinessProfile,
                payments = paymentsList,
                checkoutState = checkoutUiState,
                entitlementSummary = entitlementSummary,
                initialPlanType = billingDialogInitialPlan,
                onStartCheckout = { planType, quantity ->
                    viewModel.startRazorpayCheckout(planType = planType, quantity = quantity)
                },
                onRetryVerification = {
                    viewModel.retryPendingVerification()
                },
                onResetState = {
                    viewModel.resetCheckoutState()
                },
                onDismiss = {
                    showRazorpayBillingDialog = false
                    viewModel.resetCheckoutState()
                }
            )
        }

        if (rootQuotationPreview != null) {
            val previewState = rootQuotationPreview!!
            val exportRootQuotation: (Quotation, Boolean, Boolean, Boolean, PdfTarget) -> Unit =
                { q, asInvoice, onlyShowHeaderFooter, fitOnePage, target ->
                  rewardedExportGate {
                    AdsManager.noteExternalIntent()
                    scope.launch {
                        PdfAndWhatsAppHelper.generateQuotationPdfAsync(
                            context = context,
                            quotation = q,
                            businessProfile = currentBusinessProfile,
                            isInvoice = asInvoice,
                            onlyShowHeaderFooterOverride = onlyShowHeaderFooter,
                            fitToSinglePage = fitOnePage
                        ).onSuccess { export ->
                            when (target) {
                                PdfTarget.WHATSAPP -> PdfAndWhatsAppHelper.sendQuotationToWhatsApp(
                                    context = context,
                                    quotation = q,
                                    businessProfile = currentBusinessProfile,
                                    exportResult = export,
                                    isInvoice = asInvoice
                                )
                                PdfTarget.OTHER_APPS -> PdfAndWhatsAppHelper.sharePdf(
                                    context = context,
                                    exportResult = export,
                                    subject = if (asInvoice) {
                                        "Tax Invoice ${q.invoiceNumber.ifBlank { q.quoteNumber }}"
                                    } else {
                                        "Quotation ${q.quoteNumber}"
                                    },
                                    email = q.customerEmail
                                )
                                PdfTarget.DOWNLOAD -> {
                                    viewModel.showMessage("${if (asInvoice) "Invoice" else "Quotation"} PDF saved to ${export.savedToDownloadsPath}")
                                    PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                                }
                            }
                        }.onFailure { err ->
                            val action = if (target == PdfTarget.WHATSAPP) "share via WhatsApp" else "export PDF"
                            viewModel.showMessage(AppErrorHandler.mapException(err, action).userSummary)
                        }
                    }
                  }
                }
            QuotationDetailPreviewDialog(
                quotation = previewState.quotation,
                businessProfile = currentBusinessProfile,
                initialShowAsInvoice = previewState.initialShowAsInvoice,
                onDismiss = { rootQuotationPreview = null },
                onConvertToInvoice = previewState.onConvertToInvoice?.let { convertAction ->
                    { q ->
                        rootQuotationPreview = null
                        convertAction(q)
                    }
                },
                onDownloadPdf = { q, asInvoice, onlyShowHeaderFooter ->
                    exportRootQuotation(q, asInvoice, onlyShowHeaderFooter, false, PdfTarget.DOWNLOAD)
                },
                onSendWhatsApp = { q, asInvoice, onlyShowHeaderFooter ->
                    exportRootQuotation(q, asInvoice, onlyShowHeaderFooter, false, PdfTarget.WHATSAPP)
                },
                onDownloadPdfWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                    exportRootQuotation(q, asInvoice, onlyShowHeaderFooter, fitOnePage, PdfTarget.DOWNLOAD)
                },
                onSendWhatsAppWithPageMode = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                    exportRootQuotation(q, asInvoice, onlyShowHeaderFooter, fitOnePage, PdfTarget.WHATSAPP)
                },
                onShare = { q, asInvoice, onlyShowHeaderFooter, fitOnePage ->
                    exportRootQuotation(q, asInvoice, onlyShowHeaderFooter, fitOnePage, PdfTarget.OTHER_APPS)
                },
                useDialogWindow = false
            )
        }

        if (newlyCreatedWarrantyPreview != null) {
            val createdWarranty = newlyCreatedWarrantyPreview!!
            val resolvedInvoiceDetails = WarrantyInvoiceResolver.resolve(createdWarranty, quotationsList)
            val exportRootWarranty: (Boolean, PdfTarget) -> Unit = { fitOnePage, target ->
              rewardedExportGate {
                AdsManager.noteExternalIntent()
                scope.launch {
                    PdfAndWhatsAppHelper.generateWarrantyCertificatePdfAsync(
                        context = context,
                        warranty = createdWarranty,
                        businessProfile = currentBusinessProfile,
                        resolvedInvoiceDetails = resolvedInvoiceDetails,
                        fitToSinglePage = fitOnePage
                    ).onSuccess { export ->
                        when (target) {
                            PdfTarget.WHATSAPP -> PdfAndWhatsAppHelper.sendWarrantyToWhatsApp(
                                context = context,
                                warranty = createdWarranty,
                                businessProfile = currentBusinessProfile,
                                exportResult = export
                            )
                            PdfTarget.OTHER_APPS -> PdfAndWhatsAppHelper.sharePdf(
                                context = context,
                                exportResult = export,
                                subject = "Warranty Certificate ${createdWarranty.certificateNumber}",
                                email = createdWarranty.customerEmail
                            )
                            PdfTarget.DOWNLOAD -> {
                                viewModel.showMessage("Warranty Certificate PDF saved to ${export.savedToDownloadsPath}")
                                PdfAndWhatsAppHelper.openOrSharePdf(context, export)
                            }
                        }
                    }.onFailure { err ->
                        val action = if (target == PdfTarget.WHATSAPP) "share warranty via WhatsApp" else "export warranty PDF"
                        viewModel.showMessage(AppErrorHandler.mapException(err, action).userSummary)
                    }
                }
              }
            }
            WarrantyCertificatePreviewDialog(
                warranty = createdWarranty,
                businessProfile = currentBusinessProfile,
                onDownloadPdf = { exportRootWarranty(false, PdfTarget.DOWNLOAD) },
                onSendWhatsApp = { exportRootWarranty(false, PdfTarget.WHATSAPP) },
                onDownloadPdfWithPageMode = { fitOnePage -> exportRootWarranty(fitOnePage, PdfTarget.DOWNLOAD) },
                onSendWhatsAppWithPageMode = { fitOnePage -> exportRootWarranty(fitOnePage, PdfTarget.WHATSAPP) },
                onShare = { fitOnePage -> exportRootWarranty(fitOnePage, PdfTarget.OTHER_APPS) },
                onDismiss = { newlyCreatedWarrantyPreview = null },
                useDialogWindow = false,
                quotations = quotationsList,
                onEditWarranty = {
                    if (!createdWarranty.isEditableWithin7Days()) {
                        viewModel.showMessage(WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE)
                    } else {
                        viewModel.clearWarrantySubmitError()
                        newlyCreatedWarrantyPreview = null
                        editingWarranty = createdWarranty
                    }
                }
            )
        }
    }
}

