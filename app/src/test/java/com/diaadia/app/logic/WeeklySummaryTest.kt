package com.diaadia.app.logic

import com.diaadia.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklySummaryTest {
    private val start = monday(20000)
    private val today = start + 10
    private val habit = Habit(1, "Leer", "", 0, createdAt = start - 7)

    @Test fun usesClosedWeekForDailyAndWeeklyGoalsAndCountsEachDateOnce() {
        val entries = listOf(Entry(1, start, 1), Entry(1, start + 6, 1), Entry(1, start + 7, 1))
        val stats = listOf(computeStats(habit, entries, today),
            computeStats(habit.copy(goalType = GoalType.WEEKLY, target = 2), entries, today),
            computeStats(habit.copy(createdAt = today), emptyList(), today))
        val summary = weeklySummary(today, stats, listOf(MoodRecord(start - 1, Mood.GOOD),
            MoodRecord(start, Mood.LOW), MoodRecord(start + 7, Mood.GREAT)))
        assertEquals(2, summary.recordedDays)
        assertEquals(listOf(PeriodScore(2, 7), PeriodScore(1, 1)), summary.habits.map { it.scores.recent })
        assertEquals(MoodSample(1, 2.0), summary.mood)
        assertEquals(MoodSample(1, 4.0), summary.previousMood)
        assertTrue(summary.highlight().contains("Leer"))
    }

    @Test fun mondayIncludesYesterdayButDoesNotInventMissingLimitRecords() {
        val limit = habit.copy(goalType = GoalType.MAXIMUM, target = 0)
        val stats = computeStats(limit, listOf(Entry(1, start + 6, 0)), start + 7)
        val summary = weeklySummary(start + 7, listOf(stats), emptyList())
        assertEquals(PeriodScore(1, 1), summary.habits.single().scores.recent)
        assertEquals(MoodSample(0, null), summary.mood)
    }
}
