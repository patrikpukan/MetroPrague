package dev.pukan.metroprague.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.pukan.metroprague.R
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val DETENT_START_FRACTION = 0.28f
internal const val DETENT_ARM_FRACTION = 0.44f
internal const val DETENT_UNARM_FRACTION = 0.34f
internal const val DETENT_RESISTANCE = 0.20f
private const val FLICK_MIN_DRAG_FRACTION = 0.20f
private const val FLICK_DETENT_PAUSE_MS = 120L

internal fun calculateDetentOffset(
    rawDragPx: Float,
    widthPx: Float,
    isArmed: Boolean,
): Float {
    if (widthPx <= 0f || rawDragPx <= 0f) return 0f
    val clamped = rawDragPx.coerceIn(0f, widthPx)
    if (isArmed) return clamped
    val detentStart = widthPx * DETENT_START_FRACTION
    if (clamped <= detentStart) return clamped
    return detentStart + (clamped - detentStart) * DETENT_RESISTANCE
}

/**
 * How far the remove background has blended toward its full error color: 0 when the card rests,
 * rising with the card's visible travel, and 1 from the arming detent (where the haptic fires) on.
 */
internal fun calculateRevealProgress(
    visualOffsetPx: Float,
    widthPx: Float,
    isArmed: Boolean,
): Float {
    if (isArmed) return 1f
    if (widthPx <= 0f || visualOffsetPx <= 0f) return 0f
    val armVisualOffset = calculateDetentOffset(widthPx * DETENT_ARM_FRACTION, widthPx, isArmed = false)
    return (visualOffsetPx / armVisualOffset).coerceIn(0f, 1f)
}

private class SwipeDragMetrics {
    var cardWidthPx: Float = 0f
    var rawDragPx: Float = 0f
    var settleJob: Job? = null
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwipeToRemoveCard(
    onRemove: () -> Unit,
    removeActionLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val currentOnRemove by rememberUpdatedState(onRemove)
    val flingVelocityThresholdPx = remember(density) { with(density) { 1000.dp.toPx() } }

    val motionScheme = MaterialTheme.motionScheme
    val effectsSpec = motionScheme.defaultEffectsSpec<Color>()
    val fadeSpec = motionScheme.defaultEffectsSpec<Float>()
    val spatialFloatSpec = motionScheme.defaultSpatialSpec<Float>()
    val fastSpatialFloatSpec = motionScheme.fastSpatialSpec<Float>()
    val labelExpandSpec = motionScheme.fastSpatialSpec<IntSize>()

    val metrics = remember { SwipeDragMetrics() }
    var isArmed by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }

    val visualOffsetX = remember { Animatable(0f) }
    val popCorrection = remember { Animatable(0f) }
    val isSwiping by remember {
        derivedStateOf { (visualOffsetX.value + popCorrection.value) > 0.5f }
    }

