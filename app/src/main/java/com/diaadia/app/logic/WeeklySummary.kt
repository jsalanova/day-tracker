package com.diaadia.app.logic

import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.MoodRecord

data class WeeklyHabit(
    val habit: Habit,
    val recorded: Int,
    val scores: Comparison,
    val timing: TimingPeriodMetrics = TimingPeriodMetrics(0, null, null, null, null, null),
    val previousTiming: TimingPeriodMetrics = TimingPeriodMetrics(0, null, null, null, null, null),
)

data class WeeklySummary(
    val start: Long,
    val recordedDays: Int,
    val habits: List<WeeklyHabit>,
    val mood: MoodSample,
    val previousMood: MoodSample,
)

fun weeklySummary(today: Long, stats: Collection<HabitStats>, moods: List<MoodRecord>): WeeklySummary {
    val end = monday(today)
    val start = end - 7
    val days = start until end
    val logged = mutableSetOf<Long>()
    val habits = stats.mapNotNull { item ->
        val habit = item.progress.habit
        val recorded = days.filter { it in item.counts }
        if (habit.createdAt >= end && recorded.isEmpty()) return@mapNotNull null
        logged.addAll(recorded)
        val prevDays = (start - 7) until start
        WeeklyHabit(
            habit = habit,
            recorded = recorded.size,
            scores = item.comparePeriods(end, longPeriod = false),
            timing = item.timingInRange(start until end),
            previousTiming = item.timingInRange(prevDays),
        )
    }
    return WeeklySummary(start, logged.size, habits,
        moods.filter { it.day in days }.moodSample(),
        moods.filter { it.day in start - 7 until start }.moodSample())
}

fun WeeklySummary.highlight(): String {
    val improved = habits.firstOrNull {
        val (now, before) = it.scores
        now.assessed == before.assessed && now.wins > before.wins
    }
    if (improved != null) {
        val name = improved.habit.name
        return if (improved.habit.goalType == GoalType.WEEKLY) {
            "Esta vez alcanzaste tu meta semanal de «$name». ¿Qué te ayudó?"
        } else {
            "Cumpliste tu objetivo de «$name» más días que la semana anterior. ¿Qué te gustaría repetir?"
        }
    }
    val longerEndurance = habits.firstOrNull {
        it.habit.goalType == GoalType.MAXIMUM &&
            it.timing.averageGapMinutes != null &&
            it.previousTiming.averageGapMinutes != null &&
            it.timing.averageGapMinutes > it.previousTiming.averageGapMinutes
    }
    if (longerEndurance != null) {
        val gain = longerEndurance.timing.averageGapMinutes!! - longerEndurance.previousTiming.averageGapMinutes!!
        return "Aguantaste ${formatDurationMinutes(gain)} más entre tomas con «${longerEndurance.habit.name}» que la semana anterior."
    }
    val success = habits.firstOrNull { it.scores.recent.wins > 0 }
    return when {
        success != null -> "Dedica un momento a celebrar lo que lograste con «${success.habit.name}»."
        recordedDays > 0 -> "Dedicaste tiempo a observar tus hábitos. ¿Qué pequeño cambio te facilitaría esta semana?"
        mood.count > 0 -> "Te diste tiempo para escuchar cómo te sentías. ¿Qué te gustaría hacer por ti esta semana?"
        else -> "No hay registros de hábitos ni de ánimo en esta semana. Puedes empezar hoy, a tu ritmo."
    }
}
