package com.diaadia.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.GoalType
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.formatDurationMinutes
import com.diaadia.app.logic.formatMinuteOfDay
import com.diaadia.app.logic.formatSignedDuration
import com.diaadia.app.logic.timingSummary
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timingDayFormat = DateTimeFormatter.ofPattern("d MMM", Locale("es"))

@Composable
internal fun rememberCurrentMinuteOfDay(): State<Int> = produceState(currentMinuteNow()) {
    while (true) {
        value = currentMinuteNow()
        delay(30_000L)
    }
}

private fun currentMinuteNow(): Int {
    val now = LocalTime.now()
    return now.hour * 60 + now.minute
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LogTimeDialog(
    title: String,
    initialMinute: Int,
    allowQuickOffsets: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val safeInit = initialMinute.coerceIn(0, 1439)
    val state = rememberTimePickerState(safeInit / 60, safeInit % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (allowQuickOffsets) {
                    val nowMin = currentMinuteNow()
                    Text(
                        "Atajos rápidos",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            0 to "Ahora",
                            15 to "Hace 15m",
                            30 to "Hace 30m",
                            60 to "Hace 1h",
                            120 to "Hace 2h",
                        ).forEach { (offset, label) ->
                            val candidate = nowMin - offset
                            if (candidate >= 0) {
                                AssistChip(
                                    onClick = { onConfirm(candidate) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                }
                TimePicker(state)
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Eliminar esta hora", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Guardar hora")
            }
        },
        dismissButton = {
            TextButton(onDismiss) { Text("Cancelar") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayTimesEditorSection(
    times: List<Int>,
    isToday: Boolean,
    onTimesChange: (List<Int>) -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    if (adding) {
        LogTimeDialog(
            title = "Añadir hora",
            initialMinute = currentMinuteNow(),
            allowQuickOffsets = isToday,
            onDismiss = { adding = false },
            onConfirm = { minute ->
                onTimesChange((times + minute).sorted())
                adding = false
            },
        )
    }
    editingIndex?.let { idx ->
        val current = times.getOrNull(idx)
        if (current != null) {
            LogTimeDialog(
                title = "Cambiar hora",
                initialMinute = current,
                allowQuickOffsets = false,
                onDismiss = { editingIndex = null },
                onConfirm = { minute ->
                    val next = times.toMutableList().apply { set(idx, minute) }.sorted()
                    onTimesChange(next)
                    editingIndex = null
                },
                onDelete = {
                    onTimesChange(times.filterIndexed { i, _ -> i != idx })
                    editingIndex = null
                },
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Horas registradas (${times.size})",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            TextButton(
                onClick = { adding = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("+ Añadir hora")
            }
        }
        if (times.isEmpty()) {
            Text(
                "Sin horas anotadas este día. Añade la hora exacta para medir intervalos y aguante.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                times.forEachIndexed { idx, min ->
                    val gapText = if (idx > 0) {
                        val gap = (min - times[idx - 1]).coerceAtLeast(0).toLong()
                        " · +${formatDurationMinutes(gap)}"
                    } else ""
                    InputChip(
                        selected = false,
                        onClick = { editingIndex = idx },
                        label = { Text("${formatMinuteOfDay(min)}$gapText") },
                        trailingIcon = {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Quitar ${formatMinuteOfDay(min)}",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        onTimesChange(times.filterIndexed { i, _ -> i != idx })
                                    },
                            )
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimingAnalysisCard(
    stats: HabitStats,
    today: Long,
    onAddTimed: (Int) -> Unit,
    onUpdateTimed: (Int, Int) -> Unit,
    onRemoveTimed: (Int) -> Unit,
) {
    val habit = stats.progress.habit
    val nowMinute by rememberCurrentMinuteOfDay()
    val summary = remember(stats, today, nowMinute) { stats.timingSummary(today, nowMinute) }
    val todayTimes = stats.eventTimes[today].orEmpty()
    val colors = MaterialTheme.colorScheme
    val accent = Color(habit.color)
    val reducing = habit.goalType == GoalType.MAXIMUM

    var addingNow by remember { mutableStateOf(false) }
    var editingTodayIdx by remember { mutableStateOf<Int?>(null) }

    if (addingNow) {
        LogTimeDialog(
            title = "Apuntar con hora",
            initialMinute = nowMinute,
            allowQuickOffsets = true,
            onDismiss = { addingNow = false },
            onConfirm = { minute ->
                onAddTimed(minute)
                addingNow = false
            },
        )
    }
    editingTodayIdx?.let { idx ->
        val min = todayTimes.getOrNull(idx)
        if (min != null) {
            LogTimeDialog(
                title = "Editar hora de hoy",
                initialMinute = min,
                allowQuickOffsets = false,
                onDismiss = { editingTodayIdx = null },
                onConfirm = { nextMin ->
                    onUpdateTimed(idx, nextMin)
                    editingTodayIdx = null
                },
                onDelete = {
                    onRemoveTimed(idx)
                    editingTodayIdx = null
                },
            )
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "🕒 Ritmo y horarios",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (reducing) "Mide cuánto aguantas entre cada vez y en qué franja ocurre más."
                        else "Registro preciso de horas e intervalos entre sesiones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (!habit.archived) {
                    FilledTonalButton(
                        onClick = { addingNow = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hora", maxLines = 1, softWrap = false)
                    }
                }
            }

            if (summary.lastEvent != null && summary.minutesSinceLast != null) {
                val lastDayLabel = when (summary.lastEvent.day) {
                    today -> "hoy"
                    today - 1 -> "ayer"
                    else -> LocalDate.ofEpochDay(summary.lastEvent.day).format(timingDayFormat)
                }
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.secondaryContainer,
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (reducing) "Tiempo aguantando desde la última vez" else "Tiempo desde el último registro",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSecondaryContainer.copy(alpha = 0.85f),
                        )
                        Text(
                            formatDurationMinutes(summary.minutesSinceLast),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSecondaryContainer,
                        )
                        Text(
                            "Último registro: $lastDayLabel a las ${formatMinuteOfDay(summary.lastEvent.minuteOfDay)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            } else {
                Text(
                    "Cada vez que sumes hoy en Inicio se guardará la hora automáticamente, o pulsa «+ Hora» para apuntar un momento exacto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            if (todayTimes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Hoy paso a paso (${todayTimes.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        todayTimes.forEachIndexed { idx, min ->
                            val gap = if (idx > 0) (min - todayTimes[idx - 1]).coerceAtLeast(0).toLong() else null
                            val label = if (gap != null) {
                                "${formatMinuteOfDay(min)} (+${formatDurationMinutes(gap)})"
                            } else {
                                formatMinuteOfDay(min)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surface,
                                modifier = Modifier
                                    .clickable(enabled = !habit.archived) { editingTodayIdx = idx }
                                    .semantics { contentDescription = "Registro #${idx + 1} a las ${formatMinuteOfDay(min)}" },
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        "#${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            if (summary.totalEvents > 0) {
                val gapTrend = summary.gapDeltaMinutes?.let { delta ->
                    when {
                        delta > 0 -> "${formatSignedDuration(delta)} más vs semana ant."
                        delta < 0 -> "${formatSignedDuration(delta)} vs semana ant."
                        else -> "Igual que la semana ant."
                    }
                }
                val firstTrend = summary.firstTimeDeltaMinutes?.let { delta ->
                    when {
                        delta > 0 -> "+${formatDurationMinutes(delta.toLong())} más tarde"
                        delta < 0 -> "${formatDurationMinutes((-delta).toLong())} antes"
                        else -> "Misma hora media"
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimingMetricBox(
                            title = "Aguante medio",
                            value = summary.averageGapMinutes?.let(::formatDurationMinutes) ?: "—",
                            subtitle = gapTrend,
                            positive = (summary.gapDeltaMinutes ?: 0L) > 0L,
                            modifier = Modifier.weight(1f),
                        )
                        TimingMetricBox(
                            title = "Mayor tramo",
                            value = summary.longestGapMinutes?.let(::formatDurationMinutes) ?: "—",
                            subtitle = if (summary.totalEvents == 1) "En curso" else "Récord histórico",
                            positive = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimingMetricBox(
                            title = "Entre tomas (día)",
                            value = summary.sameDayAverageGapMinutes?.let(::formatDurationMinutes) ?: "—",
                            subtitle = "Dentro del mismo día",
                            positive = false,
                            modifier = Modifier.weight(1f),
                        )
                        TimingMetricBox(
                            title = "1.ª hora media",
                            value = summary.averageFirstMinuteOfDay?.let(::formatMinuteOfDay) ?: "—",
                            subtitle = firstTrend,
                            positive = reducing && (summary.firstTimeDeltaMinutes ?: 0) > 0,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Distribución por franja horaria",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    summary.buckets.forEach { bucket ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "${bucket.emoji} ${bucket.shortLabel}",
                                Modifier.width(68.dp),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                            )
                            LinearProgressIndicator(
                                progress = { (bucket.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.weight(1f).height(8.dp),
                                color = if (bucket == summary.peakBucket) accent else accent.copy(alpha = 0.45f),
                                trackColor = colors.onSurface.copy(alpha = 0.08f),
                                drawStopIndicator = {},
                            )
                            Text(
                                "${bucket.count} (${bucket.percent}%)",
                                Modifier.width(62.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    summary.peakBucket?.let { peak ->
                        Text(
                            if (reducing) {
                                "Tu franja más habitual es ${peak.label} (${peak.percent}%). Anticiparte en ese tramo con una pausa puede ayudarte."
                            } else {
                                "Tu franja más habitual es ${peak.label} (${peak.percent}%)."
                            },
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
private fun TimingMetricBox(
    title: String,
    value: String,
    subtitle: String?,
    positive: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (positive) colors.primary else colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
