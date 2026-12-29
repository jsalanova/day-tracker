package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.Mood
import com.diaadia.app.logic.dayMet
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

@Composable
fun JournalScreen(vm: HabitViewModel, today: Long, host: SnackbarHostState, navigate: (Screen) -> Unit) {
    val journal by vm.journal.collectAsState(initial = null)
    val pauses by vm.pauses.collectAsState(initial = emptyList())
    val habits by vm.habits.collectAsState()
    val habitEntries by vm.entries.collectAsState()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var moodFilter by rememberSaveable { mutableStateOf<Mood?>(null) }
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var initialMood by rememberSaveable { mutableStateOf<Mood?>(null) }
    fun open(day: Long, mood: Mood? = null) {
        initialMood = mood
        editing = day
    }

    Scaffold(bottomBar = { MainNavigation(Screen.Journal, navigate) }, snackbarHost = { SnackbarHost(host) }) { padding ->
        val entries = journal ?: return@Scaffold
        val current = entries.find { it.day == today }
        val allHistory = entries.filter { it.day < today }
        val query = searchQuery.trim()
        val history = allHistory.filter { entry ->
            (moodFilter == null || entry.mood == moodFilter) &&
                (query.isEmpty() || entry.note.contains(query, ignoreCase = true) || dateLabel(entry.day).contains(query, ignoreCase = true))
        }
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text("Diario", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text(dateLabel(today), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("¿Cómo te sientes hoy?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Surface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                    MoodRow(current?.mood) { open(today, it) }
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (allHistory.size >= 2) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it.take(60) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Buscar en tus notas…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        Text("No hay entradas que coincidan con este filtro.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(history, key = { it.day }) { entry ->
                    Card(
                        onClick = { open(entry.day) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(dateLabel(entry.day), style = MaterialTheme.typography.titleMedium)
                            entry.mood?.let { mood ->
                                val (emoji, label) = moods.getValue(mood)
                                Text("$emoji  $label")
                            }
                            if (entry.note.isNotEmpty()) Text(entry.note, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        editing?.let { day ->
            val dayContext = remember(day, habits, habitEntries) {
                val active = habits.filter { day >= it.createdAt && it.isScheduledOn(day) && !it.isPausedOn(day) }
                val byHabit = habitEntries.filter { it.day == day }.associateBy { it.habitId }
                val met = active.count { h ->
                    val e = byHabit[h.id]
                    e != null && !e.skipped && !e.frozen && h.dayMet(day, e.count)
                }
                val notes = habits.mapNotNull { h ->
                    val n = byHabit[h.id]?.note?.trim().orEmpty()
                    if (n.isNotEmpty()) "${h.emoji} ${h.name}: $n" else null
                }
                DayHabitContext(met, active.size, notes)
            }
            JournalEditor(
                day = day,
                entry = entries.find { it.day == day },
                initialMood = initialMood,
                dayContext = dayContext,
                onClose = { editing = null },
                onSave = { vm.saveJournal(it); editing = null },
                onDelete = { vm.deleteJournal(day); editing = null },
            )
        }
    }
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
    onClose: () -> Unit,
    onSave: (JournalEntry) -> Unit,
    onDelete: () -> Unit,
) {
    var mood by rememberSaveable(day) { mutableStateOf(initialMood ?: entry?.mood) }
    var note by rememberSaveable(day) { mutableStateOf(entry?.note.orEmpty()) }
    var deleting by rememberSaveable(day) { mutableStateOf(false) }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("¿Eliminar esta entrada?") },
            text = { Text("Se borrarán el estado de ánimo y la nota del ${dateLabel(day)}.") },
            confirmButton = { TextButton(onDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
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
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (dayContext.activeCount > 0) {
                                Text(
                                    "Hábitos ese día: ${dayContext.metCount} de ${dayContext.activeCount} cumplidos",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            dayContext.habitNotes.take(3).forEach { hn ->
                                Text(hn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Text("Estado de ánimo (opcional)")
                MoodRow(mood) { mood = if (mood == it) null else it }
                Text("Preguntas guía (opcional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                OutlinedTextField(
                    note,
                    { note = it },
                    Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 8,
                    label = { Text("Nota (opcional)") },
                    placeholder = { Text("¿Cómo ha ido el día?") },
                )
                if (entry != null) TextButton({ deleting = true }) {
                    Text("Eliminar entrada", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button({ onSave(JournalEntry(day, mood, note)) }, enabled = mood != null || note.isNotBlank()) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClose) { Text("Cancelar") } },
    )
}
