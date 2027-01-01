package com.diaadia.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.diaadia.app.logic.AvatarBaseAppearance
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarEquipment
import com.diaadia.app.logic.AvatarGender
import com.diaadia.app.logic.AvatarProgressionEvaluator
import com.diaadia.app.logic.AvatarRace
import com.diaadia.app.logic.AvatarSceneConfig
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenCompanion
import com.diaadia.app.logic.GardenDecor
import com.diaadia.app.logic.GardenSeason
import com.diaadia.app.logic.GardenStructure
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.PlantSpecies
import com.diaadia.app.logic.PotStyle
import com.diaadia.app.logic.Reminder
import com.diaadia.app.logic.RpgProfile
import com.diaadia.app.logic.buildCharacterSheet
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.rpgProfile
import com.diaadia.app.logic.saveRpgProfile
import com.diaadia.app.ui.gardenStyle
import com.diaadia.app.ui.saveGardenStyle
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
            val heroProfile = RpgProfile(
                name = "Arwen",
                avatar = "🧝",
                alignment = "Sabio Sereno",
                avatarConfig = AvatarConfig(
                    race = AvatarRace.ELF,
                    gender = AvatarGender.FEMININE,
                    baseAppearance = AvatarBaseAppearance(
                        skinToneId = "porcelain",
                        hairStyleId = "swept_long",
                        hairColorId = "silver",
                        eyeColorId = "emerald",
                        facialHairId = "none",
                        baseOutfitStyleId = "scholar",
                        baseOutfitColorId = "plum",
                        accentColorId = "gold_accent",
                    ),
                    equipment = AvatarEquipment(
                        headId = "head_star_circlet",
                        outfitId = "outfit_archmage_robes",
                        backId = "back_floating_grimoire",
                        handId = "hand_arcane_staff",
                    ),
                    scene = AvatarSceneConfig(
                        groundStyleId = "rivendell_flagstones",
                        backdropStyleId = "middle_earth_night",
                    ),
                ),
                seenUnlockIds = setOf("head_star_circlet", "hand_arcane_staff"),
            )
            val appearance = BackupAppearance(
                palette = "rose",
                hearts = true,
                gardenStyle = GardenStyle(
                    PlantSpecies.SAKURA, PotStyle.GOLDEN, GardenDecor.FIREFLIES,
                    GardenBackdrop.NIGHT, GardenSeason.AUTUMN, GardenCompanion.CRANE,
                    GardenStructure.TORII_GATE, syncMoodWeather = false,
                    showHeroInGarden = false,
                ),
                reminder = Reminder.Config(true, listOf(LocalTime.of(9, 0), LocalTime.of(21, 30))),
                rpgProfile = heroProfile,
            )
            val password = "clave-segura-avatar-16".toCharArray()
            val encrypted = db.encryptedBackup(appearance, password)
            val bytes = BackupCipher.decrypt(encrypted.inputStream(), password)
            dao.delete(1)
            dao.saveJournal(JournalEntry(100, Mood.GREAT))
            try {
                db.restoreBackup(bytes + 1.toByte(), setOf("rose"))
                fail("No se admiten bytes sobrantes")
            } catch (_: IllegalArgumentException) {
                assertEquals(null, dao.habit(1))
                assertEquals(Mood.GREAT, dao.observeJournal().first().single().mood)
            }
            // Truncated -16 payload must roll back atomically without mutating local data
            try {
                db.restoreBackup(bytes.copyOf(bytes.size - 12), setOf("rose"))
                fail("No se admiten payloads -16 truncados")
            } catch (_: EOFException) {
                assertEquals(null, dao.habit(1))
                assertEquals(Mood.GREAT, dao.observeJournal().first().single().mood)
            } catch (_: IllegalArgumentException) {
                assertEquals(null, dao.habit(1))
                assertEquals(Mood.GREAT, dao.observeJournal().first().single().mood)
            }
            // Corrupt allow-list value inside -16 avatar block (replace "rivendell_flagstones" with equal-length invalid ID)
            val corruptStr = "rivendell_flagstones".toByteArray()
            val replacement = "mordor_unknown_floor".toByteArray()
            assertEquals(corruptStr.size, replacement.size)
            val corruptBytes = bytes.copyOf()
            val idx = (0..corruptBytes.size - corruptStr.size).first { start ->
                corruptStr.indices.all { offset -> corruptBytes[start + offset] == corruptStr[offset] }
            }
            replacement.copyInto(corruptBytes, destinationOffset = idx)
            try {
                db.restoreBackup(corruptBytes, setOf("rose"))
                fail("No se admiten IDs de escenario fuera de allow-list")
            } catch (_: IllegalArgumentException) {
                assertEquals(null, dao.habit(1))
                assertEquals(Mood.GREAT, dao.observeJournal().first().single().mood)
            }

            val restored = db.restoreBackup(bytes, setOf("rose"))
            assertEquals(appearance, restored)
            assertFalse(restored.gardenStyle.showHeroInGarden)
            assertEquals(heroProfile, restored.rpgProfile)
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

            // Verify real SharedPreferences persistence of restored RpgProfile + showHeroInGarden
            val rpgPrefs = context.getSharedPreferences("rpg_profile", Context.MODE_PRIVATE)
            val gardenPrefs = context.getSharedPreferences("garden_style", Context.MODE_PRIVATE)
            rpgPrefs.edit().clear().commit()
            gardenPrefs.edit().clear().commit()
            try {
                assertTrue(context.saveRpgProfile(restored.rpgProfile, commit = true))
                assertTrue(context.saveGardenStyle(restored.gardenStyle))
                assertEquals(heroProfile, context.rpgProfile())
                assertFalse(context.gardenStyle().showHeroInGarden)
            } finally {
                rpgPrefs.edit().clear().commit()
                gardenPrefs.edit().clear().commit()
            }

            // Legacy v0 backup restores cleanly with default RpgProfile and showHeroInGarden = true
            val oldBackup = ByteArrayOutputStream()
            DataOutputStream(oldBackup).use { output ->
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
            val restoredV0 = db.restoreBackup(oldBackup.toByteArray(), setOf("rose"))
            assertEquals(BackupAppearance("rose", true), restoredV0)
            assertTrue(restoredV0.gardenStyle.showHeroInGarden)
            assertEquals(RpgProfile(), restoredV0.rpgProfile)
            assertEquals(original, dao.habit(1))
            assertEquals(emptyList<TimeCapsule>(), dao.observeCapsules().first())
        } finally {
            db.close()
        }
    }

    @Test
    fun legacyFormat15RestoresDefaultsAndRecalculatesRetroactiveUnlocks() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val today = 20_500L
            fun writeField(out: DataOutputStream, v: String?) {
                val b = v?.toByteArray()
                out.writeInt(b?.size ?: -1)
                if (b != null) out.write(b)
            }
            val legacy15 = ByteArrayOutputStream()
            DataOutputStream(legacy15).use { out ->
                out.writeInt(TEMPLATE_PRO_FORMAT)
                writeField(out, "rose")
                out.writeBoolean(false)
                // 1 Habit (STR, created 30 days ago)
                out.writeInt(1)
                listOf(
                    "1", "Pesas", "⚔️", "42", "1", "MINIMUM", "${today - 30}", "0", "", "", "",
                    "", "", "0", "0", "-1", "0", "1", "ANY", "", "0", "0", "0", "", "", "0",
                    "0", "0", "0", "0", "STANDARD", "1", "", "0", "0", "", "STR",
                ).forEach { writeField(out, it) }
                // 25 Entries -> unlocks Global Level 2+ and STR 11+ items retroactively!
                out.writeInt(25)
                for (d in 0 until 25) {
                    listOf(
                        "1", "${today - d}", "1", "", "0", "0", "", "", "", "0", "", "",
                    ).forEach { writeField(out, it) }
                }
                // Empty Template, JournalEntry, Vacation, PauseSession, TimeCapsule
                repeat(5) { out.writeInt(0) }
                // Classic -15 GardenStyle + no reminder
                writeField(out, PlantSpecies.SAKURA.name)
                writeField(out, PotStyle.CERAMIC.name)
                writeField(out, GardenDecor.PEBBLES.name)
                writeField(out, GardenBackdrop.DAWN.name)
                writeField(out, GardenSeason.SPRING.name)
                writeField(out, GardenCompanion.KITSUNE.name)
                writeField(out, GardenStructure.NONE.name)
                out.writeBoolean(true)
                out.writeBoolean(false)
            }

            val restored = db.restoreBackup(legacy15.toByteArray(), setOf("rose"))
            assertTrue(restored.gardenStyle.showHeroInGarden)
            assertEquals(RpgProfile(), restored.rpgProfile)
            assertEquals(GardenCompanion.KITSUNE, restored.gardenStyle.companion)

            val habits = db.dao().observeHabits().first()
            val entries = db.dao().observeEntries().first()
            val stats = habits.map { h -> computeStats(h, entries.filter { it.habitId == h.id }, today) }
            val sheet = buildCharacterSheet(activeStats = stats, today = today)
            val unlocked = AvatarProgressionEvaluator.unlockedItemIds(sheet)
            assertTrue("Expected Level 2+ unlock recalculated from restored XP", "head_feather_hat" in unlocked)
            assertTrue("Expected STR 11+ unlock recalculated from restored XP", "hand_iron_greatsword" in unlocked)
        } finally {
            db.close()
        }
    }

    @Test
    fun lifeLogFormat17PreservesCompensationsPeopleAndActivities() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.dao()
            val today = 20_500L
            val hid = dao.insert(Habit(name = "Correr", emoji = "🏃", color = 42L, createdAt = today - 5))
            dao.upsert(Entry(habitId = hid, day = today, count = 0, compensatedWith = "Pádel"))
            dao.saveJournal(
                JournalEntry(
                    day = today,
                    mood = null,
                    note = "",
                    people = listOf("Sebas", "Laura"),
                    activities = listOf("Pádel", "Cine"),
                )
            )

            val payload = db.backup(BackupAppearance("rose", false))
            dao.delete(hid)
            dao.deleteJournal(today)

            db.restoreBackup(payload, setOf("rose"))
            val restoredEntry = dao.entry(hid, today)
            assertEquals("Pádel", restoredEntry?.compensatedWith)
            val restoredJournal = dao.journal(today)
            assertEquals(listOf("Sebas", "Laura"), restoredJournal?.people)
            assertEquals(listOf("Pádel", "Cine"), restoredJournal?.activities)
        } finally {
            db.close()
        }
    }

    @Test
    fun financeFormat18PreservesAccountsTransactionsBudgetsGoalsRecurringAndCurrency() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.dao()
            val today = 20_500L
            val accBank = dao.saveFinanceAccount(
                FinanceAccount(name = "Cuenta nómina", emoji = "🏦", color = 0xFF3F7CAC, kind = FinanceAccountKind.BANK, initialCents = 1500_00L)
            )
            val accSav = dao.saveFinanceAccount(
                FinanceAccount(name = "Ahorro", emoji = "🐷", color = 0xFFD9822B, kind = FinanceAccountKind.SAVINGS, initialCents = 500_00L, sortOrder = 1)
            )
            val recId = dao.saveFinanceRecurring(
                FinanceRecurring(
                    name = "Prime anual",
                    amountCents = 49_90L,
                    type = FinanceTxType.EXPENSE,
                    category = "Suscripciones",
                    accountId = accBank,
                    dayOfMonth = 15,
                    active = true,
                    lastAppliedMonth = 202701,
                    frequency = FinanceFrequency.YEARLY,
                    monthOfYear = 10,
                    lastAppliedDay = today,
                )
            )
            dao.saveFinanceTransaction(
                FinanceTransaction(day = today, amountCents = 42_50L, type = FinanceTxType.EXPENSE, category = "Comida", accountId = accBank, note = "Mercado")
            )
            dao.saveFinanceTransaction(
                FinanceTransaction(day = today, amountCents = 200_00L, type = FinanceTxType.TRANSFER, category = "Traspaso", accountId = accBank, toAccountId = accSav, note = "Ahorro mes")
            )
            dao.saveFinanceBudget(FinanceBudget("Comida", 350_00L))
            dao.saveSavingsGoal(
                SavingsGoal(name = "Viaje a Japón", emoji = "✈️", color = 0xFF2E7D6B, targetCents = 3000_00L, savedCents = 800_00L, deadlineDay = today + 365L, accountId = accSav)
            )

            val payload = db.backup(BackupAppearance("rose", false, financeCurrency = "USD"))
            dao.deleteFinanceAccount(accBank)
            dao.deleteFinanceAccount(accSav)
            dao.deleteFinanceBudget("Comida")
            dao.deleteFinanceRecurring(recId)

            val restored = db.restoreBackup(payload, setOf("rose"))
            assertEquals("USD", restored.financeCurrency)
            assertEquals(2, dao.financeAccounts().size)
            assertEquals(2, dao.observeFinanceTransactions().first().size)
            assertEquals(350_00L, dao.observeFinanceBudgets().first().single().monthlyLimitCents)
            assertEquals("Viaje a Japón", dao.observeSavingsGoals().first().single().name)
            val restoredRec = dao.observeFinanceRecurring().first().single()
            assertEquals(49_90L, restoredRec.amountCents)
            assertEquals(FinanceFrequency.YEARLY, restoredRec.frequency)
            assertEquals(10, restoredRec.monthOfYear)
            assertEquals(today, restoredRec.lastAppliedDay)
        } finally {
            db.close()
        }
    }
}
