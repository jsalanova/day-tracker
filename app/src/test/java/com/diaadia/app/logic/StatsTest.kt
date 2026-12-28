package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.DatedLimit
import com.diaadia.app.data.LimitConverter
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Vacation
import org.junit.Assert.*
import org.junit.Test

class StatsTest {
    private val start = monday(20000)
    private val habit = Habit(1, "Prueba", "", 0, target = 2, createdAt = start)
    private fun entry(offset: Int, count: Int) = Entry(1, start + offset, count)

    @Test fun customPeriodsCompareRatesAndExcludeToday() {
        val stats = computeStats(habit, listOf(0, 4, 5, 6).map { entry(it, 2) }, start + 6)
        val periods = Periods(start..start + 3, start + 4..start + 6)
        assertEquals(75, stats.comparePeriods(periods).points)
        assertEquals(-75, stats.comparePeriods(Periods(periods.recent, periods.previous)).points)
        assertNull(stats.comparePeriods(Periods(start - 2 until start, periods.recent)).points)
    }

    @Test fun customWeeklyPeriodsExcludePartialWeeks() {
        val stats = computeStats(habit.copy(goalType = GoalType.WEEKLY),
            listOf(0, 1, 7, 8, 14, 15).map { entry(it, 1) }, start + 21)
        val result = stats.comparePeriods(Periods(start..start + 5, start + 6..start + 18))
        assertEquals(PeriodScore(0, 0), result.previous)
        assertEquals(PeriodScore(1, 1), result.recent)
    }

    @Test fun filtersRespectWeeklyActivityAndExceededLimits() {
        val weekly = habit.copy(goalType = GoalType.WEEKLY, groupName = "Salud")
        val limit = habit.copy(goalType = GoalType.MAXIMUM, id = 2)
        assertTrue(HabitFilter.DONE.matches(weekly.progress(mapOf(start to 1), start)))
        assertTrue(HabitFilter.PENDING.matches(limit.progress(emptyMap(), start)))
        assertTrue(HabitFilter.OVER.matches(limit.progress(mapOf(start to 3), start)))
        val habits = listOf(weekly, limit)
        assertEquals(listOf(weekly), habits.inGroup(habits.canonicalGroup("  SALUD ")))
        assertEquals(listOf(limit), habits.inGroup(""))
    }

    @Test fun vacationFreezesDailyStreakGardenAndComparisons() {
        val pause = listOf(Vacation(start + 1, start + 5))
        val stats = computeStats(habit, listOf(entry(0, 2), entry(1, 2), entry(6, 2)), start + 7, pause)
        assertEquals(2, stats.currentStreak)
        assertEquals(2, stats.assessed)
        assertEquals(Plant(2), stats.plant())
        assertEquals(PeriodScore(2, 2), stats.comparePeriods(start + 7, false).recent)
    }

    @Test fun partialVacationWeekIsNotAPenalty() {
        val weekly = habit.copy(goalType = GoalType.WEEKLY)
        val stats = computeStats(weekly, listOf(0, 1, 8, 14, 15).map { entry(it, 1) },
            start + 21, listOf(Vacation(start + 9, start + 10)))
        assertEquals(2, stats.currentStreak)
        assertEquals(2, stats.assessed)
        assertEquals(Plant(2), stats.plant())
    }

    @Test fun vacationSkipsLimitDaysWithoutBreakingZeroStreak() {
        val limit = habit.copy(goalType = GoalType.MAXIMUM)
        val stats = computeStats(limit, listOf(entry(0, 0), entry(1, 8), entry(4, 0)), start + 4,
            listOf(Vacation(start + 1, start + 3)))
        assertEquals(2, stats.zeroStreak())
        assertEquals(2, stats.currentStreak)
        assertEquals(0, stats.reduction().overDays)
    }

    @Test fun noBrokenHeartForMissingOrPendingRecords() {
        val today = start + 2
        assertEquals(DayMark.NEUTRAL, habit.dayMark(start, null, today))
        assertEquals(DayMark.NEUTRAL, habit.dayMark(today, 1, today))
        assertEquals(DayMark.MISSED, habit.dayMark(start, 1, today))
        assertEquals(DayMark.MET, habit.dayMark(start, 2, today))
        val limit = habit.copy(goalType = GoalType.MAXIMUM, limits = listOf(DatedLimit(start + 1, 0)))
        assertEquals(DayMark.MET, limit.dayMark(start, 1, today))
        assertEquals(DayMark.MISSED, limit.dayMark(start + 1, 1, today))
        assertEquals(DayMark.MET, limit.dayMark(start + 1, 0, today))
    }

