package com.example.blue.feature.accounting

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountCategoryAggregate
import com.example.blue.model.AccountType

private val expensePalette = listOf(
    Color(0xFF2585FF), Color(0xFFAA8CFF), Color(0xFF62DCC0), Color(0xFFFFAE54), Color(0xFFB3C8E5),
)
private val incomePalette = listOf(
    Color(0xFF0AB776), Color(0xFF53AEFF), Color(0xFFAA8CFF), Color(0xFFFFAE54), Color(0xFFB3C8E5),
)

@Composable
internal fun AnnualCategoryCard(type: AccountType, categories: List<AccountCategoryAggregate>) {
    val expense = type == AccountType.EXPENSE
    val label = if (expense) "支出" else "收入"
    val palette = if (expense) expensePalette else incomePalette
    val slices = remember(categories, type) {
        categorySlices(categories, limit = palette.size, showRemainderCount = !expense)
    }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var selected by remember(slices) { mutableIntStateOf(-1) }
    val toggle: (Int) -> Unit = { index -> selected = if (selected == index) -1 else index }

    YearSummaryCard(
        title = "${label}构成",
        headerAction = {
            if (slices.isNotEmpty()) {
                Row(
                    Modifier.clip(CircleShape).clickable(role = Role.Button) { showAll = true }
                        .heightIn(min = 34.dp).padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("查看全部", color = BrowseAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(12.dp, 17.dp), BrowseAccent)
                }
            }
        },
    ) {
        if (slices.isEmpty()) {
            Text("本年没有${label}记录", color = BrowseMuted, fontSize = 14.sp)
            return@YearSummaryCard
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 298.dp || LocalDensity.current.fontScale > 1.2f
            if (stacked) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CategoryRing(label, slices, palette, selected, toggle, Modifier.width(164.dp))
                    Spacer(Modifier.height(10.dp))
                    AnnualCategoryLegend(slices, palette, selected, toggle, Modifier.fillMaxWidth())
                }
            } else {
                val ringWidth = (maxWidth * 0.41f).coerceAtMost(165.dp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryRing(label, slices, palette, selected, toggle, Modifier.width(ringWidth))
                    AnnualCategoryLegend(slices, palette, selected, toggle, Modifier.weight(1f))
                }
            }
        }
    }
    if (showAll && slices.isNotEmpty()) {
        AllCategoriesSheet(label, categories) { showAll = false }
    }
}

@Composable
private fun CategoryRing(
    label: String,
    slices: List<CategorySlice>,
    palette: List<Color>,
    selected: Int,
    toggle: (Int) -> Unit,
    modifier: Modifier,
) {
    val focus = slices.getOrNull(selected)
    val emphasis = slices.indices.map { index ->
        animateFloatAsState(if (selected == index) 1f else 0f, label = "分类选中")
    }
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(slices) {
                detectTapGestures { point ->
                    val radius = size.width / 2f
                    val x = (point.x - radius) / radius
                    val y = (point.y - radius) / radius
                    toggle(if (x * x + y * y < 0.4f) -1 else sliceAt(slices, x, y))
                }
            },
        ) {
            val outer = size.minDimension / 2f
            slices.forEachIndexed { index, slice ->
                val width = outer * (0.34f + 0.055f * emphasis[index].value)
                val radius = outer - width / 2f - 1.dp.toPx()
                val color = palette[index]
                val gap = if (slices.size == 1) 0f else minOf(1.2f, slice.sweep * 0.15f)
                drawArc(
                    brush = Brush.linearGradient(listOf(lerp(color, Color.White, 0.20f), color)),
                    startAngle = slice.start - 90f + gap / 2f, sweepAngle = slice.sweep - gap,
                    useCenter = false, topLeft = center - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2), style = Stroke(width = width),
                )
            }
        }
        Column(Modifier.fillMaxWidth(0.55f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                focus?.percentage ?: "${label}最高", color = BrowseMuted, maxLines = 1,
                lineHeight = 18.sp, autoSize = TextAutoSize.StepBased(9.sp, 12.sp),
            )
            Text(
                (focus ?: slices.first()).label, color = BrowseText, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                lineHeight = 20.sp, autoSize = TextAutoSize.StepBased(10.sp, 17.sp),
            )
        }
    }
}

@Composable
private fun AnnualCategoryLegend(
    slices: List<CategorySlice>,
    palette: List<Color>,
    selected: Int,
    toggle: (Int) -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        slices.forEachIndexed { i, slice ->
            val active = selected == i
            val color = palette[i]
            val amount = "¥${AmountUtils.formatCents(slice.amount)}"
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (active) color.copy(alpha = 0.12f) else Color.Transparent)
                    .toggleable(active) { toggle(i) }.heightIn(min = 32.dp).padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.size(9.dp).background(color, CircleShape))
                Text(
                    slice.label, Modifier.weight(1.1f), color = BrowseText, fontWeight = FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp,
                    autoSize = TextAutoSize.StepBased(10.sp, 13.sp),
                )
                Text(
                    slice.percentage, Modifier.weight(1f), color = BrowseMuted, textAlign = TextAlign.Center,
                    maxLines = 1, letterSpacing = 0.sp, autoSize = TextAutoSize.StepBased(8.sp, 13.sp),
                )
                Text(
                    if (amount.length > 12) amount.replace(",", ",\u200B") else amount,
                    Modifier.weight(2.25f), color = BrowseText, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End,
                    maxLines = if (amount.length > 12) 2 else 1, lineHeight = 17.sp, letterSpacing = 0.sp,
                    autoSize = TextAutoSize.StepBased(8.sp, 14.sp),
                )
            }
            if (i < slices.lastIndex) HorizontalDivider(Modifier.padding(start = 14.dp), 0.6.dp, BrowseBorder)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllCategoriesSheet(label: String, categories: List<AccountCategoryAggregate>, onDismiss: () -> Unit) {
    val all = remember(categories) { categorySlices(categories, limit = Int.MAX_VALUE) }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), containerColor = BrowseSurface,
        scrimColor = Color(0x630B1C34),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${label}分类占比", Modifier.weight(1f), color = BrowseText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).background(BrowseTrack, CircleShape)) {
                    Icon(painterResource(R.drawable.ic_close), "关闭分类明细", Modifier.size(19.dp), BrowseMuted)
                }
            }
            Text(
                "合计 ¥${AmountUtils.formatCents(all.sumOf { it.amount })}",
                Modifier.padding(top = 4.dp, bottom = 12.dp), color = BrowseMuted, fontSize = 14.sp,
            )
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), contentPadding = PaddingValues(bottom = 18.dp)) {
                itemsIndexed(all) { index, slice ->
                    HorizontalDivider(color = BrowseBorder)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text((index + 1).toString(), color = BrowseMuted, fontSize = 13.sp)
                        Text(slice.label, Modifier.weight(1f), color = BrowseText, fontSize = 15.sp)
                        Text(slice.percentage, color = BrowseMuted, fontSize = 13.sp)
                        Text(
                            "¥${AmountUtils.formatCents(slice.amount)}".replace(",", ",\u200B"),
                            Modifier.weight(1.3f), textAlign = TextAlign.End, color = BrowseText,
                            fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp, maxLines = 2,
                            autoSize = TextAutoSize.StepBased(10.sp, 15.sp),
                        )
                    }
                }
            }
        }
    }
}
