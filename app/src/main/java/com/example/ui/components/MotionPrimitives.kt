package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.AppHaptics
import com.example.ui.theme.AppMotion
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.rememberIsReducedMotion
import com.example.ui.theme.tabular
import com.example.ui.theme.tactilePress
import com.example.util.PdfAndWhatsAppHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// 1. TABS WITH A HIGHLIGHT THAT GLIDES
data class GlidingTabItem(
    val key: String,
    val label: String,
    val testTag: String? = null
)

@Composable
fun GlidingSegmentedTabs(
    items: List<GlidingTabItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
) {
    if (items.isEmpty()) return
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberIsReducedMotion()
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    var previousIndex by remember { mutableIntStateOf(selectedIndex) }
    val movingRight = selectedIndex >= previousIndex
    LaunchedEffect(selectedIndex) {
        previousIndex = selectedIndex
    }

    Surface(
        shape = RoundedCornerShape(AppRadius.md),
        color = containerColor,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.xs)
        ) {
            val tabCount = items.size
            val gap = AppSpacing.xs
            val segmentWidth = ((maxWidth - gap * (tabCount - 1)) / tabCount).coerceAtLeast(0.dp)
            val targetLeft = (segmentWidth + gap) * selectedIndex
            val targetRight = targetLeft + segmentWidth
            val animatedLeft by animateDpAsState(
                targetValue = targetLeft,
                animationSpec = when {
                    reducedMotion -> tween(0)
                    movingRight -> AppMotion.pillTrailingSpring()
                    else -> AppMotion.pillLeadingSpring()
                },
                label = "gliding_tab_left"
            )
            val animatedRight by animateDpAsState(
                targetValue = targetRight,
                animationSpec = when {
                    reducedMotion -> tween(0)
                    movingRight -> AppMotion.pillLeadingSpring()
                    else -> AppMotion.pillTrailingSpring()
                },
                label = "gliding_tab_right"
            )
            val pillWidth = (animatedRight - animatedLeft).coerceAtLeast(segmentWidth * 0.5f)

            // Elastic sliding highlight pill (leading edge rushes ahead, trailing catches up)
            Surface(
                shape = RoundedCornerShape(AppRadius.sm),
                color = indicatorColor,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .offset(x = animatedLeft)
                    .width(pillWidth)
                    .height(48.dp)
            ) {}

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isSelected = item.key == selectedKey
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
                        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
                        label = "gliding_tab_text_color"
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(AppRadius.sm))
                            .tactilePress(interaction, pressedScale = 0.96f)
                            .semantics { selected = isSelected }
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) AppHaptics.tick(view, haptic)
                                    onSelect(item.key)
                                }
                            )
                            .let { if (item.testTag != null) it.testTag(item.testTag) else it }
                            .padding(horizontal = AppSpacing.sm)
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// 2. NUMBERS THAT ROLL UP, NOT JUMP
@Composable
fun RollingCurrencyText(
    amount: Double,
    currencySymbol: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    durationMs: Int = 520
) {
    val reducedMotion = rememberIsReducedMotion()
    val animatedAmount by animateFloatAsState(
        targetValue = amount.toFloat(),
        animationSpec = if (reducedMotion) tween(0) else tween(
            durationMillis = durationMs,
            easing = FastOutSlowInEasing
        ),
        label = "rolling_currency"
    )
    Text(
        text = PdfAndWhatsAppHelper.formatCurrency(
            if (reducedMotion) amount else animatedAmount.toDouble(),
            currencySymbol
        ),
        style = style.tabular(),
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun RollingIntText(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = ""
) {
    val reducedMotion = rememberIsReducedMotion()
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                val upward = targetState >= initialState
                (slideInVertically(animationSpec = tween(220)) { h -> if (upward) h / 2 else -h / 2 } + fadeIn(tween(180))) togetherWith
                    (slideOutVertically(animationSpec = tween(220)) { h -> if (upward) -h / 2 else h / 2 } + fadeOut(tween(160)))
            }
        },
        label = "rolling_int",
        modifier = modifier
    ) { count ->
        Text(
            text = "$prefix$count$suffix",
            style = style.tabular(),
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

// 3. LIKE / FAVORITE BUTTON WITH LIQUID FILL, SQUASH & STRETCH, AND HEART BURST
@Composable
fun HeartBurstIconButton(
    isActive: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    contentDescription: String,
    activeTint: Color,
    inactiveTint: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    burstColor: Color = activeTint,
    iconSize: Dp = 22.dp
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberIsReducedMotion()
    var burstTrigger by remember { mutableIntStateOf(0) }
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    val liquidFill = remember { Animatable(if (isActive) 1f else 0f) }
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(isActive, reducedMotion) {
        if (reducedMotion) {
            liquidFill.snapTo(if (isActive) 1f else 0f)
        } else if (isActive) {
            liquidFill.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        } else {
            liquidFill.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(burstTrigger) {
        if (burstTrigger == 0 || reducedMotion) return@LaunchedEffect
        // Anisotropic squash anticipation -> vertical stretch pop -> settle round
        launch {
            scaleXAnim.animateTo(1.24f, tween(AppMotion.ANTICIPATION_MS, easing = FastOutSlowInEasing))
            scaleXAnim.animateTo(0.86f, tween(85, easing = FastOutSlowInEasing))
            scaleXAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMedium)
            )
        }
        launch {
            scaleYAnim.animateTo(0.78f, tween(AppMotion.ANTICIPATION_MS, easing = FastOutSlowInEasing))
            scaleYAnim.animateTo(1.22f, tween(85, easing = FastOutSlowInEasing))
            scaleYAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMedium)
            )
        }
        burstProgress.snapTo(0f)
        burstProgress.animateTo(1f, animationSpec = tween(520, easing = FastOutSlowInEasing))
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        if (!reducedMotion && burstProgress.value > 0f && burstProgress.value < 1f) {
            Canvas(modifier = Modifier.size(56.dp)) {
                val p = burstProgress.value
                val alpha = (1f - p).coerceIn(0f, 1f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension * 0.46f
                val particleCount = 6
                for (i in 0 until particleCount) {
                    val angle = ((i * (360f / particleCount)) - 90f) * (PI / 180.0)
                    val dist = maxRadius * (0.35f + 0.65f * p)
                    val px = center.x + (cos(angle) * dist).toFloat()
                    val py = center.y + (sin(angle) * dist).toFloat() - (6.dp.toPx() * p)
                    val r = (3.8.dp.toPx() * (1f - p * 0.55f)).coerceAtLeast(1f)
                    if (i % 2 == 0) {
                        val heartPath = Path().apply {
                            moveTo(px, py + r * 0.7f)
                            cubicTo(px - r * 1.4f, py - r * 0.2f, px - r * 0.7f, py - r * 1.2f, px, py - r * 0.35f)
                            cubicTo(px + r * 0.7f, py - r * 1.2f, px + r * 1.4f, py - r * 0.2f, px, py + r * 0.7f)
                            close()
                        }
                        drawPath(heartPath, color = burstColor.copy(alpha = alpha))
                    } else {
                        drawCircle(
                            color = burstColor.copy(alpha = alpha * 0.85f),
                            radius = r * 0.75f,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = {
                val turningOn = !isActive
                if (turningOn) {
                    burstTrigger += 1
                    AppHaptics.success(view, haptic)
                } else {
                    AppHaptics.tick(view, haptic)
                }
                onToggle()
            }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = scaleXAnim.value
                        scaleY = scaleYAnim.value
                    }
            ) {
                Icon(
                    imageVector = inactiveIcon,
                    contentDescription = if (isActive) null else contentDescription,
                    tint = inactiveTint,
                    modifier = Modifier.size(iconSize)
                )
                if (liquidFill.value > 0.01f) {
                    Icon(
                        imageVector = activeIcon,
                        contentDescription = if (isActive) contentDescription else null,
                        tint = activeTint,
                        modifier = Modifier
                            .size(iconSize)
                            .drawWithContent {
                                val topClip = size.height * (1f - liquidFill.value.coerceIn(0f, 1f))
                                clipRect(top = topClip) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                    )
                }
            }
        }
    }
}

// 5. CARDS THAT TILT WHEN YOU MOVE THEM
fun Modifier.tiltOnTouch(
    maxTiltDegrees: Float = 5.5f
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    var targetRotX by remember { mutableFloatStateOf(0f) }
    var targetRotY by remember { mutableFloatStateOf(0f) }
    val rotX by animateFloatAsState(
        targetValue = if (reducedMotion) 0f else targetRotX,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "card_tilt_x"
    )
    val rotY by animateFloatAsState(
        targetValue = if (reducedMotion) 0f else targetRotY,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "card_tilt_y"
    )

    this
        .pointerInput(reducedMotion, maxTiltDegrees) {
            if (reducedMotion) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                fun updateTilt(pos: Offset) {
                    val nx = ((pos.x / size.width.coerceAtLeast(1)) - 0.5f) * 2f
                    val ny = ((pos.y / size.height.coerceAtLeast(1)) - 0.5f) * 2f
                    targetRotY = (nx.coerceIn(-1f, 1f)) * maxTiltDegrees
                    targetRotX = (-ny.coerceIn(-1f, 1f)) * maxTiltDegrees
                }
                updateTilt(down.position)
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change != null && change.pressed) {
                        updateTilt(change.position)
                    } else {
                        break
                    }
                } while (true)
                targetRotX = 0f
                targetRotY = 0f
            }
        }
        .graphicsLayer {
            rotationX = rotX
            rotationY = rotY
            cameraDistance = 14f * density
        }
}

// 10. A GLOW THAT FOLLOWS YOUR FINGER
fun Modifier.touchFollowGlow(
    glowColor: Color,
    radius: Dp = 150.dp
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    var touchPos by remember { mutableStateOf(Offset.Unspecified) }
    var isTouching by remember { mutableStateOf(false) }
    val glowAlpha by animateFloatAsState(
        targetValue = if (isTouching && !reducedMotion) 0.24f else 0f,
        animationSpec = tween(durationMillis = if (isTouching) 120 else 360),
        label = "finger_glow_alpha"
    )

    this
        .pointerInput(reducedMotion) {
            if (reducedMotion) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touchPos = down.position
                isTouching = true
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change != null && change.pressed) {
                        touchPos = change.position
                    } else {
                        break
                    }
                } while (true)
                isTouching = false
            }
        }
        .drawWithContent {
            drawContent()
            if (glowAlpha > 0.01f && touchPos != Offset.Unspecified) {
                val rPx = radius.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = glowAlpha), Color.Transparent),
                        center = touchPos,
                        radius = rPx
                    ),
                    radius = rPx,
                    center = touchPos
                )
            }
        }
}

