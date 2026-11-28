package com.Obenkyo.data.repository

import android.content.Context
import android.net.Uri
import com.Obenkyo.data.assets.LegacyAssetParsers
import com.Obenkyo.data.assets.LessonsBundle
import com.Obenkyo.data.backup.BackupManager
import com.Obenkyo.data.backup.ImportSummary
import com.Obenkyo.data.db.BootstrapState
import com.Obenkyo.data.db.DatabaseBootstrapManager
import com.Obenkyo.data.db.ReferenceDatabase
import com.Obenkyo.data.db.UserProgressDb
import com.Obenkyo.data.model.ActiveTrackSummary
import com.Obenkyo.data.model.BackupPayload
import com.Obenkyo.data.model.CategoryMastery
import com.Obenkyo.data.model.DailyActivityPoint
import com.Obenkyo.data.model.DailyFeaturedItem
import com.Obenkyo.data.model.DashboardStats
import com.Obenkyo.data.model.DbIntegrityReport
import com.Obenkyo.data.model.GrammarLesson
import com.Obenkyo.data.model.ItemWeightRecord
import com.Obenkyo.data.model.KanaEntry
import com.Obenkyo.data.model.KanjiDecompositionItem
import com.Obenkyo.data.model.KanjiEntry
import com.Obenkyo.data.model.OnboardingTrialCard
import com.Obenkyo.data.model.ParticleLesson
import com.Obenkyo.data.model.PersonalListSummary
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.SearchHit
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.model.StudySession
import com.Obenkyo.data.model.TatoebaSentence
import com.Obenkyo.data.model.VocabEntry
import com.Obenkyo.data.settings.AppSettings
import com.Obenkyo.data.settings.SettingsRepository
import com.Obenkyo.domain.WeightedEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale

class ObenkyoRepository(private val appContext: Context) {

    val bootstrapManager = DatabaseBootstrapManager(appContext)
    val referenceDb = ReferenceDatabase(bootstrapManager.dbFile)
    val userDb = UserProgressDb(appContext)
    val settings = SettingsRepository(appContext)

    val bootstrapState: StateFlow<BootstrapState> = bootstrapManager.state
    val settingsFlow: Flow<AppSettings> = settings.settingsFlow
    val personalListsFlow: Flow<List<PersonalListSummary>> = userDb.observePersonalLists()

    @Volatile
    private var cachedLessonsLang: String? = null

    @Volatile
    private var cachedLessons: LessonsBundle? = null

    @Volatile
    private var cachedKanaStrokes: Map<String, List<StrokeSpec>>? = null

    suspend fun initializeDatabase(forceReextract: Boolean = false): DbIntegrityReport {
        if (forceReextract) referenceDb.close()
        return bootstrapManager.ensureInitialized(forceReextract)
    }

    suspend fun activeLangCode(): String {
        val code = settingsFlow.first().languageCode
        return com.Obenkyo.data.settings.AppLanguage.resolveEffective(code).code
    }

    val dashboardStatsFlow: Flow<DashboardStats> = combine(
        userDb.observeChanges(),
        settingsFlow,
        bootstrapState
    ) { _, appSettings, boot ->
        if (boot !is BootstrapState.Ready) {
            return@combine DashboardStats(dailyGoal = appSettings.dailyGoal)
        }
        computeDashboardStats(appSettings.dailyGoal)
    }

