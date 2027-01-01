package com.diaadia.app.data

import androidx.room.withTransaction
import com.diaadia.app.logic.AvatarCatalog
import com.diaadia.app.logic.FINANCE_CURRENCY_BY_CODE
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenCompanion
import com.diaadia.app.logic.GardenDecor
import com.diaadia.app.logic.GardenSeason
import com.diaadia.app.logic.GardenStructure
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.PlantSpecies
import com.diaadia.app.logic.PotStyle
import com.diaadia.app.logic.RPG_ALIGNMENTS
import com.diaadia.app.logic.RPG_AVATARS
import com.diaadia.app.logic.Reminder
import com.diaadia.app.logic.RpgProfile
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.time.LocalTime

internal data class BackupAppearance(
    val palette: String,
    val hearts: Boolean,
    val gardenStyle: GardenStyle = GardenStyle(),
    val reminder: Reminder.Config? = null,
    val rpgProfile: RpgProfile = RpgProfile(),
    val financeCurrency: String = "EUR",
)

internal suspend fun AppDatabase.encryptedBackup(appearance: BackupAppearance, password: CharArray): ByteArray {
    val payload = backup(appearance)
    return try {
        BackupCipher.encrypt(payload, password)
    } finally {
        payload.fill(0)
    }
}

// Only values are stored in the file. Table names, columns and their order belong to format v1.
private class Table(val name: String, columns: String) {
    val fields = columns.split(',')
    private val projection = fields.joinToString { "`$it`" }
    val select = "SELECT $projection FROM `$name`"
    val insert = "INSERT INTO `$name` ($projection) VALUES (${fields.joinToString { "?" }})"

