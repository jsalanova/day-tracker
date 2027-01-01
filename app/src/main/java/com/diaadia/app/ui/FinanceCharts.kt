package com.diaadia.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diaadia.app.logic.FinanceCurrency
import com.diaadia.app.logic.ProjectionPoint
import com.diaadia.app.logic.formatMoney
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun FinanceEyeIcon(
    hidden: Boolean,
    modifier: Modifier = Modifier.size(22.dp),
    tint: Color = LocalContentColor.current,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val eye = Path().apply {
            moveTo(w * 0.10f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.16f, w * 0.90f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.84f, w * 0.10f, h * 0.50f)
            close()
        }
        drawPath(eye, color = tint, style = stroke)
        drawCircle(color = tint, radius = w * 0.13f, center = Offset(w * 0.50f, h * 0.50f))
        if (hidden) {
            drawLine(
                color = tint,
                start = Offset(w * 0.16f, h * 0.84f),
                end = Offset(w * 0.84f, h * 0.16f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun FinanceProjectionChart(
    points: List<ProjectionPoint>,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    showSimulated: Boolean,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) return
    val colors = MaterialTheme.colorScheme
    val baselineColor = colors.primary
    val simulatedColor = colors.tertiary
    val gridColor = colors.outlineVariant.copy(alpha = 0.50f)
    val zeroLineColor = colors.error.copy(alpha = 0.45f)

    val allValues = buildList {
        points.forEach {
            add(it.baselineCents)
            if (showSimulated) add(it.simulatedCents)
        }
    }
    val rawMin = allValues.minOrNull() ?: 0L
    val rawMax = allValues.maxOrNull() ?: 0L
    val (minVal, maxVal) = if (rawMin == rawMax) {
        val pad = max(kotlin.math.abs(rawMax) / 5L, 50_00L)
        (rawMin - pad) to (rawMax + pad)
    } else {
        val spread = max(rawMax - rawMin, 100_00L)
        (rawMin - (spread * 0.10).toLong()) to (rawMax + (spread * 0.12).toLong())
    }
    val range = max(maxVal - minVal, 1L).toFloat()

    val monthFmt = DateTimeFormatter.ofPattern("MMM yy", Locale("es"))
    val firstLabel = points.first().month.format(monthFmt).replaceFirstChar { it.uppercase() }
    val midPoint = points[points.size / 2]
    val midLabel = midPoint.month.format(monthFmt).replaceFirstChar { it.uppercase() }
    val endLabel = points.last().month.format(monthFmt).replaceFirstChar { it.uppercase() }

    val startText = formatMoney(points.first().baselineCents, currency, hidden = hideAmounts, compactDecimals = true)
    val endBaseText = formatMoney(points.last().baselineCents, currency, hidden = hideAmounts, compactDecimals = true)
    val endSimText = formatMoney(points.last().simulatedCents, currency, hidden = hideAmounts, compactDecimals = true)
    val chartAccessibility = if (showSimulated) {
        "Gráfica de proyección de $firstLabel a $endLabel. Inicio: $startText. Tendencia actual al final: $endBaseText. Con tu ajuste: $endSimText."
    } else {
        "Gráfica de proyección de $firstLabel a $endLabel. Inicio: $startText. Estimación al final: $endBaseText."
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showSimulated) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Canvas(Modifier.width(18.dp).height(4.dp)) {
                        drawLine(
                            color = baselineColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    Text("Tendencia actual", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Canvas(Modifier.width(18.dp).height(4.dp)) {
                        drawLine(
                            color = simulatedColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f),
                        )
                    }
                    Text("Con tu ajuste", style = MaterialTheme.typography.labelSmall, color = simulatedColor, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                formatMoney(maxVal, currency, hidden = hideAmounts, compactDecimals = true),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                if (showSimulated) endSimText else endBaseText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (showSimulated) simulatedColor else baselineColor,
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(168.dp)
                .semantics { contentDescription = chartAccessibility }
        ) {
            val leftPad = 6.dp.toPx()
            val rightPad = 8.dp.toPx()
            val topPad = 10.dp.toPx()
            val bottomPad = 10.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            fun xFor(index: Int): Float =
                leftPad + (index.toFloat() / (points.size - 1).toFloat()) * chartW

            fun yFor(cents: Long): Float {
                val frac = ((cents - minVal).toFloat() / range).coerceIn(0f, 1f)
                return topPad + chartH * (1f - frac)
            }

            for (step in 0..3) {
                val y = topPad + chartH * (step / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + chartW, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            if (minVal < 0L && maxVal > 0L) {
                val zeroY = yFor(0L)
                drawLine(
                    color = zeroLineColor,
                    start = Offset(leftPad, zeroY),
                    end = Offset(leftPad + chartW, zeroY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                )
            }

            val baseLinePath = Path()
            val baseFillPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = xFor(idx)
                val y = yFor(pt.baselineCents)
                if (idx == 0) {
                    baseLinePath.moveTo(x, y)
                    baseFillPath.moveTo(x, topPad + chartH)
                    baseFillPath.lineTo(x, y)
                } else {
                    baseLinePath.lineTo(x, y)
                    baseFillPath.lineTo(x, y)
                }
            }
            baseFillPath.lineTo(xFor(points.lastIndex), topPad + chartH)
            baseFillPath.close()

            drawPath(
                path = baseFillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(baselineColor.copy(alpha = 0.22f), baselineColor.copy(alpha = 0.02f)),
                    startY = topPad,
                    endY = topPad + chartH,
                ),
            )
            drawPath(
                path = baseLinePath,
                color = baselineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            if (showSimulated) {
                val simLinePath = Path()
                val simBandPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val y = yFor(pt.simulatedCents)
                    if (idx == 0) {
                        simLinePath.moveTo(x, y)
                        simBandPath.moveTo(x, y)
                    } else {
                        simLinePath.lineTo(x, y)
                        simBandPath.lineTo(x, y)
                    }
                }
                for (idx in points.lastIndex downTo 0) {
                    simBandPath.lineTo(xFor(idx), yFor(points[idx].baselineCents))
                }
                simBandPath.close()
                drawPath(
                    path = simBandPath,
                    color = simulatedColor.copy(alpha = 0.14f),
                )
                drawPath(
                    path = simLinePath,
                    color = simulatedColor,
                    style = Stroke(
                        width = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    ),
                )
                val endSim = Offset(xFor(points.lastIndex), yFor(points.last().simulatedCents))
                drawCircle(color = simulatedColor, radius = 4.5.dp.toPx(), center = endSim)
            }

            val startPt = Offset(xFor(0), yFor(points.first().baselineCents))
            val endPt = Offset(xFor(points.lastIndex), yFor(points.last().baselineCents))
            drawCircle(color = baselineColor, radius = 4.dp.toPx(), center = startPt)
            drawCircle(color = baselineColor, radius = 4.5.dp.toPx(), center = endPt)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(midLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        if (min(rawMin, 0L) < 0L) {
            Text(
                "Mínimo en gráfico: ${formatMoney(minVal, currency, hidden = hideAmounts, compactDecimals = true)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
