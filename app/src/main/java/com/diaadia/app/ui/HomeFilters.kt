package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.diaadia.app.logic.HabitFilter

internal class HomeFilters {
    var group by mutableStateOf<String?>(null)
    var status by mutableStateOf(HabitFilter.ALL)
    var query by mutableStateOf("")
    var searchOpen by mutableStateOf(false)

    fun reset() {
        group = null
        status = HabitFilter.ALL
        query = ""
        searchOpen = false
    }
}

@Composable
internal fun FilterBar(
    filters: HomeFilters,
    group: String?,
    groups: List<String>,
    ungrouped: Boolean,
    paused: Boolean,
    exceeded: Boolean,
    showSearch: Boolean = false,
    compactMode: Boolean = false,
    onToggleCompact: (() -> Unit)? = null,
    onReorder: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (groups.isNotEmpty()) {
                Box(Modifier.widthIn(max = 136.dp)) {
                    FilterChip(group != null, { expanded = true },
                        label = { Text(group?.ifEmpty { "Sin grupo" } ?: "Grupos", maxLines = 1) },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, "Elegir grupo") })
                    DropdownMenu(expanded, { expanded = false }) {
                        val options = listOf(null) + groups + if (ungrouped) listOf("") else emptyList()
                        options.forEach { name ->
                            DropdownMenuItem(text = { Text(name?.ifEmpty { "Sin grupo" } ?: "Todos los grupos") },
                                onClick = { filters.group = name; expanded = false })
                        }
                    }
                }
            }
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!paused) {
                    HabitFilter.entries.forEach { option ->
                        if (option != HabitFilter.OVER || exceeded || filters.status == option) item {
                            FilterChip(filters.status == option, { filters.status = option },
                                label = { Text(option.label, maxLines = 1, softWrap = false) })
                        }
                    }
                }
                if (onReorder != null) item {
                    AssistChip(onClick = onReorder, label = { Text("⇅ Ordenar", maxLines = 1, softWrap = false) })
                }
                if (onToggleCompact != null) item {
                    FilterChip(
                        selected = compactMode,
                        onClick = onToggleCompact,
                        label = { Text(if (compactMode) "▤ Compacta" else "▦ Vista", maxLines = 1, softWrap = false) },
                    )
                }
                if (showSearch || filters.searchOpen) item {
                    FilterChip(
                        selected = filters.searchOpen || filters.query.isNotBlank(),
                        onClick = {
                            if (filters.searchOpen) {
                                filters.searchOpen = false
                                filters.query = ""
                            } else {
                                filters.searchOpen = true
                            }
                        },
                        label = { Text("🔍 Buscar", maxLines = 1, softWrap = false) },
                    )
                }
            }
        }
        if (filters.searchOpen) {
            OutlinedTextField(
                value = filters.query,
                onValueChange = { filters.query = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar hábito por nombre o grupo…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (filters.query.isNotEmpty()) {
                        IconButton({ filters.query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
            )
        }
    }
}
