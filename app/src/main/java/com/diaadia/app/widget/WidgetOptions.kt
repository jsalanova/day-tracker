package com.diaadia.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.logic.DayMark
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.bestDailyStreak
import com.diaadia.app.logic.dayMark
import com.diaadia.app.logic.dayMet
import com.diaadia.app.logic.formatDurationMinutes
import com.diaadia.app.logic.reduction
import com.diaadia.app.logic.timingSummary
import com.diaadia.app.ui.Palette
import com.diaadia.app.ui.ThemeMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

internal val selectedKey = stringSetPreferencesKey("selected")
internal val groupKey = stringPreferencesKey("group")
internal val themeKey = stringPreferencesKey("theme")
internal val styleKey = stringPreferencesKey("style")
internal val metricKey = stringPreferencesKey("metric")

// Modular all-in-one widget preference keys
internal val modularKey = booleanPreferencesKey("modular")
internal val blocksKey = stringPreferencesKey("blocks")
internal val kpisKey = stringPreferencesKey("kpis")
internal val actionsKey = stringPreferencesKey("actions")
internal val titleKey = stringPreferencesKey("title")
internal val onlyPendingKey = booleanPreferencesKey("only_pending")
internal val showProgressBarKey = booleanPreferencesKey("show_progress_bar")
internal val showElapsedKey = booleanPreferencesKey("show_elapsed")
internal val densityKey = stringPreferencesKey("density")
internal val cornerKey = stringPreferencesKey("corner")
internal val opacityKey = intPreferencesKey("opacity")
internal val weekHabitIdKey = longPreferencesKey("week_habit_id")

enum class WidgetBlock(val label: String, val emoji: String, val description: String) {
    HEADER("Progreso de hoy", "📊", "Título, anillo/barra del día y completados"),
    KPI("Métricas rápidas", "🔥", "Hasta 3 tarjetas con racha, % o aguante"),
    HABITS("Hábitos interactivos", "✅", "Lista con botones rápidos +, − y 0"),
    WEEK("Tira de 7 días", "📅", "Resumen visual de la última semana"),
    GARDEN("Estado del jardín", "🌿", "Plantas regadas hoy y acceso al jardín"),
    ACTIONS("Accesos rápidos", "⚡", "Botones de 1 toque a Pausa, Diario o Cierre"),
    QUOTE("Frase del día", "💬", "Cita diaria de ánimo al pie"),
}

enum class WidgetKpi(val label: String, val shortLabel: String, val emoji: String) {
    TODAY_RATE("Progreso de hoy", "Hoy", "🎯"),
    BEST_STREAK("Mejor racha", "Racha", "🔥"),
    WEEK_RATE("Cumplimiento 7d", "7 días", "📈"),
    ZEROS("Ceros confirmados", "Ceros", "✨"),
    AVG_ENDURANCE("Aguante medio", "Aguante", "🕒"),
    PENDING_COUNT("Pendientes hoy", "Faltan", "⏳"),
}

enum class WidgetQuickAction(val label: String, val emoji: String, val route: String) {
    MOMENT("Pausa", "🫁", "moment"),
    JOURNAL("Diario", "❤️", "journal"),
    EVENING("Cierre", "🌙", "evening"),
    GARDEN("Jardín", "🌿", "garden"),
    NEW_HABIT("Nuevo", "➕", "new_habit"),
}

enum class WidgetDensity(val label: String) {
    COMPACT("Compacto"),
    NORMAL("Normal"),
    COMFY("Cómodo"),
}

enum class WidgetCorner(val label: String, val dp: Int) {
    SHARP("Suave", 12),
    ROUNDED("Medio", 20),
    SOFT("Amplio", 28),
}

enum class WidgetPreset(val label: String, val emoji: String, val subtitle: String) {
    ALL_IN_ONE("Todo en uno", "🧩", "Progreso, hábitos y accesos rápidos"),
    DASHBOARD_WEEK("Panel + Semana", "📊", "Progreso, métricas, 7 días y hábitos"),
    MINIMAL_HABITS("Minimalista", "✨", "Solo hábitos compactos interactivos"),
    REDUCTION_FOCUS("Enfoque reducción", "🛡️", "Ceros, aguante, hábitos y botón Pausa"),
    GARDEN_ZEN("Zen + Jardín", "🌿", "Progreso, jardín vivo, 7 días y frase"),
    SINGLE_METRIC("Métrica única", "🔢", "Una sola estadística grande de un hábito"),
}

