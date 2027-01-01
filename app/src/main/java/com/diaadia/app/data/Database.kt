package com.diaadia.app.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class GoalType { MINIMUM, MAXIMUM, WEEKLY, MONTHLY }

enum class TrackingMode(val label: String, val emoji: String, val subtitle: String) {
    STANDARD("Estándar", "✨", "Hábito general, contador o reducción"),
    READING("Lectura / Proyecto", "📖", "Capítulos, páginas o meta acumulada"),
    CARDIO("Cardio / Distancia", "🏃", "Kilómetros, duración y ritmo min/km"),
    STRENGTH("Fuerza / Rutina", "🏋️", "Planes A/B/C, ejercicios, series y peso"),
}

enum class RpgAttribute(
    val shortLabel: String,
    val label: String,
    val emoji: String,
    val color: Long,
    val subtitle: String,
) {
    AUTO("Auto", "Automático", "🎲", 0xFF607D8B, "Detecta el atributo según el hábito"),
    STR("FUE", "Fuerza", "⚔️", 0xFFC94F6D, "Gimnasio, pesas, potencia y esfuerzo físico"),
    DEX("DES", "Destreza", "🏹", 0xFF2E7D6B, "Cardio, correr, agilidad, estiramientos"),
    CON("CON", "Constitución", "🛡️", 0xFFD9822B, "Salud, sueño, hidratación y autocontrol"),
    INT("INT", "Inteligencia", "📖", 0xFF3F7CAC, "Lectura, estudio, idiomas y proyectos"),
    WIS("SAB", "Sabiduría", "🔮", 0xFF8E5BB5, "Meditación, diario, calma y mindfulness"),
    CHA("CAR", "Carisma", "👑", 0xFFB8860B, "Relaciones, orden, hogar y presencia");

    companion object {
        val PLAYABLE = listOf(STR, DEX, CON, INT, WIS, CHA)
    }
}

data class ExercisePlan(
    val name: String,
    val sets: Int = 3,
    val reps: Int = 10,
    val weightTenths: Int = 0, // 625 = 62.5 kg, 0 = bodyweight
    val isTimed: Boolean = false, // true = reps holds seconds (e.g. Plancha 3×45s)
)

data class WorkoutPlan(
    val name: String,
    val exercises: List<ExercisePlan> = emptyList(),
)

data class ExerciseLog(
    val name: String,
    val sets: Int,
    val reps: Int,
    val weightTenths: Int,
    val done: Boolean = true,
    val isTimed: Boolean = false,
)

private fun cleanPlanText(raw: String): String =
    raw.replace(Regex("[\\r\\n\\t|;]"), " ").replace(Regex("\\s+"), " ").trim().take(48)

fun formatScaled(raw: Long, scale: Int): String {
    val s = if (scale == 10 || scale == 100) scale else 1
    if (s == 1) return raw.toString()
    val sign = if (raw < 0L) "−" else ""
    val abs = kotlin.math.abs(raw)
    val whole = abs / s
    val frac = abs % s
    if (frac == 0L) return "$sign$whole"
    val fracStr = if (s == 10) frac.toString() else "%02d".format(frac).trimEnd('0')
    return "$sign$whole,$fracStr"
}

fun formatScaled(raw: Int, scale: Int): String = formatScaled(raw.toLong(), scale)

fun parseScaled(text: String, scale: Int): Int? {
    val s = if (scale == 10 || scale == 100) scale else 1
    val normalized = text.trim().replace(',', '.')
    if (normalized.isEmpty()) return null
    val bd = normalized.toBigDecimalOrNull() ?: return null
    if (bd.signum() < 0) return null
    val scaled = bd.multiply(java.math.BigDecimal.valueOf(s.toLong()))
    val rounded = scaled.setScale(0, java.math.RoundingMode.HALF_UP)
    val longVal = rounded.longValueExact()
    if (longVal !in 0L..Int.MAX_VALUE.toLong()) return null
    return longVal.toInt()
}

enum class TimeOfDay(val label: String, val emoji: String) {
    ANY("Cualquier hora", "✨"),
    MORNING("Mañana", "🌅"),
    AFTERNOON("Tarde", "☀️"),
    EVENING("Noche", "🌙"),
}

