package com.Obenkyo.domain

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Legacy-compatible statistical weight math & streak calculator.
 */
object WeightedEngine {
    const val DEFAULT_WEIGHT = 25
    const val MIN_WEIGHT = 1
    const val MAX_WEIGHT = 500

    fun nextWeight(currentWeight: Int, isCorrect: Boolean): Int {
        val base = currentWeight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        return if (isCorrect) {
            max(MIN_WEIGHT, ceil(base * 0.5).toInt())
        } else {
            min(MAX_WEIGHT, ceil(base * 1.5).toInt() + 1)
        }
    }

    fun <T> pickWeightedItem(
        items: List<T>,
        weightSelector: (T) -> Int,
        random: Random = Random.Default
    ): T? {
        if (items.isEmpty()) return null
        val weights = items.map { max(1, weightSelector(it)) }
        val total = weights.sum()
        if (total <= 0) return items.first()
        var target = random.nextInt(total)
        for (i in items.indices) {
            target -= weights[i]
            if (target < 0) return items[i]
        }
        return items.last()
    }

    /**
     * Computes consecutive local calendar days with >= 1 study session ending today or yesterday.
     */
    fun computeStreakDays(
        sessionTimestampsMs: List<Long>,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        if (sessionTimestampsMs.isEmpty()) return 0
        val dayKeys = sessionTimestampsMs.map { epochDay(it, timeZone) }.toHashSet()
        val today = epochDay(nowMs, timeZone)
        var cursor = when {
            today in dayKeys -> today
            (today - 1) in dayKeys -> today - 1
            else -> return 0
        }
        var streak = 0
        while (cursor in dayKeys) {
            streak++
            cursor--
        }
        return streak
    }

    fun epochDay(timestampMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMs }
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utc.timeInMillis / 86_400_000L
    }
}
