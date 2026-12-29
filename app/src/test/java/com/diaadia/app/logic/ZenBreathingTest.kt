package com.diaadia.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenBreathingTest {
    @Test
    fun calm46ExpandsOnInhaleAndContractsOnExhale() {
        val start = computeBreathingFrame(ZenBreathingTechnique.CALM_46, 0L)
        val midIn = computeBreathingFrame(ZenBreathingTechnique.CALM_46, 2_000L)
        val peak = computeBreathingFrame(ZenBreathingTechnique.CALM_46, 3_999L)
        val midEx = computeBreathingFrame(ZenBreathingTechnique.CALM_46, 7_000L)
        val end = computeBreathingFrame(ZenBreathingTechnique.CALM_46, 9_999L)

        assertEquals(BreathPhaseKind.INHALE, start.phase.kind)
        assertEquals(4, start.remainingSeconds)
        assertTrue(midIn.expansion in 0.45f..0.55f)
        assertTrue(peak.expansion > 0.98f)
        assertEquals(BreathPhaseKind.EXHALE, midEx.phase.kind)
        assertTrue(midEx.expansion in 0.45f..0.55f)
        assertTrue(end.expansion < 0.02f)
    }

    @Test
    fun physiologicalSighHasDoubleInhaleAndLongExhale() {
        val first = computeBreathingFrame(ZenBreathingTechnique.SIGH_216, 1_900L)
        val topUp = computeBreathingFrame(ZenBreathingTechnique.SIGH_216, 2_750L)
        val exhale = computeBreathingFrame(ZenBreathingTechnique.SIGH_216, 4_000L)

        assertEquals(BreathPhaseKind.INHALE, first.phase.kind)
        assertTrue(first.expansion <= 0.79f)
        assertEquals(BreathPhaseKind.INHALE_TOPUP, topUp.phase.kind)
        assertTrue(topUp.expansion > 0.85f)
        assertEquals(BreathPhaseKind.EXHALE, exhale.phase.kind)
    }

    @Test
    fun relax478CyclesCleanlyAcrossPeriods() {
        val cycleMs = ZenBreathingTechnique.RELAX_478.cycleMs
        assertEquals(19_000L, cycleMs)
        val hold = computeBreathingFrame(ZenBreathingTechnique.RELAX_478, 6_000L)
        assertEquals(BreathPhaseKind.HOLD_FULL, hold.phase.kind)
        assertEquals(1f, hold.expansion, 0.001f)

        val secondCycle = computeBreathingFrame(ZenBreathingTechnique.RELAX_478, cycleMs + 500L)
        assertEquals(2, secondCycle.cycleNumber)
        assertEquals(BreathPhaseKind.INHALE, secondCycle.phase.kind)
    }
}
