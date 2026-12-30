package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppHaptics
import com.example.ui.theme.AppMotion
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.SheetSpringContent
import com.example.ui.theme.rememberIsReducedMotion
import com.example.ui.theme.tactilePress
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Reusable accessible confirmation sheet for truly irreversible (sign-out, reset,
 * account deletion) operations. Single-item list deletes should use [UndoDeleteController].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DestructiveConfirmationDialog(
    title: String,
    message: String,
    affectedItemLabel: String? = null,
    confirmButtonText: String = "Delete",
    cancelButtonText: String = "Cancel",
    isDestructive: Boolean = true,
    isProcessing: Boolean = false,
    errorMessage: String? = null,
    requireHoldToConfirm: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val confirmInteraction = remember { MutableInteractionSource() }
    val cancelInteraction = remember { MutableInteractionSource() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = AppRadius.xl, topEnd = AppRadius.xl),
        modifier = Modifier.testTag("destructive_confirmation_dialog")
    ) {
        SheetSpringContent {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.sheetHorizontal)
                    .padding(bottom = AppSpacing.sheetBottom),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Confirmation warning",
                        tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!affectedItemLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(AppRadius.md),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = affectedItemLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(horizontal = AppSpacing.md, vertical = 10.dp)
                                .testTag("confirm_dialog_affected_item")
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    ValidationErrorBanner(
                        message = errorMessage,
                        testTagValue = "confirm_dialog_error"
                    )
                }

                Spacer(Modifier.height(AppSpacing.xs))

                // Keep destructive confirm clearly separated from safe Cancel in the thumb zone
                if (requireHoldToConfirm && isDestructive && !isProcessing) {
                    HoldToConfirmButton(
                        label = confirmButtonText,
                        onConfirm = onConfirm,
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_dialog_confirm_button")
                    )
                } else {
                    Button(
                        onClick = {
                            if (!isProcessing) {
                                if (isDestructive) AppHaptics.warning(view, haptic)
                                else AppHaptics.success(view, haptic)
                                onConfirm()
                            }
                        },
                        enabled = !isProcessing,
                        interactionSource = confirmInteraction,
                        shape = RoundedCornerShape(AppRadius.md),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentColor = if (isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .tactilePress(confirmInteraction, enabled = !isProcessing)
                            .testTag("confirm_dialog_confirm_button")
                    ) {
                        if (isProcessing) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                            ) {
                                Text("Working...", fontWeight = FontWeight.SemiBold)
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(AppRadius.pill)),
                                    color = if (isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                                    trackColor = (if (isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary).copy(alpha = 0.25f)
                                )
                            }
                        } else {
                            Text(confirmButtonText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (isDestructive) {
                    Spacer(Modifier.height(AppSpacing.sm))
                }

                OutlinedButton(
                    onClick = {
                        if (!isProcessing) {
                            AppHaptics.tick(view, haptic)
                            onDismiss()
                        }
                    },
                    enabled = !isProcessing,
                    interactionSource = cancelInteraction,
                    shape = RoundedCornerShape(AppRadius.md),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .tactilePress(cancelInteraction, enabled = !isProcessing)
                        .testTag("confirm_dialog_cancel_button")
                ) {
                    Text(cancelButtonText, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Consistent, accessible inline validation error message placed below an input field.
 */
@Composable
fun FieldErrorText(
    errorMessage: String?,
    modifier: Modifier = Modifier,
    testTagValue: String? = null
) {
    if (errorMessage.isNullOrBlank()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.xs, start = AppSpacing.xs, end = AppSpacing.xs)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .let { if (testTagValue != null) it.testTag(testTagValue) else it },
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = "Validation error",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(14.dp)
        )
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            lineHeight = 16.sp
        )
    }
}

/**
 * Compact validation or upload error alert banner displayed inside forms or dialogs.
 */
@Composable
fun ValidationErrorBanner(
    message: String?,
    modifier: Modifier = Modifier,
    testTagValue: String = "validation_error_banner"
) {
    var shakeTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            shakeTrigger += 1
        }
    }
    PillExpandAlert(
        visible = !message.isNullOrBlank(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(AppRadius.md),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .shakeOnError(shakeTrigger)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(testTagValue)
        ) {
            Row(
                modifier = Modifier.padding(AppSpacing.md),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

private fun deriveFixHint(errorMessage: String): String? {
    val lower = errorMessage.lowercase()
    return when {
        lower.contains("offline") || lower.contains("internet") || lower.contains("network") || lower.contains("unavailable") ->
            "How to fix: Turn on Wi-Fi or mobile data, then tap Retry."
        lower.contains("timeout") || lower.contains("timed out") ->
            "How to fix: Move to a stronger signal or wait a moment, then tap Retry."
        lower.contains("permission") || lower.contains("denied") || lower.contains("unauthorized") ->
            "How to fix: Sign out and sign back in with your authorized Google account."
        lower.contains("expired") || lower.contains("session") || lower.contains("sign-in") || lower.contains("unauthenticated") ->
            "How to fix: Open Settings and sign in again to refresh your session."
        lower.contains("not found") ->
            "How to fix: Pull down or tap Retry to refresh your latest list."
        lower.contains("busy") || lower.contains("quota") || lower.contains("exhausted") ->
            "How to fix: Wait a few seconds and tap Retry."
        else -> "How to fix: Check your connection and tap Retry. Your saved data is safe."
    }
}

/**
 * Reusable actionable error state card showing both what happened and how to fix it.
 */
@Composable
fun ActionableErrorCard(
    errorMessage: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    fixHint: String? = null
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val retryInteraction = remember { MutableInteractionSource() }
    val resolvedHint = remember(errorMessage, fixHint) {
        fixHint ?: deriveFixHint(errorMessage)
    }

    Surface(
        shape = RoundedCornerShape(AppRadius.lg),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("actionable_error_card")
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Sync error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Unable to Load Data",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (!resolvedHint.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(AppRadius.sm),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = resolvedHint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = 6.dp)
                    )
                }
            }
            Spacer(Modifier.height(AppSpacing.xs))
            Button(
                onClick = {
                    AppHaptics.tick(view, haptic)
                    onRetry()
                },
                interactionSource = retryInteraction,
                shape = RoundedCornerShape(AppRadius.md),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .tactilePress(retryInteraction)
                    .testTag("retry_sync_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(AppSpacing.sm))
                Text("Retry", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Polished empty state card that guides the user straight to the next step.
 */
@Composable
fun NextStepEmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
    primaryActionIcon: ImageVector = Icons.Rounded.Add,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    testTagValue: String = "next_step_empty_state",
    primaryButtonTestTag: String? = null
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val primaryInteraction = remember { MutableInteractionSource() }
    val secondaryInteraction = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(AppRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagValue)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.xl, vertical = AppSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(AppSpacing.xs))
            Button(
                onClick = {
                    AppHaptics.success(view, haptic)
                    onPrimaryAction()
                },
                interactionSource = primaryInteraction,
                shape = RoundedCornerShape(AppRadius.md),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .tactilePress(primaryInteraction)
                    .let { if (primaryButtonTestTag != null) it.testTag(primaryButtonTestTag) else it }
            ) {
                Icon(primaryActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.sm))
                Text(primaryActionLabel, fontWeight = FontWeight.SemiBold)
            }
            if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
                TextButton(
                    onClick = {
                        AppHaptics.tick(view, haptic)
                        onSecondaryAction()
                    },
                    interactionSource = secondaryInteraction,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .tactilePress(secondaryInteraction)
                ) {
                    Text(secondaryActionLabel, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

/**
 * Shared directional shimmer brush used by skeleton loaders. Respects reduced motion.
 */
@Composable
fun rememberSkeletonShimmerBrush(): Brush {
    val reducedMotion = rememberIsReducedMotion()
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    if (reducedMotion) {
        return Brush.linearGradient(listOf(baseColor.copy(alpha = 0.72f), baseColor.copy(alpha = 0.72f)))
    }
    val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val translateX by transition.animateFloat(
        initialValue = -320f,
        targetValue = 960f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeleton_shimmer_x"
    )
    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateX, 0f),
        end = Offset(translateX + 360f, 120f)
    )
}

/**
 * Single shimmering skeleton bar for inline panel loading states instead of spinners.
 */
@Composable
fun SkeletonShimmerLine(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    cornerRadius: Dp = AppRadius.sm
) {
    val brush = rememberSkeletonShimmerBrush()
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

/**
 * Smooth, theme-aware directional shimmer skeleton card list while Firestore collections load.
 * Matches card radii and proportions to prevent layout shift.
 */
@Composable
fun SkeletonCardList(
    count: Int = 3,
    showActionBar: Boolean = false,
    testTagValue: String = "skeleton_loading_list",
    modifier: Modifier = Modifier
) {
    val brush = rememberSkeletonShimmerBrush()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagValue),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        repeat(count) {
            Surface(
                shape = RoundedCornerShape(AppRadius.lg),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.52f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(AppRadius.sm))
                                .background(brush)
                        )
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(AppRadius.sm))
                                .background(brush)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.74f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(AppRadius.sm))
                            .background(brush)
                    )
                    if (showActionBar) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(AppRadius.md))
                                    .background(brush)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(AppRadius.md))
                                    .background(brush)
                            )
                            Box(
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(AppRadius.md))
                                    .background(brush)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact non-blocking progress banner shown while generating/exporting a PDF off the main thread.
 * Uses a calm horizontal progress bar instead of a jarring spinning circle.
 */
