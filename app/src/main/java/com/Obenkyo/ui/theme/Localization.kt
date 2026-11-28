package com.Obenkyo.ui.theme

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.Obenkyo.R
import com.Obenkyo.data.model.KanjiGrouping
import com.Obenkyo.data.model.MasteryLed
import com.Obenkyo.data.model.SelectionAlgorithm
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.model.TestInputMode
import com.Obenkyo.data.model.ThemeMode
import com.Obenkyo.data.settings.AppLanguage

val LocalAppResources = staticCompositionLocalOf<Resources> {
    error("LocalAppResources is not provided")
}

@Composable
@ReadOnlyComposable
fun t(@StringRes id: Int, vararg args: Any): String {
    val res = LocalAppResources.current
    return if (args.isEmpty()) res.getString(id) else res.getString(id, *args)
}

@Composable
@ReadOnlyComposable
fun moduleLabel(module: StudyModule): String = when (module) {
    StudyModule.HIRAGANA -> t(R.string.ui_mod_hiragana)
    StudyModule.KATAKANA -> t(R.string.ui_mod_katakana)
    StudyModule.KANJI -> t(R.string.ui_mod_kanji)
    StudyModule.VOCAB -> t(R.string.ui_mod_vocab)
    StudyModule.PARTICLES -> t(R.string.ui_mod_particles)
    StudyModule.NUMBERS -> t(R.string.ui_mod_numbers)
    StudyModule.FLASHCARDS -> t(R.string.ui_mod_flashcards)
    StudyModule.GRAMMAR -> t(R.string.ui_mod_grammar)
}

@Composable
@ReadOnlyComposable
fun algorithmLabel(algo: SelectionAlgorithm): String = when (algo) {
    SelectionAlgorithm.WEIGHTED_RANDOM -> t(R.string.ui_algo_weighted)
    SelectionAlgorithm.RANDOM -> t(R.string.ui_algo_random)
    SelectionAlgorithm.EVERY_ONCE -> t(R.string.ui_algo_every_once)
    SelectionAlgorithm.EVERY_CORRECT_ONCE -> t(R.string.ui_algo_every_correct)
    SelectionAlgorithm.CONTINUOUS -> t(R.string.ui_algo_continuous)
}

@Composable
@ReadOnlyComposable
fun inputModeLabel(mode: TestInputMode): String = when (mode) {
    TestInputMode.MULTIPLE_CHOICE -> t(R.string.ui_input_mc)
    TestInputMode.KANA_KEYBOARD -> t(R.string.ui_input_kana_kb)
    TestInputMode.HANDWRITING_DRAW -> t(R.string.ui_input_draw)
}

@Composable
@ReadOnlyComposable
fun groupingLabel(grouping: KanjiGrouping): String = when (grouping) {
    KanjiGrouping.JLPT -> t(R.string.ui_group_jlpt)
    KanjiGrouping.SCHOOL -> t(R.string.ui_group_school)
    KanjiGrouping.HEISIG -> t(R.string.ui_group_heisig)
    KanjiGrouping.MANIETTE -> t(R.string.ui_group_maniette)
    KanjiGrouping.PERSONAL -> t(R.string.ui_group_personal)
}

@Composable
@ReadOnlyComposable
fun ledLabel(led: MasteryLed): String = when (led) {
    MasteryLed.UNSEEN -> t(R.string.ui_led_new)
    MasteryLed.GREEN -> t(R.string.ui_led_mastered)
    MasteryLed.YELLOW -> t(R.string.ui_led_learning)
    MasteryLed.AMBER -> t(R.string.ui_led_review)
    MasteryLed.RED -> t(R.string.ui_led_priority)
}

@Composable
@ReadOnlyComposable
fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.LIGHT -> t(R.string.ui_settings_theme_light)
    ThemeMode.DARK -> t(R.string.ui_settings_theme_dark)
    ThemeMode.SYSTEM -> t(R.string.ui_settings_theme_system)
}

@Composable
@ReadOnlyComposable
fun appLanguageLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.SYSTEM -> t(R.string.ui_lang_system)
    AppLanguage.INDONESIA -> t(R.string.ui_lang_id)
    AppLanguage.ENGLISH -> t(R.string.ui_lang_en)
    AppLanguage.JAPANESE -> t(R.string.ui_lang_ja)
}
