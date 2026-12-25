package com.example.ui.components

import com.example.BuildConfig
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EntitlementSummary
import com.example.data.QuotaPolicyHelper
import com.example.ui.theme.LocalSemanticStatusColors

private val PremiumGoldStart = Color(0xFFF59E0B)
private val PremiumGoldEnd = Color(0xFFD97706)
private val PremiumGoldSoftBg = Color(0xFFFEF3C7)
private val PremiumGoldDeepInk = Color(0xFF78350F)
private val PremiumGoldBorder = Color(0xFFF59E0B)

/**
 * Refined, unmistakable Premium badge displayed strictly when the user's
 * server-verified Monthly Premium membership is active.
 */
@Composable
fun PremiumIdentityBadge(
    label: String = "PREMIUM",
    compact: Boolean = false,
    testTagValue: String = "premium_identity_badge",
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = PremiumGoldSoftBg,
        border = BorderStroke(1.dp, PremiumGoldBorder.copy(alpha = 0.7f)),
        modifier = modifier.testTag(testTagValue)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 2.dp else 4.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.WorkspacePremium,
                contentDescription = "Premium member",
                tint = PremiumGoldEnd,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = PremiumGoldDeepInk,
                maxLines = 1
            )
        }
    }
}

/**
 * Honest indicator shown when a user previously purchased a Premium plan that has since expired.
 * Ensures expired memberships are never falsely displayed as active.
 */
