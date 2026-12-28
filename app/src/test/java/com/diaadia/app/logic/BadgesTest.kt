package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgesTest {
    private val start = monday(20000)

    @Test fun badgesTrackCategoriesComebacksContextAndAwareness() {
        val h1 = Habit(1, "Agua", "💧", 1, target = 1, createdAt = start)
        val h2 = Habit(2, "Leer", "📚", 2, target = 1, createdAt = start)
        val h3 = Habit(3, "Andar", "👟", 3, target = 1, createdAt = start)
        // h1: día 0 cumple, día 1 falla (sin registro), días 2..4 cumple (comeback + racha 3)
        val entries = listOf(
            Entry(1, start, 1, listOf("Rutina")),
            Entry(1, start + 2, 1, listOf("En casa")),
            Entry(1, start + 3, 1, listOf("En casa")),
            Entry(1, start + 4, 1, listOf("Social")),
            Entry(2, start + 4, 1, listOf("Noche")),
            Entry(3, start + 4, 1),
        )
        val stats = listOf(h1, h2, h3).map { computeStats(it, entries, start + 5) }
        val badges = computeBadges(stats, journalCount = 3, pauseCount = 1).associateBy { it.id }

        assertEquals(18, badges.size)
        assertTrue(badges.getValue("first_goal").unlocked)
        assertTrue(badges.getValue("streak_3").unlocked)
        assertFalse(badges.getValue("streak_7").unlocked)
        assertTrue(badges.getValue("journal_3").unlocked)
        assertTrue(badges.getValue("context_5").unlocked)
        assertTrue(badges.getValue("pause_1").unlocked)
        assertTrue(badges.getValue("variety_3").unlocked)
        assertTrue(badges.getValue("comeback").unlocked)
        assertFalse(badges.getValue("active_20").unlocked)
    }

    @Test fun gardenBadgesCheckPeakStageRatherThanRawPoints() {
        val h1 = Habit(1, "Agua", "💧", 1, target = 1, createdAt = start)
        val h2 = Habit(2, "Leer", "📚", 2, target = 1, createdAt = start)
        val h3 = Habit(3, "Andar", "👟", 3, target = 1, createdAt = start)

        // 6 points -> Stage 4 (STEM, threshold 5), NOT stage 5 (BUD, threshold 7)
        val sixDays = (0 until 6).map { Entry(1, start + it, 1) }
        val badgesAt6 = computeBadges(listOf(computeStats(h1, sixDays, start + 6)), 0, 0).associateBy { it.id }
        assertFalse(badgesAt6.getValue("first_sprout").unlocked)

        // 14 points -> Stage 7 (FLOWER, threshold 14), unlocks stage 5 but NOT stage 10 or 14
        val fourteenDays = (0 until 14).map { Entry(1, start + it, 1) }
        val badgesAt14 = computeBadges(listOf(computeStats(h1, fourteenDays, start + 14)), 0, 0).associateBy { it.id }
        assertTrue(badgesAt14.getValue("first_sprout").unlocked)
        assertFalse(badgesAt14.getValue("first_flower").unlocked)
        assertEquals(0, badgesAt14.getValue("living_garden").progress)

        // 45 points on 3 habits -> Stage 10 (MEADOW, threshold 45) unlocks living_garden
        val fortyFiveDays = listOf(h1, h2, h3).flatMap { h -> (0 until 45).map { Entry(h.id, start + it, 1) } }
        val stats45 = listOf(h1, h2, h3).map { computeStats(it, fortyFiveDays, start + 45) }
        val badgesAt45 = computeBadges(stats45, 0, 0).associateBy { it.id }
        assertTrue(badgesAt45.getValue("living_garden").unlocked)
        assertFalse(badgesAt45.getValue("first_flower").unlocked)

        // 365 points -> Stage 14 (STARRY, threshold 365) unlocks first_flower
        val yearDays = (0 until 365).map { Entry(1, start + it, 1) }
        val badgesAt365 = computeBadges(listOf(computeStats(h1, yearDays, start + 365)), 0, 0).associateBy { it.id }
        assertTrue(badgesAt365.getValue("first_flower").unlocked)
    }
}
