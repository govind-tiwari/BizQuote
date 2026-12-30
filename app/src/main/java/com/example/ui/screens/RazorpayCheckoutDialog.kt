package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.example.data.BusinessProfile
import com.example.data.EntitlementSummary
import com.example.data.QuotaPolicyHelper
import com.example.data.RazorpayPayment
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import com.example.ui.components.BlurredIconCrossfade
import com.example.ui.components.PlanEntitlementOverviewCard
import com.example.ui.components.PremiumExpiredBadge
import com.example.ui.components.PremiumIdentityBadge
import com.example.ui.components.RollingCurrencyText
import com.example.ui.components.SkeletonShimmerLine
import com.example.ui.components.magneticPress
import com.example.ui.components.successPulse
import com.example.ui.theme.AppHaptics
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.LocalSemanticStatusColors
import com.example.ui.theme.tabular
import com.example.ui.theme.tactilePress
import com.example.ui.components.tiltOnTouch
import com.example.ui.components.touchFollowGlow
import com.example.util.ProductAnalytics
import com.example.util.RazorpayCheckoutPayload
import com.example.util.RazorpayEnvironmentMode
import com.example.util.RazorpayOrderResponse
import com.example.util.RazorpayPaymentClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface RazorpayCheckoutUiState {
    data object Idle : RazorpayCheckoutUiState
    data class CreatingOrder(val planTitle: String) : RazorpayCheckoutUiState
    data class ReadyToLaunch(val order: RazorpayOrderResponse) : RazorpayCheckoutUiState
    data class CheckoutOpen(val order: RazorpayOrderResponse) : RazorpayCheckoutUiState
    data class VerifyingPayment(
        val orderId: String,
        val paymentId: String
    ) : RazorpayCheckoutUiState
    data class PendingConfirmation(
        val orderId: String,
        val paymentId: String,
        val message: String,
        val retryPayload: RazorpayCheckoutPayload
    ) : RazorpayCheckoutUiState
    data class Verified(
        val orderId: String,
        val paymentId: String,
        val message: String
    ) : RazorpayCheckoutUiState
    data class Cancelled(val message: String) : RazorpayCheckoutUiState
    data class Error(
        val message: String,
        val retryPayload: RazorpayCheckoutPayload? = null
    ) : RazorpayCheckoutUiState
}

/**
 * Always-accessible Plans & Billing summary card embedded inside Settings -> Plans & Billing.
 * Renders full server-authoritative entitlement breakdown (monthly free quota, purchased credits,
 * Premium membership status & expiry) plus recent Razorpay payment history.
 */
