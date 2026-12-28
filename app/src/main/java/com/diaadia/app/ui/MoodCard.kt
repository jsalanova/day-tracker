package com.diaadia.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Mood
import com.diaadia.app.data.MoodRecord
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.MoodSample
import com.diaadia.app.logic.MIN_SAMPLE
import com.diaadia.app.logic.compareMood
import com.diaadia.app.logic.MoodPeriod
import com.diaadia.app.logic.moodPeriods
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale("es")
private fun Double.score() = String.format(spanish, "%.1f", this)

@Composable
fun MoodCard(
    vm: HabitViewModel,
    today: Long,
    periodDays: Int,
    stats: Collection<HabitStats>,
    onQuickMood: ((Mood) -> Unit)? = null,
    open: () -> Unit,
) {
    val records by remember(vm, today) { vm.moods(today) }.collectAsState(initial = null)
    val pauses by vm.pauses.collectAsState(initial = emptyList())
    val data = records ?: return
    var annual by rememberSaveable(periodDays) { mutableStateOf(false) }
    val days = periodDays
    val periods = remember(data, today, days, annual) { moodPeriods(data, today, days, annual) }
    val count = periods.sumOf { it.count }
    val hasTodayMood = remember(data, today) { data.any { it.day == today } }
    Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Estado de ánimo", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                if (data.isNotEmpty()) {
                    TextButton({ annual = !annual }) {
                        Text(if (annual) "Ver $days días" else "Ver 12 meses", maxLines = 1, softWrap = false)
                    }
                }
            }
            if (count == 0) {
                Text(if (data.isEmpty()) "Elige un emoji para ver aquí cómo evoluciona tu ánimo."
                    else "No hay estados de ánimo en los últimos $days días.")
            } else {
                val average = periods.sumOf { (it.average ?: 0.0) * it.count } / count
                val coverage = if (count == 1) "1 día registrado" else "$count días registrados"
                Text("Media: ${average.score()}/5 · $coverage", color = MaterialTheme.colorScheme.primary)
                Text(if (annual) "Media mensual · Últimos 12 meses" else "Ánimo diario · Últimos $days días",
                    style = MaterialTheme.typography.bodySmall)
                MoodChart(periods, annual)
            }
            if (!hasTodayMood && onQuickMood != null) {
                QuickMoodCheckInStrip(onPickMood = onQuickMood)
            }
            if (pauses.isNotEmpty()) {
                HorizontalDivider()
                val rated = pauses.filter { it.beforeMood != null && it.afterMood != null }
                val improved = rated.count { it.afterMood!!.ordinal > it.beforeMood!!.ordinal }
                val calmOrBetter = rated.count { it.afterMood!!.ordinal >= it.beforeMood!!.ordinal }
                Text("🫶 Impacto de tus pausas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val pauseWord = if (pauses.size == 1) "pausa completada" else "pausas completadas"
                val detail = if (rated.isEmpty()) {
                    "Has elegido cuidarte con ${pauses.size} $pauseWord."
                } else {
                    val pct = (improved * 100) / rated.size
                    val calmPct = (calmOrBetter * 100) / rated.size
                    "${pauses.size} $pauseWord · Tu ánimo mejoró en el $pct % (y se mantuvo o mejoró en el $calmPct %)."
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (stats.isNotEmpty()) {
                // Automatic Habit-to-Mood Impact Ranking (90-day correlation across all habits!)
                val rankedImpact = remember(stats, data, today) {
                    stats.mapNotNull { st ->
                        val cmp = st.compareMood(data, today - 90, today)
                        val metAvg = cmp.met.average ?: return@mapNotNull null
                        val otherSample = if (st.progress.habit.goalType == GoalType.WEEKLY) cmp.unlogged else {
                            if (cmp.below.count >= 2) cmp.below else cmp.unlogged
                        }
                        val otherAvg = otherSample.average ?: return@mapNotNull null
                        if (cmp.met.count < 2 || otherSample.count < 2) return@mapNotNull null
                        Triple(st.progress.habit, metAvg - otherAvg, metAvg to otherAvg)
                    }.sortedByDescending { it.second }
                }
                if (rankedImpact.isNotEmpty()) {
                    HorizontalDivider()
                    Text("✨ Ranking de impacto en tu ánimo (90 días)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    rankedImpact.take(4).forEach { (habit, delta, avgs) ->
                        val sign = if (delta >= 0) "+" else ""
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "${habit.emoji} ${habit.name}",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                "$sign${delta.score()} (${avgs.first.score()} vs ${avgs.second.score()})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (delta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                HorizontalDivider()
                MoodByHabit(stats, data, periods.first().start.toEpochDay(), today)
            }
            TextButton(open) { Text("Abrir diario") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodByHabit(stats: Collection<HabitStats>, records: List<MoodRecord>, start: Long, today: Long) {
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    val current = stats.firstOrNull { it.progress.habit.id == selected } ?: stats.first()
    Text("Ánimo y hábitos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        stats.forEach { item ->
            val habit = item.progress.habit
            FilterChip(item == current, { selected = habit.id }, label = { Text(habit.name) })
        }
    }
    val comparison = remember(current, records, start, today) { current.compareMood(records, start, today) }
    val type = current.progress.habit.goalType
    val history = remember(current, records, today) { current.compareMood(records, today - 90, today) }
    val other = if (type == GoalType.WEEKLY) history.unlogged else history.below
    if (history.met.count >= MIN_SAMPLE && other.count >= MIN_SAMPLE) {
        val groups = if (type == GoalType.WEEKLY) "con actividad y sin registro" else "con y sin objetivo cumplido"
        Text("90 días · Ánimo $groups: ${history.met.average?.score()}/5 (${history.met.count} días) " +
            "y ${other.average?.score()}/5 (${other.count} días). No implica causalidad.",
            style = MaterialTheme.typography.bodyMedium)
    }
    if (comparison.met.count + comparison.below.count + comparison.unlogged.count == 0) {
        Text("La comparación aparecerá cuando termine el primer día con ánimo registrado en este periodo.",
            style = MaterialTheme.typography.bodyMedium)
        return
    }
    val labels = when (type) {
        GoalType.MINIMUM -> "Objetivo alcanzado" to "Por debajo del objetivo"
        GoalType.MAXIMUM -> "Dentro del límite" to "Por encima del límite"
        GoalType.WEEKLY, GoalType.MONTHLY -> "Con actividad" to "Sin actividad"
    }
    MoodRowScore(labels.first, comparison.met)
    if (type != GoalType.WEEKLY || comparison.below.count > 0) MoodRowScore(labels.second, comparison.below)
    MoodRowScore("Sin registro del hábito", comparison.unlogged)
    Text("Ánimo medio en días cerrados con emoji. Un día sin registro no equivale a cero. Las diferencias no indican causa.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MoodRowScore(label: String, sample: MoodSample) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        val days = if (sample.count == 1) "1 día" else "${sample.count} días"
        Text(sample.average?.let { "${it.score()}/5 · $days" } ?: "Sin datos",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun MoodChart(periods: List<MoodPeriod>, annual: Boolean) {
    val format = DateTimeFormatter.ofPattern(if (annual) "MMM yyyy" else "d MMM", spanish)
    val description = periods.joinToString(". ") {
        "${it.start.format(format)}: ${it.average?.score() ?: "sin datos"}"
    }
    val ink = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.height(140.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
            moods.values.reversed().forEach { (emoji, _) ->
                Text(emoji, fontSize = 15.sp, lineHeight = 18.sp, maxLines = 1)
            }
        }
        Canvas(Modifier.weight(1f).height(124.dp).padding(horizontal = 5.dp)
            .semantics { contentDescription = description }) {
            val step = if (periods.size <= 1) 0f else size.width / periods.lastIndex
            for (i in 0..4) {
                val y = size.height * i / 4
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            var previous: Offset? = null
            periods.forEachIndexed { index, period ->
                val point = period.average?.let { Offset(index * step, size.height * (5f - it.toFloat()) / 4) }
                if (point != null) {
                    previous?.let { drawLine(ink, it, point, 2.dp.toPx()) }
                    drawCircle(ink, minOf(4.dp.toPx(), maxOf(3.dp.toPx(), step * 0.38f)), point)
                }
                previous = point
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 28.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(periods.first(), periods[periods.size / 2], periods.last()).forEach {
            Text(it.start.format(format), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
        }
    }
}
