package com.diaadia.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.data.GoalType
import com.diaadia.app.logic.dayMet
import com.diaadia.app.logic.limitState
import com.diaadia.app.logic.LimitState
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun BarChart(
    stats: HabitStats,
    today: Long,
    days: Int,
    color: Color,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
) {
    val values = (days - 1 downTo 0).map { stats.countOn(today - it) }
    val habit = stats.progress.habit
    val limit = habit.goalType == GoalType.MAXIMUM
    val dates = (today - days + 1..today).toList()
    val targets = dates.map { habit.targetOn(it) }
    val max = maxOf(values.max(), if (habit.goalType == GoalType.WEEKLY) 1 else targets.max(), 1)
    val line = MaterialTheme.colorScheme.onSurface
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(92.dp)) {
            val slot = size.width / values.size
            val bar = slot * 0.7f
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - bar) / 2
                drawRoundRect(track, Offset(x, 0f), Size(bar, size.height), CornerRadius(bar / 4))
                val count = stats.counts[dates[i]]
                if (limit && count == 0) {
                    drawCircle(LimitState.ZERO.tint(), minOf(4.dp.toPx(), bar / 2), Offset(x + bar / 2, size.height - 5.dp.toPx()))
                } else if (v > 0) {
                    val h = size.height * v / max
                    drawRoundRect(
                        if (limit) habit.limitState(dates[i], count).tint()
                        else if (habit.dayMet(dates[i], count)) color else color.copy(alpha = 0.45f),
                        Offset(x, size.height - h), Size(bar, h), CornerRadius(bar / 4),
                    )
                }
            }
            if (limit) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx()))
                fun level(i: Int) = (size.height * (1f - targets[i].toFloat() / max))
                    .coerceIn(1.dp.toPx(), size.height - 1.dp.toPx())
                targets.indices.forEach { i ->
                    val y = level(i)
                    val x = i * slot
                    drawLine(line, Offset(x, y), Offset(x + slot, y), 1.5.dp.toPx(), pathEffect = dash)
                    if (i > 0 && targets[i] != targets[i - 1]) {
                        drawLine(line, Offset(x, level(i - 1)), Offset(x, y), 1.5.dp.toPx(), pathEffect = dash)
                    }
                }
            }
        }
        if (showLabels) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                values.indices.forEach { i ->
                    val d = LocalDate.ofEpochDay(today - (days - 1 - i))
                    Text(
                        "LMXJVSD"[d.dayOfWeek.value - 1].toString(),
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        if (limit) {
            val bounds = if (targets.min() == targets.max()) habit.formatAmount(targets.first())
            else "${habit.formatAmount(targets.min())}–${habit.formatAmount(targets.max())}"
            val label = "$bounds ${habit.unit}".trimEnd()
            Text("Línea: límite ($label) · Punto: cero confirmado",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** GitHub-style grid: columns are weeks (Mon..Sun), the last column is the current week. */
@Composable
fun Heatmap(stats: HabitStats, today: Long, color: Color, weeks: Int = 15, modifier: Modifier = Modifier) {
    val habit = stats.progress.habit
    val track = MaterialTheme.colorScheme.surfaceVariant
    val shieldTint = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
    val skipTint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
    val monday = LocalDate.ofEpochDay(today).with(DayOfWeek.MONDAY).toEpochDay()
    Canvas(modifier.fillMaxWidth().aspectRatio(weeks / 7f)) {
        val cell = size.width / weeks
        val pad = cell * 0.12f
        for (w in 0 until weeks) for (d in 0 until 7) {
            val day = monday - (weeks - 1 - w) * 7L + d
            if (day > today) continue
            val c = stats.counts[day]
            val fill = when {
                day in stats.frozenDays -> shieldTint
                day in stats.skippedDays -> skipTint
                day in stats.compensatedDays -> color.copy(alpha = 0.78f)
                c == null -> track
                habit.goalType == GoalType.MAXIMUM -> habit.limitState(day, c).tint()
                habit.dayMet(day, c) -> color
                else -> color.copy(alpha = 0.4f)
            }
            drawRoundRect(
                fill, Offset(w * cell + pad, d * cell + pad),
                Size(cell - 2 * pad, cell - 2 * pad), CornerRadius(cell / 5),
            )
        }
    }
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
