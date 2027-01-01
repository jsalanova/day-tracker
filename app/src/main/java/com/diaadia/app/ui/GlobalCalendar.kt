package com.diaadia.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Vacation
import com.diaadia.app.logic.GlobalDay
import com.diaadia.app.logic.GlobalDayHabit
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.formatMinuteOfDay
import com.diaadia.app.logic.globalDay
import com.diaadia.app.logic.globalMonthSummary
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val globalMonthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es"))
private val globalDayFormat = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale("es"))

@Composable
internal fun GlobalCalendar(
    vm: HabitViewModel,
    today: Long,
    stats: Collection<HabitStats>,
    vacations: List<Vacation>,
    onOpenHabit: (Long) -> Unit,
    onOpenJournal: () -> Unit,
) {
    val currentMonth = YearMonth.from(LocalDate.ofEpochDay(today))
    var month by remember(currentMonth) { mutableStateOf(currentMonth) }
    var selectedDay by remember(today) { mutableLongStateOf(today) }
    val privacy = LocalPrivacy.current
    val firstDay = month.atDay(1).toEpochDay()
    val lastDay = month.atEndOfMonth().toEpochDay()
    val visibleEnd = minOf(lastDay, today)
    val moodRecords by remember(vm, firstDay, lastDay) { vm.monthMoods(firstDay, lastDay) }.collectAsState(initial = emptyList())
    val moodMap = remember(moodRecords, privacy.locked) {
        if (privacy.locked) emptyMap() else moodRecords.associate { it.day to it.mood }
    }
    val days = remember(firstDay, visibleEnd, stats, moodMap, vacations) {
        if (visibleEnd < firstDay) emptyList()
        else (firstDay..visibleEnd).map { globalDay(it, stats, moodMap, vacations) }
    }
    val dayByEpoch = remember(days) { days.associateBy { it.day } }
    val summary = remember(days) { globalMonthSummary(days) }
    LaunchedEffect(month, today) {
        if (selectedDay !in firstDay..visibleEnd && visibleEnd >= firstDay) {
            selectedDay = if (month == currentMonth) today else visibleEnd
        }
    }

    val colors = MaterialTheme.colorScheme
    val startOffset = month.atDay(1).dayOfWeek.value - 1
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ month = month.minusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior")
                    }
                    Text(
                        month.format(globalMonthFormat).replaceFirstChar { it.uppercase() },
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton({ month = month.plusMonths(1) }, enabled = month < currentMonth) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente")
                    }
                }
                Row {
                    "LMXJVSD".forEach {
                        Text(
                            it.toString(),
                            Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                repeat((startOffset + month.lengthOfMonth() + 6) / 7) { week ->
                    Row {
                        repeat(7) { column ->
                            val number = week * 7 + column - startOffset + 1
                            if (number !in 1..month.lengthOfMonth()) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val date = month.atDay(number)
                                val epoch = date.toEpochDay()
                                val future = epoch > today
                                val info = dayByEpoch[epoch]
                                val selected = epoch == selectedDay
                                val allMet = info != null && info.activeCount > 0 && info.metCount == info.activeCount
                                val fill = when {
                                    future || info == null -> Color.Transparent
                                    info.paused -> colors.surfaceVariant.copy(alpha = 0.6f)
                                    allMet -> colors.primary
                                    info.metCount > 0 -> colors.primary.copy(alpha = 0.24f)
                                    info.loggedCount > 0 -> colors.secondary.copy(alpha = 0.14f)
                                    else -> Color.Transparent
                                }
                                val ink = when {
                                    future -> colors.onSurface.copy(alpha = 0.3f)
                                    allMet && info?.paused == false -> colors.onPrimary
                                    else -> colors.onSurface
                                }
                                val borderMod = when {
                                    selected -> Modifier.border(2.dp, colors.primary, RoundedCornerShape(12.dp))
                                    epoch == today -> Modifier.border(1.dp, colors.outline, RoundedCornerShape(12.dp))
                                    else -> Modifier
                                }
                                val metColors = info?.habits.orEmpty().filter { !it.paused && it.met }.take(4)
                                Column(
                                    Modifier.weight(1f).height(56.dp).then(borderMod)
                                        .clickable(enabled = !future) { selectedDay = epoch }
                                        .semantics {
                                            val moodText = info?.mood?.let { moods[it]?.second }?.let { " · ánimo $it" }.orEmpty()
                                            val habitsText = info?.let { "${it.metCount} de ${it.activeCount} hábitos" } ?: "futuro"
                                            contentDescription = "${date.format(globalDayFormat)}: $habitsText$moodText"
                                        }
                                        .padding(vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                        Box(
                                            Modifier.size(30.dp).background(fill, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                "$number",
                                                color = ink,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        if (info?.paused == true) {
                                            Text("⏸", Modifier.align(Alignment.TopEnd), fontSize = 9.sp, maxLines = 1)
                                        } else info?.mood?.let { m ->
                                            moods[m]?.first?.let { emoji ->
                                                Text(emoji, Modifier.align(Alignment.TopEnd), fontSize = 10.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                    Row(
                                        Modifier.height(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        metColors.forEach { item ->
                                            Box(Modifier.size(5.dp).background(Color(item.habit.color), CircleShape))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val avg = summary.averageMood?.let { String.format(Locale("es"), "%.1f/5", it) }
                    val pieces = buildList {
                        add(if (summary.loggedDays == 1) "1 día activo" else "${summary.loggedDays} días activos")
                        add(if (summary.perfectDays == 1) "1 completo" else "${summary.perfectDays} completos")
                        if (!privacy.locked && avg != null) add("Ánimo $avg")
                    }
                    Text(
                        pieces.joinToString(" · "),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    if (month != currentMonth) {
                        TextButton({ month = currentMonth; selectedDay = today }) { Text("Hoy") }
                    }
                }
                if (privacy.locked) {
                    TextButton({ privacy.request() }) {
                        Text("Desbloquear diario para ver el ánimo en el calendario")
                    }
                }
            }
        }

        dayByEpoch[selectedDay]?.let { day ->
            GlobalDayDetail(day, privacy.locked, onOpenHabit, onOpenJournal)
        }

        MonthlyPdfCard(month, today, stats, moodMap, vacations)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyPdfCard(
    month: YearMonth,
    today: Long,
    stats: Collection<HabitStats>,
    moodMap: Map<Long, com.diaadia.app.data.Mood>,
    vacations: List<Vacation>,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val report = remember(month, today, stats, moodMap, vacations) {
        com.diaadia.app.logic.buildMonthlyReport(month, today, stats, moodMap, vacations)
    }
    val saveLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        com.diaadia.app.logic.PdfReportExporter.write(report, out)
                    } ?: error("No se pudo abrir el archivo")
                }.isSuccess
            }
            busy = false
            android.widget.Toast.makeText(
                context,
                if (ok) "Informe PDF guardado" else "No se pudo guardar el informe PDF",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Informe mensual en PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Resumen de ${month.format(globalMonthFormat)} con nombres de hábitos y cumplimiento" +
                    (if (report.rows.any { it.spending != null }) ", importes" else "") +
                    (if (report.moodCounts.isNotEmpty()) " y estado de ánimo" else "") + ".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        busy = true
                        scope.launch {
                            val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                runCatching {
                                    com.diaadia.app.logic.PdfReportExporter.createShareableUri(context, report)
                                }.getOrNull()
                            }
                            busy = false
                            if (uri != null) {
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "Informe mensual · ${month.format(globalMonthFormat)}")
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(android.content.Intent.createChooser(intent, "Compartir informe PDF"))
                            } else {
                                android.widget.Toast.makeText(context, "No se pudo crear el PDF", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = !busy,
                ) { Text("Compartir PDF") }
                OutlinedButton(
                    onClick = { saveLauncher.launch(com.diaadia.app.logic.PdfReportExporter.fileName(report)) },
                    enabled = !busy,
                ) { Text("Guardar PDF") }
            }
        }
    }
}

@Composable
private fun GlobalDayDetail(
    day: GlobalDay,
    moodLocked: Boolean,
    onOpenHabit: (Long) -> Unit,
    onOpenJournal: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title = LocalDate.ofEpochDay(day.day).format(globalDayFormat).replaceFirstChar { it.uppercase() }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (day.paused) {
                    Text("Vacaciones", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                } else if (day.activeCount > 0) {
                    Text(
                        "${day.metCount}/${day.activeCount}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (!moodLocked) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val moodInfo = day.mood?.let { moods[it] }
                    Text(
                        if (moodInfo != null) "Ánimo: ${moodInfo.first} ${moodInfo.second}" else "Ánimo: sin registrar",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onOpenJournal) { Text("Diario") }
                }
            }
            if (day.habits.isEmpty()) {
                Text("No había hábitos activos en esta fecha.", style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant)
            } else {
                HorizontalDivider()
                day.habits.forEach { item ->
                    GlobalHabitRow(item, day.day) { onOpenHabit(item.habit.id) }
                }
            }
        }
    }
}

@Composable
private fun GlobalHabitRow(item: GlobalDayHabit, day: Long, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val habit = item.habit
    val target = habit.targetOn(day)
    val status = when {
        item.paused -> "Descanso"
        item.compensatedWith.isNotBlank() -> "Compensado · ${item.compensatedWith}"
        item.count == null -> "Sin registro"
        habit.goalType == GoalType.WEEKLY -> quantity(item.count, habit.unit)
        habit.goalType == GoalType.MAXIMUM && item.count == 0 -> "0 confirmado"
        else -> "${item.count}/$target" + if (habit.unit.isBlank()) "" else " ${habit.unit}"
    }
    val statusColor = when {
        item.paused -> colors.onSurfaceVariant
        item.exceeded -> colors.error
        item.met -> colors.primary
        else -> colors.onSurfaceVariant
    }
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(Color(habit.color), CircleShape))
            Text(
                "${habit.emoji} ${habit.name}",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(status, style = MaterialTheme.typography.labelLarge, color = statusColor, maxLines = 1, softWrap = false)
        }
        if (item.eventTimes.isNotEmpty()) {
            Text(
                "⏱ " + item.eventTimes.joinToString(" · ", transform = ::formatMinuteOfDay),
                Modifier.padding(start = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.primary,
            )
        }
        if (item.tags.isNotEmpty()) {
            Text(
                item.tags.joinToString(" · "),
                Modifier.padding(start = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
