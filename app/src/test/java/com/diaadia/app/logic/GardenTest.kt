package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GardenTest {
    private val start = monday(20000)
    private val habit = Habit(1, "Prueba", "", 0, target = 2, createdAt = start)

    @Test fun progressTracksTheCurrentStageAndStopsAtFullBloom() {
        assertEquals(PlantStage.TWINS, Plant(20).next)
        assertEquals(PlantStage.TWINS, Plant(21).stage)
        assertEquals(0f, Plant(21).progress, .001f)
        assertEquals(.5f, Plant(135).progress, .001f)
        assertNull(Plant(365).next)
        assertEquals(1f, Plant(400).progress, .001f)
    }

    @Test fun threeSeparatedMissesCanLowerTheStageButTodayIsStillOpen() {
        val entries = listOf(0, 2, 4).map { Entry(1, start + it, 7) }
        assertEquals(PlantStage.LEAVES, computeStats(habit, entries, start + 5).plant().stage)
        assertEquals(Plant(2, 1, 3), computeStats(habit, entries, start + 6).plant())
    }

    @Test fun penaltiesAtZeroDoNotConsumeNewGrowth() {
        val entries = listOf(Entry(1, start + 30, 2))
        assertEquals(Plant(1), computeStats(habit, entries, start + 30).plant())
    }

    @Test fun confirmedZeroGrowsOnlyAfterMidnight() {
        val limit = habit.copy(goalType = GoalType.MAXIMUM)
        val entries = listOf(Entry(1, start, 0), Entry(1, start + 1, 3))
        assertEquals(PlantStage.SEED, computeStats(limit, entries, start).plant().stage)
        assertEquals(Plant(1), computeStats(limit, entries, start + 5).plant())
        val over = entries + listOf(Entry(1, start + 4, 3), Entry(1, start + 6, 3))
        assertEquals(Plant(1), computeStats(limit, over, start + 6).plant())
        assertEquals(Plant(0, 1, 1), computeStats(limit, over, start + 7).plant())
    }

    @Test fun weeklyGrowthCountsCompletedGoalsNotActiveDays() {
        val weekly = habit.copy(goalType = GoalType.WEEKLY)
        val entries = listOf(0, 1, 2, 7).map { Entry(1, start + it, 1) }
        assertEquals(Plant(1), computeStats(weekly, entries, start + 7).plant())
        assertEquals(Plant(0, 1, 1), computeStats(weekly, entries, start + 28).plant())
    }
}
