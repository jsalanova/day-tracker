package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import com.diaadia.app.data.RpgAttribute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RpgAvatarTest {

    private val hexColorRegex = Regex("^#[0-9a-fA-F]{6}$")

    @Test
    fun starterApprenticeConfigDefaultsToMasculineHumanTravelerWithEmptySlots() {
        val starter = AvatarConfig()
        assertEquals(AvatarRace.HUMAN, starter.race)
        assertEquals("Humano", starter.race.label)
        assertEquals(AvatarGender.MASCULINE, starter.gender)
        assertEquals("Masculino", starter.gender.label)
        assertEquals(AvatarCatalog.DEFAULT_SKIN_TONE_ID, starter.baseAppearance.skinToneId)
        assertEquals(AvatarCatalog.DEFAULT_HAIR_STYLE_ID, starter.baseAppearance.hairStyleId)
        assertEquals(AvatarCatalog.DEFAULT_HAIR_COLOR_ID, starter.baseAppearance.hairColorId)
        assertEquals(AvatarCatalog.DEFAULT_EYE_COLOR_ID, starter.baseAppearance.eyeColorId)
        assertEquals(AvatarCatalog.DEFAULT_FACIAL_HAIR_ID, starter.baseAppearance.facialHairId)
        assertEquals(AvatarCatalog.DEFAULT_BASE_OUTFIT_STYLE_ID, starter.baseAppearance.baseOutfitStyleId)
        assertEquals(AvatarCatalog.DEFAULT_BASE_OUTFIT_COLOR_ID, starter.baseAppearance.baseOutfitColorId)
        assertEquals(AvatarCatalog.DEFAULT_ACCENT_COLOR_ID, starter.baseAppearance.accentColorId)
        assertNull(starter.equipment.headId)
        assertNull(starter.equipment.outfitId)
        assertNull(starter.equipment.backId)
        assertNull(starter.equipment.handId)
        assertEquals(AvatarCatalog.DEFAULT_GROUND_STYLE_ID, starter.scene.groundStyleId)
        assertEquals(AvatarCatalog.DEFAULT_BACKDROP_STYLE_ID, starter.scene.backdropStyleId)
    }

    @Test
    fun allCatalogPaletteHexColorsAndRaceDefaultsAreValid() {
        val allPalettes =
            AvatarCatalog.skinTones +
                AvatarCatalog.hairColors +
                AvatarCatalog.eyeColors +
                AvatarCatalog.baseOutfitColors +
                AvatarCatalog.accentColors
        assertTrue(allPalettes.isNotEmpty())
        for (opt in allPalettes) {
            assertTrue("Invalid hex color for ${opt.id}: ${opt.hexColor}", hexColorRegex.matches(opt.hexColor))
        }
        val skinIds = AvatarCatalog.skinTones.map { it.id }.toSet()
        val eyeIds = AvatarCatalog.eyeColors.map { it.id }.toSet()
        val facialIds = AvatarCatalog.facialHairStyles.map { it.id }.toSet()
        for (race in AvatarCatalog.races) {
            assertTrue("Invalid defaultSkinToneId for ${race.id}", race.defaultSkinToneId in skinIds)
            assertTrue("Invalid defaultEyeColorId for ${race.id}", race.defaultEyeColorId in eyeIds)
            assertTrue("Invalid defaultFacialHairId for ${race.id}", race.defaultFacialHairId in facialIds)
        }
        assertEquals(AvatarRace.ORC, AvatarCatalog.raceOrDefault("ORC"))
        assertEquals(AvatarRace.HUMAN, AvatarCatalog.raceOrDefault("UNKNOWN_RACE"))
        assertEquals(AvatarRace.HUMAN, AvatarCatalog.raceOrDefault(null))
        assertEquals(AvatarGender.FEMININE, AvatarCatalog.genderOrDefault("FEMININE"))
        assertEquals(AvatarGender.MASCULINE, AvatarCatalog.genderOrDefault("INVALID"))
        assertEquals(AvatarGender.MASCULINE, AvatarCatalog.genderOrDefault(null))
    }

    @Test
    fun switchRaceAndSwitchGenderApplySmartDefaultsWhileAllowingCustomOverrides() {
        val start = AvatarConfig()
        val orc = AvatarCatalog.switchRaceWithDefaults(start, AvatarRace.ORC)
        assertEquals(AvatarRace.ORC, orc.race)
        assertEquals("orc_moss", orc.baseAppearance.skinToneId)
        assertEquals("amber", orc.baseAppearance.eyeColorId)
        assertEquals("none", orc.baseAppearance.facialHairId)

        val dwarfMasc = AvatarCatalog.switchRaceWithDefaults(orc, AvatarRace.DWARF)
        assertEquals(AvatarRace.DWARF, dwarfMasc.race)
        assertEquals("honey", dwarfMasc.baseAppearance.skinToneId)
        assertEquals("dwarf_braided", dwarfMasc.baseAppearance.facialHairId)

        // Switching Masculine Dwarf -> Feminine clears beard automatically
        val dwarfFem = AvatarCatalog.switchGender(dwarfMasc, AvatarGender.FEMININE)
        assertEquals(AvatarGender.FEMININE, dwarfFem.gender)
        assertEquals("none", dwarfFem.baseAppearance.facialHairId)

        // Switching race to Dwarf while already Feminine stays clean-shaven
        val elfFem = AvatarCatalog.switchRaceWithDefaults(dwarfFem, AvatarRace.ELF)
        assertEquals(AvatarGender.FEMININE, elfFem.gender)
        assertEquals("emerald", elfFem.baseAppearance.eyeColorId)
        val backToDwarfFem = AvatarCatalog.switchRaceWithDefaults(elfFem, AvatarRace.DWARF)
        assertEquals("none", backToDwarfFem.baseAppearance.facialHairId)

        // User remains free to customize facial hair, eyes, outfit style & accent manually afterward
        val customFem = backToDwarfFem.copy(
            baseAppearance = backToDwarfFem.baseAppearance.copy(
                eyeColorId = "sapphire",
                facialHairId = "dwarf_braided",
                baseOutfitStyleId = "scholar",
                accentColorId = "gold_accent",
            ),
        )
        val normalized = AvatarCatalog.normalize(customFem)
        assertEquals("sapphire", normalized.baseAppearance.eyeColorId)
        assertEquals("dwarf_braided", normalized.baseAppearance.facialHairId)
        assertEquals("scholar", normalized.baseAppearance.baseOutfitStyleId)
        assertEquals("gold_accent", normalized.baseAppearance.accentColorId)
    }

    @Test
    fun normalizeResetsUntrustedAppearanceAndEquipmentIdsToStarterDefaults() {
        val untrusted = AvatarConfig(
            race = AvatarRace.HUMAN,
            gender = AvatarGender.MASCULINE,
            baseAppearance = AvatarBaseAppearance(
                skinToneId = "\"); alert(1);//",
                hairStyleId = "../invalid",
                hairColorId = "",
                eyeColorId = "laser_eyes",
                facialHairId = "__proto__",
                baseOutfitStyleId = "../armor",
                baseOutfitColorId = "unknown_color",
                accentColorId = "neon_hack",
            ),
            equipment = AvatarEquipment(
                headId = "unknown_helm",
                outfitId = "unknown_armor",
                backId = "unknown_cape",
                handId = "unknown_blade",
            ),
        )

        val normalized = AvatarCatalog.normalize(untrusted)
        assertEquals(AvatarConfig(), normalized)
    }

    @Test
    fun catalogExposesSixRacesTwoGendersTenHairstylesEightEyeColorsFourOutfitStylesAndSevenAccents() {
        val races = AvatarCatalog.races
        assertEquals(
            listOf("HUMAN", "ELF", "DWARF", "ORC", "KITSUNE", "TIEFLING"),
            races.map { it.id },
        )
        assertEquals(
            listOf("Humano", "Elfo", "Enano", "Orco", "Kitsune", "Tiefling"),
            races.map { it.label },
        )
        assertEquals(listOf("MASCULINE", "FEMININE"), AvatarCatalog.genders.map { it.id })
        assertTrue(
            "Kitsune race description must differentiate it from the garden fox companion",
            AvatarRace.KITSUNE.description.contains("raza", ignoreCase = true) ||
                AvatarRace.KITSUNE.description.contains("personaje", ignoreCase = true),
        )

        assertTrue(AvatarCatalog.skinTones.size >= 6)
        assertEquals(10, AvatarCatalog.hairStyles.size)
        assertTrue(AvatarCatalog.hairStyles.any { it.id == "none" })
        assertTrue(AvatarCatalog.hairStyles.any { it.id == "bob_cut" })
        assertTrue(AvatarCatalog.hairStyles.any { it.id == "twin_braids" })
        assertTrue(AvatarCatalog.hairStyles.any { it.id == "high_ponytail" })
        assertTrue(AvatarCatalog.hairStyles.any { it.id == "double_buns" })
        assertEquals(8, AvatarCatalog.eyeColors.size)
        assertEquals(
            listOf("none", "stubble_goatee", "full_beard", "dwarf_braided"),
            AvatarCatalog.facialHairStyles.map { it.id },
        )
        assertEquals(
            listOf("traveler", "explorer", "scholar", "ranger"),
            AvatarCatalog.baseOutfitStyles.map { it.id },
        )
        assertTrue(AvatarCatalog.hairColors.size >= 6)
        assertTrue(AvatarCatalog.baseOutfitColors.size >= 5)
        assertEquals(7, AvatarCatalog.accentColors.size)

        assertEquals(AvatarCatalog.skinTones.size, AvatarCatalog.skinTones.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.hairStyles.size, AvatarCatalog.hairStyles.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.eyeColors.size, AvatarCatalog.eyeColors.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.facialHairStyles.size, AvatarCatalog.facialHairStyles.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.baseOutfitStyles.size, AvatarCatalog.baseOutfitStyles.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.hairColors.size, AvatarCatalog.hairColors.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.baseOutfitColors.size, AvatarCatalog.baseOutfitColors.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.accentColors.size, AvatarCatalog.accentColors.map { it.id }.toSet().size)
    }

    @Test
    fun preferencesBoundaryNormalizesDirtyWritesEncodesNullSlotsAndDegradesCorruptReads() {
        val customProfile = RpgProfile(
            name = "Lyra",
            avatar = "🦊",
            alignment = "Sabio Sereno",
            avatarConfig = AvatarConfig(
                race = AvatarRace.KITSUNE,
                gender = AvatarGender.FEMININE,
                baseAppearance = AvatarBaseAppearance(
                    skinToneId = "porcelain",
                    hairStyleId = "double_buns",
                    hairColorId = "crimson",
                    eyeColorId = "gold_glow",
                    facialHairId = "none",
                    baseOutfitStyleId = "scholar",
                    baseOutfitColorId = "plum",
                    accentColorId = "teal_accent",
                ),
            ),
        )

        val stored = encodeRpgProfile(customProfile)
        assertNull(stored[AvatarCatalog.PREF_SLOT_HEAD])
        assertNull(stored[AvatarCatalog.PREF_SLOT_OUTFIT])
        assertNull(stored[AvatarCatalog.PREF_SLOT_BACK])
        assertNull(stored[AvatarCatalog.PREF_SLOT_HAND])
        val roundTripped = decodeRpgProfile { key -> stored[key] }

        assertEquals(customProfile, roundTripped.profile)
        assertTrue(roundTripped.discardedKeys.isEmpty())

        // Legacy preferences without gender/eye/outfitStyle/accent degrade gracefully to retrocompatible defaults
        val legacyDwarf = mapOf(AvatarCatalog.PREF_RACE to "DWARF")
        val decodedDwarf = decodeRpgProfile { key -> legacyDwarf[key] }.profile.avatarConfig
        assertEquals(AvatarGender.MASCULINE, decodedDwarf.gender)
        assertEquals("dwarf_braided", decodedDwarf.baseAppearance.facialHairId)
        assertEquals("amber", decodedDwarf.baseAppearance.eyeColorId)
        assertEquals("traveler", decodedDwarf.baseAppearance.baseOutfitStyleId)
        assertEquals("ember", decodedDwarf.baseAppearance.accentColorId)

        // Legacy Feminine Dwarf without facial hair key stays clean-shaven
        val femDwarf = mapOf(AvatarCatalog.PREF_RACE to "DWARF", AvatarCatalog.PREF_GENDER to "FEMININE")
        assertEquals(
            "none",
            decodeRpgProfile { key -> femDwarf[key] }.profile.avatarConfig.baseAppearance.facialHairId,
        )

        val corruptPrefs = mapOf(
            "name" to "Aldo",
            "avatar" to "🛡️",
            "alignment" to "Audaz Imparable",
            AvatarCatalog.PREF_RACE to "DRAGON_HACK",
            AvatarCatalog.PREF_GENDER to "ROBOT",
            AvatarCatalog.PREF_SKIN_TONE to "\"); alert(1);//",
            AvatarCatalog.PREF_HAIR_STYLE to "../bad_hair",
            AvatarCatalog.PREF_HAIR_COLOR to "neon_invalid",
            AvatarCatalog.PREF_EYE_COLOR to "rainbow_invalid",
            AvatarCatalog.PREF_FACIAL_HAIR to "evil_beard",
            AvatarCatalog.PREF_BASE_OUTFIT_STYLE to "god_armor",
            AvatarCatalog.PREF_BASE_OUTFIT_COLOR to " ",
            AvatarCatalog.PREF_ACCENT_COLOR to "bad_accent",
        )
        val fromCorrupt = decodeRpgProfile { key -> corruptPrefs[key] }
        assertEquals("Aldo", fromCorrupt.profile.name)
        assertEquals("🛡️", fromCorrupt.profile.avatar)
        assertEquals("Audaz Imparable", fromCorrupt.profile.alignment)
        assertEquals(AvatarConfig(), fromCorrupt.profile.avatarConfig)
        assertEquals(
            setOf(
                AvatarCatalog.PREF_RACE,
                AvatarCatalog.PREF_GENDER,
                AvatarCatalog.PREF_SKIN_TONE,
                AvatarCatalog.PREF_HAIR_STYLE,
                AvatarCatalog.PREF_HAIR_COLOR,
                AvatarCatalog.PREF_EYE_COLOR,
                AvatarCatalog.PREF_FACIAL_HAIR,
                AvatarCatalog.PREF_BASE_OUTFIT_STYLE,
                AvatarCatalog.PREF_BASE_OUTFIT_COLOR,
                AvatarCatalog.PREF_ACCENT_COLOR,
            ),
            fromCorrupt.discardedKeys.toSet(),
        )
    }

    @Test
    fun changingRaceGenderAndExtendedBaseTraitsLeavesXpLevelAndSixAttributesUnchanged() {
        val today = 20_500L
        val habits = RpgAttribute.PLAYABLE.mapIndexed { idx, attr ->
            Habit(
                id = idx.toLong() + 1L,
                name = "Hábito ${attr.shortLabel}",
                emoji = attr.emoji,
                color = 0,
                target = 1,
                createdAt = today - 9,
                rpgAttribute = attr,
            )
        }
        val stats = habits.map { h ->
            computeStats(h, (0..4).map { d -> Entry(h.id, today - d, 1) }, today)
        }
        val baselineSheet = buildCharacterSheet(activeStats = stats, today = today)
        val initialProfile = RpgProfile(
            name = "Ariadna",
            avatar = "🏹",
            alignment = "Audaz Imparable",
        )

        var idx = 0
        for (race in AvatarCatalog.races) {
            for (gender in AvatarCatalog.genders) {
                val nextAppearance = AvatarBaseAppearance(
                    skinToneId = AvatarCatalog.skinTones[idx % AvatarCatalog.skinTones.size].id,
                    hairStyleId = AvatarCatalog.hairStyles[idx % AvatarCatalog.hairStyles.size].id,
                    hairColorId = AvatarCatalog.hairColors[idx % AvatarCatalog.hairColors.size].id,
                    eyeColorId = AvatarCatalog.eyeColors[idx % AvatarCatalog.eyeColors.size].id,
                    facialHairId = AvatarCatalog.facialHairStyles[idx % AvatarCatalog.facialHairStyles.size].id,
                    baseOutfitStyleId = AvatarCatalog.baseOutfitStyles[idx % AvatarCatalog.baseOutfitStyles.size].id,
                    baseOutfitColorId = AvatarCatalog.baseOutfitColors[idx % AvatarCatalog.baseOutfitColors.size].id,
                    accentColorId = AvatarCatalog.accentColors[idx % AvatarCatalog.accentColors.size].id,
                )
                idx++
                val updated = initialProfile.withAvatarConfig(
                    AvatarConfig(race = race, gender = gender, baseAppearance = nextAppearance),
                )
                val persisted = decodeRpgProfile { key -> encodeRpgProfile(updated)[key] }.profile
                val sheetAfter = buildCharacterSheet(activeStats = stats, today = today)

                assertEquals("Ariadna", persisted.name)
                assertEquals("🏹", persisted.avatar)
                assertEquals("Audaz Imparable", persisted.alignment)
                assertEquals(race, persisted.avatarConfig.race)
                assertEquals(gender, persisted.avatarConfig.gender)
                assertEquals(nextAppearance, persisted.avatarConfig.baseAppearance)

                assertEquals(baselineSheet.totalXp, sheetAfter.totalXp)
                assertEquals(baselineSheet.level, sheetAfter.level)
                assertEquals(baselineSheet.proficiencyBonus, sheetAfter.proficiencyBonus)
                assertEquals(baselineSheet.rpgClass, sheetAfter.rpgClass)
                for (attr in RpgAttribute.PLAYABLE) {
                    assertEquals(baselineSheet.attributes.getValue(attr).xp, sheetAfter.attributes.getValue(attr).xp)
                    assertEquals(baselineSheet.attributes.getValue(attr).score, sheetAfter.attributes.getValue(attr).score)
                }
            }
        }
    }

    @Test
    fun equipmentCatalogCoversAllFourSlotsGlobalLevelsAndAllSixDndAttributes() {
        val items = AvatarCatalog.equipmentItems
        assertEquals(30, items.size)
        assertEquals(items.size, items.map { it.id }.toSet().size)
        for (slot in AvatarSlot.entries) {
            assertTrue("Expected >= 7 items in $slot", AvatarCatalog.equipmentForSlot(slot).size >= 7)
        }
        val coveredAttrs = items.mapNotNull { (it.requirement as? UnlockRequirement.AttributeScore)?.attribute }.toSet()
        assertEquals(RpgAttribute.PLAYABLE.toSet(), coveredAttrs)
        assertTrue(items.count { it.requirement is UnlockRequirement.GlobalLevel } >= 6)
    }

    @Test
    fun progressionEvaluatorUnlocksRetroactivelySanitizesStatDropAndTracksSeenUnlocks() {
        val today = 20_500L
        val starterSheet = buildCharacterSheet(activeStats = emptyList(), today = today)
        assertTrue(AvatarProgressionEvaluator.unlockedItemIds(starterSheet).isEmpty())

        // High-history user (strength + reading + badges) retroactively unlocks level + STR + INT items!
        val strHabit = Habit(id = 1L, name = "Pesas", emoji = "⚔️", color = 0, target = 1, createdAt = today - 90, rpgAttribute = RpgAttribute.STR)
        val intHabit = Habit(id = 2L, name = "Leer", emoji = "📖", color = 0, target = 1, createdAt = today - 90, rpgAttribute = RpgAttribute.INT)
        val highStats = listOf(
            computeStats(strHabit, (0..60).map { d -> Entry(1L, today - d, 1) }, today),
            computeStats(intHabit, (0..45).map { d -> Entry(2L, today - d, 1) }, today),
        )
        val highSheet = buildCharacterSheet(activeStats = highStats, unlockedBadgesCount = 12, today = today)
        val unlocked = AvatarProgressionEvaluator.unlockedItemIds(highSheet)
        assertTrue("Expected global level 2 hat unlocked (lvl=${highSheet.level})", "head_feather_hat" in unlocked)
        assertTrue("Expected STR 11 greatsword unlocked", "hand_iron_greatsword" in unlocked)
        assertTrue("Expected INT 11 arcane staff unlocked", "hand_arcane_staff" in unlocked)
        assertTrue("Expected unseen CHA 18 regalia still locked", "outfit_regal_regalia" !in unlocked)

        // New unlock detection & clearing via seenUnlockIds
        val initialNew = AvatarProgressionEvaluator.newUnlockIds(highSheet, emptySet())
        assertEquals(unlocked, initialNew)
        val afterSeen = AvatarProgressionEvaluator.newUnlockIds(highSheet, unlocked)
        assertTrue(afterSeen.isEmpty())

        // Equipping unlocked pieces persists cleanly and survives sanitize(highSheet)
        val equipped = AvatarConfig(
            race = AvatarRace.ORC,
            gender = AvatarGender.FEMININE,
            equipment = AvatarEquipment(
                headId = "head_feather_hat",
                outfitId = null,
                backId = "back_traveler_cloak",
                handId = "hand_iron_greatsword",
            ),
        )
        assertEquals(equipped, AvatarProgressionEvaluator.sanitize(equipped, highSheet))

        // Preference round-trip preserves valid equipment slots + seenUnlockIds and rejects cross-slot IDs
        val profile = RpgProfile(avatarConfig = equipped, seenUnlockIds = setOf("head_feather_hat", "hand_iron_greatsword"))
        val encoded = encodeRpgProfile(profile)
        val decoded = decodeRpgProfile { key -> encoded[key] }
        assertEquals(profile, decoded.profile)
        assertTrue(decoded.discardedKeys.isEmpty())

        val crossSlotCorrupt = encoded.toMutableMap().apply {
            this[AvatarCatalog.PREF_SLOT_HEAD] = "hand_iron_greatsword" // wrong slot!
            this[AvatarCatalog.PREF_SLOT_HAND] = "unknown_weapon"
        }
        val fromCrossSlot = decodeRpgProfile { key -> crossSlotCorrupt[key] }
        assertNull(fromCrossSlot.profile.avatarConfig.equipment.headId)
        assertNull(fromCrossSlot.profile.avatarConfig.equipment.handId)
        assertEquals("back_traveler_cloak", fromCrossSlot.profile.avatarConfig.equipment.backId)
        assertTrue(AvatarCatalog.PREF_SLOT_HEAD in fromCrossSlot.discardedKeys)
        assertTrue(AvatarCatalog.PREF_SLOT_HAND in fromCrossSlot.discardedKeys)

        // Stat drop (deleting habit / reverting to starterSheet) clears ONLY newly-ineligible slots while preserving identity!
        val afterDrop = AvatarProgressionEvaluator.sanitize(equipped, starterSheet)
        assertEquals(AvatarRace.ORC, afterDrop.race)
        assertEquals(AvatarGender.FEMININE, afterDrop.gender)
        assertEquals(AvatarEquipment(), afterDrop.equipment)

        // Locked-item preview override injects only that slot without mutating draft
        val lockedPlate = AvatarCatalog.equipmentById.getValue("outfit_vanguard_plate")
        val previewed = AvatarProgressionEvaluator.applyPreviewOverride(afterDrop, lockedPlate)
        assertEquals("outfit_vanguard_plate", previewed.equipment.outfitId)
        assertNull(afterDrop.equipment.outfitId)
    }

    @Test
    fun middleEarthSceneryCatalogPersistsCleanlyDegradesCorruptIdsAndLeavesStatsUnchanged() {
        assertEquals(
            listOf("shire_hill", "rivendell_flagstones", "misty_mountains_rock", "gondor_ancient_stone", "lothlorien_glade"),
            AvatarCatalog.groundStyles.map { it.id },
        )
        assertEquals(
            listOf("mountain_dawn", "elven_sunset", "misty_peaks", "middle_earth_night"),
            AvatarCatalog.backdropStyles.map { it.id },
        )
        assertEquals(AvatarCatalog.groundStyles.size, AvatarCatalog.groundStyles.map { it.id }.toSet().size)
        assertEquals(AvatarCatalog.backdropStyles.size, AvatarCatalog.backdropStyles.map { it.id }.toSet().size)

        val custom = RpgProfile(
            avatarConfig = AvatarConfig(
                race = AvatarRace.ELF,
                gender = AvatarGender.FEMININE,
                scene = AvatarSceneConfig(
                    groundStyleId = "rivendell_flagstones",
                    backdropStyleId = "middle_earth_night",
                ),
            ),
        )
        val encoded = encodeRpgProfile(custom)
        assertEquals("rivendell_flagstones", encoded[AvatarCatalog.PREF_GROUND_STYLE])
        assertEquals("middle_earth_night", encoded[AvatarCatalog.PREF_BACKDROP_STYLE])
        val decoded = decodeRpgProfile { key -> encoded[key] }
        assertEquals(custom, decoded.profile)
        assertTrue(decoded.discardedKeys.isEmpty())

        // Untrusted/corrupt ground & backdrop degrade safely to Shire Hill + Mountain Dawn
        val corrupt = mapOf(
            AvatarCatalog.PREF_GROUND_STYLE to "../mordor_hack",
            AvatarCatalog.PREF_BACKDROP_STYLE to "__proto__",
        )
        val recovered = decodeRpgProfile { key -> corrupt[key] }
        assertEquals(AvatarCatalog.DEFAULT_GROUND_STYLE_ID, recovered.profile.avatarConfig.scene.groundStyleId)
        assertEquals(AvatarCatalog.DEFAULT_BACKDROP_STYLE_ID, recovered.profile.avatarConfig.scene.backdropStyleId)
        assertEquals(setOf(AvatarCatalog.PREF_GROUND_STYLE, AvatarCatalog.PREF_BACKDROP_STYLE), recovered.discardedKeys.toSet())
    }
}