    // Blends from the neutral surface to full red as the card travels, reaching red exactly at the
    // arming detent; read only in the draw phase so dragging does not recompose.
    val restingBackgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val removeBackgroundColor = MaterialTheme.colorScheme.errorContainer
    val iconBadgeColor = animateColorAsState(
        targetValue = if (isArmed) {
            MaterialTheme.colorScheme.error
        } else {
            Color.Transparent
        },
        animationSpec = effectsSpec,
        label = "swipeRemoveIconBadgeColor",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isArmed) {
            MaterialTheme.colorScheme.onError
        } else {
            MaterialTheme.colorScheme.onErrorContainer
        },
        animationSpec = effectsSpec,
        label = "swipeRemoveIconTint",
    )
    val labelColor = MaterialTheme.colorScheme.onErrorContainer
    val iconScale = animateFloatAsState(
        targetValue = if (isArmed) 1.12f else 0.90f,
        animationSpec = fastSpatialFloatSpec,
        label = "swipeRemoveIconScale",
    )

    val draggableState = rememberDraggableState { delta ->
        val cardWidthPx = metrics.cardWidthPx
        if (isDismissing || cardWidthPx <= 0f) return@rememberDraggableState

        val wasArmed = isArmed
        val previousVisual = calculateDetentOffset(metrics.rawDragPx, cardWidthPx, wasArmed)
        metrics.rawDragPx = (metrics.rawDragPx + delta).coerceIn(0f, cardWidthPx)

        val nowArmed = when {
            !wasArmed && metrics.rawDragPx >= cardWidthPx * DETENT_ARM_FRACTION -> true
            wasArmed && metrics.rawDragPx < cardWidthPx * DETENT_UNARM_FRACTION -> false
            else -> wasArmed
        }

        if (nowArmed != wasArmed) {
            isArmed = nowArmed
            haptic.performHapticFeedback(
                if (nowArmed) {
                    HapticFeedbackType.GestureThresholdActivate
                } else {
                    HapticFeedbackType.SegmentTick
                },
            )
        }

        val nextVisual = calculateDetentOffset(metrics.rawDragPx, cardWidthPx, nowArmed)
        scope.launch {
            visualOffsetX.snapTo(nextVisual)
        }
        if (nowArmed != wasArmed) {
            val jump = nextVisual - previousVisual
            scope.launch {
                popCorrection.snapTo(popCorrection.value - jump)
                popCorrection.animateTo(
                    targetValue = 0f,
                    animationSpec = fastSpatialFloatSpec,
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardDefaults.shape)
            .onSizeChanged { size -> metrics.cardWidthPx = size.width.toFloat() }
            .semantics(mergeDescendants = true) {
                customActions = listOf(
                    CustomAccessibilityAction(label = removeActionLabel) {
                        if (!isDismissing) {
                            isDismissing = true
                            currentOnRemove()
                        }
                        true
                    },
                )
            }
            .draggable(
                state = draggableState,
                orientation = Orientation.Horizontal,
                enabled = !isDismissing,
                onDragStarted = {
                    if (!isDismissing) {
                        metrics.settleJob?.cancel()
                        val current = (visualOffsetX.value + popCorrection.value).coerceAtLeast(0f)
                        metrics.rawDragPx = current
                        scope.launch {
                            popCorrection.snapTo(0f)
                            visualOffsetX.snapTo(current)
                        }
                    }
                },
                onDragStopped = { velocity ->
                    val cardWidthPx = metrics.cardWidthPx
                    if (isDismissing || cardWidthPx <= 0f) return@draggable
                    val fastFlickRight = !isArmed &&
                        velocity >= flingVelocityThresholdPx &&
                        metrics.rawDragPx >= cardWidthPx * FLICK_MIN_DRAG_FRACTION

                    when {
                        isArmed -> {
                            isDismissing = true
                            metrics.settleJob = scope.launch {
                                val current = (visualOffsetX.value + popCorrection.value).coerceAtLeast(0f)
                                popCorrection.snapTo(0f)
                                visualOffsetX.snapTo(current)
                                visualOffsetX.animateTo(
                                    targetValue = cardWidthPx,
                                    animationSpec = spatialFloatSpec,
                                )
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                currentOnRemove()
                            }
                        }
                        fastFlickRight -> {
                            isDismissing = true
                            isArmed = true
                            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            metrics.settleJob = scope.launch {
                                val current = (visualOffsetX.value + popCorrection.value).coerceAtLeast(0f)
                                popCorrection.snapTo(0f)
                                visualOffsetX.snapTo(current)
                                visualOffsetX.animateTo(
                                    targetValue = cardWidthPx * DETENT_ARM_FRACTION,
                                    animationSpec = fastSpatialFloatSpec,
                                )
                                delay(FLICK_DETENT_PAUSE_MS)
                                visualOffsetX.animateTo(
                                    targetValue = cardWidthPx,
                                    animationSpec = spatialFloatSpec,
                                )
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                currentOnRemove()
                            }
                        }
                        else -> {
                            metrics.rawDragPx = 0f
                            metrics.settleJob = scope.launch {
                                val current = (visualOffsetX.value + popCorrection.value).coerceAtLeast(0f)
                                popCorrection.snapTo(0f)
                                visualOffsetX.snapTo(current)
                                visualOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spatialFloatSpec,
                                )
                            }
                        }
                    }
                },
            ),
    ) {
        if (isSwiping) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val progress = calculateRevealProgress(
                            visualOffsetPx = visualOffsetX.value + popCorrection.value,
                            widthPx = size.width,
                            isArmed = isArmed,
                        )
                        drawRect(lerp(restingBackgroundColor, removeBackgroundColor, progress))
                    }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            val scale = iconScale.value
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .drawBehind { drawRect(iconBadgeColor.value) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = iconTint,
                    )
                }
                AnimatedVisibility(
                    visible = isArmed,
                    enter = fadeIn(fadeSpec) + expandHorizontally(labelExpandSpec),
                    exit = fadeOut(fadeSpec) + shrinkHorizontally(labelExpandSpec),
                ) {
                    Text(
                        text = stringResource(R.string.favorite_swipe_remove),
                        style = MaterialTheme.typography.labelLarge,
                        color = labelColor,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset {
                    IntOffset(
                        x = (visualOffsetX.value + popCorrection.value).coerceAtLeast(0f).roundToInt(),
                        y = 0,
                    )
                },
        ) {
            content()
        }
    }
}
