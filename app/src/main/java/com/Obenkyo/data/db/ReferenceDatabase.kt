package com.Obenkyo.data.db

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.Obenkyo.data.model.KanjiDecompositionItem
import com.Obenkyo.data.model.KanjiEntry
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.data.model.TatoebaSentence
import com.Obenkyo.data.model.VocabEntry
import com.Obenkyo.domain.SvgPathParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Strictly read-only query gateway over the bundled reference database (obenkyo_v2.db).
 */
class ReferenceDatabase(private val dbFile: File) {

    @Volatile
    private var cachedDb: SQLiteDatabase? = null

    private fun db(): SQLiteDatabase {
        val current = cachedDb
        if (current != null && current.isOpen) return current
        return synchronized(this) {
            cachedDb?.takeIf { it.isOpen } ?: SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            ).also { cachedDb = it }
        }
    }

    fun close() {
        synchronized(this) {
            cachedDb?.close()
            cachedDb = null
        }
    }

    suspend fun getKanjiByJlpt(jlptLevel: Int, langCode: String = defaultLangCode()): List<KanjiEntry> =
        withContext(Dispatchers.IO) {
            queryKanjiList(
                selection = "JLPT = ?",
                args = arrayOf(jlptLevel.toString()),
                orderBy = "freq ASC, Stroke ASC",
                langCode = langCode
            )
        }

    suspend fun getKanjiBySchool(schoolLevel: Int, langCode: String = defaultLangCode()): List<KanjiEntry> =
        withContext(Dispatchers.IO) {
            val (sel, args) = if (schoolLevel == 9) {
                "School = 9 OR School = 0 OR School = 10" to emptyArray()
            } else {
                "School = ?" to arrayOf(schoolLevel.toString())
            }
            queryKanjiList(sel, args, "Stroke ASC, freq ASC", langCode)
        }

    suspend fun getKanjiByHeisigChapter(chapter: Int, langCode: String = defaultLangCode()): List<KanjiEntry> =
        withContext(Dispatchers.IO) {
            val idx = (chapter - 1).coerceIn(0, REMEMB_GROUPS.lastIndex)
            val start = REMEMB_GROUPS[idx]
            val end = if (idx >= REMEMB_GROUPS.lastIndex) 9999 else REMEMB_GROUPS[idx + 1] - 1
            queryKanjiList(
                selection = "Rememb >= ? AND Rememb <= ?",
                args = arrayOf(start.toString(), end.toString()),
                orderBy = "Rememb ASC",
                langCode = langCode
            )
        }

    suspend fun getKanjiByManietteChapter(chapter: Int, langCode: String = defaultLangCode()): List<KanjiEntry> =
        withContext(Dispatchers.IO) {
            val idx = (chapter - 1).coerceIn(0, MANIETTE_GROUPS.lastIndex)
            val start = MANIETTE_GROUPS[idx]
            val end = if (idx >= MANIETTE_GROUPS.lastIndex) 9999 else MANIETTE_GROUPS[idx + 1] - 1
            queryKanjiList(
                selection = "Maniette >= ? AND Maniette <= ?",
                args = arrayOf(start.toString(), end.toString()),
                orderBy = "Maniette ASC",
                langCode = langCode
            )
        }

    suspend fun getKanjiByChars(chars: List<String>, langCode: String = defaultLangCode()): List<KanjiEntry> =
        withContext(Dispatchers.IO) {
            if (chars.isEmpty()) return@withContext emptyList()
            val byChar = mutableMapOf<String, KanjiEntry>()
            chars.chunked(400).forEach { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                val rows = queryKanjiList("Char IN ($placeholders)", chunk.toTypedArray(), null, langCode)
                rows.forEach { byChar[it.char] = it }
            }
            chars.mapNotNull { byChar[it] }
        }

    suspend fun getKanjiDetail(kanjiChar: String, langCode: String = defaultLangCode()): KanjiEntry? =
        withContext(Dispatchers.IO) {
            queryKanjiList("Char = ?", arrayOf(kanjiChar), null, langCode).firstOrNull()
        }

    suspend fun getDailyKanjiPick(
        jlptLevel: Int,
        dayIndex: Int,
        langCode: String = defaultLangCode()
    ): KanjiEntry? = withContext(Dispatchers.IO) {
        val count = db().rawQuery("SELECT COUNT(*) FROM INFO WHERE JLPT = ?", arrayOf(jlptLevel.toString())).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        if (count <= 0) return@withContext null
        val offset = ((dayIndex % count) + count) % count
        queryKanjiList("JLPT = ?", arrayOf(jlptLevel.toString()), "Char ASC", langCode, limit = 1, offset = offset).firstOrNull()
    }

    suspend fun getKanjiTotalsByJlpt(): Map<Int, Int> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<Int, Int>()
        db().rawQuery("SELECT JLPT, COUNT(*) FROM INFO GROUP BY JLPT", null).use { c ->
            while (c.moveToNext()) {
                map[c.getInt(0)] = c.getInt(1)
            }
        }
        map
    }

    suspend fun getAllKanjiCharsByJlpt(): Map<Int, List<String>> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<Int, MutableList<String>>()
        db().rawQuery("SELECT JLPT, Char FROM INFO", null).use { c ->
            while (c.moveToNext()) {
                map.getOrPut(c.getInt(0)) { mutableListOf() }.add(c.getString(1))
            }
        }
        map
    }

    suspend fun getKanjiStrokes(kanjiChar: String): List<StrokeSpec> = withContext(Dispatchers.IO) {
        val strokes = mutableListOf<StrokeSpec>()
        db().rawQuery(
            "SELECT Level, PATH FROM KANJIVG WHERE Kanji = ? ORDER BY id ASC",
            arrayOf(kanjiChar)
        ).use { c ->
            while (c.moveToNext()) {
                val levelTag = c.getString(0).orEmpty()
                val pathField = c.getString(1).orEmpty()
                SvgPathParser.splitStrokeSegments(pathField).forEach { segment ->
                    strokes.add(StrokeSpec(svgPath = segment, levelTag = levelTag))
                }
            }
        }
        strokes
    }

    suspend fun getKanjiDecompositions(kanjiChar: String, langCode: String = defaultLangCode()): List<KanjiDecompositionItem> =
        withContext(Dispatchers.IO) {
            val componentChars = linkedSetOf<String>()
            db().rawQuery(
                "SELECT DISTINCT Level FROM KANJIVG WHERE Kanji = ? AND Level != ''",
                arrayOf(kanjiChar)
            ).use { c ->
                while (c.moveToNext()) {
                    val levelStr = c.getString(0).orEmpty()
                    levelStr.forEach { ch ->
                        val s = ch.toString()
                        if (s != kanjiChar && !ch.isWhitespace()) {
                            componentChars.add(s)
                        }
                    }
                }
            }
            if (componentChars.isEmpty()) return@withContext emptyList()
            val found = getKanjiByChars(componentChars.toList(), langCode).associateBy { it.char }
            componentChars.map { ch ->
                val info = found[ch]
                KanjiDecompositionItem(
                    char = ch,
                    onReadings = info?.onReadings.orEmpty(),
                    kunReadings = info?.kunReadings.orEmpty(),
                    meaning = info?.activeMeaning.orEmpty()
                )
            }
        }

    suspend fun getVocabByJlpt(jlptLevel: Int, langCode: String = defaultLangCode()): List<VocabEntry> =
        withContext(Dispatchers.IO) {
            val (sel, args) = if (jlptLevel == 0) {
                "JLPT <= 0" to emptyArray()
            } else {
                "JLPT = ?" to arrayOf(jlptLevel.toString())
            }
            queryVocabList(sel, args, "id ASC", langCode)
        }

    suspend fun getDailyVocabPick(
        jlptLevel: Int,
        dayIndex: Int,
        langCode: String = defaultLangCode()
    ): VocabEntry? = withContext(Dispatchers.IO) {
        val count = db().rawQuery("SELECT COUNT(*) FROM EDICT WHERE JLPT = ?", arrayOf(jlptLevel.toString())).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        if (count <= 0) return@withContext null
        val offset = ((dayIndex % count) + count) % count
        queryVocabList("JLPT = ?", arrayOf(jlptLevel.toString()), "id ASC", langCode, limit = 1, offset = offset).firstOrNull()
    }

    suspend fun getVocabByIds(ids: List<Int>, langCode: String = defaultLangCode()): List<VocabEntry> =
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext emptyList()
            val byId = mutableMapOf<Int, VocabEntry>()
            ids.chunked(400).forEach { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                val args = chunk.map { it.toString() }.toTypedArray()
                queryVocabList("id IN ($placeholders)", args, null, langCode).forEach {
                    byId[it.id] = it
                }
            }
            ids.mapNotNull { byId[it] }
        }

    suspend fun getVocabTotalsByJlpt(): Map<Int, Int> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<Int, Int>()
        db().rawQuery("SELECT CASE WHEN JLPT <= 0 THEN 0 ELSE JLPT END AS lvl, COUNT(*) FROM EDICT GROUP BY lvl", null).use { c ->
            while (c.moveToNext()) {
                map[c.getInt(0)] = c.getInt(1)
            }
        }
        map
    }

    suspend fun getAllVocabIdsByJlpt(): Map<Int, List<String>> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<Int, MutableList<String>>()
        db().rawQuery("SELECT CASE WHEN JLPT <= 0 THEN 0 ELSE JLPT END AS lvl, id FROM EDICT", null).use { c ->
            while (c.moveToNext()) {
                map.getOrPut(c.getInt(0)) { mutableListOf() }.add(c.getInt(1).toString())
            }
        }
        map
    }

    suspend fun getTatoebaSentencesForCase(caseCode: String): List<TatoebaSentence> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<TatoebaSentence>()
            db().rawQuery(
                "SELECT ID, Phrase, Kanji, flags, Transl_en, Transl_fr FROM TATOEBA WHERE flags LIKE ?",
                arrayOf("%$caseCode%")
            ).use { c ->
                while (c.moveToNext()) {
                    result.add(
                        TatoebaSentence(
                            id = c.getInt(0),
                            rawPhrase = c.getString(1).orEmpty(),
                            kanjiReadings = c.getString(2).orEmpty().split(",").filter { it.isNotBlank() },
                            flags = c.getString(3).orEmpty(),
                            translationEn = c.getString(4).orEmpty(),
                            translationFr = c.getString(5).orEmpty()
                        )
                    )
                }
            }
            result
        }

    suspend fun getTatoebaById(id: Int): TatoebaSentence? = withContext(Dispatchers.IO) {
        db().rawQuery(
            "SELECT ID, Phrase, Kanji, flags, Transl_en, Transl_fr FROM TATOEBA WHERE ID = ?",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                TatoebaSentence(
                    id = c.getInt(0),
                    rawPhrase = c.getString(1).orEmpty(),
                    kanjiReadings = c.getString(2).orEmpty().split(",").filter { it.isNotBlank() },
                    flags = c.getString(3).orEmpty(),
                    translationEn = c.getString(4).orEmpty(),
                    translationFr = c.getString(5).orEmpty()
                )
            } else null
        }
    }

    suspend fun searchKanji(
        query: String,
        jlptFilter: Int? = null,
        langCode: String = defaultLangCode(),
        limit: Int = 80
    ): List<KanjiEntry> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (trimmed.matches(Regex("^[1-4]-\\d+-\\d+$"))) {
            clauses.add("skip = ?")
            args.add(trimmed)
        } else {
            val like = "%${normalizeFrenchAccents(trimmed)}%"
            val translCol = kanjiTranslColumn(langCode)
            clauses.add("(Char = ? OR $translCol LIKE ? OR Transl LIKE ? OR v_On LIKE ? OR v_Kun LIKE ?)")
            args.add(trimmed)
            args.add(like)
            args.add(like)
            args.add(like)
            args.add(like)
        }
        if (jlptFilter != null) {
            clauses.add("JLPT = ?")
            args.add(jlptFilter.toString())
        }
        queryKanjiList(
            selection = clauses.joinToString(" AND "),
            args = args.toTypedArray(),
            orderBy = "CASE WHEN Char = ? THEN 0 ELSE 1 END, freq ASC",
            orderArgs = arrayOf(trimmed),
            limit = limit,
            langCode = langCode
        )
    }

    suspend fun searchVocab(
        query: String,
        jlptFilter: Int? = null,
        langCode: String = defaultLangCode(),
        limit: Int = 100
    ): List<VocabEntry> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val like = "%${normalizeFrenchAccents(trimmed)}%"
        val meaningCol = if (langCode == "fr") "Meaning_fr" else "Meaning"
        val clauses = mutableListOf("(Kanji LIKE ? OR Reading LIKE ? OR $meaningCol LIKE ? OR Meaning LIKE ?)")
        val args = mutableListOf(like, like, like, like)
        if (jlptFilter != null) {
            if (jlptFilter == 0) clauses.add("JLPT <= 0") else {
                clauses.add("JLPT = ?")
                args.add(jlptFilter.toString())
            }
        }
        queryVocabList(
            selection = clauses.joinToString(" AND "),
            args = args.toTypedArray(),
            orderBy = "JLPT DESC, id ASC",
            langCode = langCode,
            limit = limit
        )
    }

    private fun queryKanjiList(
        selection: String,
        args: Array<String>,
        orderBy: String?,
        langCode: String,
        orderArgs: Array<String> = emptyArray(),
        limit: Int? = null,
        offset: Int? = null
    ): List<KanjiEntry> {
        val sql = buildString {
            append(
                "SELECT Char, JLPT, School, Stroke, freq, skip, NELSON_N, NELSON_C, context, " +
                    "Halpern_njecd, halpern_kkld, Gakken, Rememb, Maniette, v_On, v_Kun, " +
                    "Transl, Transl_FR, Transl_DE, Transl_es, Transl_PT, Transl_RU, Transl_PL " +
                    "FROM INFO"
            )
            if (selection.isNotBlank()) append(" WHERE ").append(selection)
            if (!orderBy.isNullOrBlank()) append(" ORDER BY ").append(orderBy)
            if (limit != null) append(" LIMIT ").append(limit)
            if (offset != null) append(" OFFSET ").append(offset)
        }
        val allArgs = args + orderArgs
        val list = mutableListOf<KanjiEntry>()
        db().rawQuery(sql, allArgs).use { c ->
            while (c.moveToNext()) {
                list.add(readKanjiRow(c, langCode))
            }
        }
        return list
    }

    private fun queryVocabList(
        selection: String,
        args: Array<String>,
        orderBy: String?,
        langCode: String,
        limit: Int? = null,
        offset: Int? = null
    ): List<VocabEntry> {
        val sql = buildString {
            append("SELECT id, Kanji, Reading, Meaning, Meaning_fr, FLAGS, JLPT FROM EDICT")
            if (selection.isNotBlank()) append(" WHERE ").append(selection)
            if (!orderBy.isNullOrBlank()) append(" ORDER BY ").append(orderBy)
            if (limit != null) append(" LIMIT ").append(limit)
            if (offset != null) append(" OFFSET ").append(offset)
        }
        val list = mutableListOf<VocabEntry>()
        db().rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                val meaningEn = c.getString(3).orEmpty()
                val meaningFr = c.getString(4).orEmpty()
                val active = if (langCode == "fr" && meaningFr.isNotBlank()) meaningFr else meaningEn
                list.add(
                    VocabEntry(
                        id = c.getInt(0),
                        kanji = c.getString(1).orEmpty(),
                        reading = c.getString(2).orEmpty(),
                        meaningEn = meaningEn,
                        meaningFr = meaningFr,
                        flags = c.getString(5).orEmpty(),
                        jlpt = c.getInt(6),
                        activeMeaning = active
                    )
                )
            }
        }
        return list
    }

    private fun readKanjiRow(c: Cursor, langCode: String): KanjiEntry {
        val en = c.getString(16).orEmpty()
        val fr = c.getString(17).orEmpty()
        val de = c.getString(18).orEmpty()
        val es = c.getString(19).orEmpty()
        val pt = c.getString(20).orEmpty()
        val ru = c.getString(21).orEmpty()
        val pl = c.getString(22).orEmpty()

        val meanings = buildMap {
            if (en.isNotBlank()) put("en", en)
            if (fr.isNotBlank()) put("fr", fr)
            if (de.isNotBlank()) put("de", de)
            if (es.isNotBlank()) put("es", es)
            if (pt.isNotBlank()) put("pt", pt)
            if (ru.isNotBlank()) put("ru", ru)
            if (pl.isNotBlank()) put("pl", pl)
        }
        val localized = meanings[langCode]?.takeIf { it.isNotBlank() } ?: en
        return KanjiEntry(
            char = c.getString(0).orEmpty(),
            jlpt = c.getInt(1),
            school = c.getInt(2),
            strokeCount = c.getInt(3),
            freq = c.getInt(4),
            skip = c.getString(5).orEmpty(),
            nelsonN = c.getString(6).orEmpty(),
            nelsonC = c.getInt(7),
            contextRank = c.getInt(8),
            halpernNjecd = c.getInt(9),
            halpernKkld = c.getInt(10),
            gakken = c.getInt(11),
            rememb = c.getInt(12),
            maniette = c.getInt(13),
            onReadings = c.getString(14).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
            kunReadings = c.getString(15).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
            meanings = meanings,
            activeMeaning = localized
        )
    }

    private fun kanjiTranslColumn(langCode: String): String = when (langCode) {
        "fr" -> "Transl_FR"
        "de" -> "Transl_DE"
        "es" -> "Transl_es"
        "pt" -> "Transl_PT"
        "ru" -> "Transl_RU"
        "pl" -> "Transl_PL"
        else -> "Transl"
    }

    private fun normalizeFrenchAccents(str: String): String {
        return str.replace(Regex("[éèêë]"), "e")
            .replace(Regex("[àâä]"), "a")
            .replace("ç", "c")
            .replace(Regex("[ùûü]"), "u")
            .replace(Regex("[îï]"), "i")
    }

    companion object {
        fun defaultLangCode(): String = Locale.getDefault().language.lowercase()

        val REMEMB_GROUPS = intArrayOf(
            1, 16, 35, 53, 71, 95, 105, 127, 173, 195, 235, 250, 277, 300, 324, 353,
            370, 396, 476, 509, 515, 578, 637, 767, 796, 892, 951, 1027, 1045, 1086,
            1125, 1184, 1220, 1248, 1294, 1333, 1395, 1427, 1484, 1531, 1587, 1616,
            1648, 1682, 1710, 1757, 1776, 1806, 1828, 1853, 1880, 1904, 1927, 1978,
            2006, 2026, 2043, 2061, 2083, 2116, 2145, 2173
        )

        val MANIETTE_GROUPS = intArrayOf(
            1, 16, 35, 53, 70, 96, 106, 129, 175, 199, 240, 256, 284, 307, 331, 360,
            380, 407, 491, 525, 590, 649, 779, 809, 906, 960, 1036, 1054, 1095, 1134,
            1192, 1228, 1256, 1303, 1345, 1407, 1439, 1496, 1545, 1601, 1630, 1663,
            1698, 1726, 1773, 1792, 1824, 1845, 1870, 1898, 1923, 1946, 1997, 2025, 2045
        )
    }
}
