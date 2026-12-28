package com.diaadia.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.diaadia.app.MainActivity
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.HabitRepository
import com.diaadia.app.data.paused
import com.diaadia.app.logic.DayMark
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.Progress
import com.diaadia.app.logic.Reminder
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.countsFor
import com.diaadia.app.logic.dayMark
import com.diaadia.app.logic.formatDurationMinutes
import com.diaadia.app.logic.inGroup
import com.diaadia.app.logic.progress
import com.diaadia.app.logic.quoteFor
import com.diaadia.app.logic.timingSummary
import com.diaadia.app.ui.appearance
import com.diaadia.app.ui.observeAppearance
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

private val HabitIdKey = ActionParameters.Key<Long>("habitId")
private val DeltaKey = ActionParameters.Key<Int>("delta")

class HabitWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Adopt pending config crafted in the in-app Widget Studio if this widget was just pinned
        val existingPrefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        if (existingPrefs[modularKey] == null && existingPrefs[metricKey] == null && existingPrefs[themeKey] == null) {
            PendingWidgetConfigStore.consumeIfFresh(context)?.let { pending ->
                updateAppWidgetState(context, id) { pending.writeTo(it) }
            }
        }

        val repo = HabitRepository.get(context)
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val settings = Intent(context, WidgetSettingsActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .setData(Uri.parse("diaadia://widget/$widgetId"))
        val initialHabits = repo.habits()
        val initialEntries = repo.observeEntries().first()
        val initialVacations = repo.vacations()

        provideContent {
            val today = LocalDate.now().toEpochDay()
            val nowTime = LocalTime.now()
            val nowMinutes = nowTime.hour * 60 + nowTime.minute
            val habits by remember { repo.observeHabits() }.collectAsState(initialHabits)
            val entries by remember { repo.observeEntries() }.collectAsState(initialEntries)
            val vacations by remember { repo.observeVacations() }.collectAsState(initialVacations)
            val appearance by remember { context.observeAppearance() }.collectAsState(remember { context.appearance() })
            val prefs = currentState<Preferences>()
            val config = remember(prefs) { WidgetConfig.fromPreferences(prefs) }
            val size = LocalSize.current
            val colors = WidgetColors(config.theme, config.style, appearance.palette, config.opacityPercent)

            GlanceTheme {
                if (config.modular) {
                    ModularWidget(
                        context = context,
                        config = config,
                        habits = habits,
                        entries = entries,
                        vacations = vacations,
                        today = today,
                        nowMinutes = nowMinutes,
                        hearts = appearance.hearts,
                        colors = colors,
                        settings = settings,
                    )
                } else {
                    LegacyHabitWidget(
                        prefs = prefs,
                        habits = habits,
                        entries = entries,
                        vacations = vacations,
                        today = today,
                        hearts = appearance.hearts,
                        colors = colors,
                        settings = settings,
                        size = size,
                    )
                }
            }
        }
    }
}

