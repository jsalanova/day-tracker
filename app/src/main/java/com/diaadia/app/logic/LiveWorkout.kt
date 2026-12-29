package com.diaadia.app.logic

import com.diaadia.app.data.ExerciseLog
import com.diaadia.app.data.WorkoutPlan
import com.diaadia.app.data.formatScaled
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class WorkoutEffort(val emoji: String, val label: String) {
    EASY("😌", "Suave"),
    MODERATE("💪", "Moderado"),
    HARD("🔥", "Intenso"),
}

data class LiveSetState(
    val reps: Int,
    val weightTenths: Int,
    val done: Boolean = false,
)

data class LiveExerciseState(
    val name: String,
    val isTimed: Boolean = false,
    val sets: List<LiveSetState>,
    val previousSummary: String? = null,
    val prWeightTenths: Int? = null,
)

fun buildLiveExercises(plan: WorkoutPlan, stats: HabitStats): List<LiveExerciseState> {
    val summary = stats.strengthSummary()
    val progByName = summary.progressions.associateBy { it.name.lowercase() }
    val prefilled = stats.prefilledLogsFor(plan)
    return prefilled.mapIndexed { idx, log ->
        val prog = progByName[log.name.lowercase()]
        val planEx = plan.exercises.getOrNull(idx)
        val timed = log.isTimed || (planEx?.isTimed == true)
        val setCount = log.sets.coerceIn(1, 20)
        val prevText = prog?.let { p ->
            val repPart = if (timed) "${p.latestReps}s" else "${p.latestReps}"
            val wPart = if (p.latestWeightTenths > 0) " · ${formatScaled(p.latestWeightTenths, 10)} kg" else ""
            "Última: ${p.latestSets}×$repPart$wPart"
        }
        LiveExerciseState(
            name = log.name,
            isTimed = timed,
            sets = List(setCount) { LiveSetState(reps = log.reps, weightTenths = log.weightTenths, done = false) },
            previousSummary = prevText,
            prWeightTenths = prog?.bestWeightTenths?.takeIf { it > 0 },
        )
    }
}

fun computeLiveVolumeKg(exercises: List<LiveExerciseState>): Long {
    var total = 0.0
    for (ex in exercises) {
        if (ex.isTimed) continue
        for (set in ex.sets) {
            if (set.done && set.weightTenths > 0) {
                total += set.reps.toDouble() * (set.weightTenths.toDouble() / 10.0)
            }
        }
    }
    return total.roundToLong()
}

fun summarizeLiveExercisesToLogs(exercises: List<LiveExerciseState>): List<ExerciseLog> =
    exercises.map { ex ->
        val doneSets = ex.sets.filter { it.done }
        if (doneSets.isEmpty()) {
            val first = ex.sets.firstOrNull()
            ExerciseLog(
                name = ex.name,
                sets = ex.sets.size.coerceAtLeast(1),
                reps = first?.reps ?: 10,
                weightTenths = first?.weightTenths ?: 0,
                done = false,
                isTimed = ex.isTimed,
            )
        } else {
            val avgReps = doneSets.map { it.reps }.average().roundToInt().coerceAtLeast(1)
            val topWeight = doneSets.maxOf { it.weightTenths }
            ExerciseLog(
                name = ex.name,
                sets = doneSets.size,
                reps = avgReps,
                weightTenths = topWeight,
                done = true,
                isTimed = ex.isTimed,
            )
        }
    }

data class CardioLap(
    val number: Int,
    val elapsedSeconds: Int,
    val distanceScaled: Int,
    val splitSeconds: Int,
    val splitDistanceScaled: Int,
)

fun formatClockHms(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun composeWorkoutNote(
    userNote: String,
    effort: WorkoutEffort?,
    laps: List<CardioLap> = emptyList(),
    scale: Int = 1,
    unit: String = "km",
): String {
    val parts = mutableListOf<String>()
    if (effort != null) parts.add("${effort.emoji} Esfuerzo: ${effort.label}")
    if (laps.isNotEmpty()) {
        val lapStr = laps.take(6).joinToString(", ") { lap ->
            val dist = if (lap.splitDistanceScaled > 0) " (${formatScaled(lap.splitDistanceScaled, scale)} $unit)".trim() else ""
            "V${lap.number} ${formatClockHms(lap.splitSeconds)}$dist"
        }
        parts.add("🏁 $lapStr")
    }
    if (userNote.isNotBlank()) parts.add(userNote.trim())
    return parts.joinToString(" · ").take(240)
}

enum class IntervalPhase { WORK, REST, FINISHED }

data class IntervalPreset(
    val id: String,
    val label: String,
    val emoji: String,
    val workSec: Int,
    val restSec: Int,
    val rounds: Int,
)

val INTERVAL_PRESETS = listOf(
    IntervalPreset("tabata", "Tabata 20/10", "🔥", 20, 10, 8),
    IntervalPreset("hiit", "HIIT 40/20", "⚡", 40, 20, 8),
    IntervalPreset("boxing", "Boxeo 3m/1m", "🥊", 180, 60, 5),
    IntervalPreset("stretch", "Estirar 45/15", "🤸", 45, 15, 6),
)

data class IntervalFrame(
    val phase: IntervalPhase,
    val round: Int,
    val totalRounds: Int,
    val remainingInPhaseSec: Int,
    val phaseDurationSec: Int,
    val phaseProgress: Float,
    val totalDurationSec: Int,
    val totalElapsedSec: Int,
)

fun computeIntervalFrame(
    workSec: Int,
    restSec: Int,
    rounds: Int,
    elapsedSec: Int,
): IntervalFrame {
    val safeWork = workSec.coerceAtLeast(5)
    val safeRest = restSec.coerceAtLeast(0)
    val safeRounds = rounds.coerceIn(1, 50)
    // Last round has no trailing rest
    val totalDur = safeRounds * safeWork + (safeRounds - 1) * safeRest
    val safeElapsed = elapsedSec.coerceAtLeast(0)
    if (safeElapsed >= totalDur) {
        return IntervalFrame(
            phase = IntervalPhase.FINISHED,
            round = safeRounds,
            totalRounds = safeRounds,
            remainingInPhaseSec = 0,
            phaseDurationSec = safeWork,
            phaseProgress = 1f,
            totalDurationSec = totalDur,
            totalElapsedSec = totalDur,
        )
    }
    val cycleLen = safeWork + safeRest
    val roundIdx = (safeElapsed / cycleLen).coerceAtMost(safeRounds - 1)
    val inCycle = safeElapsed - roundIdx * cycleLen
    return if (inCycle < safeWork) {
        IntervalFrame(
            phase = IntervalPhase.WORK,
            round = roundIdx + 1,
            totalRounds = safeRounds,
            remainingInPhaseSec = safeWork - inCycle,
            phaseDurationSec = safeWork,
            phaseProgress = inCycle.toFloat() / safeWork.toFloat(),
            totalDurationSec = totalDur,
            totalElapsedSec = safeElapsed,
        )
    } else {
        val inRest = inCycle - safeWork
        IntervalFrame(
            phase = IntervalPhase.REST,
            round = roundIdx + 1,
            totalRounds = safeRounds,
            remainingInPhaseSec = (safeRest - inRest).coerceAtLeast(1),
            phaseDurationSec = safeRest.coerceAtLeast(1),
            phaseProgress = if (safeRest > 0) inRest.toFloat() / safeRest.toFloat() else 1f,
            totalDurationSec = totalDur,
            totalElapsedSec = safeElapsed,
        )
    }
}
