package com.diaadia.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.cardioSummary
import com.diaadia.app.logic.comparePeriods
import com.diaadia.app.logic.formatDurationMinutes
import com.diaadia.app.logic.formatMinuteOfDay
import com.diaadia.app.logic.formatPace
import com.diaadia.app.logic.personalizedDailyMessage
import com.diaadia.app.logic.projectProgress
import com.diaadia.app.logic.strengthSummary
import com.diaadia.app.logic.timingInRange
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MainNavigation(screen: Screen, navigate: (Screen) -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(containerColor = colors.surfaceContainer, tonalElevation = 0.dp) {
        listOf(Screen.Home to "Inicio", Screen.Journal to "Diario", Screen.Stats to "Estadísticas",
            Screen.Garden to "Jardín", Screen.Settings to "Ajustes").forEach { (tab, name) ->
            NavigationBarItem(
                selected = screen == tab,
                onClick = { navigate(tab) },
                label = {
                    Text(
                        name,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                icon = {
                    when (tab) {
                        Screen.Home -> Icon(Icons.Default.Home, null)
                        Screen.Journal -> Icon(Icons.Default.Favorite, null)
                        Screen.Garden -> GardenIcon()
                        Screen.Settings -> Icon(Icons.Default.Settings, null)
                        else -> {
                            val tint = LocalContentColor.current
                            Canvas(Modifier.size(24.dp)) {
                                listOf(10, 18, 14).forEachIndexed { index, height ->
                                    drawRoundRect(tint, Offset((4 + index * 6).dp.toPx(), (21 - height).dp.toPx()),
                                        Size(4.dp.toPx(), height.dp.toPx()), CornerRadius(2.dp.toPx()))
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
fun TodayHeader(
    today: Long,
    onAdd: () -> Unit,
    heroAvatar: String = "🧙",
    heroLevel: Int = 1,
    onOpenHero: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Hoy",
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.8).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (onOpenHero != null) {
                    Surface(
                        onClick = onOpenHero,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            "$heroAvatar Nvl $heroLevel",
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            val date = LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale("es")))
            Text(
                date.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(onClick = onAdd, contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp)) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Nuevo hábito", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DailySummary(today: Long, stats: Collection<HabitStats>) {
    val done = stats.count { it.progress.doneToday }
    val ratio = if (stats.isEmpty()) 0f else done.toFloat() / stats.size
    val progress by animateFloatAsState(ratio, tween(450), label = "Progreso diario")
    val palette = LocalAppearance.current.palette
    val highlight = palette.soft
    val greeting = when (LocalTime.now().hour) {
        in 6..11 -> "Buenos días"
        in 12..19 -> "Buenas tardes"
        else -> "Buenas noches"
    }
    Surface(shape = RoundedCornerShape(22.dp), color = palette.primary, contentColor = palette.onPrimary) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val base = Offset(size.width, size.height)
                for (angle in listOf(-22f, 18f, 60f)) {
                    rotate(angle, base) {
                        drawOval(Color.White.copy(alpha = 0.06f), base - Offset(94.dp.toPx(), 22.dp.toPx()),
                            Size(98.dp.toPx(), 44.dp.toPx()))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (stats.isNotEmpty()) Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(56.dp),
                        color = highlight, trackColor = palette.onPrimary.copy(alpha = 0.18f), strokeWidth = 6.dp,
                        strokeCap = StrokeCap.Round)
                    Text("${(ratio * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Column(Modifier.weight(1f)) {
                    Text(greeting, color = highlight, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    Text(when {
                        stats.isEmpty() -> "A tu ritmo"
                        done == stats.size -> "¡Todo listo!"
                        else -> "$done de ${stats.size} ${if (stats.size == 1) "hábito" else "hábitos"}"
                    }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(personalizedDailyMessage(today, stats), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

enum class StatsTab(val label: String) { HABITS("Hábitos"), CALENDAR("Mes"), MOOD("Ánimo"), COMPARE("Comparar") }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverviewHeader(
    vm: HabitViewModel,
    today: Long,
    stats: Collection<HabitStats>,
    tab: StatsTab,
    selectTab: (StatsTab) -> Unit,
    longPeriod: Boolean,
    select: (Boolean) -> Unit,
    heroAvatar: String = "🧙",
    heroLevel: Int = 1,
    onOpenHero: (() -> Unit)? = null,
) {
    var legend by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Estadísticas",
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onOpenHero != null) {
                FilledTonalButton(
                    onClick = onOpenHero,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    Text("$heroAvatar Personaje · Nvl $heroLevel", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }
        }
        WeeklySummaryButton(vm, today, stats)
        SecondaryTabRow(
            selectedTabIndex = tab.ordinal,
            containerColor = Color.Transparent,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
        ) {
            StatsTab.entries.forEach { option ->
                Tab(
                    selected = tab == option,
                    onClick = { selectTab(option) },
                    text = {
                        Text(
                            option.label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                )
            }
        }
        if (tab == StatsTab.COMPARE || tab == StatsTab.CALENDAR) return@Column
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(!longPeriod, { select(false) }, label = { Text("7 días", maxLines = 1, softWrap = false) },
                modifier = Modifier.align(Alignment.CenterVertically))
            FilterChip(longPeriod, { select(true) }, label = { Text("30 días", maxLines = 1, softWrap = false) },
                modifier = Modifier.align(Alignment.CenterVertically))
            TextButton({ legend = !legend }, modifier = Modifier.align(Alignment.CenterVertically)) {
                Text(if (legend) "Ocultar leyenda" else "Leyenda", maxLines = 1, softWrap = false)
            }
        }
        if (tab == StatsTab.HABITS) {
            val days = stats.flatMap { it.counts.keys }.distinct().size
            Text("Histórico: $days ${if (days == 1) "día" else "días"} con registros",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (legend) StatsLegend(tab == StatsTab.MOOD)
    }
}

@Composable
private fun StatsLegend(moodOverview: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cómo leer tus estadísticas", style = MaterialTheme.typography.titleMedium)
            if (moodOverview) {
                Text("Ánimo: de 1 (muy mal) a 5 (muy bien). Cada punto es un día o la media de un mes. Los huecos indican que no hay datos. Las notas sin emoji no cuentan.")
                Text("La gráfica incluye hoy. La comparación con hábitos solo usa días terminados.")
                return@Column
            }
            Text("Se comparan días o semanas cerrados.")
            Text("Cumplimiento: objetivos alcanzados entre periodos evaluados. Pasar del 60 % al 70 % significa +10 puntos.")
            Text("Cada barra es un día. El más reciente está a la derecha. En «Construir», el tono claro indica progreso parcial y el intenso, objetivo alcanzado.")
            Text("En «Reducir», la línea marca el límite de cada fecha. Un punto indica cero confirmado. Sin registro no se calcula la media ni el cumplimiento de ese día.")
            Text("Ritmo y horarios: el aguante medio mide el tiempo entre tomas consecutivas. Alargar ese aguante o retrasar la 1.ª hora del día refleja avance al reducir.")
            ReductionLegend()
            Text("Semanal: se cuentan días distintos de lunes a domingo. Se compara la última semana completa o las últimas cuatro.")
            Text("Histórico: todo el seguimiento. La racha actual cuenta objetivos consecutivos; la mejor es tu récord.")
            Text(if (LocalAppearance.current.hearts) "❤️ Objetivo cumplido · 💔 Día cerrado sin alcanzar el objetivo." else "✓ Objetivo cumplido · El círculo señala hoy.")
            Text("Sin datos o con el día pendiente no se muestra un fallo. Un día sin registrar sí cuenta al evaluar un mínimo diario.")
        }
    }
}

@Composable
fun OverviewCard(stats: HabitStats, today: Long, longPeriod: Boolean, open: () -> Unit) {
    val habit = stats.progress.habit
    val weekly = habit.goalType == GoalType.WEEKLY
    val monthly = habit.goalType == GoalType.MONTHLY
    val (recent, previous) = stats.comparePeriods(today, longPeriod)
    val days = if (!longPeriod) 7 else if (weekly) 28 else 30
    val lastDay = if (weekly) com.diaadia.app.logic.monday(today) - 1 else today - 1
    Card(onClick = open, shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${habit.emoji}  ${habit.name}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    recent.percent?.let { "$it %" } ?: "—",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            val period = when {
                monthly -> "Meta mensual · ${stats.progress.value}/${habit.target} días este mes"
                weekly && longPeriod -> "Últimas 4 semanas completas"
                weekly -> "Semana pasada"
                else -> "Últimos $days días hasta ayer"
            }
            val result = if (monthly || recent.assessed == 0) period else "$period · ${recent.wins} de ${recent.assessed}"
            Text(result, style = MaterialTheme.typography.bodyMedium)
            val now = recent.percent
            val before = previous.percent
            val trend = when {
                now == null && weekly && stats.progress.value > 0 -> "La semana en curso aparecerá el lunes."
                now == null && today in stats.counts -> "El registro de hoy aparecerá mañana."
                now == null -> "Sin registros evaluables en este periodo"
                before == null -> "Sin datos del periodo anterior"
                now == before -> "Igual que antes · $before %"
                else -> "Antes: $before % · ${if (now > before) "+" else ""}${now - before} puntos"
            }
            Text(trend, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (habit.goalType == GoalType.MAXIMUM) ReductionTrend(stats, today, days)
            if (habit.trackingMode == TrackingMode.CARDIO) {
                val cardio = remember(stats, today, days) { stats.cardioSummary((today - days + 1)..today) }
                if (cardio.sessions > 0) {
                    val pacePart = cardio.averagePaceSecondsPerUnit?.let { " · ${formatPace(it, habit.unit)}" }.orEmpty()
                    Text(
                        "🏃 $days días: ${habit.formatQuantity(cardio.totalDistanceScaled)} (${cardio.sessions} ${if (cardio.sessions == 1) "salida" else "salidas"})$pacePart",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (habit.trackingMode == TrackingMode.STRENGTH) {
                val strength = remember(stats) { stats.strengthSummary() }
                if (strength.totalSessions > 0) {
                    Text(
                        "🏋️ ${strength.totalSessions} ${if (strength.totalSessions == 1) "sesión" else "sesiones"} · ${strength.totalVolumeKg} kg acumulados",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            val project = remember(stats, today) { stats.projectProgress(today) }
            if (project != null) {
                Text(
                    "📖 ${project.name}: ${habit.formatAmount(project.completed)}/${habit.formatQuantity(project.target)} (${project.percent}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val periodTiming = remember(stats, today, days) {
                stats.timingInRange((today - days + 1)..today)
            }
            if (periodTiming.events > 0) {
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "🕒 Ritmo ($days días · ${periodTiming.events} ${if (periodTiming.events == 1) "toma" else "tomas"})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val metrics = buildList {
                            periodTiming.averageGapMinutes?.let { add("Aguante medio: ${formatDurationMinutes(it)}") }
                            if (periodTiming.sameDayAverageGapMinutes != null &&
                                periodTiming.sameDayAverageGapMinutes != periodTiming.averageGapMinutes
                            ) {
                                add("Mismo día: ${formatDurationMinutes(periodTiming.sameDayAverageGapMinutes)}")
                            }
                            periodTiming.averageFirstMinuteOfDay?.let { add("1.ª hora: ${formatMinuteOfDay(it)}") }
                            periodTiming.peakBucket?.let { add("Pico: ${it.emoji} ${it.shortLabel} (${it.percent}%)") }
                        }
                        if (metrics.isNotEmpty()) {
                            Text(
                                metrics.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            SpendingSummary(stats, lastDay - days + 1..lastDay)
            BarChart(stats, lastDay, days, Color(habit.color), showLabels = days == 7)
            if (habit.goalType == GoalType.MAXIMUM) ReductionLegend()
            Text("Histórico: ${stats.percent?.let { "$it %" } ?: "sin datos"} · Ver calendario →",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
