package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.CapsuleTrigger
import com.diaadia.app.data.TimeCapsule
import com.diaadia.app.logic.CapsuleStatus
import com.diaadia.app.logic.bestDailyStreak
import com.diaadia.app.logic.capsuleRemainingText
import com.diaadia.app.logic.capsuleStatus
import com.diaadia.app.logic.capsuleTriggerLabel
import com.diaadia.app.logic.computeStats
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val letterDateFmt = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeCapsuleScreen(
    vm: HabitViewModel,
    today: Long,
    onBack: () -> Unit,
) {
    val capsules by vm.capsules.collectAsState()
    val habits by vm.habits.collectAsState()
    val archivedHabits by vm.archivedHabits.collectAsState()
    val entries by vm.entries.collectAsState()
    val vacations by vm.vacations.collectAsState()
    val stats = remember(habits, archivedHabits, entries, today, vacations) {
        val byHabit = entries.groupBy { it.habitId }
        (habits + archivedHabits).map { computeStats(it, byHabit[it.id].orEmpty(), today, vacations) }
    }
    val bestStreak = remember(stats) { stats.bestDailyStreak() }
    val totalCompletions = remember(stats) { stats.sumOf { it.successes } }

    var creating by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<TimeCapsule?>(null) }
    var deleting by remember { mutableStateOf<TimeCapsule?>(null) }

    if (creating) {
        NewCapsuleDialog(
            today = today,
            bestStreak = bestStreak,
            totalCompletions = totalCompletions,
            onDismiss = { creating = false },
            onSave = { capsule ->
                vm.saveCapsule(capsule)
                creating = false
            },
        )
    }

    reading?.let { capsule ->
        AlertDialog(
            onDismissRequest = { reading = null },
            title = { Text(capsule.title.ifBlank { "Carta para tu yo futuro" }) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Escrita el ${LocalDate.ofEpochDay(capsule.createdAt).format(letterDateFmt)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(capsule.message, style = MaterialTheme.typography.bodyLarge)
                }
            },
            confirmButton = { Button({ reading = null }) { Text("Cerrar") } },
        )
    }

    deleting?.let { capsule ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Borrar cápsula?") },
            text = { Text("Se eliminará este mensaje de forma permanente.") },
            confirmButton = {
                TextButton({
                    vm.deleteCapsule(capsule.id)
                    deleting = null
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancelar") } },
        )
    }

    val grouped = remember(capsules, today, bestStreak, totalCompletions) {
        capsules.groupBy { capsuleStatus(it, today, bestStreak, totalCompletions) }
    }
    val ready = grouped[CapsuleStatus.READY].orEmpty()
    val locked = grouped[CapsuleStatus.LOCKED].orEmpty()
    val opened = grouped[CapsuleStatus.OPENED].orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cápsula del tiempo") },
                navigationIcon = {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Default.Add, "Nueva cápsula")
            }
        },
    ) { padding ->
        if (capsules.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("⏳", style = MaterialTheme.typography.displayMedium)
                    Text(
                        "Escribe una carta a tu yo futuro",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Guarda un mensaje de ánimo para abrirlo en una fecha especial, al lograr una racha o al sumar objetivos cumplidos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button({ creating = true }) { Text("Crear primera cápsula") }
                }
            }
        } else {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (ready.isNotEmpty()) {
                    item {
                        Text("Listas para abrir", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(ready, key = { it.id }) { capsule ->
                        CapsuleCard(
                            capsule = capsule,
                            status = CapsuleStatus.READY,
                            remaining = capsuleRemainingText(capsule, today, bestStreak, totalCompletions),
                            onOpen = {
                                vm.openCapsule(capsule.id)
                                reading = capsule.copy(openedAt = today)
                            },
                            onDelete = { deleting = capsule },
                        )
                    }
                }
                if (locked.isNotEmpty()) {
                    item {
                        Text("Selladas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(locked, key = { it.id }) { capsule ->
                        CapsuleCard(
                            capsule = capsule,
                            status = CapsuleStatus.LOCKED,
                            remaining = capsuleRemainingText(capsule, today, bestStreak, totalCompletions),
                            onOpen = {},
                            onDelete = { deleting = capsule },
                        )
                    }
                }
                if (opened.isNotEmpty()) {
                    item {
                        Text("Abiertas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(opened, key = { it.id }) { capsule ->
                        CapsuleCard(
                            capsule = capsule,
                            status = CapsuleStatus.OPENED,
                            remaining = capsuleRemainingText(capsule, today, bestStreak, totalCompletions),
                            onOpen = { reading = capsule },
                            onDelete = { deleting = capsule },
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun CapsuleCard(
    capsule: TimeCapsule,
    status: CapsuleStatus,
    remaining: String,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val container = when (status) {
        CapsuleStatus.READY -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val icon = when (status) {
                CapsuleStatus.READY -> "💌"
                CapsuleStatus.LOCKED -> "🔒"
                CapsuleStatus.OPENED -> "📖"
            }
            Text(
                "$icon ${capsule.title.ifBlank { "Carta para tu yo futuro" }}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(capsuleTriggerLabel(capsule), style = MaterialTheme.typography.bodySmall)
            Text(
                remaining,
                style = MaterialTheme.typography.bodySmall,
                color = if (status == CapsuleStatus.READY) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (status) {
                    CapsuleStatus.READY -> Button(onOpen) { Text("Abrir cápsula") }
                    CapsuleStatus.OPENED -> OutlinedButton(onOpen) { Text("Volver a leer") }
                    CapsuleStatus.LOCKED -> {}
                }
                TextButton(onDelete) { Text("Borrar") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewCapsuleDialog(
    today: Long,
    bestStreak: Int,
    totalCompletions: Int,
    onDismiss: () -> Unit,
    onSave: (TimeCapsule) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf(CapsuleTrigger.DATE) }
    var numberText by remember { mutableStateOf("30") }
    val value = numberText.toLongOrNull()
    val reached = when (trigger) {
        CapsuleTrigger.DATE -> 0
        CapsuleTrigger.STREAK -> bestStreak
        CapsuleTrigger.COMPLETIONS -> totalCompletions
    }
    val valid = message.isNotBlank() && value != null && value > reached

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva cápsula del tiempo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    title,
                    { title = it.take(60) },
                    label = { Text("Título (opcional)") },
                    placeholder = { Text("Ej. Cuando cumpla un mes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    message,
                    { message = it.take(1500) },
                    label = { Text("Mensaje para tu yo futuro") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("¿Cuándo quieres abrirla?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(trigger == CapsuleTrigger.DATE, { trigger = CapsuleTrigger.DATE; numberText = "30" },
                        label = { Text("En X días") })
                    FilterChip(trigger == CapsuleTrigger.STREAK, { trigger = CapsuleTrigger.STREAK; numberText = "14" },
                        label = { Text("Racha") })
                    FilterChip(trigger == CapsuleTrigger.COMPLETIONS, { trigger = CapsuleTrigger.COMPLETIONS; numberText = "50" },
                        label = { Text("Objetivos") })
                }
                val presets = when (trigger) {
                    CapsuleTrigger.DATE -> listOf("7" to "7 d", "30" to "30 d", "90" to "90 d", "365" to "1 año")
                    CapsuleTrigger.STREAK -> listOf("7" to "7 d", "14" to "14 d", "30" to "30 d", "60" to "60 d")
                    CapsuleTrigger.COMPLETIONS -> listOf("10" to "10", "25" to "25", "50" to "50", "100" to "100")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (preset, label) ->
                        FilterChip(numberText == preset, { numberText = preset }, label = { Text(label) })
                    }
                }
                OutlinedTextField(
                    numberText,
                    { numberText = it.filter(Char::isDigit).take(6) },
                    label = {
                        Text(when (trigger) {
                            CapsuleTrigger.DATE -> "Dentro de cuántos días"
                            CapsuleTrigger.STREAK -> "Días de racha objetivo"
                            CapsuleTrigger.COMPLETIONS -> "Total de objetivos cumplidos"
                        })
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = value != null && value <= reached,
                    supportingText = {
                        when {
                            value == null || value <= 0 -> Text("Introduce un número positivo.")
                            trigger == CapsuleTrigger.DATE -> Text("Se abre el ${LocalDate.ofEpochDay(today + value).format(letterDateFmt)}")
                            value <= reached -> Text("Ya has llegado a $reached. Elige un hito mayor.")
                            trigger == CapsuleTrigger.STREAK -> Text("Mejor racha confirmada de hábitos diarios: $reached")
                            else -> Text("Objetivos cumplidos: $reached")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = requireNotNull(value)
                    val target = if (trigger == CapsuleTrigger.DATE) today + v else v
                    onSave(TimeCapsule(title = title.trim(), message = message.trim(), createdAt = today,
                        triggerType = trigger, targetValue = target))
                },
                enabled = valid,
            ) { Text("Sellar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
