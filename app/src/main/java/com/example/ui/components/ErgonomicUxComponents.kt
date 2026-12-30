package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalView
import com.example.ui.theme.AppHaptics
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.SheetSpringContent
import com.example.ui.theme.rememberIsReducedMotion
import com.example.ui.theme.tabular
import com.example.ui.theme.tactilePress
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Keyboard options advancing focus to the next field.
 */
fun nextFieldKeyboardOptions(
    keyboardType: KeyboardType = KeyboardType.Text
): KeyboardOptions = KeyboardOptions(
    keyboardType = keyboardType,
    imeAction = ImeAction.Next
)

/**
 * Keyboard options dismissing input on the final field.
 */
fun doneFieldKeyboardOptions(
    keyboardType: KeyboardType = KeyboardType.Text
): KeyboardOptions = KeyboardOptions(
    keyboardType = keyboardType,
    imeAction = ImeAction.Done
)

/**
 * Keyboard actions that move focus to the next input field.
 */
fun nextFieldKeyboardActions(focusManager: FocusManager): KeyboardActions = KeyboardActions(
    onNext = { focusManager.moveFocus(FocusDirection.Down) }
)

/**
 * Keyboard actions that dismiss the keyboard (or run an optional submit callback).
 */
fun doneFieldKeyboardActions(
    focusManager: FocusManager,
    onDone: (() -> Unit)? = null
): KeyboardActions = KeyboardActions(
    onDone = {
        focusManager.clearFocus()
        onDone?.invoke()
    }
)

/**
 * Wraps a secondary screen so dragging right anywhere along the left edge navigates back.
 */
@Composable
fun LeftEdgeBackSwipeBox(
    enabled: Boolean = true,
    edgeWidth: Dp = 28.dp,
    triggerDistance: Dp = 84.dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val triggerPx = with(density) { triggerDistance.toPx() }
    var dragDistancePx by remember { mutableFloatStateOf(0f) }
    var hapticFired by remember { mutableFloatStateOf(0f) }
    val indicatorProgress by animateFloatAsState(
        targetValue = (dragDistancePx / triggerPx).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "edge_back_progress"
    )

    Box(modifier = modifier.fillMaxSize()) {
        content()

        if (enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(edgeWidth)
                    .pointerInput(enabled, triggerPx) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragDistancePx = 0f
                                hapticFired = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val next = (dragDistancePx + dragAmount).coerceAtLeast(0f)
                                dragDistancePx = next
                                if (next >= triggerPx && hapticFired == 0f) {
                                    hapticFired = 1f
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragCancel = {
                                dragDistancePx = 0f
                                hapticFired = 0f
                            },
                            onDragEnd = {
                                val shouldGoBack = dragDistancePx >= triggerPx
                                dragDistancePx = 0f
                                hapticFired = 0f
                                if (shouldGoBack) {
                                    onBack()
                                }
                            }
                        )
                    }
            )
        }

        if (indicatorProgress > 0.04f) {
            val offsetX = (-24f + 40f * indicatorProgress) * density.density
            Surface(
                shape = CircleShape,
                color = if (indicatorProgress >= 1f) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(offsetX.roundToInt(), 0) }
                    .alpha(indicatorProgress.coerceIn(0.25f, 1f))
                    .size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Swipe right to go back",
                        tint = if (indicatorProgress >= 1f) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Adds swipe-down-to-dismiss behavior for full-screen overlays (e.g., previews).
 */
@Composable
fun SwipeDownToDismissContainer(
    enabled: Boolean = true,
    dismissDistance: Dp = 120.dp,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val dismissPx = with(density) { dismissDistance.toPx() }
    var dragY by remember { mutableFloatStateOf(0f) }
    val animatedY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swipe_dismiss_y"
    )

    Box(
        modifier = modifier
            .offset { IntOffset(0, animatedY.roundToInt().coerceAtLeast(0)) }
            .pointerInput(enabled, dismissPx) {
                if (!enabled) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        val next = (dragY + dragAmount).coerceAtLeast(0f)
                        dragY = next
                    },
                    onDragCancel = { dragY = 0f },
                    onDragEnd = {
                        val shouldDismiss = dragY >= dismissPx
                        dragY = 0f
                        if (shouldDismiss) onDismiss()
                    }
                )
            }
    ) {
        content()
    }
}

/**
 * Animated pill button near the bottom that smoothly scrolls a LazyColumn back to item 0.
 */
