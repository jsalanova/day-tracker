package com.diaadia.app.logic

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class LunarPhaseInfo(
    val phaseFraction: Float, // 0 = new moon, 0.5 = full moon, 1 = new moon
    val illumination: Float,  // 0..1
    val isFullMoon: Boolean,
    val label: String,
)

/**
 * Pure astronomical lunar phase calculation using known new moon epoch (2000-01-06, epochDay 10962).
 */
fun lunarPhaseForDay(epochDay: Long): LunarPhaseInfo {
    val synodicMonth = 29.530588853
    val daysSinceRef = (epochDay - 10962L).toDouble()
    val raw = ((daysSinceRef % synodicMonth) + synodicMonth) % synodicMonth
    val frac = (raw / synodicMonth).toFloat()
    val illumination = ((1.0 - cos(frac * 2.0 * PI)) / 2.0).toFloat().coerceIn(0f, 1f)
    val isFull = frac in 0.44f..0.56f
    val label = when {
        frac < 0.06f || frac > 0.94f -> "Luna nueva"
        frac < 0.22f -> "Creciente"
        frac < 0.30f -> "Cuarto creciente"
        frac < 0.44f -> "Gibosa creciente"
        isFull -> "🌕 Luna llena"
        frac < 0.70f -> "Gibosa menguante"
        frac < 0.78f -> "Cuarto menguante"
        else -> "Menguante"
    }
    return LunarPhaseInfo(frac, illumination, isFull, label)
}

/**
 * Coordinated organic wind gust value in [-1f, 1.8f] combining slow breeze + periodic gusts.
 * All plants, Furin wind chime, clouds, and petals sample the exact same gust so the world feels unified.
 */
fun gardenWindGust(timeSeconds: Float): Float {
    val baseBreeze = sin(timeSeconds * 0.95f) * 0.45f + sin(timeSeconds * 0.37f) * 0.25f
    val gustEnvelope = ((sin(timeSeconds * 0.22f - 0.8f) + 0.35f).coerceAtLeast(0f) / 1.35f)
    val gust = gustEnvelope * gustEnvelope * (0.85f + 0.35f * sin(timeSeconds * 2.4f))
    return (baseBreeze + gust).coerceIn(-1f, 1.8f)
}

enum class CreatureBehavior {
    IDLE,
    WALKING,
    NAPPING,
    HAPPY,
}

data class LivingKitsuneState(
    val xFrac: Float = 0.80f,
    val yFrac: Float = 0.725f,
    val targetX: Float = 0.80f,
    val targetY: Float = 0.725f,
    val facingRight: Boolean = false,
    val behavior: CreatureBehavior = CreatureBehavior.IDLE,
    val stateTimerSec: Float = 4.0f,
    val walkPhase: Float = 0f,
    val happyTimerSec: Float = 0f,
)

private val KITSUNE_WAYPOINTS = listOf(
    0.815f to 0.725f, // Right mossy bank near stone lantern
    0.660f to 0.755f, // Near zen stone garden
    0.460f to 0.760f, // Center grassy shore watching koi
    0.260f to 0.750f, // Left pond edge near lotus
    0.135f to 0.720f, // Far left cozy rock
    0.760f to 0.785f, // Lower right meadow
)