enum class WidgetStyle(val label: String) {
    SOFT("Pastel"), SOLID("Intenso"), GLASS("Traslúcido");

    companion object {
        fun read(style: String?, theme: String?) = entries.firstOrNull { it.name == style } ?: when (theme) {
            "glass" -> GLASS
            "forest" -> SOLID
            else -> SOFT
        }
    }
}

data class WidgetConfig(
    val modular: Boolean = true,
    val blocks: List<WidgetBlock> = listOf(WidgetBlock.HEADER, WidgetBlock.HABITS, WidgetBlock.ACTIONS),
    val kpis: List<WidgetKpi> = listOf(WidgetKpi.BEST_STREAK, WidgetKpi.TODAY_RATE, WidgetKpi.WEEK_RATE),
    val actions: List<WidgetQuickAction> = listOf(WidgetQuickAction.MOMENT, WidgetQuickAction.JOURNAL, WidgetQuickAction.EVENING),
    val customTitle: String = "",
    val theme: String = "auto",
    val style: WidgetStyle = WidgetStyle.SOFT,
    val density: WidgetDensity = WidgetDensity.NORMAL,
    val corner: WidgetCorner = WidgetCorner.ROUNDED,
    val opacityPercent: Int = 100,
    val group: String? = null,
    val selectedIds: Set<String>? = null,
    val onlyPending: Boolean = false,
    val showProgressBar: Boolean = true,
    val showElapsed: Boolean = true,
    val weekHabitId: Long = -1L,
    val metric: Metric = Metric.COUNTER,
) {
    companion object {
        fun preset(p: WidgetPreset, theme: String = "auto", style: WidgetStyle = WidgetStyle.SOFT): WidgetConfig = when (p) {
            WidgetPreset.ALL_IN_ONE -> WidgetConfig(
                modular = true,
                blocks = listOf(WidgetBlock.HEADER, WidgetBlock.HABITS, WidgetBlock.ACTIONS),
                kpis = listOf(WidgetKpi.BEST_STREAK, WidgetKpi.TODAY_RATE, WidgetKpi.WEEK_RATE),
                actions = listOf(WidgetQuickAction.MOMENT, WidgetQuickAction.JOURNAL, WidgetQuickAction.EVENING),
                theme = theme,
                style = style,
            )
            WidgetPreset.DASHBOARD_WEEK -> WidgetConfig(
                modular = true,
                blocks = listOf(WidgetBlock.HEADER, WidgetBlock.KPI, WidgetBlock.WEEK, WidgetBlock.HABITS),
                kpis = listOf(WidgetKpi.BEST_STREAK, WidgetKpi.TODAY_RATE, WidgetKpi.WEEK_RATE),
                theme = theme,
                style = style,
                density = WidgetDensity.COMPACT,
            )
            WidgetPreset.MINIMAL_HABITS -> WidgetConfig(
                modular = true,
                blocks = listOf(WidgetBlock.HABITS),
                theme = theme,
                style = style,
                density = WidgetDensity.COMPACT,
                showProgressBar = false,
            )
            WidgetPreset.REDUCTION_FOCUS -> WidgetConfig(
                modular = true,
                blocks = listOf(WidgetBlock.HEADER, WidgetBlock.KPI, WidgetBlock.HABITS, WidgetBlock.ACTIONS),
                kpis = listOf(WidgetKpi.AVG_ENDURANCE, WidgetKpi.ZEROS, WidgetKpi.TODAY_RATE),
                actions = listOf(WidgetQuickAction.MOMENT, WidgetQuickAction.JOURNAL),
                theme = theme,
                style = style,
                showElapsed = true,
            )
            WidgetPreset.GARDEN_ZEN -> WidgetConfig(
                modular = true,
                blocks = listOf(WidgetBlock.HEADER, WidgetBlock.GARDEN, WidgetBlock.WEEK, WidgetBlock.QUOTE),
                theme = theme,
                style = style,
            )
            WidgetPreset.SINGLE_METRIC -> WidgetConfig(
                modular = false,
                metric = Metric.STREAK,
                theme = theme,
                style = style,
            )
        }

        fun fromPreferences(prefs: Preferences): WidgetConfig {
            val isModular = prefs[modularKey] == true
            val rawTheme = prefs[themeKey]
            val theme = if (rawTheme == "glass") "forest" else rawTheme ?: "auto"
            val style = WidgetStyle.read(prefs[styleKey], rawTheme)
            val metric = Metric.entries.firstOrNull { it.name == prefs[metricKey] } ?: Metric.COUNTER
            val blocks = prefs[blocksKey]
                ?.split(",")
                ?.mapNotNull { name -> WidgetBlock.entries.firstOrNull { it.name == name } }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(WidgetBlock.HEADER, WidgetBlock.HABITS, WidgetBlock.ACTIONS)
            val kpis = prefs[kpisKey]
                ?.split(",")
                ?.mapNotNull { name -> WidgetKpi.entries.firstOrNull { it.name == name } }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(WidgetKpi.BEST_STREAK, WidgetKpi.TODAY_RATE, WidgetKpi.WEEK_RATE)
            val actions = prefs[actionsKey]
                ?.split(",")
                ?.mapNotNull { name -> WidgetQuickAction.entries.firstOrNull { it.name == name } }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(WidgetQuickAction.MOMENT, WidgetQuickAction.JOURNAL, WidgetQuickAction.EVENING)
            val density = WidgetDensity.entries.firstOrNull { it.name == prefs[densityKey] } ?: WidgetDensity.NORMAL
            val corner = WidgetCorner.entries.firstOrNull { it.name == prefs[cornerKey] } ?: WidgetCorner.ROUNDED
            val opacity = (prefs[opacityKey] ?: 100).coerceIn(55, 100)
            return WidgetConfig(
                modular = isModular,
                blocks = blocks,
                kpis = kpis,
                actions = actions,
                customTitle = prefs[titleKey].orEmpty(),
                theme = theme,
                style = style,
                density = density,
                corner = corner,
                opacityPercent = opacity,
                group = prefs[groupKey],
                selectedIds = prefs[selectedKey],
                onlyPending = prefs[onlyPendingKey] == true,
                showProgressBar = prefs[showProgressBarKey] ?: true,
                showElapsed = prefs[showElapsedKey] ?: true,
                weekHabitId = prefs[weekHabitIdKey] ?: -1L,
                metric = metric,
            )
        }
    }

    fun writeTo(prefs: MutablePreferences) {
        prefs[modularKey] = modular
        prefs[blocksKey] = blocks.joinToString(",") { it.name }
        prefs[kpisKey] = kpis.joinToString(",") { it.name }
        prefs[actionsKey] = actions.joinToString(",") { it.name }
        if (customTitle.isBlank()) prefs.remove(titleKey) else prefs[titleKey] = customTitle.trim()
        prefs[themeKey] = theme
        prefs[styleKey] = style.name
        prefs[densityKey] = density.name
        prefs[cornerKey] = corner.name
        prefs[opacityKey] = opacityPercent.coerceIn(55, 100)
        if (group != null) prefs[groupKey] = group else prefs.remove(groupKey)
        if (selectedIds != null) prefs[selectedKey] = selectedIds else prefs.remove(selectedKey)
        prefs[onlyPendingKey] = onlyPending
        prefs[showProgressBarKey] = showProgressBar
        prefs[showElapsedKey] = showElapsed
        prefs[weekHabitIdKey] = weekHabitId
        prefs[metricKey] = if (modular) Metric.COUNTER.name else metric.name
    }
}

