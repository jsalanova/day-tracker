package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.Mood
import com.diaadia.app.data.TrackingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompensationAndLifeLogTest {

    private val today = 20_500L

    private fun runningHabit() = Habit(
        id = 1L,
        name = "Salir a correr",
        emoji = "🏃",
        color = 0xFF2E7D6B,
        target = 50, // 5.0 km with scale=10
        goalType = GoalType.MINIMUM,
        createdAt = today - 10,
        unit = "km",
        trackingMode = TrackingMode.CARDIO,
        decimalScale = 10,
    )

    @Test
    fun compensationPreservesStreakWithoutPollutingCardioMetrics() {
        val habit = runningHabit()
        val entries = listOf(
            Entry(habitId = 1L, day = today - 2, count = 50, durationSeconds = 1500),
            Entry(habitId = 1L, day = today - 1, count = 0, compensatedWith = "Pádel"),
            Entry(habitId = 1L, day = today, count = 60, durationSeconds = 1800),
        )

        val stats = computeStats(habit, entries, today)

        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.bestStreak)
        assertEquals(3, stats.successes)
        assertEquals(mapOf(today - 1 to "Pádel"), stats.compensatedDays)
        // Compensated day MUST NOT appear in numeric counts or cardio durations!
        assertFalse((today - 1) in stats.counts)
        assertEquals(setOf(today - 2, today), stats.counts.keys)
        assertEquals(110, stats.counts.values.sum())
    }

    @Test
    fun compensationTodayMarksProgressMetAndDoneToday() {
        val habit = runningHabit()
        val entries = listOf(
            Entry(habitId = 1L, day = today - 1, count = 50, durationSeconds = 1500),
            Entry(habitId = 1L, day = today, count = 0, compensatedWith = "Caminata"),
        )

        val stats = computeStats(habit, entries, today)

        assertTrue(stats.progress.compensated)
        assertEquals("Caminata", stats.progress.compensatedWith)
        assertTrue(stats.progress.met)
        assertTrue(stats.progress.doneToday)
        assertFalse(stats.progress.needsReminder)
        assertNull(stats.progress.todayCount)
        assertEquals(2, stats.currentStreak)
    }

    @Test
    fun weeklyHabitCountsCompensatedDayTowardsWeeklyTarget() {
        val mondayDay = monday(today)
        val habit = Habit(
            id = 2L,
            name = "Gimnasio",
            emoji = "🏋️",
            color = 0xFFC94F6D,
            target = 3,
            goalType = GoalType.WEEKLY,
            createdAt = mondayDay,
        )
        val entries = listOf(
            Entry(habitId = 2L, day = mondayDay, count = 1),
            Entry(habitId = 2L, day = mondayDay + 1, count = 0, compensatedWith = "Pádel"),
            Entry(habitId = 2L, day = mondayDay + 2, count = 1),
        )

        val stats = computeStats(habit, entries, mondayDay + 2)

        assertEquals(3, stats.progress.value)
        assertTrue(stats.progress.met)
        assertEquals(1, stats.currentStreak)
    }

    @Test
    fun lifeLogStatsAggregatesPeopleAndActivitiesAccentInsensitively() {
        val entries = listOf(
            JournalEntry(
                day = today - 10,
                mood = Mood.GOOD,
                note = "Buen partido",
                people = listOf("sebas", "Laura"),
                activities = listOf("padel"),
            ),
            JournalEntry(
                day = today - 2,
                mood = Mood.GREAT,
                note = "Café y charla",
                people = listOf("Sebas"),
                activities = listOf("Pádel", "Cine"),
            ),
            JournalEntry(
                day = today - 40,
                mood = Mood.NEUTRAL,
                note = "Hace más de 30 días",
                people = listOf("Sebas", "Carlos"),
                activities = listOf("Playa"),
            ),
        )

        val summary30 = computeLifeLogStats(entries, today, periodDays = 30)

        // Period 30 days should see Sebas twice, Laura once, NOT Carlos
        assertEquals(2, summary30.people.size)
        val sebas = summary30.people.first()
        assertEquals("Sebas", sebas.label)
        assertEquals(2, sebas.count)
        assertEquals(2, sebas.daysAgo)
        // GOOD (4) and GREAT (5) -> average 4.5
        assertEquals(4.5, sebas.averageMood!!, 0.01)

        // Activities in 30 days: Pádel (2, unified with "padel") and Cine (1)
        assertEquals(2, summary30.activities.size)
        val padel = summary30.activities.first()
        assertEquals("Pádel", padel.label)
        assertEquals(2, padel.count)

        // Autocomplete knownPeople/knownActivities include ALL history (including Carlos and Playa)
        assertTrue(summary30.knownPeople.any { it == "Carlos" })
        assertTrue(summary30.knownActivities.any { it == "Playa" })
    }

    @Test
    fun splitLifeInputsHandlesCommasAndBlankValues() {
        assertEquals(
            listOf("Sebas", "Laura", "Ana María"),
            splitLifeInputs(" Sebas , Laura, , Ana   María ; "),
        )
        assertEquals("padel", normalizeLifeKey("Pádel"))
        assertEquals("sebas", normalizeLifeKey("  Sébas "))
    }

    @Test
    fun avatarSceneryLabelsContainNoLotrOrGratisStrings() {
        val forbidden = listOf("comarca", "rivendel", "gondor", "lothl", "tierra media", "mallorn", "numenor", "gratis")
        val allTexts = AvatarCatalog.groundStyles.flatMap { listOf(it.label, it.description) } +
            AvatarCatalog.backdropStyles.flatMap { listOf(it.label, it.description) }
        for (text in allTexts) {
            val lower = text.lowercase()
            for (word in forbidden) {
                assertFalse("Unexpected '$word' in '$text'", lower.contains(word))
            }
        }
    }
}
