package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Vacation
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class ReminderTest {
    private val times = listOf(LocalTime.of(9, 0), LocalTime.of(21, 0))
    private val config = Reminder.Config(true, times)

    @Test fun nextTimeAdvancesAndKeepsLocalHourAcrossClockChange() {
        val morning = ZonedDateTime.parse("2026-03-28T09:00:00+01:00[Europe/Madrid]")
        val evening = config.next(morning)
        assertEquals(morning.withHour(21), evening)
        assertEquals(morning.plusDays(1), config.next(evening))
        assertThrows(IllegalArgumentException::class.java) { Reminder.Config(true, times + times.last()) }
    }

    @Test fun remainingAlertsStopAsSoonAsAllDailyActionsAreDone() {
        val day = monday(20000)
        val habit = Habit(1, "Leer", "", 0, target = 2, createdAt = day)
        val habits = listOf(habit, habit.copy(id = 2, goalType = GoalType.WEEKLY),
            habit.copy(id = 3, goalType = GoalType.MAXIMUM))
        val partial = listOf(Entry(1, day, 1), Entry(2, day, 1), Entry(3, day, 0))
        assertTrue(hasPendingHabits(day, habits, partial, emptyList()))
        val done = partial.drop(1) + Entry(1, day, 2)
        assertFalse(hasPendingHabits(day, habits, done, emptyList()))
        assertFalse(hasPendingHabits(day, habits, partial, listOf(Vacation(day, day))))
        assertTrue(hasPendingHabits(day + 1, habits, done, emptyList()))
        assertFalse(hasPendingHabits(day, emptyList(), emptyList(), emptyList()))
    }

    @Test fun perHabitRemindersScheduleIndependentlyAndSkipDoneOrPaused() {
        val day = monday(20000)
        val morning = ZonedDateTime.parse("2026-03-28T08:00:00+01:00[Europe/Madrid]")
        val water = Habit(1, "Agua", "💧", 0, target = 2, createdAt = day, reminderMinutes = 8 * 60 + 30)
        val read = Habit(2, "Leer", "📖", 0, target = 1, createdAt = day, reminderMinutes = 22 * 60)
        val disabledGlobal = Reminder.Config(false, listOf(LocalTime.of(21, 0)))

        // Works even when global reminders are disabled
        assertEquals(morning.withHour(8).withMinute(30), nextReminderTime(morning, disabledGlobal, listOf(water, read)))
        assertEquals(morning.withHour(22).withMinute(0), nextReminderTime(morning.withHour(9), disabledGlobal, listOf(water, read)))
        assertNull(nextReminderTime(morning, disabledGlobal, listOf(water.copy(reminderMinutes = -1))))

        // Merges global and per-habit schedules
        assertEquals(morning.withHour(8).withMinute(30), nextReminderTime(morning, config, listOf(water, read)))
        assertEquals(morning.withHour(9).withMinute(0), nextReminderTime(morning.withHour(8).withMinute(35), config, listOf(water, read)))

        // Only pending habits at that exact time trigger; completed or paused are skipped
        val t830 = LocalTime.of(8, 30)
        assertEquals(listOf(water), pendingHabitsAt(day, listOf(water, read), emptyList(), emptyList(), t830))
        assertEquals(emptyList<Habit>(), pendingHabitsAt(day, listOf(water, read), listOf(Entry(1, day, 2)), emptyList(), t830))
        assertEquals(emptyList<Habit>(), pendingHabitsAt(day, listOf(water, read), emptyList(), listOf(Vacation(day, day)), t830))
    }

    @Test fun dozeDelayedExecutionCatchesUpGlobalAndPerHabitReminders() {
        val day = monday(20000)
        val globalCfg = Reminder.Config(true, listOf(LocalTime.of(9, 0), LocalTime.of(14, 0), LocalTime.of(21, 0)))

        // Delayed from 09:00 to 14:05: should catch up using the latest due slot (14:00), not drop both
        assertEquals(LocalTime.of(14, 0), dueGlobalReminderTime(LocalTime.of(9, 0), LocalTime.of(14, 5), globalCfg))
        // Per-habit at 08:30 running on time (08:31) must NOT fire 09:00 global reminder early
        assertNull(dueGlobalReminderTime(LocalTime.of(8, 30), LocalTime.of(8, 31), globalCfg))
        // Per-habit at 08:30 delayed to 09:10 catches up the 09:00 global reminder too
        assertEquals(LocalTime.of(9, 0), dueGlobalReminderTime(LocalTime.of(8, 30), LocalTime.of(9, 10), globalCfg))

        // Two per-habit reminders (09:00 and 09:30) when Doze delays 09:00 worker until 09:45
        val water = Habit(1, "Agua", "💧", 0, target = 1, createdAt = day, reminderMinutes = 9 * 60)
        val meditate = Habit(2, "Meditar", "🧘", 0, target = 1, createdAt = day, reminderMinutes = 9 * 60 + 30)
        val evening = Habit(3, "Leer", "📖", 0, target = 1, createdAt = day, reminderMinutes = 21 * 60)
        val caught = pendingHabitsInWindow(day, listOf(water, meditate, evening), emptyList(), emptyList(),
            LocalTime.of(9, 0), LocalTime.of(9, 45))
        assertEquals(listOf(water, meditate), caught)

        // Cross-midnight Doze delay: scheduled yesterday 23:55, runs today 09:10 -> catches today's 00:00..09:10
        val yesterdayLate = ZonedDateTime.parse("2026-03-28T23:55:00+01:00[Europe/Madrid]")
        val nextDay = yesterdayLate.toLocalDate().plusDays(1).toEpochDay()
        val window = reminderWindowForToday(yesterdayLate, nextDay, LocalTime.of(9, 10))
        assertEquals(LocalTime.MIN to LocalTime.of(9, 10), window)
        assertEquals(LocalTime.of(9, 0), dueGlobalReminderTime(window!!.first, window.second, globalCfg))

        // Cross-midnight at 00:10 does NOT falsely re-fire yesterday's 21:00 reminder
        val midnightWindow = reminderWindowForToday(yesterdayLate, nextDay, LocalTime.of(0, 10))
        assertNull(dueGlobalReminderTime(midnightWindow!!.first, midnightWindow.second, globalCfg))
    }

    @Test fun multipleHabitRemindersAndIndividualPause() {
        val day = monday(20000)
        val morning = ZonedDateTime.parse("2026-03-28T08:00:00+01:00[Europe/Madrid]")
        val disabledGlobal = Reminder.Config(false, listOf(LocalTime.of(21, 0)))
        val water = Habit(
            1, "Agua", "💧", 0, target = 8, createdAt = day,
            reminderMinutes = 10 * 60,
            extraReminders = listOf(14 * 60, 18 * 60),
        )
        assertEquals(morning.withHour(10), nextReminderTime(morning, disabledGlobal, listOf(water)))
        assertEquals(morning.withHour(14), nextReminderTime(morning.withHour(11), disabledGlobal, listOf(water)))
        assertEquals(morning.withHour(18), nextReminderTime(morning.withHour(15), disabledGlobal, listOf(water)))
        assertEquals(
            listOf(water),
            pendingHabitsInWindow(day, listOf(water), emptyList(), emptyList(), LocalTime.of(13, 30), LocalTime.of(14, 15)),
        )

        // Individually paused habit does not fire reminders
        val pausedWater = water.copy(pausedFrom = day, pausedUntil = day + 2)
        assertEquals(
            emptyList<Habit>(),
            pendingHabitsInWindow(day, listOf(pausedWater), emptyList(), emptyList(), LocalTime.of(9, 0), LocalTime.of(19, 0)),
        )
        assertFalse(hasPendingHabits(day, listOf(pausedWater), emptyList(), emptyList()))

        // Dedicated evening check-in schedules even when global reminders are disabled
        assertEquals(
            morning.withHour(22),
            nextReminderTime(morning.withHour(19), disabledGlobal, emptyList(), eveningTime = LocalTime.of(22, 0)),
        )
    }
}
