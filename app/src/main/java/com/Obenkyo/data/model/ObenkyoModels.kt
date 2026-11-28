package com.Obenkyo.data.model

import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class StudyModule(val label: String, val code: String) {
    HIRAGANA("Hiragana", "H"),
    KATAKANA("Katakana", "K"),
    KANJI("Kanji", "1"),
    VOCAB("Vocabulary", "V"),
    PARTICLES("Particles", "D"),
    NUMBERS("Numbers & Time", "N"),
    FLASHCARDS("Flashcards", "F"),
    GRAMMAR("Grammar", "G")
}

enum class MasteryLed { UNSEEN, GREEN, YELLOW, AMBER, RED }

enum class SelectionAlgorithm(val label: String, val code: String) {
    WEIGHTED_RANDOM("Weighted Random", "P"),
    RANDOM("Random", "R"),
    EVERY_ONCE("Every Item Once", "O"),
    EVERY_CORRECT_ONCE("Every Item Correct Once", "G"),
    CONTINUOUS("Continuous", "C")
}

enum class TestInputMode(val label: String, val code: String) {
    MULTIPLE_CHOICE("Multiple Choice", "Q"),
    KANA_KEYBOARD("Kana Table Keyboard", "K"),
    HANDWRITING_DRAW("Handwriting Draw", "D")
}

enum class KanjiGrouping(val label: String) {
    JLPT("JLPT"),
    SCHOOL("School Grade"),
    HEISIG("Heisig (RTK)"),
    MANIETTE("Maniette"),
    PERSONAL("Personal Lists")
}

enum class KanaGroup { GOJUON, DAKUTEN, YOON }

enum class ScriptType { HIRAGANA, KATAKANA }

data class KanjiEntry(
    val char: String,
    val jlpt: Int,
    val school: Int,
    val strokeCount: Int,
    val freq: Int,
    val skip: String,
    val nelsonN: String,
    val nelsonC: Int,
    val contextRank: Int,
    val halpernNjecd: Int,
    val halpernKkld: Int,
    val gakken: Int,
    val rememb: Int,
    val maniette: Int,
    val onReadings: List<String>,
    val kunReadings: List<String>,
    val meanings: Map<String, String>,
    val activeMeaning: String,
    val weight: Int = 25,
    val isSeen: Boolean = false
) {
    val masteryLed: MasteryLed
        get() = ledFromWeight(weight, isSeen)
}

data class StrokeSpec(
    val svgPath: String,
    val levelTag: String = "",
    val isAlt: Boolean = false,
    val isSmall: Boolean = false,
    val isLoose: Boolean = false,
    val checkEnd: Boolean = true,
    val allowInverse: Boolean = true,
    val allowBoth: Boolean = true
)

data class KanjiDecompositionItem(
    val char: String,
    val onReadings: List<String>,
    val kunReadings: List<String>,
    val meaning: String
)

data class KanaEntry(
    val code: String,
    val char: String,
    val romaji: String,
    val script: ScriptType,
    val group: KanaGroup,
    val isLarge: Boolean = false,
    val isHidden: Boolean = false,
    val weight: Int = 25,
    val isSeen: Boolean = false
) {
    val masteryLed: MasteryLed
        get() = ledFromWeight(weight, isSeen)
}

data class VocabEntry(
    val id: Int,
    val kanji: String,
    val reading: String,
    val meaningEn: String,
    val meaningFr: String,
    val flags: String,
    val jlpt: Int,
    val activeMeaning: String,
    val weight: Int = 25,
    val isSeen: Boolean = false
) {
    val masteryLed: MasteryLed
        get() = ledFromWeight(weight, isSeen)
}

data class NumberEntry(
    val code: String,
    val valueText: String,
    val kanji: String,
    val kana: String,
    val romaji: String,
    val altKanji: String = "",
    val altKana: String = "",
    val isSpecial: Boolean = false
)

data class ParticleOption(
    val tag: String,
    val feedback: String,
    val isSpecialFalse: Boolean = false
)

data class ParticleExercise(
    val caseId: String,
    val options: List<ParticleOption>
)

data class ParticleMeaning(
    val casePattern: String,
    val sentenceId: String,
    val explanation: String,
    val exercises: List<ParticleExercise>
)

data class ParticleLesson(
    val particleTag: String,
    val title: String,
    val meanings: List<ParticleMeaning>
)

data class TatoebaSentence(
    val id: Int,
    val rawPhrase: String,
    val kanjiReadings: List<String>,
    val flags: String,
    val translationEn: String,
    val translationFr: String
)

data class GrammarLesson(
    val rawName: String,
    val chapterOrder: Int,
    val isSectionHeader: Boolean,
    val title: String
)

@Serializable
data class StudySession(
    val id: Long = 0,
    val timestampMs: Long,
    val module: String,
    val itemsReviewed: Int,
    val correctCount: Int,
    val durationSeconds: Int
)

