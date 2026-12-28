package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.GoalType
import com.diaadia.app.logic.*
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.format.TextStyle
import java.util.Locale

private fun BigDecimal.euros() = NumberFormat.getCurrencyInstance(Locale("es", "ES")).format(this)

@Composable
internal fun SpendingSummary(stats: HabitStats, range: LongRange) {
    if (stats.progress.habit.cents == 0L) return
    val result = remember(stats, range) { stats.spending(range) }
    if (result == null) {
        Text("Gasto: sin días registrados", style = MaterialTheme.typography.bodySmall)
        return
    }
    val days = if (result.days == 1) "1 día registrado" else "${result.days} días registrados"
    Text("Gasto: ${result.cost.euros()} · $days", style = MaterialTheme.typography.bodyMedium)
    result.savings?.let { amount ->
        Text(if (amount.signum() < 0) "Sobre la referencia: ${amount.abs().euros()}"
            else "Ahorro estimado: ${amount.euros()}", style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun HabitInsights(stats: HabitStats) {
    val habit = stats.progress.habit
    val today = stats.progress.day
    val weekday = remember(stats) { stats.weekdayPattern() }
    val trend = remember(stats) { stats.longTrend() }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Patrones · 90 días", style = MaterialTheme.typography.titleMedium)
            if (weekday != null) {
                val name = weekday.weekday.getDisplayName(TextStyle.FULL, Locale("es"))
                val metric = if (habit.goalType == GoalType.WEEKLY) "Actividad" else "Cumplimiento"
                Text("$metric en ${name}: ${weekday.score.percent} % (${weekday.score.wins}/${weekday.score.assessed}). " +
                    "Otros días: ${weekday.others.percent} % (${weekday.others.wins}/${weekday.others.assessed}).")
            }
            if (trend != null) {
                Text("Cumplimiento en los últimos 45 días frente a los 45 anteriores: " +
                    "${trend.previous.percent} % → ${trend.recent.percent} % " +
                    "(${trend.previous.assessed} y ${trend.recent.assessed} ${if (habit.goalType == GoalType.WEEKLY) "semanas" else "días"}).")
            }
            if (trend == null && weekday == null) Text("Todavía no destaca ningún patrón con datos suficientes.")
            Text("Solo periodos cerrados. Mínimo $MIN_SAMPLE por grupo y 15 puntos de diferencia para destacar un día de la semana.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (habit.cents > 0) {
                HorizontalDivider()
                Text("Balance · 90 días cerrados", style = MaterialTheme.typography.titleMedium)
                SpendingSummary(stats, today - 90 until today)
                val reference = if (habit.reference > 0) " · Referencia diaria: ${quantity(habit.reference, habit.unit)}" else ""
                Text("${BigDecimal.valueOf(habit.cents, 2).euros()} por unidad$reference",
                    style = MaterialTheme.typography.bodySmall)
            }
            val context = remember(stats) { stats.contextSummary(today - 89..today) }
            if (context.isNotEmpty()) {
                HorizontalDivider()
                Text("Contexto · 90 días", style = MaterialTheme.typography.titleMedium)
                context.take(6).forEach { item ->
                    val days = if (item.days == 1) "1 día" else "${item.days} días"
                    val detail = when (habit.goalType) {
                        GoalType.MAXIMUM -> {
                            val avg = String.format(Locale("es"), "%.1f", item.average)
                            val unit = if (habit.unit.isBlank()) "" else " ${habit.unit}"
                            "$days · ${item.met}/${item.days} en límite · media $avg$unit"
                        }
                        GoalType.WEEKLY, GoalType.MONTHLY -> "$days con actividad"
                        GoalType.MINIMUM -> "$days · ${item.met}/${item.days} cumplidos"
                    }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.tag, style = MaterialTheme.typography.bodyMedium)
                        Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Text("Etiquetas registradas en los últimos 90 días. No implica causalidad.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
