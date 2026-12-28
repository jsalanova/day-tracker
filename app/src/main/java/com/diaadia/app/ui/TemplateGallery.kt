package com.diaadia.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diaadia.app.data.Template
import com.diaadia.app.logic.SmartTemplate
import com.diaadia.app.logic.SmartTemplateCatalog
import com.diaadia.app.logic.TemplateCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TemplateGalleryDialog(
    userTemplates: List<Template> = emptyList(),
    onDismiss: () -> Unit,
    onCustomize: (SmartTemplate) -> Unit,
    onQuickCreate: ((SmartTemplate) -> Unit)? = null,
    onSelectUserTemplate: ((Template) -> Unit)? = null,
    onDeleteUserTemplate: ((Long) -> Unit)? = null,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TemplateCategory?>(null) }
    var showMineOnly by remember { mutableStateOf(false) }

    val filteredSmart = remember(query, selectedCategory, showMineOnly) {
        if (showMineOnly) emptyList() else SmartTemplateCatalog.filter(query, selectedCategory)
    }
    val filteredUser = remember(userTemplates, query, selectedCategory, showMineOnly) {
        if (!showMineOnly && selectedCategory != null) emptyList()
        else userTemplates.filter { t ->
            val q = query.trim().lowercase()
            q.isEmpty() || t.name.lowercase().contains(q) || t.unit.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Catálogo de plantillas") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar catálogo")
                        }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(50) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Buscar hábito…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton({ query = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                                    }
                                }
                            },
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null && !showMineOnly,
                                    onClick = { selectedCategory = null; showMineOnly = false },
                                    label = { Text("Todas (${SmartTemplateCatalog.ALL.size})") },
                                )
                            }
                            if (userTemplates.isNotEmpty() && onSelectUserTemplate != null) {
                                item {
                                    FilterChip(
                                        selected = showMineOnly,
                                        onClick = { showMineOnly = !showMineOnly; selectedCategory = null },
                                        label = { Text("⭐ Mías (${userTemplates.size})") },
                                    )
                                }
                            }
                            items(TemplateCategory.entries) { cat ->
                                val count = SmartTemplateCatalog.ALL.count { it.category == cat }
                                FilterChip(
                                    selected = !showMineOnly && selectedCategory == cat,
                                    onClick = {
                                        showMineOnly = false
                                        selectedCategory = if (selectedCategory == cat) null else cat
                                    },
                                    label = { Text("${cat.emoji} ${cat.label} ($count)") },
                                )
                            }
                        }
                    }

                    if (filteredUser.isNotEmpty() && onSelectUserTemplate != null) {
                        item {
                            Text(
                                "⭐ Tus plantillas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(filteredUser, key = { "user:${it.id}" }) { t ->
                            Card(
                                onClick = { onSelectUserTemplate(t) },
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        Modifier.size(40.dp).background(Color(t.color).copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) { Text(t.emoji, style = MaterialTheme.typography.titleLarge) }
                                    Column(Modifier.weight(1f)) {
                                        Text(t.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(t.goalType.description(t.target, t.unit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (onDeleteUserTemplate != null && t.id != 0L) {
                                        TextButton({ onDeleteUserTemplate(t.id) }) { Text("Borrar") }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredSmart.isEmpty() && filteredUser.isEmpty()) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("🔍", style = MaterialTheme.typography.headlineMedium)
                                Text("No encontramos plantillas para «$query».", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Puedes volver atrás y crear tu hábito totalmente personalizado.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else if (selectedCategory == null && query.isBlank() && !showMineOnly) {
                        TemplateCategory.entries.forEach { cat ->
                            val list = filteredSmart.filter { it.category == cat }
                            if (list.isNotEmpty()) {
                                item(key = "cat:${cat.name}") {
                                    Text(
                                        "${cat.emoji} ${cat.label}",
                                        Modifier.padding(top = 6.dp),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                items(list, key = { it.id }) { tpl ->
                                    SmartTemplateCard(tpl, onCustomize = { onCustomize(tpl) }, onQuickCreate = onQuickCreate?.let { cb -> { cb(tpl) } })
                                }
                            }
                        }
                    } else {
                        items(filteredSmart, key = { it.id }) { tpl ->
                            SmartTemplateCard(tpl, onCustomize = { onCustomize(tpl) }, onQuickCreate = onQuickCreate?.let { cb -> { cb(tpl) } })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartTemplateCard(
    template: SmartTemplate,
    onCustomize: () -> Unit,
    onQuickCreate: (() -> Unit)?,
) {
    val accent = Color(template.color)
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onCustomize,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(40.dp).background(accent.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(template.emoji, style = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        template.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        template.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlowRow(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    template.badges().take(3).forEach { badge ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surface,
                        ) {
                            Text(
                                badge,
                                Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onCustomize,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 32.dp),
                ) { Text("Personalizar", style = MaterialTheme.typography.labelMedium) }
                if (onQuickCreate != null) {
                    FilledTonalButton(
                        onClick = onQuickCreate,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) { Text("+ Crear ya", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}
