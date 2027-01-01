package com.diaadia.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.diaadia.app.logic.monday
import java.time.LocalDate
import java.time.LocalTime

data class EntryChange(
    val habit: Habit,
    val day: Long,
    val before: Int?,
    val after: Int?,
    val beforeTags: List<String> = emptyList(),
    val afterTags: List<String> = beforeTags,
    val beforeSkipped: Boolean = false,
    val afterSkipped: Boolean = beforeSkipped,
    val beforeFrozen: Boolean = false,
    val afterFrozen: Boolean = beforeFrozen,
    val beforeNote: String = "",
    val afterNote: String = beforeNote,
    val beforeSubtasks: List<Int> = emptyList(),
    val afterSubtasks: List<Int> = beforeSubtasks,
    val beforeTimes: List<Int> = emptyList(),
    val afterTimes: List<Int> = beforeTimes,
    val beforeDurationSeconds: Int = 0,
    val afterDurationSeconds: Int = beforeDurationSeconds,
    val beforeWorkoutName: String = "",
    val afterWorkoutName: String = beforeWorkoutName,
    val beforeWorkoutLogs: List<ExerciseLog> = emptyList(),
    val afterWorkoutLogs: List<ExerciseLog> = beforeWorkoutLogs,
    val beforeCompensatedWith: String = "",
    val afterCompensatedWith: String = beforeCompensatedWith,
) {
    fun reversed() = EntryChange(
        habit, day, after, before,
        afterTags, beforeTags,
        afterSkipped, beforeSkipped,
        afterFrozen, beforeFrozen,
        afterNote, beforeNote,
        afterSubtasks, beforeSubtasks,
        afterTimes, beforeTimes,
        afterDurationSeconds, beforeDurationSeconds,
        afterWorkoutName, beforeWorkoutName,
        afterWorkoutLogs, beforeWorkoutLogs,
        afterCompensatedWith, beforeCompensatedWith,
    )
}

