package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BizQuoteRepository
import com.example.data.BusinessProfile
import com.example.data.CloudBackupSnapshot
import com.example.data.Customer
import com.example.data.Product
import com.example.data.Quotation
import com.example.data.RazorpayPayment
import com.example.data.TermCondition
import com.example.data.UiState
import com.example.ui.screens.RazorpayCheckoutUiState
import com.example.util.AppErrorHandler
import com.example.util.DataBackupHelper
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

    private var pendingVerificationPayload: RazorpayCheckoutPayload? = null

    // Incrementing this counter cleanly re-subscribes all live Firestore streams when user taps Retry.
    private val _retryTrigger = MutableStateFlow(0)

    fun retryDataSync() {
        _retryTrigger.value += 1
        _statusMessage.value = "Reconnecting and refreshing your workspace..."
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

    fun changePasswordPin(
        currentProfile: BusinessProfile?,
        oldPassword: String,
        newPassword: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.changePasswordPin(currentUserId, currentProfile, oldPassword, newPassword)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Account password updated successfully."
                onSuccess()
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "update account password")
                _statusMessage.value = mapped.userSummary
                onError(mapped.message)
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

    fun saveQuotation(
        quotation: Quotation,
        onSaved: (Quotation) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isBusy.value) return
        val isEditing = quotation.id.isNotBlank()
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveQuotation(currentUserId, quotation)
            _isBusy.value = false
            result.onSuccess { savedQuote ->
                _statusMessage.value = when {
                    isEditing -> "Quotation ${savedQuote.quoteNumber} updated!"
                    savedQuote.status == "DRAFT" -> "Draft ${savedQuote.quoteNumber} saved."
                    else -> "Quotation ${savedQuote.quoteNumber} created!"
                }
                onSaved(savedQuote)
            }.onFailure { err ->
                val mapped = AppErrorHandler.mapException(err, "save quotation")
                _statusMessage.value = mapped.userSummary
                onError(mapped.userSummary)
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

        pendingVerificationPayload = null
        _checkoutUiState.value = RazorpayCheckoutUiState.CreatingOrder(planTitle)

        viewModelScope.launch {
            val idToken = runCatching { idTokenProvider() }.getOrDefault("")
            if (idToken.isBlank()) {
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
                        _checkoutUiState.value = RazorpayCheckoutUiState.Verified(
                            orderId = res.orderId,
                            paymentId = res.paymentId,
                            message = res.message
                        )
                        _statusMessage.value = res.message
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
                        _checkoutUiState.value = RazorpayCheckoutUiState.Error(
                            message = res.message.ifBlank { "Payment verification failed on server." },
                            retryPayload = payload
                        )
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Razorpay server verification failed: ${err.message}")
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
                _statusMessage.value = "Status updated to $status."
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
                val restoreRes = repository.restoreWorkspaceBundle(currentUserId, bundle)
                _isBusy.value = false
                restoreRes.onSuccess { summary ->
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