data class DatedLimit(val day: Long, val value: Int, val step: Int = 0, val finalValue: Int = value) {
    fun on(date: Long): Int {
        if (step == 0 || date <= day) return value
        val distance = kotlin.math.abs(finalValue.toLong() - value)
        val change = minOf(distance, (date - day) / 7 * step)
        return (if (finalValue > value) value + change else value - change).toInt()
    }
}

const val ALL_DAYS = 127

data class Weekdays(val changes: Map<Long, Int> = emptyMap()) {
    fun mask(day: Long) = changes.filterKeys { it <= day }.maxByOrNull { it.key }?.value ?: ALL_DAYS
    fun includes(day: Long) = changes.isEmpty() || mask(day) and (1 shl Math.floorMod(day + 3, 7L).toInt()) != 0
    fun starting(day: Long, mask: Int) = if (mask == mask(day)) this else Weekdays(changes + (day to mask))
}

const val MAX_TAG_LENGTH = 36
const val MAX_TAGS_PER_ENTRY = 16

fun normalizeTag(raw: String): String =
    raw.trim().replace(Regex("\\s+"), " ").take(MAX_TAG_LENGTH).trim()

fun normalizeTags(tags: Iterable<String>): List<String> {
    val seen = HashSet<String>()
    val result = ArrayList<String>()
    for (raw in tags) {
        val clean = normalizeTag(raw)
        if (clean.isNotEmpty() && seen.add(clean.lowercase())) {
            result.add(clean)
            if (result.size >= MAX_TAGS_PER_ENTRY) break
        }
    }
    return result
}

class LimitConverter {
    @TypeConverter
    fun encode(limits: List<DatedLimit>) = limits.joinToString(";") {
        "${it.day}:${it.value}" + if (it.step == 0) "" else ":${it.step}:${it.finalValue}"
    }

    @TypeConverter
    fun decode(value: String): List<DatedLimit> = if (value.isEmpty()) emptyList() else value.split(';').map {
        val fields = it.split(':')
        require(fields.size == 2 || fields.size == 4)
        val start = fields[1].toInt()
        DatedLimit(fields[0].toLong(), start, fields.getOrNull(2)?.toInt() ?: 0, fields.getOrNull(3)?.toInt() ?: start)
    }

    @TypeConverter
    fun encodeDays(days: Weekdays) = days.changes.toSortedMap().entries.joinToString(";") { "${it.key}:${it.value}" }

    @TypeConverter
    fun decodeDays(value: String) = Weekdays(if (value.isEmpty()) emptyMap() else value.split(';').associate {
        it.substringBefore(':').toLong() to it.substringAfter(':').toInt().also { mask -> require(mask in 1..ALL_DAYS) }
    })

    @TypeConverter
    fun encodeTags(tags: List<String>) = normalizeTags(tags).joinToString("\n")

    @TypeConverter
    fun decodeTags(value: String): List<String> =
        if (value.isEmpty()) emptyList() else normalizeTags(value.split('\n'))

    @TypeConverter
    fun encodeIntList(values: List<Int>): String = values.sorted().joinToString(",")

    @TypeConverter
    fun decodeIntList(value: String): List<Int> =
        if (value.isBlank()) emptyList() else value.split(',').mapNotNull { it.trim().toIntOrNull() }.sorted()

    @TypeConverter
    fun encodeWorkoutPlans(plans: List<WorkoutPlan>): String = plans.mapNotNull { plan ->
        val pName = cleanPlanText(plan.name)
        if (pName.isEmpty()) return@mapNotNull null
        val exStr = plan.exercises.mapNotNull { ex ->
            val eName = cleanPlanText(ex.name)
            if (eName.isEmpty()) return@mapNotNull null
            val base = "$eName\t${ex.sets.coerceIn(1, 99)}\t${ex.reps.coerceIn(1, 999)}\t${ex.weightTenths.coerceIn(0, 99999)}"
            if (ex.isTimed) "$base\t1" else base
        }.joinToString(";")
        "$pName|$exStr"
    }.joinToString("\n")