    @Test fun limitChangesIncludeEffectiveDateAndPreserveEarlierDays() {
        val limits = listOf(DatedLimit(start + 2, 1), DatedLimit(start + 4, 0))
        val converter = LimitConverter()
        val limit = habit.copy(goalType = GoalType.MAXIMUM, limits = converter.decode(converter.encode(limits)))
        val entries = listOf(entry(1, 2), entry(2, 2), entry(3, 0), entry(4, 0))
        val stats = computeStats(limit, entries, start + 4)
        assertEquals(75, stats.percent)
        assertEquals(LimitState.AT_LIMIT, limit.limitState(start + 1, 2))
        assertEquals(LimitState.OVER, limit.limitState(start + 2, 2))
        assertEquals(LimitState.ZERO, limit.limitState(start + 4, 0))
        assertEquals(0, stats.progress.target)
        assertEquals(2, stats.zeroStreak())
        assertEquals(Reduction(4, 4, 2, 1, 1), stats.reduction())
        assertEquals(PeriodScore(3, 4), computeStats(limit, entries, start + 5).comparePeriods(start + 5, false).recent)
    }

    @Test fun reductionIgnoresMissingDaysAndDoesNotOffsetExcessWithZeros() {
        val limit = habit.copy(goalType = GoalType.MAXIMUM, limits = listOf(DatedLimit(start + 7, 0)))
        val stats = computeStats(limit, listOf(entry(0, 0), entry(2, 5), entry(5, 1)), start + 6)
        assertEquals(2, stats.progress.target)
        assertEquals(2.5, stats.reduction(start..start + 3).average)
        assertEquals(3L, stats.reduction().excess)
        assertNull(stats.reduction(start + 3..start + 4).average)
        assertEquals(LimitState.MISSING, limit.limitState(start + 6, null))
    }

    @Test fun compareClosedDaysExcludesTodayAndDoesNotAssumeMissingZeros() {
        val entries = listOf(entry(0, 0), entry(7, 1), entry(8, 0), entry(14, 0))
        val stats = computeStats(habit.copy(goalType = GoalType.MAXIMUM, target = 0), entries, start + 14)
        val comparison = stats.comparePeriods(start + 14, false)
        assertEquals(PeriodScore(1, 2), comparison.recent)
        assertEquals(PeriodScore(1, 1), comparison.previous)
    }

    @Test fun monthlyComparisonExcludesDaysBeforeTracking() {
        val stats = computeStats(habit, listOf(entry(0, 2), entry(31, 2)), start + 32)
        val comparison = stats.comparePeriods(start + 32, true)
        assertEquals(PeriodScore(1, 30), comparison.recent)
        assertEquals(PeriodScore(1, 2), comparison.previous)
    }

    @Test fun compareWholeWeeksIgnoresCurrentWeekAndShortFirstWeek() {
        val weekly = habit.copy(goalType = GoalType.WEEKLY, createdAt = start + 3)
        val stats = computeStats(weekly, listOf(entry(7, 2), entry(13, 1), entry(14, 1), entry(15, 1)), start + 16)
        val comparison = stats.comparePeriods(start + 16, false)
        assertEquals(PeriodScore(1, 1), comparison.recent)
        assertNull(comparison.previous.percent)
    }

    @Test fun openMinimumDoesNotBreakStreakOrReduceRate() {
        val stats = computeStats(habit, listOf(entry(0, 2), entry(1, 1)), start + 1)
        assertEquals(100, stats.percent)
        assertEquals(1, stats.currentStreak)
        assertTrue(stats.progress.needsReminder)
    }

    @Test fun missingAndConfirmedZeroAreDifferent() {
        val limit = habit.copy(goalType = GoalType.MAXIMUM, target = 0)
        val empty = computeStats(limit, emptyList(), start + 3)
        assertNull(empty.percent)
        assertTrue(empty.progress.canConfirm)
        val confirmed = computeStats(limit, listOf(entry(3, 0)), start + 3)
        assertEquals(100, confirmed.percent)
        assertTrue(confirmed.progress.met)
        val over = computeStats(limit, listOf(entry(3, 0), entry(4, 1)), start + 4)
        assertEquals(50, over.percent)
        assertEquals(0, over.currentStreak)
        assertFalse(over.progress.needsReminder)
    }

    @Test fun weeklyCountsUniqueDaysAndResetsOnMonday() {
        val weekly = habit.copy(goalType = GoalType.WEEKLY)
        val entries = listOf(entry(0, 4), entry(6, 1), entry(7, 3))
        val stats = computeStats(weekly, entries, start + 7)
        assertEquals(1, stats.progress.value)
        assertFalse(stats.progress.met)
        assertFalse(stats.progress.needsReminder)
        assertEquals(1, stats.currentStreak)
        assertEquals(100, stats.percent)
        val next = computeStats(weekly, entries, start + 14)
        assertEquals(50, next.percent)
        assertEquals(0, next.currentStreak)
        assertTrue(next.progress.needsReminder)
    }
}
