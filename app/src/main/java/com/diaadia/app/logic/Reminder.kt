package com.diaadia.app.logic

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.diaadia.app.MainActivity
import com.diaadia.app.R
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.HabitRepository
import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Vacation
import com.diaadia.app.data.paused
import com.diaadia.app.widget.GardenWidget
import com.diaadia.app.widget.HabitWidget
import androidx.glance.appwidget.updateAll
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal fun hasPendingHabits(today: Long, habits: List<Habit>, entries: List<Entry>, vacations: List<Vacation>): Boolean {
    if (vacations.paused(today)) return false
    val active = entries.filterNot { vacations.paused(it.day) }.groupBy { it.habitId }
    return habits.any { !it.isPausedOn(today) && it.progress(active[it.id].orEmpty().countsFor(it, today), today).needsReminder }
}

internal fun pendingHabitsAt(
    today: Long,
    habits: List<Habit>,
    entries: List<Entry>,
    vacations: List<Vacation>,
    time: LocalTime,
): List<Habit> = pendingHabitsInWindow(today, habits, entries, vacations, time, time)

internal fun pendingHabitsInWindow(
    today: Long,
    habits: List<Habit>,
    entries: List<Entry>,
    vacations: List<Vacation>,
    from: LocalTime,
    to: LocalTime,
): List<Habit> {
    if (vacations.paused(today)) return emptyList()
    val end = maxOf(from, to)
    val active = entries.filterNot { vacations.paused(it.day) }.groupBy { it.habitId }
    return habits.filter { habit ->
        !habit.isPausedOn(today) &&
            habit.allReminderTimes().any { it in from..end } &&
            habit.progress(active[habit.id].orEmpty().countsFor(habit, today), today).needsReminder
    }
}

internal fun reminderWindowForToday(scheduled: ZonedDateTime, today: Long, nowTime: LocalTime): Pair<LocalTime, LocalTime>? {
    val scheduledDay = scheduled.toLocalDate().toEpochDay()
    return when {
        scheduledDay > today -> null
        scheduledDay < today -> LocalTime.MIN to nowTime
        else -> {
            val from = scheduled.toLocalTime()
            from to maxOf(from, nowTime)
        }
    }
}

internal fun dueGlobalReminderTime(from: LocalTime, to: LocalTime, config: Reminder.Config): LocalTime? {
    if (!config.enabled) return null
    val end = maxOf(from, to)
    return config.times.lastOrNull { it in from..end }
}

internal fun nextReminderTime(
    now: ZonedDateTime,
    global: Reminder.Config,
    habits: List<Habit>,
    eveningTime: LocalTime? = null,
): ZonedDateTime? {
    val times = buildSet {
        if (global.enabled) addAll(global.times)
        habits.forEach { addAll(it.allReminderTimes()) }
        if (eveningTime != null) add(eveningTime)
    }.sorted()
    if (times.isEmpty()) return null
    val today = now.toLocalDate()
    return times.map { today.atTime(it).atZone(now.zone) }.filter { it > now }.minOrNull()
        ?: today.plusDays(1).atTime(times.first()).atZone(now.zone)
}

internal fun habitNotificationId(habitId: Long): Int = 1000 + (habitId % 100_000L).toInt()

object Reminder {
    private const val WORK_NAME = "daily_reminder"
    const val CHANNEL_ID = "reminders"
    private const val PREFS = "settings"
    const val EXTRA_HABIT_ID = "extra_habit_id"
    const val EXTRA_OPEN_EVENING = "extra_open_evening"
    const val EVENING_NOTIFICATION_ID = 3
    const val ACTION_COMPLETE = "com.diaadia.app.action.COMPLETE"
    const val ACTION_SNOOZE = "com.diaadia.app.action.SNOOZE"
    const val ACTION_SKIP = "com.diaadia.app.action.SKIP"

    private val delivery = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    data class Config(val enabled: Boolean, val times: List<LocalTime>) {
        init {
            require(times.isNotEmpty() && times == times.distinct().sorted())
        }

        fun next(now: ZonedDateTime): ZonedDateTime {
            val today = now.toLocalDate()
            return times.map { today.atTime(it).atZone(now.zone) }.filter { it > now }.minOrNull()
                ?: today.plusDays(1).atTime(times.first()).atZone(now.zone)
        }
    }

    fun config(context: Context): Config {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val times = p.getStringSet("times", null)?.map { LocalTime.parse(it) }?.sorted()
            ?: listOf(LocalTime.of(p.getInt("hour", 21), p.getInt("minute", 0)))
        return Config(p.getBoolean("enabled", false), times)
    }

    fun eveningMinutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("evening_minutes", -1)

    fun eveningTime(context: Context): LocalTime? {
        val m = eveningMinutes(context)
        return if (m in 0..1439) LocalTime.of(m / 60, m % 60) else null
    }