    @TypeConverter
    fun decodeWorkoutPlans(value: String): List<WorkoutPlan> {
        if (value.isBlank()) return emptyList()
        return value.split('\n').mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val sep = line.indexOf('|')
            val pName = cleanPlanText(if (sep >= 0) line.substring(0, sep) else line)
            if (pName.isEmpty()) return@mapNotNull null
            val rawEx = if (sep >= 0) line.substring(sep + 1) else ""
            val exercises = if (rawEx.isBlank()) emptyList() else rawEx.split(';').mapNotNull { chunk ->
                val parts = chunk.split('\t')
                val eName = cleanPlanText(parts.getOrNull(0).orEmpty())
                if (eName.isEmpty()) return@mapNotNull null
                val sets = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 99) ?: 3
                val reps = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 999) ?: 10
                val weight = parts.getOrNull(3)?.toIntOrNull()?.coerceIn(0, 99999) ?: 0
                val isTimed = (parts.getOrNull(4)?.toIntOrNull() ?: 0) != 0
                ExercisePlan(eName, sets, reps, weight, isTimed)
            }
            WorkoutPlan(pName, exercises)
        }
    }

    @TypeConverter
    fun encodeExerciseLogs(logs: List<ExerciseLog>): String = logs.mapNotNull { log ->
        val eName = cleanPlanText(log.name)
        if (eName.isEmpty()) return@mapNotNull null
        val base = "$eName\t${log.sets.coerceIn(1, 99)}\t${log.reps.coerceIn(1, 999)}\t${log.weightTenths.coerceIn(0, 99999)}\t${if (log.done) 1 else 0}"
        if (log.isTimed) "$base\t1" else base
    }.joinToString("\n")

    @TypeConverter
    fun decodeExerciseLogs(value: String): List<ExerciseLog> {
        if (value.isBlank()) return emptyList()
        return value.split('\n').mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split('\t')
            val eName = cleanPlanText(parts.getOrNull(0).orEmpty())
            if (eName.isEmpty()) return@mapNotNull null
            val sets = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 99) ?: 3
            val reps = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 999) ?: 10
            val weight = parts.getOrNull(3)?.toIntOrNull()?.coerceIn(0, 99999) ?: 0
            val done = (parts.getOrNull(4)?.toIntOrNull() ?: 1) != 0
            val isTimed = (parts.getOrNull(5)?.toIntOrNull() ?: 0) != 0
            ExerciseLog(eName, sets, reps, weight, done, isTimed)
        }
    }
}

