package com.diaadia.app.logic

import com.diaadia.app.data.MoodRecord
import com.diaadia.app.data.paused
import java.time.LocalDate

data class MoodPeriod(val start: LocalDate, val count: Int, val average: Double?)

data class MoodSample(val count: Int, val average: Double?)
fun List<MoodRecord>.moodSample() = MoodSample(size,
    takeIf { it.isNotEmpty() }?.map { it.mood.ordinal + 1 }?.average())
data class HabitMood(val met: MoodSample, val below: MoodSample, val unlogged: MoodSample)

fun HabitStats.compareMood(records: List<MoodRecord>, start: Long, today: Long): HabitMood {
    val habit = progress.habit
    val first = minOf(habit.createdAt, counts.keys.minOrNull() ?: habit.createdAt)
    val eligible = records.filter { it.day in maxOf(start, first) until today && !vacations.paused(it.day) && habit.weekdays.includes(it.day) }
    val (logged, unlogged) = eligible.partition { it.day in counts }
    val (met, below) = logged.partition { habit.dayMet(it.day, counts[it.day]) }
    return HabitMood(met.moodSample(), below.moodSample(), unlogged.moodSample())
}

fun moodPeriods(records: List<MoodRecord>, today: Long, days: Int, annual: Boolean): List<MoodPeriod> {
    val end = LocalDate.ofEpochDay(today)
    fun bucket(date: LocalDate) = if (annual) date.withDayOfMonth(1) else date
    val groups = records.filter { it.day <= today }.groupBy { bucket(LocalDate.ofEpochDay(it.day)) }
    return ((if (annual) 12 else days) - 1 downTo 0).map { offset ->
        val start = if (annual) bucket(end).minusMonths(offset.toLong()) else end.minusDays(offset.toLong())
        val values = groups[start].orEmpty().map { it.mood.ordinal + 1 }
        MoodPeriod(start, values.size, values.takeIf { it.isNotEmpty() }?.average())
    }
}
