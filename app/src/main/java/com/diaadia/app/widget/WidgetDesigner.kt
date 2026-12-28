package com.diaadia.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.Progress
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.formatDurationMinutes
import com.diaadia.app.logic.groupNames
import com.diaadia.app.logic.inGroup
import com.diaadia.app.logic.quoteFor
import com.diaadia.app.logic.timingSummary
import com.diaadia.app.ui.HabitViewModel
import com.diaadia.app.ui.LocalAppearance
import com.diaadia.app.ui.Palette
import com.diaadia.app.ui.ThemeMode
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

private enum class DesignerTab(val label: String) {
    BLOCKS("🧩 Bloques"),
    STYLE("🎨 Estilo"),
}

private enum class PreviewSize(val label: String, val widthDp: Int) {
    SMALL("Pequeño", 205),
    MEDIUM("Mediano", 295),
    LARGE("Grande", 340),
}

private sealed interface HabitVisibility {
    data object All : HabitVisibility
    data object Manual : HabitVisibility
    data class Group(val name: String) : HabitVisibility
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetStudioScreen(vm: HabitViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val habits by vm.habits.collectAsState()
    val entries by vm.entries.collectAsState()
    val vacations by vm.vacations.collectAsState()
    val today = remember { LocalDate.now().toEpochDay() }
    val stats = remember(habits, entries, vacations, today) {
        val grouped = entries.groupBy { it.habitId }
        habits.map { h -> computeStats(h, grouped[h.id].orEmpty(), today, vacations) }
    }

    val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }
    var placedIds by remember {
        mutableStateOf(
            appWidgetManager.getAppWidgetIds(ComponentName(context, HabitWidgetReceiver::class.java)).toList(),
        )
    }
    var editingWidgetId by remember { mutableStateOf<Int?>(null) }
    var config by remember { mutableStateOf(WidgetConfig.preset(WidgetPreset.ALL_IN_ONE)) }

