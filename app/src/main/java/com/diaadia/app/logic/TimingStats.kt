package com.diaadia.app.logic

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class TimedEvent(val day: Long, val minuteOfDay: Int) {
    val epochMinute: Long get() = day * 1440L + minuteOfDay
}

data class DayPartBucket(
    val label: String,
    val shortLabel: String,
    val emoji: String,
    val range: IntRange,
    val count: Int,
    val percent: Int,
)

data class TimingSummary(
    val totalEvents: Int,
    val lastEvent: TimedEvent?,
    val minutesSinceLast: Long?,
    val averageGapMinutes: Long?,
    val sameDayAverageGapMinutes: Long?,
    val longestGapMinutes: Long?,
    val recentAverageGapMinutes: Long?,
    val previousAverageGapMinutes: Long?,
    val gapDeltaMinutes: Long?,
    val averageFirstMinuteOfDay: Int?,
    val recentFirstMinuteOfDay: Int?,
    val previousFirstMinuteOfDay: Int?,
    val firstTimeDeltaMinutes: Int?,
    val buckets: List<DayPartBucket>,
    val peakBucket: DayPartBucket?,
)

private data class BucketDef(
    val label: String,
    val shortLabel: String,
    val emoji: String,
    val range: IntRange,
)

private val DAY_PARTS = listOf(
    BucketDef("Madrugada (00–06)", "00–06", "🌙", 0 until 360),
    BucketDef("Mañana (06–12)", "06–12", "🌅", 360 until 720),
    BucketDef("Mediodía (12–16)", "12–16", "☀️", 720 until 960),
    BucketDef("Tarde (16–20)", "16–20", "🌇", 960 until 1200),
    BucketDef("Noche (20–24)", "20–24", "🌃", 1200 until 1440),
)

