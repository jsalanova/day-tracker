package com.diaadia.app.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.diaadia.app.logic.GardenStyle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GardenHeroVisibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gardenSettingsTogglePersistsShowHeroInGardenAcrossSessions() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = ctx.getSharedPreferences("garden_style", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        try {
            assertTrue("showHeroInGarden should be enabled by default", ctx.gardenStyle().showHeroInGarden)

            var open by mutableStateOf(true)
            var currentStyle by mutableStateOf(ctx.gardenStyle())

            composeRule.setContent {
                MaterialTheme {
                    if (open) {
                        GardenCustomizerSheet(
                            initial = currentStyle,
                            totalPoints = 50,
                            unlockedBlooms = emptySet(),
                            companionDisplayName = "Kitsune",
                            onRenameCompanion = {},
                            dismiss = { open = false },
                            save = { updated ->
                                ctx.saveGardenStyle(updated)
                                currentStyle = updated
                                open = false
                            },
                        )
                    }
                }
            }

            // Switch to Vida tab -> verify hero visibility switch -> turn OFF -> Apply
            composeRule.onNodeWithText("🦊 Vida").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Mostrar personaje en el Jardín 3D").assertIsDisplayed()
            composeRule.onNodeWithTag("show_hero_in_garden_switch").performClick()
            composeRule.onNodeWithText("Aplicar").performClick()

            assertFalse(currentStyle.showHeroInGarden)
            assertFalse(ctx.gardenStyle().showHeroInGarden)

            // Reopen and turn ON again -> Apply -> verify persisted true
            open = true
            composeRule.waitForIdle()
            composeRule.onNodeWithText("🦊 Vida").performClick()
            composeRule.onNodeWithTag("show_hero_in_garden_switch").performClick()
            composeRule.onNodeWithText("Aplicar").performClick()

            assertTrue(currentStyle.showHeroInGarden)
            assertTrue(ctx.gardenStyle().showHeroInGarden)
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
