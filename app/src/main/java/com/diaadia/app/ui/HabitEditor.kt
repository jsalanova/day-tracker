package com.diaadia.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.DatedLimit
import com.diaadia.app.data.ExercisePlan
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.data.Template
import com.diaadia.app.data.TemplateExtraConfig
import com.diaadia.app.data.TimeOfDay
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.Weekdays
import com.diaadia.app.data.WorkoutPlan
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.parseExtraConfig
import com.diaadia.app.data.parseScaled
import com.diaadia.app.logic.SmartTemplate
import com.diaadia.app.logic.SmartTemplateCatalog
import com.diaadia.app.logic.WorkoutPresets
import com.diaadia.app.logic.canonicalGroup
import com.diaadia.app.logic.formatMinuteOfDay
import com.diaadia.app.logic.groupNames
import com.diaadia.app.logic.resolvedRpgAttribute
import com.diaadia.app.logic.singleEmoji

private val EDITOR_PALETTE = listOf(
    0xFF2E7D6B, 0xFF3F7CAC, 0xFF8E5BB5, 0xFFD9822B, 0xFFC94F6D, 0xFF5B8C2A,
    0xFF607D8B, 0xFF00838F, 0xFF5C6BC0, 0xFFAD5D4E, 0xFFB8860B, 0xFF795548,
)

private val EDITOR_EMOJI_CATEGORIES = listOf(
    "Salud" to listOf("💧", "🥗", "🍎", "😴", "💊", "🦷", "🧴", "🫖", "🌿", "❤️"),
    "Deporte y fuerza" to listOf("🏃", "👟", "🏋️", "💪", "🚴", "🏊", "🤸", "🧗", "⚽", "🧘"),
    "Lectura y mente" to listOf("📖", "📚", "🧠", "✍️", "💻", "🎯", "📝", "🗣️", "🎓", "🕯️"),
    "Rutina y hogar" to listOf("✅", "🌱", "🧹", "🛏️", "🍳", "🧺", "💰", "📅", "☀️", "🌙"),
    "Reducir" to listOf("📱", "📵", "☕", "🍷", "🍺", "🍬", "🚭", "🛒", "🎮", "📺"),
)

private fun suggestedUnitsFor(mode: TrackingMode): List<String> = when (mode) {
    TrackingMode.READING -> listOf("págs", "capítulos", "min", "libros")
    TrackingMode.CARDIO -> listOf("km", "m", "min", "pasos")
    TrackingMode.STRENGTH -> listOf("sesión", "series", "min")
    TrackingMode.STANDARD -> listOf("veces", "min", "L", "ml", "vasos", "ud", "horas")
}

private fun stepOptionsFor(scale: Int): List<Int> = when (scale) {
    10 -> listOf(1, 5, 10, 20, 50) // 0.1, 0.5, 1, 2, 5
    100 -> listOf(25, 50, 100, 250) // 0.25, 0.5, 1, 2.5
    else -> listOf(1, 5, 10, 15, 25, 100, 250)
}

