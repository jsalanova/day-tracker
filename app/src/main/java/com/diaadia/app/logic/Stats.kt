package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.Vacation
import com.diaadia.app.data.paused
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

private val milestones = listOf(1, 3, 7, 14, 21, 30, 60, 90, 100, 180, 365)

const val WINS_PER_SHIELD = 7
const val MAX_STORED_SHIELDS = 5

fun monday(day: Long) = LocalDate.ofEpochDay(day).with(DayOfWeek.MONDAY).toEpochDay()
fun monthStart(day: Long) = LocalDate.ofEpochDay(day).withDayOfMonth(1).toEpochDay()
fun nextMonthStart(monthStartDay: Long) = LocalDate.ofEpochDay(monthStartDay).plusMonths(1).toEpochDay()

enum class LimitState { MISSING, ZERO, BELOW, AT_LIMIT, OVER }

fun Habit.limitState(day: Long, count: Int?): LimitState = when {
    count == null -> LimitState.MISSING
    count == 0 -> LimitState.ZERO
    count < targetOn(day) -> LimitState.BELOW
    count == targetOn(day) -> LimitState.AT_LIMIT
    else -> LimitState.OVER
}

fun Habit.dayMet(day: Long, count: Int?): Boolean = count != null && when (goalType) {
    GoalType.MINIMUM -> count >= targetOn(day)
    GoalType.MAXIMUM -> count <= targetOn(day)
    GoalType.WEEKLY, GoalType.MONTHLY -> count > 0
}

enum class DayMark(val check: String, val heart: String) {
    MET("✓", "❤️"), MISSED("×", "💔"), NEUTRAL("·", "·");

    fun symbol(hearts: Boolean) = if (hearts) heart else check
}

fun Habit.dayMark(day: Long, count: Int?, today: Long): DayMark = when {
    count == null || day > today -> DayMark.NEUTRAL
    dayMet(day, count) -> DayMark.MET
    day == today || goalType == GoalType.WEEKLY || goalType == GoalType.MONTHLY -> DayMark.NEUTRAL
    else -> DayMark.MISSED
}

data class Progress(
    val habit: Habit,
    val day: Long,
    val todayCount: Int?,
    val value: Int,
    val skipped: Boolean = false,
    val frozen: Boolean = false,
    val compensatedWith: String = "",
) {
    val compensated: Boolean get() = compensatedWith.isNotBlank()
    val target = habit.targetOn(day)
    val met = when (habit.goalType) {
        GoalType.WEEKLY, GoalType.MONTHLY -> value >= target
        else -> !skipped && !frozen && (compensated || habit.dayMet(day, todayCount))
    }
    val exceeded = habit.goalType == GoalType.MAXIMUM && !skipped && !frozen && !compensated && todayCount != null && !met
    val doneToday = met || ((habit.goalType == GoalType.WEEKLY || habit.goalType == GoalType.MONTHLY) && (todayCount != null || compensated) && !skipped && !frozen)
    val needsReminder = !habit.isPausedOn(day) && habit.isScheduledOn(day) && !skipped && !frozen && !compensated &&
        !met && !exceeded && (todayCount == null || habit.goalType == GoalType.MINIMUM)
    val canConfirm = habit.goalType == GoalType.MAXIMUM && todayCount == null && !skipped && !frozen && !compensated
}

fun Habit.progress(
    counts: Map<Long, Int>,
    today: Long,
    skippedDays: Set<Long> = emptySet(),
    frozenDays: Set<Long> = emptySet(),
    compensatedDays: Map<Long, String> = emptyMap(),
): Progress {
    val skipped = today in skippedDays
    val frozen = today in frozenDays
    val compensatedWith = if (skipped || frozen) "" else compensatedDays[today].orEmpty()
    val count = if (skipped || frozen || compensatedWith.isNotBlank()) null else counts[today]
    val value = when (goalType) {
        GoalType.WEEKLY -> (monday(today)..today).count { dayMet(it, counts[it]) || it in compensatedDays }
        GoalType.MONTHLY -> (monthStart(today)..today).count { dayMet(it, counts[it]) || it in compensatedDays }
        else -> count ?: 0
    }
    return Progress(this, today, count, value, skipped, frozen, compensatedWith)
}

fun List<Entry>.countsFor(habit: Habit, today: Long) =
    filter {
        it.habitId == habit.id && it.day <= today && !it.skipped && !it.frozen &&
            it.compensatedWith.isBlank() &&
            !habit.isPausedOn(it.day) && habit.isScheduledOn(it.day)
    }.associate { it.day to it.count }

