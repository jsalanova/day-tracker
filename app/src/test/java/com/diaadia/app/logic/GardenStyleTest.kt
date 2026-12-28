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

    @Test fun realTimeBackdropResolvesByClockHourAndSpeciesMapsFromDndAttribute() {
        assertEquals(GardenBackdrop.DAWN, GardenBackdrop.REAL_TIME.resolveForHour(7))
        assertEquals(GardenBackdrop.AUTO, GardenBackdrop.REAL_TIME.resolveForHour(13))
        assertEquals(GardenBackdrop.SUNSET, GardenBackdrop.REAL_TIME.resolveForHour(19))
        assertEquals(GardenBackdrop.NIGHT, GardenBackdrop.REAL_TIME.resolveForHour(23))
        assertEquals(GardenBackdrop.NIGHT, GardenBackdrop.REAL_TIME.resolveForHour(3))
        assertEquals(GardenBackdrop.SUNSET, GardenBackdrop.SUNSET.resolveForHour(12))

        assertEquals(HabitPlantSpecies.BONSAI, HabitPlantSpecies.AUTO.resolve(com.diaadia.app.data.RpgAttribute.STR))
        assertEquals(HabitPlantSpecies.BAMBOO, HabitPlantSpecies.AUTO.resolve(com.diaadia.app.data.RpgAttribute.DEX))
        assertEquals(HabitPlantSpecies.CAMELLIA, HabitPlantSpecies.AUTO.resolve(com.diaadia.app.data.RpgAttribute.CON))
        assertEquals(HabitPlantSpecies.SAKURA, HabitPlantSpecies.AUTO.resolve(com.diaadia.app.data.RpgAttribute.INT))
        assertEquals(HabitPlantSpecies.LAVENDER, HabitPlantSpecies.AUTO.resolve(com.diaadia.app.data.RpgAttribute.WIS))
        assertEquals(HabitPlantSpecies.SUNFLOWER, HabitPlantSpecies.AUTO.resolve(com.diaadia.app.data.RpgAttribute.CHA))
        assertEquals(HabitPlantSpecies.BONSAI, HabitPlantSpecies.BONSAI.resolve(com.diaadia.app.data.RpgAttribute.CHA))
    }
}
