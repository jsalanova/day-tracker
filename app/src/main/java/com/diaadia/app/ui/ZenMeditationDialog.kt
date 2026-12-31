package com.diaadia.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diaadia.app.data.Mood
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.BreathPhaseKind
import com.diaadia.app.logic.BreathingFrame
import com.diaadia.app.logic.DailyGardenEvent
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.HabitPlantSpecies
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.JapaneseGardenState
import com.diaadia.app.logic.ZenBreathingTechnique
import com.diaadia.app.logic.ZenSoundLayer
import com.diaadia.app.logic.ZenSoundPreset
import com.diaadia.app.logic.ZenSoundscapeEngine
import com.diaadia.app.logic.computeBreathingFrame
import com.diaadia.app.logic.dailyGardenEventForDay
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.sin

private val ZEN_DURATIONS_MIN = listOf(1, 3, 5, 10, 0) // 0 = libre (∞)

private fun activeSoundSummary(mix: Map<ZenSoundLayer, Float>): String {
    val active = mix.entries.filter { it.value > 0.01f }.sortedByDescending { it.value }
    if (active.isEmpty()) return "Sonidos"
    val matchingPreset = ZenSoundPreset.entries.firstOrNull { it.mix == mix }
    if (matchingPreset != null) return matchingPreset.label
    return when (active.size) {
        1 -> active.first().key.label
        2 -> "${active[0].key.emoji} ${active[1].key.emoji} Mezcla"
        else -> "${active.size} sonidos"
    }
}