// 6. SCREENS THAT OPEN FROM THE CARD YOU TAP (WITH SUBTLE ANTICIPATION WINDUP)
@Composable
fun CardExpandReveal(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberIsReducedMotion()
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        // Subtle windup dip before springing open
        progress.snapTo(-0.08f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = AppMotion.sheetSpring()
        )
    }
    val p = progress.value
    Box(
        modifier = modifier.graphicsLayer {
            val s = (0.92f + 0.08f * p).coerceIn(0.88f, 1.04f)
            scaleX = s
            scaleY = s
            alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f)
            translationY = (1f - p) * 28f * density
        },
        content = content
    )
}

// 7. ALERTS THAT GROW FROM A SMALL PILL
@Composable
fun PillExpandAlert(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberIsReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            scaleIn(
                initialScale = 0.55f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
            ) + fadeIn(tween(150))
        },
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            scaleOut(targetScale = 0.65f, animationSpec = tween(160)) + fadeOut(tween(140))
        },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
            )
        ) {
            content()
        }
    }
}

// 8. LISTS THAT BOUNCE AT THE END
fun Modifier.elasticEndBounce(
    maxBounce: Dp = 26.dp
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    if (reducedMotion) return@composed this
    val scope = rememberCoroutineScope()
    val maxPx = with(LocalDensity.current) { maxBounce.toPx() }
    val bounceOffset = remember { Animatable(0f) }

    val connection = remember(maxPx, scope) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    val damped = (bounceOffset.value + available.y * 0.28f).coerceIn(-maxPx, maxPx)
                    scope.launch { bounceOffset.snapTo(damped) }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (bounceOffset.value != 0f) {
                    bounceOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.56f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer { translationY = bounceOffset.value }
}

// 9. TEXT THAT FADES IN WORD BY WORD
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordByWordFadeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    wordDelayMs: Long = 55L,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start
) {
    val reducedMotion = rememberIsReducedMotion()
    val words = remember(text) { text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    var revealedCount by remember(text, reducedMotion) {
        mutableIntStateOf(if (reducedMotion) words.size else 0)
    }

    LaunchedEffect(text, reducedMotion) {
        if (reducedMotion) {
            revealedCount = words.size
            return@LaunchedEffect
        }
        revealedCount = 0
        for (i in 1..words.size) {
            revealedCount = i
            delay(wordDelayMs)
        }
    }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        words.forEachIndexed { index, word ->
            val visible = index < revealedCount
            val alpha by animateFloatAsState(
                targetValue = if (visible) 1f else 0f,
                animationSpec = tween(durationMillis = if (reducedMotion) 0 else 260),
                label = "word_alpha_$index"
            )
            val riseY by animateFloatAsState(
                targetValue = if (visible) 0f else 8f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                label = "word_rise_$index"
            )
            Text(
                text = if (index < words.lastIndex) "$word " else word,
                style = style,
                color = color,
                modifier = Modifier.graphicsLayer {
                    this.alpha = alpha
                    translationY = riseY * density
                }
            )
        }
    }
}

