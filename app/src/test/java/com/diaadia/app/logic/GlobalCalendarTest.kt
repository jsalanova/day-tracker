package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Mood
import com.diaadia.app.data.Vacation
import com.diaadia.app.data.Weekdays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalCalendarTest {
    private val day = monday(20000)

    @Test fun globalDayCombinesActiveHabitsRestDaysTagsAndMood() {
        val water = Habit(1, "Agua", "💧", 1, target = 2, createdAt = day)
        val coffee = Habit(2, "Café", "☕", 2, target = 1, goalType = GoalType.MAXIMUM, createdAt = day,
            weekdays = Weekdays().starting(day, 1)) // Solo lunes
        val futureHabit = Habit(3, "Leer", "📚", 3, target = 1, createdAt = day + 5)
        val entries = listOf(
            Entry(1, day, 2, listOf("Rutina")),
            Entry(2, day, 2, listOf("Trabajo")),
            Entry(1, day + 1, 2),
        )
        val stats = listOf(
            computeStats(water, entries, day + 5),
            computeStats(coffee, entries, day + 5),
            computeStats(futureHabit, entries, day + 5),
        )
        val moods = mapOf(day to Mood.GOOD, day + 1 to Mood.GREAT)

        val mondayInfo = globalDay(day, stats, moods, emptyList())
        assertEquals(2, mondayInfo.activeCount)
        assertEquals(1, mondayInfo.metCount)
        assertEquals(1, mondayInfo.exceededCount)
        assertEquals(Mood.GOOD, mondayInfo.mood)
        assertEquals(listOf("Rutina"), mondayInfo.habits.first { it.habit.id == 1L }.tags)

        val tuesdayInfo = globalDay(day + 1, stats, moods, emptyList())
        assertEquals(1, tuesdayInfo.activeCount)
        assertEquals(1, tuesdayInfo.metCount)
        assertTrue(tuesdayInfo.habits.first { it.habit.id == 2L }.paused)
        assertFalse(tuesdayInfo.habits.any { it.habit.id == 3L })

        val summary = globalMonthSummary(listOf(mondayInfo, tuesdayInfo))
        assertEquals(2, summary.loggedDays)
        assertEquals(1, summary.perfectDays)
        assertEquals(2, summary.moodCount)
        assertEquals(4.5, summary.averageMood!!, 0.001)
    }

    @Test fun vacationMarksDayAsPausedWithNoActiveHabits() {
        val water = Habit(1, "Agua", "💧", 1, target = 1, createdAt = day)
        val vacations = listOf(Vacation(day, day))
        val stats = listOf(computeStats(water, emptyList(), day, vacations))
        val info = globalDay(day, stats, emptyMap(), vacations)
        assertTrue(info.paused)
        assertEquals(0, info.activeCount)
    }
}
