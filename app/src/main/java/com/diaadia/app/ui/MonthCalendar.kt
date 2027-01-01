package com.diaadia.app.ui

import com.diaadia.app.data.paused

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.EntryChange
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.MAX_TAG_LENGTH
import com.diaadia.app.data.MAX_TAGS_PER_ENTRY
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.normalizeTag
import com.diaadia.app.data.normalizeTags
import com.diaadia.app.data.parseScaled
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.dayMet
import com.diaadia.app.logic.dayMark
import com.diaadia.app.logic.DayMark
import com.diaadia.app.logic.limitState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es"))
private val dateFormat = DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es"))

@Composable
fun MonthCalendar(
    stats: HabitStats,
    today: Long,
    suggestions: List<String> = emptyList(),
    shieldsAvailable: Int = 0,
    save: (EntryChange) -> Unit,
) {
    val habit = stats.progress.habit
    val current = YearMonth.from(LocalDate.ofEpochDay(today))
    var month by remember(current, habit.id) { mutableStateOf(current) }
    var selection by remember(habit.id) { mutableStateOf<EntryChange?>(null) }
    val colors = MaterialTheme.colorScheme
    val accent = Color(habit.color)
    val start = month.atDay(1)
    val offset = start.dayOfWeek.value - 1
    Surface(shape = RoundedCornerShape(22.dp), color = colors.surfaceContainer) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ month = month.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior")
                }
                Text(
                    month.format(monthFormat).replaceFirstChar { it.uppercase() },
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                )
                IconButton({ month = month.plusMonths(1) }, enabled = month < current) {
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
            repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
                Row {
                    repeat(7) { column ->
                        val number = week * 7 + column - offset + 1
                        if (number !in 1..month.lengthOfMonth()) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val date = month.atDay(number)
                            val day = date.toEpochDay()
                            val count = stats.counts[day]
                            val skipped = day in stats.skippedDays
                            val frozen = day in stats.frozenDays
                            val compensated = stats.compensatedDays[day].orEmpty()
                            val note = stats.notes[day].orEmpty()
                            val subtasks = stats.subtasksDone[day].orEmpty()
                            val dayTimes = stats.eventTimes[day].orEmpty()
                            val done = habit.dayMet(day, count)
                            val reduction = habit.goalType == GoalType.MAXIMUM
                            val fill = when {
                                frozen -> colors.tertiaryContainer
                                compensated.isNotBlank() -> colors.tertiaryContainer
                                skipped -> colors.surfaceVariant
                                reduction && count != null -> habit.limitState(day, count).tint()
                                done -> accent
                                count != null -> accent.copy(alpha = 0.16f)
                                else -> Color.Transparent
                            }
                            val ink = when {
                                day > today -> colors.onSurface.copy(alpha = 0.3f)
                                frozen || compensated.isNotBlank() -> colors.onTertiaryContainer
                                skipped -> colors.onSurfaceVariant
                                reduction && count != null -> Color.White
                                done -> if (accent.luminance() < 0.18f) Color.White else Color.Black
                                else -> colors.onSurface
                            }
                            val outline = if (day == today) Modifier.border(1.5.dp, colors.primary, CircleShape) else Modifier
                            val paused = stats.vacations.paused(day) || habit.isPausedOn(day) || !habit.isScheduledOn(day)
                            val dayTags = stats.tags[day].orEmpty()
                            Box(
                                Modifier.weight(1f).height(44.dp).clickable(enabled = !habit.archived && day <= today && !paused) {
                                    selection = EntryChange(
                                        habit = habit,
                                        day = day,
                                        before = count,
                                        after = count,
                                        beforeTags = dayTags,
                                        afterTags = dayTags,
                                        beforeSkipped = skipped,
                                        afterSkipped = skipped,
                                        beforeFrozen = frozen,
                                        afterFrozen = frozen,
                                        beforeNote = note,
                                        afterNote = note,
                                        beforeSubtasks = subtasks,
                                        afterSubtasks = subtasks,
                                        beforeTimes = dayTimes,
                                        afterTimes = dayTimes,
                                        beforeDurationSeconds = stats.durations[day] ?: 0,
                                        afterDurationSeconds = stats.durations[day] ?: 0,
                                        beforeWorkoutName = stats.workoutNames[day].orEmpty(),
                                        afterWorkoutName = stats.workoutNames[day].orEmpty(),
                                        beforeWorkoutLogs = stats.workoutLogs[day].orEmpty(),
                                        afterWorkoutLogs = stats.workoutLogs[day].orEmpty(),
                                        beforeCompensatedWith = compensated,
                                        afterCompensatedWith = compensated,
                                    )
                                }.semantics {
                                    val ctx = if (dayTags.isEmpty()) "" else " · ${dayTags.joinToString(", ")}"
                                    contentDescription = "${date.format(dateFormat)}: ${
                                        count ?: when {
                                            compensated.isNotBlank() -> "compensado con $compensated"
                                            skipped -> "saltado"
                                            frozen -> "escudo"
                                            else -> "sin registro"
                                        }
                                    }$ctx"
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.size(38.dp).then(outline).padding(3.dp).background(fill, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("$number", color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                if ((dayTags.isNotEmpty() || note.isNotBlank()) && !paused) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 4.dp)
                                            .size(6.dp).background(colors.tertiary, CircleShape)
                                    )
                                }
                                val mark = habit.dayMark(day, count, today)
                                if (paused) {
                                    Text("⏸", Modifier.align(Alignment.BottomEnd), style = MaterialTheme.typography.labelSmall)
                                } else if (frozen) {
                                    Text("🛡", Modifier.align(Alignment.BottomEnd), style = MaterialTheme.typography.labelSmall)
                                } else if (compensated.isNotBlank()) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.align(Alignment.BottomEnd).size(13.dp),
                                        tint = colors.onTertiaryContainer,
                                    )
                                } else if (skipped) {
                                    Text("⏭", Modifier.align(Alignment.BottomEnd), style = MaterialTheme.typography.labelSmall)
                                } else if (LocalAppearance.current.hearts && mark != DayMark.NEUTRAL) {
                                    Text(
                                        mark.heart,
                                        Modifier.align(Alignment.BottomEnd).background(colors.surfaceContainer, CircleShape),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (habit.goalType == GoalType.MAXIMUM) ReductionLegend()
            if (!habit.archived) {
                Text(
                    "Toca un día para registrar, compensar, añadir nota, saltar o usar un escudo.",
                    Modifier.padding(8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (month != current) TextButton({ month = current }) { Text("Volver a este mes") }
        }
    }
    selection?.takeUnless { habit.archived }?.let { edit ->
        DayEditor(edit, suggestions, shieldsAvailable = shieldsAvailable, dismiss = { selection = null }) { updated ->
            save(updated)
            selection = null
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun DayEditor(
    edit: EntryChange,
    suggestions: List<String>,
    shieldsAvailable: Int = 0,
    dismiss: () -> Unit,
    save: (EntryChange) -> Unit,
) {
    val scale = edit.habit.safeScale
    val step = edit.habit.effectiveStep
    val min = if (edit.habit.goalType == GoalType.MAXIMUM) 0 else 1
    var input by remember(edit) { mutableStateOf(formatScaled(edit.before ?: min, scale)) }
    var selectedTags by remember(edit) { mutableStateOf(edit.beforeTags) }
    var customTag by remember(edit) { mutableStateOf("") }
    var note by remember(edit) { mutableStateOf(edit.beforeNote) }
    var selectedTimes by remember(edit) { mutableStateOf(edit.beforeTimes) }
    var compensateMode by remember(edit) { mutableStateOf(edit.beforeCompensatedWith.isNotBlank()) }
    var compActivity by remember(edit) { mutableStateOf(edit.beforeCompensatedWith) }
    val compSuggestions = remember(edit.habit.id) { suggestedCompensations(edit.habit).take(6) }
    val count = if (scale > 1) parseScaled(input, scale) else input.toIntOrNull()
    val valid = count != null && count >= min
    val changed = count != edit.before || selectedTags != edit.beforeTags || note.trim() != edit.beforeNote ||
        selectedTimes != edit.beforeTimes || edit.beforeSkipped || edit.beforeFrozen || edit.beforeCompensatedWith.isNotBlank()
    val options = remember(selectedTags, suggestions) {
        val seen = HashSet<String>()
        (selectedTags + suggestions).filter { seen.add(it.lowercase()) }
    }
    fun toggle(tag: String) {
        val key = tag.lowercase()
        selectedTags = if (selectedTags.any { it.lowercase() == key }) {
            selectedTags.filterNot { it.lowercase() == key }
        } else normalizeTags(selectedTags + tag)
    }
    fun addCustom() {
        val clean = normalizeTag(customTag)
        if (clean.isEmpty()) return
        selectedTags = normalizeTags(selectedTags + clean)
        customTag = ""
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(LocalDate.ofEpochDay(edit.day).format(dateFormat)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "${edit.habit.name} · ${edit.habit.description(edit.day)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !compensateMode,
                        onClick = { compensateMode = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {},
                        label = { Text("Registrar", maxLines = 1, softWrap = false) },
                    )
                    SegmentedButton(
                        selected = compensateMode,
                        onClick = { compensateMode = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {},
                        label = { Text("Compensar", maxLines = 1, softWrap = false) },
                    )
                }

                val reduceMotion = rememberReduceMotion()
                AnimatedContent(
                    targetState = compensateMode,
                    transitionSpec = {
                        sharedAxisXTransform(forward = targetState, reduceMotion = reduceMotion)
                    },
                    modifier = if (reduceMotion) Modifier else Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                    label = "DayEditorMode",
                ) { inCompensateMode ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!inCompensateMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ input = formatScaled((requireNotNull(count) - step).coerceAtLeast(min), scale) }, enabled = count != null && count > min) {
                            Text("−", style = MaterialTheme.typography.titleLarge)
                        }
                        OutlinedTextField(
                            input,
                            { raw -> if (raw.all { it.isDigit() || (scale > 1 && (it == ',' || it == '.')) }) input = raw },
                            modifier = Modifier.weight(1f),
                            label = { Text(edit.habit.unit.ifBlank { "Cantidad" }) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = if (scale > 1) KeyboardType.Decimal else KeyboardType.Number),
                            isError = !valid,
                        )
                        IconButton({ input = formatScaled(requireNotNull(count) + step, scale) }, enabled = count != null && count <= Int.MAX_VALUE - step) {
                            Text("+", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    if (!valid) Text("Introduce un número entero desde $min.", color = MaterialTheme.colorScheme.error)
                    if (min == 0) Text("Guardar 0 confirma el día. Sin registro, no se evalúa.", style = MaterialTheme.typography.bodySmall)
                    if (edit.day < edit.habit.createdAt) {
                        Text(
                            "El historial se calcula desde el primer registro si es anterior a la creación del hábito.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 240) note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Mini-nota (opcional)") },
                        placeholder = { Text("¿Cómo fue este día?") },
                        maxLines = 3,
                    )
                    if (edit.habit.tracksEventTimes || selectedTimes.isNotEmpty()) {
                        HorizontalDivider()
                        val timeStep = edit.habit.effectiveStep
                        DayTimesEditorSection(
                            times = selectedTimes,
                            isToday = edit.day == LocalDate.now().toEpochDay(),
                            onTimesChange = { nextTimes ->
                                val prevSize = selectedTimes.size
                                selectedTimes = nextTimes
                                val cur = input.toIntOrNull() ?: 0
                                if (nextTimes.size > prevSize) {
                                    val expected = if (prevSize == 0 && edit.before == null) nextTimes.size * timeStep else cur + (nextTimes.size - prevSize) * timeStep
                                    input = expected.coerceAtLeast(nextTimes.size).toString()
                                } else if (nextTimes.size < prevSize && cur > min) {
                                    input = (cur - (prevSize - nextTimes.size) * timeStep).coerceAtLeast(nextTimes.size.coerceAtLeast(min)).toString()
                                }
                            },
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val nextSkip = !edit.beforeSkipped
                                save(
                                    edit.copy(
                                        after = if (nextSkip) null else edit.before,
                                        afterSkipped = nextSkip,
                                        afterFrozen = false,
                                        afterNote = note.trim(),
                                        afterTags = selectedTags,
                                        afterTimes = emptyList(),
                                        afterCompensatedWith = "",
                                    )
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(if (edit.beforeSkipped) "Quitar salto" else "⏭ Saltar día")
                        }
                        if (!edit.beforeFrozen && !edit.beforeSkipped && !edit.habit.dayMet(edit.day, edit.before) && shieldsAvailable > 0) {
                            FilledTonalButton(
                                onClick = {
                                    save(
                                        edit.copy(
                                            after = null,
                                            afterSkipped = false,
                                            afterFrozen = true,
                                            afterNote = note.trim(),
                                            afterTags = selectedTags,
                                            afterTimes = emptyList(),
                                            afterCompensatedWith = "",
                                        )
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("🛡️ Usar escudo ($shieldsAvailable)")
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Contexto (opcional)", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        options.forEach { tag ->
                            val active = selectedTags.any { it.equals(tag, ignoreCase = true) }
                            FilterChip(
                                selected = active,
                                onClick = { toggle(tag) },
                                enabled = active || selectedTags.size < MAX_TAGS_PER_ENTRY,
                                label = { Text(tag) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customTag,
                            onValueChange = { if (it.length <= MAX_TAG_LENGTH) customTag = it.replace('\n', ' ') },
                            modifier = Modifier.weight(1f),
                            label = { Text("Nueva etiqueta") },
                            placeholder = { Text("Ej. Con amigos, Paseo") },
                            singleLine = true,
                        )
                        TextButton(
                            onClick = ::addCustom,
                            enabled = normalizeTag(customTag).isNotEmpty() && selectedTags.size < MAX_TAGS_PER_ENTRY,
                        ) { Text("Añadir") }
                    }
                    if (selectedTags.size >= MAX_TAGS_PER_ENTRY) {
                        Text("Máximo $MAX_TAGS_PER_ENTRY etiquetas por día.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (edit.before != null || edit.beforeSkipped || edit.beforeFrozen || edit.beforeCompensatedWith.isNotBlank()) {
                        TextButton({
                            save(
                                edit.copy(
                                    after = null,
                                    afterTags = emptyList(),
                                    afterSkipped = false,
                                    afterFrozen = false,
                                    afterNote = "",
                                    afterSubtasks = emptyList(),
                                    afterTimes = emptyList(),
                                    afterCompensatedWith = "",
                                )
                            )
                        }) { Text("Quitar registro") }
                    }
                } else {
                    Text(
                        "Mantiene tu racha ese día sin alterar las métricas de ${edit.habit.name}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        compSuggestions.forEach { option ->
                            FilterChip(
                                selected = compActivity.equals(option, ignoreCase = true),
                                onClick = { compActivity = option },
                                label = { Text(option) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = compActivity,
                        onValueChange = { if (it.length <= MAX_TAG_LENGTH) compActivity = it.replace('\n', ' ') },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Actividad sustituta") },
                        placeholder = { Text("Ej. Pádel, Caminata, Bici") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val clean = normalizeTag(compActivity)
                                if (clean.isNotEmpty()) {
                                    save(
                                        edit.copy(
                                            after = 0,
                                            afterSkipped = false,
                                            afterFrozen = false,
                                            afterNote = note.trim(),
                                            afterTags = selectedTags,
                                            afterTimes = emptyList(),
                                            afterCompensatedWith = clean,
                                        )
                                    )
                                }
                            },
                        ),
                    )
                    if (edit.beforeCompensatedWith.isNotBlank()) {
                        TextButton(
                            onClick = {
                                save(
                                    edit.copy(
                                        after = null,
                                        afterTags = emptyList(),
                                        afterSkipped = false,
                                        afterFrozen = false,
                                        afterNote = "",
                                        afterSubtasks = emptyList(),
                                        afterTimes = emptyList(),
                                        afterCompensatedWith = "",
                                    )
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { Text("Quitar compensación", color = MaterialTheme.colorScheme.error) }
                    }
                }
                    }
                }
            }
        },
        confirmButton = {
            if (compensateMode) {
                Button(
                    onClick = {
                        save(
                            edit.copy(
                                after = 0,
                                afterSkipped = false,
                                afterFrozen = false,
                                afterNote = note.trim(),
                                afterTags = selectedTags,
                                afterTimes = emptyList(),
                                afterCompensatedWith = normalizeTag(compActivity),
                            )
                        )
                    },
                    enabled = normalizeTag(compActivity).isNotEmpty(),
                ) { Text("Compensar") }
            } else {
                Button({
                    save(
                        edit.copy(
                            after = count,
                            afterTags = if (count == null) emptyList() else selectedTags,
                            afterSkipped = false,
                            afterFrozen = false,
                            afterNote = note.trim(),
                            afterTimes = if (count == null || count == 0) emptyList() else selectedTimes,
                            afterCompensatedWith = "",
                        )
                    )
                }, enabled = valid && changed) {
                    Text(if (count == 0 && edit.before == null) "Confirmar 0" else "Guardar")
                }
            }
        },
        dismissButton = { TextButton(dismiss) { Text("Cancelar") } },
    )
}
