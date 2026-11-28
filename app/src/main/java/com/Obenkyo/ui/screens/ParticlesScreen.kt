package com.Obenkyo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.Obenkyo.R
import com.Obenkyo.data.model.ParticleLesson
import com.Obenkyo.data.model.TatoebaSentence
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.motion.errorShake
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParticlesScreen(
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onStartParticleQuiz: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current

    var lessons by remember { mutableStateOf<List<ParticleLesson>>(emptyList()) }
    var selectedLesson by remember { mutableStateOf<ParticleLesson?>(null) }
    val sentencesById = remember { mutableStateMapOf<Int, TatoebaSentence>() }
    val selectedOptionByCase = remember { mutableStateMapOf<String, Pair<String, String>>() }
    var shakeKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        lessons = repository.getParticles()
        selectedLesson = lessons.firstOrNull()
    }

    LaunchedEffect(selectedLesson) {
        val ids = selectedLesson?.meanings.orEmpty()
            .flatMap { it.sentenceId.split(',') }
            .mapNotNull { it.trim().toIntOrNull() }
            .distinct()
        ids.forEach { id ->
            if (id !in sentencesById) {
                repository.getTatoebaById(id)?.let { sentencesById[id] = it }
            }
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
                    EyebrowTag(text = t(R.string.ui_particles_eyebrow), color = colors.brandOrangeInk)
                    Text(
                        text = t(R.string.ui_particles_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                }
            }
            Button(
                onClick = onStartParticleQuiz,
                shape = CircleShape,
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

        if (lessons.isNotEmpty() && selectedLesson != null) {
            PillFilterRow(
                items = lessons,
                selected = selectedLesson!!,
                labelProvider = { "${it.particleTag} (${it.title.substringBefore('-').trim()})" },
                onSelect = { selectedLesson = it },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        val current = selectedLesson
        if (current != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.warmSandSoft,
                        border = BorderStroke(1.dp, colors.warmSandBorder)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EyebrowTag(text = t(R.string.ui_particles_selected), color = colors.warmSandInk)
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                items(current.meanings) { meaning ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (meaning.explanation.isNotBlank()) {
                                Text(
                                    text = meaning.explanation,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }

                            meaning.sentenceId.split(',')
                                .mapNotNull { it.trim().toIntOrNull() }
                                .mapNotNull { sentencesById[it] }
                                .forEach { sentence ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.surfaceSubtle
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = formatCleanTatoeba(sentence.rawPhrase),
                                                fontFamily = jpFont,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.textPrimary
                                            )
                                            if (sentence.kanjiReadings.isNotEmpty()) {
                                                Text(
                                                    text = sentence.kanjiReadings.joinToString(" · "),
                                                    fontFamily = jpFont,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.brandOrangeInk
                                                )
                                            }
                                            Text(
                                                text = sentence.translationEn,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }

                            meaning.exercises.forEach { ex ->
                                val feedbackState = selectedOptionByCase[ex.caseId]
                                val validOptions = ex.options.filter { it.tag.isNotBlank() && it.tag != "*" }
                                if (validOptions.isNotEmpty()) {
                                    Text(
                                        text = t(R.string.ui_particles_quick_check, ex.caseId),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.errorShake(shakeKey)
                                    ) {
                                        validOptions.forEach { opt ->
                                            val isSelected = feedbackState?.first == opt.tag
                                            val isRight = opt.tag == current.particleTag && !opt.isSpecialFalse
                                            Surface(
                                                modifier = Modifier
                                                    .heightIn(min = 42.dp)
                                                    .bentoPressable {
                                                        val fb = opt.feedback.ifBlank {
                                                            if (isRight) current.particleTag else opt.tag
                                                        }
                                                        selectedOptionByCase[ex.caseId] = opt.tag to fb
                                                        if (!isRight) shakeKey++
                                                    },
                                                shape = CircleShape,
                                                color = when {
                                                    isSelected && isRight -> colors.semanticSuccess.copy(alpha = 0.2f)
                                                    isSelected && !isRight -> colors.semanticError.copy(alpha = 0.16f)
                                                    else -> colors.surfaceSubtle
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        isSelected && isRight -> colors.semanticSuccess
                                                        isSelected && !isRight -> colors.semanticError
                                                        else -> colors.hairlineBorder
                                                    }
                                                )
                                            ) {
                                                Text(
                                                    text = if (opt.tag == "X") t(R.string.ui_particles_none) else opt.tag,
                                                    fontFamily = jpFont,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.textPrimary,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                    feedbackState?.let { (_, fb) ->
                                        Text(
                                            text = fb,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary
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
}

fun formatCleanTatoeba(rawPhrase: String): String {
    return rawPhrase.replace("[", "").replace("]", "").replace("<", "").replace(">", "")
}