private fun quickAmountsFor(unit: String, scale: Int, reducing: Boolean): List<Int> {
    val u = unit.trim().lowercase()
    return when {
        reducing -> listOf(0, 1, 2, 3, 5).map { it * scale }
        u in listOf("min", "minutos") -> listOf(5, 10, 15, 30, 60).map { it * scale }
        u == "km" -> if (scale == 10) listOf(20, 30, 50, 100) else listOf(2, 5, 10, 15).map { it * scale }
        u in listOf("l", "litros") -> if (scale == 100) listOf(100, 150, 200, 250, 300) else listOf(1, 2, 3).map { it * scale }
        u in listOf("págs", "pags", "páginas") -> listOf(10, 20, 30, 50).map { it * scale }
        u in listOf("capítulos", "capitulos") -> listOf(1, 2, 3, 5).map { it * scale }
        u == "pasos" -> listOf(5000, 8000, 10000, 12000).map { it * scale }
        u == "ml" -> listOf(250, 500, 1000, 2000).map { it * scale }
        u == "vasos" -> listOf(4, 6, 8, 10).map { it * scale }
        else -> listOf(2, 3, 5, 8, 10).map { it * scale }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun EditScreen(vm: HabitViewModel, id: Long?, onDone: () -> Unit, onBack: () -> Unit) {
    val habits by vm.habits.collectAsState()
    val templates by vm.templates.collectAsState()
    val existing = habits.firstOrNull { it.id == id }
    val today = vm.today()

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var group by remember(existing) { mutableStateOf(existing?.groupName.orEmpty()) }
    var reason by remember(existing) { mutableStateOf(existing?.reason.orEmpty()) }
    var emoji by remember(existing) { mutableStateOf(existing?.emoji ?: "✅") }
    var color by remember(existing) { mutableStateOf(existing?.color ?: EDITOR_PALETTE[0]) }
    var rpgAttribute by remember(existing) { mutableStateOf(existing?.rpgAttribute ?: RpgAttribute.AUTO) }
    var mode by remember(existing) { mutableStateOf(existing?.trackingMode ?: TrackingMode.STANDARD) }
    var scale by remember(existing) { mutableIntStateOf(existing?.safeScale ?: 1) }
    var type by remember(existing) { mutableStateOf(existing?.goalType ?: GoalType.MINIMUM) }
    var goal by remember(existing) { mutableIntStateOf(existing?.target ?: 1) }
    var unit by remember(existing) { mutableStateOf(existing?.unit.orEmpty()) }
    var limits by remember(existing) { mutableStateOf(existing?.limits.orEmpty()) }
    var step by remember(existing) { mutableIntStateOf(existing?.effectiveStep ?: 1) }

    var projectName by remember(existing) { mutableStateOf(existing?.projectName.orEmpty()) }
    var projectTargetInput by remember(existing) {
        mutableStateOf(
            existing?.projectTarget?.takeIf { it > 0 }?.let { formatScaled(it, existing.safeScale) }.orEmpty()
        )
    }
    var projectStart by remember(existing) { mutableStateOf(existing?.projectStart ?: 0L) }
    var workoutPlans by remember(existing) { mutableStateOf(existing?.workoutPlans.orEmpty()) }

    val weekdays = existing?.weekdays ?: Weekdays()
    var mask by remember(existing) { mutableIntStateOf(weekdays.mask(today)) }
    var everyNDays by remember(existing) { mutableIntStateOf(existing?.everyNDays ?: 0) }

    var timeOfDay by remember(existing) { mutableStateOf(existing?.timeOfDay ?: TimeOfDay.ANY) }
    var cue by remember(existing) { mutableStateOf(existing?.cue.orEmpty()) }
    var reminderMinutes by remember(existing) { mutableIntStateOf(existing?.reminderMinutes ?: -1) }
    var extraReminders by remember(existing) { mutableStateOf(existing?.extraReminders.orEmpty()) }
    var showNameInReminder by remember(existing) { mutableStateOf(existing?.showNameInReminder ?: false) }

    var subtasks by remember(existing) { mutableStateOf(existing?.subtasks.orEmpty()) }
    var newSubtask by remember { mutableStateOf("") }
    var challengeDays by remember(existing) { mutableIntStateOf(existing?.challengeDays ?: 0) }
    var timerMinutes by remember(existing) { mutableIntStateOf(existing?.timerMinutes ?: 0) }
    var trackTimes by remember(existing) { mutableStateOf(existing?.trackTimes ?: (existing?.goalType == GoalType.MAXIMUM)) }

    var price by remember(existing) {
        mutableStateOf(
            existing?.cents?.takeIf { it > 0 }?.let {
                java.math.BigDecimal.valueOf(it, 2).toPlainString().replace('.', ',')
            }.orEmpty()
        )
    }
    var baseline by remember(existing) { mutableStateOf(existing?.reference?.takeIf { it > 0 }?.toString().orEmpty()) }
    val cents = parseCents(price)
    val reference = if (baseline.isBlank()) 0 else baseline.toIntOrNull()
    var costEnabled by remember(existing) { mutableStateOf(price.isNotEmpty()) }
    val validCost = !costEnabled || (cents != null && cents > 0 && reference != null && reference >= 0)

    val reducing = type == GoalType.MAXIMUM
    val daily = type == GoalType.MINIMUM || type == GoalType.MAXIMUM
    val keepMeasurement = daily || mode != TrackingMode.STANDARD || unit.isNotBlank()
    val effectiveScale = if (keepMeasurement) scale else 1
    val active = limits.lastOrNull { it.day <= today }
    val currentGoal = if (daily) active?.on(today) ?: goal else goal
    val validDays = everyNDays >= 2 || (mask != 0 && (type != GoalType.WEEKLY || mask.countOneBits() >= goal))
    val parsedProjectTarget = if (projectTargetInput.isBlank()) 0 else parseScaled(projectTargetInput, effectiveScale)
    val validProject = parsedProjectTarget != null

    fun changeScale(newScale: Int) {
        if (newScale == scale) return
        val oldScale = scale
        fun rescale(v: Int): Int {
            val res = (v.toLong() * newScale + oldScale / 2L) / oldScale
            return res.coerceIn(if (reducing) 0L else 1L, Int.MAX_VALUE.toLong()).toInt()
        }
        goal = rescale(goal)
        limits = limits.map { l ->
            DatedLimit(l.day, rescale(l.value), if (l.step > 0) rescale(l.step).coerceAtLeast(1) else 0, rescale(l.finalValue))
        }
        step = when (newScale) {
            10 -> 5
            100 -> 25
            else -> 1
        }
        scale = newScale
    }

    fun updateGoal(value: Int) {
        if (daily && (type == existing?.goalType || active != null)) {
            limits = limits.withLimit(DatedLimit(today, value))
        } else goal = value
    }

    fun applySmartTemplate(t: SmartTemplate) {
        name = t.name
        emoji = t.emoji
        color = t.color
        mode = t.mode
        scale = t.scale
        type = t.goalType
        goal = t.target
        unit = t.unit
        step = t.step
        limits = emptyList()
        timeOfDay = t.timeOfDay
        cue = t.cue
        everyNDays = t.everyNDays
        mask = t.weekdaysMask
        reminderMinutes = t.suggestedReminderMinutes
        if (t.defaultCents > 0) {
            costEnabled = true
            price = java.math.BigDecimal.valueOf(t.defaultCents.toLong(), 2).toPlainString().replace('.', ',')
            baseline = if (t.defaultReference > 0) t.defaultReference.toString() else ""
        } else {
            costEnabled = false
            price = ""
            baseline = ""
        }
        subtasks = t.subtasks
        timerMinutes = t.timerMinutes
        trackTimes = t.trackTimes || t.goalType == GoalType.MAXIMUM
        projectName = t.projectName
        projectTargetInput = if (t.projectTarget > 0) formatScaled(t.projectTarget, t.scale) else ""
        projectStart = if (t.projectTarget > 0) today else 0L
        workoutPlans = t.workoutPlans
        rpgAttribute = t.resolvedAttribute()
    }

    fun submitSave() {
        if (name.isBlank() || !validDays || !validCost || !validProject) return
        val nextChallengeStart = when {
            challengeDays <= 0 -> 0L
            existing?.challengeDays == challengeDays && existing.challengeStart > 0L -> existing.challengeStart
            else -> today
        }
        val finalProjectTarget = parsedProjectTarget ?: 0
        val finalProjectStart = when {
            finalProjectTarget <= 0 -> 0L
            projectStart > 0L -> projectStart
            else -> today
        }
        vm.save(
            Habit(
                id = existing?.id ?: 0,
                name = name.trim(),
                emoji = emoji.ifBlank { "✅" },
                color = color,
                target = goal,
                goalType = type,
                createdAt = existing?.createdAt ?: today,
                archived = existing?.archived ?: false,
                unit = if (keepMeasurement) unit.trim() else "",
                limits = if (daily) limits else emptyList(),
                weekdays = weekdays.starting(today, mask),
                cents = if (costEnabled) requireNotNull(cents) else 0,
                reference = if (costEnabled) requireNotNull(reference) else 0,
                reminderMinutes = reminderMinutes,
                reason = reason.trim(),
                groupName = habits.canonicalGroup(group),
                sortOrder = existing?.sortOrder ?: 0,
                step = if (keepMeasurement) step.coerceAtLeast(1) else 1,
                timeOfDay = timeOfDay,
                cue = cue.trim(),
                everyNDays = everyNDays,
                pausedFrom = existing?.pausedFrom ?: 0L,
                pausedUntil = existing?.pausedUntil ?: 0L,
                subtasks = subtasks,
                extraReminders = extraReminders,
                showNameInReminder = showNameInReminder,
                challengeDays = challengeDays,
                challengeStart = nextChallengeStart,
                timerMinutes = timerMinutes,
                trackTimes = trackTimes || type == GoalType.MAXIMUM,
                trackingMode = mode,
                decimalScale = effectiveScale,
                projectName = if (finalProjectTarget > 0) projectName.trim() else "",
                projectTarget = finalProjectTarget,
                projectStart = finalProjectStart,
                workoutPlans = if (mode == TrackingMode.STRENGTH) workoutPlans else emptyList(),
                rpgAttribute = rpgAttribute,
            )
        )
        onDone()
    }

    var showIconPicker by remember { mutableStateOf(false) }
    var showTemplateGallery by remember { mutableStateOf(false) }
    var showCustomUnitDialog by remember { mutableStateOf(false) }
    var showCustomTimerDialog by remember { mutableStateOf(false) }
    var showProjectGoal by remember(existing) {
        mutableStateOf(existing != null && existing.projectTarget > 0)
    }
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var templateSavedFeedback by remember { mutableStateOf(false) }
    var dismissedSuggestionId by remember { mutableStateOf<String?>(null) }
    var appliedTemplateOnce by remember(existing) { mutableStateOf(existing != null) }

    // Clean Simple (Sí/No) vs Quantity toggle for daily standard MINIMUM habits
    var quantityMode by remember(existing) {
        mutableStateOf(
            existing != null && (existing.target > 1 || existing.unit.isNotBlank() || existing.safeScale > 1 || existing.effectiveStep > 1)
        )
    }
    var expandPrecisionStep by remember(existing) {
        mutableStateOf(existing != null && (existing.safeScale > 1 || existing.effectiveStep > 1))
    }

    // Collapsible optional sections — auto-open if existing habit already uses them
    var expandReminders by remember(existing) {
        mutableStateOf(
            existing != null && (existing.reminderMinutes >= 0 || existing.timeOfDay != TimeOfDay.ANY || existing.cue.isNotBlank())
        )
    }
    var expandExtra by remember(existing) {
        mutableStateOf(
            existing != null && (existing.reason.isNotBlank() || existing.subtasks.isNotEmpty() || existing.cents > 0L)
        )
    }

    fun applyUserTemplate(t: Template) {
        val extra = t.parseExtraConfig()
        name = t.name
        emoji = t.emoji
        color = t.color
        goal = t.target
        type = t.goalType
        unit = t.unit
        limits = emptyList()
        mode = extra.mode
        scale = extra.scale
        step = extra.step
        timeOfDay = extra.timeOfDay
        cue = extra.cue
        everyNDays = extra.everyNDays
        timerMinutes = extra.timerMinutes
        trackTimes = extra.trackTimes || t.goalType == GoalType.MAXIMUM
        subtasks = extra.subtasks
        projectName = extra.projectName
        projectTargetInput = if (extra.projectTarget > 0) formatScaled(extra.projectTarget, extra.scale) else ""
        projectStart = if (extra.projectTarget > 0) today else 0L
        workoutPlans = extra.workoutPlans
        rpgAttribute = extra.rpgAttribute
        quantityMode = t.target > 1 || t.unit.isNotBlank() || extra.scale > 1 || extra.step > 1
        expandPrecisionStep = extra.scale > 1 || extra.step > 1
        appliedTemplateOnce = true
    }

    val existingHabitNames = remember(habits) { habits.map { it.name }.toSet() }
    val lowestAttr = remember(habits) {
        if (habits.isEmpty()) null
        else RpgAttribute.entries
            .filter { it != RpgAttribute.AUTO }
            .minByOrNull { attr -> habits.count { it.resolvedRpgAttribute() == attr } }
    }

    if (showTemplateGallery) {
        TemplateGalleryDialog(
            userTemplates = templates,
            existingHabitNames = existingHabitNames,
            lowestRpgAttribute = lowestAttr,
            onDismiss = { showTemplateGallery = false },
            onCustomize = { tpl ->
                applySmartTemplate(tpl)
                quantityMode = tpl.target > 1 || tpl.unit.isNotBlank() || tpl.scale > 1 || tpl.step > 1
                expandPrecisionStep = tpl.scale > 1 || tpl.step > 1
                appliedTemplateOnce = true
                showTemplateGallery = false
            },
            onQuickCreate = { tpl ->
                vm.save(tpl.toHabit(today))
                showTemplateGallery = false
                onDone()
            },
            onQuickCreateMany = { list ->
                vm.saveMany(list.map { it.toHabit(today) })
                showTemplateGallery = false
                onDone()
            },
            onSelectUserTemplate = { t ->
                applyUserTemplate(t)
                showTemplateGallery = false
            },
            onDeleteUserTemplate = { vm.deleteTemplate(it) },
        )
    }
    if (showIconPicker) {
        EmojiColorPickerDialog(
            currentEmoji = emoji,
            currentColor = color,
            onDismiss = { showIconPicker = false },
            onConfirm = { nextEmoji, nextColor ->
                emoji = nextEmoji.ifBlank { "✅" }
                color = nextColor
                showIconPicker = false
            },
        )
    }
    if (showCustomUnitDialog) {
        var customUnit by remember { mutableStateOf(unit) }
        AlertDialog(
            onDismissRequest = { showCustomUnitDialog = false },
            title = { Text("Unidad personalizada") },
            text = {
                OutlinedTextField(
                    value = customUnit,
                    onValueChange = { customUnit = it.take(24) },
                    label = { Text("Ej. págs, capítulos, km, vasos…") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button({
                    unit = customUnit.trim()
                    showCustomUnitDialog = false
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton({ showCustomUnitDialog = false }) { Text("Cancelar") } },
        )
    }
    if (showCustomTimerDialog) {
        var customMins by remember { mutableStateOf(if (timerMinutes > 0) timerMinutes.toString() else "20") }
        val parsed = customMins.toIntOrNull()
        val validMins = parsed != null && parsed in 1..240
        AlertDialog(
            onDismissRequest = { showCustomTimerDialog = false },
            title = { Text("Temporizador personalizado") },
            text = {
                OutlinedTextField(
                    value = customMins,
                    onValueChange = { if (it.all(Char::isDigit)) customMins = it.take(3) },
                    label = { Text("Minutos (1–240)") },
                    singleLine = true,
                    isError = !validMins,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        timerMinutes = requireNotNull(parsed)
                        showCustomTimerDialog = false
                    },
                    enabled = validMins,
                ) { Text("Aplicar") }
            },
            dismissButton = { TextButton({ showCustomTimerDialog = false }) { Text("Cancelar") } },
        )
    }
    if (confirmArchive && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text("¿Archivar hábito?") },
            text = { Text("Dejará de aparecer en Inicio, widgets y recordatorios, pero conservarás todo su historial y podrás restaurarlo desde Ajustes.") },
            confirmButton = {
                TextButton({
                    vm.setArchived(existing, true)
                    onDone()
                }) { Text("Archivar") }
            },
            dismissButton = { TextButton({ confirmArchive = false }) { Text("Cancelar") } },
        )
    }
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar hábito?") },
            text = { Text("Se borrará también todo su historial.") },
            confirmButton = { TextButton({ vm.delete(existing.id); onDone() }) { Text("Eliminar") } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    val canSave = name.isNotBlank() && validDays && validCost && validProject
    val previewResolvedAttr = Habit(
        name = name,
        emoji = emoji,
        color = color,
        goalType = type,
        createdAt = today,
        groupName = group,
        trackingMode = mode,
        rpgAttribute = rpgAttribute,
    ).resolvedRpgAttribute()
    val frequencySummary = when {
        everyNDays >= 2 -> "Cada $everyNDays días"
        mask == 127 -> "Todos los días"
        else -> "${mask.countOneBits()} días/sem"
    }
    val liveSuggestion = remember(name, existing, appliedTemplateOnce, dismissedSuggestionId) {
        if (existing != null || appliedTemplateOnce) null
        else SmartTemplateCatalog.suggestForName(name)?.takeIf { it.id != dismissedSuggestionId }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Nuevo hábito" else "Editar hábito") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                actions = {
                    FilledTonalButton(
                        onClick = ::submitSave,
                        enabled = canSave,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 10.dp).heightIn(min = 34.dp),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Listo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                },
            )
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
                // 1. Live Preview Card — appears once the user types a name, picks a template, or edits an existing habit
                AnimatedVisibility(visible = existing != null || name.isNotBlank() || appliedTemplateOnce) {
                    HabitPreviewCard(
                        name = name.ifBlank { "Tu hábito" },
                        emoji = emoji.ifBlank { "✅" },
                        color = color,
                        subtitle = type.description(currentGoal, if (daily) unit.trim() else "", effectiveScale),
                        mode = mode,
                        timeOfDay = timeOfDay,
                        cue = cue,
                        rpgAttribute = previewResolvedAttr,
                        frequencyLabel = frequencySummary,
                        reminderLabel = if (reminderMinutes in 0..1439) formatMinuteOfDay(reminderMinutes) else "",
                        onPickIcon = { showIconPicker = true },
                    )
                }

                // 2. Smart Templates (only on creation)
                if (existing == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Plantillas inteligentes",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { showTemplateGallery = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("📚 Explorar catálogo (${SmartTemplateCatalog.ALL.size})")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(templates) { t ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.combinedClickable(
                                        onClick = { applyUserTemplate(t) },
                                        onLongClick = { if (t.id != 0L) vm.deleteTemplate(t.id) },
                                    ),
                                ) {
                                    Text("${t.emoji} ${t.name}", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            items(SmartTemplateCatalog.FEATURED, key = { it.id }) { t ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.clickable {
                                        applySmartTemplate(t)
                                        quantityMode = t.target > 1 || t.unit.isNotBlank() || t.scale > 1 || t.step > 1
                                        expandPrecisionStep = t.scale > 1 || t.step > 1
                                        appliedTemplateOnce = true
                                    },
                                ) {
                                    Text("${t.emoji} ${t.name}", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                // 3. Identity Card (keeps TextField[0] = Nombre and TextField[1] = Grupo for E2E stability)
                EditorSectionCard(title = "Identidad") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .size(54.dp)
                                .background(Color(color).copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                                .border(1.5.dp, Color(color), RoundedCornerShape(16.dp))
                                .clickable { showIconPicker = true }
                                .semantics { contentDescription = "Elegir icono y color" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji.ifBlank { "✅" }, style = MaterialTheme.typography.headlineSmall)
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .size(16.dp)
                                    .background(Color(color), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                            }
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nombre") },
                            placeholder = { Text("Ej. Leer, Salir a correr, Fuerza…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // Smart Auto-Suggestion Banner while typing!
                    AnimatedVisibility(visible = liveSuggestion != null) {
                        liveSuggestion?.let { sug ->
                            val sugAttr = sug.resolvedAttribute()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(sug.emoji, style = MaterialTheme.typography.titleMedium)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "✨ ${sug.name}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            (sug.badges().take(2) + "${sugAttr.emoji} ${sugAttr.shortLabel}").joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            applySmartTemplate(sug)
                                            quantityMode = sug.target > 1 || sug.unit.isNotBlank() || sug.scale > 1 || sug.step > 1
                                            expandPrecisionStep = sug.scale > 1 || sug.step > 1
                                            appliedTemplateOnce = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 30.dp),
                                    ) { Text("Aplicar", style = MaterialTheme.typography.labelSmall) }
                                    IconButton(
                                        onClick = { dismissedSuggestionId = sug.id },
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Ignorar sugerencia", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = group,
                        onValueChange = { group = it },
                        label = { Text("Grupo (opcional)") },
                        singleLine = true,
                        placeholder = { Text("Ej. Salud, Deporte, Lectura") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (habits.groupNames().isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(habits.groupNames()) { option ->
                                val chosen = group.trim().equals(option, ignoreCase = true)
                                FilterChip(chosen, { group = if (chosen) "" else option }, label = { Text(option) })
                            }
                        }
                    }
                }

                // 4. Tracking Mode & Goal Card
                EditorSectionCard(title = "Cómo quieres medirlo") {
                    Text(
                        "Elige el estilo de análisis (puedes cambiarlo cuando quieras):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrackingMode.entries.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { m ->
                                    val selected = mode == m
                                    Surface(
                                        onClick = {
                                            mode = m
                                            when (m) {
                                                TrackingMode.READING -> {
                                                    if (unit.isBlank()) unit = "págs"
                                                    if (emoji == "✅") emoji = "📖"
                                                    quantityMode = true
                                                }
                                                TrackingMode.CARDIO -> {
                                                    if (unit.isBlank()) unit = "km"
                                                    if (scale == 1 && unit.equals("km", true)) changeScale(10)
                                                    if (emoji == "✅") emoji = "🏃"
                                                    quantityMode = true
                                                }
                                                TrackingMode.STRENGTH -> {
                                                    if (unit.isBlank()) unit = "sesión"
                                                    if (workoutPlans.isEmpty()) workoutPlans = WorkoutPresets.TORSO_PIERNA
                                                    if (emoji == "✅") emoji = "🏋️"
                                                }
                                                TrackingMode.STANDARD -> Unit
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                    ) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "${m.emoji} ${m.label}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                m.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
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

                    HorizontalDivider(Modifier.padding(vertical = 2.dp))
                    Text("Tipo de meta", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GoalType.entries.forEach { option ->
                            val selected = type == option
                            Surface(
                                onClick = {
                                    if (type != option) {
                                        val nextDaily = option == GoalType.MINIMUM || option == GoalType.MAXIMUM
                                        val nextKeepMeasurement = nextDaily || mode != TrackingMode.STANDARD
                                        if (!nextKeepMeasurement && scale != 1) changeScale(1)
                                        goal = if (option == existing?.goalType) existing.target
                                        else if (!nextDaily && mode != TrackingMode.STANDARD) 3.coerceIn(option.minimum, option.maximum)
                                        else currentGoal.coerceIn(option.minimum, option.maximum)
                                        limits = if (option == existing?.goalType) existing.limits else emptyList()
                                        type = option
                                        if (option == GoalType.MAXIMUM) trackTimes = true
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Box(
                                    Modifier.padding(horizontal = 4.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        option.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Clean Sí/No (1 toque) vs Con cantidad toggle for standard Construir habits!
                    val supportsBinaryToggle = type == GoalType.MINIMUM && mode == TrackingMode.STANDARD
                    val showQuantityControls = !daily || !supportsBinaryToggle || quantityMode

                    if (supportsBinaryToggle) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !quantityMode,
                                onClick = {
                                    quantityMode = false
                                    if (scale != 1) changeScale(1)
                                    updateGoal(1)
                                    unit = ""
                                    step = 1
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text("✓ Sí / No (1 toque)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                            FilterChip(
                                selected = quantityMode,
                                onClick = {
                                    quantityMode = true
                                    if (currentGoal <= 1 && unit.isBlank()) updateGoal(5)
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text("🔢 Con cantidad", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }

                    if ((daily && showQuantityControls) || (!daily && (mode == TrackingMode.CARDIO || mode == TrackingMode.READING))) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (daily) "Unidad" else "Unidad de cada sesión", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val suggestions = remember(mode, unit) {
                                    (suggestedUnitsFor(mode) + listOfNotNull(unit.takeIf { it.isNotBlank() })).distinct()
                                }
                                suggestions.forEach { u ->
                                    val chosen = unit.equals(u, ignoreCase = true)
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            unit = if (chosen) "" else u
                                            if (!chosen) {
                                                if (u.equals("km", true) && scale == 1) {
                                                    changeScale(10)
                                                    expandPrecisionStep = true
                                                } else if (u.equals("L", true) && scale == 1) {
                                                    changeScale(100)
                                                    expandPrecisionStep = true
                                                }
                                            }
                                        },
                                        label = { Text(u) },
                                    )
                                }
                                AssistChip(
                                    onClick = { showCustomUnitDialog = true },
                                    label = { Text("+ Otra") },
                                )
                            }
                        }
                    }

                    if (showQuantityControls) {
                        GoalAmount(type, currentGoal, if (daily) unit.trim() else "", ::updateGoal, scale = if (daily) effectiveScale else 1, step = if (daily) step else 1)
                        if (daily) {
                            val quickAmounts = remember(unit, effectiveScale, reducing) {
                                quickAmountsFor(unit, effectiveScale, reducing)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(quickAmounts) { amt ->
                                    val activeAmt = currentGoal == amt
                                    FilterChip(
                                        selected = activeAmt,
                                        onClick = { updateGoal(amt) },
                                        label = {
                                            val qty = formatScaled(amt, effectiveScale)
                                            Text(if (unit.isNotBlank()) "$qty $unit" else qty, maxLines = 1)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        if (!showQuantityControls) "Márcalo en 1 toque cada día para completar tu objetivo."
                        else type.help,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (daily && showQuantityControls) {
                        Surface(
                            onClick = { expandPrecisionStep = !expandPrecisionStep },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val precisionLabel = when (scale) {
                                    10 -> "1 decimal"
                                    100 -> "2 decimales"
                                    else -> "Enteros"
                                }
                                Text(
                                    "Precisión y salto · $precisionLabel · +${formatScaled(step, effectiveScale)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Icon(
                                    if (expandPrecisionStep) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (expandPrecisionStep) "Ocultar precisión" else "Ajustar precisión",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        AnimatedVisibility(visible = expandPrecisionStep) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Precisión numérica", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        listOf(1 to "Enteros (1)", 10 to "1 decimal (0,5)", 100 to "2 dec. (0,25)").forEach { (s, lbl) ->
                                            FilterChip(
                                                selected = scale == s,
                                                onClick = { changeScale(s) },
                                                label = { Text(lbl) },
                                            )
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Salto rápido al pulsar (+)", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        stepOptionsFor(effectiveScale).forEach { s ->
                                            FilterChip(
                                                selected = step == s,
                                                onClick = { step = s },
                                                label = { Text("+${formatScaled(s, effectiveScale)}") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Contextual block for READING or optional Project Goal on CARDIO / STANDARD!
                    val projectVisible = mode == TrackingMode.READING || showProjectGoal || projectTargetInput.isNotBlank()
                    if (!projectVisible && mode != TrackingMode.STRENGTH && !reducing) {
                        AssistChip(
                            onClick = { showProjectGoal = true },
                            label = { Text("🎯 Añadir meta acumulada (ej. 100 km / 50 h)") },
                        )
                    }
                    if (projectVisible) {
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (mode == TrackingMode.READING) "📖 Meta de libro / proyecto" else "🎯 Meta de proyecto acumulado",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (mode != TrackingMode.READING) {
                                    TextButton(
                                        onClick = {
                                            showProjectGoal = false
                                            projectName = ""
                                            projectTargetInput = ""
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    ) { Text("Quitar") }
                                }
                            }
                            Text(
                                "Marca un total acumulado (páginas, km, horas…) para ver porcentaje y fecha estimada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = projectName,
                                onValueChange = { projectName = it.take(60) },
                                label = { Text("Nombre del libro o reto") },
                                placeholder = { Text("Ej. Hábitos Atómicos, 100 km del mes") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = projectTargetInput,
                                onValueChange = { raw ->
                                    if (raw.all { it.isDigit() || it == ',' || it == '.' }) projectTargetInput = raw.take(10)
                                },
                                label = { Text("Total objetivo (${unit.ifBlank { "unidades" }})") },
                                placeholder = { Text(if (unit.equals("capítulos", true)) "Ej. 15" else "Ej. 320") },
                                singleLine = true,
                                isError = !validProject,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (existing != null && existing.projectTarget > 0) {
                                TextButton({ projectStart = today }) {
                                    Text("Empezar a contar este proyecto desde hoy")
                                }
                            }
                        }
                    }

                    // Contextual block for CARDIO
                    if (mode == TrackingMode.CARDIO) {
                        HorizontalDivider()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        ) {
                            Text(
                                if (com.diaadia.app.logic.prefersSpeedOverPace(name)) {
                                    "🚴 Modo Cardio activo: registra distancia (${unit.ifBlank { "km" }}) y duración para ver tu velocidad media (km/h) y total acumulado."
                                } else {
                                    "🏃 Modo Cardio activo: registra distancia (${unit.ifBlank { "km" }}) y duración para ver tu ritmo medio (min/${unit.ifBlank { "km" }}) y velocidad."
                                },
                                Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }

                    // Contextual block for STRENGTH
                    if (mode == TrackingMode.STRENGTH) {
                        HorizontalDivider()
                        WorkoutPlansEditor(
                            plans = workoutPlans,
                            onChange = { workoutPlans = it },
                        )
                    }

                    // Contextual block for MAXIMUM (Reduction): timing + 1-tap gradual reduction + inline savings!
                    if (reducing) {
                        HorizontalDivider()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        ) {
                            Text(
                                "⏱ Registro por horas activo: cada toma guarda su hora exacta para medir cuánto aguantas y en qué franja ocurre más.",
                                Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        val hasReductionPlan = active != null && active.step > 0 && active.finalValue < active.value
                        if (currentGoal >= 2 && !hasReductionPlan) {
                            val weeklyStep = effectiveScale.coerceAtLeast(1)
                            AssistChip(
                                onClick = {
                                    limits = limits.withLimit(DatedLimit(today, currentGoal, step = weeklyStep, finalValue = 0))
                                },
                                label = { Text("📉 Activar bajada suave (−${formatScaled(weeklyStep, effectiveScale)}/sem hasta 0)") },
                            )
                        }
                        CostEditor(costEnabled, { costEnabled = it }, price, { price = it }, baseline, { baseline = it }, validCost)
                    }
                }

                // 4b. D&D Character Attribute Card
                EditorSectionCard(title = "🎲 Atributo de personaje (D&D)") {
                    Text(
                        if (rpgAttribute == RpgAttribute.AUTO) {
                            "Automático → sumará experiencia en ${previewResolvedAttr.emoji} ${previewResolvedAttr.label} (${previewResolvedAttr.shortLabel})."
                        } else {
                            "Sumará experiencia en ${rpgAttribute.emoji} ${rpgAttribute.label}: ${rpgAttribute.subtitle}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RpgAttribute.entries) { attr ->
                            FilterChip(
                                selected = rpgAttribute == attr,
                                onClick = { rpgAttribute = attr },
                                label = {
                                    Text(
                                        if (attr == RpgAttribute.AUTO) "🎲 Auto" else "${attr.emoji} ${attr.label}",
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }

                // 5. Frequency Card
                EditorSectionCard(title = "Frecuencia") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = everyNDays < 2,
                            onClick = { everyNDays = 0 },
                            label = { Text("Días de la semana") },
                        )
                        FilterChip(
                            selected = everyNDays >= 2,
                            onClick = { if (everyNDays < 2) everyNDays = 2 },
                            label = { Text("Cada N días") },
                        )
                    }
                    if (everyNDays >= 2) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Repetir cada $everyNDays días", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            OutlinedButton({ everyNDays = (everyNDays - 1).coerceAtLeast(2) }, enabled = everyNDays > 2) { Text("−") }
                            OutlinedButton({ everyNDays = (everyNDays + 1).coerceAtMost(30) }, enabled = everyNDays < 30) { Text("+") }
                        }
                        Text(
                            "Los días intermedios aparecen como descanso y no rompen tu racha.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        WeekdayEditor(mask, if (type == GoalType.WEEKLY) goal else 1) { mask = it }
                    }
                }

                // 6. Progression & Challenge Card (kept visible when daily so "Crear plan" is always easy to reach!)
                if (daily) {
                    ProgressionEditor(today, type, currentGoal, active, unit.trim(), limits.firstOrNull { it.day > today }) {
                        limits = limits.withLimit(it)
                    }
                }

                // 7. Collapsible: Momento del día, ancla y recordatorios
                val remSummary = buildList {
                    if (timeOfDay != TimeOfDay.ANY) add("${timeOfDay.emoji} ${timeOfDay.label}")
                    val totalRem = (if (reminderMinutes in 0..1439) 1 else 0) + extraReminders.size
                    if (totalRem > 0) add("$totalRem ${if (totalRem == 1) "aviso" else "avisos"}")
                    if (cue.isNotBlank()) add(cue)
                }.joinToString(" · ").ifEmpty { "Opcional · Horarios, momento del día y rutina asociada" }

                ExpandableEditorCard(
                    title = "🔔 Momento y recordatorios",
                    summary = remSummary,
                    expanded = expandReminders,
                    onToggle = { expandReminders = !expandReminders },
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TimeOfDay.entries.forEach { slot ->
                            FilterChip(
                                selected = timeOfDay == slot,
                                onClick = { timeOfDay = slot },
                                label = { Text("${slot.emoji} ${slot.label}") },
                            )
                        }
                    }
                    OutlinedTextField(
                        cue,
                        { cue = it.take(80) },
                        label = { Text("¿Después de qué rutina? (opcional)") },
                        placeholder = { Text("Ej. Después del café, Al llegar a casa") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider()
                    HabitReminderEditor(reminderMinutes, extraReminders, showNameInReminder) { main, extras, showName ->
                        reminderMinutes = main
                        extraReminders = extras
                        showNameInReminder = showName
                    }
                }

                // 8. Collapsible: Opciones avanzadas (Motivo, Reto, Temporizador, Subtareas, Registro horario, Coste)
                val extraSummary = buildList {
                    if (challengeDays > 0) add("Reto ${challengeDays}d")
                    if (timerMinutes > 0) add("Timer ${timerMinutes}m")
                    if (subtasks.isNotEmpty()) add("${subtasks.size} subtareas")
                    if (costEnabled) add("Gasto/ahorro")
                    if (reason.isNotBlank()) add("Con motivo")
                }.joinToString(" · ").ifEmpty { "Opcional · Motivo, reto, temporizador, subtareas, gasto" }

                ExpandableEditorCard(
                    title = "⚙️ Personalizar más",
                    summary = extraSummary,
                    expanded = expandExtra,
                    onToggle = { expandExtra = !expandExtra },
                ) {
                    OutlinedTextField(
                        reason,
                        { reason = it },
                        label = { Text("Mi motivo (opcional)") },
                        supportingText = { Text("Se mostrará en «Necesito un momento».") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Reto personal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(0 to "Sin reto", 7 to "7 días", 14 to "14 días", 21 to "21 días", 30 to "30 días").forEach { (d, lbl) ->
                                FilterChip(selected = challengeDays == d, onClick = { challengeDays = d }, label = { Text(lbl) })
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Temporizador integrado", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val presetTimers = listOf(0, 5, 10, 15, 20, 25, 30, 45, 60)
                            presetTimers.forEach { m ->
                                FilterChip(
                                    selected = timerMinutes == m,
                                    onClick = { timerMinutes = m },
                                    label = { Text(if (m == 0) "Sin" else "${m}m") },
                                )
                            }
                            if (timerMinutes > 0 && timerMinutes !in presetTimers) {
                                FilterChip(
                                    selected = true,
                                    onClick = { showCustomTimerDialog = true },
                                    label = { Text("${timerMinutes}m ✏️") },
                                )
                            }
                            AssistChip(
                                onClick = { showCustomTimerDialog = true },
                                label = { Text("+ Otro") },
                            )
                        }
                    }
                    if (!reducing) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Registrar hora de cada vez", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Mide intervalos, aguante y franjas horarias.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = trackTimes, onCheckedChange = { trackTimes = it })
                        }
                    }
                    if (mode != TrackingMode.STRENGTH) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Subtareas / Checklist (opcional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            subtasks.forEachIndexed { idx, item ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("• $item", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    TextButton({ subtasks = subtasks.filterIndexed { i, _ -> i != idx } }) { Text("Quitar") }
                                }
                            }
                            if (subtasks.size < 10) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newSubtask,
                                        onValueChange = { if (it.length <= 60) newSubtask = it.replace('\n', ' ') },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Añadir subtarea") },
                                        singleLine = true,
                                    )
                                    TextButton(
                                        onClick = {
                                            val clean = newSubtask.trim()
                                            if (clean.isNotEmpty()) {
                                                subtasks = subtasks + clean
                                                newSubtask = ""
                                            }
                                        },
                                        enabled = newSubtask.trim().isNotEmpty(),
                                    ) { Text("Añadir") }
                                }
                            }
                        }
                    }
                    if (reducing) LimitSchedule(goal, limits, today, unit.trim()) { limits = it }
                    else CostEditor(costEnabled, { costEnabled = it }, price, { price = it }, baseline, { baseline = it }, validCost)
                }

                if (existing != null && (type != existing.goalType || goal != existing.target || scale != existing.safeScale)) {
                    Text(
                        if (scale != existing.safeScale) "Al guardar, tus registros previos se adaptarán automáticamente a la nueva precisión decimal."
                        else "Al guardar, se recalculará todo el historial con este objetivo.",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Button(
                    onClick = ::submitSave,
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Guardar", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = {
                        val extraJson = TemplateExtraConfig(
                            mode = mode,
                            scale = effectiveScale,
                            step = if (daily) step.coerceAtLeast(1) else 1,
                            timeOfDay = timeOfDay,
                            cue = cue.trim(),
                            everyNDays = everyNDays,
                            timerMinutes = timerMinutes,
                            trackTimes = trackTimes || type == GoalType.MAXIMUM,
                            subtasks = subtasks,
                            projectName = projectName.trim(),
                            projectTarget = parsedProjectTarget ?: 0,
                            workoutPlans = if (mode == TrackingMode.STRENGTH) workoutPlans else emptyList(),
                            rpgAttribute = rpgAttribute,
                        ).toJson()
                        vm.saveTemplate(
                            Template(
                                name = name.trim(),
                                emoji = emoji,
                                color = color,
                                target = currentGoal,
                                goalType = type,
                                unit = if (daily) unit.trim() else "",
                                extraConfig = extraJson,
                            )
                        )
                        templateSavedFeedback = true
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (templateSavedFeedback) "✓ Plantilla guardada en «⭐ Mías»" else "Guardar como plantilla") }
                if (existing != null) {
                    OutlinedButton({ confirmArchive = true }, Modifier.fillMaxWidth()) { Text("Archivar hábito") }
                    TextButton({ confirmDelete = true }, Modifier.fillMaxWidth()) { Text("Eliminar hábito") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitPreviewCard(
    name: String,
    emoji: String,
    color: Long,
    subtitle: String,
    mode: TrackingMode,
    timeOfDay: TimeOfDay,
    cue: String,
    rpgAttribute: RpgAttribute,
    frequencyLabel: String,
    reminderLabel: String,
    onPickIcon: () -> Unit,
) {
    val accent = Color(color)
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .background(accent.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onPickIcon),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(emoji, style = MaterialTheme.typography.headlineSmall)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        if (mode != TrackingMode.STANDARD) add("${mode.emoji} ${mode.label}")
                        if (timeOfDay != TimeOfDay.ANY) add("${timeOfDay.emoji} ${timeOfDay.label}")
                        if (cue.isNotBlank()) add("↳ $cue")
                    }.joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    Modifier.size(32.dp).background(accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(shape = CircleShape, color = Color(rpgAttribute.color).copy(alpha = 0.18f)) {
                    Text(
                        "${rpgAttribute.emoji} ${rpgAttribute.shortLabel}",
                        Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Surface(shape = CircleShape, color = colors.surface) {
                    Text(
                        "📅 $frequencyLabel",
                        Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (reminderLabel.isNotBlank()) {
                    Surface(shape = CircleShape, color = colors.surface) {
                        Text(
                            "🔔 $reminderLabel",
                            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ExpandableEditorCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Contraer" else "Expandir",
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider()
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmojiColorPickerDialog(
    currentEmoji: String,
    currentColor: Long,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit,
) {
    var pickedEmoji by remember { mutableStateOf(currentEmoji) }
    var pickedColor by remember { mutableStateOf(currentColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Icono y color") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EDITOR_PALETTE.forEach { c ->
                        Box(
                            Modifier
                                .size(34.dp)
                                .background(Color(c), CircleShape)
                                .then(if (c == pickedColor) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { pickedColor = c },
                        )
                    }
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(46.dp).background(Color(pickedColor).copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(pickedEmoji.ifBlank { "✅" }, style = MaterialTheme.typography.headlineSmall)
                    }
                    OutlinedTextField(
                        value = pickedEmoji,
                        onValueChange = { pickedEmoji = singleEmoji(pickedEmoji, it) },
                        label = { Text("Emoji personalizado") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                EDITOR_EMOJI_CATEGORIES.forEach { (category, list) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            list.forEach { item ->
                                val selected = pickedEmoji == item
                                Box(
                                    Modifier
                                        .size(38.dp)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .then(if (selected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier)
                                        .clickable { pickedEmoji = item },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(item, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button({ onConfirm(pickedEmoji, pickedColor) }) { Text("Aplicar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkoutPlansEditor(
    plans: List<WorkoutPlan>,
    onChange: (List<WorkoutPlan>) -> Unit,
) {
    var addingPlan by remember { mutableStateOf(false) }
    var renamingPlanIdx by remember { mutableStateOf<Int?>(null) }
    // Pair(planIdx, existingExerciseIdx or null when adding)
    var editingExerciseTarget by remember { mutableStateOf<Pair<Int, Int?>?>(null) }

    if (addingPlan) {
        var title by remember { mutableStateOf("Día ${('A' + plans.size)}") }
        AlertDialog(
            onDismissRequest = { addingPlan = false },
            title = { Text("Nueva sesión de entrenamiento") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("Nombre de la sesión") },
                    placeholder = { Text("Ej. Día A · Empuje") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onChange(plans + WorkoutPlan(title.trim(), emptyList()))
                            addingPlan = false
                        }
                    },
                    enabled = title.isNotBlank(),
                ) { Text("Añadir") }
            },
            dismissButton = { TextButton({ addingPlan = false }) { Text("Cancelar") } },
        )
    }

    renamingPlanIdx?.let { planIdx ->
        val plan = plans.getOrNull(planIdx)
        if (plan != null) {
            var title by remember(planIdx) { mutableStateOf(plan.name) }
            AlertDialog(
                onDismissRequest = { renamingPlanIdx = null },
                title = { Text("Renombrar sesión") },
                text = {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(40) },
                        label = { Text("Nombre de la sesión") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onChange(plans.toMutableList().apply { set(planIdx, plan.copy(name = title.trim())) })
                                renamingPlanIdx = null
                            }
                        },
                        enabled = title.isNotBlank(),
                    ) { Text("Guardar") }
                },
                dismissButton = { TextButton({ renamingPlanIdx = null }) { Text("Cancelar") } },
            )
        }
    }

    editingExerciseTarget?.let { (planIdx, exIdx) ->
        val plan = plans.getOrNull(planIdx)
        if (plan != null) {
            val currentEx = exIdx?.let { plan.exercises.getOrNull(it) }
            var exName by remember(planIdx, exIdx) { mutableStateOf(currentEx?.name.orEmpty()) }
            var sets by remember(planIdx, exIdx) { mutableStateOf((currentEx?.sets ?: 4).toString()) }
            var reps by remember(planIdx, exIdx) { mutableStateOf((currentEx?.reps ?: 10).toString()) }
            var isTimed by remember(planIdx, exIdx) { mutableStateOf(currentEx?.isTimed ?: false) }
            var weight by remember(planIdx, exIdx) {
                mutableStateOf(
                    currentEx?.weightTenths?.takeIf { it > 0 }?.let { formatScaled(it, 10) }.orEmpty()
                )
            }
            AlertDialog(
                onDismissRequest = { editingExerciseTarget = null },
                title = { Text(if (currentEx == null) "Añadir ejercicio · ${plan.name}" else "Editar ejercicio · ${plan.name}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = exName,
                            onValueChange = { exName = it.take(40) },
                            label = { Text("Ejercicio") },
                            placeholder = { Text("Ej. Sentadilla, Press banca, Plancha") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FilterChip(
                            selected = isTimed,
                            onClick = { isTimed = !isTimed },
                            label = { Text("⏱ Por segundos (isométrico, ej. Plancha)") },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sets,
                                onValueChange = { if (it.all(Char::isDigit)) sets = it.take(2) },
                                label = { Text("Series") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = reps,
                                onValueChange = { if (it.all(Char::isDigit)) reps = it.take(3) },
                                label = { Text(if (isTimed) "Segs" else "Reps") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = weight,
                                onValueChange = { if (it.all { c -> c.isDigit() || c == ',' || c == '.' }) weight = it.take(6) },
                                label = { Text("Kg") },
                                placeholder = { Text("0") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val clean = exName.trim()
                            if (clean.isNotEmpty()) {
                                val ex = ExercisePlan(
                                    name = clean,
                                    sets = sets.toIntOrNull()?.coerceIn(1, 30) ?: 3,
                                    reps = reps.toIntOrNull()?.coerceIn(1, 600) ?: if (isTimed) 45 else 10,
                                    weightTenths = parseScaled(weight.ifBlank { "0" }, 10) ?: 0,
                                    isTimed = isTimed,
                                )
                                val nextExercises = plan.exercises.toMutableList().apply {
                                    if (exIdx != null && exIdx in indices) set(exIdx, ex) else add(ex)
                                }
                                val updated = plans.toMutableList().apply {
                                    set(planIdx, plan.copy(exercises = nextExercises))
                                }
                                onChange(updated)
                                editingExerciseTarget = null
                            }
                        },
                        enabled = exName.isNotBlank(),
                    ) { Text(if (currentEx == null) "Añadir" else "Guardar") }
                },
                dismissButton = { TextButton({ editingExerciseTarget = null }) { Text("Cancelar") } },
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("🏋️ Plan de entrenamiento", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            "Toca cualquier sesión o ejercicio para editar peso, series, repeticiones u orden.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AssistChip(onClick = { onChange(WorkoutPresets.FULL_BODY) }, label = { Text("Full Body") })
            AssistChip(onClick = { onChange(WorkoutPresets.TORSO_PIERNA) }, label = { Text("Torso / Pierna") })
            AssistChip(onClick = { onChange(WorkoutPresets.PUSH_PULL_LEGS) }, label = { Text("Push / Pull / Legs") })
        }
        plans.forEachIndexed { planIdx, plan ->
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier
                                .weight(1f)
                                .clickable { renamingPlanIdx = planIdx },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                plan.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Renombrar sesión",
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        TextButton(
                            onClick = { editingExerciseTarget = planIdx to null },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) { Text("+ Ejercicio") }
                        if (plans.size > 1) {
                            IconButton(
                                onClick = { onChange(plans.filterIndexed { i, _ -> i != planIdx }) },
                                modifier = Modifier.size(28.dp),
                            ) { Icon(Icons.Default.Close, contentDescription = "Quitar sesión", modifier = Modifier.size(16.dp)) }
                        }
                    }
                    if (plan.exercises.isEmpty()) {
                        Text("Sin ejercicios aún.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        plan.exercises.forEachIndexed { exIdx, ex ->
                            val wText = if (ex.weightTenths > 0) " · ${formatScaled(ex.weightTenths, 10)} kg" else ""
                            val repStr = if (ex.isTimed) "${ex.reps}s" else "${ex.reps}"
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { editingExerciseTarget = planIdx to exIdx }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "• ${ex.name} (${ex.sets}×$repStr$wText)",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (plan.exercises.size > 1) {
                                    IconButton(
                                        onClick = {
                                            if (exIdx > 0) {
                                                val list = plan.exercises.toMutableList()
                                                val moved = list.removeAt(exIdx)
                                                list.add(exIdx - 1, moved)
                                                onChange(plans.toMutableList().apply { set(planIdx, plan.copy(exercises = list)) })
                                            }
                                        },
                                        enabled = exIdx > 0,
                                        modifier = Modifier.size(24.dp),
                                    ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Subir ejercicio", modifier = Modifier.size(15.dp)) }
                                    IconButton(
                                        onClick = {
                                            if (exIdx < plan.exercises.lastIndex) {
                                                val list = plan.exercises.toMutableList()
                                                val moved = list.removeAt(exIdx)
                                                list.add(exIdx + 1, moved)
                                                onChange(plans.toMutableList().apply { set(planIdx, plan.copy(exercises = list)) })
                                            }
                                        },
                                        enabled = exIdx < plan.exercises.lastIndex,
                                        modifier = Modifier.size(24.dp),
                                    ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Bajar ejercicio", modifier = Modifier.size(15.dp)) }
                                }
                                IconButton(
                                    onClick = { editingExerciseTarget = planIdx to exIdx },
                                    modifier = Modifier.size(24.dp),
                                ) { Icon(Icons.Default.Edit, contentDescription = "Editar ejercicio", modifier = Modifier.size(13.dp)) }
                                IconButton(
                                    onClick = {
                                        val updated = plans.toMutableList().apply {
                                            set(planIdx, plan.copy(exercises = plan.exercises.filterIndexed { i, _ -> i != exIdx }))
                                        }
                                        onChange(updated)
                                    },
                                    modifier = Modifier.size(24.dp),
                                ) { Icon(Icons.Default.Close, contentDescription = "Quitar ejercicio", modifier = Modifier.size(14.dp)) }
                            }
                        }
                    }
                }
            }
        }
        if (plans.size < 7) {
            OutlinedButton({ addingPlan = true }) { Text("+ Añadir sesión (Día ${('A' + plans.size)})") }
        }
    }
}
