package com.diaadia.app.logic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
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
 * All plants (with spatial phase lag for traveling waves), Furin wind chime, and petals sample this.
 */
fun gardenWindGust(timeSeconds: Float): Float {
    val baseBreeze = sin(timeSeconds * 0.95f) * 0.45f + sin(timeSeconds * 0.37f) * 0.25f
    val gustEnvelope = ((sin(timeSeconds * 0.22f - 0.8f) + 0.35f).coerceAtLeast(0f) / 1.35f)
    val gust = gustEnvelope * gustEnvelope * (0.85f + 0.35f * sin(timeSeconds * 2.4f))
    return (baseBreeze + gust).coerceIn(-1f, 1.8f)
}

private fun normalizeAngleRad(angle: Float): Float {
    var a = angle
    while (a > PI.toFloat()) a -= (2.0 * PI).toFloat()
    while (a < -PI.toFloat()) a += (2.0 * PI).toFloat()
    return a
}

// ── 1. Living Kitsune Agent (ease-in/out gait, smooth turn, ground-locked stride, settle squash) ──

enum class CreatureBehavior {
    IDLE,
    WALKING,
    NAPPING,
    HAPPY,
}

data class LivingKitsuneState(
    val xFrac: Float = 0.80f,
    val yFrac: Float = 0.775f,
    val targetX: Float = 0.80f,
    val targetY: Float = 0.775f,
    val facingRight: Boolean = false,
    val behavior: CreatureBehavior = CreatureBehavior.IDLE,
    val stateTimerSec: Float = 2.0f,
    val walkPhase: Float = 0f,
    val happyTimerSec: Float = 0f,
    val speedFrac: Float = 0f,       // 0..1 smooth ease-in / ease-out velocity
    val visualFlipX: Float = -1f,    // smoothly interpolates between -1f and +1f on turn!
    val settleTimerSec: Float = 0f,  // soft squash-and-settle when sitting down after a walk
    val calledByUser: Boolean = false, // stay awake & attentive upon arrival when called!
)

private val KITSUNE_WAYPOINTS = listOf(
    0.830f to 0.775f, // Right mossy bank near stone lantern
    0.680f to 0.795f, // Right edge of zen sand garden
    0.470f to 0.795f, // Center zen sand / grassy shore watching koi
    0.270f to 0.785f, // Left mossy bank near lotus
    0.155f to 0.765f, // Far left cozy grass bank
    0.765f to 0.815f, // Lower right sunny meadow
)

