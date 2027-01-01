package com.diaadia.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.paused
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.Periods
import com.diaadia.app.logic.cardioSummary
import com.diaadia.app.logic.comparePeriods
import com.diaadia.app.logic.dayMet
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
    Column {
        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant.copy(alpha = 0.50f))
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
}

@Composable
fun TodayHeader(
    today: Long,
    onAdd: () -> Unit,
    heroAvatar: String = "🧙",
    heroLevel: Int = 1,
    heroXpProgress: Float = 0f,
    onOpenHero: (() -> Unit)? = null,
    onBrowseTemplates: (() -> Unit)? = null,
) {
    val palette = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        color = palette.primaryContainer,
                        contentColor = palette.onPrimaryContainer,
                    ) {
                        Column(
                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "$heroAvatar Nvl $heroLevel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Box(
                                Modifier
                                    .width(48.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(palette.onPrimaryContainer.copy(alpha = 0.18f)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(heroXpProgress.coerceIn(0.06f, 1f))
                                        .clip(CircleShape)
                                        .background(palette.primary),
                                )
                            }
                        }
                    }
                }
            }
            val date = LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale("es")))
            Text(
                date.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onBrowseTemplates != null) {
            Surface(
                onClick = onBrowseTemplates,
                shape = CircleShape,
                color = palette.surfaceContainerHigh,
                contentColor = palette.primary,
                modifier = Modifier.size(38.dp).semantics { contentDescription = "Catálogo de plantillas" },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.List, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
        }
        Button(onClick = onAdd, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Nuevo hábito", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DailySummary(
    today: Long,
    stats: Collection<HabitStats>,
    bestActiveStreak: Int = 0,
    gardenGiftReady: Boolean = false,
    onOpenGarden: (() -> Unit)? = null,
) {
    val done = stats.count { it.progress.doneToday }
    val allDone = stats.isNotEmpty() && done == stats.size
    val ratio = if (stats.isEmpty()) 0f else done.toFloat() / stats.size
    val progress by animateFloatAsState(ratio, tween(450), label = "Progreso diario")
    val palette = LocalAppearance.current.palette
    val colors = MaterialTheme.colorScheme
    val isDark = palette.isDark(isSystemInDarkTheme())
    // In dark themes, use a calm elevated tinted hero card (never a glaring pastel block!); in light themes, rich primary hero!
    val heroBg = if (isDark) lerp(colors.surfaceContainerHigh, colors.primary, 0.16f) else palette.primary
    val onPrimary = if (isDark) colors.onSurface else palette.onPrimary
    val ringColor = if (isDark) colors.primary else onPrimary
    val heroBorder = if (isDark) BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)) else null
    val greeting = when (LocalTime.now().hour) {
        in 6..11 -> "Buenos días"
        in 12..19 -> "Buenas tardes"
        else -> "Buenas noches"
    }
    val celebrationPhase = if (allDone) {
        rememberInfiniteTransition(label = "PerfectDay").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "SparklePhase",
        ).value
    } else 0f

    Surface(shape = RoundedCornerShape(22.dp), color = heroBg, contentColor = onPrimary, border = heroBorder) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val base = Offset(size.width, size.height)
                for (angle in listOf(-22f, 18f, 60f)) {
                    rotate(angle, base) {
                        drawOval(onPrimary.copy(alpha = 0.06f), base - Offset(94.dp.toPx(), 22.dp.toPx()),
                            Size(98.dp.toPx(), 44.dp.toPx()))
                    }
                }
                // Living subtle floating petals & twinkling sparkles on 100% Perfect Day!
                if (allDone) {
                    val w = size.width
                    val h = size.height
                    for (i in 0 until 7) {
                        val t = (celebrationPhase + i * 0.143f) % 1f
                        val px = w * (0.15f + ((i * 17) % 78) / 100f) + sin(t * 2.0 * PI + i).toFloat() * 10.dp.toPx()
                        val py = h * (1.05f - t * 1.15f)
                        val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f) * 0.34f
                        if (i % 2 == 0) {
                            rotate(t * 180f + i * 40f, Offset(px, py)) {
                                drawOval(
                                    onPrimary.copy(alpha = alpha),
                                    Offset(px - 4.dp.toPx(), py - 2.dp.toPx()),
                                    Size(8.dp.toPx(), 4.dp.toPx()),
                                )
                            }
                        } else {
                            drawCircle(onPrimary.copy(alpha = alpha * 1.1f), 2.2.dp.toPx(), Offset(px, py))
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (stats.isNotEmpty()) Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(52.dp),
                        color = ringColor,
                        trackColor = onPrimary.copy(alpha = 0.18f),
                        strokeWidth = 5.5.dp,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        "${(ratio * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = onPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            greeting,
                            color = onPrimary.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                        if (bestActiveStreak >= 2) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = onPrimary.copy(alpha = 0.16f),
                                contentColor = onPrimary,
                            ) {
                                Text(
                                    "🔥 $bestActiveStreak d",
                                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        if (onOpenGarden != null && (gardenGiftReady || allDone)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = onPrimary.copy(alpha = 0.20f),
                                contentColor = onPrimary,
                                modifier = Modifier.clickable(onClick = onOpenGarden),
                            ) {
                                Text(
                                    if (gardenGiftReady) "✨ Regalo en jardín" else "🌿 Jardín en armonía",
                                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Text(
                        when {
                            stats.isEmpty() -> "A tu ritmo"
                            allDone -> "¡Todo listo!"
                            else -> "$done de ${stats.size} ${if (stats.size == 1) "hábito" else "hábitos"}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onPrimary,
                    )
                    Text(
                        personalizedDailyMessage(today, stats),
                        style = MaterialTheme.typography.bodySmall,
                        color = onPrimary.copy(alpha = 0.90f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

enum class StatsTab(val label: String) { HABITS("Hábitos"), CALENDAR("Mes"), MOOD("Ánimo"), COMPARE("Comparar") }

enum class StatsPeriod(val days: Int, val label: String) {
    DAYS_7(7, "7 días"),
    DAYS_30(30, "30 días"),
    DAYS_90(90, "90 días"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverviewHeader(
    vm: HabitViewModel,
    today: Long,
    stats: Collection<HabitStats>,
    tab: StatsTab,
    selectTab: (StatsTab) -> Unit,
    period: StatsPeriod,
    selectPeriod: (StatsPeriod) -> Unit,
    heroAvatar: String = "🧙",
    heroLevel: Int = 1,
    onOpenHero: (() -> Unit)? = null,
    onOpenFinance: (() -> Unit)? = null,
    onExportPdf: (() -> Unit)? = null,
) {
    var legend by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Estadísticas",
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onExportPdf != null) {
                FilledTonalButton(
                    onClick = onExportPdf,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    Text("PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
            if (onOpenHero != null) {
                FilledTonalButton(
                    onClick = onOpenHero,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    Text("$heroAvatar Nvl $heroLevel", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }
        }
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
        if (tab == StatsTab.HABITS) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    WeeklySummaryButton(vm, today, stats)
                }
                if (onOpenFinance != null) {
                    FilledTonalButton(
                        onClick = onOpenFinance,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text("💶 Finanzas", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        if (tab == StatsTab.COMPARE || tab == StatsTab.CALENDAR) return@Column
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatsPeriod.entries.forEach { option ->
                FilterChip(
                    selected = period == option,
                    onClick = { selectPeriod(option) },
                    label = { Text(option.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            TextButton({ legend = !legend }, modifier = Modifier.align(Alignment.CenterVertically)) {
                Text(if (legend) "Ocultar leyenda" else "Leyenda", maxLines = 1, softWrap = false)
            }
        }
        if (legend) StatsLegend(tab == StatsTab.MOOD)
    }
}

@Composable
fun ExecutiveStatsCard(
    stats: Collection<HabitStats>,
    today: Long,
    period: StatsPeriod,
) {
    if (stats.isEmpty()) return
    val palette = MaterialTheme.colorScheme
    val startDay = today - period.days + 1L

    val summary = remember(stats, today, period) {
        var totalWins = 0
        var totalAssessed = 0
        var perfectDays = 0
        var closedDaysWithData = 0
        var bestCurrentStreak = 0
        var bestEverStreak = 0
        val dowWins = IntArray(7)
        val dowTotal = IntArray(7)

        stats.forEach { st ->
            bestCurrentStreak = maxOf(bestCurrentStreak, st.currentStreak)
            bestEverStreak = maxOf(bestEverStreak, st.bestStreak)
        }
        for (d in startDay..today) {
            var dayScheduled = 0
            var dayWins = 0
            val dowIdx = LocalDate.ofEpochDay(d).dayOfWeek.value - 1
            stats.forEach { st ->
                val h = st.progress.habit
                val earliest = listOfNotNull(st.counts.keys.minOrNull(), st.compensatedDays.keys.minOrNull()).minOrNull()
                val firstDay = minOf(h.createdAt, earliest ?: h.createdAt)
                if (d >= firstDay && !h.isPausedOn(d) && h.isScheduledOn(d) && !st.vacations.paused(d)) {
                    dayScheduled++
                    val count = st.counts[d]
                    val met = d in st.skippedDays || d in st.frozenDays || d in st.compensatedDays || h.dayMet(d, count)
                    // Include today only when already met or logged so open days don't artificially drag down compliance
                    if (d < today || met || count != null) {
                        totalAssessed++
                        if (met) {
                            dayWins++
                            totalWins++
                        }
                    }
                    if (d < today) {
                        dowTotal[dowIdx]++
                        if (met) dowWins[dowIdx]++
                    }
                }
            }
            if (d < today && dayScheduled > 0) closedDaysWithData++
            if (dayScheduled > 0 && dayWins == dayScheduled) perfectDays++
        }
        val pct = if (totalAssessed == 0) 0 else ((totalWins * 100f) / totalAssessed).roundToInt()
        val dowRates = (0..6).map { i -> if (dowTotal[i] == 0) null else (dowWins[i].toFloat() / dowTotal[i]) }
        val enoughForWeekdayInsight = closedDaysWithData >= 3 && dowRates.count { it != null } >= 2
        val bestDow = if (enoughForWeekdayInsight) dowRates.withIndex().filter { it.value != null }.maxByOrNull { it.value!! } else null
        val worstDow = if (enoughForWeekdayInsight) dowRates.withIndex().filter { it.value != null }.minByOrNull { it.value!! } else null
        val todayDone = stats.count { it.progress.doneToday }
        val activeHistoryDays = stats.flatMap { it.counts.keys + it.compensatedDays.keys }.distinct().size
        object {
            val compliancePct = pct
            val wins = totalWins
            val perfect = perfectDays
            val topStreak = maxOf(bestCurrentStreak, bestEverStreak)
            val rates = dowRates
            val bestDayIdx = bestDow?.index
            val bestDayPct = bestDow?.value?.let { (it * 100f).roundToInt() }
            val worstDayIdx = worstDow?.index
            val worstDayPct = worstDow?.value?.let { (it * 100f).roundToInt() }
            val doneTodayCount = todayDone
            val historyDays = activeHistoryDays
            val hasWeekdayInsight = enoughForWeekdayInsight
        }
    }

    val dowShort = listOf("L", "M", "X", "J", "V", "S", "D")
    val dowFull = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábados", "domingos")
    val animProgress by animateFloatAsState(summary.compliancePct / 100f, tween(450), label = "ExecPct")

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { animProgress },
                        modifier = Modifier.size(62.dp),
                        color = palette.primary,
                        trackColor = palette.surfaceContainerHighest,
                        strokeWidth = 6.dp,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        "${summary.compliancePct}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Resumen global · ${period.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Hoy: ${summary.doneTodayCount}/${stats.size} cumplidos · ${summary.historyDays} ${if (summary.historyDays == 1) "día registrado" else "días registrados"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
            // 3 crisp KPI tiles
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("🔥", "${summary.topStreak}d", "Mejor racha"),
                    Triple("⭐", "${summary.perfect}", "Días perfectos"),
                    Triple("✓", "${summary.wins}", "Cumplidos"),
                ).forEach { (emoji, value, label) ->
                    Surface(
                        Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text("$emoji $value", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
            // Weekday consistency mini bar chart (L..D)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Rendimiento por día de la semana",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    Modifier.fillMaxWidth().height(54.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    summary.rates.forEachIndexed { idx, rate ->
                        val isBest = idx == summary.bestDayIdx && (summary.bestDayPct ?: 0) > 0
                        val barFrac = (rate ?: 0f).coerceIn(0.08f, 1f)
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.65f)
                                    .weight(1f),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(if (rate == null) 0.10f else barFrac)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(
                                            when {
                                                rate == null -> palette.surfaceContainerHighest
                                                isBest -> palette.primary
                                                else -> palette.primary.copy(alpha = 0.45f)
                                            },
                                        ),
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                dowShort[idx],
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isBest) FontWeight.Bold else FontWeight.Normal,
                                color = if (isBest) palette.primary else palette.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (summary.bestDayIdx != null && (summary.bestDayPct ?: 0) > 0) {
                    val bestName = dowFull[summary.bestDayIdx]
                    val worstPart = if (summary.worstDayIdx != null && summary.worstDayIdx != summary.bestDayIdx &&
                        (summary.bestDayPct ?: 0) - (summary.worstDayPct ?: 0) >= 15
                    ) " · Los ${dowFull[summary.worstDayIdx]} cuestan más (${summary.worstDayPct}%)" else ""
                    Text(
                        "🌟 Los $bestName son tu mejor día (${summary.bestDayPct}%)$worstPart",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primary,
                    )
                }
            }
        }
    }
}

@Composable
fun ConsistencyHeatmapCard(
    stats: Collection<HabitStats>,
    today: Long,
) {
    if (stats.isEmpty()) return
    val palette = MaterialTheme.colorScheme
    val weeks = 12
    val thisMonday = com.diaadia.app.logic.monday(today)
    val startMonday = thisMonday - (weeks - 1) * 7L

    val grid = remember(stats, today) {
        var activeDays = 0
        val ratios = Array(weeks) { w ->
            FloatArray(7) { d ->
                val day = startMonday + w * 7L + d
                if (day > today) -1f
                else {
                    var active = 0
                    var wins = 0
                    stats.forEach { st ->
                        val h = st.progress.habit
                        val firstDay = minOf(h.createdAt, st.counts.keys.minOrNull() ?: h.createdAt)
                        if (day >= firstDay && !h.isPausedOn(day) && h.isScheduledOn(day) && !st.vacations.paused(day)) {
                            active++
                            if (day in st.skippedDays || day in st.frozenDays || day in st.compensatedDays || h.dayMet(day, st.counts[day])) {
                                wins++
                            }
                        }
                    }
                    if (wins > 0) activeDays++
                    if (active == 0) 0f else wins.toFloat() / active
                }
            }
        }
        ratios to activeDays
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Mapa de consistencia · 12 semanas",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (grid.second == 1) "1 día activo" else "${grid.second} días activos",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            val dowLabels = listOf("L", "M", "X", "J", "V", "S", "D")
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (row in 0..6) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            dowLabels[row],
                            Modifier.width(12.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceVariant,
                        )
                        for (col in 0 until weeks) {
                            val r = grid.first[col][row]
                            val cellColor = when {
                                r < 0f -> Color.Transparent
                                r == 0f -> palette.surfaceContainerHighest.copy(alpha = 0.7f)
                                r < 0.45f -> palette.primary.copy(alpha = 0.28f)
                                r < 0.85f -> palette.primary.copy(alpha = 0.62f)
                                else -> palette.primary
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(3.5.dp))
                                    .background(cellColor),
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Menos  ", style = MaterialTheme.typography.labelSmall, color = palette.onSurfaceVariant)
                listOf(
                    palette.surfaceContainerHighest.copy(alpha = 0.7f),
                    palette.primary.copy(alpha = 0.28f),
                    palette.primary.copy(alpha = 0.62f),
                    palette.primary,
                ).forEach { c ->
                    Box(Modifier.padding(horizontal = 1.5.dp).size(10.dp).clip(RoundedCornerShape(2.5.dp)).background(c))
                }
                Text("  Más", style = MaterialTheme.typography.labelSmall, color = palette.onSurfaceVariant)
            }
        }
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
fun OverviewCard(stats: HabitStats, today: Long, period: StatsPeriod, open: () -> Unit) {
    val habit = stats.progress.habit
    val weekly = habit.goalType == GoalType.WEEKLY
    val monthly = habit.goalType == GoalType.MONTHLY
    val longPeriod = period != StatsPeriod.DAYS_7
    val (recent, previous) = remember(stats, today, period) {
        if (period == StatsPeriod.DAYS_90) {
            stats.comparePeriods(Periods(previous = (today - 180)..(today - 91), recent = (today - 90)..(today - 1)))
        } else {
            stats.comparePeriods(today, longPeriod)
        }
    }
    val days = when {
        period == StatsPeriod.DAYS_90 -> 90
        period == StatsPeriod.DAYS_30 -> if (weekly) 28 else 30
        else -> 7
    }
    val lastDay = if (weekly) com.diaadia.app.logic.monday(today) - 1 else today - 1
    Card(onClick = open, shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${habit.emoji}  ${habit.name}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (stats.progress.doneToday) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            "Hoy ✓",
                            Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    recent.percent?.let { "$it %" } ?: "—",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (stats.currentStreak > 0 || stats.bestStreak > 0) {
                Text(
                    "🔥 Racha actual: ${stats.currentStreak} · Récord: ${stats.bestStreak}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val periodLabel = when {
                monthly -> "Meta mensual · ${stats.progress.value}/${habit.target} días este mes"
                weekly && period == StatsPeriod.DAYS_90 -> "Últimos 90 días"
                weekly && longPeriod -> "Últimas 4 semanas completas"
                weekly -> "Semana pasada"
                else -> "Últimos $days días hasta ayer"
            }
            val result = if (monthly || recent.assessed == 0) periodLabel else "$periodLabel · ${recent.wins} de ${recent.assessed}"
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
            BarChart(stats, lastDay, minOf(days, 30), Color(habit.color), showLabels = days == 7)
            if (habit.goalType == GoalType.MAXIMUM) ReductionLegend()
            Text("Histórico: ${stats.percent?.let { "$it %" } ?: "sin datos"} · Ver calendario →",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
