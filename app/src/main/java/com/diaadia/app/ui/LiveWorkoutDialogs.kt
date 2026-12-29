package com.diaadia.app.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diaadia.app.data.ExerciseLog
import com.diaadia.app.data.WorkoutPlan
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.parseScaled
import com.diaadia.app.logic.BreathPhaseKind
import com.diaadia.app.logic.CardioLap
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.LiveExerciseState
import com.diaadia.app.logic.LiveSetState
import com.diaadia.app.logic.WorkoutEffort
import com.diaadia.app.logic.ZenSoundscapeEngine
import com.diaadia.app.logic.buildLiveExercises
import com.diaadia.app.logic.composeWorkoutNote
import com.diaadia.app.logic.computeLiveVolumeKg
import com.diaadia.app.logic.computePaceSeconds
import com.diaadia.app.logic.computeSpeedKmh
import com.diaadia.app.logic.formatCardioPaceOrSpeed
import com.diaadia.app.logic.formatClockHms
import com.diaadia.app.logic.formatPace
import com.diaadia.app.logic.formatSpeedKmh
import com.diaadia.app.logic.prefersSpeedOverPace
import com.diaadia.app.logic.suggestedWorkoutPlan
import com.diaadia.app.logic.summarizeLiveExercisesToLogs
import kotlinx.coroutines.delay