/**
 * Temporarily holds a custom widget config crafted in the in-app Widget Studio
 * right before pinning a new widget to the Android launcher via requestPinAppWidget.
 */
object PendingWidgetConfigStore {
    private const val PREFS_NAME = "pending_widget_config"

    fun save(context: Context, config: WidgetConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("has_pending", true)
            .putLong("saved_at", System.currentTimeMillis())
            .putBoolean("modular", config.modular)
            .putString("blocks", config.blocks.joinToString(",") { it.name })
            .putString("kpis", config.kpis.joinToString(",") { it.name })
            .putString("actions", config.actions.joinToString(",") { it.name })
            .putString("title", config.customTitle)
            .putString("theme", config.theme)
            .putString("style", config.style.name)
            .putString("density", config.density.name)
            .putString("corner", config.corner.name)
            .putInt("opacity", config.opacityPercent)
            .putString("group", config.group)
            .putBoolean("has_group", config.group != null)
            .putStringSet("selected", config.selectedIds)
            .putBoolean("has_selected", config.selectedIds != null)
            .putBoolean("only_pending", config.onlyPending)
            .putBoolean("show_progress_bar", config.showProgressBar)
            .putBoolean("show_elapsed", config.showElapsed)
            .putLong("week_habit_id", config.weekHabitId)
            .putString("metric", config.metric.name)
            .apply()
    }