@Composable
fun AsyncExportProgressBanner(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(AppRadius.md),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("pdf_export_progress_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = AppSpacing.cardPadding, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(AppRadius.pill)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
            )
        }
    }
}

/**
 * Optimistic single-item delete controller with an Undo window.
 * Keeps Firestore writes at zero if the user taps Undo, and commits cleanly on timeout or dispose.
 */
class UndoDeleteController<T>(
    private val durationMillis: Long = 4500L,
    private val idOf: (T) -> String,
    private val labelOf: (T) -> String,
    private val onCommitDelete: (T) -> Unit,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val onHapticDelete: () -> Unit,
    private val onHapticUndo: () -> Unit
) {
    var pendingItem by mutableStateOf<T?>(null)
        private set

    var pendingId by mutableStateOf<String?>(null)
        private set

    var pendingLabel by mutableStateOf("")
        private set

    var pendingToken by mutableStateOf(0L)
        private set

    val durationMs: Long get() = durationMillis

    private var commitJob: Job? = null

    fun scheduleDelete(item: T) {
        // Commit any previous pending delete immediately before replacing it
        flushPending()
        val id = idOf(item)
        pendingItem = item
        pendingId = id
        pendingLabel = labelOf(item)
        pendingToken += 1L
        onHapticDelete()
        commitJob = scope.launch {
            delay(durationMillis)
            val toCommit = pendingItem
            if (toCommit != null && idOf(toCommit) == id) {
                pendingItem = null
                pendingId = null
                pendingLabel = ""
                onCommitDelete(toCommit)
            }
        }
    }

    fun undo() {
        commitJob?.cancel()
        commitJob = null
        if (pendingItem != null) {
            onHapticUndo()
        }
        pendingItem = null
        pendingId = null
        pendingLabel = ""
    }

    fun flushPending() {
        commitJob?.cancel()
        commitJob = null
        val toCommit = pendingItem ?: return
        pendingItem = null
        pendingId = null
        pendingLabel = ""
        onCommitDelete(toCommit)
    }
}

