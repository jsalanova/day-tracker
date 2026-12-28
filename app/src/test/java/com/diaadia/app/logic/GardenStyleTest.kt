package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenStyleTest {
    @Test fun unlocksProgressBasedOnAccumulatedGardenPoints() {
        val start = monday(20000)
        val habit = Habit(1, "Leer", "📚", 1, target = 1, createdAt = start)
        val entries = (0 until 15).map { Entry(1, start + it, 1) }
        val stats = listOf(computeStats(habit, entries, start + 15))
        val points = stats.gardenTotalPoints()
        assertEquals(15, points)
        assertTrue(PlantSpecies.SUNFLOWER.requiredPoints <= points)
        assertFalse(PlantSpecies.CACTUS.requiredPoints <= points)
        assertTrue(PotStyle.CERAMIC.requiredPoints <= points)
        assertFalse(GardenDecor.RAINBOW.requiredPoints <= points)
        assertTrue(GardenBackdrop.DAWN.requiredPoints <= points)
        assertTrue(GardenSeason.SUMMER.requiredPoints <= points)
        assertFalse(GardenSeason.AUTUMN.requiredPoints <= points)
        assertTrue(GardenCompanion.DUCKLINGS.requiredPoints <= points)
        assertFalse(GardenCompanion.CAT.requiredPoints <= points)
        assertTrue(GardenStructure.BAMBOO_FOUNTAIN.requiredPoints <= points)
        assertFalse(GardenStructure.TORII_GATE.requiredPoints <= points)
    }
}
