package com.Obenkyo.ui.motion

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Obenkyo.ui.theme.LocalHapticsEnabled
import com.Obenkyo.ui.theme.ObenkyoTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * True perspective 3D Y-axis card flip with mid-flip elevation lift.
 */
@Composable
fun FlipCard3D(
    isFlipped: Boolean,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    containerColor: Color = ObenkyoTheme.colors.surfaceCard,
    border: BorderStroke = BorderStroke(1.dp, ObenkyoTheme.colors.hairlineBorder),
    pressScale: Float = 0.975f,
    front: @Composable BoxScope.() -> Unit,
    back: @Composable BoxScope.() -> Unit
) {
    val motionEnabled = LocalMotionEnabled.current
    val density = LocalDensity.current.density

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = ObenkyoMotion.cardFlipSpec(),
        label = "flip_card_3d_rot"
    )
    val midLift = if (motionEnabled) {
        (2f + 10f * sin(rotation * PI / 180.0).toFloat()).dp
    } else {
        2.dp
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .bentoPressable(scaleOnPress = pressScale, onClick = onFlip),
        shape = shape,
        color = containerColor,
        border = border,
        shadowElevation = midLift
    ) {
        val showingBack = rotation > 90f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (showingBack) rotationY = 180f
                }
        ) {
            if (showingBack) back() else front()
        }
    }
}

/**
 * Magnetic sliding thumb segmented control with smooth label crossfade and haptics.
 */
