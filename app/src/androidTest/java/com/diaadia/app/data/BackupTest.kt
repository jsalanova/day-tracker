package com.diaadia.app.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenCompanion
import com.diaadia.app.logic.GardenDecor
import com.diaadia.app.logic.GardenSeason
import com.diaadia.app.logic.GardenStructure
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.PlantSpecies
import com.diaadia.app.logic.PotStyle
import com.diaadia.app.logic.Reminder
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupTest {
    @Test fun dailyPasswordCanBeRecoveredForManualRestore() {
        val password = "copia de prueba 🌱".toCharArray()
        val wrapped = BackupKey.seal(password)
        val data = "Día a Día".toByteArray()
        val file = BackupCipher.encrypt(data, BackupKey.open(wrapped))
        assertArrayEquals(data, BackupCipher.decrypt(file.inputStream(), password))
    }

    @Test fun roundTripAndRollbackOnInvalidPayload() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.dao()
            val original = Habit(1, "Leer", "📚", 42, createdAt = 100, reason = "Disfrutar")
            val habit = original.copy(
                groupName = "Noche",
                weekdays = Weekdays(mapOf(101L to 31)),
                limits = listOf(DatedLimit(100, 1, 2, 8)),
                cents = 125,
                reference = 4,
                reminderMinutes = 9 * 60 + 15,
                sortOrder = 3,
                step = 5,
                timeOfDay = TimeOfDay.EVENING,
                cue = "Antes de dormir",
                everyNDays = 2,
                pausedFrom = 105L,
                pausedUntil = 108L,
                subtasks = listOf("Abrir libro", "Leer 10 min"),
                extraReminders = listOf(14 * 60, 21 * 60 + 30),
                showNameInReminder = true,
                challengeDays = 21,
                challengeStart = 100L,
                timerMinutes = 15,
                trackTimes = true,
                trackingMode = TrackingMode.STRENGTH,
                decimalScale = 10,
                projectName = "Reto fuerza",
                projectTarget = 100,
                projectStart = 100L,
                workoutPlans = listOf(WorkoutPlan("Día A", listOf(ExercisePlan("Sentadilla", 4, 8, 600)))),
            )
            val monthly = Habit(2, "Correr", "🏃", 99, target = 12, goalType = GoalType.MONTHLY, createdAt = 100)
            dao.insert(habit)
            dao.insert(monthly)
            val entry1 = Entry(
                1, 100, 5,
                tags = listOf("En casa", "Rutina"),
                skipped = false,
                frozen = false,
                note = "Buen capítulo",
                completedSubtasks = listOf(0, 1),
                eventTimes = listOf(540, 815, 815, 1170),
                durationSeconds = 1800,
                workoutName = "Día A",
                workoutLogs = listOf(ExerciseLog("Sentadilla", 4, 8, 625, true)),
            )
            val entrySkipped = Entry(1, 101, 0, skipped = true, note = "Viaje")
            val entryFrozen = Entry(2, 102, 0, frozen = true)
            dao.upsert(entry1)
            dao.upsert(entrySkipped)
            dao.upsert(entryFrozen)
            dao.insertTemplate(Template(1, "Leer", "📚", 42, 1))
            dao.saveJournal(JournalEntry(100, null, "Un día tranquilo"))
            dao.saveVacation(Vacation(101, 103))
            dao.savePause(PauseSession(1, 100, Mood.LOW, Mood.GOOD))
            val letters = listOf(
                TimeCapsule(2, "Futuro", "Hola", 100, CapsuleTrigger.DATE, 100 + 999_999L),
                TimeCapsule(1, "Un mes", "Sigue así", 100, CapsuleTrigger.STREAK, 30),
            )
            letters.forEach { dao.saveCapsule(it) }
            val appearance = BackupAppearance(
                palette = "rose",
                hearts = true,
                gardenStyle = GardenStyle(
                    PlantSpecies.SAKURA, PotStyle.GOLDEN, GardenDecor.FIREFLIES,
                    GardenBackdrop.NIGHT, GardenSeason.AUTUMN, GardenCompanion.CRANE,
                    GardenStructure.TORII_GATE, syncMoodWeather = false,
                ),
                reminder = Reminder.Config(true, listOf(LocalTime.of(9, 0), LocalTime.of(21, 30))),
            )
            val bytes = db.backup(appearance)
            dao.delete(1)
            dao.saveJournal(JournalEntry(100, Mood.GREAT))
            try {
                db.restoreBackup(bytes + 1.toByte(), setOf("rose"))
                fail("No se admiten bytes sobrantes")
            } catch (_: IllegalArgumentException) {
                assertEquals(null, dao.habit(1))
                assertEquals(Mood.GREAT, dao.observeJournal().first().single().mood)
            }
            assertEquals(appearance, db.restoreBackup(bytes, setOf("rose")))
            assertEquals(habit, dao.habit(1))
            assertEquals(monthly, dao.habit(2))
            assertEquals(entry1, dao.entry(1, 100))
            assertEquals(entrySkipped, dao.entry(1, 101))
            assertEquals(entryFrozen, dao.entry(2, 102))
            assertEquals("Un día tranquilo", dao.observeJournal().first().single().note)
            assertEquals(Mood.GOOD, dao.observePauses().first().single().afterMood)
            assertEquals(Vacation(101, 103), dao.vacations().single())
            assertEquals("Leer", dao.observeTemplates().first().single().name)
            assertEquals(letters, dao.observeCapsules().first())
            val oldBackup = java.io.ByteArrayOutputStream()
            java.io.DataOutputStream(oldBackup).use { output ->
                output.writeInt(4)
                output.writeBytes("rose")
                output.writeBoolean(true)
                output.writeInt(1)
                listOf("1", "Leer", "📚", "42", "1", "MINIMUM", "100", "0", "", "", "Disfrutar").forEach {
                    val field = it.toByteArray()
                    output.writeInt(field.size)
                    output.write(field)
                }
                repeat(5) { output.writeInt(0) }
            }
            assertEquals(BackupAppearance("rose", true), db.restoreBackup(oldBackup.toByteArray(), setOf("rose")))
            assertEquals(original, dao.habit(1))
            assertEquals(emptyList<TimeCapsule>(), dao.observeCapsules().first())
        } finally {
            db.close()
        }
    }
}
