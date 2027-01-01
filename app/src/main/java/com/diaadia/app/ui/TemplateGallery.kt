package com.diaadia.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.parseExtraConfig
import com.diaadia.app.logic.RoutinePack
import com.diaadia.app.logic.SmartTemplate
import com.diaadia.app.logic.SmartTemplateCatalog
import com.diaadia.app.logic.TemplateCategory
import com.diaadia.app.logic.TemplateMechanicFilter
import com.diaadia.app.logic.normalizeSearchText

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
    var selectedMechanic by remember { mutableStateOf(TemplateMechanicFilter.ALL) }
    var showRpgFilterRow by remember { mutableStateOf(false) }
    var showMineOnly by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var previewPack by remember { mutableStateOf<RoutinePack?>(null) }
    var previewTemplate by remember { mutableStateOf<SmartTemplate?>(null) }

    val normalizedExisting = remember(existingHabitNames) {
        existingHabitNames.map(::normalizeSearchText).toSet()
    }
    fun isAlreadyAdded(tpl: SmartTemplate): Boolean = normalizeSearchText(tpl.name) in normalizedExisting

    val filteredSmart = remember(query, selectedCategory, selectedAttribute, selectedMechanic, showMineOnly) {
        if (showMineOnly) emptyList()
        else SmartTemplateCatalog.filter(query, selectedCategory, selectedAttribute, selectedMechanic)
    }
    val filteredUser = remember(userTemplates, query, selectedCategory, selectedAttribute, selectedMechanic, showMineOnly) {
        if (!showMineOnly && (selectedCategory != null || selectedAttribute != null || selectedMechanic != TemplateMechanicFilter.ALL)) {
            emptyList()
        } else {
            val q = normalizeSearchText(query)
            userTemplates.filter { t ->
                q.isEmpty() || normalizeSearchText("${t.name} ${t.unit}").contains(q)
            }
        }
    }
    val rpgAttributes = remember { RpgAttribute.entries.filter { it != RpgAttribute.AUTO } }
    val isBrowsingAll = query.isBlank() && selectedCategory == null && selectedAttribute == null &&
        selectedMechanic == TemplateMechanicFilter.ALL && !showMineOnly

    // Interactive Pack Preview Sheet/Dialog (lets user see & uncheck habits before adding!)
    previewPack?.let { pack ->
        val packTemplates = remember(pack) { pack.templateIds.mapNotNull { SmartTemplateCatalog.byId(it) } }
        PackPreviewDialog(
            pack = pack,
            templates = packTemplates,
            isAlreadyAdded = ::isAlreadyAdded,
            onDismiss = { previewPack = null },
            onConfirm = { chosen ->
                previewPack = null
                if (chosen.isNotEmpty()) onQuickCreateMany?.invoke(chosen)
            },
        )
    }

    // Rich Template Detail Preview Dialog (shows exercises, checklist, cue, project & D&D attribute!)
    previewTemplate?.let { tpl ->
        val already = isAlreadyAdded(tpl)
        TemplateDetailPreviewDialog(
            template = tpl,
            alreadyAdded = already,
            onDismiss = { previewTemplate = null },
            onCustomize = {
                previewTemplate = null
                onCustomize(tpl)
            },
            onQuickCreate = if (!already && onQuickCreate != null) {
                {
                    previewTemplate = null
                    onQuickCreate(tpl)
                }
            } else null,
        )
    }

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
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // 1. Accent-insensitive Search Bar
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(50) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Buscar hábito o meta…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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

                    // 2. Category Filter Row (kept as first horizontal LazyRow for instant access & E2E stability)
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
                                        onClick = {
                                            showMineOnly = !showMineOnly
                                            selectedCategory = null
                                            selectedAttribute = null
                                            selectedMechanic = TemplateMechanicFilter.ALL
                                        },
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

                    // 3. Collapsible Mechanic + D&D Attribute Filters (keeps screen calm on first open!)
                    item {
                        val activeExtraCount = (if (selectedAttribute != null) 1 else 0) +
                            (if (selectedMechanic != TemplateMechanicFilter.ALL) 1 else 0)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = showRpgFilterRow || activeExtraCount > 0,
                                    onClick = { showRpgFilterRow = !showRpgFilterRow },
                                    label = {
                                        Text(
                                            if (activeExtraCount > 0) "Filtros ($activeExtraCount)" else "Filtros · Tipo y D&D",
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                )
                                if (activeExtraCount > 0) {
                                    TextButton(
                                        onClick = {
                                            selectedAttribute = null
                                            selectedMechanic = TemplateMechanicFilter.ALL
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) { Text("Limpiar") }
                                }
                            }
                            AnimatedVisibility(visible = showRpgFilterRow || activeExtraCount > 0) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(TemplateMechanicFilter.entries.filter { it != TemplateMechanicFilter.ALL }) { mech ->
                                            FilterChip(
                                                selected = selectedMechanic == mech,
                                                onClick = {
                                                    showMineOnly = false
                                                    selectedMechanic = if (selectedMechanic == mech) TemplateMechanicFilter.ALL else mech
                                                },
                                                label = { Text("${mech.emoji} ${mech.label}") },
                                            )
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = selectedAttribute == null,
                                                onClick = { selectedAttribute = null },
                                                label = { Text("🎲 Todos") },
                                            )
                                        }
                                        items(rpgAttributes) { attr ->
                                            FilterChip(
                                                selected = selectedAttribute == attr,
                                                onClick = {
                                                    showMineOnly = false
                                                    selectedAttribute = if (selectedAttribute == attr) null else attr
                                                },
                                                label = { Text("${attr.emoji} ${attr.label}") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Smart D&D Hero Recommendation Banner (compact 1-row card)
                    if (lowestRpgAttribute != null && lowestRpgAttribute != RpgAttribute.AUTO && isBrowsingAll) {
                        item {
                            Surface(
                                onClick = {
                                    selectedAttribute = lowestRpgAttribute
                                    showRpgFilterRow = true
                                    selectedCategory = null
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, Color(lowestRpgAttribute.color).copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(lowestRpgAttribute.emoji, style = MaterialTheme.typography.titleMedium)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Sugerencia D&D · Sube ${lowestRpgAttribute.label} (${lowestRpgAttribute.shortLabel})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "Toca para ver hábitos que entrenan tu atributo más bajo →",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Interactive Routine Packs Carousel (tap to preview & customize included habits!)
                    if (onQuickCreateMany != null && isBrowsingAll) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "⚡ Packs de rutinas",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        "Toca un pack para elegir qué incluir",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(SmartTemplateCatalog.PACKS, key = { it.id }) { pack ->
                                        val packTemplates = remember(pack) { pack.templateIds.mapNotNull { SmartTemplateCatalog.byId(it) } }
                                        val freshTemplates = remember(packTemplates, normalizedExisting) {
                                            packTemplates.filter { !isAlreadyAdded(it) }
                                        }
                                        RoutinePackCard(
                                            pack = pack,
                                            templates = packTemplates,
                                            newCount = freshTemplates.size,
                                            onPreview = { previewPack = pack },
                                            onAddPack = {
                                                if (freshTemplates.isNotEmpty()) previewPack = pack
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6. User-saved Templates (now showing rich extraConfig badges!)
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
                            val extra = remember(t.extraConfig) { t.parseExtraConfig() }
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
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(t.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        val extraTags = buildList {
                                            add(t.goalType.description(t.target, t.unit, extra.scale))
                                            if (extra.mode != TrackingMode.STANDARD) add("${extra.mode.emoji} ${extra.mode.label}")
                                            if (extra.timerMinutes > 0) add("⏲ ${extra.timerMinutes}m")
                                            if (extra.subtasks.isNotEmpty()) add("☑️ ${extra.subtasks.size} pasos")
                                            if (extra.workoutPlans.isNotEmpty()) add("🏋️ ${extra.workoutPlans.size} rutinas")
                                        }.joinToString(" · ")
                                        Text(
                                            extraTags,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (onDeleteUserTemplate != null && t.id != 0L) {
                                        TextButton({ onDeleteUserTemplate(t.id) }) { Text("Borrar") }
                                    }
                                }
                            }
                        }
                    }

                    // 7. Results Header when actively filtering
                    if (!isBrowsingAll && (filteredSmart.isNotEmpty() || filteredUser.isNotEmpty())) {
                        item {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val count = filteredSmart.size + filteredUser.size
                                Text(
                                    "$count ${if (count == 1) "resultado" else "resultados"}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(
                                    onClick = {
                                        query = ""
                                        selectedCategory = null
                                        selectedAttribute = null
                                        selectedMechanic = TemplateMechanicFilter.ALL
                                        showMineOnly = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) { Text("Limpiar filtros") }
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
                                TextButton({
                                    query = ""
                                    selectedCategory = null
                                    selectedAttribute = null
                                    selectedMechanic = TemplateMechanicFilter.ALL
                                    showMineOnly = false
                                }) {
                                    Text("Limpiar filtros")
                                }
                            }
                        }
                    } else if (isBrowsingAll) {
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
                                        onPreview = { previewTemplate = tpl },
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
                                onPreview = { previewTemplate = tpl },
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
    templates: List<SmartTemplate>,
    newCount: Int,
    onPreview: () -> Unit,
    onAddPack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val emojiPreview = remember(templates) { templates.joinToString(" ") { it.emoji } }
    Card(
        onClick = onPreview,
        modifier = Modifier.width(244.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pack.emoji, style = MaterialTheme.typography.titleLarge)
                Text(
                    pack.title,
                    Modifier.weight(1f),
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
            Text(
                "$emojiPreview  ·  ${templates.size} hábitos",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                maxLines = 1,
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
                        newCount < templates.size -> "Ver y añadir ($newCount nuevos)"
                        else -> "Ver pack (${templates.size})"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun PackPreviewDialog(
    pack: RoutinePack,
    templates: List<SmartTemplate>,
    isAlreadyAdded: (SmartTemplate) -> Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<SmartTemplate>) -> Unit,
) {
    var checkedIds by remember(pack) {
        mutableStateOf(templates.filter { !isAlreadyAdded(it) }.map { it.id }.toSet())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pack.emoji, style = MaterialTheme.typography.headlineSmall)
                Column {
                    Text(pack.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(pack.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Desmarca los hábitos que no necesites:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                templates.forEach { tpl ->
                    val already = isAlreadyAdded(tpl)
                    val checked = tpl.id in checkedIds
                    Surface(
                        onClick = {
                            if (!already) {
                                checkedIds = if (checked) checkedIds - tpl.id else checkedIds + tpl.id
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = checked || already,
                                enabled = !already,
                                onCheckedChange = {
                                    checkedIds = if (it) checkedIds + tpl.id else checkedIds - tpl.id
                                },
                            )
                            Text(tpl.emoji, style = MaterialTheme.typography.titleMedium)
                            Column(Modifier.weight(1f)) {
                                Text(tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    if (already) "Ya lo tienes en tu lista"
                                    else tpl.badges().take(2).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val chosen = templates.filter { it.id in checkedIds }
            Button(
                onClick = { onConfirm(chosen) },
                enabled = chosen.isNotEmpty(),
            ) {
                Text("Añadir ${chosen.size} ${if (chosen.size == 1) "hábito" else "hábitos"}")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateDetailPreviewDialog(
    template: SmartTemplate,
    alreadyAdded: Boolean,
    onDismiss: () -> Unit,
    onCustomize: () -> Unit,
    onQuickCreate: (() -> Unit)?,
) {
    val attr = remember(template) { template.resolvedAttribute() }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(44.dp)
                        .background(Color(template.color).copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(template.emoji, style = MaterialTheme.typography.headlineSmall) }
                Column(Modifier.weight(1f)) {
                    Text(template.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${template.category.emoji} ${template.category.label} · ${attr.emoji} ${attr.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar detalle", modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(template.summary, style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    template.badges().forEach { badge ->
                        Surface(shape = RoundedCornerShape(8.dp), color = colors.surfaceContainerHigh) {
                            Text(badge, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (template.cue.isNotBlank()) {
                    Text(
                        "🔔 Ancla sugerida: ${template.cue}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (template.projectTarget > 0) {
                    Text(
                        "🎯 Proyecto inicial: ${template.projectName.ifBlank { "Meta acumulada" }} (${formatScaled(template.projectTarget, template.scale)} ${template.unit})".trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (template.subtasks.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceContainer) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("☑️ Pasos incluidos:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            template.subtasks.forEach { step ->
                                Text("• $step", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (template.workoutPlans.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceContainer) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("🏋️ Rutinas preconfiguradas:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            template.workoutPlans.forEach { plan ->
                                Text(plan.name, style = MaterialTheme.typography.labelMedium, color = colors.primary, fontWeight = FontWeight.SemiBold)
                                plan.exercises.forEach { ex ->
                                    val w = if (ex.weightTenths > 0) " · ${formatScaled(ex.weightTenths, 10)} kg" else ""
                                    val repStr = if (ex.isTimed) "${ex.reps}s" else "${ex.reps}"
                                    Text("  • ${ex.name} (${ex.sets}×$repStr$w)", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!alreadyAdded && onQuickCreate != null) {
                Button(onClick = onQuickCreate) { Text("+ Crear ya") }
            } else {
                Button(onClick = onCustomize) { Text("Personalizar") }
            }
        },
        dismissButton = {
            if (!alreadyAdded && onQuickCreate != null) {
                TextButton(onClick = onCustomize) { Text("Personalizar") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartTemplateCard(
    template: SmartTemplate,
    alreadyAdded: Boolean = false,
    multiSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    onPreview: () -> Unit,
    onCustomize: () -> Unit,
    onQuickCreate: (() -> Unit)?,
) {
    val accent = Color(template.color)
    val colors = MaterialTheme.colorScheme
    val attr = remember(template) { template.resolvedAttribute() }
    Card(
        onClick = onPreview,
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
