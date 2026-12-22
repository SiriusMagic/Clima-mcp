package com.zirakusa.clima.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The daily summary: the morning one tells today, the evening one tomorrow. Sky, one piece of advice, the range of
 * temperatures, the strongest wind and the average humidity. Pure.
 */
data class Brief(val date: LocalDate, val tomorrow: Boolean, val sky: Sky, val advice: Advice?, val min: Double, val max: Double,
    val windKmh: Double, val humidity: Int, val rain: Int) {
    enum class Advice(val key: String) { UMBRELLA("umbrella"), COAT("coat"), CAUTION("caution"), SUNSCREEN("sunscreen") }

    /** «2026-11-21-m»: one summary per day and window. */
    val key get() = "$date-${if (tomorrow) "e" else "m"}"

    companion object {
        fun of(f: Forecast, evening: Boolean): Brief? {
            val d = (if (evening) f.tomorrow else f.today) ?: return null
            val hours = f.hoursOf(d.date)
            val humidity = hours.map { it.humidity }.filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()?.toInt() ?: if (evening) 0 else f.now.humidity
            val wind = maxOf(d.windMax, hours.maxOfOrNull { it.wind } ?: 0.0)
            val advice = when {
                d.sky == Sky.STORM || wind >= 50 -> Advice.CAUTION
                d.sky.wet || d.rain >= 50 -> Advice.UMBRELLA
                d.min <= 8 -> Advice.COAT
                d.uv >= 6 -> Advice.SUNSCREEN
                else -> null
            }
            return Brief(d.date, evening, d.sky, advice, d.min, d.max, wind, humidity, d.rain)
        }
    }
}

/** «Aviso de lluvia»: rain likely within the next [HOURS] hours while it is dry now. [key] avoids saying the same rain twice. Pure. */
data class RainSoon(val at: LocalDateTime, val chance: Int, val mm: Double, val storm: Boolean) {
    val key get() = at.toString()

    companion object {
        const val HOURS = 2
        const val CHANCE = 60

        fun of(f: Forecast): RainSoon? {
            if (f.now.sky.wet) return null                     // already raining: nothing new to say
            val start = f.now.time.withMinute(0)
            val end = f.now.time.plusHours(HOURS.toLong())
            return f.hours.firstOrNull { h ->
                h.time.isAfter(start) && !h.time.isAfter(end) && (h.sky.wet && h.rain >= CHANCE / 2 || h.rain >= CHANCE || h.mm >= 0.5)
            }?.let { RainSoon(it.time, it.rain, it.mm, it.sky == Sky.STORM) }
        }

        /** The rain to announce now, or null when off, nothing comes, or it was already announced. */
        fun toAnnounce(f: Forecast, on: Boolean, last: String?): RainSoon? = if (!on) null else of(f)?.takeIf { it.key != last }
    }
}

/** When the background jobs run. Pure. */
object Schedule {
    const val MORNING_HOUR = 8
    const val EVENING_HOUR = 20
    /** How late the system may run a summary (the window is inexact, to save battery). */
    const val WINDOW_MS = 60 * 60_000L
    const val REFRESH_MS = 60 * 60_000L

    /** The next time the phone's clock shows [hour]:00, after [now]. */
    fun next(now: Long, hour: Int, zone: ZoneId): Long {
        val local = Instant.ofEpochMilli(now).atZone(zone)
        var at = local.toLocalDate().atTime(hour, 0).atZone(zone)
        if (!at.toInstant().isAfter(local.toInstant())) at = local.toLocalDate().plusDays(1).atTime(hour, 0).atZone(zone)
        return at.toInstant().toEpochMilli()
    }

    /** Whether the hourly update should be scheduled: there is a widget or an alert to keep fresh. */
    fun needsRefresh(widgets: Int, settings: Settings) = widgets > 0 || settings.rainAlert

    /** Whether an automatic update may use the internet now (a tap on «Actualizar» always may). */
    fun mayUpdate(manual: Boolean, metered: Boolean, cellular: Boolean) = manual || !metered || cellular

    /** The network a background job waits for: any, or only an unmetered one (Wi‑Fi) with «datos móviles» off. */
    enum class Network { ANY, UNMETERED }

    /** Which background jobs exist and the network every one of them waits for. */
    data class Plan(val refresh: Boolean, val morning: Boolean, val evening: Boolean, val network: Network) {
        /** Whether Clima uses the internet in the background at all (a widget, the rain alert or a summary). */
        val background get() = refresh || morning || evening
    }

    fun plan(widgets: Int, settings: Settings) = Plan(needsRefresh(widgets, settings), settings.morning, settings.evening,
        if (settings.cellular) Network.ANY else Network.UNMETERED)

    /**
     * Whether a job that is running may fetch: Android may run a summary at the end of its window without its network
     * rule, so on a metered network with «datos móviles» off it uses the saved forecast instead.
     */
    fun mayFetchInBackground(metered: Boolean, settings: Settings) = mayUpdate(manual = false, metered = metered, cellular = settings.cellular)
}