private fun Habit.hasEnoughDays(start: Long) = when (goalType) {
    GoalType.WEEKLY -> (start..start + 6).count { !isPausedOn(it) && isScheduledOn(it) } >= target
    GoalType.MONTHLY -> (start until nextMonthStart(start)).count { !isPausedOn(it) && isScheduledOn(it) } >= target
    else -> !isPausedOn(start) && isScheduledOn(start)
}

data class ChallengeStatus(
    val completedDays: Int,
    val targetDays: Int,
    val remainingDays: Int,
    val finished: Boolean,
    val won: Boolean,
)

data class HabitStats(
    val currentStreak: Int,
    val bestStreak: Int,
    val successes: Int,
    val assessed: Int,
    val counts: Map<Long, Int>,
    val progress: Progress,
    val vacations: List<Vacation> = emptyList(),
    val closedResults: List<Boolean> = emptyList(),
    val bestConfirmedStreak: Int = bestStreak,
    val tags: Map<Long, List<String>> = emptyMap(),
    val skippedDays: Set<Long> = emptySet(),
    val frozenDays: Set<Long> = emptySet(),
    val notes: Map<Long, String> = emptyMap(),
    val subtasksDone: Map<Long, List<Int>> = emptyMap(),
    val eventTimes: Map<Long, List<Int>> = emptyMap(),
    val durations: Map<Long, Int> = emptyMap(),
    val workoutNames: Map<Long, String> = emptyMap(),
    val workoutLogs: Map<Long, List<com.diaadia.app.data.ExerciseLog>> = emptyMap(),
    val compensatedDays: Map<Long, String> = emptyMap(),
) {
    val percent = if (assessed == 0) null else (100.0 * successes / assessed).roundToInt()
    val lastMilestone = milestones.lastOrNull { it <= currentStreak }
    val nextMilestone = milestones.firstOrNull { it > currentStreak }
    fun countOn(day: Long) = counts[day] ?: 0
    fun isDayMetOrCompensated(day: Long): Boolean = day in compensatedDays || progress.habit.dayMet(day, counts[day])
}

fun HabitStats.challengeStatus(today: Long): ChallengeStatus? {
    val habit = progress.habit
    if (habit.challengeDays <= 0 || habit.challengeStart <= 0L) return null
    val endExclusive = habit.challengeStart + habit.challengeDays
    val lastEvaluated = minOf(today, endExclusive - 1)
    var completed = 0
    if (lastEvaluated >= habit.challengeStart) {
        for (d in habit.challengeStart..lastEvaluated) {
            if (habit.dayMet(d, counts[d]) || d in compensatedDays) completed++
        }
    }
    val remaining = (endExclusive - today).coerceAtLeast(0L).toInt()
    val finished = today >= endExclusive || completed >= habit.challengeDays
    val won = completed >= habit.challengeDays
    return ChallengeStatus(completed, habit.challengeDays, remaining, finished, won)
}

fun Collection<HabitStats>.availableStreakShields(): Int {
    val earned = sumOf { it.successes } / WINS_PER_SHIELD
    val used = sumOf { it.frozenDays.size }
    return (earned - used).coerceIn(0, MAX_STORED_SHIELDS)
}

