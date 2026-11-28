package com.Obenkyo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.CategoryMastery
import com.Obenkyo.data.model.DashboardStats
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.SearchHit
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.CourseModuleCard
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.rememberBottomBarNestedScroll
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesScreen(
    repository: ObenkyoRepository,
    onOpenKana: (ScriptType) -> Unit,
    onOpenKanji: (Int) -> Unit,
    onOpenKanjiDetail: (String) -> Unit,
    onOpenVocab: () -> Unit,
    onOpenParticles: () -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenGrammarReader: (String, String) -> Unit,
    onOpenNumbers: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenPracticeLauncher: (StudyModule, PracticeDelivery) -> Unit,
    onBottomBarVisibilityChange: (Boolean) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val motionEnabled = LocalMotionEnabled.current

    val stats by repository.dashboardStatsFlow.collectAsStateWithLifecycle(initialValue = DashboardStats())
    val personalLists by repository.personalListsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var hiraStats by remember { mutableStateOf(0 to 104) }
    var kataStats by remember { mutableStateOf(0 to 104) }
    var jlptTiers by remember { mutableStateOf<List<CategoryMastery>>(emptyList()) }
    var grammarCount by remember { mutableStateOf(61) }
    var jlptExpanded by remember { mutableStateOf(false) }

    var inlineQuery by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var vocabBookmarkTarget by remember { mutableStateOf<SearchHit.VocabHit?>(null) }

    LaunchedEffect(Unit) {
        val mastery = repository.getCategoryMastery(null)
        mastery.firstOrNull { it.id == "hiragana" }?.let { hiraStats = it.masteredCount to it.totalCount }
        mastery.firstOrNull { it.id == "katakana" }?.let { kataStats = it.masteredCount to it.totalCount }
        jlptTiers = mastery.filter { it.id.startsWith("kanji_n") }
        grammarCount = repository.getGrammarLessons().count { !it.isSectionHeader }.coerceAtLeast(61)
    }

    LaunchedEffect(inlineQuery) {
        if (inlineQuery.isBlank()) {
            searchHits = emptyList()
            return@LaunchedEffect
        }
        delay(180)
        searchHits = repository.globalSearch(inlineQuery)
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bottomBarScrollConnection = rememberBottomBarNestedScroll(onBottomBarVisibilityChange)
    val chevronRotation by animateFloatAsState(
        targetValue = if (jlptExpanded) 180f else 0f,
        animationSpec = ObenkyoMotion.tactileSpec(),
        label = "jlpt_chevron"
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .nestedScroll(bottomBarScrollConnection),
        containerColor = colors.canvasBg,
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = t(R.string.ui_courses_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = colors.canvasBg,
                    scrolledContainerColor = colors.surfaceCard,
                    titleContentColor = colors.textPrimary
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "courses_sub") {
                Text(
                    text = t(R.string.ui_courses_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            // Compact Practice Launcher Pill Row
            item(key = "courses_launcher_pills") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .bentoPressable {
                                onOpenPracticeLauncher(StudyModule.HIRAGANA, PracticeDelivery.FLASHCARDS)
                            },
                        shape = CircleShape,
                        color = colors.brandOrange
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Style, contentDescription = null, tint = Color(0xFF141418), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = t(R.string.ui_courses_flashcard_deck),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF141418),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .bentoPressable {
                                onOpenPracticeLauncher(StudyModule.KANJI, PracticeDelivery.QUIZ)
                            },
                        shape = CircleShape,
                        color = colors.obsidianCard,
                        border = BorderStroke(1.dp, colors.obsidianBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Quiz, contentDescription = null, tint = colors.brandOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = t(R.string.ui_courses_configure_test),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onDarkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Section 1: STUDY TRACKS
            item(key = "sec_study_tracks") {
                EyebrowTag(
                    text = t(R.string.ui_courses_section_tracks),
                    color = colors.brandOrangeInk,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            item(key = "track_hira") {
                val active = hiraStats.first > 0
                CourseModuleCard(
                    eyebrow = t(R.string.ui_m1_eyebrow),
                    title = t(R.string.ui_mod_hiragana),
                    subtitle = t(R.string.ui_m1_sub),
                    icon = Icons.Rounded.RecordVoiceOver,
                    progressFraction = hiraStats.first.toFloat() / hiraStats.second.coerceAtLeast(1),
                    progressLabel = t(R.string.ui_courses_mastered_count, hiraStats.first, hiraStats.second),
                    isActiveBadge = active,
                    badgeLabel = if (active) t(R.string.ui_courses_status_active) else t(R.string.ui_courses_status_not_started),
                    useWarmHighlight = false,
                    onClick = { onOpenKana(ScriptType.HIRAGANA) }
                )
            }

            item(key = "track_kata") {
                val active = kataStats.first > 0
                CourseModuleCard(
                    eyebrow = t(R.string.ui_m2_eyebrow),
                    title = t(R.string.ui_mod_katakana),
                    subtitle = t(R.string.ui_m2_sub),
                    icon = Icons.Rounded.Translate,
                    progressFraction = kataStats.first.toFloat() / kataStats.second.coerceAtLeast(1),
                    progressLabel = t(R.string.ui_courses_mastered_count, kataStats.first, kataStats.second),
                    isActiveBadge = active,
                    badgeLabel = if (active) t(R.string.ui_courses_status_active) else t(R.string.ui_courses_status_not_started),
                    useWarmHighlight = false,
                    onClick = { onOpenKana(ScriptType.KATAKANA) }
                )
            }

            // Expandable JLPT N5-N1 Kanji Tiers Card
            item(key = "track_jlpt_kanji") {
                val jlptTotal = jlptTiers.sumOf { it.totalCount }.coerceAtLeast(1)
                val jlptMastered = jlptTiers.sumOf { it.masteredCount }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(if (motionEnabled) ObenkyoMotion.IntSizeSpatialSpring else snap())
                        .bentoPressable(scaleOnPress = 0.985f) { jlptExpanded = !jlptExpanded },
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, if (jlptExpanded) colors.brandOrangeBorder else colors.hairlineBorder)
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
                            EyebrowTag(text = "Track 03 · JLPT", color = colors.brandOrangeInk)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (jlptMastered > 0) colors.brandOrangeSoft else colors.surfaceSubtle
                                ) {
                                    Text(
                                        text = if (jlptMastered > 0) t(R.string.ui_courses_status_active) else t(R.string.ui_courses_status_not_started),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (jlptMastered > 0) colors.brandOrangeInk else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.rotate(chevronRotation)
                                )
                            }
                        }

                        Text(
                            text = t(R.string.ui_courses_jlpt_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = t(R.string.ui_courses_jlpt_sub),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )

                        LinearProgressIndicator(
                            progress = { (jlptMastered.toFloat() / jlptTotal).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = colors.brandOrange,
                            trackColor = colors.surfaceSubtle,
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = t(R.string.ui_courses_mastered_count, jlptMastered, jlptTotal),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.brandOrangeInk
                        )

                        AnimatedVisibility(
                            visible = jlptExpanded,
                            enter = if (motionEnabled) expandVertically(ObenkyoMotion.IntSizeSpatialSpring) + fadeIn(tween(180)) else fadeIn(),
                            exit = if (motionEnabled) shrinkVertically(ObenkyoMotion.IntSizeSpatialSpring) + fadeOut(tween(140)) else fadeOut()
                        ) {
                            Column(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                jlptTiers.forEach { tier ->
                                    val lvl = tier.id.removePrefix("kanji_n").toIntOrNull() ?: 5
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bentoPressable(scaleOnPress = 0.975f) { onOpenKanji(lvl) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = colors.surfaceSubtle,
                                        border = BorderStroke(1.dp, colors.hairlineBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = t(R.string.ui_cat_kanji_jlpt, lvl),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textPrimary
                                                )
                                                Text(
                                                    text = t(R.string.ui_courses_mastered_count, tier.masteredCount, tier.totalCount),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.textSecondary
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = colors.brandOrangeInk
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "track_grammar_particles") {
                CourseModuleCard(
                    eyebrow = t(R.string.ui_m5_eyebrow),
                    title = t(R.string.ui_courses_grammar_track_title),
                    subtitle = t(R.string.ui_courses_grammar_track_sub, grammarCount),
                    icon = Icons.Rounded.Forum,
                    progressFraction = if (stats.totalSessions > 0) 0.1f else 0f,
                    progressLabel = t(R.string.ui_m5_progress),
                    isActiveBadge = false,
                    badgeLabel = t(R.string.ui_courses_status_not_started),
                    useWarmHighlight = false,
                    onClick = onOpenParticles
                )
            }

            // Section 2: REFERENCE LIBRARY + Inline Search
            item(key = "sec_ref_library") {
                EyebrowTag(
                    text = t(R.string.ui_courses_section_library),
                    color = colors.brandOrangeInk,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            item(key = "courses_inline_search") {
                OutlinedTextField(
                    value = inlineQuery,
                    onValueChange = { inlineQuery = it },
                    placeholder = { Text(t(R.string.ui_courses_search_inline)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = inlineQuery.isNotEmpty(),
                            enter = fadeIn() + scaleIn(initialScale = 0.7f),
                            exit = fadeOut() + scaleOut(targetScale = 0.7f)
                        ) {
                            IconButton(onClick = { inlineQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = t(R.string.ui_clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (inlineQuery.isNotBlank()) {
                if (searchHits.isEmpty()) {
                    item(key = "courses_search_empty") {
                        Text(
                            text = t(R.string.ui_search_empty, inlineQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(searchHits.take(15), key = { it.key }) { hit ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .bentoPressable {
                                    when (hit) {
                                        is SearchHit.KanjiHit -> onOpenKanjiDetail(hit.entry.char)
                                        is SearchHit.KanaHit -> onOpenKana(hit.entry.script)
                                        is SearchHit.GrammarHit -> onOpenGrammarReader(hit.lesson.rawName, hit.lesson.title)
                                        is SearchHit.VocabHit -> vocabBookmarkTarget = hit
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.hairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hit.primary,
                                        fontFamily = jpFont,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = hit.secondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(shape = CircleShape, color = colors.surfaceSubtle) {
                                    Text(
                                        text = hit.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Clean Reference Directory List (No 0/2494 or (EDICT) bloat)
            item(key = "ref_directory_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column {
                        ReferenceDirectoryRow(
                            title = t(R.string.ui_m3_title),
                            subtitle = t(R.string.ui_m3_sub),
                            badge = stats.kanjiTotal.toString(),
                            icon = Icons.Rounded.Draw,
                            onClick = { onOpenKanji(5) }
                        )
                        HorizontalDivider(color = colors.hairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                        ReferenceDirectoryRow(
                            title = t(R.string.ui_m4_title),
                            subtitle = t(R.string.ui_m4_sub),
                            badge = "16,725",
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            onClick = onOpenVocab
                        )
                        HorizontalDivider(color = colors.hairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                        ReferenceDirectoryRow(
                            title = t(R.string.ui_m6_title),
                            subtitle = t(R.string.ui_m6_sub),
                            badge = t(R.string.ui_m6_progress, grammarCount),
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            onClick = onOpenGrammar
                        )
                        HorizontalDivider(color = colors.hairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                        ReferenceDirectoryRow(
                            title = t(R.string.ui_mod_numbers),
                            subtitle = t(R.string.ui_m7_sub),
                            badge = t(R.string.ui_numbers_quiz),
                            icon = Icons.Rounded.Calculate,
                            onClick = onOpenNumbers
                        )
                        HorizontalDivider(color = colors.hairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                        ReferenceDirectoryRow(
                            title = t(R.string.ui_group_personal),
                            subtitle = t(R.string.ui_courses_personal_lists_sub),
                            badge = personalLists.size.toString(),
                            icon = Icons.Rounded.Bookmark,
                            onClick = onOpenStats
                        )
                    }
                }
            }
        }
    }

    vocabBookmarkTarget?.let { target ->
        PersonalListPickerDialog(
            title = t(R.string.ui_list_save_title, target.entry.kanji),
            listType = "VOCAB",
            itemKey = target.entry.id.toString(),
            personalLists = personalLists.filter { it.listType == "VOCAB" },
            repository = repository,
            onDismiss = { vocabBookmarkTarget = null }
        )
    }
}

@Composable
private fun ReferenceDirectoryRow(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bentoPressable(scaleOnPress = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.brandOrangeInk, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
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
        }
        Surface(shape = CircleShape, color = colors.surfaceSubtle) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textSecondary)
    }
}
