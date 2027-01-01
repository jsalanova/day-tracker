package com.diaadia.app.logic

import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Mood
import com.diaadia.app.data.Vacation
import com.diaadia.app.data.paused

data class GlobalDayHabit(
    val habit: Habit,
    val count: Int?,
    val met: Boolean,
    val exceeded: Boolean,
    val paused: Boolean,
    val tags: List<String>,
    val eventTimes: List<Int> = emptyList(),
    val compensatedWith: String = "",
)

data class GlobalDay(
    val day: Long,
    val habits: List<GlobalDayHabit>,
    val mood: Mood?,
    val paused: Boolean,
) {
    val activeCount = habits.count { !it.paused }
    val metCount = habits.count { !it.paused && it.met }
    val loggedCount = habits.count { !it.paused && (it.count != null || it.met) }
    val exceededCount = habits.count { !it.paused && it.exceeded }
    val ratio = if (activeCount == 0) 0f else metCount.toFloat() / activeCount
}

data class GlobalMonthSummary(
    val loggedDays: Int,
    val perfectDays: Int,
    val moodCount: Int,
    val averageMood: Double?,
)

fun globalDay(
    day: Long,
    stats: Collection<HabitStats>,
    moods: Map<Long, Mood>,
    vacations: List<Vacation>,
): GlobalDay {
    val dayPaused = vacations.paused(day)
    val items = stats.mapNotNull { item ->
        val habit = item.progress.habit
        val count = item.counts[day]
        val compensatedWith = item.compensatedDays[day].orEmpty()
        val compensated = compensatedWith.isNotBlank()
        val earliest = listOfNotNull(item.counts.keys.minOrNull(), item.compensatedDays.keys.minOrNull()).minOrNull()
        val first = minOf(habit.createdAt, earliest ?: habit.createdAt)
        if (day < first && count == null && !compensated) return@mapNotNull null
        val paused = dayPaused || habit.isPausedOn(day) || !habit.isScheduledOn(day) ||
            day in item.skippedDays || day in item.frozenDays
        val met = !paused && (compensated || habit.dayMet(day, count))
        val exceeded = !paused && !compensated && habit.goalType == GoalType.MAXIMUM && count != null && !met
        GlobalDayHabit(habit, count, met, exceeded, paused, item.tags[day].orEmpty(), item.eventTimes[day].orEmpty(), compensatedWith)
    }
    return GlobalDay(day, items, moods[day], dayPaused)
}

fun globalMonthSummary(days: List<GlobalDay>): GlobalMonthSummary {
    val logged = days.count { it.loggedCount > 0 }
    val perfect = days.count { it.activeCount > 0 && it.metCount == it.activeCount }
    val scores = days.mapNotNull { it.mood?.ordinal?.plus(1) }
    return GlobalMonthSummary(
        loggedDays = logged,
        perfectDays = perfect,
        moodCount = scores.size,
        averageMood = scores.takeIf { it.isNotEmpty() }?.average(),
    )
}