fun computeStats(habit: Habit, entries: List<Entry>, today: Long, vacations: List<Vacation> = emptyList()): HabitStats {
    val habitEntries = entries.filter { it.habitId == habit.id && it.day <= today }
    val skippedDays = habitEntries.filter { it.skipped && !vacations.paused(it.day) && !habit.isPausedOn(it.day) }.mapTo(HashSet()) { it.day }
    val frozenDays = habitEntries.filter { it.frozen && !vacations.paused(it.day) && !habit.isPausedOn(it.day) }.mapTo(HashSet()) { it.day }
    val compensatedDays = habitEntries
        .filter {
            it.compensatedWith.isNotBlank() && !it.skipped && !it.frozen &&
                !vacations.paused(it.day) && !habit.isPausedOn(it.day) && habit.isScheduledOn(it.day)
        }
        .associate { it.day to it.compensatedWith }
    val raw = habitEntries.countsFor(habit, today)
    val counts = raw.filterKeys { !vacations.paused(it) }
    val tags = habitEntries.filter { (it.day in counts || it.day in compensatedDays) && it.tags.isNotEmpty() }.associate { it.day to it.tags }
    val notes = habitEntries.filter { it.note.isNotBlank() && !vacations.paused(it.day) }.associate { it.day to it.note }
    val subtasksDone = habitEntries.filter { it.completedSubtasks.isNotEmpty() && !vacations.paused(it.day) }
        .associate { it.day to it.completedSubtasks }
    val eventTimes = habitEntries
        .filter { !it.skipped && !it.frozen && it.compensatedWith.isBlank() && it.eventTimes.isNotEmpty() && !vacations.paused(it.day) }
        .associate { it.day to it.eventTimes.sorted() }
    val durations = habitEntries
        .filter { !it.skipped && !it.frozen && it.compensatedWith.isBlank() && it.durationSeconds > 0 && !vacations.paused(it.day) }
        .associate { it.day to it.durationSeconds }
    val workoutNames = habitEntries
        .filter { !it.skipped && !it.frozen && it.compensatedWith.isBlank() && it.workoutName.isNotBlank() && !vacations.paused(it.day) }
        .associate { it.day to it.workoutName }
    val workoutLogs = habitEntries
        .filter { !it.skipped && !it.frozen && it.compensatedWith.isBlank() && it.workoutLogs.isNotEmpty() && !vacations.paused(it.day) }
        .associate { it.day to it.workoutLogs }
    val progress = habit.progress(counts, today, skippedDays, frozenDays, compensatedDays)

    val weekly = habit.goalType == GoalType.WEEKLY
    val monthly = habit.goalType == GoalType.MONTHLY
    val days = counts.filter { (day, count) -> habit.dayMet(day, count) }.keys + compensatedDays.keys
    val wins = when {
        weekly -> days.groupingBy(::monday).eachCount().filterValues { it >= habit.target }.keys
        monthly -> days.groupingBy(::monthStart).eachCount().filterValues { it >= habit.target }.keys
        else -> days
    }

    var run = 0
    var best = 0
    val earliestActivity = listOfNotNull(raw.keys.minOrNull(), compensatedDays.keys.minOrNull()).minOrNull()
    val first = minOf(habit.createdAt, earliestActivity ?: today, today)
    val results = mutableListOf<Boolean>()

    if (monthly) {
        val currentMonth = monthStart(today)
        var start = monthStart(first)
        while (start < currentMonth) {
            val end = nextMonthStart(start)
            val met = start in wins
            val hasPause = vacations.any { it.start < end && it.end >= start } ||
                (habit.pausedFrom > 0L && habit.pausedFrom < end && habit.pausedUntil >= start)
            if (met || (start >= first && habit.hasEnoughDays(start) && !hasPause)) {
                run = if (met) run + 1 else 0
                best = maxOf(best, run)
                results.add(met)
            }
            start = end
        }
    } else {
        val step = if (weekly) 7L else 1L
        val period = if (weekly) monday(today) else today
        for (start in (if (weekly) monday(first) else first) until period step step) {
            val met = start in wins
            val protectedDay = !weekly && (start in skippedDays || start in frozenDays)
            val pausedPeriod = vacations.any { it.start < start + step && it.end >= start } ||
                (habit.pausedFrom > 0L && habit.pausedFrom < start + step && habit.pausedUntil >= start)
            if (!met && (start < first || protectedDay || !habit.hasEnoughDays(start) || pausedPeriod)) continue
            run = if (met) run + 1 else 0
            best = maxOf(best, run)
            if (habit.goalType != GoalType.MAXIMUM || start in counts || start in compensatedDays) results.add(met)
        }
    }

    val current = when {
        progress.met -> run + 1
        progress.exceeded -> 0
        else -> run
    }
    val assessed = results.size + if (progress.met || progress.exceeded) 1 else 0
    val confirmed = if (habit.goalType == GoalType.MAXIMUM) best else maxOf(best, current)
    return HabitStats(
        currentStreak = current,
        bestStreak = maxOf(best, current),
        successes = wins.size,
        assessed = assessed,
        counts = counts,
        progress = progress,
        vacations = vacations,
        closedResults = results,
        bestConfirmedStreak = confirmed,
        tags = tags,
        skippedDays = skippedDays,
        frozenDays = frozenDays,
        notes = notes,
        subtasksDone = subtasksDone,
        eventTimes = eventTimes,
        durations = durations,
        workoutNames = workoutNames,
        workoutLogs = workoutLogs,
        compensatedDays = compensatedDays,
    )
}

