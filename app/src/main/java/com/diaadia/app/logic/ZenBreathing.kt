package com.diaadia.app.logic

import kotlin.math.PI
import kotlin.math.cos

enum class BreathPhaseKind {
    INHALE,
    INHALE_TOPUP,
    HOLD_FULL,
    EXHALE,
    HOLD_EMPTY,
}

data class BreathPhaseSpec(
    val kind: BreathPhaseKind,
    val durationMs: Long,
    val label: String,
    val cue: String,
)

enum class ZenBreathingTechnique(
    val emoji: String,
    val shortLabel: String,
    val title: String,
    val benefit: String,
    val phases: List<BreathPhaseSpec>,
) {
    CALM_46(
        emoji = "🌊",
        shortLabel = "Calma 4–6",
        title = "Calma rápida 4–6",
        benefit = "Exhalación larga para bajar pulsaciones y soltar ansiedad",
        phases = listOf(
            BreathPhaseSpec(BreathPhaseKind.INHALE, 4_000L, "Inhala", "Respira suave por la nariz"),
            BreathPhaseSpec(BreathPhaseKind.EXHALE, 6_000L, "Exhala", "Suelta despacio todo el aire"),
        ),
    ),
    RELAX_478(
        emoji = "🌙",
        shortLabel = "4–7–8",
        title = "Relajación profunda 4–7–8",
        benefit = "Calma el sistema nervioso antes de descansar o dormir",
        phases = listOf(
            BreathPhaseSpec(BreathPhaseKind.INHALE, 4_000L, "Inhala", "Llena suavemente el abdomen"),
            BreathPhaseSpec(BreathPhaseKind.HOLD_FULL, 7_000L, "Mantén", "Siente la calma sin forzar"),
            BreathPhaseSpec(BreathPhaseKind.EXHALE, 8_000L, "Exhala", "Vacía despacio y relaja hombros"),
        ),
    ),
    BOX_4444(
        emoji = "⬜",
        shortLabel = "Cuadrada",
        title = "Respiración cuadrada 4–4–4–4",
        benefit = "Equilibra mente y foco en momentos de estrés",
        phases = listOf(
            BreathPhaseSpec(BreathPhaseKind.INHALE, 4_000L, "Inhala", "Toma aire en cuatro tiempos"),
            BreathPhaseSpec(BreathPhaseKind.HOLD_FULL, 4_000L, "Mantén", "Sostén con suavidad"),
            BreathPhaseSpec(BreathPhaseKind.EXHALE, 4_000L, "Exhala", "Suelta con ritmo estable"),
            BreathPhaseSpec(BreathPhaseKind.HOLD_EMPTY, 4_000L, "Pausa", "Descansa en vacío suave"),
        ),
    ),
    SIGH_216(
        emoji = "✨",
        shortLabel = "Suspiro",
        title = "Suspiro fisiológico 2+1–6",
        benefit = "Doble inhalación + exhalación larga contra ansiedad aguda",
        phases = listOf(
            BreathPhaseSpec(BreathPhaseKind.INHALE, 2_000L, "Inhala", "Primera inhalación profunda"),
            BreathPhaseSpec(BreathPhaseKind.INHALE_TOPUP, 1_500L, "+ Un poco más", "Segunda inhalación corta por nariz"),
            BreathPhaseSpec(BreathPhaseKind.EXHALE, 6_500L, "Exhala largo", "Suspiro lento y liberador"),
        ),
    );

    val cycleMs: Long get() = phases.sumOf { it.durationMs }
}

data class BreathingFrame(
    val phaseIndex: Int,
    val phase: BreathPhaseSpec,
    val phaseProgress: Float,    // 0f..1f within current phase
    val remainingSeconds: Int,   // countdown seconds left in current phase (1..N)
    val expansion: Float,        // 0f (empty/contracted) .. 1f (full/expanded) with organic easing
    val cycleNumber: Int,
)

private fun easeInOutSine(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return (0.5 - 0.5 * cos(c * PI)).toFloat()
}

fun computeBreathingFrame(technique: ZenBreathingTechnique, elapsedMs: Long): BreathingFrame {
    val safeElapsed = elapsedMs.coerceAtLeast(0L)
    val cycleMs = technique.cycleMs.coerceAtLeast(1L)
    val cycleNum = (safeElapsed / cycleMs).toInt() + 1
    var cursor = safeElapsed % cycleMs

    var chosenIdx = 0
    var chosenPhase = technique.phases.first()
    for (i in technique.phases.indices) {
        val p = technique.phases[i]
        if (cursor < p.durationMs || i == technique.phases.lastIndex) {
            chosenIdx = i
            chosenPhase = p
            break
        }
        cursor -= p.durationMs
    }

    val dur = chosenPhase.durationMs.coerceAtLeast(1L)
    val progress = (cursor.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val remainingSec = (((dur - cursor) + 999L) / 1000L).toInt().coerceAtLeast(1)

    val hasTopUp = technique.phases.any { it.kind == BreathPhaseKind.INHALE_TOPUP }
    val expansion = when (chosenPhase.kind) {
        BreathPhaseKind.INHALE -> easeInOutSine(progress) * (if (hasTopUp) 0.78f else 1f)
        BreathPhaseKind.INHALE_TOPUP -> 0.78f + easeInOutSine(progress) * 0.22f
        BreathPhaseKind.HOLD_FULL -> 1f
        BreathPhaseKind.EXHALE -> 1f - easeInOutSine(progress)
        BreathPhaseKind.HOLD_EMPTY -> 0f
    }

    return BreathingFrame(
        phaseIndex = chosenIdx,
        phase = chosenPhase,
        phaseProgress = progress,
        remainingSeconds = remainingSec,
        expansion = expansion.coerceIn(0f, 1f),
        cycleNumber = cycleNum,
    )
}
