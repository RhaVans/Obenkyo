package com.Obenkyo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.KanaEntry
import com.Obenkyo.data.model.KanaGroup
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.data.settings.AppSettings
import com.Obenkyo.domain.KanaConverter
import com.Obenkyo.ui.components.AnimatedKanjiStrokeCanvas
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.MasteryLedBadge
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanaTableScreen(
    initialScript: ScriptType,
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onStartFlashcards: (StudyModule) -> Unit,
    onStartQuiz: (StudyModule) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

    var script by remember { mutableStateOf(initialScript) }
    var groupFilter by remember { mutableStateOf(KanaGroup.GOJUON) }
    var entries by remember { mutableStateOf<List<KanaEntry>>(emptyList()) }
    var inspectedEntry by remember { mutableStateOf<KanaEntry?>(null) }
    var inspectedStrokes by remember { mutableStateOf<List<StrokeSpec>>(emptyList()) }

    LaunchedEffect(script) {
        entries = repository.getKanaEntries(script)
    }

    LaunchedEffect(inspectedEntry) {
        val target = inspectedEntry
        inspectedStrokes = if (target != null) repository.getKanaStrokes(target.char) else emptyList()
    }

    val filtered = remember(entries, groupFilter) {
        entries.filter { it.group == groupFilter }
    }
    val columns = if (groupFilter == KanaGroup.YOON) 3 else 5
    val activeModule = if (script == ScriptType.HIRAGANA) StudyModule.HIRAGANA else StudyModule.KATAKANA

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
                    EyebrowTag(text = t(R.string.ui_kana_eyebrow), color = colors.brandOrangeInk)
                    Text(
                        text = t(if (script == ScriptType.HIRAGANA) R.string.ui_mod_hiragana else R.string.ui_mod_katakana),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.bentoPressable {
                        script = if (script == ScriptType.HIRAGANA) ScriptType.KATAKANA else ScriptType.HIRAGANA
                    },
                    shape = CircleShape,
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Text(
                        text = if (script == ScriptType.HIRAGANA) {
                            "ア ${t(R.string.ui_mod_katakana)}"
                        } else {
                            "あ ${t(R.string.ui_mod_hiragana)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillFilterRow(
                items = listOf(KanaGroup.GOJUON, KanaGroup.DAKUTEN, KanaGroup.YOON),
                selected = groupFilter,
                labelProvider = { grp ->
                    when (grp) {
                        KanaGroup.GOJUON -> t(R.string.ui_kana_gojuon)
                        KanaGroup.DAKUTEN -> t(R.string.ui_kana_dakuten)
                        KanaGroup.YOON -> t(R.string.ui_kana_yoon)
                    }
                },
                onSelect = { groupFilter = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onStartFlashcards(activeModule) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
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
                    onClick = { onStartQuiz(activeModule) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.obsidianCard,
                        contentColor = colors.onDarkPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Draw, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(t(R.string.ui_kana_practice_quiz))
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { "${it.script}_${it.code}_${it.char}" }) { item ->
                Surface(
                    modifier = Modifier
                        .aspectRatio(if (columns == 3) 1.35f else 0.92f)
                        .bentoPressable { inspectedEntry = item },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        MasteryLedBadge(
                            led = item.masteryLed,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = item.char,
                                fontFamily = jpFont,
                                fontSize = if (columns == 3) 22.sp else 26.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary
                            )
                            if (settings.showRomaji) {
                                Text(
                                    text = item.romaji.lowercase(),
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

    inspectedEntry?.let { entry ->
        var isPlaying by remember(entry) { mutableStateOf(true) }
        var visibleCount by remember(entry, inspectedStrokes) { mutableIntStateOf(inspectedStrokes.size) }

        LaunchedEffect(inspectedStrokes) {
            visibleCount = 0
            isPlaying = inspectedStrokes.isNotEmpty()
        }

        ModalBottomSheet(
            onDismissRequest = { inspectedEntry = null },
            containerColor = colors.canvasBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        EyebrowTag(
                            text = t(if (entry.script == ScriptType.HIRAGANA) R.string.ui_kana_guide_hira else R.string.ui_kana_guide_kata),
                            color = colors.brandOrangeInk
                        )
                        val twin = if (entry.script == ScriptType.HIRAGANA) {
                            KanaConverter.hiraganaToKatakana(entry.char)
                        } else {
                            KanaConverter.katakanaToHiragana(entry.char)
                        }
                        Text(
                            text = t(R.string.ui_kana_twin_label, entry.char, entry.romaji.lowercase(), twin),
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = jpFont,
                            color = colors.textPrimary
                        )
                    }
                    MasteryLedBadge(led = entry.masteryLed, showText = true)
                }

                AnimatedKanjiStrokeCanvas(
                    strokes = inspectedStrokes,
                    isPlaying = isPlaying,
                    playbackSpeed = 1f,
                    visibleStrokeCount = visibleCount,
                    onStrokeCountAdvanced = { visibleCount = it },
                    onPlaybackCompleted = { isPlaying = false },
                    modifier = Modifier.fillMaxWidth(0.68f)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            if (!isPlaying && visibleCount >= inspectedStrokes.size) visibleCount = 0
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
                            visibleCount = 0
                            isPlaying = true
                        }
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = t(R.string.ui_replay))
                    }
                    Text(
                        text = t(R.string.ui_kana_strokes_count, inspectedStrokes.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                OutlinedButton(
                    onClick = {
                        inspectedEntry = null
                        onStartQuiz(activeModule)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        t(
                            R.string.ui_kana_drill_btn,
                            t(if (script == ScriptType.HIRAGANA) R.string.ui_mod_hiragana else R.string.ui_mod_katakana)
                        )
                    )
                }
            }
        }
    }
}