// ============================================================================
// 11. RULE 1 — EXAGGERATION: DAMPED HORIZONTAL SHAKE ON ERROR
// ============================================================================
fun Modifier.shakeOnError(
    trigger: Int,
    amplitude: Dp = 8.dp
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val offset = remember { Animatable(0f) }

    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        AppHaptics.warning(view, haptic)
        if (reducedMotion) return@LaunchedEffect
        offset.snapTo(0f)
        offset.animateTo(1f, tween(40, easing = FastOutSlowInEasing))
        offset.animateTo(-0.85f, tween(55, easing = FastOutSlowInEasing))
        offset.animateTo(0.55f, tween(55, easing = FastOutSlowInEasing))
        offset.animateTo(-0.28f, tween(50, easing = FastOutSlowInEasing))
        offset.animateTo(0f, tween(60, easing = FastOutSlowInEasing))
    }

    graphicsLayer {
        translationX = offset.value * amplitude.toPx()
    }
}

// ============================================================================
// 12. RULE 2 — ORIGIN-AWARE DROPDOWN MENU (GROWS FROM ANCHOR CORNER)
// ============================================================================
@Composable
fun OriginAwareDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    transformOrigin: TransformOrigin = TransformOrigin(1f, 0f),
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = RoundedCornerShape(12.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shadowElevation: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = rememberIsReducedMotion()
    val density = LocalDensity.current
    val expandedState = remember { MutableTransitionState(false) }
    expandedState.targetState = expanded

    if (expandedState.currentState || expandedState.targetState) {
        val transition = updateTransition(expandedState, label = "origin_aware_menu")
        val scale by transition.animateFloat(
            transitionSpec = {
                if (reducedMotion) tween(0)
                else if (false isTransitioningTo true) spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessHigh)
                else tween(120, easing = FastOutSlowInEasing)
            },
            label = "origin_menu_scale"
        ) { shown -> if (shown) 1f else 0.78f }
        val alpha by transition.animateFloat(
            transitionSpec = {
                if (reducedMotion) tween(0)
                else if (false isTransitioningTo true) tween(140, easing = FastOutSlowInEasing)
                else tween(110, easing = FastOutSlowInEasing)
            },
            label = "origin_menu_alpha"
        ) { shown -> if (shown) 1f else 0f }

        val intOffset = with(density) {
            IntOffset(offset.x.roundToPx(), offset.y.roundToPx())
        }
        val alignment = if (transformOrigin.pivotFractionX >= 0.5f) {
            Alignment.TopEnd
        } else {
            Alignment.TopStart
        }

        Popup(
            alignment = alignment,
            offset = intOffset,
            onDismissRequest = onDismissRequest,
            properties = properties
        ) {
            Surface(
                shape = shape,
                color = containerColor,
                border = border,
                shadowElevation = shadowElevation,
                modifier = modifier
                    .width(IntrinsicSize.Max)
                    .widthIn(min = 160.dp)
                    .graphicsLayer {
                        this.transformOrigin = transformOrigin
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 4.dp),
                    content = content
                )
            }
        }
    }
}

