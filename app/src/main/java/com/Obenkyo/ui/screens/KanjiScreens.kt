package com.Obenkyo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.db.ReferenceDatabase
import com.Obenkyo.data.model.KanjiDecompositionItem
import com.Obenkyo.data.model.KanjiEntry
import com.Obenkyo.data.model.KanjiGrouping
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.AnimatedKanjiStrokeCanvas
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.MasteryLedBadge
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.groupingLabel
import com.Obenkyo.ui.theme.t

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun KanjiExplorerScreen(
    initialGrouping: KanjiGrouping,
    initialBucket: Int,
    repository: ObenkyoRepository,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onStartFlashcards: (categoryParam: String, groupMode: String, personalListId: Long) -> Unit,
    onStartQuiz: (categoryParam: String, groupMode: String, personalListId: Long) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val personalLists by repository.personalListsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val kanjiLists = remember(personalLists) { personalLists.filter { it.listType == "KANJI" } }

    var grouping by remember { mutableStateOf(initialGrouping) }
    var bucket by remember { mutableIntStateOf(initialBucket) }
    var selectedListId by remember { mutableStateOf(-1L) }
    var filterQuery by remember { mutableStateOf("") }
    var kanjiList by remember { mutableStateOf<List<KanjiEntry>>(emptyList()) }

    LaunchedEffect(grouping, bucket, selectedListId, kanjiLists) {
        kanjiList = when (grouping) {
            KanjiGrouping.JLPT -> repository.getKanjiByJlpt(bucket.coerceIn(0, 5))
            KanjiGrouping.SCHOOL -> repository.getKanjiBySchool(bucket)
            KanjiGrouping.HEISIG -> repository.getKanjiByHeisigChapter(bucket.coerceIn(1, ReferenceDatabase.REMEMB_GROUPS.size))
            KanjiGrouping.MANIETTE -> repository.getKanjiByManietteChapter(bucket.coerceIn(1, ReferenceDatabase.MANIETTE_GROUPS.size))
            KanjiGrouping.PERSONAL -> {
                val targetId = selectedListId.takeIf { id -> kanjiLists.any { it.id == id } }
                    ?: kanjiLists.firstOrNull()?.id ?: -1L
                selectedListId = targetId
                if (targetId > 0) repository.getKanjiByPersonalList(targetId) else emptyList()
            }
        }
    }

    val filtered = remember(kanjiList, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) kanjiList else kanjiList.filter { k ->
            k.char.contains(q) ||
                k.activeMeaning.contains(q, ignoreCase = true) ||
                k.skip == q ||
                k.onReadings.any { it.contains(q) } ||
                k.kunReadings.any { it.contains(q) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
                }
                Column {
                    EyebrowTag(text = t(R.string.ui_kanji_eyebrow), color = colors.brandOrangeInk)
                    Text(
                        text = t(R.string.ui_m3_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                }
            }
            Text(
                text = t(R.string.ui_kanji_chars_count, filtered.size),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillFilterRow(
                items = KanjiGrouping.entries,
                selected = grouping,
                labelProvider = { groupingLabel(it) },
                onSelect = { newGroup ->
                    grouping = newGroup
                    bucket = when (newGroup) {
                        KanjiGrouping.JLPT -> 5
                        KanjiGrouping.SCHOOL -> 1
                        KanjiGrouping.HEISIG -> 1
                        KanjiGrouping.MANIETTE -> 1
                        KanjiGrouping.PERSONAL -> 1
                    }
                }
            )

            when (grouping) {
                KanjiGrouping.JLPT -> {
                    val levels = listOf(5, 4, 3, 2, 1, 0)
                    PillFilterRow(
                        items = levels,
                        selected = bucket,
                        labelProvider = { if (it == 0) t(R.string.ui_kanji_unlisted) else "JLPT N$it" },
                        onSelect = { bucket = it }
                    )
                }
                KanjiGrouping.SCHOOL -> {
                    val grades = listOf(1, 2, 3, 4, 5, 6, 8, 9)
                    PillFilterRow(
                        items = grades,
                        selected = bucket,
                        labelProvider = {
                            when (it) {
                                8 -> t(R.string.ui_kanji_secondary)
                                9 -> t(R.string.ui_kanji_jinmeiyo)
                                else -> t(R.string.ui_kanji_grade, it)
                            }
                        },
                        onSelect = { bucket = it }
                    )
                }
                KanjiGrouping.HEISIG -> {
                    val chapters = (1..ReferenceDatabase.REMEMB_GROUPS.size).toList()
                    PillFilterRow(
                        items = chapters,
                        selected = bucket,
                        labelProvider = { "RTK Ch.$it" },
                        onSelect = { bucket = it }
                    )
                }
                KanjiGrouping.MANIETTE -> {
                    val chapters = (1..ReferenceDatabase.MANIETTE_GROUPS.size).toList()
                    PillFilterRow(
                        items = chapters,
                        selected = bucket,
                        labelProvider = { "Maniette Ch.$it" },
                        onSelect = { bucket = it }
                    )
                }
                KanjiGrouping.PERSONAL -> {
                    if (kanjiLists.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.hairlineBorder)
                        ) {
                            Text(
                                text = t(R.string.ui_kanji_empty_personal),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        val active = kanjiLists.firstOrNull { it.id == selectedListId } ?: kanjiLists.first()
                        PillFilterRow(
                            items = kanjiLists,
                            selected = active,
                            labelProvider = { "${it.name} (${it.itemCount})" },
                            onSelect = { selectedListId = it.id }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text(t(R.string.ui_kanji_filter_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = filterQuery.isNotEmpty(),
                        enter = fadeIn() + scaleIn(initialScale = 0.7f),
                        exit = fadeOut() + scaleOut(targetScale = 0.7f)
                    ) {
                        IconButton(onClick = { filterQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = t(R.string.ui_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onStartFlashcards(bucket.toString(), grouping.name, selectedListId) },
                    enabled = filtered.isNotEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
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
                    onClick = { onStartQuiz(bucket.toString(), grouping.name, selectedListId) },
                    enabled = filtered.isNotEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.obsidianCard,
                        contentColor = colors.onDarkPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Draw, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(t(R.string.ui_kanji_draw_quiz))
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.char }) { entry ->
                with(sharedTransitionScope) {
                    Surface(
                        modifier = Modifier
                            .animateItem()
                            .bentoPressable { onOpenDetail(entry.char) },
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${entry.strokeCount}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                                MasteryLedBadge(led = entry.masteryLed)
                            }
                            Text(
                                text = entry.char,
                                fontFamily = jpFont,
                                fontSize = 32.sp,
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .sharedElement(
                                        sharedContentState = rememberSharedContentState("kanji_${entry.char}"),
                                        animatedVisibilityScope = animatedVisibilityScope
                                    )
                            )
                            Text(
                                text = entry.activeMeaning.ifBlank { t(R.string.ui_kanji_no_gloss) },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun KanjiDetailScreen(
    kanjiChar: String,
    repository: ObenkyoRepository,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onOpenComponentKanji: (String) -> Unit,
    onPracticeSingleDraw: (String) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val personalLists by repository.personalListsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var entry by remember { mutableStateOf<KanjiEntry?>(null) }
    var strokes by remember { mutableStateOf<List<StrokeSpec>>(emptyList()) }
    var components by remember { mutableStateOf<List<KanjiDecompositionItem>>(emptyList()) }

    var isPlaying by remember { mutableStateOf(true) }
    var visibleCount by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }
    var showBookmarkDialog by remember { mutableStateOf(false) }

    LaunchedEffect(kanjiChar) {
        entry = repository.getKanjiDetail(kanjiChar)
        strokes = repository.getKanjiStrokes(kanjiChar)
        components = repository.getKanjiDecompositions(kanjiChar)
        visibleCount = 0
        isPlaying = true
    }

    val current = entry
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                current?.let { MasteryLedBadge(led = it.masteryLed, showText = true) }
                IconButton(onClick = { showBookmarkDialog = true }) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = t(R.string.ui_save), tint = colors.brandOrangeInk)
                }
            }
        }

        if (current == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard
            ) {
                Text(
                    text = t(R.string.ui_kanji_loading, kanjiChar),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(20.dp)
                )
            }
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            with(sharedTransitionScope) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.brandOrangeSoft,
                    border = BorderStroke(1.dp, colors.brandOrangeBorder)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = current.char,
                            fontFamily = jpFont,
                            fontSize = 54.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState("kanji_${current.char}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EyebrowTag(
                    text = buildString {
                        if (current.jlpt > 0) append("JLPT N${current.jlpt}") else append(t(R.string.ui_kanji_unlisted))
                        append(" · ")
                        append(t(R.string.ui_kana_strokes_count, current.strokeCount))
                    },
                    color = colors.brandOrangeInk
                )
                Text(
                    text = current.activeMeaning.ifBlank { t(R.string.ui_kanji_meaning_unavailable) },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                if (current.skip.isNotBlank()) {
                    Text(
                        text = "SKIP ${current.skip} · ${if (current.freq > 0) "#${current.freq}" else "-"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedKanjiStrokeCanvas(
                strokes = strokes,
                isPlaying = isPlaying,
                playbackSpeed = speed,
                visibleStrokeCount = visibleCount,
                onStrokeCountAdvanced = { visibleCount = it },
                onPlaybackCompleted = { isPlaying = false },
                modifier = Modifier.fillMaxWidth(0.72f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = {
                        if (!isPlaying && visibleCount >= strokes.size) visibleCount = 0
                        isPlaying = !isPlaying
                    }
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = t(if (isPlaying) R.string.ui_pause else R.string.ui_play)
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        isPlaying = false
                        visibleCount = if (visibleCount < strokes.size) visibleCount + 1 else 1
                    }
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = t(R.string.ui_next_stroke))
                }
                FilledTonalIconButton(
                    onClick = {
                        visibleCount = 0
                        isPlaying = true
                    }
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = t(R.string.ui_replay))
                }
                listOf(0.7f to "0.7x", 1f to "1x", 1.5f to "1.5x").forEach { (valSpeed, label) ->
                    val active = speed == valSpeed
                    Surface(
                        modifier = Modifier.bentoPressable { speed = valSpeed },
                        shape = CircleShape,
                        color = if (active) colors.obsidianCard else colors.surfaceCard,
                        border = BorderStroke(1.dp, if (active) colors.obsidianBorder else colors.hairlineBorder)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) colors.onDarkPrimary else colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        Button(
            onClick = { onPracticeSingleDraw(current.char) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.brandOrange,
                contentColor = Color(0xFF141418)
            )
        ) {
            Icon(Icons.Rounded.Draw, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(t(R.string.ui_kanji_practice_writing, current.char), fontWeight = FontWeight.Bold)
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EyebrowTag(text = t(R.string.ui_kanji_readings), color = colors.textSecondary)
                Text(t(R.string.ui_kanji_on_kun_note), style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                if (current.onReadings.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        current.onReadings.forEach { reading ->
                            Surface(shape = CircleShape, color = colors.warmSandSoft, border = BorderStroke(1.dp, colors.warmSandBorder)) {
                                Text(
                                    text = reading,
                                    fontFamily = jpFont,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.warmSandInk,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                } else {
                    Text(t(R.string.ui_kanji_no_on), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }

                if (current.kunReadings.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        current.kunReadings.forEach { reading ->
                            Surface(shape = CircleShape, color = colors.brandOrangeSoft) {
                                Text(
                                    text = reading,
                                    fontFamily = jpFont,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.brandOrangeInk,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (components.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EyebrowTag(text = t(R.string.ui_kanji_components))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        components.forEach { comp ->
                            Surface(
                                modifier = Modifier.bentoPressable { onOpenComponentKanji(comp.char) },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surfaceSubtle,
                                border = BorderStroke(1.dp, colors.hairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(comp.char, fontFamily = jpFont, fontSize = 20.sp, color = colors.textPrimary)
                                    if (comp.meaning.isNotBlank()) {
                                        Text(
                                            comp.meaning.substringBefore(','),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EyebrowTag(text = t(R.string.ui_kanji_ref_indices))
                val metaLines = buildList {
                    if (current.school in 1..6) add(t(R.string.ui_kanji_grade, current.school))
                    else if (current.school == 8) add(t(R.string.ui_kanji_secondary))
                    if (current.rememb > 0) add("Heisig RTK #${current.rememb}")
                    if (current.maniette > 0) add("Maniette #${current.maniette}")
                    if (current.nelsonN.isNotBlank() && current.nelsonN != "0") add("Nelson: ${current.nelsonN}")
                    if (current.halpernNjecd > 0) add("NJECD: ${current.halpernNjecd}")
                    if (current.gakken > 0) add("Gakken: ${current.gakken}")
                }
                if (metaLines.isNotEmpty()) {
                    Text(
                        text = metaLines.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                current.meanings.forEach { (lang, gloss) ->
                    Text(
                        text = "${lang.uppercase()}: $gloss",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }

    if (showBookmarkDialog && current != null) {
        PersonalListPickerDialog(
            title = t(R.string.ui_list_save_to_title, current.char),
            listType = "KANJI",
            itemKey = current.char,
            personalLists = personalLists.filter { it.listType == "KANJI" },
            repository = repository,
            onDismiss = { showBookmarkDialog = false }
        )
    }
}
