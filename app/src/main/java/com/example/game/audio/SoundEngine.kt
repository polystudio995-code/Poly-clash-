package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural arcade sound effect synthesizer.
 * Zero bundled audio files needed, instant punchy feedback for combat and evolutions.
 */
class SoundEngine(initialMuted: Boolean = false) {
    @Volatile
    var muted: Boolean = initialMuted

    @Volatile
    var masterVolume: Float = 1f

    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    fun playShoot(pitchMult: Float = 1f) {
        if (muted) return
        playToneAsync(
            durationMs = 85,
            startFreq = 620f * pitchMult,
            endFreq = 190f * pitchMult,
            volume = 0.16f,
            noiseMix = 0.15f
        )
    }

    fun playHit(isHeavy: Boolean = false) {
        if (muted) return
        playToneAsync(
            durationMs = if (isHeavy) 110 else 65,
            startFreq = if (isHeavy) 240f else 360f,
            endFreq = 75f,
            volume = if (isHeavy) 0.22f else 0.13f,
            noiseMix = 0.30f
        )
    }

    fun playDash() {
        if (muted) return
        playToneAsync(
            durationMs = 150,
            startFreq = 260f,
            endFreq = 880f,
            volume = 0.16f,
            noiseMix = 0.40f
        )
    }

    fun playUltimate() {
        if (muted) return
        playChordAsync(floatArrayOf(220f, 330f, 440f, 660f), 320, 0.20f)
    }

    fun playOrbCollect(pitchStep: Int = 0) {
        if (muted) return
        val mult = 1f + (pitchStep.coerceIn(0, 6) * 0.08f)
        playToneAsync(
            durationMs = 95,
            startFreq = 660f * mult,
            endFreq = 1120f * mult,
            volume = 0.14f,
            noiseMix = 0f
        )
    }

    fun playHeal() {
        if (muted) return
        playChordAsync(floatArrayOf(523.25f, 659.25f, 783.99f), 200, 0.14f)
    }

    fun playCrateBreak() {
        if (muted) return
        playToneAsync(
            durationMs = 135,
            startFreq = 310f,
            endFreq = 90f,
            volume = 0.20f,
            noiseMix = 0.55f
        )
    }

    fun playEvolve() {
        if (muted) return
        playArpeggioAsync(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 75, 0.22f)
    }

    fun playKo() {
        if (muted) return
        playArpeggioAsync(floatArrayOf(392f, 523.25f, 659.25f, 880f), 60, 0.20f)
    }

    fun playVictory() {
        if (muted) return
        playArpeggioAsync(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f, 1318.5f), 95, 0.22f)
    }

    fun playDefeat() {
        if (muted) return
        playArpeggioAsync(floatArrayOf(392f, 349.23f, 293.66f, 220f), 110, 0.20f)
    }

    fun playSelect() {
        if (muted) return
        playToneAsync(durationMs = 55, startFreq = 520f, endFreq = 780f, volume = 0.12f, noiseMix = 0f)
    }

    private fun playToneAsync(
        durationMs: Int,
        startFreq: Float,
        endFreq: Float,
        volume: Float,
        noiseMix: Float
    ) {
        executor.execute {
            try {
                val samples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(samples)
                var phase = 0.0
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val freq = startFreq + (endFreq - startFreq) * t
                    phase += (2.0 * PI * freq) / sampleRate
                    val env = exp(-t * 4.2f)
                    val tone = sin(phase).toFloat()
                    val noise = (Random.nextFloat() * 2f - 1f)
                    val sample = (tone * (1f - noiseMix) + noise * noiseMix) * env * volume * masterVolume.coerceIn(0f, 1f)
                    buffer[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }
                writePcm(buffer)
            } catch (_: Throwable) {
                // Audio device unavailable in headless environments
            }
        }
    }

    private fun playChordAsync(freqs: FloatArray, durationMs: Int, volume: Float) {
        executor.execute {
            try {
                val samples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(samples)
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val env = exp(-t * 3.0f) * (1f - exp(-t * 40f))
                    var sum = 0f
                    for (f in freqs) {
                        sum += sin(2.0 * PI * f * i / sampleRate).toFloat()
                    }
                    val sample = (sum / freqs.size) * env * volume * masterVolume.coerceIn(0f, 1f)
                    buffer[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }
                writePcm(buffer)
            } catch (_: Throwable) {
            }
        }
    }

    private fun playArpeggioAsync(notes: FloatArray, noteMs: Int, volume: Float) {
        executor.execute {
            try {
                val perNote = (sampleRate * noteMs) / 1000
                val total = perNote * notes.size
                val buffer = ShortArray(total)
                for (n in notes.indices) {
                    val f = notes[n]
                    val start = n * perNote
                    for (i in 0 until perNote) {
                        val t = i.toFloat() / perNote
                        val env = exp(-t * 3.2f)
                        val sample = sin(2.0 * PI * f * i / sampleRate).toFloat() * env * volume * masterVolume.coerceIn(0f, 1f)
                        buffer[start + i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                    }
                }
                writePcm(buffer)
            } catch (_: Throwable) {
            }
        }
    }

    private fun writePcm(pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(pcm.size * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        val sleepMs = ((pcm.size * 1000L) / sampleRate) + 40L
        Thread.sleep(sleepMs)
        track.stop()
        track.release()
    }

    fun release() {
        executor.shutdownNow()
    }
}
