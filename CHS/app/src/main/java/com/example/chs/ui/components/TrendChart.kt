package com.example.chs.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Grafic simplu de tendinta: linie + zona colorata dedesubt, cu valorile min/max pe dreapta.
 * [values] sunt in ordinea timpului; [format] scrie etichetele axei.
 */
@Composable
fun TrendChart(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    minRange: Float = 1f,
    format: (Float) -> String = { "%.0f".format(it) },
    emptyText: String = "Se adună date...",
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    if (values.size < 2) {
        Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    // Axa are cel putin [minRange], ca zgomotul mic sa nu para o variatie mare
    val rawMin = values.min()
    val rawMax = values.max()
    val pad = ((minRange - (rawMax - rawMin)) / 2f).coerceAtLeast(0f)
    val min = rawMin - pad
    val max = rawMax + pad
    val range = (max - min).takeIf { it > 0f } ?: 1f

    Row(modifier.fillMaxWidth()) {
        Canvas(Modifier.weight(1f).height(height)) {
            val inset = 8.dp.toPx()
            val h = size.height - inset * 2
            for (i in 0..2) {
                val y = inset + h * i / 2f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            val points = values.mapIndexed { i, v ->
                Offset(size.width * i / (values.size - 1), inset + h * (1f - (v - min) / range))
            }
            val line = Path().apply {
                points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(points.last().x, size.height)
                lineTo(points.first().x, size.height)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0f))))
            drawPath(line, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(color, radius = 5.dp.toPx(), center = points.last())
        }
        Column(Modifier.height(height).padding(start = 8.dp, top = 0.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text(format(max), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(format((max + min) / 2f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(format(min), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
