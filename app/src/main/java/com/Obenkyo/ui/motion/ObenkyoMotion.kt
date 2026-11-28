package com.Obenkyo.ui.motion

import android.content.Context
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.Obenkyo.ui.theme.LocalHapticsEnabled
import kotlin.math.roundToInt

val LocalMotionEnabled = compositionLocalOf { true }

object ObenkyoMotion {

    val SpatialSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.85f,
        stiffness = 420f
    )

    val DpSpatialSpring: FiniteAnimationSpec<Dp> = spring(
        dampingRatio = 0.85f,
        stiffness = 420f
    )

    val IntOffsetSpatialSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.85f,
        stiffness = 420f
    )

    val IntSizeSpatialSpring: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.85f,
        stiffness = 420f
    )

    val TactileSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 560f
    )

    val DpTactileSpring: FiniteAnimationSpec<Dp> = spring(
        dampingRatio = 0.72f,
        stiffness = 560f
    )

    val CardFlipSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 380,
        easing = FastOutSlowInEasing
    )

    val DataRevealSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 480,
        easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    )

    val NavFadeSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 220,
        easing = FastOutSlowInEasing
    )

    fun isSystemAnimatorEnabled(context: Context): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        return scale > 0f
    }

    @Composable
    fun spatialSpec(enabled: Boolean = LocalMotionEnabled.current): FiniteAnimationSpec<Float> =
        if (enabled) SpatialSpring else snap()

    @Composable
    fun dpSpatialSpec(enabled: Boolean = LocalMotionEnabled.current): FiniteAnimationSpec<Dp> =
        if (enabled) DpSpatialSpring else snap()

    @Composable
    fun tactileSpec(enabled: Boolean = LocalMotionEnabled.current): FiniteAnimationSpec<Float> =
        if (enabled) TactileSpring else snap()

    @Composable
    fun dpTactileSpec(enabled: Boolean = LocalMotionEnabled.current): FiniteAnimationSpec<Dp> =
        if (enabled) DpTactileSpring else snap()

    @Composable
    fun cardFlipSpec(enabled: Boolean = LocalMotionEnabled.current): FiniteAnimationSpec<Float> =
        if (enabled) CardFlipSpec else snap()

    @Composable
    fun dataRevealSpec(enabled: Boolean = LocalMotionEnabled.current): FiniteAnimationSpec<Float> =
        if (enabled) DataRevealSpec else snap()
}

/**
 * Tactile spring compression press feedback with optional native context haptic.
 */
fun Modifier.bentoPressable(
    enabled: Boolean = true,
    scaleOnPress: Float = 0.97f,
    hapticOnClick: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && motionEnabled) scaleOnPress else 1f,
        animationSpec = if (motionEnabled) ObenkyoMotion.TactileSpring else snap(),
        label = "bento_press_scale"
    )

    LaunchedEffect(pressed) {
        if (pressed && enabled && hapticsEnabled && hapticOnClick) {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Smooth alpha gradient edge fade mask for horizontally scrollable chip rows.
 */
fun Modifier.horizontalEdgeFade(
    scrollState: ScrollState,
    fadeWidth: Dp = 24.dp
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val edgePx = fadeWidth.toPx().coerceAtMost(size.width / 3f)
        if (edgePx <= 0f) return@drawWithContent
        if (scrollState.canScrollForward) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startX = size.width - edgePx,
                    endX = size.width
                ),
                topLeft = Offset(size.width - edgePx, 0f),
                size = Size(edgePx, size.height),
                blendMode = BlendMode.DstIn
            )
        }
        if (scrollState.canScrollBackward) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startX = 0f,
                    endX = edgePx
                ),
                topLeft = Offset.Zero,
                size = Size(edgePx, size.height),
                blendMode = BlendMode.DstIn
            )
        }
    }

/**
 * Damped horizontal shake offset triggered when shakeKey increments > 0.
 */
fun Modifier.errorShake(shakeKey: Int): Modifier = composed {
    val motionEnabled = LocalMotionEnabled.current
    val offsetX = remember { Animatable(0f) }

    LaunchedEffect(shakeKey) {
        if (shakeKey > 0 && motionEnabled) {
            val sequence = listOf(12f, -12f, 8f, -8f, 4f, 0f)
            sequence.forEach { target ->
                offsetX.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 36)
                )
            }
        } else {
            offsetX.snapTo(0f)
        }
    }

    this.offset { IntOffset(offsetX.value.roundToInt(), 0) }
}