    fun validate(row: Map<String, String?>) {
        fun number(key: String): Long {
            val text = requireNotNull(row.getValue(key))
            return text.toLong().also { require(it.toString() == text) }
        }
        for ((key, value) in row) {
            when (key) {
                "mood", "beforeMood", "afterMood" -> value?.let { Mood.valueOf(it) }
                "triggerType" -> CapsuleTrigger.valueOf(requireNotNull(value))
                "openedAt" -> value?.let { require(number(key) in DAYS) }
                "targetValue" -> {
                    val v = number(key)
                    val trigger = CapsuleTrigger.valueOf(requireNotNull(row.getValue("triggerType")))
                    if (trigger == CapsuleTrigger.DATE) {
                        require(v - number("createdAt") in 1L..999_999L)
                    } else require(v in 1L..1_000_000L)
                }
                "message" -> require(!value.isNullOrBlank())
                "id", "habitId", "accountId" -> require(number(key) in 1 until Long.MAX_VALUE)
                "toAccountId", "recurringId" -> value?.let { require(number(key) in 1 until Long.MAX_VALUE) }
                "createdAt", "day", "start", "end" -> require(number(key) in DAYS)
                "deadlineDay" -> value?.let { require(number(key) in DAYS) }
                "archived", "active" -> require(value == "0" || value == "1")
                "name", "category" -> require(!value.isNullOrBlank())
                "color", "initialCents" -> number(key)
                "amountCents", "monthlyLimitCents", "targetCents" -> require(number(key) > 0L)
                "savedCents" -> require(number(key) >= 0L)
                "dayOfMonth" -> require(number(key) in 1L..31L)
                "monthOfYear" -> require(number(key) in 1L..12L)
                "lastAppliedMonth" -> require(number(key) in 0L..999_999L)
                "lastAppliedDay" -> {
                    val v = number(key)
                    require(v == 0L || v in DAYS)
                }
                "type" -> FinanceTxType.valueOf(requireNotNull(value))
                "kind" -> FinanceAccountKind.valueOf(requireNotNull(value))
                "frequency" -> FinanceFrequency.valueOf(requireNotNull(value))
                "count", "reference" -> require(number(key) in 0L..Int.MAX_VALUE.toLong())
                "cents" -> require(number(key) >= 0)
                "reminderMinutes" -> require(number(key) in -1L..1439L)
                "sortOrder" -> require(number(key) in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong())
                "step" -> require(number(key) in 1L..Int.MAX_VALUE.toLong())
                "timeOfDay" -> TimeOfDay.valueOf(requireNotNull(value))
                "everyNDays" -> require(number(key) in 0L..365L)
                "pausedFrom", "pausedUntil", "challengeStart", "projectStart" -> {
                    val v = number(key)
                    require(v == 0L || v in DAYS)
                }
                "trackingMode" -> TrackingMode.valueOf(requireNotNull(value))
                "rpgAttribute" -> RpgAttribute.valueOf(requireNotNull(value))
                "decimalScale" -> require(number(key) in setOf(1L, 10L, 100L))
                "projectTarget" -> require(number(key) in 0L..Int.MAX_VALUE.toLong())
                "durationSeconds" -> require(number(key) in 0L..86_400L * 7L)
                "workoutPlans" -> {
                    val converter = LimitConverter()
                    converter.decodeWorkoutPlans(requireNotNull(value))
                }
                "workoutLogs" -> {
                    val converter = LimitConverter()
                    converter.decodeExerciseLogs(requireNotNull(value))
                }
                "challengeDays", "timerMinutes" -> require(number(key) in 0L..10_000L)
                "showNameInReminder", "skipped", "frozen", "trackTimes" -> require(value == "0" || value == "1")
                "subtasks" -> {
                    val converter = LimitConverter()
                    converter.decodeTags(requireNotNull(value))
                }
                "extraReminders", "completedSubtasks" -> {
                    val converter = LimitConverter()
                    converter.decodeIntList(requireNotNull(value))
                }
                "eventTimes" -> {
                    val converter = LimitConverter()
                    val list = converter.decodeIntList(requireNotNull(value))
                    require(list.all { it in 0..1439 })
                }
                "weekdays" -> {
                    val converter = LimitConverter()
                    val days = converter.decodeDays(requireNotNull(value))
                    require(converter.encodeDays(days) == value && days.changes.keys.all { it in DAYS })
                }
                "tags", "people", "activities" -> {
                    val converter = LimitConverter()
                    val tags = converter.decodeTags(requireNotNull(value))
                    require(converter.encodeTags(tags) == value)
                }
                "dailyGoal" -> {
                    val goal = number(key).also { require(it <= Int.MAX_VALUE) }
                    when (GoalType.valueOf(requireNotNull(row.getValue("goalType")))) {
                        GoalType.MINIMUM -> require(goal >= 1)
                        GoalType.MAXIMUM -> require(goal >= 0)
                        GoalType.WEEKLY -> require(goal in 1..7)
                        GoalType.MONTHLY -> require(goal in 1..31)
                    }
                }
                "limits" -> {
                    val converter = LimitConverter()
                    val limits = converter.decode(requireNotNull(value))
                    require(converter.encode(limits) == value)
                    val type = GoalType.valueOf(requireNotNull(row["goalType"]))
                    val minimum = if (type == GoalType.MINIMUM) 1 else 0
                    require((type != GoalType.WEEKLY && type != GoalType.MONTHLY) || limits.isEmpty())
                    require(limits.all { it.step == 0 || when (type) {
                        GoalType.MINIMUM -> it.finalValue > it.value
                        GoalType.MAXIMUM -> it.finalValue < it.value
                        GoalType.WEEKLY, GoalType.MONTHLY -> false
                    } })
                    require(limits.all { it.day in DAYS && it.value >= minimum && it.step >= 0 && it.finalValue >= minimum })
                    require(limits.zipWithNext().all { (a, b) -> a.day < b.day })
                }
                else -> requireNotNull(value)
            }
        }
        if (name == "Vacation") require(number("start") <= number("end"))
        if (name == "JournalEntry") {
            val hasPeople = !row["people"].isNullOrBlank()
            val hasActivities = !row["activities"].isNullOrBlank()
            require(row["mood"] != null || !row["note"].isNullOrBlank() || hasPeople || hasActivities)
        }
    }
}

