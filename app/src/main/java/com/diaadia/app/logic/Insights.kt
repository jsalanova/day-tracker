package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.paused
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs

val DEFAULT_CONTEXT_TAGS = listOf(
    "En casa", "Social", "Trabajo", "Estrés", "Cansancio", "Aburrimiento", "Celebración", "Rutina",
)

data class TagInsight(val tag: String, val days: Int, val met: Int, val average: Double)

fun List<Entry>.knownTags(): List<String> {
    val counts = LinkedHashMap<String, Int>()
    val labels = LinkedHashMap<String, String>()
    for (entry in this) {
        for (tag in entry.tags) {
            val key = tag.lowercase()
            counts[key] = (counts[key] ?: 0) + 1
            labels.putIfAbsent(key, tag)
        }
    }
    val used = counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { labels.getValue(it.key) })
        .map { labels.getValue(it.key) }
    val seen = used.mapTo(HashSet()) { it.lowercase() }
    return used + DEFAULT_CONTEXT_TAGS.filter { seen.add(it.lowercase()) }
}

fun HabitStats.contextSummary(range: LongRange): List<TagInsight> {
    val habit = progress.habit
    val grouped = LinkedHashMap<String, MutableList<Pair<Long, Int>>>()
    val labels = LinkedHashMap<String, String>()
    for ((day, dayTags) in tags) {
        if (day !in range) continue
        val count = counts[day] ?: continue
        for (tag in dayTags) {
            val key = tag.lowercase()
            labels.putIfAbsent(key, tag)
            grouped.getOrPut(key) { mutableListOf() }.add(day to count)
        }
    }
    return grouped.map { (key, records) ->
        val met = records.count { (day, count) -> habit.dayMet(day, count) }
        TagInsight(labels.getValue(key), records.size, met, records.map { it.second }.average())
    }.sortedWith(compareByDescending<TagInsight> { it.days }.thenBy { it.tag.lowercase() })
}

data class Spending(val days: Int, val cost: BigDecimal, val savings: BigDecimal?)

fun HabitStats.spending(range: LongRange): Spending? {
    val habit = progress.habit
    if (habit.cents == 0L) return null
    val records = counts.filterKeys { it in range }
    if (records.isEmpty()) return null
    val price = BigDecimal.valueOf(habit.cents, 2)
    val scale = BigDecimal.valueOf(habit.safeScale.toLong())
    val totalUnits = records.values.sumOf { it.toLong() }.toBigDecimal().divide(scale, 4, java.math.RoundingMode.HALF_UP)
    val reference = habit.reference.toLong() * records.size
    return Spending(
        records.size,
        (price * totalUnits).setScale(2, java.math.RoundingMode.HALF_UP),
        if (habit.reference > 0) (price * (reference.toBigDecimal() - totalUnits)).setScale(2, java.math.RoundingMode.HALF_UP) else null,
    )
}

const val MIN_SAMPLE = 5
data class WeekdayPattern(val weekday: DayOfWeek, val score: PeriodScore, val others: PeriodScore)

fun HabitStats.weekdayPattern(): WeekdayPattern? {
    val habit = progress.habit
    val start = maxOf(progress.day - 90, minOf(habit.createdAt, counts.keys.minOrNull() ?: progress.day))
    val days = (start until progress.day).filter {
        habit.weekdays.includes(it) && !vacations.paused(it) &&
            (habit.goalType != GoalType.MAXIMUM || it in counts)
    }
    val wins = days.count { habit.dayMet(it, counts[it]) }
    return days.groupBy { LocalDate.ofEpochDay(it).dayOfWeek }.mapNotNull { (weekday, group) ->
        if (group.size < MIN_SAMPLE || days.size - group.size < MIN_SAMPLE) return@mapNotNull null
        val successes = group.count { habit.dayMet(it, counts[it]) }
        WeekdayPattern(weekday, PeriodScore(successes, group.size),
            PeriodScore(wins - successes, days.size - group.size))
    }.maxByOrNull { abs(it.score.percent!! - it.others.percent!!) }
        ?.takeIf { abs(it.score.percent!! - it.others.percent!!) >= 15 }
}

fun HabitStats.longTrend(): Comparison? {
    val end = progress.day
    val result = comparePeriods(Periods(end - 90 until end - 45, end - 45 until end))
    return result.takeIf { it.previous.assessed >= MIN_SAMPLE && it.recent.assessed >= MIN_SAMPLE }
}
