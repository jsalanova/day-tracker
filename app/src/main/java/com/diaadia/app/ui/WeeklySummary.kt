package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.GoalType
import com.diaadia.app.logic.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val weekDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es"))

@Composable
fun WeeklySummaryButton(vm: HabitViewModel, today: Long, stats: Collection<HabitStats>) {
    var open by rememberSaveable { mutableStateOf(false) }
    val start = LocalDate.ofEpochDay(monday(today) - 7)
    val dates = "${start.format(weekDate)} – ${start.plusDays(6).format(weekDate)}"
    Card(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Resumen semanal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(dates, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
            Text("Ver →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
    if (!open) return
    if (LocalPrivacy.current.locked) {
        AlertDialog(onDismissRequest = { open = false }, title = { Text("Resumen con datos de ánimo") },
            text = { PrivateContent {} }, confirmButton = { TextButton({ open = false }) { Text("Cerrar") } })
        return
    }
    val end = monday(today)
    val records by remember(end, vm) { vm.weeklyMoods(end) }.collectAsState(initial = null)
    val data = records ?: return
    val summary = remember(today, stats, data) { weeklySummary(today, stats, data) }
    AlertDialog(onDismissRequest = { open = false }, containerColor = MaterialTheme.colorScheme.background,
        title = {
            Column {
                Text("Tu semana", fontWeight = FontWeight.Bold)
                Text(dates, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${summary.recordedDays} de 7 días", style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("con hábitos registrados", style = MaterialTheme.typography.labelLarge)
                    Text(summary.highlight(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            summary.habits.forEach { item ->
                val habit = item.habit
                val (recent, previous) = item.scores
                val percent = recent.percent
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${habit.emoji}  ${habit.name}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                        if (item.recorded > 0 && percent != null) {
                            Text("$percent %", style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (item.recorded > 0 && percent != null) {
                        LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().height(7.dp),
                            trackColor = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Text(when {
                        item.recorded == 0 -> "Sin registros"
                        habit.goalType == GoalType.WEEKLY -> "${item.recorded} días de actividad · Meta: ${habit.target}"
                        habit.goalType == GoalType.MAXIMUM -> "${recent.wins} de ${recent.assessed} días dentro del límite"
                        else -> "Objetivo cumplido ${recent.wins} de ${recent.assessed} días"
                    }, style = MaterialTheme.typography.bodyMedium)
                    if (item.recorded > 0 && percent != null && previous.percent != null) {
                        Text("Semana anterior: ${previous.percent} %", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (item.timing.events > 0) {
                        val timingParts = buildList {
                            item.timing.averageGapMinutes?.let { gap ->
                                val prevGap = item.previousTiming.averageGapMinutes
                                val delta = if (prevGap != null) " (${formatSignedDuration(gap - prevGap)})" else ""
                                add("Aguante medio: ${formatDurationMinutes(gap)}$delta")
                            }
                            item.timing.averageFirstMinuteOfDay?.let { add("1.ª hora: ${formatMinuteOfDay(it)}") }
                            item.timing.peakBucket?.let { add("Pico: ${it.emoji} ${it.shortLabel}") }
                        }
                        if (timingParts.isNotEmpty()) {
                            Text(
                                "⏱ ${timingParts.joinToString(" · ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ánimo medio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(summary.mood.label())
                if (summary.previousMood.count > 0) Text("Semana anterior: ${summary.previousMood.label()}")
            }
        }
    }, confirmButton = { TextButton({ open = false }) { Text("Cerrar") } })
}

private fun MoodSample.label(): String {
    val score = average ?: return "Sin estados de ánimo registrados"
    val days = if (count == 1) "1 día" else "$count días"
    return "${String.format(Locale("es"), "%.1f", score)}/5 · $days"
}
