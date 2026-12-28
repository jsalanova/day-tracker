package com.diaadia.app.logic

import com.diaadia.app.data.GoalType

private val EXCEEDED_MESSAGES = listOf(
    "Un día por encima del límite no borra tu camino. Seguir registrando ya es cuidarte.",
    "Hoy ha sido un día exigente. Sé amable contigo; mañana es una página nueva.",
    "Observar sin juzgarte también es avanzar. Sigue a tu ritmo.",
    "Que un día cueste más no quita valor a todo lo que ya has logrado.",
)

private val ALL_DONE_MESSAGES = listOf(
    "Has completado todos tus hábitos de hoy. Date un respiro y disfrútalo.",
    "Objetivo del día cumplido. Tu constancia se nota.",
    "Todo al día. Hoy has cumplido contigo.",
    "Qué bien se siente cerrar el día con todo listo.",
)

private val COMEBACK_MESSAGES = listOf(
    "Volver a sumar hoy vale el doble. Ese es el verdadero hábito.",
    "Retomar después de un día difícil es pura constancia.",
    "Hoy has vuelto a elegirte. Un paso basta para recuperar el ritmo.",
)

private val GENTLE_START_MESSAGES = listOf(
    "Si ayer costó, hoy vale con un paso pequeño. Sin presión.",
    "No hace falta hacerlo perfecto hoy; empezar con uno ya cambia el día.",
    "Cada mañana ofrece un comienzo tranquilo. Empieza por el más sencillo.",
)

private fun pick(day: Long, pool: List<String>) = pool[Math.floorMod(day, pool.size.toLong()).toInt()]

fun personalizedDailyMessage(day: Long, stats: Collection<HabitStats>): String {
    if (stats.isEmpty()) return quoteFor(day)

    val milestoneHabit = stats.firstOrNull {
        it.progress.met && (
            (it.currentStreak >= 3 && it.currentStreak == it.lastMilestone) ||
                (it.currentStreak == 1 && it.successes == 1)
            )
    }
    if (milestoneHabit != null) {
        val name = milestoneHabit.progress.habit.name
        val streak = milestoneHabit.currentStreak
        if (streak == 1) return "¡Primer objetivo cumplido con «$name»! Gran comienzo."
        val units = when (milestoneHabit.progress.habit.goalType) {
            GoalType.WEEKLY -> "semanas"
            GoalType.MONTHLY -> "meses"
            else -> "días"
        }
        return when (Math.floorMod(day, 3L).toInt()) {
            0 -> "¡«$name» suma $streak $units seguidos! Cada paso cuenta."
            1 -> "Nuevo hito con «$name»: $streak $units de constancia."
            else -> "Celebra este avance con «$name» ($streak $units seguidos)."
        }
    }

    if (stats.any { it.progress.exceeded }) return pick(day, EXCEEDED_MESSAGES)

    val done = stats.count { it.progress.doneToday }
    if (done == stats.size) return pick(day, ALL_DONE_MESSAGES)

    val hadRecentMiss = stats.any { it.closedResults.lastOrNull() == false }
    if (done > 0 && hadRecentMiss) return pick(day, COMEBACK_MESSAGES)
    if (done == 0 && hadRecentMiss) return pick(day, GENTLE_START_MESSAGES)

    if (done > 0) {
        return when (Math.floorMod(day, 3L).toInt()) {
            0 -> "Ya llevas $done de ${stats.size} hoy. Vas muy bien."
            1 -> "Buen ritmo hoy: $done de ${stats.size} completados. A tu paso."
            else -> "El primer paso ya está dado ($done de ${stats.size}). Lo siguiente sale más fácil."
        }
    }

    return quoteFor(day)
}

fun personalizedHabitMessage(stats: HabitStats): String? {
    val habit = stats.progress.habit
    val units = when (habit.goalType) {
        GoalType.WEEKLY -> "semanas"
        GoalType.MONTHLY -> "meses"
        else -> "días"
    }
    val unitSingular = when (habit.goalType) {
        GoalType.WEEKLY -> "semana"
        GoalType.MONTHLY -> "mes"
        else -> "día"
    }

    if (stats.progress.exceeded) {
        return "Hoy se ha superado el límite, pero registrar con sinceridad también suma. Mañana vuelves a elegir."
    }
    if (stats.progress.met && stats.currentStreak >= 3 && stats.currentStreak == stats.lastMilestone) {
        return "¡Hito alcanzado! Llevas ${stats.currentStreak} $units seguidos con «${habit.name}»."
    }
    val next = stats.nextMilestone
    if (next != null && next - stats.currentStreak == 1 && !stats.progress.met && stats.currentStreak >= 2) {
        return "Estás a solo 1 $unitSingular de tu próximo hito ($next $units)."
    }
    if (stats.progress.met && stats.closedResults.lastOrNull() == false) {
        return "Has retomado el ritmo hoy. Volver a empezar es lo que construye el hábito."
    }
    if (stats.progress.met && stats.currentStreak >= 3) {
        return "Buena racha: ${stats.currentStreak} $units seguidos. Tu constancia funciona."
    }
    return null
}
