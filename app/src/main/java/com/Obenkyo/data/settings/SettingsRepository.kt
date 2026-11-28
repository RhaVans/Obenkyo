package com.Obenkyo.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.Obenkyo.data.model.KanjiGrouping
import com.Obenkyo.data.model.SelectionAlgorithm
import com.Obenkyo.data.model.TestInputMode
import com.Obenkyo.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.obenkyoDataStore: DataStore<Preferences> by preferencesDataStore(name = "obenkyo_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val showRomaji: Boolean = true,
    val motionEnabledPref: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val languageCode: String = "",
    val defaultAlgorithm: SelectionAlgorithm = SelectionAlgorithm.WEIGHTED_RANDOM,
    val defaultTestMode: TestInputMode = TestInputMode.MULTIPLE_CHOICE,
    val defaultQuizLength: Int = 10,
    val dailyGoal: Int = 20,
    val kanjiGrouping: KanjiGrouping = KanjiGrouping.JLPT,
    val customFontPath: String = "",
    val customFontName: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val hasSeenHomeTour: Boolean = false,
    val startingTrack: String = "HIRAGANA" // "HIRAGANA" | "JLPT_N5" | "JLPT_N4"
)

class SettingsRepository(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.obenkyoDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[KEY_THEME]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.LIGHT,
            showRomaji = prefs[KEY_SHOW_ROMAJI] ?: true,
            motionEnabledPref = prefs[KEY_MOTION_ENABLED] ?: true,
            hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
            languageCode = prefs[KEY_LANGUAGE] ?: "",
            defaultAlgorithm = prefs[KEY_ALGORITHM]?.let { name ->
                SelectionAlgorithm.entries.firstOrNull { it.name == name }
            } ?: SelectionAlgorithm.WEIGHTED_RANDOM,
            defaultTestMode = prefs[KEY_TEST_MODE]?.let { name ->
                TestInputMode.entries.firstOrNull { it.name == name }
            } ?: TestInputMode.MULTIPLE_CHOICE,
            defaultQuizLength = (prefs[KEY_QUIZ_LENGTH] ?: 10).coerceIn(5, 50),
            dailyGoal = (prefs[KEY_DAILY_GOAL] ?: 20).coerceIn(5, 200),
            kanjiGrouping = prefs[KEY_KANJI_GROUPING]?.let { name ->
                KanjiGrouping.entries.firstOrNull { it.name == name }
            } ?: KanjiGrouping.JLPT,
            customFontPath = prefs[KEY_FONT_PATH] ?: "",
            customFontName = prefs[KEY_FONT_NAME] ?: "",
            hasCompletedOnboarding = prefs[KEY_ONBOARDED] ?: false,
            hasSeenHomeTour = prefs[KEY_SEEN_TOUR] ?: false,
            startingTrack = prefs[KEY_STARTING_TRACK] ?: "HIRAGANA"
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.obenkyoDataStore.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun setShowRomaji(show: Boolean) {
        context.obenkyoDataStore.edit { it[KEY_SHOW_ROMAJI] = show }
    }

    suspend fun setMotionEnabled(enabled: Boolean) {
        context.obenkyoDataStore.edit { it[KEY_MOTION_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.obenkyoDataStore.edit { it[KEY_HAPTICS_ENABLED] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.obenkyoDataStore.edit { it[KEY_LANGUAGE] = code }
    }

    suspend fun setDefaultAlgorithm(algorithm: SelectionAlgorithm) {
        context.obenkyoDataStore.edit { it[KEY_ALGORITHM] = algorithm.name }
    }

    suspend fun setDefaultTestMode(mode: TestInputMode) {
        context.obenkyoDataStore.edit { it[KEY_TEST_MODE] = mode.name }
    }

    suspend fun setDefaultQuizLength(length: Int) {
        context.obenkyoDataStore.edit { it[KEY_QUIZ_LENGTH] = length.coerceIn(5, 50) }
    }

    suspend fun setDailyGoal(goal: Int) {
        context.obenkyoDataStore.edit { it[KEY_DAILY_GOAL] = goal.coerceIn(5, 200) }
    }

    suspend fun setKanjiGrouping(grouping: KanjiGrouping) {
        context.obenkyoDataStore.edit { it[KEY_KANJI_GROUPING] = grouping.name }
    }

    suspend fun setCustomFont(path: String, displayName: String) {
        context.obenkyoDataStore.edit {
            it[KEY_FONT_PATH] = path
            it[KEY_FONT_NAME] = displayName
        }
    }

    suspend fun setStartingTrack(track: String) {
        context.obenkyoDataStore.edit {
            it[KEY_STARTING_TRACK] = track
            if (track == "HIRAGANA") {
                it[KEY_SHOW_ROMAJI] = true
            }
        }
    }

    suspend fun setHasSeenHomeTour(seen: Boolean) {
        context.obenkyoDataStore.edit { it[KEY_SEEN_TOUR] = seen }
    }

    suspend fun completeOnboarding(
        startingTrack: String,
        dailyGoal: Int,
        showRomaji: Boolean
    ) {
        context.obenkyoDataStore.edit {
            it[KEY_STARTING_TRACK] = startingTrack
            it[KEY_DAILY_GOAL] = dailyGoal.coerceIn(5, 200)
            it[KEY_SHOW_ROMAJI] = showRomaji
            it[KEY_ONBOARDED] = true
        }
    }

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_SHOW_ROMAJI = booleanPreferencesKey("show_romaji")
        private val KEY_MOTION_ENABLED = booleanPreferencesKey("motion_enabled")
        private val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        private val KEY_LANGUAGE = stringPreferencesKey("language_code")
        private val KEY_ALGORITHM = stringPreferencesKey("default_algorithm")
        private val KEY_TEST_MODE = stringPreferencesKey("default_test_mode")
        private val KEY_QUIZ_LENGTH = intPreferencesKey("default_quiz_length")
        private val KEY_DAILY_GOAL = intPreferencesKey("daily_goal")
        private val KEY_KANJI_GROUPING = stringPreferencesKey("kanji_grouping")
        private val KEY_FONT_PATH = stringPreferencesKey("custom_font_path")
        private val KEY_FONT_NAME = stringPreferencesKey("custom_font_name")
        private val KEY_ONBOARDED = booleanPreferencesKey("has_completed_onboarding")
        private val KEY_SEEN_TOUR = booleanPreferencesKey("has_seen_home_tour")
        private val KEY_STARTING_TRACK = stringPreferencesKey("starting_track")
    }
}
