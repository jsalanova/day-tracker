package com.diaadia.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeActions(
    readyCapsules: Int = 0,
    pendingCount: Int = 0,
    onBadges: () -> Unit,
    onCapsules: () -> Unit,
    onMoment: () -> Unit,
    onFinance: (() -> Unit)? = null,
    onEveningCheckIn: (() -> Unit)? = null,
) {
    val palette = MaterialTheme.colorScheme
    val isEvening = LocalTime.now().hour >= 19
    val capsulesLabel = if (readyCapsules > 0) "💌 Cápsulas ($readyCapsules)" else "⏳ Cápsulas"
    val checkInLabel = if (pendingCount > 0) "🌙 Cierre ($pendingCount)" else "🌙 Cierre"

    @Composable
    fun ActionPill(
        label: String,
        highlighted: Boolean = false,
        onClick: () -> Unit,
    ) {
        Surface(
            shape = CircleShape,
            color = if (highlighted) palette.primaryContainer else palette.surfaceContainer,
            contentColor = if (highlighted) palette.onPrimaryContainer else palette.onSurface,
            border = if (highlighted) null else androidx.compose.foundation.BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.clickable(onClick = onClick),
        ) {
            Text(
                label,
                Modifier.padding(horizontal = 6.dp, vertical = 5.5.dp),
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    // Clean single-row horizontal strip (all 4 pills fit cleanly on standard phones with zero clipping!)
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (readyCapsules > 0) {
            ActionPill(capsulesLabel, highlighted = true, onClick = onCapsules)
        }
        ActionPill("Necesito un momento", highlighted = false, onClick = onMoment)
        if (onFinance != null) {
            ActionPill("💶 Finanzas", highlighted = false, onClick = onFinance)
        }
        if (onEveningCheckIn != null) {
            ActionPill(checkInLabel, highlighted = isEvening && pendingCount > 0, onClick = onEveningCheckIn)
        }
        ActionPill("🏆 Insignias", highlighted = false, onClick = onBadges)
        if (readyCapsules == 0) {
            ActionPill(capsulesLabel, highlighted = false, onClick = onCapsules)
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
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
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
