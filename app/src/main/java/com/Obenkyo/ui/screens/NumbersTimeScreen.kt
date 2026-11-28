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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import com.Obenkyo.R
import com.Obenkyo.data.assets.NumberComposer
import com.Obenkyo.data.model.NumberEntry
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t
import kotlin.random.Random

@Composable
fun NumbersTimeScreen(
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onStartNumbersFlashcards: () -> Unit,
    onStartNumbersQuiz: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current

    var referenceNumbers by remember { mutableStateOf<List<NumberEntry>>(emptyList()) }
    var activeTabKey by remember { mutableStateOf("COMPOSER") }
    var sampleNumber by remember { mutableIntStateOf(384) }
    var hour by remember { mutableIntStateOf(4) }
    var minute by remember { mutableIntStateOf(30) }

    LaunchedEffect(Unit) {
        referenceNumbers = repository.getLessons().numbers
    }

    val composedNum = remember(sampleNumber) { NumberComposer.composeNumber(sampleNumber) }
    val composedTime = remember(hour, minute) { NumberComposer.composeTime(hour, minute) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
            }
            Column {
                EyebrowTag(text = t(R.string.ui_numbers_eyebrow), color = colors.brandOrangeInk)
                Text(
                    text = t(R.string.ui_mod_numbers),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillFilterRow(
                items = listOf("COMPOSER", "CLOCK", "TABLE"),
                selected = activeTabKey,
                labelProvider = { k ->
                    when (k) {
                        "COMPOSER" -> t(R.string.ui_numbers_tab_composer)
                        "CLOCK" -> t(R.string.ui_numbers_tab_clock)
                        else -> t(R.string.ui_numbers_tab_table)
                    }
                },
                onSelect = { activeTabKey = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartNumbersFlashcards,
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
                    onClick = onStartNumbersQuiz,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.obsidianCard,
                        contentColor = colors.onDarkPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(t(R.string.ui_numbers_quiz))
                }
            }
        }

        when (activeTabKey) {
            "COMPOSER" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.brandOrangeSoft,
                        border = BorderStroke(1.dp, colors.brandOrangeBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EyebrowTag(text = t(R.string.ui_numbers_value, sampleNumber), color = colors.brandOrangeInk)
                            Text(
                                text = composedNum.kanji,
                                fontFamily = jpFont,
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = composedNum.hiragana,
                                fontFamily = jpFont,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.brandOrangeInk
                            )
                            Text(
                                text = composedNum.romaji,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Slider(
                        value = sampleNumber.toFloat(),
                        onValueChange = { sampleNumber = it.toInt().coerceIn(0, 99999) },
                        valueRange = 0f..9999f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.brandOrange,
                            activeTrackColor = colors.brandOrange
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { sampleNumber = listOf(300, 600, 800, 3000, 8000, 12345).random() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(t(R.string.ui_numbers_try_euphonic))
                        }
                        OutlinedButton(
                            onClick = { sampleNumber = Random.nextInt(1, 99999) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Casino, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(t(R.string.ui_numbers_random))
                        }
                    }
                }
            }

            "CLOCK" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.warmSandSoft,
                        border = BorderStroke(1.dp, colors.warmSandBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EyebrowTag(
                                text = "%02d:%02d".format(hour, minute),
                                color = colors.warmSandInk
                            )
                            Text(
                                text = composedTime.kanji,
                                fontFamily = jpFont,
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = composedTime.hiragana,
                                fontFamily = jpFont,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.brandOrangeInk
                            )
                            Text(
                                text = composedTime.romaji,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Text(t(R.string.ui_numbers_hour, hour), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Slider(
                        value = hour.toFloat(),
                        onValueChange = { hour = it.toInt().coerceIn(0, 23) },
                        valueRange = 0f..23f,
                        steps = 22,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.brandOrange,
                            activeTrackColor = colors.brandOrange
                        )
                    )

                    Text(t(R.string.ui_numbers_minute, minute), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Slider(
                        value = minute.toFloat(),
                        onValueChange = { minute = it.toInt().coerceIn(0, 59) },
                        valueRange = 0f..59f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.brandOrange,
                            activeTrackColor = colors.brandOrange
                        )
                    )

                    OutlinedButton(
                        onClick = {
                            hour = listOf(4, 7, 9).random()
                            minute = listOf(1, 3, 6, 8, 10, 30).random()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(t(R.string.ui_numbers_irregular_time))
                    }
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 148.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(referenceNumbers, key = { it.code }) { item ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (item.isSpecial) colors.brandOrangeSoft else colors.surfaceCard,
                            border = BorderStroke(
                                1.dp,
                                if (item.isSpecial) colors.brandOrangeBorder else colors.hairlineBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                EyebrowTag(
                                    text = item.valueText,
                                    color = if (item.isSpecial) colors.brandOrangeInk else colors.textSecondary
                                )
                                Text(
                                    text = item.kanji,
                                    fontFamily = jpFont,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = item.kana,
                                    fontFamily = jpFont,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = buildString {
                                        append(item.romaji)
                                        if (item.altKanji.isNotBlank()) append(" / ${item.altKanji}")
                                    },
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
