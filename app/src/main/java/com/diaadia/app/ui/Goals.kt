package com.diaadia.app.ui

import com.diaadia.app.data.paused

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.formatScaled
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.Progress
import com.diaadia.app.logic.challengeStatus
import com.diaadia.app.logic.computePaceSeconds
import com.diaadia.app.logic.dayMet
import com.diaadia.app.logic.dayMark
import com.diaadia.app.logic.DayMark
import com.diaadia.app.logic.LimitState
import com.diaadia.app.logic.formatCardioPaceOrSpeed
import com.diaadia.app.logic.formatDurationMinutes
import com.diaadia.app.logic.formatMinuteOfDay
import com.diaadia.app.logic.formatPace
import com.diaadia.app.logic.limitState
import com.diaadia.app.logic.monday
import com.diaadia.app.logic.projectProgress
import com.diaadia.app.logic.resolvedRpgAttribute
import com.diaadia.app.logic.timingSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val pauseDateFormat = DateTimeFormatter.ofPattern("d MMM", Locale("es"))

val GoalType.minimum get() = if (this == GoalType.MAXIMUM) 0 else 1
val GoalType.maximum get() = when (this) {
    GoalType.WEEKLY -> 7
    GoalType.MONTHLY -> 31
    else -> Int.MAX_VALUE
}
val GoalType.label get() = when (this) {
    GoalType.MINIMUM -> "Construir"
    GoalType.MAXIMUM -> "Reducir"
    GoalType.WEEKLY -> "Semanal"
    GoalType.MONTHLY -> "Mensual"
}
val GoalType.help get() = when (this) {
    GoalType.MINIMUM -> "Alcanza esta cantidad para completar el día."
    GoalType.MAXIMUM -> "Si hoy no sumas nada, pulsa «Confirmar 0». Sin confirmar, el día queda sin datos."
    GoalType.WEEKLY -> "De lunes a domingo. Aunque sumes varias veces, cada día cuenta una sola vez."
    GoalType.MONTHLY -> "Del día 1 a fin de mes. Cada día registrado cuenta una vez para tu meta mensual."
}

fun GoalType.description(target: Int, unit: String = "", scale: Int = 1): String {
    val qty = if (scale > 1) "${formatScaled(target, scale)} $unit".trimEnd() else quantity(target, unit)
    return when (this) {
        GoalType.MINIMUM -> "Al menos $qty al día"
        GoalType.MAXIMUM -> "Máximo $qty al día"
        GoalType.WEEKLY -> "$target ${if (target == 1) "día" else "días"} por semana"
        GoalType.MONTHLY -> "$target ${if (target == 1) "día" else "días"} al mes"
    }
}

fun quantity(value: Number, unit: String) = "$value $unit".trimEnd()

fun Habit.description(day: Long) = goalType.description(targetOn(day), unit, safeScale)