// ============================================================================
// 13. RULE 3 — STAGGERED LIST ENTRANCE (CAPPED & FREQUENCY-AWARE)
// ============================================================================
fun Modifier.staggeredListItem(
    index: Int,
    maxAnimated: Int = AppMotion.STAGGER_MAX_ITEMS,
    stepMs: Int = AppMotion.STAGGER_STEP_MS,
    playAnimation: Boolean = true
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    val shouldAnimate = playAnimation && !reducedMotion && index in 0 until maxAnimated
    var visible by remember(index, shouldAnimate) { mutableStateOf(!shouldAnimate) }

    LaunchedEffect(index, shouldAnimate) {
        if (!shouldAnimate) {
            visible = true
            return@LaunchedEffect
        }
        delay(index.toLong() * stepMs.toLong())
        visible = true
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (!shouldAnimate) tween(0) else tween(220, easing = FastOutSlowInEasing),
        label = "stagger_alpha_$index"
    )
    val riseDp by animateDpAsState(
        targetValue = if (visible) 0.dp else 14.dp,
        animationSpec = if (!shouldAnimate) tween(0) else spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "stagger_rise_$index"
    )

    graphicsLayer {
        this.alpha = alpha
        translationY = riseDp.toPx()
    }
}

// ============================================================================
// 14. RULE 5 — TOGGLE SWITCH WITH MID-SLIDE THUMB SQUASH
// ============================================================================
@Composable
fun SquashSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color = MaterialTheme.colorScheme.primary,
    uncheckedTrackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    checkedThumbColor: Color = MaterialTheme.colorScheme.onPrimary,
    uncheckedThumbColor: Color = MaterialTheme.colorScheme.outline
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberIsReducedMotion()
    val position by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.switchSpring(),
        label = "squash_switch_pos"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) checkedTrackColor else uncheckedTrackColor,
        animationSpec = tween(if (reducedMotion) 0 else 180),
        label = "squash_switch_track"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) checkedThumbColor else uncheckedThumbColor,
        animationSpec = tween(if (reducedMotion) 0 else 180),
        label = "squash_switch_thumb"
    )

    // Peaks at 1.0f mid-travel and settles back to 0f (round 1:1) at either end
    val travel = if (reducedMotion) 0f else (1f - abs(position * 2f - 1f)).coerceIn(0f, 1f)
    val thumbWidth = 22.dp + 8.dp * travel
    val thumbHeight = 22.dp - 2.dp * travel
    val maxOffset = 52.dp - thumbWidth - 10.dp // 5dp horizontal padding each side
    val thumbOffsetX = 5.dp + maxOffset * position.coerceIn(0f, 1f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .sizeIn(minWidth = 52.dp, minHeight = 48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { next ->
                    AppHaptics.tick(view, haptic)
                    onCheckedChange(next)
                }
            )
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .width(52.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(trackColor)
                .then(
                    if (!checked) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp)
                        )
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetX)
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