@Composable
fun BillingPlanSummaryCard(
    businessProfile: BusinessProfile?,
    payments: List<RazorpayPayment>,
    entitlementSummary: EntitlementSummary = QuotaPolicyHelper.computeEntitlementSummary(businessProfile, null),
    onOpenPlansAndBilling: () -> Unit
) {
    val semanticColors = LocalSemanticStatusColors.current
    val isPremiumActive = entitlementSummary.isPremiumActive
    val remainingDays = entitlementSummary.premiumRemainingDays
    val environmentMode = RazorpayPaymentClient.detectEnvironmentMode(RazorpayPaymentClient.configuredPublicKeyId())
    val modeBadgeLabel = when (environmentMode) {
        RazorpayEnvironmentMode.LIVE -> "LIVE"
        RazorpayEnvironmentMode.TEST -> "TEST MODE"
        RazorpayEnvironmentMode.UNCONFIGURED -> "TEST / SETUP"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_billing_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (isPremiumActive) semanticColors.successContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPremiumActive) Icons.Rounded.WorkspacePremium else Icons.Rounded.Payment,
                                contentDescription = "Plans & Billing",
                                tint = if (isPremiumActive) semanticColors.onSuccessContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when {
                                    isPremiumActive -> "Monthly Premium ($remainingDays days left)"
                                    entitlementSummary.isPremiumExpired -> "Premium Expired"
                                    entitlementSummary.purchasedCreditsRemaining > 0 ->
                                        "Free Plan · ${entitlementSummary.purchasedCreditsRemaining} Credit(s)"
                                    else -> "Free Plan · 10 Quotes / Month"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isPremiumActive) {
                                PremiumIdentityBadge(compact = true, testTagValue = "settings_summary_premium_badge")
                            } else if (entitlementSummary.isPremiumExpired) {
                                PremiumExpiredBadge(compact = true, testTagValue = "settings_summary_expired_badge")
                            }
                        }
                        Text(
                            text = when {
                                isPremiumActive -> "Unlimited quotations & warranty certificates + Premium identity active"
                                entitlementSummary.isPremiumExpired -> "Renew Monthly Premium or buy non-expiring quotation credits"
                                else -> "10 free quotes & 5 warranties/month (IST) · Optional credits & Monthly Premium"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = if (environmentMode == RazorpayEnvironmentMode.LIVE) {
                        semanticColors.successContainer
                    } else {
                        semanticColors.infoContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (environmentMode == RazorpayEnvironmentMode.LIVE) {
                            semanticColors.successBorder
                        } else {
                            semanticColors.infoBorder
                        }
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = modeBadgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (environmentMode == RazorpayEnvironmentMode.LIVE) {
                            semanticColors.onSuccessContainer
                        } else {
                            semanticColors.onInfoContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            PlanEntitlementOverviewCard(
                businessName = businessProfile?.businessName.orEmpty(),
                entitlement = entitlementSummary
            )

            Button(
                onClick = onOpenPlansAndBilling,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_open_billing_button")
            ) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isPremiumActive -> "Extend Premium or Buy Credits"
                        entitlementSummary.isPremiumExpired -> "Renew Premium or Buy Credits"
                        else -> "Explore Plans & Upgrade"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("premium_purchase_history_section")
            ) {
                val verifiedPremiumOrders = remember(payments) {
                    payments.filter {
                        it.status.equals("VERIFIED", ignoreCase = true) &&
                            it.planType.equals(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, ignoreCase = true)
                    }
                }
                val latestVerifiedPremiumId = remember(verifiedPremiumOrders) {
                    verifiedPremiumOrders.maxByOrNull { it.membershipExpiresAtMillis }?.let {
                        it.razorpayOrderId.ifBlank { it.id }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Premium & Purchase History (${payments.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (verifiedPremiumOrders.size > 1) {
                        Text(
                            text = "${verifiedPremiumOrders.size} renewals",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (payments.isEmpty()) {
                    Text(
                        text = "No verified purchases yet. All verified Premium plans and credit packs will be preserved here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("purchase_history_empty_state")
                    )
                } else {
                    payments.forEachIndexed { idx, payment ->
                        val paymentKey = payment.razorpayOrderId.ifBlank { payment.id }
                        val isRenewal = payment.status.equals("VERIFIED", ignoreCase = true) &&
                            payment.planType.equals(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, ignoreCase = true) &&
                            verifiedPremiumOrders.size > 1 &&
                            paymentKey == latestVerifiedPremiumId &&
                            idx < payments.lastIndex
                        RazorpayPaymentHistoryRow(
                            payment = payment,
                            isLatestActivePremium = entitlementSummary.isPremiumActive && paymentKey == latestVerifiedPremiumId,
                            isRenewal = isRenewal
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RazorpayPlansAndCheckoutDialog(
    businessProfile: BusinessProfile?,
    payments: List<RazorpayPayment>,
    checkoutState: RazorpayCheckoutUiState,
    entitlementSummary: EntitlementSummary = QuotaPolicyHelper.computeEntitlementSummary(businessProfile, null),
    initialPlanType: String = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM,
    onStartCheckout: (planType: String, quantity: Int) -> Unit,
    onRetryVerification: () -> Unit,
    onResetState: () -> Unit,
    onDismiss: () -> Unit
) {
    val semanticColors = LocalSemanticStatusColors.current
    var selectedPlan by remember(initialPlanType) { mutableStateOf(initialPlanType) }
    var perQuoteQuantity by remember { mutableIntStateOf(1) }

    val isMonthlySelected = selectedPlan == RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM
    val totalInr = if (isMonthlySelected) {
        RazorpayPaymentClient.MONTHLY_PRICE_INR
    } else {
        RazorpayPaymentClient.PER_QUOTATION_PRICE_INR * perQuoteQuantity
    }
    val isInProgress = checkoutState is RazorpayCheckoutUiState.CreatingOrder ||
        checkoutState is RazorpayCheckoutUiState.ReadyToLaunch ||
        checkoutState is RazorpayCheckoutUiState.CheckoutOpen ||
        checkoutState is RazorpayCheckoutUiState.VerifyingPayment

    val environmentMode = RazorpayPaymentClient.detectEnvironmentMode(RazorpayPaymentClient.configuredPublicKeyId())
    val isLiveMode = environmentMode == RazorpayEnvironmentMode.LIVE
    val modeBadgeLabel = when (environmentMode) {
        RazorpayEnvironmentMode.LIVE -> "LIVE"
        RazorpayEnvironmentMode.TEST -> "TEST MODE"
        RazorpayEnvironmentMode.UNCONFIGURED -> "TEST / SETUP"
    }

    Dialog(
        onDismissRequest = { if (!isInProgress) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 16.dp)
                .testTag("razorpay_checkout_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Payment,
                                    contentDescription = "Razorpay Checkout",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Plans & Billing",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = if (isLiveMode) semanticColors.successContainer else semanticColors.infoContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isLiveMode) semanticColors.successBorder else semanticColors.infoBorder
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = modeBadgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLiveMode) semanticColors.onSuccessContainer else semanticColors.onInfoContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Secured by Razorpay Standard Checkout · Server-verified",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        enabled = !isInProgress,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_razorpay_dialog_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Plans & Billing")
                    }
                }

                // Server-Authoritative Entitlement Overview
                PlanEntitlementOverviewCard(
                    businessName = businessProfile?.businessName.orEmpty(),
                    entitlement = entitlementSummary
                )

                // Plan Selection
                Text(
                    text = "Select a Plan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Plan 1: ₹100 / 30 Days Monthly Premium (Unlimited Quotes + Warranties + Premium Identity)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isMonthlySelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isMonthlySelected) 2.dp else 1.dp,
                        color = if (isMonthlySelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isInProgress) {
                            selectedPlan = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM
                            ProductAnalytics.track(
                                name = ProductAnalytics.Event.PLAN_SELECTED,
                                stage = ProductAnalytics.Stage.CONSIDERATION,
                                params = mapOf("plan_type" to RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, "quantity" to "1")
                            )
                            if (checkoutState !is RazorpayCheckoutUiState.Idle) onResetState()
                        }
                        .testTag("select_plan_monthly_100")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isMonthlySelected,
                            enabled = !isInProgress,
                            onClick = {
                                selectedPlan = RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM
                                ProductAnalytics.track(
                                    name = ProductAnalytics.Event.PLAN_SELECTED,
                                    stage = ProductAnalytics.Stage.CONSIDERATION,
                                    params = mapOf("plan_type" to RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, "quantity" to "1")
                                )
                                if (checkoutState !is RazorpayCheckoutUiState.Idle) onResetState()
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Monthly Premium",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "30 DAYS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Unlimited quotations + Unlimited warranty certificates + Premium badge across your app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Same price as 10 single quotation credits (₹10 each) · One-time pass (no auto-debit) · Early renewal adds +30 days.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "₹100",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Plan 2: ₹10 / Quotation Non-Expiring Credit Packs (1, 2, 5, 10)
                val isPerQuoteSelected = selectedPlan == RazorpayPaymentClient.PLAN_PER_QUOTATION
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isPerQuoteSelected) {
                        semanticColors.successContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isPerQuoteSelected) 2.dp else 1.dp,
                        color = if (isPerQuoteSelected) semanticColors.onSuccessContainer else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isInProgress) {
                            selectedPlan = RazorpayPaymentClient.PLAN_PER_QUOTATION
                            ProductAnalytics.track(
                                name = ProductAnalytics.Event.PLAN_SELECTED,
                                stage = ProductAnalytics.Stage.CONSIDERATION,
                                params = mapOf("plan_type" to RazorpayPaymentClient.PLAN_PER_QUOTATION, "quantity" to perQuoteQuantity.toString())
                            )
                            if (checkoutState !is RazorpayCheckoutUiState.Idle) onResetState()
                        }
                        .testTag("select_plan_per_quotation_10")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isPerQuoteSelected,
                                enabled = !isInProgress,
                                onClick = {
                                    selectedPlan = RazorpayPaymentClient.PLAN_PER_QUOTATION
                                    ProductAnalytics.track(
                                        name = ProductAnalytics.Event.PLAN_SELECTED,
                                        stage = ProductAnalytics.Stage.CONSIDERATION,
                                        params = mapOf("plan_type" to RazorpayPaymentClient.PLAN_PER_QUOTATION, "quantity" to perQuoteQuantity.toString())
                                    )
                                    if (checkoutState !is RazorpayCheckoutUiState.Idle) onResetState()
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Quotation Credit Packs",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "₹10 per quotation credit · Never expire · Used only after your 10 monthly free quotes. For quotations only (not warranty certificates).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "₹${RazorpayPaymentClient.PER_QUOTATION_PRICE_INR * perQuoteQuantity}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.onSuccessContainer
                            )
                        }

                        if (isPerQuoteSelected) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Credits:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                QuotaPolicyHelper.CREDIT_PACK_OPTIONS.forEach { count ->
                                    FilterChip(
                                        selected = perQuoteQuantity == count,
                                        enabled = !isInProgress,
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = {
                                            perQuoteQuantity = count
                                            ProductAnalytics.track(
                                                name = ProductAnalytics.Event.PLAN_SELECTED,
                                                stage = ProductAnalytics.Stage.CONSIDERATION,
                                                params = mapOf("plan_type" to RazorpayPaymentClient.PLAN_PER_QUOTATION, "quantity" to count.toString())
                                            )
                                        },
                                        label = { Text("${count}x (₹${count * 10})") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("pass_qty_chip_$count")
                                    )
                                }
                            }
                        }
                    }
                }

                // Transparent Plan Comparison & Expiry Policy (Ethical Trust & Clarity)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tiltOnTouch(maxTiltDegrees = 4f)
                        .touchFollowGlow(glowColor = MaterialTheme.colorScheme.primary)
                        .testTag("pricing_comparison_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "How Plans & Expiry Work",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• Free (₹0): 10 quotations & 5 warranty certificates every calendar month (IST).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• Quotation Credits (₹10 each): Never expire. Cover extra quotations only — separate from warranties.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• Monthly Premium (₹100 / 30 days): Unlimited quotations + Unlimited warranties + Premium badge.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• After expiry: No automatic charge. All existing documents stay accessible, monthly free limits resume, and unused credits remain safe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live Checkout Lifecycle Status Feedback
                CheckoutStatusFeedbackPanel(
                    checkoutState = checkoutState,
                    onRetryVerification = onRetryVerification,
                    onDoneAfterVerified = onDismiss
                )

                // Primary Action Button — morphs smoothly from Pay -> Verifying -> Checkmark Tick!
                val isVerified = checkoutState is RazorpayCheckoutUiState.Verified
                val payView = LocalView.current
                val payHaptic = LocalHapticFeedback.current
                val payInteraction = remember { MutableInteractionSource() }
                val semanticColors = LocalSemanticStatusColors.current
                val payContainerColor by animateColorAsState(
                    targetValue = when {
                        isVerified -> semanticColors.successContainer
                        else -> MaterialTheme.colorScheme.primary
                    },
                    animationSpec = tween(280),
                    label = "pay_button_bg"
                )
                val payContentColor by animateColorAsState(
                    targetValue = when {
                        isVerified -> semanticColors.onSuccessContainer
                        else -> MaterialTheme.colorScheme.onPrimary
                    },
                    animationSpec = tween(280),
                    label = "pay_button_fg"
                )
                val buttonPhase = when {
                    isVerified -> "VERIFIED"
                    isInProgress -> "WORKING"
                    else -> "IDLE"
                }
                Button(
                    onClick = {
                        if (isVerified) {
                            AppHaptics.success(payView, payHaptic)
                            onDismiss()
                        } else {
                            AppHaptics.tick(payView, payHaptic)
                            onStartCheckout(
                                selectedPlan,
                                if (isMonthlySelected) 1 else perQuoteQuantity
                            )
                        }
                    },
                    enabled = !isInProgress,
                    interactionSource = payInteraction,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = payContainerColor,
                        contentColor = payContentColor,
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .magneticPress(enabled = !isInProgress)
                        .tactilePress(payInteraction, enabled = !isInProgress)
                        .testTag("razorpay_pay_now_button")
                ) {
                    AnimatedContent(
                        targetState = buttonPhase,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.82f) + fadeIn(tween(200))) togetherWith fadeOut(tween(150))
                        },
                        label = "pay_button_morph"
                    ) { phase ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            when (phase) {
                                "VERIFIED" -> {
                                    Box(
                                        modifier = Modifier.successPulse(
                                            trigger = if (isVerified) 1 else 0,
                                            pulseColor = payContentColor
                                        ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        BlurredIconCrossfade(
                                            targetIcon = Icons.Rounded.CheckCircle,
                                            contentDescription = "Paid",
                                            tint = payContentColor,
                                            iconSize = 20.dp
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Paid · Done",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                "WORKING" -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = when (checkoutState) {
                                            is RazorpayCheckoutUiState.CreatingOrder -> "Creating Razorpay Order..."
                                            is RazorpayCheckoutUiState.ReadyToLaunch,
                                            is RazorpayCheckoutUiState.CheckoutOpen -> "Opening Razorpay Checkout..."
                                            is RazorpayCheckoutUiState.VerifyingPayment -> "Verifying Payment..."
                                            else -> "Processing..."
                                        },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                else -> {
                                    BlurredIconCrossfade(
                                        targetIcon = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = payContentColor,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Pay ",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    RollingCurrencyText(
                                        amount = totalInr.toDouble(),
                                        currencySymbol = "₹",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = payContentColor,
                                        durationMs = 360
                                    )
                                    Text(
                                        text = " with Razorpay",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "UPI · Cards · NetBanking · Wallets · Server-verified checkout",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Full Server-Verified Payment History (Consistent with Settings Hub)
                if (payments.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val verifiedPremiumOrders = remember(payments) {
                        payments.filter {
                            it.status.equals("VERIFIED", ignoreCase = true) &&
                                it.planType.equals(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, ignoreCase = true)
                        }
                    }
                    val latestVerifiedPremiumId = remember(verifiedPremiumOrders) {
                        verifiedPremiumOrders.maxByOrNull { it.membershipExpiresAtMillis }?.let {
                            it.razorpayOrderId.ifBlank { it.id }
                        }
                    }
                    Text(
                        text = "Premium & Purchase History (${payments.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    payments.forEachIndexed { idx, payment ->
                        val paymentKey = payment.razorpayOrderId.ifBlank { payment.id }
                        val isRenewal = payment.status.equals("VERIFIED", ignoreCase = true) &&
                            payment.planType.equals(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, ignoreCase = true) &&
                            verifiedPremiumOrders.size > 1 &&
                            paymentKey == latestVerifiedPremiumId &&
                            idx < payments.lastIndex
                        RazorpayPaymentHistoryRow(
                            payment = payment,
                            isLatestActivePremium = entitlementSummary.isPremiumActive && paymentKey == latestVerifiedPremiumId,
                            isRenewal = isRenewal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckoutStatusFeedbackPanel(
    checkoutState: RazorpayCheckoutUiState,
    onRetryVerification: () -> Unit,
    onDoneAfterVerified: () -> Unit = {}
) {
    val semanticColors = LocalSemanticStatusColors.current

    when (checkoutState) {
        is RazorpayCheckoutUiState.Idle -> Unit
        is RazorpayCheckoutUiState.CreatingOrder -> {
            StatusFeedbackSurface(
                containerColor = semanticColors.infoContainer,
                borderColor = semanticColors.infoBorder,
                contentColor = semanticColors.onInfoContainer,
                testTagValue = "razorpay_status_creating_order"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(
                        text = "Creating server-signed Razorpay order for ${checkoutState.planTitle}...",
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onInfoContainer
                    )
                    SkeletonShimmerLine(
                        modifier = Modifier.fillMaxWidth(0.7f),
                        height = 8.dp
                    )
                }
            }
        }
        is RazorpayCheckoutUiState.ReadyToLaunch,
        is RazorpayCheckoutUiState.CheckoutOpen -> {
            val orderId = when (checkoutState) {
                is RazorpayCheckoutUiState.ReadyToLaunch -> checkoutState.order.orderId
                is RazorpayCheckoutUiState.CheckoutOpen -> checkoutState.order.orderId
                else -> ""
            }
            StatusFeedbackSurface(
                containerColor = semanticColors.infoContainer,
                borderColor = semanticColors.infoBorder,
                contentColor = semanticColors.onInfoContainer,
                testTagValue = "razorpay_status_checkout_open"
            ) {
                Text(
                    text = "Razorpay Checkout opened for order $orderId. Complete payment to trigger server verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semanticColors.onInfoContainer
                )
            }
        }
        is RazorpayCheckoutUiState.VerifyingPayment -> {
            StatusFeedbackSurface(
                containerColor = semanticColors.infoContainer,
                borderColor = semanticColors.infoBorder,
                contentColor = semanticColors.onInfoContainer,
                testTagValue = "razorpay_status_verifying"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(
                        text = "Verifying payment with server (${checkoutState.paymentId})...",
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onInfoContainer
                    )
                    SkeletonShimmerLine(
                        modifier = Modifier.fillMaxWidth(0.8f),
                        height = 8.dp
                    )
                }
            }
        }
        is RazorpayCheckoutUiState.PendingConfirmation -> {
            StatusFeedbackSurface(
                containerColor = semanticColors.infoContainer,
                borderColor = semanticColors.infoBorder,
                contentColor = semanticColors.onInfoContainer,
                testTagValue = "razorpay_status_pending"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = "Pending confirmation",
                            tint = semanticColors.onInfoContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Payment Pending Confirmation",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.onInfoContainer
                        )
                    }
                    Text(
                        text = checkoutState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onInfoContainer
                    )
                    OutlinedButton(
                        onClick = onRetryVerification,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("razorpay_retry_verify_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Re-check Payment Status")
                    }
                }
            }
        }
        is RazorpayCheckoutUiState.Verified -> {
            StatusFeedbackSurface(
                containerColor = semanticColors.successContainer,
                borderColor = semanticColors.successBorder,
                contentColor = semanticColors.onSuccessContainer,
                testTagValue = "razorpay_status_verified"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Payment Verified",
                            tint = semanticColors.onSuccessContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Payment Verified · Plan Activated",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.onSuccessContainer
                        )
                    }
                    Text(
                        text = checkoutState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onSuccessContainer
                    )
                    Text(
                        text = "Order: ${checkoutState.orderId} · Payment: ${checkoutState.paymentId}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = semanticColors.onSuccessContainer
                    )
                    OutlinedButton(
                        onClick = onDoneAfterVerified,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, semanticColors.successBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = semanticColors.onSuccessContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("razorpay_verified_continue_button")
                    ) {
                        Text("Continue to Workspace", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        is RazorpayCheckoutUiState.Cancelled -> {
            StatusFeedbackSurface(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                borderColor = MaterialTheme.colorScheme.outline,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                testTagValue = "razorpay_status_cancelled"
            ) {
                Text(
                    text = checkoutState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        is RazorpayCheckoutUiState.Error -> {
            StatusFeedbackSurface(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                testTagValue = "razorpay_status_error"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = "Payment Error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = checkoutState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    if (checkoutState.retryPayload != null) {
                        OutlinedButton(
                            onClick = onRetryVerification,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("razorpay_retry_verify_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Server Verification")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusFeedbackSurface(
    containerColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    testTagValue: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(testTagValue)
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            content()
        }
    }
}

@Composable
private fun RazorpayPaymentHistoryRow(
    payment: RazorpayPayment,
    isLatestActivePremium: Boolean = false,
    isRenewal: Boolean = false
) {
    val semanticColors = LocalSemanticStatusColors.current
    val nowMillis = remember { System.currentTimeMillis() }
    val dateLabel = remember(payment.verifiedAtMillis, payment.createdAt) {
        val millis = when {
            payment.verifiedAtMillis > 0L -> payment.verifiedAtMillis
            payment.createdAt != null -> payment.createdAt.toDate().time
            else -> 0L
        }
        if (millis > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
        } else {
            "Recent"
        }
    }
    val dateOnlyFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val startDateLabel = remember(payment.membershipStartsAtMillis) {
        if (payment.membershipStartsAtMillis > 0L) dateOnlyFormatter.format(Date(payment.membershipStartsAtMillis)) else ""
    }
    val expiryDateLabel = remember(payment.membershipExpiresAtMillis) {
        if (payment.membershipExpiresAtMillis > 0L) dateOnlyFormatter.format(Date(payment.membershipExpiresAtMillis)) else ""
    }

    val isPremiumPlan = payment.planType.equals(RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM, ignoreCase = true)
    val isVerified = payment.status.equals("VERIFIED", ignoreCase = true)
    val isMembershipActive = isPremiumPlan && isVerified && payment.membershipExpiresAtMillis > nowMillis
    val isMembershipExpired = isPremiumPlan && isVerified && payment.membershipExpiresAtMillis in 1..nowMillis

    val (badgeBg, badgeFg, badgeText) = when (payment.status.uppercase(Locale.US)) {
        "VERIFIED" -> Triple(semanticColors.successContainer, semanticColors.onSuccessContainer, "Verified")
        "PENDING" -> Triple(semanticColors.infoContainer, semanticColors.onInfoContainer, "Pending")
        "FAILED" -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "Failed")
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Created")
    }

    val planTypeLabel = when {
        isPremiumPlan -> "Premium Membership"
        payment.planType.equals(RazorpayPaymentClient.PLAN_PER_QUOTATION, ignoreCase = true) -> "Quotation Credits"
        else -> payment.planType.replace("_", " ")
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isLatestActivePremium) semanticColors.successBorder else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_history_item_${payment.razorpayOrderId.ifBlank { payment.id }}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = payment.planTitle.ifBlank {
                            if (isPremiumPlan) "Monthly Premium (30 Days)"
                            else "${payment.creditsAdded} Quotation Credit(s)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$planTypeLabel · Purchased $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "₹${payment.amountInr.toInt()}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Membership period & Active/Expired/Renewed pill for verified Premium purchases
            if (isPremiumPlan && isVerified && (startDateLabel.isNotBlank() || expiryDateLabel.isNotBlank())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            if (startDateLabel.isNotBlank()) append("Start: $startDateLabel")
                            if (startDateLabel.isNotBlank() && expiryDateLabel.isNotBlank()) append("  ·  ")
                            if (expiryDateLabel.isNotBlank()) append("Expires: $expiryDateLabel")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            isMembershipActive -> semanticColors.successContainer
                            isMembershipExpired -> MaterialTheme.colorScheme.surfaceVariant
                            else -> semanticColors.infoContainer
                        }
                    ) {
                        Text(
                            text = when {
                                isMembershipActive && isRenewal -> "Active · Renewed"
                                isMembershipActive -> "Active"
                                isMembershipExpired -> "Expired"
                                else -> "Recorded"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isMembershipActive -> semanticColors.onSuccessContainer
                                isMembershipExpired -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> semanticColors.onInfoContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            } else if (!isPremiumPlan && isVerified && payment.creditsAdded > 0) {
                Text(
                    text = "+${payment.creditsAdded} quotation credit(s) granted · Never expire",
                    style = MaterialTheme.typography.labelSmall,
                    color = semanticColors.onSuccessContainer
                )
            }

            // Razorpay audit references
            val refText = buildString {
                if (payment.razorpayPaymentId.isNotBlank()) append("Payment: ${payment.razorpayPaymentId}")
                if (payment.razorpayOrderId.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("Order: ${payment.razorpayOrderId}")
                }
            }
            if (refText.isNotBlank()) {
                Text(
                    text = refText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
