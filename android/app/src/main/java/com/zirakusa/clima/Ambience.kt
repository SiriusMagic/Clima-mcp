package com.zirakusa.clima

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.zirakusa.clima.data.Noise
import com.zirakusa.clima.data.Sound

/**
 * «Sonido de fondo»: plays the sound of the sky shown (rain, storm or wind), made on the phone by [Noise] — no
 * recordings, nothing downloaded. Only while Clima is in front and the switch is on; silent while other audio plays.
 */
class Ambience(private val context: Context) {
    @Volatile private var playing = Sound.NONE
    private var thread: Thread? = null

    fun play(sound: Sound) {
        val audio = context.getSystemService(AudioManager::class.java)
        val next = if (audio?.isMusicActive == true) Sound.NONE else sound
        if (next == playing && (thread != null || next == Sound.NONE)) return
        stop()
        if (next == Sound.NONE) return
        playing = next
        thread = Thread({ loop(next) }, "clima-ambience").also { it.isDaemon = true; it.start() }
    }

    fun stop() {
        playing = Sound.NONE
        thread?.interrupt(); thread = null
    }

    private fun loop(sound: Sound) {
        val rate = 22_050
        val size = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096)
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(size).setTransferMode(AudioTrack.MODE_STREAM).build()
        }.getOrNull() ?: return
        val noise = Noise(rate = rate)
        val buffer = ShortArray(size / 2)
        try {
            track.setVolume(0.5f)
            track.play()
            while (playing == sound && !Thread.currentThread().isInterrupted) {
                noise.fill(buffer, sound)
                if (track.write(buffer, 0, buffer.size) < 0) break
            }
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }; track.release()
        }
    }
}