    fun saveEvening(context: Context, minutes: Int) {
        val clean = if (minutes in 0..1439) minutes else -1
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("evening_minutes", clean)
            .apply()
        if (clean < 0) NotificationManagerCompat.from(context).cancel(EVENING_NOTIFICATION_ID)
        scheduleAsync(context, changed = true)
    }

    fun save(context: Context, config: Config) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", config.enabled)
            .putStringSet("times", config.times.map { it.toString() }.toSet())
            .remove("hour").remove("minute")
            .apply()
        scheduleAsync(context, changed = true)
    }

    internal fun restoreConfig(context: Context, config: Config): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", config.enabled)
            .putStringSet("times", config.times.map { it.toString() }.toSet())
            .remove("hour").remove("minute")
            .commit()

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Recordatorio diario", NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun allowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun test(context: Context) = post(context, null)

    private fun post(context: Context, time: LocalTime?): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!allowed(context)) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val day = LocalDate.now().toEpochDay()
        val test = time == null
        if (!test && prefs.getLong("lastReminder:$time", Long.MIN_VALUE) == day) return false
        val intent = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = if (test) "Notificación de prueba" else "¿Cómo va el día?"
        val text = if (test) "Tus recordatorios están listos. Toca aquí para volver a Día a Día."
            else "Te quedan hábitos por registrar. ${quoteFor(day)}"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(if (test) 2 else 1, notification)
        if (!test) prefs.edit().putLong("lastReminder:$time", day).apply()
        return true
    }

    internal fun postHabit(context: Context, habit: Habit, time: LocalTime, force: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!allowed(context)) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val day = LocalDate.now().toEpochDay()
        val key = "lastHabitReminder:${habit.id}:$time"
        if (!force && prefs.getLong(key, Long.MIN_VALUE) == day) return false
        val notifId = habitNotificationId(habit.id)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_HABIT_ID, habit.id)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context, notifId, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun actionIntent(action: String, slot: Int): PendingIntent {
            val i = Intent(context, ReminderActionReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_HABIT_ID, habit.id)
            }
            return PendingIntent.getBroadcast(
                context, notifId * 10 + slot, i,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        val title = if (habit.showNameInReminder) "${habit.emoji} ${habit.name}" else "${habit.emoji} Recordatorio de hábito"
        val text = if (habit.showNameInReminder && habit.cue.isNotBlank()) {
            "${habit.cue} · ${quoteFor(day)}"
        } else {
            "Es momento de registrar tu avance. ${quoteFor(day)}"
        }
        val completeLabel = when {
            habit.goalType == GoalType.MAXIMUM -> "Confirmar 0"
            habit.effectiveStep > 1 -> "+${habit.effectiveStep}"
            else -> "✓ Hecho"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .addAction(0, completeLabel, actionIntent(ACTION_COMPLETE, 1))
            .addAction(0, "+30 min", actionIntent(ACTION_SNOOZE, 2))
            .addAction(0, "Saltar", actionIntent(ACTION_SKIP, 3))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(notifId, notification)
        if (!force) prefs.edit().putLong(key, day).apply()
        return true
    }

    private fun postEveningCheckIn(context: Context, time: LocalTime): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!allowed(context)) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val day = LocalDate.now().toEpochDay()
        val key = "lastEveningCheckIn:$time"
        if (prefs.getLong(key, Long.MIN_VALUE) == day) return false
        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_EVENING, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context, EVENING_NOTIFICATION_ID, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🌙 Cierre del día")
            .setContentText("Repasa tus hábitos en 20 segundos y anota cómo te sientes hoy.")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(EVENING_NOTIFICATION_ID, notification)
        prefs.edit().putLong(key, day).apply()
        return true
    }

    suspend fun refresh(context: Context, scheduled: ZonedDateTime? = null) = delivery.withLock {
        val manager = context.getSystemService(NotificationManager::class.java)
        val activeIds = manager.activeNotifications.map { it.id }.toSet()
        if (scheduled == null && 1 !in activeIds && EVENING_NOTIFICATION_ID !in activeIds && activeIds.none { it >= 1000 }) return@withLock
        val repo = HabitRepository.get(context)
        val today = LocalDate.now().toEpochDay()
        val habits = repo.habits()
        val weekEntries = repo.observeWeek(today).first()
        val vacations = repo.vacations()
        val pending = hasPendingHabits(today, habits, weekEntries, vacations)
        val cfg = config(context)
        val evening = eveningTime(context)
        val nowTime = LocalTime.now()
        val window = scheduled?.let { reminderWindowForToday(it, today, nowTime) }
        if (!cfg.enabled || !pending) {
            manager.cancel(1)
        } else if (window != null) {
            dueGlobalReminderTime(window.first, window.second, cfg)?.let { post(context, it) }
        }
        if (evening == null || vacations.paused(today)) {
            manager.cancel(EVENING_NOTIFICATION_ID)
        } else if (window != null && evening in window.first..maxOf(window.first, window.second)) {
            postEveningCheckIn(context, evening)
        }

        val activeByHabit = weekEntries.filterNot { vacations.paused(it.day) }.groupBy { it.habitId }
        val pausedToday = vacations.paused(today)
        val habitsByNotifId = habits.associateBy { habitNotificationId(it.id) }
        for (notifId in activeIds.filter { it >= 1000 }) {
            val habit = habitsByNotifId[notifId]
            val stillPending = habit != null && !pausedToday && !habit.isPausedOn(today) &&
                habit.allReminderTimes().isNotEmpty() &&
                habit.progress(activeByHabit[habit.id].orEmpty().countsFor(habit, today), today).needsReminder
            if (!stillPending) manager.cancel(notifId)
        }

        if (window != null) {
            val dueHabits = pendingHabitsInWindow(today, habits, weekEntries, vacations, window.first, window.second)
            dueHabits.forEach { habit ->
                val end = maxOf(window.first, window.second)
                habit.allReminderTimes().lastOrNull { it in window.first..end }?.let { postHabit(context, habit, it) }
            }
        }
    }

    fun scheduleAsync(context: Context, changed: Boolean = false) {
        val app = context.applicationContext
        scope.launch {
            schedule(app, HabitRepository.get(app).habits(), changed)
        }
    }

    suspend fun schedule(context: Context, habits: List<Habit>, changed: Boolean = false) {
        val wm = WorkManager.getInstance(context)
        val cfg = config(context)
        val evening = eveningTime(context)
        // Retire the original single periodic job without cancelling the new dated jobs.
        wm.cancelUniqueWork(WORK_NAME)
        val now = ZonedDateTime.now()
        val next = nextReminderTime(now, cfg, habits, evening)
        if (changed || next == null) wm.cancelAllWorkByTag(WORK_NAME)
        if (!cfg.enabled) NotificationManagerCompat.from(context).cancel(1)
        if (next == null) return
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .addTag(WORK_NAME)
            .setInputData(workDataOf("scheduled" to next.toString()))
            .setInitialDelay(Duration.between(now, next).toMillis() + 1, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork("$WORK_NAME:$next", ExistingWorkPolicy.KEEP, request)
    }
}