    fun consumeIfFresh(context: Context, maxAgeMs: Long = 120_000L): WidgetConfig? {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!sp.getBoolean("has_pending", false)) return null
        val age = System.currentTimeMillis() - sp.getLong("saved_at", 0L)
        sp.edit().putBoolean("has_pending", false).apply()
        if (age > maxAgeMs) return null
        val blocks = sp.getString("blocks", null)
            ?.split(",")
            ?.mapNotNull { n -> WidgetBlock.entries.firstOrNull { it.name == n } }
            ?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(WidgetBlock.HEADER, WidgetBlock.HABITS, WidgetBlock.ACTIONS)
        val kpis = sp.getString("kpis", null)
            ?.split(",")
            ?.mapNotNull { n -> WidgetKpi.entries.firstOrNull { it.name == n } }
            ?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(WidgetKpi.BEST_STREAK, WidgetKpi.TODAY_RATE, WidgetKpi.WEEK_RATE)
        val actions = sp.getString("actions", null)
            ?.split(",")
            ?.mapNotNull { n -> WidgetQuickAction.entries.firstOrNull { it.name == n } }
            ?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(WidgetQuickAction.MOMENT, WidgetQuickAction.JOURNAL, WidgetQuickAction.EVENING)
        return WidgetConfig(
            modular = sp.getBoolean("modular", true),
            blocks = blocks,
            kpis = kpis,
            actions = actions,
            customTitle = sp.getString("title", "").orEmpty(),
            theme = sp.getString("theme", "auto") ?: "auto",
            style = WidgetStyle.entries.firstOrNull { it.name == sp.getString("style", null) } ?: WidgetStyle.SOFT,
            density = WidgetDensity.entries.firstOrNull { it.name == sp.getString("density", null) } ?: WidgetDensity.NORMAL,
            corner = WidgetCorner.entries.firstOrNull { it.name == sp.getString("corner", null) } ?: WidgetCorner.ROUNDED,
            opacityPercent = sp.getInt("opacity", 100).coerceIn(55, 100),
            group = if (sp.getBoolean("has_group", false)) sp.getString("group", "") else null,
            selectedIds = if (sp.getBoolean("has_selected", false)) sp.getStringSet("selected", emptySet()) else null,
            onlyPending = sp.getBoolean("only_pending", false),
            showProgressBar = sp.getBoolean("show_progress_bar", true),
            showElapsed = sp.getBoolean("show_elapsed", true),
            weekHabitId = sp.getLong("week_habit_id", -1L),
            metric = Metric.entries.firstOrNull { it.name == sp.getString("metric", null) } ?: Metric.COUNTER,
        )
    }
}

