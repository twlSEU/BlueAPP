package com.example.blue.feature.sleep

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.R
import com.example.blue.core.util.SleepDateRules
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.repository.SleepRepository
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.flow.map

@Composable
fun SleepArchiveYearScreen(
    repository: SleepRepository,
    onOpenMonth: (Int, Int) -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean = true,
    onAdd: (() -> Unit)? = null,
) {
    val today = remember { LocalDate.now() }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    val recordsFlow = remember(repository, year) {
        repository.observeYear(year).map<List<SleepRecordEntity>, List<SleepRecordEntity>?> { it }
    }
    val records by key(year) { recordsFlow.collectAsStateWithLifecycle(initialValue = null) }
    SleepArchiveYearContent(
        year = year,
        today = today,
        records = records,
        onYear = { year = it },
        onAdd = onAdd,
        onOpenMonth = onOpenMonth,
        onBack = onBack,
        showTopBar = showTopBar,
    )
}

@Composable
fun SleepArchiveMonthScreen(
    repository: SleepRepository,
    year: Int,
    month: Int,
    onOpenDay: (LocalDate) -> Unit,
    onBack: () -> Unit,
) {
    val yearMonth = remember(year, month) { YearMonth.of(year, month) }
    val today = remember { LocalDate.now() }
    val recordsFlow = remember(repository, yearMonth) {
        repository.observeMonth(yearMonth).map<List<SleepRecordEntity>, List<SleepRecordEntity>?> { it }
    }
    val records by recordsFlow.collectAsStateWithLifecycle(initialValue = null)
    var pendingDelete by remember { mutableStateOf<SleepRecordEntity?>(null) }
    pendingDelete?.let { SleepDeleteDialog(it, repository) { pendingDelete = null } }
    SleepArchiveMonthContent(
        onDelete = { pendingDelete = it },
        yearMonth = yearMonth,
        today = today,
        records = records,
        onOpenDay = onOpenDay,
        onBack = onBack,
    )
}

@Composable
private fun SleepArchiveMonthContent(
    yearMonth: YearMonth,
    today: LocalDate,
    records: List<SleepRecordEntity>?,
    onOpenDay: (LocalDate) -> Unit,
    onBack: () -> Unit,
    onDelete: (SleepRecordEntity) -> Unit = {},
) {
    val byDate = remember(records) { records.orEmpty().associateBy { it.recordDate } }
    val days = remember(yearMonth, today) {
        val lastDay = if (yearMonth == YearMonth.from(today)) today.dayOfMonth else yearMonth.lengthOfMonth()
        if (yearMonth > YearMonth.from(today)) emptyList() else (lastDay downTo 1).map(yearMonth::atDay)
    }
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(SleepBackground).systemBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 9.dp)) {
                SleepBackButton(onBack)
                Text("${yearMonth.year}年${yearMonth.monthValue}月", Modifier.align(Alignment.Center),
                    color = SleepInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            if (records == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = SleepBlue) }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(), state = listState,
                    contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 5.dp, bottom = 25.dp),
                ) {
                    item("overview") {
                        SleepOverview("月度平均入睡", remember(records) { records.sleepStatistics() })
                        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 3.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            SleepTitle("睡眠记录", Modifier.weight(1f))
                            if (records.isNotEmpty()) Text("长按记录可删除", color = SleepMuted, fontSize = 12.sp)
                        }
                    }
                    items(days, key = LocalDate::toString) { date ->
                        val top = if (date == days.first()) 18.dp else 0.dp
                        val bottom = if (date == days.last()) 18.dp else 0.dp
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom))
                            .background(SleepSurface)) {
                            SleepDayRow(date, date == today, byDate[date], onOpenDay, onDelete)
                            if (date != days.last()) HorizontalDivider(Modifier.padding(start = 72.dp, end = 12.dp), color = SleepRule)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepDayRow(
    date: LocalDate,
    today: Boolean,
    record: SleepRecordEntity?,
    onOpen: (LocalDate) -> Unit,
    onDelete: (SleepRecordEntity) -> Unit,
) {
    val level = record?.bedtime()?.let(SleepDateRules::latenessLevel)
    val fill = level?.let { SleepHeatColors[it] } ?: Color(0xFFF0F5FB)
    val ink = when {
        level == null -> SleepMuted
        level >= 4 -> Color.White
        else -> SleepInk
    }
    Row(Modifier.fillMaxWidth().sleepDayActions(date, record, onOpen, onDelete)
        .heightIn(min = 74.dp).padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.width(46.dp).background(fill, RoundedCornerShape(13.dp)).padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(date.dayOfMonth.toString(), fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = ink)
            Text(if (today) "今天" else "周" + "一二三四五六日"[date.dayOfWeek.value - 1],
                color = ink, fontSize = 11.sp, lineHeight = 16.sp)
        }
        if (record == null) {
            Text("未记录", Modifier.weight(1f), color = SleepMuted, fontSize = 15.sp)
            Row(Modifier.background(Color(0xFFEAF3FF), CircleShape).padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_home_add), null, Modifier.size(14.dp), SleepBlue)
                Text(" 补记", color = SleepBlue, fontSize = 13.sp)
            }
        } else {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(record.bedtime().displayTime(), fontWeight = FontWeight.SemiBold, color = SleepInk,
                        fontSize = 19.sp, lineHeight = 24.sp)
                    Text(if (record.sleepDateTime.toLocalDate() > date) "  次日入睡" else "  入睡",
                        fontSize = 12.sp, color = SleepMuted)
                }
                val wake = record.wakeDateTime?.let { " · ${it.toLocalTime().displayTime()} 起床" }.orEmpty()
                Text(record.source.label(record.isEstimated) + wake, color = SleepMuted, fontSize = 12.sp, lineHeight = 17.sp)
                record.note?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = SleepMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(17.dp), SleepMuted)
        }
    }
}

