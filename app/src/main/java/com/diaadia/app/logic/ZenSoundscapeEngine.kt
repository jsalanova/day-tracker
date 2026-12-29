package com.diaadia.app.logic

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.diaadia.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class ZenSoundLayer(
    val emoji: String,
    val label: String,
    val subtitle: String,
    @RawRes val rawRes: Int,
) {
    RAIN("🌧️", "Lluvia en hojas", "Gotas suaves sobre el jardín", R.raw.zen_rain),
    FIREPLACE("🔥", "Chimenea", "Leña cálida crepitando", R.raw.zen_fireplace),
    STREAM("💧", "Arroyo zen", "Agua corriente sobre piedras", R.raw.zen_stream),
    BIRDS("🐦", "Bosque", "Pájaros serenos de mañana", R.raw.zen_birds),
    NIGHT("🦗", "Noche serena", "Grillos tranquilos de verano", R.raw.zen_night),
    WIND("🍃", "Brisa suave", "Viento entre el bambú", R.raw.zen_wind),
    WAVES("🌊", "Olas del mar", "Oleaje lento y profundo", R.raw.zen_waves),
}

enum class ZenSoundPreset(
    val emoji: String,
    val label: String,
    val mix: Map<ZenSoundLayer, Float>,
) {
    ZEN_GARDEN(
        "🌸",
        "Jardín zen",
        mapOf(ZenSoundLayer.STREAM to 0.65f, ZenSoundLayer.BIRDS to 0.38f, ZenSoundLayer.WIND to 0.25f),
    ),
    RAINY_REFUGE(
        "🌧️",
        "Lluvia y fuego",
        mapOf(ZenSoundLayer.RAIN to 0.72f, ZenSoundLayer.FIREPLACE to 0.52f),
    ),
    COZY_CABIN(
        "🔥",
        "Cabaña cálida",
        mapOf(ZenSoundLayer.FIREPLACE to 0.80f, ZenSoundLayer.RAIN to 0.32f, ZenSoundLayer.WIND to 0.22f),
    ),
    CALM_NIGHT(
        "🌙",
        "Noche en calma",
        mapOf(ZenSoundLayer.NIGHT to 0.62f, ZenSoundLayer.STREAM to 0.42f, ZenSoundLayer.WIND to 0.22f),
    ),
    OCEAN_SHORE(
        "🌊",
        "Orilla del mar",
        mapOf(ZenSoundLayer.WAVES to 0.75f, ZenSoundLayer.WIND to 0.28f),
    ),
}

/**
 * Multi-layer offline ambient soundscape mixer using bundled CC0 / Public Domain / MIT OGG loops.
 * Supports simultaneous layers with independent stereo volume sliders, presets, smooth fade-out,
 * and a warm procedural Tibetan singing bowl chime for eyes-closed breathing guidance.
 */
object ZenSoundscapeEngine {
    private val lock = Any()
    private val players = mutableMapOf<ZenSoundLayer, MediaPlayer>()
    private val volumes = mutableMapOf<ZenSoundLayer, Float>()
    private var fadeJob: Job? = null
    @Volatile private var masterGain: Float = 1f

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("zen_soundscape", Context.MODE_PRIVATE)

    fun loadSavedMix(context: Context): Map<ZenSoundLayer, Float> {
        val sp = prefs(context)
        if (!sp.getBoolean("has_saved_mix", false)) return ZenSoundPreset.ZEN_GARDEN.mix
        return buildMap {
            ZenSoundLayer.entries.forEach { layer ->
                val v = sp.getFloat("vol_${layer.name}", 0f).coerceIn(0f, 1f)
                if (v > 0.01f) put(layer, v)
            }
        }
    }

    fun saveMix(context: Context, mix: Map<ZenSoundLayer, Float>) {
        val ed = prefs(context).edit().putBoolean("has_saved_mix", true)
        ZenSoundLayer.entries.forEach { layer ->
            ed.putFloat("vol_${layer.name}", (mix[layer] ?: 0f).coerceIn(0f, 1f))
        }
        ed.apply()
    }

    fun bowlChimeEnabled(context: Context): Boolean = prefs(context).getBoolean("bowl_chime", true)

