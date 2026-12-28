package com.diaadia.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.data.Template
import com.diaadia.app.logic.RoutinePack
import com.diaadia.app.logic.SmartTemplate
import com.diaadia.app.logic.SmartTemplateCatalog
import com.diaadia.app.logic.TemplateCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TemplateGalleryDialog(
    userTemplates: List<Template> = emptyList(),
    existingHabitNames: Set<String> = emptySet(),
    lowestRpgAttribute: RpgAttribute? = null,
    onDismiss: () -> Unit,
    onCustomize: (SmartTemplate) -> Unit,
    onQuickCreate: ((SmartTemplate) -> Unit)? = null,
    onQuickCreateMany: ((List<SmartTemplate>) -> Unit)? = null,
    onSelectUserTemplate: ((Template) -> Unit)? = null,
    onDeleteUserTemplate: ((Long) -> Unit)? = null,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TemplateCategory?>(null) }
    var selectedAttribute by remember { mutableStateOf<RpgAttribute?>(null) }
    var showMineOnly by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val normalizedExisting = remember(existingHabitNames) {
        existingHabitNames.map { it.trim().lowercase() }.toSet()
    }
    fun isAlreadyAdded(tpl: SmartTemplate): Boolean = tpl.name.trim().lowercase() in normalizedExisting

    val filteredSmart = remember(query, selectedCategory, selectedAttribute, showMineOnly) {
        if (showMineOnly) emptyList() else SmartTemplateCatalog.filter(query, selectedCategory, selectedAttribute)
    }
    val filteredUser = remember(userTemplates, query, selectedCategory, selectedAttribute, showMineOnly) {
        if (!showMineOnly && (selectedCategory != null || selectedAttribute != null)) emptyList()
        else userTemplates.filter { t ->
            val q = query.trim().lowercase()
            q.isEmpty() || t.name.lowercase().contains(q) || t.unit.lowercase().contains(q)
        }
    }
    val rpgAttributes = remember { RpgAttribute.entries.filter { it != RpgAttribute.AUTO } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Catálogo de plantillas")
                            Text(
                                "${SmartTemplateCatalog.ALL.size} plantillas · ${SmartTemplateCatalog.PACKS.size} packs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar catálogo")
                        }
                    },
                )
            },
            bottomBar = {
                if (selectedIds.isNotEmpty() && onQuickCreateMany != null) {
                    Surface(
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton({ selectedIds = emptySet() }) { Text("Limpiar") }
                            Button(
                                onClick = {
                                    val chosen = SmartTemplateCatalog.ALL.filter { it.id in selectedIds }
                                    if (chosen.isNotEmpty()) onQuickCreateMany(chosen)
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    "Añadir ${selectedIds.size} ${if (selectedIds.size == 1) "hábito" else "hábitos"}",
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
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

                    // Smart D&D recommendation banner for lowest hero attribute!
                    if (lowestRpgAttribute != null && lowestRpgAttribute != RpgAttribute.AUTO &&
                        selectedAttribute == null && query.isBlank() && !showMineOnly
                    ) {
                        item {
                            Surface(
                                onClick = { selectedAttribute = lowestRpgAttribute; selectedCategory = null },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, Color(lowestRpgAttribute.color).copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(lowestRpgAttribute.emoji, style = MaterialTheme.typography.titleLarge)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Recomendado para tu personaje D&D",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "Sube ${lowestRpgAttribute.label} (${lowestRpgAttribute.shortLabel}) con estos hábitos →",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 1-Tap Routine Packs carousel (only shown when browsing unfiltered!)
                    if (onQuickCreateMany != null && query.isBlank() && selectedCategory == null && selectedAttribute == null && !showMineOnly) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "⚡ Packs de rutinas en 1 toque",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(SmartTemplateCatalog.PACKS, key = { it.id }) { pack ->
                                        val packTemplates = remember(pack) { pack.templateIds.mapNotNull { SmartTemplateCatalog.byId(it) } }
                                        val freshTemplates = remember(packTemplates, normalizedExisting) {
                                            packTemplates.filter { !isAlreadyAdded(it) }
                                        }
                                        RoutinePackCard(
                                            pack = pack,
                                            totalCount = packTemplates.size,
                                            newCount = freshTemplates.size,
                                            onAddPack = {
                                                if (freshTemplates.isNotEmpty()) onQuickCreateMany(freshTemplates)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Category filter row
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
                                        onClick = { showMineOnly = !showMineOnly; selectedCategory = null; selectedAttribute = null },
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

                    // D&D Attribute filter strip
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedAttribute == null,
                                    onClick = { selectedAttribute = null },
                                    label = { Text("🎲 Todos D&D") },
                                )
                            }
                            items(rpgAttributes) { attr ->
                                FilterChip(
                                    selected = selectedAttribute == attr,
                                    onClick = {
                                        showMineOnly = false
                                        selectedAttribute = if (selectedAttribute == attr) null else attr
                                    },
                                    label = { Text("${attr.emoji} ${attr.shortLabel}") },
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
                                Text("No encontramos plantillas con esos filtros.", style = MaterialTheme.typography.titleSmall)
                                TextButton({ query = ""; selectedCategory = null; selectedAttribute = null; showMineOnly = false }) {
                                    Text("Limpiar filtros")
                                }
                            }
                        }
                    } else if (selectedCategory == null && selectedAttribute == null && query.isBlank() && !showMineOnly) {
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
                                    val already = isAlreadyAdded(tpl)
                                    SmartTemplateCard(
                                        template = tpl,
                                        alreadyAdded = already,
                                        multiSelected = tpl.id in selectedIds,
                                        onToggleSelect = if (onQuickCreateMany != null && !already) {
                                            { selectedIds = if (tpl.id in selectedIds) selectedIds - tpl.id else selectedIds + tpl.id }
                                        } else null,
                                        onCustomize = { onCustomize(tpl) },
                                        onQuickCreate = if (!already) onQuickCreate?.let { cb -> { cb(tpl) } } else null,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredSmart, key = { it.id }) { tpl ->
                            val already = isAlreadyAdded(tpl)
                            SmartTemplateCard(
                                template = tpl,
                                alreadyAdded = already,
                                multiSelected = tpl.id in selectedIds,
                                onToggleSelect = if (onQuickCreateMany != null && !already) {
                                    { selectedIds = if (tpl.id in selectedIds) selectedIds - tpl.id else selectedIds + tpl.id }
                                } else null,
                                onCustomize = { onCustomize(tpl) },
                                onQuickCreate = if (!already) onQuickCreate?.let { cb -> { cb(tpl) } } else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutinePackCard(
    pack: RoutinePack,
    totalCount: Int,
    newCount: Int,
    onAddPack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.width(214.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pack.emoji, style = MaterialTheme.typography.titleLarge)
                Text(
                    pack.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                pack.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            FilledTonalButton(
                onClick = onAddPack,
                enabled = newCount > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    when {
                        newCount == 0 -> "✓ Ya tienes el pack"
                        newCount < totalCount -> "+ Añadir $newCount nuevos"
                        else -> "+ Añadir pack ($totalCount)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartTemplateCard(
    template: SmartTemplate,
    alreadyAdded: Boolean = false,
    multiSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    onCustomize: () -> Unit,
    onQuickCreate: (() -> Unit)?,
) {
    val accent = Color(template.color)
    val colors = MaterialTheme.colorScheme
    val attr = remember(template) { template.resolvedAttribute() }
    Card(
        onClick = onCustomize,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (multiSelected) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceContainer,
        ),
        border = if (multiSelected) BorderStroke(1.5.dp, colors.primary) else null,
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            template.name,
                            Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color(attr.color).copy(alpha = 0.18f),
                        ) {
                            Text(
                                "${attr.emoji} ${attr.shortLabel}",
                                Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        template.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onToggleSelect != null) {
                    Surface(
                        onClick = onToggleSelect,
                        shape = CircleShape,
                        color = if (multiSelected) colors.primary else colors.surfaceContainerHigh,
                        contentColor = if (multiSelected) colors.onPrimary else colors.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (multiSelected) Icon(Icons.Default.Check, contentDescription = "Deseleccionar", modifier = Modifier.size(16.dp))
                            else Text("+", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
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
                if (alreadyAdded) {
                    Surface(
                        shape = CircleShape,
                        color = colors.secondaryContainer,
                    ) {
                        Text(
                            "✓ Ya añadido",
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSecondaryContainer,
                            maxLines = 1,
                        )
                    }
                } else if (onQuickCreate != null) {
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