private val DAYS = -36525L..84006L // Keep calendar and streak calculations within a few centuries.
private const val GROUPS_FORMAT = -2
private const val PLANS_FORMAT = -3
private const val CONTEXT_FORMAT = -4
private const val REMINDERS_FORMAT = -5
private const val CAPSULE_FORMAT = -6
private const val SETTINGS_FORMAT = -7
private const val ORDER_FORMAT = -8
private const val GARDEN_EXT_FORMAT = -9
private const val GARDEN_WORLD_FORMAT = -10
private const val HABITS_PRO_FORMAT = -11
private const val TIMING_FORMAT = -12
private const val DOMAIN_PRO_FORMAT = -13
private const val RPG_FORMAT = -14
internal const val TEMPLATE_PRO_FORMAT = -15
internal const val AVATAR_3D_FORMAT = -16
internal const val LIFE_LOG_FORMAT = -17
internal const val FINANCE_FORMAT = -18
internal const val FINANCE_FREQ_FORMAT = -19
private val KNOWN_FORMATS = setOf(
    FINANCE_FREQ_FORMAT,
    FINANCE_FORMAT,
    LIFE_LOG_FORMAT,
    AVATAR_3D_FORMAT,
    TEMPLATE_PRO_FORMAT,
    RPG_FORMAT,
    DOMAIN_PRO_FORMAT,
    TIMING_FORMAT,
    HABITS_PRO_FORMAT,
    GARDEN_WORLD_FORMAT,
    GARDEN_EXT_FORMAT,
    ORDER_FORMAT,
    SETTINGS_FORMAT,
    CAPSULE_FORMAT,
    REMINDERS_FORMAT,
    CONTEXT_FORMAT,
    PLANS_FORMAT,
    GROUPS_FORMAT,
)

private fun tables(format: Int) = buildList {
    add(Table("Habit", "id,name,emoji,color,dailyGoal,goalType,createdAt,archived,unit,limits,reason" +
        when (format) {
            FINANCE_FREQ_FORMAT, FINANCE_FORMAT, LIFE_LOG_FORMAT, AVATAR_3D_FORMAT, TEMPLATE_PRO_FORMAT, RPG_FORMAT -> ",groupName,weekdays,cents,reference,reminderMinutes,sortOrder,step,timeOfDay,cue,everyNDays,pausedFrom,pausedUntil,subtasks,extraReminders,showNameInReminder,challengeDays,challengeStart,timerMinutes,trackTimes,trackingMode,decimalScale,projectName,projectTarget,projectStart,workoutPlans,rpgAttribute"
            DOMAIN_PRO_FORMAT -> ",groupName,weekdays,cents,reference,reminderMinutes,sortOrder,step,timeOfDay,cue,everyNDays,pausedFrom,pausedUntil,subtasks,extraReminders,showNameInReminder,challengeDays,challengeStart,timerMinutes,trackTimes,trackingMode,decimalScale,projectName,projectTarget,projectStart,workoutPlans"
            TIMING_FORMAT -> ",groupName,weekdays,cents,reference,reminderMinutes,sortOrder,step,timeOfDay,cue,everyNDays,pausedFrom,pausedUntil,subtasks,extraReminders,showNameInReminder,challengeDays,challengeStart,timerMinutes,trackTimes"
            HABITS_PRO_FORMAT -> ",groupName,weekdays,cents,reference,reminderMinutes,sortOrder,step,timeOfDay,cue,everyNDays,pausedFrom,pausedUntil,subtasks,extraReminders,showNameInReminder,challengeDays,challengeStart,timerMinutes"
            GARDEN_WORLD_FORMAT, GARDEN_EXT_FORMAT, ORDER_FORMAT -> ",groupName,weekdays,cents,reference,reminderMinutes,sortOrder"
            SETTINGS_FORMAT, CAPSULE_FORMAT, REMINDERS_FORMAT -> ",groupName,weekdays,cents,reference,reminderMinutes"
            CONTEXT_FORMAT, PLANS_FORMAT -> ",groupName,weekdays,cents,reference"
            GROUPS_FORMAT -> ",groupName"
            else -> ""
        }))
    add(Table("Entry", "habitId,day,count" + when (format) {
        FINANCE_FREQ_FORMAT, FINANCE_FORMAT, LIFE_LOG_FORMAT -> ",tags,skipped,frozen,note,completedSubtasks,eventTimes,durationSeconds,workoutName,workoutLogs,compensatedWith"
        AVATAR_3D_FORMAT, TEMPLATE_PRO_FORMAT, RPG_FORMAT, DOMAIN_PRO_FORMAT -> ",tags,skipped,frozen,note,completedSubtasks,eventTimes,durationSeconds,workoutName,workoutLogs"
        TIMING_FORMAT -> ",tags,skipped,frozen,note,completedSubtasks,eventTimes"
        HABITS_PRO_FORMAT -> ",tags,skipped,frozen,note,completedSubtasks"
        GARDEN_WORLD_FORMAT, GARDEN_EXT_FORMAT, ORDER_FORMAT, SETTINGS_FORMAT, CAPSULE_FORMAT, REMINDERS_FORMAT, CONTEXT_FORMAT -> ",tags"
        else -> ""
    }))
    add(Table("Template", "id,name,emoji,color,dailyGoal,goalType,unit" + if (format <= TEMPLATE_PRO_FORMAT) ",extraConfig" else ""))
    add(Table("JournalEntry", "day,mood,note" + if (format <= LIFE_LOG_FORMAT) ",people,activities" else ""))
    add(Table("Vacation", "start,end"))
    add(Table("PauseSession", "id,day,beforeMood,afterMood"))
    if (format < 0 && format <= CAPSULE_FORMAT) {
        add(Table("TimeCapsule", "id,title,message,createdAt,triggerType,targetValue,openedAt"))
    }
    if (format < 0 && format <= FINANCE_FORMAT) {
        add(Table("FinanceAccount", "id,name,emoji,color,kind,initialCents,archived,sortOrder"))
        add(Table("FinanceBudget", "category,monthlyLimitCents"))
        add(Table("SavingsGoal", "id,name,emoji,color,targetCents,savedCents,deadlineDay,accountId"))
        add(Table("FinanceRecurring", "id,name,amountCents,type,category,accountId,dayOfMonth,active,lastAppliedMonth" +
            if (format <= FINANCE_FREQ_FORMAT) ",frequency,monthOfYear,lastAppliedDay" else ""))
        add(Table("FinanceTransaction", "id,day,amountCents,type,category,accountId,toAccountId,note,recurringId"))
    }
}