@Composable
fun <T> rememberUndoDeleteController(
    durationMillis: Long = 4500L,
    idOf: (T) -> String,
    labelOf: (T) -> String,
    onCommitDelete: (T) -> Unit
): UndoDeleteController<T> {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val latestCommit by rememberUpdatedState(onCommitDelete)
    val controller = remember(scope) {
        UndoDeleteController(
            durationMillis = durationMillis,
            idOf = idOf,
            labelOf = labelOf,
            onCommitDelete = { latestCommit(it) },
            scope = scope,
            onHapticDelete = { AppHaptics.warning(view, haptic) },
            onHapticUndo = { AppHaptics.success(view, haptic) }
        )
    }
    DisposableEffect(controller) {
        onDispose {
            controller.flushPending()
        }
    }
    return controller
}

/**
 * Floating Undo bar with a countdown indicator so users feel confident deleting items instantly.
 */
@Composable
fun <T> UndoDeleteBanner(
    controller: UndoDeleteController<T>,
    modifier: Modifier = Modifier,
    messagePrefix: String = "Deleted",
    undoLabel: String = "Undo",
    testTagValue: String = "undo_delete_banner"
) {
    val item = controller.pendingItem
    val label = controller.pendingLabel
    val token = controller.pendingToken
    val undoInteraction = remember { MutableInteractionSource() }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(token, item != null) {
        if (item != null) {
            progress.snapTo(1f)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = controller.durationMs.toInt(),
                    easing = LinearEasing
                )
            )
        }
    }

    PillExpandAlert(
        visible = item != null,
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(AppRadius.lg),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.md)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(testTagValue)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = AppSpacing.md, end = AppSpacing.xs, top = AppSpacing.xs, bottom = AppSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (label.isNotBlank()) "$messagePrefix $label" else messagePrefix,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { controller.undo() },
                        interactionSource = undoInteraction,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.inversePrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .tactilePress(undoInteraction)
                            .testTag("${testTagValue}_undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(AppSpacing.xs))
                        Text(undoLabel, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = { controller.flushPending() },
                        modifier = Modifier.testTag("${testTagValue}_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress.value },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.inversePrimary,
                    trackColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.14f)
                )
            }
        }
    }
}

