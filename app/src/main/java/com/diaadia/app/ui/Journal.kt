package com.diaadia.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.MAX_TAGS_PER_ENTRY
import com.diaadia.app.data.Mood
import com.diaadia.app.data.normalizeTags
import com.diaadia.app.logic.DEFAULT_RANDOM_ACTIVITY_SUGGESTIONS
import com.diaadia.app.logic.computeLifeLogStats
import com.diaadia.app.logic.dayMet
import com.diaadia.app.logic.normalizeLifeKey
import com.diaadia.app.logic.splitLifeInputs
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val journalDate = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es"))
private fun dateLabel(day: Long) = LocalDate.ofEpochDay(day).format(journalDate)

internal val moods = mapOf(
    Mood.VERY_LOW to ("😢" to "Muy mal"),
    Mood.LOW to ("🙁" to "Mal"),
    Mood.NEUTRAL to ("😐" to "Regular"),
    Mood.GOOD to ("🙂" to "Bien"),
    Mood.GREAT to ("😄" to "Muy bien"),
)

private val JOURNAL_PROMPTS = listOf(
    "Energía" to "¿Qué me ha dado energía hoy?\n",
    "Victoria" to "Una pequeña victoria de hoy:\n",
    "Reto" to "¿Qué fue lo más difícil y cómo lo manejé?\n",
    "Gratitud" to "Algo pequeño que agradezco hoy:\n",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalScreen(vm: HabitViewModel, today: Long, host: SnackbarHostState, navigate: (Screen) -> Unit) {
    val entries by vm.journal.collectAsState()
    val pauses by vm.pauses.collectAsState()
    val habits by vm.habits.collectAsState()
    val habitEntries by vm.entries.collectAsState()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var moodFilter by rememberSaveable { mutableStateOf<Mood?>(null) }
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var initialMood by rememberSaveable { mutableStateOf<Mood?>(null) }
    var quickAddMode by rememberSaveable { mutableStateOf<String?>(null) } // "people" or "activities"
    fun open(day: Long, mood: Mood? = null) {
        initialMood = mood
        editing = day
    }

    Scaffold(bottomBar = { MainNavigation(Screen.Journal, navigate) }, snackbarHost = { SnackbarHost(host) }) { padding ->
        val lifeSummary = remember(entries, today) { computeLifeLogStats(entries, today) }
        val knownPeople = lifeSummary.knownPeople
        val knownActivities = remember(lifeSummary.knownActivities) {
            normalizeTags(lifeSummary.knownActivities + DEFAULT_RANDOM_ACTIVITY_SUGGESTIONS)
        }
        val current = entries.find { it.day == today }
        val allHistory = entries.filter { it.day < today }
        val queryKey = normalizeLifeKey(searchQuery)
        val history = allHistory.filter { entry ->
            (moodFilter == null || entry.mood == moodFilter) &&
                (
                    queryKey.isEmpty() ||
                        normalizeLifeKey(entry.note).contains(queryKey) ||
                        normalizeLifeKey(dateLabel(entry.day)).contains(queryKey) ||
                        entry.people.any { normalizeLifeKey(it).contains(queryKey) } ||
                        entry.activities.any { normalizeLifeKey(it).contains(queryKey) }
                    )
        }
        val palette = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text("Diario", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text(dateLabel(today), color = palette.onSurfaceVariant)
                }
                item {
                    Surface(shape = RoundedCornerShape(24.dp), color = palette.surfaceContainer) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("¿Cómo te sientes hoy?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Surface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surface,
                            ) {
                                Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                    MoodRow(current?.mood) { open(today, it) }
                                }
                            }
                            Surface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surface,
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    JournalLifeRow(
                                        title = "Personas",
                                        addLabel = "Persona",
                                        emptyHint = "¿A quién has visto hoy?",
                                        icon = Icons.Rounded.Person,
                                        accentTint = palette.primary,
                                        chipContainer = palette.primaryContainer,
                                        chipContent = palette.onPrimaryContainer,
                                        items = current?.people.orEmpty(),
                                        onAdd = { quickAddMode = "people" },
                                        onRemove = { vm.updateJournalQuick(today, removePerson = it) },
                                    )
                                    HorizontalDivider(color = palette.outlineVariant.copy(alpha = 0.45f))
                                    JournalLifeRow(
                                        title = "Actividades",
                                        addLabel = "Actividad",
                                        emptyHint = "Planes o actividades sueltas",
                                        icon = Icons.Rounded.Star,
                                        accentTint = palette.tertiary,
                                        chipContainer = palette.tertiaryContainer,
                                        chipContent = palette.onTertiaryContainer,
                                        items = current?.activities.orEmpty(),
                                        onAdd = { quickAddMode = "activities" },
                                        onRemove = { vm.updateJournalQuick(today, removeActivity = it) },
                                    )
                                }
                            }
                            if (!current?.note.isNullOrBlank()) {
                                Text(current.note, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton({ open(today) }, Modifier.fillMaxWidth()) {
                                Text(if (current == null) "Escribir una nota" else "Editar entrada")
                            }
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Historial", style = MaterialTheme.typography.titleLarge)
                        TextButton({
                            dateDialog(context, LocalDate.ofEpochDay(today)) { open(it.toEpochDay()) }.apply {
                                datePicker.maxDate = System.currentTimeMillis()
                            }.show()
                        }) { Text("Elegir fecha") }
                    }
                    if (allHistory.isEmpty()) {
                        Text(
                            "Aquí aparecerán tus días anteriores. Puedes añadir uno con «Elegir fecha».",
                            color = palette.onSurfaceVariant,
                        )
                    }
                }
                if (allHistory.size >= 2) {
                    item {
                        val reduceMotion = rememberReduceMotion()
    Column(
        modifier = if (reduceMotion) Modifier else Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it.take(60) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Buscar notas, personas o actividades…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton({ searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                                        }
                                    }
                                },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = moodFilter == null,
                                        onClick = { moodFilter = null },
                                        label = { Text("Todos") },
                                    )
                                }
                                items(Mood.entries.reversed()) { m ->
                                    val (emoji, label) = moods.getValue(m)
                                    FilterChip(
                                        selected = moodFilter == m,
                                        onClick = { moodFilter = if (moodFilter == m) null else m },
                                        label = { Text("$emoji $label") },
                                    )
                                }
                            }
                        }
                    }
                }
                if (pauses.isNotEmpty()) item {
                    TextButton({ expanded = !expanded }) { Text("Mis pausas (${pauses.size})") }
                }
                if (expanded) items(pauses, key = { "pause-${it.id}" }) { pause ->
                    val before = pause.beforeMood?.let { moods.getValue(it).first } ?: "—"
                    val after = pause.afterMood?.let { moods.getValue(it).first } ?: "—"
                    Text("${dateLabel(pause.day)} · $before → $after", Modifier.padding(vertical = 6.dp))
                }
                if (allHistory.isNotEmpty() && history.isEmpty()) {
                    item {
                        Text("No hay entradas que coincidan con este filtro.", color = palette.onSurfaceVariant)
                    }
                }
                items(history, key = { it.day }) { entry ->
                    Card(
                        onClick = { open(entry.day) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surfaceContainer),
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(dateLabel(entry.day), style = MaterialTheme.typography.titleMedium)
                            entry.mood?.let { mood ->
                                val (emoji, label) = moods.getValue(mood)
                                Text("$emoji  $label")
                            }
                            if (entry.people.isNotEmpty() || entry.activities.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    entry.people.forEach { person ->
                                        LifeBadgePill(
                                            text = person,
                                            icon = Icons.Rounded.Person,
                                            container = palette.primaryContainer.copy(alpha = 0.8f),
                                            content = palette.onPrimaryContainer,
                                        )
                                    }
                                    entry.activities.forEach { activity ->
                                        LifeBadgePill(
                                            text = activity,
                                            icon = Icons.Rounded.Star,
                                            container = palette.tertiaryContainer.copy(alpha = 0.8f),
                                            content = palette.onTertiaryContainer,
                                        )
                                    }
                                }
                            }
                            if (entry.note.isNotEmpty()) Text(entry.note, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        quickAddMode?.let { mode ->
            val isPeople = mode == "people"
            val existingToday = if (isPeople) current?.people.orEmpty() else current?.activities.orEmpty()
            val suggestions = if (isPeople) knownPeople else knownActivities
            QuickLifeItemDialog(
                isPeople = isPeople,
                alreadyAdded = existingToday,
                suggestions = suggestions,
                onDismiss = { quickAddMode = null },
                onAddItems = { added ->
                    if (isPeople) vm.updateJournalQuick(today, addPeople = added)
                    else vm.updateJournalQuick(today, addActivities = added)
                    quickAddMode = null
                },
            )
        }
        editing?.let { day ->
            val dayContext = remember(day, habits, habitEntries) {
                val active = habits.filter { day >= it.createdAt && it.isScheduledOn(day) && !it.isPausedOn(day) }
                val byHabit = habitEntries.filter { it.day == day }.associateBy { it.habitId }
                val met = active.count { h ->
                    val e = byHabit[h.id]
                    e != null && !e.skipped && !e.frozen && (e.compensatedWith.isNotBlank() || h.dayMet(day, e.count))
                }
                val notes = habits.mapNotNull { h ->
                    val e = byHabit[h.id]
                    val comp = e?.compensatedWith?.trim().orEmpty()
                    val n = e?.note?.trim().orEmpty()
                    when {
                        comp.isNotEmpty() && n.isNotEmpty() -> "${h.emoji} ${h.name} → $comp ($n)"
                        comp.isNotEmpty() -> "${h.emoji} ${h.name} → $comp"
                        n.isNotEmpty() -> "${h.emoji} ${h.name}: $n"
                        else -> null
                    }
                }
                DayHabitContext(met, active.size, notes)
            }
            JournalEditor(
                day = day,
                entry = entries.find { it.day == day },
                initialMood = initialMood,
                dayContext = dayContext,
                knownPeople = knownPeople,
                knownActivities = knownActivities,
                onClose = { editing = null },
                onSave = { vm.saveJournal(it); editing = null },
                onDelete = { vm.deleteJournal(day); editing = null },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalLifeRow(
    title: String,
    addLabel: String,
    emptyHint: String,
    icon: ImageVector,
    accentTint: Color,
    chipContainer: Color,
    chipContent: Color,
    items: List<String>,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    Column(
        modifier = if (reduceMotion) Modifier else Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = accentTint)
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = onAdd,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 34.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(addLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
        }
        if (items.isEmpty()) {
            Text(
                emptyHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items.forEach { value ->
                    InputChip(
                        selected = true,
                        onClick = { onRemove(value) },
                        label = { Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingIcon = {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Quitar $value",
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = chipContainer,
                            selectedLabelColor = chipContent,
                            selectedTrailingIconColor = chipContent,
                        ),
                        border = null,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LifeBadgePill(
    text: String,
    icon: ImageVector,
    container: Color,
    content: Color,
) {
    Row(
        Modifier
            .background(container, CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp), tint = content)
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLifeItemDialog(
    isPeople: Boolean,
    alreadyAdded: List<String>,
    suggestions: List<String>,
    onDismiss: () -> Unit,
    onAddItems: (List<String>) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    val existingKeys = remember(alreadyAdded) { alreadyAdded.map(::normalizeLifeKey).toSet() }
    val availableSuggestions = remember(suggestions, existingKeys) {
        suggestions.filter { normalizeLifeKey(it) !in existingKeys }.take(8)
    }
    val accent = if (isPeople) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val parsed = splitLifeInputs(input)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    if (isPeople) Icons.Rounded.Person else Icons.Rounded.Star,
                    contentDescription = null,
                    tint = accent,
                )
                Text(if (isPeople) "Personas de hoy" else "Actividades de hoy")
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= 120) input = it.replace('\n', ' ') },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    label = { Text(if (isPeople) "¿A quién has visto?" else "¿Qué plan o actividad?") },
                    placeholder = { Text(if (isPeople) "Ej. Sebas, Laura" else "Ej. Pádel, Cine, Caminata") },
                    supportingText = { Text("Puedes separar varios con comas.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = if (isPeople) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (parsed.isNotEmpty()) onAddItems(parsed) },
                    ),
                )
                if (availableSuggestions.isNotEmpty()) {
                    Text(
                        if (isPeople) "Frecuentes" else "Sugerencias",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        availableSuggestions.forEach { item ->
                            AssistChip(
                                onClick = { onAddItems(listOf(item)) },
                                label = { Text(item) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAddItems(parsed) },
                enabled = parsed.isNotEmpty(),
            ) {
                Text("Añadir")
            }
        },
        dismissButton = {
            TextButton(onDismiss) { Text("Cancelar") }
        },
    )
}

private data class DayHabitContext(
    val metCount: Int,
    val activeCount: Int,
    val habitNotes: List<String>,
)

@Composable
private fun MoodRow(selected: Mood?, choose: (Mood) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        moods.forEach { (mood, display) ->
            val (emoji, label) = display
            IconToggleButton(
                checked = selected == mood,
                onCheckedChange = { choose(mood) },
                modifier = Modifier.weight(1f).semantics { contentDescription = label },
                colors = IconButtonDefaults.iconToggleButtonColors(checkedContainerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(emoji, fontSize = 26.sp)
            }
        }
    }
    selected?.let { Text(moods.getValue(it).second, style = MaterialTheme.typography.labelLarge) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalEditor(
    day: Long,
    entry: JournalEntry?,
    initialMood: Mood?,
    dayContext: DayHabitContext,
    knownPeople: List<String>,
    knownActivities: List<String>,
    onClose: () -> Unit,
    onSave: (JournalEntry) -> Unit,
    onDelete: () -> Unit,
) {
    var mood by rememberSaveable(day) { mutableStateOf(initialMood ?: entry?.mood) }
    var note by rememberSaveable(day) { mutableStateOf(entry?.note.orEmpty()) }
    var people by remember(day, entry) { mutableStateOf(entry?.people.orEmpty()) }
    var activities by remember(day, entry) { mutableStateOf(entry?.activities.orEmpty()) }
    var personInput by remember(day) { mutableStateOf("") }
    var activityInput by remember(day) { mutableStateOf("") }
    var expandPeople by remember(day) { mutableStateOf(false) }
    var expandActivities by remember(day) { mutableStateOf(false) }
    var deleting by rememberSaveable(day) { mutableStateOf(false) }
    val palette = MaterialTheme.colorScheme

    fun toggleItem(list: List<String>, value: String): List<String> {
        val key = normalizeLifeKey(value)
        return if (list.any { normalizeLifeKey(it) == key }) {
            list.filterNot { normalizeLifeKey(it) == key }
        } else {
            normalizeTags(list + value)
        }
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("¿Eliminar esta entrada?") },
            text = { Text("Se borrarán el estado de ánimo, personas, actividades y la nota del ${dateLabel(day)}.") },
            confirmButton = { TextButton(onDelete) { Text("Eliminar", color = palette.error) } },
            dismissButton = { TextButton({ deleting = false }) { Text("Cancelar") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(dateLabel(day)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (dayContext.activeCount > 0 || dayContext.habitNotes.isNotEmpty()) {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surfaceContainer,
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (dayContext.activeCount > 0) {
                                Text(
                                    "Hábitos ese día: ${dayContext.metCount} de ${dayContext.activeCount} cumplidos",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            dayContext.habitNotes.take(3).forEach { hn ->
                                Text(hn, style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                            }
                        }
                    }
                }
                Text("Estado de ánimo (opcional)", style = MaterialTheme.typography.labelLarge)
                MoodRow(mood) { mood = if (mood == it) null else it }

                OutlinedTextField(
                    note,
                    { note = it },
                    Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 8,
                    label = { Text("Nota (opcional)") },
                    placeholder = { Text("¿Cómo ha ido el día?") },
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    JOURNAL_PROMPTS.forEach { (chip, template) ->
                        AssistChip(
                            onClick = {
                                note = if (note.isBlank()) template else "${note.trimEnd()}\n\n$template"
                            },
                            label = { Text(chip) },
                        )
                    }
                }

                HorizontalDivider(color = palette.outlineVariant.copy(alpha = 0.5f))

                // Compact People section (expandable on demand)
                JournalEditorLifeSection(
                    title = "Personas",
                    icon = Icons.Rounded.Person,
                    accentTint = palette.primary,
                    chipContainer = palette.primaryContainer,
                    chipContent = palette.onPrimaryContainer,
                    selected = people,
                    suggestions = knownPeople,
                    expanded = expandPeople,
                    onToggleExpand = { expandPeople = !expandPeople },
                    input = personInput,
                    onInputChange = { if (it.length <= 80) personInput = it.replace('\n', ' ') },
                    placeholder = "Ej. Sebas, Laura",
                    capitalization = KeyboardCapitalization.Words,
                    onToggleItem = { people = toggleItem(people, it) },
                    onCommitInput = {
                        val parsed = splitLifeInputs(personInput)
                        if (parsed.isNotEmpty()) {
                            people = normalizeTags(people + parsed)
                            personInput = ""
                        }
                    },
                )

                // Compact Activities section (expandable on demand)
                JournalEditorLifeSection(
                    title = "Actividades",
                    icon = Icons.Rounded.Star,
                    accentTint = palette.tertiary,
                    chipContainer = palette.tertiaryContainer,
                    chipContent = palette.onTertiaryContainer,
                    selected = activities,
                    suggestions = knownActivities,
                    expanded = expandActivities,
                    onToggleExpand = { expandActivities = !expandActivities },
                    input = activityInput,
                    onInputChange = { if (it.length <= 80) activityInput = it.replace('\n', ' ') },
                    placeholder = "Ej. Pádel, Cine",
                    capitalization = KeyboardCapitalization.Sentences,
                    onToggleItem = { activities = toggleItem(activities, it) },
                    onCommitInput = {
                        val parsed = splitLifeInputs(activityInput)
                        if (parsed.isNotEmpty()) {
                            activities = normalizeTags(activities + parsed)
                            activityInput = ""
                        }
                    },
                )

                if (entry != null) TextButton({ deleting = true }) {
                    Text("Eliminar entrada", color = palette.error)
                }
            }
        },
        confirmButton = {
            val finalPeople = remember(people, personInput) {
                normalizeTags(people + splitLifeInputs(personInput))
            }
            val finalActivities = remember(activities, activityInput) {
                normalizeTags(activities + splitLifeInputs(activityInput))
            }
            val canSave = mood != null || note.isNotBlank() || finalPeople.isNotEmpty() || finalActivities.isNotEmpty()
            Button(
                onClick = { onSave(JournalEntry(day, mood, note, finalPeople, finalActivities)) },
                enabled = canSave,
            ) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClose) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalEditorLifeSection(
    title: String,
    icon: ImageVector,
    accentTint: Color,
    chipContainer: Color,
    chipContent: Color,
    selected: List<String>,
    suggestions: List<String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    input: String,
    onInputChange: (String) -> Unit,
    placeholder: String,
    capitalization: KeyboardCapitalization,
    onToggleItem: (String) -> Unit,
    onCommitInput: () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    Column(
        modifier = if (reduceMotion) Modifier else Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = accentTint)
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = onToggleExpand,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 32.dp),
            ) {
                Text(if (expanded) "Listo" else "+ Añadir", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (selected.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                selected.forEach { item ->
                    InputChip(
                        selected = true,
                        onClick = { onToggleItem(item) },
                        label = { Text(item) },
                        trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Quitar $item", modifier = Modifier.size(14.dp)) },
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = chipContainer,
                            selectedLabelColor = chipContent,
                            selectedTrailingIconColor = chipContent,
                        ),
                        border = null,
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduceMotion) fadeIn() else fadeIn() + expandVertically(),
            exit = if (reduceMotion) fadeOut() else fadeOut() + shrinkVertically(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = onInputChange,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(placeholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = capitalization,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onCommitInput() }),
                    )
                    TextButton(
                        onClick = onCommitInput,
                        enabled = splitLifeInputs(input).isNotEmpty() && selected.size < MAX_TAGS_PER_ENTRY,
                    ) { Text("Añadir") }
                }
                val unselectedSuggestions = remember(selected, suggestions) {
                    val keys = selected.map(::normalizeLifeKey).toSet()
                    suggestions.filter { normalizeLifeKey(it) !in keys }.take(6)
                }
                if (unselectedSuggestions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        unselectedSuggestions.forEach { opt ->
                            AssistChip(
                                onClick = { onToggleItem(opt) },
                                enabled = selected.size < MAX_TAGS_PER_ENTRY,
                                label = { Text(opt) },
                            )
                        }
                    }
                }
            }
        }
    }
}
