package com.Obenkyo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Obenkyo.R
import com.Obenkyo.data.model.KanjiGrouping
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.SelectionAlgorithm
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.model.TestInputMode
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.domain.DrawEvaluation
import com.Obenkyo.domain.DrawVerdict
import com.Obenkyo.domain.HandwritingRecognizer
import com.Obenkyo.domain.KanaConverter
import com.Obenkyo.domain.Point2D
import com.Obenkyo.domain.WeightedEngine
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.InteractiveDrawCanvas
import com.Obenkyo.ui.components.KanaTableKeyboard
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.motion.errorShake
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.inputModeLabel
import com.Obenkyo.ui.theme.moduleLabel
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.launch

data class QuizPromptItem(
    val itemType: String,
    val itemKey: String,
    val promptPrimary: String,
    val promptSecondary: String,
    val expectedDisplay: String,
    val expectedKanaTargets: List<String>,
    val expectedChoices: List<String>,
    val correctChoiceIndex: Int,
    val weight: Int,
    val strokes: List<StrokeSpec> = emptyList()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveTestScreen(
    moduleName: String,
    categoryParam: String,
    groupMode: String,
    inputModeCode: String,
    algorithmCode: String,
    questionCount: Int,
    personalListId: Long,
    focusKeysCsv: String,
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onDrillMissedFlashcards: (moduleName: String, missedKeysCsv: String) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val scope = rememberCoroutineScope()

    val module = remember(moduleName) { StudyModule.entries.firstOrNull { it.name == moduleName } ?: StudyModule.KANJI }
    val mode = remember(inputModeCode) { TestInputMode.entries.firstOrNull { it.code == inputModeCode } ?: TestInputMode.MULTIPLE_CHOICE }
    val algorithm = remember(algorithmCode) { SelectionAlgorithm.entries.firstOrNull { it.code == algorithmCode } ?: SelectionAlgorithm.WEIGHTED_RANDOM }

    var questions by remember { mutableStateOf<List<QuizPromptItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var currentIdx by remember { mutableIntStateOf(0) }
    var correctTotal by remember { mutableIntStateOf(0) }
    var answeredTotal by remember { mutableIntStateOf(0) }
    var sessionStartMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var sessionSaved by remember { mutableStateOf(false) }

    val missedKeys = remember { mutableStateListOf<String>() }
    var selectedChoice by remember { mutableIntStateOf(-1) }
    var kanaAnswer by remember { mutableStateOf("") }
    var gradedCorrect by remember { mutableStateOf<Boolean?>(null) }
    var gradedFeedback by remember { mutableStateOf("") }
    var shakeKey by remember { mutableIntStateOf(0) }

    val drawnStrokes = remember { mutableStateListOf<List<Point2D>>() }
    var drawEvaluation by remember { mutableStateOf<DrawEvaluation?>(null) }
    var showGhostGuide by remember { mutableStateOf(false) }

    var showQuitConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = !isLoading && questions.isNotEmpty() && currentIdx < questions.size && answeredTotal > 0) {
        showQuitConfirm = true
    }

    suspend fun buildQuiz() {
        isLoading = true
        val built = mutableListOf<QuizPromptItem>()
        val focusKeys = focusKeysCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }

        when (module) {
            StudyModule.HIRAGANA, StudyModule.KATAKANA -> {
                val script = if (module == StudyModule.HIRAGANA) ScriptType.HIRAGANA else ScriptType.KATAKANA
                val pool = repository.getKanaEntries(script).let { list ->
                    if (focusKeys.isNotEmpty()) list.filter { it.char in focusKeys }.ifEmpty { list } else list
                }
                val picks = selectItems(pool, questionCount, algorithm) { it.weight }
                for (item in picks) {
                    val distractors = pool.filter { it.char != item.char }.shuffled().take(3).map { it.romaji.lowercase() }
                    val choices = (distractors + item.romaji.lowercase()).shuffled()
                    val strokes = if (mode == TestInputMode.HANDWRITING_DRAW) repository.getKanaStrokes(item.char) else emptyList()
                    built.add(
                        QuizPromptItem(
                            itemType = module.code,
                            itemKey = item.char,
                            promptPrimary = if (mode == TestInputMode.HANDWRITING_DRAW) item.romaji.lowercase() else item.char,
                            promptSecondary = if (mode == TestInputMode.HANDWRITING_DRAW) "Romaji -> Kana" else "Kana -> Romaji",
                            expectedDisplay = "${item.char} (${item.romaji.lowercase()})",
                            expectedKanaTargets = listOf(item.char),
                            expectedChoices = choices,
                            correctChoiceIndex = choices.indexOf(item.romaji.lowercase()),
                            weight = item.weight,
                            strokes = strokes
                        )
                    )
                }
            }

            StudyModule.VOCAB -> {
                val pool = when {
                    focusKeys.isNotEmpty() -> repository.referenceDb.getVocabByIds(
                        focusKeys.mapNotNull { it.toIntOrNull() }, repository.activeLangCode()
                    )
                    groupMode == "PERSONAL" && personalListId > 0 -> repository.getVocabByPersonalList(personalListId)
                    else -> repository.getVocabByJlpt(categoryParam.toIntOrNull() ?: 5)
                }
                val picks = selectItems(pool, questionCount, algorithm) { it.weight }
                for (item in picks) {
                    val distractors = pool.filter { it.id != item.id }.shuffled().take(3).map { it.activeMeaning }
                    val choices = (distractors + item.activeMeaning).shuffled()
                    built.add(
                        QuizPromptItem(
                            itemType = StudyModule.VOCAB.code,
                            itemKey = item.id.toString(),
                            promptPrimary = item.kanji,
                            promptSecondary = if (mode == TestInputMode.KANA_KEYBOARD) "Kana" else item.reading,
                            expectedDisplay = "${item.kanji} (${item.reading}): ${item.activeMeaning}",
                            expectedKanaTargets = listOf(item.reading, item.kanji),
                            expectedChoices = choices,
                            correctChoiceIndex = choices.indexOf(item.activeMeaning),
                            weight = item.weight
                        )
                    )
                }
            }

            StudyModule.NUMBERS -> {
                val pool = repository.getLessons().numbers
                val picks = selectItems(pool, questionCount, algorithm) { 25 }
                for (item in picks) {
                    val answerText = "${item.kana} (${item.romaji})"
                    val distractors = pool.filter { it.code != item.code }.shuffled().take(3).map { "${it.kana} (${it.romaji})" }
                    val choices = (distractors + answerText).shuffled()
                    built.add(
                        QuizPromptItem(
                            itemType = StudyModule.NUMBERS.code,
                            itemKey = item.code,
                            promptPrimary = "${item.valueText} · ${item.kanji}",
                            promptSecondary = if (mode == TestInputMode.KANA_KEYBOARD) "Kana" else item.valueText,
                            expectedDisplay = answerText,
                            expectedKanaTargets = listOf(item.kana, item.altKana).filter { it.isNotBlank() },
                            expectedChoices = choices,
                            correctChoiceIndex = choices.indexOf(answerText),
                            weight = 25
                        )
                    )
                }
            }

            StudyModule.PARTICLES -> {
                val lessons = repository.getParticles()
                val candidates = mutableListOf<QuizPromptItem>()
                for (lesson in lessons) {
                    for (meaning in lesson.meanings) {
                        val sId = meaning.sentenceId.split(',').firstNotNullOfOrNull { it.trim().toIntOrNull() } ?: continue
                        val sentence = repository.getTatoebaById(sId) ?: continue
                        val blanked = sentence.rawPhrase
                            .replace("<${lesson.particleTag}>", " [ ___ ] ")
                            .replace("[", "").replace("]", "").replace("<", "").replace(">", "")
                        val opts = listOf("は", "が", "を", "に", "で", "と", "の", "も", "か", "よ")
                            .filter { it != lesson.particleTag }.shuffled().take(3) + lesson.particleTag
                        val choices = opts.shuffled()
                        candidates.add(
                            QuizPromptItem(
                                itemType = StudyModule.PARTICLES.code,
                                itemKey = lesson.particleTag,
                                promptPrimary = blanked,
                                promptSecondary = sentence.translationEn,
                                expectedDisplay = "${lesson.particleTag} (${lesson.title})",
                                expectedKanaTargets = listOf(lesson.particleTag),
                                expectedChoices = choices,
                                correctChoiceIndex = choices.indexOf(lesson.particleTag),
                                weight = 25
                            )
                        )
                    }
                }
                built.addAll(candidates.shuffled().take(questionCount))
            }

            else -> {
                val pool = when {
                    focusKeys.isNotEmpty() -> repository.referenceDb.getKanjiByChars(focusKeys, repository.activeLangCode())
                    groupMode == "PERSONAL" && personalListId > 0 -> repository.getKanjiByPersonalList(personalListId)
                    groupMode == KanjiGrouping.SCHOOL.name -> repository.getKanjiBySchool(categoryParam.toIntOrNull() ?: 1)
                    groupMode == KanjiGrouping.HEISIG.name -> repository.getKanjiByHeisigChapter(categoryParam.toIntOrNull() ?: 1)
                    groupMode == KanjiGrouping.MANIETTE.name -> repository.getKanjiByManietteChapter(categoryParam.toIntOrNull() ?: 1)
                    else -> repository.getKanjiByJlpt(categoryParam.toIntOrNull() ?: 5)
                }
                val picks = selectItems(pool, questionCount, algorithm) { it.weight }
                val choicePool = if (pool.size >= 4) pool else repository.getKanjiByJlpt(5)
                for (item in picks) {
                    val strokes = if (mode == TestInputMode.HANDWRITING_DRAW) repository.getKanjiStrokes(item.char) else emptyList()
                    val targetReading = (item.kunReadings + item.onReadings).map { it.substringBefore('.') }.filter { it.isNotBlank() }
                    val ansText = item.activeMeaning.ifBlank { item.char }
                    val distractors = choicePool.filter { it.char != item.char }.shuffled().take(3)
                        .map { it.activeMeaning.ifBlank { it.char } }
                    val choices = (distractors + ansText).shuffled()
                    built.add(
                        QuizPromptItem(
                            itemType = StudyModule.KANJI.code,
                            itemKey = item.char,
                            promptPrimary = when (mode) {
                                TestInputMode.HANDWRITING_DRAW -> item.activeMeaning.ifBlank { item.char }
                                else -> item.char
                            },
                            promptSecondary = when (mode) {
                                TestInputMode.HANDWRITING_DRAW -> "${item.kunReadings.take(2).joinToString(" ")} (${item.strokeCount})"
                                TestInputMode.KANA_KEYBOARD -> ansText
                                else -> ""
                            },
                            expectedDisplay = "${item.char} (${(item.kunReadings + item.onReadings).take(2).joinToString(", ")}) · $ansText",
                            expectedKanaTargets = targetReading.ifEmpty { listOf(item.char) },
                            expectedChoices = choices,
                            correctChoiceIndex = choices.indexOf(ansText),
                            weight = item.weight,
                            strokes = strokes
                        )
                    )
                }
            }
        }

        questions = built
        currentIdx = 0
        correctTotal = 0
        answeredTotal = 0
        missedKeys.clear()
        selectedChoice = -1
        kanaAnswer = ""
        gradedCorrect = null
        gradedFeedback = ""
        drawnStrokes.clear()
        drawEvaluation = null
        showGhostGuide = false
        sessionSaved = false
        sessionStartMs = System.currentTimeMillis()
        isLoading = false
    }

    LaunchedEffect(moduleName, categoryParam, groupMode, inputModeCode, algorithmCode, questionCount, personalListId, focusKeysCsv) {
        buildQuiz()
    }

    val isFinished = !isLoading && (questions.isEmpty() || currentIdx >= questions.size)
    LaunchedEffect(isFinished) {
        if (isFinished && !sessionSaved && answeredTotal > 0) {
            sessionSaved = true
            val secs = ((System.currentTimeMillis() - sessionStartMs) / 1000L).toInt().coerceAtLeast(1)
            repository.recordSession(module, answeredTotal, correctTotal, secs)
        }
    }

    fun recordGrade(item: QuizPromptItem, isCorrect: Boolean, feedbackMsg: String) {
        if (gradedCorrect != null) return
        gradedCorrect = isCorrect
        gradedFeedback = feedbackMsg
        answeredTotal++
        if (isCorrect) {
            correctTotal++
        } else {
            missedKeys.add(item.itemKey)
            shakeKey++
        }
        scope.launch {
            repository.recordItemReview(item.itemType, item.itemKey, isCorrect)
        }
    }

    fun advanceQuestion() {
        selectedChoice = -1
        kanaAnswer = ""
        gradedCorrect = null
        gradedFeedback = ""
        drawnStrokes.clear()
        drawEvaluation = null
        showGhostGuide = false
        currentIdx++
    }

    val res = com.Obenkyo.ui.theme.LocalAppResources.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (!isFinished && answeredTotal > 0) showQuitConfirm = true else onBack()
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
                }
                Column {
                    EyebrowTag(text = "${moduleLabel(module)} · ${inputModeLabel(mode)}", color = colors.brandOrangeInk)
                    Text(
                        text = if (questions.isEmpty()) t(R.string.ui_quiz) else t(R.string.ui_test_question, (currentIdx + 1).coerceAtMost(questions.size), questions.size),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
            }
            Text(
                text = t(R.string.ui_test_correct_count, correctTotal, answeredTotal),
                style = MaterialTheme.typography.labelLarge,
                color = colors.semanticSuccessInk
            )
        }

        if (questions.isNotEmpty()) {
            LinearProgressIndicator(
                progress = { (currentIdx.toFloat() / questions.size.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = colors.brandOrange,
                trackColor = colors.surfaceSubtle,
                strokeCap = StrokeCap.Round
            )
        }

        if (isLoading) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceCard
            ) {
                Text(
                    text = t(R.string.ui_test_preparing),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else if (isFinished) {
            val acc = if (answeredTotal > 0) (correctTotal * 100 / answeredTotal) else 0
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EyebrowTag(text = t(R.string.ui_test_complete), color = colors.brandOrangeInk)
                    Text(
                        text = if (questions.isEmpty()) t(R.string.ui_test_no_questions) else t(R.string.ui_test_score, correctTotal, answeredTotal, acc),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary
                    )
                    if (missedKeys.isNotEmpty()) {
                        Text(
                            text = t(R.string.ui_test_missed_note, missedKeys.distinct().joinToString(" ")),
                            fontFamily = jpFont,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary
                        )
                        Button(
                            onClick = { onDrillMissedFlashcards(module.name, missedKeys.distinct().joinToString(",")) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brandOrange,
                                contentColor = Color(0xFF141418)
                            )
                        ) {
                            Text(t(R.string.ui_test_drill_missed), fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { scope.launch { buildQuiz() } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(t(R.string.ui_retry))
                        }
                        Button(
                            onClick = onBack,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.obsidianCard,
                                contentColor = colors.onDarkPrimary
                            )
                        ) {
                            Text(t(R.string.ui_done))
                        }
                    }
                }
            }
        } else {
            val q = questions[currentIdx]
            Surface(
                modifier = Modifier.fillMaxWidth().errorShake(shakeKey),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = q.promptPrimary,
                        fontFamily = jpFont,
                        fontSize = if (q.promptPrimary.length <= 3) 56.sp else 22.sp,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (q.promptSecondary.isNotBlank()) {
                        Text(
                            text = q.promptSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            when {
                mode == TestInputMode.HANDWRITING_DRAW && (module == StudyModule.KANJI || module == StudyModule.HIRAGANA || module == StudyModule.KATAKANA) -> {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        InteractiveDrawCanvas(
                            drawnStrokes = drawnStrokes,
                            templateStrokes = q.strokes,
                            showGhostGuide = showGhostGuide,
                            strokeFeedback = drawEvaluation?.strokeFeedback,
                            enabled = gradedCorrect == null,
                            modifier = Modifier.fillMaxWidth(0.84f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (drawnStrokes.isNotEmpty() && gradedCorrect == null) drawnStrokes.removeLast() },
                            enabled = drawnStrokes.isNotEmpty() && gradedCorrect == null,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(t(R.string.ui_undo))
                        }
                        OutlinedButton(
                            onClick = { if (gradedCorrect == null) drawnStrokes.clear() },
                            enabled = drawnStrokes.isNotEmpty() && gradedCorrect == null,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Clear, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(t(R.string.ui_clear))
                        }
                        FilledTonalButton(
                            onClick = { showGhostGuide = !showGhostGuide },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(t(if (showGhostGuide) R.string.ui_hide else R.string.ui_hint))
                        }
                    }

                    if (gradedCorrect == null) {
                        Button(
                            onClick = {
                                val eval = HandwritingRecognizer.evaluate(drawnStrokes, q.strokes)
                                drawEvaluation = eval
                                val msg = when (eval.verdict) {
                                    DrawVerdict.PERFECT -> res.getString(R.string.ui_test_verdict_perfect, q.expectedDisplay)
                                    DrawVerdict.ORDER_ERROR -> res.getString(R.string.ui_test_verdict_order, q.expectedDisplay)
                                    DrawVerdict.DIRECTION_ERROR -> res.getString(R.string.ui_test_verdict_dir, q.expectedDisplay)
                                    DrawVerdict.STROKE_COUNT_ERROR -> res.getString(
                                        R.string.ui_test_verdict_count,
                                        eval.expectedCount,
                                        eval.drawnCount,
                                        q.expectedDisplay
                                    )
                                    DrawVerdict.RECOGNITION_ERROR -> res.getString(R.string.ui_test_verdict_shape, q.expectedDisplay)
                                }
                                recordGrade(q, eval.isPass, msg)
                            },
                            enabled = drawnStrokes.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brandOrange,
                                contentColor = Color(0xFF141418)
                            )
                        ) {
                            Text(
                                text = t(R.string.ui_test_verify_strokes, drawnStrokes.size, q.strokes.size.coerceAtLeast(1)),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (gradedCorrect == false && drawEvaluation?.verdict == DrawVerdict.RECOGNITION_ERROR) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    repository.recordItemReview(q.itemType, q.itemKey, isCorrect = true)
                                }
                                correctTotal++
                                missedKeys.remove(q.itemKey)
                                gradedCorrect = true
                                gradedFeedback = res.getString(R.string.ui_test_verdict_perfect, q.expectedDisplay)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(t(R.string.ui_test_appeal))
                        }
                    }
                }

                mode == TestInputMode.KANA_KEYBOARD && (module == StudyModule.KANJI || module == StudyModule.VOCAB || module == StudyModule.NUMBERS) -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceSubtle,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Text(
                            text = kanaAnswer.ifBlank { t(R.string.ui_test_kana_placeholder) },
                            fontFamily = jpFont,
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (kanaAnswer.isBlank()) colors.textSecondary else colors.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }

                    if (gradedCorrect == null) {
                        KanaTableKeyboard(
                            onAppendKana = { kanaAnswer += it },
                            onBackspace = { if (kanaAnswer.isNotEmpty()) kanaAnswer = kanaAnswer.dropLast(1) },
                            onSubmit = {
                                val normalizedAns = KanaConverter.katakanaToHiragana(kanaAnswer.trim())
                                val matched = q.expectedKanaTargets.any { target ->
                                    KanaConverter.katakanaToHiragana(target.trim()) == normalizedAns
                                }
                                recordGrade(q, matched, q.expectedDisplay)
                            }
                        )
                    }
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        q.expectedChoices.forEachIndexed { idx, choice ->
                            val isChosen = selectedChoice == idx
                            val isRight = idx == q.correctChoiceIndex
                            val reveal = gradedCorrect != null
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .bentoPressable(enabled = !reveal) {
                                        selectedChoice = idx
                                        recordGrade(q, isRight, q.expectedDisplay)
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = when {
                                    reveal && isRight -> colors.semanticSuccess.copy(alpha = 0.18f)
                                    reveal && isChosen && !isRight -> colors.semanticError.copy(alpha = 0.16f)
                                    else -> colors.surfaceCard
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        reveal && isRight -> colors.semanticSuccess
                                        reveal && isChosen && !isRight -> colors.semanticError
                                        else -> colors.hairlineBorder
                                    }
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = choice,
                                        fontFamily = jpFont,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (gradedCorrect != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = if (gradedCorrect == true) colors.semanticSuccess.copy(alpha = 0.14f) else colors.semanticError.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = gradedFeedback,
                        fontFamily = jpFont,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (gradedCorrect == true) colors.semanticSuccessInk else colors.semanticErrorInk,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Button(
                    onClick = ::advanceQuestion,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.obsidianCard,
                        contentColor = colors.onDarkPrimary
                    )
                ) {
                    Text(
                        text = t(if (currentIdx + 1 >= questions.size) R.string.ui_test_finish_save else R.string.ui_test_next_q),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showQuitConfirm) {
        AlertDialog(
            onDismissRequest = { showQuitConfirm = false },
            containerColor = colors.surfaceCard,
            title = { Text(t(R.string.ui_test_exit_title), color = colors.textPrimary) },
            text = {
                Text(
                    t(R.string.ui_test_exit_msg, correctTotal, answeredTotal),
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showQuitConfirm = false
                        scope.launch {
                            val secs = ((System.currentTimeMillis() - sessionStartMs) / 1000L).toInt().coerceAtLeast(1)
                            repository.recordSession(module, answeredTotal, correctTotal, secs)
                            onBack()
                        }
                    }
                ) {
                    Text(t(R.string.ui_test_save_exit), color = colors.brandOrangeInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuitConfirm = false }) {
                    Text(t(R.string.ui_test_keep_going), color = colors.textSecondary)
                }
            }
        )
    }
}

private fun <T> selectItems(
    pool: List<T>,
    count: Int,
    algorithm: SelectionAlgorithm,
    weightOf: (T) -> Int
): List<T> {
    if (pool.isEmpty()) return emptyList()
    return when (algorithm) {
        SelectionAlgorithm.RANDOM -> List(count.coerceAtMost(pool.size)) { pool.random() }
        SelectionAlgorithm.EVERY_ONCE,
        SelectionAlgorithm.EVERY_CORRECT_ONCE -> pool.shuffled().take(count)
        SelectionAlgorithm.WEIGHTED_RANDOM,
        SelectionAlgorithm.CONTINUOUS -> {
            val out = mutableListOf<T>()
            val remaining = pool.toMutableList()
            val target = count.coerceAtMost(pool.size)
            while (out.size < target && remaining.isNotEmpty()) {
                val picked = WeightedEngine.pickWeightedItem(remaining, weightOf) ?: break
                out.add(picked)
                remaining.remove(picked)
            }
            out
        }
    }
}