class ReminderWorker(private val context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val scheduled = inputData.getString("scheduled") ?: return Result.success()
        val due = ZonedDateTime.parse(scheduled)
        // KEEP would discard the replacement if this very occurrence were still in the future.
        if (ZonedDateTime.now().isBefore(due)) return Result.retry()
        val repo = HabitRepository.get(context)
        Reminder.schedule(context, repo.habits())
        Reminder.refresh(context, due)
        HabitWidget().updateAll(context)
        GardenWidget().updateAll(context)
        return Result.success()
    }
}

class SnoozeReminderWorker(private val context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val habitId = inputData.getLong("habitId", -1L)
        if (habitId <= 0L) return Result.success()
        val repo = HabitRepository.get(context)
        val today = LocalDate.now().toEpochDay()
        val habit = repo.habits().firstOrNull { it.id == habitId } ?: return Result.success()
        val vacations = repo.vacations()
        if (vacations.paused(today) || habit.isPausedOn(today)) return Result.success()
        val entries = repo.observeWeek(today).first().filter { it.habitId == habitId && !vacations.paused(it.day) }
        if (habit.progress(entries.countsFor(habit, today), today).needsReminder) {
            Reminder.postHabit(context, habit, LocalTime.now(), force = true)
        }
        return Result.success()
    }
}

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(Reminder.EXTRA_HABIT_ID, -1L)
        val action = intent.action ?: return
        if (habitId <= 0L) return
        val pendingResult = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = HabitRepository.get(app)
                val today = LocalDate.now().toEpochDay()
                val habit = repo.habits().firstOrNull { it.id == habitId }
                NotificationManagerCompat.from(app).cancel(habitNotificationId(habitId))
                if (habit != null) {
                    when (action) {
                        Reminder.ACTION_COMPLETE -> {
                            val delta = if (habit.goalType == GoalType.MAXIMUM) 0 else habit.effectiveStep
                            repo.change(habit.id, today, delta)
                        }
                        Reminder.ACTION_SKIP -> repo.skipDay(habit.id, today)
                        Reminder.ACTION_SNOOZE -> {
                            val req = OneTimeWorkRequestBuilder<SnoozeReminderWorker>()
                                .setInputData(workDataOf("habitId" to habit.id))
                                .setInitialDelay(30, TimeUnit.MINUTES)
                                .build()
                            WorkManager.getInstance(app).enqueueUniqueWork(
                                "snooze_habit_${habit.id}",
                                ExistingWorkPolicy.REPLACE,
                                req,
                            )
                        }
                    }
                    Reminder.refresh(app)
                    HabitWidget().updateAll(app)
                    GardenWidget().updateAll(app)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
