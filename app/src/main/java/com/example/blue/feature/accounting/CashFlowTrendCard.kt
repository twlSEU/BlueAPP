package com.example.blue.feature.accounting

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountMonthlyAggregate
import kotlin.math.roundToInt

internal fun calendarMonths(months: List<AccountMonthlyAggregate>): List<AccountMonthlyAggregate> {
    val byMonth = months.associateBy { it.month }
    return (1..12).map { byMonth[it] ?: AccountMonthlyAggregate(it, 0, 0, 0, 0) }
}

internal fun trendMonths(months: List<AccountMonthlyAggregate>, elapsedMonths: Int): List<AccountMonthlyAggregate> {
    val lastRecorded = months.maxOfOrNull { it.month } ?: 0
    return calendarMonths(months).take(maxOf(lastRecorded, elapsedMonths))
}

@Composable
internal fun CashFlowLegend() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(YearSummaryExpense, CircleShape))
        Text("支出", Modifier.padding(start = 5.dp, end = 13.dp), color = BrowseMuted, fontSize = 13.sp)
        Box(Modifier.size(7.dp).background(YearSummaryIncome, CircleShape))
        Text("收入", Modifier.padding(start = 5.dp), color = BrowseMuted, fontSize = 13.sp)
    }
}

@Composable
internal fun CashFlowTrendCard(year: Int, months: List<AccountMonthlyAggregate>, elapsedMonths: Int) {
    val series = remember(months, elapsedMonths) { trendMonths(months, elapsedMonths) }
    val maximum = series.maxOf { maxOf(it.incomeInCents, it.expenseInCents) }.coerceAtLeast(1L)
    var selected by rememberSaveable(year) { mutableIntStateOf(-1) }
    val measurer = rememberTextMeasurer()
    val labels = remember(measurer) {
        (1..11 step 2).map { measurer.measure("${it}月", TextStyle(fontSize = 12.sp, color = BrowseMuted)) }
    }
    val description = remember(series) {
        series.joinToString("；") {
            "${it.month}月支出${AmountUtils.formatCents(it.expenseInCents)}元，收入${AmountUtils.formatCents(it.incomeInCents)}元"
        }
    }
    YearSummaryCard(title = "收支趋势", headerAction = { CashFlowLegend() }) {
        Canvas(
            Modifier.fillMaxWidth().height(180.dp)
                .semantics { contentDescription = description }
                .pointerInput(series.size) {
                    detectTapGestures { tap ->
                        val inset = 7.dp.toPx()
                        val index = ((tap.x - inset) * 11 / (size.width - 2 * inset)).roundToInt().coerceIn(0, 11)
                        selected = if (index == selected || index !in series.indices) -1 else index
                    }
                },
        ) {
            val inset = 7.dp.toPx()
            val dx = (size.width - inset * 2) / 11
            val bottom = size.height - labels.first().size.height - 10.dp.toPx()
            val top = 8.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
            repeat(6) {
                val y = top + (bottom - top) * it / 5
                drawLine(Color(0xFFD2E1F4), Offset(inset, y), Offset(size.width - inset, y), 0.7.dp.toPx(), pathEffect = dash)
            }
            labels.forEachIndexed { index, label ->
                val x = (inset + index * dx * 2 - label.size.width / 2f).coerceAtLeast(0f)
                drawText(label, topLeft = Offset(x, bottom + 8.dp.toPx()))
            }
            if (selected in series.indices) {
                val x = inset + selected * dx
                drawLine(BrowseMuted.copy(alpha = 0.5f), Offset(x, top), Offset(x, bottom), 1.dp.toPx(), pathEffect = dash)
            }
            fun points(value: (AccountMonthlyAggregate) -> Long) = series.mapIndexed { i, month ->
                val fraction = (value(month).toDouble() / maximum).toFloat()
                Offset(inset + i * dx, bottom - fraction * (bottom - top) * 0.93f)
            }
            val marker = selected.takeIf { it in series.indices } ?: series.lastIndex
            drawTrend(points { it.incomeInCents }, YearSummaryIncome, bottom, marker)
            drawTrend(points { it.expenseInCents }, YearSummaryExpense, bottom, marker)
        }
        series.getOrNull(selected)?.let { month ->
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${month.month}月", fontSize = 13.sp, color = BrowseText, fontWeight = FontWeight.Bold)
                Text("支出 ¥${AmountUtils.formatCents(month.expenseInCents)}", fontSize = 13.sp, color = YearSummaryExpense)
                Text("收入 ¥${AmountUtils.formatCents(month.incomeInCents)}", fontSize = 13.sp, color = Color(0xFF008449))
            }
        }
    }
}

// Flatten at local extrema so the curve cannot imply negative spending or an extra peak.
internal fun trendTangent(before: Float, after: Float): Float =
    if (before * after <= 0f) 0f else 2f * before * after / (before + after)

private fun DrawScope.drawTrend(points: List<Offset>, color: Color, bottom: Float, marker: Int) {
    if (points.size > 1) {
        val path = Path().apply { moveTo(points.first().x, points.first().y) }
        val delta = points.zipWithNext { a, b -> b.y - a.y }
        val dx = (points[1].x - points[0].x) / 3
        var slope = delta.first()
        for (i in delta.indices) {
            val a = points[i]
            val b = points[i + 1]
            val next = if (i == delta.lastIndex) delta.last() else trendTangent(delta[i], delta[i + 1])
            path.cubicTo(a.x + dx, a.y + slope / 3, b.x - dx, b.y - next / 3, b.x, b.y)
            slope = next
        }
        val area = Path().apply {
            addPath(path)
            lineTo(points.last().x, bottom)
            lineTo(points.first().x, bottom)
            close()
        }
        drawPath(area, Brush.verticalGradient(
            listOf(color.copy(alpha = 0.18f), color.copy(alpha = 0.015f)),
            startY = points.minOf { it.y }, endY = bottom + 1f,
        ))
        drawPath(path, color, style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round))
    }
    val focus = points[marker]
    drawCircle(color.copy(alpha = 0.10f), 7.dp.toPx(), focus)
    drawCircle(Color.White, 5.dp.toPx(), focus)
    drawCircle(color, 3.dp.toPx(), focus)
}
