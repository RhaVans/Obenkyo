package com.Obenkyo.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Obenkyo.R
import com.Obenkyo.data.model.DbIntegrityReport
import com.Obenkyo.data.model.SelectionAlgorithm
import com.Obenkyo.data.model.TestInputMode
import com.Obenkyo.data.model.ThemeMode
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.data.settings.AppLanguage
import com.Obenkyo.data.settings.AppSettings
import com.Obenkyo.ui.components.CollapsingEditorialHeader
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.components.PillFilterRow
import com.Obenkyo.ui.components.rememberBottomBarNestedScroll
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.SlidingSegmentedPill
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalAppResources
import com.Obenkyo.ui.theme.LocalHapticsEnabled
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.algorithmLabel
import com.Obenkyo.ui.theme.appLanguageLabel
import com.Obenkyo.ui.theme.inputModeLabel
import com.Obenkyo.ui.theme.t
import com.Obenkyo.ui.theme.themeModeLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repository: ObenkyoRepository,
    onReplayQuickTour: () -> Unit,
    onBottomBarVisibilityChange: (Boolean) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val context = LocalContext.current
    val res = LocalAppResources.current
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

    var dbReport by remember { mutableStateOf<DbIntegrityReport?>(null) }
    var diagnosticsExpanded by remember { mutableStateOf(false) }
    var verifyState by remember { mutableStateOf(0) } // 0 idle, 1 checking, 2 verified
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showResetWeightsDialog by remember { mutableStateOf(false) }
    var showLevelPickerDialog by remember { mutableStateOf(false) }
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

    LaunchedEffect(diagnosticsExpanded) {
        if (diagnosticsExpanded && dbReport == null) {
            dbReport = repository.bootstrapManager.verifyIntegrity()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching { repository.exportBackup(uri) }
                    .onSuccess { p ->
                        statusMessage = "${p.sessions.size} · ${p.weights.size} · ${p.lists.size}"
                    }
                    .onFailure { e -> statusMessage = e.message }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching { repository.importBackup(uri) }
                    .onSuccess { r ->
                        statusMessage = "${r.sessionsImported} · ${r.weightsImported} · ${r.listsImported}"
                    }
                    .onFailure { e -> statusMessage = e.message }
            }
        }
    }

    val fontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching { repository.importCustomFont(uri) }
                    .onSuccess { name -> statusMessage = res.getString(R.string.ui_settings_font_custom, name) }
                    .onFailure { e -> statusMessage = e.message }
            }
        }
    }

    val listState = rememberLazyListState()
    val isCollapsed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 36 }
    }
    val bottomBarScrollConnection = rememberBottomBarNestedScroll(onBottomBarVisibilityChange)

    val selectedLanguage = remember(settings.languageCode) {
        AppLanguage.fromStoredCode(settings.languageCode)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CollapsingEditorialHeader(
            eyebrow = t(R.string.ui_settings_eyebrow),
            title = t(R.string.ui_settings_title),
            subtitle = t(R.string.ui_settings_sub),
            isCollapsed = isCollapsed
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(bottomBarScrollConnection),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            statusMessage?.let { msg ->
                item(key = "settings_notice") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.brandOrangeSoft,
                        border = BorderStroke(1.dp, colors.brandOrangeBorder)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.brandOrangeInk,
                            modifier = Modifier.fillMaxWidth().padding(14.dp)
                        )
                    }
                }
            }

            // 1. STUDY PREFERENCES (Top Priority for Learners)
            item(key = "settings_study_prefs") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EyebrowTag(text = t(R.string.ui_settings_study_eyebrow), color = colors.brandOrangeInk)

                        EyebrowTag(text = t(R.string.ui_settings_daily_goal))
                        val goalPresets = listOf(10, 20, 40)
                        val activeGoalPreset = goalPresets.minBy { kotlin.math.abs(it - settings.dailyGoal) }
                        SlidingSegmentedPill(
                            items = goalPresets,
                            selected = activeGoalPreset,
                            labelProvider = { g -> t(R.string.ui_launcher_items_chip, g) },
                            onSelect = { g -> scope.launch { repository.settings.setDailyGoal(g) } }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = t(R.string.ui_settings_romaji_hints),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.showRomaji,
                                onCheckedChange = { v -> scope.launch { repository.settings.setShowRomaji(v) } },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF141418),
                                    checkedTrackColor = colors.brandOrange
                                )
                            )
                        }

                        EyebrowTag(text = t(R.string.ui_settings_default_algo))
                        PillFilterRow(
                            items = listOf(SelectionAlgorithm.WEIGHTED_RANDOM, SelectionAlgorithm.RANDOM, SelectionAlgorithm.EVERY_ONCE),
                            selected = settings.defaultAlgorithm,
                            labelProvider = { algorithmLabel(it) },
                            onSelect = { algo -> scope.launch { repository.settings.setDefaultAlgorithm(algo) } }
                        )

                        EyebrowTag(text = t(R.string.ui_settings_default_input))
                        PillFilterRow(
                            items = TestInputMode.entries,
                            selected = settings.defaultTestMode,
                            labelProvider = { inputModeLabel(it) },
                            onSelect = { m -> scope.launch { repository.settings.setDefaultTestMode(m) } }
                        )

                        EyebrowTag(text = t(R.string.ui_settings_lang_eyebrow), color = colors.brandOrangeInk)
                        PillFilterRow(
                            items = AppLanguage.entries,
                            selected = selectedLanguage,
                            labelProvider = { appLanguageLabel(it) },
                            onSelect = { lang ->
                                scope.launch {
                                    repository.settings.setLanguageCode(lang.code)
                                }
                            }
                        )
                        Text(
                            text = t(R.string.ui_settings_lang_gloss_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            // 2. APPEARANCE & FEEDBACK
            item(key = "settings_appearance") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EyebrowTag(text = t(R.string.ui_settings_appearance_eyebrow), color = colors.brandOrangeInk)
                        SlidingSegmentedPill(
                            items = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM),
                            selected = settings.themeMode,
                            labelProvider = { themeModeLabel(it) },
                            onSelect = { mode -> scope.launch { repository.settings.setThemeMode(mode) } }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(t(R.string.ui_settings_enable_motion), style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                            Switch(
                                checked = settings.motionEnabledPref,
                                onCheckedChange = { v -> scope.launch { repository.settings.setMotionEnabled(v) } },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF141418),
                                    checkedTrackColor = colors.brandOrange
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(t(R.string.ui_settings_enable_haptics), style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                            Switch(
                                checked = settings.hapticsEnabled,
                                onCheckedChange = { v -> scope.launch { repository.settings.setHapticsEnabled(v) } },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF141418),
                                    checkedTrackColor = colors.brandOrange
                                )
                            )
                        }

                        Text(
                            text = if (settings.customFontName.isBlank()) {
                                t(R.string.ui_settings_font_default)
                            } else {
                                t(R.string.ui_settings_font_custom, settings.customFontName)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { fontLauncher.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.FontDownload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(t(R.string.ui_settings_font_load))
                            }
                            if (settings.customFontPath.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { scope.launch { repository.settings.setCustomFont("", "") } },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(t(R.string.ui_settings_font_reset))
                                }
                            }
                        }
                    }
                }
            }

            // 3. HELP & ONBOARDING
            item(key = "settings_help_onboarding") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EyebrowTag(text = t(R.string.ui_settings_help_eyebrow), color = colors.brandOrangeInk)
                        OutlinedButton(
                            onClick = onReplayQuickTour,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Explore, contentDescription = null, tint = colors.brandOrangeInk)
                            Spacer(Modifier.width(8.dp))
                            Text(t(R.string.ui_settings_replay_tour), color = colors.textPrimary)
                        }
                        Text(
                            text = t(R.string.ui_settings_replay_tour_sub),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        OutlinedButton(
                            onClick = { showLevelPickerDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = colors.brandOrangeInk)
                            Spacer(Modifier.width(8.dp))
                            Text(t(R.string.ui_settings_change_level), color = colors.textPrimary)
                        }
                    }
                }
            }

            // 4. BACKUP & TRANSFER (SAF)
            item(key = "settings_backup") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EyebrowTag(text = t(R.string.ui_settings_backup_eyebrow), color = colors.brandOrangeInk)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { exportLauncher.launch("obenkyo_backup.json") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.obsidianCard,
                                    contentColor = colors.onDarkPrimary
                                )
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(t(R.string.ui_settings_export))
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(t(R.string.ui_settings_import))
                            }
                        }

                        OutlinedButton(
                            onClick = { showResetWeightsDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = colors.semanticErrorInk)
                            Spacer(Modifier.width(6.dp))
                            Text(t(R.string.ui_settings_reset_weights), color = colors.semanticErrorInk)
                        }
                    }
                }
            }

            // 5. ADVANCED & DIAGNOSTICS (Collapsed-by-Default Accordion)
            item(key = "settings_diagnostics_accordion") {
                SettingsDiagnosticsAccordion(
                    expanded = diagnosticsExpanded,
                    onToggle = { diagnosticsExpanded = !diagnosticsExpanded },
                    dbReport = dbReport,
                    verifyState = verifyState,
                    onVerify = {
                        scope.launch {
                            verifyState = 1
                            dbReport = repository.bootstrapManager.verifyIntegrity()
                            delay(220)
                            verifyState = 2
                            if (hapticsEnabled) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            }
                            delay(1600)
                            verifyState = 0
                        }
                    },
                    onReextract = {
                        scope.launch {
                            dbReport = repository.initializeDatabase(forceReextract = true)
                            statusMessage = res.getString(R.string.ui_settings_db_reextracted)
                        }
                    }
                )
            }

            // 6. ABOUT & CREATIVE COMMONS CREDITS
            item(key = "settings_about") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EyebrowTag(
                                text = t(R.string.ui_settings_about_eyebrow),
                                color = colors.brandOrangeInk,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = colors.surfaceSubtle
                            ) {
                                TextButton(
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
                                    }
                                ) {
                                    Icon(
                                        if (isAudioPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(t(if (isAudioPlaying) R.string.ui_settings_stop_clip else R.string.ui_settings_play_clip))
                                }
                            }
                        }

                        // First Section: Explicit Contributors (RhaVans + Hydro)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colors.brandOrangeSoft,
                            border = BorderStroke(1.dp, colors.brandOrangeBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EyebrowTag(
                                    text = t(R.string.ui_credits_contributors_eyebrow),
                                    color = colors.brandOrangeInk
                                )
                                CreditPersonRow(
                                    icon = Icons.Rounded.Code,
                                    name = "RhaVans",
                                    platformBadge = "GitHub",
                                    role = t(R.string.ui_credits_rhavans_role)
                                )
                                HorizontalDivider(color = colors.brandOrangeBorder.copy(alpha = 0.55f))
                                CreditPersonRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    name = "Hydro",
                                    platformBadge = "Gemini 4 Hydrogen",
                                    role = t(R.string.ui_credits_hydro_role)
                                )
                            }
                        }

                        // Second Section: Original Author (Atomusk)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surfaceSubtle,
                            border = BorderStroke(1.dp, colors.hairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EyebrowTag(text = t(R.string.ui_credits_author_eyebrow), color = colors.textSecondary)
                                CreditPersonRow(
                                    icon = Icons.Rounded.History,
                                    name = "Atomusk",
                                    platformBadge = "v3.x",
                                    role = t(R.string.ui_credits_atomusk_role)
                                )
                            }
                        }

                        // Third Section: Cleanly Formatted Open Data Sources
                        Spacer(Modifier.height(2.dp))
                        EyebrowTag(text = t(R.string.ui_credits_sources_eyebrow), color = colors.textSecondary)
                        val sources = listOf(
                            "KanjiVG" to t(R.string.ui_credits_src_kanjivg),
                            "KanjiDic (EDRDG)" to t(R.string.ui_credits_src_kanjidic),
                            "EDICT & JFrench" to t(R.string.ui_credits_src_edict),
                            "Tatoeba" to t(R.string.ui_credits_src_tatoeba),
                            "Tae Kim's Guide" to t(R.string.ui_credits_src_taekim),
                            "Tanos" to t(R.string.ui_credits_src_tanos)
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceSubtle,
                            border = BorderStroke(1.dp, colors.hairlineBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                sources.forEachIndexed { idx, (srcName, srcDesc) ->
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = srcName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = srcDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    if (idx < sources.lastIndex) {
                                        HorizontalDivider(color = colors.hairlineBorder)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetWeightsDialog) {
        AlertDialog(
            onDismissRequest = { showResetWeightsDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text(t(R.string.ui_settings_reset_dialog_title), color = colors.textPrimary) },
            text = { Text(t(R.string.ui_settings_reset_dialog_msg), color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetWeightsDialog = false
                        scope.launch {
                            repository.resetAllWeights()
                            statusMessage = res.getString(R.string.ui_settings_reset_done)
                        }
                    }
                ) {
                    Text(t(R.string.ui_settings_reset_confirm), color = colors.semanticErrorInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetWeightsDialog = false }) { Text(t(R.string.ui_cancel)) }
            }
        )
    }

    if (showLevelPickerDialog) {
        AlertDialog(
            onDismissRequest = { showLevelPickerDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text(t(R.string.ui_settings_change_level), color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        Triple("HIRAGANA", R.string.ui_onb_opt_hira_title, R.string.ui_onb_opt_hira_sub),
                        Triple("JLPT_N5", R.string.ui_onb_opt_n5_title, R.string.ui_onb_opt_n5_sub),
                        Triple("JLPT_N4", R.string.ui_onb_opt_n4_title, R.string.ui_onb_opt_n4_sub)
                    ).forEach { (code, titleRes, subRes) ->
                        val active = settings.startingTrack == code
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bentoPressable {
                                    scope.launch {
                                        repository.settings.setStartingTrack(code)
                                        statusMessage = res.getString(R.string.ui_settings_level_updated)
                                        showLevelPickerDialog = false
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) colors.brandOrangeSoft else colors.surfaceSubtle,
                            border = BorderStroke(1.dp, if (active) colors.brandOrangeBorder else colors.hairlineBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(t(titleRes), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text(t(subRes), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLevelPickerDialog = false }) { Text(t(R.string.ui_cancel)) }
            }
        )
    }
}

@Composable
private fun SettingsDiagnosticsAccordion(
    expanded: Boolean,
    onToggle: () -> Unit,
    dbReport: DbIntegrityReport?,
    verifyState: Int,
    onVerify: () -> Unit,
    onReextract: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = ObenkyoMotion.tactileSpec(),
        label = "diag_chevron_rot"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(if (motionEnabled) ObenkyoMotion.IntSizeSpatialSpring else snap()),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .bentoPressable(scaleOnPress = 0.985f, onClick = onToggle)
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    EyebrowTag(text = t(R.string.ui_settings_diag_eyebrow), color = colors.textSecondary)
                    Text(
                        text = t(R.string.ui_settings_diag_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = t(R.string.ui_settings_diag_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.rotate(chevronRot)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (motionEnabled) expandVertically(ObenkyoMotion.IntSizeSpatialSpring) + fadeIn(tween(180)) else fadeIn(),
                exit = if (motionEnabled) shrinkVertically(ObenkyoMotion.IntSizeSpatialSpring) + fadeOut(tween(140)) else fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EyebrowTag(text = t(R.string.ui_settings_db_eyebrow), color = colors.semanticSuccessInk)
                    if (dbReport != null) {
                        Text(
                            text = if (dbReport.isHealthy) {
                                t(R.string.ui_db_healthy, dbReport.quickCheckResult)
                            } else {
                                t(R.string.ui_db_error, dbReport.quickCheckResult)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (dbReport.isHealthy) colors.textPrimary else colors.semanticErrorInk
                        )
                        Text(
                            text = t(R.string.ui_db_summary, dbReport.infoCount, dbReport.edictCount, dbReport.kanjivgCount, dbReport.tatoebaCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onVerify,
                            enabled = verifyState != 1,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            AnimatedContent(
                                targetState = verifyState,
                                transitionSpec = {
                                    if (!motionEnabled) fadeIn(snap()) togetherWith fadeOut(snap())
                                    else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                                },
                                label = "verify_morph"
                            ) { state ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    when (state) {
                                        1 -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.brandOrange)
                                        2 -> Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.semanticSuccessInk, modifier = Modifier.size(18.dp))
                                        else -> Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(t(if (state == 2) R.string.ui_settings_db_verified else R.string.ui_settings_db_verify))
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onReextract,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(t(R.string.ui_settings_db_reextract))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditPersonRow(
    icon: ImageVector,
    name: String,
    platformBadge: String,
    role: String
) {
    val colors = ObenkyoTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.obsidianCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.brandOrange, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Surface(
                    shape = CircleShape,
                    color = colors.obsidianCard
                ) {
                    Text(
                        text = platformBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.brandOrange,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = role,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}
