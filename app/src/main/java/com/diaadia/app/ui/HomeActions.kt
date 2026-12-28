package com.diaadia.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sin

@Composable
internal fun HomeActions(
    readyCapsules: Int = 0,
    pendingCount: Int = 0,
    onBadges: () -> Unit,
    onCapsules: () -> Unit,
    onMoment: () -> Unit,
    onEveningCheckIn: (() -> Unit)? = null,
) {
    val compactPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    val labelStyle = MaterialTheme.typography.labelMedium
    val btnHeight = Modifier.heightIn(min = 34.dp)
    val capsulesLabel = if (readyCapsules > 0) "💌 Cápsulas ($readyCapsules)" else "⏳ Cápsulas"

    if (onEveningCheckIn != null) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = onMoment,
                    contentPadding = compactPadding,
                    modifier = btnHeight.weight(1f),
                ) {
                    Text("Necesito un momento", style = labelStyle, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onEveningCheckIn,
                    contentPadding = compactPadding,
                    modifier = btnHeight.weight(1f),
                ) {
                    val label = if (pendingCount > 0) "🌙 Cierre ($pendingCount)" else "🌙 Cierre"
                    Text(label, style = labelStyle, maxLines = 1, softWrap = false)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onBadges,
                    contentPadding = compactPadding,
                    modifier = btnHeight.weight(1f),
                ) {
                    Text("🏆 Insignias", style = labelStyle, maxLines = 1, softWrap = false)
                }
                if (readyCapsules > 0) {
                    FilledTonalButton(
                        onClick = onCapsules,
                        contentPadding = compactPadding,
                        modifier = btnHeight.weight(1f),
                    ) {
                        Text(capsulesLabel, style = labelStyle, maxLines = 1, softWrap = false)
                    }
                } else {
                    OutlinedButton(
                        onClick = onCapsules,
                        contentPadding = compactPadding,
                        modifier = btnHeight.weight(1f),
                    ) {
                        Text(capsulesLabel, style = labelStyle, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(
                onClick = onMoment,
                contentPadding = compactPadding,
                modifier = btnHeight.weight(1.3f),
            ) {
                Text("Necesito un momento", style = labelStyle, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onBadges,
                contentPadding = compactPadding,
                modifier = btnHeight.weight(1f),
            ) {
                Text("🏆 Insignias", style = labelStyle, maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onCapsules,
                contentPadding = compactPadding,
                modifier = btnHeight.weight(1f),
            ) {
                Text(capsulesLabel, style = labelStyle, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
internal fun Celebration(vm: HabitViewModel) {
    val phase = remember { Animatable(1f) }
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(vm) {
        vm.notices.collectLatest {
            if (it.celebrate) {
                phase.snapTo(0f)
                phase.animateTo(1f, tween(950))
            } else phase.snapTo(1f)
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = phase.value
        if (t >= 1f) return@Canvas
        repeat(32) { i ->
            val x = (i + .5f) / 32f * size.width + sin(t * 8 + i) * 14.dp.toPx()
            val y = size.height * (t * (.42f + i % 5 * .09f) - .05f)
            drawCircle(if (i % 2 == 0) colors.primary else colors.secondary,
                (3 + i % 4).dp.toPx(), Offset(x, y), alpha = 1f - t)
        }
    }
}

@Composable
internal fun VacationSettings(vm: HabitViewModel, today: Long) {
    val context = LocalContext.current
    val vacations by vm.vacations.collectAsState()
    val active = vacations.firstOrNull { today in it.start..it.end }
    Card(
        Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Modo vacaciones", style = MaterialTheme.typography.titleMedium)
            if (active == null) {
                Text("Pausa desde hoy todos los hábitos y avisos sin perder rachas. Los registros de esos días se conservan pero no se evalúan.",
                    style = MaterialTheme.typography.bodyMedium)
                OutlinedButton({
                    dateDialog(context, LocalDate.ofEpochDay(today)) { vm.vacationUntil(it.toEpochDay()) }.apply {
                        setTitle("Último día de vacaciones")
                        datePicker.minDate = System.currentTimeMillis()
                    }.show()
                }) { Text("Pausar hasta…") }
            } else {
                val resume = LocalDate.ofEpochDay(active.end + 1).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es")))
                Text("Tus hábitos se reanudarán el $resume. Tus rachas están a salvo.")
                Button({ vm.vacationUntil(null) }) { Text("Reanudar hoy") }
            }
        }
    }
}
