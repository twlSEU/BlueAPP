package com.example.blue.feature.accounting

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountRepository
import com.example.blue.feature.common.DeleteConfirmationDialog
import com.example.blue.feature.payment.PaymentLink
import com.example.blue.model.AccountSummary
import com.example.blue.model.AccountType
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val ExpenseShades = listOf(
    Color(0xFFEAF3FD), Color(0xFFDCEBFC), Color(0xFFCBE1FC), Color(0xFFADCEFA), Color(0xFF5C80AF),
)
private val CalendarSecondary = Color(0xFF50667E)
private val TodayOutline = Color(0xFF779BCB)
private val CalendarCellShape = RoundedCornerShape(7.dp)

@Composable
internal fun AccountingCalendarScreen(
    repository: AccountRepository,
    onAddEntry: (LocalDate) -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenPayments: () -> Unit,
) {
    val today = LocalDate.now()
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today)) }
    var selected by rememberSaveable { mutableStateOf<LocalDate?>(today) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val data = key(repository, month) {
        val flow = remember {
            repository.observeMonth(month).map(::AccountingCalendarMonth).flowOn(Dispatchers.Default)
        }
        flow.collectAsStateWithLifecycle(initialValue = null).value
    }
    // Pick the most recent recorded day once, without moving the selection on later edits.
    LaunchedEffect(month, data) {
        if (selected == null && data != null) {
            selected = data.daily.keys.maxOrNull() ?: month.atDay(1)
        }
    }
    val date = selected ?: data?.daily?.keys?.maxOrNull() ?: month.atDay(1)
    var deleteId by remember(date) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    deleteId?.let { id ->
        val entry = data?.entriesByDate?.get(date)?.firstOrNull { it.entry.id == id }?.entry
        if (entry != null) {
            val type = if (entry.type == AccountType.INCOME) "收入" else "支出"
            DeleteConfirmationDialog(
                title = "删除账目？",
                message = "“${entry.name}” · $type ¥${AmountUtils.formatCents(entry.amountInCents)}\n删除后将无法恢复。",
                onDismiss = { deleteId = null },
                onConfirm = {
                    if (deleteId == id) {
                        deleteId = null
                        scope.launch {
                            try {
                                repository.deleteEntry(id)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                Toast.makeText(context, "删除账目失败，请稍后重试", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
            )
        }
    }
    if (showPicker) {
        CalendarMonthPicker(
            month = month, today = today,
            onDismiss = { showPicker = false },
            onSelect = { next ->
                showPicker = false
                month = next
                selected = if (next == YearMonth.from(today)) today else null
            },
            onOpenArchive = {
                showPicker = false
                onOpenArchive()
            },
            onOpenPayments = {
                showPicker = false
                onOpenPayments()
            },
        )
    }
    AccountingCalendarContent(
        today = today, date = date, data = data,
        onChooseMonth = { showPicker = true },
        onSelectDay = {
            month = YearMonth.from(it)
            selected = it
        },
        onAdd = { onAddEntry(date) },
        onOpenDay = { onOpenDay(date) },
        onOpenEntry = onOpenEntry,
        onRequestDelete = { deleteId = it },
    )
}

@Composable
private fun AccountingCalendarContent(
    today: LocalDate,
    date: LocalDate,
    data: AccountingCalendarMonth?,
    onChooseMonth: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    onAdd: () -> Unit,
    onOpenDay: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onRequestDelete: (String) -> Unit,
) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    val entries = data?.entriesByDate?.get(date).orEmpty()
    Box(Modifier.fillMaxSize().background(BrowseBackground), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 22.dp),
        ) {
            item(key = "month-header") {
                AccountingHeader("年月", onAdd) {
                    AccountingPeriodButton("${date.year}年${date.monthValue}月", onChooseMonth)
                }
                Spacer(Modifier.height(14.dp))
                AccountingSummaryCard(data?.summary, "本月支出", hidden) { hidden = !hidden }
                Spacer(Modifier.height(14.dp))
            }
            item(key = "calendar") {
                ExpenseCalendar(date, today, data?.daily.orEmpty(), onSelectDay)
            }
            if (data == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = BrowseAccent, strokeWidth = 2.dp)
                    }
                }
            } else {
                item(key = "day-total") {
                    CalendarDayHeader(date, today, data.daily[date]?.expenseInCents ?: 0L, onOpenDay)
                }
                if (entries.isEmpty()) {
                    item(key = "empty-day") {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BrowseSurface)
                                .clickable(role = Role.Button, onClick = onAdd).padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text("当天暂无账目", color = BrowseMuted, fontSize = 14.sp)
                            Spacer(Modifier.width(16.dp))
                            Icon(painterResource(R.drawable.ic_home_add), null, Modifier.size(18.dp), BrowseAccent)
                            Text("记一笔", color = BrowseAccent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
                itemsIndexed(entries, key = { _, item -> "entry-${item.entry.id}" }) { index, item ->
                    AccountingEntryRow(
                        item = item, first = index == 0, last = index == entries.lastIndex,
                        onClick = { onOpenEntry(item.entry.id) },
                        onLongClick = { onRequestDelete(item.entry.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseCalendar(
    selected: LocalDate,
    today: LocalDate,
    daily: Map<LocalDate, AccountSummary>,
    onSelectDay: (LocalDate) -> Unit,
) {
    val month = YearMonth.from(selected)
    val weeks = remember(month) { calendarWeeks(month) }
    Column(
        Modifier.fillMaxWidth().background(BrowseSurface, RoundedCornerShape(19.dp))
            .padding(horizontal = 6.dp, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "支出日历", Modifier.weight(1f), color = BrowseText, fontWeight = FontWeight.Bold,
                fontSize = 18.sp, maxLines = 1, autoSize = TextAutoSize.StepBased(12.sp, 18.sp),
            )
            ExpenseScale()
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp)) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                Text(
                    label, Modifier.weight(1f), textAlign = TextAlign.Center, color = BrowseMuted,
                    fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium,
                )
            }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    ExpenseDateCell(
                        day = day, today = today, selected = day == selected,
                        inMonth = day.month == month.month, expense = daily[day]?.expenseInCents ?: 0L,
                        modifier = Modifier.weight(1f), onClick = { onSelectDay(day) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseScale() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "每日支出由少到多，按20、30、50、100元分为五档"
        },
    ) {
        Text("少", Modifier.padding(end = 4.dp), color = BrowseMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        ExpenseShades.forEach { shade ->
            Box(Modifier.size(12.dp).background(shade, RoundedCornerShape(3.dp)))
        }
        Text("多", Modifier.padding(start = 4.dp), color = BrowseMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ExpenseDateCell(
    day: LocalDate,
    today: LocalDate,
    selected: Boolean,
    inMonth: Boolean,
    expense: Long,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val isToday = inMonth && day == today
    val level = if (inMonth) calendarExpenseLevel(expense) else null
    val background = level?.let { ExpenseShades[it] } ?: Color.Transparent
    val dark = level == ExpenseShades.lastIndex
    val amount = remember(expense) { calendarExpenseLabel(expense) }
    val description = buildString {
        append("${day.year}年${day.monthValue}月${day.dayOfMonth}日")
        if (isToday) append("，今天")
        if (level != null) append("，支出${AmountUtils.formatCents(expense)}元")
    }
    val outline = when {
        selected && !isToday -> Modifier.border(1.5.dp, BrowseAccent, CalendarCellShape)
        isToday -> Modifier.border(1.dp, TodayOutline, CalendarCellShape)
        else -> Modifier
    }
    val dayColor = when {
        dark -> Color.White
        !inMonth || day > today -> Color(0xFF8593A9)
        isToday && level == null -> Color(0xFF597DA8)
        else -> BrowseText
    }
    val captionColor = when {
        dark -> Color.White
        isToday && level == null -> Color(0xFF597DA8)
        else -> CalendarSecondary
    }
    // Keep the full grid slot tappable, including the gutter around each colored tile.
    Box(
        modifier.clip(CalendarCellShape)
            .selectable(selected, enabled = day <= today, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 3.5.dp, vertical = 5.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().background(background, CalendarCellShape).then(outline)
                .heightIn(min = 42.dp).padding(horizontal = 1.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                day.dayOfMonth.toString(), color = dayColor, fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.sp, maxLines = 1,
                autoSize = TextAutoSize.StepBased(10.sp, 15.sp),
            )
            Text(
                when {
                    level != null -> amount
                    isToday -> "今天"
                    else -> ""
                },
                Modifier.fillMaxWidth(), color = captionColor,
                fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(5.sp, 11.sp, 0.5.sp),
            )
        }
    }
}

@Composable
private fun CalendarDayHeader(date: LocalDate, today: LocalDate, expense: Long, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 5.dp)
            .clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "查看当天账目", onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 2.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${date.monthValue}月${date.dayOfMonth}日", Modifier.weight(1f, fill = false),
                color = BrowseText, fontWeight = FontWeight.Bold, letterSpacing = 0.sp, maxLines = 1,
                autoSize = TextAutoSize.StepBased(10.sp, 18.sp),
            )
            if (date == today) {
                Text("今天", Modifier.padding(start = 7.dp), fontSize = 13.sp, color = BrowseMuted)
            }
        }
        val amount = AmountUtils.formatCents(expense)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = BrowseMuted, fontWeight = FontWeight.Medium)) { append("支出 ") }
                append("¥" + amount.replace(",", ",\u200B"))
            },
            Modifier.weight(1.1f).padding(start = 4.dp), textAlign = TextAlign.End,
            color = BrowseText, letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold,
            maxLines = if (amount.length > 13) 2 else 1, autoSize = TextAutoSize.StepBased(8.sp, 16.sp),
        )
        Icon(painterResource(R.drawable.ic_home_chevron_right), "当天明细", Modifier.size(12.dp, 18.dp), BrowseMuted)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarMonthPicker(
    month: YearMonth,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSelect: (YearMonth) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenPayments: () -> Unit,
) {
    var year by rememberSaveable { mutableIntStateOf(month.year) }
    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        containerColor = Color(0xFFF7FAFE),
        scrimColor = Color(0x630B1C34),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("选择年月", Modifier.weight(1f), color = BrowseText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { onSelect(YearMonth.from(today)) }) {
                    Text("回到今天", color = BrowseAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).background(BrowseTrack, CircleShape)) {
                    Icon(painterResource(R.drawable.ic_close), "关闭年月选择", Modifier.size(19.dp), BrowseMuted)
                }
            }
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AccountingYearButton(previous = true, enabled = year > 1) { year-- }
                Text("${year}年", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = BrowseText)
                AccountingYearButton(previous = false, enabled = year < today.year) { year++ }
            }
            AccountingMonthGrid(
                selectedMonth = month.monthValue.takeIf { year == month.year },
                lastMonth = if (year == today.year) today.monthValue else 12,
                onSelect = { onSelect(YearMonth.of(year, it)) },
            )
            HorizontalDivider(Modifier.padding(top = 6.dp), color = BrowseBorder)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                    .clickable(role = Role.Button, onClick = onOpenArchive).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("按年查看", Modifier.weight(1f), color = BrowseText, fontWeight = FontWeight.Medium)
                Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(14.dp, 20.dp), BrowseMuted)
            }
            PaymentLink(onOpenPayments)
        }
    }
}

