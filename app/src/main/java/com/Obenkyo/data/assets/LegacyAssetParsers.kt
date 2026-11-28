package com.Obenkyo.data.assets

import android.content.Context
import android.content.res.Configuration
import android.content.res.XmlResourceParser
import com.Obenkyo.R
import com.Obenkyo.data.model.GrammarLesson
import com.Obenkyo.data.model.KanaEntry
import com.Obenkyo.data.model.KanaGroup
import com.Obenkyo.data.model.NumberEntry
import com.Obenkyo.data.model.ParticleExercise
import com.Obenkyo.data.model.ParticleLesson
import com.Obenkyo.data.model.ParticleMeaning
import com.Obenkyo.data.model.ParticleOption
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.StrokeSpec
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

data class LessonsBundle(
    val hiragana: List<KanaEntry>,
    val katakana: List<KanaEntry>,
    val numbers: List<NumberEntry>
)

data class NumberComposition(
    val value: Int,
    val kanji: String,
    val hiragana: String,
    val romaji: String
)

object LegacyAssetParsers {

    fun localizedContext(context: Context, langCode: String): Context {
        if (langCode.isBlank()) return context
        val locale = Locale.forLanguageTag(langCode)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    fun parseLessons(context: Context, langCode: String = ""): LessonsBundle {
        val ctx = localizedContext(context, langCode)
        val hiragana = mutableListOf<KanaEntry>()
        val katakana = mutableListOf<KanaEntry>()
        val numbers = mutableListOf<NumberEntry>()

        val parser: XmlResourceParser = ctx.resources.getXml(R.xml.lessons)
        var currentLesson = ""
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "lesson" -> currentLesson = parser.getAttributeValue(null, "name").orEmpty()
                        "card" -> {
                            val charVal = parser.getAttributeValue(null, "char").orEmpty()
                            val code = parser.getAttributeValue(null, "code").orEmpty()
                            val text = parser.getAttributeValue(null, "text").orEmpty()
                            val large = parser.getAttributeValue(null, "large").orEmpty() == "X"
                            val hide = parser.getAttributeValue(null, "hide").orEmpty() == "X"

                            when (currentLesson) {
                                "Hiragana", "Katakana" -> {
                                    if (!hide && charVal.isNotEmpty() && code.isNotEmpty() && code != "vide" && code != "larg") {
                                        val script = if (currentLesson == "Hiragana") ScriptType.HIRAGANA else ScriptType.KATAKANA
                                        val group = classifyKanaGroup(charVal, code, large)
                                        val entry = KanaEntry(
                                            code = code,
                                            char = charVal,
                                            romaji = text.ifBlank { code },
                                            script = script,
                                            group = group,
                                            isLarge = large,
                                            isHidden = false
                                        )
                                        if (script == ScriptType.HIRAGANA) hiragana.add(entry) else katakana.add(entry)
                                    }
                                }
                                "Numbers" -> {
                                    val kana = parser.getAttributeValue(null, "kana").orEmpty().trim()
                                    val kanaAlt = parser.getAttributeValue(null, "kana_alt").orEmpty().trim()
                                    val alt = parser.getAttributeValue(null, "alt").orEmpty().trim()
                                    val spe = parser.getAttributeValue(null, "spe").orEmpty() == "X"
                                    if (charVal.isNotEmpty() && code.isNotEmpty()) {
                                        numbers.add(
                                            NumberEntry(
                                                code = code,
                                                valueText = code,
                                                kanji = charVal,
                                                kana = kana,
                                                romaji = text.trim(),
                                                altKanji = alt,
                                                altKana = kanaAlt,
                                                isSpecial = spe
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> if (parser.name == "lesson") currentLesson = ""
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }

        return LessonsBundle(hiragana = hiragana, katakana = katakana, numbers = numbers)
    }

    private fun classifyKanaGroup(charVal: String, code: String, isLarge: Boolean): KanaGroup {
        if (charVal.length >= 2 || (isLarge && code.length == 3 && !code.startsWith("Y"))) {
            return KanaGroup.YOON
        }
        val first = code.firstOrNull()?.uppercaseChar()
        return if (first in setOf('G', 'Z', 'D', 'B', 'P')) KanaGroup.DAKUTEN else KanaGroup.GOJUON
    }

    fun parseKanaStrokeMap(context: Context): Map<String, List<StrokeSpec>> {
        val map = linkedMapOf<String, MutableList<StrokeSpec>>()
        val parser: XmlResourceParser = context.resources.getXml(R.xml.kanjivg_kana)
        var currentKana = ""
        val groupTypes = ArrayDeque<String>()

        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "kanji" -> {
                            currentKana = parser.getAttributeValue(null, "midashi").orEmpty()
                            groupTypes.clear()
                        }
                        "strokegr" -> {
                            val type = parser.getAttributeValue(null, "type").orEmpty()
                            groupTypes.addLast(type)
                        }
                        "stroke" -> {
                            val path = parser.getAttributeValue(null, "path").orEmpty().trim()
                            val strokeType = parser.getAttributeValue(null, "type").orEmpty()
                            val inAltGroup = groupTypes.contains("alt") || strokeType == "alt"
                            val inSmallGroup = groupTypes.contains("small") || strokeType == "small"
                            val loose = parser.getAttributeValue(null, "loose").orEmpty() == "true"
                            val endCheck = parser.getAttributeValue(null, "end").orEmpty() != "false"
                            val allowInv = parser.getAttributeValue(null, "inv").orEmpty() != "false"
                            val allowBoth = parser.getAttributeValue(null, "both").orEmpty() == "true"

                            // Keep canonical non-alt stroke sequence for primary drawing & animation
                            if (currentKana.isNotEmpty() && path.isNotEmpty() && !inAltGroup) {
                                map.getOrPut(currentKana) { mutableListOf() }.add(
                                    StrokeSpec(
                                        svgPath = path,
                                        levelTag = groupTypes.lastOrNull().orEmpty(),
                                        isAlt = false,
                                        isSmall = inSmallGroup,
                                        isLoose = loose,
                                        checkEnd = endCheck,
                                        allowInverse = allowInv,
                                        allowBoth = allowBoth
                                    )
                                )
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> when (parser.name) {
                        "strokegr" -> if (groupTypes.isNotEmpty()) groupTypes.removeLast()
                        "kanji" -> currentKana = ""
                    }
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
        return map
    }

    fun getStrokesForKana(strokeMap: Map<String, List<StrokeSpec>>, kana: String): List<StrokeSpec> {
        strokeMap[kana]?.let { return it }
        if (kana.length == 2) {
            val base = strokeMap[kana.substring(0, 1)].orEmpty()
            val yoon = strokeMap[kana.substring(1, 2)].orEmpty()
            return base + yoon
        }
        return emptyList()
    }

    fun parseParticles(context: Context, langCode: String = ""): List<ParticleLesson> {
        val ctx = localizedContext(context, langCode)
        val parser: XmlResourceParser = ctx.resources.getXml(R.xml.particle)
        val lessons = mutableListOf<ParticleLesson>()

        var currentTitle = ""
        var currentTag = ""
        val meanings = mutableListOf<ParticleMeaning>()

        var mCase = ""
        var mSentence = ""
        val mText = StringBuilder()
        var mExercises = mutableListOf<ParticleExercise>()
        var hasOpenMeaning = false
        var hasLastMeaningReady = false

        var exCase = ""
        val exOptions = mutableListOf<ParticleOption>()

        fun flushLastMeaningIfNeeded() {
            if (hasLastMeaningReady) {
                meanings.add(
                    ParticleMeaning(
                        casePattern = mCase,
                        sentenceId = mSentence,
                        explanation = mText.toString().trim().replace("\\\"", "\""),
                        exercises = mExercises.toList()
                    )
                )
                hasLastMeaningReady = false
                mText.clear()
                mExercises = mutableListOf()
            }
        }

        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "line" -> {
                            currentTitle = parser.getAttributeValue(null, "read").orEmpty()
                            currentTag = parser.getAttributeValue(null, "tag").orEmpty()
                            meanings.clear()
                            hasLastMeaningReady = false
                        }
                        "meaning" -> {
                            flushLastMeaningIfNeeded()
                            mCase = parser.getAttributeValue(null, "case").orEmpty()
                            mSentence = parser.getAttributeValue(null, "sentence").orEmpty()
                            mText.clear()
                            mExercises = mutableListOf()
                            hasOpenMeaning = true
                        }
                        "exercice" -> {
                            exCase = parser.getAttributeValue(null, "case").orEmpty()
                            exOptions.clear()
                        }
                        "response" -> {
                            val tag = parser.getAttributeValue(null, "tag").orEmpty()
                            val value = parser.getAttributeValue(null, "value").orEmpty()
                            val specialFalse = parser.getAttributeValue(null, "special").orEmpty() == "false"
                            exOptions.add(ParticleOption(tag = tag, feedback = value, isSpecialFalse = specialFalse))
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (hasOpenMeaning && !parser.isWhitespace) {
                            mText.append(parser.text.orEmpty())
                        }
                    }
                    XmlPullParser.END_TAG -> when (parser.name) {
                        "exercice" -> {
                            val ex = ParticleExercise(caseId = exCase, options = exOptions.toList())
                            if (hasOpenMeaning || hasLastMeaningReady) {
                                mExercises.add(ex)
                            } else {
                                meanings.add(ParticleMeaning(exCase, "", "", listOf(ex)))
                            }
                        }
                        "meaning" -> {
                            hasOpenMeaning = false
                            hasLastMeaningReady = true
                        }
                        "line" -> {
                            flushLastMeaningIfNeeded()
                            lessons.add(
                                ParticleLesson(
                                    particleTag = currentTag,
                                    title = currentTitle,
                                    meanings = meanings.toList()
                                )
                            )
                        }
                    }
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }

        return lessons
    }

    fun listGrammarLessons(context: Context, langCode: String = ""): List<GrammarLesson> {
        val ctx = localizedContext(context, langCode)
        val rawFields = R.raw::class.java.fields
            .filter { it.name.startsWith("d_") }
            .sortedWith(compareBy({ grammarSortKey(it.name) }, { it.name }))

        return rawFields.mapIndexed { idx, field ->
            val resId = field.getInt(null)
            val html = ctx.resources.openRawResource(resId).bufferedReader().use { it.readText() }
            val title = extractHtmlTitle(html).ifBlank { humanizeRawName(field.name) }
            val isHeader = isGrammarSectionHeader(field.name)
            GrammarLesson(
                rawName = field.name,
                chapterOrder = idx,
                isSectionHeader = isHeader,
                title = title
            )
        }
    }

    fun readGrammarHtml(context: Context, rawName: String, langCode: String = ""): String {
        return readRawText(context, rawName, langCode)
    }

    fun readRawText(context: Context, rawName: String, langCode: String = ""): String {
        val ctx = localizedContext(context, langCode)
        val resId = ctx.resources.getIdentifier(rawName, "raw", ctx.packageName)
        if (resId == 0) return ""
        return ctx.resources.openRawResource(resId).bufferedReader().use { it.readText() }
    }

    private fun isGrammarSectionHeader(name: String): Boolean {
        // Headers like d_1start, d_2writingsys, d_3basicgram lack a second underscore after chapter digit
        return !name.drop(2).contains('_')
    }

    private fun grammarSortKey(name: String): Int {
        // Format examples: d_1start, d_2writingsys, d_2_01_hiragana, d_6_11_other
        val afterPrefix = name.removePrefix("d_")
        val section = afterPrefix.firstOrNull()?.digitToIntOrNull() ?: 9
        val rest = afterPrefix.drop(1)
        val sub = if (rest.startsWith("_")) {
            rest.drop(1).substringBefore('_').toIntOrNull() ?: 99
        } else {
            0
        }
        return section * 100 + sub
    }

    private fun extractHtmlTitle(html: String): String {
        val titleMatch = Regex("<title>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)?.trim()
        if (!titleMatch.isNullOrBlank()) return titleMatch.replace(Regex("<[^>]+>"), "").trim()
        val h1Match = Regex("<h1[^>]*>(.*?)</h1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)?.trim()
        return h1Match?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
    }

    private fun humanizeRawName(name: String): String {
        return name.removePrefix("d_").replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

/**
 * Composes Japanese numerals (0..99,999) and clock times cleanly for Numbers & Time drills,
 * preserving irregular euphonic sound changes (sanbyaku, roppyaku, happyaku, sanzen, hassen).
 */
object NumberComposer {

    private val digitsKanji = arrayOf("", "一", "二", "三", "四", "五", "六", "七", "八", "九")
    private val digitsKana = arrayOf("", "いち", "に", "さん", "よん", "ご", "ろく", "なな", "はち", "きゅう")
    private val digitsRomaji = arrayOf("", "ichi", "ni", "san", "yon", "go", "roku", "nana", "hachi", "kyū")

    fun composeNumber(n: Int): NumberComposition {
        require(n in 0..99_999) { "Supported range is 0..99999, got $n" }
        if (n == 0) return NumberComposition(0, "零", "ぜろ", "zero")

        val man = n / 10_000
        val sen = (n % 10_000) / 1_000
        val hyaku = (n % 1_000) / 100
        val ju = (n % 100) / 10
        val ichi = n % 10

        val kj = StringBuilder()
        val kn = StringBuilder()
        val rm = mutableListOf<String>()

        if (man > 0) {
            kj.append(digitsKanji[man]).append("万")
            kn.append(digitsKana[man]).append("まん")
            rm.add("${digitsRomaji[man]}man")
        }
        if (sen > 0) {
            if (sen > 1) kj.append(digitsKanji[sen])
            kj.append("千")
            when (sen) {
                1 -> { kn.append("せん"); rm.add("sen") }
                3 -> { kn.append("さんぜん"); rm.add("sanzen") }
                8 -> { kn.append("はっせん"); rm.add("hassen") }
                else -> { kn.append(digitsKana[sen]).append("せん"); rm.add("${digitsRomaji[sen]}sen") }
            }
        }
        if (hyaku > 0) {
            if (hyaku > 1) kj.append(digitsKanji[hyaku])
            kj.append("百")
            when (hyaku) {
                1 -> { kn.append("ひゃく"); rm.add("hyaku") }
                3 -> { kn.append("さんびゃく"); rm.add("sanbyaku") }
                6 -> { kn.append("ろっぴゃく"); rm.add("roppyaku") }
                8 -> { kn.append("はっぴゃく"); rm.add("happyaku") }
                else -> { kn.append(digitsKana[hyaku]).append("ひゃく"); rm.add("${digitsRomaji[hyaku]}hyaku") }
            }
        }
        if (ju > 0) {
            if (ju > 1) kj.append(digitsKanji[ju])
            kj.append("十")
            if (ju == 1) {
                kn.append("じゅう"); rm.add("jū")
            } else {
                kn.append(digitsKana[ju]).append("じゅう"); rm.add("${digitsRomaji[ju]}jū")
            }
        }
        if (ichi > 0) {
            kj.append(digitsKanji[ichi])
            kn.append(digitsKana[ichi])
            rm.add(digitsRomaji[ichi])
        }

        return NumberComposition(
            value = n,
            kanji = kj.toString(),
            hiragana = kn.toString(),
            romaji = rm.joinToString(" ")
        )
    }

    fun composeTime(hour24: Int, minute: Int): NumberComposition {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)

        val (hKana, hRomaji) = when (h) {
            0 -> "れいじ" to "reiji"
            4 -> "よじ" to "yoji"
            7 -> "しちじ" to "shichiji"
            9 -> "くじ" to "kuji"
            else -> {
                val base = composeNumber(h)
                "${base.hiragana}じ" to "${base.romaji}ji"
            }
        }
        val hKanji = if (h == 0) "零時" else "${composeNumber(h).kanji}時"

        if (m == 0) {
            return NumberComposition(h * 100, hKanji, hKana, hRomaji)
        }
        if (m == 30) {
            return NumberComposition(h * 100 + 30, "${hKanji}半", "${hKana}はん", "$hRomaji han")
        }

        val mTen = m / 10
        val mUnit = m % 10
        val prefix = if (mTen > 0) composeNumber(mTen * 10) else null
        val (uKana, uRomaji) = when (mUnit) {
            0 -> "ぷん" to "pun" // 10, 20, 40, 50 min
            1 -> "いっぷん" to "ippun"
            2 -> "にふん" to "nifun"
            3 -> "さんぷん" to "sanpun"
            4 -> "よんぷん" to "yonpun"
            5 -> "ごふん" to "gofun"
            6 -> "ろっぷん" to "roppun"
            7 -> "ななふん" to "nanafun"
            8 -> "はっぷん" to "happun"
            9 -> "きゅうふん" to "kyūfun"
            else -> "" to ""
        }

        val mKana = if (mUnit == 0) {
            val stem = prefix?.hiragana.orEmpty().removeSuffix("う") + "っ"
            "${stem}ぷん"
        } else {
            (prefix?.hiragana.orEmpty()) + uKana
        }

        val mRomaji = if (mUnit == 0) {
            val basePrefix = when (mTen) {
                1 -> "juppun"
                2 -> "nijuppun"
                4 -> "yonjuppun"
                5 -> "gonjuppun".replace("gon", "go") // gojuppun
                else -> "${prefix?.romaji.orEmpty()}pun"
            }
            basePrefix
        } else {
            listOfNotNull(prefix?.romaji?.takeIf { it.isNotBlank() }, uRomaji).joinToString(" ")
        }

        val mKanji = "${composeNumber(m).kanji}分"
        return NumberComposition(
            value = h * 100 + m,
            kanji = "$hKanji$mKanji",
            hiragana = "$hKana$mKana",
            romaji = "$hRomaji $mRomaji"
        )
    }
}
