package com.diaadia.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.logic.AttributeSheet
import com.diaadia.app.logic.AvatarCatalog
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarEquipmentItem
import com.diaadia.app.logic.AvatarProgressionEvaluator
import com.diaadia.app.logic.CharacterSheet
import com.diaadia.app.logic.RPG_ALIGNMENTS
import com.diaadia.app.logic.RPG_AVATARS
import com.diaadia.app.logic.RpgProfile
import com.diaadia.app.logic.RpgQuest
import com.diaadia.app.logic.buildCharacterSheet
import com.diaadia.app.logic.computeBadges
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.observeRpgProfile
import com.diaadia.app.logic.rpgProfile
import com.diaadia.app.logic.saveRpgProfile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CharacterSheetScreen(
    vm: HabitViewModel,
    today: Long,
    onBack: () -> Unit,
    onCreateHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
) {
    val context = LocalContext.current
    val habits by vm.habits.collectAsState()
    val archivedHabits by vm.archivedHabits.collectAsState()
    val entries by vm.entries.collectAsState()
    val vacations by vm.vacations.collectAsState()
    val journal by vm.journal.collectAsState(initial = emptyList())
    val pauses by vm.pauses.collectAsState(initial = emptyList())
    val capsules by vm.capsules.collectAsState()
    val profile by remember { context.observeRpgProfile() }.collectAsState(remember { context.rpgProfile() })

    var editingProfile by remember { mutableStateOf(false) }

    val sheet = remember(habits, archivedHabits, entries, vacations, journal, pauses, capsules, today) {
        val grouped = entries.groupBy { it.habitId }
        val activeStats = habits.map { h -> computeStats(h, grouped[h.id].orEmpty(), today, vacations) }
        val archivedStats = archivedHabits.map { h -> computeStats(h, grouped[h.id].orEmpty(), today, vacations) }
        val badges = computeBadges(activeStats + archivedStats, journal.size, pauses.size)
        buildCharacterSheet(
            activeStats = activeStats,
            archivedStats = archivedStats,
            journal = journal,
            pauses = pauses,
            capsules = capsules,
            unlockedBadgesCount = badges.count { it.unlocked },
            today = today,
        )
    }

    if (editingProfile) {
        EditHeroProfileDialog(
            current = profile,
            onDismiss = { editingProfile = false },
            onSave = { next ->
                context.saveRpgProfile(next)
                editingProfile = false
            },
        )
    }

    CharacterSheetContent(
        profile = profile,
        sheet = sheet,
        onBack = onBack,
        onEditProfile = { editingProfile = true },
        onSaveAvatarConfig = { nextConfig ->
            val sanitized = AvatarProgressionEvaluator.sanitize(nextConfig, sheet)
            context.saveRpgProfile(profile.withAvatarConfig(sanitized))
        },
        onMarkUnlocksSeen = { unlockedIds ->
            val mergedSeen = profile.seenUnlockIds + unlockedIds
            if (mergedSeen != profile.seenUnlockIds) {
                context.saveRpgProfile(profile.withSeenUnlockIds(mergedSeen))
            }
        },
        onCreateHabit = onCreateHabit,
        onOpenHabit = onOpenHabit,
    )
}

