package com.diaadia.app.logic

import com.diaadia.app.data.ExerciseLog
import com.diaadia.app.data.WorkoutPlan
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class ProjectProgress(
    val name: String,
    val completed: Long,
    val target: Long,
    val remaining: Long,
    val percent: Int,
    val dailyAverage: Double?,
    val estimatedFinishDay: Long?,
    val finished: Boolean,
)

fun HabitStats.projectProgress(today: Long): ProjectProgress? {
    val habit = progress.habit
    if (habit.projectTarget <= 0) return null
    val start = if (habit.projectStart > 0L) habit.projectStart else habit.createdAt
    val completed = counts.filterKeys { it in start..today }.values.sumOf { it.toLong() }
    val target = habit.projectTarget.toLong()
    val remaining = (target - completed).coerceAtLeast(0L)
    val percent = ((completed * 100.0) / target).roundToInt().coerceIn(0, 100)
    val finished = completed >= target
    val elapsedDays = (today - start + 1L).coerceAtLeast(1L)
    val dailyAvg = if (completed > 0L) completed.toDouble() / elapsedDays.toDouble() else null
    val estFinish = if (!finished && dailyAvg != null && dailyAvg > 0.0) {
        val daysLeft = ceil(remaining.toDouble() / dailyAvg).toLong().coerceAtLeast(1L)
        if (daysLeft <= 3650L) today + daysLeft else null
    } else null
    return ProjectProgress(
        name = habit.projectName.ifBlank { habit.name },
        completed = completed,
        target = target,
        remaining = remaining,
        percent = percent,
        dailyAverage = dailyAvg,
        estimatedFinishDay = estFinish,
        finished = finished,
    )
}

data class CardioSession(
    val day: Long,
    val distanceScaled: Int,
    val durationSeconds: Int,
    val paceSecondsPerUnit: Int?,
    val note: String,
)

data class CardioSummary(
    val sessions: Int,
    val totalDistanceScaled: Long,
    val averageDistanceScaled: Long?,
    val bestDistanceScaled: Int?,
    val totalDurationSeconds: Long,
    val averagePaceSecondsPerUnit: Int?,
    val bestPaceSecondsPerUnit: Int?,
    val recentSessions: List<CardioSession>,
)

fun computePaceSeconds(distanceScaled: Int, scale: Int, durationSeconds: Int): Int? {
    if (distanceScaled <= 0 || durationSeconds <= 0) return null
    val units = distanceScaled.toDouble() / scale.coerceAtLeast(1).toDouble()
    if (units <= 0.0) return null
    return (durationSeconds.toDouble() / units).roundToInt().coerceAtLeast(1)
}

fun computeSpeedKmh(distanceScaled: Int, scale: Int, durationSeconds: Int, unit: String = "km"): Double? {
    if (distanceScaled <= 0 || durationSeconds <= 0) return null
    val u = unit.trim().lowercase()
    val km = when {
        u == "km" || u.isEmpty() -> distanceScaled.toDouble() / scale.coerceAtLeast(1).toDouble()
        u == "m" -> (distanceScaled.toDouble() / scale.coerceAtLeast(1).toDouble()) / 1000.0
        else -> return null
    }
    if (km <= 0.0) return null
    return km / (durationSeconds.toDouble() / 3600.0)
}

fun formatSpeedKmh(kmh: Double): String = "%.1f km/h".format(java.util.Locale("es"), kmh)

fun prefersSpeedOverPace(habitName: String): Boolean {
    val norm = normalizeSearchText(habitName)
    return norm.contains("cicl") || norm.contains("bici") || norm.contains("patin") || norm.contains("rodillo")
}

fun formatPace(secondsPerUnit: Int, unit: String): String {
    val safe = secondsPerUnit.coerceAtLeast(1)
    val mins = safe / 60
    val secs = safe % 60
    val u = unit.ifBlank { "km" }
    return "%d:%02d min/%s".format(mins, secs, u)
}

fun formatCardioPaceOrSpeed(
    paceSecondsPerUnit: Int,
    unit: String,
    habitName: String = "",
): String {
    val u = unit.trim().lowercase()
    if (prefersSpeedOverPace(habitName) && (u == "km" || u.isEmpty()) && paceSecondsPerUnit > 0) {
        val kmh = 3600.0 / paceSecondsPerUnit.toDouble()
        return formatSpeedKmh(kmh)
    }
    return formatPace(paceSecondsPerUnit, unit)
}

fun formatSessionDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return when {
        h > 0 -> "%dh %02dm".format(h, m)
        s > 0 -> "%d:%02d min".format(m, s)
        else -> "$m min"
    }
}