fun stepKitsuneAgent(
    current: LivingKitsuneState,
    dtSec: Float,
    nightMode: Boolean,
    rngSeed: Int,
): LivingKitsuneState {
    val dt = dtSec.coerceIn(0f, 0.10f)
    val desiredFlip = if (current.facingRight) 1f else -1f
    val turnRate = 9.5f // crisp ~0.2s smooth turn instead of robotic 1-frame snap
    val nextFlip = when {
        abs(desiredFlip - current.visualFlipX) <= turnRate * dt -> desiredFlip
        desiredFlip > current.visualFlipX -> (current.visualFlipX + turnRate * dt).coerceAtMost(1f)
        else -> (current.visualFlipX - turnRate * dt).coerceAtLeast(-1f)
    }
    val nextSettle = (current.settleTimerSec - dt).coerceAtLeast(0f)

    if (current.happyTimerSec > 0f) {
        val nextHappy = (current.happyTimerSec - dt).coerceAtLeast(0f)
        return current.copy(
            happyTimerSec = nextHappy,
            behavior = if (nextHappy > 0f) CreatureBehavior.HAPPY else CreatureBehavior.IDLE,
            walkPhase = current.walkPhase + dt * 8.2f,
            speedFrac = 0f,
            visualFlipX = nextFlip,
            settleTimerSec = if (nextHappy <= 0f) 0.25f else 0f,
        )
    }

    return when (current.behavior) {
        CreatureBehavior.WALKING -> {
            val dx = current.targetX - current.xFrac
            val dy = current.targetY - current.yFrac
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            val maxSpeed = 0.082f // natural lively trot speed
            // Ease-out smoothly over the final 0.10 of screen width, ease-in from standstill
            val desiredSpeedFrac = if (dist < 0.10f) (dist / 0.10f).coerceIn(0.24f, 1f) else 1f
            val accel = if (desiredSpeedFrac > current.speedFrac) 3.8f else 5.2f
            val nextSpeedFrac = (current.speedFrac + (desiredSpeedFrac - current.speedFrac) * (accel * dt).coerceIn(0f, 1f))
                .coerceIn(0.18f, 1f)
            val stepDist = maxSpeed * nextSpeedFrac * dt

            if (dist <= stepDist + 0.005f) {
                val nap = !current.calledByUser && (nightMode || (rngSeed % 4 == 0))
                current.copy(
                    xFrac = current.targetX,
                    yFrac = current.targetY,
                    behavior = if (nap) CreatureBehavior.NAPPING else CreatureBehavior.IDLE,
                    stateTimerSec = if (nap) 6.5f else 4.2f,
                    speedFrac = 0f,
                    visualFlipX = nextFlip,
                    settleTimerSec = 0.30f,
                    calledByUser = false,
                )
            } else {
                val nx = current.xFrac + (dx / dist) * stepDist
                val ny = current.yFrac + (dy / dist) * stepDist
                // Tie walk frame progression strictly to ground distance covered (serene ~7.5 fps Ghibli trot)
                val phaseAdvance = (stepDist * 96f).coerceAtLeast(dt * 3.8f)
                current.copy(
                    xFrac = nx.coerceIn(0.11f, 0.87f),
                    yFrac = ny.coerceIn(0.755f, 0.835f),
                    facingRight = dx >= 0f,
                    walkPhase = current.walkPhase + phaseAdvance,
                    speedFrac = nextSpeedFrac,
                    visualFlipX = nextFlip,
                    settleTimerSec = 0f,
                )
            }
        }

        CreatureBehavior.IDLE, CreatureBehavior.NAPPING, CreatureBehavior.HAPPY -> {
            val nextTimer = current.stateTimerSec - dt
            if (nextTimer > 0f) {
                current.copy(
                    stateTimerSec = nextTimer,
                    speedFrac = 0f,
                    visualFlipX = nextFlip,
                    settleTimerSec = nextSettle,
                )
            } else {
                // Pick a fresh waypoint distinct from current position
                val idx = ((rngSeed.toLong() and 0x7FFFFFFFL) % KITSUNE_WAYPOINTS.size).toInt()
                val (tx, ty) = KITSUNE_WAYPOINTS[idx]
                val farEnough = hypot((tx - current.xFrac).toDouble(), (ty - current.yFrac).toDouble()) > 0.10
                val chosen = if (farEnough) tx to ty else KITSUNE_WAYPOINTS[(idx + 2) % KITSUNE_WAYPOINTS.size]
                current.copy(
                    targetX = chosen.first,
                    targetY = chosen.second,
                    facingRight = chosen.first >= current.xFrac,
                    behavior = CreatureBehavior.WALKING,
                    stateTimerSec = 0f,
                    speedFrac = 0.18f,
                    visualFlipX = nextFlip,
                    settleTimerSec = 0f,
                )
            }
        }
    }
}

fun directKitsuneTo(current: LivingKitsuneState, xFrac: Float, yFrac: Float): LivingKitsuneState {
    val tx = xFrac.coerceIn(0.13f, 0.85f)
    val ty = yFrac.coerceIn(0.755f, 0.835f)
    return current.copy(
        targetX = tx,
        targetY = ty,
        facingRight = tx >= current.xFrac,
        behavior = CreatureBehavior.WALKING,
        happyTimerSec = 0f,
        speedFrac = current.speedFrac.coerceAtLeast(0.22f),
        settleTimerSec = 0f,
        calledByUser = true,
    )
}

// ── 2. Expressive 3-Phase Pond Frog (Crouch Anticipation -> Parabolic Arc -> Squash Landing + Pad Dip) ──

enum class FrogPhase {
    IDLE,
    CROUCHING,
    AIRBORNE,
    LANDING,
}