@Preview(name = "睡眠 · 月份 · 设计", group = "睡眠月份", showBackground = true, widthDp = 390, heightDp = 690)
@Preview(name = "睡眠 · 月份 · 手机", group = "睡眠月份", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844)
@Preview(name = "睡眠 · 月份 · 窄屏", group = "睡眠月份", showBackground = true, showSystemUi = true, widthDp = 320, heightDp = 800)
@Preview(name = "睡眠 · 月份 · 大字体", group = "睡眠月份", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 1000, fontScale = 1.5f)
@Composable
private fun SleepArchiveMonthPreview() {
    val yearMonth = YearMonth.of(2026, 10)
    val records = remember {
        listOf(LocalTime.of(3, 6), LocalTime.of(2, 12), LocalTime.of(2, 12), LocalTime.of(2, 10))
            .mapIndexed { index, bedtime ->
                val date = yearMonth.atDay(index + 1)
                SleepRecordEntity(
                    id = "preview-$date",
                    recordDate = date,
                    sleepDateTime = SleepDateRules.sleepDateTimeFor(date, bedtime),
                    wakeDateTime = null,
                    source = SleepSource.MANUAL_CONFIRMED,
                    isEstimated = false,
                    note = null,
                    createdAt = 0L,
                    updatedAt = 0L,
                )
            }
    }
    BlueTheme(darkTheme = false) {
        SleepArchiveMonthContent(
            yearMonth = yearMonth,
            today = yearMonth.atDay(6),
            records = records,
            onOpenDay = {},
            onBack = {},
        )
    }
}

@Preview(name = "睡眠 · 月份 · 无记录", group = "睡眠月份", showBackground = true, widthDp = 390, heightDp = 690)
@Composable
private fun SleepArchiveMonthEmptyPreview() {
    val yearMonth = YearMonth.of(2026, 10)
    BlueTheme(darkTheme = false) {
        SleepArchiveMonthContent(
            yearMonth = yearMonth,
            today = yearMonth.atDay(6),
            records = emptyList(),
            onOpenDay = {},
            onBack = {},
        )
    }
}