fun HabitStats.cardioSummary(range: LongRange? = null): CardioSummary {
    val habit = progress.habit
    val scale = habit.safeScale
    val filteredDays = counts.entries
        .filter { (day, c) -> c > 0 && (range == null || day in range) }
        .sortedByDescending { it.key }
    val sessions = filteredDays.map { (day, dist) ->
        val dur = durations[day] ?: 0
        CardioSession(
            day = day,
            distanceScaled = dist,
            durationSeconds = dur,
            paceSecondsPerUnit = computePaceSeconds(dist, scale, dur),
            note = notes[day].orEmpty(),
        )
    }
    if (sessions.isEmpty()) {
        return CardioSummary(0, 0L, null, null, 0L, null, null, emptyList())
    }
    val totalDist = sessions.sumOf { it.distanceScaled.toLong() }
    val avgDist = (totalDist.toDouble() / sessions.size).roundToLong()
    val bestDist = sessions.maxOf { it.distanceScaled }
    val totalDur = sessions.sumOf { it.durationSeconds.toLong() }

    val timed = sessions.filter { it.durationSeconds > 0 && it.distanceScaled > 0 }
    val avgPace = if (timed.isEmpty()) null else {
        val timedDistUnits = timed.sumOf { it.distanceScaled.toDouble() } / scale.toDouble()
        val timedDur = timed.sumOf { it.durationSeconds.toDouble() }
        if (timedDistUnits > 0.0) (timedDur / timedDistUnits).roundToInt().coerceAtLeast(1) else null
    }
    val bestPace = timed.mapNotNull { it.paceSecondsPerUnit }.minOrNull()

    return CardioSummary(
        sessions = sessions.size,
        totalDistanceScaled = totalDist,
        averageDistanceScaled = avgDist,
        bestDistanceScaled = bestDist,
        totalDurationSeconds = totalDur,
        averagePaceSecondsPerUnit = avgPace,
        bestPaceSecondsPerUnit = bestPace,
        recentSessions = sessions.take(6),
    )
}

data class ExerciseProgression(
    val name: String,
    val sessions: Int,
    val firstWeightTenths: Int,
    val latestWeightTenths: Int,
    val bestWeightTenths: Int,
    val latestSets: Int,
    val latestReps: Int,
) {
    val weightDeltaTenths: Int get() = latestWeightTenths - firstWeightTenths
}

data class StrengthSessionRecord(
    val day: Long,
    val workoutName: String,
    val doneExercises: Int,
    val totalExercises: Int,
    val volumeKg: Long,
)

data class StrengthSummary(
    val totalSessions: Int,
    val totalVolumeKg: Long,
    val progressions: List<ExerciseProgression>,
    val recentSessions: List<StrengthSessionRecord>,
)

fun ExerciseLog.volumeKg(): Double =
    if (!done || isTimed) 0.0 else sets.toDouble() * reps.toDouble() * (weightTenths.toDouble() / 10.0)

fun HabitStats.strengthSummary(): StrengthSummary {
    val sessionDays = (workoutLogs.keys + workoutNames.keys).distinct().sorted()
    if (sessionDays.isEmpty()) {
        return StrengthSummary(0, 0L, emptyList(), emptyList())
    }
    val byExercise = LinkedHashMap<String, MutableList<Pair<Long, ExerciseLog>>>()
    val canonicalNames = LinkedHashMap<String, String>()
    var totalVolume = 0.0
    val recent = mutableListOf<StrengthSessionRecord>()

    for (day in sessionDays) {
        val logs = workoutLogs[day].orEmpty()
        val done = logs.filter { it.done }
        val dayVol = done.sumOf { it.volumeKg() }
        totalVolume += dayVol
        for (log in done) {
            val key = log.name.lowercase()
            canonicalNames.putIfAbsent(key, log.name)
            byExercise.getOrPut(key) { mutableListOf() }.add(day to log)
        }
        recent.add(
            StrengthSessionRecord(
                day = day,
                workoutName = workoutNames[day].orEmpty().ifBlank { "Entrenamiento" },
                doneExercises = done.size,
                totalExercises = logs.size,
                volumeKg = dayVol.roundToLong(),
            )
        )
    }

    val progressions = byExercise.map { (key, history) ->
        val ordered = history.sortedBy { it.first }.map { it.second }
        val first = ordered.first()
        val last = ordered.last()
        val bestW = ordered.maxOf { it.weightTenths }
        ExerciseProgression(
            name = canonicalNames.getValue(key),
            sessions = ordered.size,
            firstWeightTenths = first.weightTenths,
            latestWeightTenths = last.weightTenths,
            bestWeightTenths = bestW,
            latestSets = last.sets,
            latestReps = last.reps,
        )
    }.sortedByDescending { it.sessions }

    return StrengthSummary(
        totalSessions = sessionDays.size,
        totalVolumeKg = totalVolume.roundToLong(),
        progressions = progressions,
        recentSessions = recent.sortedByDescending { it.day }.take(6),
    )
}

fun HabitStats.suggestedWorkoutPlan(): WorkoutPlan? {
    val plans = progress.habit.workoutPlans
    if (plans.isEmpty()) return null
    val lastDay = workoutNames.keys.maxOrNull() ?: return plans.first()
    val lastName = workoutNames[lastDay].orEmpty()
    val idx = plans.indexOfFirst { it.name.equals(lastName, ignoreCase = true) }
    return if (idx < 0) plans.first() else plans[(idx + 1) % plans.size]
}

fun HabitStats.prefilledLogsFor(plan: WorkoutPlan): List<ExerciseLog> {
    val latestByName = HashMap<String, ExerciseLog>()
    workoutLogs.entries.sortedBy { it.key }.forEach { (_, logs) ->
        logs.filter { it.done }.forEach { log ->
            latestByName[log.name.lowercase()] = log
        }
    }
    return plan.exercises.map { ex ->
        val prev = latestByName[ex.name.lowercase()]
        ExerciseLog(
            name = ex.name,
            sets = prev?.sets ?: ex.sets,
            reps = prev?.reps ?: ex.reps,
            weightTenths = if (prev != null && prev.weightTenths > 0) prev.weightTenths else ex.weightTenths,
            done = true,
            isTimed = ex.isTimed,
        )
    }
}
