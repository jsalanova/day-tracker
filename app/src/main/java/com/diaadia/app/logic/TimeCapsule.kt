package com.diaadia.app.logic

import com.diaadia.app.data.CapsuleTrigger
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.TimeCapsule
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class CapsuleStatus { LOCKED, READY, OPENED }

fun Collection<HabitStats>.bestDailyStreak() =
    filterNot { it.progress.habit.goalType == GoalType.WEEKLY || it.progress.habit.goalType == GoalType.MONTHLY }
        .maxOfOrNull { it.bestConfirmedStreak } ?: 0

private val capsuleDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es"))

fun capsuleStatus(
    capsule: TimeCapsule,
    today: Long,
    bestStreak: Int,
    totalCompletions: Int,
): CapsuleStatus {
    if (capsule.openedAt != null) return CapsuleStatus.OPENED
    val reached = when (capsule.triggerType) {
        CapsuleTrigger.DATE -> today >= capsule.targetValue
        CapsuleTrigger.STREAK -> bestStreak.toLong() >= capsule.targetValue
        CapsuleTrigger.COMPLETIONS -> totalCompletions.toLong() >= capsule.targetValue
    }
    return if (reached) CapsuleStatus.READY else CapsuleStatus.LOCKED
}

fun capsuleTriggerLabel(capsule: TimeCapsule): String = when (capsule.triggerType) {
    CapsuleTrigger.DATE -> "Para el ${LocalDate.ofEpochDay(capsule.targetValue).format(capsuleDateFmt)}"
    CapsuleTrigger.STREAK -> "Al llegar a ${capsule.targetValue} días de racha"
    CapsuleTrigger.COMPLETIONS -> "Al sumar ${capsule.targetValue} objetivos cumplidos"
}

fun capsuleRemainingText(
    capsule: TimeCapsule,
    today: Long,
    bestStreak: Int,
    totalCompletions: Int,
): String = when (capsuleStatus(capsule, today, bestStreak, totalCompletions)) {
    CapsuleStatus.OPENED -> {
        val opened = capsule.openedAt ?: today
        "Abierta el ${LocalDate.ofEpochDay(opened).format(capsuleDateFmt)}"
    }
    CapsuleStatus.READY -> "¡Lista para abrir!"
    CapsuleStatus.LOCKED -> when (capsule.triggerType) {
        CapsuleTrigger.DATE -> {
            val days = (capsule.targetValue - today).coerceAtLeast(1)
            if (days == 1L) "Se abre mañana" else "Faltan $days días"
        }
        CapsuleTrigger.STREAK -> "Mejor racha actual: $bestStreak de ${capsule.targetValue}"
        CapsuleTrigger.COMPLETIONS -> "$totalCompletions de ${capsule.targetValue} objetivos cumplidos"
    }
}