// ============================================================================
// RULE 12 — HOLD TO CONFIRM (DESTRUCTIVE ACTION SAFETY)
// ============================================================================
@Composable
fun HoldToConfirmButton(
    label: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    holdingLabel: String = "Keep holding...",
    holdDurationMs: Long = AppMotion.HOLD_TO_CONFIRM_MS,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.error,
    contentColor: Color = MaterialTheme.colorScheme.onError,
    fillColor: Color = Color.Unspecified
) {
    val reducedMotion = rememberIsReducedMotion()
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    val latestOnConfirm by rememberUpdatedState(onConfirm)
    val resolvedFill = if (fillColor != Color.Unspecified) fillColor else contentColor.copy(alpha = 0.24f)

    Surface(
        shape = RoundedCornerShape(AppRadius.md),
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
        contentColor = contentColor,
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(AppRadius.md))
            .semantics {
                role = Role.Button
                onClick(label = label) {
                    if (enabled) {
                        AppHaptics.warning(view, haptic)
                        latestOnConfirm()
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(enabled, holdDurationMs, reducedMotion) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isHolding = true
                    var completed = false
                    val fillJob = scope.launch {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = if (reducedMotion) 250 else holdDurationMs.toInt(),
                                easing = LinearEasing
                            )
                        )
                        completed = true
                        isHolding = false
                        AppHaptics.warning(view, haptic)
                        latestOnConfirm()
                    }
                    waitForUpOrCancellation()
                    if (!completed) {
                        fillJob.cancel()
                        isHolding = false
                        scope.launch {
                            progress.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = if (reducedMotion) 0 else 200, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            contentAlignment = Alignment.Center
        ) {
            if (progress.value > 0.001f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                        .matchParentSize()
                        .background(resolvedFill)
                )
            }
            Text(
                text = if (isHolding) holdingLabel else label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md)
            )
        }
    }
}