@Composable
fun <T> SlidingSegmentedPill(
    items: List<T>,
    selected: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    useBrandOrangeThumb: Boolean = true
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    val count = items.size.coerceAtLeast(1)
    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = CircleShape,
        color = colors.surfaceSubtle,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val slotWidth = maxWidth / count
            val thumbOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = ObenkyoMotion.dpTactileSpec(),
                label = "segmented_thumb_offset"
            )
            val thumbBg = if (useBrandOrangeThumb) colors.brandOrange else colors.obsidianCard

            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(thumbBg)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEach { item ->
                    val isSel = item == selected
                    val textColor by animateColorAsState(
                        targetValue = when {
                            isSel && useBrandOrangeThumb -> Color(0xFF141418)
                            isSel -> colors.onDarkPrimary
                            else -> colors.textSecondary
                        },
                        animationSpec = if (motionEnabled) tween(160) else snap(),
                        label = "segmented_label_color"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .bentoPressable(scaleOnPress = 0.96f, hapticOnClick = false) {
                                if (item != selected) {
                                    if (hapticsEnabled) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    }
                                    onSelect(item)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelProvider(item),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vertically rolling integer text counter on value increment/decrement.
 */
@Composable
fun RollingCounterText(
    count: Int,
    modifier: Modifier = Modifier,
    suffix: String = "",
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = ObenkyoTheme.colors.textPrimary
) {
    val motionEnabled = LocalMotionEnabled.current
    if (!motionEnabled) {
        Text(text = "$count$suffix", style = style, color = color, maxLines = 1, modifier = modifier)
        return
    }
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            if (targetState >= initialState) {
                (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                    (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
            } else {
                (slideInVertically { -it / 2 } + fadeIn(tween(180))) togetherWith
                    (slideOutVertically { it / 2 } + fadeOut(tween(140)))
            }
        },
        label = "rolling_counter",
        modifier = modifier
    ) { target ->
        Text(
            text = "$target$suffix",
            style = style,
            color = color,
            maxLines = 1
        )
    }
}

/**
 * Animated circular daily goal ring sweeping from 0° on first appear and tracking incremental progress.
 */
@Composable
fun AnimatedGoalRing(
    current: Int,
    goal: Int,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    strokeWidth: Dp = 4.dp,
    ringColor: Color = ObenkyoTheme.colors.brandOrange,
    trackColor: Color = ObenkyoTheme.colors.hairlineBorder
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    val targetFraction = if (!appeared || goal <= 0) {
        0f
    } else {
        (current.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    }
    val sweepFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = ObenkyoMotion.dataRevealSpec(),
        label = "goal_ring_sweep"
    )

    Canvas(modifier = modifier.size(size)) {
        val sw = strokeWidth.toPx()
        val inset = sw / 2f
        val arcSize = Size(this.size.width - sw, this.size.height - sw)
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        if (sweepFraction > 0.005f) {
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * sweepFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )
        }
    }
}

data class SpotlightStepData(
    val title: String,
    val body: String,
    val targetRect: Rect?
)

/**
 * Full-screen dimmed coach-mark overlay whose BlendMode.Clear cutout smoothly morphs between target bounds.
 */
@Composable
fun AnimatedSpotlightOverlay(
    steps: List<SpotlightStepData>,
    currentIndex: Int,
    nextLabel: String,
    doneLabel: String,
    skipLabel: String,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    val step = steps.getOrNull(currentIndex) ?: return
    val rect = step.targetRect
    val density = LocalDensity.current
    val padPx = with(density) { 8.dp.toPx() }
    val cornerPx = with(density) { 22.dp.toPx() }

    val targetLeft = (rect?.left ?: 40f) - padPx
    val targetTop = (rect?.top ?: 220f) - padPx
    val targetRight = (rect?.right ?: 360f) + padPx
    val targetBottom = (rect?.bottom ?: 380f) + padPx

    val cutoutSpec: FiniteAnimationSpec<Float> = remember(motionEnabled) {
        if (motionEnabled) spring(dampingRatio = 0.88f, stiffness = 780f) else snap()
    }
    val animLeft by animateFloatAsState(targetLeft, cutoutSpec, label = "spot_l")
    val animTop by animateFloatAsState(targetTop, cutoutSpec, label = "spot_t")
    val animRight by animateFloatAsState(targetRight, cutoutSpec, label = "spot_r")
    val animBottom by animateFloatAsState(targetBottom, cutoutSpec, label = "spot_b")

    var tooltipHeightPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val topSafePx = with(density) { 36.dp.toPx() }
        val bottomSafePx = with(density) { 28.dp.toPx() }
        val gapPx = with(density) { 14.dp.toPx() }
        val cardHPx = if (tooltipHeightPx > 0) tooltipHeightPx.toFloat() else with(density) { 196.dp.toPx() }

        val spaceAbove = (targetTop - topSafePx).coerceAtLeast(0f)
        val spaceBelow = (screenHeightPx - bottomSafePx - targetBottom).coerceAtLeast(0f)
        val placeAbove = spaceAbove > spaceBelow && spaceAbove >= cardHPx + gapPx

        val rawTooltipY = if (placeAbove) {
            targetTop - gapPx - cardHPx
        } else {
            targetBottom + gapPx
        }
        val clampedTooltipY = rawTooltipY.coerceIn(
            topSafePx,
            (screenHeightPx - bottomSafePx - cardHPx).coerceAtLeast(topSafePx)
        )
        val tooltipYDp by animateDpAsState(
            targetValue = with(density) { clampedTooltipY.toDp() },
            animationSpec = if (motionEnabled) spring(dampingRatio = 0.88f, stiffness = 780f) else snap(),
            label = "spotlight_tooltip_y"
        )

        // Sibling dimmed scrim behind tooltip: blocks background touches cleanly without intercepting buttons
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            drawRect(Color.Black.copy(alpha = 0.74f))
            if (rect != null) {
                val cutoutW = (animRight - animLeft).coerceAtLeast(16f)
                val cutoutH = (animBottom - animTop).coerceAtLeast(16f)
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(animLeft, animTop),
                    size = Size(cutoutW, cutoutH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = Color(0xFFFF7A2F),
                    topLeft = Offset(animLeft, animTop),
                    size = Size(cutoutW, cutoutH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        // Fixed interactive card with only text crossfading so Next & Skip always respond on frame 1
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset(y = tooltipYDp)
                .onSizeChanged { tooltipHeightPx = it.height },
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.brandOrangeBorder),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${currentIndex + 1} / ${steps.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.brandOrangeInk
                    )
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 64.dp)
                            .heightIn(min = 44.dp)
                            .clickable {
                                if (hapticsEnabled) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                }
                                onSkip()
                            },
                        shape = CircleShape,
                        color = colors.surfaceSubtle
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = skipLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = currentIndex,
                    transitionSpec = {
                        if (!motionEnabled) fadeIn(snap()) togetherWith fadeOut(snap())
                        else fadeIn(tween(110)) togetherWith fadeOut(tween(80))
                    },
                    label = "spotlight_copy"
                ) { idx ->
                    val displayStep = steps.getOrNull(idx) ?: step
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = displayStep.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = displayStep.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = {
                        if (hapticsEnabled) {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        }
                        onNext()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.brandOrange,
                        contentColor = Color(0xFF141418)
                    )
                ) {
                    Text(
                        text = if (currentIndex + 1 >= steps.size) doneLabel else nextLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