    LaunchedEffect(editingWidgetId) {
        val wId = editingWidgetId
        if (wId == null) {
            config = WidgetConfig.preset(WidgetPreset.ALL_IN_ONE)
        } else {
            runCatching {
                val gId = GlanceAppWidgetManager(context).getGlanceIdBy(wId)
                val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, gId)
                config = WidgetConfig.fromPreferences(prefs)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diseñador de widgets", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            if (placedIds.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = editingWidgetId == null,
                            onClick = { editingWidgetId = null },
                            label = { Text("+ Nuevo widget") },
                        )
                    }
                    items(placedIds.indices.toList()) { idx ->
                        val wId = placedIds[idx]
                        FilterChip(
                            selected = editingWidgetId == wId,
                            onClick = { editingWidgetId = wId },
                            label = { Text("Widget #${idx + 1}") },
                        )
                    }
                }
            }
            WidgetDesignerContent(
                config = config,
                onConfigChange = { config = it },
                habits = habits,
                stats = stats,
                today = today,
                primaryButtonLabel = if (editingWidgetId != null) "Guardar cambios en el widget" else "📌 Añadir al escritorio",
                onSave = { finalConfig ->
                    val wId = editingWidgetId
                    if (wId != null) {
                        scope.launch {
                            runCatching {
                                val gId = GlanceAppWidgetManager(context).getGlanceIdBy(wId)
                                updateAppWidgetState(context, gId) { finalConfig.writeTo(it) }
                                HabitWidget().update(context, gId)
                                Toast.makeText(context, "Widget actualizado", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        PendingWidgetConfigStore.save(context, finalConfig)
                        val provider = ComponentName(context, HabitWidgetReceiver::class.java)
                        val pinned = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
                            appWidgetManager.requestPinAppWidget(provider, null, null)
                        } else false
                        if (pinned) {
                            Toast.makeText(context, "Confirma para fijar tu widget en el escritorio", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(
                                context,
                                "Diseño guardado. Añade «Día a Día» desde el escritorio y aplicará este diseño.",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                        placedIds = appWidgetManager.getAppWidgetIds(provider).toList()
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetDesignerContent(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit,
    habits: List<Habit>,
    stats: List<HabitStats>,
    today: Long,
    primaryButtonLabel: String,
    onSave: (WidgetConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = LocalAppearance.current
    var tab by remember { mutableStateOf(DesignerTab.BLOCKS) }
    var previewSize by remember { mutableStateOf(PreviewSize.MEDIUM) }
    var themeModeFilter by remember { mutableStateOf<ThemeMode?>(null) }

    val visibility = remember(config.group, config.selectedIds) {
        when {
            config.group != null -> HabitVisibility.Group(config.group)
            config.selectedIds != null -> HabitVisibility.Manual
            else -> HabitVisibility.All
        }
    }

    val compatibleSingle = remember(habits, config.metric) {
        habits.filter { config.metric.supports(it.goalType) }
    }
    val chosenSingle = remember(compatibleSingle, config.selectedIds) {
        val singleKey = config.selectedIds?.singleOrNull()
        compatibleSingle.firstOrNull { it.id.toString() == singleKey } ?: compatibleSingle.firstOrNull()
    }

    val canSave = if (config.modular) {
        config.blocks.isNotEmpty() && (
            WidgetBlock.HABITS !in config.blocks ||
                visibility == HabitVisibility.All ||
                (visibility is HabitVisibility.Group && habits.inGroup(visibility.name).isNotEmpty()) ||
                (visibility == HabitVisibility.Manual && !config.selectedIds.isNullOrEmpty())
            )
    } else {
        chosenSingle != null
    }

    Column(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. WYSIWYG Live Preview
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Vista previa en vivo",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                PreviewSize.entries.forEach { ps ->
                                    val selected = previewSize == ps
                                    Surface(
                                        modifier = Modifier.selectable(selected, role = Role.Tab) { previewSize = ps },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            ps.label,
                                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        // Subtle wallpaper canvas behind widget so opacity & glass styles pop
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.26f),
                                        ),
                                    ),
                                )
                                .padding(vertical = 14.dp, horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            WidgetLivePreview(
                                config = config,
                                stats = stats,
                                today = today,
                                hearts = appearance.hearts,
                                appPalette = appearance.palette,
                                previewSize = previewSize,
                            )
                        }
                    }
                }
            }

            // 2. Editor Tab Switcher (Bloques / Estilo)
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DesignerTab.entries.forEach { t ->
                        val active = tab == t
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .selectable(active, role = Role.Tab) { tab = t },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    t.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (tab == DesignerTab.BLOCKS) {
                // 3a. 1-tap Presets
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Plantillas rápidas",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WidgetPreset.entries) { preset ->
                                val isSingleMatch = preset == WidgetPreset.SINGLE_METRIC && !config.modular
                                val isModMatch = preset != WidgetPreset.SINGLE_METRIC && config.modular &&
                                    config.blocks == WidgetConfig.preset(preset).blocks
                                val selected = isSingleMatch || isModMatch
                                Surface(
                                    modifier = Modifier
                                        .width(152.dp)
                                        .clickable {
                                            val next = WidgetConfig.preset(preset, theme = config.theme, style = config.style)
                                                .copy(
                                                    corner = config.corner,
                                                    opacityPercent = config.opacityPercent,
                                                    customTitle = config.customTitle,
                                                    selectedIds = if (preset == WidgetPreset.SINGLE_METRIC) {
                                                        compatibleSingle.firstOrNull()?.id?.toString()?.let { setOf(it) }
                                                    } else config.selectedIds,
                                                )
                                            onConfigChange(next)
                                        },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "${preset.emoji} ${preset.label}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            preset.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (config.modular) {
                    // 3b. Modular Blocks: Toggle & Reorder
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Bloques del widget", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Activa los que quieras combinar y ordénalos con ↑ ↓",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        "${config.blocks.size}/${WidgetBlock.entries.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                HorizontalDivider()

                                // Active blocks in user order first, then inactive blocks
                                val orderedBlocks = config.blocks + WidgetBlock.entries.filter { it !in config.blocks }
                                orderedBlocks.forEach { block ->
                                    val activeIdx = config.blocks.indexOf(block)
                                    val enabled = activeIdx >= 0
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${block.emoji} ${block.label}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (enabled) FontWeight.Bold else FontWeight.Normal,
                                            )
                                            Text(
                                                block.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (enabled && config.blocks.size > 1) {
                                            IconButton(
                                                onClick = {
                                                    if (activeIdx > 0) {
                                                        val list = config.blocks.toMutableList()
                                                        val item = list.removeAt(activeIdx)
                                                        list.add(activeIdx - 1, item)
                                                        onConfigChange(config.copy(blocks = list))
                                                    }
                                                },
                                                enabled = activeIdx > 0,
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Subir ${block.label}")
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (activeIdx < config.blocks.lastIndex) {
                                                        val list = config.blocks.toMutableList()
                                                        val item = list.removeAt(activeIdx)
                                                        list.add(activeIdx + 1, item)
                                                        onConfigChange(config.copy(blocks = list))
                                                    }
                                                },
                                                enabled = activeIdx < config.blocks.lastIndex,
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Bajar ${block.label}")
                                            }
                                        }
                                        Switch(
                                            checked = enabled,
                                            onCheckedChange = { on ->
                                                val next = if (on) config.blocks + block
                                                else if (config.blocks.size > 1) config.blocks - block
                                                else config.blocks
                                                onConfigChange(config.copy(blocks = next))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3c. Block-specific customization (only shown for enabled blocks)
                    if (WidgetBlock.HEADER in config.blocks) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("📊 Cabecera", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = config.customTitle,
                                        onValueChange = { if (it.length <= 28) onConfigChange(config.copy(customTitle = it)) },
                                        label = { Text("Título personalizado (opcional)") },
                                        placeholder = { Text("Ej. Mi mañana, Objetivos…") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    if (WidgetBlock.KPI in config.blocks) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("🔥 Métricas rápidas (elige hasta 3)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        WidgetKpi.entries.forEach { kpi ->
                                            val sel = kpi in config.kpis
                                            FilterChip(
                                                selected = sel,
                                                onClick = {
                                                    val next = when {
                                                        sel && config.kpis.size > 1 -> config.kpis - kpi
                                                        !sel && config.kpis.size < 3 -> config.kpis + kpi
                                                        !sel -> config.kpis.drop(1) + kpi
                                                        else -> config.kpis
                                                    }
                                                    onConfigChange(config.copy(kpis = next))
                                                },
                                                label = { Text("${kpi.emoji} ${kpi.label}") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (WidgetBlock.HABITS in config.blocks) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("✅ Hábitos visibles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val visOptions: List<Pair<HabitVisibility, String>> = listOf(
                                        HabitVisibility.All to "Todos",
                                        HabitVisibility.Manual to "Elegir a mano",
                                    ) + habits.groupNames().map { HabitVisibility.Group(it) to it } +
                                        (if (habits.any { it.groupName.isEmpty() }) listOf(HabitVisibility.Group("") to "Sin grupo") else emptyList())

                                    Row(
                                        Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        visOptions.forEach { (v, label) ->
                                            FilterChip(
                                                selected = visibility == v,
                                                onClick = {
                                                    val next = when (v) {
                                                        HabitVisibility.All -> config.copy(group = null, selectedIds = null)
                                                        HabitVisibility.Manual -> config.copy(
                                                            group = null,
                                                            selectedIds = config.selectedIds ?: habits.map { it.id.toString() }.toSet(),
                                                        )
                                                        is HabitVisibility.Group -> config.copy(group = v.name, selectedIds = null)
                                                    }
                                                    onConfigChange(next)
                                                },
                                                label = { Text(label) },
                                            )
                                        }
                                    }

                                    if (visibility == HabitVisibility.Manual) {
                                        if (habits.isEmpty()) {
                                            Text("Aún no tienes hábitos creados.", style = MaterialTheme.typography.bodySmall)
                                        } else {
                                            val sel = config.selectedIds.orEmpty()
                                            habits.forEach { habit ->
                                                val key = habit.id.toString()
                                                val checked = key in sel
                                                Row(
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .toggleable(checked, role = Role.Checkbox) { on ->
                                                            onConfigChange(config.copy(selectedIds = if (on) sel + key else sel - key))
                                                        }
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text("${habit.emoji} ${habit.name}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                                    Checkbox(checked, null)
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider()
                                    ToggleSettingRow("Mostrar solo pendientes de hoy", config.onlyPending) {
                                        onConfigChange(config.copy(onlyPending = it))
                                    }
                                    ToggleSettingRow("Barra de progreso en cada hábito", config.showProgressBar) {
                                        onConfigChange(config.copy(showProgressBar = it))
                                    }
                                    ToggleSettingRow("Tiempo transcurrido (🕒) en hábitos de reducir", config.showElapsed) {
                                        onConfigChange(config.copy(showElapsed = it))
                                    }
                                }
                            }
                        }
                    }

                    if (WidgetBlock.WEEK in config.blocks) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("📅 Tira de 7 días", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Row(
                                        Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FilterChip(
                                            selected = config.weekHabitId == -1L,
                                            onClick = { onConfigChange(config.copy(weekHabitId = -1L)) },
                                            label = { Text("Resumen global") },
                                        )
                                        habits.forEach { h ->
                                            FilterChip(
                                                selected = config.weekHabitId == h.id,
                                                onClick = { onConfigChange(config.copy(weekHabitId = h.id)) },
                                                label = { Text("${h.emoji} ${h.name}") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (WidgetBlock.ACTIONS in config.blocks) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("⚡ Accesos rápidos (hasta 4)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        WidgetQuickAction.entries.forEach { act ->
                                            val sel = act in config.actions
                                            FilterChip(
                                                selected = sel,
                                                onClick = {
                                                    val next = when {
                                                        sel && config.actions.size > 1 -> config.actions - act
                                                        !sel && config.actions.size < 4 -> config.actions + act
                                                        !sel -> config.actions.drop(1) + act
                                                        else -> config.actions
                                                    }
                                                    onConfigChange(config.copy(actions = next))
                                                },
                                                label = { Text("${act.emoji} ${act.label}") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Legacy Single-Metric mode configuration
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("🔢 Métrica única", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Metric.entries.filter { it != Metric.COUNTER }.forEach { m ->
                                        FilterChip(
                                            selected = config.metric == m,
                                            onClick = {
                                                val firstValid = habits.firstOrNull { m.supports(it.goalType) }?.id?.toString()
                                                onConfigChange(config.copy(metric = m, selectedIds = firstValid?.let { setOf(it) }))
                                            },
                                            label = { Text(m.label) },
                                        )
                                    }
                                }
                                HorizontalDivider()
                                Text("Hábito de la estadística", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                if (compatibleSingle.isEmpty()) {
                                    Text(
                                        if (habits.isEmpty()) "Crea un hábito en la app primero."
                                        else "Esta métrica requiere un hábito de tipo «Reducir».",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    compatibleSingle.forEach { h ->
                                        val selected = chosenSingle?.id == h.id
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .selectable(selected, role = Role.RadioButton) {
                                                    onConfigChange(config.copy(selectedIds = setOf(h.id.toString())))
                                                }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("${h.emoji} ${h.name}", Modifier.weight(1f))
                                            RadioButton(selected, null)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // TAB 2: STYLE & THEME
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Estilo de fondo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                WidgetStyle.entries.forEach { s ->
                                    val active = config.style == s
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .selectable(active, role = Role.RadioButton) { onConfigChange(config.copy(style = s)) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                s.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Opacidad del fondo", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${config.opacityPercent} %",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Slider(
                                value = config.opacityPercent.toFloat(),
                                onValueChange = { onConfigChange(config.copy(opacityPercent = (it / 5f).roundToInt() * 5)) },
                                valueRange = 60f..100f,
                                steps = 7,
                            )

                            HorizontalDivider()
                            Text("Bordes y densidad", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                WidgetCorner.entries.forEach { c ->
                                    FilterChip(
                                        selected = config.corner == c,
                                        onClick = { onConfigChange(config.copy(corner = c)) },
                                        modifier = Modifier.weight(1f),
                                        label = { Text(c.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    )
                                }
                            }
                            if (config.modular) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    WidgetDensity.entries.forEach { d ->
                                        FilterChip(
                                            selected = config.density == d,
                                            onClick = { onConfigChange(config.copy(density = d)) },
                                            modifier = Modifier.weight(1f),
                                            label = { Text(d.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Theme picker (all 26 palettes + "Seguir tema de la app")
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Paleta de color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            FilterChip(
                                selected = config.theme == "auto",
                                onClick = { onConfigChange(config.copy(theme = "auto")) },
                                label = { Text("✨ Seguir el tema de la app (${appearance.palette.label})") },
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val opts: List<Pair<ThemeMode?, String>> = listOf(
                                    null to "Todos",
                                    ThemeMode.SYSTEM to "Sistema",
                                    ThemeMode.LIGHT to "Claros",
                                    ThemeMode.DARK to "Oscuros",
                                )
                                opts.forEach { (m, label) ->
                                    val active = themeModeFilter == m
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .selectable(active, role = Role.Tab) { themeModeFilter = m },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Box(Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            val palettes = if (themeModeFilter == null) Palette.entries else Palette.entries.filter { it.mode == themeModeFilter }
                            palettes.chunked(2).forEach { pair ->
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { p ->
                                        val selected = config.theme == p.key
                                        val shape = RoundedCornerShape(12.dp)
                                        Row(
                                            Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(p.soft, shape)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) p.primary else p.ink.copy(alpha = 0.14f),
                                                    shape = shape,
                                                )
                                                .selectable(selected, role = Role.RadioButton) { onConfigChange(config.copy(theme = p.key)) }
                                                .padding(horizontal = 9.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(Modifier.size(12.dp).background(p.primary, CircleShape))
                                            Text(
                                                p.label,
                                                Modifier.weight(1f),
                                                color = p.ink,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (selected) {
                                                Icon(Icons.Default.Check, null, tint = p.primary, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom sticky Save / Pin CTA
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Button(
                    onClick = {
                        val finalConfig = if (!config.modular && chosenSingle != null) {
                            config.copy(selectedIds = setOf(chosenSingle.id.toString()))
                        } else config
                        onSave(finalConfig)
                    },
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(primaryButtonLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked, null)
    }
}

@Composable
private fun WidgetLivePreview(
    config: WidgetConfig,
    stats: List<HabitStats>,
    today: Long,
    hearts: Boolean,
    appPalette: Palette,
    previewSize: PreviewSize,
) {
    val colors = WidgetColors(config.theme, config.style, appPalette, config.opacityPercent)
    val nowMinutes = remember { LocalTime.now().let { it.hour * 60 + it.minute } }

    // Provide realistic sample data when the user has 0 habits so preview still shines
    val previewStats = remember(stats, today) {
        if (stats.isNotEmpty()) stats
        else {
            val h1 = Habit(101, "Beber agua", "💧", 0xFF3F7CAC, target = 8, unit = "vasos", createdAt = today - 6)
            val h2 = Habit(102, "Leer 20 min", "📖", 0xFF2E7D6B, target = 1, createdAt = today - 6)
            val h3 = Habit(103, "Café", "☕", 0xFFD9822B, target = 2, goalType = GoalType.MAXIMUM, unit = "tazas", createdAt = today - 6, trackTimes = true)
            listOf(
                computeStats(h1, listOf(Entry(101, today - 1, 8), Entry(101, today, 5)), today),
                computeStats(h2, listOf(Entry(102, today - 2, 1), Entry(102, today - 1, 1), Entry(102, today, 1)), today),
                computeStats(h3, listOf(Entry(103, today - 1, 0), Entry(103, today, 1, eventTimes = listOf((nowMinutes - 140).coerceAtLeast(30)))), today),
            )
        }
    }
    val statsById = remember(previewStats) { previewStats.associateBy { it.progress.habit.id } }

    val compactW = previewSize == PreviewSize.SMALL
    val pad = when (config.density) {
        WidgetDensity.COMPACT -> 8.dp
        WidgetDensity.NORMAL -> 11.dp
        WidgetDensity.COMFY -> 14.dp
    }
    val gap = when (config.density) {
        WidgetDensity.COMPACT -> 5.dp
        WidgetDensity.NORMAL -> 7.dp
        WidgetDensity.COMFY -> 10.dp
    }

    Box(
        Modifier
            .width(previewSize.widthDp.dp)
            .clip(RoundedCornerShape(config.corner.dp.dp))
            .background(colors.background)
            .padding(pad),
    ) {
        if (!config.modular) {
            val chosen = previewStats.firstOrNull {
                config.selectedIds?.contains(it.progress.habit.id.toString()) == true &&
                    config.metric.supports(it.progress.habit.goalType)
            } ?: previewStats.firstOrNull { config.metric.supports(it.progress.habit.goalType) } ?: previewStats.first()
            Column(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "${chosen.progress.habit.emoji} ${chosen.progress.habit.name}",
                    color = colors.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (config.metric == Metric.COUNTER) chosen.progress.counter() else config.metric.value(chosen, hearts),
                    color = colors.accent,
                    fontSize = if (config.metric == Metric.WEEK) 16.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(config.metric.caption(chosen), color = colors.ink.copy(alpha = 0.85f), fontSize = 11.sp)
            }
            return@Box
        }

        val visibleHabits = previewStats
            .map { it.progress.habit }
            .inGroup(config.group)
            .filter { h ->
                (config.selectedIds == null || stats.isEmpty() || h.id.toString() in config.selectedIds) &&
                    h.isScheduledOn(today) && !h.isPausedOn(today)
            }
        val rows = visibleHabits.mapNotNull { statsById[it.id]?.progress }
        val displayRows = (if (config.onlyPending) rows.filter { !it.doneToday } else rows).take(if (previewSize == PreviewSize.LARGE) 4 else 3)

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            if (WidgetBlock.HEADER !in config.blocks) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        config.customTitle.ifBlank { config.group?.ifEmpty { "Sin grupo" } ?: "Día a Día" },
                        Modifier.weight(1f),
                        color = colors.ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Surface(shape = RoundedCornerShape(10.dp), color = colors.chipBg) {
                        Text("⚙", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = colors.chipInk, fontSize = 10.sp)
                    }
                }
            }

            config.blocks.forEach { block ->
                when (block) {
                    WidgetBlock.HEADER -> {
                        val done = rows.count { it.doneToday }
                        val total = rows.size
                        val fraction = if (total == 0) 0f else done.toFloat() / total
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!compactW && total > 0) {
                                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                    Canvas(Modifier.fillMaxSize()) {
                                        drawCircle(colors.accent.copy(alpha = 0.22f), style = Stroke(width = 4.dp.toPx()))
                                        drawArc(
                                            colors.accent,
                                            startAngle = -90f,
                                            sweepAngle = 360f * fraction,
                                            useCenter = false,
                                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                        )
                                    }
                                    Text("${(fraction * 100).roundToInt()}%", color = colors.ink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    config.customTitle.ifBlank { config.group?.ifEmpty { "Sin grupo" } ?: "Hoy" },
                                    color = colors.ink,
                                    fontSize = if (compactW) 13.sp else 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (total == 0) "Sin hábitos hoy" else if (done == total) "Todo al día ✨" else "$done de $total completados",
                                    color = colors.ink.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                            }
                            Surface(shape = RoundedCornerShape(12.dp), color = colors.chipBg) {
                                Text(
                                    if (compactW) "⚙" else "Editar",
                                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    color = colors.chipInk,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    WidgetBlock.KPI -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            config.kpis.take(3).forEach { kpi ->
                                val v = computeWidgetKpi(kpi, previewStats, today, nowMinutes)
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.chipBg)
                                        .padding(vertical = 5.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("${v.emoji} ${v.value}", color = colors.chipInk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(v.label, color = colors.chipInk.copy(alpha = 0.8f), fontSize = 9.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    WidgetBlock.WEEK -> {
                        val cells = computeWidgetWeekCells(previewStats, config.weekHabitId, today, hearts)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.chipBg)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                        ) {
                            cells.forEach { cell ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        cell.letter,
                                        color = colors.chipInk,
                                        fontSize = 9.sp,
                                        fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    Text(
                                        cell.symbol,
                                        color = if (cell.done) colors.accent else colors.chipInk,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    WidgetBlock.GARDEN -> {
                        val watered = rows.count { it.doneToday }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.chipBg)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (rows.isNotEmpty() && watered == rows.size) "✨ Jardín en armonía ($watered/${rows.size})"
                                else "🌿 Jardín · $watered de ${rows.size} regadas hoy",
                                Modifier.weight(1f),
                                color = colors.chipInk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text("Abrir ›", color = colors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    WidgetBlock.HABITS -> {
                        if (displayRows.isEmpty()) {
                            Text(
                                if (config.onlyPending && rows.isNotEmpty()) "✨ Todo completado hoy" else "Sin hábitos visibles",
                                color = colors.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                displayRows.forEach { p ->
                                    PreviewHabitRow(
                                        p = p,
                                        colors = colors,
                                        compact = compactW || config.density == WidgetDensity.COMPACT,
                                        showProgressBar = config.showProgressBar,
                                        elapsed = if (config.showElapsed && p.habit.tracksEventTimes) {
                                            statsById[p.habit.id]
                                                ?.timingSummary(today, nowMinutes)
                                                ?.minutesSinceLast
                                                ?.let { "🕒 ${formatDurationMinutes(it)}" }
                                        } else null,
                                    )
                                }
                            }
                        }
                    }

                    WidgetBlock.ACTIONS -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            config.actions.take(4).forEach { act ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.chipBg)
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (compactW && config.actions.size >= 3) act.emoji else "${act.emoji} ${act.label}",
                                        color = colors.chipInk,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    WidgetBlock.QUOTE -> {
                        Text(
                            quoteFor(today),
                            color = colors.ink.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHabitRow(
    p: Progress,
    colors: WidgetColors,
    compact: Boolean,
    showProgressBar: Boolean,
    elapsed: String?,
) {
    val limit = p.habit.goalType == GoalType.MAXIMUM
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(horizontal = 8.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "${p.habit.emoji} ${p.habit.name}",
                color = colors.cardInk,
                fontSize = if (compact) 11.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val tail = if (elapsed != null) " · $elapsed" else ""
            Text(
                "${p.counter()}$tail",
                color = if (p.exceeded) colors.warning else colors.cardInk.copy(alpha = 0.8f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showProgressBar && !limit) {
                LinearProgressIndicator(
                    progress = { (p.value.toFloat() / p.target).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = colors.button,
                    trackColor = colors.secondary,
                )
            }
        }
        val btnSize = if (compact) 22.dp else 26.dp
        Box(Modifier.size(btnSize).clip(CircleShape).background(colors.secondary), contentAlignment = Alignment.Center) {
            Text(if (p.canConfirm) "0" else "−", color = colors.cardInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.size(btnSize).clip(CircleShape).background(colors.button), contentAlignment = Alignment.Center) {
            Text("+", color = colors.buttonInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
