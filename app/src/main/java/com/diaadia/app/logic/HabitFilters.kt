package com.diaadia.app.logic

import com.diaadia.app.data.Habit

enum class HabitFilter(val label: String) {
    ALL("Todos"), PENDING("Pendientes"), DONE("Al día"), OVER("Excedidos");

    fun matches(progress: Progress) = when (this) {
        ALL -> true
        PENDING -> progress.needsReminder
        DONE -> progress.habit.weekdays.includes(progress.day) && progress.doneToday
        OVER -> progress.exceeded
    }
}

fun List<Habit>.groupNames() = map { it.groupName }.filter { it.isNotEmpty() }
    .distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)

fun List<Habit>.canonicalGroup(input: String): String {
    val trimmed = input.trim()
    return firstOrNull { it.groupName.equals(trimmed, ignoreCase = true) }?.groupName ?: trimmed
}

fun List<Habit>.inGroup(group: String?) = if (group == null) this else filter { it.groupName == group }