data class LiveFrogState(
    val activePadIndex: Int = 0,
    val fromX: Float = 0.335f,
    val fromY: Float = 0.688f,
    val toX: Float = 0.335f,
    val toY: Float = 0.688f,
    val facingRight: Boolean = true,
    val phase: FrogPhase = FrogPhase.IDLE,
    val phaseProgress: Float = 1f, // 0..1 within current phase
    val idleTimerSec: Float = 5.5f,
    val pad0Dip: Float = 0f,       // 0..1 elastic lily-pad depression on takeoff/landing
    val pad1Dip: Float = 0f,
)

val FROG_PAD_0 = 0.335f to 0.688f
val FROG_PAD_1 = 0.445f to 0.642f

fun triggerFrogLeap(current: LiveFrogState): LiveFrogState {
    if (current.phase == FrogPhase.CROUCHING || current.phase == FrogPhase.AIRBORNE) return current
    val nextPad = if (current.activePadIndex == 0) 1 else 0
    val src = if (current.activePadIndex == 0) FROG_PAD_0 else FROG_PAD_1
    val dst = if (nextPad == 0) FROG_PAD_0 else FROG_PAD_1
    return current.copy(
        fromX = src.first,
        fromY = src.second,
        toX = dst.first,
        toY = dst.second,
        facingRight = dst.first >= src.first,
        phase = FrogPhase.CROUCHING,
        phaseProgress = 0f,
        idleTimerSec = 0f,
    )
}

fun stepFrogAgent(current: LiveFrogState, dtSec: Float, rngSeed: Int): LiveFrogState {
    val dt = dtSec.coerceIn(0f, 0.10f)
    val nextPad0Dip = (current.pad0Dip - dt * 2.6f).coerceAtLeast(0f)
    val nextPad1Dip = (current.pad1Dip - dt * 2.6f).coerceAtLeast(0f)

    return when (current.phase) {
        FrogPhase.IDLE -> {
            val t = current.idleTimerSec - dt
            if (t <= 0f) {
                triggerFrogLeap(current.copy(pad0Dip = nextPad0Dip, pad1Dip = nextPad1Dip))
            } else {
                current.copy(idleTimerSec = t, pad0Dip = nextPad0Dip, pad1Dip = nextPad1Dip)
            }
        }
        FrogPhase.CROUCHING -> {
            val nextP = current.phaseProgress + dt / 0.17f
            val crouchDip = sin(nextP.coerceAtMost(1f) * PI.toFloat()) * 0.55f
            val p0 = if (current.activePadIndex == 0) maxOf(nextPad0Dip, crouchDip) else nextPad0Dip
            val p1 = if (current.activePadIndex == 1) maxOf(nextPad1Dip, crouchDip) else nextPad1Dip
            if (nextP >= 1f) {
                current.copy(
                    phase = FrogPhase.AIRBORNE,
                    phaseProgress = 0f,
                    pad0Dip = if (current.activePadIndex == 0) 0.85f else p0,
                    pad1Dip = if (current.activePadIndex == 1) 0.85f else p1,
                )
            } else {
                current.copy(phaseProgress = nextP, pad0Dip = p0, pad1Dip = p1)
            }
        }
        FrogPhase.AIRBORNE -> {
            val nextP = current.phaseProgress + dt / 0.64f
            if (nextP >= 1f) {
                val landedPad = if (current.activePadIndex == 0) 1 else 0
                current.copy(
                    activePadIndex = landedPad,
                    phase = FrogPhase.LANDING,
                    phaseProgress = 0f,
                    pad0Dip = if (landedPad == 0) 1f else nextPad0Dip,
                    pad1Dip = if (landedPad == 1) 1f else nextPad1Dip,
                )
            } else {
                current.copy(phaseProgress = nextP, pad0Dip = nextPad0Dip, pad1Dip = nextPad1Dip)
            }
        }
        FrogPhase.LANDING -> {
            val nextP = current.phaseProgress + dt / 0.28f
            if (nextP >= 1f) {
                current.copy(
                    phase = FrogPhase.IDLE,
                    phaseProgress = 1f,
                    // After settling, face naturally inward toward the center/other lily pad!
                    facingRight = current.activePadIndex == 0,
                    idleTimerSec = 8.5f + ((rngSeed and 7) * 0.65f),
                    pad0Dip = nextPad0Dip,
                    pad1Dip = nextPad1Dip,
                )
            } else {
                current.copy(phaseProgress = nextP, pad0Dip = nextPad0Dip, pad1Dip = nextPad1Dip)
            }
        }
    }
}

