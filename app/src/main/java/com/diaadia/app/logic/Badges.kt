package com.diaadia.app.logic

enum class BadgeCategory(val label: String) {
    CONSTANCY("Constancia"),
    STREAKS("Rachas"),
    GARDEN("Jardín"),
    AWARENESS("Autoconocimiento"),
    CHALLENGES("Desafíos"),
}

data class Badge(
    val id: String,
    val category: BadgeCategory,
    val emoji: String,
    val title: String,
    val description: String,
    val progress: Int,
    val goal: Int,
) {
    val unlocked = progress >= goal
    val fraction = (progress.toFloat() / goal).coerceIn(0f, 1f)
}

private fun HabitStats.hasComeback(): Boolean {
    var sawMiss = false
    var run = 0
    for (won in closedResults) {
        if (!won) {
            sawMiss = true
            run = 0
        } else if (sawMiss) {
            run++
            if (run >= 3) return true
        }
    }
    return false
}

fun computeBadges(
    stats: Collection<HabitStats>,
    journalCount: Int,
    pauseCount: Int,
): List<Badge> {
    val plants = stats.map { it.plant() }
    val total = plants.sumOf { it.points + it.lost }
    val streak = stats.maxOfOrNull { it.bestConfirmedStreak } ?: 0
    val sprouts = plants.count { it.peakLevel >= 5 }
    val flowers = plants.count { it.peakLevel >= 14 }
    val thriving = plants.count { it.peakLevel >= 10 }
    val taggedEntries = stats.sumOf { it.tags.size }
    val habitsWithWin = stats.count { it.successes > 0 }
    val distinctLoggedDays = stats.flatMapTo(HashSet()) { it.counts.keys }.size
    val comebacks = if (stats.any { it.hasComeback() }) 1 else 0

    return listOf(
        // Constancia
        Badge("first_goal", BadgeCategory.CONSTANCY, "🌱", "Primer paso", "Cumple tu primer objetivo.", total, 1),
        Badge("ten_goals", BadgeCategory.CONSTANCY, "✨", "Diez logros", "Acumula 10 objetivos cumplidos.", total, 10),
        Badge("fifty_goals", BadgeCategory.CONSTANCY, "🌟", "Cincuenta logros", "Acumula 50 objetivos cumplidos.", total, 50),
        Badge("hundred_goals", BadgeCategory.CONSTANCY, "🏆", "Centenario", "Acumula 100 objetivos cumplidos.", total, 100),

        // Rachas
        Badge("streak_3", BadgeCategory.STREAKS, "🔥", "Tres seguidas", "Consigue 3 metas seguidas en un hábito.", streak, 3),
        Badge("streak_7", BadgeCategory.STREAKS, "💫", "Una semana", "Consigue 7 metas seguidas en un hábito.", streak, 7),
        Badge("streak_21", BadgeCategory.STREAKS, "🌙", "Tres semanas", "Consigue 21 metas seguidas en un hábito.", streak, 21),
        Badge("streak_30", BadgeCategory.STREAKS, "☀️", "Un mes seguido", "Consigue 30 metas seguidas en un hábito.", streak, 30),

        // Jardín
        Badge("first_sprout", BadgeCategory.GARDEN, "🌿", "Primer brote", "Lleva una planta a la etapa 5 o superior.", sprouts, 1),
        Badge("first_flower", BadgeCategory.GARDEN, "🌟", "Jardín estelar", "Lleva una planta a su etapa máxima (14).", flowers, 1),
        Badge("living_garden", BadgeCategory.GARDEN, "🏡", "Jardín vivo", "Cultiva 3 plantas hasta la etapa 10 o más.", thriving, 3),

        // Autoconocimiento
        Badge("journal_3", BadgeCategory.AWARENESS, "📓", "Escucharte", "Registra 3 días en el diario.", journalCount, 3),
        Badge("journal_14", BadgeCategory.AWARENESS, "💛", "Diario constante", "Registra 14 días en el diario.", journalCount, 14),
        Badge("context_5", BadgeCategory.AWARENESS, "🏷️", "Con contexto", "Añade etiquetas de contexto en 5 registros.", taggedEntries, 5),
        Badge("pause_1", BadgeCategory.AWARENESS, "🫧", "Respirar primero", "Completa una pausa en «Necesito un momento».", pauseCount, 1),

        // Desafíos
        Badge("variety_3", BadgeCategory.CHALLENGES, "🎯", "Variedad", "Cumple al menos un objetivo en 3 hábitos distintos.", habitsWithWin, 3),
        Badge("active_20", BadgeCategory.CHALLENGES, "📅", "Veinte días", "Registra actividad en 20 días distintos.", distinctLoggedDays, 20),
        Badge("comeback", BadgeCategory.CHALLENGES, "🌈", "Volver a empezar", "Retoma un hábito tras un día sin cumplir y encadena 3 cumplidos.", comebacks, 1),
    )
}
