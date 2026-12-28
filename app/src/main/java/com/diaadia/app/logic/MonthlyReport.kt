package com.diaadia.app.logic

import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Mood
import com.diaadia.app.data.Vacation
import java.math.BigDecimal
import java.time.YearMonth
import kotlin.math.roundToInt

data class HabitMonthlyRow(
    val emoji: String,
    val name: String,
    val groupName: String,
    val color: Long,
    val weekly: Boolean,
    val score: PeriodScore,
    val totalCount: Long,
    val unit: String,
    val spending: Spending?,
    val timing: TimingPeriodMetrics? = null,
    val decimalScale: Int = 1,
)

data class MonthlyReport(
    val month: YearMonth,
    val totalActiveDays: Int,
    val fullDays: Int,
    val partialDays: Int,
    val overallPercent: Int?,
    val rows: List<HabitMonthlyRow>,
    val moodCounts: Map<Mood, Int>,
    val totalSpent: BigDecimal,
    val totalSaved: BigDecimal?,
)

fun buildMonthlyReport(
    month: YearMonth,
    today: Long,
    stats: Collection<HabitStats>,
    moods: Map<Long, Mood>,
    vacations: List<Vacation>,
): MonthlyReport {
    val firstDay = month.atDay(1).toEpochDay()
    val lastDay = minOf(month.atEndOfMonth().toEpochDay(), today)
    if (lastDay < firstDay) {
        return MonthlyReport(month, 0, 0, 0, null, emptyList(), emptyMap(), BigDecimal.ZERO, null)
    }

    val days = (firstDay..lastDay).map { globalDay(it, stats, moods, vacations) }
    val summary = globalMonthSummary(days)
    val activeDays = days.count { !it.paused && it.activeCount > 0 }
    val partialDays = days.count { !it.paused && it.activeCount > 0 && it.metCount in 1 until it.activeCount }

    var totalMet = 0
    var totalAssessed = 0
    val range = firstDay..lastDay
    val rows = stats.mapNotNull { item ->
        val habit = item.progress.habit
        val habitStart = minOf(habit.createdAt, item.counts.keys.minOrNull() ?: habit.createdAt)
        if (habitStart > lastDay) return@mapNotNull null
        val weekly = habit.goalType == GoalType.WEEKLY
        // Assign closed weeks to the month containing their Sunday.
        val periods = if (weekly) (firstDay - 6)..lastDay else range
        val closed = item.comparePeriods(Periods(LongRange.EMPTY, periods)).recent
        val current = item.progress
        val score = if (current.day in range && (current.met || current.exceeded)) {
            PeriodScore(closed.wins + if (current.met) 1 else 0, closed.assessed + 1)
        } else closed
        totalMet += score.wins
        totalAssessed += score.assessed
        HabitMonthlyRow(
            emoji = habit.emoji,
            name = habit.name,
            groupName = habit.groupName,
            color = habit.color,
            weekly = weekly,
            score = score,
            totalCount = range.sumOf { item.countOn(it).toLong() },
            unit = habit.unit,
            spending = item.spending(range),
            timing = item.timingInRange(range).takeIf { it.events > 0 },
            decimalScale = habit.safeScale,
        )
    }

    val moodCounts = moods.filterKeys { it in firstDay..lastDay }
        .values
        .groupingBy { it }
        .eachCount()

    return MonthlyReport(
        month = month,
        totalActiveDays = activeDays,
        fullDays = summary.perfectDays,
        partialDays = partialDays,
        overallPercent = if (totalAssessed == 0) null else (totalMet * 100.0 / totalAssessed).roundToInt(),
        rows = rows,
        moodCounts = moodCounts,
        totalSpent = rows.sumOf { it.spending?.cost ?: BigDecimal.ZERO },
        totalSaved = rows.mapNotNull { it.spending?.savings }.reduceOrNull(BigDecimal::add),
    )
}
