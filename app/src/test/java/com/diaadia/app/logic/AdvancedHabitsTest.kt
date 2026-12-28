package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.Mood
import com.diaadia.app.data.TimeOfDay
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AdvancedHabitsTest {
    @Test fun monthlyGoalEvaluatesMonthProgressAndStreak() {
        val jan1 = LocalDate.of(2026, 1, 1).toEpochDay()
        val feb1 = LocalDate.of(2026, 2, 1).toEpochDay()
        val feb10 = LocalDate.of(2026, 2, 10).toEpochDay()
        val habit = Habit(1, "Correr", "🏃", 0, target = 3, goalType = GoalType.MONTHLY, createdAt = jan1)
        val entries = listOf(
            Entry(1, jan1, 1),
            Entry(1, jan1 + 4, 1),
            Entry(1, jan1 + 10, 1),
            Entry(1, feb1, 1),
            Entry(1, feb1 + 2, 1),
            Entry(1, feb1 + 5, 1),
        )
        val stats = computeStats(habit, entries, feb10)
        assertTrue(stats.progress.met)
        assertEquals(3, stats.progress.value)
        assertEquals(2, stats.currentStreak)
        assertEquals(2, stats.bestStreak)
        assertEquals(2, stats.successes)
    }

    @Test fun everyNDaysSchedulesAndPreservesStreakAcrossRestDays() {
        val start = LocalDate.of(2026, 3, 1).toEpochDay()
        val habit = Habit(1, "Gimnasio", "💪", 0, target = 1, everyNDays = 2, createdAt = start)
        assertTrue(habit.isScheduledOn(start))
        assertFalse(habit.isScheduledOn(start + 1))
        assertTrue(habit.isScheduledOn(start + 2))
        assertFalse(habit.isScheduledOn(start + 3))
        assertTrue(habit.isScheduledOn(start + 4))

        val entries = listOf(Entry(1, start, 1), Entry(1, start + 2, 1), Entry(1, start + 4, 1))
        val stats = computeStats(habit, entries, start + 4)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.successes)
        assertEquals(3, stats.assessed)
    }

    @Test fun skipDayAndFrozenShieldPreserveStreakWithoutInflatingWins() {
        val start = LocalDate.of(2026, 4, 1).toEpochDay()
        val habit = Habit(1, "Leer", "📖", 0, target = 1, createdAt = start)
        val entries = listOf(
            Entry(1, start, 1),
            Entry(1, start + 1, 0, skipped = true, note = "Viaje"),
            Entry(1, start + 2, 1),
            Entry(1, start + 3, 0, frozen = true),
            Entry(1, start + 4, 1),
        )
        val stats = computeStats(habit, entries, start + 4)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.successes)
        assertEquals(3, stats.assessed)
        assertTrue(start + 1 in stats.skippedDays)
        assertTrue(start + 3 in stats.frozenDays)
        assertEquals("Viaje", stats.notes[start + 1])
    }

    @Test fun individualHabitPauseProtectsStreak() {
        val start = LocalDate.of(2026, 4, 1).toEpochDay()
        val habit = Habit(
            1, "Correr", "🏃", 0, target = 1, createdAt = start,
            pausedFrom = start + 2, pausedUntil = start + 4,
        )
        val entries = listOf(
            Entry(1, start, 1),
            Entry(1, start + 1, 1),
            Entry(1, start + 5, 1),
        )
        val stats = computeStats(habit, entries, start + 5)
        assertTrue(habit.isPausedOn(start + 3))
        assertFalse(habit.isPausedOn(start + 5))
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.assessed)
    }

    @Test fun streakShieldsEarnAndCapCorrectly() {
        val start = LocalDate.of(2026, 1, 1).toEpochDay()
        val habit = Habit(1, "Agua", "💧", 0, target = 1, createdAt = start)
        val wins14 = (0L until 14L).map { Entry(1, start + it, 1) }
        val stats14 = computeStats(habit, wins14, start + 13)
        assertEquals(2, listOf(stats14).availableStreakShields())

        // Spending 1 shield leaves 1 available
        val withFreeze = wins14 + Entry(1, start + 14, 0, frozen = true)
        val statsFrozen = computeStats(habit, withFreeze, start + 14)
        assertEquals(1, listOf(statsFrozen).availableStreakShields())

        // Caps at MAX_STORED_SHIELDS (5)
        val wins60 = (0L until 60L).map { Entry(1, start + it, 1) }
        val stats60 = computeStats(habit, wins60, start + 59)
        assertEquals(MAX_STORED_SHIELDS, listOf(stats60).availableStreakShields())
    }

    @Test fun challengeStatusTracksCompletionAndRemaining() {
        val start = LocalDate.of(2026, 5, 1).toEpochDay()
        val habit = Habit(1, "Meditar", "🧘", 0, target = 1, createdAt = start, challengeDays = 7, challengeStart = start)
        val entries = (0L until 4L).map { Entry(1, start + it, 1) }
        val mid = computeStats(habit, entries, start + 3).challengeStatus(start + 3)!!
        assertEquals(4, mid.completedDays)
        assertEquals(7, mid.targetDays)
        assertEquals(4, mid.remainingDays)
        assertFalse(mid.won)

        val full = (0L until 7L).map { Entry(1, start + it, 1) }
        val won = computeStats(habit, full, start + 6).challengeStatus(start + 6)!!
        assertTrue(won.won)
        assertTrue(won.finished)
    }

    @Test fun csvExporterWritesBomEscapesCommasAndQuotes() {
        val day = LocalDate.of(2026, 5, 10).toEpochDay()
        val habit = Habit(1, "Leer, \"clásicos\"", "📖", 0, target = 20, unit = "págs", timeOfDay = TimeOfDay.EVENING, createdAt = day)
        val entry = Entry(1, day, 25, tags = listOf("Casa", "Calma"), note = "Capítulo 3, muy bueno")
        val journal = JournalEntry(day, Mood.GREAT, "Gran día\nsin prisas")

        val out = ByteArrayOutputStream()
        CsvExporter.write(listOf(habit), listOf(entry), listOf(journal), out)
        val csv = out.toString(Charsets.UTF_8.name())

        assertTrue(csv.startsWith("\uFEFFtipo,fecha,habito"))
        assertTrue(csv.contains("\"Leer, \"\"clásicos\"\"\""))
        assertTrue(csv.contains("\"Capítulo 3, muy bueno\""))
        assertTrue(csv.contains("diario,2026-05-10"))
        assertTrue(csv.contains("Gran día sin prisas"))
        assertTrue(csv.contains("GREAT"))
    }
}
