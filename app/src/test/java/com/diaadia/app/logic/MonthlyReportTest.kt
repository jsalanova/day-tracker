package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Mood
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthlyReportTest {
    @Test fun aggregatesHabitProgressEconomicsAndMoodsForMonth() {
        val month = YearMonth.of(2026, 12)
        val d1 = LocalDate.of(2026, 12, 1).toEpochDay()
        val d2 = LocalDate.of(2026, 12, 2).toEpochDay()
        val d3 = LocalDate.of(2026, 12, 3).toEpochDay()
        val water = Habit(1, "Agua", "💧", 0xFF3F7CAC, target = 8, createdAt = d1, unit = "vasos")
        val drink = Habit(2, "Bebida", "🍺", 0xFFC94F6D, target = 1, goalType = GoalType.MAXIMUM,
            createdAt = d1, cents = 300, reference = 2)
        val entries = listOf(
            Entry(1, d1, 8),
            Entry(1, d2, 4),
            Entry(1, d3, 8),
            Entry(2, d1, 0),
            Entry(2, d2, 2),
        )
        val stats = listOf(
            computeStats(water, entries.filter { it.habitId == 1L }, d3),
            computeStats(drink, entries.filter { it.habitId == 2L }, d3),
        )
        val moods = mapOf(d1 to Mood.GOOD, d2 to Mood.NEUTRAL, d3 to Mood.GOOD)

        val report = buildMonthlyReport(month, d3, stats, moods, emptyList())
        assertEquals(month, report.month)
        assertEquals(2, report.rows.size)
        assertEquals(PeriodScore(2, 3), report.rows[0].score)
        assertEquals(67, report.rows[0].score.percent)
        assertEquals(20L, report.rows[0].totalCount)
        assertEquals(PeriodScore(1, 2), report.rows[1].score)
        assertEquals("6.00", report.totalSpent.toPlainString())
        assertEquals("6.00", report.totalSaved?.toPlainString())
        assertEquals(2, report.moodCounts[Mood.GOOD])
        assertEquals(1, report.moodCounts[Mood.NEUTRAL])
        assertEquals(60, report.overallPercent)
    }

    @Test fun weeklyReportCountsWeeksEndingInMonthAndExcludesLaterHabits() {
        val month = YearMonth.of(2026, 12)
        val first = month.atDay(1).toEpochDay()
        val today = first + 35
        val habit = Habit(1, "Leer", "", 0, 2, GoalType.WEEKLY, first - 1, cents = Long.MAX_VALUE)
        val entries = listOf(Entry(1, first - 1, 1), Entry(1, first, 2), Entry(1, first + 7, 1))
        val stats = listOf(computeStats(habit, entries, today), computeStats(habit.copy(id = 2, createdAt = today), emptyList(), today))
        val report = buildMonthlyReport(month, today, stats, emptyMap(), emptyList())
        assertEquals(PeriodScore(1, 4), report.rows.single().score)
        assertEquals("276701161105643274.21", report.totalSpent.toPlainString())
        assertEquals(null, report.totalSaved)
    }

    @Test fun futureMonthProducesEmptyReport() {
        val today = LocalDate.of(2026, 12, 18).toEpochDay()
        val report = buildMonthlyReport(YearMonth.of(2027, 1), today, emptyList(), emptyMap(), emptyList())
        assertEquals(0, report.totalActiveDays)
        assertEquals(null, report.overallPercent)
        assertEquals(emptyList<HabitMonthlyRow>(), report.rows)
    }
}
