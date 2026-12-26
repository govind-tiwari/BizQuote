package com.example.ui.viewmodel

import com.example.BuildConfig
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupMetadataHelper
import com.example.data.BizQuoteRepository
import com.example.data.BusinessProfile
import com.example.data.CloudBackupSnapshot
import com.example.data.Customer
import com.example.data.DashboardStats
import com.example.data.EntitlementSummary
import com.example.data.FirestoreQueryDefaults
import com.example.data.MonthlyUsageRecord
import com.example.data.PaginationUiState
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuotaPolicyHelper
import com.example.data.RazorpayPayment
import com.example.data.TermCondition
import com.example.data.UiState
import com.example.data.UserPreferencesStore
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyEditDraft
import com.example.data.WarrantyInvoiceResolver
import com.example.data.WarrantyMonthlyUsageRecord
import com.example.data.WarrantyTerm
import com.example.data.mergeHeadAndOlderPages
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.example.ui.screens.RazorpayCheckoutUiState
import com.example.util.AppErrorHandler
import com.example.util.DataBackupHelper
import com.example.util.ProductAnalytics
import com.example.util.RazorpayApiException
import com.example.util.RazorpayCheckoutPayload
import com.example.util.RazorpayOrderResponse
import com.example.util.RazorpayPaymentClient
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

data class PaymentFlowTimings(
    val orderCreateClientMs: Long = 0L,
    val orderCreateServerMs: Long = 0L,
    val reusedExistingOrder: Boolean = false,
    val verifyClientMs: Long = 0L,
    val verifyServerMs: Long = 0L,
    val lastUpdatedAtMs: Long = 0L
)

/**
 * Tracks which Firestore collections are currently needed by visible screens/builders/dialogs.
 * Collections not needed by the active screen automatically detach their listeners after
 * `STOP_TIMEOUT_MILLIS` to minimize unnecessary reads and network traffic.
 */
