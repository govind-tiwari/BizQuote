package com.example.util

import android.util.Log
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Privacy-first, structured product analytics and conversion funnel telemetry for BizQuote.
 *
 * Strictly avoids PII (no customer names, phone numbers, emails, addresses, or document text).
 * Uses a pluggable [AnalyticsSink] so Firebase Analytics / GA4 can be attached in one line
 * without coupling UI or ViewModels to a specific analytics vendor.
 */
data class AnalyticsEvent(
    val name: String,
    val stage: String,
    val params: Map<String, String> = emptyMap(),
    val timestampMillis: Long = System.currentTimeMillis()
)

fun interface AnalyticsSink {
    fun onEvent(event: AnalyticsEvent)
}

object ProductAnalytics {
    private const val TAG = "BizQuoteAnalytics"
    private const val MAX_BUFFER_SIZE = 200

    object Stage {
        const val ACTIVATION = "activation"
        const val CORE_WORKFLOW = "core_workflow"
        const val DISCOVERY = "discovery"
        const val CONSIDERATION = "consideration"
        const val CHECKOUT = "checkout"
        const val CONVERSION = "conversion"
    }

    object Event {
        const val AUTH_SIGN_IN_STARTED = "auth_sign_in_started"
        const val AUTH_SIGN_IN_SUCCEEDED = "auth_sign_in_succeeded"
        const val ONBOARDING_COMPLETED = "onboarding_completed"
        const val ONBOARDING_SKIPPED = "onboarding_skipped"
        const val QUICK_START_STEP_CLICKED = "quick_start_step_clicked"
        const val BUSINESS_PROFILE_SAVED = "business_profile_saved"

        const val QUOTATION_BUILDER_OPENED = "quotation_builder_opened"
        const val QUOTATION_CREATED = "quotation_created"
        const val QUOTATION_PREVIEW_OPENED = "quotation_preview_opened"
        const val QUOTATION_PDF_EXPORTED = "quotation_pdf_exported"
        const val QUOTATION_WHATSAPP_SHARED = "quotation_whatsapp_shared"
        const val INVOICE_CONVERTED = "invoice_converted"

        const val WARRANTY_BUILDER_OPENED = "warranty_builder_opened"
        const val WARRANTY_CREATED = "warranty_created"
        const val WARRANTY_PDF_EXPORTED = "warranty_pdf_exported"
        const val WARRANTY_WHATSAPP_SHARED = "warranty_whatsapp_shared"

        const val QUOTA_LIMIT_PROMPT_SHOWN = "quota_limit_prompt_shown"
        const val PRICING_MODAL_OPENED = "pricing_modal_opened"
        const val PLAN_SELECTED = "plan_selected"
        const val CHECKOUT_INITIATED = "checkout_initiated"
        const val PAYMENT_VERIFIED = "payment_verified"
        const val PAYMENT_CANCELLED = "payment_cancelled"
        const val PAYMENT_FAILED = "payment_failed"
    }

    private val eventBuffer = CopyOnWriteArrayList<AnalyticsEvent>()
    @Volatile
    private var externalSink: AnalyticsSink? = null

    fun setSink(sink: AnalyticsSink?) {
        externalSink = sink
    }

    fun recentEvents(): List<AnalyticsEvent> = eventBuffer.toList()

    fun clearForTests() {
        eventBuffer.clear()
        externalSink = null
    }

    fun track(
        name: String,
        stage: String,
        params: Map<String, String> = emptyMap()
    ) {
        val sanitizedParams = params
            .filterKeys { it.isNotBlank() }
            .mapValues { (_, v) -> v.take(120) }
        val event = AnalyticsEvent(
            name = name,
            stage = stage,
            params = sanitizedParams
        )
        eventBuffer.add(event)
        while (eventBuffer.size > MAX_BUFFER_SIZE) {
            eventBuffer.removeAt(0)
        }
        runCatching {
            Log.d(TAG, "[${event.stage}] ${event.name} ${event.params}")
        }
        runCatching {
            externalSink?.onEvent(event)
        }
    }
}
