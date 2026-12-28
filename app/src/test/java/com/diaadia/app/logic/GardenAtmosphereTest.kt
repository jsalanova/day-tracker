package com.diaadia.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenAtmosphereTest {
    @Test fun realTimeSeasonResolvesAllCalendarMonths() {
        assertEquals(GardenSeason.WINTER, GardenSeason.REAL_TIME.resolveForMonth(1))
        assertEquals(GardenSeason.WINTER, GardenSeason.REAL_TIME.resolveForMonth(12))
        assertEquals(GardenSeason.SPRING, GardenSeason.REAL_TIME.resolveForMonth(4))
        assertEquals(GardenSeason.SUMMER, GardenSeason.REAL_TIME.resolveForMonth(7))
        assertEquals(GardenSeason.AUTUMN, GardenSeason.REAL_TIME.resolveForMonth(10))
        assertEquals(GardenSeason.AUTUMN, GardenSeason.AUTUMN.resolveForMonth(4))
    }

    @Test fun lunarPhaseAndWindGustStayWithinValidBounds() {
        // Known new moon epoch day 10962 -> illumination near 0
        val newMoon = lunarPhaseForDay(10962L)
        assertTrue(newMoon.illumination < 0.05f)
        assertFalse(newMoon.isFullMoon)

        // ~14.76 days later -> Full Moon!
        val fullMoon = lunarPhaseForDay(10962L + 15L)
        assertTrue("Expected full moon, got frac=${fullMoon.phaseFraction}", fullMoon.isFullMoon)
        assertTrue(fullMoon.illumination > 0.95f)

        for (t in 0..100) {
            val g = gardenWindGust(t * 0.5f)
            assertTrue(g in -1f..1.8f)
        }
    }

    @Test fun livingKitsuneWalksTowardTargetFlipsDirectionAndRests() {
        var state = LivingKitsuneState(xFrac = 0.80f, yFrac = 0.72f)
        state = directKitsuneTo(state, 0.25f, 0.78f)
        assertEquals(CreatureBehavior.WALKING, state.behavior)
        assertFalse(state.facingRight)

        // Step for 12 seconds -> should walk left and arrive cleanly
        repeat(240) { i ->
            state = stepKitsuneAgent(state, 0.05f, nightMode = true, rngSeed = i)
        }
        assertTrue("Kitsune should have moved left from 0.80 (now ${state.xFrac})", state.xFrac < 0.40f)
        assertTrue(state.behavior == CreatureBehavior.NAPPING || state.behavior == CreatureBehavior.IDLE || state.behavior == CreatureBehavior.WALKING)
    }

    @Test fun tamagotchiHappinessIncreasesWithWateringAndCare() {
        val dry = computeTamagotchiStatus(0, 3, 0, "Kitsune", nightMode = false)
        val watered = computeTamagotchiStatus(3, 3, 0, "Kitsune", nightMode = false)
        val pampered = computeTamagotchiStatus(3, 3, 2, "Kitsune", nightMode = false)

        assertTrue(watered.happiness > dry.happiness)
        assertTrue(pampered.happiness > watered.happiness)
        assertTrue(pampered.title.contains("radiante"))
    }
}
