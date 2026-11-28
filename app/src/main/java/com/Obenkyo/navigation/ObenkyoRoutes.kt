package com.Obenkyo.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface ObenkyoRoute {

    @Serializable
    data object Onboarding : ObenkyoRoute

    @Serializable
    data object Home : ObenkyoRoute

    @Serializable
    data object Courses : ObenkyoRoute

    @Serializable
    data object Stats : ObenkyoRoute

    @Serializable
    data object Settings : ObenkyoRoute

    @Serializable
    data class GlobalSearch(val initialQuery: String = "") : ObenkyoRoute

    @Serializable
    data class KanaTable(val script: String = "HIRAGANA") : ObenkyoRoute

    @Serializable
    data class KanjiExplorer(
        val initialGrouping: String = "JLPT",
        val initialBucket: Int = 5
    ) : ObenkyoRoute

    @Serializable
    data class KanjiDetail(val kanjiChar: String) : ObenkyoRoute

    @Serializable
    data class VocabExplorer(val initialJlpt: Int = 5) : ObenkyoRoute

    @Serializable
    data object ParticlesExplorer : ObenkyoRoute

    @Serializable
    data object GrammarList : ObenkyoRoute

    @Serializable
    data class GrammarReader(val rawName: String, val title: String) : ObenkyoRoute

    @Serializable
    data object NumbersTime : ObenkyoRoute

    @Serializable
    data class PersonalListDetail(
        val listId: Long,
        val listName: String,
        val listType: String
    ) : ObenkyoRoute

    @Serializable
    data class FlashcardDeck(
        val module: String = "KANJI",
        val categoryParam: String = "5",
        val groupMode: String = "JLPT",
        val personalListId: Long = -1L,
        val weakOnly: Boolean = false
    ) : ObenkyoRoute

    @Serializable
    data class ActiveTest(
        val module: String = "KANJI",
        val categoryParam: String = "5",
        val groupMode: String = "JLPT",
        val inputMode: String = "Q",
        val algorithm: String = "P",
        val questionCount: Int = 10,
        val personalListId: Long = -1L,
        val focusKeysCsv: String = ""
    ) : ObenkyoRoute
}
