package com.Obenkyo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.PersonalListSummary
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.SearchHit
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GlobalSearchScreen(
    initialQuery: String,
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onOpenKanji: (String) -> Unit,
    onOpenKana: (ScriptType) -> Unit,
    onOpenGrammar: (String, String) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val personalLists by repository.personalListsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var query by remember { mutableStateOf(initialQuery) }
    var filterKey by remember { mutableStateOf("ALL") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var vocabBookmarkTarget by remember { mutableStateOf<SearchHit.VocabHit?>(null) }
    var bookmarkNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            hits = emptyList()
            return@LaunchedEffect
        }
        delay(180)
        hits = repository.globalSearch(query)
    }

    val filtered = remember(hits, filterKey) {
        when (filterKey) {
            "KANA" -> hits.filterIsInstance<SearchHit.KanaHit>()
            "KANJI" -> hits.filterIsInstance<SearchHit.KanjiHit>()
            "VOCAB" -> hits.filterIsInstance<SearchHit.VocabHit>()
            "GRAMMAR" -> hits.filterIsInstance<SearchHit.GrammarHit>()
            else -> hits
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(t(R.string.ui_search_placeholder)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = fadeIn() + scaleIn(initialScale = 0.7f),
                        exit = fadeOut() + scaleOut(targetScale = 0.7f)
                    ) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = t(R.string.ui_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f)
            )
        }

        PillFilterRow(
            items = listOf("ALL", "KANJI", "VOCAB", "KANA", "GRAMMAR"),
            selected = filterKey,
            labelProvider = { key ->
                when (key) {
                    "KANJI" -> t(R.string.ui_mod_kanji)
                    "VOCAB" -> t(R.string.ui_mod_vocab)
                    "KANA" -> "Kana"
                    "GRAMMAR" -> t(R.string.ui_mod_grammar)
                    else -> t(R.string.ui_search_all)
                }
            },
            onSelect = { filterKey = it }
        )

        bookmarkNotice?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.brandOrangeSoft,
                border = BorderStroke(1.dp, colors.brandOrangeBorder)
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.brandOrangeInk,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        if (query.isBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EyebrowTag(text = t(R.string.ui_search_intro_eyebrow))
                    Text(
                        text = t(R.string.ui_search_intro_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else if (filtered.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Text(
                    text = t(R.string.ui_search_empty, query),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.key }) { hit ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .bentoPressable {
                                when (hit) {
                                    is SearchHit.KanjiHit -> onOpenKanji(hit.entry.char)
                                    is SearchHit.KanaHit -> onOpenKana(hit.entry.script)
                                    is SearchHit.GrammarHit -> onOpenGrammar(hit.lesson.rawName, hit.lesson.title)
                                    is SearchHit.VocabHit -> vocabBookmarkTarget = hit
                                }
                            },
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
                                Text(
                                    text = hit.primary,
                                    fontFamily = jpFont,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = hit.secondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.surfaceSubtle
                                ) {
                                    Text(
                                        text = hit.badge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (hit is SearchHit.VocabHit) {
                                    IconButton(onClick = { vocabBookmarkTarget = hit }) {
                                        Icon(
                                            imageVector = Icons.Rounded.BookmarkAdd,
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
    }

    vocabBookmarkTarget?.let { target ->
        PersonalListPickerDialog(
            title = t(R.string.ui_list_save_title, target.entry.kanji),
            listType = "VOCAB",
            itemKey = target.entry.id.toString(),
            personalLists = personalLists.filter { it.listType == "VOCAB" },
            repository = repository,
            onDismiss = { vocabBookmarkTarget = null },
            onMessage = { bookmarkNotice = it }
        )
    }
}

@Composable
fun PersonalListPickerDialog(
    title: String,
    listType: String,
    itemKey: String,
    personalLists: List<PersonalListSummary>,
    repository: ObenkyoRepository,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val colors = ObenkyoTheme.colors
    val scope = rememberCoroutineScope()
    var memberIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var newListName by remember { mutableStateOf("") }

    LaunchedEffect(itemKey, listType) {
        memberIds = repository.getListsContainingItem(listType, itemKey)
    }

    val addedFmt = t(R.string.ui_list_added, "%s")
    val removedFmt = t(R.string.ui_list_removed, "%s")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard,
        title = { Text(title, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                personalLists.forEach { list ->
                    val checked = list.id in memberIds
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bentoPressable {
                                scope.launch {
                                    val added = repository.toggleItemInList(list.id, itemKey)
                                    memberIds = repository.getListsContainingItem(listType, itemKey)
                                    onMessage(
                                        if (added) addedFmt.format(list.name) else removedFmt.format(list.name)
                                    )
                                }
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (checked) colors.brandOrangeSoft else colors.surfaceSubtle,
                        border = BorderStroke(1.dp, if (checked) colors.brandOrangeBorder else colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(list.name, color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (checked) t(R.string.ui_list_saved_status) else t(R.string.ui_list_add_status),
                                color = if (checked) colors.brandOrangeInk else colors.textSecondary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    label = { Text(t(R.string.ui_list_create_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = newListName.trim()
                    if (trimmed.isNotEmpty()) {
                        scope.launch {
                            val newId = repository.createPersonalList(trimmed, listType)
                            if (newId > 0) {
                                repository.toggleItemInList(newId, itemKey)
                                onMessage(addedFmt.format(trimmed))
                            }
                            onDismiss()
                        }
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(
                    text = if (newListName.isNotBlank()) t(R.string.ui_list_create_save) else t(R.string.ui_done),
                    color = colors.brandOrangeInk
                )
            }
        }
    )
}