fun stepKitsuneAgent(
    current: LivingKitsuneState,
    dtSec: Float,
    nightMode: Boolean,
    rngSeed: Int,
): LivingKitsuneState {
    val dt = dtSec.coerceIn(0f, 0.12f)
    if (current.happyTimerSec > 0f) {
        val nextHappy = (current.happyTimerSec - dt).coerceAtLeast(0f)
        return current.copy(
            happyTimerSec = nextHappy,
            behavior = if (nextHappy > 0f) CreatureBehavior.HAPPY else CreatureBehavior.IDLE,
            walkPhase = current.walkPhase + dt * 9f,
        )
    }

    return when (current.behavior) {
        CreatureBehavior.WALKING -> {
            val dx = current.targetX - current.xFrac
            val dy = current.targetY - current.yFrac
            val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
            val speed = 0.068f // graceful leisurely trot across the garden
            if (dist <= speed * dt + 0.004f) {
                val nap = nightMode || (rngSeed % 3 == 0)
                current.copy(
                    xFrac = current.targetX,
                    yFrac = current.targetY,
                    behavior = if (nap) CreatureBehavior.NAPPING else CreatureBehavior.IDLE,
                    stateTimerSec = if (nap) 6.5f else 4.2f,
                )
            } else {
                val nx = current.xFrac + (dx / dist) * speed * dt
                val ny = current.yFrac + (dy / dist) * speed * dt
                current.copy(
                    xFrac = nx.coerceIn(0.11f, 0.87f),
                    yFrac = ny.coerceIn(0.69f, 0.81f),
                    facingRight = dx >= 0f,
                    walkPhase = current.walkPhase + dt * 11.5f,
                )
            }
        }

        CreatureBehavior.IDLE, CreatureBehavior.NAPPING, CreatureBehavior.HAPPY -> {
            val nextTimer = current.stateTimerSec - dt
            if (nextTimer > 0f) {
                current.copy(stateTimerSec = nextTimer)
            } else {
                // Pick a fresh waypoint distinct from current position
                val idx = ((rngSeed.toLong() and 0x7FFFFFFFL) % KITSUNE_WAYPOINTS.size).toInt()
                val (tx, ty) = KITSUNE_WAYPOINTS[idx]
                val farEnough = kotlin.math.hypot((tx - current.xFrac).toDouble(), (ty - current.yFrac).toDouble()) > 0.08
                val chosen = if (farEnough) tx to ty else KITSUNE_WAYPOINTS[(idx + 2) % KITSUNE_WAYPOINTS.size]
                current.copy(
                    targetX = chosen.first,
                    targetY = chosen.second,
                    facingRight = chosen.first >= current.xFrac,
                    behavior = CreatureBehavior.WALKING,
                    stateTimerSec = 0f,
                )
            }
        }
    }
}

fun directKitsuneTo(current: LivingKitsuneState, xFrac: Float, yFrac: Float): LivingKitsuneState {
    val tx = xFrac.coerceIn(0.13f, 0.85f)
    val ty = (yFrac - 0.06f).coerceIn(0.69f, 0.81f)
    return current.copy(
        targetX = tx,
        targetY = ty,
        facingRight = tx >= current.xFrac,
        behavior = CreatureBehavior.WALKING,
        happyTimerSec = 0f,
    )
}

data class TamagotchiStatus(
    val emoji: String,
    val title: String,
    val subtitle: String,
    val happiness: Float, // 0..1
)

fun computeTamagotchiStatus(
    wateredToday: Int,
    activeToday: Int,
    careInteractionsToday: Int,
    companionName: String,
    nightMode: Boolean,
): TamagotchiStatus {
    val waterFrac = if (activeToday <= 0) 0.5f else (wateredToday.toFloat() / activeToday).coerceIn(0f, 1f)
    val careBonus = (careInteractionsToday * 0.12f).coerceAtMost(0.35f)
    val happiness = (waterFrac * 0.72f + careBonus + 0.08f).coerceIn(0.15f, 1f)
    return when {
        activeToday > 0 && wateredToday >= activeToday && careInteractionsToday > 0 ->
            TamagotchiStatus("💖", "$companionName está radiante", "Jardín regado y mimado hoy", happiness)
        activeToday > 0 && wateredToday >= activeToday ->
            TamagotchiStatus("✨", "$companionName está feliz", "Todo regado · acarícialo o alimenta a los koi", happiness)
        nightMode ->
            TamagotchiStatus("🌙", "$companionName descansa tranquilo", "El jardín reposa bajo la luna", happiness)
        wateredToday > 0 ->
            TamagotchiStatus("🌿", "$companionName te acompaña", "Quedan ${activeToday - wateredToday} plantas por regar hoy", happiness)
        else ->
            TamagotchiStatus("💧", "$companionName espera contigo", "Riega un hábito o toca el estanque para animarlo", happiness)
    }
}
