package com.diaadia.app.logic

import com.diaadia.app.data.Mood
import com.diaadia.app.data.MoodRecord
import com.diaadia.app.data.DatedLimit
import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodStatsTest {
    private val today = LocalDate.of(2024, 3, 1).toEpochDay()

    @Test fun comparisonSeparatesMissingAndConfirmedZeroAndUsesDatedLimits() {
        val habit = Habit(1, "Prueba", "", 0, target = 2, goalType = GoalType.MAXIMUM,
            createdAt = today - 4, limits = listOf(DatedLimit(today - 3, 1)))
        val stats = computeStats(habit, listOf(Entry(1, today - 4, 2), Entry(1, today - 3, 2),
            Entry(1, today - 2, 0)), today)
        val records = Mood.entries.mapIndexed { i, mood -> MoodRecord(today - 4 + i, mood) } +
            MoodRecord(today - 5, Mood.GREAT)
        assertEquals(HabitMood(MoodSample(2, 2.0), MoodSample(1, 2.0), MoodSample(1, 4.0)),
            stats.compareMood(records, today - 7, today))
    }

    @Test fun weeklyComparisonUsesActivityOnTheSameDayNotWeeklySuccess() {
        val habit = Habit(1, "Prueba", "", 0, target = 3, goalType = GoalType.WEEKLY, createdAt = today - 20)
        val stats = computeStats(habit, listOf(Entry(1, today - 1, 1)), today)
        val records = listOf(MoodRecord(today - 1, Mood.GOOD), MoodRecord(today - 8, Mood.LOW))
        assertEquals(HabitMood(MoodSample(1, 4.0), MoodSample(0, null), MoodSample(0, null)),
            stats.compareMood(records, today - 6, today))
    }

    @Test fun dailyWindowIncludesTodayAndPreservesGaps() {
        val records = listOf(MoodRecord(today - 7, Mood.LOW), MoodRecord(today - 6, Mood.VERY_LOW),
            MoodRecord(today, Mood.GREAT))
        assertEquals(listOf(1.0, null, null, null, null, null, 5.0),
            moodPeriods(records, today, 7, false).map { it.average })
    }

    @Test fun monthlyAveragesOnlyIncludeRecordedDaysThroughToday() {
        val records = listOf(MoodRecord(today - 1, Mood.GREAT), MoodRecord(today - 2, Mood.LOW),
            MoodRecord(today + 1, Mood.GOOD))
        val months = moodPeriods(records, today, 30, true)
        assertEquals(LocalDate.of(2023, 4, 1), months.first().start)
        assertEquals(MoodPeriod(LocalDate.of(2024, 2, 1), 2, 3.5), months[10])
        assertEquals(null, months.last().average)
    }
}
