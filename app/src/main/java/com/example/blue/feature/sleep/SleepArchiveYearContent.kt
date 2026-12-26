package com.example.blue.feature.sleep

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.core.util.SleepDateRules
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@Composable
internal fun SleepArchiveYearContent(
    year: Int,
    today: LocalDate,
    records: List<SleepRecordEntity>?,
    onYear: (Int) -> Unit,
    onOpenMonth: (Int, Int) -> Unit,
    onAdd: (() -> Unit)?,
    onBack: () -> Unit,
    showTopBar: Boolean,
) {
    val grouped = remember(records) { records.orEmpty().groupBy { it.recordDate.monthValue } }
    val months = if (year == today.year) (today.monthValue downTo 1).toList() else (1..12).toList()
    SleepPage(showTopBar, onBack, "睡眠", actions = {
        SleepYearPicker(year, onYear)
        if (onAdd != null) {
            IconButton(onAdd, Modifier.size(41.dp).background(SleepBlue, CircleShape)) {
                Icon(painterResource(R.drawable.ic_home_add), "记录睡眠", Modifier.size(23.dp), Color.White)
            }
        }
    }) {
        if (records == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = SleepBlue) }
        } else {
            LazyColumn(Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 4.dp, bottom = 22.dp)) {
                item("overview") {
                    SleepOverview("年度平均入睡", remember(records) { records.sleepStatistics() })
                    Row(Modifier.fillMaxWidth().padding(start = 3.dp, top = 21.dp, bottom = 8.dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        SleepTitle("每月记录", Modifier.weight(1f))
                        Text("平均入睡", fontSize = 13.sp, color = SleepMuted)
                    }
                }
                items(months, key = { "$year-$it" }) { month ->
                    SleepArchiveMonthRow(
                        yearMonth = YearMonth.of(year, month),
                        records = grouped[month].orEmpty(),
                        current = year == today.year && month == today.monthValue,
                        onClick = { onOpenMonth(year, month) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepArchiveMonthRow(
    yearMonth: YearMonth,
    records: List<SleepRecordEntity>,
    current: Boolean,
    onClick: () -> Unit,
) {
    val average = remember(records) { SleepDateRules.averageBedtime(records.map { it.bedtime() }) }
    val progress = (records.size.toFloat() / yearMonth.lengthOfMonth()).coerceIn(0f, 1f)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .heightIn(min = 84.dp).drawBehind {
                val x = 64.dp.toPx()
                val center = Offset(x, size.height * .5f)
                drawLine(Color(0xFFC6DAFC), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                drawCircle(if (current) SleepBlue else Color.White, 5.dp.toPx(), center)
                drawCircle(if (records.isEmpty()) Color(0xFFE5EFFC) else Color(0xFF509BFA), 3.7.dp.toPx(), center)
            }, verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${yearMonth.monthValue}月", Modifier.width(59.dp).padding(start = 3.dp),
            color = if (current) SleepBlue else SleepInk, fontWeight = FontWeight.Bold,
            maxLines = 1, autoSize = TextAutoSize.StepBased(13.sp, 21.sp), lineHeight = 28.sp)
        Spacer(Modifier.width(23.dp))
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 83.dp).padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(if (records.isEmpty()) "尚未记录" else "记录 ${records.size} 天",
                        fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
                        color = if (records.isEmpty()) SleepMuted else SleepInk)
                    Box(Modifier.widthIn(max = 154.dp).fillMaxWidth().height(5.dp).clip(CircleShape)
                        .background(Color(0xFFE1EAF7)).semantics {
                            contentDescription = "本月记录进度"
                            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        }) {
                        if (progress > 0f) Spacer(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFF82BEFF), SleepBlue))))
                    }
                }
                Text(average.displayTime(), color = if (average == null) SleepMuted else SleepInk,
                    fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(15.dp), SleepMuted)
            }
            HorizontalDivider(color = SleepRule)
        }
    }
}

@Preview(name = "睡眠 · 年月 · 手机", group = "睡眠顶部", widthDp = 390, heightDp = 844, showBackground = true, showSystemUi = true)
@Preview(name = "睡眠 · 年月 · 窄屏", group = "睡眠顶部", widthDp = 320, heightDp = 800, showBackground = true, showSystemUi = true)
@Preview(name = "睡眠 · 年月 · 大字体", group = "睡眠顶部", widthDp = 390, heightDp = 1000, fontScale = 1.5f, showBackground = true, showSystemUi = true)
@Composable
private fun SleepArchiveYearPreview() {
    SleepArchivePreviewContent(empty = false)
}

@Preview(name = "睡眠 · 年月 · 无记录", group = "睡眠顶部", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun SleepArchiveYearEmptyPreview() {
    SleepArchivePreviewContent(empty = true)
}

@Composable
private fun SleepArchivePreviewContent(empty: Boolean) {
    val today = LocalDate.of(2026, 10, 5)
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    val records = remember(empty) {
        if (empty) emptyList() else buildList {
            fun addMonth(month: Int, days: Int, bedtime: (Int) -> LocalTime) {
                repeat(days) { index ->
                    val date = LocalDate.of(2026, month, index + 1)
                    add(
                        SleepRecordEntity(
                            id = "preview-$date",
                            recordDate = date,
                            sleepDateTime = SleepDateRules.sleepDateTimeFor(date, bedtime(index)),
                            wakeDateTime = null,
                            source = SleepSource.MANUAL,
                            isEstimated = false,
                            note = null,
                            createdAt = 0L,
                            updatedAt = 0L,
                        ),
                    )
                }
            }
            addMonth(10, 3) { LocalTime.of(2, 0).plusMinutes(it * 30L) }
            addMonth(9, 18) { LocalTime.of(23, 45) }
            addMonth(7, 12) { LocalTime.of(0, 18) }
        }
    }
    val yearRecords = remember(records, year) { records.filter { it.recordDate.year == year } }
    BlueTheme(darkTheme = false) {
        SleepPager { page ->
            if (page == 0) {
                SleepArchiveYearContent(
                    year = year, today = today, records = yearRecords, onYear = { year = it },
                    onOpenMonth = { _, _ -> }, onAdd = {}, onBack = {}, showTopBar = false,
                )
            }
        }
    }
}
