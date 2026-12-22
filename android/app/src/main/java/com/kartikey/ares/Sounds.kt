package com.kartikey.ares

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * The app's sounds: a soft two-note chime when a rest or hold timer ends. It plays at the phone's
 * notification volume and stays quiet when the phone is on silent or vibrate.
 */
class Sounds(context: Context) {

    private val audio: AudioManager? = context.getSystemService(AudioManager::class.java)

    /** Two gentle, rising notes (G5 then C6), like a small bell. */
    private val chime: ShortArray by lazy {
        val notes = listOf(784.0 to 0.0, 1046.5 to 0.16)
        val length = (SAMPLE_RATE * 0.75).toInt()
        ShortArray(length) { i ->
            val t = i / SAMPLE_RATE.toDouble()
            var sample = 0.0
            for ((frequency, start) in notes) {
                val since = t - start
                if (since < 0) continue
                // A quick fade in (no click), then a soft bell-like decay, plus a quiet overtone.
                val envelope = (since / 0.008).coerceAtMost(1.0) * exp(-since * 6.5)
                sample += envelope * (sin(2 * PI * frequency * since) + 0.18 * sin(4 * PI * frequency * since))
            }
            (sample * 0.22 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun timerDone() {
        if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        thread(name = "ares-chime") {
            runCatching {
                val samples = chime
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(samples.size * 1000L / SAMPLE_RATE + 100)
                track.release()
            }
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
    }
}
