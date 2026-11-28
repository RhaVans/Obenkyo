package com.Obenkyo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.Obenkyo.R
import com.Obenkyo.data.db.BootstrapState
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t

@Composable
fun BootstrapOverlay(
    state: BootstrapState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ObenkyoTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                EyebrowTag(text = t(R.string.ui_boot_eyebrow), color = colors.brandOrangeInk)
                Text(
                    text = when (state) {
                        is BootstrapState.Checking -> t(R.string.ui_boot_checking)
                        is BootstrapState.Extracting -> t(R.string.ui_boot_extracting)
                        is BootstrapState.Error -> t(R.string.ui_boot_error)
                        is BootstrapState.Ready -> ""
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )

                when (state) {
                    is BootstrapState.Checking -> {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp)),
                            color = colors.brandOrange,
                            trackColor = colors.surfaceSubtle,
                            strokeCap = StrokeCap.Round
                        )
                    }
                    is BootstrapState.Extracting -> {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp)),
                            color = colors.brandOrange,
                            trackColor = colors.surfaceSubtle,
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = t(R.string.ui_boot_extracting_detail, (state.progress * 100).toInt()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    is BootstrapState.Error -> {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.semanticErrorInk
                        )
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.obsidianCard,
                                contentColor = colors.onDarkPrimary
                            )
                        ) {
                            Text(t(R.string.ui_boot_retry))
                        }
                    }
                    is BootstrapState.Ready -> Unit
                }
            }
        }
    }
}