internal data class AvatarViewerSlotParams(
    val config: AvatarConfig,
    val fallbackAvatar: String,
    val heroLevel: Int,
    val stickyFallback: AvatarViewerState.Fallback?,
    val onFallback: (AvatarViewerState.Fallback) -> Unit,
    val onEditFallback: () -> Unit,
    val modifier: Modifier = Modifier,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CharacterSheetContent(
    profile: RpgProfile,
    sheet: CharacterSheet,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onCreateHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onSaveAvatarConfig: (AvatarConfig) -> Unit = {},
    onMarkUnlocksSeen: (Set<String>) -> Unit = {},
    avatarViewerSlot: (@Composable (AvatarViewerSlotParams) -> Unit)? = null,
) {
    var selectedAttr by remember { mutableStateOf<RpgAttribute?>(null) }
    var stickyFallback by remember { mutableStateOf<AvatarViewerState.Fallback?>(null) }
    val unlockedItemIds = remember(sheet) { AvatarProgressionEvaluator.unlockedItemIds(sheet) }
    val newUnlockIds = remember(sheet, profile.seenUnlockIds) {
        AvatarProgressionEvaluator.newUnlockIds(sheet, profile.seenUnlockIds)
    }
    val savedAvatarConfig = remember(profile.avatarConfig, sheet) {
        AvatarProgressionEvaluator.sanitize(profile.avatarConfig, sheet)
    }
    var wardrobeOpen by remember { mutableStateOf(false) }
    var draftAvatarConfig by remember { mutableStateOf(savedAvatarConfig) }
    var previewEquipmentItem by remember { mutableStateOf<AvatarEquipmentItem?>(null) }
    var sessionNewUnlockIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val activeAvatarConfig = if (wardrobeOpen) {
        AvatarProgressionEvaluator.applyPreviewOverride(draftAvatarConfig, previewEquipmentItem)
    } else {
        savedAvatarConfig
    }
    val currentSlot by rememberUpdatedState(avatarViewerSlot)

    // Preserve the exact same Avatar3DViewer & WebView instance across Wardrobe open/close transitions
    val sharedAvatarViewer = remember {
        movableContentOf<AvatarViewerSlotParams> { params ->
            val slot = currentSlot
            if (slot != null) {
                slot(params)
            } else {
                Avatar3DViewer(
                    config = params.config,
                    fallbackAvatar = params.fallbackAvatar,
                    heroLevel = params.heroLevel,
                    overrideState = params.stickyFallback,
                    onEditFallback = params.onEditFallback,
                    onFallback = params.onFallback,
                    modifier = params.modifier,
                )
            }
        }
    }

    val viewerParams = AvatarViewerSlotParams(
        config = activeAvatarConfig,
        fallbackAvatar = profile.avatar,
        heroLevel = sheet.level,
        stickyFallback = stickyFallback,
        onFallback = { fallback ->
            if (stickyFallback == null) {
                stickyFallback = fallback
            }
        },
        onEditFallback = onEditProfile,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hoja de personaje", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = onEditProfile) {
                        Icon(Icons.Default.Edit, contentDescription = "Personalizar personaje")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (wardrobeOpen) {
                // Pinned compact 3D viewer above independently scrollable Wardrobe so live preview + controls fit comfortably
                Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                    HeroHeaderCard(
                        profile = profile,
                        avatarConfig = activeAvatarConfig,
                        sheet = sheet,
                        wardrobeOpen = true,
                        newUnlocksCount = 0,
                        onOpenWardrobe = {},
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        avatarViewer = { sharedAvatarViewer(viewerParams.copy(modifier = Modifier.height(192.dp))) },
                    )
                    AvatarWardrobeControls(
                        draft = draftAvatarConfig,
                        unlockedItemIds = unlockedItemIds,
                        newUnlockIds = sessionNewUnlockIds,
                        previewItem = previewEquipmentItem,
                        onDraftChange = { draftAvatarConfig = it },
                        onPreviewItemChange = { previewEquipmentItem = it },
                        onCancel = {
                            previewEquipmentItem = null
                            wardrobeOpen = false
                        },
                        onSave = {
                            val sanitized = AvatarProgressionEvaluator.sanitize(draftAvatarConfig, sheet)
                            previewEquipmentItem = null
                            onSaveAvatarConfig(sanitized)
                            wardrobeOpen = false
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            } else {
                LazyColumn(
                    Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Hero Identity, 3D Avatar Viewer & XP Card
                    item {
                        HeroHeaderCard(
                            profile = profile,
                            avatarConfig = activeAvatarConfig,
                            sheet = sheet,
                            wardrobeOpen = false,
                            newUnlocksCount = newUnlockIds.size,
                            onOpenWardrobe = {
                                draftAvatarConfig = savedAvatarConfig
                                previewEquipmentItem = null
                                sessionNewUnlockIds = newUnlockIds
                                if (newUnlockIds.isNotEmpty()) {
                                    onMarkUnlocksSeen(unlockedItemIds)
                                }
                                wardrobeOpen = true
                            },
                            avatarViewer = { sharedAvatarViewer(viewerParams) },
                        )
                    }

                    // 2. Hexagonal Radar Chart
                    item {
                        AttributeRadarCard(sheet = sheet)
                    }

                    // 3. Classic D&D 6 Ability Score Cards (2x3)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "🎲 Atributos D&D",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Toca uno para ver hábitos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            sheet.orderedAttributes.chunked(2).forEach { pair ->
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { attrSheet ->
                                        AbilityScoreCard(
                                            data = attrSheet,
                                            selected = selectedAttr == attrSheet.attribute,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            onClick = {
                                                selectedAttr = if (selectedAttr == attrSheet.attribute) null else attrSheet.attribute
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3b. Selected Attribute Drill-down
                    val activeDetail = selectedAttr?.let { sheet.attributes[it] }
                    if (activeDetail != null) {
                        item {
                            AttributeDetailCard(
                                data = activeDetail,
                                onOpenHabit = onOpenHabit,
                                onCreateHabit = onCreateHabit,
                            )
                        }
                    }

                    // 4. Quests & Challenges
                    item {
                        QuestsCard(quests = sheet.quests, onCreateHabit = onCreateHabit)
                    }

                    // 5. Transparent XP Breakdown
                    item {
                        XpBreakdownCard(sheet = sheet)
                    }

                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun HeroHeaderCard(
    profile: RpgProfile,
    avatarConfig: AvatarConfig,
    sheet: CharacterSheet,
    wardrobeOpen: Boolean,
    newUnlocksCount: Int,
    onOpenWardrobe: () -> Unit,
    modifier: Modifier = Modifier,
    avatarViewer: @Composable () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer

    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(container.copy(alpha = 0.55f), Color.Transparent),
                    ),
                )
                .padding(if (wardrobeOpen) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (wardrobeOpen) 6.dp else 12.dp),
        ) {
            avatarViewer()

            if (wardrobeOpen) {
                Text(
                    "${profile.name} · ${avatarConfig.race.label}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            profile.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${sheet.rpgClass.emoji} ${sheet.rpgClass.title}",
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${avatarConfig.race.label} · ${profile.alignment}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (newUnlocksCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                val badgeText = if (newUnlocksCount == 1) "✨ 1 nuevo equipo" else "✨ $newUnlocksCount nuevos equipos"
                                Text(
                                    badgeText,
                                    Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = onOpenWardrobe,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text("Personalizar aspecto", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (!wardrobeOpen) {
                Text(
                    sheet.rpgClass.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // XP Bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "✨ ${sheet.totalXp} XP",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Faltan ${sheet.xpToNextLevel} XP para Nvl ${sheet.level + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { sheet.levelProgress },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                        color = primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }

                // Classic D&D stat pills
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroStatPill(
                        label = "Competencia",
                        value = "+${sheet.proficiencyBonus}",
                        modifier = Modifier.weight(1f),
                    )
                    val bestAttr = sheet.orderedAttributes.maxByOrNull { it.xp }
                    HeroStatPill(
                        label = "Atributo fuerte",
                        value = bestAttr?.let { "${it.attribute.emoji} ${it.attribute.shortLabel}" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    val completedQuests = sheet.quests.count { it.completed }
                    HeroStatPill(
                        label = "Misiones",
                        value = "$completedQuests/${sheet.quests.size}",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AttributeRadarCard(sheet: CharacterSheet) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val attrs = sheet.orderedAttributes
    val maxScore = maxOf(14, attrs.maxOfOrNull { it.score } ?: 14)

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Perfil de habilidades",
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Box(Modifier.fillMaxWidth().height(215.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(164.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = size.minDimension / 2f * 0.88f

                    fun vertex(index: Int, radius: Float): Offset {
                        val angle = -PI / 2.0 + index * (2.0 * PI / 6.0)
                        return Offset(
                            x = cx + (cos(angle) * radius).toFloat(),
                            y = cy + (sin(angle) * radius).toFloat(),
                        )
                    }

                    // 3 concentric hex rings
                    for (ring in 1..3) {
                        val r = maxR * (ring / 3f)
                        val ringPath = Path().apply {
                            for (i in 0 until 6) {
                                val pt = vertex(i, r)
                                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                            }
                            close()
                        }
                        drawPath(ringPath, color = outline.copy(alpha = 0.55f), style = Stroke(width = 1.2.dp.toPx()))
                    }

                    // 6 axis spokes
                    for (i in 0 until 6) {
                        drawLine(outline.copy(alpha = 0.45f), Offset(cx, cy), vertex(i, maxR), strokeWidth = 1.dp.toPx())
                    }

                    // Character polygon (generous minimum radius so starter Level 10 looks balanced & legible!)
                    val span = (maxScore - 9).coerceAtLeast(5).toFloat()
                    val polyPoints = attrs.mapIndexed { i, a ->
                        val norm = ((a.score - 10) / span).coerceIn(0f, 1f)
                        val frac = 0.34f + norm * 0.66f
                        vertex(i, maxR * frac)
                    }
                    val fillPath = Path().apply {
                        polyPoints.forEachIndexed { idx, pt ->
                            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(fillPath, color = primary.copy(alpha = 0.25f))
                    drawPath(fillPath, color = primary, style = Stroke(width = 2.4.dp.toPx()))

                    polyPoints.forEachIndexed { idx, pt ->
                        val c = Color(attrs[idx].attribute.color)
                        drawCircle(c, radius = 4.5.dp.toPx(), center = pt)
                    }
                }

                // 6 Vertex Labels positioned around the hex
                val labelPos = listOf(
                    Alignment.TopCenter,
                    Alignment.TopEnd,
                    Alignment.BottomEnd,
                    Alignment.BottomCenter,
                    Alignment.BottomStart,
                    Alignment.TopStart,
                )
                attrs.forEachIndexed { idx, a ->
                    val padMod = when (idx) {
                        0 -> Modifier.align(labelPos[idx])
                        3 -> Modifier.align(labelPos[idx])
                        1, 5 -> Modifier.align(labelPos[idx]).padding(top = 34.dp, start = 4.dp, end = 4.dp)
                        else -> Modifier.align(labelPos[idx]).padding(bottom = 34.dp, start = 4.dp, end = 4.dp)
                    }
                    Surface(
                        modifier = padMod,
                        shape = RoundedCornerShape(10.dp),
                        color = Color(a.attribute.color).copy(alpha = 0.14f),
                    ) {
                        Text(
                            "${a.attribute.emoji} ${a.attribute.shortLabel} ${a.score}",
                            Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AbilityScoreCard(
    data: AttributeSheet,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = Color(data.attribute.color)
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = if (selected) BorderStroke(1.8.dp, accent) else null,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(data.attribute.emoji, fontSize = 18.sp)
                Column(Modifier.weight(1f)) {
                    Text(
                        data.attribute.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        data.attribute.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.18f),
                ) {
                    Text(
                        data.modifierText,
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                    )
                }
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${data.score}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${data.xp} XP",
                    Modifier.padding(bottom = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (data.habitCount == 1) "1 hábito" else "${data.habitCount} hábitos",
                    Modifier.padding(bottom = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LinearProgressIndicator(
                progress = { data.progressToNext },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
    }
}

@Composable
private fun AttributeDetailCard(
    data: AttributeSheet,
    onOpenHabit: (Long) -> Unit,
    onCreateHabit: () -> Unit,
) {
    val accent = Color(data.attribute.color)
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${data.attribute.emoji} ${data.attribute.label} (${data.score} · ${data.modifierText})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                data.attribute.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (data.contributions.isEmpty()) {
                Text(
                    "Aún no tienes hábitos asignados a ${data.attribute.label}. Crea uno o cambia su atributo al editarlo.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = onCreateHabit) {
                    Text("+ Crear hábito para ${data.attribute.label}")
                }
            } else {
                HorizontalDivider()
                data.contributions.forEach { c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenHabit(c.habit.id) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(c.habit.emoji, fontSize = 16.sp)
                        Column(Modifier.weight(1f)) {
                            Text(c.habit.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${c.completions} metas cumplidas" + if (c.challengeCompleted) " · 🏆 Reto" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "+${c.xp} XP",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestsCard(quests: List<RpgQuest>, onCreateHabit: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⚔️ Misiones y retos", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${quests.count { it.completed }}/${quests.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            quests.forEach { q ->
                val accent = Color(q.attribute.color)
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (q.completed) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(q.emoji, fontSize = 18.sp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    q.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    q.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (q.completed) accent else accent.copy(alpha = 0.18f),
                            ) {
                                Text(
                                    if (q.completed) "✓ +${q.xpReward}" else "+${q.xpReward} XP",
                                    Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (q.completed) Color.White else accent,
                                )
                            }
                        }
                        if (!q.completed && q.target > 1) {
                            LinearProgressIndicator(
                                progress = { q.progress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = accent,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }
                    }
                }
            }
            if (quests.none { it.isChallenge }) {
                Text(
                    "💡 Consejo: activa un «Reto personal» (7, 21 o 30 días) al crear o editar un hábito para ganar +5 XP por cada día de reto al completarlo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onCreateHabit) {
                    Text("+ Crear hábito con reto")
                }
            }
        }
    }
}

@Composable
private fun XpBreakdownCard(sheet: CharacterSheet) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("📜 Origen de tu experiencia", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            XpSourceRow("Hábitos cumplidos y rachas", sheet.habitXp)
            XpSourceRow("Retos personales completados", sheet.challengeXp)
            XpSourceRow("Diario, pausas y cápsulas (Sabiduría)", sheet.journalAndPauseXp)
            XpSourceRow("Insignias desbloqueadas", sheet.badgeXp)
            HorizontalDivider(Modifier.padding(vertical = 2.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("Total acumulado", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${sheet.totalXp} XP",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun XpSourceRow(label: String, xp: Int) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("+$xp XP", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditHeroProfileDialog(
    current: RpgProfile,
    onDismiss: () -> Unit,
    onSave: (RpgProfile) -> Unit,
) {
    var name by remember { mutableStateOf(current.name) }
    var avatar by remember { mutableStateOf(current.avatar) }
    var alignment by remember { mutableStateOf(current.alignment) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personalizar personaje", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 28) name = it },
                    label = { Text("Nombre del personaje") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Emblema / Avatar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RPG_AVATARS.forEach { icon ->
                        val sel = avatar == icon
                        Surface(
                            modifier = Modifier.size(40.dp).clickable { avatar = icon },
                            shape = CircleShape,
                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (sel) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(icon, fontSize = 20.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                Text("Alineamiento", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RPG_ALIGNMENTS.forEach { al ->
                        FilterChip(
                            selected = alignment == al,
                            onClick = { alignment = al },
                            label = { Text(al) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(current.withIdentity(name, avatar, alignment)) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
