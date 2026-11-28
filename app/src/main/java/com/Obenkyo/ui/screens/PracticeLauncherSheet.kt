package com.Obenkyo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.Obenkyo.R
import com.Obenkyo.data.model.PersonalListSummary
import com.Obenkyo.data.model.SelectionAlgorithm
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.model.TestInputMode
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.algorithmLabel
import com.Obenkyo.ui.theme.inputModeLabel
import com.Obenkyo.ui.theme.moduleLabel
import com.Obenkyo.ui.theme.t

enum class PracticeDelivery { FLASHCARDS, QUIZ }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeLauncherSheet(
    initialModule: StudyModule = StudyModule.KANJI,
    initialDelivery: PracticeDelivery = PracticeDelivery.QUIZ,
    defaultAlgorithm: SelectionAlgorithm = SelectionAlgorithm.WEIGHTED_RANDOM,
    defaultInputMode: TestInputMode = TestInputMode.MULTIPLE_CHOICE,
    defaultCount: Int = 10,
    personalLists: List<PersonalListSummary> = emptyList(),
    onDismiss: () -> Unit,
    onLaunchFlashcards: (module: StudyModule, categoryParam: String, groupMode: String, personalListId: Long, weakOnly: Boolean) -> Unit,
    onLaunchQuiz: (module: StudyModule, categoryParam: String, groupMode: String, inputMode: TestInputMode, algorithm: SelectionAlgorithm, count: Int, personalListId: Long) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val modules = listOf(
        StudyModule.HIRAGANA,
        StudyModule.KATAKANA,
        StudyModule.KANJI,
        StudyModule.VOCAB,
        StudyModule.PARTICLES,
        StudyModule.NUMBERS
    )

    var selectedModule by remember { mutableStateOf(initialModule.takeIf { it in modules } ?: StudyModule.KANJI) }
    var selectedDelivery by remember { mutableStateOf(initialDelivery) }
    var selectedJlpt by remember { mutableIntStateOf(5) }
    var selectedGroupMode by remember { mutableStateOf("JLPT") }
    var selectedInputMode by remember { mutableStateOf(defaultInputMode) }
    var selectedAlgorithm by remember { mutableStateOf(defaultAlgorithm) }
    var selectedCount by remember { mutableIntStateOf(defaultCount) }
    var selectedListId by remember { mutableStateOf<Long>(-1L) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.canvasBg,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EyebrowTag(text = t(R.string.ui_launcher_eyebrow), color = colors.brandOrangeInk)
            Text(
                text = t(R.string.ui_launcher_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    PracticeDelivery.FLASHCARDS to t(R.string.ui_flashcards),
                    PracticeDelivery.QUIZ to t(R.string.ui_launcher_test_drill)
                ).forEach { (delivery, label) ->
                    val active = selectedDelivery == delivery
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .bentoPressable { selectedDelivery = delivery },
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) colors.obsidianCard else colors.surfaceCard,
                        border = BorderStroke(1.dp, if (active) colors.obsidianBorder else colors.hairlineBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (active) colors.onDarkPrimary else colors.textPrimary
                            )
                        }
                    }
                }
            }

            EyebrowTag(text = t(R.string.ui_launcher_subject))
            PillFilterRow(
                items = modules,
                selected = selectedModule,
                labelProvider = { moduleLabel(it) },
                onSelect = {
                    selectedModule = it
                    selectedListId = -1L
                    if (it == StudyModule.VOCAB && selectedInputMode == TestInputMode.HANDWRITING_DRAW) {
                        selectedInputMode = TestInputMode.MULTIPLE_CHOICE
                    }
                }
            )

            if (selectedModule == StudyModule.KANJI || selectedModule == StudyModule.VOCAB) {
                EyebrowTag(text = t(R.string.ui_launcher_level_scope))
                val jlptLevels = listOf(5, 4, 3, 2, 1)
                PillFilterRow(
                    items = jlptLevels,
                    selected = if (selectedListId > 0) -1 else selectedJlpt,
                    labelProvider = { "JLPT N$it" },
                    onSelect = {
                        selectedJlpt = it
                        selectedGroupMode = "JLPT"
                        selectedListId = -1L
                    }
                )
                val matchingLists = personalLists.filter {
                    (selectedModule == StudyModule.KANJI && it.listType == "KANJI") ||
                        (selectedModule == StudyModule.VOCAB && it.listType == "VOCAB")
                }
                if (matchingLists.isNotEmpty()) {
                    PillFilterRow(
                        items = matchingLists,
                        selected = matchingLists.firstOrNull { it.id == selectedListId } ?: matchingLists.first().copy(id = -99L),
                        labelProvider = { "${it.name} (${it.itemCount})" },
                        onSelect = {
                            selectedListId = it.id
                            selectedGroupMode = "PERSONAL"
                        }
                    )
                }
            }

            if (selectedDelivery == PracticeDelivery.QUIZ) {
                EyebrowTag(text = t(R.string.ui_launcher_input_mode))
                val validModes = when (selectedModule) {
                    StudyModule.HIRAGANA, StudyModule.KATAKANA -> listOf(
                        TestInputMode.MULTIPLE_CHOICE,
                        TestInputMode.HANDWRITING_DRAW
                    )
                    StudyModule.KANJI -> TestInputMode.entries
                    StudyModule.VOCAB, StudyModule.NUMBERS -> listOf(
                        TestInputMode.MULTIPLE_CHOICE,
                        TestInputMode.KANA_KEYBOARD
                    )
                    else -> listOf(TestInputMode.MULTIPLE_CHOICE)
                }
                if (selectedInputMode !in validModes) {
                    selectedInputMode = validModes.first()
                }
                PillFilterRow(
                    items = validModes,
                    selected = selectedInputMode,
                    labelProvider = { inputModeLabel(it) },
                    onSelect = { selectedInputMode = it }
                )

                EyebrowTag(text = t(R.string.ui_launcher_algorithm))
                PillFilterRow(
                    items = listOf(
                        SelectionAlgorithm.WEIGHTED_RANDOM,
                        SelectionAlgorithm.RANDOM,
                        SelectionAlgorithm.EVERY_ONCE
                    ),
                    selected = selectedAlgorithm,
                    labelProvider = { algorithmLabel(it) },
                    onSelect = { selectedAlgorithm = it }
                )

                EyebrowTag(text = t(R.string.ui_launcher_question_count))
                PillFilterRow(
                    items = listOf(5, 10, 20, 30),
                    selected = selectedCount,
                    labelProvider = { t(R.string.ui_launcher_items_chip, it) },
                    onSelect = { selectedCount = it }
                )
            }

            Button(
                onClick = {
                    val cat = if (selectedModule == StudyModule.KANJI || selectedModule == StudyModule.VOCAB) {
                        selectedJlpt.toString()
                    } else {
                        "ALL"
                    }
                    if (selectedDelivery == PracticeDelivery.FLASHCARDS) {
                        onLaunchFlashcards(selectedModule, cat, selectedGroupMode, selectedListId, false)
                    } else {
                        onLaunchQuiz(
                            selectedModule,
                            cat,
                            selectedGroupMode,
                            selectedInputMode,
                            selectedAlgorithm,
                            selectedCount,
                            selectedListId
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.brandOrange,
                    contentColor = Color(0xFF141418)
                )
            ) {
                Text(
                    text = if (selectedDelivery == PracticeDelivery.FLASHCARDS) {
                        t(R.string.ui_launcher_open_deck)
                    } else {
                        t(R.string.ui_launcher_start_drill, selectedCount)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
