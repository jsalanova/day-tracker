package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenSceneTest {
    private val start = monday(20000)

    @Test fun emptyGardenStillHasPeacefulPondAndTwoKoi() {
        val badges = computeBadges(emptyList(), journalCount = 0, pauseCount = 0)
        val scene = buildJapaneseGardenState(badges, totalGardenPoints = 0)
        assertTrue(scene.blooms.isEmpty())
        assertEquals(2, scene.koiCount)
        assertEquals(1, scene.lotusCount)
        assertTrue(scene.sakuraRichness > 0f)
    }

    @Test fun achievementsUnlockJapaneseGardenBlooms() {
        val h1 = Habit(1, "Agua", "💧", 1, target = 1, createdAt = start)
        val h2 = Habit(2, "Leer", "📚", 2, target = 1, createdAt = start)
        val h3 = Habit(3, "Andar", "👟", 3, target = 1, createdAt = start)
        val entries = (0 until 10).map { Entry(1, start + it, 1, listOf("Rutina")) } +
            listOf(Entry(2, start, 1), Entry(3, start, 1))
        val stats = listOf(h1, h2, h3).map { computeStats(it, entries, start + 10) }
        val badges = computeBadges(stats, journalCount = 3, pauseCount = 1)
        val scene = buildJapaneseGardenState(badges, stats.gardenTotalPoints())

        assertTrue(GardenBloom.SAKURA_TREE in scene.blooms)
        assertTrue(GardenBloom.LOTUS_BLOOMS in scene.blooms)
        assertTrue(GardenBloom.GOLDEN_KOI in scene.blooms)
        assertTrue(GardenBloom.GLOWING_LANTERN in scene.blooms)
        assertTrue(GardenBloom.FLOATING_LANTERN in scene.blooms)
        assertTrue(GardenBloom.RED_BRIDGE in scene.blooms)
        assertTrue(GardenBloom.GARDEN_BUTTERFLIES in scene.blooms)
        assertEquals(3, scene.koiCount)
        assertEquals(3, scene.lotusCount)
        assertFalse(scene.unlockedBadges == 0)
    }

    @Test fun heroLevelAndPausesUnlockKitsuneFurinFrogAndCairn() {
        val badges = computeBadges(emptyList(), journalCount = 0, pauseCount = 2)
        val scene = buildJapaneseGardenState(
            badges = badges,
            totalGardenPoints = 5,
            heroLevel = 4,
            activeHabitsWithProgress = 2,
            pauseCount = 2,
        )
        assertTrue(GardenBloom.POND_FROG in scene.blooms)
        assertTrue(GardenBloom.ZEN_CAIRN in scene.blooms)
        assertTrue(GardenBloom.FURIN_CHIME in scene.blooms)
        assertTrue(GardenBloom.KITSUNE_SPIRIT in scene.blooms)
        assertEquals(4, scene.cairnStones)
    }
}
