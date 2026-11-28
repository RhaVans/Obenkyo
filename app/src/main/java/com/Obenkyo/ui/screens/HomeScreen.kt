package com.Obenkyo.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.ActiveTrackSummary
import com.Obenkyo.data.model.DailyFeaturedItem
import com.Obenkyo.data.model.DashboardStats
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.data.settings.AppLanguage
import com.Obenkyo.data.settings.AppSettings
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.rememberBottomBarNestedScroll
import com.Obenkyo.ui.motion.AnimatedGoalRing
import com.Obenkyo.ui.motion.FlipCard3D
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalHapticsEnabled
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class HomeHeroState { WEAK_READY, DAILY_GOAL_ACTIVE, GOAL_MET }

@Composable
fun HomeScreen(
    repository: ObenkyoRepository,
    onOpenSearch: () -> Unit,
    onOpenPracticeLauncher: (StudyModule, PracticeDelivery) -> Unit,
    onOpenWeakFlashcards: () -> Unit,
    onOpenFlashcardsDeck: (StudyModule, String) -> Unit,
    onOpenQuickQuiz: (StudyModule, String) -> Unit,
    onOpenKana: (ScriptType) -> Unit,
    onOpenKanjiExplorer: (Int) -> Unit,
    onOpenCourses: () -> Unit,
    onHeroBounds: (Rect) -> Unit = {},
    onWotdBounds: (Rect) -> Unit = {},
    onBottomBarVisibilityChange: (Boolean) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val stats by repository.dashboardStatsFlow.collectAsStateWithLifecycle(initialValue = DashboardStats())
    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

    var activeTracks by remember { mutableStateOf<List<ActiveTrackSummary>>(emptyList()) }
    var featuredItem by remember { mutableStateOf<DailyFeaturedItem?>(null) }
    var isFavorited by remember { mutableStateOf(false) }
    var isWotdFlipped by remember { mutableStateOf(false) }
    var langMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(settings.startingTrack, settings.languageCode, stats.todayReviewed, stats.totalSessions) {
        activeTracks = repository.getActiveTrackSummaries(settings.startingTrack)
        val daily = repository.getDailyFeaturedItem(settings.startingTrack)
        featuredItem = daily
        if (daily != null) {
            isFavorited = repository.isItemInFavorites(daily.listType, daily.itemKey)
        }
    }

    // One-time entrance stagger (never replays on scroll back or return)
    var introPlayed by rememberSaveable { mutableStateOf(false) }
    var revealPhase by remember { mutableStateOf(if (introPlayed || !motionEnabled) 4 else 0) }
    LaunchedEffect(Unit) {
        if (!introPlayed && motionEnabled) {
            revealPhase = 1
            delay(55)
            revealPhase = 2
            delay(55)
            revealPhase = 3
            delay(55)
            revealPhase = 4
            introPlayed = true
        } else {
            revealPhase = 4
        }
    }

    val listState = rememberLazyListState()
    val scrollHideConnection = rememberBottomBarNestedScroll(onBottomBarVisibilityChange)

    val greetingRes = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> R.string.ui_greeting_morning
            hour < 18 -> R.string.ui_greeting_afternoon
            else -> R.string.ui_greeting_evening
        }
    }
    val heroState = when {
        stats.dueWeakCount > 0 -> HomeHeroState.WEAK_READY
        stats.todayReviewed < stats.dailyGoal -> HomeHeroState.DAILY_GOAL_ACTIVE
        else -> HomeHeroState.GOAL_MET
    }

    val effectiveLang = AppLanguage.resolveEffective(settings.languageCode)
    val shortLangLabel = when (effectiveLang) {
        AppLanguage.INDONESIA -> t(R.string.ui_lang_code_short_id)
        AppLanguage.JAPANESE -> t(R.string.ui_lang_code_short_ja)
        else -> t(R.string.ui_lang_code_short_en)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollHideConnection),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Slim Header Row
        item(key = "home_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    EyebrowTag(text = t(R.string.ui_home_eyebrow), color = colors.brandOrangeInk)
                    Text(
                        text = t(greetingRes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact Goal Ring + Streak Indicator
                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedGoalRing(
                                current = stats.todayReviewed,
                                goal = stats.dailyGoal,
                                size = 24.dp,
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = "${stats.todayReviewed}/${stats.dailyGoal}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary
                            )
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = t(R.string.ui_stat_streak),
                                tint = colors.brandOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${stats.streakDays}${t(R.string.ui_stat_streak_suffix)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        }
                    }

                    // Compact 3-Language Selector Pill
                    Box {
                        Surface(
                            modifier = Modifier.bentoPressable(scaleOnPress = 0.94f) { langMenuExpanded = true },
                            shape = CircleShape,
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.hairlineBorder)
                        ) {
                            Text(
                                text = shortLangLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = langMenuExpanded,
                            onDismissRequest = { langMenuExpanded = false }
                        ) {
                            listOf(
                                AppLanguage.INDONESIA to R.string.ui_lang_id,
                                AppLanguage.ENGLISH to R.string.ui_lang_en,
                                AppLanguage.JAPANESE to R.string.ui_lang_ja,
                                AppLanguage.SYSTEM to R.string.ui_lang_system
                            ).forEach { (lang, labelRes) ->
                                DropdownMenuItem(
                                    text = { Text(t(labelRes)) },
                                    onClick = {
                                        langMenuExpanded = false
                                        scope.launch {
                                            repository.settings.setLanguageCode(lang.code)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .bentoPressable(scaleOnPress = 0.92f, onClick = onOpenSearch),
                        shape = CircleShape,
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = t(R.string.ui_home_search_hint),
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Hero Smart Session Card (3-State AnimatedContent)
        item(key = "home_hero") {
            val topTrack = activeTracks.firstOrNull()
            val primaryModule = when (settings.startingTrack) {
                "JLPT_N5" -> StudyModule.KANJI
                "JLPT_N4" -> StudyModule.VOCAB
                else -> StudyModule.HIRAGANA
            }
            val primaryCategory = if (settings.startingTrack == "JLPT_N4") "4" else "5"

            AnimatedContent(
                targetState = heroState,
                transitionSpec = {
                    if (!motionEnabled) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(240)) + scaleIn(initialScale = 0.98f, animationSpec = tween(240))) togetherWith fadeOut(tween(160))
                },
                label = "hero_session_state",
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onHeroBounds(it.boundsInRoot()) }
            ) { state ->
                val eyebrow = when (state) {
                    HomeHeroState.WEAK_READY -> t(R.string.ui_home_hero_eyebrow_weak)
                    HomeHeroState.DAILY_GOAL_ACTIVE -> t(R.string.ui_home_hero_eyebrow_daily)
                    HomeHeroState.GOAL_MET -> t(R.string.ui_home_hero_eyebrow_done)
                }
                val title = when (state) {
                    HomeHeroState.WEAK_READY -> t(R.string.ui_home_hero_title_weak, stats.dueWeakCount)
                    HomeHeroState.DAILY_GOAL_ACTIVE -> if (stats.totalSessions == 0 || topTrack == null) {
                        t(R.string.ui_home_hero_title_fresh)
                    } else {
                        t(R.string.ui_home_hero_title_track, "${topTrack.title} · ${topTrack.chunkLabel}")
                    }
                    HomeHeroState.GOAL_MET -> t(R.string.ui_home_hero_title_done)
                }
                val subtitle = when (state) {
                    HomeHeroState.WEAK_READY -> t(R.string.ui_home_hero_sub_weak, stats.dueWeakCount)
                    HomeHeroState.DAILY_GOAL_ACTIVE -> if (stats.totalSessions == 0) {
                        t(R.string.ui_home_hero_sub_fresh)
                    } else {
                        t(R.string.ui_home_hero_sub_today, stats.todayReviewed, stats.dailyGoal)
                    }
                    HomeHeroState.GOAL_MET -> t(R.string.ui_home_hero_sub_done, stats.todayReviewed)
                }
                val ctaLabel = when (state) {
                    HomeHeroState.WEAK_READY -> t(R.string.ui_home_hero_cta_drill)
                    HomeHeroState.DAILY_GOAL_ACTIVE -> t(R.string.ui_home_hero_cta_start)
                    HomeHeroState.GOAL_MET -> t(R.string.ui_home_hero_cta_bonus)
                }
                val onCtaClick: () -> Unit = {
                    when (state) {
                        HomeHeroState.WEAK_READY -> onOpenWeakFlashcards()
                        HomeHeroState.DAILY_GOAL_ACTIVE -> onOpenFlashcardsDeck(primaryModule, primaryCategory)
                        HomeHeroState.GOAL_MET -> onOpenPracticeLauncher(primaryModule, PracticeDelivery.FLASHCARDS)
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bentoPressable(scaleOnPress = 0.98f, onClick = onCtaClick),
                    shape = RoundedCornerShape(26.dp),
                    color = colors.obsidianCard,
                    border = BorderStroke(
                        1.dp,
                        if (state == HomeHeroState.WEAK_READY) colors.brandOrangeBorder else colors.obsidianBorder
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EyebrowTag(
                            text = eyebrow,
                            color = colors.brandOrange
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onDarkPrimary
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onDarkSecondary
                        )
                        Button(
                            onClick = onCtaClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brandOrange,
                                contentColor = Color(0xFF141418)
                            )
                        ) {
                            Text(ctaLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Embedded Interactive 3D Flippable "Kanji / Word of the Day"
        featuredItem?.let { item ->
            item(key = "home_wotd") {
                val revealAlpha by animateFloatAsState(
                    targetValue = if (revealPhase >= 2) 1f else 0f,
                    animationSpec = tween(220),
                    label = "wotd_reveal"
                )
                val bookmarkScale = remember { Animatable(1f) }
                val handleBookmark: () -> Unit = {
                    if (hapticsEnabled) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    }
                    scope.launch {
                        isFavorited = repository.toggleFavoriteItem(item.listType, item.itemKey)
                        if (motionEnabled) {
                            bookmarkScale.snapTo(0.8f)
                            bookmarkScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f))
                        }
                    }
                }

                FlipCard3D(
                    isFlipped = isWotdFlipped,
                    onFlip = { isWotdFlipped = !isWotdFlipped },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .graphicsLayer { alpha = revealAlpha }
                        .onGloballyPositioned { onWotdBounds(it.boundsInRoot()) },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    front = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EyebrowTag(
                                        text = if (item.module == StudyModule.VOCAB) t(R.string.ui_home_wotd_word_eyebrow) else t(R.string.ui_home_wotd_eyebrow),
                                        color = colors.brandOrangeInk
                                    )
                                    Surface(shape = CircleShape, color = colors.surfaceSubtle) {
                                        Text(
                                            text = "JLPT N${item.jlptLevel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = handleBookmark,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .graphicsLayer {
                                            scaleX = bookmarkScale.value
                                            scaleY = bookmarkScale.value
                                        }
                                ) {
                                    Icon(
                                        imageVector = if (isFavorited) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = t(R.string.ui_save),
                                        tint = if (isFavorited) colors.brandOrange else colors.textSecondary
                                    )
                                }
                            }

                            Text(
                                text = item.displaySymbol,
                                fontFamily = jpFont,
                                fontSize = if (item.displaySymbol.length <= 2) 52.sp else 34.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.Center)
                            )

                            Surface(
                                shape = CircleShape,
                                color = colors.surfaceSubtle,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                Text(
                                    text = t(R.string.ui_home_wotd_flip_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    back = {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.displaySymbol}  ${item.readingPrimary}",
                                        fontFamily = jpFont,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.brandOrangeInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.readingSecondary.isNotBlank()) {
                                        Text(
                                            text = item.readingSecondary,
                                            fontFamily = jpFont,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = handleBookmark,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .graphicsLayer {
                                            scaleX = bookmarkScale.value
                                            scaleY = bookmarkScale.value
                                        }
                                ) {
                                    Icon(
                                        imageVector = if (isFavorited) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = t(R.string.ui_save),
                                        tint = if (isFavorited) colors.brandOrange else colors.textSecondary
                                    )
                                }
                            }

                            Text(
                                text = item.meaning,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { onOpenFlashcardsDeck(item.module, item.jlptLevel.toString()) }
                                ) {
                                    Text(
                                        text = t(R.string.ui_home_wotd_practice_similar),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.brandOrangeInk
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = colors.brandOrangeInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }

        // Active Tracks List (Max 3 Chunked & Winnable Rows)
        item(key = "home_tracks_hdr") {
            val revealAlpha by animateFloatAsState(
                targetValue = if (revealPhase >= 3) 1f else 0f,
                animationSpec = tween(220),
                label = "tracks_reveal"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = revealAlpha },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t(R.string.ui_home_active_tracks),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                TextButton(onClick = onOpenCourses) {
                    Text(
                        text = t(R.string.ui_home_see_all),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.brandOrangeInk
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.brandOrangeInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        items(activeTracks.take(3), key = { it.id }) { track ->
            val animProgress by animateFloatAsState(
                targetValue = track.progress,
                animationSpec = ObenkyoMotion.dataRevealSpec(),
                label = "track_bar_${track.id}"
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bentoPressable(scaleOnPress = 0.975f) {
                        when (track.module) {
                            StudyModule.HIRAGANA -> onOpenKana(ScriptType.HIRAGANA)
                            StudyModule.KATAKANA -> onOpenKana(ScriptType.KATAKANA)
                            else -> onOpenKanjiExplorer(if (track.jlptLevel > 0) track.jlptLevel else 5)
                        }
                    },
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${track.title} · ${track.chunkLabel}",
                                fontFamily = jpFont,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (track.module == StudyModule.KANJI) {
                                t(R.string.ui_courses_mastered_count, track.practicedCount, track.totalCount)
                            } else {
                                t(R.string.ui_home_track_practiced, track.practicedCount, track.totalCount)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.brandOrangeInk
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = colors.brandOrange,
                        trackColor = colors.surfaceSubtle,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        // Compact 3-Column Quick Actions Row
        item(key = "home_quick_actions") {
            val revealAlpha by animateFloatAsState(
                targetValue = if (revealPhase >= 4) 1f else 0f,
                animationSpec = tween(220),
                label = "qa_reveal"
            )
            Column(
                modifier = Modifier.graphicsLayer { alpha = revealAlpha },
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = t(R.string.ui_home_quick_actions),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                val targetMod = when (settings.startingTrack) {
                    "JLPT_N5" -> StudyModule.KANJI
                    "JLPT_N4" -> StudyModule.VOCAB
                    else -> StudyModule.HIRAGANA
                }
                val targetLevel = if (settings.startingTrack == "JLPT_N4") "4" else "5"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeQuickActionTile(
                        title = t(R.string.ui_home_qa_flashcards),
                        icon = Icons.Rounded.Style,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenFlashcardsDeck(targetMod, targetLevel) }
                    )
                    HomeQuickActionTile(
                        title = t(R.string.ui_home_qa_quiz),
                        icon = Icons.Rounded.Quiz,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenQuickQuiz(targetMod, targetLevel) }
                    )
                    HomeQuickActionTile(
                        title = t(R.string.ui_home_qa_stroke),
                        icon = Icons.Rounded.Draw,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (settings.startingTrack == "HIRAGANA") {
                                onOpenKana(ScriptType.HIRAGANA)
                            } else {
                                onOpenKanjiExplorer(if (settings.startingTrack == "JLPT_N4") 4 else 5)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeQuickActionTile(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    Surface(
        modifier = modifier.bentoPressable(scaleOnPress = 0.96f, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.brandOrangeSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = colors.brandOrangeInk, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