@Serializable
data class ItemWeightRecord(
    val itemType: String,
    val itemKey: String,
    val weight: Int,
    val correctCount: Int,
    val errorCount: Int,
    val lastReviewedMs: Long
)

@Serializable
data class PersonalListRecord(
    val id: Long = 0,
    val name: String,
    val listType: String, // "KANJI" | "VOCAB"
    val createdAtMs: Long,
    val itemKeys: List<String> = emptyList()
)

data class PersonalListSummary(
    val id: Long,
    val name: String,
    val listType: String,
    val itemCount: Int,
    val createdAtMs: Long
)

data class CategoryMastery(
    val id: String,
    val label: String,
    val tag: String,
    val masteredCount: Int,
    val totalCount: Int
) {
    val progress: Float
        get() = if (totalCount > 0) (masteredCount.toFloat() / totalCount).coerceIn(0f, 1f) else 0f
}

data class DailyActivityPoint(
    val label: String,
    val fullDateLabel: String,
    val itemsReviewed: Int,
    val sessionsCount: Int,
    val correctCount: Int
)

data class DashboardStats(
    val kanjiMastered: Int = 0,
    val kanjiTotal: Int = 2494,
    val vocabKanaMastered: Int = 0,
    val vocabKanaTotal: Int = 16725,
    val totalSessions: Int = 0,
    val accuracyPercent: Int = 0,
    val streakDays: Int = 0,
    val todayReviewed: Int = 0,
    val dailyGoal: Int = 20,
    val dueWeakCount: Int = 0,
    val overallMasteryPercent: Int = 0
)

data class DbIntegrityReport(
    val isHealthy: Boolean,
    val dbPath: String,
    val dbSizeBytes: Long,
    val quickCheckResult: String,
    val infoCount: Int,
    val edictCount: Int,
    val kanjivgCount: Int,
    val tatoebaCount: Int
)

sealed interface SearchHit {
    val key: String
    val primary: String
    val secondary: String
    val badge: String

    data class KanjiHit(val entry: KanjiEntry) : SearchHit {
        override val key: String = "K:${entry.char}"
        override val primary: String = entry.char
        override val secondary: String = entry.activeMeaning
        override val badge: String = if (entry.jlpt > 0) "JLPT N${entry.jlpt}" else "${entry.strokeCount} strokes"
    }

    data class VocabHit(val entry: VocabEntry) : SearchHit {
        override val key: String = "V:${entry.id}"
        override val primary: String = "${entry.kanji} (${entry.reading})"
        override val secondary: String = entry.activeMeaning
        override val badge: String = if (entry.jlpt > 0) "JLPT N${entry.jlpt}" else "Vocabulary"
    }

    data class KanaHit(val entry: KanaEntry) : SearchHit {
        override val key: String = "${entry.script.name}:${entry.code}"
        override val primary: String = entry.char
        override val secondary: String = entry.romaji.lowercase()
        override val badge: String = entry.script.name.lowercase().replaceFirstChar { it.uppercase() }
    }

    data class GrammarHit(val lesson: GrammarLesson) : SearchHit {
        override val key: String = "G:${lesson.rawName}"
        override val primary: String = lesson.title
        override val secondary: String = "Tae Kim Grammar Guide"
        override val badge: String = "Grammar"
    }
}

@Serializable
data class BackupPayload(
    val version: Int = 2,
    val exportedAtMs: Long,
    val sessions: List<StudySession>,
    val weights: List<ItemWeightRecord>,
    val lists: List<PersonalListRecord>
)

data class ActiveTrackSummary(
    val id: String,
    val module: StudyModule,
    val title: String,
    val chunkLabel: String,
    val practicedCount: Int,
    val totalCount: Int,
    val jlptLevel: Int = 0
) {
    val progress: Float
        get() = if (totalCount > 0) (practicedCount.toFloat() / totalCount).coerceIn(0f, 1f) else 0f
}

data class DailyFeaturedItem(
    val module: StudyModule,
    val listType: String, // "KANJI" | "VOCAB"
    val itemKey: String,
    val displaySymbol: String,
    val readingPrimary: String,
    val readingSecondary: String,
    val meaning: String,
    val jlptLevel: Int
)

data class OnboardingTrialCard(
    val itemType: String, // StudyModule.code ("H", "1", "V")
    val itemKey: String,
    val displaySymbol: String,
    val readingHint: String,
    val answerTitle: String,
    val metaLabel: String
)

fun ledFromWeight(weight: Int, isSeen: Boolean): MasteryLed {
    if (!isSeen) return MasteryLed.UNSEEN
    return when {
        weight > 101 -> MasteryLed.RED
        weight > 51 -> MasteryLed.AMBER
        weight > 21 -> MasteryLed.YELLOW
        else -> MasteryLed.GREEN
    }
}
