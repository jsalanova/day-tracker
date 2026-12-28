package com.diaadia.app.logic

import com.diaadia.app.data.GoalType

enum class PlantStage(val threshold: Int) {
    SEED(0), SPROUT(1), LEAVES(3), STEM(5), BUD(7), OPENING(10), FLOWER(14),
    TWINS(21), BOUQUET(30), MEADOW(45), BUTTERFLY(60), SWARM(90), GOLDEN(180), STARRY(365)
}

data class Plant(val points: Int, val lost: Int = 0, val peak: Int = points) {
    val stage = PlantStage.entries.last { points >= it.threshold }
    val peakStage = PlantStage.entries.last { peak >= it.threshold }
    val peakLevel get() = peakStage.ordinal + 1
    val next = PlantStage.entries.getOrNull(stage.ordinal + 1)
    val progress = next?.let { (points - stage.threshold).toFloat() / (it.threshold - stage.threshold) } ?: 1f
}

fun HabitStats.plant(): Plant {
    val habit = progress.habit
    var points = 0
    var peak = 0
    var misses = 0
    var lost = 0
    fun score(met: Boolean) {
        if (met) {
            points++
            peak = maxOf(points, peak)
        } else if (++misses % 3 == 0 && points > 0) {
            points--
            lost++
        }
    }

    // Replay in order so a penalty at zero never consumes a later success.
    closedResults.forEach(::score)
    if (habit.goalType != GoalType.MAXIMUM && progress.met) score(true)
    return Plant(points, lost, peak)
}