// ============================================================================
// 15. RULE 8 — ANTICIPATION WINDUP HELPER
// ============================================================================
@Composable
fun rememberAnticipationScale(
    trigger: Int,
    dipScale: Float = 0.94f,
    peakScale: Float = 1.04f
): Float {
    val reducedMotion = rememberIsReducedMotion()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(trigger, reducedMotion) {
        if (trigger <= 0 || reducedMotion) return@LaunchedEffect
        scale.animateTo(dipScale, tween(AppMotion.ANTICIPATION_MS, easing = FastOutSlowInEasing))
        scale.animateTo(peakScale, tween(90, easing = FastOutSlowInEasing))
        scale.animateTo(1f, AppMotion.anticipateSpring())
    }
    return scale.value
}

// ============================================================================
// 16. RULE 13 — MAGNETIC / PRESS-LEAN BUTTON
// ============================================================================
fun Modifier.magneticPress(
    maxShift: Dp = 3.dp,
    enabled: Boolean = true
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    val shiftX by animateFloatAsState(
        targetValue = if (enabled && !reducedMotion) targetX else 0f,
        animationSpec = AppMotion.magneticSpring(),
        label = "magnetic_shift_x"
    )
    val shiftY by animateFloatAsState(
        targetValue = if (enabled && !reducedMotion) targetY else 0f,
        animationSpec = AppMotion.magneticSpring(),
        label = "magnetic_shift_y"
    )

    this
        .pointerInput(enabled, reducedMotion, maxShift) {
            if (!enabled || reducedMotion) return@pointerInput
            val maxPx = maxShift.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                fun updateShift(pos: Offset) {
                    val nx = ((pos.x / size.width.coerceAtLeast(1)) - 0.5f) * 2f
                    val ny = ((pos.y / size.height.coerceAtLeast(1)) - 0.5f) * 2f
                    targetX = nx.coerceIn(-1f, 1f) * maxPx
                    targetY = ny.coerceIn(-1f, 1f) * maxPx
                }
                updateShift(down.position)
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change != null && change.pressed) {
                        updateShift(change.position)
                    } else {
                        break
                    }
                } while (true)
                targetX = 0f
                targetY = 0f
            }
        }
        .graphicsLayer {
            translationX = shiftX
            translationY = shiftY
        }
}

