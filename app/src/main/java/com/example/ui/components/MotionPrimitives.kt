package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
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
import kotlin.math.cos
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
            val targetOffset = (segmentWidth + gap) * selectedIndex
            val animatedOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = if (reducedMotion) tween(0) else spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "gliding_tab_offset"
            )

            // Sliding highlight pill
            Surface(
                shape = RoundedCornerShape(AppRadius.sm),
                color = indicatorColor,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .offset(x = animatedOffset)
                    .width(segmentWidth)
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

// 3. LIKE / FAVORITE BUTTON THAT POPS WITH HEARTS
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
    val scale = remember { Animatable(1f) }
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(burstTrigger) {
        if (burstTrigger == 0 || reducedMotion) return@LaunchedEffect
        scale.snapTo(0.72f)
        launch {
            scale.animateTo(
                targetValue = 1.28f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh)
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
        burstProgress.snapTo(0f)
        burstProgress.animateTo(1f, animationSpec = tween(560, easing = FastOutSlowInEasing))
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
            Icon(
                imageVector = if (isActive) activeIcon else inactiveIcon,
                contentDescription = contentDescription,
                tint = if (isActive) activeTint else inactiveTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            )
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

// 6. SCREENS THAT OPEN FROM THE CARD YOU TAP
@Composable
fun CardExpandReveal(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberIsReducedMotion()
    var visible by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = AppMotion.sheetSpring(),
        label = "card_expand_reveal"
    )
    Box(
        modifier = modifier.graphicsLayer {
            val s = 0.90f + 0.10f * progress
            scaleX = s
            scaleY = s
            alpha = (0.35f + 0.65f * progress).coerceIn(0f, 1f)
            translationY = (1f - progress) * 32f * density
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