@Entity
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val color: Long,
    @ColumnInfo(name = "dailyGoal") val target: Int = 1,
    @ColumnInfo(defaultValue = "'MINIMUM'") val goalType: GoalType = GoalType.MINIMUM,
    val createdAt: Long, // epoch day
    val archived: Boolean = false,
    @ColumnInfo(defaultValue = "''") val unit: String = "",
    @ColumnInfo(defaultValue = "''") val limits: List<DatedLimit> = emptyList(),
    @ColumnInfo(defaultValue = "''") val reason: String = "",
    @ColumnInfo(defaultValue = "''") val groupName: String = "",
    @ColumnInfo(defaultValue = "''") val weekdays: Weekdays = Weekdays(),
    @ColumnInfo(defaultValue = "0") val cents: Long = 0,
    @ColumnInfo(defaultValue = "0") val reference: Int = 0,
    @ColumnInfo(defaultValue = "-1") val reminderMinutes: Int = -1,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "1") val step: Int = 1,
    @ColumnInfo(defaultValue = "'ANY'") val timeOfDay: TimeOfDay = TimeOfDay.ANY,
    @ColumnInfo(defaultValue = "''") val cue: String = "",
    @ColumnInfo(defaultValue = "0") val everyNDays: Int = 0,
    @ColumnInfo(defaultValue = "0") val pausedFrom: Long = 0,
    @ColumnInfo(defaultValue = "0") val pausedUntil: Long = 0,
    @ColumnInfo(defaultValue = "''") val subtasks: List<String> = emptyList(),
    @ColumnInfo(defaultValue = "''") val extraReminders: List<Int> = emptyList(),
    @ColumnInfo(defaultValue = "0") val showNameInReminder: Boolean = false,
    @ColumnInfo(defaultValue = "0") val challengeDays: Int = 0,
    @ColumnInfo(defaultValue = "0") val challengeStart: Long = 0,
    @ColumnInfo(defaultValue = "0") val timerMinutes: Int = 0,
    @ColumnInfo(defaultValue = "0") val trackTimes: Boolean = false,
    @ColumnInfo(defaultValue = "'STANDARD'") val trackingMode: TrackingMode = TrackingMode.STANDARD,
    @ColumnInfo(defaultValue = "1") val decimalScale: Int = 1,
    @ColumnInfo(defaultValue = "''") val projectName: String = "",
    @ColumnInfo(defaultValue = "0") val projectTarget: Int = 0,
    @ColumnInfo(defaultValue = "0") val projectStart: Long = 0,
    @ColumnInfo(defaultValue = "''") val workoutPlans: List<WorkoutPlan> = emptyList(),
    @ColumnInfo(defaultValue = "'AUTO'") val rpgAttribute: RpgAttribute = RpgAttribute.AUTO,
) {
    val tracksEventTimes: Boolean get() = trackTimes || goalType == GoalType.MAXIMUM
    val safeScale: Int get() = if (decimalScale == 10 || decimalScale == 100) decimalScale else 1
    fun formatAmount(raw: Number): String = formatScaled(raw.toLong(), safeScale)
    fun formatQuantity(raw: Number): String = "${formatAmount(raw)} $unit".trimEnd()
    fun targetOn(day: Long): Int = if (goalType != GoalType.WEEKLY && goalType != GoalType.MONTHLY) {
        limits.lastOrNull { it.day <= day }?.on(day) ?: target
    } else target

    fun isPausedOn(day: Long): Boolean = pausedFrom > 0L && pausedUntil >= pausedFrom && day in pausedFrom..pausedUntil

    fun isScheduledOn(day: Long): Boolean = when {
        everyNDays >= 2 -> day >= createdAt && Math.floorMod(day - createdAt, everyNDays.toLong()) == 0L
        else -> weekdays.includes(day)
    }

    fun reminderTime(): java.time.LocalTime? =
        if (reminderMinutes in 0..1439) java.time.LocalTime.of(reminderMinutes / 60, reminderMinutes % 60) else null

    fun allReminderTimes(): List<java.time.LocalTime> = buildSet {
        if (reminderMinutes in 0..1439) add(reminderMinutes)
        extraReminders.filter { it in 0..1439 }.forEach(::add)
    }.sorted().map { java.time.LocalTime.of(it / 60, it % 60) }

    val effectiveStep: Int get() = step.coerceAtLeast(1)
}

@Entity(
    primaryKeys = ["habitId", "day"],
    foreignKeys = [ForeignKey(Habit::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("habitId")],
)
data class Entry(
    val habitId: Long,
    val day: Long,
    val count: Int,
    @ColumnInfo(defaultValue = "''") val tags: List<String> = emptyList(),
    @ColumnInfo(defaultValue = "0") val skipped: Boolean = false,
    @ColumnInfo(defaultValue = "0") val frozen: Boolean = false,
    @ColumnInfo(defaultValue = "''") val note: String = "",
    @ColumnInfo(defaultValue = "''") val completedSubtasks: List<Int> = emptyList(),
    @ColumnInfo(defaultValue = "''") val eventTimes: List<Int> = emptyList(),
    @ColumnInfo(defaultValue = "0") val durationSeconds: Int = 0,
    @ColumnInfo(defaultValue = "''") val workoutName: String = "",
    @ColumnInfo(defaultValue = "''") val workoutLogs: List<ExerciseLog> = emptyList(),
    @ColumnInfo(defaultValue = "''") val compensatedWith: String = "",
)

enum class Mood { VERY_LOW, LOW, NEUTRAL, GOOD, GREAT }

enum class CapsuleTrigger { DATE, STREAK, COMPLETIONS }

@Entity
data class TimeCapsule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val createdAt: Long,
    val triggerType: CapsuleTrigger,
    val targetValue: Long,
    val openedAt: Long? = null,
)

@Entity
data class Vacation(@PrimaryKey val start: Long, val end: Long)

fun List<Vacation>.paused(day: Long) = any { day in it.start..it.end }

@Entity
data class PauseSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val beforeMood: Mood?,
    val afterMood: Mood?,
)

