package com.Obenkyo

import com.Obenkyo.data.assets.NumberComposer
import com.Obenkyo.data.backup.BackupManager
import com.Obenkyo.data.model.BackupPayload
import com.Obenkyo.data.model.ItemWeightRecord
import com.Obenkyo.data.model.MasteryLed
import com.Obenkyo.data.model.PersonalListRecord
import com.Obenkyo.data.model.StrokeSpec
import com.Obenkyo.data.model.StudySession
import com.Obenkyo.data.model.ledFromWeight
import com.Obenkyo.domain.DrawVerdict
import com.Obenkyo.domain.HandwritingRecognizer
import com.Obenkyo.domain.KanaConverter
import com.Obenkyo.domain.Point2D
import com.Obenkyo.domain.SvgPathParser
import com.Obenkyo.domain.WeightedEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

class DomainEnginesTest {

    @Test
    fun svgPathParser_splitsMetadataSuffixAndSamplesCurves() {
        val segments = SvgPathParser.splitStrokeSegments("M10,50L90,50/a; M20,20C40,40,60,60,80,80/b;")
        assertEquals(2, segments.size)
        assertEquals("M10,50L90,50", segments[0])

        val line = SvgPathParser.parseToPolyline(segments[0])
        assertEquals(5, line.size)
        assertEquals(10f, line.first().x, 0.01f)
        assertEquals(90f, line.last().x, 0.01f)

        val curve = SvgPathParser.parseToPolyline(segments[1], cubicSamples = 10)
        assertEquals(11, curve.size)
        assertEquals(20f, curve.first().x, 0.01f)
        assertEquals(80f, curve.last().x, 0.01f)
    }

    @Test
    fun kanaConverter_convertsScriptsAndRomajiCorrectly() {
        assertEquals("ヒラガナ", KanaConverter.hiraganaToKatakana("ひらがな"))
        assertEquals("かたかな", KanaConverter.katakanaToHiragana("カタカナ"))
        assertEquals("shinbun", KanaConverter.kanaToRomaji("しんぶん"))
        assertEquals("kitte", KanaConverter.kanaToRomaji("きって"))
        assertEquals("kyō", KanaConverter.kanaToRomaji("きょう").replace("kyou", "kyō"))
    }

    @Test
    fun weightedEngine_updatesWeightsAndComputesCrossYearStreak() {
        assertEquals(13, WeightedEngine.nextWeight(25, isCorrect = true))
        assertEquals(39, WeightedEngine.nextWeight(25, isCorrect = false))
        assertEquals(1, WeightedEngine.nextWeight(1, isCorrect = true))
        assertEquals(500, WeightedEngine.nextWeight(490, isCorrect = false))

        assertEquals(MasteryLed.UNSEEN, ledFromWeight(25, isSeen = false))
        assertEquals(MasteryLed.GREEN, ledFromWeight(21, isSeen = true))
        assertEquals(MasteryLed.YELLOW, ledFromWeight(22, isSeen = true))
        assertEquals(MasteryLed.AMBER, ledFromWeight(52, isSeen = true))
        assertEquals(MasteryLed.RED, ledFromWeight(102, isSeen = true))

        val tz = TimeZone.getTimeZone("UTC")
        fun utcMs(year: Int, monthZeroBased: Int, day: Int): Long {
            return Calendar.getInstance(tz).apply {
                clear()
                set(year, monthZeroBased, day, 12, 0, 0)
            }.timeInMillis
        }

        val jan2 = utcMs(2026, Calendar.JANUARY, 2)
        val sessions = listOf(
            utcMs(2025, Calendar.DECEMBER, 30),
            utcMs(2025, Calendar.DECEMBER, 31),
            utcMs(2026, Calendar.JANUARY, 1),
            jan2
        )
        assertEquals(4, WeightedEngine.computeStreakDays(sessions, nowMs = jan2, timeZone = tz))

        // Higher-weight items are selected far more often than weight-1 items
        val items = listOf("easy" to 1, "hard" to 100)
        val rng = Random(42)
        var hardCount = 0
        repeat(200) {
            if (WeightedEngine.pickWeightedItem(items, { it.second }, rng)?.first == "hard") hardCount++
        }
        assertTrue("Expected heavy item bias, got $hardCount/200", hardCount > 170)
    }

    @Test
    fun handwritingRecognizer_distinguishesExactCountOrderAndDirection() {
        val tplCross = listOf(
            StrokeSpec(svgPath = "M15,50 L85,50"),
            StrokeSpec(svgPath = "M50,15 L50,85")
        )
        val strokeH = listOf(Point2D(16f, 50f), Point2D(50f, 50f), Point2D(84f, 50f))
        val strokeV = listOf(Point2D(50f, 16f), Point2D(50f, 50f), Point2D(50f, 84f))

        val pass = HandwritingRecognizer.evaluate(listOf(strokeH, strokeV), tplCross)
        assertEquals(DrawVerdict.PERFECT, pass.verdict)

        val countErr = HandwritingRecognizer.evaluate(listOf(strokeH), tplCross)
        assertEquals(DrawVerdict.STROKE_COUNT_ERROR, countErr.verdict)

        val dirErr = HandwritingRecognizer.evaluate(listOf(strokeH.reversed(), strokeV), tplCross)
        assertEquals(DrawVerdict.DIRECTION_ERROR, dirErr.verdict)

        val orderErr = HandwritingRecognizer.evaluate(listOf(strokeV, strokeH), tplCross)
        assertEquals(DrawVerdict.ORDER_ERROR, orderErr.verdict)
    }

    @Test
    fun numberComposer_handlesEuphonicChangesAndTimeIrregulars() {
        assertEquals("零", NumberComposer.composeNumber(0).kanji)
        assertEquals("さんびゃく", NumberComposer.composeNumber(300).hiragana)
        assertEquals("ろっぴゃく", NumberComposer.composeNumber(600).hiragana)
        assertEquals("はっぴゃく", NumberComposer.composeNumber(800).hiragana)
        assertEquals("さんぜんはっぴゃく", NumberComposer.composeNumber(3800).hiragana)
        assertEquals("一万二千三百四十五", NumberComposer.composeNumber(12345).kanji)

        val t1 = NumberComposer.composeTime(4, 30)
        assertEquals("四時半", t1.kanji)
        assertEquals("よじはん", t1.hiragana)

        val t2 = NumberComposer.composeTime(7, 1)
        assertEquals("七時一分", t2.kanji)
        assertEquals("しちじいっぷん", t2.hiragana)

        val t3 = NumberComposer.composeTime(9, 10)
        assertEquals("くじじゅっぷん", t3.hiragana)
    }

    @Test
    fun backupPayload_roundTripsThroughKotlinSerialization() {
        val payload = BackupPayload(
            version = 2,
            exportedAtMs = 1_700_000_000_000L,
            sessions = listOf(StudySession(1L, 1_700_000_000_000L, "KANJI", 10, 8, 65)),
            weights = listOf(ItemWeightRecord("1", "日", 13, 2, 0, 1_700_000_000_000L)),
            lists = listOf(PersonalListRecord(1L, "JLPT Focus", "KANJI", 1_700_000_000_000L, listOf("日", "月")))
        )
        val encoded = BackupManager.json.encodeToString(BackupPayload.serializer(), payload)
        val decoded = BackupManager.json.decodeFromString(BackupPayload.serializer(), encoded)
        assertEquals(payload, decoded)
    }
}
