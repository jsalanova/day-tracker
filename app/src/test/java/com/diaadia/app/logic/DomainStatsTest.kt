package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.ExerciseLog
import com.diaadia.app.data.ExercisePlan
import com.diaadia.app.data.Habit
import com.diaadia.app.data.LimitConverter
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.WorkoutPlan
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.parseScaled
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DomainStatsTest {
    @Test fun decimalScalingFormatsAndParsesWithoutPrecisionDrift() {
        assertEquals("5", formatScaled(5, 1))
        assertEquals("5,5", formatScaled(55, 10))
        assertEquals("5", formatScaled(50, 10))
        assertEquals("1,25", formatScaled(125, 100))
        assertEquals("1,5", formatScaled(150, 100))
        assertEquals(55, parseScaled("5,5", 10))
        assertEquals(55, parseScaled("5.5", 10))
        assertEquals(125, parseScaled("1,25", 100))
        assertNull(parseScaled("-2", 10))
        assertNull(parseScaled("", 10))
    }

    @Test fun workoutPlansAndLogsSerializeRoundTripCleanly() {
        val converter = LimitConverter()
        val plans = listOf(
            WorkoutPlan("Día A · Torso", listOf(ExercisePlan("Press banca", 4, 8, 625), ExercisePlan("Dominadas", 3, 10, 0))),
            WorkoutPlan("Día B · Pierna", listOf(ExercisePlan("Sentadilla", 4, 8, 800))),
        )
        val encoded = converter.encodeWorkoutPlans(plans)
        assertEquals(plans, converter.decodeWorkoutPlans(encoded))

        val logs = listOf(
            ExerciseLog("Press banca", 4, 8, 650, done = true),
            ExerciseLog("Dominadas", 3, 10, 0, done = false),
        )
        val encodedLogs = converter.encodeExerciseLogs(logs)
        assertEquals(logs, converter.decodeExerciseLogs(encodedLogs))
    }

    @Test fun projectProgressCalculatesCompletionRateAndEstimatedFinish() {
        val start = LocalDate.of(2026, 7, 1).toEpochDay()
        val habit = Habit(
            1, "Leer", "📖", 0, target = 1, unit = "capítulos",
            createdAt = start - 5,
            trackingMode = TrackingMode.READING,
            projectName = "Hábitos Atómicos",
            projectTarget = 20,
            projectStart = start,
        )
        // Entry before projectStart must NOT count toward this book
        val entries = listOf(
            Entry(1, start - 2, 10),
            Entry(1, start, 2),
            Entry(1, start + 1, 3),
            Entry(1, start + 2, 5),
        )
        val stats = computeStats(habit, entries, start + 3)
        val proj = stats.projectProgress(start + 3)!!
        assertEquals("Hábitos Atómicos", proj.name)
        assertEquals(10L, proj.completed)
        assertEquals(20L, proj.target)
        assertEquals(10L, proj.remaining)
        assertEquals(50, proj.percent)
        assertFalse(proj.finished)
        // 10 chapters across 4 days = 2.5/day -> 4 days left -> start + 7
        assertEquals(start + 7, proj.estimatedFinishDay)
    }

    @Test fun cardioSummaryComputesDistancePaceAndBestSession() {
        val start = LocalDate.of(2026, 7, 1).toEpochDay()
        val habit = Habit(
            1, "Correr", "🏃", 0, target = 50, unit = "km",
            createdAt = start, trackingMode = TrackingMode.CARDIO, decimalScale = 10, step = 5,
        )
        val entries = listOf(
            // 5.0 km in 25:00 (1500s) -> 300s/km = 5:00 min/km
            Entry(1, start, 50, durationSeconds = 1500),
            // 10.0 km in 55:00 (3300s) -> 330s/km = 5:30 min/km
            Entry(1, start + 2, 100, durationSeconds = 3300),
        )
        val summary = computeStats(habit, entries, start + 2).cardioSummary()
        assertEquals(2, summary.sessions)
        assertEquals(150L, summary.totalDistanceScaled) // 15.0 km
        assertEquals(75L, summary.averageDistanceScaled) // 7.5 km
        assertEquals(100, summary.bestDistanceScaled) // 10.0 km
        assertEquals(300, summary.bestPaceSecondsPerUnit) // 5:00 min/km
        assertEquals(320, summary.averagePaceSecondsPerUnit) // 4800s / 15km = 320s/km = 5:20 min/km
        assertEquals("5:20 min/km", formatPace(320, "km"))
        assertEquals("25 min", formatSessionDuration(1500))
    }

    @Test fun strengthSummaryTracksExerciseProgressionAndRotatesSuggestedPlan() {
        val start = LocalDate.of(2026, 7, 1).toEpochDay()
        val planA = WorkoutPlan("Día A · Torso", listOf(ExercisePlan("Press banca", 4, 8, 500)))
        val planB = WorkoutPlan("Día B · Pierna", listOf(ExercisePlan("Sentadilla", 4, 8, 600)))
        val habit = Habit(
            1, "Fuerza", "🏋️", 0, target = 1, unit = "sesión",
            createdAt = start, trackingMode = TrackingMode.STRENGTH, workoutPlans = listOf(planA, planB),
        )
        val entries = listOf(
            Entry(1, start, 1, workoutName = "Día A · Torso", workoutLogs = listOf(ExerciseLog("Press banca", 4, 8, 500, true))),
            Entry(1, start + 3, 1, workoutName = "Día B · Pierna", workoutLogs = listOf(ExerciseLog("Sentadilla", 4, 8, 600, true))),
            Entry(1, start + 6, 1, workoutName = "Día A · Torso", workoutLogs = listOf(ExerciseLog("Press banca", 4, 8, 550, true))),
        )
        val stats = computeStats(habit, entries, start + 6)
        val summary = stats.strengthSummary()
        assertEquals(3, summary.totalSessions)
        val bench = summary.progressions.first { it.name == "Press banca" }
        assertEquals(2, bench.sessions)
        assertEquals(500, bench.firstWeightTenths)
        assertEquals(550, bench.latestWeightTenths)
        assertEquals(50, bench.weightDeltaTenths) // +5.0 kg
        assertEquals(planB, stats.suggestedWorkoutPlan())

        // Prefilled logs remember latest bench weight (55.0 kg)
        val prefilled = stats.prefilledLogsFor(planA)
        assertEquals(550, prefilled.single().weightTenths)
    }

    @Test fun spendingAndMonthlyReportRespectDecimalScale() {
        val day = LocalDate.of(2026, 7, 10).toEpochDay()
        // 1.5 L (stored as 15 with scale=10) at 2.00 EUR/L -> 3.00 EUR
        val habit = Habit(
            1, "Refresco", "🥤", 0, target = 20, goalType = com.diaadia.app.data.GoalType.MAXIMUM,
            unit = "L", createdAt = day, decimalScale = 10, cents = 200, reference = 2,
        )
        val stats = computeStats(habit, listOf(Entry(1, day, 15)), day)
        val spend = stats.spending(day..day)!!
        assertEquals(java.math.BigDecimal("3.00"), spend.cost)
        assertEquals(java.math.BigDecimal("1.00"), spend.savings)

        val report = buildMonthlyReport(java.time.YearMonth.of(2026, 7), day, listOf(stats), emptyMap(), emptyList())
        assertEquals(10, report.rows.single().decimalScale)
        assertEquals(15L, report.rows.single().totalCount)
    }
}