@Entity
data class JournalEntry(
    @PrimaryKey val day: Long,
    val mood: Mood? = null,
    val note: String = "",
    @ColumnInfo(defaultValue = "''") val people: List<String> = emptyList(),
    @ColumnInfo(defaultValue = "''") val activities: List<String> = emptyList(),
) {
    val hasContent: Boolean
        get() = mood != null || note.isNotBlank() || people.isNotEmpty() || activities.isNotEmpty()
}

data class MoodRecord(val day: Long, val mood: Mood)

@Entity
data class Template(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val color: Long,
    @ColumnInfo(name = "dailyGoal") val target: Int,
    @ColumnInfo(defaultValue = "'MINIMUM'") val goalType: GoalType = GoalType.MINIMUM,
    @ColumnInfo(defaultValue = "''") val unit: String = "",
    @ColumnInfo(defaultValue = "''") val extraConfig: String = "",
)

data class TemplateExtraConfig(
    val mode: TrackingMode = TrackingMode.STANDARD,
    val scale: Int = 1,
    val step: Int = 1,
    val timeOfDay: TimeOfDay = TimeOfDay.ANY,
    val cue: String = "",
    val everyNDays: Int = 0,
    val timerMinutes: Int = 0,
    val trackTimes: Boolean = false,
    val subtasks: List<String> = emptyList(),
    val projectName: String = "",
    val projectTarget: Int = 0,
    val workoutPlans: List<WorkoutPlan> = emptyList(),
    val rpgAttribute: RpgAttribute = RpgAttribute.AUTO,
) {
    fun toJson(): String {
        val conv = LimitConverter()
        return org.json.JSONObject().apply {
            put("mode", mode.name)
            put("scale", scale)
            put("step", step)
            put("timeOfDay", timeOfDay.name)
            if (cue.isNotBlank()) put("cue", cue)
            if (everyNDays >= 2) put("everyNDays", everyNDays)
            if (timerMinutes > 0) put("timerMinutes", timerMinutes)
            if (trackTimes) put("trackTimes", true)
            if (subtasks.isNotEmpty()) put("subtasks", conv.encodeTags(subtasks))
            if (projectName.isNotBlank()) put("projectName", projectName)
            if (projectTarget > 0) put("projectTarget", projectTarget)
            if (workoutPlans.isNotEmpty()) put("workoutPlans", conv.encodeWorkoutPlans(workoutPlans))
            if (rpgAttribute != RpgAttribute.AUTO) put("rpgAttribute", rpgAttribute.name)
        }.toString()
    }
}

fun Template.parseExtraConfig(): TemplateExtraConfig {
    if (extraConfig.isBlank()) return TemplateExtraConfig()
    return runCatching {
        val o = org.json.JSONObject(extraConfig)
        val conv = LimitConverter()
        TemplateExtraConfig(
            mode = runCatching { TrackingMode.valueOf(o.optString("mode", "STANDARD")) }.getOrDefault(TrackingMode.STANDARD),
            scale = o.optInt("scale", 1).let { if (it == 10 || it == 100) it else 1 },
            step = o.optInt("step", 1).coerceAtLeast(1),
            timeOfDay = runCatching { TimeOfDay.valueOf(o.optString("timeOfDay", "ANY")) }.getOrDefault(TimeOfDay.ANY),
            cue = o.optString("cue", ""),
            everyNDays = o.optInt("everyNDays", 0).coerceIn(0, 30),
            timerMinutes = o.optInt("timerMinutes", 0).coerceIn(0, 600),
            trackTimes = o.optBoolean("trackTimes", false),
            subtasks = o.optString("subtasks", "").takeIf { it.isNotBlank() }?.let(conv::decodeTags).orEmpty(),
            projectName = o.optString("projectName", ""),
            projectTarget = o.optInt("projectTarget", 0).coerceAtLeast(0),
            workoutPlans = o.optString("workoutPlans", "").takeIf { it.isNotBlank() }?.let(conv::decodeWorkoutPlans).orEmpty(),
            rpgAttribute = runCatching { RpgAttribute.valueOf(o.optString("rpgAttribute", "AUTO")) }.getOrDefault(RpgAttribute.AUTO),
        )
    }.getOrDefault(TemplateExtraConfig())
}

