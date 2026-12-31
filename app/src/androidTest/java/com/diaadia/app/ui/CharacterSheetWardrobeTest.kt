package com.diaadia.app.ui

import android.content.Context
import android.webkit.ValueCallback
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.logic.AvatarBaseAppearance
import com.diaadia.app.logic.AvatarCatalog
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarGender
import com.diaadia.app.logic.AvatarRace
import com.diaadia.app.logic.AvatarSceneConfig
import com.diaadia.app.logic.RpgProfile
import com.diaadia.app.logic.buildCharacterSheet
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.observeRpgProfile
import com.diaadia.app.logic.rpgProfile
import com.diaadia.app.logic.saveRpgProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class CharacterSheetWardrobeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun starterSheet() = buildCharacterSheet(
        activeStats = emptyList(),
        today = 20_000L,
    )

    private class ScriptSpyWebView(ctx: Context) : AvatarOrbitWebView(ctx) {
        val scripts = CopyOnWriteArrayList<String>()

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            scripts.add(script)
            resultCallback?.onReceiveValue("null")
        }
    }

    @Test
    fun wardrobePinsViewerWhileScrollingAppliesAutoRaceTraitsPushesLiveJsAndSaves() {
        val sheet = starterSheet()
        var profile by mutableStateOf(
            RpgProfile(
                name = "Lira",
                avatar = "🧙",
                alignment = "Sabio Sereno",
            ),
        )
        var savedConfig: AvatarConfig? = null
        var webViewCreations = 0
        var spyWebView: ScriptSpyWebView? = null
        var capturedHandle: AvatarWebViewHandle? = null

        composeRule.setContent {
            MaterialTheme {
                // Compact phone viewport: pinned 3D viewer must remain visible while scrolling Wardrobe!
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    CharacterSheetContent(
                        profile = profile,
                        sheet = sheet,
                        onBack = {},
                        onEditProfile = {},
                        onSaveAvatarConfig = { next ->
                            savedConfig = next
                            profile = profile.withAvatarConfig(next)
                        },
                        onCreateHabit = {},
                        onOpenHabit = {},
                        avatarViewerSlot = { params ->
                            Avatar3DViewer(
                                config = params.config,
                                fallbackAvatar = params.fallbackAvatar,
                                heroLevel = params.heroLevel,
                                overrideState = params.stickyFallback,
                                onEditFallback = params.onEditFallback,
                                onFallback = params.onFallback,
                                timeoutMs = 30_000L,
                                webViewHandleFactory = { ctx, onReady, onError ->
                                    webViewCreations++
                                    createAvatarWebViewHandle(
                                        ctx = ctx,
                                        onReady = onReady,
                                        onError = onError,
                                        loadEntryUrl = false,
                                        webViewBuilder = { ScriptSpyWebView(it).also { spyWebView = it } },
                                    ).also { capturedHandle = it }
                                },
                                modifier = params.modifier,
                            )
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        capturedHandle!!.bridge.onSceneReady()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.any { it.contains("HUMAN") }
        }

        // Open Wardrobe: movableContentOf keeps the exact same WebView alive (webViewCreations stays 1!)
        composeRule.onNodeWithText("Personalizar aspecto").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Identidad y Raza").assertIsDisplayed()
        composeRule.onNodeWithText("Género").assertIsDisplayed()
        composeRule.onNodeWithText("Raza del personaje").assertIsDisplayed()
        assertEquals(1, webViewCreations)

        // Switching to Enano auto-applies honey skin & dwarf_braided beard live via evaluateJavascript
        composeRule.onNodeWithText("Enano").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().let {
                it.contains("DWARF") && it.contains("MASCULINE") && it.contains("honey") && it.contains("dwarf_braided")
            }
        }

        // Switching to Femenino automatically clears beard to none while keeping Enano
        composeRule.onNodeWithText("Femenino").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().let {
                it.contains("DWARF") && it.contains("FEMININE") && it.contains("\\\"facialHairId\\\":\\\"none\\\"")
            }
        }

        // Switching to Kitsune auto-applies porcelain skin + clarifies distinction from garden fox companion
        composeRule.onNodeWithText("Kitsune").performClick()
        composeRule.onNodeWithText("acompañante del jardín", substring = true).assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().let {
                it.contains("KITSUNE") && it.contains("FEMININE") && it.contains("porcelain")
            }
        }

        // Scroll Wardrobe down through skin, eye color, hair, hair color, facial hair, outfit style, tunic color, accent & Save
        val wardrobeList = composeRule.onNodeWithTag("wardrobe_list")
        wardrobeList.performScrollToNode(hasText("Tono de piel", substring = true))
        composeRule.onNodeWithContentDescription("Tono de piel: Marfil cálido").performClick()
        wardrobeList.performScrollToNode(hasText("Color de ojos", substring = true))
        composeRule.onNodeWithContentDescription("Color de ojos: Esmeralda").performClick()
        wardrobeList.performScrollToNode(hasText("Moños dobles"))
        composeRule.onNodeWithText("Moños dobles").performClick()
        wardrobeList.performScrollToNode(hasText("Color de pelo", substring = true))
        composeRule.onNodeWithContentDescription("Color de pelo: Fuego kitsune").performClick()
        wardrobeList.performScrollToNode(hasText("Barba y vello facial"))
        composeRule.onNodeWithText("Perilla aventurera").performClick()
        wardrobeList.performScrollToNode(hasText("Ropa inicial"))
        composeRule.onNodeWithText("Erudito").performClick()
        wardrobeList.performScrollToNode(hasText("Color de túnica base", substring = true))
        composeRule.onNodeWithContentDescription("Túnica base: Ciruela arcana").performClick()
        wardrobeList.performScrollToNode(hasText("Color de acento", substring = true))
        composeRule.onNodeWithContentDescription("Color de acento: Oro miel").performClick()
        wardrobeList.performScrollToNode(hasText("Guardar aspecto"))

        // Even scrolled all the way to the bottom on 360x640dp, the pinned 3D viewer is STILL visible & single-instance!
        composeRule.onNodeWithContentDescription("Visor interactivo 3D del personaje").assertIsDisplayed()
        assertEquals(1, webViewCreations)

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().let {
                it.contains("KITSUNE") &&
                    it.contains("FEMININE") &&
                    it.contains("warm_light") &&
                    it.contains("emerald") &&
                    it.contains("double_buns") &&
                    it.contains("stubble_goatee") &&
                    it.contains("crimson") &&
                    it.contains("scholar") &&
                    it.contains("plum") &&
                    it.contains("gold_accent")
            }
        }

        composeRule.onNodeWithText("Guardar aspecto").performClick()

        val expected = AvatarConfig(
            race = AvatarRace.KITSUNE,
            gender = AvatarGender.FEMININE,
            baseAppearance = AvatarBaseAppearance(
                skinToneId = "warm_light",
                hairStyleId = "double_buns",
                hairColorId = "crimson",
                eyeColorId = "emerald",
                facialHairId = "stubble_goatee",
                baseOutfitStyleId = "scholar",
                baseOutfitColorId = "plum",
                accentColorId = "gold_accent",
            ),
        )
        assertEquals(expected, savedConfig)
        assertEquals("Lira", profile.name)
        assertEquals("🧙", profile.avatar)
        assertEquals("Sabio Sereno", profile.alignment)
        assertEquals(expected, profile.avatarConfig)

        // Cancel discards temporary Orc draft and pushes saved Kitsune payload back to WebView
        composeRule.onNodeWithText("Personalizar aspecto").performClick()
        composeRule.onNodeWithText("Orco").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().contains("ORC") && spyWebView!!.scripts.last().contains("orc_moss")
        }
        wardrobeList.performScrollToNode(hasText("Cancelar"))
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().contains("KITSUNE") && spyWebView!!.scripts.last().contains("stubble_goatee")
        }
        assertEquals(1, webViewCreations)
    }

    @Test
    fun editHeroProfileDialogAndSharedPreferencesPreserveAvatarConfigAndHandleCorruptTypes() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = ctx.getSharedPreferences("rpg_profile", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        try {
            val saved = RpgProfile(
                name = "Thorin",
                avatar = "🛡️",
                alignment = "Disciplinado Legal",
                avatarConfig = AvatarConfig(
                    race = AvatarRace.DWARF,
                    gender = AvatarGender.FEMININE,
                    baseAppearance = AvatarBaseAppearance(
                        skinToneId = "bronze",
                        hairStyleId = "twin_braids",
                        hairColorId = "copper",
                        eyeColorId = "sapphire",
                        facialHairId = "none",
                        baseOutfitStyleId = "explorer",
                        baseOutfitColorId = "terracotta",
                        accentColorId = "gold_accent",
                    ),
                ),
            )
            assertTrue(ctx.saveRpgProfile(saved, commit = true))
            assertEquals(saved, ctx.rpgProfile())

            // Mount EditHeroProfileDialog wired to real observeRpgProfile + saveRpgProfile
            var observedProfile: RpgProfile? = null
            var dialogOpen by mutableStateOf(true)
            composeRule.setContent {
                val liveProfile by remember { ctx.observeRpgProfile() }.collectAsState(remember { ctx.rpgProfile() })
                observedProfile = liveProfile
                MaterialTheme {
                    if (dialogOpen) {
                        EditHeroProfileDialog(
                            current = liveProfile,
                            onDismiss = { dialogOpen = false },
                            onSave = { next ->
                                ctx.saveRpgProfile(next, commit = true)
                                dialogOpen = false
                            },
                        )
                    }
                }
            }

            composeRule.onNodeWithText("🔥").performClick()
            composeRule.onNodeWithText("Guardar").performClick()
            composeRule.waitUntil(timeoutMillis = 3_000L) { observedProfile?.avatar == "🔥" }

            val afterIdentityEdit = ctx.rpgProfile()
            assertEquals("🔥", afterIdentityEdit.avatar)
            assertEquals("Thorin", afterIdentityEdit.name)
            assertEquals(saved.avatarConfig, afterIdentityEdit.avatarConfig)

            // Inject both corrupt String values and wrong-typed Int/Boolean entries into SharedPreferences
            prefs.edit()
                .putInt(AvatarCatalog.PREF_RACE, 99)
                .putInt(AvatarCatalog.PREF_GENDER, 7)
                .putString(AvatarCatalog.PREF_HAIR_STYLE, "../invalid")
                .putBoolean(AvatarCatalog.PREF_EYE_COLOR, false)
                .putBoolean(AvatarCatalog.PREF_FACIAL_HAIR, true)
                .putString(AvatarCatalog.PREF_BASE_OUTFIT_STYLE, "god_robe")
                .putString(AvatarCatalog.PREF_BASE_OUTFIT_COLOR, "")
                .putString(AvatarCatalog.PREF_ACCENT_COLOR, "bad_accent")
                .commit()

            val recovered = ctx.rpgProfile()
            assertEquals("Thorin", recovered.name)
            assertEquals("🔥", recovered.avatar)
            assertEquals(AvatarRace.HUMAN, recovered.avatarConfig.race)
            assertEquals(AvatarGender.MASCULINE, recovered.avatarConfig.gender)
            assertEquals("bronze", recovered.avatarConfig.baseAppearance.skinToneId)
            assertEquals(AvatarCatalog.DEFAULT_HAIR_STYLE_ID, recovered.avatarConfig.baseAppearance.hairStyleId)
            assertEquals("copper", recovered.avatarConfig.baseAppearance.hairColorId)
            assertEquals(AvatarCatalog.DEFAULT_EYE_COLOR_ID, recovered.avatarConfig.baseAppearance.eyeColorId)
            assertEquals(AvatarCatalog.DEFAULT_FACIAL_HAIR_ID, recovered.avatarConfig.baseAppearance.facialHairId)
            assertEquals(AvatarCatalog.DEFAULT_BASE_OUTFIT_STYLE_ID, recovered.avatarConfig.baseAppearance.baseOutfitStyleId)
            assertEquals(AvatarCatalog.DEFAULT_BASE_OUTFIT_COLOR_ID, recovered.avatarConfig.baseAppearance.baseOutfitColorId)
            assertEquals(AvatarCatalog.DEFAULT_ACCENT_COLOR_ID, recovered.avatarConfig.baseAppearance.accentColorId)
        } finally {
            prefs.edit().clear().commit()
        }
    }

    @Test
    fun wardrobeEquipmentTabsShowNewBadgePreviewLockedItemsBlockingSaveAndEquipUnlocked() {
        val today = 20_500L
        val strHabit = Habit(id = 1L, name = "Pesas", emoji = "⚔️", color = 0, target = 1, createdAt = today - 50, rpgAttribute = RpgAttribute.STR)
        val highSheet = buildCharacterSheet(
            activeStats = listOf(computeStats(strHabit, (0..30).map { d -> Entry(1L, today - d, 1) }, today)),
            unlockedBadgesCount = 6,
            today = today,
        )
        var profile by mutableStateOf(RpgProfile(name = "Kael"))
        var spyWebView: ScriptSpyWebView? = null
        var capturedHandle: AvatarWebViewHandle? = null

        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    CharacterSheetContent(
                        profile = profile,
                        sheet = highSheet,
                        onBack = {},
                        onEditProfile = {},
                        onSaveAvatarConfig = { next -> profile = profile.withAvatarConfig(next) },
                        onMarkUnlocksSeen = { seen -> profile = profile.withSeenUnlockIds(profile.seenUnlockIds + seen) },
                        onCreateHabit = {},
                        onOpenHabit = {},
                        avatarViewerSlot = { params ->
                            Avatar3DViewer(
                                config = params.config,
                                fallbackAvatar = params.fallbackAvatar,
                                heroLevel = params.heroLevel,
                                overrideState = params.stickyFallback,
                                onEditFallback = params.onEditFallback,
                                onFallback = params.onFallback,
                                timeoutMs = 30_000L,
                                webViewHandleFactory = { ctx, onReady, onError ->
                                    createAvatarWebViewHandle(
                                        ctx = ctx,
                                        onReady = onReady,
                                        onError = onError,
                                        loadEntryUrl = false,
                                        webViewBuilder = { ScriptSpyWebView(it).also { spyWebView = it } },
                                    ).also { capturedHandle = it }
                                },
                                modifier = params.modifier,
                            )
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        capturedHandle!!.bridge.onSceneReady()

        // New unlocks badge appears before opening Wardrobe, then clears once opened!
        composeRule.onNodeWithText("nuevo", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Personalizar aspecto").performClick()
        assertTrue(profile.seenUnlockIds.contains("hand_iron_greatsword"))

        // Switch to Mano tab: equip unlocked Mandoble de Hierro, then preview locked Báculo de Loto
        composeRule.onNodeWithTag("wardrobe_tabs").performScrollToNode(hasText("Mano", substring = true))
        composeRule.onNodeWithText("Mano", substring = true).performClick()
        composeRule.onNodeWithText("Mandoble de Hierro").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().contains("hand_iron_greatsword")
        }

        val list = composeRule.onNodeWithTag("wardrobe_list")
        list.performScrollToNode(hasText("Báculo de Loto"))
        composeRule.onNodeWithText("Báculo de Loto").performClick()

        // Locked item shows exact requirement, previews live in 3D, and DISABLES Save!
        composeRule.onNodeWithText("Requiere Sabiduría 11", substring = true).assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().contains("hand_lotus_staff")
        }
        list.performScrollToNode(hasText("Guardar aspecto"))
        composeRule.onNodeWithText("Guardar aspecto").assertIsNotEnabled()

        // Clearing preview restores unlocked draft (Mandoble de Hierro) and re-enables Save!
        composeRule.onNodeWithText("Quitar").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().contains("hand_iron_greatsword")
        }
        composeRule.onNodeWithText("Guardar aspecto").assertIsEnabled().performClick()
        assertEquals("hand_iron_greatsword", profile.avatarConfig.equipment.handId)
    }

    @Test
    fun wardrobeSceneryTabSwitchesMiddleEarthGroundsAndBackdropsLiveWithoutRecreatingWebView() {
        val sheet = starterSheet()
        var profile by mutableStateOf(RpgProfile(name = "Arwen"))
        var webViewCreations = 0
        var spyWebView: ScriptSpyWebView? = null
        var capturedHandle: AvatarWebViewHandle? = null

        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    CharacterSheetContent(
                        profile = profile,
                        sheet = sheet,
                        onBack = {},
                        onEditProfile = {},
                        onSaveAvatarConfig = { next -> profile = profile.withAvatarConfig(next) },
                        onCreateHabit = {},
                        onOpenHabit = {},
                        avatarViewerSlot = { params ->
                            Avatar3DViewer(
                                config = params.config,
                                fallbackAvatar = params.fallbackAvatar,
                                heroLevel = params.heroLevel,
                                overrideState = params.stickyFallback,
                                onEditFallback = params.onEditFallback,
                                onFallback = params.onFallback,
                                timeoutMs = 30_000L,
                                webViewHandleFactory = { ctx, onReady, onError ->
                                    webViewCreations++
                                    createAvatarWebViewHandle(
                                        ctx = ctx,
                                        onReady = onReady,
                                        onError = onError,
                                        loadEntryUrl = false,
                                        webViewBuilder = { ScriptSpyWebView(it).also { spyWebView = it } },
                                    ).also { capturedHandle = it }
                                },
                                modifier = params.modifier,
                            )
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        capturedHandle!!.bridge.onSceneReady()

        composeRule.onNodeWithText("Personalizar aspecto").performClick()
        composeRule.onNodeWithText("Escenario").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Escenario 3D · Tierra Media").assertIsDisplayed()

        val list = composeRule.onNodeWithTag("wardrobe_list")
        list.performScrollToNode(hasText("Losas de Rivendel"))
        composeRule.onNodeWithText("Losas de Rivendel").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().contains("rivendell_flagstones")
        }

        list.performScrollToNode(hasText("Noche Estrellada de Tierra Media"))
        composeRule.onNodeWithText("Noche Estrellada de Tierra Media").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.scripts.last().contains("rivendell_flagstones") &&
                spyWebView!!.scripts.last().contains("middle_earth_night")
        }

        list.performScrollToNode(hasText("Guardar aspecto"))
        composeRule.onNodeWithText("Guardar aspecto").assertIsEnabled().performClick()
        assertEquals(
            AvatarSceneConfig("rivendell_flagstones", "middle_earth_night"),
            profile.avatarConfig.scene,
        )
        assertEquals(1, webViewCreations)
    }
}
