package com.diaadia.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.logic.Badge
import com.diaadia.app.logic.BadgeCategory
import com.diaadia.app.logic.computeBadges
import com.diaadia.app.logic.computeStats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BadgesScreen(vm: HabitViewModel, today: Long, onBack: () -> Unit) {
    val habits by vm.habits.collectAsState()
    val archivedHabits by vm.archivedHabits.collectAsState()
    val entries by vm.entries.collectAsState()
    val vacations by vm.vacations.collectAsState()
    val journal by vm.journal.collectAsState(initial = emptyList())
    val pauses by vm.pauses.collectAsState(initial = emptyList())
    val privacy = LocalPrivacy.current

    val badges = remember(habits, archivedHabits, entries, vacations, journal.size, pauses.size, privacy.locked, today) {
        val grouped = entries.groupBy { it.habitId }
        val stats = (habits + archivedHabits).map { computeStats(it, grouped[it.id].orEmpty(), today, vacations) }
        computeBadges(stats, if (privacy.locked) 0 else journal.size, pauses.size)
    }
    var selectedCategory by rememberSaveable { mutableStateOf<BadgeCategory?>(null) }
    var onlyUnlocked by rememberSaveable { mutableStateOf(false) }

    val journalBadgeIds = remember { setOf("journal_3", "journal_14") }
    val unlockedCount = badges.count { it.unlocked && !(privacy.locked && it.id in journalBadgeIds) }
    val visible = badges.filter {
        val unlocked = it.unlocked && !(privacy.locked && it.id in journalBadgeIds)
        (selectedCategory == null || it.category == selectedCategory) && (!onlyUnlocked || unlocked)
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Insignias") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
        )
    }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "$unlockedCount de ${badges.size} desbloqueadas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        LinearProgressIndicator(
                            progress = { if (badges.isEmpty()) 0f else unlockedCount.toFloat() / badges.size },
                            modifier = Modifier.fillMaxWidth(),
                            drawStopIndicator = {},
                        )
                        Text(
                            "Cada insignia celebra un avance real, sin prisas. Las rachas se cuentan por hábito y los límites diarios suman al cerrar el día.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selectedCategory == null && !onlyUnlocked, {
                            selectedCategory = null
                            onlyUnlocked = false
                        }, label = { Text("Todas (${badges.size})") })
                    }
                    item {
                        FilterChip(onlyUnlocked, { onlyUnlocked = !onlyUnlocked }, label = {
                            Text("Conseguidas ($unlockedCount)")
                        })
                    }
                    items(BadgeCategory.entries) { cat ->
                        FilterChip(selectedCategory == cat, {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        }, label = { Text(cat.label) })
                    }
                }
            }
            if (visible.isEmpty()) {
                item {
                    Text(
                        "Aún no hay insignias en este filtro. ¡Sigue a tu ritmo!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(visible, key = { it.id }) { badge ->
                val isLocked = privacy.locked && badge.id in journalBadgeIds
                BadgeCard(badge, locked = isLocked, onUnlock = { privacy.request() })
            }
        }
        }
    }
}

@Composable
private fun BadgeCard(badge: Badge, locked: Boolean = false, onUnlock: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val unlocked = badge.unlocked && !locked
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (unlocked) colors.surfaceContainerHigh else colors.surfaceContainer,
        ),
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(48.dp)
                    .background(if (unlocked) colors.primaryContainer else colors.surfaceVariant, CircleShape)
                    .alpha(if (unlocked) 1f else 0.55f),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (locked) "🔒" else badge.emoji, fontSize = 22.sp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(badge.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            locked -> "Privado"
                            unlocked -> "✓ Conseguida"
                            else -> "${badge.progress.coerceAtMost(badge.goal)}/${badge.goal}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (unlocked) colors.primary else colors.onSurfaceVariant,
                    )
                }
                Text(
                    if (locked) "Desbloquea el diario para ver el progreso de esta insignia." else badge.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (locked) {
                    TextButton(onUnlock, contentPadding = PaddingValues(0.dp)) { Text("Desbloquear") }
                } else if (!unlocked) {
                    LinearProgressIndicator(
                        progress = { badge.fraction },
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}