    suspend fun computeDashboardStats(dailyGoal: Int): DashboardStats = withContext(Dispatchers.IO) {
        val kanjiWeights = userDb.getWeightMap(StudyModule.KANJI.code)
        val vocabWeights = userDb.getWeightMap(StudyModule.VOCAB.code)
        val hiraWeights = userDb.getWeightMap(StudyModule.HIRAGANA.code)
        val kataWeights = userDb.getWeightMap(StudyModule.KATAKANA.code)
        val sessions = userDb.getAllSessions()

        val kanjiTotal = referenceDb.getKanjiTotalsByJlpt().values.sum().coerceAtLeast(1)
        val vocabTotal = referenceDb.getVocabTotalsByJlpt().values.sum().coerceAtLeast(1)
        val lessons = getLessons()
        val kanaTotal = lessons.hiragana.size + lessons.katakana.size

        val kanjiMastered = kanjiWeights.values.count { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 }
        val vocabMastered = vocabWeights.values.count { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 }
        val kanaMastered = (hiraWeights.values + kataWeights.values)
            .count { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 }

        val reviewedAll = (kanjiWeights.values + vocabWeights.values + hiraWeights.values + kataWeights.values)
            .filter { (it.correctCount + it.errorCount) > 0 }
        val dueWeak = reviewedAll.count { it.weight > 21 }

        val totalReviewed = sessions.sumOf { it.itemsReviewed }
        val totalCorrect = sessions.sumOf { it.correctCount }
        val accuracy = if (totalReviewed > 0) ((totalCorrect * 100f) / totalReviewed).toInt().coerceIn(0, 100) else 0

        val todayDay = WeightedEngine.epochDay(System.currentTimeMillis())
        val todayReviewed = sessions
            .filter { WeightedEngine.epochDay(it.timestampMs) == todayDay }
            .sumOf { it.itemsReviewed }

        val streak = WeightedEngine.computeStreakDays(sessions.map { it.timestampMs })
        val totalMastered = kanjiMastered + vocabMastered + kanaMastered
        val totalItems = kanjiTotal + vocabTotal + kanaTotal
        val overallPct = if (totalItems > 0) ((totalMastered * 100f) / totalItems).toInt().coerceIn(0, 100) else 0

        DashboardStats(
            kanjiMastered = kanjiMastered,
            kanjiTotal = kanjiTotal,
            vocabKanaMastered = vocabMastered + kanaMastered,
            vocabKanaTotal = vocabTotal + kanaTotal,
            totalSessions = sessions.size,
            accuracyPercent = accuracy,
            streakDays = streak,
            todayReviewed = todayReviewed,
            dailyGoal = dailyGoal,
            dueWeakCount = dueWeak,
            overallMasteryPercent = overallPct
        )
    }

    suspend fun getDailyActivity(days: Int, module: StudyModule? = null): List<DailyActivityPoint> {
        return userDb.getDailyActivity(days, module?.code)
    }

    suspend fun getAllSessions(module: StudyModule? = null): List<StudySession> {
        return userDb.getAllSessions(module?.code)
    }

