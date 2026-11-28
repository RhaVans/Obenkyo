package com.Obenkyo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Obenkyo.R
import com.Obenkyo.data.model.DailyActivityPoint
import com.Obenkyo.data.model.MasteryLed
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.RollingCounterText
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.motion.horizontalEdgeFade
import com.Obenkyo.ui.theme.LocalHapticsEnabled
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.ledLabel
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.delay

@Composable
fun AnimatedCounter(
    targetValue: Int,
    modifier: Modifier = Modifier,
    suffix: String = "",
    style: TextStyle = MaterialTheme.typography.headlineLarge,
    color: Color = ObenkyoTheme.colors.textPrimary
) {
    RollingCounterText(
        count = targetValue,
        suffix = suffix,
        style = style,
        color = color,
        modifier = modifier
    )
}

@Composable
fun EyebrowTag(
    text: String,
    color: Color = ObenkyoTheme.colors.textSecondary,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun BentoStatCard(
    eyebrow: String,
    value: Int,
    valueSuffix: String = "",
    subtitle: String,
    modifier: Modifier = Modifier,
    accentSoft: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = ObenkyoTheme.colors
    val bg = if (accentSoft) colors.brandOrangeSoft else colors.surfaceCard
    val border = if (accentSoft) colors.brandOrangeBorder else colors.hairlineBorder

    Surface(
        modifier = modifier
            .then(
                if (onClick != null) Modifier.bentoPressable(scaleOnPress = 0.975f, onClick = onClick) else Modifier
            ),
        shape = RoundedCornerShape(24.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        shadowElevation = if (colors.isDark) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EyebrowTag(
                text = eyebrow,
                color = if (accentSoft) colors.brandOrangeInk else colors.textSecondary
            )
            RollingCounterText(
                count = value,
                suffix = valueSuffix,
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HeroActionBanner(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    useWarmDarkTone: Boolean = false,
    onClick: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current

    val arrowNudge by animateDpAsState(
        targetValue = if (pressed && motionEnabled) 4.dp else 0.dp,
        animationSpec = ObenkyoMotion.dpTactileSpec(),
        label = "arrow_nudge"
    )

    val containerBg = if (useWarmDarkTone) colors.obsidianCard else colors.brandOrangeSoft
    val containerBorder = if (useWarmDarkTone) colors.obsidianBorder else colors.brandOrangeBorder
    val eyebrowInk = if (useWarmDarkTone) colors.brandOrange else colors.brandOrangeInk
    val titleColor = if (useWarmDarkTone) colors.onDarkPrimary else colors.textPrimary
    val subtitleColor = if (useWarmDarkTone) colors.onDarkSecondary else colors.textSecondary
    val ctaCircleColor = if (useWarmDarkTone || colors.isDark) colors.brandOrange else colors.obsidianCard
    val ctaIconTint = if (useWarmDarkTone || colors.isDark) Color(0xFF141418) else colors.onDarkPrimary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .bentoPressable(scaleOnPress = 0.975f, interactionSource = interactionSource, onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = containerBg,
        border = BorderStroke(1.dp, containerBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EyebrowTag(text = eyebrow, color = eyebrowInk)
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ctaCircleColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = title,
                    tint = ctaIconTint,
                    modifier = Modifier
                        .size(22.dp)
                        .offset(x = arrowNudge)
                )
            }
        }
    }
}

@Composable
fun ObsidianSummaryCard(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ObenkyoTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.obsidianCard,
        border = BorderStroke(1.dp, colors.obsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EyebrowTag(text = eyebrow, color = colors.onDarkSecondary)
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onDarkPrimary
            )
            content()
        }
    }
}

@Composable
fun CourseModuleCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    progressFraction: Float,
    progressLabel: String,
    isActiveBadge: Boolean = false,
    badgeLabel: String? = null,
    useWarmHighlight: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val cardBg = if (useWarmHighlight) colors.brandOrangeSoft else colors.surfaceCard
    val cardBorder = if (useWarmHighlight) colors.brandOrangeBorder else colors.hairlineBorder
    val accent = colors.brandOrange
    val accentInk = colors.brandOrangeInk

    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = ObenkyoMotion.dataRevealSpec(),
        label = "module_progress"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .bentoPressable(scaleOnPress = 0.975f, onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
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
                EyebrowTag(text = eyebrow, color = accentInk)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (badgeLabel != null) {
                        Surface(
                            shape = CircleShape,
                            color = if (isActiveBadge) colors.brandOrangeSoft else colors.surfaceSubtle,
                            border = BorderStroke(1.dp, if (isActiveBadge) colors.brandOrangeBorder else colors.hairlineBorder)
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isActiveBadge) colors.brandOrangeInk else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = accent,
                trackColor = colors.surfaceSubtle,
                strokeCap = StrokeCap.Round
            )

            Text(
                text = progressLabel,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun <T> PillFilterRow(
    items: List<T>,
    selected: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalEdgeFade(scrollState)
            .horizontalScroll(scrollState)
            .padding(end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) colors.obsidianCard else colors.surfaceCard,
                animationSpec = if (motionEnabled) tween(160) else snap(),
                label = "pill_bg"
            )
            val txtColor by animateColorAsState(
                targetValue = if (isSelected) colors.onDarkPrimary else colors.textPrimary,
                animationSpec = if (motionEnabled) tween(160) else snap(),
                label = "pill_fg"
            )
            Surface(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .bentoPressable(scaleOnPress = 0.92f, onClick = { onSelect(item) }),
                shape = CircleShape,
                color = bgColor,
                border = BorderStroke(
                    1.dp,
                    if (isSelected) colors.obsidianBorder else colors.hairlineBorder
                )
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelProvider(item),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = txtColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MasteryLedBadge(
    led: MasteryLed,
    modifier: Modifier = Modifier,
    showText: Boolean = false
) {
    val colors = ObenkyoTheme.colors
    val label = ledLabel(led)
    val (dotColor, textColor) = when (led) {
        MasteryLed.UNSEEN -> colors.surfaceSubtle to colors.textSecondary
        MasteryLed.GREEN -> colors.semanticSuccess to colors.semanticSuccessInk
        MasteryLed.YELLOW -> colors.semanticWarning to colors.semanticWarningInk
        MasteryLed.AMBER -> colors.brandOrange to colors.brandOrangeInk
        MasteryLed.RED -> colors.semanticError to colors.semanticErrorInk
    }

    if (showText) {
        Surface(
            modifier = modifier,
            shape = CircleShape,
            color = dotColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
                .border(1.dp, colors.hairlineBorder, CircleShape)
                .semantics { contentDescription = label }
        )
    }
}

@Composable
fun SegmentedProgressChart(
    points: List<DailyActivityPoint>,
    modifier: Modifier = Modifier,
    onEmptyCtaClick: (() -> Unit)? = null
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    var selectedIdx by remember(points) { mutableIntStateOf(-1) }

    val totalItems = points.sumOf { it.itemsReviewed }
    val maxVal = (points.maxOfOrNull { it.itemsReviewed } ?: 0).coerceAtLeast(5)

    // Left-to-right 25ms staggered bar animations
    val barAnims = remember(points.size) { List(points.size) { Animatable(0f) } }
    LaunchedEffect(points, motionEnabled) {
        barAnims.forEachIndexed { idx, anim ->
            if (motionEnabled) {
                anim.snapTo(0f)
                delay((idx * 25L).coerceAtMost(250L))
                anim.animateTo(1f, ObenkyoMotion.DataRevealSpec)
            } else {
                anim.snapTo(1f)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (totalItems == 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceSubtle,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = t(R.string.ui_stats_empty_chart_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = t(R.string.ui_stats_empty_chart_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    if (onEmptyCtaClick != null) {
                        Surface(
                            modifier = Modifier.bentoPressable(scaleOnPress = 0.96f, onClick = onEmptyCtaClick),
                            shape = CircleShape,
                            color = colors.brandOrange
                        ) {
                            Text(
                                text = t(R.string.ui_stats_start_3min),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF141418),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
            return
        }

        if (selectedIdx in points.indices) {
            val pt = points[selectedIdx]
            val acc = if (pt.itemsReviewed > 0) (pt.correctCount * 100 / pt.itemsReviewed) else 0
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.obsidianCard
            ) {
                Text(
                    text = t(R.string.ui_progress_chart_tooltip, pt.fullDateLabel, pt.itemsReviewed, pt.sessionsCount, acc),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onDarkPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        val count = points.size.coerceAtLeast(1)
        val barColorPrimary = colors.brandOrange
        val barColorHighlight = colors.obsidianCard
        val trackColor = colors.surfaceSubtle

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(points) {
                    detectTapGestures { tapOffset ->
                        if (points.isNotEmpty() && size.width > 0) {
                            val idx = ((tapOffset.x / size.width) * points.size)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            if (hapticsEnabled) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            }
                            selectedIdx = if (selectedIdx == idx) -1 else idx
                        }
                    }
                }
        ) {
            val slotW = size.width / count
            val barW = (slotW * 0.56f).coerceIn(6f, 36f)
            val radius = CornerRadius(barW / 2f, barW / 2f)
            val usableH = size.height - 8f

            points.forEachIndexed { idx, pt ->
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 4f),
                    size = Size(barW, usableH),
                    cornerRadius = radius
                )

                val frac = (pt.itemsReviewed.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val progressScale = barAnims.getOrNull(idx)?.value ?: 1f
                val barH = usableH * frac * progressScale
                if (barH > 2f) {
                    val topY = size.height - 4f - barH
                    val isSelected = idx == selectedIdx
                    drawRoundRect(
                        color = if (isSelected) barColorHighlight else barColorPrimary,
                        topLeft = Offset(x, topY),
                        size = Size(barW, barH),
                        cornerRadius = radius
                    )
                }
            }
        }

        if (points.isNotEmpty()) {
            val step = when {
                points.size <= 7 -> 1
                points.size <= 15 -> 3
                else -> 6
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEachIndexed { idx, pt ->
                    if (idx % step == 0 || idx == points.lastIndex) {
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            color = if (idx == selectedIdx) colors.brandOrangeInk else colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CollapsingEditorialHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    isCollapsed: Boolean,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = ObenkyoTheme.colors
    val padV by animateDpAsState(
        targetValue = if (isCollapsed) 10.dp else 18.dp,
        animationSpec = if (LocalMotionEnabled.current) tween(200) else snap(),
        label = "header_pad"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.canvasBg,
        tonalElevation = if (isCollapsed) 2.dp else 0.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = padV)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    EyebrowTag(text = eyebrow, color = colors.brandOrangeInk)
                    Text(
                        text = title,
                        style = if (isCollapsed) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    trailing()
                }
            }
            AnimatedVisibility(visible = !isCollapsed && !subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
