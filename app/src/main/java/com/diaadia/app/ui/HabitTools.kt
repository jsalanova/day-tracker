package com.diaadia.app.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.EntryChange
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Mood
import com.diaadia.app.data.TimeOfDay
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.parseScaled
import com.diaadia.app.logic.BreathPhaseKind
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.INTERVAL_PRESETS
import com.diaadia.app.logic.IntervalPhase
import com.diaadia.app.logic.ZenSoundscapeEngine
import com.diaadia.app.logic.computeIntervalFrame
import com.diaadia.app.logic.formatClockHms
import com.diaadia.app.logic.resolvedRpgAttribute
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val stripDateFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale("es"))

internal enum class DayStripState { NONE, PARTIAL, DONE, PAUSED }

@Composable
internal fun HomeDayStrip(
    today: Long,
    selectedDay: Long,
    dayStates: Map<Long, DayStripState> = emptyMap(),
    weekOffset: Int = 0,
    onWeekOffsetChange: ((Int) -> Unit)? = null,
    onSelect: (Long) -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val dayLetters = listOf("L", "M", "X", "J", "V", "S", "D")
    val endDay = today - weekOffset * 7L
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onWeekOffsetChange != null) {
                Box(
                    Modifier
                        .size(width = 22.dp, height = 46.dp)
                        .background(palette.surfaceContainer, RoundedCornerShape(10.dp))
                        .clickable { onWeekOffsetChange((weekOffset + 1).coerceAtMost(12)) }
                        .semantics { contentDescription = "Semana anterior" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("‹", style = MaterialTheme.typography.titleMedium, color = palette.onSurfaceVariant)
                }
            }
            for (offset in 6 downTo 0) {
                val day = endDay - offset
                val date = LocalDate.ofEpochDay(day)
                val selected = day == selectedDay
                val isToday = day == today
                val state = dayStates[day] ?: DayStripState.NONE
                val bg by animateColorAsState(
                    when {
                        selected -> palette.primary
                        isToday -> palette.primaryContainer
                        else -> palette.surfaceContainer
                    },
                    label = "DayStripBg",
                )
                val fg = when {
                    selected -> palette.onPrimary
                    isToday -> palette.onPrimaryContainer
                    else -> palette.onSurface
                }
                val dow = dayLetters[date.dayOfWeek.value - 1]
                Column(
                    Modifier
                        .weight(1f)
                        .background(bg, RoundedCornerShape(13.dp))
                        .then(
                            if (isToday && !selected) Modifier.border(1.dp, palette.primary, RoundedCornerShape(13.dp))
                            else Modifier
                        )
                        .clickable { onSelect(day) }
                        .padding(vertical = 4.dp)
                        .semantics {
                            contentDescription = if (isToday) "Hoy, ${date.dayOfMonth}" else "${date.format(stripDateFormat)}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        dow,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg.copy(alpha = 0.78f),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        "${date.dayOfMonth}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Box(Modifier.height(12.dp), contentAlignment = Alignment.Center) {
                        when (state) {
                            DayStripState.DONE -> Text(
                                "✓",
                                fontSize = 10.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) palette.onPrimary else palette.primary,
                                maxLines = 1,
                            )
                            DayStripState.PARTIAL -> Box(
                                Modifier
                                    .width(10.dp)
                                    .height(3.dp)
                                    .background((if (selected) palette.onPrimary else palette.primary).copy(alpha = 0.55f), CircleShape)
                            )
                            DayStripState.PAUSED -> Box(
                                Modifier.width(8.dp).height(2.dp).background(fg.copy(alpha = 0.35f), CircleShape)
                            )
                            DayStripState.NONE -> Spacer(Modifier.size(4.dp))
                        }
                    }
                }
            }
            if (onWeekOffsetChange != null) {
                val canGoNext = weekOffset > 0
                Box(
                    Modifier
                        .size(width = 22.dp, height = 46.dp)
                        .background(
                            palette.surfaceContainer.copy(alpha = if (canGoNext) 1f else 0.35f),
                            RoundedCornerShape(10.dp),
                        )
                        .then(
                            if (canGoNext) Modifier.clickable { onWeekOffsetChange((weekOffset - 1).coerceAtLeast(0)) }
                            else Modifier
                        )
                        .semantics { contentDescription = "Semana siguiente" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "›",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurfaceVariant.copy(alpha = if (canGoNext) 1f else 0.30f),
                    )
                }
            }
        }
        if (selectedDay != today || weekOffset > 0) {
            val label = LocalDate.ofEpochDay(selectedDay).format(stripDateFormat).replaceFirstChar { it.uppercase() }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.tertiaryContainer,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (selectedDay != today) "Registrando: $label" else "Semana anterior",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = {
                            onWeekOffsetChange?.invoke(0)
                            onSelect(today)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text("Volver a hoy", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FocusNextHabitBanner(
    stats: HabitStats,
    onAction: () -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val habit = stats.progress.habit
    val p = stats.progress
    val actionLabel = when {
        p.canConfirm -> "Confirmar 0"
        habit.goalType == GoalType.MINIMUM && p.target == 1 -> "✓ Hecho"
        else -> "+${habit.formatAmount(habit.effectiveStep)}"
    }
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = palette.secondaryContainer.copy(alpha = 0.72f),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.primary.copy(alpha = 0.25f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(habit.emoji, style = MaterialTheme.typography.titleMedium)
            Column(Modifier.weight(1f)) {
                Text(
                    "🎯 Siguiente paso ahora",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    habit.name + if (habit.goalType == GoalType.MINIMUM && p.target > 1) " (${habit.formatAmount(p.value)}/${habit.formatAmount(p.target)})" else "",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 32.dp),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            Text(
                "✕",
                Modifier
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun QuickMoodCheckInStrip(
    onPickMood: (Mood) -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val options = listOf(
        Mood.GREAT to "😄",
        Mood.GOOD to "🙂",
        Mood.NEUTRAL to "😐",
        Mood.LOW to "🙁",
        Mood.VERY_LOW to "😢",
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "¿Cómo vas hoy?",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            options.forEach { (mood, emoji) ->
                Box(
                    Modifier
                        .size(32.dp)
                        .background(palette.surfaceContainerHigh, CircleShape)
                        .clickable { onPickMood(mood) }
                        .semantics { contentDescription = "Ánimo ${mood.name}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(emoji, fontSize = 16.sp)
                }
            }
        }
    }
}

private enum class TimerTabMode { COUNTDOWN, STOPWATCH, INTERVALS }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HabitTimerDialog(
    habit: Habit,
    onDismiss: () -> Unit,
    onFinishMinutes: (Int) -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val defaultMins = when {
        habit.timerMinutes > 0 -> habit.timerMinutes
        habit.unit.equals("min", ignoreCase = true) || habit.unit.equals("minutos", ignoreCase = true) ->
            habit.target.coerceIn(1, 180)
        else -> 15
    }
    var mode by remember(habit.id) { mutableStateOf(TimerTabMode.COUNTDOWN) }
    var targetMinutes by remember(habit.id) { mutableIntStateOf(defaultMins) }
    var workSec by remember(habit.id) { mutableIntStateOf(40) }
    var restSec by remember(habit.id) { mutableIntStateOf(20) }
    var rounds by remember(habit.id) { mutableIntStateOf(8) }

    // Real-clock state (survives screen lock with zero drift!)
    var running by remember(habit.id) { mutableStateOf(false) }
    var accumulatedMs by remember(habit.id) { mutableLongStateOf(0L) }
    var resumedAtRealtime by remember(habit.id) { mutableLongStateOf(0L) }
    var elapsedSeconds by remember(habit.id) { mutableIntStateOf(0) }
    var lastChimeKey by remember(habit.id) { mutableIntStateOf(-1) }

    val intervalFrame = remember(workSec, restSec, rounds, elapsedSeconds) {
        computeIntervalFrame(workSec, restSec, rounds, elapsedSeconds)
    }
    val totalTargetSeconds = when (mode) {
        TimerTabMode.COUNTDOWN -> targetMinutes * 60
        TimerTabMode.INTERVALS -> intervalFrame.totalDurationSec
        TimerTabMode.STOPWATCH -> Int.MAX_VALUE
    }
    val finished = mode != TimerTabMode.STOPWATCH && elapsedSeconds >= totalTargetSeconds

    fun resetClock() {
        running = false
        accumulatedMs = 0L
        resumedAtRealtime = 0L
        elapsedSeconds = 0
        lastChimeKey = -1
    }

    fun toggleClock() {
        if (finished) resetClock()
        if (running) {
            accumulatedMs += SystemClock.elapsedRealtime() - resumedAtRealtime
            running = false
        } else {
            resumedAtRealtime = SystemClock.elapsedRealtime()
            running = true
        }
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    LaunchedEffect(running, mode, totalTargetSeconds, resumedAtRealtime, accumulatedMs) {
        if (!running) return@LaunchedEffect
        while (running) {
            val totalMs = accumulatedMs + (SystemClock.elapsedRealtime() - resumedAtRealtime)
            val sec = (totalMs / 1000L).toInt().coerceAtLeast(0)
            elapsedSeconds = sec
            if (mode != TimerTabMode.STOPWATCH && sec >= totalTargetSeconds) {
                accumulatedMs = totalTargetSeconds * 1000L
                elapsedSeconds = totalTargetSeconds
                running = false
                ZenSoundscapeEngine.playTibetanBowl(scope, BreathPhaseKind.HOLD_FULL)
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                break
            }
            delay(250L)
        }
    }

    // Audio & haptic cue on every HIIT work/rest phase change!
    LaunchedEffect(running, mode, intervalFrame.round, intervalFrame.phase) {
        if (!running || mode != TimerTabMode.INTERVALS) return@LaunchedEffect
        val key = intervalFrame.round * 10 + intervalFrame.phase.ordinal
        if (key != lastChimeKey) {
            if (lastChimeKey != -1) {
                val cueKind = if (intervalFrame.phase == IntervalPhase.WORK) BreathPhaseKind.INHALE else BreathPhaseKind.EXHALE
                ZenSoundscapeEngine.playTibetanBowl(scope, cueKind)
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            lastChimeKey = key
        }
    }

    val displayText = when (mode) {
        TimerTabMode.STOPWATCH -> formatClockHms(elapsedSeconds)
        TimerTabMode.COUNTDOWN -> formatClockHms((totalTargetSeconds - elapsedSeconds).coerceAtLeast(0))
        TimerTabMode.INTERVALS -> formatClockHms(intervalFrame.remainingInPhaseSec)
    }
    val loggedMinutes = ((elapsedSeconds + 59) / 60).coerceAtLeast(if (elapsedSeconds > 0) 1 else 0)
    val accent = Color(habit.color)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "⏱ ${habit.emoji} ${habit.name}",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = mode == TimerTabMode.COUNTDOWN,
                        onClick = { mode = TimerTabMode.COUNTDOWN; resetClock() },
                        label = { Text("Cuenta atrás") },
                    )
                    FilterChip(
                        selected = mode == TimerTabMode.STOPWATCH,
                        onClick = { mode = TimerTabMode.STOPWATCH; resetClock() },
                        label = { Text("Cronómetro") },
                    )
                    FilterChip(
                        selected = mode == TimerTabMode.INTERVALS,
                        onClick = { mode = TimerTabMode.INTERVALS; resetClock() },
                        label = { Text("🔥 Intervalos") },
                    )
                }

                if (mode == TimerTabMode.COUNTDOWN && !running && elapsedSeconds == 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(5, 10, 15, 20, 30, 45).forEach { m ->
                            FilterChip(
                                selected = targetMinutes == m,
                                onClick = { targetMinutes = m },
                                label = { Text("${m}m") },
                            )
                        }
                    }
                }

                if (mode == TimerTabMode.INTERVALS && !running && elapsedSeconds == 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        INTERVAL_PRESETS.forEach { preset ->
                            val activePreset = workSec == preset.workSec && restSec == preset.restSec && rounds == preset.rounds
                            FilterChip(
                                selected = activePreset,
                                onClick = {
                                    workSec = preset.workSec
                                    restSec = preset.restSec
                                    rounds = preset.rounds
                                },
                                label = { Text("${preset.emoji} ${preset.label}") },
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Trabajo", style = MaterialTheme.typography.labelSmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("−", Modifier.clickable { workSec = (workSec - 5).coerceAtLeast(10) }.padding(6.dp), fontWeight = FontWeight.Bold)
                                    Text("${workSec}s", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text("+", Modifier.clickable { workSec = (workSec + 5).coerceAtMost(300) }.padding(6.dp), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Surface(
                            Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Descanso", style = MaterialTheme.typography.labelSmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("−", Modifier.clickable { restSec = (restSec - 5).coerceAtLeast(0) }.padding(6.dp), fontWeight = FontWeight.Bold)
                                    Text("${restSec}s", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text("+", Modifier.clickable { restSec = (restSec + 5).coerceAtMost(180) }.padding(6.dp), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Surface(
                            Modifier.weight(0.9f),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Rondas", style = MaterialTheme.typography.labelSmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("−", Modifier.clickable { rounds = (rounds - 1).coerceAtLeast(1) }.padding(6.dp), fontWeight = FontWeight.Bold)
                                    Text("$rounds", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text("+", Modifier.clickable { rounds = (rounds + 1).coerceAtMost(30) }.padding(6.dp), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (mode == TimerTabMode.INTERVALS) {
                    val phaseColor = when (intervalFrame.phase) {
                        IntervalPhase.WORK -> MaterialTheme.colorScheme.primary
                        IntervalPhase.REST -> MaterialTheme.colorScheme.secondary
                        IntervalPhase.FINISHED -> MaterialTheme.colorScheme.tertiary
                    }
                    Surface(
                        shape = CircleShape,
                        color = phaseColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            when (intervalFrame.phase) {
                                IntervalPhase.WORK -> "🔥 TRABAJO · Ronda ${intervalFrame.round}/${intervalFrame.totalRounds}"
                                IntervalPhase.REST -> "🧊 DESCANSO · Ronda ${intervalFrame.round}/${intervalFrame.totalRounds}"
                                IntervalPhase.FINISHED -> "🏆 ¡${intervalFrame.totalRounds} rondas completadas!"
                            },
                            Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = phaseColor,
                        )
                    }
                }

                Text(
                    displayText,
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (finished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )

                if (mode == TimerTabMode.COUNTDOWN && totalTargetSeconds > 0) {
                    LinearProgressIndicator(
                        progress = { (elapsedSeconds.toFloat() / totalTargetSeconds).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = accent,
                        drawStopIndicator = {},
                    )
                } else if (mode == TimerTabMode.INTERVALS) {
                    LinearProgressIndicator(
                        progress = { intervalFrame.phaseProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = if (intervalFrame.phase == IntervalPhase.WORK) accent else MaterialTheme.colorScheme.secondary,
                        drawStopIndicator = {},
                    )
                    Text(
                        "Total sesión: ${formatClockHms(intervalFrame.totalDurationSec)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (finished) {
                    Text(
                        "¡Sesión completada! Guarda tus ${loggedMinutes.coerceAtLeast(1)} min.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = ::toggleClock) {
                        Text(if (running) "Pausar" else if (elapsedSeconds > 0 && !finished) "Reanudar" else "Iniciar")
                    }
                    if (elapsedSeconds > 0) {
                        OutlinedButton(onClick = ::resetClock) {
                            Text("Reiniciar")
                        }
                    }
                }
            }
        },
        confirmButton = {
            val saveMins = when {
                mode == TimerTabMode.COUNTDOWN && finished -> targetMinutes
                else -> loggedMinutes.coerceAtLeast(1)
            }
            Button(
                onClick = {
                    running = false
                    onFinishMinutes(saveMins)
                },
                enabled = elapsedSeconds > 0,
            ) {
                Text("Guardar $saveMins min")
            }
        },
        dismissButton = {
            TextButton(onDismiss) { Text("Cerrar") }
        },
    )
}

internal fun suggestedCompensations(habit: Habit, recentActivities: List<String> = emptyList()): List<String> {
    val attr = habit.resolvedRpgAttribute()
    val defaults = when {
        habit.trackingMode == com.diaadia.app.data.TrackingMode.CARDIO ||
            habit.trackingMode == com.diaadia.app.data.TrackingMode.STRENGTH ||
            attr == com.diaadia.app.data.RpgAttribute.STR ||
            attr == com.diaadia.app.data.RpgAttribute.DEX ->
            listOf("Caminata", "Pádel", "Bici", "Natación", "Yoga", "Estiramientos")
        habit.trackingMode == com.diaadia.app.data.TrackingMode.READING ||
            attr == com.diaadia.app.data.RpgAttribute.INT ->
            listOf("Audiolibro", "Podcast", "Documental", "Artículo", "Apuntes")
        attr == com.diaadia.app.data.RpgAttribute.WIS ->
            listOf("Respiración", "Paseo sin móvil", "Diario", "Estiramientos")
        else ->
            listOf("Caminata", "Estiramientos", "Pádel", "Bici", "Lectura", "Descanso activo")
    }
    val seen = HashSet<String>()
    return (recentActivities + defaults)
        .map { com.diaadia.app.data.normalizeTag(it) }
        .filter { it.isNotEmpty() && seen.add(it.lowercase()) }
        .take(8)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun QuickEntryDialog(
    stats: HabitStats,
    day: Long,
    shieldsAvailable: Int,
    recentActivities: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (EntryChange) -> Unit,
    onSkip: (Boolean, String) -> Unit,
    onFreeze: () -> Unit,
    onCompensate: (activity: String, note: String, alsoLogInJournal: Boolean) -> Unit = { _, _, _ -> },
) {
    val habit = stats.progress.habit
    val beforeCount = stats.counts[day]
    val beforeTags = stats.tags[day].orEmpty()
    val beforeSkipped = day in stats.skippedDays
    val beforeFrozen = day in stats.frozenDays
    val beforeCompensated = stats.compensatedDays[day].orEmpty()
    val beforeNote = stats.notes[day].orEmpty()
    val beforeSubtasks = stats.subtasksDone[day].orEmpty()
    val beforeTimes = stats.eventTimes[day].orEmpty()
    val beforeDur = stats.durations[day] ?: 0
    val beforeWorkoutName = stats.workoutNames[day].orEmpty()
    val beforeWorkoutLogs = stats.workoutLogs[day].orEmpty()
    val scale = habit.safeScale
    val min = if (habit.goalType == GoalType.MAXIMUM) 0 else 1
    val step = habit.effectiveStep
    val target = habit.targetOn(day)
    val isRealToday = day == LocalDate.now().toEpochDay()

    var input by remember(habit.id, day) { mutableStateOf(formatScaled(beforeCount ?: target.coerceAtLeast(min), scale)) }
    var note by remember(habit.id, day) { mutableStateOf(beforeNote) }
    var times by remember(habit.id, day) { mutableStateOf(beforeTimes) }
    var compensateMode by remember(habit.id, day) { mutableStateOf(beforeCompensated.isNotBlank()) }
    var compActivity by remember(habit.id, day) { mutableStateOf(beforeCompensated) }
    var compAlsoJournal by remember(habit.id, day) { mutableStateOf(true) }
    val compSuggestions = remember(habit.id, recentActivities) { suggestedCompensations(habit, recentActivities).take(6) }
    val count = if (scale > 1) parseScaled(input, scale) else input.toIntOrNull()
    val valid = count != null && count >= min
    val canUseShield = shieldsAvailable > 0 && !beforeFrozen && !beforeSkipped && !stats.progress.met

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("${habit.emoji} ${habit.name}", maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    LocalDate.ofEpochDay(day).format(stripDateFormat).replaceFirstChar { it.uppercase() } +
                        " · " + habit.description(day),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !compensateMode,
                        onClick = { compensateMode = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {},
                        label = { Text("Registrar", maxLines = 1, softWrap = false) },
                    )
                    SegmentedButton(
                        selected = compensateMode,
                        onClick = { compensateMode = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {},
                        label = { Text("Compensar", maxLines = 1, softWrap = false) },
                    )
                }

                val reduceMotion = rememberReduceMotion()
                AnimatedContent(
                    targetState = compensateMode,
                    transitionSpec = {
                        sharedAxisXTransform(forward = targetState, reduceMotion = reduceMotion)
                    },
                    modifier = if (reduceMotion) Modifier else Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                    label = "QuickEntryMode",
                ) { inCompensateMode ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!inCompensateMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { input = formatScaled(((count ?: min) - step).coerceAtLeast(min), scale) },
                            enabled = count != null && count > min,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) { Text("−", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        OutlinedTextField(
                            value = input,
                            onValueChange = { raw -> if (raw.all { it.isDigit() || (scale > 1 && (it == ',' || it == '.')) }) input = raw },
                            modifier = Modifier.weight(1f),
                            label = { Text(habit.unit.ifBlank { "Cantidad" }) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = if (scale > 1) KeyboardType.Decimal else KeyboardType.Number),
                            isError = !valid,
                        )
                        FilledTonalButton(
                            onClick = { input = formatScaled(((count ?: 0) + step), scale) },
                            enabled = count != null && count <= Int.MAX_VALUE - step,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) { Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    }
                    if (target > 1 || step > 1) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val base = beforeCount ?: 0
                            if (step > 1 || scale > 1) {
                                AssistChip(
                                    onClick = { input = formatScaled(base + step, scale) },
                                    label = { Text("+${formatScaled(step, scale)}") },
                                )
                            }
                            if (habit.goalType != GoalType.MAXIMUM) {
                                AssistChip(
                                    onClick = { input = formatScaled(target, scale) },
                                    label = { Text("Meta (${formatScaled(target, scale)})") },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 240) note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Mini-nota (opcional)") },
                        placeholder = { Text("¿Cómo fue hoy?") },
                        maxLines = 3,
                    )
                    if (habit.tracksEventTimes || times.isNotEmpty()) {
                        HorizontalDivider()
                        DayTimesEditorSection(
                            times = times,
                            isToday = isRealToday,
                            onTimesChange = { nextTimes ->
                                val prevSize = times.size
                                times = nextTimes
                                val cur = input.toIntOrNull() ?: 0
                                if (nextTimes.size > prevSize) {
                                    val expected = if (prevSize == 0 && beforeCount == null) nextTimes.size * step else cur + (nextTimes.size - prevSize) * step
                                    input = expected.coerceAtLeast(nextTimes.size).toString()
                                } else if (nextTimes.size < prevSize && cur > min) {
                                    input = (cur - (prevSize - nextTimes.size) * step).coerceAtLeast(nextTimes.size.coerceAtLeast(min)).toString()
                                }
                            },
                        )
                    }
                    HorizontalDivider()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onSkip(!beforeSkipped, note.trim()) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(if (beforeSkipped) "Deshacer salto" else "⏭ Saltar día")
                        }
                        if (canUseShield) {
                            FilledTonalButton(
                                onClick = onFreeze,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("🛡️ Usar escudo ($shieldsAvailable)")
                            }
                        }
                    }
                    if (beforeCount != null || beforeSkipped || beforeFrozen || beforeCompensated.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSave(
                                    EntryChange(
                                        habit = habit,
                                        day = day,
                                        before = beforeCount,
                                        after = null,
                                        beforeTags = beforeTags,
                                        afterTags = emptyList(),
                                        beforeSkipped = beforeSkipped,
                                        afterSkipped = false,
                                        beforeFrozen = beforeFrozen,
                                        afterFrozen = false,
                                        beforeNote = beforeNote,
                                        afterNote = "",
                                        beforeSubtasks = beforeSubtasks,
                                        afterSubtasks = emptyList(),
                                        beforeTimes = beforeTimes,
                                        afterTimes = emptyList(),
                                        beforeDurationSeconds = beforeDur,
                                        afterDurationSeconds = 0,
                                        beforeWorkoutName = beforeWorkoutName,
                                        afterWorkoutName = "",
                                        beforeWorkoutLogs = beforeWorkoutLogs,
                                        afterWorkoutLogs = emptyList(),
                                        beforeCompensatedWith = beforeCompensated,
                                        afterCompensatedWith = "",
                                    )
                                )
                            },
                        ) { Text("Quitar registro") }
                    }
                } else {
                    Text(
                        "Mantiene tu racha y cumplimiento sin alterar las métricas de ${habit.name}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        compSuggestions.forEach { option ->
                            FilterChip(
                                selected = compActivity.equals(option, ignoreCase = true),
                                onClick = { compActivity = option },
                                label = { Text(option) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = compActivity,
                        onValueChange = { if (it.length <= com.diaadia.app.data.MAX_TAG_LENGTH) compActivity = it.replace('\n', ' ') },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Actividad sustituta") },
                        placeholder = { Text("Ej. Pádel, Caminata, Bici") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (compActivity.isNotBlank()) {
                                    onCompensate(compActivity.trim(), note.trim(), compAlsoJournal)
                                }
                            },
                        ),
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { compAlsoJournal = !compAlsoJournal }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            "Añadir también a Actividades del diario",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = compAlsoJournal,
                            onCheckedChange = { compAlsoJournal = it },
                        )
                    }
                    if (beforeCompensated.isNotBlank()) {
                        TextButton(
                            onClick = { onCompensate("", "", false) },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text("Quitar compensación", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                    }
                }
            }
        },
        confirmButton = {
            if (compensateMode) {
                Button(
                    onClick = { onCompensate(compActivity.trim(), note.trim(), compAlsoJournal) },
                    enabled = compActivity.isNotBlank(),
                ) { Text("Compensar") }
            } else {
                Button(
                    onClick = {
                        onSave(
                            EntryChange(
                                habit = habit,
                                day = day,
                                before = beforeCount,
                                after = count,
                                beforeTags = beforeTags,
                                afterTags = beforeTags,
                                beforeSkipped = beforeSkipped,
                                afterSkipped = false,
                                beforeFrozen = beforeFrozen,
                                afterFrozen = false,
                                beforeNote = beforeNote,
                                afterNote = note.trim(),
                                beforeSubtasks = beforeSubtasks,
                                afterSubtasks = beforeSubtasks,
                                beforeTimes = beforeTimes,
                                afterTimes = if (count == null || count == 0) emptyList() else times,
                                beforeDurationSeconds = beforeDur,
                                afterDurationSeconds = if (count == null || count == 0) 0 else beforeDur,
                                beforeWorkoutName = beforeWorkoutName,
                                afterWorkoutName = if (count == null || count == 0) "" else beforeWorkoutName,
                                beforeWorkoutLogs = beforeWorkoutLogs,
                                afterWorkoutLogs = if (count == null || count == 0) emptyList() else beforeWorkoutLogs,
                                beforeCompensatedWith = beforeCompensated,
                                afterCompensatedWith = "",
                            )
                        )
                    },
                    enabled = valid,
                ) { Text("Guardar") }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EveningCheckInDialog(
    pending: List<HabitStats>,
    today: Long,
    currentMood: Mood?,
    onComplete: (Habit) -> Unit,
    onSkip: (Habit) -> Unit,
    onMood: (Mood) -> Unit,
    onDismiss: () -> Unit,
) {
    val snapshot = remember(today) { pending }
    var index by remember(today) { mutableIntStateOf(0) }
    var selectedMood by remember(today, currentMood) { mutableStateOf(currentMood) }
    val doneHabits = index >= snapshot.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (doneHabits) "🌙 Cierre del día" else "🌙 Cierre · ${index + 1} de ${snapshot.size}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!doneHabits) {
                    val item = snapshot[index]
                    val habit = item.progress.habit
                    LinearProgressIndicator(
                        progress = { (index + 1).toFloat() / snapshot.size.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        drawStopIndicator = {},
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "${habit.emoji} ${habit.name}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                habit.description(today),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (habit.cue.isNotBlank()) {
                                Text(
                                    "↳ ${habit.cue}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val actionLabel = when {
                            habit.goalType == GoalType.MAXIMUM -> "Confirmar 0"
                            habit.effectiveStep > 1 -> "+${habit.effectiveStep}"
                            else -> "✓ Hecho"
                        }
                        Button(onClick = { onComplete(habit); index += 1 }) {
                            Text(actionLabel)
                        }
                        OutlinedButton(onClick = { onSkip(habit); index += 1 }) {
                            Text("⏭ Saltar")
                        }
                        TextButton(onClick = { index += 1 }) {
                            Text("Después")
                        }
                    }
                } else {
                    Text(
                        if (snapshot.isEmpty()) "Tienes todos tus hábitos revisados por hoy."
                        else "¡Listo! Has repasado tus hábitos del día.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("¿Cómo te sientes al cerrar hoy?", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Mood.entries.forEach { mood ->
                            val (emoji, label) = when (mood) {
                                Mood.VERY_LOW -> "😢" to "Muy mal"
                                Mood.LOW -> "🙁" to "Mal"
                                Mood.NEUTRAL -> "😐" to "Regular"
                                Mood.GOOD -> "🙂" to "Bien"
                                Mood.GREAT -> "😄" to "Muy bien"
                            }
                            FilterChip(
                                selected = selectedMood == mood,
                                onClick = {
                                    selectedMood = mood
                                    onMood(mood)
                                },
                                label = { Text("$emoji $label") },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (doneHabits) {
                Button(onDismiss) { Text("Listo") }
            }
        },
        dismissButton = {
            if (!doneHabits) {
                TextButton(onDismiss) { Text("Salir") }
            }
        },
    )
}

private data class StarterPack(
    val title: String,
    val emoji: String,
    val subtitle: String,
    val build: (Long) -> List<Habit>,
)

private val STARTER_PACKS = listOf(
    StarterPack(
        title = "Energía y movimiento",
        emoji = "⚡",
        subtitle = "Agua, caminata y estiramientos",
        build = { today ->
            listOf(
                Habit(name = "Beber agua", emoji = "💧", color = 0xFF3F7CAC, target = 2000, step = 250, unit = "ml", timeOfDay = TimeOfDay.ANY, createdAt = today, sortOrder = 0),
                Habit(name = "Caminar", emoji = "👟", color = 0xFF2E7D6B, target = 30, step = 10, unit = "min", timerMinutes = 30, timeOfDay = TimeOfDay.AFTERNOON, cue = "Después de comer", createdAt = today, sortOrder = 1),
                Habit(name = "Estirar 5 min", emoji = "🤸", color = 0xFFD9822B, target = 1, timerMinutes = 5, timeOfDay = TimeOfDay.MORNING, cue = "Al levantarme", createdAt = today, sortOrder = 2),
            )
        },
    ),
    StarterPack(
        title = "Calma mental",
        emoji = "🧘",
        subtitle = "Meditar, leer y gratitud",
        build = { today ->
            listOf(
                Habit(name = "Meditar", emoji = "🧘", color = 0xFF8E5BB5, target = 10, step = 5, unit = "min", timerMinutes = 10, timeOfDay = TimeOfDay.MORNING, cue = "Antes del café", createdAt = today, sortOrder = 0),
                Habit(name = "Leer un rato", emoji = "📖", color = 0xFF5B8C2A, target = 15, step = 5, unit = "min", timerMinutes = 15, timeOfDay = TimeOfDay.EVENING, cue = "Antes de dormir", createdAt = today, sortOrder = 1),
                Habit(name = "Anotar 1 gratitud", emoji = "✍️", color = 0xFF00838F, target = 1, timeOfDay = TimeOfDay.EVENING, createdAt = today, sortOrder = 2),
            )
        },
    ),
    StarterPack(
        title = "Sueño y descanso",
        emoji = "😴",
        subtitle = "Rutina nocturna sin pantallas",
        build = { today ->
            listOf(
                Habit(name = "Sin móvil en la cama", emoji = "📵", color = 0xFF5C6BC0, target = 1, timeOfDay = TimeOfDay.EVENING, cue = "30 min antes de dormir", createdAt = today, sortOrder = 0),
                Habit(name = "Dormir a mi hora", emoji = "😴", color = 0xFF607D8B, target = 1, timeOfDay = TimeOfDay.EVENING, createdAt = today, sortOrder = 1),
            )
        },
    ),
    StarterPack(
        title = "Menos pantallas",
        emoji = "📱",
        subtitle = "Reduce tiempo de móvil y café",
        build = { today ->
            listOf(
                Habit(name = "Tiempo de pantalla", emoji = "📱", color = 0xFFD9822B, target = 60, step = 15, goalType = GoalType.MAXIMUM, unit = "min", createdAt = today, sortOrder = 0),
                Habit(name = "Sin redes por la mañana", emoji = "☀️", color = 0xFF2E7D6B, target = 1, timeOfDay = TimeOfDay.MORNING, createdAt = today, sortOrder = 1),
            )
        },
    ),
)

@Composable
internal fun OnboardingPacksCard(
    today: Long,
    onAddPack: (List<Habit>) -> Unit,
    onCreateCustom: () -> Unit,
    onBrowseTemplates: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Pulsa «Nuevo hábito» para crear el primero o elegir una plantilla.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onBrowseTemplates != null) {
            FilledTonalButton(onBrowseTemplates, Modifier.fillMaxWidth()) {
                Text("📚 Explorar catálogo de plantillas (${com.diaadia.app.logic.SmartTemplateCatalog.ALL.size})")
            }
        }
        Text(
            "O empieza en 1 toque con un pack inicial:",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        STARTER_PACKS.forEach { pack ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(pack.emoji, style = MaterialTheme.typography.headlineSmall)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(pack.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            pack.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        onClick = { onAddPack(pack.build(today)) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("Añadir")
                    }
                }
            }
        }
        OutlinedButton(onCreateCustom, Modifier.fillMaxWidth()) {
            Text("Crear mi propio hábito")
        }
    }
}
