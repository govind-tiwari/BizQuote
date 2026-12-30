package com.example.ui.theme

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single spacing scale based on a 4dp / 8dp rhythm for consistent visual cadence across BizQuote.
 */
object AppSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    val screenHorizontal: Dp = lg
    val cardPadding: Dp = lg
    val compactCardPadding: Dp = md
    val sectionGap: Dp = lg
    val itemGap: Dp = md
    val sheetHorizontal: Dp = 20.dp
    val sheetBottom: Dp = xl
}

/**
 * Single corner-radius scale matching Material 3 and BizQuoteShapes.
 */
object AppRadius {
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val pill: Dp = 999.dp
}

/**
 * Unified spring motion specs so presses, sheets, and reveals share one physical feel.
 */
object AppMotion {
    /** Doherty threshold ceiling for tactile responses and UI transitions. */
    const val DOHERTY_MAX_MS: Int = 300
    /** Per-item delay for sequential list entrances (capped by [STAGGER_MAX_ITEMS]). */
    const val STAGGER_STEP_MS: Int = 35
    /** Maximum number of visible list items that stagger on entrance. */
    const val STAGGER_MAX_ITEMS: Int = 8
    /** Brief anticipation windup duration before expansion/launch. */
    const val ANTICIPATION_MS: Int = 65
    /** Shimmer skeleton to live content crossfade duration. */
    const val SKELETON_HANDOFF_MS: Int = 220
    /** Press-and-hold duration for irreversible destructive actions. */
    const val HOLD_TO_CONFIRM_MS: Long = 1000L

    fun pressSpring() = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessHigh
    )

    fun sheetSpring() = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun contentSpring() = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Stiffer leading edge for elastic segmented tab pill glide. */
    fun pillLeadingSpring() = spring<Dp>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessHigh
    )

    /** Softer trailing edge that stretches and catches up during tab pill glide. */
    fun pillTrailingSpring() = spring<Dp>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Responsive spring for magnetic button lean return. */
    fun magneticSpring() = spring<Float>(
        dampingRatio = 0.60f,
        stiffness = Spring.StiffnessMedium
    )

    /** Spring return for drag-velocity tilt. */
    fun tiltSpring() = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Bouncy slide spring for toggle switches. */
    fun switchSpring() = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium
    )

    /** Crisp anticipation windup spring. */
    fun anticipateSpring() = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessHigh
    )
}

/**
 * Subtle tactile feedback helper respecting system haptics.
 */
object AppHaptics {
    /** Crisp confirmation pulse when an action succeeds (save, copy, apply, undo, create). */
    fun success(view: View?, fallback: HapticFeedback? = null) {
        val performed = runCatching {
            if (view != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            } else false
        }.getOrDefault(false)
        if (!performed) {
            runCatching { fallback?.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }
    }

    /** Ultra-light tick for switches, chips, filters, and quick taps. */
    fun tick(view: View?, fallback: HapticFeedback? = null) {
        val performed = runCatching {
            if (view != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            } else false
        }.getOrDefault(false)
        if (!performed) {
            runCatching { fallback?.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }
    }

    /** Soft double-buzz warning when a destructive action or validation error triggers. */
    fun warning(view: View?, fallback: HapticFeedback? = null) {
        val performed = runCatching {
            if (view != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                }
            } else false
        }.getOrDefault(false)
        if (!performed) {
            runCatching { fallback?.performHapticFeedback(HapticFeedbackType.LongPress) }
        }
    }
}

/**
 * Convenience composable returning a callback that triggers subtle success haptics.
 */
@Composable
fun rememberSuccessHaptic(): () -> Unit {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    return remember(view, haptic) {
        { AppHaptics.success(view, haptic) }
    }
}

/**
 * Convenience composable returning a callback that triggers an ultra-light selection tick.
 */
@Composable
fun rememberTickHaptic(): () -> Unit {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    return remember(view, haptic) {
        { AppHaptics.tick(view, haptic) }
    }
}

/**
 * True when the user enabled "Remove animations" in system Accessibility settings.
 */
@Composable
fun rememberIsReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Gives buttons, pills, and interactive cards immediate spring-scale feedback on press.
 * Pure GPU layer transform — zero layout thrash or jank.
 */
fun Modifier.tactilePress(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (enabled && isPressed && !reducedMotion) pressedScale else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = AppMotion.pressSpring(),
        label = "tactile_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Applies tabular numerals (`tnum`) using the current theme font so prices, KPIs,
 * totals, and counters never jitter horizontally while updating.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Wraps bottom-sheet body content so it springs smoothly into place when presented.
 */
@Composable
fun SheetSpringContent(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberIsReducedMotion()
    var appeared by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) appeared = true
    }
    val progress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = AppMotion.sheetSpring(),
        label = "sheet_spring_enter"
    )
    Box(
        modifier = modifier.graphicsLayer {
            alpha = 0.65f + (0.35f * progress).coerceIn(0f, 0.35f)
            translationY = (1f - progress) * 28f * density
            val scale = 0.985f + (0.015f * progress)
            scaleX = scale
            scaleY = scale
        },
        content = content
    )
}
