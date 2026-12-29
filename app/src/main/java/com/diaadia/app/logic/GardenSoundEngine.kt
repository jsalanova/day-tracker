package com.diaadia.app.logic

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight 100% offline procedural Zen audio engine (zero bundled MP3s).
 * Synthesizes soft pond water / zen rain ambience and gentle interactive Ghibli SFX.
 */
object GardenSoundEngine {
    private const val SAMPLE_RATE = 22_050
    private var ambientJob: Job? = null
    @Volatile private var enabled: Boolean = false
    @Volatile private var rainMode: Boolean = false

    fun setRainMode(rain: Boolean) {
        rainMode = rain
    }

    fun setSfxEnabled(active: Boolean) {
        enabled = active
    }

    fun startAmbient(scope: CoroutineScope, isRain: Boolean) {
        enabled = true
        rainMode = isRain
        if (ambientJob?.isActive == true) return
        ambientJob = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(4096)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()

                val chunk = ShortArray(2048)
                val rng = Random(42)
                var lp1 = 0f
                var lp2 = 0f
                var sampleIndex = 0L

                while (isActive && enabled) {
                    val isRaining = rainMode
                    val alpha = if (isRaining) 0.14f else 0.055f
                    val gain = if (isRaining) 1650f else 1150f
                    for (i in chunk.indices) {
                        val white = rng.nextFloat() * 2f - 1f
                        lp1 += alpha * (white - lp1)
                        lp2 += (alpha * 0.7f) * (lp1 - lp2)
                        val t = sampleIndex++ / SAMPLE_RATE.toFloat()
                        val swell = 0.72f + 0.28f * sin(t * 0.55f)
                        val sample = (lp2 * gain * swell).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        chunk[i] = sample.toShort()
                    }
                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Throwable) {
                // Gracefully silent on restricted audio devices
            } finally {
                runCatching { track?.stop(); track?.release() }
            }
        }
    }

    fun stopAmbient() {
        enabled = false
        ambientJob?.cancel()
        ambientJob = null
    }

    fun playFurinChime(scope: CoroutineScope) {
        if (!enabled) return
        playSynthesized(scope, durationSec = 0.85f) { t ->
            val env = exp(-t * 4.5f)
            val bell = sin(2.0 * PI * 2217.0 * t) * 0.55 +
                sin(2.0 * PI * 3520.0 * t) * 0.28 +
                sin(2.0 * PI * 4434.0 * t) * 0.12
            (bell * env * 0.32).toFloat()
        }
    }

    fun playWaterSplash(scope: CoroutineScope) {
        if (!enabled) return
        playSynthesized(scope, durationSec = 0.22f) { t ->
            val env = exp(-t * 18f) * sin((t / 0.22f).coerceIn(0f, 1f) * PI).toFloat()
            val freq = 340.0 + t * 1450.0
            (sin(2.0 * PI * freq * t) * env * 0.42).toFloat()
        }
    }

    fun playPetChime(scope: CoroutineScope) {
        if (!enabled) return
        playSynthesized(scope, durationSec = 0.42f) { t ->
            val f1 = if (t < 0.16f) 659.25 else 880.0 // E5 -> A5 warm Ghibli interval
            val localT = if (t < 0.16f) t else (t - 0.16f)
            val env = exp(-localT * 9f)
            (sin(2.0 * PI * f1 * t) * env * 0.30).toFloat()
        }
    }

    fun playWateringSparkle(scope: CoroutineScope) {
        if (!enabled) return
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 E5 G5 C6 pentatonic sparkle
        playSynthesized(scope, durationSec = 0.56f) { t ->
            val idx = (t / 0.12f).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * 0.12f
            val env = exp(-localT * 10f)
            (sin(2.0 * PI * notes[idx] * t) * env * 0.28).toFloat()
        }
    }

    private fun playSynthesized(scope: CoroutineScope, durationSec: Float, sampleAt: (Float) -> Float) {
        scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(512)
                val buf = ShortArray(count)
                for (i in 0 until count) {
                    val s = sampleAt(i / SAMPLE_RATE.toFloat()).coerceIn(-1f, 1f)
                    buf[i] = (s * 24_000f).toInt().toShort()
                }
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
                    .setBufferSizeInBytes(count * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, buf.size)
                track.play()
                kotlinx.coroutines.delay((durationSec * 1000).toLong() + 80L)
            } catch (_: Throwable) {
                // Silent fallback
            } finally {
                runCatching { track?.stop(); track?.release() }
            }
        }
    }
}