data class PeriodScore(val wins: Int, val assessed: Int) {
    val percent = if (assessed == 0) null else (100.0 * wins / assessed).roundToInt()
}

data class Comparison(val recent: PeriodScore, val previous: PeriodScore) {
    val points: Int? get() {
        val now = recent.percent ?: return null
        return now - (previous.percent ?: return null)
    }
}

data class Periods(val previous: LongRange, val recent: LongRange)

fun quickPeriods(today: Long, longPeriod: Boolean, weekly: Boolean = false): Periods {
    val end = if (weekly) monday(today) else today
    val length = if (!longPeriod) 7L else if (weekly) 28L else 30L
    return Periods(end - 2 * length until end - length, end - length until end)
}

fun HabitStats.comparePeriods(today: Long, longPeriod: Boolean) =
    comparePeriods(quickPeriods(today, longPeriod, progress.habit.goalType == GoalType.WEEKLY))

fun HabitStats.comparePeriods(periods: Periods): Comparison {
    val habit = progress.habit
    val weekly = habit.goalType == GoalType.WEEKLY
    val monthly = habit.goalType == GoalType.MONTHLY
    val first = minOf(habit.createdAt, counts.keys.minOrNull() ?: progress.day)
    val stride = if (weekly) 7L else 1L

    fun score(range: LongRange): PeriodScore {
        if (monthly) {
            var assessed = 0
            var wins = 0
            val currentMonth = monthStart(progress.day)
            var m = monthStart(range.first)
            while (m <= range.last && m < currentMonth) {
                val end = nextMonthStart(m)
                if (end - 1 in range) {
                    val met = (m until end).count { habit.dayMet(it, counts[it]) || it in compensatedDays } >= habit.target
                    val pausedPeriod = vacations.any { it.start < end && it.end >= m } ||
                        (habit.pausedFrom > 0L && habit.pausedFrom < end && habit.pausedUntil >= m)
                    if (met || (m >= first && habit.hasEnoughDays(m) && !pausedPeriod)) {
                        if (met) wins++
                        assessed++
                    }
                }
                m = end
            }
            return PeriodScore(wins, assessed)
        }
        var assessed = 0
        var wins = 0
        val start = if (weekly) monday(range.first + 6) else range.first
        val last = minOf(range.last, progress.day - 1) - (stride - 1)
        for (day in start..last step stride) {
            if (weekly) {
                val met = habit.progress(counts, day + 6, compensatedDays = compensatedDays).met
                val pausedPeriod = vacations.any { it.start <= day + 6 && it.end >= day } ||
                    (habit.pausedFrom > 0L && habit.pausedFrom <= day + 6 && habit.pausedUntil >= day)
                if (!met && (day < first || !habit.hasEnoughDays(day) || pausedPeriod)) continue
                if (met) wins++
            } else {
                if (day < first || !habit.isScheduledOn(day) || habit.isPausedOn(day) || vacations.paused(day) ||
                    day in skippedDays || day in frozenDays || (habit.goalType == GoalType.MAXIMUM && day !in counts && day !in compensatedDays)
                ) continue
                if (habit.dayMet(day, counts[day]) || day in compensatedDays) wins++
            }
            assessed++
        }
        return PeriodScore(wins, assessed)
    }
    return Comparison(score(periods.recent), score(periods.previous))
}

data class Reduction(
    val recorded: Int,
    val total: Long,
    val zeros: Int,
    val overDays: Int,
    val excess: Long,
) {
    val average = if (recorded == 0) null else total.toDouble() / recorded
}

fun HabitStats.reduction(range: LongRange? = null): Reduction {
    val records = if (range == null) counts else counts.filterKeys { it in range }
    val over = records.map { (day, count) -> (count - progress.habit.targetOn(day)).coerceAtLeast(0) }
    return Reduction(records.size, records.values.sumOf { it.toLong() }, records.values.count { it == 0 },
        over.count { it > 0 }, over.sumOf { it.toLong() })
}

fun HabitStats.zeroStreak(): Int {
    var day = progress.day
    if (day !in counts) day--
    var total = 0
    while (vacations.paused(day) || progress.habit.isPausedOn(day) || !progress.habit.isScheduledOn(day) ||
        day in skippedDays || day in frozenDays || day in compensatedDays || counts[day] == 0
    ) {
        if (counts[day] == 0) total++
        day--
    }
    return total
}
