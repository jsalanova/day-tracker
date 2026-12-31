package com.diaadia.app.ui

import com.diaadia.app.logic.AvatarBaseAppearance
import com.diaadia.app.logic.AvatarCatalog
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarEquipment
import com.diaadia.app.logic.AvatarGender
import com.diaadia.app.logic.AvatarPayloadSerializer
import com.diaadia.app.logic.AvatarRace
import com.diaadia.app.logic.AvatarSceneConfig
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class AvatarViewerContractTest {

    private val hexColorRegex = Regex("^#[0-9a-fA-F]{6}$")

    @Test
    fun defaultApprenticeConfigSerializesToStarterJsonObjectWithStrictHexAndEmptySlots() {
        val root = AvatarPayloadSerializer.toViewerJsonObject(AvatarConfig(), level = 1)
        assertEquals(root.toString(), AvatarPayloadSerializer.toViewerJson(AvatarConfig(), level = 1))

        assertEquals(1, root.getInt("schemaVersion"))
        assertEquals("HUMAN", root.getString("race"))
        assertEquals("MASCULINE", root.getString("gender"))
        assertEquals(1, root.getInt("level"))

        val appearance = root.getJSONObject("appearance")
        assertEquals(AvatarCatalog.DEFAULT_SKIN_TONE_ID, appearance.getString("skinToneId"))
        assertEquals(AvatarCatalog.DEFAULT_HAIR_STYLE_ID, appearance.getString("hairStyleId"))
        assertEquals(AvatarCatalog.DEFAULT_HAIR_COLOR_ID, appearance.getString("hairColorId"))
        assertEquals(AvatarCatalog.DEFAULT_EYE_COLOR_ID, appearance.getString("eyeColorId"))
        assertEquals(AvatarCatalog.DEFAULT_FACIAL_HAIR_ID, appearance.getString("facialHairId"))
        assertEquals(AvatarCatalog.DEFAULT_BASE_OUTFIT_STYLE_ID, appearance.getString("baseOutfitStyleId"))
        assertEquals(AvatarCatalog.DEFAULT_BASE_OUTFIT_COLOR_ID, appearance.getString("baseOutfitColorId"))
        assertEquals(AvatarCatalog.DEFAULT_ACCENT_COLOR_ID, appearance.getString("accentColorId"))
        assertTrue(hexColorRegex.matches(appearance.getString("skinColor")))
        assertTrue(hexColorRegex.matches(appearance.getString("hairColor")))
        assertTrue(hexColorRegex.matches(appearance.getString("eyeColor")))
        assertTrue(hexColorRegex.matches(appearance.getString("baseOutfitColor")))
        assertTrue(hexColorRegex.matches(appearance.getString("accentColor")))

        val equipment = root.getJSONObject("equipment")
        assertTrue(equipment.isNull("head"))
        assertTrue(equipment.isNull("outfit"))
        assertTrue(equipment.isNull("back"))
        assertTrue(equipment.isNull("hand"))

        val scene = root.getJSONObject("scene")
        assertEquals(AvatarCatalog.DEFAULT_GROUND_STYLE_ID, scene.getString("groundStyleId"))
        assertEquals(AvatarCatalog.DEFAULT_BACKDROP_STYLE_ID, scene.getString("backdropStyleId"))
    }

    @Test
    fun toViewerJsonNormalizesUntrustedIdsAndClampsLevelsIncludingNegative() {
        val untrusted = AvatarConfig(
            race = AvatarRace.HUMAN,
            baseAppearance = AvatarBaseAppearance(
                skinToneId = "\"); alert(1);//",
                hairStyleId = "../invalid",
                hairColorId = "",
                facialHairId = "__proto__",
                baseOutfitColorId = "unknown_color",
            ),
            equipment = AvatarEquipment(
                headId = "unknown_helm",
                outfitId = "unknown_armor",
                backId = "unknown_cape",
                handId = "unknown_blade",
            ),
        )

        val clampedNeg = JSONObject(AvatarPayloadSerializer.toViewerJson(untrusted, level = -5))
        val clampedZero = JSONObject(AvatarPayloadSerializer.toViewerJson(untrusted, level = 0))
        val clampedHigh = JSONObject(AvatarPayloadSerializer.toViewerJson(untrusted, level = 500))

        assertEquals(1, clampedNeg.getInt("level"))
        assertEquals(1, clampedZero.getInt("level"))
        assertEquals(99, clampedHigh.getInt("level"))
        assertEquals(AvatarCatalog.DEFAULT_SKIN_TONE_ID, clampedNeg.getJSONObject("appearance").getString("skinToneId"))
        assertEquals(AvatarCatalog.DEFAULT_FACIAL_HAIR_ID, clampedNeg.getJSONObject("appearance").getString("facialHairId"))
        assertTrue(clampedNeg.getJSONObject("equipment").isNull("head"))
    }

    @Test
    fun toViewerJsonSerializesAllSixRacesAndCustomBaseTraitsWithFacialHairAndHexColors() {
        val sampleTraits = listOf(
            Triple(AvatarRace.HUMAN, AvatarGender.MASCULINE, AvatarBaseAppearance("warm_light", "apprentice_short", "chestnut", "sapphire", "stubble_goatee", "traveler", "sage", "ember")),
            Triple(AvatarRace.ELF, AvatarGender.FEMININE, AvatarBaseAppearance("porcelain", "high_ponytail", "silver", "emerald", "none", "scholar", "cobalt", "teal_accent")),
            Triple(AvatarRace.DWARF, AvatarGender.FEMININE, AvatarBaseAppearance("honey", "twin_braids", "copper", "amber", "none", "explorer", "terracotta", "gold_accent")),
            Triple(AvatarRace.ORC, AvatarGender.MASCULINE, AvatarBaseAppearance("orc_moss", "warrior_topknot", "obsidian", "crimson_eye", "full_beard", "ranger", "slate", "crimson_accent")),
            Triple(AvatarRace.KITSUNE, AvatarGender.FEMININE, AvatarBaseAppearance("porcelain", "double_buns", "crimson", "gold_glow", "none", "scholar", "ochre", "ivory_accent")),
            Triple(AvatarRace.TIEFLING, AvatarGender.FEMININE, AvatarBaseAppearance("tiefling_crimson", "bob_cut", "indigo", "amethyst", "none", "ranger", "plum", "indigo_accent")),
        )

        for ((race, gender, appearance) in sampleTraits) {
            val root = AvatarPayloadSerializer.toViewerJsonObject(
                AvatarConfig(race = race, gender = gender, baseAppearance = appearance),
                level = 1,
            )
            assertEquals(race.id, root.getString("race"))
            assertEquals(gender.id, root.getString("gender"))

            val app = root.getJSONObject("appearance")
            assertEquals(appearance.skinToneId, app.getString("skinToneId"))
            assertEquals(AvatarCatalog.skinToneOrDefault(appearance.skinToneId).hexColor, app.getString("skinColor"))
            assertEquals(appearance.hairStyleId, app.getString("hairStyleId"))
            assertEquals(appearance.hairColorId, app.getString("hairColorId"))
            assertEquals(AvatarCatalog.hairColorOrDefault(appearance.hairColorId).hexColor, app.getString("hairColor"))
            assertEquals(appearance.eyeColorId, app.getString("eyeColorId"))
            assertEquals(AvatarCatalog.eyeColorOrDefault(appearance.eyeColorId).hexColor, app.getString("eyeColor"))
            assertEquals(appearance.facialHairId, app.getString("facialHairId"))
            assertEquals(appearance.baseOutfitStyleId, app.getString("baseOutfitStyleId"))
            assertEquals(appearance.baseOutfitColorId, app.getString("baseOutfitColorId"))
            assertEquals(
                AvatarCatalog.baseOutfitColorOrDefault(appearance.baseOutfitColorId).hexColor,
                app.getString("baseOutfitColor"),
            )
            assertEquals(appearance.accentColorId, app.getString("accentColorId"))
            assertEquals(
                AvatarCatalog.accentColorOrDefault(appearance.accentColorId).hexColor,
                app.getString("accentColor"),
            )
            assertTrue(hexColorRegex.matches(app.getString("skinColor")))
            assertTrue(hexColorRegex.matches(app.getString("hairColor")))
            assertTrue(hexColorRegex.matches(app.getString("eyeColor")))
            assertTrue(hexColorRegex.matches(app.getString("baseOutfitColor")))
            assertTrue(hexColorRegex.matches(app.getString("accentColor")))
        }
    }

    @Test
    fun toViewerJsonSerializesValidEquippedSlotsAndDropsCrossSlotEquipmentIds() {
        val validEquipped = AvatarConfig(
            race = AvatarRace.ELF,
            gender = AvatarGender.FEMININE,
            equipment = AvatarEquipment(
                headId = "head_royal_crown",
                outfitId = "outfit_archmage_robes",
                backId = "back_floating_grimoire",
                handId = "hand_arcane_staff",
            ),
        )
        val eqJson = AvatarPayloadSerializer.toViewerJsonObject(validEquipped, level = 15).getJSONObject("equipment")
        assertEquals("head_royal_crown", eqJson.getString("head"))
        assertEquals("outfit_archmage_robes", eqJson.getString("outfit"))
        assertEquals("back_floating_grimoire", eqJson.getString("back"))
        assertEquals("hand_arcane_staff", eqJson.getString("hand"))

        val crossSlot = AvatarConfig(
            equipment = AvatarEquipment(
                headId = "hand_arcane_staff",
                outfitId = "head_royal_crown",
                backId = "outfit_archmage_robes",
                handId = "back_floating_grimoire",
            ),
        )
        val sanitizedJson = AvatarPayloadSerializer.toViewerJsonObject(crossSlot, level = 15).getJSONObject("equipment")
        assertTrue(sanitizedJson.isNull("head"))
        assertTrue(sanitizedJson.isNull("outfit"))
        assertTrue(sanitizedJson.isNull("back"))
        assertTrue(sanitizedJson.isNull("hand"))

        val customScene = AvatarPayloadSerializer.toViewerJsonObject(
            AvatarConfig(scene = AvatarSceneConfig("lothlorien_glade", "elven_sunset")),
            level = 1,
        ).getJSONObject("scene")
        assertEquals("lothlorien_glade", customScene.getString("groundStyleId"))
        assertEquals("elven_sunset", customScene.getString("backdropStyleId"))

        val invalidScene = AvatarPayloadSerializer.toViewerJsonObject(
            AvatarConfig(scene = AvatarSceneConfig("../bad_ground", "bad_sky")),
            level = 1,
        ).getJSONObject("scene")
        assertEquals(AvatarCatalog.DEFAULT_GROUND_STYLE_ID, invalidScene.getString("groundStyleId"))
        assertEquals(AvatarCatalog.DEFAULT_BACKDROP_STYLE_ID, invalidScene.getString("backdropStyleId"))
    }

    @Test
    fun buildUpdateAvatarScriptEscapesControlCharsQuotesAndUnicodeLineSeparators() {
        val raw = "{\"race\":\"HUMAN\",\"note\":\"line1\nline2\r'single'\\\"double\\\"\\\\</script>\"); alert(1);//\u2028sep\u2029end\"}"
        val script = AvatarPayloadSerializer.buildUpdateAvatarScript(raw)

        assertTrue(script.startsWith("window.updateAvatarState("))
        assertTrue(script.endsWith(")"))
        assertFalse("Script must not contain raw LF", script.contains('\n'))
        assertFalse("Script must not contain raw CR", script.contains('\r'))
        assertFalse("Script must not contain raw U+2028", script.contains('\u2028'))
        assertFalse("Script must not contain raw U+2029", script.contains('\u2029'))
        assertTrue("Script must escape U+2028", script.contains("\\u2028"))
        assertTrue("Script must escape U+2029", script.contains("\\u2029"))

        val quotedArg = script.removePrefix("window.updateAvatarState(").removeSuffix(")")
        val decoded = JSONArray("[$quotedArg]").getString(0)
        assertEquals(raw, decoded)
    }

    @Test
    fun viewerAssetPolicyAllowsOnlyExactGardenLocalGetAssetsAndBlocksSpoofingOrEncodedPaths() {
        val entry = URI(AvatarViewerAssetPolicy.ENTRY_URL)
        assertEquals(
            "garden3d/avatar_viewer.html",
            AvatarViewerAssetPolicy.resolveAssetPath(
                method = "GET",
                scheme = entry.scheme,
                encodedAuthority = entry.rawAuthority,
                encodedPath = entry.rawPath,
                encodedQuery = entry.rawQuery,
            ),
        )

        for (rel in AvatarViewerAssetPolicy.ALLOWED_RELATIVE_PATHS) {
            assertEquals(
                "garden3d/$rel",
                AvatarViewerAssetPolicy.resolveAssetPath(
                    method = "GET",
                    scheme = "https",
                    encodedAuthority = "garden.local",
                    encodedPath = "/$rel",
                    encodedQuery = null,
                ),
            )
        }

        assertEquals(
            "garden3d/avatar_viewer.html",
            AvatarViewerAssetPolicy.resolveAssetPath("get", "HTTPS", "GARDEN.LOCAL", "/avatar_viewer.html", null),
        )

        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("POST", "https", "garden.local", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("HEAD", "https", "garden.local", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "http", "garden.local", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "file", "garden.local", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "evil.example", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "sub.garden.local", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local.evil.com", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local:8443", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "attacker@garden.local", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/avatar_viewer.html", "v=1"))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/avatar_viewer.html", ""))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/%61vatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/lib%2fOrbitControls.js", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/%2e%2e/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/../SOUND_LICENSES.md", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/lib/../../etc/passwd", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/..\\avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/./avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "//avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/avatar_viewer.html/", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/AVATAR_VIEWER.HTML", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/avatar_viewer.html\u0000", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", null, "garden.local", "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", null, "/avatar_viewer.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", null, null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/index.html", null))
        assertNull(AvatarViewerAssetPolicy.resolveAssetPath("GET", "https", "garden.local", "/unknown.js", null))
    }

    @Test
    fun responseHeadersIncludeNosniffForAllAssetsAndStrictCspForViewerHtml() {
        val htmlHeaders = AvatarViewerAssetPolicy.responseHeadersFor("garden3d/avatar_viewer.html")
        assertEquals("nosniff", htmlHeaders["X-Content-Type-Options"])
        assertEquals("no-cache", htmlHeaders["Cache-Control"])
        val csp = htmlHeaders["Content-Security-Policy"]!!
        assertTrue(csp.contains("default-src 'none'"))
        assertTrue(csp.contains("connect-src 'none'"))
        assertTrue(csp.contains("object-src 'none'"))
        assertTrue(csp.contains("frame-src 'none'"))
        assertTrue(csp.contains("worker-src 'none'"))
        assertTrue(csp.contains("frame-ancestors 'none'"))
        assertTrue(csp.contains(AvatarViewerAssetPolicy.IMPORTMAP_CSP_HASH))
        val scriptDirective = csp.split(";").first { it.trim().startsWith("script-src") }
        assertFalse(scriptDirective.contains("'unsafe-inline'"))
        assertFalse(scriptDirective.contains("'unsafe-eval'"))

        val jsHeaders = AvatarViewerAssetPolicy.responseHeadersFor("garden3d/avatar_viewer.js")
        assertEquals("nosniff", jsHeaders["X-Content-Type-Options"])
        assertNull(jsHeaders["Content-Security-Policy"])
    }

    @Test
    fun viewerStateReducerSanitizesTruncatesReasonsAndLocksFallbackWithoutRetries() {
        val ready = reduceAvatarViewerState(AvatarViewerState.Loading, AvatarViewerEvent.SceneReady)
        assertEquals(AvatarViewerState.Ready, ready)
        assertEquals(AvatarViewerState.Ready, reduceAvatarViewerState(ready, AvatarViewerEvent.SceneReady))
        assertEquals(AvatarViewerState.Ready, reduceAvatarViewerState(ready, AvatarViewerEvent.LoadTimeout))

        val contextLost = reduceAvatarViewerState(ready, AvatarViewerEvent.WebGLError("  webglcontextlost  "))
        assertEquals(AvatarViewerState.Fallback("webglcontextlost", unexpected = false), contextLost)
        assertEquals(contextLost, reduceAvatarViewerState(contextLost, AvatarViewerEvent.SceneReady))
        assertEquals(contextLost, reduceAvatarViewerState(contextLost, AvatarViewerEvent.LoadTimeout))
        assertEquals(contextLost, reduceAvatarViewerState(contextLost, AvatarViewerEvent.WebGLError("other", unexpected = true)))

        val timedOut = reduceAvatarViewerState(AvatarViewerState.Loading, AvatarViewerEvent.LoadTimeout)
        assertEquals(AvatarViewerState.Fallback("timeout", unexpected = false), timedOut)
        assertEquals(timedOut, reduceAvatarViewerState(timedOut, AvatarViewerEvent.SceneReady))

        val blankReason = reduceAvatarViewerState(AvatarViewerState.Loading, AvatarViewerEvent.WebGLError("  \r\n\t  "))
        assertEquals(AvatarViewerState.Fallback("webgl_error", unexpected = false), blankReason)

        val nullReason = reduceAvatarViewerState(AvatarViewerState.Loading, AvatarViewerEvent.WebGLError(null))
        assertEquals(AvatarViewerState.Fallback("webgl_error", unexpected = false), nullReason)

        val injected = reduceAvatarViewerState(
            AvatarViewerState.Loading,
            AvatarViewerEvent.WebGLError("err\r\nFAKE_LOG\u001b[31mred", unexpected = true),
        ) as AvatarViewerState.Fallback
        assertTrue(injected.unexpected)
        assertFalse(injected.reason.contains('\n'))
        assertFalse(injected.reason.contains('\r'))
        assertFalse(injected.reason.contains('\u001b'))
        assertEquals("err FAKE_LOG _31mred", injected.reason)

        val oversized = sanitizeWebGLErrorReason("a".repeat(250))
        assertEquals(120, oversized.length)
    }

    @Test
    fun touchArbiterHandlesSubSlopNegativeDeltaDiagonalThresholdAndStickyLocks() {
        val arbiter = AvatarOrbitTouchArbiter(touchSlop = 24)

        // Sub-slop movements remain UNDECIDED
        assertFalse(arbiter.onDown(200f, 300f))
        assertFalse(arbiter.onMove(210f, 312f))
        assertEquals(AvatarOrbitTouchArbiter.AxisLock.UNDECIDED, arbiter.axisLock)

        // Negative-delta vertical drag yields sticky vertical scroll even across subsequent horizontal drift
        assertFalse(arbiter.onMove(192f, 268f)) // dy=32 > 24 and 32 > 8*1.2=9.6
        assertEquals(AvatarOrbitTouchArbiter.AxisLock.VERTICAL, arbiter.axisLock)
        assertFalse(arbiter.onMove(140f, 265f)) // large horizontal drift must stay VERTICAL
        assertEquals(AvatarOrbitTouchArbiter.AxisLock.VERTICAL, arbiter.axisLock)
        assertFalse(arbiter.onUpOrCancel())
        assertEquals(AvatarOrbitTouchArbiter.AxisLock.UNDECIDED, arbiter.axisLock)

        // Leftward (negative dx) swipe locks HORIZONTAL
        assertFalse(arbiter.onDown(200f, 300f))
        assertTrue(arbiter.onMove(164f, 306f)) // dx=36 > 24, dy=6
        assertEquals(AvatarOrbitTouchArbiter.AxisLock.HORIZONTAL, arbiter.axisLock)
        assertTrue(arbiter.onMove(160f, 420f)) // later vertical drift stays HORIZONTAL
        assertEquals(AvatarOrbitTouchArbiter.AxisLock.HORIZONTAL, arbiter.axisLock)
        assertFalse(arbiter.onUpOrCancel())

        // Diagonal drag where dy > touchSlop but dy <= dx * 1.2f locks HORIZONTAL
        assertFalse(arbiter.onDown(200f, 300f))
        assertTrue(arbiter.onMove(230f, 330f)) // dx=30 > 24, dy=30 <= 36 -> HORIZONTAL
        assertEquals(AvatarOrbitTouchArbiter.AxisLock.HORIZONTAL, arbiter.axisLock)
        assertFalse(arbiter.onUpOrCancel())
    }
}
