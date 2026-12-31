package com.diaadia.app.ui

import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.logic.AvatarBaseAppearance
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarEquipment
import com.diaadia.app.logic.AvatarGender
import com.diaadia.app.logic.AvatarProgressionEvaluator
import com.diaadia.app.logic.AvatarRace
import com.diaadia.app.logic.DailyGardenEvent
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.buildCharacterSheet
import com.diaadia.app.logic.buildJapaneseGardenState
import com.diaadia.app.logic.computeStats
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Garden3DStateTest {

    @Test
    fun buildGarden3DStateJsonIncludesShowHeroHeroNameAndSanitizedHeroAvatar() {
        val today = 20_500L
        val strHabit = Habit(
            id = 1L,
            name = "Pesas",
            emoji = "⚔️",
            color = 0xFF5C8D6B,
            target = 1,
            createdAt = today - 60,
            rpgAttribute = RpgAttribute.STR,
        )
        val highStats = listOf(
            computeStats(strHabit, (0..40).map { d -> Entry(1L, today - d, 1) }, today),
        )
        val highSheet = buildCharacterSheet(activeStats = highStats, unlockedBadgesCount = 6, today = today)
        val equipped = AvatarConfig(
            race = AvatarRace.ELF,
            gender = AvatarGender.FEMININE,
            baseAppearance = AvatarBaseAppearance(
                skinToneId = "porcelain",
                hairStyleId = "swept_long",
                hairColorId = "silver",
                eyeColorId = "emerald",
            ),
            equipment = AvatarEquipment(
                headId = "head_feather_hat",
                outfitId = "outfit_vanguard_plate", // Requires STR 18 -> sanitized away if below 18
                backId = "back_traveler_cloak",
                handId = "hand_iron_greatsword",
            ),
        )
        val sanitizedHigh = AvatarProgressionEvaluator.sanitize(equipped, highSheet)

        val jsonHigh = JSONObject(
            buildGarden3DStateJson(
                stats = highStats,
                gardenState = buildJapaneseGardenState(
                    badges = emptyList(),
                    totalGardenPoints = 20,
                    heroLevel = highSheet.level,
                ),
                style = GardenStyle(showHeroInGarden = true),
                habitSpecies = emptyMap(),
                selectedHabitId = 1L,
                todayMood = null,
                allDoneToday = true,
                companionDisplayName = "Kitsune",
                dailyEvent = DailyGardenEvent.GOLDEN_DEW,
                dailyGiftAvailable = false,
                heroName = "Arwen",
                heroAvatarConfig = sanitizedHigh,
                heroLevel = highSheet.level,
            ),
        )

        assertTrue(jsonHigh.getBoolean("showHero"))
        assertEquals("Arwen", jsonHigh.getString("heroName"))
        val heroJson = jsonHigh.getJSONObject("heroAvatar")
        assertEquals("ELF", heroJson.getString("race"))
        assertEquals("FEMININE", heroJson.getString("gender"))
        assertEquals(highSheet.level, heroJson.getInt("level"))
        val eqJson = heroJson.getJSONObject("equipment")
        assertEquals("hand_iron_greatsword", eqJson.getString("hand"))
        assertEquals("head_feather_hat", eqJson.getString("head"))
        assertTrue(eqJson.isNull("outfit"))

        // After deleting habits (stat drop to level 1) + toggling showHeroInGarden = false
        val emptySheet = buildCharacterSheet(activeStats = emptyList(), today = today)
        val sanitizedEmpty = AvatarProgressionEvaluator.sanitize(equipped, emptySheet)
        val jsonHidden = JSONObject(
            buildGarden3DStateJson(
                stats = emptyList(),
                gardenState = buildJapaneseGardenState(
                    badges = emptyList(),
                    totalGardenPoints = 0,
                    heroLevel = emptySheet.level,
                ),
                style = GardenStyle(showHeroInGarden = false),
                habitSpecies = emptyMap(),
                selectedHabitId = null,
                todayMood = null,
                allDoneToday = false,
                companionDisplayName = "Kitsune",
                dailyEvent = DailyGardenEvent.GOLDEN_DEW,
                dailyGiftAvailable = false,
                heroName = "Arwen",
                heroAvatarConfig = sanitizedEmpty,
                heroLevel = emptySheet.level,
            ),
        )

        assertFalse(jsonHidden.getBoolean("showHero"))
        val eqAfterDrop = jsonHidden.getJSONObject("heroAvatar").getJSONObject("equipment")
        assertTrue(eqAfterDrop.isNull("head"))
        assertTrue(eqAfterDrop.isNull("outfit"))
        assertTrue(eqAfterDrop.isNull("back"))
        assertTrue(eqAfterDrop.isNull("hand"))
    }
}
