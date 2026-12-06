package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BizQuoteRepository
import com.example.data.BusinessProfile
import com.example.data.CloudBackupSnapshot
import com.example.data.Customer
import com.example.data.EntitlementSummary
import com.example.data.MonthlyUsageRecord
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.QuotaPolicyHelper
import com.example.data.RazorpayPayment
import com.example.data.TermCondition
import com.example.data.UiState
import com.example.data.WarrantyCertificate
import com.example.data.WarrantyMonthlyUsageRecord
import com.example.data.WarrantyTerm
import com.example.ui.screens.RazorpayCheckoutUiState
import com.example.util.AppErrorHandler
import com.example.util.DataBackupHelper
import com.example.util.ProductAnalytics
import com.example.util.RazorpayApiException
import com.example.util.RazorpayCheckoutPayload
import com.example.util.RazorpayOrderResponse
import com.example.util.RazorpayPaymentClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalCoroutinesApi::class)
class BizQuoteViewModel(
    private val repository: BizQuoteRepository,
    private val currentUserId: String,
    initialLoginIdentifier: String = "",
    private val paymentClient: RazorpayPaymentClient = RazorpayPaymentClient(),
    private val idTokenProvider: suspend () -> String = {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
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

    private var pendingVerificationPayload: RazorpayCheckoutPayload? = null

    // Incrementing this counter cleanly re-subscribes all live Firestore streams when user taps Retry.
    private val _retryTrigger = MutableStateFlow(0)

    init {
        refreshEntitlementsFromServer(silent = true)
    }

    fun retryDataSync() {
        _retryTrigger.value += 1
        refreshEntitlementsFromServer(silent = true)
        _statusMessage.value = "Reconnecting and refreshing your workspace..."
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
        viewModelScope.launch {
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            if (idToken.isBlank()) return@launch
            paymentClient.fetchEntitlements(idToken)
                .onSuccess { summary ->
                    _serverEntitlementState.value = summary
                }
                .onFailure { err ->
                    if (!silent) {
                        Log.w(TAG, "Entitlement refresh failed: ${err.message}")
                    }
                }
        }
    }

    val businessProfileState: StateFlow<UiState<BusinessProfile?>> =
        _retryTrigger.flatMapLatest {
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
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load your business profile")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val customersState: StateFlow<UiState<List<Customer>>> =
        _retryTrigger.flatMapLatest {
            repository.observeCustomers(currentUserId)
                .map<List<Customer>, UiState<List<Customer>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load customers")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val productsState: StateFlow<UiState<List<Product>>> =
        _retryTrigger.flatMapLatest {
            repository.observeProducts(currentUserId)
                .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load products")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val termsState: StateFlow<UiState<List<TermCondition>>> =
        _retryTrigger.flatMapLatest {
            repository.observeTerms(currentUserId)
                .map<List<TermCondition>, UiState<List<TermCondition>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load terms & conditions")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val quotationsState: StateFlow<UiState<List<Quotation>>> =
        _retryTrigger.flatMapLatest {
            repository.observeQuotations(currentUserId)
                .map<List<Quotation>, UiState<List<Quotation>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load quotations")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val paymentsState: StateFlow<UiState<List<RazorpayPayment>>> =
        _retryTrigger.flatMapLatest {
            repository.observePayments(currentUserId)
                .map<List<RazorpayPayment>, UiState<List<RazorpayPayment>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load payment history")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val cloudBackupsState: StateFlow<UiState<List<CloudBackupSnapshot>>> =
        _retryTrigger.flatMapLatest {
            repository.observeCloudBackups(currentUserId)
                .map<List<CloudBackupSnapshot>, UiState<List<CloudBackupSnapshot>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load cloud backups")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val monthlyUsageState: StateFlow<MonthlyUsageRecord?> =
        _retryTrigger.flatMapLatest {
            repository.observeMonthlyUsage(currentUserId, QuotaPolicyHelper.currentIstPeriodId())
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

    val warrantyTermsState: StateFlow<UiState<List<WarrantyTerm>>> =
        _retryTrigger.flatMapLatest {
            repository.observeWarrantyTerms(currentUserId)
                .map<List<WarrantyTerm>, UiState<List<WarrantyTerm>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load warranty terms")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val warrantiesState: StateFlow<UiState<List<WarrantyCertificate>>> =
        _retryTrigger.flatMapLatest {
            repository.observeWarranties(currentUserId)
                .map<List<WarrantyCertificate>, UiState<List<WarrantyCertificate>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val mapped = AppErrorHandler.mapException(firestoreError ?: error, "load warranty certificates")
                    emit(UiState.Error(mapped.userSummary))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val warrantyMonthlyUsageState: StateFlow<WarrantyMonthlyUsageRecord?> =
        _retryTrigger.flatMapLatest {
            repository.observeWarrantyMonthlyUsage(currentUserId, QuotaPolicyHelper.currentIstPeriodId())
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

    fun saveBusinessProfile(
        profile: BusinessProfile,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isBusy.value) return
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
        if (_isBusy.value) return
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
        if (_isBusy.value) return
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
        if (_isBusy.value) return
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
        if (_isBusy.value) return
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
        if (_isBusy.value) return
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
        if (_isBusy.value) return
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
        if (_isBusy.value) {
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
        if (_isBusy.value) return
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
        if (_isSubmittingWarranty.value) return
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

    fun saveQuotation(
        quotation: Quotation,
        onSaved: (Quotation) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isBusy.value) return
        val isEditing = quotation.id.isNotBlank()
        viewModelScope.launch {
            _isBusy.value = true
            if (isEditing) {
                // Editing an existing quotation never consumes monthly free quota or purchased credits
                val result = repository.saveQuotation(currentUserId, quotation)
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
                val result = paymentClient.createAuthorizedQuotation(idToken, quotation)
                _isBusy.value = false
                result.onSuccess { response ->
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
        onConverted: (Quotation) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.convertQuotationToInvoice(
                userId = currentUserId,
                quotation = quotation,
                invoiceNumber = invoiceNumber,
                invoiceDate = invoiceDate,
                invoiceTerms = invoiceTerms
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

    // =========================================================================
    // Native Razorpay Standard Checkout (Server-Created Order & Verification)
    // =========================================================================

    fun startRazorpayCheckout(
        planType: String,
        quantity: Int = 1
    ) {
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
                quantity = safeQuantity
            )
            orderResult.onSuccess { order ->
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
        _checkoutUiState.value = RazorpayCheckoutUiState.CheckoutOpen(order)
    }

    fun onRazorpaySdkSuccess(
        paymentId: String,
        orderId: String,
        signature: String
    ) {
        val payload = RazorpayCheckoutPayload(
            razorpayOrderId = orderId.trim(),
            razorpayPaymentId = paymentId.trim(),
            razorpaySignature = signature.trim()
        )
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
        val payload = pendingVerificationPayload ?: return
        verifyRazorpayPaymentWithServer(payload)
    }

    fun resetCheckoutState() {
        val current = _checkoutUiState.value
        if (current is RazorpayCheckoutUiState.Verified ||
            current is RazorpayCheckoutUiState.Cancelled ||
            current is RazorpayCheckoutUiState.Error
        ) {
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
                when {
                    res.verified -> {
                        pendingVerificationPayload = null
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
                        refreshEntitlementsFromServer(silent = true)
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

    fun updateQuotationStatus(quotationId: String, status: String) {
        if (_isBusy.value) return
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
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "update quotation status")
                _statusMessage.value = mapped.userSummary
            }
        }
    }

    fun deleteQuotation(
        quotationId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isBusy.value) return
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
        if (_isBusy.value) return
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
        onSuccess: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createCloudBackupSnapshot(
                userId = currentUserId,
                backupLabel = backupLabel,
                businessProfile = businessProfile,
                customers = customers,
                products = products,
                terms = terms,
                quotations = quotations
            )
            _isBusy.value = false
            result.onSuccess { snap ->
                _statusMessage.value = "Cloud Backup '${snap.backupLabel}' saved (${snap.customersCount} customers, ${snap.productsCount} products, ${snap.quotationsCount} quotes)!"
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "create cloud backup")
                _statusMessage.value = mapped.userSummary
            }
        }
    }

    fun deleteCloudBackupSnapshot(
        backupId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isBusy.value) return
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

    fun restoreFromJsonString(jsonString: String, onSuccess: () -> Unit = {}) {
        if (_isBusy.value) return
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
                restoreRes.onSuccess { summary ->
                    refreshEntitlementsFromServer(silent = true)
                    _statusMessage.value = "Backup Restored Successfully! $summary"
                    onSuccess()
                }.onFailure { err ->
                    val mapped = AppErrorHandler.mapException(err, "restore backup data")
                    _statusMessage.value = mapped.userSummary
                }
            }.onFailure { err ->
                _isBusy.value = false
                val mapped = AppErrorHandler.mapException(err, "read backup JSON file")
                _statusMessage.value = mapped.userSummary
            }
        }
    }

    private companion object {
        const val TAG = "BizQuoteVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