enum class FinanceTxType(val label: String) {
    EXPENSE("Gasto"),
    INCOME("Ingreso"),
    TRANSFER("Traspaso"),
}

enum class FinanceAccountKind(val label: String, val emoji: String) {
    BANK("Cuenta bancaria", "🏦"),
    CASH("Efectivo", "💵"),
    SAVINGS("Ahorro", "🐷"),
    CARD("Tarjeta", "💳"),
}

enum class FinanceFrequency(val label: String, val shortLabel: String) {
    WEEKLY("Semanal", "sem."),
    BIWEEKLY("Quincenal", "15 d"),
    MONTHLY("Mensual", "mes"),
    QUARTERLY("Trimestral", "trim."),
    YEARLY("Anual", "año"),
}

@Entity
data class FinanceAccount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "🏦",
    val color: Long = 0xFF3F7CAC,
    val kind: FinanceAccountKind = FinanceAccountKind.BANK,
    val initialCents: Long = 0L,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
)

@Entity
data class FinanceTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val amountCents: Long,
    val type: FinanceTxType,
    val category: String,
    val accountId: Long,
    val toAccountId: Long? = null,
    val note: String = "",
    val recurringId: Long? = null,
)

@Entity
data class FinanceBudget(
    @PrimaryKey val category: String,
    val monthlyLimitCents: Long,
)

@Entity
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "🎯",
    val color: Long = 0xFF2E7D6B,
    val targetCents: Long,
    val savedCents: Long = 0L,
    val deadlineDay: Long? = null,
    val accountId: Long? = null,
)

@Entity
data class FinanceRecurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountCents: Long,
    val type: FinanceTxType = FinanceTxType.EXPENSE,
    val category: String,
    val accountId: Long,
    val dayOfMonth: Int = 1,
    val active: Boolean = true,
    val lastAppliedMonth: Int = 0,
    @ColumnInfo(defaultValue = "'MONTHLY'") val frequency: FinanceFrequency = FinanceFrequency.MONTHLY,
    @ColumnInfo(defaultValue = "1") val monthOfYear: Int = 1,
    @ColumnInfo(defaultValue = "0") val lastAppliedDay: Long = 0L,
)

@Dao
interface HabitDao {
    @Query("SELECT * FROM Vacation ORDER BY start")
    fun observeVacations(): Flow<List<Vacation>>

    @Query("SELECT * FROM Vacation ORDER BY start")
    suspend fun vacations(): List<Vacation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVacation(vacation: Vacation)

    @Query("DELETE FROM Vacation WHERE start = :start")
    suspend fun deleteVacation(start: Long)

    @Insert
    suspend fun savePause(session: PauseSession)

    @Query("SELECT * FROM PauseSession ORDER BY id DESC")
    fun observePauses(): Flow<List<PauseSession>>

    @Query("SELECT * FROM JournalEntry ORDER BY day DESC")
    fun observeJournal(): Flow<List<JournalEntry>>

    @Query("SELECT * FROM JournalEntry WHERE day = :day")
    suspend fun journal(day: Long): JournalEntry?

    @Query("SELECT day, mood FROM JournalEntry WHERE mood IS NOT NULL AND day BETWEEN :start AND :end")
    fun observeMoods(start: Long, end: Long): Flow<List<MoodRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveJournal(entry: JournalEntry)

    @Query("DELETE FROM JournalEntry WHERE day = :day")
    suspend fun deleteJournal(day: Long)

    @Query("SELECT * FROM Habit WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM Habit WHERE archived = 1 ORDER BY sortOrder, id")
    fun observeArchivedHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM Habit WHERE archived = 0 ORDER BY sortOrder, id")
    suspend fun habits(): List<Habit>

    @Query("UPDATE Habit SET sortOrder = :order WHERE id = :id")
    suspend fun setSortOrder(id: Long, order: Int)

