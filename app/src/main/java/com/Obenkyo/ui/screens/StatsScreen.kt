package com.Obenkyo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.CategoryMastery
import com.Obenkyo.data.model.DailyActivityPoint
import com.Obenkyo.data.model.DashboardStats
import com.Obenkyo.data.model.KanjiEntry
import com.Obenkyo.data.model.PersonalListSummary
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.model.StudySession
import com.Obenkyo.data.model.VocabEntry
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.BentoStatCard
import com.Obenkyo.ui.components.CollapsingEditorialHeader
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.MasteryLedBadge
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.components.SegmentedProgressChart
import com.Obenkyo.ui.components.rememberBottomBarNestedScroll
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.SlidingSegmentedPill
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.moduleLabel
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.launch

@Composable
private fun localizedCategoryLabel(cat: CategoryMastery): String {
    return when {
        cat.id == "hiragana" -> t(R.string.ui_mod_hiragana)
        cat.id == "katakana" -> t(R.string.ui_mod_katakana)
        cat.id.startsWith("kanji_n") -> t(R.string.ui_cat_kanji_jlpt, cat.id.removePrefix("kanji_n").toIntOrNull() ?: 5)
        cat.id.startsWith("vocab_n") -> t(R.string.ui_cat_vocab_jlpt, cat.id.removePrefix("vocab_n").toIntOrNull() ?: 5)
        else -> cat.label
    }
}