class WidgetColors(theme: String?, style: WidgetStyle, app: Palette, opacityPercent: Int = 100) {
    private val palette = Palette.entries.firstOrNull { it.key == theme } ?: if (theme == "glass") Palette.Forest else app
    private val dark = palette.mode == ThemeMode.DARK
    private val alphaScale = (opacityPercent.coerceIn(55, 100) / 100f)
    private val baseBackground = when (style) {
        WidgetStyle.SOFT -> palette.soft
        WidgetStyle.SOLID -> palette.primary
        WidgetStyle.GLASS -> (if (dark) palette.paper else palette.ink).copy(alpha = .87f)
    }
    val background = baseBackground.copy(alpha = (baseBackground.alpha * alphaScale).coerceIn(0.45f, 1f))
    val ink = when (style) {
        WidgetStyle.SOFT -> palette.ink
        WidgetStyle.SOLID -> palette.onPrimary
        WidgetStyle.GLASS -> Color.White
    }
    val accent = when {
        style == WidgetStyle.GLASS && dark -> palette.primary
        style == WidgetStyle.SOFT -> palette.primary
        else -> palette.soft
    }
    val card = (if (dark) palette.paper else Color(0xFFFFFCFA)).copy(
        alpha = if (opacityPercent < 85) 0.92f else 1f,
    )
    val cardInk = palette.ink
    val warning = if (dark) Color(0xFFFFA0B8) else Color(0xFFAA3353)
    val button = palette.primary
    val buttonInk = palette.onPrimary
    val secondary = palette.soft
    val chipBg = when (style) {
        WidgetStyle.SOFT -> card
        WidgetStyle.SOLID -> palette.onPrimary.copy(alpha = 0.16f)
        WidgetStyle.GLASS -> Color.White.copy(alpha = 0.14f)
    }
    val chipInk = when (style) {
        WidgetStyle.SOFT -> cardInk
        WidgetStyle.SOLID -> palette.onPrimary
        WidgetStyle.GLASS -> Color.White
    }
}

data class KpiValue(val emoji: String, val value: String, val label: String)

fun computeWidgetKpi(
    kpi: WidgetKpi,
    stats: List<HabitStats>,
    today: Long,
    nowMinutes: Int,
): KpiValue {
    val activeToday = stats.filter {
        val h = it.progress.habit
        h.isScheduledOn(today) && !h.isPausedOn(today)
    }
    val doneToday = activeToday.count { it.progress.doneToday }
    return when (kpi) {
        WidgetKpi.TODAY_RATE -> {
            val pct = if (activeToday.isEmpty()) "—" else "${(doneToday * 100f / activeToday.size).roundToInt()}%"
            KpiValue(kpi.emoji, pct, kpi.shortLabel)
        }
        WidgetKpi.BEST_STREAK -> {
            val best = stats.bestDailyStreak()
            KpiValue(kpi.emoji, if (best > 0) "${best}d" else "0d", kpi.shortLabel)
        }
        WidgetKpi.WEEK_RATE -> {
            var total = 0
            var met = 0
            for (d in (today - 6)..today) {
                stats.forEach { st ->
                    val h = st.progress.habit
                    if (d >= h.createdAt && h.isScheduledOn(d) && !h.isPausedOn(d)) {
                        total++
                        if (d in st.skippedDays || d in st.frozenDays || d in st.compensatedDays || h.dayMet(d, st.counts[d])) met++
                    }
                }
            }
            val pct = if (total == 0) "—" else "${(met * 100f / total).roundToInt()}%"
            KpiValue(kpi.emoji, pct, kpi.shortLabel)
        }
        WidgetKpi.ZEROS -> {
            val maxStats = stats.filter { it.progress.habit.goalType == GoalType.MAXIMUM }
            val zeros = maxStats.sumOf { it.reduction().zeros }
            KpiValue(kpi.emoji, zeros.toString(), kpi.shortLabel)
        }
        WidgetKpi.AVG_ENDURANCE -> {
            val timed = stats.filter { it.progress.habit.tracksEventTimes }
            val gaps = timed.mapNotNull { st ->
                st.timingSummary(today, nowMinutes).averageGapMinutes
            }
            val text = if (gaps.isEmpty()) "—" else formatDurationMinutes(gaps.average().toLong())
            KpiValue(kpi.emoji, text, kpi.shortLabel)
        }
        WidgetKpi.PENDING_COUNT -> {
            val pending = (activeToday.size - doneToday).coerceAtLeast(0)
            KpiValue(kpi.emoji, pending.toString(), kpi.shortLabel)
        }
    }
}

