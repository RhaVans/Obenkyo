package com.Obenkyo.domain

import com.Obenkyo.data.model.StrokeSpec
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class DrawVerdict {
    PERFECT,
    ORDER_ERROR,
    DIRECTION_ERROR,
    STROKE_COUNT_ERROR,
    RECOGNITION_ERROR
}

data class StrokeFeedback(
    val userStrokeIndex: Int,
    val matchedTemplateIndex: Int, // -1 if unmatched
    val isInvertedDirection: Boolean
)

data class DrawEvaluation(
    val verdict: DrawVerdict,
    val expectedCount: Int,
    val drawnCount: Int,
    val strokeFeedback: List<StrokeFeedback>
) {
    val isPass: Boolean
        get() = verdict == DrawVerdict.PERFECT
}

/**
 * Pure-Kotlin port of Obenkyo's KanjiView stroke-count, direction-angle, shape-similarity,
 * and 3-pass stroke-order evaluation engine.
 */
object HandwritingRecognizer {

    private const val RESAMPLE_COUNT = 28

    fun evaluate(
        userStrokes: List<List<Point2D>>,
        templateStrokes: List<StrokeSpec>
    ): DrawEvaluation {
        val activeTemplates = templateStrokes.filter { !it.isAlt }
        if (activeTemplates.isEmpty()) {
            return DrawEvaluation(DrawVerdict.PERFECT, 0, userStrokes.size, emptyList())
        }
        if (userStrokes.size != activeTemplates.size) {
            return DrawEvaluation(
                verdict = DrawVerdict.STROKE_COUNT_ERROR,
                expectedCount = activeTemplates.size,
                drawnCount = userStrokes.size,
                strokeFeedback = emptyList()
            )
        }

        val tplPolylines = activeTemplates.map { SvgPathParser.parseToPolyline(it.svgPath) }
        val userScale = computeBoundingScale(userStrokes.flatten())
        val tplScale = computeBoundingScale(tplPolylines.flatten())

        val n = activeTemplates.size
        val matched = IntArray(n) { -1 }
        val inverted = BooleanArray(n) { false }

        // Pass 1: exact order match (i -> i)
        var allExact = true
        for (i in 0 until n) {
            val res = scoreStroke(
                userPts = userStrokes[i],
                tplPts = tplPolylines[i],
                spec = activeTemplates[i],
                userScale = userScale,
                tplScale = tplScale
            )
            if (res.isGood) {
                matched[i] = i
                inverted[i] = res.isInverted
                if (res.isInverted) allExact = false
            } else {
                allExact = false
            }
        }

        if (allExact) {
            return DrawEvaluation(
                verdict = DrawVerdict.PERFECT,
                expectedCount = n,
                drawnCount = n,
                strokeFeedback = (0 until n).map { StrokeFeedback(it, it, false) }
            )
        }

        // Pass 2: check if direction alone failed when stroke order matched
        if (matched.all { it >= 0 } && inverted.any { it }) {
            return DrawEvaluation(
                verdict = DrawVerdict.DIRECTION_ERROR,
                expectedCount = n,
                drawnCount = n,
                strokeFeedback = (0 until n).map { StrokeFeedback(it, matched[it], inverted[it]) }
            )
        }

        // Pass 3: search out-of-order matches for unmatched strokes
        val usedTemplates = matched.filter { it >= 0 }.toMutableSet()
        for (uIdx in 0 until n) {
            if (matched[uIdx] >= 0) continue
            var bestTpl = -1
            var bestScore = -1f
            var bestInv = false
            for (tIdx in 0 until n) {
                if (tIdx in usedTemplates) continue
                val res = scoreStroke(
                    userPts = userStrokes[uIdx],
                    tplPts = tplPolylines[tIdx],
                    spec = activeTemplates[tIdx],
                    userScale = userScale,
                    tplScale = tplScale
                )
                if (res.isGood && res.similarity > bestScore) {
                    bestScore = res.similarity
                    bestTpl = tIdx
                    bestInv = res.isInverted
                }
            }
            if (bestTpl >= 0) {
                matched[uIdx] = bestTpl
                inverted[uIdx] = bestInv
                usedTemplates.add(bestTpl)
            }
        }

        val feedback = (0 until n).map { StrokeFeedback(it, matched[it], inverted[it]) }
        val allMatched = matched.all { it >= 0 }
        val verdict = when {
            !allMatched -> DrawVerdict.RECOGNITION_ERROR
            inverted.any { it } -> DrawVerdict.DIRECTION_ERROR
            else -> DrawVerdict.ORDER_ERROR
        }
        return DrawEvaluation(
            verdict = verdict,
            expectedCount = n,
            drawnCount = n,
            strokeFeedback = feedback
        )
    }

    private data class StrokeMatchResult(
        val isGood: Boolean,
        val isInverted: Boolean,
        val similarity: Float
    )