/**
 * Fullscreen Live Strength Workout Studio:
 * - Real-clock session stopwatch (accurate across screen locks via elapsedRealtime)
 * - Set-by-set tracking with editable weight/reps, previous session & PR reference
 * - Automatic Rest Timer (60/90/120/180s) with chime & vibration
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LiveStrengthWorkoutDialog(
    stats: HabitStats,
    onDismiss: () -> Unit,
    onSave: (workoutName: String, logs: List<ExerciseLog>, durationSeconds: Int, note: String) -> Unit,
) {
    val habit = stats.progress.habit
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val plans = remember(habit.workoutPlans) {
        habit.workoutPlans.ifEmpty { listOf(WorkoutPlan("Sesión libre", emptyList())) }
    }
    var selectedPlan by remember(habit.id) {
        mutableStateOf(stats.suggestedWorkoutPlan() ?: plans.first())
    }
    var exercises by remember(habit.id, selectedPlan) {
        mutableStateOf(buildLiveExercises(selectedPlan, stats))
    }

    // Real-clock session stopwatch (survives screen off!)
    val sessionStartRealtime = remember(habit.id) { SystemClock.elapsedRealtime() }
    var elapsedSec by remember(habit.id) { mutableIntStateOf(0) }
    LaunchedEffect(sessionStartRealtime) {
        while (true) {
            elapsedSec = ((SystemClock.elapsedRealtime() - sessionStartRealtime) / 1000L).toInt().coerceAtLeast(0)
            delay(500L)
        }
    }

    // Automatic Rest Timer (real-clock countdown!)
    var autoRestEnabled by remember { mutableStateOf(true) }
    var restPresetSec by remember { mutableIntStateOf(90) }
    var restEndRealtime by remember { mutableLongStateOf(0L) }
    var restRemainingSec by remember { mutableIntStateOf(0) }

    fun startRest(seconds: Int) {
        val safe = seconds.coerceIn(10, 600)
        restEndRealtime = SystemClock.elapsedRealtime() + safe * 1000L
        restRemainingSec = safe
    }

    LaunchedEffect(restEndRealtime) {
        if (restEndRealtime <= 0L) {
            restRemainingSec = 0
            return@LaunchedEffect
        }
        while (restEndRealtime > 0L) {
            val remMs = restEndRealtime - SystemClock.elapsedRealtime()
            if (remMs <= 0L) {
                restRemainingSec = 0
                restEndRealtime = 0L
                ZenSoundscapeEngine.playTibetanBowl(scope, BreathPhaseKind.HOLD_FULL)
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                break
            }
            restRemainingSec = ((remMs + 999L) / 1000L).toInt()
            delay(250L)
        }
    }

    var editingSetTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var showAddExercise by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    val doneSetCount = remember(exercises) { exercises.sumOf { ex -> ex.sets.count { it.done } } }
    val totalSetCount = remember(exercises) { exercises.sumOf { it.sets.size } }
    val liveVolumeKg = remember(exercises) { computeLiveVolumeKg(exercises) }

    // Edit exact weight/reps for a single set
    editingSetTarget?.let { (exIdx, setIdx) ->
        val ex = exercises.getOrNull(exIdx)
        val set = ex?.sets?.getOrNull(setIdx)
        if (ex != null && set != null) {
            var repsInput by remember(exIdx, setIdx) { mutableStateOf(set.reps.toString()) }
            var kgInput by remember(exIdx, setIdx) {
                mutableStateOf(if (set.weightTenths > 0) formatScaled(set.weightTenths, 10) else "")
            }
            var applyAllRemaining by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { editingSetTarget = null },
                title = { Text("${ex.name} · Serie ${setIdx + 1}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = repsInput,
                                onValueChange = { if (it.all(Char::isDigit)) repsInput = it.take(3) },
                                label = { Text(if (ex.isTimed) "Segundos" else "Reps") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = kgInput,
                                onValueChange = { if (it.all { c -> c.isDigit() || c == ',' || c == '.' }) kgInput = it.take(6) },
                                label = { Text("Peso (kg)") },
                                placeholder = { Text("0") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (setIdx < ex.sets.lastIndex) {
                            FilterChip(
                                selected = applyAllRemaining,
                                onClick = { applyAllRemaining = !applyAllRemaining },
                                label = { Text("Aplicar a las series siguientes") },
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val nextReps = repsInput.toIntOrNull()?.coerceIn(1, 600) ?: set.reps
                        val nextKg = parseScaled(kgInput.ifBlank { "0" }, 10) ?: 0
                        val nextSets = ex.sets.mapIndexed { i, s ->
                            if (i == setIdx || (applyAllRemaining && i > setIdx && !s.done)) {
                                s.copy(reps = nextReps, weightTenths = nextKg)
                            } else s
                        }
                        exercises = exercises.toMutableList().apply { set(exIdx, ex.copy(sets = nextSets)) }
                        editingSetTarget = null
                    }) { Text("Aplicar") }
                },
                dismissButton = { TextButton({ editingSetTarget = null }) { Text("Cancelar") } },
            )
        }
    }

    if (showAddExercise) {
        var exName by remember { mutableStateOf("") }
        var isTimed by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddExercise = false },
            title = { Text("Añadir ejercicio a esta sesión") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = exName,
                        onValueChange = { exName = it.take(40) },
                        label = { Text("Nombre del ejercicio") },
                        placeholder = { Text("Ej. Curl bíceps, Plancha") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterChip(
                        selected = isTimed,
                        onClick = { isTimed = !isTimed },
                        label = { Text("⏱ Por segundos (isométrico)") },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = exName.trim()
                        if (clean.isNotEmpty()) {
                            exercises = exercises + LiveExerciseState(
                                name = clean,
                                isTimed = isTimed,
                                sets = List(3) { LiveSetState(if (isTimed) 45 else 10, 0, false) },
                            )
                            showAddExercise = false
                        }
                    },
                    enabled = exName.isNotBlank(),
                ) { Text("Añadir") }
            },
            dismissButton = { TextButton({ showAddExercise = false }) { Text("Cancelar") } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("¿Salir sin guardar?") },
            text = { Text("Tienes $doneSetCount series completadas en esta sesión. Si sales ahora se perderán.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Salir sin guardar") } },
            dismissButton = { TextButton({ confirmDiscard = false }) { Text("Seguir entrenando") } },
        )
    }

    if (showFinishDialog) {
        var effort by remember { mutableStateOf<WorkoutEffort?>(WorkoutEffort.MODERATE) }
        var note by remember { mutableStateOf("") }
        val finalLogs = remember(exercises) { summarizeLiveExercisesToLogs(exercises) }
        val doneExercises = finalLogs.count { it.done }
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("🏆 Resumen del entreno") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("⏱ ${formatClockHms(elapsedSec)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text("Duración", style = MaterialTheme.typography.labelSmall)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$doneSetCount ser.", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text("$doneExercises ej.", style = MaterialTheme.typography.labelSmall)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$liveVolumeKg kg", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text("Volumen", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text("¿Cómo te has sentido?", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkoutEffort.entries.forEach { ef ->
                            FilterChip(
                                selected = effort == ef,
                                onClick = { effort = if (effort == ef) null else ef },
                                modifier = Modifier.weight(1f),
                                label = { Text("${ef.emoji} ${ef.label}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 200) note = it },
                        label = { Text("Nota de sesión (opcional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalNote = composeWorkoutNote(note, effort)
                        onSave(selectedPlan.name, finalLogs, elapsedSec, finalNote)
                    },
                    enabled = doneExercises > 0,
                ) { Text("Guardar entreno") }
            },
            dismissButton = { TextButton({ showFinishDialog = false }) { Text("Volver") } },
        )
    }

    Dialog(
        onDismissRequest = { if (doneSetCount > 0) confirmDiscard = true else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("🏋️ ${habit.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "⏱ ${formatClockHms(elapsedSec)} · $doneSetCount/$totalSetCount series",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { if (doneSetCount > 0) confirmDiscard = true else onDismiss() }) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar entreno")
                        }
                    },
                    actions = {
                        FilterChip(
                            selected = autoRestEnabled,
                            onClick = { autoRestEnabled = !autoRestEnabled },
                            label = { Text("⏱ ${restPresetSec}s", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.padding(end = 10.dp),
                        )
                    },
                )
            },
            bottomBar = {
                Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (liveVolumeKg > 0L) "$liveVolumeKg kg levantados" else "$doneSetCount series listas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                selectedPlan.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Button(
                            onClick = { showFinishDialog = true },
                            enabled = doneSetCount > 0,
                        ) {
                            Text("Finalizar entreno", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                    // Active Rest Timer Bar
                    AnimatedVisibility(visible = restRemainingSec > 0) {
                        Surface(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "🧊 Descanso · ${formatClockHms(restRemainingSec)}",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    TextButton(
                                        onClick = { startRest((restRemainingSec + 15).coerceAtMost(600)) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) { Text("+15s") }
                                    TextButton(
                                        onClick = { restEndRealtime = 0L; restRemainingSec = 0 },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) { Text("Saltar") }
                                }
                                LinearProgressIndicator(
                                    progress = { (restRemainingSec.toFloat() / restPresetSec.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(5.dp),
                                    drawStopIndicator = {},
                                )
                            }
                        }
                    }

                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Session switcher + rest duration presets
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (plans.size > 1) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(plans) { p ->
                                            FilterChip(
                                                selected = selectedPlan.name == p.name,
                                                onClick = { selectedPlan = p },
                                                label = { Text(p.name) },
                                            )
                                        }
                                    }
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    item {
                                        Text(
                                            "Descanso:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    items(listOf(60, 90, 120, 180)) { sec ->
                                        FilterChip(
                                            selected = restPresetSec == sec,
                                            onClick = {
                                                restPresetSec = sec
                                                if (restRemainingSec > 0) startRest(sec)
                                            },
                                            label = { Text(if (sec >= 120) "${sec / 60}m" else "${sec}s") },
                                        )
                                    }
                                }
                            }
                        }

                        itemsIndexed(exercises, key = { idx, ex -> "${ex.name}:$idx" }) { exIdx, ex ->
                            val exDoneCount = ex.sets.count { it.done }
                            Card(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(ex.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                ex.previousSummary?.let {
                                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                ex.prWeightTenths?.let { pr ->
                                                    Text(
                                                        "🏆 PR ${formatScaled(pr, 10)} kg",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            "$exDoneCount/${ex.sets.size}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (exDoneCount == ex.sets.size && ex.sets.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }

                                    // Set-by-set rows
                                    ex.sets.forEachIndexed { setIdx, set ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (set.done) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)
                                            else MaterialTheme.colorScheme.surface,
                                            border = if (set.done) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    "S${setIdx + 1}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.width(24.dp),
                                                )
                                                // Weight pill (tappable to type exact kg!)
                                                Surface(
                                                    onClick = { editingSetTarget = exIdx to setIdx },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Row(
                                                        Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center,
                                                    ) {
                                                        Text(
                                                            if (set.weightTenths == 0) "Corporal" else "${formatScaled(set.weightTenths, 10)} kg",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Icon(Icons.Default.Edit, contentDescription = "Editar peso", modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                                // Reps / Seconds pill (tappable to edit!)
                                                Surface(
                                                    onClick = { editingSetTarget = exIdx to setIdx },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    modifier = Modifier.weight(0.9f),
                                                ) {
                                                    Text(
                                                        if (ex.isTimed) "${set.reps} s" else "${set.reps} reps",
                                                        Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                    )
                                                }
                                                // Satisfying check circle -> marks set & auto-starts rest timer!
                                                Surface(
                                                    onClick = {
                                                        val nowDone = !set.done
                                                        val nextSets = ex.sets.toMutableList().apply { set(setIdx, set.copy(done = nowDone)) }
                                                        exercises = exercises.toMutableList().apply { set(exIdx, ex.copy(sets = nextSets)) }
                                                        if (nowDone) {
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            if (autoRestEnabled) startRest(restPresetSec)
                                                        }
                                                    },
                                                    shape = CircleShape,
                                                    color = if (set.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    contentColor = if (set.done) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(34.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Default.Check, contentDescription = "Marcar serie", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            val last = ex.sets.lastOrNull() ?: LiveSetState(if (ex.isTimed) 45 else 10, 0)
                                            val nextSets = ex.sets + last.copy(done = false)
                                            exercises = exercises.toMutableList().apply { set(exIdx, ex.copy(sets = nextSets)) }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) { Text("+ Añadir serie") }
                                }
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = { showAddExercise = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Añadir ejercicio extra")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fullscreen Live Cardio Session Studio (Opción 1: Real Chronometer + Indoor/Manual Distance + Laps, zero GPS needed!):
 * - Real-clock stopwatch via SystemClock.elapsedRealtime() (accurate when screen turns off)
 * - Quick additive distance pads (+0,1 / +0,5 / +1 km or +100 / +250 / +500 m) + tap for exact value
 * - Live pace (min/km) & speed (km/h) + Lap splits
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveCardioSessionDialog(
    stats: HabitStats,
    onDismiss: () -> Unit,
    onSave: (distanceScaled: Int, durationSeconds: Int, note: String) -> Unit,
) {
    val habit = stats.progress.habit
    val scale = habit.safeScale
    val unit = habit.unit.ifBlank { "km" }
    val view = LocalView.current

    // Accurate pause/resume real clock!
    var running by remember(habit.id) { mutableStateOf(false) }
    var accumulatedMs by remember(habit.id) { mutableLongStateOf(0L) }
    var resumedAtRealtime by remember(habit.id) { mutableLongStateOf(0L) }
    var elapsedSec by remember(habit.id) { mutableIntStateOf(0) }

    LaunchedEffect(running, resumedAtRealtime, accumulatedMs) {
        if (!running) {
            elapsedSec = (accumulatedMs / 1000L).toInt()
            return@LaunchedEffect
        }
        while (running) {
            val totalMs = accumulatedMs + (SystemClock.elapsedRealtime() - resumedAtRealtime)
            elapsedSec = (totalMs / 1000L).toInt().coerceAtLeast(0)
            delay(250L)
        }
    }

    fun toggleRun() {
        if (running) {
            accumulatedMs += SystemClock.elapsedRealtime() - resumedAtRealtime
            running = false
        } else {
            resumedAtRealtime = SystemClock.elapsedRealtime()
            running = true
        }
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    var distanceScaled by remember(habit.id) { mutableIntStateOf(0) }
    var laps by remember(habit.id) { mutableStateOf<List<CardioLap>>(emptyList()) }
    var showExactDistDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    val livePace = computePaceSeconds(distanceScaled, scale, elapsedSec)
    val liveSpeed = computeSpeedKmh(distanceScaled, scale, elapsedSec, unit)
    val quickIncrements = remember(unit, scale) {
        when (unit.lowercase()) {
            "m" -> listOf(100 * scale, 250 * scale, 500 * scale)
            else -> if (scale == 10) listOf(1, 5, 10) else if (scale == 100) listOf(10, 50, 100) else listOf(1, 2, 5)
        }
    }

    if (showExactDistDialog) {
        var input by remember { mutableStateOf(if (distanceScaled > 0) formatScaled(distanceScaled, scale) else "") }
        val parsed = parseScaled(input, scale)
        AlertDialog(
            onDismissRequest = { showExactDistDialog = false },
            title = { Text("Distancia actual ($unit)") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == ',' || c == '.' }) input = it.take(10) },
                    label = { Text("Distancia ($unit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        distanceScaled = requireNotNull(parsed)
                        showExactDistDialog = false
                    },
                    enabled = parsed != null && parsed >= 0,
                ) { Text("Aplicar") }
            },
            dismissButton = { TextButton({ showExactDistDialog = false }) { Text("Cancelar") } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("¿Descartar esta salida?") },
            text = { Text("Llevas ${formatClockHms(elapsedSec)} en marcha. Si sales ahora no se guardará.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Descartar") } },
            dismissButton = { TextButton({ confirmDiscard = false }) { Text("Seguir") } },
        )
    }

    if (showFinishDialog) {
        var finalDistInput by remember {
            mutableStateOf(
                formatScaled(
                    if (distanceScaled > 0) distanceScaled
                    else if (unit.equals("km", true)) 5 * scale else habit.effectiveStep * 5,
                    scale,
                )
            )
        }
        var effort by remember { mutableStateOf<WorkoutEffort?>(WorkoutEffort.MODERATE) }
        var note by remember { mutableStateOf("") }
        val parsedDist = parseScaled(finalDistInput, scale)
        val valid = parsedDist != null && parsedDist > 0
        val finalPace = if (valid && elapsedSec > 0) computePaceSeconds(parsedDist!!, scale, elapsedSec) else null
        val finalSpeed = if (valid && elapsedSec > 0) computeSpeedKmh(parsedDist!!, scale, elapsedSec, unit) else null

        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("🏁 Guardar salida") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Tiempo registrado: ${formatClockHms(elapsedSec)}" +
                            (if (laps.isNotEmpty()) " · ${laps.size} parciales" else ""),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedTextField(
                        value = finalDistInput,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == ',' || c == '.' }) finalDistInput = it.take(10) },
                        label = { Text("Distancia final ($unit)") },
                        singleLine = true,
                        isError = !valid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (finalPace != null) {
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            val metricText = if (prefersSpeedOverPace(habit.name) && finalSpeed != null) {
                                "⚡ ${formatSpeedKmh(finalSpeed)} (${formatPace(finalPace, unit)})"
                            } else {
                                "⚡ ${formatPace(finalPace, unit)}" + (finalSpeed?.let { " · ${formatSpeedKmh(it)}" }.orEmpty())
                            }
                            Text(
                                metricText,
                                Modifier.padding(10.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkoutEffort.entries.forEach { ef ->
                            FilterChip(
                                selected = effort == ef,
                                onClick = { effort = if (effort == ef) null else ef },
                                modifier = Modifier.weight(1f),
                                label = { Text("${ef.emoji} ${ef.label}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 180) note = it },
                        label = { Text("Sensaciones / ruta (opcional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fullNote = composeWorkoutNote(note, effort, laps, scale, unit)
                        onSave(requireNotNull(parsedDist), elapsedSec, fullNote)
                    },
                    enabled = valid,
                ) { Text("Guardar salida") }
            },
            dismissButton = { TextButton({ showFinishDialog = false }) { Text("Seguir") } },
        )
    }

    Dialog(
        onDismissRequest = { if (elapsedSec > 0 || distanceScaled > 0) confirmDiscard = true else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("${habit.emoji} ${habit.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "Sesión en vivo · Cronómetro y parciales",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { if (elapsedSec > 0 || distanceScaled > 0) confirmDiscard = true else onDismiss() }) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar sesión cardio")
                        }
                    },
                )
            },
            bottomBar = {
                Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = ::toggleRun,
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = CircleShape,
                        ) {
                            Text(
                                if (running) "❚❚ Pausar" else if (elapsedSec > 0) "▶ Reanudar" else "▶ Empezar",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                if (running) toggleRun()
                                showFinishDialog = true
                            },
                            enabled = elapsedSec > 0 || distanceScaled > 0,
                            modifier = Modifier.height(50.dp),
                            shape = CircleShape,
                        ) {
                            Text("🏁 Finalizar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Hero Chronometer + Live Metrics Card
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (running) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            ) {
                                Text(
                                    if (running) "● En marcha" else if (elapsedSec > 0) "❚❚ En pausa" else "Listo para empezar",
                                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                formatClockHms(elapsedSec),
                                fontSize = 54.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Tappable Distance Tile
                                Surface(
                                    onClick = { showExactDistDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "${formatScaled(distanceScaled, scale)} $unit",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text("Distancia ✏️", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                // Live Pace / Speed Tile
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                ) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        val paceOrSpeed = if (livePace != null) {
                                            formatCardioPaceOrSpeed(livePace, unit, habit.name)
                                        } else "—"
                                        Text(
                                            paceOrSpeed,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            if (prefersSpeedOverPace(habit.name)) "Velocidad" else "Ritmo medio",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            if (liveSpeed != null && !prefersSpeedOverPace(habit.name)) {
                                Text(
                                    "Velocidad equivalente: ${formatSpeedKmh(liveSpeed)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Quick Indoor / Manual Distance Pad + Lap button
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Sumar distancia (cinta, pista o al terminar)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                quickIncrements.forEach { inc ->
                                    FilledTonalButton(
                                        onClick = {
                                            distanceScaled += inc
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                    ) {
                                        Text("+${formatScaled(inc, scale)} $unit", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val prev = laps.lastOrNull()
                                    val splitSec = (elapsedSec - (prev?.elapsedSeconds ?: 0)).coerceAtLeast(0)
                                    val splitDist = (distanceScaled - (prev?.distanceScaled ?: 0)).coerceAtLeast(0)
                                    laps = laps + CardioLap(
                                        number = laps.size + 1,
                                        elapsedSeconds = elapsedSec,
                                        distanceScaled = distanceScaled,
                                        splitSeconds = splitSec,
                                        splitDistanceScaled = splitDist,
                                    )
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                },
                                enabled = elapsedSec > 0,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("🏁 Marcar parcial / vuelta (${laps.size})")
                            }
                        }
                    }

                    // Laps List
                    if (laps.isNotEmpty()) {
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Parciales registrados", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                laps.reversed().forEach { lap ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Vuelta ${lap.number}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        val distPart = if (lap.splitDistanceScaled > 0) " · ${formatScaled(lap.splitDistanceScaled, scale)} $unit" else ""
                                        Text(
                                            "+${formatClockHms(lap.splitSeconds)}$distPart  (${formatClockHms(lap.elapsedSeconds)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