/**
 * Wrapper that leans toward the touch point while exposing a slightly larger parallax
 * offset (`1.5x`) for inner button labels or icons.
 */
@Composable
fun MagneticPressBox(
    modifier: Modifier = Modifier,
    maxShift: Dp = 3.dp,
    labelParallaxMultiplier: Float = 1.5f,
    enabled: Boolean = true,
    content: @Composable BoxScope.(labelOffset: IntOffset) -> Unit
) {
    val reducedMotion = rememberIsReducedMotion()
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    val shiftX by animateFloatAsState(
        targetValue = if (enabled && !reducedMotion) targetX else 0f,
        animationSpec = AppMotion.magneticSpring(),
        label = "magnetic_box_x"
    )
    val shiftY by animateFloatAsState(
        targetValue = if (enabled && !reducedMotion) targetY else 0f,
        animationSpec = AppMotion.magneticSpring(),
        label = "magnetic_box_y"
    )
    val innerOffset = IntOffset(
        x = (shiftX * (labelParallaxMultiplier - 1f)).roundToInt(),
        y = (shiftY * (labelParallaxMultiplier - 1f)).roundToInt()
    )

    Box(
        modifier = modifier
            .pointerInput(enabled, reducedMotion, maxShift) {
                if (!enabled || reducedMotion) return@pointerInput
                val maxPx = maxShift.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    fun updateShift(pos: Offset) {
                        val nx = ((pos.x / size.width.coerceAtLeast(1)) - 0.5f) * 2f
                        val ny = ((pos.y / size.height.coerceAtLeast(1)) - 0.5f) * 2f
                        targetX = nx.coerceIn(-1f, 1f) * maxPx
                        targetY = ny.coerceIn(-1f, 1f) * maxPx
                    }
                    updateShift(down.position)
                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            updateShift(change.position)
                        } else {
                            break
                        }
                    } while (true)
                    targetX = 0f
                    targetY = 0f
                }
            }
            .graphicsLayer {
                translationX = shiftX
                translationY = shiftY
            }
    ) {
        content(innerOffset)
    }
}

// ============================================================================
// 17. RULE 18 — VELOCITY TILT (PROPORTIONAL TO DRAG SPEED)
// ============================================================================
fun Modifier.velocityTilt(
    maxDegrees: Float = 8f,
    enabled: Boolean = true
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    var targetRotZ by remember { mutableFloatStateOf(0f) }
    var targetRotY by remember { mutableFloatStateOf(0f) }
    val rotZ by animateFloatAsState(
        targetValue = if (enabled && !reducedMotion) targetRotZ else 0f,
        animationSpec = AppMotion.tiltSpring(),
        label = "velocity_tilt_z"
    )
    val rotY by animateFloatAsState(
        targetValue = if (enabled && !reducedMotion) targetRotY else 0f,
        animationSpec = AppMotion.tiltSpring(),
        label = "velocity_tilt_y"
    )

    this
        .pointerInput(enabled, reducedMotion, maxDegrees) {
            if (!enabled || reducedMotion) return@pointerInput
            val tracker = VelocityTracker()
            awaitEachGesture {
                tracker.resetTracking()
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                tracker.addPosition(down.uptimeMillis, down.position)
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change != null && change.pressed) {
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val vel = tracker.calculateVelocity()
                        targetRotZ = ((vel.x / 1800f).coerceIn(-1f, 1f)) * maxDegrees
                        targetRotY = ((vel.x / 2200f).coerceIn(-1f, 1f)) * (maxDegrees * 0.65f)
                    } else {
                        break
                    }
                } while (true)
                targetRotZ = 0f
                targetRotY = 0f
            }
        }
        .graphicsLayer {
            rotationZ = rotZ
            rotationY = rotY
            cameraDistance = 14f * density
        }
}