    @Query("UPDATE Habit SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("SELECT * FROM Habit WHERE id = :id")
    suspend fun habit(id: Long): Habit?

    @Insert
    suspend fun insert(habit: Habit): Long

    @Update
    suspend fun update(habit: Habit)

    @Query("DELETE FROM Habit WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM Entry")
    fun observeEntries(): Flow<List<Entry>>

    @Query("SELECT * FROM Entry WHERE habitId = :habitId")
    suspend fun entriesFor(habitId: Long): List<Entry>

    @Query("SELECT * FROM Entry WHERE day BETWEEN :start AND :end")
    fun observeRange(start: Long, end: Long): Flow<List<Entry>>

    @Query("SELECT * FROM Entry WHERE habitId = :habitId AND day = :day")
    suspend fun entry(habitId: Long, day: Long): Entry?

    @Query("SELECT count FROM Entry WHERE habitId = :habitId AND day = :day")
    suspend fun count(habitId: Long, day: Long): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: Entry)

    @Query("DELETE FROM Entry WHERE habitId = :habitId AND day = :day")
    suspend fun deleteEntry(habitId: Long, day: Long)

    @Query("SELECT * FROM Template ORDER BY id")
    fun observeTemplates(): Flow<List<Template>>

    @Insert
    suspend fun insertTemplate(template: Template)

    @Query("DELETE FROM Template WHERE id = :id")
    suspend fun deleteTemplate(id: Long)

    @Query("SELECT * FROM TimeCapsule ORDER BY id DESC")
    fun observeCapsules(): Flow<List<TimeCapsule>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCapsule(capsule: TimeCapsule)

    @Query("UPDATE TimeCapsule SET openedAt = :day WHERE id = :id")
    suspend fun markCapsuleOpened(id: Long, day: Long)

    @Query("DELETE FROM TimeCapsule WHERE id = :id")
    suspend fun deleteCapsule(id: Long)

    // ── Finance module ──────────────────────────────────────────────────────
    @Query("SELECT * FROM FinanceAccount ORDER BY sortOrder, id")
    fun observeFinanceAccounts(): Flow<List<FinanceAccount>>

    @Query("SELECT * FROM FinanceAccount ORDER BY sortOrder, id")
    suspend fun financeAccounts(): List<FinanceAccount>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFinanceAccount(account: FinanceAccount): Long

    @Query("DELETE FROM FinanceAccount WHERE id = :id")
    suspend fun deleteFinanceAccount(id: Long)

    @Query("SELECT COUNT(*) FROM FinanceTransaction WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun countFinanceTransactionsForAccount(accountId: Long): Int

    @Query("SELECT COUNT(*) FROM FinanceRecurring WHERE accountId = :accountId")
    suspend fun countFinanceRecurringForAccount(accountId: Long): Int

    @Query("SELECT * FROM FinanceTransaction ORDER BY day DESC, id DESC")
    fun observeFinanceTransactions(): Flow<List<FinanceTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFinanceTransaction(tx: FinanceTransaction): Long

    @Query("DELETE FROM FinanceTransaction WHERE id = :id")
    suspend fun deleteFinanceTransaction(id: Long)

    @Query("SELECT * FROM FinanceBudget ORDER BY category")
    fun observeFinanceBudgets(): Flow<List<FinanceBudget>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFinanceBudget(budget: FinanceBudget)

    @Query("DELETE FROM FinanceBudget WHERE category = :category")
    suspend fun deleteFinanceBudget(category: String)

    @Query("SELECT * FROM SavingsGoal ORDER BY id")
    fun observeSavingsGoals(): Flow<List<SavingsGoal>>

    @Query("SELECT * FROM SavingsGoal WHERE id = :id")
    suspend fun savingsGoal(id: Long): SavingsGoal?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSavingsGoal(goal: SavingsGoal): Long

    @Query("DELETE FROM SavingsGoal WHERE id = :id")
    suspend fun deleteSavingsGoal(id: Long)

    @Query("SELECT * FROM FinanceRecurring ORDER BY dayOfMonth, id")
    fun observeFinanceRecurring(): Flow<List<FinanceRecurring>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFinanceRecurring(recurring: FinanceRecurring): Long

    @Query("DELETE FROM FinanceRecurring WHERE id = :id")
    suspend fun deleteFinanceRecurring(id: Long)
}

@TypeConverters(LimitConverter::class)
@Database(entities = [Habit::class, Entry::class, Template::class, JournalEntry::class, Vacation::class,
    PauseSession::class, TimeCapsule::class, FinanceAccount::class, FinanceTransaction::class,
    FinanceBudget::class, SavingsGoal::class, FinanceRecurring::class], version = 19, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): HabitDao
}
