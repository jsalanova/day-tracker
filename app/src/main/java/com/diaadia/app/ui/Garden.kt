package com.diaadia.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import com.diaadia.app.widget.GardenWidget
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Mood
import com.diaadia.app.logic.Badge
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenBloom
import com.diaadia.app.logic.GardenCompanion
import com.diaadia.app.logic.GardenDecor
import com.diaadia.app.logic.GardenPostcardExporter
import com.diaadia.app.logic.GardenSeason
import com.diaadia.app.logic.GardenSoundEngine
import com.diaadia.app.logic.GardenStructure
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.HabitPlantSpecies
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.PlantSpecies
import com.diaadia.app.logic.PlantStage
import com.diaadia.app.logic.PotStyle
import com.diaadia.app.logic.buildJapaneseGardenState
import com.diaadia.app.logic.computeTamagotchiStatus
import com.diaadia.app.logic.gardenTotalPoints
import com.diaadia.app.logic.lunarPhaseForDay
import com.diaadia.app.logic.plant
import com.diaadia.app.logic.resolvedRpgAttribute

internal fun Context.gardenStyle(): GardenStyle {
    val prefs = getSharedPreferences("garden_style", Context.MODE_PRIVATE)
    return GardenStyle(
        species = PlantSpecies.entries.firstOrNull { it.name == prefs.getString("species", null) } ?: PlantSpecies.CLASSIC,
        pot = PotStyle.entries.firstOrNull { it.name == prefs.getString("pot", null) } ?: PotStyle.ACCENT,
        decor = GardenDecor.entries.firstOrNull { it.name == prefs.getString("decor", null) } ?: GardenDecor.NONE,
        backdrop = GardenBackdrop.entries.firstOrNull { it.name == prefs.getString("backdrop", null) } ?: GardenBackdrop.AUTO,
        season = GardenSeason.entries.firstOrNull { it.name == prefs.getString("season", null) } ?: GardenSeason.SPRING,
        companion = GardenCompanion.entries.firstOrNull { it.name == prefs.getString("companion", null) } ?: GardenCompanion.NONE,
        structure = GardenStructure.entries.firstOrNull { it.name == prefs.getString("structure", null) } ?: GardenStructure.NONE,
        syncMoodWeather = prefs.getBoolean("syncMoodWeather", true),
    )
}

internal fun Context.saveGardenStyle(style: GardenStyle): Boolean =
    getSharedPreferences("garden_style", Context.MODE_PRIVATE).edit()
        .putString("species", style.species.name)
        .putString("pot", style.pot.name)
        .putString("decor", style.decor.name)
        .putString("backdrop", style.backdrop.name)
        .putString("season", style.season.name)
        .putString("companion", style.companion.name)
        .putString("structure", style.structure.name)
        .putBoolean("syncMoodWeather", style.syncMoodWeather)
        .commit()

