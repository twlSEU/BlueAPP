package com.example.blue.feature.accounting

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountCategoryAggregate
import com.example.blue.feature.common.*
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

private const val MAX_VISIBLE_CATEGORIES = 6

internal data class CategorySlice(val label: String, val amount: Long, val start: Float, val sweep: Float) {
    val percentage: String
        get() {
            val tenths = (sweep / 360f * 1000f).roundToInt()
            return when {
                tenths == 0 -> "<0.1%"
                tenths == 1000 && sweep < 360f -> ">99.9%"
                tenths % 10 == 0 -> "${tenths / 10}%"
                else -> "${tenths / 10}.${tenths % 10}%"
            }
        }
}

internal fun categorySlices(
    categories: List<AccountCategoryAggregate>,
    limit: Int = MAX_VISIBLE_CATEGORIES,
    showRemainderCount: Boolean = true,
): List<CategorySlice> {
    require(limit >= 2)
    val sorted = categories.filter { it.totalInCents > 0L }.sortedByDescending { it.totalInCents }
    val total = sorted.sumOf { it.totalInCents }
    val visible = if (sorted.size > limit) limit - 1 else sorted.size
    val amounts = sorted.take(visible).map { it.categoryName to it.totalInCents }.toMutableList()
    if (visible < sorted.size) {
        val label = if (showRemainderCount) "其余${sorted.size - visible}类" else "其余"
        amounts += label to sorted.drop(visible).sumOf { it.totalInCents }
    }
    var start = 0.0
    return amounts.map { (name, amount) ->
        val sweep = 360.0 * amount / total
        CategorySlice(name, amount, start.toFloat(), sweep.toFloat()).also { start += sweep }
    }
}

// Angles are clockwise from twelve o'clock, matching the rendered sectors.
internal fun sliceAt(slices: List<CategorySlice>, x: Float, y: Float): Int {
    if (x * x + y * y > 1f || (x == 0f && y == 0f)) return -1
    val angle = (Math.toDegrees(atan2(y, x).toDouble()) + 450.0) % 360.0
    return slices.indexOfLast { angle >= it.start }
}

@Composable
internal fun CategoryShareCard(
    title: String,
    emptyText: String,
    categories: List<AccountCategoryAggregate>,
    accent: Color,
) {
    val slices = remember(categories) { categorySlices(categories) }
    val palette = remember(accent) {
        listOf(accent, RefinedBlue, Color(0xFFF1AC47), RefinedViolet,
            if (accent == RefinedTeal) RefinedCoral else RefinedTeal, Color(0xFF7796B4))
    }
    var selected by remember(slices) { mutableIntStateOf(-1) }
    val toggle: (Int) -> Unit = { selected = if (selected == it) -1 else it }
    RefinedCard(
        title = title,
        subtitle = if (slices.isEmpty()) emptyText else "合计 ¥${AmountUtils.formatCents(slices.sumOf { it.amount })}",
        iconRes = R.drawable.ic_accounting,
        accent = accent,
    ) {
        if (slices.isEmpty()) return@RefinedCard
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val largeText = LocalDensity.current.fontScale > 1.2f
            if (maxWidth >= 460.dp && !largeText) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CategoryPie(slices, palette, selected, toggle, Modifier.width(184.dp))
                    CategoryLegend(slices, palette, selected, toggle, Modifier.weight(1f))
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryPie(slices, palette, selected, toggle, Modifier.widthIn(max = 212.dp).fillMaxWidth())
                    CategoryLegend(slices, palette, selected, toggle, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun CategoryPie(
    slices: List<CategorySlice>,
    palette: List<Color>,
    selected: Int,
    toggle: (Int) -> Unit,
    modifier: Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val labels = remember(slices, textMeasurer) {
        slices.map { slice ->
            textMeasurer.measure(slice.percentage, TextStyle(
                color = RefinedInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            ))
        }
    }
    val emphasis = slices.indices.map { i ->
        animateFloatAsState(if (selected == i) 1f else 0f, label = "分类突出显示")
    }
    Canvas(
        modifier.aspectRatio(1f).pointerInput(slices) {
            detectTapGestures { point ->
                val radius = minOf(size.width, size.height) / 2f - 6.dp.toPx()
                toggle(sliceAt(slices, (point.x - size.width / 2f) / radius, (point.y - size.height / 2f) / radius))
            }
        },
    ) {
        val radius = minOf(size.width, size.height) / 2f - 6.dp.toPx()
        val solo = slices.size == 1
        slices.forEachIndexed { index, slice ->
            val middle = Math.toRadians((slice.start + slice.sweep / 2f - 90f).toDouble())
            val direction = Offset(cos(middle).toFloat(), sin(middle).toFloat())
            val offset = if (solo) Offset.Zero else direction * (5.dp.toPx() * emphasis[index].value)
            val origin = center + offset
            val color = palette[index]
            val fill = Brush.radialGradient(listOf(lerp(color, Color.White, 0.21f), color), origin, radius)
            if (solo) {
                drawCircle(fill, radius, origin)
            } else {
                val corner = origin - Offset(radius, radius)
                val bounds = Size(radius * 2f, radius * 2f)
                drawArc(fill, slice.start - 90f, slice.sweep, true, corner, bounds)
                // Limit the separator width so it never erases a small share.
                val line = minOf(2.dp.toPx(), radius * slice.sweep * 0.004f)
                drawArc(Color.White, slice.start - 90f, slice.sweep, true, corner, bounds, style = Stroke(line))
            }

            val label = labels[index]
            val width = label.size.width + 12.dp.toPx()
            val height = label.size.height + 5.dp.toPx()
            val halfDiagonal = kotlin.math.hypot(width, height) / 2f
            val distance = if (solo) 0f else radius * 0.63f
            val available = if (solo) radius else minOf(radius - distance,
                distance * sin(Math.toRadians(minOf(slice.sweep, 180f) / 2.0)).toFloat())
            if (halfDiagonal + 2.dp.toPx() <= available) {
                val anchor = origin + direction * distance
                drawRoundRect(Color.White.copy(alpha = 0.93f), anchor - Offset(width, height) / 2f,
                    Size(width, height), CornerRadius(height / 2f))
                drawText(label, topLeft = anchor - Offset(label.size.width / 2f, label.size.height / 2f))
            }
        }
    }
}

@Composable
private fun CategoryLegend(
    slices: List<CategorySlice>,
    palette: List<Color>,
    selected: Int,
    toggle: (Int) -> Unit,
    modifier: Modifier,
) {
    val largeText = LocalDensity.current.fontScale > 1.2f
    Column(modifier) {
        slices.forEachIndexed { index, slice ->
            val active = index == selected
            val color = palette[index]
            val amount = "¥${AmountUtils.formatCents(slice.amount)}"
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (active) color.copy(alpha = 0.10f) else Color.Transparent)
                    .toggleable(value = active) { toggle(index) }
                    .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(10.dp).background(color, CircleShape))
                val stacked = largeText || amount.length > 13
                Column(Modifier.weight(1f)) {
                    Text(slice.label, color = RefinedInk, fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    if (stacked) Text(amount.replace(",", ",\u200B"), color = RefinedMuted, fontSize = 13.sp)
                }
                if (!stacked) Text(amount, color = RefinedInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(slice.percentage, Modifier.width(if (largeText) 80.dp else 58.dp),
                    color = RefinedInk, textAlign = TextAlign.End, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 14.sp, 0.5.sp))
            }
            if (index != slices.lastIndex) HorizontalDivider(color = RefinedLine)
        }
    }
}