fun formatMinuteOfDay(minute: Int): String {
    val safe = minute.coerceIn(0, 1439)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

fun formatDurationMinutes(totalMinutes: Long): String {
    val safe = totalMinutes.coerceAtLeast(0L)
    if (safe < 60L) return "$safe min"
    val hours = safe / 60L
    val mins = safe % 60L
    if (hours < 24L) {
        return if (mins == 0L) "$hours h" else "$hours h $mins min"
    }
    val days = hours / 24L
    val remHours = hours % 24L
    val dayWord = if (days == 1L) "día" else "días"
    return if (remHours == 0L) "$days $dayWord" else "${days}d ${remHours}h"
}

fun formatSignedDuration(deltaMinutes: Long): String {
    val sign = if (deltaMinutes >= 0L) "+" else "−"
    return "$sign${formatDurationMinutes(abs(deltaMinutes))}"
}

fun HabitStats.timingSummary(nowDay: Long, nowMinute: Int): TimingSummary {
    val events = eventTimes.entries
        .filter { it.key <= nowDay }
        .sortedBy { it.key }
        .flatMap { (day, mins) ->
            mins.filter { it in 0..1439 }.sorted().map { TimedEvent(day, it) }
        }
        .filter { it.day < nowDay || it.minuteOfDay <= nowMinute }

    if (events.isEmpty()) {
        val emptyBuckets = DAY_PARTS.map { DayPartBucket(it.label, it.shortLabel, it.emoji, it.range, 0, 0) }
        return TimingSummary(
            totalEvents = 0,
            lastEvent = null,
            minutesSinceLast = null,
            averageGapMinutes = null,
            sameDayAverageGapMinutes = null,
            longestGapMinutes = null,
            recentAverageGapMinutes = null,
            previousAverageGapMinutes = null,
            gapDeltaMinutes = null,
            averageFirstMinuteOfDay = null,
            recentFirstMinuteOfDay = null,
            previousFirstMinuteOfDay = null,
            firstTimeDeltaMinutes = null,
            buckets = emptyBuckets,
            peakBucket = null,
        )
    }

    val nowEpochMinute = nowDay * 1440L + nowMinute.coerceIn(0, 1439)
    val lastEvent = events.last()
    val minutesSinceLast = (nowEpochMinute - lastEvent.epochMinute).coerceAtLeast(0L)

    data class Gap(val endDay: Long, val minutes: Long, val sameDay: Boolean)
    val gaps = events.zipWithNext().map { (a, b) ->
        Gap(
            endDay = b.day,
            minutes = (b.epochMinute - a.epochMinute).coerceAtLeast(0L),
            sameDay = a.day == b.day,
        )
    }

    val averageGap = if (gaps.isEmpty()) null else gaps.map { it.minutes }.average().roundToLong()
    val sameDayGaps = gaps.filter { it.sameDay }
    val sameDayAverageGap = if (sameDayGaps.isEmpty()) null else sameDayGaps.map { it.minutes }.average().roundToLong()

    val maxRecordedGap = gaps.maxOfOrNull { it.minutes }
    val longestGap = listOfNotNull(maxRecordedGap, minutesSinceLast).maxOrNull()

    val recentRange = (nowDay - 6)..nowDay
    val prevRange = (nowDay - 13)..(nowDay - 7)
    val recentGaps = gaps.filter { it.endDay in recentRange }
    val prevGaps = gaps.filter { it.endDay in prevRange }
    val recentAvgGap = if (recentGaps.isEmpty()) null else recentGaps.map { it.minutes }.average().roundToLong()
    val prevAvgGap = if (prevGaps.isEmpty()) null else prevGaps.map { it.minutes }.average().roundToLong()
    val gapDelta = if (recentAvgGap != null && prevAvgGap != null) recentAvgGap - prevAvgGap else null

    val firstPerDay = events.groupBy { it.day }.mapValues { (_, list) -> list.minOf { it.minuteOfDay } }
    val avgFirst = firstPerDay.values.average().roundToInt()
    val recentFirsts = firstPerDay.filterKeys { it in recentRange }.values
    val prevFirsts = firstPerDay.filterKeys { it in prevRange }.values
    val recentFirst = if (recentFirsts.isEmpty()) null else recentFirsts.average().roundToInt()
    val prevFirst = if (prevFirsts.isEmpty()) null else prevFirsts.average().roundToInt()
    val firstDelta = if (recentFirst != null && prevFirst != null) recentFirst - prevFirst else null

    val total = events.size
    val buckets = DAY_PARTS.map { def ->
        val count = events.count { it.minuteOfDay in def.range }
        val pct = (count * 100.0 / total).roundToInt()
        DayPartBucket(def.label, def.shortLabel, def.emoji, def.range, count, pct)
    }
    val peak = buckets.maxByOrNull { it.count }?.takeIf { it.count > 0 }

    return TimingSummary(
        totalEvents = total,
        lastEvent = lastEvent,
        minutesSinceLast = minutesSinceLast,
        averageGapMinutes = averageGap,
        sameDayAverageGapMinutes = sameDayAverageGap,
        longestGapMinutes = longestGap,
        recentAverageGapMinutes = recentAvgGap,
        previousAverageGapMinutes = prevAvgGap,
        gapDeltaMinutes = gapDelta,
        averageFirstMinuteOfDay = avgFirst,
        recentFirstMinuteOfDay = recentFirst,
        previousFirstMinuteOfDay = prevFirst,
        firstTimeDeltaMinutes = firstDelta,
        buckets = buckets,
        peakBucket = peak,
    )
}

data class TimingPeriodMetrics(
    val events: Int,
    val averageGapMinutes: Long?,
    val sameDayAverageGapMinutes: Long?,
    val longestGapMinutes: Long?,
    val averageFirstMinuteOfDay: Int?,
    val peakBucket: DayPartBucket?,
)

fun HabitStats.timingInRange(range: LongRange): TimingPeriodMetrics {
    if (range.isEmpty()) return TimingPeriodMetrics(0, null, null, null, null, null)
    val allEvents = eventTimes.entries
        .filter { it.key <= range.last }
        .sortedBy { it.key }
        .flatMap { (day, mins) ->
            mins.filter { it in 0..1439 }.sorted().map { TimedEvent(day, it) }
        }
    val inRange = allEvents.filter { it.day in range }
    if (inRange.isEmpty()) return TimingPeriodMetrics(0, null, null, null, null, null)

    data class Gap(val minutes: Long, val sameDay: Boolean)
    val gaps = allEvents.zipWithNext()
        .filter { (_, b) -> b.day in range }
        .map { (a, b) -> Gap((b.epochMinute - a.epochMinute).coerceAtLeast(0L), a.day == b.day) }

    val avgGap = if (gaps.isEmpty()) null else gaps.map { it.minutes }.average().roundToLong()
    val sameDayGaps = gaps.filter { it.sameDay }
    val sameDayAvg = if (sameDayGaps.isEmpty()) null else sameDayGaps.map { it.minutes }.average().roundToLong()
    val longestGap = gaps.maxOfOrNull { it.minutes }

    val firstPerDay = inRange.groupBy { it.day }.mapValues { (_, list) -> list.minOf { it.minuteOfDay } }
    val avgFirst = firstPerDay.values.average().roundToInt()

    val total = inRange.size
    val peak = DAY_PARTS.map { def ->
        val count = inRange.count { it.minuteOfDay in def.range }
        val pct = (count * 100.0 / total).roundToInt()
        DayPartBucket(def.label, def.shortLabel, def.emoji, def.range, count, pct)
    }.maxByOrNull { it.count }?.takeIf { it.count > 0 }

    return TimingPeriodMetrics(
        events = total,
        averageGapMinutes = avgGap,
        sameDayAverageGapMinutes = sameDayAvg,
        longestGapMinutes = longestGap,
        averageFirstMinuteOfDay = avgFirst,
        peakBucket = peak,
    )
}
