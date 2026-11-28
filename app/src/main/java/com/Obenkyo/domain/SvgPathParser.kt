package com.Obenkyo.domain

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class Point2D(val x: Float, val y: Float)

/**
 * Pure-Kotlin SVG path parser & sampler supporting KanjiVG's 109x109 coordinate space.
 * Handles M/m, L/l, H/h, V/v, C/c, S/s, Q/q, T/t, and Z/z commands without android.graphics
 * dependencies during parsing so stroke geometry is 100% unit-testable on the JVM.
 */
object SvgPathParser {

    fun splitStrokeSegments(rawPathField: String): List<String> {
        return rawPathField.split(';')
            .map { it.substringBefore('/').trim() }
            .filter { it.isNotEmpty() }
    }

    fun parseToPolyline(svgPath: String, cubicSamples: Int = 14): List<Point2D> {
        val tokens = tokenize(svgPath)
        if (tokens.isEmpty()) return emptyList()

        val points = mutableListOf<Point2D>()
        var idx = 0
        var cmd = ' '
        var curX = 0f
        var curY = 0f
        var startX = 0f
        var startY = 0f
        var lastCtrlX = 0f
        var lastCtrlY = 0f
        var prevCmd = ' '

        fun hasNumber(): Boolean = idx < tokens.size && !isCommand(tokens[idx])
        fun nextFloat(): Float = tokens[idx++].toFloat()

        while (idx < tokens.size) {
            val tok = tokens[idx]
            if (isCommand(tok)) {
                cmd = tok[0]
                idx++
            }

            when (cmd) {
                'M', 'm' -> {
                    val x = nextFloat() + if (cmd == 'm') curX else 0f
                    val y = nextFloat() + if (cmd == 'm') curY else 0f
                    curX = x
                    curY = y
                    startX = x
                    startY = y
                    points.add(Point2D(x, y))
                    // Subsequent coordinate pairs after M/m are implicit L/l
                    cmd = if (cmd == 'M') 'L' else 'l'
                    prevCmd = cmd
                }
                'L', 'l' -> {
                    while (hasNumber()) {
                        val x = nextFloat() + if (cmd == 'l') curX else 0f
                        val y = nextFloat() + if (cmd == 'l') curY else 0f
                        addSegmentSample(points, curX, curY, x, y, 4)
                        curX = x
                        curY = y
                    }
                    prevCmd = cmd
                }
                'H', 'h' -> {
                    while (hasNumber()) {
                        val x = nextFloat() + if (cmd == 'h') curX else 0f
                        addSegmentSample(points, curX, curY, x, curY, 4)
                        curX = x
                    }
                    prevCmd = cmd
                }
                'V', 'v' -> {
                    while (hasNumber()) {
                        val y = nextFloat() + if (cmd == 'v') curY else 0f
                        addSegmentSample(points, curX, curY, curX, y, 4)
                        curY = y
                    }
                    prevCmd = cmd
                }
                'C', 'c' -> {
                    while (hasNumber()) {
                        val rel = cmd == 'c'
                        val x1 = nextFloat() + if (rel) curX else 0f
                        val y1 = nextFloat() + if (rel) curY else 0f
                        val x2 = nextFloat() + if (rel) curX else 0f
                        val y2 = nextFloat() + if (rel) curY else 0f
                        val x = nextFloat() + if (rel) curX else 0f
                        val y = nextFloat() + if (rel) curY else 0f
                        sampleCubic(points, curX, curY, x1, y1, x2, y2, x, y, cubicSamples)
                        lastCtrlX = x2
                        lastCtrlY = y2
                        curX = x
                        curY = y
                        prevCmd = cmd
                    }
                }
                'S', 's' -> {
                    while (hasNumber()) {
                        val rel = cmd == 's'
                        val x1 = if (prevCmd in listOf('C', 'c', 'S', 's')) 2f * curX - lastCtrlX else curX
                        val y1 = if (prevCmd in listOf('C', 'c', 'S', 's')) 2f * curY - lastCtrlY else curY
                        val x2 = nextFloat() + if (rel) curX else 0f
                        val y2 = nextFloat() + if (rel) curY else 0f
                        val x = nextFloat() + if (rel) curX else 0f
                        val y = nextFloat() + if (rel) curY else 0f
                        sampleCubic(points, curX, curY, x1, y1, x2, y2, x, y, cubicSamples)
                        lastCtrlX = x2
                        lastCtrlY = y2
                        curX = x
                        curY = y
                        prevCmd = cmd
                    }
                }
                'Q', 'q' -> {
                    while (hasNumber()) {
                        val rel = cmd == 'q'
                        val x1 = nextFloat() + if (rel) curX else 0f
                        val y1 = nextFloat() + if (rel) curY else 0f
                        val x = nextFloat() + if (rel) curX else 0f
                        val y = nextFloat() + if (rel) curY else 0f
                        sampleQuadratic(points, curX, curY, x1, y1, x, y, cubicSamples)
                        lastCtrlX = x1
                        lastCtrlY = y1
                        curX = x
                        curY = y
                        prevCmd = cmd
                    }
                }
                'T', 't' -> {
                    while (hasNumber()) {
                        val rel = cmd == 't'
                        val x1 = if (prevCmd in listOf('Q', 'q', 'T', 't')) 2f * curX - lastCtrlX else curX
                        val y1 = if (prevCmd in listOf('Q', 'q', 'T', 't')) 2f * curY - lastCtrlY else curY
                        val x = nextFloat() + if (rel) curX else 0f
                        val y = nextFloat() + if (rel) curY else 0f
                        sampleQuadratic(points, curX, curY, x1, y1, x, y, cubicSamples)
                        lastCtrlX = x1
                        lastCtrlY = y1
                        curX = x
                        curY = y
                        prevCmd = cmd
                    }
                }
                'Z', 'z' -> {
                    addSegmentSample(points, curX, curY, startX, startY, 2)
                    curX = startX
                    curY = startY
                    prevCmd = cmd
                }
                else -> {
                    if (hasNumber()) idx++ // skip malformed token safely
                }
            }
        }
        return points
    }

