package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.GoalType
import com.diaadia.app.logic.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class ComparisonSelection(val today: Long) {
    var days by mutableIntStateOf(7)
    var custom by mutableStateOf(quickPeriods(today, false))
    fun periods(weekly: Boolean) = if (days == 0) custom else quickPeriods(today, days == 30, weekly)
}

private val format = DateTimeFormatter.ofPattern("dd/MM/yy", Locale("es"))
private fun Long.date() = LocalDate.ofEpochDay(this).format(format)
private fun LongRange.label() = "${first.date()} – ${last.date()}"

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ComparisonControls(selection: ComparisonSelection) {
    val ranges = selection.periods(false)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(7, 30, 0).forEach { days ->
                FilterChip(selection.days == days, {
                    if (days == 0 && selection.days != 0) selection.custom = ranges
                    selection.days = days
                }, label = { Text(if (days == 0) "Elegir fechas" else "$days días", maxLines = 1, softWrap = false) })
            }
        }
        if (selection.days == 0) {
            RangeEditor("Antes", ranges.previous, selection.today) { selection.custom = ranges.copy(previous = it) }
            RangeEditor("Ahora", ranges.recent, selection.today) { selection.custom = ranges.copy(recent = it) }
            if (ranges.previous.last >= ranges.recent.first) {
                Text("«Antes» debe terminar antes de que empiece «Ahora».", color = MaterialTheme.colorScheme.error)
            }
        } else {
            Text("Antes: ${ranges.previous.label()}\nAhora: ${ranges.recent.label()}", style = MaterialTheme.typography.bodyMedium)
        }
        Text("Comparamos días cerrados y semanas completas. Las barras muestran el cumplimiento. Al reducir, una media menor es favorable.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RangeEditor(label: String, range: LongRange, today: Long, change: (LongRange) -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(true, false).forEachIndexed { idx, start ->
                val day = if (start) range.first else range.last
                if (idx == 1) Text("–", Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton({
                    dateDialog(context, LocalDate.ofEpochDay(day)) { date ->
                        val chosen = date.toEpochDay()
                        change(if (start) chosen..maxOf(chosen, range.last) else minOf(chosen, range.first)..chosen)
                    }.apply {
                        setTitle("$label · ${if (start) "Desde" else "Hasta"}")
                        datePicker.maxDate = LocalDate.ofEpochDay(today).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
                    }.show()
                }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(day.date(), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun ComparisonCard(stats: HabitStats, selection: ComparisonSelection) {
    val habit = stats.progress.habit
    val weekly = habit.goalType == GoalType.WEEKLY
    val ranges = selection.periods(weekly)
    if (ranges.previous.last >= ranges.recent.first) return
    val comparison = remember(stats, ranges) { stats.comparePeriods(ranges) }
    val delta = comparison.points
    val colors = MaterialTheme.colorScheme
    val positive = if (colors.surface.luminance() < .5f) Color(0xFF98DCC2) else Color(0xFF237157)
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${habit.emoji} ${habit.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (weekly) Text(if (selection.days == 0) "Solo semanas completas de lunes a domingo"
                else "${ranges.previous.label()} → ${ranges.recent.label()}", style = MaterialTheme.typography.bodySmall)
            ComparisonBar("Antes", comparison.previous, colors.outline)
            ComparisonBar("Ahora", comparison.recent, colors.primary)
            val trend = when {
                delta == null -> if (weekly) "Faltan semanas evaluables" else "Faltan datos para comparar"
                delta > 0 -> "↑ +$delta puntos de cumplimiento"
                delta < 0 -> "↓ $delta puntos de cumplimiento"
                else -> "Sin cambios en el cumplimiento"
            }
            Text(trend, style = MaterialTheme.typography.labelLarge, color = when {
                delta == null || delta == 0 -> colors.onSurfaceVariant
                delta > 0 -> positive
                else -> colors.error
            })
            if (habit.cents > 0) {
                HorizontalDivider()
                Text("Antes", style = MaterialTheme.typography.labelLarge)
                SpendingSummary(stats, ranges.previous)
                Text("Ahora", style = MaterialTheme.typography.labelLarge)
                SpendingSummary(stats, ranges.recent)
            }
            if (habit.goalType == GoalType.MAXIMUM) {
                val scale = habit.safeScale.toDouble()
                val before = stats.reduction(ranges.previous).average?.let { it / scale }
                val now = stats.reduction(ranges.recent).average?.let { it / scale }
                if (before != null && now != null) {
                    HorizontalDivider()
                    Text("Media por día registrado: ${decimal(before)} → ${decimal(now)} ${habit.unit}".trimEnd(),
                        style = MaterialTheme.typography.bodyMedium)
                    val change = now - before
                    Text(when {
                        change < 0 -> "↓ ${decimal(-change)} menos al día"
                        change > 0 -> "↑ ${decimal(change)} más al día"
                        else -> "Media sin cambios"
                    }, color = when {
                        change < 0 -> positive
                        change > 0 -> colors.error
                        else -> colors.onSurfaceVariant
                    }, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (habit.tracksEventTimes || stats.eventTimes.isNotEmpty()) {
                val beforeTiming = remember(stats, ranges) { stats.timingInRange(ranges.previous) }
                val nowTiming = remember(stats, ranges) { stats.timingInRange(ranges.recent) }
                val hasGapCompare = beforeTiming.averageGapMinutes != null && nowTiming.averageGapMinutes != null
                val hasFirstCompare = beforeTiming.averageFirstMinuteOfDay != null && nowTiming.averageFirstMinuteOfDay != null
                if (hasGapCompare || hasFirstCompare || nowTiming.events > 0) {
                    HorizontalDivider()
                    Text("🕒 Ritmo y horarios", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (hasGapCompare) {
                        val bGap = beforeTiming.averageGapMinutes!!
                        val nGap = nowTiming.averageGapMinutes!!
                        val diff = nGap - bGap
                        Text(
                            "Aguante medio: ${formatDurationMinutes(bGap)} → ${formatDurationMinutes(nGap)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val reducing = habit.goalType == GoalType.MAXIMUM
                        Text(
                            when {
                                diff > 0 -> "↑ ${formatSignedDuration(diff)} más entre tomas"
                                diff < 0 -> "↓ ${formatSignedDuration(diff)} menos entre tomas"
                                else -> "Aguante sin cambios"
                            },
                            color = when {
                                !reducing || diff == 0L -> colors.onSurfaceVariant
                                diff > 0L -> positive
                                else -> colors.error
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    } else if (nowTiming.averageGapMinutes != null) {
                        Text(
                            "Aguante medio (Ahora): ${formatDurationMinutes(nowTiming.averageGapMinutes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    if (hasFirstCompare) {
                        val bFirst = beforeTiming.averageFirstMinuteOfDay!!
                        val nFirst = nowTiming.averageFirstMinuteOfDay!!
                        val diff = (nFirst - bFirst).toLong()
                        Text(
                            "1.ª hora media: ${formatMinuteOfDay(bFirst)} → ${formatMinuteOfDay(nFirst)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val reducing = habit.goalType == GoalType.MAXIMUM
                        Text(
                            when {
                                diff > 0 -> "↑ ${formatDurationMinutes(diff)} más tarde"
                                diff < 0 -> "↓ ${formatDurationMinutes(-diff)} más temprano"
                                else -> "Misma hora media"
                            },
                            color = when {
                                !reducing || diff == 0L -> colors.onSurfaceVariant
                                diff > 0L -> positive
                                else -> colors.error
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    nowTiming.peakBucket?.let { peak ->
                        Text(
                            "Franja más frecuente (Ahora): ${peak.emoji} ${peak.label} (${peak.percent}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonBar(label: String, score: PeriodScore, tint: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val percent = score.percent
            Text(
                if (percent == null) "Sin datos" else "$percent % · ${score.wins}/${score.assessed}",
                style = if (percent == null) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
        score.percent?.let { percent ->
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth().height(7.dp),
                color = tint,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                drawStopIndicator = {},
            )
        }
    }
}
