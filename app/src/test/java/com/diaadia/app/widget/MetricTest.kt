package com.diaadia.app.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.logic.computeStats
import com.diaadia.app.ui.Palette
import com.diaadia.app.ui.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricTest {
    @Test fun fixedPalettesKeepTextReadableInAppAndWidgets() {
        fun checkContrast(palette: Palette, foreground: Color, background: Color) {
            val a = foreground.luminance()
            val b = background.luminance()
            val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
            assertTrue("${palette.label}: $foreground on $background ($ratio)", ratio >= 4.5f)
        }
        for (palette in Palette.entries.filter { it.mode != ThemeMode.SYSTEM }) {
            val scheme = palette.colors(palette.isDark(false))
            checkContrast(palette, scheme.onSurface, scheme.surfaceContainer)
            checkContrast(palette, scheme.onPrimary, scheme.primary)
            for (style in WidgetStyle.entries) {
                val widget = WidgetColors(palette.key, style, Palette.Rose)
                checkContrast(palette, widget.ink, widget.background)
                checkContrast(palette, widget.cardInk, widget.card)
            }
        }
    }

    @Test fun widgetUsesRecordedDaysAndKeepsTheLastSevenInOrder() {
        val habit = Habit(1, "Pantalla", "", 0, 2, GoalType.MAXIMUM, createdAt = 10)
        val stats = computeStats(habit, listOf(Entry(1, 10, 0), Entry(1, 11, 4), Entry(1, 16, 2)), 16)
        assertEquals("67 %", Metric.RATE.value(stats, false))
        assertEquals("1", Metric.ZEROS.value(stats, false))
        assertEquals("2", Metric.EXCESS.value(stats, false))
        assertEquals("2", Metric.MEAN.value(stats, false))
        assertEquals("❤️💔····❤️", Metric.WEEK.value(stats, true))
    }

    @Test fun modularWidgetConfigRoundTripsThroughPreferences() {
        val original = WidgetConfig(
            modular = true,
            blocks = listOf(WidgetBlock.HEADER, WidgetBlock.KPI, WidgetBlock.WEEK, WidgetBlock.HABITS, WidgetBlock.GARDEN, WidgetBlock.ACTIONS),
            kpis = listOf(WidgetKpi.AVG_ENDURANCE, WidgetKpi.ZEROS, WidgetKpi.TODAY_RATE),
            actions = listOf(WidgetQuickAction.MOMENT, WidgetQuickAction.GARDEN),
            customTitle = "Mi panel zen",
            theme = Palette.Kanagawa.key,
            style = WidgetStyle.GLASS,
            density = WidgetDensity.COMPACT,
            corner = WidgetCorner.SOFT,
            opacityPercent = 80,
            group = "Salud",
            onlyPending = true,
            showProgressBar = false,
            showElapsed = true,
            weekHabitId = 42L,
        )
        val prefs = mutablePreferencesOf()
        original.writeTo(prefs)
        val restored = WidgetConfig.fromPreferences(prefs)
        assertEquals(original, restored)
    }

    @Test fun legacyPreferencesDefaultToNonModularForBackwardsCompatibility() {
        val prefs = mutablePreferencesOf(
            metricKey to Metric.STREAK.name,
            themeKey to Palette.Nord.key,
            styleKey to WidgetStyle.SOLID.name,
        )
        val config = WidgetConfig.fromPreferences(prefs)
        assertFalse(config.modular)
        assertEquals(Metric.STREAK, config.metric)
        assertEquals(Palette.Nord.key, config.theme)
        assertEquals(WidgetStyle.SOLID, config.style)
    }

    @Test fun modularWidgetKpisAndWeekCellsComputeAccurately() {
        val today = 200L
        val water = Habit(1, "Agua", "💧", 0, target = 2, createdAt = today - 2)
        val coffee = Habit(2, "Café", "☕", 0, target = 2, goalType = GoalType.MAXIMUM, createdAt = today - 2, trackTimes = true)
        val s1 = computeStats(water, listOf(Entry(1, today - 1, 2), Entry(1, today, 2)), today)
        val s2 = computeStats(coffee, listOf(Entry(2, today - 1, 0), Entry(2, today, 1, eventTimes = listOf(8 * 60, 12 * 60))), today)
        val stats = listOf(s1, s2)

        assertEquals("100%", computeWidgetKpi(WidgetKpi.TODAY_RATE, stats, today, 15 * 60).value)
        assertEquals("2d", computeWidgetKpi(WidgetKpi.BEST_STREAK, stats, today, 15 * 60).value)
        assertEquals("1", computeWidgetKpi(WidgetKpi.ZEROS, stats, today, 15 * 60).value)
        assertEquals("0", computeWidgetKpi(WidgetKpi.PENDING_COUNT, stats, today, 15 * 60).value)
        assertEquals("4 h", computeWidgetKpi(WidgetKpi.AVG_ENDURANCE, stats, today, 15 * 60).value)

        val cells = computeWidgetWeekCells(stats, -1L, today, hearts = false)
        assertEquals(7, cells.size)
        assertTrue(cells.last().isToday)
        assertEquals("✓", cells.last().symbol)
    }
}
