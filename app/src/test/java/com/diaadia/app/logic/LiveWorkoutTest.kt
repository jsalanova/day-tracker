package com.diaadia.app.logic

import com.diaadia.app.data.ExercisePlan
import com.diaadia.app.data.WorkoutPlan
import org.junit.Assert.*
import org.junit.Test

class LiveWorkoutTest {

    @Test
    fun intervalFrameTransitionsCleanlyAcrossWorkRestAndFinish() {
        // Tabata: 20s work, 10s rest, 3 rounds -> total = 20+10+20+10+20 = 80s
        val f0 = computeIntervalFrame(20, 10, 3, 0)
        assertEquals(IntervalPhase.WORK, f0.phase)
        assertEquals(1, f0.round)
        assertEquals(20, f0.remainingInPhaseSec)
        assertEquals(80, f0.totalDurationSec)

        val fRest = computeIntervalFrame(20, 10, 3, 25)
        assertEquals(IntervalPhase.REST, fRest.phase)
        assertEquals(1, fRest.round)
        assertEquals(5, fRest.remainingInPhaseSec)

        val fRound2 = computeIntervalFrame(20, 10, 3, 30)
        assertEquals(IntervalPhase.WORK, fRound2.phase)
        assertEquals(2, fRound2.round)
        assertEquals(20, fRound2.remainingInPhaseSec)

        val fLastSec = computeIntervalFrame(20, 10, 3, 79)
        assertEquals(IntervalPhase.WORK, fLastSec.phase)
        assertEquals(3, fLastSec.round)
        assertEquals(1, fLastSec.remainingInPhaseSec)

        val fDone = computeIntervalFrame(20, 10, 3, 80)
        assertEquals(IntervalPhase.FINISHED, fDone.phase)
        assertEquals(0, fDone.remainingInPhaseSec)
    }

    @Test
    fun liveStrengthVolumeAndSummaryRespectDoneSetsAndTimedExercises() {
        val exercises = listOf(
            LiveExerciseState(
                name = "Press banca",
                isTimed = false,
                sets = listOf(
                    LiveSetState(reps = 8, weightTenths = 400, done = true),  // 320 kg
                    LiveSetState(reps = 8, weightTenths = 450, done = true),  // 360 kg
                    LiveSetState(reps = 6, weightTenths = 450, done = false), // skipped
                ),
            ),
            LiveExerciseState(
                name = "Plancha",
                isTimed = true,
                sets = listOf(
                    LiveSetState(reps = 45, weightTenths = 0, done = true),
                    LiveSetState(reps = 45, weightTenths = 0, done = true),
                ),
            ),
        )
        assertEquals(680L, computeLiveVolumeKg(exercises))

        val logs = summarizeLiveExercisesToLogs(exercises)
        assertEquals(2, logs.size)
        assertTrue(logs[0].done)
        assertEquals(2, logs[0].sets)
        assertEquals(8, logs[0].reps)
        assertEquals(450, logs[0].weightTenths)
        assertFalse(logs[0].isTimed)

        assertTrue(logs[1].done)
        assertEquals(2, logs[1].sets)
        assertEquals(45, logs[1].reps)
        assertTrue(logs[1].isTimed)
    }

    @Test
    fun composeWorkoutNoteFormatsEffortLapsAndUserNote() {
        val laps = listOf(
            CardioLap(1, 300, 10, 300, 10),
            CardioLap(2, 595, 20, 295, 10),
        )
        val note = composeWorkoutNote("Buenas sensaciones", WorkoutEffort.MODERATE, laps, scale = 10, unit = "km")
        assertTrue(note.contains("Moderado"))
        assertTrue(note.contains("V1 05:00"))
        assertTrue(note.contains("V2 04:55"))
        assertTrue(note.contains("Buenas sensaciones"))
    }
}