// ============================================================================
// 18. RULE 19 — PULSE TO CONFIRM SUCCESS (RING + SCALE + HAPTIC)
// ============================================================================
fun Modifier.successPulse(
    trigger: Int,
    pulseColor: Color = Color.Unspecified
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val resolvedColor = if (pulseColor != Color.Unspecified) pulseColor else MaterialTheme.colorScheme.secondary
    val ringProgress = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(1f) }

    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        AppHaptics.success(view, haptic)
        if (reducedMotion) return@LaunchedEffect
        launch {
            scaleAnim.snapTo(1f)
            scaleAnim.animateTo(1.08f, tween(110, easing = FastOutSlowInEasing))
            scaleAnim.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
        }
        ringProgress.snapTo(0f)
        ringProgress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }

    this
        .drawBehind {
            val p = ringProgress.value
            if (!reducedMotion && p > 0f && p < 1f) {
                val baseRadius = size.minDimension * 0.45f
                val radius = baseRadius + (size.minDimension * 0.35f * p)
                drawCircle(
                    color = resolvedColor.copy(alpha = (1f - p) * 0.45f),
                    radius = radius,
                    style = Stroke(width = (3.dp.toPx() * (1f - p * 0.5f)).coerceAtLeast(1f))
                )
            }
        }
        .graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
        }
}

@Composable
fun SuccessPulseIcon(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.CheckCircle,
    tint: Color = MaterialTheme.colorScheme.primary,
    trigger: Int = 1,
    size: Dp = 24.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .successPulse(trigger = trigger, pulseColor = tint)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size)
        )
    }
}

// ============================================================================
// 19. RULE 21 — CROSSFADE ICONS WITH BLUR (API 31+ BLUR, SAFE FALLBACK < 31)
// ============================================================================
@Composable
fun BlurredIconCrossfade(
    targetIcon: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    durationMs: Int = 200
) {
    val reducedMotion = rememberIsReducedMotion()
    AnimatedContent(
        targetState = targetIcon,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                (fadeIn(tween(durationMs, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.78f, animationSpec = tween(durationMs, easing = FastOutSlowInEasing))) togetherWith
                    (fadeOut(tween(durationMs - 40, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.78f, animationSpec = tween(durationMs - 40, easing = FastOutSlowInEasing)))
            }
        },
        label = "blurred_icon_crossfade",
        modifier = modifier
    ) { icon ->
        val blurTarget = when {
            reducedMotion -> 0.dp
            transition.currentState == transition.targetState -> 0.dp
            icon == targetIcon -> 0.dp
            else -> 4.dp
        }
        val blurRadius by animateDpAsState(
            targetValue = blurTarget,
            animationSpec = tween(durationMs / 2, easing = FastOutSlowInEasing),
            label = "icon_morph_blur"
        )
        val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.dp) {
            Modifier.blur(blurRadius)
        } else {
            Modifier
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .then(blurModifier)
        )
    }
}

// ============================================================================
// 20. RULE 22 — WIPE / CLIP MASK REVEAL
// ============================================================================
enum class RevealDirection {
    START_TO_END,
    TOP_TO_BOTTOM
}

fun Modifier.clipReveal(
    visible: Boolean,
    direction: RevealDirection = RevealDirection.START_TO_END,
    durationMs: Int = 260
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(durationMs, easing = FastOutSlowInEasing),
        label = "clip_reveal_progress"
    )
    drawWithContent {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0.001f) return@drawWithContent
        if (p >= 0.999f) {
            drawContent()
        } else {
            when (direction) {
                RevealDirection.START_TO_END -> clipRect(right = size.width * p) {
                    this@drawWithContent.drawContent()
                }
                RevealDirection.TOP_TO_BOTTOM -> clipRect(bottom = size.height * p) {
                    this@drawWithContent.drawContent()
                }
            }
        }
    }
}

// ============================================================================
// 21. RULE 23 — STAGE THE FOCUS (DIM SIBLINGS WHEN EDITOR/CARD FOCUSES)
// ============================================================================
fun Modifier.stageFocus(
    isDimmed: Boolean,
    dimmedAlpha: Float = 0.42f,
    dimmedScale: Float = 0.985f
): Modifier = composed {
    val reducedMotion = rememberIsReducedMotion()
    val alpha by animateFloatAsState(
        targetValue = if (isDimmed) dimmedAlpha else 1f,
        animationSpec = if (reducedMotion) tween(0) else tween(200, easing = FastOutSlowInEasing),
        label = "stage_focus_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (isDimmed && !reducedMotion) dimmedScale else 1f,
        animationSpec = if (reducedMotion) tween(0) else tween(200, easing = FastOutSlowInEasing),
        label = "stage_focus_scale"
    )
    graphicsLayer {
        this.alpha = alpha
        scaleX = scale
        scaleY = scale
    }
}
