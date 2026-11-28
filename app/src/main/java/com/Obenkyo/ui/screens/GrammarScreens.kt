package com.Obenkyo.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.Obenkyo.R
import com.Obenkyo.data.model.GrammarLesson
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t

@Composable
fun GrammarListScreen(
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onOpenLesson: (rawName: String, title: String) -> Unit
) {
    val colors = ObenkyoTheme.colors
    var lessons by remember { mutableStateOf<List<GrammarLesson>>(emptyList()) }
    var filter by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        lessons = repository.getGrammarLessons()
    }

    val filtered = remember(lessons, filter) {
        val q = filter.trim()
        if (q.isEmpty()) lessons else lessons.filter { it.title.contains(q, ignoreCase = true) }
    }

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
                EyebrowTag(text = t(R.string.ui_grammar_eyebrow), color = colors.brandOrangeInk)
                Text(
                    text = t(R.string.ui_grammar_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
            }
        }

        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text(t(R.string.ui_grammar_filter_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.rawName }) { lesson ->
                if (lesson.isSectionHeader) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .bentoPressable { onOpenLesson(lesson.rawName, lesson.title) },
                        shape = RoundedCornerShape(18.dp),
                        color = colors.obsidianCard,
                        border = BorderStroke(1.dp, colors.obsidianBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onDarkPrimary
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = colors.brandOrange
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp)
                            .bentoPressable { onOpenLesson(lesson.rawName, lesson.title) },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GrammarReaderScreen(
    rawName: String,
    title: String,
    repository: ObenkyoRepository,
    onBack: () -> Unit,
    onNavigateChapter: (rawName: String, title: String) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val context = LocalContext.current

    var lessons by remember { mutableStateOf<List<GrammarLesson>>(emptyList()) }
    var htmlBody by remember { mutableStateOf("") }
    var isAudioPlaying by remember { mutableStateOf(false) }

    val mediaPlayer = remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayer.value?.stop()
                mediaPlayer.value?.release()
            }
            mediaPlayer.value = null
        }
    }

    LaunchedEffect(rawName) {
        lessons = repository.getGrammarLessons()
        htmlBody = repository.readGrammarHtml(rawName)
    }

    val currentIdx = remember(lessons, rawName) { lessons.indexOfFirst { it.rawName == rawName } }
    val prevChapter = if (currentIdx > 0) lessons[currentIdx - 1] else null
    val nextChapter = if (currentIdx >= 0 && currentIdx < lessons.lastIndex) lessons[currentIdx + 1] else null

    val styledHtml = remember(htmlBody, colors.isDark) {
        val bgHex = if (colors.isDark) "#0E0E11" else "#F7F6F4"
        val cardHex = if (colors.isDark) "#19191F" else "#FFFFFF"
        val fgHex = if (colors.isDark) "#F5F5F7" else "#141418"
        val mutedHex = if (colors.isDark) "#9A9DAA" else "#5D606B"
        val borderHex = if (colors.isDark) "#343442" else "#E6E4DE"
        val linkHex = if (colors.isDark) "#FF9E66" else "#B34000"
        val cleanBody = htmlBody.replace(Regex("<body>|</body>", RegexOption.IGNORE_CASE), "")
        """
        <!DOCTYPE html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <style>
            body {
                background: $bgHex;
                color: $fgHex;
                font-family: sans-serif;
                line-height: 1.65;
                font-size: 16px;
                margin: 0;
                padding: 16px 20px 28px 20px;
            }
            h1, h2, h3 { color: $fgHex; margin-top: 1.2em; }
            p, li { color: $fgHex; }
            a { color: $linkHex; }
            table { border-collapse: collapse; width: 100%; background: $cardHex; margin: 12px 0; }
            th, td { border: 1px solid $borderHex; padding: 8px; text-align: center; }
            .sumbox {
                background: $cardHex;
                border: 1px solid $borderHex;
                border-radius: 14px;
                padding: 12px 16px;
                margin: 14px 0;
            }
            .summary { font-weight: bold; color: $linkHex; }
            .small { font-size: 12px; color: $mutedHex; }
            img { max-width: 100%; height: auto; }
        </style>
        </head>
        <body>$cleanBody</body>
        </html>
        """.trimIndent()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t(R.string.ui_back), tint = colors.textPrimary)
                }
                Column {
                    EyebrowTag(text = t(R.string.ui_grammar_reader_eyebrow), color = colors.brandOrangeInk)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                }
            }

            FilledTonalButton(
                onClick = {
                    if (isAudioPlaying) {
                        runCatching {
                            mediaPlayer.value?.stop()
                            mediaPlayer.value?.release()
                        }
                        mediaPlayer.value = null
                        isAudioPlaying = false
                    } else {
                        runCatching {
                            mediaPlayer.value?.release()
                            val mp = MediaPlayer.create(context, R.raw.motomotto)
                            mp?.setOnCompletionListener { isAudioPlaying = false }
                            mediaPlayer.value = mp
                            mp?.start()
                            isAudioPlaying = mp != null
                        }
                    }
                },
                shape = CircleShape
            ) {
                Icon(
                    if (isAudioPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = t(R.string.ui_grammar_audio)
                )
                Spacer(Modifier.width(4.dp))
                Text(t(if (isAudioPlaying) R.string.ui_grammar_stop else R.string.ui_grammar_audio))
            }
        }

        if (styledHtml.isNotEmpty()) {
            val canvasArgb = colors.canvasBg.toArgb()
            AndroidView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(canvasArgb)
                        settings.apply {
                            javaScriptEnabled = false
                            allowFileAccess = false
                            allowContentAccess = false
                            builtInZoomControls = true
                            displayZoomControls = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                if (uri.scheme in listOf("http", "https")) {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                    return true
                                }
                                return true
                            }
                        }
                    }
                },
                update = { webView ->
                    webView.setBackgroundColor(canvasArgb)
                    webView.loadDataWithBaseURL(
                        "https://obenkyo.local/",
                        styledHtml,
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { prevChapter?.let { onNavigateChapter(it.rawName, it.title) } },
                enabled = prevChapter != null,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(t(R.string.ui_previous))
            }
            Button(
                onClick = { nextChapter?.let { onNavigateChapter(it.rawName, it.title) } },
                enabled = nextChapter != null,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.obsidianCard,
                    contentColor = colors.onDarkPrimary
                )
            ) {
                Text(t(R.string.ui_grammar_next))
            }
        }
    }
}
