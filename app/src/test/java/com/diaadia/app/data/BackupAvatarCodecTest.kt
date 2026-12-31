package com.diaadia.app.data

import com.diaadia.app.logic.AvatarBaseAppearance
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarEquipment
import com.diaadia.app.logic.AvatarGender
import com.diaadia.app.logic.AvatarRace
import com.diaadia.app.logic.AvatarSceneConfig
import com.diaadia.app.logic.RpgProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException

class BackupAvatarCodecTest {

    private fun writeField(out: DataOutputStream, value: String?) {
        val bytes = value?.toByteArray()
        out.writeInt(bytes?.size ?: -1)
        if (bytes != null) out.write(bytes)
    }

    private fun encodeRawBlock(
        showHeroByte: Int = 1,
        name: String? = "Arwen",
        avatar: String? = "🧝",
        alignment: String? = "Sabio Sereno",
        race: String? = "ELF",
        gender: String? = "FEMININE",
        skin: String? = "porcelain",
        hairStyle: String? = "swept_long",
        hairColor: String? = "silver",
        eyeColor: String? = "emerald",
        facialHair: String? = "none",
        outfitStyle: String? = "scholar",
        outfitColor: String? = "plum",
        accentColor: String? = "gold_accent",
        ground: String? = "rivendell_flagstones",
        backdrop: String? = "middle_earth_night",
        head: String? = "head_star_circlet",
        outfit: String? = "outfit_archmage_robes",
        back: String? = "back_floating_grimoire",
        hand: String? = "hand_arcane_staff",
        seen: List<String?> = listOf("head_star_circlet", "hand_arcane_staff"),
    ): ByteArray {
        val buf = ByteArrayOutputStream()
        DataOutputStream(buf).use { out ->
            out.writeByte(showHeroByte)
            writeField(out, name)
            writeField(out, avatar)
            writeField(out, alignment)
            writeField(out, race)
            writeField(out, gender)
            writeField(out, skin)
            writeField(out, hairStyle)
            writeField(out, hairColor)
            writeField(out, eyeColor)
            writeField(out, facialHair)
            writeField(out, outfitStyle)
            writeField(out, outfitColor)
            writeField(out, accentColor)
            writeField(out, ground)
            writeField(out, backdrop)
            writeField(out, head)
            writeField(out, outfit)
            writeField(out, back)
            writeField(out, hand)
            out.writeInt(seen.size)
            seen.forEach { writeField(out, it) }
        }
        return buf.toByteArray()
    }

    @Test
    fun avatar3DBlockRoundTripsFullIdentityAvatarSceneryEquipmentAndVisibility() {
        val profile = RpgProfile(
            name = "Gimli",
            avatar = "⚔️",
            alignment = "Disciplinado Legal",
            avatarConfig = AvatarConfig(
                race = AvatarRace.DWARF,
                gender = AvatarGender.MASCULINE,
                baseAppearance = AvatarBaseAppearance(
                    skinToneId = "honey",
                    hairStyleId = "warrior_topknot",
                    hairColorId = "copper",
                    eyeColorId = "amber",
                    facialHairId = "dwarf_braided",
                    baseOutfitStyleId = "ranger",
                    baseOutfitColorId = "terracotta",
                    accentColorId = "gold_accent",
                ),
                equipment = AvatarEquipment(
                    headId = "head_horned_helm",
                    outfitId = null,
                    backId = "back_war_mantle",
                    handId = "hand_iron_greatsword",
                ),
                scene = AvatarSceneConfig(
                    groundStyleId = "misty_mountains_rock",
                    backdropStyleId = "elven_sunset",
                ),
            ),
            seenUnlockIds = setOf("head_horned_helm", "hand_iron_greatsword", "back_war_mantle"),
        )

        val buf = ByteArrayOutputStream()
        DataOutputStream(buf).use { out ->
            writeAvatar3DBlock(out, showHeroInGarden = false, profile = profile)
        }
        val (showHero, restored) = DataInputStream(buf.toByteArray().inputStream()).use { readAvatar3DBlock(it) }

        assertFalse(showHero)
        assertEquals(profile, restored)
    }

    @Test
    fun readAvatar3DBlockAcceptsValidRawPayloadAndRejectsOutOfAllowListOrCorruptFields() {
        val valid = encodeRawBlock()
        val (showHero, parsed) = DataInputStream(valid.inputStream()).use { readAvatar3DBlock(it) }
        assertTrue(showHero)
        assertEquals("Arwen", parsed.name)
        assertEquals(AvatarRace.ELF, parsed.avatarConfig.race)
        assertEquals("rivendell_flagstones", parsed.avatarConfig.scene.groundStyleId)
        assertEquals("middle_earth_night", parsed.avatarConfig.scene.backdropStyleId)

        val invalidPayloads = listOf(
            "invalid showHero byte" to encodeRawBlock(showHeroByte = 2),
            "blank name" to encodeRawBlock(name = "   "),
            "control char in name" to encodeRawBlock(name = "Arwen\nEvil"),
            "name > 28 chars" to encodeRawBlock(name = "A".repeat(29)),
            "unlisted avatar emblem" to encodeRawBlock(avatar = "💀"),
            "unlisted alignment" to encodeRawBlock(alignment = "Caótico Malvado"),
            "unknown race" to encodeRawBlock(race = "DRAGON"),
            "unknown gender" to encodeRawBlock(gender = "OTHER"),
            "unknown skinToneId" to encodeRawBlock(skin = "neon_green"),
            "unknown hairStyleId" to encodeRawBlock(hairStyle = "mohawk_9000"),
            "unknown hairColorId" to encodeRawBlock(hairColor = "rainbow"),
            "unknown eyeColorId" to encodeRawBlock(eyeColor = "laser"),
            "unknown facialHairId" to encodeRawBlock(facialHair = "handlebar"),
            "unknown baseOutfitStyleId" to encodeRawBlock(outfitStyle = "spacesuit"),
            "unknown baseOutfitColorId" to encodeRawBlock(outfitColor = "chrome"),
            "unknown accentColorId" to encodeRawBlock(accentColor = "neon"),
            "unknown groundStyleId" to encodeRawBlock(ground = "mordor_lava"),
            "unknown backdropStyleId" to encodeRawBlock(backdrop = "cyberpunk_city"),
            "unknown head equipment" to encodeRawBlock(head = "head_unknown"),
            "empty string slot instead of null" to encodeRawBlock(head = ""),
            "cross-slot weapon in head" to encodeRawBlock(head = "hand_iron_greatsword"),
            "cross-slot helm in hand" to encodeRawBlock(hand = "head_feather_hat"),
            "unknown seenUnlockId" to encodeRawBlock(seen = listOf("not_a_real_item")),
            "duplicate seenUnlockId" to encodeRawBlock(seen = listOf("head_star_circlet", "head_star_circlet")),
        )

        for ((label, bytes) in invalidPayloads) {
            try {
                DataInputStream(bytes.inputStream()).use { readAvatar3DBlock(it) }
                fail("Expected IllegalArgumentException for $label")
            } catch (_: IllegalArgumentException) {
                // Expected strict boundary rejection
            }
        }

        // Truncated payload must fail cleanly with EOFException
        val truncated = valid.copyOf(valid.size / 2)
        try {
            DataInputStream(truncated.inputStream()).use { readAvatar3DBlock(it) }
            fail("Expected EOFException or IllegalArgumentException for truncated payload")
        } catch (_: EOFException) {
            // Expected
        } catch (_: IllegalArgumentException) {
            // Also acceptable if length prefix exceeds available()
        }
    }
}
