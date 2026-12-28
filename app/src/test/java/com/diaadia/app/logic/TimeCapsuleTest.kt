package com.diaadia.app.logic

import com.diaadia.app.data.CapsuleTrigger
import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.TimeCapsule
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeCapsuleTest {
    @Test fun dailyStreakDoesNotCountWeeksOrAnUnfinishedLimitDay() {
        val day = monday(20_000)
        val habit = Habit(1, "Lectura", "", 0, createdAt = day)
        val weekly = computeStats(habit.copy(goalType = GoalType.WEEKLY), listOf(Entry(1, day, 1)), day)
        val limit = computeStats(habit.copy(goalType = GoalType.MAXIMUM), listOf(Entry(1, day, 0)), day)
        assertEquals(0, listOf(weekly, limit).bestDailyStreak())
        assertEquals(1, listOf(computeStats(habit, listOf(Entry(1, day, 1)), day)).bestDailyStreak())
    }

    @Test fun evaluatesDateStreakAndCompletionTriggers() {
        val today = 20_000L
        val byDate = TimeCapsule(1, "Futuro", "Hola", today - 5, CapsuleTrigger.DATE, today + 3)
        assertEquals(CapsuleStatus.LOCKED, capsuleStatus(byDate, today, 0, 0))
        assertEquals("Faltan 3 días", capsuleRemainingText(byDate, today, 0, 0))
        assertEquals(CapsuleStatus.READY, capsuleStatus(byDate, today + 3, 0, 0))

        val byStreak = TimeCapsule(2, "Racha", "Bravo", today, CapsuleTrigger.STREAK, 14)
        assertEquals(CapsuleStatus.LOCKED, capsuleStatus(byStreak, today, 10, 50))
        assertEquals(CapsuleStatus.READY, capsuleStatus(byStreak, today, 14, 50))

        val byCompletions = TimeCapsule(3, "Constancia", "Genial", today, CapsuleTrigger.COMPLETIONS, 50)
        assertEquals(CapsuleStatus.LOCKED, capsuleStatus(byCompletions, today, 5, 49))
        assertEquals(CapsuleStatus.READY, capsuleStatus(byCompletions, today, 5, 50))

        val opened = byDate.copy(openedAt = today)
        assertEquals(CapsuleStatus.OPENED, capsuleStatus(opened, today, 0, 0))
    }
}
