package com.offline.catpet

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

object PetSoundEngine {
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    var enabled: Boolean = true

    fun playPet() = playSweep(560f, 920f, 95)
    fun playJump() = playSweep(340f, 760f, 80)
    fun playEat() = playTwoTone(620f, 880f, 65)
    fun playGreet() = playTwoTone(740f, 990f, 75)
    fun playBounce() = playSweep(280f, 440f, 45)

    private fun playSweep(fStart: Float, fEnd: Float, durationMs: Int) {
        if (!enabled) return
        executor.execute {
            renderAndPlay(durationMs) { t ->
                val freq = fStart + (fEnd - fStart) * t
                val env = (1f - t) * 0.16f
                sin(2.0 * PI * freq * (t * durationMs / 1000.0)).toFloat() * env
            }
        }
    }

    private fun playTwoTone(f1: Float, f2: Float, noteMs: Int) {
        if (!enabled) return
        executor.execute {
            renderAndPlay(noteMs * 2) { t ->
                val freq = if (t < 0.5f) f1 else f2
                val env = (1f - t) * 0.15f
                sin(2.0 * PI * freq * (t * (noteMs * 2) / 1000.0)).toFloat() * env
            }
        }
    }

    private fun renderAndPlay(durationMs: Int, sampleAt: (progress: Float) -> Float) {
        try {
            val sr = 22050
            val count = (sr * durationMs) / 1000
            if (count <= 0) return
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val p = i.toFloat() / count
                val v = sampleAt(p).coerceIn(-1f, 1f)
                pcm[i] = (v * Short.MAX_VALUE).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 20L)
            track.stop()
            track.release()
        } catch (_: Exception) {
        }
    }
}
