package com.Obenkyo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.VocabEntry
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.MasteryLedBadge
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t

@Composable
fun VocabExplorerScreen(
    initialJlpt: Int,
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onStartFlashcards: (categoryParam: String, groupMode: String, personalListId: Long) -> Unit,
    onStartQuiz: (categoryParam: String, groupMode: String, personalListId: Long) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val personalLists by repository.personalListsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val vocabLists = remember(personalLists) { personalLists.filter { it.listType == "VOCAB" } }

    var selectedJlpt by remember { mutableIntStateOf(initialJlpt) }
    var usePersonal by remember { mutableStateOf(false) }
    var selectedListId by remember { mutableStateOf(-1L) }
    var filterQuery by remember { mutableStateOf("") }
    var words by remember { mutableStateOf<List<VocabEntry>>(emptyList()) }
    var bookmarkTarget by remember { mutableStateOf<VocabEntry?>(null) }

    LaunchedEffect(selectedJlpt, usePersonal, selectedListId, vocabLists) {
        words = if (usePersonal) {
            val id = selectedListId.takeIf { v -> vocabLists.any { it.id == v } }
                ?: vocabLists.firstOrNull()?.id ?: -1L
            selectedListId = id
            if (id > 0) repository.getVocabByPersonalList(id) else emptyList()
        } else {
            repository.getVocabByJlpt(selectedJlpt)
        }
    }

    val filtered = remember(words, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) words else words.filter { v ->
            v.kanji.contains(q, ignoreCase = true) ||
                v.reading.contains(q, ignoreCase = true) ||
                v.activeMeaning.contains(q, ignoreCase = true)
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
                    EyebrowTag(text = t(R.string.ui_vocab_eyebrow), color = colors.brandOrangeInk)
                    Text(
                        text = t(R.string.ui_vocab_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                }
            }
            Text(
                text = t(R.string.ui_vocab_words_count, filtered.size),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val scopeOptions = listOf(5, 4, 3, 2, 1, 0, -99)
            PillFilterRow(
                items = scopeOptions,
                selected = if (usePersonal) -99 else selectedJlpt,
                labelProvider = {
                    when (it) {
                        -99 -> t(R.string.ui_group_personal)
                        0 -> t(R.string.ui_vocab_general)
                        else -> "JLPT N$it"
                    }
                },
                onSelect = { lvl ->
                    if (lvl == -99) {
                        usePersonal = true
                    } else {
                        usePersonal = false
                        selectedJlpt = lvl
                    }
                }
            )

            if (usePersonal && vocabLists.isNotEmpty()) {
                val active = vocabLists.firstOrNull { it.id == selectedListId } ?: vocabLists.first()
                PillFilterRow(
                    items = vocabLists,
                    selected = active,
                    labelProvider = { "${it.name} (${it.itemCount})" },
                    onSelect = { selectedListId = it.id }
                )
            }

            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text(t(R.string.ui_vocab_filter_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onStartFlashcards(
                            selectedJlpt.toString(),
                            if (usePersonal) "PERSONAL" else "JLPT",
                            if (usePersonal) selectedListId else -1L
                        )
                    },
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
                    onClick = {
                        onStartQuiz(
                            selectedJlpt.toString(),
                            if (usePersonal) "PERSONAL" else "JLPT",
                            if (usePersonal) selectedListId else -1L
                        )
                    },
                    enabled = filtered.isNotEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.obsidianCard,
                        contentColor = colors.onDarkPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Keyboard, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(t(R.string.ui_vocab_drill))
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Text(
                    text = t(if (usePersonal) R.string.ui_vocab_empty_personal else R.string.ui_vocab_empty_filter),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { word ->
                    Surface(
                        modifier = Modifier.animateItem(),
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = word.kanji,
                                        fontFamily = jpFont,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.textPrimary
                                    )
                                    if (word.reading.isNotBlank() && word.reading != word.kanji) {
                                        Text(
                                            text = word.reading,
                                            fontFamily = jpFont,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.brandOrangeInk
                                        )
                                    }
                                }
                                Text(
                                    text = word.activeMeaning,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MasteryLedBadge(led = word.masteryLed)
                                IconButton(onClick = { bookmarkTarget = word }) {
                                    Icon(
                                        Icons.Rounded.BookmarkAdd,
                                        contentDescription = t(R.string.ui_save),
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

    bookmarkTarget?.let { w ->
        PersonalListPickerDialog(
            title = t(R.string.ui_list_save_title, w.kanji),
            listType = "VOCAB",
            itemKey = w.id.toString(),
            personalLists = vocabLists,
            repository = repository,
            onDismiss = { bookmarkTarget = null }
        )
    }
}
