package com.Obenkyo.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.Obenkyo.R
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t

enum class ObenkyoTab(
    val index: Int,
    val labelRes: Int,
    val icon: ImageVector
) {
    HOME(0, R.string.ui_nav_home, Icons.Rounded.Home),
    COURSES(1, R.string.ui_nav_courses, Icons.Rounded.AutoStories),
    STATS(2, R.string.ui_nav_stats, Icons.Rounded.BarChart),
    SETTINGS(3, R.string.ui_nav_settings, Icons.Rounded.Tune)
}

@Composable
fun ObenkyoFloatingBottomBar(
    currentTab: ObenkyoTab,
    visible: Boolean,
    onSelectTab: (ObenkyoTab) -> Unit,
    onCoursesTabBounds: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current

    val hideTranslation by animateDpAsState(
        targetValue = if (visible) 0.dp else 116.dp,
        animationSpec = ObenkyoMotion.dpSpatialSpec(),
        label = "bottom_bar_scroll_hide"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = hideTranslation),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 48dp smooth bottom gradient scrim behind floating navigation bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            colors.canvasBg.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(32.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                shadowElevation = if (colors.isDark) 3.dp else 8.dp
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                ) {
                    val slotWidth = maxWidth / ObenkyoTab.entries.size
                    val pillOffset by animateDpAsState(
                        targetValue = slotWidth * currentTab.index,
                        animationSpec = ObenkyoMotion.dpTactileSpec(),
                        label = "magnetic_nav_pill"
                    )

                    // Sliding magnetic active indicator pill
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(colors.obsidianCard)
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ObenkyoTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected && motionEnabled) 1.12f else 1.0f,
                                animationSpec = ObenkyoMotion.tactileSpec(),
                                label = "nav_icon_scale_${tab.index}"
                            )
                            val contentTint by animateColorAsState(
                                targetValue = if (selected) colors.brandOrange else colors.textSecondary,
                                animationSpec = if (motionEnabled) tween(160) else snap(),
                                label = "nav_tint_${tab.index}"
                            )
                            val labelColor by animateColorAsState(
                                targetValue = if (selected) colors.onDarkPrimary else colors.textSecondary,
                                animationSpec = if (motionEnabled) tween(160) else snap(),
                                label = "nav_label_color_${tab.index}"
                            )

                            val tabLabel = t(tab.labelRes)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .then(
                                        if (tab == ObenkyoTab.COURSES && onCoursesTabBounds != null) {
                                            Modifier.onGloballyPositioned { onCoursesTabBounds(it.boundsInRoot()) }
                                        } else Modifier
                                    )
                                    .bentoPressable(scaleOnPress = 0.94f) { onSelectTab(tab) }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tabLabel,
                                    tint = contentTint,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                if (selected) {
                                    Text(
                                        text = tabLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = labelColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier.padding(start = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ObenkyoNavigationRail(
    currentTab: ObenkyoTab,
    onSelectTab: (ObenkyoTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier.padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ObenkyoTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val tabLabel = t(tab.labelRes)
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(tab.icon, contentDescription = tabLabel) },
                    label = { Text(tabLabel, style = MaterialTheme.typography.labelMedium) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = colors.brandOrange,
                        selectedTextColor = colors.textPrimary,
                        indicatorColor = colors.obsidianCard,
                        unselectedIconColor = colors.textSecondary,
                        unselectedTextColor = colors.textSecondary
                    )
                )
            }
        }
    }
}

@Composable
fun rememberBottomBarNestedScroll(
    onBottomBarVisibilityChange: (Boolean) -> Unit
): NestedScrollConnection {
    val currentCallback by rememberUpdatedState(onBottomBarVisibilityChange)
    return remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -10f) {
                    currentCallback(false)
                } else if (available.y > 10f) {
                    currentCallback(true)
                }
                return Offset.Zero
            }
        }
    }
}