    private fun isCommand(token: String): Boolean {
        return token.length == 1 && token[0] in "MmLlHhVvCcSsQqTtZzAa"
    }

    private fun tokenize(d: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        val n = d.length
        while (i < n) {
            val ch = d[i]
            if (ch.isWhitespace() || ch == ',') {
                i++
                continue
            }
            if (ch in "MmLlHhVvCcSsQqTtZzAa") {
                out.add(ch.toString())
                i++
                continue
            }
            val start = i
            if (ch == '-' || ch == '+') i++
            var seenDot = false
            while (i < n) {
                val c = d[i]
                if (c.isDigit()) {
                    i++
                } else if (c == '.' && !seenDot) {
                    seenDot = true
                    i++
                } else if ((c == 'e' || c == 'E') && i + 1 < n) {
                    i++
                    if (d[i] == '-' || d[i] == '+') i++
                } else {
                    break
                }
            }
            if (i > start) {
                out.add(d.substring(start, i))
            } else {
                i++
            }
        }
        return out
    }

    private fun addSegmentSample(
        out: MutableList<Point2D>,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        steps: Int
    ) {
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            out.add(Point2D(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t))
        }
    }

    private fun sampleCubic(
        out: MutableList<Point2D>,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x3: Float,
        y3: Float,
        steps: Int
    ) {
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val u = 1f - t
            val tt = t * t
            val uu = u * u
            val uuu = uu * u
            val ttt = tt * t
            val px = uuu * x0 + 3f * uu * t * x1 + 3f * u * tt * x2 + ttt * x3
            val py = uuu * y0 + 3f * uu * t * y1 + 3f * u * tt * y2 + ttt * y3
            out.add(Point2D(px, py))
        }
    }

    private fun sampleQuadratic(
        out: MutableList<Point2D>,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        steps: Int
    ) {
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val u = 1f - t
            val px = u * u * x0 + 2f * u * t * x1 + t * t * x2
            val py = u * u * y0 + 2f * u * t * y1 + t * t * y2
            out.add(Point2D(px, py))
        }
    }

    fun polylineLength(points: List<Point2D>): Float {
        if (points.size < 2) return 0f
        var len = 0f
        for (i in 1 until points.size) {
            len += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return len
    }

    fun boundingSize(points: List<Point2D>): Pair<Float, Float> {
        if (points.isEmpty()) return 0f to 0f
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
        return max(0f, abs(maxX - minX)) to max(0f, abs(maxY - minY))
    }
}