private const val MAX_FIELD = 1_048_576

private fun DataOutputStream.field(value: String?) {
    val bytes = value?.toByteArray()
    require((bytes?.size ?: 0) <= MAX_FIELD)
    writeInt(bytes?.size ?: -1)
    if (bytes != null) write(bytes)
    require(size() <= BackupCipher.MAX_PAYLOAD)
}

private fun DataInputStream.field(): String? {
    val size = readInt()
    if (size == -1) return null
    require(size in 0..MAX_FIELD && size <= available())
    return ByteArray(size).also { readFully(it) }.decodeToString(throwOnInvalidSequence = true)
}

internal fun writeAvatar3DBlock(
    output: DataOutputStream,
    showHeroInGarden: Boolean,
    profile: RpgProfile,
) {
    val safeName = profile.name.filterNot { it.isISOControl() }.trim().ifBlank { "Aventurero" }.take(28)
    val safeAvatar = profile.avatar.takeIf { it in RPG_AVATARS } ?: "🧙"
    val safeAlignment = profile.alignment.takeIf { it in RPG_ALIGNMENTS } ?: "Constante Bueno"
    val safeConfig = AvatarCatalog.normalize(profile.avatarConfig)
    val safeSeen = profile.seenUnlockIds.filter { it in AvatarCatalog.equipmentById }.sorted()

    output.writeBoolean(showHeroInGarden)
    output.field(safeName)
    output.field(safeAvatar)
    output.field(safeAlignment)
    output.field(safeConfig.race.id)
    output.field(safeConfig.gender.id)
    output.field(safeConfig.baseAppearance.skinToneId)
    output.field(safeConfig.baseAppearance.hairStyleId)
    output.field(safeConfig.baseAppearance.hairColorId)
    output.field(safeConfig.baseAppearance.eyeColorId)
    output.field(safeConfig.baseAppearance.facialHairId)
    output.field(safeConfig.baseAppearance.baseOutfitStyleId)
    output.field(safeConfig.baseAppearance.baseOutfitColorId)
    output.field(safeConfig.baseAppearance.accentColorId)
    output.field(safeConfig.scene.groundStyleId)
    output.field(safeConfig.scene.backdropStyleId)
    output.field(safeConfig.equipment.headId)
    output.field(safeConfig.equipment.outfitId)
    output.field(safeConfig.equipment.backId)
    output.field(safeConfig.equipment.handId)
    output.writeInt(safeSeen.size)
    safeSeen.forEach { output.field(it) }
}