// ── 3. Autonomous Kick-and-Glide Pond Koi Agents ──────────────────────────────

data class LiveKoiAgent(
    val id: Int,
    val x: Float,
    val y: Float,
    val headingRad: Float,
    val speed: Float,
    val targetX: Float,
    val targetY: Float,
    val swimPhase: Float,
    val kickTimer: Float,
    val isKicking: Boolean,
    val turnBend: Float = 0f, // smooth filtered angular velocity for articulated 3-slice S-curve!
)

fun createInitialKoiAgents(count: Int): List<LiveKoiAgent> = (0 until count.coerceIn(1, 6)).map { i ->
    val angle = i * (2.0 * PI / count.coerceAtLeast(1))
    val sx = 0.49f + cos(angle).toFloat() * 0.14f
    val sy = 0.632f + sin(angle).toFloat() * 0.036f
    LiveKoiAgent(
        id = i,
        x = sx,
        y = sy,
        headingRad = (angle + PI / 2.0).toFloat(),
        speed = 0.032f,
        targetX = 0.49f - cos(angle).toFloat() * 0.16f,
        targetY = 0.632f - sin(angle).toFloat() * 0.038f,
        swimPhase = i * 1.9f,
        kickTimer = 0.6f + i * 0.35f,
        isKicking = i % 2 == 0,
    )
}

fun stepKoiAgents(
    agents: List<LiveKoiAgent>,
    desiredCount: Int,
    dtSec: Float,
    attractTarget: Pair<Float, Float>?,
    rngSeed: Int,
): List<LiveKoiAgent> {
    val dt = dtSec.coerceIn(0f, 0.10f)
    val base = if (agents.size == desiredCount) agents else createInitialKoiAgents(desiredCount)
    val pondCx = 0.495f
    val pondCy = 0.632f
    val pondRx = 0.215f
    val pondRy = 0.056f

    return base.mapIndexed { idx, koi ->
        // Kick-and-glide propulsion rhythm (burst of tail kicks -> serene coasting glide!)
        var kickT = koi.kickTimer - dt
        var kicking = koi.isKicking
        if (kickT <= 0f) {
            kicking = !kicking
            kickT = if (kicking) 0.75f + ((idx * 13 + rngSeed) % 5) * 0.12f else 1.25f + ((idx * 7 + rngSeed) % 6) * 0.16f
        }

        // Choose steering target: smoothly converge on koi food/tap ripple if active!
        val activeTarget = if (attractTarget != null) {
            val orbitA = koi.swimPhase * 0.45f + idx * 1.4f
            val tx = (attractTarget.first + cos(orbitA) * 0.032f).coerceIn(pondCx - pondRx, pondCx + pondRx)
            val ty = (attractTarget.second + sin(orbitA) * 0.014f).coerceIn(pondCy - pondRy, pondCy + pondRy)
            tx to ty
        } else {
            koi.targetX to koi.targetY
        }

        val dx = activeTarget.first - koi.x
        val dy = (activeTarget.second - koi.y) * 2.4f // compensate pond foreshortening for natural curves
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()

        // Pick a fresh serene pond waypoint upon arrival
        var nextTx = koi.targetX
        var nextTy = koi.targetY
        if (attractTarget == null && dist < 0.045f) {
            val a = ((rngSeed * 37 + idx * 97) % 360) * (PI / 180.0)
            val r = 0.45f + ((rngSeed * 19 + idx * 43) % 50) / 100f
            nextTx = (pondCx + cos(a).toFloat() * pondRx * r).coerceIn(pondCx - pondRx, pondCx + pondRx)
            nextTy = (pondCy + sin(a).toFloat() * pondRy * r).coerceIn(pondCy - pondRy, pondCy + pondRy)
        }

        val desiredHeading = atan2(activeTarget.second - koi.y, activeTarget.first - koi.x)
        val angleDiff = normalizeAngleRad(desiredHeading - koi.headingRad)
        val turnRate = if (attractTarget != null) 3.4f else 1.85f
        val deltaHeading = angleDiff.coerceIn(-turnRate * dt, turnRate * dt)
        val nextHeading = normalizeAngleRad(koi.headingRad + deltaHeading)
        // Filtered angular turn bend so the articulated tail curves smoothly into corners!
        val rawTurnBend = if (dt > 0.001f) (deltaHeading / dt).coerceIn(-3.5f, 3.5f) else 0f
        val nextTurnBend = koi.turnBend + (rawTurnBend - koi.turnBend) * (6.5f * dt).coerceIn(0f, 1f)

        // Speed glides down smoothly when coasting and accelerates during tail kicks or feeding!
        val desiredSpeed = when {
            attractTarget != null && dist > 0.045f -> 0.064f
            attractTarget != null -> 0.028f // gentle curious circling around food pellets
            kicking -> 0.044f
            else -> 0.022f
        }
        val nextSpeed = koi.speed + (desiredSpeed - koi.speed) * (3.2f * dt).coerceIn(0f, 1f)

        val nx = (koi.x + cos(nextHeading) * nextSpeed * dt).coerceIn(pondCx - pondRx, pondCx + pondRx)
        val ny = (koi.y + sin(nextHeading) * nextSpeed * 0.42f * dt).coerceIn(pondCy - pondRy, pondCy + pondRy)

        // Tail frequency speeds up when kicking or darting toward food!
        val tailRate = if (kicking || (attractTarget != null && dist > 0.04f)) 14.5f else 5.8f
        koi.copy(
            x = nx,
            y = ny,
            headingRad = nextHeading,
            speed = nextSpeed,
            targetX = nextTx,
            targetY = nextTy,
            swimPhase = koi.swimPhase + dt * tailRate,
            kickTimer = kickT,
            isKicking = kicking,
            turnBend = nextTurnBend,
        )
    }
}

