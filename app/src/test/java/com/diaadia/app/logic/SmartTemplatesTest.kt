package com.diaadia.app.logic

import com.diaadia.app.data.GoalType
import com.diaadia.app.data.TrackingMode
import org.junit.Assert.*
import org.junit.Test

class SmartTemplatesTest {
    @Test fun catalogCoversAllCategoriesWithUniqueValidTemplates() {
        val all = SmartTemplateCatalog.ALL
        assertTrue(all.size >= 40)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        for (cat in TemplateCategory.entries) {
            assertTrue("Missing templates for $cat", all.any { it.category == cat })
        }
        for (tpl in all) {
            assertTrue(tpl.name.isNotBlank())
            assertTrue(tpl.summary.isNotBlank())
            assertTrue(tpl.badges().isNotEmpty())
            val habit = tpl.toHabit(20_000L)
            assertEquals(tpl.name, habit.name)
            assertEquals(tpl.mode, habit.trackingMode)
            if (tpl.mode == TrackingMode.STRENGTH) {
                assertTrue(habit.workoutPlans.isNotEmpty())
            }
            if (tpl.goalType == GoalType.MAXIMUM) {
                assertTrue(habit.tracksEventTimes)
            }
        }
    }

    @Test fun filterMatchesByCategoryAndKeywords() {
        val cardio = SmartTemplateCatalog.filter("running", null)
        assertTrue(cardio.any { it.id == "running" })

        val reduce = SmartTemplateCatalog.filter("", TemplateCategory.REDUCE)
        assertTrue(reduce.size >= 5)
        assertTrue(reduce.all { it.category == TemplateCategory.REDUCE })

        val alcohol = SmartTemplateCatalog.filter("vino", TemplateCategory.REDUCE)
        assertEquals(listOf("reduce_alcohol"), alcohol.map { it.id })

        val books = SmartTemplateCatalog.filter("páginas", TemplateCategory.LEARNING)
        assertEquals(listOf("read_pages"), books.map { it.id })
    }
}