private fun routeIntent(context: Context, route: String): Intent =
    Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_OPEN_ROUTE, route)
        .setData(Uri.parse("diaadia://route/$route"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

@androidx.compose.runtime.Composable
private fun ModularWidget(
    context: Context,
    config: WidgetConfig,
    habits: List<com.diaadia.app.data.Habit>,
    entries: List<com.diaadia.app.data.Entry>,
    vacations: List<com.diaadia.app.data.Vacation>,
    today: Long,
    nowMinutes: Int,
    hearts: Boolean,
    colors: WidgetColors,
    settings: Intent,
) {
    val size = LocalSize.current
    val tiny = size.width < 130.dp || size.height < 96.dp
    val compactW = size.width < 220.dp
    val outerPad = when {
        tiny -> 4.dp
        config.density == WidgetDensity.COMPACT -> 8.dp
        config.density == WidgetDensity.COMFY -> 14.dp
        else -> 11.dp
    }
    val blockGap = when (config.density) {
        WidgetDensity.COMPACT -> 4.dp
        WidgetDensity.NORMAL -> 6.dp
        WidgetDensity.COMFY -> 9.dp
    }
    val ink = ColorProvider(colors.ink)
    val paused = vacations.paused(today)

    val allStats = remember(habits, entries, today, vacations) {
        val grouped = entries.groupBy { it.habitId }
        habits.map { h -> computeStats(h, grouped[h.id].orEmpty(), today, vacations) }
    }
    val statsById = remember(allStats) { allStats.associateBy { it.progress.habit.id } }

    val filteredHabits = habits.inGroup(config.group).filter { h ->
        (config.selectedIds == null || h.id.toString() in config.selectedIds) &&
            h.isScheduledOn(today) && !h.isPausedOn(today)
    }
    val todayRows = filteredHabits.mapNotNull { statsById[it.id]?.progress }
    val displayRows = if (config.onlyPending) todayRows.filter { !it.doneToday } else todayRows

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .cornerRadius(config.corner.dp.dp)
            .background(colors.background)
            .padding(outerPad),
    ) {
        if (paused) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "🏖️ En pausa · Vacaciones",
                    modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>()),
                    style = TextStyle(color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                )
                EditPill(colors, settings, compact = true)
            }
            return@Column
        }

        val hasHeader = WidgetBlock.HEADER in config.blocks
        if (!hasHeader && !tiny) {
            Row(GlanceModifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    config.customTitle.ifBlank { config.group?.ifEmpty { "Sin grupo" } ?: "Día a Día" },
                    modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>()),
                    maxLines = 1,
                    style = TextStyle(color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                )
                EditPill(colors, settings, compact = true)
            }
        }

        config.blocks.forEachIndexed { index, block ->
            if (index > 0) Spacer(GlanceModifier.height(blockGap))
            when (block) {
                WidgetBlock.HEADER -> ModularHeaderBlock(
                    title = config.customTitle.ifBlank { config.group?.ifEmpty { "Sin grupo" } ?: "Hoy" },
                    rows = todayRows,
                    colors = colors,
                    settings = settings,
                    compact = compactW || config.density == WidgetDensity.COMPACT,
                )

                WidgetBlock.KPI -> ModularKpiBlock(
                    kpis = config.kpis.take(3),
                    stats = allStats,
                    today = today,
                    nowMinutes = nowMinutes,
                    colors = colors,
                    compact = compactW || config.density == WidgetDensity.COMPACT,
                )

                WidgetBlock.WEEK -> ModularWeekBlock(
                    stats = allStats,
                    weekHabitId = config.weekHabitId,
                    today = today,
                    hearts = hearts,
                    colors = colors,
                    compact = compactW,
                )

                WidgetBlock.GARDEN -> ModularGardenBlock(
                    context = context,
                    stats = allStats,
                    today = today,
                    colors = colors,
                    compact = compactW,
                )

                WidgetBlock.HABITS -> {
                    val rowMod = GlanceModifier.defaultWeight().fillMaxWidth()
                    if (habits.isEmpty()) {
                        Box(rowMod.clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.Center) {
                            Text("Crea tu primer hábito", style = TextStyle(color = ink, fontSize = 13.sp))
                        }
                    } else if (todayRows.isEmpty()) {
                        Box(rowMod.clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.Center) {
                            Text("Hoy descansas ✨", style = TextStyle(color = ink, fontSize = 13.sp))
                        }
                    } else if (displayRows.isEmpty() && config.onlyPending) {
                        Box(rowMod.clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.Center) {
                            Text("✨ Todo completado hoy", style = TextStyle(color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                        }
                    } else {
                        LazyColumn(modifier = rowMod) {
                            items(displayRows, itemId = { it.habit.id }) { p ->
                                if (tiny) {
                                    QuickAdd(p, ink, hearts)
                                } else {
                                    val elapsedLabel = if (config.showElapsed && p.habit.tracksEventTimes) {
                                        statsById[p.habit.id]
                                            ?.timingSummary(today, nowMinutes)
                                            ?.minutesSinceLast
                                            ?.let { "🕒 ${formatDurationMinutes(it)}" }
                                    } else null
                                    ModularHabitRow(
                                        p = p,
                                        colors = colors,
                                        density = config.density,
                                        compactW = compactW,
                                        hearts = hearts,
                                        showProgressBar = config.showProgressBar,
                                        elapsedLabel = elapsedLabel,
                                    )
                                }
                            }
                        }
                    }
                }

                WidgetBlock.ACTIONS -> ModularActionsBlock(
                    context = context,
                    actions = config.actions.take(4),
                    colors = colors,
                    compact = compactW,
                )

                WidgetBlock.QUOTE -> Text(
                    quoteFor(today),
                    modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    maxLines = 2,
                    style = TextStyle(color = ink, fontSize = 11.sp),
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun EditPill(colors: WidgetColors, settings: Intent, compact: Boolean) {
    Text(
        if (compact) "⚙" else "Editar",
        modifier = GlanceModifier
            .cornerRadius(14.dp)
            .background(colors.chipBg)
            .clickable(actionStartActivity(settings))
            .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 4.dp else 6.dp),
        style = TextStyle(color = ColorProvider(colors.chipInk), fontSize = 11.sp, fontWeight = FontWeight.Bold),
    )
}

@androidx.compose.runtime.Composable
private fun ModularHeaderBlock(
    title: String,
    rows: List<Progress>,
    colors: WidgetColors,
    settings: Intent,
    compact: Boolean,
) {
    val ink = ColorProvider(colors.ink)
    val done = rows.count { it.doneToday }
    val total = rows.size
    val fraction = if (total == 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)

    Row(
        GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!compact && total > 0) {
            val ringBitmap = remember(fraction, colors.accent) {
                val bitmap = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 15f
                    strokeCap = Paint.Cap.ROUND
                    color = colors.accent.copy(alpha = .22f).toArgb()
                }
                Canvas(bitmap).apply {
                    drawCircle(80f, 80f, 68f, paint)
                    paint.color = colors.accent.toArgb()
                    drawArc(12f, 12f, 148f, 148f, -90f, 360f * fraction, false, paint)
                }
                bitmap
            }
            Box(GlanceModifier.size(42.dp), contentAlignment = Alignment.Center) {
                Image(ImageProvider(ringBitmap), null, modifier = GlanceModifier.fillMaxSize())
                Text(
                    "${(fraction * 100).roundToInt()}%",
                    style = TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                )
            }
            Spacer(GlanceModifier.width(8.dp))
        }
        Column(GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>())) {
            Text(
                title,
                maxLines = 1,
                style = TextStyle(color = ink, fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.Bold),
            )
            val subtitle = when {
                total == 0 -> "Sin hábitos hoy"
                done == total -> "Todo al día ✨"
                else -> "$done de $total completados"
            }
            Text(subtitle, maxLines = 1, style = TextStyle(color = ink, fontSize = 11.sp))
        }
        EditPill(colors, settings, compact = compact)
    }
}

@androidx.compose.runtime.Composable
private fun ModularKpiBlock(
    kpis: List<WidgetKpi>,
    stats: List<HabitStats>,
    today: Long,
    nowMinutes: Int,
    colors: WidgetColors,
    compact: Boolean,
) {
    if (kpis.isEmpty()) return
    Row(GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>())) {
        kpis.forEachIndexed { i, kpi ->
            if (i > 0) Spacer(GlanceModifier.width(5.dp))
            val computed = computeWidgetKpi(kpi, stats, today, nowMinutes)
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .cornerRadius(12.dp)
                    .background(colors.chipBg)
                    .padding(horizontal = 6.dp, vertical = if (compact) 5.dp else 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "${computed.emoji} ${computed.value}",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.chipInk),
                        fontSize = if (compact) 12.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    computed.label,
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(colors.chipInk), fontSize = 10.sp),
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun ModularWeekBlock(
    stats: List<HabitStats>,
    weekHabitId: Long,
    today: Long,
    hearts: Boolean,
    colors: WidgetColors,
    compact: Boolean,
) {
    val cells = computeWidgetWeekCells(stats, weekHabitId, today, hearts)
    val specificHabit = stats.firstOrNull { it.progress.habit.id == weekHabitId }?.progress?.habit
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(12.dp)
            .background(colors.chipBg)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 8.dp, vertical = if (compact) 5.dp else 7.dp),
    ) {
        if (specificHabit != null) {
            Text(
                "${specificHabit.emoji} ${specificHabit.name} · 7 días",
                maxLines = 1,
                style = TextStyle(color = ColorProvider(colors.chipInk), fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(GlanceModifier.height(2.dp))
        }
        Row(GlanceModifier.fillMaxWidth()) {
            cells.forEach { cell ->
                Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        cell.letter,
                        style = TextStyle(
                            color = ColorProvider(colors.chipInk),
                            fontSize = 10.sp,
                            fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Normal,
                        ),
                    )
                    Text(
                        cell.symbol,
                        style = TextStyle(
                            color = ColorProvider(if (cell.done) colors.accent else colors.chipInk),
                            fontSize = if (compact) 12.sp else 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun ModularGardenBlock(
    context: Context,
    stats: List<HabitStats>,
    today: Long,
    colors: WidgetColors,
    compact: Boolean,
) {
    val active = stats.filter {
        val h = it.progress.habit
        h.isScheduledOn(today) && !h.isPausedOn(today)
    }
    val watered = active.count { it.progress.doneToday }
    val harmony = active.isNotEmpty() && watered == active.size
    val label = when {
        active.isEmpty() -> "🌿 Tu jardín espera tu primer hábito"
        harmony -> "✨ Jardín en armonía ($watered/${active.size})"
        else -> "🌿 Jardín · $watered de ${active.size} regadas hoy"
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(12.dp)
            .background(colors.chipBg)
            .clickable(actionStartActivity(routeIntent(context, "garden")))
            .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            modifier = GlanceModifier.defaultWeight(),
            maxLines = 1,
            style = TextStyle(color = ColorProvider(colors.chipInk), fontSize = 12.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            "Abrir ›",
            style = TextStyle(color = ColorProvider(colors.accent), fontSize = 11.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@androidx.compose.runtime.Composable
private fun ModularActionsBlock(
    context: Context,
    actions: List<WidgetQuickAction>,
    colors: WidgetColors,
    compact: Boolean,
) {
    if (actions.isEmpty()) return
    Row(GlanceModifier.fillMaxWidth()) {
        actions.forEachIndexed { idx, act ->
            if (idx > 0) Spacer(GlanceModifier.width(5.dp))
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .cornerRadius(12.dp)
                    .background(colors.chipBg)
                    .clickable(actionStartActivity(routeIntent(context, act.route)))
                    .padding(horizontal = 4.dp, vertical = if (compact) 6.dp else 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (compact && actions.size >= 4) act.emoji else "${act.emoji} ${act.label}",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.chipInk),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun ModularHabitRow(
    p: Progress,
    colors: WidgetColors,
    density: WidgetDensity,
    compactW: Boolean,
    hearts: Boolean,
    showProgressBar: Boolean,
    elapsedLabel: String?,
) {
    val habit = p.habit
    val ink = ColorProvider(colors.cardInk)
    val accent = ColorProvider(colors.button)
    val limit = habit.goalType == GoalType.MAXIMUM
    val comfy = density == WidgetDensity.COMFY && !compactW
    val compact = density == WidgetDensity.COMPACT || compactW

    Box(GlanceModifier.fillMaxWidth().padding(vertical = if (comfy) 4.dp else 2.dp)) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(if (comfy) 18.dp else 14.dp)
                .background(colors.card)
                .padding(horizontal = if (comfy) 11.dp else 7.dp, vertical = if (comfy) 9.dp else if (compact) 5.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val mark = when {
                p.frozen -> "🛡 "
                p.skipped -> "⏭ "
                p.exceeded -> "! "
                p.doneToday -> "${DayMark.MET.symbol(hearts)} "
                else -> ""
            }
            Column(
                GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(end = 6.dp),
            ) {
                Text(
                    "${habit.emoji} ${habit.name}",
                    maxLines = 1,
                    style = TextStyle(
                        color = ink,
                        fontSize = if (comfy) 15.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                val prefix = if (limit && !compact && !p.exceeded) "Máx. " else ""
                val unit = if (compact || habit.unit.isBlank()) "" else " ${habit.unit}"
                val tail = if (elapsedLabel != null) " · $elapsedLabel" else ""
                Text(
                    "$mark$prefix${p.counter()}$unit$tail",
                    maxLines = 1,
                    style = TextStyle(
                        color = if (p.exceeded) ColorProvider(colors.warning) else ink,
                        fontSize = 11.sp,
                    ),
                )
                if (showProgressBar && !limit) {
                    Spacer(GlanceModifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = (p.value.toFloat() / p.target).coerceIn(0f, 1f),
                        modifier = GlanceModifier.fillMaxWidth().height(5.dp),
                        color = accent,
                        backgroundColor = ColorProvider(colors.secondary),
                    )
                }
            }
            val left = if (p.canConfirm) "0" else if (p.todayCount == 0) "↶" else "−"
            val step = habit.effectiveStep
            RoundButton(left, colors.secondary, colors.cardInk, habit.id, if (p.canConfirm) 0 else -step, compact)
            Spacer(GlanceModifier.width(if (comfy) 6.dp else 4.dp))
            RoundButton("+", colors.button, colors.buttonInk, habit.id, step, compact)
        }
    }
}

@androidx.compose.runtime.Composable
private fun LegacyHabitWidget(
    prefs: Preferences,
    habits: List<com.diaadia.app.data.Habit>,
    entries: List<com.diaadia.app.data.Entry>,
    vacations: List<com.diaadia.app.data.Vacation>,
    today: Long,
    hearts: Boolean,
    colors: WidgetColors,
    settings: Intent,
    size: androidx.compose.ui.unit.DpSize,
) {
    val metric = Metric.entries.firstOrNull { it.name == prefs[metricKey] } ?: Metric.COUNTER
    val selected = prefs[selectedKey]
    val group = prefs[groupKey].takeIf { metric == Metric.COUNTER }
    val chosen = habits.inGroup(group).filter { metric.supports(it.goalType) && (selected == null || it.id.toString() in selected) }
    val visible = if (metric == Metric.COUNTER) chosen.filter { it.isScheduledOn(today) && !it.isPausedOn(today) } else chosen
    val tiny = size.width < 126.dp
    val short = size.height < 100.dp
    val expanded = size.width >= 156.dp && size.height >= 220.dp
    val ink = ColorProvider(colors.ink)
    val counter = metric == Metric.COUNTER
    val showSummary = counter && expanded && visible.isNotEmpty() && !vacations.paused(today)

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .cornerRadius(22.dp).background(colors.background)
            .padding(if (tiny || short) 3.dp else 10.dp),
    ) {
        if (!short && !tiny && !showSummary) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (counter) group?.ifEmpty { "Sin grupo" } ?: "Hoy" else metric.label,
                    modifier = GlanceModifier.defaultWeight().padding(5.dp).clickable(actionStartActivity<MainActivity>()),
                    maxLines = 2,
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ink),
                )
                Text(
                    "Editar",
                    modifier = GlanceModifier.clickable(actionStartActivity(settings)).padding(6.dp),
                    style = TextStyle(fontSize = 13.sp, color = ink),
                )
            }
        }
        if (vacations.paused(today)) {
            Text(
                "En pausa · Vacaciones",
                modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
                style = TextStyle(color = ink),
            )
        } else if (visible.isEmpty() && chosen.isNotEmpty()) {
            Text("Hoy descansas", modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()), style = TextStyle(color = ink))
        } else if (visible.isEmpty()) {
            Text(
                if (habits.isEmpty()) "Crear hábito" else "Elegir hábitos",
                modifier = GlanceModifier.clickable(if (habits.isEmpty()) actionStartActivity<MainActivity>() else actionStartActivity(settings)),
                style = TextStyle(color = ink),
            )
        } else if (!counter) {
            val stats = remember(visible.first(), entries, today, vacations) { computeStats(visible.first(), entries, today, vacations) }
            StatWidget(metric, stats, hearts, colors, tiny || short, expanded)
        } else {
            val groups = remember(entries, vacations) { entries.filterNot { vacations.paused(it.day) }.groupBy { it.habitId } }
            val rows = visible.map { habit ->
                val habitEntries = groups[habit.id].orEmpty()
                val skipped = habitEntries.filter { it.skipped }.mapTo(HashSet()) { it.day }
                val frozen = habitEntries.filter { it.frozen }.mapTo(HashSet()) { it.day }
                habit.progress(habitEntries.countsFor(habit, today), today, skipped, frozen)
            }
            val roomy = size.width >= 275.dp && size.height >= 295.dp
            if (showSummary) WidgetSummary(rows, colors, group, settings, roomy)
            LazyColumn(modifier = GlanceModifier.defaultWeight()) {
                items(rows, itemId = { it.habit.id }) { progress ->
                    if (tiny) QuickAdd(progress, ink, hearts)
                    else HabitRow(progress, colors, size.width < 218.dp, roomy, hearts)
                }
            }
            if (roomy && size.height >= 365.dp) {
                Text(
                    quoteFor(today),
                    modifier = GlanceModifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    maxLines = 2,
                    style = TextStyle(color = ink, fontSize = 13.sp),
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun StatWidget(metric: Metric, stats: HabitStats, hearts: Boolean, colors: WidgetColors, compact: Boolean, expanded: Boolean) {
    val habit = stats.progress.habit
    val ink = ColorProvider(colors.ink)
    val week = metric == Metric.WEEK
    val showWeek = week && LocalSize.current.width >= 150.dp && LocalSize.current.height >= 115.dp
    val value = if (showWeek) "" else metric.value(stats, hearts)
    val fontSize = when {
        week && LocalSize.current.width < 170.dp -> 11.sp
        week && LocalSize.current.width < 250.dp -> 15.sp
        week -> 22.sp
        compact -> 16.sp
        expanded && value.length <= 5 -> 40.sp
        else -> 22.sp
    }
    Column(
        GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (compact) "${habit.emoji} ${metric.label}" else "${habit.emoji} ${habit.name}",
            maxLines = 1,
            style = TextStyle(color = ink, fontSize = if (compact) 11.sp else 15.sp),
        )
        if (showWeek) {
            Row(GlanceModifier.fillMaxWidth().padding(vertical = if (expanded) 16.dp else 2.dp)) {
                for (offset in 6 downTo 0) {
                    val day = stats.progress.day - offset
                    val mark = habit.dayMark(day, stats.counts[day], stats.progress.day)
                    val label = "LMXJVSD"[LocalDate.ofEpochDay(day).dayOfWeek.value - 1]
                    Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            label.toString(),
                            style = TextStyle(
                                color = ink,
                                fontSize = 11.sp,
                                fontWeight = if (offset == 0) FontWeight.Bold else FontWeight.Normal,
                            ),
                        )
                        Text(
                            mark.symbol(hearts),
                            style = TextStyle(
                                color = ColorProvider(colors.accent),
                                fontSize = if (LocalSize.current.width >= 230.dp) 20.sp else 13.sp,
                            ),
                        )
                    }
                }
            }
        } else {
            Text(
                value,
                maxLines = 2,
                modifier = GlanceModifier.padding(vertical = if (expanded) 10.dp else 1.dp),
                style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Bold, color = ColorProvider(colors.accent)),
            )
        }
        if (expanded) {
            Text(metric.caption(stats), style = TextStyle(color = ink, fontSize = 13.sp), maxLines = 2)
        }
    }
}

@androidx.compose.runtime.Composable
private fun WidgetSummary(rows: List<Progress>, colors: WidgetColors, group: String?, settings: Intent, roomy: Boolean) {
    val ink = ColorProvider(colors.ink)
    val done = rows.count { it.doneToday }
    val single = rows.singleOrNull()
    val fraction = if (single != null && single.habit.goalType != GoalType.MAXIMUM) {
        (single.value.toFloat() / single.target).coerceAtMost(1f)
    } else done.toFloat() / rows.size
    Row(
        GlanceModifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = if (roomy) 10.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (roomy) {
            val image = remember(fraction, colors.accent) {
                val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 20f
                    strokeCap = Paint.Cap.ROUND
                    color = colors.accent.copy(alpha = .2f).toArgb()
                }
                Canvas(bitmap).apply {
                    drawCircle(120f, 120f, 106f, paint)
                    paint.color = colors.accent.toArgb()
                    drawArc(14f, 14f, 226f, 226f, -90f, 360f * fraction, false, paint)
                }
                bitmap
            }
            Box(GlanceModifier.size(58.dp), contentAlignment = Alignment.Center) {
                Image(ImageProvider(image), null, modifier = GlanceModifier.fillMaxSize())
                Text(
                    if (single?.canConfirm == true) "–" else "${(fraction * 100).roundToInt()}%",
                    style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
        Column(GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>()).padding(horizontal = if (roomy) 12.dp else 2.dp)) {
            Text(
                group?.ifEmpty { "Sin grupo" } ?: "Hoy",
                maxLines = 1,
                style = TextStyle(color = ink, fontSize = if (roomy) 21.sp else 16.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                if (done == rows.size) "Todo al día" else "$done de ${rows.size} al día",
                maxLines = 1,
                style = TextStyle(color = ink, fontSize = 13.sp),
            )
        }
        Text(
            "Editar",
            modifier = GlanceModifier.cornerRadius(18.dp).background(colors.card)
                .clickable(actionStartActivity(settings)).padding(horizontal = 10.dp, vertical = 8.dp),
            style = TextStyle(color = ColorProvider(colors.cardInk), fontSize = 12.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@androidx.compose.runtime.Composable
private fun QuickAdd(p: Progress, ink: ColorProvider, hearts: Boolean) {
    val label = if (p.met) DayMark.MET.symbol(hearts) else "+"
    Column(
        GlanceModifier.fillMaxWidth().clickable(changeAction(p.habit.id, p.habit.effectiveStep)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${p.habit.emoji} $label", style = TextStyle(color = ink, fontSize = 16.sp))
        Text(p.counter(), maxLines = 1, style = TextStyle(color = ink, fontSize = 12.sp))
    }
}

internal fun Progress.counter() = when (habit.goalType) {
    GoalType.MINIMUM -> "${habit.formatAmount(value)}/${habit.formatAmount(target)}"
    GoalType.WEEKLY -> "$value/${habit.target} d"
    GoalType.MONTHLY -> "$value/${habit.target} m"
    GoalType.MAXIMUM -> "${todayCount?.let { habit.formatAmount(it) } ?: "–"}/${habit.formatAmount(target)}"
}

@androidx.compose.runtime.Composable
private fun HabitRow(p: Progress, colors: WidgetColors, compact: Boolean, roomy: Boolean, hearts: Boolean) {
    val habit = p.habit
    val ink = ColorProvider(colors.cardInk)
    val accent = ColorProvider(colors.button)
    val limit = habit.goalType == GoalType.MAXIMUM
    Box(GlanceModifier.fillMaxWidth().padding(vertical = if (roomy) 5.dp else 2.dp)) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().cornerRadius(if (roomy) 22.dp else 16.dp)
                .background(colors.card).padding(if (roomy) 12.dp else if (compact) 4.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val mark = when {
                p.frozen -> "🛡 "
                p.skipped -> "⏭ "
                p.exceeded -> if (roomy) "Exceso · " else "! "
                p.doneToday -> "${DayMark.MET.symbol(hearts)} "
                else -> ""
            }
            if (roomy) Box(
                GlanceModifier.size(40.dp).cornerRadius(14.dp).background(Color(habit.color).copy(alpha = .14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(habit.emoji, style = TextStyle(fontSize = 21.sp))
            }
            Column(GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>()).padding(horizontal = if (roomy) 10.dp else 4.dp)) {
                Text(
                    when {
                        compact -> habit.emoji
                        roomy -> habit.name
                        else -> "${habit.emoji} ${habit.name}"
                    },
                    maxLines = 1,
                    style = TextStyle(color = ink, fontSize = if (roomy) 16.sp else 14.sp, fontWeight = FontWeight.Bold),
                )
                val prefix = if (limit && !compact && !p.exceeded) "Máx. " else ""
                val unit = if (compact || habit.unit.isBlank()) "" else " ${habit.unit}"
                Text(
                    "$mark$prefix${p.counter()}$unit",
                    maxLines = 1,
                    modifier = GlanceModifier.padding(vertical = if (roomy) 3.dp else 0.dp),
                    style = TextStyle(
                        color = if (p.exceeded) ColorProvider(colors.warning) else ink,
                        fontSize = if (roomy) 13.sp else 12.sp,
                    ),
                )
                if (!limit) {
                    LinearProgressIndicator(
                        progress = (p.value.toFloat() / p.target).coerceIn(0f, 1f),
                        modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                        color = accent,
                        backgroundColor = ColorProvider(colors.secondary),
                    )
                }
            }
            val left = if (p.canConfirm) "0" else if (p.todayCount == 0) "↶" else "−"
            val step = habit.effectiveStep
            RoundButton(left, colors.secondary, colors.cardInk, habit.id, if (p.canConfirm) 0 else -step, compact)
            Spacer(GlanceModifier.width(if (roomy) 8.dp else 3.dp))
            RoundButton("+", colors.button, colors.buttonInk, habit.id, step, compact)
        }
    }
}

@androidx.compose.runtime.Composable
private fun RoundButton(label: String, color: Color, ink: Color, habitId: Long, delta: Int, compact: Boolean) {
    val diameter = if (compact) 32.dp else 38.dp
    Box(
        modifier = GlanceModifier.size(diameter).cornerRadius(diameter / 2)
            .background(color)
            .semantics {
                contentDescription = when (label) {
                    "0" -> "Confirmar cero"
                    "↶" -> "Deshacer confirmación"
                    "+" -> "Sumar"
                    else -> "Restar"
                }
            }
            .clickable(changeAction(habitId, delta)),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TextStyle(color = ColorProvider(ink), fontWeight = FontWeight.Bold, fontSize = 17.sp))
    }
}

private fun changeAction(habitId: Long, delta: Int) =
    actionRunCallback<ChangeAction>(actionParametersOf(HabitIdKey to habitId, DeltaKey to delta))

class ChangeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[HabitIdKey] ?: return
        val delta = parameters[DeltaKey] ?: return
        HabitRepository.get(context).change(habitId, LocalDate.now().toEpochDay(), delta)
        Reminder.refresh(context)
        HabitWidget().updateAll(context)
        GardenWidget().updateAll(context)
    }
}

class HabitWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HabitWidget()
}