// ── 4. Lively Flower-Visiting Butterflies & Hover-Dart Dragonfly ──────────────

data class LiveButterflyAgent(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val targetX: Float,
    val targetY: Float,
    val hoverTimer: Float,
    val wingPhase: Float,
    val facingRight: Boolean,
)

fun createInitialButterflies(): List<LiveButterflyAgent> = listOf(
    LiveButterflyAgent(0.30f, 0.39f, 0.04f, 0.01f, 0.56f, 0.34f, 0f, 0f, true),
    LiveButterflyAgent(0.66f, 0.44f, -0.04f, -0.01f, 0.38f, 0.47f, 0f, 2.4f, false),
)

fun stepButterflies(
    agents: List<LiveButterflyAgent>,
    dtSec: Float,
    flowerSpots: List<Pair<Float, Float>>,
    rngSeed: Int,
): List<LiveButterflyAgent> {
    val dt = dtSec.coerceIn(0f, 0.10f)
    return agents.mapIndexed { idx, b ->
        val wingRate = if (b.hoverTimer > 0f) 14.5f else 19.0f
        if (b.hoverTimer > 0f) {
            val nextHover = (b.hoverTimer - dt).coerceAtLeast(0f)
            return@mapIndexed b.copy(
                hoverTimer = nextHover,
                wingPhase = b.wingPhase + dt * wingRate,
                x = b.x + sin(b.wingPhase * 0.35f) * 0.008f * dt,
                y = b.y + cos(b.wingPhase * 0.5f) * 0.012f * dt,
            )
        }
        val dx = b.targetX - b.x
        val dy = b.targetY - b.y
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (dist < 0.04f) {
            // 40% chance to pause & flutter gently over a blooming spot before gliding onward
            val shouldHover = (rngSeed + idx * 17) % 5 < 2
            val visitFlower = flowerSpots.isNotEmpty() && (rngSeed + idx * 29) % 3 == 0
            val (ntx, nty) = if (visitFlower) {
                val spot = flowerSpots[(rngSeed + idx) % flowerSpots.size]
                spot.first.coerceIn(0.16f, 0.84f) to (spot.second - 0.11f).coerceIn(0.32f, 0.72f)
            } else {
                val rx = 0.18f + (((rngSeed * 31 + idx * 73) and 0x7FFF) % 64) / 100f
                val ry = 0.25f + (((rngSeed * 17 + idx * 53) and 0x7FFF) % 32) / 100f
                rx to ry
            }
            return@mapIndexed b.copy(
                targetX = ntx,
                targetY = nty,
                hoverTimer = if (shouldHover) 1.35f else 0f,
                wingPhase = b.wingPhase + dt * wingRate,
            )
        }
        // Smooth fluttering flight with organic upward lift on every wing downstroke
        val desiredVx = (dx / dist) * 0.088f
        val desiredVy = (dy / dist) * 0.068f
        val nvx = b.vx + (desiredVx - b.vx) * (2.6f * dt).coerceIn(0f, 1f)
        val nvy = b.vy + (desiredVy - b.vy) * (2.6f * dt).coerceIn(0f, 1f)
        val flutterLift = sin(b.wingPhase) * 0.022f
        b.copy(
            x = (b.x + nvx * dt).coerceIn(0.10f, 0.90f),
            y = (b.y + (nvy + flutterLift) * dt).coerceIn(0.20f, 0.74f),
            vx = nvx,
            vy = nvy,
            wingPhase = b.wingPhase + dt * wingRate,
            facingRight = if (abs(nvx) > 0.01f) nvx >= 0f else b.facingRight,
        )
    }
}

