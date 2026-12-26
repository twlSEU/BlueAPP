package com.example.blue.feature.sleep

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.blue.R
import com.example.blue.core.util.SleepDateRules
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.repository.SleepRepository
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@Composable
fun SleepSummaryScreen(
    repository: SleepRepository,
    onOpenDay: (LocalDate) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showTopBar: Boolean = true,
) {
    val factory = remember(repository) { SleepSummaryViewModel.factory(repository) }
    val vm: SleepSummaryViewModel = viewModel(factory = factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<SleepRecordEntity?>(null) }
    pendingDelete?.let { SleepDeleteDialog(it, repository) { pendingDelete = null } }
    Box(modifier) {
        SleepSummaryContent(
            selection, state, vm::setMode, vm::openYear, vm::openMonth, vm::retry,
            onOpenDay, { pendingDelete = it }, onBack, showTopBar,
        )
    }
}

@Composable
private fun SleepSummaryContent(
    selection: SleepSummarySelection,
    state: SleepSummaryUiState,
    onSetMode: (SleepSummaryMode) -> Unit,
    onYear: (Int) -> Unit,
    onMonth: (YearMonth) -> Unit,
    onRetry: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onDelete: (SleepRecordEntity) -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean,
) {
    val monthly = selection.mode == SleepSummaryMode.MONTH
    val month = selection.selectedMonth
    var pickingMonth by rememberSaveable { mutableStateOf(false) }
    SleepPage(showTopBar, onBack, "总结", actions = {
        if (monthly) {
            SleepPill("${month.year}年${month.monthValue}月") { pickingMonth = true }
        } else {
            SleepYearPicker(selection.selectedYear, onYear)
        }
    }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 5.dp)
            .background(Color(0xFFDFEAF9), CircleShape).selectableGroup().padding(3.dp)) {
            SleepSummaryMode.entries.forEach { mode ->
                val active = selection.mode == mode
                Box(Modifier.weight(1f).clip(CircleShape).background(if (active) Color.White else Color.Transparent)
                    .selectable(active, role = Role.Tab) { onSetMode(mode) }.heightIn(min = 36.dp),
                    contentAlignment = Alignment.Center) {
                    Text(if (mode == SleepSummaryMode.MONTH) "月度" else "年度", fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, color = if (active) SleepBlue else SleepMuted)
                }
            }
        }
        when {
            state is SleepSummaryUiState.Error -> Column(
                Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(state.message, color = SleepMuted)
                TextButton(onRetry) { Text("重试", color = SleepBlue) }
            }
            state is SleepSummaryUiState.Ready && state.mode == selection.mode &&
                state.selectedYear == selection.selectedYear && state.selectedMonth == month -> {
                key(state.mode, state.selectedYear, month) {
                    SleepReport(state, onOpenDay, onDelete, onMonth)
                }
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SleepBlue)
            }
        }
    }
    if (pickingMonth) {
        SleepMonthPicker(month, onDismiss = { pickingMonth = false }) {
            onMonth(it)
            pickingMonth = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepMonthPicker(month: YearMonth, onDismiss: () -> Unit, onMonth: (YearMonth) -> Unit) {
    val current = YearMonth.now()
    var year by rememberSaveable { mutableIntStateOf(month.year) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFFF5F9FF)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SleepTitle("选择月份", Modifier.weight(1f))
                SleepYearPicker(year) { year = it }
            }
            repeat(3) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(4) { column ->
                        val option = YearMonth.of(year, row * 4 + column + 1)
                        val active = month == option
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                            .background(if (active) SleepBlue else Color.White)
                            .selectable(active, enabled = option <= current) { onMonth(option) }
                            .heightIn(min = 45.dp), contentAlignment = Alignment.Center) {
                            Text("${option.monthValue}月", fontWeight = FontWeight.Medium,
                                color = when {
                                    active -> Color.White
                                    option > current -> Color(0xFFB4C3D9)
                                    else -> SleepInk
                                })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepReport(
    state: SleepSummaryUiState.Ready,
    onOpenDay: (LocalDate) -> Unit,
    onDelete: (SleepRecordEntity) -> Unit,
    onMonth: (YearMonth) -> Unit,
) {
    val monthly = state.mode == SleepSummaryMode.MONTH
    val stats = state.statistics
    val byDate = remember(state.records) { state.records.associateBy { it.recordDate } }
    val today = LocalDate.now()
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 9.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        item("overview") {
            SleepOverview(if (monthly) "月度平均入睡" else "年度平均入睡", stats)
        }
        item("range") {
            Row(Modifier.fillMaxWidth().background(SleepSurface, SleepShape).padding(horizontal = 19.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                SleepMetric("最早入睡", stats.earliestBedtime.displayTime(), Modifier.weight(1f))
                VerticalDivider(Modifier.height(30.dp), color = SleepRule)
                SleepMetric("最晚入睡", stats.latestBedtime.displayTime(), Modifier.weight(1f).padding(start = 19.dp))
            }
        }
        if (monthly) {
            item("calendar") {
                SleepCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SleepTitle("入睡日历", Modifier.weight(1f))
                        Text("早", fontSize = 11.sp, color = SleepMuted)
                        SleepHeatColors.forEach {
                            Spacer(Modifier.padding(start = 3.dp).size(10.dp).background(it, RoundedCornerShape(3.dp)))
                        }
                        Text(" 晚", fontSize = 11.sp, color = SleepMuted)
                    }
                    SleepCalendar(state.selectedMonth, byDate, today, true, onOpenDay, onDelete)
                    if (state.records.isEmpty()) {
                        Text("这个月还没有记录，轻点日期即可补记。", fontSize = 13.sp, color = SleepMuted)
                    }
                }
            }
        }
        if (state.records.isNotEmpty()) {
            item("trend") { SleepTrend(state) }
        }
        item("legend") {
            SleepCard {
                SleepTitle("入睡时间等级")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("23时前", "23–00", "00–01", "01–02", "02–03", "03时后").forEachIndexed { i, label ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Spacer(Modifier.fillMaxWidth().height(10.dp).background(SleepHeatColors[i], RoundedCornerShape(4.dp)))
                            Text(label, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                                autoSize = TextAutoSize.StepBased(8.sp, 11.sp), maxLines = 1, color = SleepMuted)
                        }
                    }
                }
                Text("从 00:00 起计为熬夜，凌晨 6 点前的入睡记录归入前一天。",
                    fontSize = 12.sp, lineHeight = 18.sp, color = SleepMuted)
            }
        }
        if (!monthly) {
            item("annual") {
                SleepTitle("全年入睡日历")
                Text(if (state.records.isEmpty()) "这一年还没有记录，轻点日期即可补记。"
                    else "点击月份查看月度总结，长按已有记录可删除。",
                    Modifier.padding(top = 4.dp), color = SleepMuted, fontSize = 13.sp)
            }
            items(12, key = { it }) { index ->
                val yearMonth = YearMonth.of(state.selectedYear, index + 1)
                val available = yearMonth <= YearMonth.from(today)
                SleepCard {
                    Row(Modifier.fillMaxWidth().clickable(enabled = available) { onMonth(yearMonth) }
                        .heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                        SleepTitle("${index + 1}月", Modifier.weight(1f))
                        Text("${state.records.count { it.recordDate.monthValue == index + 1 }} 天",
                            color = SleepMuted, fontSize = 13.sp)
                        if (available) Icon(painterResource(R.drawable.ic_home_chevron_right), null,
                            Modifier.padding(start = 6.dp).size(16.dp), SleepBlue)
                    }
                    SleepCalendar(yearMonth, byDate, today, false, onOpenDay, onDelete)
                }
            }
        }
    }
}

