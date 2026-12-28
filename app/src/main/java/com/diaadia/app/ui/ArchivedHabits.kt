package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.logic.computeStats

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ArchivedHabitsScreen(
    vm: HabitViewModel,
    today: Long,
    onOpen: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val archived by vm.archivedHabits.collectAsState()
    val entries by vm.entries.collectAsState()
    val vacations by vm.vacations.collectAsState()
    val byHabit = remember(entries) { entries.groupBy { it.habitId } }
    var deleting by remember { mutableStateOf<Habit?>(null) }

    deleting?.let { habit ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Eliminar «${habit.name}»?") },
            text = { Text("Se borrará definitivamente junto con todo su historial.") },
            confirmButton = {
                TextButton({
                    vm.delete(habit.id)
                    deleting = null
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancelar") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hábitos archivados") },
                navigationIcon = {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
            )
        },
    ) { padding ->
        if (archived.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
                Text(
                    "No tienes hábitos archivados.\n\nCuando archives un hábito desde su pantalla de edición, dejará de aparecer en Inicio y recordatorios pero conservarás todo su historial aquí.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(archived, key = { it.id }) { habit ->
                    val stats = remember(habit, byHabit[habit.id], today, vacations) {
                        computeStats(habit, byHabit[habit.id].orEmpty(), today, vacations)
                    }
                    val units = if (habit.goalType == GoalType.WEEKLY) "semanas" else "días"
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${habit.emoji} ${habit.name}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            val subtitle = buildList {
                                if (habit.groupName.isNotBlank()) add(habit.groupName)
                                add(habit.description(today))
                                if (stats.bestStreak > 0) add("Mejor racha: ${stats.bestStreak} ${if (stats.bestStreak == 1) units.dropLast(1) else units}")
                                add(if (stats.counts.size == 1) "1 día con registro" else "${stats.counts.size} días con registro")
                            }.joinToString(" · ")
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton({ onOpen(habit.id) }) { Text("Ver historial") }
                                Button({ vm.setArchived(habit, false) }) { Text("Restaurar") }
                                TextButton({ deleting = habit }) { Text("Eliminar") }
                            }
                        }
                    }
                }
            }
        }
    }
}
