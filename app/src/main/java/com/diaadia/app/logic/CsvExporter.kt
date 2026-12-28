package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.Habit
import com.diaadia.app.data.JournalEntry
import java.io.OutputStream
import java.time.LocalDate

object CsvExporter {
    fun fileName(today: Long = LocalDate.now().toEpochDay()): String =
        "Dia-a-Dia-${LocalDate.ofEpochDay(today)}.csv"

    fun write(
        habits: List<Habit>,
        entries: List<Entry>,
        journal: List<JournalEntry>,
        output: OutputStream,
    ) {
        val habitById = habits.associateBy { it.id }
        val sb = StringBuilder()
        // UTF-8 BOM so Excel opens Spanish accents and emojis cleanly
        sb.append('\uFEFF')
        sb.appendLine("tipo,fecha,habito,grupo,momento,objetivo_tipo,cantidad,meta,unidad,cumplido,saltado,escudo,etiquetas,nota,animo,horas,duracion_seg,rutina")

        entries.sortedWith(compareByDescending<Entry> { it.day }.thenBy { it.habitId }).forEach { entry ->
            val habit = habitById[entry.habitId] ?: return@forEach
            val date = LocalDate.ofEpochDay(entry.day).toString()
            val target = habit.targetOn(entry.day)
            val met = !entry.skipped && !entry.frozen && habit.dayMet(entry.day, entry.count)
            val timesText = entry.eventTimes.joinToString("; ") { "%02d:%02d".format(it / 60, it % 60) }
            val workoutText = if (entry.workoutName.isBlank() && entry.workoutLogs.isEmpty()) "" else {
                val ex = entry.workoutLogs.filter { it.done }.joinToString("; ") { log ->
                    val w = if (log.weightTenths > 0) " @ ${com.diaadia.app.data.formatScaled(log.weightTenths, 10)}kg" else ""
                    "${log.name} ${log.sets}x${log.reps}$w"
                }
                listOf(entry.workoutName, ex).filter { it.isNotBlank() }.joinToString(": ")
            }
            sb.appendLine(
                listOf(
                    "habito",
                    date,
                    habit.name,
                    habit.groupName,
                    habit.timeOfDay.label,
                    habit.goalType.name,
                    if (entry.skipped || entry.frozen) "" else habit.formatAmount(entry.count),
                    habit.formatAmount(target),
                    habit.unit,
                    if (met) "si" else "no",
                    if (entry.skipped) "si" else "no",
                    if (entry.frozen) "si" else "no",
                    entry.tags.joinToString("; "),
                    entry.note,
                    "",
                    timesText,
                    if (entry.durationSeconds > 0) entry.durationSeconds.toString() else "",
                    workoutText,
                ).joinToString(",") { escape(it) }
            )
        }

        journal.sortedByDescending { it.day }.forEach { j ->
            sb.appendLine(
                listOf(
                    "diario",
                    LocalDate.ofEpochDay(j.day).toString(),
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    j.note,
                    j.mood?.name.orEmpty(),
                    "",
                    "",
                    "",
                ).joinToString(",") { escape(it) }
            )
        }

        output.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    private fun escape(raw: String): String {
        val clean = raw.replace("\r\n", " ").replace('\n', ' ')
        return if (clean.any { it == ',' || it == '"' }) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else clean
    }
}