data class WeekDayCell(val day: Long, val letter: String, val symbol: String, val isToday: Boolean, val done: Boolean)

fun computeWidgetWeekCells(
    stats: List<HabitStats>,
    weekHabitId: Long,
    today: Long,
    hearts: Boolean,
): List<WeekDayCell> {
    val specific = stats.firstOrNull { it.progress.habit.id == weekHabitId }
    return (6 downTo 0).map { offset ->
        val day = today - offset
        val letter = "LMXJVSD"[java.time.LocalDate.ofEpochDay(day).dayOfWeek.value - 1].toString()
        if (specific != null) {
            val mark = specific.progress.habit.dayMark(day, specific.counts[day], today)
            val isDone = mark == DayMark.MET || day in specific.skippedDays || day in specific.frozenDays || day in specific.compensatedDays
            val sym = if (day in specific.compensatedDays) "🔄" else mark.symbol(hearts)
            WeekDayCell(day, letter, sym, offset == 0, isDone)
        } else {
            val scheduled = stats.filter {
                val h = it.progress.habit
                day >= h.createdAt && h.isScheduledOn(day) && !h.isPausedOn(day)
            }
            if (scheduled.isEmpty()) {
                WeekDayCell(day, letter, "·", offset == 0, false)
            } else {
                val done = scheduled.count { st ->
                    day in st.skippedDays || day in st.frozenDays || day in st.compensatedDays || st.progress.habit.dayMet(day, st.counts[day])
                }
                val symbol = when {
                    done >= scheduled.size -> if (hearts) "❤️" else "✓"
                    done > 0 -> "◐"
                    offset == 0 -> "○"
                    else -> if (hearts) "💔" else "·"
                }
                WeekDayCell(day, letter, symbol, offset == 0, done >= scheduled.size)
            }
        }
    }
}

enum class Metric(val label: String) {
    COUNTER("Contador"), STREAK("Racha actual"), BEST("Mejor racha"), RATE("Cumplimiento"),
    ZEROS("Días a cero"), MEAN("Media diaria"), EXCESS("Exceso acumulado"), WEEK("Últimos 7 días");

    fun supports(type: GoalType) = when (this) {
        EXCESS, ZEROS -> type == GoalType.MAXIMUM
        else -> true
    }

    fun value(stats: HabitStats, hearts: Boolean): String {
        val habit = stats.progress.habit
        return when (this) {
            COUNTER -> error("El contador usa los registros de hoy")
            STREAK -> stats.currentStreak.toString()
            BEST -> stats.bestStreak.toString()
            RATE -> stats.percent?.let { "$it %" } ?: "—"
            ZEROS -> if (stats.assessed == 0) "—" else stats.reduction().zeros.toString()
            MEAN -> stats.reduction().average?.let {
                NumberFormat.getNumberInstance(Locale("es")).apply { maximumFractionDigits = 2 }.format(it)
            } ?: "—"
            EXCESS -> if (stats.assessed == 0) "—" else stats.reduction().excess.toString()
            WEEK -> (stats.progress.day - 6..stats.progress.day).joinToString("") {
                habit.dayMark(it, stats.counts[it], stats.progress.day).symbol(hearts)
            }
        }
    }

    fun caption(stats: HabitStats): String {
        val habit = stats.progress.habit
        val periodPlural = when (habit.goalType) {
            GoalType.WEEKLY -> "semanas"
            GoalType.MONTHLY -> "meses"
            else -> "días"
        }
        val periodCap = periodPlural.replaceFirstChar { it.uppercase() }
        return when (this) {
            STREAK, BEST -> "$periodCap consecutivos"
            RATE -> "${stats.successes} de ${stats.assessed} $periodPlural"
            ZEROS -> "Ceros confirmados"
            MEAN -> "${habit.unit.ifBlank { "Unidades" }} por día registrado"
            EXCESS -> "${habit.unit.ifBlank { "Unidades" }} sobre el límite"
            WEEK -> "De hace 6 días a hoy"
            COUNTER -> "Registra con un toque"
        }
    }
}
