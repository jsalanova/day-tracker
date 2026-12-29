package com.diaadia.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.ExerciseLog
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.WorkoutPlan
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.parseScaled
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.cardioSummary
import com.diaadia.app.logic.computePaceSeconds
import com.diaadia.app.logic.computeSpeedKmh
import com.diaadia.app.logic.formatCardioPaceOrSpeed
import com.diaadia.app.logic.formatPace
import com.diaadia.app.logic.formatSessionDuration
import com.diaadia.app.logic.formatSpeedKmh
import com.diaadia.app.logic.prefersSpeedOverPace
import com.diaadia.app.logic.prefilledLogsFor
import com.diaadia.app.logic.projectProgress
import com.diaadia.app.logic.strengthSummary
import com.diaadia.app.logic.suggestedWorkoutPlan
import com.diaadia.app.logic.volumeKg
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

private val domainDateFmt = DateTimeFormatter.ofPattern("d MMM", Locale("es"))

@Composable
internal fun CardioLogDialog(
    stats: HabitStats,
    day: Long,
    onDismiss: () -> Unit,
    onSave: (distanceScaled: Int, durationSeconds: Int, note: String) -> Unit,
) {
    val habit = stats.progress.habit
    val scale = habit.safeScale
    val beforeDist = stats.counts[day]
    val beforeDur = stats.durations[day] ?: 0
    val beforeNote = stats.notes[day].orEmpty()

    val defaultSessionDist = remember(habit.id, day, stats.counts) {
        beforeDist ?: if (habit.goalType == GoalType.WEEKLY || habit.goalType == GoalType.MONTHLY) {
            stats.counts.entries.filter { it.value > 0 }.maxByOrNull { it.key }?.value
                ?: when {
                    prefersSpeedOverPace(habit.name) -> 15 * scale
                    habit.unit.equals("km", true) -> 5 * scale
                    else -> habit.effectiveStep * 5
                }
        } else {
            habit.targetOn(day)
        }
    }
    var distInput by remember(habit.id, day) {
        mutableStateOf(formatScaled(defaultSessionDist, scale))
    }
    var minsInput by remember(habit.id, day) {
        mutableStateOf(if (beforeDur > 0) (beforeDur / 60).toString() else "")
    }
    var secsInput by remember(habit.id, day) {
        mutableStateOf(if (beforeDur > 0 && beforeDur % 60 > 0) "%02d".format(beforeDur % 60) else "")
    }
    var note by remember(habit.id, day) { mutableStateOf(beforeNote) }

    val parsedDist = parseScaled(distInput, scale)
    val mins = minsInput.toIntOrNull() ?: 0
    val secs = (secsInput.toIntOrNull() ?: 0).coerceIn(0, 59)
    val totalSeconds = mins * 60 + secs
    val valid = parsedDist != null && parsedDist > 0
    val livePace = if (valid && totalSeconds > 0) computePaceSeconds(parsedDist!!, scale, totalSeconds) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🏃 ${habit.name}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    LocalDate.ofEpochDay(day).format(domainDateFmt) + " · Registra tu distancia y tiempo opcional.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = distInput,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == ',' || c == '.' }) distInput = it.take(10) },
                    label = { Text("Distancia (${habit.unit.ifBlank { "km" }})") },
                    singleLine = true,
                    isError = !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minsInput,
                        onValueChange = { if (it.all(Char::isDigit)) minsInput = it.take(3) },
                        label = { Text("Minutos") },
                        placeholder = { Text("Ej. 28") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = secsInput,
                        onValueChange = { if (it.all(Char::isDigit)) secsInput = it.take(2) },
                        label = { Text("Segundos") },
                        placeholder = { Text("00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                val liveSpeed = if (valid && totalSeconds > 0) computeSpeedKmh(parsedDist!!, scale, totalSeconds, habit.unit) else null
                if (livePace != null) {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        val speedPart = liveSpeed?.let { " · ${formatSpeedKmh(it)}" }.orEmpty()
                        Text(
                            if (prefersSpeedOverPace(habit.name) && liveSpeed != null) {
                                "⚡ Velocidad media: ${formatSpeedKmh(liveSpeed)} (${formatPace(livePace, habit.unit)})"
                            } else {
                                "⚡ Ritmo estimado: ${formatPace(livePace, habit.unit)}$speedPart"
                            },
                            Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 240) note = it },
                    label = { Text("Sensaciones / ruta (opcional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(requireNotNull(parsedDist), totalSeconds, note.trim()) },
                enabled = valid,
            ) { Text("Guardar salida") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
internal fun CardioStatsCard(
    stats: HabitStats,
    today: Long,
    onLogSession: () -> Unit,
    onLiveSession: (() -> Unit)? = null,
) {
    val habit = stats.progress.habit
    val all = remember(stats) { stats.cardioSummary() }
    val month = remember(stats, today) { stats.cardioSummary((today - 29)..today) }
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🏃 Resumen de Cardio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Distancia acumulada, tiradas y ritmo medio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (!habit.archived) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onLiveSession != null) {
                            Button(
                                onClick = onLiveSession,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) { Text("▶ En vivo", maxLines = 1, softWrap = false) }
                        }
                        FilledTonalButton(
                            onClick = onLogSession,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) { Text("+ Salida", maxLines = 1, softWrap = false) }
                    }
                }
            }
            if (all.sessions == 0) {
                Text(
                    "Registra tu primera salida con distancia y tiempo para ver tu ritmo medio y evolución.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DomainMetricTile(
                        title = "Últimos 30 días",
                        value = habit.formatQuantity(month.totalDistanceScaled),
                        subtitle = "${month.sessions} ${if (month.sessions == 1) "salida" else "salidas"}",
                        modifier = Modifier.weight(1f),
                    )
                    DomainMetricTile(
                        title = "Total acumulado",
                        value = habit.formatQuantity(all.totalDistanceScaled),
                        subtitle = "Mejor: ${all.bestDistanceScaled?.let { habit.formatQuantity(it) } ?: "—"}",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DomainMetricTile(
                        title = if (prefersSpeedOverPace(habit.name)) "Velocidad media" else "Ritmo medio",
                        value = all.averagePaceSecondsPerUnit?.let { formatCardioPaceOrSpeed(it, habit.unit, habit.name) } ?: "—",
                        subtitle = all.bestPaceSecondsPerUnit?.let { "Mejor: ${formatCardioPaceOrSpeed(it, habit.unit, habit.name)}" } ?: "Añade tiempo",
                        modifier = Modifier.weight(1f),
                    )
                    DomainMetricTile(
                        title = "Media / salida",
                        value = all.averageDistanceScaled?.let { habit.formatQuantity(it) } ?: "—",
                        subtitle = if (all.totalDurationSeconds > 0) "Tiempo: ${formatSessionDuration(all.totalDurationSeconds.toInt())}" else "Sin tiempo",
                        modifier = Modifier.weight(1f),
                    )
                }
                if (all.recentSessions.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Últimas salidas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    all.recentSessions.forEach { s ->
                        val date = LocalDate.ofEpochDay(s.day).format(domainDateFmt)
                        val durPart = if (s.durationSeconds > 0) " · ${formatSessionDuration(s.durationSeconds)}" else ""
                        val pacePart = s.paceSecondsPerUnit?.let { " · ${formatCardioPaceOrSpeed(it, habit.unit, habit.name)}" }.orEmpty()
                        Text(
                            "$date: ${habit.formatQuantity(s.distanceScaled)}$durPart$pacePart",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkoutSessionDialog(
    stats: HabitStats,
    day: Long,
    onDismiss: () -> Unit,
    onSave: (workoutName: String, logs: List<ExerciseLog>, note: String) -> Unit,
) {
    val habit = stats.progress.habit
    val plans = habit.workoutPlans.ifEmpty {
        listOf(WorkoutPlan("Sesión libre", emptyList()))
    }
    val existingLogs = stats.workoutLogs[day].orEmpty()
    val existingName = stats.workoutNames[day].orEmpty()
    val initialPlan = remember(habit.id, day) {
        plans.firstOrNull { it.name.equals(existingName, ignoreCase = true) }
            ?: stats.suggestedWorkoutPlan()
            ?: plans.first()
    }
    var selectedPlan by remember(habit.id, day) { mutableStateOf(initialPlan) }
    var logs by remember(habit.id, day, selectedPlan) {
        mutableStateOf(
            if (existingLogs.isNotEmpty() && selectedPlan.name.equals(existingName, ignoreCase = true)) {
                existingLogs
            } else {
                stats.prefilledLogsFor(selectedPlan)
            }
        )
    }
    var quickExName by remember { mutableStateOf("") }
    var note by remember(habit.id, day) { mutableStateOf(stats.notes[day].orEmpty()) }
    val totalVol = logs.sumOf { it.volumeKg() }.roundToLong()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🏋️ ${habit.name}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (plans.size > 1) {
                    Text("Elige la sesión de hoy", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        plans.forEach { p ->
                            FilterChip(
                                selected = selectedPlan.name == p.name,
                                onClick = { selectedPlan = p },
                                label = { Text(p.name) },
                            )
                        }
                    }
                }
                if (logs.isEmpty()) {
                    Text(
                        "Añade ejercicios a esta sesión o configura tu rutina en Editar hábito.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                logs.forEachIndexed { idx, log ->
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Checkbox(
                                    checked = log.done,
                                    onCheckedChange = { checked ->
                                        logs = logs.toMutableList().apply { set(idx, log.copy(done = checked)) }
                                    },
                                    modifier = Modifier.size(24.dp),
                                )
                                Text(
                                    log.name,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                CompactStepper("${log.sets} ser", onMinus = {
                                    logs = logs.toMutableList().apply { set(idx, log.copy(sets = (log.sets - 1).coerceAtLeast(1))) }
                                }, onPlus = {
                                    logs = logs.toMutableList().apply { set(idx, log.copy(sets = (log.sets + 1).coerceAtMost(30))) }
                                })
                                val repStep = if (log.isTimed) 5 else 1
                                CompactStepper(
                                    if (log.isTimed) "${log.reps} s" else "${log.reps} rep",
                                    onMinus = {
                                        logs = logs.toMutableList().apply { set(idx, log.copy(reps = (log.reps - repStep).coerceAtLeast(if (log.isTimed) 5 else 1))) }
                                    },
                                    onPlus = {
                                        logs = logs.toMutableList().apply { set(idx, log.copy(reps = (log.reps + repStep).coerceAtMost(600))) }
                                    },
                                )
                                CompactStepper(
                                    if (log.weightTenths == 0) "0 kg" else "${formatScaled(log.weightTenths, 10)} kg",
                                    onMinus = {
                                        logs = logs.toMutableList().apply {
                                            set(idx, log.copy(weightTenths = (log.weightTenths - 25).coerceAtLeast(0)))
                                        }
                                    },
                                    onPlus = {
                                        logs = logs.toMutableList().apply {
                                            set(idx, log.copy(weightTenths = (log.weightTenths + 25).coerceAtMost(99999)))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = quickExName,
                        onValueChange = { quickExName = it.take(40) },
                        label = { Text("Ejercicio extra") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            val clean = quickExName.trim()
                            if (clean.isNotEmpty()) {
                                logs = logs + ExerciseLog(clean, 3, 10, 0, true)
                                quickExName = ""
                            }
                        },
                        enabled = quickExName.isNotBlank(),
                    ) { Text("+ Añadir") }
                }
                if (totalVol > 0L) {
                    Text(
                        "Volumen de la sesión: $totalVol kg levantados",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 240) note = it },
                    label = { Text("Nota de sesión (opcional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedPlan.name, logs, note.trim()) },
                enabled = logs.any { it.done },
            ) { Text("Guardar entreno") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun CompactStepper(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "−",
                Modifier.clickable(onClick = onMinus).padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            Text(
                "+",
                Modifier.clickable(onClick = onPlus).padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
internal fun StrengthStatsCard(
    stats: HabitStats,
    onLogWorkout: () -> Unit,
    onLiveWorkout: (() -> Unit)? = null,
) {
    val habit = stats.progress.habit
    val summary = remember(stats) { stats.strengthSummary() }
    val suggested = remember(stats) { stats.suggestedWorkoutPlan() }
    val colors = MaterialTheme.colorScheme

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🏋️ Plan de fuerza y progresión", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (suggested != null) {
                        Text(
                            "Siguiente sugerida: ${suggested.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary,
                        )
                    }
                }
                if (!habit.archived) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onLiveWorkout != null) {
                            Button(
                                onClick = onLiveWorkout,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) { Text("▶ En vivo", maxLines = 1, softWrap = false) }
                        }
                        FilledTonalButton(
                            onClick = onLogWorkout,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) { Text("Entrenar", maxLines = 1, softWrap = false) }
                    }
                }
            }
            if (summary.totalSessions == 0) {
                Text(
                    "Registra tu primera sesión para ver tu progresión de cargas y volumen por ejercicio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DomainMetricTile(
                        title = "Sesiones",
                        value = "${summary.totalSessions}",
                        subtitle = "Registradas",
                        modifier = Modifier.weight(1f),
                    )
                    DomainMetricTile(
                        title = "Volumen total",
                        value = "${summary.totalVolumeKg} kg",
                        subtitle = "Series × reps × peso",
                        modifier = Modifier.weight(1f),
                    )
                }
                if (summary.progressions.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Progresión por ejercicio", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    summary.progressions.take(8).forEach { ex ->
                        val latestWeight = if (ex.latestWeightTenths > 0) "${formatScaled(ex.latestWeightTenths, 10)} kg" else "Peso corporal"
                        val delta = when {
                            ex.sessions >= 2 && ex.weightDeltaTenths > 0 -> " (+${formatScaled(ex.weightDeltaTenths, 10)} kg ↑)"
                            ex.sessions >= 2 && ex.weightDeltaTenths < 0 -> " (${formatScaled(ex.weightDeltaTenths, 10)} kg)"
                            else -> ""
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "${ex.latestSets}×${ex.latestReps} · $latestWeight$delta",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ex.weightDeltaTenths > 0) colors.primary else colors.onSurfaceVariant,
                                )
                            }
                            if (ex.bestWeightTenths > 0) {
                                Text(
                                    "PR ${formatScaled(ex.bestWeightTenths, 10)} kg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.tertiary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                if (summary.recentSessions.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Últimos entrenamientos", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    summary.recentSessions.forEach { rec ->
                        val date = LocalDate.ofEpochDay(rec.day).format(domainDateFmt)
                        val vol = if (rec.volumeKg > 0) " · ${rec.volumeKg} kg" else ""
                        val dur = (stats.durations[rec.day] ?: 0).takeIf { it >= 60 }?.let { " · ${formatSessionDuration(it)}" }.orEmpty()
                        Text(
                            "$date · ${rec.workoutName} (${rec.doneExercises}/${rec.totalExercises} ej.$vol$dur)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProjectProgressCard(
    stats: HabitStats,
    today: Long,
    onChangeProject: (name: String, targetScaled: Int) -> Unit,
) {
    val habit = stats.progress.habit
    val proj = remember(stats, today) { stats.projectProgress(today) } ?: return
    val colors = MaterialTheme.colorScheme
    val accent = Color(habit.color)
    var editing by remember { mutableStateOf(false) }

    if (editing) {
        var nextName by remember { mutableStateOf(habit.projectName) }
        var nextTarget by remember { mutableStateOf(formatScaled(habit.projectTarget, habit.safeScale)) }
        val parsed = parseScaled(nextTarget, habit.safeScale)
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Nuevo libro / proyecto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Empieza un nuevo libro o meta acumulada desde hoy sin perder tu historial ni tu racha.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = nextName,
                        onValueChange = { nextName = it.take(60) },
                        label = { Text("Título del libro o proyecto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = nextTarget,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == ',' || c == '.' }) nextTarget = it.take(10) },
                        label = { Text("Meta total (${habit.unit.ifBlank { "unidades" }})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (parsed != null && parsed > 0) {
                            onChangeProject(nextName.trim(), parsed)
                            editing = false
                        }
                    },
                    enabled = parsed != null && parsed > 0,
                ) { Text("Empezar desde hoy") }
            },
            dismissButton = { TextButton({ editing = false }) { Text("Cancelar") } },
        )
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (proj.finished) "🏆 ${proj.name} completado" else "📖 ${proj.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSecondaryContainer,
                    )
                    Text(
                        "${habit.formatAmount(proj.completed)} / ${habit.formatQuantity(proj.target)} · ${proj.percent} %",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSecondaryContainer,
                    )
                }
                if (!habit.archived) {
                    TextButton({ editing = true }) { Text(if (proj.finished) "Nuevo" else "Cambiar") }
                }
            }
            LinearProgressIndicator(
                progress = { (proj.percent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(7.dp),
                color = accent,
                trackColor = colors.onSecondaryContainer.copy(alpha = 0.14f),
                drawStopIndicator = {},
            )
            val est = proj.estimatedFinishDay?.let { LocalDate.ofEpochDay(it).format(domainDateFmt) }
            val avg = proj.dailyAverage?.let { habit.formatQuantity(it.roundToLong()) }
            val detail = when {
                proj.finished -> "¡Meta acumulada lograda! Puedes iniciar tu próximo objetivo cuando quieras."
                est != null && avg != null -> "Ritmo actual: ~$avg/día · Fin estimado: $est (faltan ${habit.formatQuantity(proj.remaining)})"
                else -> "Faltan ${habit.formatQuantity(proj.remaining)} para completarlo."
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSecondaryContainer.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun DomainMetricTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
