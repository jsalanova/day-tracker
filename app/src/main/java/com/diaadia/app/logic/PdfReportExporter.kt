package com.diaadia.app.logic

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.diaadia.app.data.Mood
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object PdfReportExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es"))
    private val dateFmt = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es"))

    fun fileName(report: MonthlyReport): String =
        "DiaADia_${report.month.year}_${"%02d".format(report.month.monthValue)}.pdf"

    fun write(report: MonthlyReport, output: OutputStream) {
        val doc = PdfDocument()
        try {
            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = drawHeader(canvas, report)
            y = drawKpis(canvas, report, y)
            y = drawSectionTitle(canvas, "Resumen por hábito", y + 10f)

            if (report.rows.isEmpty()) {
                val emptyPaint = paint(11f, Color.parseColor("#6B7280"))
                canvas.drawText("No hay hábitos registrados en este mes.", MARGIN, y + 16f, emptyPaint)
                y += 32f
            } else {
                for (row in report.rows) {
                    val rowHeight = if (row.timing != null) 70f else 56f
                    if (y + rowHeight > PAGE_HEIGHT - 54f) {
                        drawFooter(canvas, pageNumber)
                        doc.finishPage(page)
                        pageNumber++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                        canvas = page.canvas
                        y = MARGIN + 10f
                        y = drawSectionTitle(canvas, "Resumen por hábito (cont.)", y)
                    }
                    y = drawHabitRow(canvas, row, y)
                }
            }

            if (report.moodCounts.isNotEmpty()) {
                val needed = 36f + report.moodCounts.size * 24f
                if (y + needed > PAGE_HEIGHT - 54f) {
                    drawFooter(canvas, pageNumber)
                    doc.finishPage(page)
                    pageNumber++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN + 10f
                }
                y = drawSectionTitle(canvas, "Estado de ánimo del mes", y + 12f)
                drawMoodSection(canvas, report.moodCounts, y)
            }

            drawFooter(canvas, pageNumber)
            doc.finishPage(page)
            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }

    fun createShareableUri(context: Context, report: MonthlyReport): Uri {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File.createTempFile(fileName(report).removeSuffix(".pdf") + "_", ".pdf", dir)
        file.outputStream().use { write(report, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun drawHeader(canvas: Canvas, report: MonthlyReport): Float {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EDF5F2") }
        canvas.drawRoundRect(RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 92f), 16f, 16f, bg)

        val monthTitle = report.month.format(monthFmt).replaceFirstChar { it.uppercase() }
        canvas.drawText("Día a Día · Informe mensual", MARGIN + 18f, MARGIN + 30f,
            paint(18f, Color.parseColor("#1D4D42"), bold = true))
        canvas.drawText(monthTitle, MARGIN + 18f, MARGIN + 52f,
            paint(13f, Color.parseColor("#2E7D6B"), bold = true))
        val quote = quoteFor(report.month.atDay(1).toEpochDay())
        canvas.drawText(trimToWidth(quote, paint(9.5f, Color.parseColor("#52606D")), CONTENT_WIDTH - 36f),
            MARGIN + 18f, MARGIN + 72f, paint(9.5f, Color.parseColor("#52606D")))

        val generated = "Generado el ${LocalDate.now().format(dateFmt)}"
        val genPaint = paint(8.5f, Color.parseColor("#6B7280")).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(generated, PAGE_WIDTH - MARGIN - 16f, MARGIN + 28f, genPaint)

        return MARGIN + 108f
    }

    private fun drawKpis(canvas: Canvas, report: MonthlyReport, top: Float): Float {
        val gap = 10f
        val cardWidth = (CONTENT_WIDTH - gap * 2) / 3f
        val cardHeight = 64f
        val hasMoney = report.rows.any { it.spending != null }
        val thirdLabel = when {
            report.totalSaved != null -> "Balance estimado"
            hasMoney -> "Gasto registrado"
            else -> "Hábitos en informe"
        }
        val thirdValue = if (hasMoney) formatEuros(report.totalSaved ?: report.totalSpent) else "${report.rows.size}"

        val cards = listOf(
            "Cumplimiento global" to (report.overallPercent?.let { "$it %" } ?: "—"),
            "Días completos" to "${report.fullDays} de ${report.totalActiveDays}",
            thirdLabel to thirdValue,
        )
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F7F8FA") }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        cards.forEachIndexed { idx, (label, value) ->
            val left = MARGIN + idx * (cardWidth + gap)
            val rect = RectF(left, top, left + cardWidth, top + cardHeight)
            canvas.drawRoundRect(rect, 12f, 12f, fill)
            canvas.drawRoundRect(rect, 12f, 12f, stroke)
            canvas.drawText(label, left + 12f, top + 22f, paint(9.5f, Color.parseColor("#64748B")))
            val valuePaint = paint(16f, Color.parseColor("#1E293B"), bold = true)
            canvas.drawText(trimToWidth(value, valuePaint, cardWidth - 24f), left + 12f, top + 46f, valuePaint)
        }
        return top + cardHeight + 14f
    }

    private fun drawSectionTitle(canvas: Canvas, title: String, top: Float): Float {
        canvas.drawText(title, MARGIN, top + 14f, paint(13f, Color.parseColor("#1E293B"), bold = true))
        val line = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 1f }
        canvas.drawLine(MARGIN, top + 22f, PAGE_WIDTH - MARGIN, top + 22f, line)
        return top + 30f
    }

    private fun drawHabitRow(canvas: Canvas, row: HabitMonthlyRow, top: Float): Float {
        val accent = Color.rgb(
            ((row.color shr 16) and 0xFF).toInt(),
            ((row.color shr 8) and 0xFF).toInt(),
            (row.color and 0xFF).toInt(),
        )
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(MARGIN + 6f, top + 12f, 5f, dotPaint)

        val title = if (row.groupName.isBlank()) "${row.emoji} ${row.name}" else "${row.emoji} ${row.name} · ${row.groupName}"
        canvas.drawText(trimToWidth(title, paint(11f, Color.parseColor("#1E293B"), bold = true), 310f),
            MARGIN + 18f, top + 16f, paint(11f, Color.parseColor("#1E293B"), bold = true))

        val pctText = row.score.percent?.let { "$it %" } ?: "—"
        val rightPaint = paint(11f, Color.parseColor("#1E293B"), bold = true).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(pctText, PAGE_WIDTH - MARGIN, top + 16f, rightPaint)

        val barTop = top + 24f
        val barWidth = CONTENT_WIDTH - 18f
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E5E7EB") }
        canvas.drawRoundRect(RectF(MARGIN + 18f, barTop, MARGIN + 18f + barWidth, barTop + 7f), 4f, 4f, track)
        val fillFraction = (row.score.percent ?: 0).coerceIn(0, 100) / 100f
        if (fillFraction > 0f) {
            canvas.drawRoundRect(RectF(MARGIN + 18f, barTop, MARGIN + 18f + barWidth * fillFraction, barTop + 7f), 4f, 4f, dotPaint)
        }

        val detail = buildList {
            val unit = if (row.weekly) "semanas" else "días"
            add(if (row.score.assessed == 0) "Sin evaluar" else
                "${row.score.wins} de ${row.score.assessed} ${if (row.score.assessed == 1) unit.dropLast(1) else unit}")
            val unitSuffix = if (row.unit.isBlank()) "" else " ${row.unit}"
            add("Total: ${com.diaadia.app.data.formatScaled(row.totalCount, row.decimalScale)}$unitSuffix")
            row.spending?.let { add("Gasto: ${formatEuros(it.cost)}") }
        }.joinToString(" · ")
        canvas.drawText(trimToWidth(detail, paint(8.8f, Color.parseColor("#64748B")), CONTENT_WIDTH - 18f),
            MARGIN + 18f, barTop + 21f, paint(8.8f, Color.parseColor("#64748B")))

        val timing = row.timing
        if (timing != null) {
            val timingLine = buildList {
                timing.averageGapMinutes?.let { add("Aguante medio: ${formatDurationMinutes(it)}") }
                timing.averageFirstMinuteOfDay?.let { add("1.ª hora: ${formatMinuteOfDay(it)}") }
                timing.peakBucket?.let { add("Franja pico: ${it.shortLabel} (${it.percent}%)") }
            }.joinToString(" · ")
            if (timingLine.isNotEmpty()) {
                canvas.drawText(
                    trimToWidth("Ritmo: $timingLine", paint(8.5f, Color.parseColor("#2E7D6B")), CONTENT_WIDTH - 18f),
                    MARGIN + 18f,
                    barTop + 35f,
                    paint(8.5f, Color.parseColor("#2E7D6B")),
                )
                return top + 68f
            }
        }

        return top + 54f
    }

    private fun drawMoodSection(canvas: Canvas, moodCounts: Map<Mood, Int>, top: Float): Float {
        val total = moodCounts.values.sum().coerceAtLeast(1)
        val labels = listOf(
            Mood.GREAT to "Genial",
            Mood.GOOD to "Bien",
            Mood.NEUTRAL to "Normal",
            Mood.LOW to "Bajo",
            Mood.VERY_LOW to "Difícil",
        )
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E5E7EB") }
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2E7D6B") }
        var y = top
        for ((mood, label) in labels) {
            val count = moodCounts[mood] ?: 0
            if (count == 0) continue
            canvas.drawText(label, MARGIN, y + 12f, paint(10f, Color.parseColor("#334155")))
            val barLeft = MARGIN + 70f
            val barWidth = CONTENT_WIDTH - 135f
            canvas.drawRoundRect(RectF(barLeft, y + 4f, barLeft + barWidth, y + 12f), 4f, 4f, track)
            canvas.drawRoundRect(RectF(barLeft, y + 4f, barLeft + barWidth * (count.toFloat() / total), y + 12f), 4f, 4f, bar)
            val pct = (count * 100) / total
            val countPaint = paint(9.5f, Color.parseColor("#475569")).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("$count d ($pct %)", PAGE_WIDTH - MARGIN, y + 12f, countPaint)
            y += 22f
        }
        return y
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int) {
        val p = paint(8.5f, Color.parseColor("#94A3B8"))
        canvas.drawText("Día a Día · Tu progreso a tu ritmo", MARGIN, PAGE_HEIGHT - 24f, p)
        val right = paint(8.5f, Color.parseColor("#94A3B8")).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Página $pageNumber", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 24f, right)
    }

    private fun formatEuros(amount: java.math.BigDecimal) =
        java.text.NumberFormat.getCurrencyInstance(Locale("es", "ES")).format(amount)

    private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private fun trimToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val end = paint.breakText(text, true, maxWidth - paint.measureText("…"), null)
        return text.substring(0, end) + "…"
    }
}
