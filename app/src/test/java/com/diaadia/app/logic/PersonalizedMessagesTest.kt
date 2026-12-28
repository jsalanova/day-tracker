package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalizedMessagesTest {
    private val start = monday(20000)

    @Test fun adaptsToMilestonesDifficultiesComebacksAndProgress() {
        val build = Habit(1, "Leer", "📚", 1, target = 1, createdAt = start)
        val reduce = Habit(2, "Azúcar", "🍬", 2, target = 1, goalType = GoalType.MAXIMUM, createdAt = start)

        // Sin hábitos -> frase diaria normal
        assertEquals(quoteFor(start), personalizedDailyMessage(start, emptyList()))

        // Hito de 3 días seguidos
        val milestoneStats = computeStats(build, listOf(Entry(1, start, 1), Entry(1, start + 1, 1), Entry(1, start + 2, 1)), start + 2)
        assertTrue(personalizedDailyMessage(start + 2, listOf(milestoneStats)).contains("Leer"))
        assertTrue(personalizedHabitMessage(milestoneStats)!!.contains("3 días"))

        // Límite superado hoy -> tono amable
        val exceededStats = computeStats(reduce, listOf(Entry(2, start, 3)), start)
        assertTrue(personalizedDailyMessage(start, listOf(exceededStats)).isNotBlank())
        assertTrue(personalizedHabitMessage(exceededStats)!!.contains("límite"))

        // Ayer fallado y hoy cumplido -> mensaje de regreso
        val comebackStats = computeStats(build, listOf(Entry(1, start + 1, 1)), start + 1)
        val habitMsg = personalizedHabitMessage(comebackStats)
        assertNotNull(habitMsg)
        assertTrue(habitMsg!!.contains("retomado"))

        // A 1 día del próximo hito (racha 2 -> próximo hito 3)
        val nearMilestone = computeStats(build, listOf(Entry(1, start, 1), Entry(1, start + 1, 1)), start + 2)
        assertTrue(personalizedHabitMessage(nearMilestone)!!.contains("1 día"))
    }
}