fun Progress.status(hearts: Boolean) = when {
    skipped -> "Saltado · Racha intacta"
    frozen -> "Protegido con escudo"
    compensated -> "Compensado · $compensatedWith"
    !habit.isScheduledOn(day) -> "Hoy descansas"
    habit.goalType == GoalType.MAXIMUM -> when (habit.limitState(day, todayCount)) {
        LimitState.ZERO -> "${DayMark.MET.symbol(hearts)} Cero confirmado"
        LimitState.BELOW -> "${DayMark.MET.symbol(hearts)} Dentro del límite"
        LimitState.AT_LIMIT -> "Límite alcanzado"
        LimitState.OVER -> "Límite superado · +${habit.formatQuantity(value - target)}"
        LimitState.MISSING -> "Hoy sin datos"
    }
    habit.goalType == GoalType.WEEKLY -> {
        val mark = DayMark.MET.symbol(hearts)
        val detail = if (met) "$mark Meta semanal" else if (todayCount != null) "$mark Hoy cuenta" else "Esta semana"
        "$detail · $value/${habit.target} días"
    }
    habit.goalType == GoalType.MONTHLY -> {
        val mark = DayMark.MET.symbol(hearts)
        val detail = if (met) "$mark Meta mensual" else if (todayCount != null) "$mark Hoy cuenta" else "Este mes"
        "$detail · $value/${habit.target} días"
    }
    met -> "${DayMark.MET.symbol(hearts)} Objetivo cumplido"
    habit.safeScale > 1 -> "Faltan ${habit.formatQuantity(target - value)}"
    target - value == 1 -> "Falta 1"
    else -> "Faltan ${target - value}"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GoalCard(
    stats: HabitStats,
    today: Long,
    open: () -> Unit,
    change: (Int) -> Unit,
    compact: Boolean = false,
    onQuickEntry: (() -> Unit)? = null,
    onTimer: (() -> Unit)? = null,
    onToggleSubtask: ((Int) -> Unit)? = null,
    onCardioLog: (() -> Unit)? = null,
    onLiveCardio: (() -> Unit)? = null,
    onWorkoutLog: (() -> Unit)? = null,
    onLiveWorkout: (() -> Unit)? = null,
    onLogTime: (() -> Unit)? = null,
) {
    val p = stats.progress
    val habit = p.habit
    val palette = MaterialTheme.colorScheme
    val accent = Color(habit.color)
    val step = habit.effectiveStep
    val globalPaused = stats.vacations.paused(today)
    val habitPaused = habit.isPausedOn(today)
    val paused = globalPaused || habitPaused
    val activeToday = !paused && habit.isScheduledOn(today)
    val rpgAttr = remember(habit.rpgAttribute, habit.name, habit.emoji, habit.groupName) { habit.resolvedRpgAttribute() }
    val hasTimer = onTimer != null && (
        habit.timerMinutes > 0 ||
            habit.unit.equals("min", ignoreCase = true) ||
            habit.unit.equals("minutos", ignoreCase = true)
        )
    val oneTapBinary = activeToday &&
        !p.skipped &&
        !p.frozen &&
        habit.goalType == GoalType.MINIMUM &&
        habit.safeScale == 1 &&
        habit.trackingMode != TrackingMode.CARDIO &&
        habit.trackingMode != TrackingMode.STRENGTH &&
        p.target == 1 &&
        step == 1 &&
        habit.subtasks.isEmpty() &&
        (p.todayCount == null || p.todayCount <= 1)
    val challenge = stats.challengeStatus(today)
    val project = stats.projectProgress(today)
    val background by animateColorAsState(
        when {
            p.compensated -> palette.tertiaryContainer.copy(alpha = 0.55f)
            p.met -> palette.secondaryContainer
            p.frozen || p.skipped -> palette.surfaceContainerHigh
            else -> palette.surfaceContainer
        },
        label = "Meta",
    )

    // Smooth elastic swipe gestures (Right = complete/+step, Left = quick options/note/skip)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { 68.dp.toPx() }
    val maxDragPx = with(density) { 96.dp.toPx() }
    var rawDragX by remember(habit.id, today) { mutableFloatStateOf(0f) }
    var dragging by remember(habit.id, today) { mutableStateOf(false) }
    var crossedHaptic by remember(habit.id, today) { mutableStateOf(false) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = if (dragging) rawDragX else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "SwipeOffset",
    )

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .then(
                if (activeToday) {
                    Modifier.pointerInput(habit.id, today, p.canConfirm, oneTapBinary, p.met, step) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragging = true
                                crossedHaptic = false
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val next = (rawDragX + dragAmount).coerceIn(
                                    if (onQuickEntry != null) -maxDragPx else 0f,
                                    maxDragPx,
                                )
                                if (!crossedHaptic && kotlin.math.abs(next) >= thresholdPx) {
                                    crossedHaptic = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else if (crossedHaptic && kotlin.math.abs(next) < thresholdPx * 0.7f) {
                                    crossedHaptic = false
                                }
                                rawDragX = next
                            },
                            onDragCancel = {
                                dragging = false
                                rawDragX = 0f
                            },
                            onDragEnd = {
                                val finalX = rawDragX
                                dragging = false
                                rawDragX = 0f
                                if (finalX >= thresholdPx) {
                                    when {
                                        p.canConfirm -> change(0)
                                        oneTapBinary -> change(if (p.met) -1 else 1)
                                        else -> change(step)
                                    }
                                } else if (finalX <= -thresholdPx && onQuickEntry != null) {
                                    onQuickEntry()
                                }
                            },
                        )
                    }
                } else Modifier,
            ),
    ) {
        // Reveal action backdrop when swiping!
        if (kotlin.math.abs(animatedOffsetX) > 4f) {
            val isRight = animatedOffsetX > 0f
            val ready = kotlin.math.abs(animatedOffsetX) >= thresholdPx
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        if (isRight) accent.copy(alpha = if (ready) 0.34f else 0.16f)
                        else palette.tertiaryContainer.copy(alpha = if (ready) 0.85f else 0.45f),
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Text(
                    if (isRight) {
                        when {
                            p.canConfirm -> "✓ Confirmar 0"
                            oneTapBinary && p.met -> "↶ Desmarcar"
                            oneTapBinary -> "✓ Completar"
                            else -> "+${habit.formatAmount(step)}"
                        }
                    } else "⋮ Opciones",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isRight) palette.onSurface else palette.onTertiaryContainer,
                )
            }
        }

        Card(
            onClick = open,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffsetX.roundToInt(), 0) },
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = background),
            border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            val reduceMotion = rememberReduceMotion()
            Column(
                Modifier.padding(horizontal = 13.dp, vertical = if (compact) 8.dp else 9.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier.size(if (compact) 34.dp else 38.dp).background(accent.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(habit.emoji, style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.width(2.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            habit.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = if (compact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val baseDesc = if (oneTapBinary && p.met) p.status(LocalAppearance.current.hearts) else habit.description(today)
                        val showAttr = !(oneTapBinary && p.met)
                        Text(
                            if (showAttr) "$baseDesc · ${rpgAttr.emoji} ${rpgAttr.shortLabel}" else baseDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (oneTapBinary && p.met) palette.primary else palette.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!compact && habit.cue.isNotBlank()) {
                            Text(
                                "↳ ${habit.cue}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                if (challenge != null) {
                    val label = if (challenge.won) "🏆 Reto" else "🎯 ${challenge.completedDays}/${challenge.targetDays}d"
                    Text(
                        label,
                        Modifier.background(palette.tertiaryContainer, CircleShape)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onTertiaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (stats.currentStreak > 0) {
                    val unit = when (habit.goalType) {
                        GoalType.WEEKLY -> "sem"
                        GoalType.MONTHLY -> if (stats.currentStreak == 1) "mes" else "meses"
                        else -> if (stats.currentStreak == 1) "día" else "días"
                    }
                    Text(
                        "🔥 ${stats.currentStreak} $unit",
                        Modifier.background(palette.surface, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (hasTimer && activeToday) {
                    IconButton(
                        onClick = { onTimer?.invoke() },
                        modifier = Modifier.size(30.dp).semantics {
                            contentDescription = "Temporizador de ${habit.name}"
                        },
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp), tint = accent)
                    }
                }
                if (activeToday && habit.tracksEventTimes && onLogTime != null) {
                    Surface(
                        onClick = onLogTime,
                        shape = CircleShape,
                        color = palette.surface,
                        modifier = Modifier.semantics {
                            contentDescription = "Apuntar hora en ${habit.name}"
                        },
                    ) {
                        Text(
                            "🕒",
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                if (activeToday && onQuickEntry != null) {
                    IconButton(
                        onClick = onQuickEntry,
                        modifier = Modifier.size(30.dp).semantics {
                            contentDescription = "Opciones rápidas de ${habit.name}"
                        },
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = null, modifier = Modifier.size(20.dp), tint = palette.onSurfaceVariant)
                    }
                }
                if (oneTapBinary) {
                    val btnContainer by animateColorAsState(
                        if (p.met) accent else palette.primaryContainer,
                        label = "Check",
                    )
                    val btnContent by animateColorAsState(
                        if (p.met) Color.White else palette.onPrimaryContainer,
                        label = "CheckTint",
                    )
                    var prevMet by remember(habit.id, today) { mutableStateOf(p.met) }
                    var pulseUp by remember(habit.id, today) { mutableStateOf(false) }
                    LaunchedEffect(p.met) {
                        val justCompleted = !prevMet && p.met
                        prevMet = p.met
                        if (justCompleted && !reduceMotion) {
                            pulseUp = true
                            kotlinx.coroutines.delay(90)
                            pulseUp = false
                        }
                    }
                    val checkScale by animateFloatAsState(
                        targetValue = if (pulseUp) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 620f),
                        label = "CheckPulse",
                    )
                    FilledIconButton(
                        onClick = { change(if (p.met) -1 else 1) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = btnContainer,
                            contentColor = btnContent,
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = checkScale
                                scaleY = checkScale
                            }
                            .semantics {
                                contentDescription = if (p.met) "Restar en ${habit.name}" else "Sumar en ${habit.name}"
                            },
                    ) {
                        AnimatedContent(
                            targetState = p.met,
                            transitionSpec = {
                                if (reduceMotion) {
                                    fadeIn(tween(40)) togetherWith fadeOut(tween(30))
                                } else {
                                    (fadeIn(tween(110)) + scaleIn(initialScale = 0.78f, animationSpec = tween(120, easing = EmphasizedDecelerateEasing))) togetherWith
                                        (fadeOut(tween(75)) + scaleOut(targetScale = 0.82f, animationSpec = tween(75)))
                                }
                            },
                            label = "BinaryIcon",
                        ) { completed ->
                            Icon(if (completed) Icons.Default.Check else Icons.Default.Add, contentDescription = null)
                        }
                    }
                }
            }
            if (globalPaused) {
                Text("En pausa · Vacaciones", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                return@Column
            }
            if (habitPaused) {
                val until = habit.pausedUntil.takeIf { it > 0L }?.let { LocalDate.ofEpochDay(it).format(pauseDateFormat) }
                Text(
                    if (until != null) "⏸ En pausa hasta $until · Racha protegida" else "⏸ Hábito en pausa",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceVariant,
                )
                return@Column
            }
            if (!habit.isScheduledOn(today)) {
                Text("Hoy descansas", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                WeekStrip(stats, today, accent)
                return@Column
            }
            if (!oneTapBinary) {
                if (habit.goalType == GoalType.MAXIMUM) {
                    val ratio = if (p.target <= 0) {
                        if (p.value > 0) 1f else 0f
                    } else (p.value.toFloat() / p.target).coerceIn(0f, 1f)
                    val animatedRatio by animateFloatAsState(ratio, label = "Limite")
                    val barColor = if (p.todayCount == null) palette.outlineVariant
                    else habit.limitState(today, p.value).tint()
                    LinearProgressIndicator(
                        progress = { animatedRatio },
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = barColor,
                        trackColor = barColor.copy(alpha = 0.16f),
                        drawStopIndicator = {},
                    )
                } else {
                    val progress by animateFloatAsState(
                        if (p.compensated) 1f else (p.value.toFloat() / p.target.coerceAtLeast(1)).coerceAtMost(1f),
                        label = "Objetivo",
                    )
                    val barColor = if (p.compensated) palette.tertiary else accent
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = barColor,
                        trackColor = barColor.copy(alpha = 0.14f),
                        drawStopIndicator = {},
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        if (p.canConfirm) {
                            FilledTonalButton({ change(0) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                                Text("Confirmar 0", maxLines = 1, softWrap = false)
                            }
                        } else if (p.compensated) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = palette.tertiary,
                                )
                                Text(
                                    "Compensado · ${p.compensatedWith}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.tertiary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                if (!p.met && !p.skipped && !p.frozen && habit.goalType == GoalType.MINIMUM) {
                                    "${habit.formatAmount(p.value)} de ${habit.formatAmount(p.target)} hoy"
                                } else p.status(LocalAppearance.current.hearts),
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    p.exceeded -> palette.error
                                    p.met -> palette.primary
                                    else -> palette.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (p.compensated && onQuickEntry != null) {
                        FilledTonalButton(
                            onClick = onQuickEntry,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 36.dp).semantics {
                                contentDescription = "Editar cantidad de ${habit.name}"
                            },
                        ) {
                            Text("Cambiar", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    } else {
                        Row(Modifier.background(palette.surface, CircleShape), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                { change(-step) },
                                enabled = p.todayCount != null,
                                modifier = Modifier.semantics {
                                    contentDescription = if (p.todayCount == 0) "Deshacer confirmación" else "Restar en ${habit.name}"
                                },
                            ) { Text(if (p.todayCount == 0) "↶" else "−", style = MaterialTheme.typography.titleLarge) }
                            Text(
                                p.todayCount?.let { habit.formatAmount(it) } ?: if (p.canConfirm) "—" else "0",
                                Modifier
                                    .then(
                                        if (onQuickEntry != null) Modifier.clickable(onClick = onQuickEntry)
                                        else Modifier
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .semantics { contentDescription = "Editar cantidad de ${habit.name}" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Surface(
                                shape = CircleShape,
                                color = palette.primary,
                                contentColor = palette.onPrimary,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .combinedClickable(
                                        onClick = { change(step) },
                                        onLongClick = if (onQuickEntry != null) {
                                            {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onQuickEntry()
                                            }
                                        } else null,
                                    )
                                    .semantics { contentDescription = "Sumar en ${habit.name}" },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (step > 1 || habit.safeScale > 1) {
                                        Text("+${habit.formatAmount(step)}", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                    } else {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (activeToday && habit.trackingMode == TrackingMode.CARDIO && onCardioLog != null) {
                val dur = stats.durations[today] ?: 0
                val dist = p.todayCount ?: 0
                val pace = computePaceSeconds(dist, habit.safeScale, dur)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (pace != null) {
                        Text(
                            "⚡ ${formatCardioPaceOrSpeed(pace, habit.unit, habit.name)}",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (onLiveCardio != null) {
                        Button(
                            onClick = onLiveCardio,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Text("▶ En vivo", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }
                    FilledTonalButton(
                        onClick = onCardioLog,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Text(if (dist > 0) "🏃 Editar salida" else "🏃 Registrar salida", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (activeToday && habit.trackingMode == TrackingMode.STRENGTH && onWorkoutLog != null) {
                val loggedName = stats.workoutNames[today].orEmpty()
                val loggedCount = stats.workoutLogs[today].orEmpty().count { it.done }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (loggedName.isNotBlank()) "✓ $loggedName ($loggedCount ej.)" else "Plan listo",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (loggedName.isNotBlank()) palette.primary else palette.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (onLiveWorkout != null) {
                        Button(
                            onClick = onLiveWorkout,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Text("▶ En vivo", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }
                    FilledTonalButton(
                        onClick = onWorkoutLog,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Text(if (loggedName.isNotBlank()) "🏋️ Editar" else "🏋️ Entrenar", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (project != null) {
                val projIcon = if (habit.trackingMode == TrackingMode.READING) "📖" else "🎯"
                Text(
                    "$projIcon ${project.name}: ${habit.formatAmount(project.completed)}/${habit.formatQuantity(project.target)} (${project.percent}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (habit.subtasks.isNotEmpty() && activeToday && onToggleSubtask != null) {
                val doneSet = stats.subtasksDone[today].orEmpty().toSet()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(palette.surface.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    habit.subtasks.forEachIndexed { idx, label ->
                        val checked = idx in doneSet
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSubtask(idx) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleSubtask(idx) },
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                label,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (checked) palette.onSurfaceVariant else palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            stats.notes[today]?.takeIf { it.isNotBlank() }?.let { note ->
                Text(
                    "📝 $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (habit.tracksEventTimes || stats.eventTimes.isNotEmpty()) {
                val realToday = LocalDate.now().toEpochDay()
                val dayTimes = stats.eventTimes[today].orEmpty()
                val line = if (today == realToday) {
                    val nowMinute by rememberCurrentMinuteOfDay()
                    val timing = stats.timingSummary(today, nowMinute)
                    val since = timing.minutesSinceLast?.let { "🕒 Hace ${formatDurationMinutes(it)}" }
                    val timesPreview = dayTimes.takeLast(3).joinToString(", ", transform = ::formatMinuteOfDay)
                    when {
                        since != null && timesPreview.isNotEmpty() -> "$since · hoy: $timesPreview"
                        since != null -> since
                        else -> null
                    }
                } else if (dayTimes.isNotEmpty()) {
                    "🕒 " + dayTimes.takeLast(4).joinToString(" · ", transform = ::formatMinuteOfDay)
                } else null
                if (line != null) {
                    Text(
                        line,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (onQuickEntry != null) Modifier.clickable(onClick = onQuickEntry) else Modifier,
                    )
                }
            }
            if (!compact) WeekStrip(stats, today, accent)
        }
    }
    }
}

@Composable
private fun WeekStrip(stats: HabitStats, today: Long, accent: Color) {
    val start = monday(today)
    val palette = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo").forEachIndexed { index, name ->
            val day = start + index
            val count = stats.counts[day]
            val skipped = day in stats.skippedDays
            val frozen = day in stats.frozenDays
            val compensated = stats.compensatedDays[day]
            val habit = stats.progress.habit
            val done = habit.dayMet(day, count)
            val mark = habit.dayMark(day, count, today)
            val hearts = LocalAppearance.current.hearts
            val fill by animateColorAsState(
                when {
                    hearts -> palette.onSurface.copy(alpha = 0.05f)
                    frozen -> palette.tertiaryContainer
                    compensated != null -> palette.tertiaryContainer
                    skipped -> palette.surfaceVariant
                    habit.goalType == GoalType.MAXIMUM && count != null -> habit.limitState(day, count).tint()
                    done -> accent
                    count != null -> accent.copy(alpha = 0.18f)
                    else -> palette.onSurface.copy(alpha = 0.05f)
                },
                label = "Día",
            )
            val outline = if (day == today) Modifier.border(1.5.dp, palette.primary, CircleShape) else Modifier
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(28.dp).then(outline).padding(2.dp).background(fill, CircleShape)
                        .semantics {
                            contentDescription = "$name: ${
                                count ?: when {
                                    compensated != null -> "compensado con $compensated"
                                    skipped -> "saltado"
                                    frozen -> "escudo"
                                    else -> "sin registro"
                                }
                            }"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!habit.isScheduledOn(day)) Text("–", color = palette.onSurfaceVariant, maxLines = 1)
                    else if (frozen) Text("🛡", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    else if (compensated != null) Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp), tint = palette.onTertiaryContainer)
                    else if (skipped) Text("⏭", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    else if (hearts) {
                        Text(
                            if (mark == DayMark.NEUTRAL) "LMXJVSD"[index].toString() else mark.heart,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onSurfaceVariant,
                            maxLines = 1,
                        )
                    } else if (habit.goalType == GoalType.MAXIMUM && count != null) {
                        Text(
                            if (!done) "!" else if (count == 0) "0" else "✓",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    } else if (done) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = Color.White)
                    else Text(
                        "LMXJVSD"[index].toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