internal fun sleepCalendarCells(month: YearMonth): List<LocalDate?> {
    val leading = month.atDay(1).dayOfWeek.value - 1
    val cells = List(leading) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    return cells + List((7 - cells.size % 7) % 7) { null }
}

@Composable
private fun SleepCalendar(
    month: YearMonth,
    records: Map<LocalDate, SleepRecordEntity>,
    today: LocalDate,
    showTime: Boolean,
    onOpenDay: (LocalDate) -> Unit,
    onDelete: (SleepRecordEntity) -> Unit,
) {
    val cells = remember(month) { sleepCalendarCells(month) }
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
    val cellHeight = (if (showTime) 49.dp else 36.dp) * scale
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth()) {
            "一二三四五六日".forEach { day ->
                Text(day.toString(), Modifier.weight(1f), color = SleepMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val record = records[date]
                        val level = record?.bedtime()?.let(SleepDateRules::latenessLevel)
                        val future = date > today
                        val ink = when {
                            future -> Color(0xFFB4C1D5)
                            level != null && level >= 4 -> Color.White
                            else -> SleepInk
                        }
                        val shape = RoundedCornerShape(9.dp)
                        val actions = if (future) Modifier else Modifier.sleepDayActions(date, record, onOpenDay, onDelete)
                        val outline = if (date == today) Modifier.border(1.5.dp, SleepBlue, shape) else Modifier
                        Column(Modifier.weight(1f).height(cellHeight).clip(shape)
                            .background(level?.let { SleepHeatColors[it] } ?: Color(0xFFF5F8FD))
                            .then(outline).then(actions).padding(horizontal = 1.dp, vertical = 3.dp)
                            .semantics { contentDescription = "${date.year}年${date.monthValue}月${date.dayOfMonth}日" },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            Text(date.dayOfMonth.toString(), Modifier.weight(1f, fill = false),
                                fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1,
                                autoSize = TextAutoSize.StepBased(9.sp, if (showTime) 15.sp else 13.sp))
                            if (showTime && (record != null || date == today)) {
                                Text(record?.bedtime()?.displayTime() ?: "今天", Modifier.fillMaxWidth().height(16.dp * scale),
                                    textAlign = TextAlign.Center, color = if (record == null) SleepBlue else ink,
                                    autoSize = TextAutoSize.StepBased(6.sp, 11.sp, .5.sp), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun sleepTrendTimes(state: SleepSummaryUiState.Ready): List<LocalTime?> {
    if (state.mode == SleepSummaryMode.MONTH) {
        val times = state.records.associate { it.recordDate to it.bedtime() }
        return (1..state.selectedMonth.lengthOfMonth()).map { times[state.selectedMonth.atDay(it)] }
    }
    val months = state.records.groupBy { it.recordDate.monthValue }
    return (1..12).map { month ->
        SleepDateRules.averageBedtime(months[month].orEmpty().map { it.bedtime() })
    }
}

@Composable
private fun SleepTrend(state: SleepSummaryUiState.Ready) {
    val annual = state.mode == SleepSummaryMode.YEAR
    val times = remember(state) { sleepTrendTimes(state) }
    val values = times.map { it?.let(SleepDateRules::continuousMinutes) }
    val present = values.filterNotNull()
    if (present.isEmpty()) return
    val start = minOf(present.min() / 60, 23)
    val end = maxOf((present.max() + 59) / 60, 25)
    val step = (end - start + 3) / 4
    val labels = (start..end step step).toList().let { if (it.last() < end) it + (it.last() + step) else it }
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = SleepMuted, fontSize = 10.sp)
    val unit = if (annual) "月" else "日"
    SleepCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SleepTitle("入睡趋势", Modifier.weight(1f))
            Text(if (annual) "每月平均" else "每日入睡", color = SleepMuted, fontSize = 12.sp)
        }
        Canvas(Modifier.fillMaxWidth().height(160.dp).semantics {
            contentDescription = times.mapIndexedNotNull { index, time ->
                time?.let { "${index + 1}$unit ${it.displayTime()}" }
            }.joinToString("，")
        }) {
            val left = measurer.measure("00:00", style).size.width + 8.dp.toPx()
            val top = 10.dp.toPx()
            val bottom = size.height - 24.dp.toPx()
            val width = (size.width - left - 14.dp.toPx()).coerceAtLeast(1f)
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            fun x(i: Int) = left + width * i / values.lastIndex
            fun y(minutes: Int) = top + (bottom - top) * (minutes - start * 60) / ((labels.last() - start) * 60)
            labels.forEach { hour ->
                val label = measurer.measure(LocalTime.of(hour % 24, 0).displayTime(), style)
                val line = y(hour * 60)
                drawText(label, topLeft = Offset(0f, line - label.size.height / 2f))
                drawLine(SleepRule, Offset(left, line), Offset(left + width, line), 1.dp.toPx(), pathEffect = dash)
            }
            val ticks = if (annual) listOf(0, 2, 4, 6, 8, 11) else listOf(0, 6, 13, 20, values.lastIndex)
            ticks.forEach { index ->
                val label = measurer.measure("${index + 1}$unit", style)
                drawText(label, topLeft = Offset(x(index) - label.size.width / 2f, bottom + 6.dp.toPx()))
            }
            var previous: Offset? = null
            values.forEachIndexed { index, value ->
                val point = value?.let { Offset(x(index), y(it)) }
                val from = previous
                if (point != null) {
                    if (from != null) drawLine(SleepBlue, from, point, 1.8.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(SleepBlue, if (annual) 3.5.dp.toPx() else 2.5.dp.toPx(), point)
                }
                previous = point
            }
        }
    }
}

private fun sleepSummaryPreviewState(mode: SleepSummaryMode, empty: Boolean = false): SleepSummaryUiState.Ready {
    val month = YearMonth.of(2026, 9)
    val times = listOf(LocalTime.of(22, 40), LocalTime.of(23, 20), LocalTime.of(0, 25), LocalTime.of(1, 10), LocalTime.of(2, 15), LocalTime.of(3, 10))
    val months = if (mode == SleepSummaryMode.MONTH) listOf(9) else (1..9).toList()
    val records = if (empty) emptyList() else months.flatMap { monthValue ->
        (1..24).filter { it % 5 != 0 }.map { day ->
            val date = YearMonth.of(2026, monthValue).atDay(day)
            SleepRecordEntity(
                id = "preview-$date", recordDate = date,
                sleepDateTime = SleepDateRules.sleepDateTimeFor(date, times[(day + monthValue) % times.size]),
                wakeDateTime = null, source = SleepSource.MANUAL_CONFIRMED, isEstimated = false,
                note = null, createdAt = 0L, updatedAt = 0L,
            )
        }
    }
    return SleepSummaryUiState.Ready(mode, month, 2026, records, records.sleepStatistics())
}

@Composable
private fun SleepSummaryPreviewHost(mode: SleepSummaryMode, empty: Boolean = false) {
    val state = sleepSummaryPreviewState(mode, empty)
    BlueTheme(darkTheme = false) {
        SleepPager(initialPage = 1) {
            SleepSummaryContent(
                selection = SleepSummarySelection(mode, state.selectedMonth, state.selectedYear), state = state,
                onSetMode = {}, onYear = {}, onMonth = {}, onRetry = {}, onOpenDay = {},
                onDelete = {}, onBack = {}, showTopBar = false,
            )
        }
    }
}

@Preview(name = "睡眠总结 · 月度", widthDp = 390, heightDp = 1100, showBackground = true)
@Preview(name = "睡眠总结 · 月度窄屏", widthDp = 320, heightDp = 1100, showBackground = true)
@Preview(name = "睡眠总结 · 月度大字体", widthDp = 390, heightDp = 1350, fontScale = 1.5f, showBackground = true)
@Composable
private fun SleepMonthlySummaryPreview() {
    SleepSummaryPreviewHost(SleepSummaryMode.MONTH)
}

@Preview(name = "睡眠总结 · 年度", widthDp = 390, heightDp = 1100, showBackground = true)
@Preview(name = "睡眠总结 · 年度大字体", widthDp = 320, heightDp = 1200, fontScale = 1.5f, showBackground = true)
@Composable
private fun SleepAnnualSummaryPreview() {
    SleepSummaryPreviewHost(SleepSummaryMode.YEAR)
}

@Preview(name = "睡眠总结 · 暂无记录", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
private fun SleepEmptySummaryPreview() {
    SleepSummaryPreviewHost(SleepSummaryMode.MONTH, empty = true)
}
