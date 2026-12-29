package com.diaadia.app.logic

import com.diaadia.app.data.ExercisePlan
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.data.Template
import com.diaadia.app.data.TemplateExtraConfig
import com.diaadia.app.data.TimeOfDay
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.WorkoutPlan
import com.diaadia.app.data.parseExtraConfig
import org.junit.Assert.*
import org.junit.Test

class SmartTemplatesTest {

    @Test
    fun accentInsensitiveSearchMatchesSpanishQueriesWithoutDiacritics() {
        val cafe = SmartTemplateCatalog.filter("cafe", null)
        assertTrue("Expected cafeína template", cafe.any { it.id == "reduce_coffee" })

        val sueno = SmartTemplateCatalog.filter("sueno", null)
        assertTrue("Expected sueño template", sueno.any { it.id == "sleep_good" || it.id == "sleep_hours" })

        val paginas = SmartTemplateCatalog.filter("paginas", null)
        assertTrue("Expected leer páginas template", paginas.any { it.id == "read_pages" })

        val azucar = SmartTemplateCatalog.filter("azucar", null)
        assertTrue("Expected azúcar template", azucar.any { it.id == "reduce_sugar" })

        val ansiedad = SmartTemplateCatalog.filter("ansiedad", null)
        assertTrue("Expected anti-anxiety templates", ansiedad.size >= 3)
    }

    @Test
    fun mechanicFiltersReturnAccurateSubsets() {
        val reduce = SmartTemplateCatalog.filter("", null, mechanic = TemplateMechanicFilter.REDUCE)
        assertTrue(reduce.isNotEmpty() && reduce.all { it.goalType == GoalType.MAXIMUM })

        val timer = SmartTemplateCatalog.filter("", null, mechanic = TemplateMechanicFilter.TIMER)
        assertTrue(timer.isNotEmpty() && timer.all { it.timerMinutes > 0 })

        val routine = SmartTemplateCatalog.filter("", null, mechanic = TemplateMechanicFilter.ROUTINE)
        assertTrue(routine.isNotEmpty() && routine.all { it.subtasks.isNotEmpty() || it.workoutPlans.isNotEmpty() || it.projectTarget > 0 })

        val quickTap = SmartTemplateCatalog.filter("", null, mechanic = TemplateMechanicFilter.QUICK_TAP)
        assertTrue(quickTap.isNotEmpty() && quickTap.all { it.target == 1 && it.unit.isBlank() && it.subtasks.isEmpty() })
    }

    @Test
    fun suggestForNameDetectsCommonHabits() {
        assertEquals("running", SmartTemplateCatalog.suggestForName("correr")?.id)
        assertEquals("water_glasses", SmartTemplateCatalog.suggestForName("beber agua")?.id)
        assertEquals("meditate", SmartTemplateCatalog.suggestForName("meditar")?.id)
        assertNull(SmartTemplateCatalog.suggestForName("ab"))
    }

    @Test
    fun catalogHasUniqueIdsAndValidPackReferences() {
        val ids = SmartTemplateCatalog.ALL.map { it.id }
        assertEquals("Template IDs must be unique", ids.size, ids.toSet().size)
        SmartTemplateCatalog.PACKS.forEach { pack ->
            assertTrue("Pack ${pack.id} must have templates", pack.templateIds.isNotEmpty())
            pack.templateIds.forEach { tid ->
                assertNotNull("Missing template $tid in pack ${pack.id}", SmartTemplateCatalog.byId(tid))
            }
        }
    }

    @Test
    fun userTemplateExtraConfigRoundTripsCleanly() {
        val extra = TemplateExtraConfig(
            mode = TrackingMode.STRENGTH,
            scale = 10,
            step = 5,
            timeOfDay = TimeOfDay.EVENING,
            cue = "Al salir del trabajo",
            everyNDays = 2,
            timerMinutes = 45,
            trackTimes = true,
            subtasks = listOf("Calentar", "Estirar"),
            projectName = "Reto 100",
            projectTarget = 1000,
            workoutPlans = listOf(WorkoutPlan("Día A", listOf(ExercisePlan("Press", 4, 8, 400)))),
            rpgAttribute = RpgAttribute.STR,
        )
        val tpl = Template(
            name = "Mi rutina",
            emoji = "🏋️",
            color = 0xFF5C6BC0,
            target = 10,
            goalType = GoalType.MINIMUM,
            unit = "sesión",
            extraConfig = extra.toJson(),
        )
        assertEquals(extra, tpl.parseExtraConfig())
    }

    @Test
    fun realisticTemplatesPreserveWeeklyDomainWorkdaysCostsAndTimedExercises() {
        val today = 20_000L
        val running = SmartTemplateCatalog.byId("running")!!.toHabit(today)
        assertEquals(GoalType.WEEKLY, running.goalType)
        assertEquals(3, running.target)
        assertEquals("km", running.unit)
        assertEquals(10, running.decimalScale)
        assertEquals(TrackingMode.CARDIO, running.trackingMode)

        val strength = SmartTemplateCatalog.byId("strength_upper_lower")!!.toHabit(today)
        assertEquals(GoalType.WEEKLY, strength.goalType)
        assertEquals(4, strength.target)
        assertEquals(2, strength.workoutPlans.size)
        assertTrue(strength.workoutPlans[1].exercises.any { it.name.contains("Plancha") && it.isTimed })

        val posture = SmartTemplateCatalog.byId("posture_breaks")!!.toHabit(today)
        assertEquals(31, posture.weekdays.mask(today)) // L–V

        val alcohol = SmartTemplateCatalog.byId("reduce_alcohol")!!.toHabit(today)
        assertEquals(350L, alcohol.cents)
        assertEquals(2, alcohol.reference)

        val med = SmartTemplateCatalog.byId("medication")!!.toHabit(today)
        assertEquals(8 * 60 + 30, med.reminderMinutes)

        // Speed km/h for cycling vs min/km for running
        val cyclingSpeed = formatCardioPaceOrSpeed(150, "km", "Ciclismo")
        assertTrue("Expected km/h for cycling, got $cyclingSpeed", cyclingSpeed.contains("km/h"))
        val runningPace = formatCardioPaceOrSpeed(300, "km", "Salir a correr")
        assertEquals("5:00 min/km", runningPace)
    }
}
