package com.example.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface RazorpaySdkCallback {
    data class Success(
        val paymentId: String,
        val orderId: String,
        val signature: String
    ) : RazorpaySdkCallback

    data class Error(
        val code: Int,
        val rawResponse: String?,
        val orderId: String?
    ) : RazorpaySdkCallback
}

/**
 * Lifecycle-safe callback bridge forwarding `MainActivity` `PaymentResultWithDataListener`
 * events into Compose / `BizQuoteViewModel` without leaking an Activity reference.
 */
object RazorpayCheckoutBridge {
    private val _callbacks = MutableSharedFlow<RazorpaySdkCallback>(extraBufferCapacity = 4)
    val callbacks: SharedFlow<RazorpaySdkCallback> = _callbacks.asSharedFlow()

    fun emitSuccess(paymentId: String, orderId: String, signature: String) {
        _callbacks.tryEmit(
            RazorpaySdkCallback.Success(
                paymentId = paymentId,
                orderId = orderId,
                signature = signature
            )
        )
    }

    fun emitError(code: Int, rawResponse: String?, orderId: String? = null) {
        _callbacks.tryEmit(
            RazorpaySdkCallback.Error(
                code = code,
                rawResponse = rawResponse,
                orderId = orderId
            )
        )
    }
}