data class LiveDragonflyState(
    val x: Float = 0.44f,
    val y: Float = 0.56f,
    val startX: Float = 0.44f,
    val startY: Float = 0.56f,
    val targetX: Float = 0.44f,
    val targetY: Float = 0.56f,
    val headingDeg: Float = 0f,
    val dartProgress: Float = 1f, // < 1f while zipping, >= 1f while hovering!
    val hoverTimerSec: Float = 1.8f,
)

fun stepDragonflyAgent(current: LiveDragonflyState, dtSec: Float, rngSeed: Int): LiveDragonflyState {
    val dt = dtSec.coerceIn(0f, 0.10f)
    if (current.dartProgress < 1f) {
        val nextP = (current.dartProgress + dt / 0.52f).coerceAtMost(1f)
        // Crisp ease-in-out cubic dart so the dragonfly zips & brakes cleanly into a hover!
        val ease = if (nextP < 0.5f) 4f * nextP * nextP * nextP else 1f - (-2f * nextP + 2f).let { it * it * it } / 2f
        val nx = current.startX + (current.targetX - current.startX) * ease
        val ny = current.startY + (current.targetY - current.startY) * ease - sin(nextP * PI.toFloat()) * 0.028f
        return current.copy(
            x = nx,
            y = ny,
            dartProgress = nextP,
            hoverTimerSec = if (nextP >= 1f) 1.6f + ((rngSeed and 7) * 0.28f) else 0f,
        )
    }
    val nextHover = current.hoverTimerSec - dt
    if (nextHover > 0f) {
        return current.copy(hoverTimerSec = nextHover)
    }
    // Pick a crisp new perch/hover spot over the pond or red bridge
    val spots = listOf(
        0.34f to 0.57f, 0.52f to 0.54f, 0.62f to 0.59f,
        0.41f to 0.49f, 0.56f to 0.63f, 0.28f to 0.53f,
    )
    val idx = ((rngSeed.toLong() and 0x7FFFFFFFL) % spots.size).toInt()
    val chosen = spots[idx].takeIf { hypot((it.first - current.x).toDouble(), (it.second - current.y).toDouble()) > 0.08 }
        ?: spots[(idx + 2) % spots.size]
    val heading = (atan2(chosen.second - current.y, chosen.first - current.x) * 180.0 / PI).toFloat() + 90f
    return current.copy(
        startX = current.x,
        startY = current.y,
        targetX = chosen.first,
        targetY = chosen.second,
        headingDeg = heading,
        dartProgress = 0f,
        hoverTimerSec = 0f,
    )
}

// ── 5. Visiting Japanese Sparrow (Suzume) — swoops to red bridge & stone lantern! ─

enum class SparrowMode {
    AWAY,
    FLYING,
    PERCHED,
}

