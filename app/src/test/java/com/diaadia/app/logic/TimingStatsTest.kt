package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TimingStatsTest {
    @Test fun emptyEventsProducesZeroSummary() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val habit = Habit(1, "Café", "☕", 0, target = 2, goalType = GoalType.MAXIMUM, createdAt = today)
        val summary = computeStats(habit, emptyList(), today).timingSummary(today, 15 * 60)

        assertEquals(0, summary.totalEvents)
        assertNull(summary.lastEvent)
        assertNull(summary.minutesSinceLast)
        assertNull(summary.averageGapMinutes)
        assertNull(summary.peakBucket)
        assertEquals(5, summary.buckets.size)
        assertTrue(summary.buckets.all { it.count == 0 })
    }

    @Test fun computesSameDayAndOvernightGapsAndTimeSinceLast() {
        val day1 = LocalDate.of(2026, 6, 10).toEpochDay()
        val day2 = day1 + 1
        val habit = Habit(1, "Consumo", "🍷", 0, target = 3, goalType = GoalType.MAXIMUM, createdAt = day1)
        val entries = listOf(
            // Day 1: 18:00 (1080) and 21:00 (1260) -> same-day gap = 180 min
            Entry(1, day1, 2, eventTimes = listOf(18 * 60, 21 * 60)),
            // Day 2: 12:00 (720) -> overnight gap = 15h = 900 min; and 15:30 (930) -> same-day gap = 210 min
            Entry(1, day2, 2, eventTimes = listOf(12 * 60, 15 * 60 + 30)),
        )
        // Current time: Day 2 at 18:00 (1080) -> 150 min since last
        val summary = computeStats(habit, entries, day2).timingSummary(day2, 18 * 60)

        assertEquals(4, summary.totalEvents)
        assertEquals(TimedEvent(day2, 15 * 60 + 30), summary.lastEvent)
        assertEquals(150L, summary.minutesSinceLast)
        // Gaps: 180, 900, 210 -> mean = 430 min
        assertEquals(430L, summary.averageGapMinutes)
        // Same-day gaps: 180, 210 -> mean = 195 min
        assertEquals(195L, summary.sameDayAverageGapMinutes)
        assertEquals(900L, summary.longestGapMinutes)
        // First time of day: Day 1 = 18:00 (1080), Day 2 = 12:00 (720) -> mean = 15:00 (900)
        assertEquals(15 * 60, summary.averageFirstMinuteOfDay)
    }

    @Test fun tracksWeeklyImprovementInGapAndFirstIntakeDelay() {
        val today = LocalDate.of(2026, 6, 20).toEpochDay()
        val habit = Habit(1, "Reducción", "🌿", 0, target = 3, goalType = GoalType.MAXIMUM, createdAt = today - 13)
        val prevDay = today - 10 // in previous 7-day window (today-13..today-7)
        val recentDay = today - 2 // in recent 7-day window (today-6..today)
        val entries = listOf(
            // Previous week: started at 10:00, took again at 11:00 (60 min gap) and 12:00 (60 min gap)
            Entry(1, prevDay, 3, eventTimes = listOf(10 * 60, 11 * 60, 12 * 60)),
            // Recent week: started at 14:00 (+4h later!), took again at 17:00 (180 min gap)
            Entry(1, recentDay, 2, eventTimes = listOf(14 * 60, 17 * 60)),
        )
        val summary = computeStats(habit, entries, today).timingSummary(today, 20 * 60)

        assertEquals(60L, summary.previousAverageGapMinutes)
        assertTrue((summary.gapDeltaMinutes ?: 0L) > 0L)
        assertEquals(10 * 60, summary.previousFirstMinuteOfDay)
        assertEquals(14 * 60, summary.recentFirstMinuteOfDay)
        assertEquals(240, summary.firstTimeDeltaMinutes)
    }

    @Test fun distributesEventsAcrossDayPartBucketsAndFindsPeak() {
        val day = LocalDate.of(2026, 6, 10).toEpochDay()
        val habit = Habit(1, "Café", "☕", 0, target = 4, goalType = GoalType.MAXIMUM, createdAt = day)
        val entries = listOf(
            Entry(1, day, 4, eventTimes = listOf(9 * 60, 17 * 60, 18 * 60 + 30, 19 * 60)),
        )
        val summary = computeStats(habit, entries, day).timingSummary(day, 23 * 60)

        assertNotNull(summary.peakBucket)
        assertEquals("16–20", summary.peakBucket!!.shortLabel)
        assertEquals(3, summary.peakBucket!!.count)
        assertEquals(75, summary.peakBucket!!.percent)
    }

    @Test fun formatsMinutesAndDurationsCleanly() {
        assertEquals("09:05", formatMinuteOfDay(9 * 60 + 5))
        assertEquals("45 min", formatDurationMinutes(45))
        assertEquals("2 h", formatDurationMinutes(120))
        assertEquals("2 h 15 min", formatDurationMinutes(135))
        assertEquals("1 día", formatDurationMinutes(1440))
        assertEquals("2d 3h", formatDurationMinutes(2 * 1440 + 180))
        assertEquals("+30 min", formatSignedDuration(30))
        assertEquals("−1 h", formatSignedDuration(-60))
    }

    @Test fun csvExporterIncludesFormattedEventTimes() {
        val day = LocalDate.of(2026, 6, 10).toEpochDay()
        val habit = Habit(1, "Café", "☕", 0, target = 2, goalType = GoalType.MAXIMUM, createdAt = day, trackTimes = true)
        val entry = Entry(1, day, 2, eventTimes = listOf(8 * 60 + 15, 16 * 60 + 40))
        val out = ByteArrayOutputStream()
        CsvExporter.write(listOf(habit), listOf(entry), emptyList(), out)
        val csv = out.toString(Charsets.UTF_8.name())
        assertTrue(csv.contains(",horas"))
        assertTrue(csv.contains("08:15; 16:40"))
    }

    @Test fun timingInRangeFeedsComparisonWeeklyAndMonthlyReports() {
        val today = monday(LocalDate.of(2026, 6, 22).toEpochDay()) // Monday
        val prevWeekDay = today - 10 // previous week
        val lastWeekDay = today - 3 // last completed week
        val habit = Habit(1, "Café", "☕", 0, target = 3, goalType = GoalType.MAXIMUM, createdAt = today - 14, trackTimes = true)
        val entries = listOf(
            // Previous week: 10:00, 11:00 -> 60m gap, first 10:00
            Entry(1, prevWeekDay, 2, eventTimes = listOf(10 * 60, 11 * 60)),
            // Last week: 15:00, 18:00 -> 180m same-day gap (plus multi-day gap), first 15:00
            Entry(1, lastWeekDay, 2, eventTimes = listOf(15 * 60, 18 * 60)),
        )
        val stats = computeStats(habit, entries, today)

        val prevTiming = stats.timingInRange((today - 14)..(today - 8))
        val lastTiming = stats.timingInRange((today - 7)..(today - 1))
        assertEquals(2, prevTiming.events)
        assertEquals(60L, prevTiming.averageGapMinutes)
        assertEquals(10 * 60, prevTiming.averageFirstMinuteOfDay)
        assertEquals(2, lastTiming.events)
        assertEquals(180L, lastTiming.sameDayAverageGapMinutes)
        assertEquals(15 * 60, lastTiming.averageFirstMinuteOfDay)

        val weekly = weeklySummary(today, listOf(stats), emptyList())
        assertEquals(2, weekly.habits.single().timing.events)
        assertEquals(2, weekly.habits.single().previousTiming.events)
        assertTrue(weekly.highlight().contains("más entre tomas"))

        val monthly = buildMonthlyReport(java.time.YearMonth.of(2026, 6), today, listOf(stats), emptyMap(), emptyList())
        val row = monthly.rows.single()
        assertNotNull(row.timing)
        assertEquals(4, row.timing!!.events)

        val gDay = globalDay(lastWeekDay, listOf(stats), emptyMap(), emptyList())
        assertEquals(listOf(15 * 60, 18 * 60), gDay.habits.single().eventTimes)
    }
}