internal fun readAvatar3DBlock(input: DataInputStream): Pair<Boolean, RpgProfile> {
    val showHeroFlag = input.readUnsignedByte()
    require(showHeroFlag in 0..1)
    val name = requireNotNull(input.field())
    require(name.isNotBlank() && name.length <= 28 && name == name.trim() && name.none { it.isISOControl() })
    val avatar = requireNotNull(input.field())
    require(avatar in RPG_AVATARS)
    val alignment = requireNotNull(input.field())
    require(alignment in RPG_ALIGNMENTS)

    val avatarConfig = AvatarCatalog.validateStrict(
        raceId = input.field(),
        genderId = input.field(),
        skinToneId = input.field(),
        hairStyleId = input.field(),
        hairColorId = input.field(),
        eyeColorId = input.field(),
        facialHairId = input.field(),
        baseOutfitStyleId = input.field(),
        baseOutfitColorId = input.field(),
        accentColorId = input.field(),
        groundStyleId = input.field(),
        backdropStyleId = input.field(),
        headId = input.field(),
        outfitId = input.field(),
        backId = input.field(),
        handId = input.field(),
    )

    val seenCount = input.readInt()
    require(seenCount in 0..AvatarCatalog.equipmentItems.size)
    val seenUnlockIds = linkedSetOf<String>()
    repeat(seenCount) {
        val id = requireNotNull(input.field())
        require(id in AvatarCatalog.equipmentById && seenUnlockIds.add(id))
    }

    return (showHeroFlag == 1) to RpgProfile(
        name = name,
        avatar = avatar,
        alignment = alignment,
        avatarConfig = avatarConfig,
        seenUnlockIds = seenUnlockIds,
    )
}

internal suspend fun AppDatabase.backup(appearance: BackupAppearance): ByteArray {
    val bytes = ByteArrayOutputStream()
    val output = DataOutputStream(bytes)
    output.writeInt(FINANCE_FREQ_FORMAT)
    output.field(appearance.palette)
    output.writeBoolean(appearance.hearts)
    withTransaction {
        val sql = openHelper.writableDatabase
        for (table in tables(FINANCE_FREQ_FORMAT)) {
            sql.query(table.select).use { cursor ->
                output.writeInt(cursor.count)
                while (cursor.moveToNext()) {
                    val row = table.fields.associateWith { cursor.getString(cursor.getColumnIndexOrThrow(it)) }
                    table.validate(row)
                    row.values.forEach { output.field(it) }
                }
            }
        }
    }
    output.field(appearance.gardenStyle.species.name)
    output.field(appearance.gardenStyle.pot.name)
    output.field(appearance.gardenStyle.decor.name)
    output.field(appearance.gardenStyle.backdrop.name)
    output.field(appearance.gardenStyle.season.name)
    output.field(appearance.gardenStyle.companion.name)
    output.field(appearance.gardenStyle.structure.name)
    output.writeBoolean(appearance.gardenStyle.syncMoodWeather)
    val reminder = appearance.reminder
    output.writeBoolean(reminder != null)
    if (reminder != null) {
        output.writeBoolean(reminder.enabled)
        output.writeInt(reminder.times.size)
        reminder.times.forEach { output.field(it.toString()) }
    }
    writeAvatar3DBlock(output, appearance.gardenStyle.showHeroInGarden, appearance.rpgProfile)
    val safeCurrency = if (appearance.financeCurrency in FINANCE_CURRENCY_BY_CODE) appearance.financeCurrency else "EUR"
    output.field(safeCurrency)
    return bytes.toByteArray()
}