data class LiveSparrowState(
    val x: Float = 1.08f,
    val y: Float = 0.22f,
    val startX: Float = 1.08f,
    val startY: Float = 0.22f,
    val targetX: Float = 0.365f,
    val targetY: Float = 0.408f,
    val perchIndex: Int = 0, // 0 = red bridge arch railing, 1 = bridge right rail, 2 = stone lantern roof
    val mode: SparrowMode = SparrowMode.AWAY,
    val progress: Float = 0f,
    val timerSec: Float = 1.6f, // arrives quickly after opening the garden!
    val facingRight: Boolean = false,
    val hopPhase: Float = 0f,
    val wingPhase: Float = 0f,
)

private val SPARROW_PERCHES = listOf(
    0.355f to 0.402f, // Red bridge center arch railing
    0.455f to 0.415f, // Red bridge right railing
    0.795f to 0.415f, // Stone lantern Tōrō roof!
)

fun stepSparrowAgent(current: LiveSparrowState, dtSec: Float, nightMode: Boolean, rngSeed: Int): LiveSparrowState {
    val dt = dtSec.coerceIn(0f, 0.10f)
    if (nightMode && current.mode == SparrowMode.AWAY) return current

    return when (current.mode) {
        SparrowMode.AWAY -> {
            val nextT = current.timerSec - dt
            if (nextT > 0f) {
                current.copy(timerSec = nextT)
            } else {
                val perchIdx = ((rngSeed and 0x7FFF) % SPARROW_PERCHES.size)
                val (tx, ty) = SPARROW_PERCHES[perchIdx]
                val fromLeft = (rngSeed and 1) == 0
                val sx = if (fromLeft) -0.06f else 1.06f
                val sy = 0.16f + ((rngSeed and 7) * 0.015f)
                current.copy(
                    x = sx,
                    y = sy,
                    startX = sx,
                    startY = sy,
                    targetX = tx,
                    targetY = ty,
                    perchIndex = perchIdx,
                    mode = SparrowMode.FLYING,
                    progress = 0f,
                    facingRight = tx >= sx,
                    wingPhase = 0f,
                )
            }
        }
        SparrowMode.FLYING -> {
            val nextP = (current.progress + dt / 1.55f).coerceAtMost(1f)
            // Graceful swooping arc into landing or lifting up into sky
            val ease = 1f - (1f - nextP) * (1f - nextP)
            val nx = current.startX + (current.targetX - current.startX) * ease
            val swoop = sin(nextP * PI.toFloat()) * (if (current.targetY < current.startY) 0.06f else -0.035f)
            val ny = current.startY + (current.targetY - current.startY) * ease - swoop
            val leaving = current.targetX < 0f || current.targetX > 1f
            if (nextP >= 1f) {
                if (leaving) {
                    current.copy(
                        x = nx,
                        y = ny,
                        mode = SparrowMode.AWAY,
                        timerSec = 5.5f + ((rngSeed and 7) * 0.6f),
                    )
                } else {
                    current.copy(
                        x = current.targetX,
                        y = current.targetY,
                        mode = SparrowMode.PERCHED,
                        timerSec = 5.2f + ((rngSeed and 3) * 0.8f),
                        hopPhase = 0f,
                    )
                }
            } else {
                current.copy(
                    x = nx,
                    y = ny,
                    progress = nextP,
                    wingPhase = current.wingPhase + dt * 24f,
                )
            }
        }
        SparrowMode.PERCHED -> {
            val nextT = current.timerSec - dt
            if (nextT <= 0f) {
                // Either hop-flutter to another perch (50%) or fly off into the sunlit sky (50%)!
                val hopToOther = !nightMode && (rngSeed % 2 == 0)
                if (hopToOther) {
                    val nextPerch = (current.perchIndex + 1) % SPARROW_PERCHES.size
                    val (tx, ty) = SPARROW_PERCHES[nextPerch]
                    current.copy(
                        startX = current.x,
                        startY = current.y,
                        targetX = tx,
                        targetY = ty,
                        perchIndex = nextPerch,
                        mode = SparrowMode.FLYING,
                        progress = 0f,
                        facingRight = tx >= current.x,
                    )
                } else {
                    val exitRight = current.x > 0.5f
                    val tx = if (exitRight) 1.08f else -0.08f
                    current.copy(
                        startX = current.x,
                        startY = current.y,
                        targetX = tx,
                        targetY = 0.14f,
                        mode = SparrowMode.FLYING,
                        progress = 0f,
                        facingRight = exitRight,
                    )
                }
            } else {
                // Cute periodic look-around glance while perched!
                val glanceRight = if (((nextT * 0.8f).toInt() % 2) == 0) current.facingRight else !current.facingRight
                current.copy(
                    timerSec = nextT,
                    hopPhase = current.hopPhase + dt,
                    facingRight = if (nextT in 2.4f..2.6f) glanceRight else current.facingRight,
                )
            }
        }
    }
}