// ============================================================================
// RULE 15 — SKELETON HANDOFF (CROSSFADE + SUBTLE 8DP LIFT)
// ============================================================================
@Composable
fun SkeletonHandoff(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberIsReducedMotion()
    AnimatedContent(
        targetState = isLoading,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else if (!targetState) {
                // Loading -> content: smooth crossfade with subtle 8dp lift
                (fadeIn(tween(AppMotion.SKELETON_HANDOFF_MS, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(AppMotion.SKELETON_HANDOFF_MS, easing = FastOutSlowInEasing)) { 8 }) togetherWith
                    fadeOut(tween(150, easing = FastOutSlowInEasing))
            } else {
                fadeIn(tween(160, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(140, easing = FastOutSlowInEasing))
            }
        },
        label = "skeleton_handoff",
        modifier = modifier
    ) { loading ->
        if (loading) skeleton() else content()
    }
}

// ============================================================================
// RULE 16 — MORPHING PROGRESS BUTTON (IDLE -> LOADING -> SUCCESS)
// ============================================================================
enum class ButtonMorphState {
    IDLE,
    LOADING,
    SUCCESS
}

@Composable
fun MorphingProgressButton(
    state: ButtonMorphState,
    idleLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    loadingLabel: String = "Working...",
    successLabel: String = "Done",
    idleIcon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    successContainerColor: Color = MaterialTheme.colorScheme.secondary,
    successContentColor: Color = MaterialTheme.colorScheme.onSecondary
) {
    val reducedMotion = rememberIsReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val targetBg = if (state == ButtonMorphState.SUCCESS) successContainerColor else containerColor
    val targetFg = if (state == ButtonMorphState.SUCCESS) successContentColor else contentColor
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "morph_btn_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = targetFg,
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "morph_btn_fg"
    )
    val isClickable = enabled && state == ButtonMorphState.IDLE

    Button(
        onClick = { if (isClickable) onClick() },
        enabled = enabled || state == ButtonMorphState.LOADING || state == ButtonMorphState.SUCCESS,
        interactionSource = interaction,
        shape = RoundedCornerShape(AppRadius.md),
        colors = ButtonDefaults.buttonColors(
            containerColor = bgColor,
            contentColor = fgColor,
            disabledContainerColor = bgColor.copy(alpha = 0.45f),
            disabledContentColor = fgColor.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .animateContentSize(
                animationSpec = if (reducedMotion) tween(0) else spring(
                    dampingRatio = 0.76f,
                    stiffness = Spring.StiffnessMedium
                )
            )
            .tactilePress(interaction, enabled = isClickable)
    ) {
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(140, easing = FastOutSlowInEasing))
                }
            },
            label = "morph_btn_content"
        ) { current ->
            when (current) {
                ButtonMorphState.IDLE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (idleIcon != null) {
                            Icon(
                                imageVector = idleIcon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(AppSpacing.sm))
                        }
                        Text(idleLabel, fontWeight = FontWeight.SemiBold)
                    }
                }
                ButtonMorphState.LOADING -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(loadingLabel, fontWeight = FontWeight.SemiBold)
                        LinearProgressIndicator(
                            modifier = Modifier
                                .width(120.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(AppRadius.pill)),
                            color = fgColor,
                            trackColor = fgColor.copy(alpha = 0.25f)
                        )
                    }
                }
                ButtonMorphState.SUCCESS -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SuccessPulseIcon(
                            contentDescription = successLabel,
                            tint = fgColor,
                            trigger = 1,
                            size = 18.dp
                        )
                        Spacer(Modifier.width(AppSpacing.sm))
                        Text(successLabel, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
