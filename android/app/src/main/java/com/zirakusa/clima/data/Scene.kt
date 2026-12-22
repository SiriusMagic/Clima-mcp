package com.zirakusa.clima.data

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The moving background of the weather (drawn by the phone, no video): one scene per kind of sky. Only a clear night
 * changes the scene at night; [sound] is the ambient sound it may play («Sonido de fondo», off by default). Pure.
 */
enum class Scene(val key: String, val sound: Sound) {
    CLEAR_DAY("clear_day", Sound.NONE), CLEAR_NIGHT("clear_night", Sound.NONE), FEW_CLOUDS("few_clouds", Sound.NONE),
    CLOUDY("cloudy", Sound.WIND), FOG("fog", Sound.NONE), LIGHT_RAIN("light_rain", Sound.LIGHT_RAIN), RAIN("rain", Sound.HEAVY_RAIN),
    STORM("storm", Sound.STORM), SNOW("snow", Sound.NONE);

    companion object {
        fun of(sky: Sky?, day: Boolean): Scene = when (sky) {
            null, Sky.CLEAR, Sky.MOSTLY_CLEAR -> if (day) CLEAR_DAY else CLEAR_NIGHT
            Sky.PARTLY_CLOUDY -> FEW_CLOUDS
            Sky.CLOUDY -> CLOUDY
            Sky.FOG -> FOG
            Sky.DRIZZLE -> LIGHT_RAIN
            Sky.RAIN, Sky.SHOWERS -> RAIN
            Sky.STORM -> STORM
            Sky.SNOW -> SNOW
        }
    }
}

/** Ambient sounds, made by the phone from noise (no recordings): light rain, heavy rain, storm and wind. Snow is silent. */
enum class Sound { NONE, LIGHT_RAIN, HEAVY_RAIN, STORM, WIND }

/**
 * Makes the ambient sound as 16-bit samples: white noise through a low-pass filter (softer for wind, brighter for rain),
 * with slow swells and, in a storm, a deep rumble now and then. Same [seed], same sound. Pure (tests check it).
 */
class Noise(seed: Long = 7L, private val rate: Int = 22_050) {
    private var state = seed xor 0x5DEECE66DL
    private var low = 0.0
    private var t = 0L

    private fun white(): Double {
        state = (state * 6364136223846793005L + 1442695040888963407L)
        return ((state ushr 11).toDouble() / (1L shl 53).toDouble()) * 2 - 1
    }

    fun fill(out: ShortArray, sound: Sound) {
        val (cut, gain) = when (sound) {
            Sound.NONE -> 0.0 to 0.0
            Sound.LIGHT_RAIN -> 0.35 to 0.18
            Sound.HEAVY_RAIN -> 0.55 to 0.32
            Sound.STORM -> 0.6 to 0.36
            Sound.WIND -> 0.04 to 0.5
        }
        for (i in out.indices) {
            val seconds = t++.toDouble() / rate
            low += cut * (white() - low)
            val swell = 0.75 + 0.25 * sin(2 * PI * seconds / if (sound == Sound.WIND) 7.0 else 3.0)
            var v = low * gain * swell
            if (sound == Sound.STORM) {
                val phase = seconds % 11.0                                    // a rumble every 11 s, 2 s long
                if (phase < 2.0) v += 0.25 * sin(PI * phase / 2.0) * sin(2 * PI * 38 * seconds) * (0.6 + 0.4 * low)
            }
            out[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        /** Loudness of a buffer, 0–1. */
        fun rms(samples: ShortArray) = sqrt(samples.sumOf { (it / 32768.0).let { v -> v * v } } / samples.size.coerceAtLeast(1))
    }
}
