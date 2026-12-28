package com.diaadia.app.logic

import com.diaadia.app.data.*
import java.time.DayOfWeek
import org.junit.Assert.*
import org.junit.Test

class InsightsTest {
    private val start = monday(20000)
    private val habit = Habit(1, "Leer", "", 0, createdAt = start)

    @Test fun plansChangeAfterWholeWeeksAndStopAtTheFinalGoal() {
        val growing = habit.copy(limits = listOf(DatedLimit(start, 2, 3, 7)))
        assertTrue(growing.dayMet(start + 6, 2))
        assertFalse(growing.dayMet(start + 7, 2))
        assertEquals(7, growing.targetOn(start + 21))
        val reducing = habit.copy(goalType = GoalType.MAXIMUM,
            limits = listOf(DatedLimit(start, 5, 3, 0), DatedLimit(start + 16, 4)))
        assertFalse(reducing.dayMet(start + 7, 3))
        assertEquals(0, reducing.targetOn(start + 14))
        assertEquals(4, reducing.targetOn(start + 16))
    }

    @Test fun restDaysPreserveHistoryStreakAndGardenWithoutReminders() {
        val scheduled = habit.copy(weekdays = Weekdays().starting(start + 1, 4))
        val entries = listOf(Entry(1, start, 1), Entry(1, start + 2, 1))
        val stats = computeStats(scheduled, entries, start + 7)
        assertEquals(2, stats.currentStreak)
        assertEquals(listOf(true, true), stats.closedResults)
        assertEquals(PeriodScore(2, 2), stats.comparePeriods(start + 7, false).recent)
        assertFalse(hasPendingHabits(start + 7, listOf(scheduled), entries, emptyList()))
        assertTrue(hasPendingHabits(start + 9, listOf(scheduled), entries, emptyList()))
    }

    @Test fun changingScheduleMidweekDoesNotPenalizeAnImpossibleWeek() {
        val weekly = habit.copy(goalType = GoalType.WEEKLY, target = 2,
            weekdays = Weekdays().starting(start, 96).starting(start + 4, 3))
        val stats = computeStats(weekly, emptyList(), start + 7)
        assertEquals(0, stats.assessed)
        assertNull(stats.comparePeriods(start + 7, false).recent.percent)
    }

    @Test fun spendingCountsExplicitZeroButNotMissingOrPausedDays() {
        val priced = habit.copy(goalType = GoalType.MAXIMUM, cents = 125, reference = 2)
        val stats = computeStats(priced, listOf(Entry(1, start, 0), Entry(1, start + 2, 3),
            Entry(1, start + 3, 8)), start + 4, listOf(Vacation(start + 3, start + 3)))
        assertEquals(Spending(2, "3.75".toBigDecimal(), "1.25".toBigDecimal()), stats.spending(start..start + 3))
        assertNull(stats.spending(start + 1..start + 1))
        assertEquals("-1.25".toBigDecimal(), stats.spending(start + 2..start + 2)?.savings)
    }

    @Test fun patternsRequireFiveSamplesOnEachSideWithinNinetyClosedDays() {
        val limited = habit.copy(goalType = GoalType.MAXIMUM)
        val days = (0..4).flatMap { listOf(Entry(1, start + it * 7, 0), Entry(1, start + it * 7 + 1, 3)) }
        assertNull(computeStats(limited, days, start + 29).weekdayPattern())
        val pattern = computeStats(limited, days, start + 90).weekdayPattern()
        assertEquals(DayOfWeek.MONDAY, pattern?.weekday)
        assertEquals(0, pattern?.others?.percent)
        assertNull(computeStats(limited, days, start + 91).weekdayPattern())
    }

    @Test fun contextTagsNormalizeDeduplicateAndSummarizeByFrequency() {
        assertEquals(listOf("En casa", "Con amigos"), normalizeTags(listOf("  En   casa ", "en casa", "", "Con\namigos")))
        val limited = habit.copy(goalType = GoalType.MAXIMUM, target = 2)
        val entries = listOf(
            Entry(1, start, 1, listOf("Social", "En casa")),
            Entry(1, start + 1, 3, listOf("social")),
            Entry(1, start + 2, 0, listOf("En casa")),
            Entry(1, start + 3, 4, listOf("Social")),
        )
        val stats = computeStats(limited, entries, start + 3, listOf(Vacation(start + 3, start + 3)))
        val summary = stats.contextSummary(start..start + 3)
        assertEquals(listOf("En casa", "Social"), summary.map { it.tag })
        assertEquals(TagInsight("En casa", 2, 2, 0.5), summary[0])
        assertEquals(TagInsight("Social", 2, 1, 2.0), summary[1])
        val suggestions = entries.knownTags()
        assertEquals("Social", suggestions.first())
        assertTrue("Rutina" in suggestions)
    }
}
