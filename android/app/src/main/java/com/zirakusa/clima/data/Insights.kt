package com.zirakusa.clima.data

import java.time.LocalDateTime

/**
 * The words under each detail: which band a value falls in (the screen and MCP turn the band into a phrase). Bands are
 * our own: wind by the Beaufort force, UV as the WHO bands, humidity by comfort, rain by the day's total. Pure.
 */
object Levels {
    private val BEAUFORT = doubleArrayOf(1.0, 6.0, 12.0, 20.0, 29.0, 39.0, 50.0, 62.0, 75.0, 89.0, 103.0, 118.0)

    /** The Beaufort force 0–12 of a wind in km/h. */
    fun force(kmh: Double) = BEAUFORT.indexOfFirst { kmh < it }.let { if (it < 0) 12 else it }

    /** Wind band: 0 calm (force 0), 1 light (1–2), 2 moderate (3–5), 3 strong (6–7), 4 gale (8 or more). */
    fun wind(kmh: Double) = when (force(kmh)) { 0 -> 0; 1, 2 -> 1; in 3..5 -> 2; 6, 7 -> 3; else -> 4 }

    /** UV advice band: 0 (0–4) nothing special, 1 (5–6) protect at noon, 2 (7–9) avoid the noon sun, 3 (10+) stay in the shade. */
    fun uv(uv: Double) = when { uv < 4.5 -> 0; uv < 6.5 -> 1; uv < 9.5 -> 2; else -> 3 }

    /** Humidity band: 0 dry (up to 29 %), 1 comfortable (30–70 %), 2 damp (71 % or more), 3 muggy (71 % or more and 24 °C or more). */
    fun humidity(percent: Int, celsius: Double) = when { percent <= 29 -> 0; percent <= 70 -> 1; celsius >= 24 -> 3; else -> 2 }

    /** Rain band for a day: 0 dry, 1 maybe (chance 20 % or more, little water), 2 light (under 2.5 mm), 3 moderate (under 10 mm), 4 heavy. */
    fun rain(mm: Double, chance: Int) = when { mm < 0.1 && chance < 20 -> 0; mm < 0.1 -> 1; mm < 2.5 -> 2; mm < 10 -> 3; else -> 4 }
}

/** What the next hours bring, said above the hourly chart. [at] is when it changes (null when it doesn't). */
data class Outlook(val kind: Kind, val at: LocalDateTime? = null) {
    enum class Kind(val key: String) { DRY("dry"), RAIN_STARTS("rain_starts"), RAIN_STOPS("rain_stops"), WET("wet"), STORM("storm") }

    companion object {
        /** Looks at the next [hours]: a storm first, then whether rain starts or stops. Pure. */
        fun of(f: Forecast, hours: Int = 24): Outlook {
            val next = f.nextHours(hours)
            next.firstOrNull { it.sky == Sky.STORM }?.let { return Outlook(Kind.STORM, it.time) }
            fun wet(h: Hour) = h.sky.wet || h.rain >= 60 || h.mm >= 0.3
            return if (f.now.sky.wet) next.firstOrNull { !wet(it) }?.let { Outlook(Kind.RAIN_STOPS, it.time) } ?: Outlook(Kind.WET)
            else next.firstOrNull(::wet)?.let { Outlook(Kind.RAIN_STARTS, it.time) } ?: Outlook(Kind.DRY)
        }
    }
}

/** The most notable thing of today, for the highlighted card (null: nothing stands out). Our own rule, for everyone. */
data class Highlight(val kind: Kind, val value: Double) {
    enum class Kind(val key: String) { HEAVY_RAIN("heavy_rain"), STRONG_WIND("strong_wind"), EXTREME_UV("extreme_uv"), FEELS_APART("feels_apart"), RAIN_LIKELY("rain_likely") }

    companion object {
        fun of(f: Forecast): Highlight? {
            val t = f.today ?: return null
            return when {
                t.mm >= 10 -> Highlight(Kind.HEAVY_RAIN, t.mm)
                maxOf(t.windMax, f.now.wind) >= 50 -> Highlight(Kind.STRONG_WIND, maxOf(t.windMax, f.now.wind))
                t.uv >= 11 -> Highlight(Kind.EXTREME_UV, t.uv)
                kotlin.math.abs(f.now.feels - f.now.temp) >= 5 -> Highlight(Kind.FEELS_APART, f.now.feels)
                t.rain >= 80 -> Highlight(Kind.RAIN_LIKELY, t.rain.toDouble())
                else -> null
            }
        }
    }
}