internal fun Context.observeGardenStyle() = callbackFlow {
    val prefs = getSharedPreferences("garden_style", Context.MODE_PRIVATE)
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(gardenStyle()) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(gardenStyle())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

internal val PlantStage.label get() = when (this) {
    PlantStage.SEED -> "Semilla"
    PlantStage.SPROUT -> "Brote"
    PlantStage.LEAVES -> "Hojas"
    PlantStage.STEM -> "Tallo"
    PlantStage.BUD -> "Capullo"
    PlantStage.OPENING -> "Pétalos"
    PlantStage.FLOWER -> "Flor"
    PlantStage.TWINS -> "Dúo floral"
    PlantStage.BOUQUET -> "Ramo"
    PlantStage.MEADOW -> "Pradera"
    PlantStage.BUTTERFLY -> "Mariposa"
    PlantStage.SWARM -> "Mariposas"
    PlantStage.GOLDEN -> "Jardín dorado"
    PlantStage.STARRY -> "Jardín estelar"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Garden(
    stats: Collection<HabitStats>,
    modifier: Modifier,
    open: (Long) -> Unit,
    add: () -> Unit,
    archivedStats: Collection<HabitStats> = emptyList(),
    badges: List<Badge> = emptyList(),
    onBadges: (() -> Unit)? = null,
    onWater: ((Habit, Int) -> Unit)? = null,
    today: Long = java.time.LocalDate.now().toEpochDay(),
    todayMood: Mood? = null,
    moodLocked: Boolean = false,
    vacationPaused: Boolean = false,
    sealedCapsules: Int = 0,
    readyCapsules: Int = 0,
    onOpenJournal: (() -> Unit)? = null,
    onOpenCapsules: (() -> Unit)? = null,
    onOpenMoment: (() -> Unit)? = null,
    heroName: String = "Aventurero",
    heroAvatar: String = "🧙",
    heroLevel: Int = 1,
    heroClass: String = "Aventurero",
    pauseCount: Int = 0,
    onOpenHero: (() -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    val activityContext = LocalContext.current
    val scope = rememberCoroutineScope()
    val style by remember(context) { context.observeGardenStyle() }.collectAsState(remember(context) { context.gardenStyle() })
    val habitSpecies by remember(context) { context.observeHabitPlantSpecies() }.collectAsState(remember(context) { context.allHabitPlantSpecies() })
    val plantOrder by remember(context) { context.observeGardenPlantOrder() }.collectAsState(remember(context) { context.gardenPlantOrder() })
    var audioEnabled by remember { mutableStateOf(context.gardenAudioEnabled()) }
    var careCount by remember(today) { mutableIntStateOf(context.gardenCareCountToday(today)) }
    var onlyPending by rememberSaveable { mutableStateOf(false) }
    var gallery by rememberSaveable { mutableStateOf(false) }
    var customizing by rememberSaveable { mutableStateOf(false) }
    var zenMode by rememberSaveable { mutableStateOf(false) }
    var bloomsExpanded by rememberSaveable { mutableStateOf(false) }
    val rawStatsList = remember(stats, plantOrder) {
        val list = stats.toList()
        if (plantOrder.isEmpty()) list
        else {
            val rank = plantOrder.withIndex().associate { it.value to it.index }
            list.sortedWith(compareBy({ rank[it.progress.habit.id] ?: Int.MAX_VALUE }, { it.progress.habit.id }))
        }
    }
    val statsList = remember(rawStatsList, onlyPending, today) {
        if (!onlyPending) rawStatsList
        else rawStatsList.filter { !it.progress.doneToday && it.progress.habit.weekdays.includes(today) }.ifEmpty { rawStatsList }
    }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedItem = statsList.firstOrNull { it.progress.habit.id == selectedId } ?: statsList.firstOrNull()
    val totalPoints = remember(stats, archivedStats) { (stats + archivedStats).gardenTotalPoints() }
    val activeHabitsWithProgress = remember(rawStatsList) { rawStatsList.count { it.successes > 0 } }
    val gardenState = remember(badges, totalPoints, heroLevel, activeHabitsWithProgress, pauseCount) {
        buildJapaneseGardenState(badges, totalPoints, heroLevel, activeHabitsWithProgress, pauseCount)
    }
    val activeToday = remember(rawStatsList, today) { rawStatsList.filter { it.progress.habit.weekdays.includes(today) } }
    val wateredToday = remember(activeToday) { activeToday.count { it.progress.doneToday } }
    val pendingTodayCount = (activeToday.size - wateredToday).coerceAtLeast(0)
    val allDoneToday = !vacationPaused && activeToday.isNotEmpty() && wateredToday == activeToday.size
    val effectiveBackdrop = style.backdrop.resolveForHour(java.time.LocalTime.now().hour)
    val isNightNow = effectiveBackdrop == GardenBackdrop.NIGHT
    val isRainNow = style.syncMoodWeather && (todayMood == Mood.LOW || todayMood == Mood.VERY_LOW)
    val companionDisplayName = when {
        style.companion == GardenCompanion.KITSUNE || (style.companion == GardenCompanion.NONE && GardenBloom.KITSUNE_SPIRIT in gardenState.blooms) -> "Kitsune"
        style.companion != GardenCompanion.NONE -> style.companion.label
        else -> "Tu estanque"
    }
    val tamagotchi = remember(wateredToday, activeToday.size, careCount, companionDisplayName, isNightNow) {
        computeTamagotchiStatus(wateredToday, activeToday.size, careCount, companionDisplayName, isNightNow)
    }
    val lunarPhase = remember(today) { lunarPhaseForDay(today) }

    LaunchedEffect(audioEnabled, isRainNow) {
        if (audioEnabled) GardenSoundEngine.startAmbient(scope, isRainNow)
        else GardenSoundEngine.stopAmbient()
    }
    DisposableEffect(Unit) {
        onDispose { GardenSoundEngine.stopAmbient() }
    }

    fun toggleAudio() {
        val next = !audioEnabled
        audioEnabled = next
        context.saveGardenAudioEnabled(next)
    }

    var wateringHabitId by remember { mutableStateOf<Long?>(null) }
    var wateringSeq by remember { mutableIntStateOf(0) }

    if (gallery) StageGallery(style) { gallery = false }
    if (zenMode) {
        ZenGardenFullscreenDialog(
            stats = rawStatsList,
            gardenState = gardenState,
            style = style,
            habitSpecies = habitSpecies,
            todayMood = todayMood,
            vacationPaused = vacationPaused,
            allDoneToday = allDoneToday,
            heroAvatar = heroAvatar,
            heroLevel = heroLevel,
            audioEnabled = audioEnabled,
            onToggleAudio = ::toggleAudio,
            onDismiss = { zenMode = false },
        )
    }
    if (customizing) {
        GardenCustomizerDialog(style, totalPoints, dismiss = { customizing = false }) { updated ->
            context.saveGardenStyle(updated)
            scope.launch { GardenWidget().updateAll(context) }
            customizing = false
        }
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Mi jardín", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                            Text(
                                when {
                                    vacationPaused -> "De vacaciones · El jardín descansa contigo"
                                    allDoneToday -> "✨ Jardín en armonía hoy · Todo regado"
                                    activeToday.isNotEmpty() -> "Hoy: $wateredToday de ${activeToday.size} plantas regadas"
                                    else -> "Toca una planta o el estanque japonés"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (allDoneToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (statsList.isEmpty()) {
                            Button(add) { Text("Nuevo hábito") }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilledTonalButton({ customizing = true }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                            modifier = Modifier.heightIn(min = 34.dp)) {
                            Text("Personalizar", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton({ gallery = true }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                            modifier = Modifier.heightIn(min = 34.dp)) {
                            Text("Ver niveles", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        if (onBadges != null) {
                            OutlinedButton(onBadges, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                                modifier = Modifier.heightIn(min = 34.dp)) {
                                Text("🏆 ${gardenState.unlockedBadges}/${gardenState.totalBadges}", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                        if (onOpenMoment != null) {
                            OutlinedButton(onOpenMoment, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                                modifier = Modifier.heightIn(min = 34.dp)) {
                                Text("🫁 Respirar", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            item {
                JapaneseGardenScene(
                    stats = statsList,
                    gardenState = gardenState,
                    style = style,
                    selectedHabitId = selectedItem?.progress?.habit?.id,
                    onSelectHabit = { selectedId = it },
                    todayMood = todayMood,
                    vacationPaused = vacationPaused,
                    allDoneToday = allDoneToday,
                    wateringHabitId = wateringHabitId,
                    wateringSeq = wateringSeq,
                    sealedCapsules = sealedCapsules,
                    readyCapsules = readyCapsules,
                    onOpenCapsules = onOpenCapsules,
                    habitSpecies = habitSpecies,
                    onQuickWater = if (onWater != null) { id ->
                        val target = statsList.firstOrNull { it.progress.habit.id == id }?.progress
                        if (target != null) {
                            val delta = if (target.canConfirm) 0 else target.habit.effectiveStep
                            onWater(target.habit, delta)
                            wateringHabitId = id
                            wateringSeq++
                        }
                    } else null,
                    heroAvatar = heroAvatar,
                    heroLevel = heroLevel,
                    onOpenHero = onOpenHero,
                    onOpenZenMode = { zenMode = true },
                    audioEnabled = audioEnabled,
                    onToggleAudio = ::toggleAudio,
                    onCareInteraction = { careCount = context.incrementGardenCareToday(today) },
                    onSharePostcard = {
                        runCatching {
                            val uri = GardenPostcardExporter.createPostcardUri(
                                context = activityContext,
                                style = style,
                                gardenState = gardenState,
                                stats = statsList,
                                wateredToday = wateredToday,
                                activeToday = activeToday.size,
                                heroName = heroName,
                                heroAvatar = heroAvatar,
                                heroLevel = heroLevel,
                                heroClass = heroClass,
                                today = today,
                            )
                            GardenPostcardExporter.sharePostcard(activityContext, uri)
                        }
                    },
                )
            }

            // Tamagotchi Living Companion Mood Bar (compact & cozy!)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(tamagotchi.emoji, style = MaterialTheme.typography.titleLarge)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tamagotchi.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                if (isNightNow) {
                                    Text(
                                        "· ${lunarPhase.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                tamagotchi.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LinearProgressIndicator(
                                progress = { tamagotchi.happiness },
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                drawStopIndicator = {},
                            )
                        }
                        if (pendingTodayCount > 0) {
                            FilterChip(
                                selected = onlyPending,
                                onClick = { onlyPending = !onlyPending },
                                label = { Text("💧 $pendingTodayCount", maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
            }

            // Live app-integration strip: Diario mood weather + Time Capsules shortcut
            if (!moodLocked && (onOpenJournal != null || (readyCapsules > 0 && onOpenCapsules != null))) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onOpenJournal != null) {
                            item {
                                val label = when (todayMood) {
                                    Mood.GREAT -> "😄 Clima radiante · Diario"
                                    Mood.GOOD -> "🙂 Brisa serena · Diario"
                                    Mood.NEUTRAL -> "😐 Tarde tranquila · Diario"
                                    Mood.LOW -> "🌧️ Lluvia zen suave · Diario"
                                    Mood.VERY_LOW -> "🌧️ Lluvia tranquila · Diario"
                                    null -> "🌤️ Registrar ánimo de hoy"
                                }
                                AssistChip(
                                    onClick = onOpenJournal,
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                        if (onOpenCapsules != null && (readyCapsules > 0 || sealedCapsules > 0)) {
                            item {
                                AssistChip(
                                    onClick = onOpenCapsules,
                                    label = {
                                        Text(
                                            if (readyCapsules > 0) "💌 $readyCapsules cápsula lista"
                                            else "🎁 $sealedCapsules en el jardín",
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (statsList.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(statsList, key = { it.progress.habit.id }) { item ->
                            val habit = item.progress.habit
                            val plant = remember(item) { item.plant() }
                            val isSelected = selectedItem?.progress?.habit?.id == habit.id
                            val mark = if (item.progress.doneToday) " ✓" else ""
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedId = habit.id },
                                label = {
                                    Text(
                                        "${habit.emoji} ${habit.name} · N${plant.stage.ordinal + 1}$mark",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            if (selectedItem != null) {
                item(key = "spotlight-${selectedItem.progress.habit.id}") {
                    val habit = selectedItem.progress.habit
                    val p = selectedItem.progress
                    val plant = remember(selectedItem) { selectedItem.plant() }
                    val accent = Color(habit.color)
                    val activeHabitToday = !vacationPaused && habit.weekdays.includes(today)
                    val selectedSpeciesPref = habitSpecies[habit.id] ?: HabitPlantSpecies.AUTO
                    val resolvedSpecies = selectedSpeciesPref.resolve(habit.resolvedRpgAttribute())
                    Card(
                        onClick = { open(habit.id) },
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                RealisticPlantPreview(
                                    stage = plant.stage,
                                    style = style,
                                    modifier = Modifier.size(76.dp),
                                    habitSpecies = resolvedSpecies,
                                    habitColor = accent,
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "${habit.emoji} ${habit.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "Nivel ${plant.stage.ordinal + 1} · ${plant.stage.label}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    val balance = if (plant.lost > 0) " (${plant.points + plant.lost} − ${plant.lost})" else ""
                                    Text(
                                        "${plant.points} ${if (plant.points == 1) "punto" else "puntos"}$balance",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    LinearProgressIndicator(
                                        progress = { plant.progress },
                                        color = accent,
                                        modifier = Modifier.fillMaxWidth().height(6.dp),
                                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                                        drawStopIndicator = {},
                                    )
                                    val next = plant.next
                                    Text(
                                        when {
                                            next == null -> "En plena floración"
                                            next.threshold == 1 -> "Brote al primer punto"
                                            else -> "${next.label} a los ${next.threshold} pts"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (onWater != null && activeHabitToday) {
                                    if (p.canConfirm) {
                                        Button(
                                            onClick = {
                                                onWater(habit, 0)
                                                wateringHabitId = habit.id
                                                wateringSeq++
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text("💧 Confirmar 0 hoy", maxLines = 1, softWrap = false)
                                        }
                                    } else if (habit.goalType == GoalType.MAXIMUM) {
                                        FilledTonalButton(
                                            onClick = { onWater(habit, 1) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text("+1 (${p.value}/${p.target})", maxLines = 1, softWrap = false)
                                        }
                                    } else {
                                        val buttonLabel = when {
                                            p.doneToday && p.target == 1 -> "✓ Regada hoy"
                                            p.doneToday -> "💧 +1 (${p.value}/${p.target})"
                                            p.target == 1 -> "💧 Regar hoy"
                                            else -> "💧 Regar (+1 · ${p.value}/${p.target})"
                                        }
                                        if (p.doneToday && p.target == 1) {
                                            FilledTonalButton(
                                                onClick = { open(habit.id) },
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Text(buttonLabel, maxLines = 1, softWrap = false)
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    onWater(habit, 1)
                                                    wateringHabitId = habit.id
                                                    wateringSeq++
                                                },
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Text(buttonLabel, maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { open(habit.id) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text("Historial →", maxLines = 1, softWrap = false)
                                }
                            }
                            HorizontalDivider()
                            val currentIdx = rawStatsList.indexOfFirst { it.progress.habit.id == habit.id }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "🌱 Especie (${resolvedSpecies.emoji} ${resolvedSpecies.label})",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (rawStatsList.size > 1 && currentIdx >= 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            OutlinedButton(
                                                enabled = currentIdx > 0,
                                                onClick = {
                                                    val ids = rawStatsList.map { it.progress.habit.id }.toMutableList()
                                                    val moved = ids.removeAt(currentIdx)
                                                    ids.add(currentIdx - 1, moved)
                                                    context.saveGardenPlantOrder(ids)
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.heightIn(min = 28.dp),
                                            ) { Text("◀", style = MaterialTheme.typography.labelSmall) }
                                            OutlinedButton(
                                                enabled = currentIdx < rawStatsList.lastIndex,
                                                onClick = {
                                                    val ids = rawStatsList.map { it.progress.habit.id }.toMutableList()
                                                    val moved = ids.removeAt(currentIdx)
                                                    ids.add(currentIdx + 1, moved)
                                                    context.saveGardenPlantOrder(ids)
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.heightIn(min = 28.dp),
                                            ) { Text("▶", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(HabitPlantSpecies.entries) { sp ->
                                        FilterChip(
                                            selected = selectedSpeciesPref == sp,
                                            onClick = { context.saveHabitPlantSpecies(habit.id, sp) },
                                            label = { Text("${sp.emoji} ${sp.label}", maxLines = 1, softWrap = false) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Logros floreciendo en tu jardín",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${gardenState.blooms.size} de ${GardenBloom.entries.size} elementos activos · ${gardenState.koiCount} koi en el estanque",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton({ bloomsExpanded = !bloomsExpanded }) {
                                Text(if (bloomsExpanded) "Ocultar" else "Ver todos", maxLines = 1, softWrap = false)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GardenBloom.entries.forEach { bloom ->
                                val active = bloom in gardenState.blooms
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.alpha(if (active) 1f else 0.65f),
                                ) {
                                    Text(
                                        "${if (active) bloom.emoji else "🔒"} ${bloom.title}",
                                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        if (bloomsExpanded) {
                            HorizontalDivider()
                            GardenBloom.entries.forEach { bloom ->
                                val active = bloom in gardenState.blooms
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(if (active) bloom.emoji else "🔒", style = MaterialTheme.typography.titleMedium)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            bloom.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            if (active) "Floreciendo en tu jardín" else "Cómo desbloquear: ${bloom.unlockHint}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cómo funciona el jardín", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Cada objetivo cumplido suma 1 punto y cada 3 incumplimientos restan 1 punto a esa planta (nunca bajas de cero). Toca el agua (o doble toque para alimentar a los koi), sacude el cerezo, enciende la linterna Tōrō o acaricia a tu acompañante.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(add) { Text("+ Plantar otro hábito") }
                }
            }
        }
    }
}

@Composable
private fun StageGallery(style: GardenStyle, close: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text("Evolución del jardín") }, text = {
        LazyVerticalGrid(GridCells.Fixed(2), Modifier.heightIn(max = 440.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Cada planta crece con sus puntos. Si baja de nivel, puedes volver a recuperarlo.")
            }
            items(PlantStage.entries) { stage ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RealisticPlantPreview(stage, style, Modifier.size(96.dp))
                    Text("${stage.ordinal + 1}. ${stage.label}", style = MaterialTheme.typography.labelLarge)
                    Text(if (stage.threshold == 1) "1 punto" else "${stage.threshold} puntos",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }, confirmButton = { TextButton(close) { Text("Cerrar") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GardenCustomizerDialog(
    initial: GardenStyle,
    totalPoints: Int,
    dismiss: () -> Unit,
    save: (GardenStyle) -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Personalizar jardín") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GhibliMiniPreview(draft)
                Text(
                    "$totalPoints ${if (totalPoints == 1) "punto acumulado" else "puntos acumulados"} · Los estilos se desbloquean al sumar objetivos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StyleSection("Estación", GardenSeason.entries, draft.season, totalPoints, { it.label }, { it.requiredPoints }) {
                    draft = draft.copy(season = it)
                }
                StyleSection("Hora del día", GardenBackdrop.entries, draft.backdrop, totalPoints, { it.label }, { it.requiredPoints }) {
                    draft = draft.copy(backdrop = it)
                }
                StyleSection("Estructura zen", GardenStructure.entries, draft.structure, totalPoints, { it.label }, { it.requiredPoints }) {
                    draft = draft.copy(structure = it)
                }
                StyleSection("Compañero del jardín", GardenCompanion.entries, draft.companion, totalPoints, { it.label }, { it.requiredPoints }) {
                    draft = draft.copy(companion = it)
                }
                StyleSection("Tono de flora", PlantSpecies.entries, draft.species, totalPoints, { it.label }, { it.requiredPoints }) {
                    draft = draft.copy(species = it)
                }
                StyleSection("Borde del jardín", PotStyle.entries, draft.pot, totalPoints, { it.label }, { it.requiredPoints }) {
                    draft = draft.copy(pot = it)
                }
                StyleSection("Atmósfera mágica", GardenDecor.entries, draft.decor, totalPoints, { it.label }, { it.requiredPoints }) {
                    draft = draft.copy(decor = it)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Clima según mi diario", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Días difíciles traen una lluvia zen suave; días geniales suman sol y destellos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(draft.syncMoodWeather, { draft = draft.copy(syncMoodWeather = it) })
                }
            }
        },
        confirmButton = { Button({ save(draft) }) { Text("Aplicar") } },
        dismissButton = { TextButton(dismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> StyleSection(
    title: String,
    options: List<T>,
    selected: T,
    totalPoints: Int,
    label: (T) -> String,
    requiredPoints: (T) -> Int,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            options.forEach { option ->
                val need = requiredPoints(option)
                val unlocked = totalPoints >= need || option == selected
                FilterChip(
                    selected = option == selected,
                    onClick = { if (unlocked) onSelect(option) },
                    enabled = unlocked,
                    label = { Text(if (unlocked) label(option) else "🔒 ${label(option)} ($need)") },
                )
            }
        }
    }
}

@Composable
fun GardenIcon() {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            drawLine(tint, Offset(12f, 21f), Offset(12f, 10f), 2f, StrokeCap.Round)
            drawOval(tint, Offset(3f, 9f), Size(9f, 7f))
            drawOval(tint, Offset(12f, 4f), Size(9f, 8f))
        }
    }
}

@Composable
private fun PlantArt(
    stage: PlantStage,
    accent: Color,
    style: GardenStyle = GardenStyle(),
    modifier: Modifier = Modifier.height(148.dp),
) {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val backdrop = lerp(surface, accent, .22f)
    Canvas(modifier.fillMaxWidth()) {
        val factor = size.minDimension / 140f
        translate(center.x - 70f * factor, center.y - 70f * factor) {
            scale(factor, pivot = Offset.Zero) {
                val (skyTop, skyBottom) = when {
                    (stage == PlantStage.STARRY && style.backdrop == GardenBackdrop.AUTO) || style.backdrop == GardenBackdrop.NIGHT ->
                        Color(0xFF2B2956) to Color(0xFF47427A)
                    style.backdrop == GardenBackdrop.DAWN ->
                        Color(0xFFFFD6C2) to Color(0xFFFFF0E4)
                    style.backdrop == GardenBackdrop.MEADOW ->
                        Color(0xFFCDE9F8) to Color(0xFFDFF3DA)
                    style.backdrop == GardenBackdrop.SUNSET ->
                        Color(0xFFE7B8D6) to Color(0xFFFFDCB6)
                    else -> backdrop to surface
                }
                drawCircle(Brush.verticalGradient(listOf(skyTop, skyBottom), 0f, 142f), 68f, Offset(70f, 70f))
                drawCircle(skyTop, 67f, Offset(70f, 70f), style = Stroke(1f))
                if (style.backdrop == GardenBackdrop.NIGHT) {
                    drawCircle(Color(0xFFFFF3B0), 9f, Offset(102f, 28f))
                    drawCircle(skyTop, 8f, Offset(106f, 25f))
                }
                if (style.decor == GardenDecor.RAINBOW) {
                    listOf(Color(0xFFF39C9C), Color(0xFFF8CB8A), Color(0xFF9CD6A5), Color(0xFF98C3EC)).forEachIndexed { idx, tint ->
                        val inset = 14f + idx * 4.5f
                        drawArc(tint.copy(alpha = 0.55f), 195f, 150f, false,
                            Offset(inset, inset + 12f), Size(140f - inset * 2f, 100f - inset * 1.4f),
                            style = Stroke(3.6f, cap = StrokeCap.Round))
                    }
                }
                drawOval(accent.copy(alpha = .18f), Offset(30f, 119f), Size(80f, 10f))
                if (stage == PlantStage.STARRY || style.backdrop == GardenBackdrop.NIGHT || style.decor == GardenDecor.SPARKLES) {
                    val starColor = if (style.decor == GardenDecor.SPARKLES && style.backdrop != GardenBackdrop.NIGHT && stage != PlantStage.STARRY)
                        Color(0xFFF4C553) else Color.White
                    for (at in listOf(Offset(36f, 21f), Offset(99f, 16f), Offset(124f, 72f), Offset(15f, 71f))) {
                        repeat(4) { rotate(45f * it, at) { drawLine(starColor, at - Offset(0f, 4.5f), at + Offset(0f, 4.5f), 1.4f) } }
                    }
                }
                if (style.decor == GardenDecor.FIREFLIES) {
                    for (at in listOf(Offset(26f, 46f), Offset(114f, 42f), Offset(30f, 78f), Offset(112f, 74f), Offset(70f, 15f))) {
                        drawCircle(Color(0xFFFFE57F).copy(alpha = 0.35f), 6f, at)
                        drawCircle(Color(0xFFFFF8C4), 2.4f, at)
                    }
                }
                drawHabitPlantInGarden(stage, accent, style, includePebbles = style.decor == GardenDecor.PEBBLES)
            }
        }
    }
}

internal fun DrawScope.drawHabitPlantInGarden(
    stage: PlantStage,
    accent: Color,
    style: GardenStyle,
    includePebbles: Boolean = false,
) {
    val potColor = when {
        stage >= PlantStage.GOLDEN && style.pot == PotStyle.ACCENT -> Color(0xFFCF8D2B)
        style.pot == PotStyle.TERRACOTTA -> Color(0xFFC46A46)
        style.pot == PotStyle.CERAMIC -> Color(0xFFF0EAE3)
        style.pot == PotStyle.BAMBOO -> Color(0xFFB58C52)
        style.pot == PotStyle.GOLDEN -> Color(0xFFD59B32)
        else -> accent
    }
    pot(potColor, style.pot)
    if (includePebbles) {
        drawOval(Color(0xFFB5A99F), Offset(31f, 118f), Size(14f, 8f))
        drawOval(Color(0xFF9E948C), Offset(93f, 117f), Size(16f, 9f))
        drawOval(Color(0xFFC9BFB6), Offset(42f, 121f), Size(10f, 6f))
    }
    if (stage == PlantStage.SEED) {
        rotate(-30f, Offset(70f, 81f)) {
            drawOval(Color(0xFF91583A), Offset(61f, 75f), Size(18f, 12f))
            drawOval(Color(0xFFE6AF76), Offset(64f, 77f), Size(10f, 3f))
        }
    } else if (style.species == PlantSpecies.CACTUS) {
        val height = when (stage) {
            PlantStage.SPROUT -> 22f
            PlantStage.LEAVES -> 34f
            PlantStage.STEM -> 44f
            else -> 50f
        }
        val cactusGreen = Color(0xFF4B9467)
        drawRoundRect(cactusGreen, Offset(56f, 88f - height), Size(28f, height + 2f), CornerRadius(14f))
        drawLine(Color(0xFF7BC092), Offset(65f, 86f - height + 6f), Offset(65f, 86f), 2f, StrokeCap.Round)
        drawLine(Color(0xFF7BC092), Offset(75f, 86f - height + 6f), Offset(75f, 86f), 2f, StrokeCap.Round)
        if (stage >= PlantStage.LEAVES) {
            drawRoundRect(cactusGreen, Offset(42f, 60f), Size(16f, 11f), CornerRadius(6f))
            drawRoundRect(cactusGreen, Offset(42f, 48f), Size(11f, 20f), CornerRadius(6f))
        }
        if (stage >= PlantStage.STEM) {
            drawRoundRect(cactusGreen, Offset(82f, 56f), Size(16f, 11f), CornerRadius(6f))
            drawRoundRect(cactusGreen, Offset(87f, 44f), Size(11f, 20f), CornerRadius(6f))
        }
        val crown = Offset(70f, 88f - height)
        if (stage == PlantStage.BUD) drawOval(accent, Offset(62f, crown.y - 12f), Size(16f, 16f))
        if (stage == PlantStage.OPENING) speciesBlossom(crown - Offset(0f, 4f), 11f, accent, PlantSpecies.SAKURA)
        if (stage >= PlantStage.TWINS) speciesBlossom(Offset(47f, 47f), 10f, accent, PlantSpecies.SAKURA)
        if (stage >= PlantStage.BOUQUET) speciesBlossom(Offset(92f, 43f), 10f, accent, PlantSpecies.SAKURA)
        if (stage >= PlantStage.BUTTERFLY) butterfly(Offset(105f, 28f), Color(0xFFF4A44E))
        if (stage >= PlantStage.SWARM) butterfly(Offset(35f, 28f), Color(0xFFB581D9))
        if (stage >= PlantStage.FLOWER) speciesBlossom(crown - Offset(0f, 5f), 16f, accent, PlantSpecies.SAKURA)
    } else {
        val top = when (stage) {
            PlantStage.SPROUT -> 69f
            PlantStage.LEAVES -> 54f
            PlantStage.STEM -> 39f
            else -> 34f
        }
        val green = Color(0xFF398460)
        drawLine(green, Offset(70f, 87f), Offset(70f, top), 4f, StrokeCap.Round)
        val leaves = if (stage == PlantStage.SPROUT) 2 else if (stage == PlantStage.LEAVES) 4 else 6
        for (i in 0 until leaves) {
            val base = Offset(70f, 82f - i * 8)
            rotate(if (i % 2 == 0) -60f else 60f, base) {
                translate(base.x, base.y) {
                    drawPath(Path().apply {
                        moveTo(0f, 0f)
                        cubicTo(-13f, -5f, -7f, -19f, 0f, -25f)
                        cubicTo(9f, -15f, 10f, -6f, 0f, 0f)
                    }, if (i % 2 == 0) green else Color(0xFF72AF60))
                    drawLine(Color.White.copy(alpha = .45f), Offset.Zero, Offset(0f, -18f), 1f)
                }
            }
        }
        if (stage == PlantStage.BUD) drawOval(accent, Offset(60f, 20f), Size(20f, 24f))
        if (stage == PlantStage.OPENING) speciesBlossom(Offset(70f, 34f), 12f, accent, style.species)
        if (stage >= PlantStage.TWINS) {
            for (x in listOf(36f, 104f)) {
                if (stage == PlantStage.TWINS && x > 70f) continue
                drawLine(green, Offset(70f, 87f), Offset(x, 51f), 3f)
                speciesBlossom(Offset(x, 51f), 14f, accent, style.species)
            }
        }
        if (stage >= PlantStage.MEADOW) {
            for (x in listOf(29f, 111f)) {
                drawLine(green, Offset(70f, 87f), Offset(x, 76f), 2f)
                speciesBlossom(Offset(x, 76f), 10f, Color(0xFFE57893), style.species)
            }
        }
        if (stage >= PlantStage.BUTTERFLY) butterfly(Offset(105f, 30f), Color(0xFFF4A44E))
        if (stage >= PlantStage.SWARM) butterfly(Offset(36f, 30f), Color(0xFFB581D9))
        if (stage >= PlantStage.FLOWER) speciesBlossom(Offset(70f, 34f), 21f, accent, style.species)
    }
}

private fun DrawScope.pot(color: Color, style: PotStyle = PotStyle.ACCENT) {
    val light = lerp(color, Color.White, .55f)
    drawPath(Path().apply {
        moveTo(43f, 92f); lineTo(97f, 92f); lineTo(91f, 117f)
        quadraticTo(90f, 123f, 84f, 123f); lineTo(56f, 123f)
        quadraticTo(50f, 123f, 49f, 117f); close()
    }, Brush.horizontalGradient(listOf(color, light, color), 42f, 95f))
    drawRoundRect(color, Offset(39f, 87f), Size(62f, 10f), CornerRadius(4f))
    drawLine(light, Offset(44f, 90f), Offset(78f, 90f), 1.5f, StrokeCap.Round)
    when (style) {
        PotStyle.TERRACOTTA -> {
            drawLine(Color(0xFFF5E6D3).copy(alpha = .85f), Offset(47f, 106f), Offset(93f, 106f), 3f)
        }
        PotStyle.CERAMIC -> {
            for (x in listOf(56f, 70f, 84f)) {
                drawCircle(Color(0xFFD68FA5), 2.8f, Offset(x, 108f))
            }
        }
        PotStyle.BAMBOO -> {
            drawLine(Color(0xFF7D5A2E).copy(alpha = .6f), Offset(46f, 103f), Offset(94f, 103f), 1.5f)
            drawLine(Color(0xFF7D5A2E).copy(alpha = .6f), Offset(48f, 113f), Offset(92f, 113f), 1.5f)
        }
        else -> {
            drawPath(Path().apply {
                moveTo(70f, 116f)
                cubicTo(54f, 105f, 66f, 100f, 70f, 106f)
                cubicTo(74f, 100f, 86f, 105f, 70f, 116f)
            }, Color.White.copy(alpha = .88f))
        }
    }
}

private fun DrawScope.butterfly(at: Offset, color: Color) {
    rotate(-20f, at) {
        for (side in listOf(-1f, 1f)) {
            drawCircle(color, 5f, at + Offset(side * 5f, -3f))
            drawCircle(lerp(color, Color.White, .4f), 3.5f, at + Offset(side * 4f, 4f))
        }
        drawLine(Color(0xFF5D4058), at - Offset(0f, 5f), at + Offset(0f, 6f), 2f, StrokeCap.Round)
    }
}

private fun DrawScope.speciesBlossom(at: Offset, radius: Float, color: Color, species: PlantSpecies) {
    when (species) {
        PlantSpecies.TULIP -> {
            drawOval(lerp(color, Color.Black, .08f), at - Offset(radius * .78f, radius * .85f), Size(radius * .85f, radius * 1.45f))
            drawOval(lerp(color, Color.Black, .08f), at - Offset(radius * .07f, radius * .85f), Size(radius * .85f, radius * 1.45f))
            drawOval(lerp(color, Color.White, .22f), at - Offset(radius * .46f, radius * .98f), Size(radius * .92f, radius * 1.55f))
        }
        PlantSpecies.SUNFLOWER -> {
            repeat(12) { i ->
                rotate(i * 30f, at) {
                    drawOval(if (i % 2 == 0) Color(0xFFF6C33B) else Color(0xFFFBD966),
                        at - Offset(radius * .2f, radius * 1.05f), Size(radius * .4f, radius * .8f))
                }
            }
            drawCircle(Color(0xFF6B3E26), radius * .48f, at)
            drawCircle(Color(0xFF8C5636), radius * .32f, at - Offset(radius * .05f, radius * .05f))
        }
        PlantSpecies.SAKURA -> {
            val pink = lerp(color, Color(0xFFFFB7CE), .55f)
            repeat(5) { i ->
                rotate(i * 72f, at) {
                    drawOval(pink, at - Offset(radius * .34f, radius * .96f), Size(radius * .68f, radius * .85f))
                }
            }
            drawCircle(Color(0xFFF6E299), radius * .26f, at)
        }
        else -> blossom(at, radius, color)
    }
}

private fun DrawScope.blossom(at: Offset, radius: Float, color: Color) {
    repeat(8) { i ->
        rotate(i * 45f, at) {
            drawOval(lerp(color, Color.White, if (i % 2 == 0) .12f else .34f),
                at - Offset(radius * .26f, radius), Size(radius * .52f, radius * .83f))
        }
    }
    drawCircle(Color(0xFFE79731), radius * .39f, at)
    drawCircle(Color(0xFFFFDD80), radius * .32f, at)
    drawCircle(Color.White, radius * .09f, at - Offset(radius * .1f, radius * .1f))
}
