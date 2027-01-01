package com.diaadia.app.logic

import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.Mood
import com.diaadia.app.data.normalizeTag
import java.text.Normalizer

private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

val DEFAULT_RANDOM_ACTIVITY_SUGGESTIONS = listOf(
    "Pádel",
    "Caminata",
    "Cine",
    "Cena fuera",
    "Bici",
    "Playa",
    "Cocinar",
    "Concierto",
)

fun normalizeLifeKey(raw: String): String {
    val clean = normalizeTag(raw).lowercase()
    if (clean.isEmpty()) return ""
    return Normalizer.normalize(clean, Normalizer.Form.NFD).replace(DIACRITICS_REGEX, "")
}

fun splitLifeInputs(raw: String): List<String> =
    raw.split(',', ';', '\n').mapNotNull { chunk ->
        val clean = normalizeTag(chunk)
        clean.takeIf { it.isNotEmpty() }
    }

data class LifeLogDayRecord(
    val day: Long,
    val mood: Mood?,
    val note: String,
    val otherPeople: List<String>,
    val otherActivities: List<String>,
)

data class LifeLogItemStat(
    val label: String,
    val count: Int,
    val lastDay: Long,
    val daysAgo: Int,
    val averageMood: Double?,
    val moodSamples: Int,
    val records: List<LifeLogDayRecord>,
)

data class LifeLogSummary(
    val people: List<LifeLogItemStat>,
    val activities: List<LifeLogItemStat>,
    val knownPeople: List<String>,
    val knownActivities: List<String>,
    val daysWithPeople: Int,
    val daysWithActivities: Int,
    val totalPeopleMentions: Int,
    val totalActivityMentions: Int,
) {
    val isEmpty: Boolean get() = people.isEmpty() && activities.isEmpty()
}

private fun aggregateItems(
    entries: List<JournalEntry>,
    today: Long,
    selector: (JournalEntry) -> List<String>,
    isPeople: Boolean,
): List<LifeLogItemStat> {
    data class Bucket(
        var label: String,
        var lastDay: Long,
        val records: MutableList<LifeLogDayRecord> = mutableListOf(),
    )

    val buckets = LinkedHashMap<String, Bucket>()
    val sorted = entries.sortedByDescending { it.day }
    for (entry in sorted) {
        val seenOnDay = HashSet<String>()
        val items = selector(entry)
        for (raw in items) {
            val clean = normalizeTag(raw)
            val key = normalizeLifeKey(clean)
            if (key.isEmpty() || !seenOnDay.add(key)) continue
            val bucket = buckets.getOrPut(key) { Bucket(label = clean, lastDay = entry.day) }
            if (entry.day > bucket.lastDay) {
                bucket.lastDay = entry.day
                bucket.label = clean
            }
            val otherPeople = if (isPeople) entry.people.filterNot { normalizeLifeKey(it) == key } else entry.people
            val otherActivities = if (!isPeople) entry.activities.filterNot { normalizeLifeKey(it) == key } else entry.activities
            bucket.records.add(
                LifeLogDayRecord(
                    day = entry.day,
                    mood = entry.mood,
                    note = entry.note,
                    otherPeople = otherPeople,
                    otherActivities = otherActivities,
                )
            )
        }
    }

    return buckets.values
        .map { b ->
            val moodScores = b.records.mapNotNull { it.mood?.ordinal?.plus(1) }
            LifeLogItemStat(
                label = b.label,
                count = b.records.size,
                lastDay = b.lastDay,
                daysAgo = (today - b.lastDay).coerceAtLeast(0L).toInt(),
                averageMood = moodScores.takeIf { it.isNotEmpty() }?.average(),
                moodSamples = moodScores.size,
                records = b.records.sortedByDescending { it.day },
            )
        }
        .sortedWith(
            compareByDescending<LifeLogItemStat> { it.count }
                .thenByDescending { it.lastDay }
                .thenBy { it.label.lowercase() }
        )
}

fun computeLifeLogStats(
    entries: List<JournalEntry>,
    today: Long,
    periodDays: Int? = null,
): LifeLogSummary {
    val validAll = entries.filter { it.day <= today }
    val allPeople = aggregateItems(validAll, today, { it.people }, isPeople = true)
    val allActivities = aggregateItems(validAll, today, { it.activities }, isPeople = false)

    val inPeriod = if (periodDays != null && periodDays > 0) {
        val start = today - periodDays.toLong() + 1L
        validAll.filter { it.day >= start }
    } else {
        validAll
    }

    val periodPeople = if (periodDays == null) allPeople else aggregateItems(inPeriod, today, { it.people }, isPeople = true)
    val periodActivities = if (periodDays == null) allActivities else aggregateItems(inPeriod, today, { it.activities }, isPeople = false)

    return LifeLogSummary(
        people = periodPeople,
        activities = periodActivities,
        knownPeople = allPeople.map { it.label },
        knownActivities = allActivities.map { it.label },
        daysWithPeople = inPeriod.count { it.people.isNotEmpty() },
        daysWithActivities = inPeriod.count { it.activities.isNotEmpty() },
        totalPeopleMentions = periodPeople.sumOf { it.count },
        totalActivityMentions = periodActivities.sumOf { it.count },
    )
}

fun formatDaysAgoEs(daysAgo: Int): String = when {
    daysAgo <= 0 -> "Hoy"
    daysAgo == 1 -> "Ayer"
    daysAgo < 30 -> "Hace $daysAgo días"
    daysAgo < 60 -> "Hace 1 mes"
    else -> "Hace ${daysAgo / 30} meses"
}