class HabitRepository private constructor(context: Context) {
    internal val db = Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "diaadia.db")
        .addMigrations(object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (table in listOf("Habit", "Template")) {
                    db.execSQL("ALTER TABLE $table ADD COLUMN goalType TEXT NOT NULL DEFAULT 'MINIMUM'")
                }
            }
        })
        .addMigrations(object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Template ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Habit ADD COLUMN limits TEXT NOT NULL DEFAULT ''")
            }
        })
        .addMigrations(object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE JournalEntry (day INTEGER NOT NULL PRIMARY KEY, mood TEXT, note TEXT NOT NULL)")
            }
        })
        .addMigrations(object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN reason TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE Vacation (start INTEGER NOT NULL PRIMARY KEY, end INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE PauseSession (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, day INTEGER NOT NULL, beforeMood TEXT, afterMood TEXT)")
            }
        })
        .addMigrations(object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN groupName TEXT NOT NULL DEFAULT ''")
            }
        })
        .addMigrations(object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN weekdays TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Habit ADD COLUMN cents INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN reference INTEGER NOT NULL DEFAULT 0")
            }
        })
        .addMigrations(object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Entry ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            }
        })
        .addMigrations(object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN reminderMinutes INTEGER NOT NULL DEFAULT -1")
            }
        })
        .addMigrations(object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE TimeCapsule (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "title TEXT NOT NULL, message TEXT NOT NULL, createdAt INTEGER NOT NULL, " +
                        "triggerType TEXT NOT NULL, targetValue INTEGER NOT NULL, openedAt INTEGER)"
                )
            }
        })
        .addMigrations(object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        })
        .addMigrations(object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN step INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE Habit ADD COLUMN timeOfDay TEXT NOT NULL DEFAULT 'ANY'")
                db.execSQL("ALTER TABLE Habit ADD COLUMN cue TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Habit ADD COLUMN everyNDays INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN pausedFrom INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN pausedUntil INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN subtasks TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Habit ADD COLUMN extraReminders TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Habit ADD COLUMN showNameInReminder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN challengeDays INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN challengeStart INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN timerMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Entry ADD COLUMN skipped INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Entry ADD COLUMN frozen INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Entry ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Entry ADD COLUMN completedSubtasks TEXT NOT NULL DEFAULT ''")
            }
        })
        .addMigrations(object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN trackTimes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Entry ADD COLUMN eventTimes TEXT NOT NULL DEFAULT ''")
            }
        })
        .addMigrations(object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN trackingMode TEXT NOT NULL DEFAULT 'STANDARD'")
                db.execSQL("ALTER TABLE Habit ADD COLUMN decimalScale INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE Habit ADD COLUMN projectName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Habit ADD COLUMN projectTarget INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN projectStart INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Habit ADD COLUMN workoutPlans TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Entry ADD COLUMN durationSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE Entry ADD COLUMN workoutName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Entry ADD COLUMN workoutLogs TEXT NOT NULL DEFAULT ''")
            }
        })
        .addMigrations(object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Habit ADD COLUMN rpgAttribute TEXT NOT NULL DEFAULT 'AUTO'")
            }
        })
        .addMigrations(object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Template ADD COLUMN extraConfig TEXT NOT NULL DEFAULT ''")
            }
        })
        .addMigrations(object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Entry ADD COLUMN compensatedWith TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE JournalEntry ADD COLUMN people TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE JournalEntry ADD COLUMN activities TEXT NOT NULL DEFAULT ''")
            }
        })
        .build()
    private val dao = db.dao()

    fun observeHabits() = dao.observeHabits()
    fun observeArchivedHabits() = dao.observeArchivedHabits()
    fun observeVacations() = dao.observeVacations()
    suspend fun vacations() = dao.vacations()
    fun observePauses() = dao.observePauses()
    suspend fun savePause(session: PauseSession) = dao.savePause(session)

    suspend fun vacationUntil(end: Long?) = db.withTransaction {
        val today = LocalDate.now().toEpochDay()
        val active = dao.vacations().firstOrNull { today in it.start..it.end }
        if (end != null) {
            require(end >= today)
            dao.saveVacation(Vacation(active?.start ?: today, end))
        } else if (active != null) {
            if (active.start == today) dao.deleteVacation(today)
            else dao.saveVacation(active.copy(end = today - 1))
        }
    }
    fun observeEntries() = dao.observeEntries()
    fun observeTemplates() = dao.observeTemplates()
    fun observeJournal() = dao.observeJournal()
    fun observeMoods(start: Long, end: Long) = dao.observeMoods(start, end)
    fun observeCapsules() = dao.observeCapsules()

    suspend fun saveCapsule(capsule: TimeCapsule) {
        require(capsule.message.isNotBlank())
        dao.saveCapsule(capsule.copy(title = capsule.title.trim(), message = capsule.message.trim()))
    }

    suspend fun openCapsule(id: Long, day: Long) = dao.markCapsuleOpened(id, day)
    suspend fun deleteCapsule(id: Long) = dao.deleteCapsule(id)

    suspend fun saveJournal(entry: JournalEntry) {
        require(entry.day <= LocalDate.now().toEpochDay())
        val cleanNote = entry.note.trim()
        val cleanPeople = normalizeTags(entry.people)
        val cleanActivities = normalizeTags(entry.activities)
        require(entry.mood != null || cleanNote.isNotBlank() || cleanPeople.isNotEmpty() || cleanActivities.isNotEmpty())
        dao.saveJournal(
            entry.copy(
                note = cleanNote,
                people = cleanPeople,
                activities = cleanActivities,
            )
        )
    }

    suspend fun updateJournalQuick(
        day: Long,
        addPeople: List<String> = emptyList(),
        removePerson: String? = null,
        addActivities: List<String> = emptyList(),
        removeActivity: String? = null,
    ) = db.withTransaction {
        require(day <= LocalDate.now().toEpochDay())
        val current = dao.journal(day) ?: JournalEntry(day = day)
        var people = current.people
        if (addPeople.isNotEmpty()) {
            people = normalizeTags(people + addPeople)
        }
        if (!removePerson.isNullOrBlank()) {
            val target = normalizeTag(removePerson).lowercase()
            people = people.filterNot { it.lowercase() == target }
        }
        var activities = current.activities
        if (addActivities.isNotEmpty()) {
            activities = normalizeTags(activities + addActivities)
        }
        if (!removeActivity.isNullOrBlank()) {
            val target = normalizeTag(removeActivity).lowercase()
            activities = activities.filterNot { it.lowercase() == target }
        }
        val next = current.copy(people = people, activities = activities)
        if (next.hasContent) dao.saveJournal(next) else dao.deleteJournal(day)
    }

    suspend fun deleteJournal(day: Long) = dao.deleteJournal(day)

    suspend fun habits() = dao.habits()
    suspend fun habit(id: Long) = dao.habit(id)
    suspend fun entriesFor(habitId: Long) = dao.entriesFor(habitId)
    fun observeWeek(day: Long) = dao.observeRange(minOf(monday(day), LocalDate.ofEpochDay(day).withDayOfMonth(1).toEpochDay()), day)

    suspend fun pauseHabit(habitId: Long, untilDay: Long?) = db.withTransaction {
        val habit = dao.habit(habitId) ?: return@withTransaction
        val today = LocalDate.now().toEpochDay()
        if (untilDay == null) {
            if (habit.pausedFrom > 0L && habit.pausedFrom < today) {
                dao.update(habit.copy(pausedUntil = today - 1))
            } else {
                dao.update(habit.copy(pausedFrom = 0L, pausedUntil = 0L))
            }
        } else {
            require(untilDay >= today)
            val start = if (habit.isPausedOn(today)) habit.pausedFrom else today
            dao.update(habit.copy(pausedFrom = start, pausedUntil = untilDay))
        }
    }

    suspend fun skipDay(habitId: Long, day: Long, skipped: Boolean = true, note: String = ""): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day)) return@withTransaction null
        val existing = dao.entry(habitId, day)
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = if (skipped) 0 else null,
            beforeTags = existing?.tags.orEmpty(),
            afterTags = if (skipped) existing?.tags.orEmpty() else emptyList(),
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = skipped,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = false,
            beforeNote = existing?.note.orEmpty(),
            afterNote = if (skipped) note.trim().ifEmpty { existing?.note.orEmpty() } else "",
            beforeSubtasks = existing?.completedSubtasks.orEmpty(),
            afterSubtasks = emptyList(),
            beforeTimes = existing?.eventTimes.orEmpty(),
            afterTimes = emptyList(),
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    suspend fun compensateDay(
        habitId: Long,
        day: Long,
        activity: String,
        note: String = "",
        alsoLogInJournal: Boolean = true,
    ): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day)) return@withTransaction null
        val cleanActivity = normalizeTag(activity)
        val existing = dao.entry(habitId, day)
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = if (cleanActivity.isNotEmpty()) 0 else null,
            beforeTags = existing?.tags.orEmpty(),
            afterTags = if (cleanActivity.isNotEmpty()) existing?.tags.orEmpty() else emptyList(),
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = false,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = false,
            beforeNote = existing?.note.orEmpty(),
            afterNote = if (cleanActivity.isNotEmpty()) note.trim().ifEmpty { existing?.note.orEmpty() } else "",
            beforeSubtasks = existing?.completedSubtasks.orEmpty(),
            afterSubtasks = emptyList(),
            beforeTimes = existing?.eventTimes.orEmpty(),
            afterTimes = emptyList(),
            beforeDurationSeconds = existing?.durationSeconds ?: 0,
            afterDurationSeconds = 0,
            beforeWorkoutName = existing?.workoutName.orEmpty(),
            afterWorkoutName = "",
            beforeWorkoutLogs = existing?.workoutLogs.orEmpty(),
            afterWorkoutLogs = emptyList(),
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = cleanActivity,
        )
        write(edit)
        if (cleanActivity.isNotEmpty() && alsoLogInJournal && day <= LocalDate.now().toEpochDay()) {
            val currentJournal = dao.journal(day) ?: JournalEntry(day = day)
            val merged = normalizeTags(currentJournal.activities + cleanActivity)
            dao.saveJournal(currentJournal.copy(activities = merged))
        }
        edit
    }

    suspend fun freezeDay(habitId: Long, day: Long): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day)) return@withTransaction null
        val existing = dao.entry(habitId, day)
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = 0,
            beforeTags = existing?.tags.orEmpty(),
            afterTags = existing?.tags.orEmpty(),
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = false,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = true,
            beforeNote = existing?.note.orEmpty(),
            afterNote = existing?.note.orEmpty(),
            beforeSubtasks = existing?.completedSubtasks.orEmpty(),
            afterSubtasks = emptyList(),
            beforeTimes = existing?.eventTimes.orEmpty(),
            afterTimes = emptyList(),
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    suspend fun toggleSubtask(habitId: Long, day: Long, subtaskIndex: Int): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day) || subtaskIndex !in habit.subtasks.indices) {
            return@withTransaction null
        }
        val existing = dao.entry(habitId, day)
        val current = existing?.completedSubtasks.orEmpty()
        val nextSubs = if (subtaskIndex in current) current - subtaskIndex else (current + subtaskIndex).distinct().sorted()
        val allDone = nextSubs.size == habit.subtasks.size
        val nextCount = when {
            allDone -> maxOf(existing?.count ?: 0, habit.targetOn(day))
            nextSubs.isEmpty() -> null
            else -> (existing?.count ?: 0).coerceAtMost((habit.targetOn(day) - 1).coerceAtLeast(0))
        }
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = nextCount,
            beforeTags = existing?.tags.orEmpty(),
            afterTags = if (nextCount == null) emptyList() else existing?.tags.orEmpty(),
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = false,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = false,
            beforeNote = existing?.note.orEmpty(),
            afterNote = if (nextCount == null) "" else existing?.note.orEmpty(),
            beforeSubtasks = current,
            afterSubtasks = nextSubs,
            beforeTimes = existing?.eventTimes.orEmpty(),
            afterTimes = if (nextCount == null) emptyList() else existing?.eventTimes.orEmpty(),
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    suspend fun addTimedEvent(
        habitId: Long,
        day: Long,
        minuteOfDay: Int,
        amount: Int? = null,
    ): EntryChange? = db.withTransaction {
        require(minuteOfDay in 0..1439)
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day)) return@withTransaction null
        val existing = dao.entry(habitId, day)
        val nonReal = existing?.skipped == true || existing?.frozen == true || !existing?.compensatedWith.isNullOrBlank()
        val baseCount = if (nonReal) 0 else existing?.count ?: 0
        val add = (amount ?: habit.effectiveStep).coerceAtLeast(1)
        val nextCount = (baseCount.toLong() + add.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val beforeTimes = existing?.eventTimes.orEmpty()
        val baseTimes = if (nonReal) emptyList() else beforeTimes
        val nextTimes = (baseTimes + minuteOfDay).sorted()
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = nextCount,
            beforeTags = existing?.tags.orEmpty(),
            afterTags = existing?.tags.orEmpty(),
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = false,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = false,
            beforeNote = existing?.note.orEmpty(),
            afterNote = existing?.note.orEmpty(),
            beforeSubtasks = existing?.completedSubtasks.orEmpty(),
            afterSubtasks = existing?.completedSubtasks.orEmpty(),
            beforeTimes = beforeTimes,
            afterTimes = nextTimes,
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    suspend fun updateTimedEvent(habitId: Long, day: Long, index: Int, newMinute: Int): EntryChange? = db.withTransaction {
        require(newMinute in 0..1439)
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        val existing = dao.entry(habitId, day) ?: return@withTransaction null
        if (index !in existing.eventTimes.indices) return@withTransaction null
        val nextTimes = existing.eventTimes.toMutableList().apply { set(index, newMinute) }.sorted()
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing.count,
            after = existing.count,
            beforeTags = existing.tags,
            afterTags = existing.tags,
            beforeSkipped = existing.skipped,
            afterSkipped = existing.skipped,
            beforeFrozen = existing.frozen,
            afterFrozen = existing.frozen,
            beforeNote = existing.note,
            afterNote = existing.note,
            beforeSubtasks = existing.completedSubtasks,
            afterSubtasks = existing.completedSubtasks,
            beforeTimes = existing.eventTimes,
            afterTimes = nextTimes,
            beforeCompensatedWith = existing.compensatedWith,
            afterCompensatedWith = existing.compensatedWith,
        )
        write(edit)
        edit
    }

    suspend fun removeTimedEvent(habitId: Long, day: Long, index: Int): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        val existing = dao.entry(habitId, day) ?: return@withTransaction null
        if (index !in existing.eventTimes.indices) return@withTransaction null
        val nextTimes = existing.eventTimes.filterIndexed { i, _ -> i != index }
        val reduced = existing.count - habit.effectiveStep
        val nextCount = when {
            reduced > 0 -> reduced
            nextTimes.isNotEmpty() -> nextTimes.size
            else -> null
        }
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing.count,
            after = nextCount,
            beforeTags = existing.tags,
            afterTags = if (nextCount == null) emptyList() else existing.tags,
            beforeSkipped = existing.skipped,
            afterSkipped = false,
            beforeFrozen = existing.frozen,
            afterFrozen = false,
            beforeNote = existing.note,
            afterNote = if (nextCount == null) "" else existing.note,
            beforeSubtasks = existing.completedSubtasks,
            afterSubtasks = if (nextCount == null) emptyList() else existing.completedSubtasks,
            beforeTimes = existing.eventTimes,
            afterTimes = if (nextCount == null) emptyList() else nextTimes,
            beforeCompensatedWith = existing.compensatedWith,
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    suspend fun save(habit: Habit) = db.withTransaction {
        if (habit.id == 0L) {
            val nextOrder = if (habit.sortOrder == 0) {
                (dao.habits().maxOfOrNull { it.sortOrder }?.plus(1)) ?: 0
            } else habit.sortOrder
            dao.insert(habit.copy(sortOrder = nextOrder))
        } else {
            val prev = dao.habit(habit.id)
            dao.update(habit)
            if (prev != null && prev.safeScale != habit.safeScale) {
                val oldScale = prev.safeScale.toLong()
                val newScale = habit.safeScale.toLong()
                dao.entriesFor(habit.id).forEach { entry ->
                    if (!entry.skipped && !entry.frozen && entry.count > 0) {
                        val rescaled = ((entry.count.toLong() * newScale + oldScale / 2L) / oldScale)
                            .coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
                        dao.upsert(entry.copy(count = rescaled))
                    }
                }
            }
        }
    }

    suspend fun logCardioSession(
        habitId: Long,
        day: Long,
        distanceScaled: Int,
        durationSeconds: Int,
        note: String = "",
    ): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day)) return@withTransaction null
        val existing = dao.entry(habitId, day)
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = distanceScaled.coerceAtLeast(1),
            beforeTags = existing?.tags.orEmpty(),
            afterTags = existing?.tags.orEmpty(),
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = false,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = false,
            beforeNote = existing?.note.orEmpty(),
            afterNote = note.trim().ifEmpty { existing?.note.orEmpty() },
            beforeSubtasks = existing?.completedSubtasks.orEmpty(),
            afterSubtasks = existing?.completedSubtasks.orEmpty(),
            beforeTimes = existing?.eventTimes.orEmpty(),
            afterTimes = existing?.eventTimes.orEmpty(),
            beforeDurationSeconds = existing?.durationSeconds ?: 0,
            afterDurationSeconds = durationSeconds.coerceAtLeast(0),
            beforeWorkoutName = existing?.workoutName.orEmpty(),
            afterWorkoutName = existing?.workoutName.orEmpty(),
            beforeWorkoutLogs = existing?.workoutLogs.orEmpty(),
            afterWorkoutLogs = existing?.workoutLogs.orEmpty(),
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    suspend fun logWorkoutSession(
        habitId: Long,
        day: Long,
        workoutName: String,
        logs: List<ExerciseLog>,
        durationSeconds: Int = 0,
        note: String = "",
    ): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day)) return@withTransaction null
        val existing = dao.entry(habitId, day)
        val doneCount = logs.count { it.done }
        val nextCount = if (doneCount > 0) maxOf(habit.targetOn(day), existing?.count ?: 0) else existing?.count
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = nextCount,
            beforeTags = existing?.tags.orEmpty(),
            afterTags = existing?.tags.orEmpty(),
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = false,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = false,
            beforeNote = existing?.note.orEmpty(),
            afterNote = note.trim().ifEmpty { existing?.note.orEmpty() },
            beforeSubtasks = existing?.completedSubtasks.orEmpty(),
            afterSubtasks = existing?.completedSubtasks.orEmpty(),
            beforeTimes = existing?.eventTimes.orEmpty(),
            afterTimes = existing?.eventTimes.orEmpty(),
            beforeDurationSeconds = existing?.durationSeconds ?: 0,
            afterDurationSeconds = durationSeconds.coerceAtLeast(0),
            beforeWorkoutName = existing?.workoutName.orEmpty(),
            afterWorkoutName = workoutName.trim(),
            beforeWorkoutLogs = existing?.workoutLogs.orEmpty(),
            afterWorkoutLogs = logs,
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    suspend fun reorderHabits(orderedIds: List<Long>) = db.withTransaction {
        orderedIds.forEachIndexed { index, id ->
            dao.setSortOrder(id, index)
        }
    }

    suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived)

    suspend fun delete(id: Long) = dao.delete(id)

    // A zero delta explicitly confirms zero; undoing the last entry restores "no data".
    suspend fun change(habitId: Long, day: Long, delta: Int, eventMinute: Int? = null): EntryChange? = db.withTransaction {
        if (dao.vacations().paused(day)) return@withTransaction null
        val habit = dao.habit(habitId) ?: return@withTransaction null
        if (habit.archived || habit.isPausedOn(day) || !habit.isScheduledOn(day)) return@withTransaction null
        val existing = dao.entry(habitId, day)
        val nonReal = existing?.skipped == true || existing?.frozen == true || !existing?.compensatedWith.isNullOrBlank()
        val count = if (nonReal) null else existing?.count
        val tags = existing?.tags.orEmpty()
        val note = existing?.note.orEmpty()
        val subs = existing?.completedSubtasks.orEmpty()
        val beforeTimes = existing?.eventTimes.orEmpty()
        val activeTimes = if (nonReal) emptyList() else beforeTimes
        val next = when {
            delta == 0 && habit.goalType == GoalType.MAXIMUM && count == null -> 0
            delta == 0 -> count
            delta < 0 && (count ?: 0) + delta <= 0 -> null
            delta > 0 && (count ?: 0).toLong() + delta.toLong() >= Int.MAX_VALUE -> Int.MAX_VALUE
            else -> (count ?: 0) + delta
        }
        if (next == existing?.count && !nonReal) return@withTransaction null
        val today = LocalDate.now().toEpochDay()
        val nextTimes = when {
            next == null || next == 0 -> emptyList()
            delta > 0 && (habit.tracksEventTimes || activeTimes.isNotEmpty() || eventMinute != null) -> {
                val minute = eventMinute ?: if (day == today) {
                    val now = LocalTime.now()
                    now.hour * 60 + now.minute
                } else null
                if (minute != null && minute in 0..1439) (activeTimes + minute).sorted() else activeTimes
            }
            delta < 0 && activeTimes.isNotEmpty() -> activeTimes.dropLast(1)
            else -> activeTimes
        }
        val edit = EntryChange(
            habit = habit,
            day = day,
            before = existing?.count,
            after = next,
            beforeTags = tags,
            afterTags = if (next == null) emptyList() else tags,
            beforeSkipped = existing?.skipped ?: false,
            afterSkipped = false,
            beforeFrozen = existing?.frozen ?: false,
            afterFrozen = false,
            beforeNote = note,
            afterNote = if (next == null) "" else note,
            beforeSubtasks = subs,
            afterSubtasks = if (next == null) emptyList() else subs,
            beforeTimes = beforeTimes,
            afterTimes = nextTimes,
            beforeDurationSeconds = existing?.durationSeconds ?: 0,
            afterDurationSeconds = if (next == null) 0 else existing?.durationSeconds ?: 0,
            beforeWorkoutName = existing?.workoutName.orEmpty(),
            afterWorkoutName = if (next == null) "" else existing?.workoutName.orEmpty(),
            beforeWorkoutLogs = existing?.workoutLogs.orEmpty(),
            afterWorkoutLogs = if (next == null) emptyList() else existing?.workoutLogs.orEmpty(),
            beforeCompensatedWith = existing?.compensatedWith.orEmpty(),
            afterCompensatedWith = "",
        )
        write(edit)
        edit
    }

    // An intervening widget tap must not be overwritten by the editor or undo.
    suspend fun replace(edit: EntryChange): Boolean = db.withTransaction {
        val current = dao.entry(edit.habit.id, edit.day)
        if (edit.habit.archived || edit.day > LocalDate.now().toEpochDay() || edit.habit.isPausedOn(edit.day) ||
            !edit.habit.isScheduledOn(edit.day) || dao.vacations().paused(edit.day) ||
            dao.habit(edit.habit.id) != edit.habit ||
            current?.count != edit.before || current?.tags.orEmpty() != edit.beforeTags ||
            (current?.skipped ?: false) != edit.beforeSkipped ||
            (current?.frozen ?: false) != edit.beforeFrozen ||
            current?.note.orEmpty() != edit.beforeNote ||
            current?.completedSubtasks.orEmpty() != edit.beforeSubtasks ||
            current?.eventTimes.orEmpty() != edit.beforeTimes ||
            (current?.durationSeconds ?: 0) != edit.beforeDurationSeconds ||
            current?.workoutName.orEmpty() != edit.beforeWorkoutName ||
            current?.workoutLogs.orEmpty() != edit.beforeWorkoutLogs ||
            current?.compensatedWith.orEmpty() != edit.beforeCompensatedWith
        ) return@withTransaction false
        write(edit)
        true
    }

    private suspend fun write(edit: EntryChange) {
        if (edit.after == null && !edit.afterSkipped && !edit.afterFrozen && edit.afterCompensatedWith.isBlank()) {
            dao.deleteEntry(edit.habit.id, edit.day)
        } else {
            dao.upsert(
                Entry(
                    habitId = edit.habit.id,
                    day = edit.day,
                    count = edit.after ?: 0,
                    tags = normalizeTags(edit.afterTags),
                    skipped = edit.afterSkipped,
                    frozen = edit.afterFrozen,
                    note = edit.afterNote.trim().take(240),
                    completedSubtasks = edit.afterSubtasks.distinct().sorted(),
                    eventTimes = edit.afterTimes.filter { it in 0..1439 }.sorted(),
                    durationSeconds = edit.afterDurationSeconds.coerceAtLeast(0),
                    workoutName = edit.afterWorkoutName.trim().take(48),
                    workoutLogs = edit.afterWorkoutLogs,
                    compensatedWith = normalizeTag(edit.afterCompensatedWith),
                )
            )
        }
    }

    suspend fun saveTemplate(t: Template) = dao.insertTemplate(t)
    suspend fun deleteTemplate(id: Long) = dao.deleteTemplate(id)

    companion object {
        @Volatile private var instance: HabitRepository? = null
        fun get(context: Context): HabitRepository =
            instance ?: synchronized(this) {
                instance ?: HabitRepository(context).also { instance = it }
            }
    }
}
