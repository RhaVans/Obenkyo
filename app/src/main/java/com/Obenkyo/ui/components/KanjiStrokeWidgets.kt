package com.Obenkyo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Obenkyo.R
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.domain.KanaConverter
import com.Obenkyo.domain.Point2D
import com.Obenkyo.domain.StrokeFeedback
import com.Obenkyo.domain.SvgPathParser
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.min

fun parseComposePaths(strokes: List<StrokeSpec>): List<Path> {
    return strokes.mapNotNull { spec ->
        val segs = SvgPathParser.splitStrokeSegments(spec.svgPath)
        val firstSeg = segs.firstOrNull() ?: return@mapNotNull null
        runCatching {
            PathParser().parsePathString(firstSeg).toPath()
        }.getOrNull()
    }
}

private fun DrawScope.drawPracticeGrid(gridColor: Color) {
    val w = size.width
    val h = size.height
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
    drawLine(
        color = gridColor,
        start = Offset(w / 2f, 0f),
        end = Offset(w / 2f, h),
        strokeWidth = 1.5f,
        pathEffect = dash
    )
    drawLine(
        color = gridColor,
        start = Offset(0f, h / 2f),
        end = Offset(w, h / 2f),
        strokeWidth = 1.5f,
        pathEffect = dash
    )
}

