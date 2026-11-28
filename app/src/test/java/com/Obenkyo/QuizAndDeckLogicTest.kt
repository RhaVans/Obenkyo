package com.Obenkyo

import com.Obenkyo.data.db.ReferenceDatabase
import com.Obenkyo.data.model.ActiveTrackSummary
import com.Obenkyo.data.model.KanjiGrouping
import com.Obenkyo.data.model.SearchHit
import com.Obenkyo.data.model.SelectionAlgorithm
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.model.TestInputMode
import com.Obenkyo.data.model.VocabEntry
import com.Obenkyo.data.settings.AppLanguage
import com.Obenkyo.data.settings.AppSettings
import com.Obenkyo.ui.components.ObenkyoTab
import com.Obenkyo.ui.screens.formatCleanTatoeba
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizAndDeckLogicTest {

    @Test
    fun formatCleanTatoeba_stripsBracketsAndAngleMarkers() {
        val raw = "[高校生] <の> [時] <は> [毎日] [電車] <で> 通学していた。"
        assertEquals("高校生 の 時 は 毎日 電車 で 通学していた。", formatCleanTatoeba(raw))
    }

    @Test
    fun legacyGroupingTables_preserveCompleteChapterRanges() {
        assertEquals(62, ReferenceDatabase.REMEMB_GROUPS.size)
        assertEquals(1, ReferenceDatabase.REMEMB_GROUPS.first())
        assertEquals(2173, ReferenceDatabase.REMEMB_GROUPS.last())

        assertEquals(55, ReferenceDatabase.MANIETTE_GROUPS.size)
        assertEquals(1, ReferenceDatabase.MANIETTE_GROUPS.first())
        assertEquals(2045, ReferenceDatabase.MANIETTE_GROUPS.last())
    }

    @Test
    fun enumCodes_matchLegacyIdentifiers() {
        assertEquals(8, StudyModule.entries.size)
        assertEquals(5, SelectionAlgorithm.entries.size)
        assertEquals(3, TestInputMode.entries.size)
        assertEquals(5, KanjiGrouping.entries.size)

        assertTrue(StudyModule.entries.any { it.code == "H" })
        assertTrue(StudyModule.entries.any { it.code == "K" })
        assertTrue(StudyModule.entries.any { it.code == "1" })
        assertTrue(StudyModule.entries.any { it.code == "V" })
        assertTrue(TestInputMode.HANDWRITING_DRAW.code == "D")
        assertTrue(TestInputMode.KANA_KEYBOARD.code == "K")
    }

    @Test
    fun appLanguage_resolvesExclusivelyBetweenIndonesiaEnglishJapanese() {
        assertEquals(AppLanguage.INDONESIA, AppLanguage.resolveEffective("", deviceLanguage = "id"))
        assertEquals(AppLanguage.INDONESIA, AppLanguage.resolveEffective("", deviceLanguage = "in"))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.resolveEffective("", deviceLanguage = "ja"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveEffective("", deviceLanguage = "fr"))
        assertEquals(AppLanguage.INDONESIA, AppLanguage.resolveEffective("id", deviceLanguage = "en"))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.resolveEffective("ja", deviceLanguage = "id"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveEffective("en", deviceLanguage = "ja"))
    }

    @Test
    fun navigationTabs_strictlyFourAndOrderedForSmallScreens() {
        assertEquals(
            listOf(ObenkyoTab.HOME, ObenkyoTab.COURSES, ObenkyoTab.STATS, ObenkyoTab.SETTINGS),
            ObenkyoTab.entries.toList()
        )
        assertEquals(4, ObenkyoTab.entries.size)
    }

    @Test
    fun appSettings_iteration2Defaults_startWithOnboardingAndTourPending() {
        val defaults = AppSettings()
        assertFalse(defaults.hasCompletedOnboarding)
        assertFalse(defaults.hasSeenHomeTour)
        assertEquals("HIRAGANA", defaults.startingTrack)
    }

    @Test
    fun activeTrackSummary_andVocabBadge_avoidJargonAndClampProgress() {
        val track = ActiveTrackSummary(
            id = "track_hira",
            module = StudyModule.HIRAGANA,
            title = "Hiragana",
            chunkLabel = "Set 1",
            practicedCount = 12,
            totalCount = 15
        )
        assertEquals(0.8f, track.progress, 0.001f)

        val generalVocab = VocabEntry(
            id = 42,
            kanji = "山",
            reading = "やま",
            meaningEn = "mountain",
            meaningFr = "montagne",
            flags = "",
            jlpt = 0,
            activeMeaning = "mountain"
        )
        val badge = SearchHit.VocabHit(generalVocab).badge
        assertEquals("Vocabulary", badge)
        assertFalse(badge.contains("EDICT", ignoreCase = true))
    }
}
