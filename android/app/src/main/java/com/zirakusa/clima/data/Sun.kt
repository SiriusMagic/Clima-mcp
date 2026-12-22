package com.zirakusa.clima.data

import java.time.Duration
import java.time.LocalDateTime

/**
 * The sun card: by day, how far the sun has gone along its arc (0 at sunrise, 1 at sunset); at night, the next
 * sunrise. Times are the place's own. Pure.
 */
data class SunArc(val day: Boolean, val progress: Float, val rise: LocalDateTime?, val set: LocalDateTime?, val daylightMinutes: Long) {
    companion object {
        fun of(f: Forecast): SunArc? {
            val now = f.now.time
            val today = f.today ?: return null
            val rise = today.sunrise ?: return null
            val set = today.sunset ?: return null
            val length = Duration.between(rise, set).toMinutes().coerceAtLeast(0)
            return when {
                now.isBefore(rise) -> SunArc(false, 0f, rise, set, length)
                now.isBefore(set) -> SunArc(true, (Duration.between(rise, now).toMinutes().toFloat() / length.coerceAtLeast(1)).coerceIn(0f, 1f), rise, set, length)
                // After sunset: the next sunrise (tomorrow's) and tonight's sunset.
                else -> {
                    val next = f.tomorrow
                    SunArc(false, 1f, next?.sunrise, set, next?.let { n -> if (n.sunrise != null && n.sunset != null) Duration.between(n.sunrise, n.sunset).toMinutes() else null } ?: length)
                }
            }
        }
    }
}

/** One slot of the hourly line: an hour (the first is «Ahora», from the weather now) or a sunrise/sunset mark between hours. */
sealed interface Slot {
    val time: LocalDateTime
    data class At(override val time: LocalDateTime, val temp: Double, val sky: Sky, val day: Boolean, val rain: Int, val mm: Double,
        val now: Boolean, val newDay: Boolean) : Slot
    data class Sun(override val time: LocalDateTime, val rise: Boolean) : Slot
}

object Timeline {
    /**
     * The next [count] hours, «Ahora» first (taken from the weather now; when the hours start later, the gap is filled
     * with it), with sunrises and sunsets in between and a mark where a new day starts.
     */
    fun of(f: Forecast, count: Int = 24): List<Slot> {
        val start = f.now.time.withMinute(0).withSecond(0).withNano(0)
        val byTime = f.hours.associateBy { it.time }
        val first = Slot.At(f.now.time, f.now.temp, f.now.sky, f.now.day, byTime[start]?.rain ?: 0, f.now.precipitation, now = true, newDay = false)
        val later = (1 until count).map { i ->
            val t = start.plusHours(i.toLong())
            val h = byTime[t]
            Slot.At(t, h?.temp ?: f.now.temp, h?.sky ?: f.now.sky, h?.day ?: f.now.day, h?.rain ?: 0, h?.mm ?: 0.0, now = false, newDay = t.hour == 0)
        }
        val end = start.plusHours(count.toLong())
        val suns = f.days.flatMap { listOfNotNull(it.sunrise?.let { t -> Slot.Sun(t, true) }, it.sunset?.let { t -> Slot.Sun(t, false) }) }
            .filter { it.time.isAfter(f.now.time) && it.time.isBefore(end) }
        return (listOf(first) + (later + suns).sortedBy { it.time })
    }
}

/** Where values sit between the top and bottom of a chart: 1 at the highest, 0 at the lowest (all 0.5 when flat). Pure. */
object Curve {
    fun heights(values: List<Double>, low: Double = values.minOrNull() ?: 0.0, high: Double = values.maxOrNull() ?: 0.0): List<Float> {
        val span = high - low
        return values.map { if (span <= 0.0) 0.5f else ((it - low) / span).toFloat().coerceIn(0f, 1f) }
    }
}
