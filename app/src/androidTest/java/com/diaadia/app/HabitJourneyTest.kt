package com.diaadia.app

import android.app.NotificationManager
import android.graphics.pdf.PdfRenderer
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.diaadia.app.data.*
import com.diaadia.app.logic.*
import com.diaadia.app.ui.ArchivedHabitsScreen
import com.diaadia.app.ui.DiaADiaTheme
import com.diaadia.app.ui.HabitApp
import com.diaadia.app.ui.HabitViewModel
import com.diaadia.app.ui.Palette
import com.diaadia.app.ui.PrivacyProvider
import com.diaadia.app.ui.appearance
import com.diaadia.app.widget.ChangeAction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime

// Run with -PisolatedE2E so these journeys never write to the normal installation.
class HabitJourneyTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private lateinit var repo: HabitRepository
    private val today = LocalDate.now().toEpochDay()

    @Before fun prepare() {
        assumeTrue(ui.activity.packageName == "com.diaadia.app.e2e")
        repo = HabitRepository.get(ui.activity)
        repo.db.clearAllTables()
        awaitText("Pulsa «Nuevo hábito»", true)
    }

    @Test fun themeSelectionSurvivesRecreation() {
        val initial = ui.activity.appearance().palette
        tap("Ajustes")
        for (palette in listOf(Palette.Sakura, Palette.Darcula, Palette.Dracula, Palette.Latte, Palette.Kanagawa, Palette.Nord)) {
            scrollTap(palette.label)
            ui.onNodeWithText(palette.label).assertIsSelected()
        }
        scrollTap("Claros")
        ui.onNodeWithText("Sakura").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Kanagawa").assertDoesNotExist()
        scrollTap("Todos")
        ui.activityRule.scenario.recreate()
        assertEquals(Palette.Nord, ui.activity.appearance().palette)
        tap("Ajustes")
        ui.onNodeWithText("Nord").performScrollTo().assertIsSelected()
        scrollTap(initial.label)
    }

    @Test fun limitFilterUndoVacationAndWidget() {
        tap("Nuevo hábito")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("Pantalla")
        scrollTap("Reducir")
        scrollTap("Guardar")
        awaitText("Confirmar 0")
        tap("Confirmar 0")
        awaitText("Cero confirmado", true)
        icon("Deshacer confirmación")
        awaitText("Confirmar 0")
        val id = runBlocking { repo.habits().single().id }
        fun addFromWidget() = runBlocking {
            ChangeAction().onAction(ui.activity, object : GlanceId {}, actionParametersOf(
                ActionParameters.Key<Long>("habitId") to id, ActionParameters.Key<Int>("delta") to 1))
        }
        addFromWidget()
        awaitText("Límite alcanzado")
        addFromWidget()
        awaitText("Límite superado", true)
        tap("Excedidos")
        icon("Restar en Pantalla")
        awaitText("Mostrar todos")
        tap("Mostrar todos")
        awaitText("Límite alcanzado")
        runBlocking { repo.vacationUntil(today) }
        awaitText("En pausa · Vacaciones")
        addFromWidget()
        assertEquals(1, runBlocking { repo.entriesFor(id).single().count })
        tap("Reanudar hoy")
        awaitText("Límite alcanzado")
    }

    @Test fun archiveActionsFitSmallScreenWithLargeText() {
        runBlocking {
            repo.save(Habit(name = "Un hábito con un nombre largo", emoji = "🌱", color = 0, createdAt = today, archived = true))
        }
        ui.runOnIdle {
            val vm = ViewModelProvider(ui.activity)[HabitViewModel::class.java]
            ui.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                    Box(Modifier.width(320.dp)) {
                        ArchivedHabitsScreen(vm, today, {}, {})
                    }
                }
            }
        }
        awaitText("Ver historial")
        for (label in listOf("Ver historial", "Restaurar", "Eliminar")) {
            ui.onNodeWithText(label).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp)
        }
        tap("Eliminar")
        tap("Cancelar")
        tap("Restaurar")
        awaitText("No tienes hábitos archivados.", true)
    }

    @Test fun weeklyPlanGroupAndCustomDays() {
        tap("Nuevo hábito")
        tap("💧 Beber agua")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("Rutina")
        val off = LocalDate.now().dayOfWeek.value % 7
        val label = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")[off]
        ui.onNodeWithContentDescription(label).performScrollTo().performClick()
        scrollTap("Crear plan")
        ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[1].performTextReplacement("12")
        tap("Aplicar")
        scrollTap("Guardar")
        awaitText("Beber agua")
        val saved = runBlocking { repo.habits().single() }
        assertEquals("Rutina", saved.groupName)
        assertFalse(saved.weekdays.includes(today + 1))
        assertEquals(9, saved.targetOn(today + 7))
        assertEquals(12, saved.targetOn(today + 40))
        tap("Pendientes")
        icon("Sumar en Beber agua")
        awaitText("1 de 8 hoy")
        tap("Deshacer")
        awaitText("0 de 8 hoy")
    }

    @Test fun lockedJournalAndCapsulesHidePrivateData() {
        val prefs = ui.activity.getSharedPreferences("privacy", 0)
        try {
            prefs.edit().putBoolean("locked", true).commit()
            runBlocking {
                repo.saveJournal(JournalEntry(today, Mood.GREAT, "Nota privada"))
                repo.saveCapsule(TimeCapsule(0, "Título privado", "Carta privada", today - 1, CapsuleTrigger.DATE, today))
            }
            ui.activityRule.scenario.recreate()
            tap("🏆 Insignias")
            ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("Diario constante"))
            ui.onNodeWithText("Escucharte").assertIsDisplayed()
            ui.onNodeWithText("Diario constante").assertIsDisplayed()
            ui.onAllNodesWithText("Privado").assertCountEquals(2)
            ui.onNodeWithText("1/3").assertDoesNotExist()
            ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
            tap("⏳ Cápsulas")
            awaitText("Contenido privado")
            ui.onNodeWithText("Título privado", substring = true).assertDoesNotExist()
            ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
            tap("Diario")
            awaitText("Desbloquear")
            ui.onNodeWithText("Nota privada").assertDoesNotExist()
            tap("Estadísticas")
            tap("Resumen semanal")
            awaitText("Resumen con datos de ánimo")
            ui.onNodeWithText("Tu semana").assertDoesNotExist()
            tap("Cerrar")
            tap("Mes")
            ui.onNodeWithText("Desbloquear diario", substring = true).performScrollTo().assertIsDisplayed()
        } finally {
            prefs.edit().remove("locked").commit()
        }
    }

    @Test fun deliveredReminderDisappearsOnCompletion() {
        val context = ui.activity.applicationContext
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
                context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        val now = ZonedDateTime.now().withSecond(0).withNano(0)
        val habit = runBlocking {
            repo.save(Habit(name = "Privado", emoji = "🌱", color = 0, createdAt = today,
                reminderMinutes = now.hour * 60 + now.minute))
            repo.habits().single()
        }
        val notificationId = habitNotificationId(habit.id)
        runBlocking { Reminder.refresh(context, now) }
        ui.waitUntil(5000) { manager.activeNotifications.any { it.id == notificationId } }
        awaitText("Privado")
        icon("Sumar en Privado")
        ui.waitUntil(5000) { manager.activeNotifications.none { it.id == notificationId } }
        runBlocking { Reminder.refresh(context, now) }
        assertFalse(manager.activeNotifications.any { it.id == notificationId })
    }

    @Test fun sharedReportsAreReadableIndependentSnapshots() {
        val context = ui.activity.applicationContext
        val stats = (1L..32).map { id ->
            computeStats(Habit(id, "Lectura $id", "📖", 0xFF3F7CAC, createdAt = today), listOf(Entry(id, today, 1)), today)
        }
        val report = buildMonthlyReport(YearMonth.now(), today, stats, mapOf(today to Mood.GOOD), emptyList())
        val first = PdfReportExporter.createShareableUri(context, report)
        val second = PdfReportExporter.createShareableUri(context, report.copy(rows = emptyList(), moodCounts = emptyMap()))
        assertNotEquals(first, second)
        listOf(first, second).forEach { uri ->
            PdfRenderer(requireNotNull(context.contentResolver.openFileDescriptor(uri, "r"))).use { pdf ->
                if (uri == first) assertTrue(pdf.pageCount > 1) else assertEquals(1, pdf.pageCount)
                repeat(pdf.pageCount) { index -> pdf.openPage(index).use { assertEquals(595, it.width) } }
            }
        }
    }

    private fun awaitText(text: String, partial: Boolean = false) {
        ui.waitUntil(5000) { ui.onAllNodesWithText(text, substring = partial).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(text: String) = ui.onNodeWithText(text).performClick()
    private fun scrollTap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
    private fun icon(label: String) = ui.onNodeWithContentDescription(label).performClick()

    @Test fun createTrackEditArchiveAndRestore() {
        tap("Nuevo hábito")
        tap("💧 Beber agua")
        scrollTap("Guardar")
        awaitText("Beber agua")
        icon("Sumar en Beber agua")
        awaitText("1 de 8 hoy")
        icon("Restar en Beber agua")
        awaitText("0 de 8 hoy")
        tap("Beber agua")
        tap("Añadir contexto a hoy")
        tap("En casa")
        tap("Guardar")
        awaitText("Contexto de hoy: En casa")
        icon("Editar")
        scrollTap("Archivar hábito")
        tap("Archivar")
        awaitText("Pulsa «Nuevo hábito»", true)
        tap("Ajustes")
        scrollTap("Ver")
        awaitText("Ver historial")
        tap("Ver historial")
        awaitText("Hábito archivado", true)
        ui.onNodeWithText("Toca un día", substring = true).assertDoesNotExist()
        runBlocking {
            val habit = repo.observeArchivedHabits().first().single()
            assertNull(repo.change(habit.id, today, 1))
            assertEquals(Entry(habit.id, today, 1, listOf("En casa")), repo.entriesFor(habit.id).single())
        }
        tap("Restaurar")
        ui.waitUntil(5000) { runBlocking { repo.habits().size == 1 } }
        ui.activityRule.scenario.recreate()
        awaitText("1 de 8 hoy")
    }

    @Test fun journalMoodCalendarAndGarden() {
        tap("Diario")
        icon("Bien")
        tap("Guardar")
        awaitText("Editar entrada")
        assertEquals(Mood.GOOD, runBlocking { repo.observeJournal().first().single().mood })
        tap("Estadísticas")
        tap("Resumen semanal")
        awaitText("Tu semana")
        tap("Cerrar")
        tap("Mes")
        icon("Mes anterior")
        icon("Mes siguiente")
        ui.onNodeWithText("Compartir PDF").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Guardar PDF").assertIsDisplayed()
        ui.onNodeWithText("Comparar").performScrollTo().performClick()
        tap("30 días")
        awaitText("Crea un hábito para comparar tu progreso.")
        tap("Jardín")
        tap("Personalizar")
        tap("✨ Detalles")
        ui.onNodeWithText("Margarita").assertIsSelected()
        tap("Aplicar")
        tap("Ver niveles")
        tap("Cerrar")
        tap("Inicio")
        tap("🏆 Insignias")
        awaitText("Todas (18)")
        icon("Volver")
        tap("Necesito un momento")
        tap("Terminar la pausa")
        tap("Guardar y terminar")
        awaitText("Hoy")
        ui.waitUntil(5000) { runBlocking { repo.observePauses().first().size == 1 } }
    }

    @Test fun sealAndOpenOnFirstWin() {
        tap("⏳ Cápsulas")
        tap("Crear primera cápsula")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("Lo lograste")
        scrollTap("Objetivos")
        ui.onAllNodes(hasSetTextAction())[2].performTextReplacement("1")
        tap("Sellar")
        awaitText("Selladas")
        ui.onNodeWithText("Lo lograste").assertDoesNotExist()
        icon("Volver")
        tap("Nuevo hábito")
        tap("🏃 Moverme")
        scrollTap("Guardar")
        awaitText("Moverme")
        icon("Sumar en Moverme")
        awaitText("💌 Cápsulas (1)")
        tap("💌 Cápsulas (1)")
        tap("Abrir cápsula")
        awaitText("Lo lograste")
        tap("Cerrar")
        awaitText("Abiertas")
        tap("Volver a leer")
        tap("Cerrar")
        icon("Nueva cápsula")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("Nuevo hito")
        scrollTap("Objetivos")
        ui.onAllNodes(hasSetTextAction())[2].performTextReplacement("1")
        ui.onNodeWithText("Sellar").assertIsNotEnabled()
        tap("Cancelar")
        tap("Borrar")
        ui.onNode(hasText("Borrar") and hasAnyAncestor(isDialog())).performClick()
        awaitText("Crear primera cápsula")
    }

    @Test fun statsAndNavigationFitSmallScreenWithLargeText() {
        runBlocking {
            repo.save(Habit(name = "Beber agua cada día", emoji = "💧", color = 0xFF3F7CAC, target = 8, createdAt = today - 10))
            repo.save(Habit(name = "Tiempo de pantalla", emoji = "📱", color = 0xFFD9822B, target = 60, goalType = GoalType.MAXIMUM, unit = "min", createdAt = today - 10))
            val saved = repo.habits()
            repo.change(saved[0].id, today - 1, 8)
            repo.change(saved[1].id, today - 1, 45)
            repo.saveJournal(JournalEntry(today - 1, Mood.GOOD, "Buen día"))
        }
        ui.runOnIdle {
            val vm = ViewModelProvider(ui.activity)[HabitViewModel::class.java]
            ui.activity.setContent {
                ui.activity.DiaADiaTheme {
                    PrivacyProvider {
                        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.35f)) {
                            Box(Modifier.width(320.dp)) {
                                HabitApp(vm)
                            }
                        }
                    }
                }
            }
        }
        tap("Estadísticas")
        awaitText("Resumen semanal")
        for (tabLabel in listOf("Hábitos", "Mes", "Ánimo", "Comparar")) {
            ui.onNodeWithText(tabLabel).assertIsDisplayed()
        }
        tap("Mes")
        awaitText("Compartir PDF")
        tap("Ánimo")
        awaitText("Estado de ánimo")
        tap("Comparar")
        awaitText("Elegir fechas")
        tap("Elegir fechas")
        awaitText("Antes")
        awaitText("Ahora")
    }

    @Test fun reorderHabitsAndOneTapBinaryCheck() {
        runBlocking {
            repo.save(Habit(name = "Agua", emoji = "💧", color = 0xFF3F7CAC, target = 8, createdAt = today))
            repo.save(Habit(name = "Meditar", emoji = "🧘", color = 0xFF8E5BB5, target = 1, createdAt = today))
        }
        awaitText("Meditar")
        icon("Sumar en Meditar")
        awaitText("Objetivo cumplido", true)
        icon("Restar en Meditar")
        awaitText("Al menos 1 al día", true)

        tap("⇅ Ordenar")
        awaitText("Ordenar hábitos")
        icon("Subir Meditar")
        tap("Guardar orden")
        ui.waitUntil(5000) {
            runBlocking { repo.habits().map { it.name } } == listOf("Meditar", "Agua")
        }
    }

    @Test fun waterHabitDirectlyFromJapaneseGarden() {
        runBlocking {
            repo.save(Habit(name = "Meditar", emoji = "🧘", color = 0xFF8E5BB5, target = 1, createdAt = today))
        }
        tap("Jardín")
        awaitText("Hoy: 0 de 1 plantas regadas")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("💧 Regar hoy"))
        tap("💧 Regar hoy")
        awaitText("✨ Jardín en armonía hoy", true)
        assertEquals(1, runBlocking { repo.entriesFor(repo.habits().single().id).single().count })
    }

    @Test fun sevenDayStripLogsYesterdayAndQuickEntrySkipsWithNote() {
        val yesterday = today - 1
        runBlocking {
            repo.save(Habit(name = "Estirar", emoji = "🤸", color = 0xFF2E7D6B, target = 1, createdAt = today - 5))
        }
        awaitText("Estirar")
        val yDate = java.time.LocalDate.ofEpochDay(yesterday)
        val fmt = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale("es"))
        icon(yDate.format(fmt))
        awaitText("Volver a hoy")
        icon("Sumar en Estirar")
        ui.waitUntil(5000) {
            runBlocking { repo.entriesFor(repo.habits().single().id).any { it.day == yesterday && it.count == 1 } }
        }
        tap("Volver a hoy")
        icon("Opciones rápidas de Estirar")
        awaitText("⏭ Saltar día")
        tap("⏭ Saltar día")
        ui.waitUntil(5000) {
            runBlocking { repo.entriesFor(repo.habits().single().id).any { it.day == today && it.skipped } }
        }
    }

    @Test fun subtasksCustomStepAndEveningCheckIn() {
        runBlocking {
            repo.save(
                Habit(
                    name = "Hidratación",
                    emoji = "💧",
                    color = 0xFF3F7CAC,
                    target = 500,
                    step = 250,
                    unit = "ml",
                    createdAt = today,
                    timeOfDay = com.diaadia.app.data.TimeOfDay.MORNING,
                    cue = "Al despertar",
                    subtasks = listOf("Vaso 1", "Vaso 2"),
                )
            )
        }
        awaitText("🌅 Mañana")
        awaitText("↳ Al despertar")
        icon("Sumar en Hidratación")
        ui.waitUntil(5000) {
            runBlocking { repo.entriesFor(repo.habits().single().id).firstOrNull()?.count == 250 }
        }
        tap("Vaso 1")
        tap("Vaso 2")
        ui.waitUntil(5000) {
            runBlocking {
                val e = repo.entriesFor(repo.habits().single().id).firstOrNull()
                e != null && e.count == 500 && e.completedSubtasks == listOf(0, 1)
            }
        }
        tap("🌙 Cierre")
        awaitText("¿Cómo te sientes al cerrar hoy?")
        tap("😄 Muy bien")
        tap("Listo")
    }

    @Test fun onboardingPackAddsHabitsInOneTap() {
        awaitText("Energía y movimiento")
        ui.onAllNodesWithText("Añadir")[0].performClick()
        awaitText("Estirar 5 min")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("Beber agua"))
        awaitText("Beber agua")
        assertEquals(3, runBlocking { repo.habits().size })
    }

    @Test fun timedReductionLogsExactHoursAndShowsEnduranceAnalytics() {
        val now = java.time.LocalTime.now()
        val nowMin = now.hour * 60 + now.minute
        val t1 = (nowMin - 90).coerceAtLeast(10)
        val t2 = (nowMin - 30).coerceAtLeast(t1 + 10).coerceAtMost(1438)
        runBlocking {
            repo.save(
                Habit(
                    name = "Refresco",
                    emoji = "🥤",
                    color = 0xFFD9822B,
                    target = 3,
                    goalType = GoalType.MAXIMUM,
                    unit = "ud",
                    createdAt = today - 2,
                    trackTimes = true,
                )
            )
            val id = repo.habits().single().id
            repo.db.dao().upsert(com.diaadia.app.data.Entry(id, today - 1, 1, eventTimes = listOf(20 * 60)))
            if (nowMin >= 20) {
                repo.db.dao().upsert(com.diaadia.app.data.Entry(id, today, 2, eventTimes = listOf(t1, t2)))
            }
        }
        awaitText("Refresco")
        awaitText("🕒 Hace", true)
        tap("Refresco")
        awaitText("🕒 Ritmo y horarios")
        awaitText("Tiempo aguantando desde la última vez")
        awaitText("Aguante medio")
        awaitText("Distribución por franja horaria")
        tap("Hora")
        awaitText("Apuntar con hora")
        tap("Ahora")
        ui.waitUntil(5000) {
            runBlocking {
                val id = repo.habits().single().id
                val entry = repo.entriesFor(id).firstOrNull { it.day == today }
                entry != null && entry.eventTimes.size >= (if (nowMin >= 20) 3 else 1)
            }
        }
        // Also verify Estadísticas (Hábitos + Comparar) displays timing analytics
        icon("Volver")
        tap("Estadísticas")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("🕒 Ritmo", substring = true))
        awaitText("🕒 Ritmo", true)
        ui.onAllNodes(hasScrollAction())[0].performScrollToIndex(0)
        tap("Comparar")
        awaitText("🕒 Ritmo y horarios")
    }

    @Test fun redesignedEditorSupportsCardioPaceStrengthWorkoutAndReadingProject() {
        // 1. Create Cardio habit via Smart Template ("Salir a correr" -> 5 km with 0.5 step)
        tap("Nuevo hábito")
        ui.onAllNodes(hasScrollAction())[1].performScrollToNode(hasText("🏃 Salir a correr"))
        tap("🏃 Salir a correr")
        scrollTap("Guardar")
        awaitText("Salir a correr")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("🏃 Registrar salida"))
        tap("🏃 Registrar salida")
        awaitText("Guardar salida")
        ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[1].performTextInput("25")
        awaitText("5:00 min/km", true)
        tap("Guardar salida")
        awaitText("⚡ 5:00 min/km", true)
        tap("Salir a correr")
        awaitText("🏃 Resumen de Cardio")
        awaitText("5:00 min/km", true)
        icon("Volver")

        // 2. Create Strength habit via Smart Template ("Entrenar fuerza" -> Torso / Pierna)
        tap("Nuevo hábito")
        ui.onAllNodes(hasScrollAction())[1].performScrollToNode(hasText("🏋️ Entrenar fuerza"))
        tap("🏋️ Entrenar fuerza")
        scrollTap("Guardar")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("🏋️ Entrenar"))
        tap("🏋️ Entrenar")
        awaitText("Guardar entreno")
        tap("Guardar entreno")
        awaitText("✓ Día A · Torso", true)
        tap("Entrenar fuerza")
        awaitText("🏋️ Plan de fuerza y progresión")
        awaitText("Siguiente sugerida: Día B · Pierna")
        icon("Volver")
    }

    @Test fun momentBreathingJournalSearchAndQuickTimeButton() {
        runBlocking {
            repo.save(Habit(name = "Café", emoji = "☕", color = 0xFFD9822B, target = 2, goalType = GoalType.MAXIMUM, createdAt = today - 2))
            repo.saveJournal(JournalEntry(today - 1, Mood.GOOD, "Paseo tranquilo por el parque"))
            repo.saveJournal(JournalEntry(today - 2, Mood.LOW, "Día largo de trabajo"))
        }
        // Quick time button directly on Home card
        awaitText("Café")
        icon("Apuntar hora en Café")
        awaitText("Apuntar hora · Café")
        tap("Ahora")
        ui.waitUntil(5000) {
            runBlocking { repo.entriesFor(repo.habits().single().id).firstOrNull()?.eventTimes?.size == 1 }
        }

        // Moment screen soundscape + breathing pattern + custom idea
        tap("Necesito un momento")
        awaitText("Sonido de calma")
        awaitText("🌙 4–7–8")
        tap("🌙 4–7–8")
        scrollTap("+ Mi idea")
        ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[0].performTextInput("Ducha fría")
        tap("Añadir")
        awaitText("Ducha fría")
        tap("Terminar la pausa")
        tap("Guardar y terminar")

        // Journal search, mood filter and writing prompt
        tap("Diario")
        awaitText("Paseo tranquilo por el parque")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("parque")
        awaitText("Paseo tranquilo por el parque")
        ui.onNodeWithText("Día largo de trabajo").assertDoesNotExist()
        icon("Limpiar búsqueda")
        tap("Escribir una nota")
        tap("Victoria")
        tap("Guardar")
        awaitText("Una pequeña victoria de hoy:", true)

        // Quick guide in Settings
        tap("Ajustes")
        scrollTap("💡 Guía rápida · Trucos de Día a Día")
        awaitText("Tira de 7 días", true)
    }

    @Test fun templateGalleryFiltersByCategorySearchesAndQuickCreates() {
        tap("Nuevo hábito")
        awaitText("Explorar catálogo", true)
        ui.onNodeWithText("Explorar catálogo", substring = true).performClick()
        awaitText("Catálogo de plantillas")
        ui.onAllNodes(hasScrollAction() and hasAnyAncestor(isDialog()))[1]
            .performScrollToNode(hasText("📉 Reducir", substring = true))
        ui.onNode(hasText("📉 Reducir", substring = true) and hasAnyAncestor(isDialog())).performClick()
        awaitText("Reducir alcohol")
        ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[0].performTextInput("alcohol")
        awaitText("Reducir alcohol")
        awaitText("0 alcohol (días limpios)")
        ui.onNodeWithText("Reducir cafeína").assertDoesNotExist()
        ui.onAllNodesWithText("+ Crear ya")[0].performClick()
        awaitText("Reducir alcohol")
        val saved = runBlocking { repo.habits().single() }
        assertEquals(GoalType.MAXIMUM, saved.goalType)
        assertTrue(saved.tracksEventTimes)
    }

    @Test fun widgetStudioCustomizesModularBlocksAndStyle() {
        runBlocking {
            repo.save(Habit(name = "Leer", emoji = "📖", color = 0xFF2E7D6B, target = 1, createdAt = today))
        }
        tap("Ajustes")
        scrollTap("Abrir")
        awaitText("Diseñador de widgets")
        awaitText("Vista previa en vivo")
        awaitText("Plantillas rápidas")
        // Switch to Zen + Jardín preset and verify live preview updates with Garden block
        ui.onAllNodes(hasScrollAction())[1].performScrollToNode(hasText("🌿 Zen + Jardín"))
        tap("🌿 Zen + Jardín")
        awaitText("🌿 Jardín ·", true)
        // Switch to Style tab, change style & theme
        tap("🎨 Estilo")
        awaitText("Estilo de fondo")
        tap("Traslúcido")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("Paleta de color"))
        scrollTap("Kanagawa")
        ui.onNodeWithText("Kanagawa").assertIsSelected()
        // Return to Blocks tab and verify custom title updates preview
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("🧩 Bloques"))
        tap("🧩 Bloques")
        awaitText("Bloques del widget")
    }

    @Test fun dndCharacterSheetTracksAttributesXpAndCustomProfile() {
        tap("Nuevo hábito")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("Espada y pesas")
        scrollTap("⚔️ Fuerza")
        scrollTap("Guardar")
        awaitText("Espada y pesas")
        icon("Sumar en Espada y pesas")
        awaitText("Objetivo cumplido", true)

        // Open Character Sheet from Home hero pill
        ui.onNodeWithText("Nvl ", substring = true).performClick()
        awaitText("Hoja de personaje")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("🎲 Atributos D&D"))
        tap("Fuerza")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("Espada y pesas"))
        awaitText("+13 XP")
        ui.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("⚔️ Misiones y retos"))
        awaitText("⚔️ Misiones y retos")
    }
}