@Preview(name = "年月 · 支出日历", widthDp = 390, heightDp = 844, showBackground = true)
@Preview(name = "年月 · 窄屏", widthDp = 320, heightDp = 800, showBackground = true)
@Preview(name = "年月 · 大字体", widthDp = 390, heightDp = 1000, fontScale = 1.5f, showBackground = true)
@Composable
private fun AccountingCalendarPreview() {
    val date = LocalDate.of(2026, 12, 26)
    val item = accountingBrowsePreviewState().items.first { it.entry.type == AccountType.EXPENSE }
    val sample = listOf(
        750L, 2180L, 1609L, 12963L, 4936L, 32515L, 572L, 0L, 0L, 0L, 1840L, 2378L,
        14500L, 9408L, 4014L, 9077L, 3128L, 5705L, 110538L, 28575L, 35286L, 49492L,
        10131L, 122392L,
    ).mapIndexedNotNull { index, cents ->
        if (cents == 0L) null else item.copy(
            entry = item.entry.copy(id = "sample-$index", entryDate = date.withDayOfMonth(index + 1), amountInCents = cents),
        )
    }
    BlueTheme(darkTheme = false) {
        AccountingPager {
            AccountingCalendarContent(date, date, AccountingCalendarMonth(sample), {}, {}, {}, {}, {}, {})
        }
    }
}