@Composable
fun BackToTopButton(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    showAfterIndex: Int = 2,
    testTagValue: String = "back_to_top_button"
) {
    val scope = rememberCoroutineScope()
    val showButton by remember(listState, showAfterIndex) {
        derivedStateOf {
            listState.firstVisibleItemIndex >= showAfterIndex ||
                (listState.firstVisibleItemIndex >= 1 && listState.firstVisibleItemScrollOffset > 300)
        }
    }

    AnimatedVisibility(
        visible = showButton,
        enter = fadeIn() + scaleIn(initialScale = 0.85f) + slideInVertically { it / 2 },
        exit = fadeOut() + scaleOut(targetScale = 0.85f) + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        val topView = LocalView.current
        val topHaptic = LocalHapticFeedback.current
        val topInteraction = remember { MutableInteractionSource() }
        Surface(
            onClick = {
                AppHaptics.tick(topView, topHaptic)
                scope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            interactionSource = topInteraction,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shadowElevation = 4.dp,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .tactilePress(topInteraction)
                .testTag(testTagValue)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Back to top",
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Top",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Thumb-zone bottom search dock with optional trailing Filter button.
 * Keeps search within easy one-handed reach and rides above the keyboard via `imePadding()`.
 */
@Composable
fun ThumbZoneSearchDock(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    searchInputTestTag: String,
    clearButtonTestTag: String? = null,
    modifier: Modifier = Modifier,
    focusManager: FocusManager? = null,
    activeFilterCount: Int = 0,
    onOpenFilters: (() -> Unit)? = null,
    filterButtonTestTag: String = "open_filters_button",
    filterContentDescription: String = "Open filters"
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = if (clearButtonTestTag != null) {
                                Modifier.testTag(clearButtonTestTag)
                            } else {
                                Modifier
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = { focusManager?.clearFocus() }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag(searchInputTestTag)
            )

            if (onOpenFilters != null) {
                val filterView = LocalView.current
                val filterHaptic = LocalHapticFeedback.current
                val filterInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        AppHaptics.tick(filterView, filterHaptic)
                        onOpenFilters()
                    },
                    interactionSource = filterInteraction,
                    shape = RoundedCornerShape(AppRadius.md),
                    color = if (activeFilterCount > 0) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (activeFilterCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .tactilePress(filterInteraction)
                        .testTag(filterButtonTestTag)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = filterContentDescription,
                            tint = if (activeFilterCount > 0) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        if (activeFilterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeFilterCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Expandable search control (Rule 17): starts as a compact 48dp icon button and
 * unrolls smoothly into a full RoundedCornerShape(12.dp) input field, sliding siblings aside.
 */
@Composable
fun ExpandableSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search...",
    searchInputTestTag: String = "expandable_search_input",
    toggleButtonTestTag: String = "expandable_search_toggle",
    clearButtonTestTag: String = "expandable_search_clear",
    focusManager: FocusManager? = null
) {
    val reducedMotion = rememberIsReducedMotion()
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(expanded) {
        if (expanded) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier.animateContentSize(
            animationSpec = if (reducedMotion) tween(0) else spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMedium
            )
        )
    ) {
        if (!expanded) {
            val interaction = remember { MutableInteractionSource() }
            Surface(
                onClick = {
                    AppHaptics.tick(view, haptic)
                    onExpandedChange(true)
                },
                interactionSource = interaction,
                shape = RoundedCornerShape(AppRadius.md),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(48.dp)
                    .tactilePress(interaction)
                    .testTag(toggleButtonTestTag)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Open search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            AppHaptics.tick(view, haptic)
                            if (query.isNotBlank()) {
                                onQueryChange("")
                            } else {
                                focusManager?.clearFocus()
                                onExpandedChange(false)
                            }
                        },
                        modifier = Modifier.testTag(clearButtonTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (query.isNotBlank()) "Clear search" else "Close search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = { focusManager?.clearFocus() }
                ),
                shape = RoundedCornerShape(AppRadius.md),
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag(searchInputTestTag)
            )
        }
    }
}

/**
 * Selectable full-row item for bottom-sheet filters, sort pickers, and option menus.
 */
@Composable
fun SelectableOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTagValue: String? = null
) {
    val rowView = LocalView.current
    val rowHaptic = LocalHapticFeedback.current
    val rowInteraction = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            AppHaptics.tick(rowView, rowHaptic)
            onClick()
        },
        interactionSource = rowInteraction,
        shape = RoundedCornerShape(AppRadius.md),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .tactilePress(rowInteraction, pressedScale = 0.985f)
            .let { if (testTagValue != null) it.testTag(testTagValue) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Full-row tappable wrapper so users can tap anywhere on the row instead of just a small text/control.
 */
@Composable
fun TappableRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = role, onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        content()
    }
}

/**
 * Reusable Material 3 bottom sheet for filters and sort options with drag-to-dismiss.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterOptionsBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    resetLabel: String = "Reset",
    testTagValue: String = "filter_options_bottom_sheet",
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetView = LocalView.current
    val sheetHaptic = LocalHapticFeedback.current
    val doneInteraction = remember { MutableInteractionSource() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = AppRadius.xl, topEnd = AppRadius.xl),
        modifier = modifier.testTag(testTagValue)
    ) {
        SheetSpringContent {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.sheetHorizontal, vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (onReset != null) {
                    TextButton(
                        onClick = {
                            AppHaptics.tick(sheetView, sheetHaptic)
                            onReset()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${testTagValue}_reset_button")
                    ) {
                        Text(resetLabel)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                content = content
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md)
            ) {
                Button(
                    onClick = {
                        AppHaptics.success(sheetView, sheetHaptic)
                        onDismiss()
                    },
                    interactionSource = doneInteraction,
                    shape = RoundedCornerShape(AppRadius.md),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .tactilePress(doneInteraction)
                        .testTag("${testTagValue}_done_button")
                ) {
                    Text("Apply & Close", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(AppSpacing.xs))
        }
        }
    }
}
