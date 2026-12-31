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

    @Test fun multiCompanionAndHiddenBloomsWorkCleanly() {
        val unlocked = setOf(GardenBloom.KITSUNE_SPIRIT, GardenBloom.POND_FROG, GardenBloom.FURIN_CHIME)
        val dual = GardenStyle(
            companion = GardenCompanion.CAT,
            secondaryCompanion = GardenCompanion.DUCKLINGS,
            hiddenBlooms = setOf(GardenBloom.POND_FROG),
        )
        assertEquals(setOf(GardenCompanion.CAT, GardenCompanion.DUCKLINGS), dual.activeCompanions(unlocked))
        assertFalse(GardenBloom.POND_FROG in dual.visibleBlooms(unlocked))
        assertTrue(GardenBloom.FURIN_CHIME in dual.visibleBlooms(unlocked))

        val autoKitsune = GardenStyle(companion = GardenCompanion.NONE, secondaryCompanion = GardenCompanion.DUCKLINGS)
        assertEquals(setOf(GardenCompanion.DUCKLINGS, GardenCompanion.KITSUNE), autoKitsune.activeCompanions(unlocked))

        assertTrue("showHeroInGarden must default to true", GardenStyle().showHeroInGarden)
        assertFalse(GardenStyle(showHeroInGarden = false).showHeroInGarden)
    }

    @Test fun companionBondAndDailyEventsProgressCorrectly() {
        val lvl1 = computeCompanionBond(0)
        assertEquals(1, lvl1.level)
        assertEquals(40, lvl1.nextLevelXp)
        val lvl2 = computeCompanionBond(40)
        assertEquals(2, lvl2.level)
        val maxTier = computeCompanionBond(999)
        assertEquals(6, maxTier.level)
        assertEquals(null, maxTier.nextLevelXp)
        assertEquals(1f, maxTier.progress)

        val seenEvents = (20000L..20020L).map { dailyGardenEventForDay(it) }.toSet()
        assertTrue(seenEvents.size >= 3)
        assertEquals(dailyGardenEventForDay(20123L), dailyGardenEventForDay(20123L))
    }

    @Test fun frogThreePhaseLeapKoiSteeringAndSparrowLifecycleRunSmoothly() {
        var frog = triggerFrogLeap(LiveFrogState())
        assertEquals(FrogPhase.CROUCHING, frog.phase)
        repeat(6) { frog = stepFrogAgent(frog, 0.05f, it) }
        assertEquals(FrogPhase.AIRBORNE, frog.phase)
        repeat(16) { frog = stepFrogAgent(frog, 0.05f, it) }
        assertTrue(frog.phase == FrogPhase.LANDING || frog.phase == FrogPhase.IDLE)
        assertEquals(1, frog.activePadIndex)

        var koi = createInitialKoiAgents(3)
        repeat(20) { koi = stepKoiAgents(koi, 3, 0.05f, 0.50f to 0.62f, it * 7) }
        assertEquals(3, koi.size)

        var sparrow = LiveSparrowState(timerSec = 0.05f)
        repeat(4) { sparrow = stepSparrowAgent(sparrow, 0.05f, nightMode = false, rngSeed = 4) }
        assertEquals(SparrowMode.FLYING, sparrow.mode)
        repeat(40) { sparrow = stepSparrowAgent(sparrow, 0.05f, nightMode = false, rngSeed = 4) }
        assertEquals(SparrowMode.PERCHED, sparrow.mode)
        sparrow = flutterSparrowToNextPerch(sparrow)
        assertEquals(SparrowMode.FLYING, sparrow.mode)
    }

    @Test fun smartTemplatePacksAndDndAttributeFiltersAreValid() {
        assertTrue(SmartTemplateCatalog.ALL.size >= 54)
        assertTrue(SmartTemplateCatalog.PACKS.size >= 5)
        SmartTemplateCatalog.PACKS.forEach { pack ->
            assertTrue("Pack ${pack.id} must have >=3 templates", pack.templateIds.size >= 3)
            pack.templateIds.forEach { id ->
                assertTrue("Pack ${pack.id} references missing template $id", SmartTemplateCatalog.byId(id) != null)
            }
        }
        val chaTemplates = SmartTemplateCatalog.filter("", null, com.diaadia.app.data.RpgAttribute.CHA)
        assertTrue(chaTemplates.isNotEmpty())
        assertTrue(chaTemplates.all { it.resolvedAttribute() == com.diaadia.app.data.RpgAttribute.CHA })
    }
}