fun flutterSparrowToNextPerch(current: LiveSparrowState): LiveSparrowState {
    if (current.mode != SparrowMode.PERCHED) return current
    val nextPerch = (current.perchIndex + 1) % SPARROW_PERCHES.size
    val (tx, ty) = SPARROW_PERCHES[nextPerch]
    return current.copy(
        startX = current.x,
        startY = current.y,
        targetX = tx,
        targetY = ty,
        perchIndex = nextPerch,
        mode = SparrowMode.FLYING,
        progress = 0f,
        facingRight = tx >= current.x,
    )
}

enum class GardenCareAction {
    FEED_KOI,
    PET_COMPANION,
    BREEZE_CHIME,
    COLLECT_GIFT,
}

data class CompanionBondInfo(
    val level: Int,
    val title: String,
    val emoji: String,
    val xp: Int,
    val nextLevelXp: Int?,
    val progress: Float,
)

fun computeCompanionBond(bondXp: Int): CompanionBondInfo {
    val xp = bondXp.coerceAtLeast(0)
    data class Tier(val level: Int, val minXp: Int, val emoji: String, val title: String)
    val tiers = listOf(
        Tier(1, 0, "🌱", "Conociéndose"),
        Tier(2, 40, "🍃", "Amigo del estanque"),
        Tier(3, 110, "🌸", "Compañero fiel"),
        Tier(4, 220, "✨", "Guardián sereno"),
        Tier(5, 380, "🏮", "Espíritu del santuario"),
        Tier(6, 600, "🌟", "Vínculo eterno"),
    )
    val idx = tiers.indexOfLast { xp >= it.minXp }.coerceAtLeast(0)
    val cur = tiers[idx]
    val next = tiers.getOrNull(idx + 1)
    val prog = if (next == null) 1f else ((xp - cur.minXp).toFloat() / (next.minXp - cur.minXp)).coerceIn(0f, 1f)
    return CompanionBondInfo(cur.level, cur.title, cur.emoji, xp, next?.minXp, prog)
}

enum class DailyGardenEvent(
    val emoji: String,
    val title: String,
    val subtitle: String,
    val giftLabel: String,
) {
    GOLDEN_DEW("✨", "Rocío dorado", "Una gota mágica brilla junto al estanque", "Recoger rocío"),
    BLUE_MORPHO("🦋", "Mariposa Morpho azul", "Una rara mariposa azul visita tus flores hoy", "Recoger polen"),
    LANTERN_FESTIVAL("🏮", "Brisa de farolillos", "Farolillos extra iluminan el agua hoy", "Encender deseo"),
    RAINBOW_MIST("🌈", "Arcoíris de rocío", "Un tenue prisma brilla sobre el puente rojo", "Recoger luz"),
    LUCKY_KOI("🐟", "Estanque sereno", "Los koi nadan más juguetones hoy", "Recoger bendición"),
}

fun dailyGardenEventForDay(epochDay: Long): DailyGardenEvent {
    val entries = DailyGardenEvent.entries
    val idx = (((epochDay * 2654435761L) ushr 16) % entries.size).toInt().let { if (it < 0) it + entries.size else it }
    return entries[idx]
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
            TamagotchiStatus("✨", "$companionName está feliz", "Todo regado · dale mimos o comida a los koi", happiness)
        nightMode ->
            TamagotchiStatus("🌙", "$companionName descansa tranquilo", "El jardín reposa bajo la luna", happiness)
        wateredToday > 0 ->
            TamagotchiStatus("🌿", "$companionName te acompaña", "Quedan ${activeToday - wateredToday} plantas por regar hoy", happiness)
        else ->
            TamagotchiStatus("💧", "$companionName espera contigo", "Riega un hábito o cuida el estanque", happiness)
    }
}
