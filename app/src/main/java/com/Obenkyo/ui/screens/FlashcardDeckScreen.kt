package com.Obenkyo.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.ItemWeightRecord
import com.Obenkyo.data.model.KanjiGrouping
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.data.settings.AppSettings
import com.Obenkyo.domain.KanaConverter
import com.Obenkyo.ui.components.AnimatedKanjiStrokeCanvas
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalHapticsEnabled
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.moduleLabel
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class FlashcardItem(
    val itemType: String,
    val itemKey: String,
    val badge: String,
    val frontTerm: String,
    val subTerm: String,
    val meaning: String,
    val romajiHint: String = "",
    val supportsStrokes: Boolean = false,
    val isKanjiStroke: Boolean = false,
    val weight: Int = 25
)

private data class UndoStep(
    val cardIndex: Int,
    val item: FlashcardItem,
    val wasKnown: Boolean,
    val prevWeightRecord: ItemWeightRecord?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardDeckScreen(
    moduleName: String,
    categoryParam: String,
    groupMode: String,
    personalListId: Long,
    weakOnly: Boolean,
    repository: ObenkyoRepository,
    onBack: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

    val module = remember(moduleName) {
        StudyModule.entries.firstOrNull { it.name == moduleName } ?: StudyModule.KANJI
    }

    var deck by remember { mutableStateOf<List<FlashcardItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var knownCount by remember { mutableIntStateOf(0) }
    var againCount by remember { mutableIntStateOf(0) }
    val againQueue = remember { mutableStateListOf<FlashcardItem>() }
    val undoHistory = remember { mutableStateListOf<UndoStep>() }
    var startTimeMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var sessionSaved by remember { mutableStateOf(false) }

    var frontTermFirst by remember { mutableStateOf(true) }
    var showRomaji by remember { mutableStateOf(settings.showRomaji) }
    var prioritizeWeak by remember { mutableStateOf(weakOnly) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var strokePreviewTarget by remember { mutableStateOf<FlashcardItem?>(null) }
    var previewStrokes by remember { mutableStateOf<List<StrokeSpec>>(emptyList()) }

    LaunchedEffect(settings.showRomaji) {
        showRomaji = settings.showRomaji
    }

    suspend fun buildDeck(weakPriority: Boolean) {
        isLoading = true
        val raw = when (module) {
            StudyModule.HIRAGANA -> repository.getKanaEntries(ScriptType.HIRAGANA).map {
                FlashcardItem(
                    itemType = StudyModule.HIRAGANA.code,
                    itemKey = it.char,
                    badge = "Hiragana · ${it.group.name.lowercase()}",
                    frontTerm = it.char,
                    subTerm = it.romaji.lowercase(),
                    meaning = it.romaji.lowercase(),
                    romajiHint = it.romaji.lowercase(),
                    supportsStrokes = true,
                    isKanjiStroke = false,
                    weight = it.weight
                )
            }
            StudyModule.KATAKANA -> repository.getKanaEntries(ScriptType.KATAKANA).map {
                FlashcardItem(
                    itemType = StudyModule.KATAKANA.code,
                    itemKey = it.char,
                    badge = "Katakana · ${it.group.name.lowercase()}",
                    frontTerm = it.char,
                    subTerm = it.romaji.lowercase(),
                    meaning = it.romaji.lowercase(),
                    romajiHint = it.romaji.lowercase(),
                    supportsStrokes = true,
                    isKanjiStroke = false,
                    weight = it.weight
                )
            }
            StudyModule.VOCAB -> {
                val words = when {
                    weakPriority && personalListId <= 0 -> {
                        val weak = repository.getWeakVocab()
                        if (weak.isNotEmpty()) weak else repository.getVocabByJlpt(5)
                    }
                    groupMode == "PERSONAL" && personalListId > 0 -> repository.getVocabByPersonalList(personalListId)
                    else -> repository.getVocabByJlpt(categoryParam.toIntOrNull() ?: 5)
                }
                words.take(40).map {
                    FlashcardItem(
                        itemType = StudyModule.VOCAB.code,
                        itemKey = it.id.toString(),
                        badge = if (it.jlpt > 0) "JLPT N${it.jlpt}" else "Vocab",
                        frontTerm = it.kanji,
                        subTerm = it.reading,
                        meaning = it.activeMeaning,
                        romajiHint = KanaConverter.kanaToRomaji(it.reading),
                        weight = it.weight
                    )
                }
            }
            StudyModule.NUMBERS -> {
                repository.getLessons().numbers.map {
                    FlashcardItem(
                        itemType = StudyModule.NUMBERS.code,
                        itemKey = it.code,
                        badge = it.valueText,
                        frontTerm = it.kanji,
                        subTerm = it.kana,
                        meaning = "${it.valueText} (${it.romaji})",
                        romajiHint = it.romaji,
                        weight = 25
                    )
                }
            }
            StudyModule.PARTICLES -> {
                repository.getParticles().map {
                    FlashcardItem(
                        itemType = StudyModule.PARTICLES.code,
                        itemKey = it.particleTag,
                        badge = it.particleTag,
                        frontTerm = it.particleTag,
                        subTerm = it.title,
                        meaning = it.meanings.firstOrNull { m -> m.explanation.isNotBlank() }?.explanation ?: it.title,
                        weight = 25
                    )
                }
            }
            else -> {
                val kanjis = when {
                    categoryParam.contains(",") || (categoryParam.length == 1 && !categoryParam[0].isDigit()) -> {
                        repository.referenceDb.getKanjiByChars(
                            categoryParam.split(',').filter { it.isNotBlank() },
                            repository.activeLangCode()
                        )
                    }
                    weakPriority && personalListId <= 0 -> {
                        val weak = repository.getWeakKanji()
                        if (weak.isNotEmpty()) weak else repository.getKanjiByJlpt(5)
                    }
                    groupMode == "PERSONAL" && personalListId > 0 -> repository.getKanjiByPersonalList(personalListId)
                    groupMode == KanjiGrouping.SCHOOL.name -> repository.getKanjiBySchool(categoryParam.toIntOrNull() ?: 1)
                    groupMode == KanjiGrouping.HEISIG.name -> repository.getKanjiByHeisigChapter(categoryParam.toIntOrNull() ?: 1)
                    groupMode == KanjiGrouping.MANIETTE.name -> repository.getKanjiByManietteChapter(categoryParam.toIntOrNull() ?: 1)
                    else -> repository.getKanjiByJlpt(categoryParam.toIntOrNull() ?: 5)
                }
                kanjis.take(40).map {
                    FlashcardItem(
                        itemType = StudyModule.KANJI.code,
                        itemKey = it.char,
                        badge = if (it.jlpt > 0) "JLPT N${it.jlpt} · ${it.strokeCount}s" else "${it.strokeCount}s",
                        frontTerm = it.char,
                        subTerm = (it.kunReadings + it.onReadings).take(4).joinToString(" · "),
                        meaning = it.activeMeaning.ifBlank { "-" },
                        romajiHint = (it.kunReadings + it.onReadings).take(2).joinToString(" / ") { r -> KanaConverter.kanaToRomaji(r) },
                        supportsStrokes = true,
                        isKanjiStroke = true,
                        weight = it.weight
                    )
                }
            }
        }
        deck = if (weakPriority) raw.sortedByDescending { it.weight } else raw.shuffled()
        currentIndex = 0
        knownCount = 0
        againCount = 0
        againQueue.clear()
        undoHistory.clear()
        isFlipped = false
        sessionSaved = false
        startTimeMs = System.currentTimeMillis()
        isLoading = false
    }

    LaunchedEffect(moduleName, categoryParam, groupMode, personalListId, prioritizeWeak) {
        buildDeck(prioritizeWeak)
    }

    LaunchedEffect(strokePreviewTarget) {
        val target = strokePreviewTarget
        previewStrokes = when {
            target == null -> emptyList()
            target.isKanjiStroke -> repository.getKanjiStrokes(target.itemKey)
            else -> repository.getKanaStrokes(target.itemKey)
        }
    }

    val isDone = !isLoading && (deck.isEmpty() || currentIndex >= deck.size)
    LaunchedEffect(isDone) {
        if (isDone && !sessionSaved && (knownCount + againCount) > 0) {
            sessionSaved = true
            val secs = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
            repository.recordSession(StudyModule.FLASHCARDS, knownCount + againCount, knownCount, secs)
        }
    }

    fun gradeCurrentCard(isKnown: Boolean) {
        if (currentIndex >= deck.size) return
        val item = deck[currentIndex]
        if (hapticsEnabled) {
            haptic.performHapticFeedback(
                if (isKnown) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress
            )
        }
        scope.launch {
            val (prev, _) = repository.recordItemReview(item.itemType, item.itemKey, isCorrect = isKnown)
            undoHistory.add(UndoStep(currentIndex, item, isKnown, prev))
        }
        if (isKnown) knownCount++ else {
            againCount++
            againQueue.add(item)
        }
        isFlipped = false
        currentIndex++
    }

    fun undoLastGrade() {
        val last = undoHistory.removeLastOrNull() ?: return
        scope.launch {
            repository.restoreItemWeight(last.prevWeightRecord, last.item.itemType, last.item.itemKey)
        }
        if (last.wasKnown) knownCount = (knownCount - 1).coerceAtLeast(0)
        else {
            againCount = (againCount - 1).coerceAtLeast(0)
            againQueue.remove(last.item)
        }
        currentIndex = last.cardIndex
        isFlipped = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
                }
                Column {
                    EyebrowTag(text = t(R.string.ui_deck_eyebrow, moduleLabel(module)), color = colors.brandOrangeInk)
                    Text(
                        text = if (deck.isEmpty()) t(R.string.ui_flashcards) else t(R.string.ui_deck_progress, (currentIndex + 1).coerceAtMost(deck.size), deck.size),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
            }
            IconButton(onClick = { showSettingsSheet = true }) {
                Icon(Icons.Rounded.Settings, contentDescription = t(R.string.ui_nav_settings), tint = colors.textPrimary)
            }
        }

        if (deck.isNotEmpty()) {
            LinearProgressIndicator(
                progress = { (currentIndex.toFloat() / deck.size.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = colors.brandOrange,
                trackColor = colors.surfaceSubtle,
                strokeCap = StrokeCap.Round
            )
        }

        if (isLoading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(t(R.string.ui_deck_loading), style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
            }
        } else if (isDone) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EyebrowTag(text = t(R.string.ui_deck_complete_eyebrow), color = colors.semanticSuccessInk)
                        Text(
                            text = t(if (deck.isEmpty()) R.string.ui_deck_empty else R.string.ui_deck_finished),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary
                        )
                        val totalDone = knownCount + againCount
                        val pct = if (totalDone > 0) (knownCount * 100 / totalDone) else 0
                        Text(
                            text = t(R.string.ui_deck_stats, knownCount, againCount, pct),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary
                        )
                        if (againQueue.isNotEmpty()) {
                            Button(
                                onClick = {
                                    deck = againQueue.toList()
                                    againQueue.clear()
                                    currentIndex = 0
                                    knownCount = 0
                                    againCount = 0
                                    sessionSaved = false
                                    startTimeMs = System.currentTimeMillis()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.brandOrange,
                                    contentColor = Color(0xFF141418)
                                )
                            ) {
                                Text(t(R.string.ui_deck_drill_missed, againQueue.size), fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(t(R.string.ui_back))
                        }
                    }
                }
            }
        } else {
            val dragOffsetX = remember { Animatable(0f) }
            var cardWidthPx by remember { mutableFloatStateOf(720f) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val visibleCards = deck.drop(currentIndex).take(3)
                visibleCards.asReversed().forEach { cardItem ->
                    val depth = visibleCards.indexOf(cardItem)
                    val isTop = depth == 0

                    val cardRotationY by animateFloatAsState(
                        targetValue = if (isTop && isFlipped) 180f else 0f,
                        animationSpec = if (motionEnabled) ObenkyoMotion.cardFlipSpec() else snap(),
                        label = "card_flip"
                    )

                    val density = LocalDensity.current.density
                    val dragFraction = if (isTop && cardWidthPx > 0f) (dragOffsetX.value / cardWidthPx).coerceIn(-1f, 1f) else 0f
                    val edgeTint = when {
                        !isTop -> Color.Transparent
                        dragFraction > 0.12f -> colors.semanticSuccess.copy(alpha = (dragFraction * 0.45f).coerceAtMost(0.35f))
                        dragFraction < -0.12f -> colors.semanticError.copy(alpha = (-dragFraction * 0.45f).coerceAtMost(0.35f))
                        else -> Color.Transparent
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 340.dp, max = 420.dp)
                            .offset { IntOffset(if (isTop) dragOffsetX.value.roundToInt() else 0, depth * 22) }
                            .graphicsLayer {
                                val depthScale = 1f - (depth * 0.045f)
                                scaleX = depthScale
                                scaleY = depthScale
                                if (isTop) {
                                    rotationZ = dragFraction * 10f
                                    rotationY = cardRotationY
                                    cameraDistance = 14f * density
                                }
                            }
                            .onSizeChanged { if (isTop) cardWidthPx = it.width.toFloat().coerceAtLeast(300f) }
                            .then(
                                if (isTop) {
                                    Modifier
                                        .pointerInput(currentIndex, deck) {
                                            detectDragGestures(
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    scope.launch { dragOffsetX.snapTo(dragOffsetX.value + dragAmount.x) }
                                                },
                                                onDragEnd = {
                                                    scope.launch {
                                                        val threshold = cardWidthPx * 0.35f
                                                        when {
                                                            dragOffsetX.value > threshold -> {
                                                                dragOffsetX.animateTo(cardWidthPx * 1.4f, ObenkyoMotion.SpatialSpring)
                                                                dragOffsetX.snapTo(0f)
                                                                gradeCurrentCard(isKnown = true)
                                                            }
                                                            dragOffsetX.value < -threshold -> {
                                                                dragOffsetX.animateTo(-cardWidthPx * 1.4f, ObenkyoMotion.SpatialSpring)
                                                                dragOffsetX.snapTo(0f)
                                                                gradeCurrentCard(isKnown = false)
                                                            }
                                                            else -> {
                                                                dragOffsetX.animateTo(0f, ObenkyoMotion.TactileSpring)
                                                            }
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    scope.launch { dragOffsetX.animateTo(0f, ObenkyoMotion.TactileSpring) }
                                                }
                                            )
                                        }
                                        .bentoPressable { isFlipped = !isFlipped }
                                } else Modifier
                            ),
                        shape = RoundedCornerShape(28.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(
                            width = if (isTop) 1.5.dp else 1.dp,
                            color = when {
                                isTop && dragFraction > 0.15f -> colors.semanticSuccess
                                isTop && dragFraction < -0.15f -> colors.semanticError
                                else -> colors.hairlineBorder
                            }
                        ),
                        shadowElevation = if (isTop) 6.dp else 1.dp
                    ) {
                        val showingBack = isTop && cardRotationY > 90f
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                                .graphicsLayer {
                                    if (showingBack) rotationY = 180f
                                }
                        ) {
                            if (edgeTint != Color.Transparent) {
                                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (dragFraction > 0) colors.semanticSuccess else colors.semanticError
                                    ) {
                                        Text(
                                            text = t(if (dragFraction > 0) R.string.ui_deck_badge_got_it else R.string.ui_deck_badge_again),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF141418),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            } else {
                                EyebrowTag(
                                    text = cardItem.badge,
                                    color = colors.brandOrangeInk,
                                    modifier = Modifier.align(Alignment.TopStart)
                                )
                            }

                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val showMeaningFace = (frontTermFirst && showingBack) || (!frontTermFirst && !showingBack)
                                if (!showMeaningFace) {
                                    Text(
                                        text = cardItem.frontTerm,
                                        fontFamily = jpFont,
                                        fontSize = if (cardItem.frontTerm.length <= 2) 64.sp else 36.sp,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (showRomaji && cardItem.romajiHint.isNotBlank()) {
                                        Text(
                                            text = cardItem.romajiHint,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.textSecondary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = cardItem.meaning,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (cardItem.subTerm.isNotBlank()) {
                                        Text(
                                            text = cardItem.subTerm,
                                            fontFamily = jpFont,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.brandOrangeInk,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    if (showRomaji && cardItem.romajiHint.isNotBlank()) {
                                        Text(
                                            text = cardItem.romajiHint,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = t(if (showingBack) R.string.ui_deck_hint_back else R.string.ui_deck_hint_front),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (cardItem.supportsStrokes && showingBack) {
                                    FilledTonalButton(
                                        onClick = { strokePreviewTarget = cardItem },
                                        shape = CircleShape
                                    ) {
                                        Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(t(R.string.ui_deck_strokes))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = ::undoLastGrade,
                    enabled = undoHistory.isNotEmpty(),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = t(R.string.ui_undo),
                        tint = if (undoHistory.isNotEmpty()) colors.textPrimary else colors.textSecondary
                    )
                }

                Button(
                    onClick = { gradeCurrentCard(isKnown = false) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.semanticError.copy(alpha = 0.16f),
                        contentColor = colors.semanticErrorInk
                    )
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(t(R.string.ui_deck_again), fontWeight = FontWeight.Bold)
                }

                FilledTonalButton(
                    onClick = { isFlipped = !isFlipped },
                    modifier = Modifier.heightIn(min = 50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Flip, contentDescription = null)
                }

                Button(
                    onClick = { gradeCurrentCard(isKnown = true) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.semanticSuccess,
                        contentColor = Color(0xFF141418)
                    )
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(t(R.string.ui_deck_got_it), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = colors.canvasBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                EyebrowTag(text = t(R.string.ui_deck_prefs_eyebrow))
                Text(t(R.string.ui_deck_prefs_title), style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)

                PillFilterRow(
                    items = listOf(true, false),
                    selected = frontTermFirst,
                    labelProvider = { jpFirst ->
                        t(if (jpFirst) R.string.ui_deck_face_jp_first else R.string.ui_deck_face_meaning_first)
                    },
                    onSelect = {
                        frontTermFirst = it
                        isFlipped = false
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(t(R.string.ui_deck_show_romaji), style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                    Switch(checked = showRomaji, onCheckedChange = { showRomaji = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(t(R.string.ui_deck_sort_weak), style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                    Switch(checked = prioritizeWeak, onCheckedChange = { prioritizeWeak = it })
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        scope.launch { buildDeck(prioritizeWeak) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(t(R.string.ui_deck_reshuffle))
                }
            }
        }
    }

    strokePreviewTarget?.let { target ->
        var isPlaying by remember(target) { mutableStateOf(true) }
        var vis by remember(target) { mutableIntStateOf(0) }
        ModalBottomSheet(
            onDismissRequest = { strokePreviewTarget = null },
            containerColor = colors.canvasBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EyebrowTag(text = t(R.string.ui_deck_strokes), color = colors.brandOrangeInk)
                Text(
                    text = target.frontTerm,
                    fontFamily = jpFont,
                    fontSize = 32.sp,
                    color = colors.textPrimary
                )
                AnimatedKanjiStrokeCanvas(
                    strokes = previewStrokes,
                    isPlaying = isPlaying,
                    playbackSpeed = 1f,
                    visibleStrokeCount = vis,
                    onStrokeCountAdvanced = { vis = it },
                    onPlaybackCompleted = { isPlaying = false },
                    modifier = Modifier.fillMaxWidth(0.65f)
                )
            }
        }
    }
}
