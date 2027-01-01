package com.diaadia.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.LifeLogItemStat
import com.diaadia.app.logic.computeLifeLogStats
import com.diaadia.app.logic.formatDaysAgoEs
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class LifeLogTab { PEOPLE, ACTIVITIES }

private val detailDateFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale("es"))

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun LifeLogStatsCard(
    journalEntries: List<JournalEntry>,
    habitStats: Collection<HabitStats>,
    today: Long,
    periodDays: Int,
    onOpenJournal: () -> Unit,
) {
    val summary = remember(journalEntries, today, periodDays) {
        computeLifeLogStats(journalEntries, today, periodDays)
    }
    var activeTab by remember { mutableStateOf(LifeLogTab.PEOPLE) }
    var showAll by remember(activeTab, periodDays) { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<Pair<Boolean, LifeLogItemStat>?>(null) }

    LaunchedEffect(summary.people.isEmpty(), summary.activities.isEmpty()) {
        if (summary.people.isEmpty() && summary.activities.isNotEmpty()) {
            activeTab = LifeLogTab.ACTIVITIES
        }
    }

    val startDay = today - periodDays.toLong() + 1L
    val compensationsInPeriod = remember(habitStats, startDay, today) {
        habitStats.mapNotNull { st ->
            val items = st.compensatedDays.filterKeys { it in startDay..today }.values
            if (items.isEmpty()) null
            else Triple(
                st.progress.habit.emoji,
                st.progress.habit.name,
                items.groupingBy { it }.eachCount().entries.sortedByDescending { it.value },
            )
        }
    }

    val palette = MaterialTheme.colorScheme
    val summarySubtitle = remember(summary, periodDays) {
        val parts = buildList {
            if (summary.people.isNotEmpty()) {
                val p = summary.people.size
                add(if (p == 1) "1 persona" else "$p personas")
            }
            if (summary.activities.isNotEmpty()) {
                val a = summary.activities.size
                add(if (a == 1) "1 actividad" else "$a actividades")
            }
            add("Últimos $periodDays días")
        }
        parts.joinToString(" · ")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Personas y actividades",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    summarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceVariant,
                )
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == LifeLogTab.PEOPLE,
                    onClick = { activeTab = LifeLogTab.PEOPLE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            "Personas (${summary.people.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
                SegmentedButton(
                    selected = activeTab == LifeLogTab.ACTIVITIES,
                    onClick = { activeTab = LifeLogTab.ACTIVITIES },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            "Actividades (${summary.activities.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }

            val reduceMotion = rememberReduceMotion()
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeThroughTransform(reduceMotion) },
                label = "LifeLogTabContent",
            ) { tab ->
                val items = if (tab == LifeLogTab.PEOPLE) summary.people else summary.activities
                if (items.isEmpty()) {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surface,
                    ) {
                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                if (tab == LifeLogTab.PEOPLE) {
                                    "Sin personas registradas en estos $periodDays días."
                                } else {
                                    "Sin actividades sueltas en estos $periodDays días."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                if (tab == LifeLogTab.PEOPLE) {
                                    "Añade a alguien en el Diario para ver con qué frecuencia os veis y cómo te sentiste."
                                } else {
                                    "Registra planes sueltos en el Diario o al compensar un hábito."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = onOpenJournal,
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) {
                                Text("Ir al Diario")
                            }
                        }
                    }
                } else {
                    val maxCount = items.maxOf { it.count }.coerceAtLeast(1)
                    val visible = if (showAll) items else items.take(6)
                    val isPeopleTab = tab == LifeLogTab.PEOPLE
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visible.forEach { stat ->
                            LifeLogStatRow(
                                stat = stat,
                                maxCount = maxCount,
                                isPerson = isPeopleTab,
                                reduceMotion = reduceMotion,
                                onClick = { selectedItem = isPeopleTab to stat },
                            )
                        }
                        if (items.size > 6) {
                            TextButton(
                                onClick = { showAll = !showAll },
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text(if (showAll) "Mostrar menos" else "Ver todas (${items.size})")
                            }
                        }
                    }
                }
            }

            if (compensationsInPeriod.isNotEmpty()) {
                HorizontalDivider(color = palette.outlineVariant.copy(alpha = 0.5f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = palette.tertiary,
                        )
                        Text(
                            "Hábitos compensados ($periodDays d)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.tertiary,
                        )
                    }
                    compensationsInPeriod.forEach { (emoji, habitName, byActivity) ->
                        val breakdown = byActivity.joinToString(", ") { (act, cnt) ->
                            if (cnt > 1) "$act (×$cnt)" else act
                        }
                        Text(
                            "$emoji $habitName → $breakdown",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    selectedItem?.let { (isPerson, stat) ->
        LifeLogItemDetailDialog(
            isPerson = isPerson,
            stat = stat,
            onOpenJournal = {
                selectedItem = null
                onOpenJournal()
            },
            onDismiss = { selectedItem = null },
        )
    }
}

@Composable
private fun LifeLogStatRow(
    stat: LifeLogItemStat,
    maxCount: Int,
    isPerson: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val barColor = if (isPerson) palette.primary else palette.tertiary
    val badgeBg = if (isPerson) palette.primaryContainer else palette.tertiaryContainer
    val badgeFg = if (isPerson) palette.onPrimaryContainer else palette.onTertiaryContainer
    val targetRatio = (stat.count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f)
    val ratio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = if (reduceMotion) tween(0) else tween(220, easing = EmphasizedDecelerateEasing),
        label = "LifeBar",
    )
    val moodTag = stat.averageMood?.let { avg ->
        val emoji = when {
            avg >= 4.4 -> "😄"
            avg >= 3.6 -> "🙂"
            avg >= 2.6 -> "😐"
            avg >= 1.8 -> "🙁"
            else -> "😢"
        }
        "$emoji ${String.format(Locale("es"), "%.1f", avg)}"
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.size(34.dp).background(badgeBg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isPerson) Icons.Rounded.Person else Icons.Rounded.Star,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = badgeFg,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stat.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        formatDaysAgoEs(stat.daysAgo),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                    )
                }
                if (moodTag != null) {
                    Text(
                        moodTag,
                        Modifier
                            .background(palette.surfaceContainerHigh, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Text(
                    if (stat.count == 1) "1 vez" else "${stat.count} veces",
                    Modifier
                        .background(barColor.copy(alpha = 0.14f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = barColor,
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.onSurfaceVariant,
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(barColor.copy(alpha = 0.14f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(ratio)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(barColor),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LifeLogItemDetailDialog(
    isPerson: Boolean,
    stat: LifeLogItemStat,
    onOpenJournal: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val badgeBg = if (isPerson) palette.primaryContainer else palette.tertiaryContainer
    val badgeFg = if (isPerson) palette.onPrimaryContainer else palette.onTertiaryContainer

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.size(34.dp).background(badgeBg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isPerson) Icons.Rounded.Person else Icons.Rounded.Star,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = badgeFg,
                    )
                }
                Text(
                    stat.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val visits = if (stat.count == 1) "1 vez" else "${stat.count} veces"
                val avgStr = stat.averageMood?.let {
                    " · Ánimo medio ${String.format(Locale("es"), "%.1f", it)}/5"
                }.orEmpty()
                Text(
                    "$visits · Última vez: ${formatDaysAgoEs(stat.daysAgo)}$avgStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                stat.records.forEach { rec ->
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surfaceContainer,
                    ) {
                        Column(
                            Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    LocalDate.ofEpochDay(rec.day).format(detailDateFmt)
                                        .replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                rec.mood?.let { m ->
                                    val (emoji, label) = moods.getValue(m)
                                    Text(
                                        "$emoji $label",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onSurfaceVariant,
                                    )
                                }
                            }
                            if (rec.note.isNotBlank()) {
                                Text(
                                    rec.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (rec.otherPeople.isNotEmpty() || rec.otherActivities.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    rec.otherPeople.forEach { p ->
                                        LifeBadgePill(
                                            text = p,
                                            icon = Icons.Rounded.Person,
                                            container = palette.primaryContainer.copy(alpha = 0.8f),
                                            content = palette.onPrimaryContainer,
                                        )
                                    }
                                    rec.otherActivities.forEach { a ->
                                        LifeBadgePill(
                                            text = a,
                                            icon = Icons.Rounded.Star,
                                            container = palette.tertiaryContainer.copy(alpha = 0.8f),
                                            content = palette.onTertiaryContainer,
                                        )
                                    }
                                }
                            } else if (rec.note.isBlank() && rec.mood == null) {
                                Text(
                                    "Sin nota este día",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cerrar") } },
        dismissButton = { TextButton(onOpenJournal) { Text("Abrir diario") } },
    )
}