@Composable
internal fun ZenGardenFullscreenDialog(
    stats: List<HabitStats>,
    gardenState: JapaneseGardenState,
    style: GardenStyle,
    habitSpecies: Map<Long, HabitPlantSpecies>,
    todayMood: Mood?,
    vacationPaused: Boolean,
    allDoneToday: Boolean,
    heroName: String = "Aventurero",
    heroAvatar: String,
    heroAvatarConfig: AvatarConfig = AvatarConfig(),
    heroLevel: Int,
    audioEnabled: Boolean,
    onToggleAudio: () -> Unit,
    is3DMode: Boolean = false,
    companionDisplayName: String = "Kitsune",
    dailyEvent: DailyGardenEvent = dailyGardenEventForDay(LocalDate.now().toEpochDay()),
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var technique by remember { mutableStateOf(ZenBreathingTechnique.CALM_46) }
    var durationMin by remember { mutableIntStateOf(3) }
    var isRunning by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var completedSession by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var pureGardenView by remember { mutableStateOf(false) }
    var showMixer by remember { mutableStateOf(false) }

    var soundMix by remember {
        mutableStateOf(
            if (ZenSoundscapeEngine.isAnyPlaying()) ZenSoundscapeEngine.currentMix()
            else emptyMap(),
        )
    }
    var bowlChime by remember { mutableStateOf(ZenSoundscapeEngine.bowlChimeEnabled(context)) }
    var hapticsOn by remember { mutableStateOf(ZenSoundscapeEngine.hapticsEnabled(context)) }
    val activeSoundCount = remember(soundMix) { soundMix.values.count { it > 0.01f } }
    val soundLabel = remember(soundMix) { activeSoundSummary(soundMix) }
    val wasAudioOnBefore = remember { audioEnabled }

    DisposableEffect(Unit) {
        onDispose {
            if (!wasAudioOnBefore) ZenSoundscapeEngine.stopAll()
        }
    }

    // 60fps breathing animation clock (cleanly supports pause & resume!)
    LaunchedEffect(isRunning, isPaused, technique, durationMin) {
        if (!isRunning || isPaused) return@LaunchedEffect
        completedSession = false
        val startMs = android.os.SystemClock.elapsedRealtime() - elapsedMs
        val targetMs = if (durationMin > 0) durationMin * 60_000L else Long.MAX_VALUE
        while (isRunning && !isPaused) {
            withFrameMillis { }
            val nowElapsed = (android.os.SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
            elapsedMs = nowElapsed
            if (nowElapsed >= targetMs) {
                isRunning = false
                isPaused = false
                completedSession = true
                if (bowlChime) ZenSoundscapeEngine.playTibetanBowl(scope, BreathPhaseKind.HOLD_FULL)
                if (hapticsOn) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                if (activeSoundCount > 0 && !wasAudioOnBefore) {
                    ZenSoundscapeEngine.fadeOutAndStop(scope, durationMs = 1_800L)
                    soundMix = emptyMap()
                }
            }
        }
    }

    val frame = remember(technique, elapsedMs) { computeBreathingFrame(technique, elapsedMs) }
    var lastNotifiedKey by remember { mutableIntStateOf(-1) }
    LaunchedEffect(isRunning, isPaused, frame.cycleNumber, frame.phaseIndex) {
        if (!isRunning || isPaused) {
            if (!isRunning) lastNotifiedKey = -1
            return@LaunchedEffect
        }
        val key = frame.cycleNumber * 10 + frame.phaseIndex
        if (key != lastNotifiedKey) {
            lastNotifiedKey = key
            if (bowlChime) ZenSoundscapeEngine.playTibetanBowl(scope, frame.phase.kind)
            if (hapticsOn) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun applySoundMix(next: Map<ZenSoundLayer, Float>) {
        soundMix = next.filterValues { it > 0.01f }
        if (soundMix.isEmpty()) ZenSoundscapeEngine.stopAll()
        else ZenSoundscapeEngine.applyMix(context, soundMix, persist = true)
    }

    fun toggleQuickSound() {
        if (activeSoundCount > 0) {
            applySoundMix(emptyMap())
        } else {
            val saved = ZenSoundscapeEngine.loadSavedMix(context).ifEmpty { ZenSoundPreset.ZEN_GARDEN.mix }
            applySoundMix(saved)
        }
    }

    fun startBreathing() {
        elapsedMs = 0L
        completedSession = false
        pureGardenView = false
        isPaused = false
        isRunning = true
        if (activeSoundCount == 0) {
            val saved = ZenSoundscapeEngine.loadSavedMix(context).ifEmpty { ZenSoundPreset.ZEN_GARDEN.mix }
            applySoundMix(saved)
        }
    }

    fun stopBreathing() {
        isRunning = false
        isPaused = false
        elapsedMs = 0L
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1418))
                .safeDrawingPadding(),
        ) {
            // 1. Live Interactive 2D or 3D Ghibli Garden Backdrop
            if (is3DMode) {
                JapaneseGarden3DScene(
                    stats = stats,
                    gardenState = gardenState,
                    style = style,
                    habitSpecies = habitSpecies,
                    selectedHabitId = null,
                    onSelectHabit = {},
                    todayMood = todayMood,
                    vacationPaused = vacationPaused,
                    allDoneToday = allDoneToday,
                    heroName = heroName,
                    heroAvatar = heroAvatar,
                    heroAvatarConfig = heroAvatarConfig,
                    heroLevel = heroLevel,
                    audioEnabled = activeSoundCount > 0,
                    onToggleAudio = ::toggleQuickSound,
                    companionDisplayName = companionDisplayName,
                    dailyEvent = dailyEvent,
                    fullscreenMode = true,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                JapaneseGardenScene(
                    stats = stats,
                    gardenState = gardenState,
                    style = style,
                    habitSpecies = habitSpecies,
                    selectedHabitId = null,
                    onSelectHabit = {},
                    todayMood = todayMood,
                    vacationPaused = vacationPaused,
                    allDoneToday = allDoneToday,
                    heroAvatar = heroAvatar,
                    heroLevel = heroLevel,
                    audioEnabled = activeSoundCount > 0,
                    onToggleAudio = ::toggleQuickSound,
                    fullscreenMode = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Soft luminous top-center vignette ONLY while breathing lotus is visible
            if (isRunning && !pureGardenView && !showMixer) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x400A1416),
                                0.36f to Color(0x300A1416),
                                0.68f to Color.Transparent,
                                1f to Color(0x380A1416),
                            ),
                        ),
                )
            }

            // 2. Crisp High-Contrast Minimal Top Bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC111C1B),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                ) {
                    Text(
                        if (isRunning && durationMin > 0) {
                            val rem = ((durationMin * 60_000L - elapsedMs).coerceAtLeast(0L) + 999L) / 1000L
                            "🌿 %d:%02d".format(rem / 60, rem % 60)
                        } else if (isRunning) {
                            val sec = elapsedMs / 1000L
                            "🌿 %d:%02d".format(sec / 60, sec % 60)
                        } else {
                            "🌿 Modo Zen"
                        },
                        Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }

                Spacer(Modifier.weight(1f))

                // High-contrast Audio Mixer Trigger Pill (clear white icon & active emerald glow)
                Surface(
                    modifier = Modifier
                        .clickable { showMixer = !showMixer }
                        .semantics { contentDescription = "Abrir mezclador de sonidos" },
                    shape = CircleShape,
                    color = if (activeSoundCount > 0) Color(0xE0266B56) else Color(0xCC111C1B),
                    border = BorderStroke(
                        1.dp,
                        if (activeSoundCount > 0) Color(0xFF9CEAC4) else Color.White.copy(alpha = 0.22f),
                    ),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(if (activeSoundCount > 0) "♫" else "♪", color = Color(0xFFA7F3D0), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            soundLabel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Pure Garden View Toggle (hides UI to contemplate 3D garden + audio uninterrupted!)
                Surface(
                    modifier = Modifier
                        .height(36.dp)
                        .clickable {
                            pureGardenView = !pureGardenView
                            if (pureGardenView) showMixer = false
                        }
                        .semantics { contentDescription = if (pureGardenView) "Mostrar controles" else "Solo vista jardín" },
                    shape = CircleShape,
                    color = if (pureGardenView) Color(0xE0266B56) else Color(0xCC111C1B),
                    border = BorderStroke(
                        1.dp,
                        if (pureGardenView) Color(0xFF9CEAC4) else Color.White.copy(alpha = 0.22f),
                    ),
                ) {
                    Row(
                        Modifier.padding(horizontal = if (pureGardenView) 11.dp else 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MinimalEyeIcon(
                            crossed = pureGardenView,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        if (pureGardenView) {
                            Text(
                                "Controles",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Close Button
                Surface(
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(onClick = onDismiss),
                    shape = CircleShape,
                    color = Color(0xCC111C1B),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = "Salir de Modo Zen", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 3. Upper-Center Glowing Breathing Lotus 2.1 (framed cleanly in the sky/tree zone so pond & Fox stay unobstructed!)
            AnimatedVisibility(
                visible = !pureGardenView && !showMixer && (isRunning || completedSession),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp),
            ) {
                if (completedSession) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xDD11201E),
                        border = BorderStroke(1.dp, Color(0xFF9CEAC4).copy(alpha = 0.6f)),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 26.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("✨", fontSize = 30.sp)
                            Text(
                                "Pausa zen completada",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Tu mente y tu jardín respiran más tranquilos.",
                                color = Color(0xFFCDE6DC),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(2.dp))
                            Surface(
                                onClick = ::startBreathing,
                                shape = CircleShape,
                                color = Color(0xFF3F9475),
                            ) {
                                Text(
                                    "Repetir pausa",
                                    Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                } else {
                    ZenBreathingLotusCanvas(
                        frame = frame,
                        totalPhases = technique.phases.size,
                        darkBackdrop = true,
                        isPaused = isPaused,
                    )
                }
            }

            // 4. Adaptive Minimalist Bottom Dock:
            //    - IDLE: Clean 2-section serene card (zero clipped chips, zero clutter!)
            //    - ACTIVE BREATHING: Auto-collapses into a single whisper-quiet floating glass pill so 90% of the 3D garden shines!
            AnimatedVisibility(
                visible = !pureGardenView && !showMixer,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = isRunning,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "ZenDockMode",
                ) { active ->
                    if (active) {
                        // Whisper-quiet single-row active session capsule
                        Surface(
                            shape = CircleShape,
                            color = Color(0xD9101A19),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${technique.emoji} ${technique.shortLabel}",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                    Text(
                                        if (isPaused) "En pausa" else "Ciclo ${frame.cycleNumber} · Cierra los ojos si quieres",
                                        color = Color(0xFFB4CFC5),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = { isPaused = !isPaused },
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            if (isPaused) "▶ Seguir" else "❚❚ Pausa",
                                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Surface(
                                        onClick = ::stopBreathing,
                                        shape = CircleShape,
                                        color = Color(0xCCB84D4D),
                                    ) {
                                        Text(
                                            "Fin",
                                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Serene Minimalist Setup Card (all 4 techniques fit cleanly, ZERO horizontal clipping!)
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = Color(0xDB101A19),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                        ) {
                            Column(
                                Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(11.dp),
                            ) {
                                // 4 equal-width technique cards (zero clipped labels on any screen width!)
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    ZenBreathingTechnique.entries.forEach { tech ->
                                        val selected = technique == tech
                                        Surface(
                                            onClick = { technique = tech },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (selected) Color(0xFF2D725B) else Color.White.copy(alpha = 0.08f),
                                            border = if (selected) BorderStroke(1.dp, Color(0xFF9CEAC4)) else null,
                                        ) {
                                            Column(
                                                Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(tech.emoji, fontSize = 15.sp)
                                                Text(
                                                    tech.shortLabel,
                                                    color = Color.White,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Soft therapeutic subtitle
                                Text(
                                    technique.benefit,
                                    color = Color(0xFFC6DED5),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                // Clean duration segmented pill track
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.07f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        Modifier.padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        ZEN_DURATIONS_MIN.forEach { mins ->
                                            val selected = durationMin == mins
                                            Surface(
                                                onClick = { durationMin = mins },
                                                modifier = Modifier.weight(1f),
                                                shape = CircleShape,
                                                color = if (selected) Color(0xFF2D725B) else Color.Transparent,
                                            ) {
                                                Text(
                                                    if (mins == 0) "∞ Libre" else "$mins min",
                                                    Modifier.padding(vertical = 6.dp),
                                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                                    fontSize = 11.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Primary serene action row: Empezar pausa + Soundscape shortcut
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = ::startBreathing,
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF429E7B),
                                            contentColor = Color.White,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                    ) {
                                        Text(
                                            "▶  Empezar pausa",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                    Surface(
                                        onClick = { showMixer = true },
                                        modifier = Modifier.height(44.dp),
                                        shape = CircleShape,
                                        color = if (activeSoundCount > 0) Color(0xFF225748) else Color.White.copy(alpha = 0.12f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (activeSoundCount > 0) Color(0xFF9CEAC4) else Color.White.copy(alpha = 0.22f),
                                        ),
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text("♫", color = Color(0xFFA7F3D0), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                            Text(
                                                if (activeSoundCount > 0) "Mezcla" else "Sonidos",
                                                color = Color.White,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Refined Multi-Layer Soundscape Mixer Sheet (spacious, clean handle, compact cards & sensory pills!)
            AnimatedVisibility(
                visible = showMixer,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    ZenSoundscapeMixerPanel(
                        currentMix = soundMix,
                        bowlChime = bowlChime,
                        hapticsOn = hapticsOn,
                        onApplyMix = ::applySoundMix,
                        onToggleBowl = { enabled ->
                            bowlChime = enabled
                            ZenSoundscapeEngine.saveBowlChimeEnabled(context, enabled)
                            if (enabled) ZenSoundscapeEngine.playTibetanBowl(scope, BreathPhaseKind.INHALE)
                        },
                        onToggleHaptics = { enabled ->
                            hapticsOn = enabled
                            ZenSoundscapeEngine.saveHapticsEnabled(context, enabled)
                            if (enabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        },
                        onClose = { showMixer = false },
                    )
                }
            }
        }
    }
}

/**
 * Reusable Glowing Double-Crown Ghibli Breathing Lotus (works on both dark Zen glass & Material 3 surfaces!).
 */
@Composable
internal fun ZenBreathingLotusCanvas(
    frame: BreathingFrame,
    totalPhases: Int,
    darkBackdrop: Boolean = true,
    isPaused: Boolean = false,
    canvasSize: Dp = 194.dp,
    modifier: Modifier = Modifier,
) {
    val primaryColor = when (frame.phase.kind) {
        BreathPhaseKind.INHALE -> if (darkBackdrop) Color(0xFF8BE8BA) else Color(0xFF2F946E)
        BreathPhaseKind.INHALE_TOPUP -> if (darkBackdrop) Color(0xFFFFE596) else Color(0xFFD99A26)
        BreathPhaseKind.HOLD_FULL -> if (darkBackdrop) Color(0xFFCBB8FC) else Color(0xFF7B61C4)
        BreathPhaseKind.EXHALE -> if (darkBackdrop) Color(0xFF7CE0E8) else Color(0xFF2B8899)
        BreathPhaseKind.HOLD_EMPTY -> if (darkBackdrop) Color(0xFF9AC8F0) else Color(0xFF4B7BB0)
    }
    val secondaryColor = when (frame.phase.kind) {
        BreathPhaseKind.INHALE, BreathPhaseKind.INHALE_TOPUP -> if (darkBackdrop) Color(0xFFFFF4C8) else Color(0xFF8AD4A8)
        BreathPhaseKind.HOLD_FULL -> if (darkBackdrop) Color(0xFFEBE0FF) else Color(0xFFB59EEB)
        else -> if (darkBackdrop) Color(0xFFC4F6F0) else Color(0xFF84D2DC)
    }
    val coreBg = if (darkBackdrop) Color(0xAA10201E) else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    val labelInk = if (darkBackdrop) Color.White else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(canvasSize), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.minDimension * 0.45f
                val exp = frame.expansion

                // 1. Soft atmospheric breathing aura
                val auraR = maxR * (0.64f + exp * 0.50f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to primaryColor.copy(alpha = if (darkBackdrop) 0.34f else 0.24f),
                        0.58f to primaryColor.copy(alpha = if (darkBackdrop) 0.12f else 0.08f),
                        1f to Color.Transparent,
                        center = Offset(cx, cy),
                        radius = auraR,
                    ),
                    radius = auraR,
                    center = Offset(cx, cy),
                )

                // 2. Subtle expanding breath ripple ring
                val rippleR = maxR * (0.50f + exp * 0.48f)
                drawCircle(
                    color = primaryColor.copy(alpha = (0.14f + sin(frame.phaseProgress * PI).toFloat() * 0.20f)),
                    radius = rippleR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx()),
                )

                // 3. Outer delicate track + glowing progress arc
                val ringR = maxR * 0.94f
                drawCircle(
                    color = (if (darkBackdrop) Color.White else primaryColor).copy(alpha = 0.18f),
                    radius = ringR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.92f),
                    startAngle = -90f,
                    sweepAngle = 360f * frame.phaseProgress,
                    useCenter = false,
                    topLeft = Offset(cx - ringR, cy - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )

                // 4. Outer 8-petal sheer lotus crown (rotates clockwise as breath expands)
                val outerLen = maxR * (0.38f + exp * 0.48f)
                val outerHalfW = outerLen * (0.32f + exp * 0.08f)
                for (i in 0 until 8) {
                    rotate(i * 45f + exp * 18f, pivot = Offset(cx, cy)) {
                        val path = Path().apply {
                            moveTo(cx, cy)
                            cubicTo(cx - outerHalfW, cy - outerLen * 0.36f, cx - outerHalfW * 0.72f, cy - outerLen * 0.88f, cx, cy - outerLen)
                            cubicTo(cx + outerHalfW * 0.72f, cy - outerLen * 0.88f, cx + outerHalfW, cy - outerLen * 0.36f, cx, cy)
                            close()
                        }
                        drawPath(path, primaryColor.copy(alpha = 0.22f + exp * 0.14f))
                        drawPath(path, (if (darkBackdrop) Color.White else primaryColor).copy(alpha = 0.34f), style = Stroke(1.dp.toPx()))
                    }
                }

                // 5. Inner counter-rotating 8-petal warm crown (creates hypnotic Ghibli bloom!)
                val innerLen = maxR * (0.30f + exp * 0.36f)
                val innerHalfW = innerLen * 0.36f
                for (i in 0 until 8) {
                    rotate(i * 45f + 22.5f - exp * 14f, pivot = Offset(cx, cy)) {
                        val path = Path().apply {
                            moveTo(cx, cy)
                            cubicTo(cx - innerHalfW, cy - innerLen * 0.40f, cx - innerHalfW * 0.68f, cy - innerLen * 0.86f, cx, cy - innerLen)
                            cubicTo(cx + innerHalfW * 0.68f, cy - innerLen * 0.86f, cx + innerHalfW, cy - innerLen * 0.40f, cx, cy)
                            close()
                        }
                        drawPath(path, secondaryColor.copy(alpha = 0.26f + exp * 0.14f))
                    }
                }

                // 6. Soft translucent inner core
                val coreR = maxR * 0.43f
                drawCircle(coreBg, radius = coreR, center = Offset(cx, cy))
                drawCircle(primaryColor.copy(alpha = 0.55f), radius = coreR, center = Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (isPaused) "En pausa" else frame.phase.label,
                    color = labelInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${frame.remainingSeconds}",
                    color = primaryColor,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 32.sp,
                )
                // Subtle phase progress dots inside core
                if (totalPhases > 1) {
                    Spacer(Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(totalPhases) { idx ->
                            Box(
                                Modifier
                                    .size(if (idx == frame.phaseIndex) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx == frame.phaseIndex) primaryColor
                                        else labelInk.copy(alpha = 0.30f),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        // Gentle floating cue pill
        Surface(
            shape = CircleShape,
            color = if (darkBackdrop) Color(0xC2101C1B) else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.38f)),
        ) {
            Text(
                frame.phase.cue,
                Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                color = if (darkBackdrop) Color.White.copy(alpha = 0.94f) else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ZenSoundscapeMixerPanel(
    currentMix: Map<ZenSoundLayer, Float>,
    bowlChime: Boolean,
    hapticsOn: Boolean,
    onApplyMix: (Map<ZenSoundLayer, Float>) -> Unit,
    onToggleBowl: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xF2101A19),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Subtle bottom-sheet drag handle
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )

            // Header
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Paisaje sonoro",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Combina sonidos reales para crear tu refugio",
                        color = Color(0xFFAECBC0),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (currentMix.isNotEmpty()) {
                        TextButton(
                            onClick = { onApplyMix(emptyMap()) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("Silenciar", color = Color(0xFFFFB4A8), fontSize = 12.sp)
                        }
                    }
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = Color(0xFF3F9475),
                    ) {
                        Text(
                            "Listo",
                            Modifier.padding(horizontal = 15.dp, vertical = 7.dp),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // 1-Tap Presets Strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ZenSoundPreset.entries) { preset ->
                    val active = currentMix == preset.mix
                    Surface(
                        onClick = { onApplyMix(preset.mix) },
                        shape = CircleShape,
                        color = if (active) Color(0xFF2D725B) else Color.White.copy(alpha = 0.09f),
                        border = if (active) BorderStroke(1.dp, Color(0xFF9CEAC4)) else null,
                    ) {
                        Text(
                            "${preset.emoji} ${preset.label}",
                            Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            // Compact Glowing Sound Layer Cards (all 7 layers visible simultaneously, sheet hugs snugly!)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ZenSoundLayer.entries.forEach { layer ->
                    val vol = currentMix[layer] ?: 0f
                    val isOn = vol > 0.01f
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOn) Color(0xFF1A3A32) else Color.White.copy(alpha = 0.05f),
                        border = if (isOn) BorderStroke(1.dp, Color(0xFF6BC99E).copy(alpha = 0.50f)) else null,
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Surface(
                                onClick = {
                                    val next = currentMix.toMutableMap()
                                    if (isOn) next.remove(layer) else next[layer] = 0.65f
                                    onApplyMix(next)
                                },
                                shape = CircleShape,
                                color = if (isOn) Color(0xFF337C63) else Color.White.copy(alpha = 0.10f),
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(layer.emoji, fontSize = 15.sp)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        layer.label,
                                        color = if (isOn) Color.White else Color.White.copy(alpha = 0.72f),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isOn) FontWeight.Bold else FontWeight.Medium,
                                    )
                                    Text(
                                        if (isOn) "${(vol * 100).toInt()}%" else "Off",
                                        color = if (isOn) Color(0xFF9CEAC4) else Color.White.copy(alpha = 0.40f),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Slider(
                                    value = vol,
                                    onValueChange = { v ->
                                        val next = currentMix.toMutableMap()
                                        if (v <= 0.02f) next.remove(layer) else next[layer] = v
                                        onApplyMix(next)
                                    },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.height(20.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = if (isOn) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.55f),
                                        activeTrackColor = Color(0xFF429E7B),
                                        inactiveTrackColor = Color.White.copy(alpha = 0.15f),
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            // Compact Single-Row Sensory Cue Toggles (saves 70dp so more sounds stay visible!)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { onToggleBowl(!bowlChime) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = if (bowlChime) Color(0xFF245A4A) else Color.White.copy(alpha = 0.07f),
                    border = if (bowlChime) BorderStroke(1.dp, Color(0xFF9CEAC4)) else null,
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            if (bowlChime) "🔔 Cuenco · Sí" else "🔕 Cuenco · No",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                Surface(
                    onClick = { onToggleHaptics(!hapticsOn) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = if (hapticsOn) Color(0xFF245A4A) else Color.White.copy(alpha = 0.07f),
                    border = if (hapticsOn) BorderStroke(1.dp, Color(0xFF9CEAC4)) else null,
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            if (hapticsOn) "📳 Vibración · Sí" else "📳 Vibración · No",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalEyeIcon(
    crossed: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        val eyePath = Path().apply {
            moveTo(w * 0.08f, h * 0.50f)
            cubicTo(w * 0.28f, h * 0.18f, w * 0.72f, h * 0.18f, w * 0.92f, h * 0.50f)
            cubicTo(w * 0.72f, h * 0.82f, w * 0.28f, h * 0.82f, w * 0.08f, h * 0.50f)
            close()
        }
        drawPath(eyePath, color = tint, style = stroke)
        drawCircle(
            color = tint,
            radius = w * 0.15f,
            center = Offset(w * 0.50f, h * 0.50f),
        )
        if (crossed) {
            drawLine(
                color = tint,
                start = Offset(w * 0.16f, h * 0.84f),
                end = Offset(w * 0.84f, h * 0.16f),
                strokeWidth = 1.7.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