internal suspend fun AppDatabase.restoreBackup(payload: ByteArray, allowedPalettes: Set<String>): BackupAppearance {
    val input = DataInputStream(payload.inputStream())
    // Older backups start directly with the non-negative length of the palette key.
    input.mark(4)
    val format = input.readInt()
    if (format >= 0) input.reset() else require(format in KNOWN_FORMATS)
    val tables = tables(format)
    val palette = requireNotNull(input.field())
    require(palette in allowedPalettes)
    val hearts = input.readUnsignedByte()
    require(hearts in 0..1)
    var gardenStyle = GardenStyle()
    var reminder: Reminder.Config? = null
    var rpgProfile = RpgProfile()
    var financeCurrency = "EUR"
    withTransaction {
        val sql = openHelper.writableDatabase
        for (table in tables(FINANCE_FREQ_FORMAT).asReversed()) sql.execSQL("DELETE FROM `${table.name}`")
        for (table in tables) {
            val count = input.readInt()
            require(count in 0..input.available() / (4 * table.fields.size))
            sql.compileStatement(table.insert).use { statement ->
                repeat(count) {
                    val row = table.fields.associateWith { input.field() }
                    table.validate(row)
                    row.values.forEachIndexed { index, value ->
                        if (value == null) statement.bindNull(index + 1)
                        else statement.bindString(index + 1, value)
                    }
                    // Plain INSERT rejects duplicate keys and missing parent habits.
                    statement.executeInsert()
                }
            }
        }
        if (format < 0 && format <= SETTINGS_FORMAT) {
            val species = PlantSpecies.valueOf(requireNotNull(input.field()))
            val pot = PotStyle.valueOf(requireNotNull(input.field()))
            val decor = GardenDecor.valueOf(requireNotNull(input.field()))
            val backdrop = GardenBackdrop.valueOf(requireNotNull(input.field()))
            val season = if (format <= GARDEN_EXT_FORMAT) GardenSeason.valueOf(requireNotNull(input.field())) else GardenSeason.SPRING
            val companion = if (format <= GARDEN_EXT_FORMAT) GardenCompanion.valueOf(requireNotNull(input.field())) else GardenCompanion.NONE
            val structure = if (format <= GARDEN_WORLD_FORMAT) GardenStructure.valueOf(requireNotNull(input.field())) else GardenStructure.NONE
            val syncMoodWeather = if (format <= GARDEN_WORLD_FORMAT) {
                val flag = input.readUnsignedByte()
                require(flag in 0..1)
                flag == 1
            } else true
            val hasReminder = input.readUnsignedByte()
            require(hasReminder in 0..1)
            if (hasReminder == 1) {
                val enabled = input.readUnsignedByte()
                require(enabled in 0..1)
                val count = input.readInt()
                require(count in 1..48)
                val times = List(count) {
                    val raw = requireNotNull(input.field())
                    LocalTime.parse(raw).also { require(it.toString() == raw) }
                }
                reminder = Reminder.Config(enabled == 1, times)
            }
            var showHeroInGarden = true
            if (format <= AVATAR_3D_FORMAT) {
                val (restoredShowHero, restoredProfile) = readAvatar3DBlock(input)
                showHeroInGarden = restoredShowHero
                rpgProfile = restoredProfile
            }
            if (format <= FINANCE_FORMAT) {
                val restoredCurrency = requireNotNull(input.field())
                require(restoredCurrency in FINANCE_CURRENCY_BY_CODE)
                financeCurrency = restoredCurrency
            }
            gardenStyle = GardenStyle(
                species = species,
                pot = pot,
                decor = decor,
                backdrop = backdrop,
                season = season,
                companion = companion,
                structure = structure,
                syncMoodWeather = syncMoodWeather,
                showHeroInGarden = showHeroInGarden,
            )
        }
        require(input.read() == -1)
    }
    return BackupAppearance(palette, hearts == 1, gardenStyle, reminder, rpgProfile, financeCurrency)
}