    suspend fun getCategoryMastery(moduleFilter: StudyModule? = null): List<CategoryMastery> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<CategoryMastery>()
            if (moduleFilter == null || moduleFilter == StudyModule.HIRAGANA) {
                val h = getLessons().hiragana
                val w = userDb.getWeightMap(StudyModule.HIRAGANA.code)
                val m = h.count { e -> w[e.char]?.let { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 } == true }
                result.add(CategoryMastery("hiragana", "Hiragana", "Kana", m, h.size))
            }
            if (moduleFilter == null || moduleFilter == StudyModule.KATAKANA) {
                val k = getLessons().katakana
                val w = userDb.getWeightMap(StudyModule.KATAKANA.code)
                val m = k.count { e -> w[e.char]?.let { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 } == true }
                result.add(CategoryMastery("katakana", "Katakana", "Kana", m, k.size))
            }
            if (moduleFilter == null || moduleFilter == StudyModule.KANJI) {
                val w = userDb.getWeightMap(StudyModule.KANJI.code)
                val byJlpt = referenceDb.getAllKanjiCharsByJlpt()
                listOf(5, 4, 3, 2, 1).forEach { lvl ->
                    val chars = byJlpt[lvl].orEmpty()
                    val m = chars.count { ch -> w[ch]?.let { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 } == true }
                    result.add(CategoryMastery("kanji_n$lvl", "JLPT N$lvl Kanji", "Kanji", m, chars.size))
                }
            }
            if (moduleFilter == null || moduleFilter == StudyModule.VOCAB) {
                val w = userDb.getWeightMap(StudyModule.VOCAB.code)
                val byJlpt = referenceDb.getAllVocabIdsByJlpt()
                listOf(5, 4, 3, 2, 1).forEach { lvl ->
                    val ids = byJlpt[lvl].orEmpty()
                    val m = ids.count { id -> w[id]?.let { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 } == true }
                    result.add(CategoryMastery("vocab_n$lvl", "JLPT N$lvl Vocab", "Vocab", m, ids.size))
                }
            }
            result
        }

    suspend fun getLessons(): LessonsBundle = withContext(Dispatchers.IO) {
        val lang = activeLangCode()
        cachedLessons?.takeIf { cachedLessonsLang == lang } ?: LegacyAssetParsers.parseLessons(appContext, lang).also {
            cachedLessons = it
            cachedLessonsLang = lang
        }
    }

    suspend fun getKanaEntries(script: ScriptType): List<KanaEntry> = withContext(Dispatchers.IO) {
        val raw = getLessons().let { if (script == ScriptType.HIRAGANA) it.hiragana else it.katakana }
        val moduleCode = if (script == ScriptType.HIRAGANA) StudyModule.HIRAGANA.code else StudyModule.KATAKANA.code
        val weights = userDb.getWeightMap(moduleCode)
        raw.map { entry ->
            val rec = weights[entry.char]
            entry.copy(
                weight = rec?.weight ?: WeightedEngine.DEFAULT_WEIGHT,
                isSeen = rec != null && (rec.correctCount + rec.errorCount) > 0
            )
        }
    }

    suspend fun getKanaStrokes(kana: String): List<StrokeSpec> = withContext(Dispatchers.IO) {
        val map = cachedKanaStrokes ?: LegacyAssetParsers.parseKanaStrokeMap(appContext).also {
            cachedKanaStrokes = it
        }
        LegacyAssetParsers.getStrokesForKana(map, kana)
    }

    suspend fun getKanjiByJlpt(jlptLevel: Int): List<KanjiEntry> {
        val lang = activeLangCode()
        return attachKanjiWeights(referenceDb.getKanjiByJlpt(jlptLevel, lang))
    }

    suspend fun getKanjiBySchool(schoolLevel: Int): List<KanjiEntry> {
        val lang = activeLangCode()
        return attachKanjiWeights(referenceDb.getKanjiBySchool(schoolLevel, lang))
    }

    suspend fun getKanjiByHeisigChapter(chapter: Int): List<KanjiEntry> {
        val lang = activeLangCode()
        return attachKanjiWeights(referenceDb.getKanjiByHeisigChapter(chapter, lang))
    }

    suspend fun getKanjiByManietteChapter(chapter: Int): List<KanjiEntry> {
        val lang = activeLangCode()
        return attachKanjiWeights(referenceDb.getKanjiByManietteChapter(chapter, lang))
    }

    suspend fun getKanjiByPersonalList(listId: Long): List<KanjiEntry> {
        val keys = userDb.getListItemKeys(listId)
        val lang = activeLangCode()
        return attachKanjiWeights(referenceDb.getKanjiByChars(keys, lang))
    }

    suspend fun getWeakKanji(): List<KanjiEntry> {
        val keys = userDb.getWeakKeys(StudyModule.KANJI.code, minWeight = 22, limit = 60)
        if (keys.isEmpty()) return emptyList()
        return attachKanjiWeights(referenceDb.getKanjiByChars(keys, activeLangCode()))
    }

    suspend fun getKanjiDetail(kanjiChar: String): KanjiEntry? {
        val entry = referenceDb.getKanjiDetail(kanjiChar, activeLangCode()) ?: return null
        val rec = userDb.getWeightRecord(StudyModule.KANJI.code, kanjiChar)
        return entry.copy(
            weight = rec?.weight ?: WeightedEngine.DEFAULT_WEIGHT,
            isSeen = rec != null && (rec.correctCount + rec.errorCount) > 0
        )
    }

    suspend fun getKanjiStrokes(kanjiChar: String): List<StrokeSpec> = referenceDb.getKanjiStrokes(kanjiChar)

    suspend fun getKanjiDecompositions(kanjiChar: String): List<KanjiDecompositionItem> =
        referenceDb.getKanjiDecompositions(kanjiChar, activeLangCode())

    suspend fun getVocabByJlpt(jlptLevel: Int): List<VocabEntry> {
        val lang = activeLangCode()
        return attachVocabWeights(referenceDb.getVocabByJlpt(jlptLevel, lang))
    }

    suspend fun getVocabByPersonalList(listId: Long): List<VocabEntry> {
        val ids = userDb.getListItemKeys(listId).mapNotNull { it.toIntOrNull() }
        return attachVocabWeights(referenceDb.getVocabByIds(ids, activeLangCode()))
    }

    suspend fun getWeakVocab(): List<VocabEntry> {
        val ids = userDb.getWeakKeys(StudyModule.VOCAB.code, minWeight = 22, limit = 60)
            .mapNotNull { it.toIntOrNull() }
        if (ids.isEmpty()) return emptyList()
        return attachVocabWeights(referenceDb.getVocabByIds(ids, activeLangCode()))
    }

    private suspend fun attachKanjiWeights(entries: List<KanjiEntry>): List<KanjiEntry> {
        val weights = userDb.getWeightMap(StudyModule.KANJI.code)
        return entries.map { e ->
            val rec = weights[e.char]
            e.copy(
                weight = rec?.weight ?: WeightedEngine.DEFAULT_WEIGHT,
                isSeen = rec != null && (rec.correctCount + rec.errorCount) > 0
            )
        }
    }

    private suspend fun attachVocabWeights(entries: List<VocabEntry>): List<VocabEntry> {
        val weights = userDb.getWeightMap(StudyModule.VOCAB.code)
        return entries.map { e ->
            val rec = weights[e.id.toString()]
            e.copy(
                weight = rec?.weight ?: WeightedEngine.DEFAULT_WEIGHT,
                isSeen = rec != null && (rec.correctCount + rec.errorCount) > 0
            )
        }
    }

    suspend fun getParticles(): List<ParticleLesson> = withContext(Dispatchers.IO) {
        LegacyAssetParsers.parseParticles(appContext, activeLangCode())
    }

    suspend fun getTatoebaForCase(caseCode: String): List<TatoebaSentence> =
        referenceDb.getTatoebaSentencesForCase(caseCode)

    suspend fun getTatoebaById(id: Int): TatoebaSentence? =
        referenceDb.getTatoebaById(id)

    suspend fun getGrammarLessons(): List<GrammarLesson> = withContext(Dispatchers.IO) {
        LegacyAssetParsers.listGrammarLessons(appContext, activeLangCode())
    }

    suspend fun readGrammarHtml(rawName: String): String = withContext(Dispatchers.IO) {
        LegacyAssetParsers.readGrammarHtml(appContext, rawName, activeLangCode())
    }

    suspend fun readRawText(rawName: String): String = withContext(Dispatchers.IO) {
        LegacyAssetParsers.readRawText(appContext, rawName, activeLangCode())
    }

    suspend fun globalSearch(query: String): List<SearchHit> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val lang = activeLangCode()

        val hits = mutableListOf<SearchHit>()
        val lessons = getLessons()
        (lessons.hiragana + lessons.katakana)
            .filter {
                it.char.contains(q, ignoreCase = true) ||
                    it.romaji.equals(q, ignoreCase = true) ||
                    it.code.equals(q, ignoreCase = true)
            }
            .take(8)
            .forEach { hits.add(SearchHit.KanaHit(it)) }

        attachKanjiWeights(referenceDb.searchKanji(query = q, langCode = lang, limit = 20))
            .forEach { hits.add(SearchHit.KanjiHit(it)) }

        attachVocabWeights(referenceDb.searchVocab(query = q, langCode = lang, limit = 25))
            .forEach { hits.add(SearchHit.VocabHit(it)) }

        getGrammarLessons()
            .filter { !it.isSectionHeader && it.title.contains(q, ignoreCase = true) }
            .take(6)
            .forEach { hits.add(SearchHit.GrammarHit(it)) }

        hits
    }

    suspend fun recordItemReview(
        itemType: String,
        itemKey: String,
        isCorrect: Boolean
    ): Pair<ItemWeightRecord?, ItemWeightRecord> {
        val prev = userDb.getWeightRecord(itemType, itemKey)
        val updated = userDb.recordItemReview(itemType, itemKey, isCorrect)
        return prev to updated
    }

    suspend fun restoreItemWeight(previous: ItemWeightRecord?, itemType: String, itemKey: String) {
        userDb.restoreItemWeight(previous, itemType, itemKey)
    }

    suspend fun recordSession(
        module: StudyModule,
        itemsReviewed: Int,
        correctCount: Int,
        durationSeconds: Int
    ) {
        userDb.recordSession(module.code, itemsReviewed, correctCount, durationSeconds)
    }

    suspend fun createPersonalList(name: String, listType: String): Long =
        userDb.createPersonalList(name, listType)

    suspend fun renamePersonalList(listId: Long, newName: String) =
        userDb.renamePersonalList(listId, newName)

    suspend fun deletePersonalList(listId: Long) =
        userDb.deletePersonalList(listId)

    suspend fun getListsContainingItem(listType: String, itemKey: String): Set<Long> =
        userDb.getListsContainingItem(listType, itemKey)

    suspend fun toggleItemInList(listId: Long, itemKey: String): Boolean =
        userDb.toggleItemInList(listId, itemKey)

    suspend fun resetAllWeights() = userDb.resetAllWeights()

    suspend fun getActiveTrackSummaries(startingTrack: String): List<ActiveTrackSummary> =
        withContext(Dispatchers.IO) {
            val hira = getKanaEntries(ScriptType.HIRAGANA).filter { !it.isHidden }
            val kata = getKanaEntries(ScriptType.KATAKANA).filter { !it.isHidden }
            val hiraChunk = selectCurrentKanaChunk(hira)
            val kataChunk = selectCurrentKanaChunk(kata)

            val kanjiWeights = userDb.getWeightMap(StudyModule.KANJI.code)
            val kanjiByJlpt = referenceDb.getAllKanjiCharsByJlpt()
            val n5Chars = kanjiByJlpt[5].orEmpty()
            val n4Chars = kanjiByJlpt[4].orEmpty()
            val n5Mastered = n5Chars.count { ch -> kanjiWeights[ch]?.let { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 } == true }
            val n4Mastered = n4Chars.count { ch -> kanjiWeights[ch]?.let { (it.correctCount + it.errorCount) > 0 && it.weight <= 21 } == true }

            val hiraTrack = ActiveTrackSummary(
                id = "track_hira",
                module = StudyModule.HIRAGANA,
                title = "Hiragana",
                chunkLabel = hiraChunk.first,
                practicedCount = hiraChunk.second,
                totalCount = hiraChunk.third
            )
            val kataTrack = ActiveTrackSummary(
                id = "track_kata",
                module = StudyModule.KATAKANA,
                title = "Katakana",
                chunkLabel = kataChunk.first,
                practicedCount = kataChunk.second,
                totalCount = kataChunk.third
            )
            val n5Track = ActiveTrackSummary(
                id = "track_n5",
                module = StudyModule.KANJI,
                title = "JLPT N5 Kanji",
                chunkLabel = "Essentials",
                practicedCount = n5Mastered,
                totalCount = n5Chars.size,
                jlptLevel = 5
            )
            val n4Track = ActiveTrackSummary(
                id = "track_n4",
                module = StudyModule.KANJI,
                title = "JLPT N4 Kanji",
                chunkLabel = "Core",
                practicedCount = n4Mastered,
                totalCount = n4Chars.size,
                jlptLevel = 4
            )
            when (startingTrack) {
                "JLPT_N5" -> listOf(n5Track, hiraTrack, kataTrack)
                "JLPT_N4" -> listOf(n4Track, n5Track, hiraTrack)
                else -> listOf(hiraTrack, kataTrack, n5Track)
            }
        }

    private fun selectCurrentKanaChunk(entries: List<KanaEntry>): Triple<String, Int, Int> {
        if (entries.isEmpty()) return Triple("Set 1", 0, 0)
        val chunks = entries.chunked(15)
        val chosenIndex = chunks.indexOfFirst { chunk ->
            chunk.any { !it.isSeen || it.weight > 21 }
        }.takeIf { it >= 0 } ?: 0
        val chunk = chunks[chosenIndex]
        val practiced = chunk.count { it.isSeen }
        val rangeLabel = "Set ${chosenIndex + 1} (${chunk.first().char} – ${chunk.last().char})"
        return Triple(rangeLabel, practiced, chunk.size)
    }

    suspend fun getDailyFeaturedItem(startingTrack: String): DailyFeaturedItem? =
        withContext(Dispatchers.IO) {
            val lang = activeLangCode()
            val day = WeightedEngine.epochDay(System.currentTimeMillis()).toInt().coerceAtLeast(0)
            val targetJlpt = if (startingTrack == "JLPT_N4") 4 else 5
            val showWord = day % 2 == 1
            if (showWord) {
                val pick = referenceDb.getDailyVocabPick(targetJlpt, day, lang)
                if (pick != null) {
                    return@withContext DailyFeaturedItem(
                        module = StudyModule.VOCAB,
                        listType = "VOCAB",
                        itemKey = pick.id.toString(),
                        displaySymbol = pick.kanji,
                        readingPrimary = pick.reading,
                        readingSecondary = "",
                        meaning = pick.activeMeaning,
                        jlptLevel = if (pick.jlpt > 0) pick.jlpt else targetJlpt
                    )
                }
            }
            val k = referenceDb.getDailyKanjiPick(targetJlpt, day, lang)
                ?: return@withContext null
            DailyFeaturedItem(
                module = StudyModule.KANJI,
                listType = "KANJI",
                itemKey = k.char,
                displaySymbol = k.char,
                readingPrimary = k.kunReadings.take(2).joinToString(" · "),
                readingSecondary = k.onReadings.take(2).joinToString(" · "),
                meaning = k.activeMeaning,
                jlptLevel = if (k.jlpt > 0) k.jlpt else targetJlpt
            )
        }

    suspend fun isItemInFavorites(listType: String, itemKey: String): Boolean =
        withContext(Dispatchers.IO) {
            val fav = personalListsFlow.first()
                .firstOrNull { it.listType == listType && it.name.equals("Favorites", ignoreCase = true) }
                ?: return@withContext false
            itemKey in userDb.getListItemKeys(fav.id)
        }

    suspend fun toggleFavoriteItem(listType: String, itemKey: String): Boolean =
        withContext(Dispatchers.IO) {
            val existing = personalListsFlow.first()
                .firstOrNull { it.listType == listType && it.name.equals("Favorites", ignoreCase = true) }
            val listId = existing?.id ?: userDb.createPersonalList("Favorites", listType)
            userDb.toggleItemInList(listId, itemKey)
        }

    suspend fun loadOnboardingTrialCards(startingTrack: String): List<OnboardingTrialCard> =
        withContext(Dispatchers.IO) {
            when (startingTrack) {
                "JLPT_N5" -> {
                    val kanji = getKanjiByJlpt(5)
                    val preferred = listOf("日", "木", "水", "山", "川", "火")
                        .mapNotNull { ch -> kanji.firstOrNull { it.char == ch } }
                    val picked = (preferred + kanji).distinctBy { it.char }.take(3)
                    picked.map { entry ->
                        val reading = (entry.kunReadings.take(1) + entry.onReadings.take(1))
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        OnboardingTrialCard(
                            itemType = StudyModule.KANJI.code,
                            itemKey = entry.char,
                            displaySymbol = entry.char,
                            readingHint = reading.ifBlank { "${entry.strokeCount} strokes" },
                            answerTitle = entry.activeMeaning,
                            metaLabel = "JLPT N5"
                        )
                    }
                }
                "JLPT_N4" -> {
                    val vocab = getVocabByJlpt(4).filter { it.kanji.isNotBlank() && it.activeMeaning.isNotBlank() }
                    vocab.take(3).map { entry ->
                        OnboardingTrialCard(
                            itemType = StudyModule.VOCAB.code,
                            itemKey = entry.id.toString(),
                            displaySymbol = entry.kanji,
                            readingHint = entry.reading,
                            answerTitle = entry.activeMeaning,
                            metaLabel = "JLPT N4"
                        )
                    }
                }
                else -> {
                    val hira = getKanaEntries(ScriptType.HIRAGANA).filter { !it.isHidden }
                    val preferred = listOf("あ", "き", "す", "か", "さ", "た")
                        .mapNotNull { ch -> hira.firstOrNull { it.char == ch } }
                    val picked = (preferred + hira).distinctBy { it.char }.take(3)
                    picked.map { entry ->
                        OnboardingTrialCard(
                            itemType = StudyModule.HIRAGANA.code,
                            itemKey = entry.char,
                            displaySymbol = entry.char,
                            readingHint = entry.romaji.lowercase(),
                            answerTitle = "\"${entry.romaji.lowercase()}\"",
                            metaLabel = "Hiragana"
                        )
                    }
                }
            }
        }

    suspend fun recordOnboardingTrialCompletion(
        startingTrack: String,
        dailyGoal: Int,
        showRomaji: Boolean,
        outcomes: List<Pair<OnboardingTrialCard, Boolean>>
    ) {
        withContext(Dispatchers.IO) {
            outcomes.forEach { (card, isCorrect) ->
                userDb.recordItemReview(card.itemType, card.itemKey, isCorrect)
            }
            if (outcomes.isNotEmpty()) {
                val mod = when (startingTrack) {
                    "JLPT_N5" -> StudyModule.KANJI
                    "JLPT_N4" -> StudyModule.VOCAB
                    else -> StudyModule.HIRAGANA
                }
                userDb.recordSession(
                    module = mod.code,
                    itemsReviewed = outcomes.size,
                    correctCount = outcomes.count { it.second },
                    durationSeconds = 45
                )
            }
        }
        settings.completeOnboarding(
            startingTrack = startingTrack,
            dailyGoal = dailyGoal,
            showRomaji = showRomaji
        )
    }

    suspend fun exportBackup(uri: Uri): BackupPayload =
        BackupManager.exportProgressToUri(appContext, uri, userDb)

    suspend fun importBackup(uri: Uri): ImportSummary =
        BackupManager.importProgressFromUri(appContext, uri, userDb, referenceDb)

    suspend fun importCustomFont(uri: Uri): String =
        BackupManager.importCustomFontFromUri(appContext, uri, settings)
}