    private fun scoreStroke(
        userPts: List<Point2D>,
        tplPts: List<Point2D>,
        spec: StrokeSpec,
        userScale: Float,
        tplScale: Float
    ): StrokeMatchResult {
        if (userPts.size < 2 || tplPts.size < 2) {
            return StrokeMatchResult(false, false, 0f)
        }

        val userLen = SvgPathParser.polylineLength(userPts) / userScale
        val tplLen = SvgPathParser.polylineLength(tplPts) / tplScale
        val lenRatio = if (userLen > 0.01f) tplLen / userLen else 99f
        if (lenRatio < 0.25f || lenRatio > 4.2f) {
            return StrokeMatchResult(false, false, 0f)
        }

        val (uW, uH) = SvgPathParser.boundingSize(userPts).let { it.first / userScale to it.second / userScale }
        val (tW, tH) = SvgPathParser.boundingSize(tplPts).let { it.first / tplScale to it.second / tplScale }
        if (tW > 0.12f && uW > 0.02f) {
            val wr = tW / uW
            if (wr < 0.22f || wr > 4.8f) return StrokeMatchResult(false, false, 0f)
        }
        if (tH > 0.12f && uH > 0.02f) {
            val hr = tH / uH
            if (hr < 0.22f || hr > 4.8f) return StrokeMatchResult(false, false, 0f)
        }

        // Compare spatial center offset (normalized to [0..1])
        val uCenter = centroid(userPts).let { it.x / userScale to it.y / userScale }
        val tCenter = centroid(tplPts).let { it.x / tplScale to it.y / tplScale }
        val centerDist = hypot(uCenter.first - tCenter.first, uCenter.second - tCenter.second)
        if (centerDist > 0.45f) {
            return StrokeMatchResult(false, false, 0f)
        }

        val uResampled = normalizeAndResample(userPts, RESAMPLE_COUNT)
        val tResampled = normalizeAndResample(tplPts, RESAMPLE_COUNT)
        val forwardSim = cosineSimilarity(uResampled, tResampled)

        val dirDiff = angleDiffDeg(overallDirectionDeg(userPts), overallDirectionDeg(tplPts))
        val angleLimit = if (spec.isLoose) 120f else 85f
        val isShortDot = tplLen < 0.22f

        if (forwardSim >= 0.58f && (isShortDot || dirDiff <= angleLimit)) {
            return StrokeMatchResult(isGood = true, isInverted = false, similarity = forwardSim)
        }

        if (spec.allowInverse) {
            val reverseSim = cosineSimilarity(uResampled, tResampled.reversed())
            val invDirDiff = angleDiffDeg(overallDirectionDeg(userPts), overallDirectionDeg(tplPts.reversed()))
            if (reverseSim >= 0.58f && (isShortDot || invDirDiff <= angleLimit)) {
                return StrokeMatchResult(isGood = true, isInverted = true, similarity = reverseSim)
            }
        }

        return StrokeMatchResult(false, false, forwardSim)
    }

    private fun computeBoundingScale(points: List<Point2D>): Float {
        if (points.isEmpty()) return 109f
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        return max(40f, max(maxX - minX, maxY - minY))
    }

    private fun centroid(points: List<Point2D>): Point2D {
        var sx = 0f
        var sy = 0f
        for (p in points) {
            sx += p.x
            sy += p.y
        }
        return Point2D(sx / points.size, sy / points.size)
    }

    private fun normalizeAndResample(points: List<Point2D>, targetCount: Int): List<Point2D> {
        val totalLen = SvgPathParser.polylineLength(points)
        if (totalLen <= 1e-4f) {
            val p0 = points.first()
            return List(targetCount) { Point2D(0f, 0f) }
        }
        val step = totalLen / (targetCount - 1)
        val resampled = ArrayList<Point2D>(targetCount)
        resampled.add(points.first())

        var accum = 0f
        var prev = points.first()
        var i = 1
        while (i < points.size && resampled.size < targetCount) {
            val curr = points[i]
            val segLen = hypot(curr.x - prev.x, curr.y - prev.y)
            if (accum + segLen >= step) {
                val ratio = (step - accum) / segLen
                val nx = prev.x + ratio * (curr.x - prev.x)
                val ny = prev.y + ratio * (curr.y - prev.y)
                val np = Point2D(nx, ny)
                resampled.add(np)
                prev = np
                accum = 0f
            } else {
                accum += segLen
                prev = curr
                i++
            }
        }
        while (resampled.size < targetCount) {
            resampled.add(points.last())
        }

        val c = centroid(resampled)
        var norm = 0f
        val centered = resampled.map {
            val dx = it.x - c.x
            val dy = it.y - c.y
            norm += dx * dx + dy * dy
            Point2D(dx, dy)
        }
        val scale = max(1e-4f, sqrt(norm))
        return centered.map { Point2D(it.x / scale, it.y / scale) }
    }

    private fun cosineSimilarity(a: List<Point2D>, b: List<Point2D>): Float {
        val count = min(a.size, b.size)
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in 0 until count) {
            dot += a[i].x * b[i].x + a[i].y * b[i].y
            magA += a[i].x * a[i].x + a[i].y * a[i].y
            magB += b[i].x * b[i].x + b[i].y * b[i].y
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom > 1e-6f) dot / denom else 0f
    }

    private fun overallDirectionDeg(points: List<Point2D>): Float {
        val start = points.first()
        val end = points.last()
        return Math.toDegrees(atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())).toFloat()
    }

    private fun angleDiffDeg(a: Float, b: Float): Float {
        var diff = abs(a - b) % 360f
        if (diff > 180f) diff = 360f - diff
        return diff
    }
}