@Composable
fun PremiumExpiredBadge(
    label: String = "EXPIRED",
    compact: Boolean = false,
    testTagValue: String = "premium_expired_badge",
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.testTag(testTagValue)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 2.dp else 4.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = "Expired premium membership",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 9.5.sp else 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/**
 * Company avatar emblem with elevated gold halo & corner crown emblem when Premium is active.
 * Preserves the user's uploaded company logo or real initials — never overwrites company identity.
 */
@Composable
fun CompanyIdentityAvatar(
    initials: String,
    isPremiumActive: Boolean,
    logoBitmap: ImageBitmap? = null,
    size: Dp = 48.dp,
    testTagValue: String = "dashboard_business_profile_button",
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size)
    ) {
        val ringModifier = if (isPremiumActive) {
            Modifier.border(
                width = 2.dp,
                brush = Brush.linearGradient(listOf(PremiumGoldStart, PremiumGoldEnd)),
                shape = CircleShape
            )
        } else {
            Modifier.border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
        }

        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (isPremiumActive) PremiumGoldSoftBg else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .size(size)
                .then(ringModifier)
                .testTag(testTagValue)
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    logoBitmap != null -> {
                        Image(
                            bitmap = logoBitmap,
                            contentDescription = "Business profile logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    initials.isNotBlank() -> {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isPremiumActive) PremiumGoldDeepInk else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Default.Business,
                            contentDescription = "Open business profile settings",
                            tint = if (isPremiumActive) PremiumGoldDeepInk else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (isPremiumActive) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(PremiumGoldStart, PremiumGoldEnd)))
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    .testTag("premium_avatar_crown_badge")
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = "Premium verified business",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Compact, informative quota & membership status strip shown on the Dashboard homepage.
 * Displays active Premium identity, or remaining monthly free quota + purchased credits,
 * and opens Plans & Billing on tap.
 */
@Composable
fun DashboardPlanStatusStrip(
    entitlement: EntitlementSummary,
    onOpenPlansAndBilling: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalSemanticStatusColors.current
    val isExhausted = !entitlement.canCreateQuotation

    val (containerColor, borderColor, contentColor) = when {
        entitlement.isPremiumActive -> Triple(
            PremiumGoldSoftBg.copy(alpha = 0.72f),
            PremiumGoldBorder.copy(alpha = 0.65f),
            PremiumGoldDeepInk
        )
        isExhausted -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.onErrorContainer
        )
        entitlement.isPremiumExpired -> Triple(
            semanticColors.infoContainer,
            semanticColors.infoBorder,
            semanticColors.onInfoContainer
        )
        else -> Triple(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.colorScheme.onSurface
        )
    }

    val primaryText = when {
        entitlement.isPremiumActive -> {
            val expiry = entitlement.formattedExpiryDate()
            if (expiry.isNotBlank()) {
                "Premium Active · Unlimited quotes & warranties · ${entitlement.premiumRemainingDays}d left (until $expiry)"
            } else {
                "Premium Active · Unlimited quotes & warranties · ${entitlement.premiumRemainingDays}d left"
            }
        }
        isExhausted -> "Monthly limit reached (${entitlement.monthlyFreeUsed}/${entitlement.monthlyFreeAllowance}) · Unlock more quotes"
        entitlement.isPremiumExpired -> {
            val creditsNote = if (entitlement.purchasedCreditsRemaining > 0) {
                " + ${entitlement.purchasedCreditsRemaining} credit(s)"
            } else {
                ""
            }
            "Premium expired · ${entitlement.monthlyFreeRemaining}/${entitlement.monthlyFreeAllowance} free$creditsNote left"
        }
        entitlement.purchasedCreditsRemaining > 0 ->
            "Free: ${entitlement.monthlyFreeRemaining}/${entitlement.monthlyFreeAllowance} left · Credits: ${entitlement.purchasedCreditsRemaining}"
        else ->
            "Free Plan · ${entitlement.monthlyFreeRemaining}/${entitlement.monthlyFreeAllowance} quotations left this month"
    }

    val ctaLabel = when {
        entitlement.isPremiumActive -> "Manage"
        entitlement.isPremiumExpired -> "Renew"
        isExhausted -> if (BuildConfig.DEBUG) "Upgrade" else "Plan Details"
        else -> "Plans"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPlansAndBilling)
            .testTag("dashboard_plan_status_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = when {
                        entitlement.isPremiumActive -> Icons.Default.WorkspacePremium
                        isExhausted -> Icons.Default.Lock
                        entitlement.isPremiumExpired -> Icons.Default.Schedule
                        else -> Icons.Default.ConfirmationNumber
                    },
                    contentDescription = null,
                    tint = if (entitlement.isPremiumActive) PremiumGoldEnd else contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (entitlement.isPremiumActive) PremiumGoldDeepInk else MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open Plans & Billing",
                    tint = if (entitlement.isPremiumActive) PremiumGoldDeepInk else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Detailed, server-authoritative entitlement breakdown shown in Settings -> Plans & Billing
 * and inside the Plans & Billing modal. Strictly separated from Dashboard quotation document count.
 */
@Composable
fun PlanEntitlementOverviewCard(
    businessName: String,
    entitlement: EntitlementSummary,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalSemanticStatusColors.current
    val displayBusinessName = businessName.trim().ifBlank { "Your Business" }
    val freeProgress = if (entitlement.monthlyFreeAllowance > 0) {
        (entitlement.monthlyFreeUsed.toFloat() / entitlement.monthlyFreeAllowance.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (entitlement.isPremiumActive) {
            PremiumGoldSoftBg.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (entitlement.isPremiumActive) {
                PremiumGoldBorder.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("plan_entitlement_overview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Identity Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = displayBusinessName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entitlement.isPremiumActive) {
                            PremiumIdentityBadge(
                                label = "PREMIUM MEMBER",
                                compact = true,
                                testTagValue = "billing_premium_badge"
                            )
                        } else if (entitlement.isPremiumExpired) {
                            PremiumExpiredBadge(
                                label = "PREMIUM EXPIRED",
                                compact = true,
                                testTagValue = "billing_expired_badge"
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            entitlement.isPremiumActive -> {
                                val exp = entitlement.formattedExpiryDate()
                                "Monthly Premium · ${entitlement.premiumRemainingDays} day(s) left" +
                                    if (exp.isNotBlank()) " · Expires $exp" else ""
                            }
                            entitlement.isPremiumExpired -> {
                                val exp = entitlement.formattedExpiryDate()
                                "Premium Expired" + if (exp.isNotBlank()) " on $exp" else "" + " · Free monthly quota active"
                            }
                            entitlement.purchasedCreditsRemaining > 0 ->
                                "Free Plan + ${entitlement.purchasedCreditsRemaining} Purchased Credit(s)"
                            else -> "Free Plan · 10 quotes & 5 warranties / month"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (entitlement.isPremiumActive) {
                            PremiumGoldDeepInk
                        } else if (entitlement.isPremiumExpired) {
                            semanticColors.onInfoContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Monthly Free Allowance Section
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Monthly Free Allowance (${entitlement.periodId} IST)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${entitlement.monthlyFreeUsed} / ${entitlement.monthlyFreeAllowance} used",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (entitlement.isMonthlyFreeExhausted && !entitlement.isPremiumActive) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.testTag("plan_monthly_usage_text")
                    )
                }

                LinearProgressIndicator(
                    progress = { freeProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (entitlement.isMonthlyFreeExhausted && !entitlement.isPremiumActive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Free remaining: ${entitlement.monthlyFreeRemaining}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("plan_free_remaining_text")
                    )
                    Text(
                        text = "Resets ${entitlement.formattedResetDate()} (IST)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Purchased Credits & Total Availability Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricMiniCard(
                    title = "Purchased Credits",
                    primaryValue = "${entitlement.purchasedCreditsRemaining} left",
                    detail = "Total ${entitlement.purchasedCreditsTotal} · Used ${entitlement.purchasedCreditsConsumed} · Never expire",
                    testTagValue = "plan_purchased_credits_card",
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    title = "Available Now",
                    primaryValue = if (entitlement.isPremiumActive) {
                        "Unlimited"
                    } else {
                        "${entitlement.totalAvailableQuotations ?: 0}"
                    },
                    detail = if (entitlement.isPremiumActive) {
                        "Active Premium membership"
                    } else {
                        "Free remaining + credits"
                    },
                    testTagValue = "plan_total_available_card",
                    modifier = Modifier.weight(1f)
                )
            }

            // Separate Monthly Warranty Certificate Allowance Card
            MetricMiniCard(
                title = "Warranty Certificates (${entitlement.periodId} IST)",
                primaryValue = if (entitlement.isPremiumActive) {
                    "Unlimited"
                } else {
                    "${entitlement.warrantyFreeRemaining} / ${entitlement.warrantyFreeAllowance} free left"
                },
                detail = if (entitlement.isPremiumActive) {
                    "Included with Monthly Premium · ${entitlement.warrantyTotalCreatedInPeriod} issued this month"
                } else {
                    "${entitlement.warrantyFreeUsed} used this month · Resets ${entitlement.formattedResetDate()} IST · Separate from quotation credits"
                },
                testTagValue = "plan_warranty_allowance_card",
                modifier = Modifier.fillMaxWidth()
            )

            // Clear policy note explaining Dashboard count vs Plan Usage separation
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(14.dp)
                        .padding(top = 1.dp)
                )
                Text(
                    text = "Deleting quotations or warranty certificates removes them from your list but never restores monthly usage or consumed credits. Quotation credits apply to quotations only.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricMiniCard(
    title: String,
    primaryValue: String,
    detail: String,
    testTagValue: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag(testTagValue)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Calm, actionable dialog displayed when a user exhausts all 10 monthly free quotations
 * and has 0 remaining purchased credits and no active Monthly Premium membership.
 */
@Composable
fun QuotaLimitReachedDialog(
    message: String = QuotaPolicyHelper.QUOTA_EXCEEDED_MESSAGE,
    entitlement: EntitlementSummary,
    onUpgradePremium: () -> Unit,
    onBuyCredits: () -> Unit,
    onDismiss: () -> Unit
) {
    val isWarrantyLimit = message.contains("warranty", ignoreCase = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("quota_limit_reached_dialog"),
        icon = {
            Surface(
                shape = CircleShape,
                color = PremiumGoldSoftBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = PremiumGoldEnd,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = if (isWarrantyLimit) {
                    "Monthly Warranty Limit Reached"
                } else {
                    "Monthly Quotation Limit Reached"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = message.ifBlank { QuotaPolicyHelper.QUOTA_EXCEEDED_MESSAGE },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isWarrantyLimit) {
                            Text(
                                text = "Monthly Free Warranties Used: ${entitlement.warrantyFreeUsed} / ${entitlement.warrantyFreeAllowance} (resets ${entitlement.formattedResetDate()} IST)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Quotation credits are separate and do not unlock warranty certificates.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Monthly Free Used: ${entitlement.monthlyFreeUsed} / ${entitlement.monthlyFreeAllowance} (resets ${entitlement.formattedResetDate()} IST)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Purchased Credits Remaining: ${entitlement.purchasedCreditsRemaining}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onUpgradePremium,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("quota_dialog_upgrade_premium_button")
                    ) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (BuildConfig.DEBUG) "Upgrade to Monthly Premium (₹100)" else "View Plan Details", fontWeight = FontWeight.SemiBold)
                    }
                    if (!isWarrantyLimit) {
                        OutlinedButton(
                            onClick = onBuyCredits,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("quota_dialog_buy_credits_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (BuildConfig.DEBUG) "Buy Quotation Credits (from ₹10)" else "View Plan Details", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quota_dialog_dismiss_button")
            ) {
                Text("Not Now")
            }
        }
    )
}