    fun saveBowlChimeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("bowl_chime", enabled).apply()
    }

    fun hapticsEnabled(context: Context): Boolean = prefs(context).getBoolean("haptics", true)

    fun saveHapticsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("haptics", enabled).apply()
    }

    fun currentMix(): Map<ZenSoundLayer, Float> = synchronized(lock) { volumes.toMap() }

    fun isAnyPlaying(): Boolean = synchronized(lock) { players.isNotEmpty() }

    fun applyMix(context: Context, mix: Map<ZenSoundLayer, Float>, persist: Boolean = true) {
        val appCtx = context.applicationContext
        fadeJob?.cancel()
        fadeJob = null
        masterGain = 1f
        if (persist) saveMix(appCtx, mix)

        synchronized(lock) {
            // Stop & release layers turned down to 0
            val toRemove = players.keys.filter { (mix[it] ?: 0f) <= 0.01f }
            toRemove.forEach { layer ->
                runCatching { players.remove(layer)?.apply { stop(); release() } }
                volumes.remove(layer)
            }

            // Start or update active layers
            mix.forEach { (layer, rawVol) ->
                val vol = rawVol.coerceIn(0f, 1f)
                if (vol <= 0.01f) return@forEach
                volumes[layer] = vol
                val existing = players[layer]
                if (existing != null) {
                    val effective = vol * masterGain
                    runCatching {
                        existing.setVolume(effective, effective)
                        if (!existing.isPlaying) existing.start()
                    }
                } else {
                    startLayerLocked(appCtx, layer, vol)
                }
            }
        }
    }

    fun setLayerVolume(context: Context, layer: ZenSoundLayer, volume: Float) {
        val next = currentMix().toMutableMap()
        if (volume <= 0.01f) next.remove(layer) else next[layer] = volume.coerceIn(0f, 1f)
        applyMix(context, next, persist = true)
    }

    fun applyPreset(context: Context, preset: ZenSoundPreset) {
        applyMix(context, preset.mix, persist = true)
    }

    fun fadeOutAndStop(scope: CoroutineScope, durationMs: Long = 1_200L) {
        fadeJob?.cancel()
        fadeJob = scope.launch(Dispatchers.Default) {
            val steps = 16
            val stepDelay = (durationMs / steps).coerceAtLeast(25L)
            for (i in 1..steps) {
                val factor = (1f - i.toFloat() / steps).coerceIn(0f, 1f)
                synchronized(lock) {
                    masterGain = factor
                    players.forEach { (layer, mp) ->
                        val v = (volumes[layer] ?: 0f) * factor
                        runCatching { mp.setVolume(v, v) }
                    }
                }
                delay(stepDelay)
            }
            stopAll()
        }
    }

    fun stopAll() {
        fadeJob?.cancel()
        fadeJob = null
        synchronized(lock) {
            players.values.forEach { mp -> runCatching { mp.stop(); mp.release() } }
            players.clear()
            volumes.clear()
            masterGain = 1f
        }
    }

    private fun startLayerLocked(appCtx: Context, layer: ZenSoundLayer, vol: Float) {
        runCatching {
            val mp = MediaPlayer.create(appCtx, layer.rawRes) ?: return
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            mp.isLooping = true
            val effective = vol * masterGain
            mp.setVolume(effective, effective)
            mp.start()
            players[layer] = mp
        }
    }

    /**
     * Synthesizes a warm, resonant Tibetan singing bowl harmonic tone for eyes-closed breathing cues.
     * Distinct gentle pitches signal Inhale (warm E4), Hold (serene G#4), and Exhale (grounding B3).
     */
    fun playTibetanBowl(scope: CoroutineScope, kind: BreathPhaseKind) {
        val baseFreq = when (kind) {
            BreathPhaseKind.INHALE -> 329.63       // E4 warm lift
            BreathPhaseKind.INHALE_TOPUP -> 392.00 // G4 gentle second sip
            BreathPhaseKind.HOLD_FULL -> 440.00    // A4 suspended stillness
            BreathPhaseKind.EXHALE -> 246.94       // B3 deep grounding release
            BreathPhaseKind.HOLD_EMPTY -> 220.00   // A3 quiet rest
        }
        scope.launch(Dispatchers.Default) {
            val sr = 22_050
            val durSec = 1.65f
            val count = (sr * durSec).toInt()
            val buf = ShortArray(count)
            for (i in 0 until count) {
                val t = i / sr.toFloat()
                val attack = (t / 0.045f).coerceIn(0f, 1f)
                val decay = exp(-t * 2.15f)
                val shimmer = 1.0 + 0.08 * sin(2.0 * PI * 3.2 * t)
                val fundamental = sin(2.0 * PI * baseFreq * t) * 0.62
                val overtone1 = sin(2.0 * PI * (baseFreq * 2.756) * t) * 0.24 * exp(-t * 1.4f)
                val overtone2 = sin(2.0 * PI * (baseFreq * 5.404) * t) * 0.08 * exp(-t * 3.0f)
                val sample = ((fundamental + overtone1 + overtone2) * attack * decay * shimmer * 0.34)
                    .toFloat()
                    .coerceIn(-1f, 1f)
                buf[i] = (sample * 24_000f).toInt().toShort()
            }
            var track: AudioTrack? = null
            try {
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
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(count * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, buf.size)
                track.play()
                delay((durSec * 1000).toLong() + 80L)
            } catch (_: Throwable) {
                // Silent fallback on restricted audio devices
            } finally {
                runCatching { track?.stop(); track?.release() }
            }
        }
    }
}
