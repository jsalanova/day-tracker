package com.diaadia.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.LimitState
import com.diaadia.app.logic.reduction
import com.diaadia.app.logic.zeroStreak
import java.text.NumberFormat
import java.util.Locale

fun LimitState.tint() = when (this) {
    LimitState.MISSING -> Color.Transparent
    LimitState.ZERO -> Color(0xFF27638F)
    LimitState.BELOW -> Color(0xFF237157)
    LimitState.AT_LIMIT -> Color(0xFF985B07)
    LimitState.OVER -> Color(0xFFAC4050)
}

internal fun decimal(value: Double): String = NumberFormat.getNumberInstance(Locale("es")).apply {
    maximumFractionDigits = 2
}.format(value)

@Composable
fun ReductionDetails(stats: HabitStats) {
    val result = stats.reduction()
    val habit = stats.progress.habit
    val scale = habit.safeScale.toDouble()
    val unit = habit.unit
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Historial de reducción", style = MaterialTheme.typography.titleMedium)
            if (result.recorded == 0) {
                Text("Aún no hay días registrados.")
            } else {
                Metric("Media por día registrado", "${decimal(requireNotNull(result.average) / scale)} $unit".trimEnd())
                Metric("Días con cero confirmado", "${result.zeros}")
                Metric("Racha actual de ceros", "${stats.zeroStreak()}")
                Metric("Días dentro del límite", "${result.recorded - result.overDays}")
                Metric("Días por encima", "${result.overDays}")
                Metric("Exceso acumulado", habit.formatQuantity(result.excess))
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReductionLegend() {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(LimitState.ZERO to "Cero", LimitState.BELOW to "Por debajo",
            LimitState.AT_LIMIT to "Al límite", LimitState.OVER to "Exceso").forEach { (state, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(8.dp).background(state.tint(), CircleShape))
                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun ReductionTrend(stats: HabitStats, today: Long, days: Int) {
    val recent = stats.reduction(today - days until today)
    val previous = stats.reduction(today - days * 2 until today - days)
    val habit = stats.progress.habit
    val scale = habit.safeScale.toDouble()
    val now = recent.average?.let { it / scale }
    val before = previous.average?.let { it / scale }
    val unit = habit.unit
    if (now == null) return
    val trend = when {
        before == null -> "Sin media anterior"
        now == before -> "Sin cambios"
        before == 0.0 -> "Antes: 0"
        now < before -> "${decimal(100 * (before - now) / before)} % menos"
        else -> "${decimal(100 * (now - before) / before)} % más"
    }
    val mean = "${decimal(now)} $unit".trimEnd()
    Text("Media: $mean · $trend", style = MaterialTheme.typography.bodyMedium)
    if (before != null) {
        Text("Días registrados: ${recent.recorded} ahora y ${previous.recorded} antes.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text("Días a cero: ${recent.zeros} · Días por encima: ${recent.overDays} · Exceso: ${habit.formatQuantity(recent.excess)}",
        style = MaterialTheme.typography.bodySmall)
}
