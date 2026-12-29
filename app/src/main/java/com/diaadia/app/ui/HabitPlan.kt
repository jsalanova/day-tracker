package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.DatedLimit
import com.diaadia.app.data.GoalType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val planDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es"))
private fun date(day: Long) = LocalDate.ofEpochDay(day).format(planDate)

@Composable
internal fun WeekdayEditor(mask: Int, required: Int, update: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Días del hábito", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo").forEachIndexed { index, day ->
                val bit = 1 shl index
                val selected = mask and bit != 0
                FilledTonalIconToggleButton(
                    checked = selected,
                    onCheckedChange = { update(mask xor bit) },
                    modifier = Modifier.weight(1f).height(40.dp).semantics { contentDescription = day },
                    colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("LMXJVSD"[index].toString(), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        val invalid = mask.countOneBits() < required
        Text(
            if (invalid) "Selecciona al menos $required ${if (required == 1) "día" else "días"}."
            else "Desde hoy. Los días libres no generan avisos ni interrumpen tu racha.",
            style = MaterialTheme.typography.bodySmall,
            color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ProgressionEditor(today: Long, type: GoalType, current: Int, active: DatedLimit?,
                               unit: String, upcoming: DatedLimit?, update: (DatedLimit) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val running = active?.takeIf { it.step > 0 && current != it.finalValue }
    val reducing = type == GoalType.MAXIMUM
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        if (running == null && upcoming == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("📈 Objetivo progresivo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Ajusta la meta un poco cada semana.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = { editing = true },
                    enabled = if (reducing) current > 0 else current < Int.MAX_VALUE,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("Crear plan", style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("📈 Objetivo progresivo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (running != null) {
                    val next = today + 7 - (today - running.day) % 7
                    Text("${if (reducing) "−" else "+"}${running.step} cada 7 días hasta ${quantity(running.finalValue, unit)}.", style = MaterialTheme.typography.bodyMedium)
                    if (upcoming == null || upcoming.day > next) Text("${date(next)}: ${quantity(running.on(next), unit)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (upcoming != null) Text(
                    "El cambio manual del ${date(upcoming.day)} sustituirá el plan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { editing = true },
                        enabled = if (reducing) current > 0 else current < Int.MAX_VALUE,
                    ) {
                        Text(if (running == null) "Crear plan" else "Cambiar plan")
                    }
                    if (running != null) TextButton({ update(DatedLimit(today, current)) }) { Text("Detener") }
                }
            }
        }
    }
    if (!editing) return
    var amount by remember { mutableStateOf(running?.step?.toString() ?: "1") }
    var finish by remember { mutableStateOf(running?.finalValue?.toString().orEmpty()) }
    val step = amount.toIntOrNull()
    val end = finish.toIntOrNull()
    val valid = step != null && step > 0 && end != null && if (reducing) end in 0 until current else end > current
    AlertDialog(onDismissRequest = { editing = false }, title = { Text("Plan semanal") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Desde hoy: ${quantity(current, unit)}. El primer cambio será el ${date(today + 7)}.")
            OutlinedTextField(amount, { amount = it }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text(if (reducing) "Reducir cada semana" else "Aumentar cada semana") })
            OutlinedTextField(finish, { finish = it }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("Meta final") })
            if (valid) {
                val plan = DatedLimit(today, current, requireNotNull(step), requireNotNull(end))
                Text("Próximas semanas: " + (1..3).joinToString(" → ") { plan.on(today + it * 7).toString() })
            } else Text(if (reducing) "Usa un paso positivo y una meta entre 0 y ${current - 1}."
                else "Usa un paso positivo y una meta mayor que $current.")
        }
    }, confirmButton = {
        Button({
            update(DatedLimit(today, current, requireNotNull(step), requireNotNull(end)))
            editing = false
        }, enabled = valid) { Text("Aplicar") }
    }, dismissButton = { TextButton({ editing = false }) { Text("Cancelar") } })
}

internal fun parseCents(text: String): Long? {
    if (text.isBlank()) return 0
    if (!text.matches(Regex("[0-9]+([.,][0-9]{1,2})?"))) return null
    return text.replace(',', '.').toBigDecimal().movePointRight(2).toBigInteger().toString().toLongOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HabitReminderEditor(
    minutes: Int,
    extraReminders: List<Int> = emptyList(),
    showName: Boolean = false,
    onChange: (Int, List<Int>, Boolean) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val allTimes = remember(minutes, extraReminders) {
        buildList {
            if (minutes in 0..1439) add(minutes)
            addAll(extraReminders.filter { it in 0..1439 })
        }.distinct().sorted()
    }
    val enabled = allTimes.isNotEmpty()
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var addingNew by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(com.diaadia.app.logic.Reminder.allowed(context)) }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        allowed = com.diaadia.app.logic.Reminder.allowed(context)
        if (granted) onChange(if (enabled) allTimes.first() else 20 * 60, allTimes.drop(1), showName)
        else android.widget.Toast.makeText(context, "Notificaciones no autorizadas", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun emitTimes(list: List<Int>, nextShowName: Boolean = showName) {
        val clean = list.filter { it in 0..1439 }.distinct().sorted().take(4)
        if (clean.isEmpty()) onChange(-1, emptyList(), nextShowName)
        else onChange(clean.first(), clean.drop(1), nextShowName)
    }

    if (editingIndex != null || addingNew) {
        val current = editingIndex?.let { allTimes.getOrNull(it) } ?: listOf(9, 14, 18, 21)
            .map { it * 60 }.firstOrNull { it !in allTimes } ?: (20 * 60)
        val state = rememberTimePickerState(current / 60, current % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { editingIndex = null; addingNew = false },
            confirmButton = {
                TextButton({
                    val picked = state.hour * 60 + state.minute
                    val next = if (addingNew) {
                        allTimes + picked
                    } else {
                        allTimes.mapIndexed { i, v -> if (i == editingIndex) picked else v }
                    }
                    emitTimes(next)
                    editingIndex = null
                    addingNew = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton({ editingIndex = null; addingNew = false }) { Text("Cancelar") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TimePicker(state)
                }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recordatorio propio", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(enabled, { on ->
                if (!on) {
                    onChange(-1, emptyList(), showName)
                } else if (!allowed && android.os.Build.VERSION.SDK_INT >= 33) {
                    permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onChange(if (enabled) allTimes.first() else 20 * 60, allTimes.drop(1), showName)
                }
            })
        }
        if (enabled) {
            allTimes.forEachIndexed { idx, mins ->
                val time = java.time.LocalTime.of(mins / 60, mins % 60)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(time.toString(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton({ editingIndex = idx }) { Text("Cambiar") }
                    if (allTimes.size > 1) {
                        TextButton({ emitTimes(allTimes.filterIndexed { i, _ -> i != idx }) }) { Text("Quitar") }
                    }
                }
            }
            if (allTimes.size < 4) {
                OutlinedButton({ addingNew = true }) { Text("+ Añadir otra hora") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mostrar nombre en la notificación", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(showName, { emitTimes(allTimes, it) })
            }
            Text(
                if (showName) "El aviso incluirá el nombre del hábito y botones rápidos (Hecho, +30 min, Saltar)."
                else "Aviso discreto sin mostrar el nombre, con botones rápidos para registrar o posponer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!allowed) {
                Text(
                    "Android tiene bloqueadas las notificaciones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
internal fun CostEditor(enabled: Boolean, toggle: (Boolean) -> Unit,
                        price: String, changePrice: (String) -> Unit, reference: String,
                        changeReference: (String) -> Unit, valid: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Gasto y ahorro estimado", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(enabled, toggle)
        }
        if (enabled) {
            OutlinedTextField(price, changePrice, Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text("Euros por unidad") })
            OutlinedTextField(reference, changeReference, Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text("Unidades de referencia al día") })
            Text(if (valid) "Se aplica a los días registrados del historial. Deja la referencia vacía para ver solo el gasto."
                else "Usa un precio positivo con hasta dos decimales y una referencia entera.",
                color = if (valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
