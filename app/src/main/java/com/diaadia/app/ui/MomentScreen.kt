package com.diaadia.app.ui

import android.content.Context
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.Mood
import com.diaadia.app.logic.ZenBreathingTechnique
import com.diaadia.app.logic.ZenSoundPreset
import com.diaadia.app.logic.ZenSoundscapeEngine
import com.diaadia.app.logic.computeBreathingFrame
import kotlinx.coroutines.delay

private val DEFAULT_DISTRACTIONS = listOf(
    "Busca cinco cosas del mismo color a tu alrededor.",
    "Bebe un poco de agua. Fíjate en su temperatura.",
    "Escucha con atención e intenta distinguir tres sonidos.",
    "Cambia de lugar y mira por la ventana unos instantes.",
    "Escribe a alguien con quien te apetezca hablar.",
)

private fun loadCustomDistractions(context: Context): List<String> {
    val raw = context.getSharedPreferences("moment_prefs", Context.MODE_PRIVATE)
        .getString("custom_ideas", "").orEmpty()
    return if (raw.isBlank()) emptyList() else raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
}

private fun saveCustomDistractions(context: Context, items: List<String>) {
    context.getSharedPreferences("moment_prefs", Context.MODE_PRIVATE).edit()
        .putString("custom_ideas", items.joinToString("\n"))
        .apply()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MomentScreen(vm: HabitViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var before by rememberSaveable { mutableStateOf<Mood?>(null) }
    var after by rememberSaveable { mutableStateOf<Mood?>(null) }
    var finishing by rememberSaveable { mutableStateOf(false) }
    var idea by rememberSaveable { mutableIntStateOf(0) }
    var pattern by rememberSaveable { mutableStateOf(ZenBreathingTechnique.CALM_46) }
    var activePreset by remember { mutableStateOf<ZenSoundPreset?>(null) }
    var customIdeas by remember { mutableStateOf(loadCustomDistractions(context)) }
    var addingIdea by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (activePreset != null) ZenSoundscapeEngine.stopAll()
        }
    }
    val allIdeas = remember(customIdeas) { customIdeas + DEFAULT_DISTRACTIONS }
    val currentIdx = if (allIdeas.isEmpty()) 0 else idea % allIdeas.size
    val currentIdea = allIdeas.getOrElse(currentIdx) { DEFAULT_DISTRACTIONS.first() }
    val isCustom = currentIdx < customIdeas.size
    val habits by vm.habits.collectAsState()
    val reasons = habits.map { it.reason.trim() }.filter { it.isNotEmpty() }.distinct()

    if (addingIdea) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingIdea = false },
            title = { Text("Mi idea de distracción") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.replace('\n', ' ').take(120) },
                    label = { Text("¿Qué te ayuda en un momento difícil?") },
                    placeholder = { Text("Ej. Ducha templada, salir a caminar 5 min…") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = text.trim()
                        if (clean.isNotEmpty()) {
                            val next = (listOf(clean) + customIdeas).distinct().take(15)
                            customIdeas = next
                            saveCustomDistractions(context, next)
                            idea = 0
                            addingIdea = false
                        }
                    },
                    enabled = text.isNotBlank(),
                ) { Text("Añadir") }
            },
            dismissButton = { TextButton({ addingIdea = false }) { Text("Cancelar") } },
        )
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Necesito un momento") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
        })
    }, bottomBar = {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Button(
                { finishing = true },
                Modifier.widthIn(max = 680.dp).navigationBarsPadding().fillMaxWidth().padding(16.dp),
            ) {
                Text("Terminar la pausa")
            }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "No tienes que decidir nada ahora. Tómate el tiempo que necesites.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                MomentMood("¿Cómo te sientes al empezar?", before) { before = it }
                MomentPanel("Sonido de calma") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ZenSoundPreset.entries.forEach { preset ->
                            val selected = activePreset == preset
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) {
                                        activePreset = null
                                        ZenSoundscapeEngine.stopAll()
                                    } else {
                                        activePreset = preset
                                        ZenSoundscapeEngine.applyPreset(context, preset)
                                    }
                                },
                                label = { Text("${preset.emoji} ${preset.label}", maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
                MomentPanel("Respira a tu ritmo") {
                    Text(
                        pattern.benefit,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ZenBreathingTechnique.entries.forEach { p ->
                            FilterChip(
                                selected = pattern == p,
                                onClick = { pattern = p },
                                label = { Text("${p.emoji} ${p.shortLabel}", maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    MomentTimer(breathing = true, pattern = pattern, playBowl = activePreset != null)
                }
                MomentPanel("Dame cinco minutos") {
                    Text("Deja la decisión para después. Mientras tanto, puedes probar una de las ideas de abajo.")
                    MomentTimer(breathing = false, pattern = pattern, playBowl = false)
                }
                MomentPanel("Cambia el foco") {
                    Text(currentIdea, style = MaterialTheme.typography.bodyLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedButton({ idea = (currentIdx + 1) % allIdeas.size }) { Text("Otra idea") }
                        TextButton({ addingIdea = true }) { Text("+ Mi idea") }
                        if (isCustom) {
                            TextButton({
                                val next = customIdeas.filterIndexed { i, _ -> i != currentIdx }
                                customIdeas = next
                                saveCustomDistractions(context, next)
                                idea = 0
                            }) { Text("Quitar") }
                        }
                    }
                }
                if (reasons.isNotEmpty()) {
                    MomentPanel("Mis motivos") {
                        reasons.forEach { Text("«$it»", style = MaterialTheme.typography.bodyLarge) }
                    }
                }
            }
        }
    }

    if (finishing) {
        AlertDialog(
            onDismissRequest = { finishing = false },
            title = { Text("Un momento para ti") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Cada pausa que eliges fortalece tu autocontrol.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    MomentMood("¿Cómo te sientes ahora?", after) { after = it }
                }
            },
            confirmButton = {
                Button({
                    if (finishing) {
                        finishing = false
                        vm.savePause(before, after)
                        onBack()
                    }
                }) { Text("Guardar y terminar") }
            },
            dismissButton = { TextButton({ finishing = false }) { Text("Continuar la pausa") } },
        )
    }
}

@Composable
private fun MomentPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun MomentMood(question: String, selected: Mood?, choose: (Mood?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(question, style = MaterialTheme.typography.titleMedium)
        Text(
            selected?.let { moods.getValue(it).second } ?: "Opcional",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
        Row(Modifier.fillMaxWidth()) {
            moods.forEach { (mood, display) ->
                val (emoji, label) = display
                IconToggleButton(
                    checked = selected == mood,
                    onCheckedChange = { choose(if (it) mood else null) },
                    modifier = Modifier.weight(1f).semantics { contentDescription = label },
                    colors = IconButtonDefaults.iconToggleButtonColors(
                        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Text(emoji, fontSize = 26.sp)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.MomentTimer(breathing: Boolean, pattern: ZenBreathingTechnique, playBowl: Boolean) {
    val duration = if (breathing) 60_000L else 300_000L
    var started by rememberSaveable { mutableStateOf<Long?>(null) }
    val start = started
    if (start == null) {
        FilledTonalButton({ started = SystemClock.elapsedRealtime() }, Modifier.fillMaxWidth()) {
            Text(if (breathing) "Respirar · 60 s" else "Iniciar temporizador · 5 min")
        }
        return
    }

    fun elapsed() = (SystemClock.elapsedRealtime() - start).coerceIn(0L, duration)
    val time = remember(start) { mutableLongStateOf(elapsed()) }
    LaunchedEffect(start) {
        while (time.longValue < duration) {
            if (breathing) withFrameMillis { } else delay(1_000L - time.longValue % 1_000L)
            time.longValue = elapsed()
        }
    }
    val seconds by remember(time) { derivedStateOf { (duration - time.longValue + 999L) / 1_000L } }
    if (seconds == 0L) {
        Text(
            if (breathing) "Vuelve a tu respiración natural." else "Han pasado cinco minutos. ¿Qué necesitas ahora?",
            color = MaterialTheme.colorScheme.primary,
        )
        OutlinedButton({ started = SystemClock.elapsedRealtime() }) { Text("Repetir") }
        return
    }
    if (breathing) {
        BreathingCircle(time, pattern, playBowl, Modifier.align(Alignment.CenterHorizontally))
    } else {
        LinearProgressIndicator(progress = { time.longValue.toFloat() / duration }, modifier = Modifier.fillMaxWidth())
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
            style = MaterialTheme.typography.headlineMedium,
        )
        TextButton({ started = null }) { Text("Detener") }
    }
}

@Composable
private fun BreathingCircle(time: LongState, pattern: ZenBreathingTechnique, playBowl: Boolean, modifier: Modifier) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val frame by remember(time, pattern) {
        derivedStateOf { computeBreathingFrame(pattern, time.longValue) }
    }
    val phaseKey = frame.cycleNumber * 10 + frame.phaseIndex

    LaunchedEffect(phaseKey) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (playBowl) ZenSoundscapeEngine.playTibetanBowl(scope, frame.phase.kind)
    }

    ZenBreathingLotusCanvas(
        frame = frame,
        totalPhases = pattern.phases.size,
        darkBackdrop = false,
        canvasSize = 186.dp,
        modifier = modifier.padding(vertical = 4.dp),
    )
}