@Composable
fun StatsScreen(
    repository: ObenkyoRepository,
    onOpenPersonalList: (PersonalListSummary) -> Unit,
    onOpenWeakFlashcards: () -> Unit,
    onOpenQuickSession: () -> Unit,
    onOpenKana: (ScriptType) -> Unit,
    onOpenKanjiJlpt: (Int) -> Unit,
    onOpenVocabJlpt: (Int) -> Unit,
    onBottomBarVisibilityChange: (Boolean) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val scope = rememberCoroutineScope()
    val stats by repository.dashboardStatsFlow.collectAsStateWithLifecycle(initialValue = DashboardStats())
    val personalLists by repository.personalListsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedModule by remember { mutableStateOf<StudyModule?>(null) }
    var periodDays by remember { mutableIntStateOf(7) }
    var points by remember { mutableStateOf<List<DailyActivityPoint>>(emptyList()) }
    var categories by remember { mutableStateOf<List<CategoryMastery>>(emptyList()) }
    var filteredSessions by remember { mutableStateOf<List<StudySession>>(emptyList()) }

    var showCreateListDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PersonalListSummary?>(null) }

    LaunchedEffect(stats.totalSessions, stats.todayReviewed, selectedModule, periodDays) {
        points = repository.getDailyActivity(periodDays, selectedModule)
        categories = repository.getCategoryMastery(selectedModule)
        filteredSessions = repository.getAllSessions(selectedModule)
    }

    val listState = rememberLazyListState()
    val isCollapsed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 36 }
    }
    val bottomBarScrollConnection = rememberBottomBarNestedScroll(onBottomBarVisibilityChange)

    val moduleFilters: List<StudyModule?> = listOf(
        null,
        StudyModule.HIRAGANA,
        StudyModule.KATAKANA,
        StudyModule.KANJI,
        StudyModule.VOCAB,
        StudyModule.FLASHCARDS
    )

    Column(modifier = Modifier.fillMaxSize()) {
        CollapsingEditorialHeader(
            eyebrow = t(R.string.ui_progress_eyebrow),
            title = t(R.string.ui_progress_title),
            subtitle = t(R.string.ui_progress_sub),
            isCollapsed = isCollapsed
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(bottomBarScrollConnection),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "stats_subject_chips") {
                PillFilterRow(
                    items = moduleFilters,
                    selected = selectedModule,
                    labelProvider = { mod -> mod?.let { moduleLabel(it) } ?: t(R.string.ui_progress_all_subjects) },
                    onSelect = { selectedModule = it }
                )
            }

            item(key = "stats_kpi_pair") {
                val periodReviewed = filteredSessions.sumOf { it.itemsReviewed }
                val periodCorrect = filteredSessions.sumOf { it.correctCount }
                val acc = if (periodReviewed > 0) (periodCorrect * 100 / periodReviewed) else 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoStatCard(
                        eyebrow = t(R.string.ui_home_sessions),
                        value = filteredSessions.size,
                        subtitle = t(R.string.ui_progress_answered_sub, periodReviewed),
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatCard(
                        eyebrow = t(R.string.ui_stat_accuracy),
                        value = acc,
                        valueSuffix = "%",
                        subtitle = t(R.string.ui_progress_weak_sub, stats.dueWeakCount),
                        accentSoft = stats.dueWeakCount > 0,
                        modifier = Modifier.weight(1f),
                        onClick = { if (stats.dueWeakCount > 0) onOpenWeakFlashcards() }
                    )
                }
            }

            // Actionable Weak Items Recovery Banner
            item(key = "stats_weak_recovery") {
                AnimatedVisibility(visible = stats.dueWeakCount > 0) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bentoPressable(scaleOnPress = 0.98f, onClick = onOpenWeakFlashcards),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.obsidianCard,
                        border = BorderStroke(1.dp, colors.brandOrangeBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                EyebrowTag(text = t(R.string.ui_stats_recovery_eyebrow), color = colors.brandOrange)
                                Text(
                                    text = t(R.string.ui_stats_recovery_title, stats.dueWeakCount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onDarkPrimary
                                )
                                Text(
                                    text = t(R.string.ui_stats_recovery_sub),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onDarkSecondary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Surface(shape = CircleShape, color = colors.brandOrange) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = t(R.string.ui_stats_drill_now),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF141418)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF141418),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Activity Chart + 7d/30d SlidingSegmentedPill
            item(key = "stats_chart_card") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column {
                            EyebrowTag(text = t(R.string.ui_progress_chart_eyebrow), color = colors.brandOrangeInk)
                            Text(
                                text = t(R.string.ui_progress_chart_sub),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                        SlidingSegmentedPill(
                            items = listOf(7, 30),
                            selected = periodDays,
                            labelProvider = { d -> if (d == 7) "7d" else "30d" },
                            onSelect = { periodDays = it }
                        )
                        SegmentedProgressChart(
                            points = points,
                            onEmptyCtaClick = onOpenQuickSession
                        )
                    }
                }
            }

            if (categories.isNotEmpty()) {
                item(key = "stats_mastery_hdr") {
                    EyebrowTag(text = t(R.string.ui_progress_cat_mastery))
                }
                items(categories, key = { it.id }) { cat ->
                    val animProgress by animateFloatAsState(
                        targetValue = cat.progress,
                        animationSpec = ObenkyoMotion.dataRevealSpec(),
                        label = "cat_progress_${cat.id}"
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bentoPressable(scaleOnPress = 0.98f) {
                                when {
                                    cat.id == "hiragana" -> onOpenKana(ScriptType.HIRAGANA)
                                    cat.id == "katakana" -> onOpenKana(ScriptType.KATAKANA)
                                    cat.id.startsWith("kanji_n") -> onOpenKanjiJlpt(cat.id.removePrefix("kanji_n").toIntOrNull() ?: 5)
                                    cat.id.startsWith("vocab_n") -> onOpenVocabJlpt(cat.id.removePrefix("vocab_n").toIntOrNull() ?: 5)
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = localizedCategoryLabel(cat),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${cat.masteredCount} / ${cat.totalCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = colors.brandOrangeInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
            }

            item(key = "stats_lists_hdr") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EyebrowTag(text = t(R.string.ui_progress_personal_lists))
                    NewListPillButton(onClick = { showCreateListDialog = true })
                }
            }

            if (personalLists.isEmpty()) {
                item(key = "stats_lists_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = t(R.string.ui_progress_lists_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            OutlinedButton(onClick = { showCreateListDialog = true }, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(t(R.string.ui_progress_create_list))
                            }
                        }
                    }
                }
            } else {
                items(personalLists, key = { it.id }) { list ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .bentoPressable { onOpenPersonalList(list) },
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(list.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                val typeLabel = t(if (list.listType == "KANJI") R.string.ui_mod_kanji else R.string.ui_mod_vocab)
                                Text(
                                    "$typeLabel · ${t(R.string.ui_launcher_items_chip, list.itemCount)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Row {
                                IconButton(onClick = { renameTarget = list }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = t(R.string.ui_rename), tint = colors.textSecondary)
                                }
                                IconButton(onClick = { scope.launch { repository.deletePersonalList(list.id) } }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = t(R.string.ui_delete), tint = colors.semanticErrorInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateListDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("KANJI") }
        AlertDialog(
            onDismissRequest = { showCreateListDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text(t(R.string.ui_progress_new_list_title), color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(t(R.string.ui_progress_list_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PillFilterRow(
                        items = listOf("KANJI", "VOCAB"),
                        selected = type,
                        labelProvider = { t(if (it == "KANJI") R.string.ui_progress_deck_kanji else R.string.ui_progress_deck_vocab) },
                        onSelect = { type = it }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            scope.launch { repository.createPersonalList(name.trim(), type) }
                            showCreateListDialog = false
                        }
                    }
                ) {
                    Text(t(R.string.ui_create), color = colors.brandOrangeInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateListDialog = false }) { Text(t(R.string.ui_cancel)) }
            }
        )
    }

    renameTarget?.let { target ->
        var editedName by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = colors.surfaceCard,
            title = { Text(t(R.string.ui_progress_rename_list_title), color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editedName.isNotBlank()) {
                            scope.launch { repository.renamePersonalList(target.id, editedName.trim()) }
                            renameTarget = null
                        }
                    }
                ) {
                    Text(t(R.string.ui_save), color = colors.brandOrangeInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(t(R.string.ui_cancel)) }
            }
        )
    }
}

@Composable
private fun NewListPillButton(onClick: () -> Unit) {
    val colors = ObenkyoTheme.colors
    Surface(
        modifier = Modifier.bentoPressable(onClick = onClick),
        shape = CircleShape,
        color = colors.brandOrangeSoft,
        border = BorderStroke(1.dp, colors.brandOrangeBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.brandOrangeInk)
            Text(t(R.string.ui_progress_new), style = MaterialTheme.typography.labelMedium, color = colors.brandOrangeInk)
        }
    }
}

@Composable
fun PersonalListDetailScreen(
    listId: Long,
    listName: String,
    listType: String,
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onOpenKanjiDetail: (String) -> Unit,
    onStartFlashcards: () -> Unit,
    onStartQuiz: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val scope = rememberCoroutineScope()

    var kanjis by remember { mutableStateOf<List<KanjiEntry>>(emptyList()) }
    var vocabs by remember { mutableStateOf<List<VocabEntry>>(emptyList()) }

    suspend fun reload() {
        if (listType == "KANJI") kanjis = repository.getKanjiByPersonalList(listId)
        else vocabs = repository.getVocabByPersonalList(listId)
    }

    LaunchedEffect(listId, listType) { reload() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
            }
            Column {
                val typeStr = t(if (listType == "KANJI") R.string.ui_mod_kanji else R.string.ui_mod_vocab)
                EyebrowTag(text = t(R.string.ui_list_detail_eyebrow, typeStr), color = colors.brandOrangeInk)
                Text(listName, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onStartFlashcards,
                enabled = kanjis.isNotEmpty() || vocabs.isNotEmpty(),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.brandOrangeSoft,
                    contentColor = colors.brandOrangeInk
                )
            ) {
                Icon(Icons.Rounded.Style, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(t(R.string.ui_flashcards))
            }
            Button(
                onClick = onStartQuiz,
                enabled = kanjis.isNotEmpty() || vocabs.isNotEmpty(),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.obsidianCard,
                    contentColor = colors.onDarkPrimary
                )
            ) {
                Icon(Icons.Rounded.Quiz, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(t(R.string.ui_quiz))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (listType == "KANJI") {
                items(kanjis, key = { it.char }) { k ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .bentoPressable { onOpenKanjiDetail(k.char) },
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(k.char, fontFamily = jpFont, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                                Text(k.activeMeaning, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MasteryLedBadge(led = k.masteryLed)
                                IconButton(onClick = { scope.launch { repository.toggleItemInList(listId, k.char); reload() } }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = t(R.string.ui_delete), tint = colors.semanticErrorInk)
                                }
                            }
                        }
                    }
                }
            } else {
                items(vocabs, key = { it.id }) { v ->
                    Surface(
                        modifier = Modifier.animateItem(),
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${v.kanji} (${v.reading})", fontFamily = jpFont, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text(v.activeMeaning, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                            IconButton(onClick = { scope.launch { repository.toggleItemInList(listId, v.id.toString()); reload() } }) {
                                Icon(Icons.Rounded.Delete, contentDescription = t(R.string.ui_delete), tint = colors.semanticErrorInk)
                            }
                        }
                    }
                }
            }
        }
    }
}