data class FirestoreDemand(
    val quotations: Boolean = true,
    val warranties: Boolean = false,
    val customers: Boolean = false,
    val products: Boolean = false,
    val terms: Boolean = false,
    val warrantyTerms: Boolean = false,
    val payments: Boolean = false,
    val backups: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class BizQuoteViewModel(
    private val repository: BizQuoteRepository,
    private val currentUserId: String,
    initialLoginIdentifier: String = "",
    private val paymentClient: RazorpayPaymentClient = RazorpayPaymentClient(),
    private val idTokenProvider: suspend () -> String = {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
    },
    private val clearLocalUserData: () -> Unit = {
        val appContext = FirebaseApp.getInstance().applicationContext
        UserPreferencesStore(appContext).clearUser(currentUserId)
        DataBackupHelper.deleteLocalBackups(appContext, currentUserId)
    }
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _checkoutUiState = MutableStateFlow<RazorpayCheckoutUiState>(RazorpayCheckoutUiState.Idle)
    val checkoutUiState: StateFlow<RazorpayCheckoutUiState> = _checkoutUiState.asStateFlow()

    private val _serverEntitlementState = MutableStateFlow<EntitlementSummary?>(null)

    private val _quotaLimitPrompt = MutableStateFlow<String?>(null)
    val quotaLimitPrompt: StateFlow<String?> = _quotaLimitPrompt.asStateFlow()

    private val _isSubmittingWarranty = MutableStateFlow(false)
    val isSubmittingWarranty: StateFlow<Boolean> = _isSubmittingWarranty.asStateFlow()

    private val _warrantySubmitError = MutableStateFlow<String?>(null)
    val warrantySubmitError: StateFlow<String?> = _warrantySubmitError.asStateFlow()

    private val _lastPaymentTimings = MutableStateFlow<PaymentFlowTimings?>(null)
    val lastPaymentTimings: StateFlow<PaymentFlowTimings?> = _lastPaymentTimings.asStateFlow()

    private var pendingVerificationPayload: RazorpayCheckoutPayload? = null
    private var lastActiveOrderId: String? = null
    private var activeCheckoutRef: String? = null
    private var activeCheckoutPlanKey: String? = null
    private val verifiedPaymentIds = mutableSetOf<String>()

    // Key of the last quotation create that did not succeed. The same content sent again is a retry
    // and reuses the key; changed content is a new request, or the server would return the old version.
    private var pendingQuotationCreate: Pair<Quotation, String>? = null

    // Explicitly gated to false BEFORE Firebase.auth.signOut() so Firestore listeners detach cleanly
    // instead of firing terminal PERMISSION_DENIED errors into cached StateFlows.
    private val _isSessionActive = MutableStateFlow(true)
    private val permissionRecoveryAttempted = AtomicBoolean(false)

    // Incrementing this counter cleanly re-subscribes all live Firestore streams when user taps Retry.
    private val _retryTrigger = MutableStateFlow(0)

    private val _demand = MutableStateFlow(FirestoreDemand())
    fun updateFirestoreDemand(demand: FirestoreDemand) {
        if (_demand.value != demand) {
            _demand.value = demand
        }
    }

    private fun demandStream(selector: (FirestoreDemand) -> Boolean): Flow<Pair<Boolean, Int>> =
        combine(_isSessionActive, _retryTrigger, _demand.map(selector)) { active, retry, needed ->
            (active && needed) to retry
        }

    // Cursor pagination backing state for Quotations (preserves live head page + loaded older pages)
    private val _olderQuotations = MutableStateFlow<List<Quotation>>(emptyList())
    private val _quotationsPagination = MutableStateFlow(PaginationUiState())
    val quotationsPaginationState: StateFlow<PaginationUiState> = _quotationsPagination.asStateFlow()
    private var quotationsCursor: DocumentSnapshot? = null
    private var quotationsHeadLoaded = false

    // Cursor pagination backing state for Warranties
    private val _olderWarranties = MutableStateFlow<List<WarrantyCertificate>>(emptyList())
    private val _warrantiesPagination = MutableStateFlow(PaginationUiState())
    val warrantiesPaginationState: StateFlow<PaginationUiState> = _warrantiesPagination.asStateFlow()
    private var warrantiesCursor: DocumentSnapshot? = null

    private val streamControl: Flow<Pair<Boolean, Int>> = combine(_isSessionActive, _retryTrigger) { active, retry ->
        active to retry
    }

    init {
        refreshEntitlementsFromServer(silent = true)
    }

    /**
     * Must be invoked synchronously BEFORE Firebase.auth.signOut() so all Firestore snapshot listeners
     * cancel immediately while the session is still shutting down.
     */
    fun prepareForSignOut() {
        _isSessionActive.value = false
        _serverEntitlementState.value = null
        _statusMessage.value = null
        _quotaLimitPrompt.value = null
        pendingVerificationPayload = null
        lastActiveOrderId = null
        activeCheckoutRef = null
        activeCheckoutPlanKey = null
        pendingQuotationCreate = null
        verifiedPaymentIds.clear()
        _checkoutUiState.value = RazorpayCheckoutUiState.Idle
    }

    fun warmUpPaymentBackend() {
        if (!_isSessionActive.value) return
        viewModelScope.launch {
            paymentClient.warmUpBackend()
                .onSuccess { ms -> Log.d(TAG, "Payment backend warmed in ${ms}ms") }
                .onFailure { err -> Log.d(TAG, "Payment backend warm-up skipped: ${err.message}") }
        }
    }

    fun retryDataSync() {
        permissionRecoveryAttempted.set(false)
        _isSessionActive.value = true
        _olderQuotations.value = emptyList()
        _olderWarranties.value = emptyList()
        quotationsCursor = null
        warrantiesCursor = null
        quotationsHeadLoaded = false
        _quotationsPagination.value = PaginationUiState()
        _warrantiesPagination.value = PaginationUiState()
        _retryTrigger.value += 1
        refreshEntitlementsFromServer(silent = true)
        _statusMessage.value = "Reconnecting and refreshing your workspace..."
    }

    private fun tryRecoverFromPermissionDenied(firestoreError: FirebaseFirestoreException?): Boolean {
        if (!_isSessionActive.value) return true
        if (firestoreError?.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) return false
        val currentAuthUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return false
        if (currentAuthUser.uid != currentUserId) return false
        if (!permissionRecoveryAttempted.compareAndSet(false, true)) return false

        viewModelScope.launch {
            runCatching { currentAuthUser.getIdToken(true).await() }
            if (_isSessionActive.value) {
                _retryTrigger.value += 1
            }
        }
        return true
    }

    fun dismissQuotaLimitPrompt() {
        _quotaLimitPrompt.value = null
    }

    fun showQuotaLimitPrompt(message: String = QuotaPolicyHelper.QUOTA_EXCEEDED_MESSAGE) {
        val docType = if (message.contains("warranty", ignoreCase = true)) "warranty" else "quotation"
        ProductAnalytics.track(
            name = ProductAnalytics.Event.QUOTA_LIMIT_PROMPT_SHOWN,
            stage = ProductAnalytics.Stage.DISCOVERY,
            params = mapOf("document_type" to docType)
        )
        _quotaLimitPrompt.value = message
    }

    fun clearWarrantySubmitError() {
        _warrantySubmitError.value = null
    }

    fun refreshEntitlementsFromServer(silent: Boolean = false) {
        if (!_isSessionActive.value) return
        viewModelScope.launch {
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            if (idToken.isBlank() || !_isSessionActive.value) return@launch
            paymentClient.fetchEntitlements(idToken)
                .onSuccess { summary ->
                    if (_isSessionActive.value) {
                        _serverEntitlementState.value = summary
                    }
                }
                .onFailure { err ->
                    if (!silent) {
                        Log.w(TAG, "Entitlement refresh failed: ${err.message}")
                    }
                }
        }
    }

    val businessProfileState: StateFlow<UiState<BusinessProfile?>> =
        streamControl.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeBusinessProfile(currentUserId)
                .map<BusinessProfile?, UiState<BusinessProfile?>> { profile ->
                    if (profile == null && initialLoginIdentifier.isNotBlank()) {
                        val isPhone = initialLoginIdentifier.any { it.isDigit() } && !initialLoginIdentifier.contains("@")
                        UiState.Success(
                            BusinessProfile(
                                userId = currentUserId,
                                businessName = "My Business",
                                email = if (!isPhone) initialLoginIdentifier else "",
                                phone = if (isPhone) initialLoginIdentifier else ""
                            )
                        )
                    } else {
                        UiState.Success(profile)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load your business profile")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val dashboardStatsState: StateFlow<DashboardStats?> =
        streamControl.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeDashboardStats(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(null)
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val customersState: StateFlow<UiState<List<Customer>>> =
        demandStream { it.customers }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeCustomers(currentUserId)
                .map<List<Customer>, UiState<List<Customer>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load customers")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val productsState: StateFlow<UiState<List<Product>>> =
        demandStream { it.products }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeProducts(currentUserId)
                .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load products")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val termsState: StateFlow<UiState<List<TermCondition>>> =
        demandStream { it.terms }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeTerms(currentUserId)
                .map<List<TermCondition>, UiState<List<TermCondition>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load terms & conditions")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val quotationComparator = compareByDescending<Quotation> { it.createdAt ?: Timestamp(0, 0) }
    private val warrantyComparator = compareByDescending<WarrantyCertificate> { it.createdAt ?: Timestamp(0, 0) }

    val quotationsState: StateFlow<UiState<List<Quotation>>> =
        demandStream { it.quotations }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            combine(
                repository.observeQuotations(currentUserId, FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE),
                _olderQuotations
            ) { liveHead, older ->
                if (!quotationsHeadLoaded && _olderQuotations.value.isEmpty()) {
                    quotationsHeadLoaded = true
                    val hasMore = liveHead.size >= FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE
                    _quotationsPagination.value = _quotationsPagination.value.copy(hasMore = hasMore)
                }
                val merged = mergeHeadAndOlderPages(
                    liveHead = liveHead,
                    olderPages = older,
                    idSelector = { it.id },
                    sortComparator = quotationComparator
                )
                UiState.Success(merged) as UiState<List<Quotation>>
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load quotations")
                emit(UiState.Error(mapped.userSummary))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun loadMoreQuotations() {
        val current = _quotationsPagination.value
        if (current.isLoadingMore || !current.hasMore) return
        viewModelScope.launch {
            _quotationsPagination.value = current.copy(isLoadingMore = true, loadMoreError = null)
            // First cursor fetch establishes the DocumentSnapshot boundary if we only had live head items.
            val res = if (quotationsCursor == null) {
                val headPage = repository.fetchQuotationsPage(
                    userId = currentUserId,
                    pageSize = FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE,
                    startAfterDoc = null
                )
                val first = headPage.getOrNull()
                if (first != null && first.hasMore && first.lastVisible != null) {
                    quotationsCursor = first.lastVisible
                    repository.fetchQuotationsPage(
                        userId = currentUserId,
                        pageSize = FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE,
                        startAfterDoc = quotationsCursor
                    )
                } else {
                    headPage
                }
            } else {
                repository.fetchQuotationsPage(
                    userId = currentUserId,
                    pageSize = FirestoreQueryDefaults.QUOTATIONS_PAGE_SIZE,
                    startAfterDoc = quotationsCursor
                )
            }
            res.onSuccess { page ->
                quotationsCursor = page.lastVisible ?: quotationsCursor
                val existing = _olderQuotations.value
                val existingIds = existing.map { it.id }.toSet()
                val appended = page.items.filterNot { it.id in existingIds }
                _olderQuotations.value = existing + appended
                _quotationsPagination.value = PaginationUiState(
                    isLoadingMore = false,
                    hasMore = page.hasMore && page.items.isNotEmpty(),
                    loadMoreError = null
                )
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "load older quotations")
                _quotationsPagination.value = current.copy(
                    isLoadingMore = false,
                    loadMoreError = mapped.userSummary
                )
            }
        }
    }

    fun exportAllQuotationsForCsv(
        onReady: (List<Quotation>) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.fetchAllQuotationsForExport(currentUserId)
            _isBusy.value = false
            res.onSuccess(onReady).onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "export quotations")
                onError(mapped.userSummary)
            }
        }
    }

    val paymentsState: StateFlow<UiState<List<RazorpayPayment>>> =
        demandStream { it.payments }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observePayments(currentUserId)
                .map<List<RazorpayPayment>, UiState<List<RazorpayPayment>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load payment history")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val cloudBackupsState: StateFlow<UiState<List<CloudBackupSnapshot>>> =
        demandStream { it.backups }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeCloudBackups(currentUserId)
                .map<List<CloudBackupSnapshot>, UiState<List<CloudBackupSnapshot>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load cloud backups")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val monthlyUsageState: StateFlow<MonthlyUsageRecord?> =
        streamControl.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeMonthlyUsage(currentUserId, QuotaPolicyHelper.currentIstPeriodId())
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    emit(null)
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val warrantyTermsState: StateFlow<UiState<List<WarrantyTerm>>> =
        demandStream { it.warrantyTerms }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeWarrantyTerms(currentUserId)
                .map<List<WarrantyTerm>, UiState<List<WarrantyTerm>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load warranty terms")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val warrantiesState: StateFlow<UiState<List<WarrantyCertificate>>> =
        demandStream { it.warranties }.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            combine(
                repository.observeWarranties(currentUserId, FirestoreQueryDefaults.WARRANTIES_PAGE_SIZE),
                _olderWarranties
            ) { liveHead, older ->
                if (_olderWarranties.value.isEmpty()) {
                    _warrantiesPagination.value = _warrantiesPagination.value.copy(
                        hasMore = liveHead.size >= FirestoreQueryDefaults.WARRANTIES_PAGE_SIZE
                    )
                }
                val merged = mergeHeadAndOlderPages(
                    liveHead = liveHead,
                    olderPages = older,
                    idSelector = { it.id },
                    sortComparator = warrantyComparator
                )
                UiState.Success(merged) as UiState<List<WarrantyCertificate>>
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load warranty certificates")
                emit(UiState.Error(mapped.userSummary))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val warrantyMonthlyUsageState: StateFlow<WarrantyMonthlyUsageRecord?> =
        streamControl.flatMapLatest { (active, _) ->
            if (!active) return@flatMapLatest emptyFlow()
            repository.observeWarrantyMonthlyUsage(currentUserId, QuotaPolicyHelper.currentIstPeriodId())
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (tryRecoverFromPermissionDenied(firestoreError)) return@catch
                    emit(null)
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val entitlementSummary: StateFlow<EntitlementSummary> =
        combine(
            businessProfileState,
            monthlyUsageState,
            warrantyMonthlyUsageState,
            _serverEntitlementState
        ) { profileUiState, monthlyUsage, warrantyUsage, serverSnapshot ->
            val nowMillis = System.currentTimeMillis()
            val profile = (profileUiState as? UiState.Success)?.data
            val firestoreSummary = QuotaPolicyHelper.computeEntitlementSummary(
                profile = profile,
                monthlyUsage = monthlyUsage,
                warrantyMonthlyUsage = warrantyUsage,
                nowMillis = nowMillis,
                isServerSynced = false
            )
            if (serverSnapshot == null || serverSnapshot.periodId != firestoreSummary.periodId) {
                firestoreSummary
            } else {
                // Re-evaluate live expiry while merging fresher server/Firestore counters cleanly
                val mergedExpires = maxOf(firestoreSummary.premiumExpiresAtMillis, serverSnapshot.premiumExpiresAtMillis)
                val mergedStarted = maxOf(firestoreSummary.premiumStartedAtMillis, serverSnapshot.premiumStartedAtMillis)
                val isPremiumActive = mergedExpires > nowMillis &&
                    (firestoreSummary.isPremiumActive || serverSnapshot.isPremiumActive)
                val isPremiumExpired = !isPremiumActive && mergedExpires > 0L && mergedExpires <= nowMillis
                val remainingDays = if (isPremiumActive) {
                    maxOf(
                        1,
                        kotlin.math.ceil(
                            (mergedExpires - nowMillis).coerceAtLeast(0L).toDouble() / Quotation.ONE_DAY_MS.toDouble()
                        ).toInt()
                    )
                } else {
                    0
                }
                val mergedFreeUsed = maxOf(firestoreSummary.monthlyFreeUsed, serverSnapshot.monthlyFreeUsed)
                val mergedFreeRemaining = (QuotaPolicyHelper.FREE_MONTHLY_LIMIT - mergedFreeUsed).coerceAtLeast(0)
                val mergedCreditsTotal = maxOf(firestoreSummary.purchasedCreditsTotal, serverSnapshot.purchasedCreditsTotal)
                val mergedCreditsConsumed = maxOf(firestoreSummary.purchasedCreditsConsumed, serverSnapshot.purchasedCreditsConsumed)
                val mergedCreditsRemaining = (mergedCreditsTotal - mergedCreditsConsumed).coerceAtLeast(0)
                val canCreate = isPremiumActive || mergedFreeRemaining > 0 || mergedCreditsRemaining > 0

                val mergedWarrantyFreeUsed = maxOf(firestoreSummary.warrantyFreeUsed, serverSnapshot.warrantyFreeUsed)
                val mergedWarrantyFreeRemaining = (QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT - mergedWarrantyFreeUsed).coerceAtLeast(0)
                val mergedWarrantyTotal = maxOf(firestoreSummary.warrantyTotalCreatedInPeriod, serverSnapshot.warrantyTotalCreatedInPeriod)
                val canCreateWarranty = isPremiumActive || mergedWarrantyFreeRemaining > 0

                EntitlementSummary(
                    periodId = firestoreSummary.periodId,
                    periodStartMillis = serverSnapshot.periodStartMillis.takeIf { it > 0L } ?: firestoreSummary.periodStartMillis,
                    periodEndMillis = serverSnapshot.periodEndMillis.takeIf { it > 0L } ?: firestoreSummary.periodEndMillis,
                    effectivePlan = when {
                        isPremiumActive -> RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM
                        mergedCreditsRemaining > 0 -> "CREDITS"
                        else -> "FREE"
                    },
                    isPremiumActive = isPremiumActive,
                    isPremiumExpired = isPremiumExpired,
                    premiumStatus = when {
                        isPremiumActive -> "ACTIVE"
                        isPremiumExpired -> "EXPIRED"
                        else -> "NONE"
                    },
                    premiumStartedAtMillis = mergedStarted,
                    premiumExpiresAtMillis = mergedExpires,
                    premiumRemainingDays = remainingDays,
                    monthlyFreeAllowance = QuotaPolicyHelper.FREE_MONTHLY_LIMIT,
                    monthlyFreeUsed = mergedFreeUsed,
                    monthlyFreeRemaining = mergedFreeRemaining,
                    totalCreatedInPeriod = maxOf(firestoreSummary.totalCreatedInPeriod, serverSnapshot.totalCreatedInPeriod),
                    purchasedCreditsTotal = mergedCreditsTotal,
                    purchasedCreditsConsumed = mergedCreditsConsumed,
                    purchasedCreditsRemaining = mergedCreditsRemaining,
                    totalAvailableQuotations = if (isPremiumActive) null else (mergedFreeRemaining + mergedCreditsRemaining),
                    canCreateQuotation = canCreate,
                    warrantyFreeAllowance = QuotaPolicyHelper.FREE_MONTHLY_WARRANTY_LIMIT,
                    warrantyFreeUsed = mergedWarrantyFreeUsed,
                    warrantyFreeRemaining = mergedWarrantyFreeRemaining,
                    warrantyTotalCreatedInPeriod = mergedWarrantyTotal,
                    canCreateWarranty = canCreateWarranty,
                    isServerSynced = true
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = QuotaPolicyHelper.computeEntitlementSummary(profile = null, monthlyUsage = null)
        )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    private fun rejectIfBusy(onError: (String) -> Unit = {}): Boolean {
        if (!_isBusy.value) return false
        _statusMessage.value = BUSY_MESSAGE
        onError(BUSY_MESSAGE)
        return true
    }

    fun saveBusinessProfile(
        profile: BusinessProfile,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        // A form that opened before the profile loaded is blank, and a save would overwrite the real profile
        if (businessProfileState.value !is UiState.Success) {
            val msg = "Your business profile has not loaded yet. Check your internet connection, tap Retry, and save again."
            _statusMessage.value = msg
            onError(msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveBusinessProfile(currentUserId, profile)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Business profile & settings saved."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "save business profile")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun saveCustomer(
        customer: Customer,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveCustomer(currentUserId, customer)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = if (customer.id.isBlank()) "Customer added." else "Customer updated."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "save customer")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun deleteCustomer(
        customerId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteCustomer(currentUserId, customerId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Customer deleted."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "delete customer")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun saveProduct(
        product: Product,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveProduct(currentUserId, product)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = if (product.id.isBlank()) "Product added to catalog." else "Product updated."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "save product")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun deleteProduct(
        productId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProduct(currentUserId, productId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Product removed."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "delete product")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun saveTerm(
        term: TermCondition,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTerm(currentUserId, term)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = if (term.id.isBlank()) "Term & Condition added." else "Term & Condition updated."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "save term & condition")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun deleteTerm(
        termId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteTerm(currentUserId, termId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Term & Condition deleted."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "delete term & condition")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    // =========================================================================
    // Separate Warranty Terms & Conditions + Warranty Certificate Management
    // =========================================================================

    fun saveWarrantyTerm(
        term: WarrantyTerm,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (rejectIfBusy()) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveWarrantyTerm(currentUserId, term)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = if (term.id.isBlank()) "Warranty term added." else "Warranty term updated."
                onDone(true)
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "save warranty term")
                _statusMessage.value = mapped.userSummary
                onDone(false)
            }
        }
    }

    fun deleteWarrantyTerm(
        termId: String,
        onDone: (Result<Unit>) -> Unit = {}
    ) {
        if (_isBusy.value) {
            onDone(Result.failure(IllegalStateException("Another operation is in progress.")))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteWarrantyTerm(currentUserId, termId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Warranty term deleted."
                onDone(Result.success(Unit))
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "delete warranty term")
                _statusMessage.value = mapped.userSummary
                onDone(Result.failure(Exception(mapped.userSummary)))
            }
        }
    }

    fun seedDefaultWarrantyTerms() {
        if (rejectIfBusy()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.seedDefaultWarrantyTerms(currentUserId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Standard warranty clauses added."
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "add default warranty terms")
                _statusMessage.value = mapped.userSummary
            }
        }
    }

    fun createWarrantyCertificate(
        warranty: WarrantyCertificate,
        idempotencyKey: String,
        alsoUpdateCustomerMasterAddress: Boolean,
        selectedCustomer: Customer?,
        onCreated: (WarrantyCertificate) -> Unit = {}
    ) {
        if (_isSubmittingWarranty.value) {
            _statusMessage.value = BUSY_MESSAGE
            return
        }
        viewModelScope.launch {
            _isSubmittingWarranty.value = true
            _warrantySubmitError.value = null
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            if (idToken.isBlank()) {
                _isSubmittingWarranty.value = false
                val msg = "Your sign-in session expired. Please sign in again before issuing a warranty certificate."
                _warrantySubmitError.value = msg
                _statusMessage.value = msg
                return@launch
            }
            val result = paymentClient.createAuthorizedWarranty(
                firebaseIdToken = idToken,
                warranty = warranty,
                idempotencyKey = idempotencyKey
            )
            _isSubmittingWarranty.value = false
            result.onSuccess { response ->
                _serverEntitlementState.value = response.entitlement
                if (!response.serverPersistedInvoiceSnapshot &&
                    warranty.hasStoredInvoiceSnapshot() &&
                    response.warranty.id.isNotBlank()
                ) {
                    repository.attachInitialWarrantyInvoiceSnapshot(
                        userId = currentUserId,
                        warrantyId = response.warranty.id,
                        warranty = response.warranty
                    )
                }
                if (alsoUpdateCustomerMasterAddress &&
                    selectedCustomer != null &&
                    selectedCustomer.id.isNotBlank() &&
                    warranty.customerAddress.isNotBlank() &&
                    warranty.customerAddress.trim() != selectedCustomer.address.trim()
                ) {
                    repository.saveCustomer(
                        currentUserId,
                        selectedCustomer.copy(address = warranty.customerAddress.trim())
                    )
                }
                _statusMessage.value = if (response.alreadyExisted) {
                    "Warranty Certificate ${response.warranty.certificateNumber} already issued."
                } else {
                    "Warranty Certificate ${response.warranty.certificateNumber} issued!"
                }
                ProductAnalytics.track(
                    name = ProductAnalytics.Event.WARRANTY_CREATED,
                    stage = ProductAnalytics.Stage.CORE_WORKFLOW,
                    params = mapOf(
                        "duration_years" to response.warranty.durationYears.toString(),
                        "already_existed" to response.alreadyExisted.toString(),
                        "is_premium" to response.entitlement.isPremiumActive.toString()
                    )
                )
                onCreated(response.warranty)
            }.onFailure { err ->
                val apiErr = err as? RazorpayApiException
                if (apiErr != null && apiErr.errorCode.equals("WARRANTY_QUOTA_EXCEEDED", ignoreCase = true)) {
                    apiErr.entitlement?.let { _serverEntitlementState.value = it }
                    showQuotaLimitPrompt(apiErr.message)
                } else {
                    val msg = apiErr?.message ?: AppErrorHandler.mapException(err, "issue warranty certificate").userSummary
                    _warrantySubmitError.value = msg
                    _statusMessage.value = msg
                }
            }
        }
    }

    /**
     * Updates all user-editable fields of an existing warranty certificate in place within the
     * 7-day editing window anchored on `createdAt`.
     * - Enforces the 7-day rule on client, backend API (`PATCH /api/warranties/:warrantyId`), and
     *   Firestore Security Rules (`request.time <= existing().createdAt + duration.value(7, 'd')`).
     * - Calls backend API first when configured; falls back to rules-enforced Firestore update ONLY
     *   if the backend route is not yet deployed (`ROUTE_NOT_FOUND` / `BACKEND_URL_NOT_CONFIGURED` / `503`),
     *   NEVER bypassing `403 WARRANTY_EDIT_WINDOW_EXPIRED` or validation errors.
     * - Never creates a duplicate certificate, never consumes warranty quota, and never modifies
     *   original invoice, customer/product catalog, or payment records.
     */
    fun updateWarrantyCertificate(
        existingWarranty: WarrantyCertificate,
        draft: WarrantyEditDraft,
        onUpdated: (WarrantyCertificate) -> Unit = {}
    ) {
        if (_isSubmittingWarranty.value) {
            _statusMessage.value = BUSY_MESSAGE
            return
        }
        if (existingWarranty.id.isBlank()) {
            val msg = "Cannot edit this warranty certificate because its record ID is missing."
            _warrantySubmitError.value = msg
            _statusMessage.value = msg
            return
        }
        val nowMillis = System.currentTimeMillis()
        if (!existingWarranty.isEditableWithin7Days(nowMillis)) {
            val msg = WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE
            _warrantySubmitError.value = msg
            _statusMessage.value = msg
            return
        }
        val validationError = WarrantyInvoiceResolver.validateFullEdit(draft)
        if (validationError != null) {
            _warrantySubmitError.value = validationError
            _statusMessage.value = validationError
            return
        }

        viewModelScope.launch {
            _isSubmittingWarranty.value = true
            _warrantySubmitError.value = null

            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            val backendResult: Result<WarrantyCertificate>? = if (idToken.isNotBlank()) {
                paymentClient.updateAuthorizedWarranty(
                    firebaseIdToken = idToken,
                    existingWarranty = existingWarranty,
                    draft = draft
                )
            } else {
                null
            }

            if (backendResult != null && backendResult.isSuccess) {
                val savedWarranty = backendResult.getOrThrow()
                _isSubmittingWarranty.value = false
                _statusMessage.value = "Warranty Certificate ${savedWarranty.certificateNumber} updated!"
                onUpdated(savedWarranty)
                return@launch
            }

            val backendError = backendResult?.exceptionOrNull()
            val apiErr = backendError as? RazorpayApiException
            val canFallbackToFirestore = backendResult == null || (
                apiErr != null && (
                    apiErr.errorCode.equals("ROUTE_NOT_FOUND", ignoreCase = true) ||
                        apiErr.errorCode.equals("BACKEND_URL_NOT_CONFIGURED", ignoreCase = true) ||
                        apiErr.errorCode.equals("WARRANTY_UPDATE_UNAVAILABLE", ignoreCase = true) ||
                        apiErr.errorCode.equals("LEGACY_WARRANTY_UPDATE_ENDPOINT", ignoreCase = true) ||
                        apiErr.httpStatus == 503
                    )
                )

            if (!canFallbackToFirestore) {
                _isSubmittingWarranty.value = false
                val msg = apiErr?.message
                    ?: AppErrorHandler.mapException(backendError ?: IllegalStateException("Update failed"), "update warranty certificate").userSummary
                _warrantySubmitError.value = msg
                _statusMessage.value = msg
                return@launch
            }

            // Fallback to direct Firestore update ONLY when the backend route is not yet deployed.
            // Firestore Security Rules enforce the identical 7-day server-time window and field validation.
            val result = repository.updateWarranty(
                userId = currentUserId,
                existingWarranty = existingWarranty,
                draft = draft,
                nowMillis = nowMillis
            )
            _isSubmittingWarranty.value = false
            result.onSuccess { savedWarranty ->
                _statusMessage.value = "Warranty Certificate ${savedWarranty.certificateNumber} updated!"
                onUpdated(savedWarranty)
            }.onFailure { err ->
                val msg = if (err.message == WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE) {
                    WarrantyCertificate.EDIT_WINDOW_EXPIRED_MESSAGE
                } else {
                    AppErrorHandler.mapException(err, "update warranty certificate").userSummary
                }
                _warrantySubmitError.value = msg
                _statusMessage.value = msg
            }
        }
    }

    fun deleteWarrantyCertificate(
        warrantyId: String,
        onDone: (Result<Unit>) -> Unit = {}
    ) {
        if (_isBusy.value) {
            onDone(Result.failure(IllegalStateException("Another operation is in progress.")))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteWarranty(currentUserId, warrantyId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Warranty certificate deleted."
                onDone(Result.success(Unit))
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "delete warranty certificate")
                _statusMessage.value = mapped.userSummary
                onDone(Result.failure(Exception(mapped.userSummary)))
            }
        }
    }

    /**
     * Fills the fields that the editor does not own, so an edit never resets them: payment fields come
     * from the stored record, and a missing GSTIN comes from the customer. The stored GSTIN is used only when
     * the customer record no longer exists, so a GSTIN that was cleared on the customer stays cleared.
     */
    private fun withStoredFields(quotation: Quotation): Quotation {
        val stored = (quotationsState.value as? UiState.Success)?.data
            ?.firstOrNull { quotation.id.isNotBlank() && it.id == quotation.id }
        val customer = (customersState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == quotation.customerId }
        val storedTaxId = stored?.takeIf { it.customerId == quotation.customerId }?.customerTaxId.orEmpty()
        return quotation.copy(
            customerTaxId = quotation.customerTaxId.ifBlank { customer?.taxId ?: storedTaxId }.trim(),
            amountReceived = stored?.amountReceived ?: quotation.amountReceived,
            dueDate = stored?.dueDate ?: quotation.dueDate
        )
    }

    /** True when [quotation] is the unchanged content of a create that failed, so it reuses the same idempotency key. */
    fun isRetryOfFailedCreate(quotation: Quotation): Boolean =
        quotation.id.isBlank() && pendingQuotationCreate?.first == quotation

    fun saveQuotation(
        quotation: Quotation,
        onSaved: (Quotation) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        val isEditing = quotation.id.isNotBlank()
        viewModelScope.launch {
            _isBusy.value = true
            if (isEditing) {
                // Editing an existing quotation never consumes monthly free quota or purchased credits
                val result = repository.saveQuotation(currentUserId, withStoredFields(quotation))
                _isBusy.value = false
                result.onSuccess { savedQuote ->
                    _statusMessage.value = "Quotation ${savedQuote.quoteNumber} updated!"
                    onSaved(savedQuote)
                }.onFailure { err ->
                    val mapped = AppErrorHandler.mapException(err, "update quotation")
                    _statusMessage.value = mapped.userSummary
                    onError(mapped.userSummary)
                }
            } else {
                // Creating or duplicating a quotation MUST be authorized atomically on the backend
                val idToken = runCatching { idTokenProvider() }.getOrDefault("")
                if (idToken.isBlank()) {
                    _isBusy.value = false
                    val msg = "Your sign-in session expired. Please sign in again before creating a quotation."
                    _statusMessage.value = msg
                    onError(msg)
                    return@launch
                }
                val idempotencyKey = pendingQuotationCreate?.takeIf { it.first == quotation }?.second
                    ?: "qt_${UUID.randomUUID().toString().replace("-", "").take(24)}"
                pendingQuotationCreate = quotation to idempotencyKey
                val result = paymentClient.createAuthorizedQuotation(
                    firebaseIdToken = idToken,
                    quotation = withStoredFields(quotation),
                    idempotencyKey = idempotencyKey
                )
                _isBusy.value = false
                result.onSuccess { response ->
                    pendingQuotationCreate = null
                    _serverEntitlementState.value = response.entitlement
                    _statusMessage.value = when {
                        response.quotation.status == "DRAFT" ->
                            "Draft ${response.quotation.quoteNumber} saved."
                        response.entitlementTypeUsed == "PURCHASED_CREDIT" ->
                            "Quotation ${response.quotation.quoteNumber} created using 1 purchased credit."
                        else ->
                            "Quotation ${response.quotation.quoteNumber} created!"
                    }
                    ProductAnalytics.track(
                        name = ProductAnalytics.Event.QUOTATION_CREATED,
                        stage = ProductAnalytics.Stage.CORE_WORKFLOW,
                        params = mapOf(
                            "entitlement_used" to response.entitlementTypeUsed.ifBlank { "UNKNOWN" },
                            "status" to response.quotation.status,
                            "items_count" to response.quotation.items.size.toString()
                        )
                    )
                    onSaved(response.quotation)
                }.onFailure { err ->
                    val apiErr = err as? RazorpayApiException
                    if (apiErr != null && apiErr.errorCode.equals("QUOTA_EXCEEDED", ignoreCase = true)) {
                        apiErr.entitlement?.let { _serverEntitlementState.value = it }
                        showQuotaLimitPrompt(apiErr.message)
                        onError(apiErr.message)
                    } else {
                        val msg = apiErr?.message ?: AppErrorHandler.mapException(err, "create quotation").userSummary
                        _statusMessage.value = msg
                        onError(msg)
                    }
                }
            }
        }
    }

    fun convertQuotationToInvoice(
        quotation: Quotation,
        invoiceNumber: String,
        invoiceDate: String,
        invoiceTerms: List<String>,
        dueDate: String = "",
        customerTaxId: String? = null,
        onConverted: (Quotation) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.convertQuotationToInvoice(
                userId = currentUserId,
                quotation = quotation,
                invoiceNumber = invoiceNumber,
                invoiceDate = invoiceDate,
                invoiceTerms = invoiceTerms,
                dueDate = dueDate,
                customerTaxId = customerTaxId
            )
            _isBusy.value = false
            result.onSuccess { updatedQuote ->
                ProductAnalytics.track(
                    name = ProductAnalytics.Event.INVOICE_CONVERTED,
                    stage = ProductAnalytics.Stage.CORE_WORKFLOW,
                    params = mapOf("terms_count" to invoiceTerms.size.toString())
                )
                _statusMessage.value = "Quotation ${quotation.quoteNumber} converted to Invoice ${updatedQuote.invoiceNumber}!"
                onConverted(updatedQuote)
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "convert quotation to invoice")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    /** [amountReceived] is the total received so far. A blank [dueDate] removes the due date. */
    fun recordPayment(
        quotationId: String,
        amountReceived: Double,
        dueDate: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordPayment(currentUserId, quotationId, amountReceived, dueDate)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Payment details saved."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "save payment details")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    /**
     * Deletes the account on the server, then stops the listeners and removes this user's local data.
     * The caller must sign out in [onSuccess].
     */
    fun deleteAccount(onSuccess: () -> Unit, onError: (String) -> Unit) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            val result = paymentClient.deleteAccount(idToken)
            _isBusy.value = false
            result.onSuccess {
                prepareForSignOut()
                runCatching { clearLocalUserData() }
                    .onFailure { err -> Log.w(TAG, "Local data cleanup failed: ${err.message}") }
                onSuccess()
            }.onFailure { err ->
                val apiErr = err as? RazorpayApiException
                val msg = if (apiErr?.errorCode == "ROUTE_NOT_FOUND") {
                    "Account deletion is not available yet. Contact support to delete your account."
                } else {
                    apiErr?.message ?: AppErrorHandler.mapException(err, "delete your account").userSummary
                }
                _statusMessage.value = msg
                onError(msg)
            }
        }
    }

    // =========================================================================
    // Native Razorpay Standard Checkout (Server-Created Order & Verification)
    // =========================================================================

    fun startRazorpayCheckout(
        planType: String,
        quantity: Int = 1
    ) {
        if (!BuildConfig.DEBUG) {
            // Play build: plan purchase disabled, free limits/locks unchanged.
            _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                message = "Plan purchase is not available in this version."
            )
            return
        }
        val current = _checkoutUiState.value
        if (current is RazorpayCheckoutUiState.CreatingOrder ||
            current is RazorpayCheckoutUiState.ReadyToLaunch ||
            current is RazorpayCheckoutUiState.CheckoutOpen ||
            current is RazorpayCheckoutUiState.VerifyingPayment
        ) {
            return
        }

        val normalizedPlan = if (planType.equals(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, ignoreCase = true)) {
            RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM
        } else {
            RazorpayPaymentClient.PLAN_PER_QUOTATION
        }
        val safeQuantity = if (normalizedPlan == RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM) 1 else quantity.coerceIn(1, 20)
        val planTitle = RazorpayPaymentClient.defaultPlanTitle(normalizedPlan, safeQuantity)

        val expectedAmountInr = if (normalizedPlan == RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM) {
            RazorpayPaymentClient.MONTHLY_PRICE_INR
        } else {
            RazorpayPaymentClient.PER_QUOTATION_PRICE_INR * safeQuantity
        }
        ProductAnalytics.track(
            name = ProductAnalytics.Event.CHECKOUT_INITIATED,
            stage = ProductAnalytics.Stage.CHECKOUT,
            params = mapOf(
                "plan_type" to normalizedPlan,
                "quantity" to safeQuantity.toString(),
                "amount_inr" to expectedAmountInr.toString()
            )
        )

        pendingVerificationPayload = null
        val planKey = "$normalizedPlan:$safeQuantity"
        val checkoutRef = if (activeCheckoutPlanKey == planKey && !activeCheckoutRef.isNullOrBlank()) {
            activeCheckoutRef!!
        } else {
            UUID.randomUUID().toString().also {
                activeCheckoutRef = it
                activeCheckoutPlanKey = planKey
            }
        }
        _checkoutUiState.value = RazorpayCheckoutUiState.CreatingOrder(planTitle)

        viewModelScope.launch {
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            if (idToken.isBlank()) {
                ProductAnalytics.track(
                    name = ProductAnalytics.Event.PAYMENT_FAILED,
                    stage = ProductAnalytics.Stage.CHECKOUT,
                    params = mapOf("plan_type" to normalizedPlan, "stage" to "missing_token")
                )
                _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                    message = "Your sign-in session expired. Please sign in again before starting payment."
                )
                return@launch
            }

            val orderResult = paymentClient.createOrder(
                firebaseIdToken = idToken,
                planType = normalizedPlan,
                quantity = safeQuantity,
                checkoutRef = checkoutRef
            )
            orderResult.onSuccess { order ->
                lastActiveOrderId = order.orderId
                _lastPaymentTimings.value = (_lastPaymentTimings.value ?: PaymentFlowTimings()).copy(
                    orderCreateClientMs = order.clientDurationMs,
                    orderCreateServerMs = order.serverTimingMs,
                    reusedExistingOrder = order.reusedExistingOrder,
                    lastUpdatedAtMs = System.currentTimeMillis()
                )
                Log.d(
                    TAG,
                    "Razorpay order ready (reused=${order.reusedExistingOrder}, client=${order.clientDurationMs}ms, server=${order.serverTimingMs}ms)"
                )
                _checkoutUiState.value = RazorpayCheckoutUiState.ReadyToLaunch(order)
            }.onFailure { err ->
                Log.w(TAG, "Razorpay order creation failed: ${err.message}")
                ProductAnalytics.track(
                    name = ProductAnalytics.Event.PAYMENT_FAILED,
                    stage = ProductAnalytics.Stage.CHECKOUT,
                    params = mapOf("plan_type" to normalizedPlan, "stage" to "order_creation")
                )
                _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                    message = err.message ?: "Unable to create Razorpay order. Please try again."
                )
            }
        }
    }

    fun markRazorpayCheckoutOpened(order: RazorpayOrderResponse) {
        lastActiveOrderId = order.orderId
        _checkoutUiState.value = RazorpayCheckoutUiState.CheckoutOpen(order)
    }

    fun onRazorpaySdkSuccess(
        paymentId: String,
        orderId: String,
        signature: String
    ) {
        val cleanPaymentId = paymentId.trim()
        val cleanOrderId = orderId.trim()
        val cleanSignature = signature.trim()

        // Guard against duplicate Razorpay SDK callbacks for the same payment while verifying or already verified
        val currentState = _checkoutUiState.value
        if (cleanPaymentId.isNotBlank()) {
            if (cleanPaymentId in verifiedPaymentIds) return
            if (currentState is RazorpayCheckoutUiState.VerifyingPayment &&
                currentState.paymentId == cleanPaymentId
            ) {
                return
            }
        }

        val payload = RazorpayCheckoutPayload(
            razorpayOrderId = cleanOrderId,
            razorpayPaymentId = cleanPaymentId,
            razorpaySignature = cleanSignature
        )
        lastActiveOrderId = cleanOrderId.ifBlank { lastActiveOrderId }
        pendingVerificationPayload = payload
        verifyRazorpayPaymentWithServer(payload)
    }

    fun onRazorpaySdkError(code: Int, rawResponse: String?) {
        val (wasCancelled, message) = RazorpayPaymentClient.mapRazorpaySdkError(code, rawResponse)
        pendingVerificationPayload = null
        ProductAnalytics.track(
            name = if (wasCancelled) ProductAnalytics.Event.PAYMENT_CANCELLED else ProductAnalytics.Event.PAYMENT_FAILED,
            stage = ProductAnalytics.Stage.CHECKOUT,
            params = mapOf("sdk_code" to code.toString())
        )
        _checkoutUiState.value = if (wasCancelled) {
            RazorpayCheckoutUiState.Cancelled(message)
        } else {
            RazorpayCheckoutUiState.Error(message = message, retryPayload = null)
        }
        _statusMessage.value = message
    }

    fun retryPendingVerification() {
        val payload = pendingVerificationPayload
        if (payload != null) {
            verifyRazorpayPaymentWithServer(payload)
            return
        }
        val orderId = lastActiveOrderId
        if (!orderId.isNullOrBlank()) {
            reconcilePendingOrder(orderId)
        }
    }

    /**
     * Queries GET /api/payment-status/:orderId to safely reconcile interrupted or dropped callbacks
     * where Razorpay may have captured payment while the app was backgrounded or offline.
     */
    fun reconcilePendingOrder(orderId: String? = lastActiveOrderId) {
        val targetOrderId = orderId?.trim().orEmpty()
        if (targetOrderId.isBlank()) return
        _checkoutUiState.value = RazorpayCheckoutUiState.VerifyingPayment(
            orderId = targetOrderId,
            paymentId = pendingVerificationPayload?.razorpayPaymentId.orEmpty()
        )
        viewModelScope.launch {
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            if (idToken.isBlank()) {
                _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                    message = "Sign-in token unavailable. Please reconnect and try again.",
                    retryPayload = pendingVerificationPayload
                )
                return@launch
            }
            paymentClient.checkPaymentStatus(idToken, targetOrderId)
                .onSuccess { res ->
                    res.entitlement?.let { _serverEntitlementState.value = it }
                    when {
                        res.verified -> {
                            if (res.paymentId.isNotBlank()) verifiedPaymentIds.add(res.paymentId)
                            pendingVerificationPayload = null
                            activeCheckoutRef = null
                            activeCheckoutPlanKey = null
                            lastActiveOrderId = null
                            _checkoutUiState.value = RazorpayCheckoutUiState.Verified(
                                orderId = res.orderId,
                                paymentId = res.paymentId,
                                message = res.message
                            )
                            _statusMessage.value = res.message
                            if (res.entitlement == null) {
                                refreshEntitlementsFromServer(silent = true)
                            }
                        }
                        res.pending -> {
                            _checkoutUiState.value = RazorpayCheckoutUiState.PendingConfirmation(
                                orderId = res.orderId,
                                paymentId = res.paymentId,
                                message = res.message,
                                retryPayload = pendingVerificationPayload ?: RazorpayCheckoutPayload(
                                    razorpayOrderId = targetOrderId,
                                    razorpayPaymentId = res.paymentId,
                                    razorpaySignature = ""
                                )
                            )
                            _statusMessage.value = res.message
                        }
                        else -> {
                            _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                                message = res.message.ifBlank { "Payment is not completed yet." },
                                retryPayload = pendingVerificationPayload
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                        message = err.message ?: "Could not check payment status. Please retry.",
                        retryPayload = pendingVerificationPayload
                    )
                }
        }
    }

    fun resetCheckoutState() {
        val current = _checkoutUiState.value
        if (current is RazorpayCheckoutUiState.Verified ||
            current is RazorpayCheckoutUiState.Cancelled ||
            current is RazorpayCheckoutUiState.Error
        ) {
            if (current is RazorpayCheckoutUiState.Verified) {
                activeCheckoutRef = null
                activeCheckoutPlanKey = null
                lastActiveOrderId = null
            }
            if (current !is RazorpayCheckoutUiState.Error || current.retryPayload == null) {
                pendingVerificationPayload = null
            }
            _checkoutUiState.value = RazorpayCheckoutUiState.Idle
        }
    }

    private fun verifyRazorpayPaymentWithServer(payload: RazorpayCheckoutPayload) {
        if (payload.razorpayOrderId.isBlank() ||
            payload.razorpayPaymentId.isBlank() ||
            payload.razorpaySignature.isBlank()
        ) {
            if (payload.razorpayOrderId.isNotBlank()) {
                reconcilePendingOrder(payload.razorpayOrderId)
                return
            }
            _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                message = "Payment callback was incomplete and could not be verified.",
                retryPayload = null
            )
            return
        }

        _checkoutUiState.value = RazorpayCheckoutUiState.VerifyingPayment(
            orderId = payload.razorpayOrderId,
            paymentId = payload.razorpayPaymentId
        )

        viewModelScope.launch {
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            if (idToken.isBlank()) {
                _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                    message = "Sign-in token unavailable. Tap Retry Server Verification after reconnecting.",
                    retryPayload = payload
                )
                return@launch
            }

            val verifyResult = paymentClient.verifyPayment(
                firebaseIdToken = idToken,
                payload = payload
            )

            verifyResult.onSuccess { res ->
                _lastPaymentTimings.value = (_lastPaymentTimings.value ?: PaymentFlowTimings()).copy(
                    verifyClientMs = res.clientDurationMs,
                    verifyServerMs = res.serverTimingMs,
                    lastUpdatedAtMs = System.currentTimeMillis()
                )
                Log.d(
                    TAG,
                    "Razorpay verify complete (verified=${res.verified}, client=${res.clientDurationMs}ms, server=${res.serverTimingMs}ms, inlineEntitlement=${res.entitlement != null})"
                )
                when {
                    res.verified -> {
                        if (res.paymentId.isNotBlank()) verifiedPaymentIds.add(res.paymentId)
                        pendingVerificationPayload = null
                        activeCheckoutRef = null
                        activeCheckoutPlanKey = null
                        lastActiveOrderId = null
                        // Apply server-returned entitlement immediately without waiting for a second round-trip!
                        if (res.entitlement != null) {
                            _serverEntitlementState.value = res.entitlement
                        }
                        ProductAnalytics.track(
                            name = ProductAnalytics.Event.PAYMENT_VERIFIED,
                            stage = ProductAnalytics.Stage.CONVERSION,
                            params = mapOf(
                                "plan_type" to res.planType.ifBlank { "UNKNOWN" },
                                "credits_added" to res.creditsAdded.toString()
                            )
                        )
                        _checkoutUiState.value = RazorpayCheckoutUiState.Verified(
                            orderId = res.orderId,
                            paymentId = res.paymentId,
                            message = res.message
                        )
                        _statusMessage.value = res.message
                        if (res.entitlement == null) {
                            refreshEntitlementsFromServer(silent = true)
                        }
                    }
                    res.pending -> {
                        _checkoutUiState.value = RazorpayCheckoutUiState.PendingConfirmation(
                            orderId = res.orderId,
                            paymentId = res.paymentId,
                            message = res.message,
                            retryPayload = payload
                        )
                        _statusMessage.value = res.message
                    }
                    else -> {
                        ProductAnalytics.track(
                            name = ProductAnalytics.Event.PAYMENT_FAILED,
                            stage = ProductAnalytics.Stage.CHECKOUT,
                            params = mapOf("stage" to "verification_rejected")
                        )
                        _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                            message = res.message.ifBlank { "Payment verification failed on server." },
                            retryPayload = payload
                        )
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Razorpay server verification failed: ${err.message}")
                ProductAnalytics.track(
                    name = ProductAnalytics.Event.PAYMENT_FAILED,
                    stage = ProductAnalytics.Stage.CHECKOUT,
                    params = mapOf("stage" to "verification_network_error")
                )
                _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                    message = err.message ?: "Could not verify payment with server. Tap Retry Server Verification.",
                    retryPayload = payload
                )
            }
        }
    }

    fun updateQuotationStatus(
        quotationId: String,
        status: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateQuotationStatus(currentUserId, quotationId, status)
            _isBusy.value = false
            result.onSuccess {
                val friendlyStatus = when (status.uppercase()) {
                    "ACCEPTED" -> "Approved"
                    "REJECTED", "DECLINED" -> "Declined"
                    "DRAFT" -> "Draft"
                    "SENT" -> "Sent"
                    "INVOICED" -> "Invoiced"
                    else -> status.lowercase().replaceFirstChar { it.titlecase() }
                }
                _statusMessage.value = "Status updated to $friendlyStatus."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "update quotation status")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun deleteQuotation(
        quotationId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteQuotation(currentUserId, quotationId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Quotation deleted."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "delete quotation")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun seedStarterData() {
        if (rejectIfBusy()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.seedStarterData(currentUserId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Sample customers, products, and T&Cs added!"
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "load sample starter data")
                _statusMessage.value = mapped.userSummary
            }
        }
    }

    fun createCloudBackupSnapshot(
        backupLabel: String,
        businessProfile: BusinessProfile?,
        customers: List<Customer>,
        products: List<Product>,
        terms: List<TermCondition>,
        quotations: List<Quotation>,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        // A list that failed to load arrives here as empty, and the backup would miss that data
        val warrantyTerms = (warrantyTermsState.value as? UiState.Success)?.data
        val isLoaded = listOf(businessProfileState, customersState, productsState, termsState, quotationsState)
            .all { it.value is UiState.Success<*> }
        if (!isLoaded || warrantyTerms == null) {
            val msg = "Your data has not finished loading, so no backup was made. Wait a moment or tap Retry, then back up again."
            _statusMessage.value = msg
            onError(msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createCloudBackupSnapshot(
                userId = currentUserId,
                backupLabel = backupLabel,
                businessProfile = businessProfile,
                customers = customers,
                products = products,
                terms = terms,
                quotations = quotations,
                warrantyTerms = warrantyTerms
            )
            _isBusy.value = false
            result.onSuccess { snap ->
                val imagesLeftOut = businessProfile != null &&
                    (businessProfile.hasHeaderOrFooter() ||
                        businessProfile.logoBase64.isNotBlank() ||
                        businessProfile.signatureBase64.isNotBlank()) &&
                    BackupMetadataHelper.areImagesLeftOut(snap)
                val imageNote = if (imagesLeftOut) " Logo, signature, header and footer images did not fit and are not in this backup." else ""
                _statusMessage.value = "Cloud Backup '${snap.backupLabel}' saved (${snap.customersCount} customers, ${snap.productsCount} products, ${snap.quotationsCount} quotes)!$imageNote"
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "create cloud backup")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    fun fetchCloudBackupPayload(
        snapshot: CloudBackupSnapshot,
        onLoaded: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.fetchCloudBackupPayload(currentUserId, snapshot)
                .onSuccess(onLoaded)
                .onFailure { err ->
                    val mapped = AppErrorHandler.mapException(err, "download cloud backup snapshot")
                    onError(mapped.userSummary)
                }
        }
    }

    fun deleteCloudBackupSnapshot(
        backupId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteCloudBackupSnapshot(currentUserId, backupId)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Cloud backup snapshot deleted."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "delete cloud backup snapshot")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    /** A restore with failed records calls [onError] with the full summary, because it is not complete. */
    fun restoreFromJsonString(
        jsonString: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (rejectIfBusy(onError)) return
        viewModelScope.launch {
            _isBusy.value = true
            val parsed = DataBackupHelper.parseWorkspaceFromJson(jsonString, currentUserId)
            parsed.onSuccess { bundle ->
                val idToken = runCatching { idTokenProvider() }.getOrDefault("")
                val restoreRes = repository.restoreWorkspaceBundle(
                    userId = currentUserId,
                    bundle = bundle,
                    onCreateQuotation = if (idToken.isNotBlank()) {
                        { quote ->
                            paymentClient.createAuthorizedQuotation(idToken, quote).map { it.quotation }
                        }
                    } else {
                        null
                    }
                )
                _isBusy.value = false
                restoreRes.onSuccess { outcome ->
                    refreshEntitlementsFromServer(silent = true)
                    if (outcome.failedCount == 0) {
                        _statusMessage.value = "Backup Restored Successfully! ${outcome.summary}"
                        onSuccess()
                    } else {
                        val msg = "Backup restored only in part. ${outcome.summary}"
                        _statusMessage.value = msg
                        onError(msg)
                    }
                }.onFailure { err ->
                    val mapped = AppErrorHandler.mapException(err, "restore backup data")
                    _statusMessage.value = mapped.userSummary
                    onError(mapped.userSummary)
                }
            }.onFailure { err ->
                _isBusy.value = false
                val mapped = AppErrorHandler.mapException(err, "read backup JSON file")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
            }
        }
    }

    private companion object {
        const val TAG = "BizQuoteVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val BUSY_MESSAGE = "Another save is in progress. Try again in a moment."
    }
}
