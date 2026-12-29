package com.diaadia.app.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.DatedLimit
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.formatScaled
import com.diaadia.app.data.parseScaled
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es"))

internal fun dateDialog(context: Context, date: LocalDate, onDate: (LocalDate) -> Unit): DatePickerDialog {
    val localized = ContextThemeWrapper(context, 0).apply {
        applyOverrideConfiguration(Configuration().apply { setLocale(Locale("es", "ES")) })
    }
    return DatePickerDialog(localized, { _, year, month, day ->
        onDate(LocalDate.of(year, month + 1, day))
    }, date.year, date.monthValue - 1, date.dayOfMonth)
}

fun List<DatedLimit>.withLimit(limit: DatedLimit) =
    (filterNot { it.day == limit.day } + limit).sortedBy { it.day }

@Composable
fun GoalAmount(
    type: GoalType,
    value: Int,
    unit: String,
    update: (Int) -> Unit,
    scale: Int = 1,
    step: Int = 1,
) {
    var editing by remember { mutableStateOf(false) }
    val safeStep = step.coerceAtLeast(1)
    val minScaled = type.minimum * scale
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = { editing = true },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    type.description(value, unit, scale),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Escribir cantidad",
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        FilledTonalButton(
            onClick = { update((value - safeStep).coerceAtLeast(minScaled)) },
            enabled = value > minScaled,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(42.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text("−", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        FilledTonalButton(
            onClick = { update((value.toLong() + safeStep).coerceAtMost(type.maximum.toLong()).toInt()) },
            enabled = value < type.maximum,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(42.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
    }
    if (editing) AmountDialog(type, value, unit, scale, { editing = false }) {
        update(it)
        editing = false
    }
}

@Composable
private fun AmountDialog(
    type: GoalType,
    initial: Int,
    unit: String,
    scale: Int = 1,
    dismiss: () -> Unit,
    title: String = type.label,
    save: (Int) -> Unit,
) {
    var input by remember { mutableStateOf(formatScaled(initial, scale)) }
    val number = if (scale > 1) parseScaled(input, scale) else input.toIntOrNull()
    val minScaled = type.minimum * scale
    val valid = number != null && number in minScaled..type.maximum
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        OutlinedTextField(
            input,
            { raw -> if (raw.all { it.isDigit() || (scale > 1 && (it == ',' || it == '.')) }) input = raw },
            singleLine = true,
            label = { Text(unit.ifBlank { "Cantidad" }) },
            isError = !valid,
            keyboardOptions = KeyboardOptions(keyboardType = if (scale > 1) KeyboardType.Decimal else KeyboardType.Number),
        )
    }, confirmButton = {
        Button({ save(requireNotNull(number)) }, enabled = valid) { Text("Aplicar") }
    }, dismissButton = { TextButton(dismiss) { Text("Cancelar") } })
}

@Composable
fun LimitSchedule(base: Int, limits: List<DatedLimit>, today: Long, unit: String, update: (List<DatedLimit>) -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp)) {
            Text("Límites por fecha", style = MaterialTheme.typography.titleMedium)
            Text("Inicial: ${quantity(base, unit)}. Cada cambio se aplica desde la fecha indicada hasta el siguiente.",
                style = MaterialTheme.typography.bodySmall)
            for (limit in limits) {
                val date = LocalDate.ofEpochDay(limit.day)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ selected = date }, Modifier.weight(1f)) {
                        val suffix = if (limit.step > 0) " → ${limit.finalValue}" else ""
                        Text("${date.format(shortDate)} · ${quantity(limit.value, unit)}$suffix")
                    }
                    TextButton({ update(limits - limit) }) { Text("Quitar") }
                }
            }
            OutlinedButton({
                dateDialog(context, LocalDate.ofEpochDay(today)) { selected = it }.show()
            }) { Text("Añadir cambio de límite") }
        }
    }
    selected?.let { date ->
        val day = date.toEpochDay()
        val initial = limits.lastOrNull { it.day <= day }?.on(day) ?: base
        AmountDialog(GoalType.MAXIMUM, initial, unit, 1, { selected = null }, "Desde el ${date.format(shortDate)}") {
            update(limits.withLimit(DatedLimit(day, it)))
            selected = null
        }
    }
}