@Composable
fun AnimatedKanjiStrokeCanvas(
    strokes: List<StrokeSpec>,
    isPlaying: Boolean,
    playbackSpeed: Float,
    visibleStrokeCount: Int,
    onStrokeCountAdvanced: (Int) -> Unit,
    onPlaybackCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val paths = remember(strokes) { parseComposePaths(strokes) }
    val pathMeasure = remember { PathMeasure() }
    val partialPath = remember { Path() }

    var activeStrokeProgress by remember(strokes) { mutableFloatStateOf(1f) }
    var animatingIndex by remember(strokes) { mutableIntStateOf(-1) }

    LaunchedEffect(isPlaying, visibleStrokeCount, strokes, playbackSpeed, motionEnabled) {
        if (!isPlaying || paths.isEmpty()) {
            animatingIndex = -1
            activeStrokeProgress = 1f
            return@LaunchedEffect
        }
        val startIndex = if (visibleStrokeCount >= paths.size) 0 else visibleStrokeCount.coerceAtLeast(0)
        if (startIndex == 0 && visibleStrokeCount >= paths.size) {
            onStrokeCountAdvanced(0)
        }
        for (i in startIndex until paths.size) {
            if (!isActive) break
            animatingIndex = i
            if (!motionEnabled) {
                activeStrokeProgress = 1f
                onStrokeCountAdvanced(i + 1)
                delay((320L / playbackSpeed).toLong())
            } else {
                val steps = 24
                val frameMs = ((520f / playbackSpeed) / steps).toLong().coerceAtLeast(8L)
                for (step in 1..steps) {
                    if (!isActive) break
                    activeStrokeProgress = step.toFloat() / steps
                    delay(frameMs)
                }
                onStrokeCountAdvanced(i + 1)
                delay((140L / playbackSpeed).toLong())
            }
        }
        animatingIndex = -1
        activeStrokeProgress = 1f
        onPlaybackCompleted()
    }

    Surface(
        modifier = modifier.aspectRatio(1f),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        if (paths.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = t(R.string.ui_strokes_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                drawPracticeGrid(colors.hairlineBorder)
                val s = min(size.width, size.height) / 109f
                scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
                    paths.forEachIndexed { idx, path ->
                        // Faint full outline guide for upcoming strokes
                        drawPath(
                            path = path,
                            color = colors.surfaceSubtle,
                            style = Stroke(width = 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        when {
                            idx < animatingIndex || (animatingIndex == -1 && idx < visibleStrokeCount) -> {
                                drawPath(
                                    path = path,
                                    color = colors.textPrimary,
                                    style = Stroke(width = 5.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            idx == animatingIndex -> {
                                pathMeasure.setPath(path, false)
                                val len = pathMeasure.length
                                partialPath.reset()
                                if (len > 0f && pathMeasure.getSegment(0f, len * activeStrokeProgress, partialPath, true)) {
                                    drawPath(
                                        path = partialPath,
                                        color = colors.brandOrange,
                                        style = Stroke(width = 5.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                                val headPos = pathMeasure.getPosition((len * activeStrokeProgress).coerceIn(0f, len))
                                drawCircle(
                                    color = colors.brandOrange,
                                    radius = 3.6f,
                                    center = headPos
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveDrawCanvas(
    drawnStrokes: MutableList<List<Point2D>>,
    templateStrokes: List<StrokeSpec>,
    showGhostGuide: Boolean,
    strokeFeedback: List<StrokeFeedback>?,
    enabled: Boolean = true,
    onStrokeAdded: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    val guidePaths = remember(templateStrokes) { parseComposePaths(templateStrokes) }
    val activeStroke = remember { mutableStateListOf<Point2D>() }
    var activeCanvasSize by remember { mutableFloatStateOf(1f) }

    Surface(
        modifier = modifier.aspectRatio(1f),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.5.dp, colors.brandOrangeBorder)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .pointerInput(enabled, templateStrokes) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            activeCanvasSize = min(size.width.toFloat(), size.height.toFloat()).coerceAtLeast(1f)
                            activeStroke.clear()
                            activeStroke.add(
                                Point2D(
                                    x = (offset.x / activeCanvasSize) * 109f,
                                    y = (offset.y / activeCanvasSize) * 109f
                                )
                            )
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pt = Point2D(
                                x = (change.position.x / activeCanvasSize) * 109f,
                                y = (change.position.y / activeCanvasSize) * 109f
                            )
                            val last = activeStroke.lastOrNull()
                            if (last == null || kotlin.math.hypot(pt.x - last.x, pt.y - last.y) >= 1.2f) {
                                activeStroke.add(pt)
                            }
                        },
                        onDragEnd = {
                            if (activeStroke.size >= 2) {
                                drawnStrokes.add(activeStroke.toList())
                                onStrokeAdded()
                            }
                            activeStroke.clear()
                        },
                        onDragCancel = {
                            activeStroke.clear()
                        }
                    )
                }
        ) {
            drawPracticeGrid(colors.hairlineBorder)
            val s = min(size.width, size.height) / 109f
            scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
                if (showGhostGuide) {
                    guidePaths.forEach { gPath ->
                        drawPath(
                            path = gPath,
                            color = colors.textSecondary.copy(alpha = 0.24f),
                            style = Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                drawnStrokes.forEachIndexed { idx, pts ->
                    val fb = strokeFeedback?.getOrNull(idx)
                    val strokeColor = when {
                        fb == null -> colors.textPrimary
                        fb.matchedTemplateIndex < 0 -> colors.semanticError
                        fb.isInvertedDirection || fb.matchedTemplateIndex != idx -> colors.semanticWarning
                        else -> colors.semanticSuccess
                    }
                    drawSmoothStroke(pts, strokeColor, 6.2f)
                }

                if (activeStroke.size >= 2) {
                    drawSmoothStroke(activeStroke, colors.brandOrange, 6.2f)
                }
            }
        }
    }
}

private fun DrawScope.drawSmoothStroke(pts: List<Point2D>, color: Color, width: Float) {
    if (pts.size < 2) return
    val p = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size - 1) {
            val midX = (pts[i].x + pts[i + 1].x) / 2f
            val midY = (pts[i].y + pts[i + 1].y) / 2f
            quadraticTo(pts[i].x, pts[i].y, midX, midY)
        }
        lineTo(pts.last().x, pts.last().y)
    }
    drawPath(
        path = p,
        color = color,
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Legacy Obenkyo Kana Table Keyboard: preserves the consonant + vowel table layout
 * (SHI = S+I, CHI = T+I, N = W+N, JI = Z+I/D+I) with Hiragana / Katakana toggle & small-kana key.
 */
@Composable
fun KanaTableKeyboard(
    onAppendKana: (String) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    submitLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current

    var selectedConsonant by remember { mutableStateOf("") }
    var useKatakana by remember { mutableStateOf(false) }

    val consonants = listOf("", "K", "S", "T", "N", "H", "M", "Y", "R", "W")
    val vowels = listOf("A", "I", "U", "E", "O")

    fun resolveCell(c: String, v: String): String {
        val raw = when (c to v) {
            "" to "A" -> "あ"
            "" to "I" -> "い"
            "" to "U" -> "う"
            "" to "E" -> "え"
            "" to "O" -> "お"
            "K" to "A" -> "か"
            "K" to "I" -> "き"
            "K" to "U" -> "く"
            "K" to "E" -> "け"
            "K" to "O" -> "こ"
            "S" to "A" -> "さ"
            "S" to "I" -> "し"
            "S" to "U" -> "す"
            "S" to "E" -> "せ"
            "S" to "O" -> "そ"
            "T" to "A" -> "た"
            "T" to "I" -> "ち"
            "T" to "U" -> "つ"
            "T" to "E" -> "て"
            "T" to "O" -> "と"
            "N" to "A" -> "な"
            "N" to "I" -> "に"
            "N" to "U" -> "ぬ"
            "N" to "E" -> "ね"
            "N" to "O" -> "の"
            "H" to "A" -> "は"
            "H" to "I" -> "ひ"
            "H" to "U" -> "ふ"
            "H" to "E" -> "へ"
            "H" to "O" -> "ほ"
            "M" to "A" -> "ま"
            "M" to "I" -> "み"
            "M" to "U" -> "む"
            "M" to "E" -> "め"
            "M" to "O" -> "も"
            "Y" to "A" -> "や"
            "Y" to "U" -> "ゆ"
            "Y" to "O" -> "よ"
            "R" to "A" -> "ら"
            "R" to "I" -> "り"
            "R" to "U" -> "る"
            "R" to "E" -> "れ"
            "R" to "O" -> "ろ"
            "W" to "A" -> "わ"
            "W" to "O" -> "を"
            "W" to "N" -> "ん"
            else -> ""
        }
        return if (useKatakana && raw.isNotEmpty()) KanaConverter.hiraganaToKatakana(raw) else raw
    }

    val dakutenVariants = mapOf(
        "K" to listOf("が", "ぎ", "ぐ", "げ", "ご"),
        "S" to listOf("ざ", "じ", "ず", "ぜ", "ぞ"),
        "T" to listOf("だ", "ぢ", "づ", "で", "ど"),
        "H" to listOf("ば", "び", "ぶ", "べ", "ぼ"),
        "H_P" to listOf("ぱ", "ぴ", "ぷ", "ぺ", "ぽ")
    )

    var showDakuten by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = t(R.string.About_Keyboard).replace("\n", " "),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )

            // Row 1: Consonants
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                consonants.forEach { c ->
                    val label = if (c.isEmpty()) "ø" else c
                    val active = selectedConsonant == c
                    KeyTile(
                        label = label,
                        active = active,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedConsonant = c }
                    )
                }
            }

            // Row 2: Vowels resolving into Kana preview
            val activeVowels = if (selectedConsonant == "W") listOf("A", "O", "N") else vowels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeVowels.forEach { v ->
                    val resolved = resolveCell(selectedConsonant, v)
                    if (resolved.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .bentoPressable { onAppendKana(resolved) },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.brandOrangeSoft,
                            border = BorderStroke(1.dp, colors.brandOrangeBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$v $resolved",
                                    fontFamily = jpFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Optional Dakuten / Yoon quick row
            val dakuKey = if (showDakuten && selectedConsonant in listOf("K", "S", "T", "H")) {
                dakutenVariants[selectedConsonant].orEmpty()
            } else emptyList()

            if (dakuKey.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dakuKey.forEach { ch ->
                        val converted = if (useKatakana) KanaConverter.hiraganaToKatakana(ch) else ch
                        KeyTile(
                            label = converted,
                            active = false,
                            modifier = Modifier.weight(1f),
                            onClick = { onAppendKana(converted) }
                        )
                    }
                }
            }

            // Controls Row: ゛/゜, Script Toggle, っ/ゃゅょ, Backspace, Submit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KeyTile(
                    label = if (useKatakana) "カタ" else "かな",
                    active = useKatakana,
                    modifier = Modifier.weight(1f),
                    onClick = { useKatakana = !useKatakana }
                )
                KeyTile(
                    label = "゛",
                    active = showDakuten,
                    modifier = Modifier.weight(0.8f),
                    onClick = { showDakuten = !showDakuten }
                )
                KeyTile(
                    label = if (useKatakana) "ッ" else "っ",
                    active = false,
                    modifier = Modifier.weight(0.8f),
                    onClick = { onAppendKana(if (useKatakana) "ッ" else "っ") }
                )
                KeyTile(
                    label = if (useKatakana) "ー" else "ん",
                    active = false,
                    modifier = Modifier.weight(0.8f),
                    onClick = { onAppendKana(if (useKatakana) "ー" else "ん") }
                )
                Surface(
                    modifier = Modifier
                        .weight(0.9f)
                        .height(42.dp)
                        .bentoPressable(onClick = onBackspace),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceSubtle
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(42.dp)
                        .bentoPressable(onClick = onSubmit),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.obsidianCard
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = submitLabel ?: t(R.string.ui_check),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onDarkPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyTile(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    Surface(
        modifier = modifier
            .height(42.dp)
            .bentoPressable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (active) colors.obsidianCard else colors.surfaceSubtle,
        border = BorderStroke(1.dp, if (active) colors.obsidianBorder else colors.hairlineBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (active) colors.onDarkPrimary else colors.textPrimary
            )
        }
    }
}
