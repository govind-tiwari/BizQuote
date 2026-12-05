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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WorkspacePremium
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
import com.example.data.BusinessProfile
import com.example.data.EntitlementSummary
import com.example.data.QuotaPolicyHelper
import com.example.data.RazorpayPayment
import com.example.ui.components.PlanEntitlementOverviewCard
import com.example.ui.components.PremiumIdentityBadge
import com.example.ui.theme.LocalSemanticStatusColors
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
                                imageVector = if (isPremiumActive) Icons.Default.WorkspacePremium else Icons.Default.Payment,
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
                            }
                        }
                        Text(
                            text = when {
                                isPremiumActive -> "Unlimited quotations + Premium Company Identity active"
                                entitlementSummary.isPremiumExpired -> "Renew Monthly Premium or buy non-expiring credits"
                                else -> "10 free quotes/month (IST) · Optional credits & Monthly Premium"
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
                Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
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

            if (payments.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Recent Razorpay Transactions (${payments.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                payments.take(5).forEach { payment ->
                    RazorpayPaymentHistoryRow(payment = payment)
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
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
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
                                    imageVector = Icons.Default.Payment,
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
                                    shape = RoundedCornerShape(99.dp)
                                ) {
                                    Text(
                                        text = modeBadgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLiveMode) semanticColors.onSuccessContainer else semanticColors.onInfoContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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
                        Icon(Icons.Default.Close, contentDescription = "Close Plans & Billing")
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

                // Plan 1: ₹100 / 30 Days Monthly Premium (Unlimited + Premium Company Identity)
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                                if (checkoutState !is RazorpayCheckoutUiState.Idle) onResetState()
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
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
                                text = "Unlimited quotations for 30 days + Premium Company Identity badge across your app. Renewing stacks +30 days.",
                                style = MaterialTheme.typography.bodySmall,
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
                    shape = RoundedCornerShape(14.dp),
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
                                    if (checkoutState !is RazorpayCheckoutUiState.Idle) onResetState()
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Quotation Credit Packs",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "₹10 per quotation credit · Never expire · Used only after your 10 monthly free quotes.",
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
                                        onClick = { perQuoteQuantity = count },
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

                // Live Checkout Lifecycle Status Feedback
                CheckoutStatusFeedbackPanel(
                    checkoutState = checkoutState,
                    onRetryVerification = onRetryVerification
                )

                // Primary Action Button
                Button(
                    onClick = {
                        onStartCheckout(
                            selectedPlan,
                            if (isMonthlySelected) 1 else perQuoteQuantity
                        )
                    },
                    enabled = !isInProgress,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("razorpay_pay_now_button")
                ) {
                    if (isInProgress) {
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
                    } else {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Pay ₹$totalInr with Razorpay",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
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

                // Server-Verified Payment History
                if (payments.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Payment History (${payments.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    payments.take(6).forEach { payment ->
                        RazorpayPaymentHistoryRow(payment = payment)
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckoutStatusFeedbackPanel(
    checkoutState: RazorpayCheckoutUiState,
    onRetryVerification: () -> Unit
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = semanticColors.onInfoContainer
                    )
                    Text(
                        text = "Creating server-signed Razorpay order for ${checkoutState.planTitle}...",
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onInfoContainer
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = semanticColors.onInfoContainer
                    )
                    Text(
                        text = "Verifying payment with server (${checkoutState.paymentId})...",
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onInfoContainer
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
                            Icons.Default.Schedule,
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
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Payment Verified",
                            tint = semanticColors.onSuccessContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Payment Verified",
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
                            Icons.Default.ErrorOutline,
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
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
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
private fun RazorpayPaymentHistoryRow(payment: RazorpayPayment) {
    val semanticColors = LocalSemanticStatusColors.current
    val dateLabel = remember(payment.createdAt) {
        payment.createdAt?.toDate()?.let {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(it)
        } ?: "Recent"
    }
    val (badgeBg, badgeFg, badgeText) = when (payment.status.uppercase(Locale.US)) {
        "VERIFIED" -> Triple(semanticColors.successContainer, semanticColors.onSuccessContainer, "Verified")
        "PENDING" -> Triple(semanticColors.infoContainer, semanticColors.onInfoContainer, "Pending")
        "FAILED" -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "Failed")
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Created")
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_history_item_${payment.razorpayOrderId.ifBlank { payment.id }}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = payment.planTitle.ifBlank {
                        if (payment.planType == RazorpayPaymentClient.PLAN_MONTHLY_PREMIUM) "Monthly Premium (30 Days)"
                        else "${payment.creditsAdded} Quotation Credit(s)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${payment.razorpayOrderId.ifBlank { payment.id }} · $dateLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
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
    }
}
