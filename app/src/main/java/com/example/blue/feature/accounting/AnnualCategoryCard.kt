package com.example.blue.feature.accounting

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountCategoryAggregate
import com.example.blue.model.AccountType

private val shareColors = listOf(
    Color(0xFF087BFF), Color(0xFFBD98FF), Color(0xFF50DDAA), Color(0xFFC6D5EA),
)

@Composable
internal fun AnnualCategoryCard(type: AccountType, categories: List<AccountCategoryAggregate>) {
    val label = if (type == AccountType.EXPENSE) "支出" else "收入"
    val slices = remember(categories) {
        val shares = categorySlices(categories, limit = shareColors.size, showRemainderCount = false)
        if (categories.count { it.totalInCents > 0L } > shareColors.size) {
            val first = shares.dropLast(1)
            val other = if (first.any { it.label == "其他" }) "其余分类" else "其他"
            first + shares.last().copy(label = other)
        } else shares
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
                    Text("查看全部", color = shareColors.first(), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(12.dp, 17.dp), BrowseAccent)
                }
            }
        },
    ) {
        if (slices.isEmpty()) {
            Text("本年没有${label}记录", color = BrowseMuted, fontSize = 14.sp)
            return@YearSummaryCard
        }
        CategoryShareBar(slices, selected, toggle)
        Spacer(Modifier.height(10.dp))
        AnnualCategoryLegend(slices, selected, toggle)
    }
    if (showAll && slices.isNotEmpty()) {
        AllCategoriesSheet(label, categories) { showAll = false }
    }
}

@Composable
private fun CategoryShareBar(slices: List<CategorySlice>, selected: Int, toggle: (Int) -> Unit) {
    val measurer = rememberTextMeasurer()
    val labels = remember(slices, measurer) {
        val style = TextStyle(
            color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp, shadow = Shadow(Color(0x50304563), Offset(0f, 1f), 3f),
        )
        slices.map { measurer.measure(it.percentage, style) }
    }
    Canvas(
        Modifier.fillMaxWidth().height(23.dp).clip(CircleShape).pointerInput(slices) {
            detectTapGestures { point ->
                val angle = point.x / size.width * 360f
                toggle(slices.indexOfLast { it.start <= angle })
            }
        },
    ) {
        slices.forEachIndexed { i, slice ->
            val left = size.width * (slice.start / 360f)
            val right = slices.getOrNull(i + 1)?.let { size.width * (it.start / 360f) } ?: size.width
            val width = right - left
            val fill = if (selected < 0 || selected == i) shareColors[i] else lerp(shareColors[i], Color.White, .32f)
            drawRect(fill, Offset(left, 0f), Size(width, size.height))
            if (i > 0) drawRect(Color.White, Offset(left, 0f), Size(minOf(1.dp.toPx(), width * .12f), size.height))
            val text = labels[i]
            // Narrow segments keep their actual share. The legend always shows the exact percentage.
            if (text.size.width + 4.dp.toPx() <= width && text.size.height <= size.height) {
                drawText(text, topLeft = Offset(left + (width - text.size.width) / 2, (size.height - text.size.height) / 2))
            }
        }
    }
}

@Composable
private fun AnnualCategoryLegend(slices: List<CategorySlice>, selected: Int, toggle: (Int) -> Unit) {
    slices.forEachIndexed { i, slice ->
        val active = selected == i
        val color = shareColors[i]
        val amount = "¥${AmountUtils.formatCents(slice.amount)}"
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(if (active) color.copy(alpha = .15f) else Color.Transparent)
                .toggleable(active) { toggle(i) }
                .heightIn(min = 30.dp).padding(horizontal = 2.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(4f), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(11.dp).background(color, CircleShape))
                Spacer(Modifier.width(9.dp))
                Text(
                    slice.label, color = BrowseText, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp,
                    autoSize = TextAutoSize.StepBased(11.sp, 14.sp),
                )
            }
            Text(
                slice.percentage, Modifier.weight(2f), color = BrowseMuted, textAlign = TextAlign.Center,
                maxLines = 1, letterSpacing = 0.sp, autoSize = TextAutoSize.StepBased(9.sp, 14.sp),
            )
            Text(
                if (amount.length > 13) amount.replace(",", ",\u200B") else amount,
                Modifier.weight(4f), color = BrowseText, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End,
                maxLines = if (amount.length > 13) 2 else 1, lineHeight = 19.sp, letterSpacing = 0.sp,
                autoSize = TextAutoSize.StepBased(9.sp, 15.sp, .5.sp),
            )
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
