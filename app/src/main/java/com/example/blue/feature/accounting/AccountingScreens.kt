package com.example.blue.feature.accounting

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.expenseDefaults
import com.example.blue.data.retiredExpenseIds
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.feature.payment.PendingPayment
import com.example.blue.feature.payment.sourceLabel
import com.example.blue.data.local.entity.AccountEntryWithCategory
import com.example.blue.data.repository.AccountRepository
import com.example.blue.data.repository.AccountMonthlyAggregate
import com.example.blue.data.repository.AccountPeriodSummary
import com.example.blue.feature.common.AppBackButton
import com.example.blue.feature.common.AppAnimatedFloatingAction
import com.example.blue.feature.common.AppDatePickerDialog
import com.example.blue.feature.common.AppDateTimeSelectorRow
import com.example.blue.feature.common.AppTimePickerDialog
import com.example.blue.feature.common.DeleteConfirmationDialog
import com.example.blue.feature.common.FeatureHubScreen
import com.example.blue.feature.common.FeatureHubTab
import com.example.blue.feature.common.FeatureHubTabStyle
import com.example.blue.feature.common.appScaffoldContentWindowInsets
import com.example.blue.model.AccountSummary
import com.example.blue.model.AccountType
import com.example.blue.model.toAccountSummary
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val accountDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val accountTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private val AccountingBackground = Color(0xFFF6F8FC)
private val AccountingSurface = Color(0xFFFEFFFF)
private val AccountingText = Color(0xFF2D4555)
private val AccountingMuted = Color(0xFF748895)
private val AccountingFogBlue = Color(0xFF86A5BA)
private val AccountingAccent = Color(0xFF3D7BE5)
private val AccountingAccentSoft = Color(0xFFEAF3FF)
private val AccountingIncome = Color(0xFF3F8D78)
private val AccountingIncomeSoft = Color(0xFFEAF6F1)
private val AccountingExpense = Color(0xFFC96868)
private val AccountingExpenseSoft = Color(0xFFFFEEEE)
private val AccountingBorder = Color(0xFFDCE7EE)
private val AccountingCardShape = RoundedCornerShape(24.dp)
private val AccountingExpenseHeatColors = listOf(
    Color(0xFFC5F0DA), Color(0xFFADE6C2), Color(0xFFFFE894),
    Color(0xFFFFC58B), Color(0xFFFF9B8D), Color(0xFFE75069),
)

internal val AccountingArchiveAccent = Color(0xFF15355C)
private val AccountingMonthIncome = Color(0xFF009F92)
private val AccountingMonthExpense = Color(0xFFFF5065)
private val AccountingMonthDivider = Color(0xFFE7EFF8)
private val AccountingCalendarEmpty = Color(0xFFF2F7FB)
private val ArchiveBackground = Color(0xFFF5F8FD)
private val ArchiveSurface = Color(0xFFFBFDFF)
private val ArchiveMuted = Color(0xFF8A9DB8)
private val ArchiveIncome = Color(0xFF00AA91)
private val ArchiveExpense = Color(0xFFFF5C73)
private val ArchiveShadow = Color(0xFF7394BE).copy(alpha = 0.08f)
private val ArchiveMonthAccents = listOf(
    Color(0xFFB7DDFF), Color(0xFFC8B4FF), Color(0xFFA5E7DA), Color(0xFFFFD3A2),
    Color(0xFFFFC2C8), Color(0xFFFFD29A), Color(0xFFC8B1FF), Color(0xFFA3E8DA),
    Color(0xFFB4D4FF), Color(0xFFB6DFFF), Color(0xFFAFDFDF), Color(0xFFD4C1FF),
)
internal val AccountingArchiveTabStyle = FeatureHubTabStyle(
    backgroundColor = ArchiveBackground,
    selectedColor = AccountingArchiveAccent,
    unselectedColor = ArchiveMuted,
    fontSize = 16.sp,
    indicatorWidth = 26.dp,
    showDivider = false,
)

internal fun accountingExpenseHeatLevel(cents: Long): Int? = when {
    cents <= 0L -> null
    cents <= 2_000L -> 0
    cents <= 3_000L -> 1
    cents <= 4_000L -> 2
    cents <= 5_000L -> 3
    cents <= 10_000L -> 4
    else -> 5
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountingYearScreen(
    repository: AccountRepository,
    onOpenMonth: (Int, Int) -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean = true,
    paymentLink: (@Composable () -> Unit)? = null,
) {
    val today = remember { LocalDate.now() }
    val currentYear = today.year
    var year by rememberSaveable { mutableIntStateOf(currentYear) }
    val monthlyAggregates by remember(repository, year) {
        repository.observeMonthlyAggregates(year)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val displayedMonths = remember(year, today) { accountingMonthsForYear(year, today) }

    AccountingYearContent(
        year = year,
        currentYear = currentYear,
        displayedMonths = displayedMonths,
        paymentLink = paymentLink,
        monthlyAggregates = monthlyAggregates,
        onYearChange = { year = it },
        onOpenMonth = onOpenMonth,
        onBack = onBack,
        showTopBar = showTopBar,
    )
}

@Composable
private fun AccountingYearContent(
    year: Int,
    currentYear: Int,
    displayedMonths: List<Int>,
    paymentLink: (@Composable () -> Unit)? = null,
    monthlyAggregates: List<AccountMonthlyAggregate>,
    onYearChange: (Int) -> Unit,
    onOpenMonth: (Int, Int) -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean,
) {
    val grouped = remember(monthlyAggregates) { monthlyAggregates.associateBy { it.month } }
    Scaffold(
        containerColor = ArchiveBackground,
        topBar = { if (showTopBar) AccountTopBar(title = "按年月查看", onBack = onBack) },
        contentWindowInsets = appScaffoldContentWindowInsets(showTopBar),
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 14.dp, top = 16.dp, end = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "year-selector", contentType = "year-selector") {
                    AccountYearSelector(
                        year = year,
                        canMoveForward = year < currentYear,
                        onYearChange = onYearChange,
                        pillStyle = true,
                    )
                }
                if (paymentLink != null) item(key = "payments") { paymentLink() }
                items(
                    items = displayedMonths,
                    key = { month -> "$year-$month" },
                    contentType = { "account-month" },
                ) { month ->
                    val monthAggregate = grouped[month]
                    val summary = remember(monthAggregate) {
                        AccountSummary(
                            incomeInCents = monthAggregate?.incomeInCents ?: 0L,
                            expenseInCents = monthAggregate?.expenseInCents ?: 0L,
                        )
                    }
                    AccountMonthCard(
                        month = month,
                        entryCount = monthAggregate?.entryCount ?: 0,
                        summary = summary,
                        onClick = { onOpenMonth(year, month) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(180),
                            placementSpec = tween(220),
                            fadeOutSpec = tween(180),
                        ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountingMonthScreen(
    repository: AccountRepository,
    year: Int,
    month: Int,
    onOpenDay: (Int) -> Unit,
    onCreateEntry: () -> Unit,
    onBack: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    val yearMonth = remember(year, month) { YearMonth.of(year, month) }
    // An empty initial value would lay out the restored list with only its summary card
    // and clamp its saved scroll index to the top before Room emits the actual month.
    val entries by remember(repository, yearMonth) {
        repository.observeMonth(yearMonth)
            .map<List<AccountEntryWithCategory>, List<AccountEntryWithCategory>?> { it }
    }.collectAsStateWithLifecycle(initialValue = null)
    val monthSummary by remember(repository, yearMonth) {
        repository.observeMonthSummary(yearMonth)
    }.collectAsStateWithLifecycle(initialValue = emptyAccountPeriodSummary())

    AccountingMonthContent(
        yearMonth = yearMonth,
        today = today,
        entries = entries,
        monthSummary = monthSummary,
        onOpenDay = onOpenDay,
        onCreateEntry = onCreateEntry,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountingMonthContent(
    yearMonth: YearMonth,
    today: LocalDate,
    entries: List<AccountEntryWithCategory>?,
    monthSummary: AccountPeriodSummary,
    onOpenDay: (Int) -> Unit,
    onCreateEntry: () -> Unit,
    onBack: () -> Unit,
) {
    val grouped = remember(entries) { entries?.groupBy { it.entry.entryDate } }
    val summary = remember(monthSummary) {
        AccountSummary(
            incomeInCents = monthSummary.incomeInCents,
            expenseInCents = monthSummary.expenseInCents,
        )
    }
    val displayedDays = remember(grouped) { grouped?.keys?.map { it.dayOfMonth }?.sortedDescending() }
    val listState = rememberLazyListState()

    Scaffold(
        containerColor = ArchiveBackground,
        topBar = { AccountingMonthTopBar(yearMonth = yearMonth, onBack = onBack) },
        floatingActionButton = { AccountingMonthFloatingAction(onClick = onCreateEntry) },
    ) { padding ->
        if (displayedDays == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = AccountingAccent)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().align(Alignment.TopCenter),
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(contentType = "month-summary") {
                        AccountingMonthSummaryCard(monthSummary = monthSummary, summary = summary)
                    }
                    item(key = "expense-calendar", contentType = "calendar") {
                        AccountingExpenseCalendar(
                            yearMonth = yearMonth,
                            today = today,
                            entries = entries.orEmpty(),
                            onOpenDay = onOpenDay,
                        )
                    }
                    items(
                        items = displayedDays,
                        key = { day -> yearMonth.atDay(day) },
                        contentType = { "day-summary" },
                    ) { day ->
                        val date = yearMonth.atDay(day)
                        val dayEntries = grouped?.get(date).orEmpty()
                        val dailySummary = remember(dayEntries) { dayEntries.map { it.entry }.toAccountSummary() }
                        AccountDayCard(
                            date = date,
                            isToday = date == today,
                            entryCount = dayEntries.size,
                            summary = dailySummary,
                            onClick = { onOpenDay(day) },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                placementSpec = tween(220),
                                fadeOutSpec = tween(180),
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountingMonthTopBar(yearMonth: YearMonth, onBack: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().background(ArchiveBackground)
            .statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = "${yearMonth.year}年${yearMonth.monthValue}月",
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 56.dp),
            fontSize = 26.sp,
            lineHeight = 34.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.SemiBold,
            color = AccountingArchiveAccent,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 17.sp, maxFontSize = 26.sp, stepSize = 0.5.sp),
        )
        Surface(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart).size(44.dp).dropShadow(
                shape = CircleShape,
                shadow = Shadow(radius = 12.dp, color = ArchiveShadow, offset = DpOffset(0.dp, 5.dp)),
            ),
            shape = CircleShape,
            color = Color.White,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_home_chevron_right),
                    contentDescription = "返回",
                    tint = AccountingArchiveAccent,
                    modifier = Modifier.size(width = 18.dp, height = 26.dp).graphicsLayer { rotationZ = 180f },
                )
            }
        }
    }
}

@Composable
private fun AccountingMonthFloatingAction(onClick: () -> Unit) {
    val button: @Composable () -> Unit = {
        FloatingActionButton(
            onClick = onClick,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            containerColor = AccountingAccent,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_home_add), contentDescription = "记一笔", modifier = Modifier.size(28.dp))
        }
    }
    if (LocalInspectionMode.current) button() else AppAnimatedFloatingAction(content = button)
}

@Composable
private fun AccountingMonthSummaryCard(monthSummary: AccountPeriodSummary, summary: AccountSummary) {
    val supportingText = if (monthSummary.entryCount == 0) {
        "还没有账目记录"
    } else {
        buildString {
            append("共 ${monthSummary.entryCount} 笔 · ${monthSummary.recordDays} 个记账日")
            if (monthSummary.largestExpenseInCents > 0L) {
                append(" · 最大支出 ¥${AmountUtils.formatCents(monthSummary.largestExpenseInCents)}")
            }
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().dropShadow(
            shape = AccountingCardShape,
            shadow = Shadow(radius = 18.dp, color = ArchiveShadow, offset = DpOffset(0.dp, 7.dp)),
        ),
        shape = AccountingCardShape,
        colors = CardDefaults.cardColors(containerColor = ArchiveSurface),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 6.dp).size(11.dp).clip(CircleShape).background(AccountingAccent))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("本月汇总", fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = AccountingArchiveAccent)
                    Text(supportingText, fontSize = 12.sp, lineHeight = 18.sp, letterSpacing = 0.sp, color = ArchiveMuted)
                }
            }
            HorizontalDivider(color = AccountingMonthDivider)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AccountMonthAmountMetric("收入", summary.incomeInCents, AccountingMonthIncome, Modifier.weight(1f), large = true, centered = true)
                Box(Modifier.width(1.dp).height(44.dp).background(AccountingMonthDivider))
                AccountMonthAmountMetric("支出", summary.expenseInCents, AccountingMonthExpense, Modifier.weight(1f), large = true, centered = true)
            }
        }
    }
}

@Composable
private fun AccountingExpenseCalendar(
    yearMonth: YearMonth,
    today: LocalDate,
    entries: List<AccountEntryWithCategory>,
    onOpenDay: (Int) -> Unit,
) {
    val expenses = remember(entries) {
        entries.filter { it.entry.type == AccountType.EXPENSE }
            .groupBy { it.entry.entryDate }
            .mapValues { (_, daily) -> daily.sumOf { it.entry.amountInCents } }
    }
    val cells = remember(yearMonth) {
        val days = List<LocalDate?>(yearMonth.atDay(1).dayOfWeek.value - 1) { null } +
            (1..yearMonth.lengthOfMonth()).map(yearMonth::atDay)
        days + List((7 - days.size % 7) % 7) { null }
    }
    val leadingCells = yearMonth.atDay(1).dayOfWeek.value - 1
    Card(
        modifier = Modifier.fillMaxWidth().dropShadow(
            shape = AccountingCardShape,
            shadow = Shadow(radius = 18.dp, color = ArchiveShadow, offset = DpOffset(0.dp, 7.dp)),
        ),
        shape = AccountingCardShape,
        colors = CardDefaults.cardColors(containerColor = ArchiveSurface),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("每日支出", fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = AccountingArchiveAccent)
                Text("元", fontSize = 11.sp, color = ArchiveMuted)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        label, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        fontSize = 12.sp, lineHeight = 18.sp, color = ArchiveMuted,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cells.chunked(7).forEachIndexed { weekIndex, week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEachIndexed { weekdayIndex, date ->
                            val cellModifier = Modifier.weight(1f).aspectRatio(1f)
                            if (date == null) {
                                if (weekIndex * 7 + weekdayIndex < leadingCells) {
                                    Box(cellModifier.clip(RoundedCornerShape(8.dp)).background(AccountingCalendarEmpty))
                                } else {
                                    Spacer(cellModifier)
                                }
                            } else {
                                val future = date.isAfter(today)
                                val cents = expenses[date] ?: 0L
                                val level = accountingExpenseHeatLevel(cents)
                                val background = level?.let { AccountingExpenseHeatColors[it] } ?: AccountingCalendarEmpty
                                val foreground = when {
                                    level != null && level >= 4 -> Color.White
                                    future -> Color(0xFFB6C8DB)
                                    else -> AccountingArchiveAccent
                                }
                                val amount = java.math.BigDecimal.valueOf(cents, 2)
                                    .stripTrailingZeros().toPlainString()
                                Column(
                                    modifier = cellModifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Brush.linearGradient(listOf(background, background.copy(alpha = 0.85f))))
                                        .then(
                                            if (date == today) Modifier.border(1.25.dp, AccountingAccent, RoundedCornerShape(8.dp))
                                            else Modifier,
                                        )
                                        .clickable(enabled = !future) { onOpenDay(date.dayOfMonth) }
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = "${date.monthValue}月${date.dayOfMonth}日，支出${amount}元"
                                        }
                                        .padding(horizontal = 2.dp, vertical = 3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    BasicText(
                                        text = date.dayOfMonth.toString(),
                                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            lineHeight = TextUnit.Unspecified,
                                            letterSpacing = 0.sp,
                                            fontWeight = if (future) FontWeight.Normal else FontWeight.Medium,
                                            color = foreground,
                                            textAlign = TextAlign.Center,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                                    )
                                    if (!future || cents > 0L) {
                                        BasicText(
                                            text = amount,
                                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                lineHeight = TextUnit.Unspecified,
                                                letterSpacing = 0.sp,
                                                color = foreground,
                                                textAlign = TextAlign.Center,
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 11.sp, stepSize = 0.5.sp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = AccountingMonthDivider)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("20", "30", "40", "50", "100", "100+").forEachIndexed { index, label ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.size(13.dp).background(AccountingExpenseHeatColors[index], RoundedCornerShape(4.dp)))
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp,
                            lineHeight = 14.sp,
                            color = ArchiveMuted,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 9.sp, stepSize = 0.5.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccountingDayScreen(
    repository: AccountRepository,
    year: Int,
    month: Int,
    day: Int,
    onEdit: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val yearMonth = remember(year, month) { YearMonth.of(year, month) }
    val date = remember(yearMonth, day) { yearMonth.atDay(day) }
    val daily by remember(repository, date) {
        repository.observeEntriesForDate(date)
            .map<List<AccountEntryWithCategory>, List<AccountEntryWithCategory>?> { it }
    }.collectAsStateWithLifecycle(initialValue = null)
    var deleting by remember { mutableStateOf<AccountEntryWithCategory?>(null) }
    val scope = rememberCoroutineScope()

    AccountingDayScreenContent(
        date = date,
        entries = daily,
        onEdit = onEdit,
        onDelete = { deleting = it },
        onBack = onBack,
    )

    deleting?.let { target ->
        DeleteConfirmationDialog(
            title = "删除账目？",
            message = "“${target.entry.name}”删除后将无法恢复。",
            onDismiss = { deleting = null },
            onConfirm = {
                scope.launch {
                    repository.deleteEntry(target.entry.id)
                    deleting = null
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorScreen(
    repository: AccountRepository,
    entryId: String?,
    initialDate: LocalDate? = null,
    payment: PendingPayment? = null,
    confirmPayment: (suspend (AccountEntryEntity) -> Boolean)? = null,
    onManageCategories: (AccountType) -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    var loaded by remember { mutableStateOf<AccountEntryWithCategory?>(null) }
    var initialized by rememberSaveable { mutableStateOf(entryId == null) }
    var typeName by rememberSaveable { mutableStateOf(AccountType.EXPENSE.name) }
    var amount by rememberSaveable { mutableStateOf(payment?.let { accountAmountForEditing(it.cents) }.orEmpty()) }
    var name by rememberSaveable { mutableStateOf(payment?.label().orEmpty()) }
    var categoryId by rememberSaveable { mutableStateOf(payment?.categoryId.orEmpty()) }
    var possibleDuplicate by remember { mutableStateOf(false) }
    LaunchedEffect(payment) {
        if (payment != null) possibleDuplicate = repository.similarPayment(payment.cents, payment.localTime())
    }
    var date by rememberSaveable {
        mutableStateOf(defaultAccountEntryDate(initialDate).format(accountDateFormatter))
    }
    var time by rememberSaveable { mutableStateOf((payment?.localTime()?.toLocalTime() ?: LocalTime.now()).format(accountTimeFormatter)) }
    var note by rememberSaveable { mutableStateOf(payment?.let { sourceLabel(it.source) }.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showOtherCategories by rememberSaveable { mutableStateOf(false) }
    val type = AccountType.valueOf(typeName)
    val allCategories by remember(repository, type, entryId) {
        repository.observeCategories(type, includeInactive = entryId != null)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories = allCategories.filter { it.isActive || it.id == loaded?.entry?.categoryId }
    val scope = rememberCoroutineScope()
    val primaryCategories = categories.take(3)
    val remainingCategories = categories.drop(3)

    LaunchedEffect(type) {
        showOtherCategories = false
    }

    LaunchedEffect(entryId) {
        if (entryId != null) loaded = repository.observeEntry(entryId).first()
    }
    LaunchedEffect(loaded, initialized) {
        loaded?.let { item ->
            if (!initialized) {
                typeName = item.entry.type.name
                amount = accountAmountForEditing(item.entry.amountInCents)
                name = item.entry.name
                categoryId = item.entry.categoryId
                date = item.entry.entryDate.format(accountDateFormatter)
                time = item.entry.entryTime.format(accountTimeFormatter)
                note = item.entry.note.orEmpty().take(100)
                initialized = true
            }
        }
    }
    LaunchedEffect(categories, type, initialized, loaded) {
        if (categories.isEmpty() || !initialized || (entryId != null && loaded == null)) return@LaunchedEffect
        if (categories.any { it.type != type }) return@LaunchedEffect
        if (categoryId !in categories.map { it.id }) {
            categoryId = categories.firstOrNull()?.id.orEmpty()
        }
    }

    fun saveEntry() {
        if (saving) return
        val cents = AmountUtils.parseToCents(amount)
        val parsedDate = date.asDate()
        val parsedTime = time.asTime()
        when {
            cents == null -> onShowMessage("金额必须大于 0，且最多两位小数", true)
            name.isBlank() -> onShowMessage("名称不能为空", true)
            categories.none { it.id == categoryId && it.type == type } -> onShowMessage("请选择分类", true)
            parsedDate == null || parsedTime == null -> onShowMessage("账目日期或时间无效", true)
            else -> scope.launch {
                saving = true
                runCatching {
                    val entry = AccountEntryEntity(
                        id = entryId ?: payment?.id ?: UUID.randomUUID().toString(),
                        entryDate = parsedDate,
                        entryTime = parsedTime,
                        type = type,
                        amountInCents = cents,
                        name = name.trim(),
                        categoryId = categoryId,
                        note = note.trim().ifBlank { null },
                        createdAt = loaded?.entry?.createdAt ?: System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                    )
                    if (confirmPayment != null) confirmPayment(entry) else {
                        repository.saveEntry(entry)
                        true
                    }
                }.onSuccess { inserted ->
                    saving = false
                    onShowMessage(if (inserted) "账目已保存" else "此提醒已处理或已过期", !inserted)
                    onSaved()
                }.onFailure { throwable ->
                    saving = false
                    onShowMessage(throwable.message ?: "保存失败，请重试", true)
                }
            }
        }
    }

    Scaffold(
        containerColor = AccountingBackground,
        topBar = {
            AccountEditorTopBar(
                title = if (entryId == null) "新增账目" else "编辑账目",
                onBack = onBack,
            )
        },
        bottomBar = { AccountSaveBar(saving = saving, onSave = ::saveEntry) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "type") {
                AccountTypeSelector(
                    selected = type,
                    onSelected = { typeName = it.name },
                )
            }
            if (payment != null) item(key = "receipt") {
                Text(
                    if (possibleDuplicate) "前后 5 分钟内已有同金额支出，请确认是否重复。"
                    else "根据付款信息预填，时间为通知或页面识别时间，请核对后保存。",
                    color = if (possibleDuplicate) MaterialTheme.colorScheme.error else AccountingMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            item(key = "main-form") {
                AccountEditorFormCard {
                    AccountAmountField(
                        value = amount,
                        onValueChange = { amount = it },
                    )
                    AccountEditorTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "账目名称",
                        leadingIconRes = R.drawable.ic_tag,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppDateTimeSelectorRow(
                        date = date,
                        time = time,
                        onSelectDate = { showDatePicker = true },
                        onSelectTime = { showTimePicker = true },
                    )
                }
            }
            item(key = "category") {
                AccountCategorySelectionCard(
                    categories = primaryCategories,
                    expandedSelection = remainingCategories.firstOrNull { it.id == categoryId }?.name,
                    selectedCategoryId = categoryId,
                    hasMoreCategories = remainingCategories.isNotEmpty(),
                    onCategorySelected = { categoryId = it.id },
                    onExpand = { showOtherCategories = true },
                    onManageCategories = { onManageCategories(type) },
                )
            }
            item(key = "note") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccountEditorSectionTitle("备注")
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(100) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("输入备注（可选）") },
                        minLines = 3,
                        maxLines = 3,
                        supportingText = {
                            Text(
                                text = "${note.length}/100",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End,
                                color = AccountingMuted,
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = AccountingText),
                        colors = accountEditorTextFieldColors(),
                    )
                }
            }
        }
    }
    if (showDatePicker) {
        val selectedDate = date.asDate() ?: LocalDate.now()
        AppDatePickerDialog(
            selectedDate = selectedDate,
            helperText = "所有日期均可选择",
            onDismiss = { showDatePicker = false },
            onDateSelected = { selectedDate ->
                date = selectedDate.format(accountDateFormatter)
                showDatePicker = false
            },
        )
    }
    if (showTimePicker) {
        AppTimePickerDialog(
            selectedTime = time.asTime() ?: LocalTime.now(),
            onDismiss = { showTimePicker = false },
            onTimeSelected = { selectedTime ->
                time = selectedTime.format(accountTimeFormatter)
                showTimePicker = false
            },
        )
    }
    if (showOtherCategories) {
        AccountCategoryPickerDialog(
            categories = remainingCategories,
            selectedCategoryId = categoryId,
            onCategorySelected = { category ->
                categoryId = category.id
                showOtherCategories = false
            },
            onDismiss = { showOtherCategories = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    repository: AccountRepository,
    type: AccountType,
    onBack: () -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
) {
    val categories by remember(repository, type) {
        repository.observeCategories(type, includeInactive = true)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var newName by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    var deleteTarget by remember(type) { mutableStateOf<AccountCategoryEntity?>(null) }
    var deleteBusy by remember(type) { mutableStateOf(false) }

    fun handleDelete(category: AccountCategoryEntity, confirmed: Boolean) {
        if (deleteBusy || type != AccountType.EXPENSE) return
        deleteBusy = true
        scope.launch {
            try {
                if (confirmed) {
                    if (repository.deleteUnusedExpenseCategory(category.id)) {
                        onShowMessage("已删除支出分类“${category.name}”", false)
                    } else {
                        onShowMessage("分类已变化或已有账目，未删除", true)
                    }
                } else {
                    val count = repository.countCategoryUsage(category.id)
                    if (count > 0) {
                        onShowMessage("该分类下还有 $count 笔账目，无法删除。请先在「记账 → 浏览」修改分类。", true)
                    } else {
                        deleteTarget = category
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onShowMessage("无法删除分类，请稍后重试", true)
            } finally {
                deleteBusy = false
            }
        }
    }

    deleteTarget?.let { target ->
        DeleteConfirmationDialog(
            title = "删除支出分类？",
            message = "“${target.name}”下没有账目，确认删除该分类？",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                handleDelete(target, confirmed = true)
            },
        )
    }

    fun addCategory() {
        val name = newName.trim()
        if (name.isNotBlank()) {
            val defaultId = if (type == AccountType.EXPENSE) {
                expenseDefaults.entries.firstOrNull { it.value == name }?.key
            } else null
            scope.launch {
                repository.saveCategory(
                    AccountCategoryEntity(
                        id = defaultId ?: UUID.randomUUID().toString(),
                        name = name,
                        type = type,
                        isDefault = defaultId != null,
                        isActive = true,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                newName = ""
            }
        }
    }

    Scaffold(
        containerColor = AccountingBackground,
        topBar = {
            AccountTopBar(
                title = if (type == AccountType.INCOME) "收入分类" else "支出分类",
                onBack = onBack,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AccountSectionCard {
                    AccountSectionTitle(title = "新增分类", supportingText = "创建适合自己的记账分类")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = "分类名称",
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = ::addCategory,
                            enabled = newName.isNotBlank() && categories.none { it.name == newName.trim() },
                            modifier = Modifier.height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccountingAccent,
                                contentColor = Color.White,
                                disabledContainerColor = AccountingAccentSoft,
                                disabledContentColor = AccountingFogBlue,
                            ),
                        ) {
                            Text("添加", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            items(categories.sortedBy { !it.isActive }, key = AccountCategoryEntity::id) { category ->
                AccountCategoryCard(
                    category = category,
                    onActiveChange = { active ->
                        scope.launch { repository.setCategoryActive(category.id, active) }
                    },
                    onDelete = if (type == AccountType.EXPENSE) {
                        { handleDelete(category, confirmed = false) }
                    } else null,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(180),
                        placementSpec = tween(220),
                        fadeOutSpec = tween(180),
                    ),
                )
            }
        }
    }
}

@Composable
internal fun AccountYearSelector(
    year: Int,
    canMoveForward: Boolean,
    onYearChange: (Int) -> Unit,
    pillStyle: Boolean = false,
) {
    val shape = if (pillStyle) RoundedCornerShape(percent = 50) else RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().then(
            if (pillStyle) Modifier.dropShadow(
                shape = shape,
                shadow = Shadow(radius = 18.dp, color = ArchiveShadow, offset = DpOffset(0.dp, 6.dp)),
            ) else Modifier,
        ),
        shape = shape,
        color = if (pillStyle) ArchiveSurface else AccountingSurface,
        border = BorderStroke(1.dp, if (pillStyle) Color.White.copy(alpha = 0.75f) else AccountingBorder),
        shadowElevation = if (pillStyle) 0.dp else 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (pillStyle) 12.dp else 8.dp,
                vertical = if (pillStyle) 4.dp else 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = { onYearChange(year - 1) },
                modifier = Modifier.size(48.dp).semantics { contentDescription = "上一年" },
            ) {
                if (pillStyle) {
                    Icon(
                        painter = painterResource(R.drawable.ic_home_chevron_right),
                        contentDescription = null,
                        tint = AccountingArchiveAccent,
                        modifier = Modifier.size(width = 12.dp, height = 18.dp)
                            .graphicsLayer { rotationZ = 180f },
                    )
                } else {
                    Text("‹", style = MaterialTheme.typography.headlineMedium, color = AccountingFogBlue)
                }
            }
            AnimatedContent(
                targetState = year,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { width -> direction * width / 5 })
                        .togetherWith(
                            fadeOut(tween(160)) +
                                slideOutHorizontally(tween(200)) { width -> -direction * width / 5 },
                        )
                },
                label = "Accounting year transition",
            ) { displayedYear ->
                Text(
                    "${displayedYear}年",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = if (pillStyle) FontWeight.Medium else FontWeight.SemiBold,
                    color = if (pillStyle) AccountingArchiveAccent else AccountingText,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            IconButton(
                onClick = { onYearChange(year + 1) },
                enabled = canMoveForward,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "下一年" },
            ) {
                if (pillStyle) {
                    Icon(
                        painter = painterResource(R.drawable.ic_home_chevron_right),
                        contentDescription = null,
                        tint = if (canMoveForward) AccountingArchiveAccent else ArchiveMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(width = 12.dp, height = 18.dp),
                    )
                } else {
                    Text(
                        "›",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (canMoveForward) AccountingFogBlue else Color(0xFFCBD6DD),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountMonthCard(
    month: Int,
    entryCount: Int,
    summary: AccountSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "Account month card press scale",
    )
    val monthAccent = ArchiveMonthAccents[month - 1]
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .dropShadow(
                shape = AccountingCardShape,
                shadow = Shadow(radius = 18.dp, color = ArchiveShadow, offset = DpOffset(0.dp, 7.dp)),
            ),
        shape = AccountingCardShape,
        colors = CardDefaults.cardColors(containerColor = ArchiveSurface),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.75f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        interactionSource = interactionSource,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().heightIn(min = 116.dp)
                .padding(start = 18.dp, top = 16.dp, end = 12.dp, bottom = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val compact = maxWidth < 300.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(if (compact) 6.dp else 8.dp)
                        .height(68.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(monthAccent, monthAccent.copy(alpha = 0.7f)))),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${month}月",
                        fontSize = 28.sp,
                        lineHeight = 36.sp,
                        letterSpacing = 0.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccountingArchiveAccent,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 28.sp, stepSize = 0.5.sp),
                    )
                    Text(
                        text = "$entryCount 笔账目",
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        letterSpacing = 0.sp,
                        color = ArchiveMuted,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 15.sp, stepSize = 0.5.sp),
                    )
                }
                AccountCompactSummary(
                    summary = summary,
                    modifier = Modifier.weight(1.5f),
                )
                Box(
                    modifier = Modifier.size(if (compact) 28.dp else 32.dp)
                        .clip(CircleShape).background(Color(0xFFEDF3FA)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_home_chevron_right),
                        contentDescription = null,
                        tint = AccountingArchiveAccent.copy(alpha = 0.75f),
                        modifier = Modifier.size(width = 12.dp, height = 18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountDayCard(
    date: LocalDate,
    isToday: Boolean,
    entryCount: Int,
    summary: AccountSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "Account day card press scale",
    )
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .dropShadow(
                shape = AccountingCardShape,
                shadow = Shadow(radius = 18.dp, color = ArchiveShadow, offset = DpOffset(0.dp, 7.dp)),
            ),
        shape = AccountingCardShape,
        colors = CardDefaults.cardColors(containerColor = ArchiveSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
        interactionSource = interactionSource,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().heightIn(min = 118.dp).padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            val compact = maxWidth < 280.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.width(if (compact) 54.dp else 58.dp).heightIn(min = 90.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isToday) AccountingAccentSoft else Color(0xFFF0F7FA),
                    border = BorderStroke(1.dp, if (isToday) AccountingAccent.copy(alpha = 0.2f) else Color(0xFFE0EDF5)),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontSize = 28.sp,
                            lineHeight = 34.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isToday) AccountingAccent else AccountingArchiveAccent,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 28.sp, stepSize = 0.5.sp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(date.accountingWeekdayShort(), fontSize = 12.sp, lineHeight = 16.sp, color = ArchiveMuted)
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (isToday) AccountingAccent else ArchiveMuted.copy(alpha = 0.7f)))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (entryCount == 0) "暂无账目" else "$entryCount 笔账目",
                            modifier = Modifier.weight(1f),
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AccountingArchiveAccent,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 18.sp, stepSize = 0.5.sp),
                        )
                        Box(Modifier.size(30.dp).clip(CircleShape).background(AccountingAccentSoft), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_home_chevron_right), contentDescription = null, tint = AccountingAccent, modifier = Modifier.size(width = 12.dp, height = 18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = AccountingMonthDivider)
                    Spacer(Modifier.height(10.dp))
                    AccountDayAmounts(summary = summary)
                }
            }
        }
    }
}

@Composable
internal fun AccountSummaryCard(
    title: String,
    supportingText: String,
    summary: AccountSummary,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AccountingCardShape,
        colors = CardDefaults.cardColors(containerColor = AccountingSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, AccountingBorder.copy(alpha = 0.72f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(AccountingAccent.copy(alpha = 0.82f)),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AccountingText,
                    )
                    Text(
                        supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountingMuted,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            HorizontalDivider(thickness = 1.dp, color = Color(0xFFEEF2F5))
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                AccountSummaryMetric(
                    label = "收入",
                    amount = summary.incomeInCents,
                    color = AccountingIncome,
                    modifier = Modifier.weight(1f),
                )
                AccountMetricDivider()
                AccountSummaryMetric(
                    label = "支出",
                    amount = summary.expenseInCents,
                    color = AccountingExpense,
                    modifier = Modifier.weight(1f),
                )
                AccountMetricDivider()
                AccountSummaryMetric(
                    label = "结余",
                    amount = summary.balanceInCents,
                    color = if (summary.balanceInCents < 0) AccountingExpense else AccountingText,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AccountSummaryMetric(
    label: String,
    amount: Long,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AccountingMuted)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "¥${AmountUtils.formatCents(amount)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccountMetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(42.dp)
            .background(Color(0xFFE9EEF2)),
    )
}

@Composable
private fun AccountCompactSummary(summary: AccountSummary, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFF1F6FC), Color(0xFFF7FAFD))))
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AccountCompactSummaryLine("收入", summary.incomeInCents, ArchiveIncome)
        AccountCompactSummaryLine("支出", summary.expenseInCents, ArchiveExpense)
    }
}

@Composable
private fun AccountCompactSummaryLine(
    label: String,
    amount: Long,
    color: Color,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            modifier = Modifier.width(26.dp),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.sp,
            color = ArchiveMuted,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "¥${AmountUtils.formatCents(amount)}".withAmountBreakOpportunities(),
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            textAlign = TextAlign.End,
            maxLines = 3,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
        )
    }
}

@Composable
private fun AccountDayAmounts(summary: AccountSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AccountMonthAmountMetric("收入", summary.incomeInCents, AccountingMonthIncome, Modifier.weight(1f))
        Box(Modifier.width(1.dp).height(34.dp).background(AccountingMonthDivider))
        AccountMonthAmountMetric("支出", summary.expenseInCents, AccountingMonthExpense, Modifier.weight(1f))
    }
}

@Composable
private fun AccountMonthAmountMetric(
    label: String,
    amount: Long,
    color: Color,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    centered: Boolean = false,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (large) 6.dp else 2.dp),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(label, fontSize = if (large) 13.sp else 12.sp, lineHeight = if (large) 18.sp else 16.sp, color = ArchiveMuted)
        Text(
            text = "¥${AmountUtils.formatCents(amount)}".withAmountBreakOpportunities(),
            modifier = Modifier.fillMaxWidth(),
            fontSize = if (large) 24.sp else 18.sp,
            lineHeight = if (large) 30.sp else 22.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            maxLines = 3,
            softWrap = true,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = if (large) 24.sp else 18.sp, stepSize = 0.5.sp),
        )
    }
}

private fun String.withAmountBreakOpportunities(): String = replace(",", ",\u200B")

@Composable
internal fun AccountEntryCard(
    item: AccountEntryWithCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    showDate: Boolean = false,
) {
    val entry = item.entry
    val isIncome = entry.type == AccountType.INCOME
    val amountText = if (isIncome) {
        "+¥${AmountUtils.formatCents(entry.amountInCents)}"
    } else {
        "-¥${AmountUtils.formatCents(entry.amountInCents)}"
    }
    val amountColor = if (isIncome) AccountingIncome else AccountingExpense
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.99f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "Account entry card press scale",
    )
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AccountingSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp, pressedElevation = 0.dp),
        border = BorderStroke(1.dp, Color(0xFFE7EDF1)),
        interactionSource = interactionSource,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, top = 18.dp, end = 18.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val useStackedHeader = maxWidth < 270.dp || amountText.length > 13
                    if (useStackedHeader) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AccountEntryIdentity(item = item, isIncome = isIncome, showDate = showDate)
                            Spacer(Modifier.height(13.dp))
                            Text(
                                text = amountText.withAmountBreakOpportunities(),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    lineHeight = 26.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = amountColor,
                                textAlign = TextAlign.End,
                                softWrap = true,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            AccountEntryIdentity(
                                item = item,
                                isIncome = isIncome,
                                showDate = showDate,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = amountText,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                                fontWeight = FontWeight.Bold,
                                color = amountColor,
                                softWrap = false,
                            )
                        }
                    }
                }
                entry.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Spacer(Modifier.height(15.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        color = Color(0xFFF7F9FB),
                    ) {
                        Text(
                            text = note,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = AccountingMuted.copy(alpha = 0.86f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Color(0xFFEDF1F4), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .padding(start = 18.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "轻点卡片查看详情",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccountingMuted.copy(alpha = 0.68f),
                )
                Spacer(Modifier.weight(1f))
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = AccountingMuted.copy(alpha = 0.72f),
                        ),
                    ) {
                        Text(
                            "删除",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountEntryIdentity(
    item: AccountEntryWithCategory,
    isIncome: Boolean,
    showDate: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = item.entry.name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                lineHeight = 22.sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = AccountingText,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isIncome) AccountingIncomeSoft else AccountingExpenseSoft,
            ) {
                Text(
                    text = if (isIncome) "收入" else "支出",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isIncome) AccountingIncome else AccountingExpense,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildString {
                    if (showDate) append("${item.entry.entryDate} · ")
                    append("${item.category.name} · ${item.entry.entryTime.format(accountTimeFormatter)}")
                },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = AccountingMuted.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyAccountsCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = AccountingCardShape,
        colors = CardDefaults.cardColors(containerColor = AccountingSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(AccountingAccentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text("¥", style = MaterialTheme.typography.titleMedium, color = AccountingAccent)
            }
            Text(
                "当天暂无账目",
                style = MaterialTheme.typography.bodyMedium,
                color = AccountingMuted,
            )
        }
    }
}

@Composable
private fun AccountSectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AccountingCardShape,
        colors = CardDefaults.cardColors(containerColor = AccountingSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
private fun AccountEditorFormCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = Color(0xFF57758A).copy(alpha = 0.10f),
                spotColor = Color(0xFF57758A).copy(alpha = 0.14f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF7FAFE)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.92f), shape),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 19.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
private fun AccountSectionTitle(title: String, supportingText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = AccountingText,
        )
        Text(
            supportingText,
            style = MaterialTheme.typography.bodySmall,
            color = AccountingMuted,
        )
    }
}

@Composable
private fun AccountTypeSelector(selected: AccountType, onSelected: (AccountType) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFFEFF3F7),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.78f)),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AccountTypeOption(
                label = "支出",
                selected = selected == AccountType.EXPENSE,
                iconRes = R.drawable.ic_trending_down,
                modifier = Modifier.weight(1f),
                onClick = { onSelected(AccountType.EXPENSE) },
            )
            AccountTypeOption(
                label = "收入",
                selected = selected == AccountType.INCOME,
                iconRes = R.drawable.ic_trending_up,
                modifier = Modifier.weight(1f),
                onClick = { onSelected(AccountType.INCOME) },
            )
        }
    }
}

@Composable
private fun AccountTypeOption(
    label: String,
    selected: Boolean,
    iconRes: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .shadow(
                elevation = if (selected) 2.dp else 0.dp,
                shape = shape,
                ambientColor = AccountingAccent.copy(alpha = 0.12f),
                spotColor = AccountingAccent.copy(alpha = 0.18f),
            )
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = if (selected) {
                        listOf(Color(0xFF6A98EA), AccountingAccent)
                    } else {
                        listOf(Color.White, Color.White)
                    },
                ),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = if (selected) Color.White else AccountingMuted,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.White else AccountingMuted,
            )
        }
    }
}

@Composable
private fun AccountCategorySelectionCard(
    categories: List<AccountCategoryEntity>,
    selectedCategoryId: String,
    hasMoreCategories: Boolean,
    expandedSelection: String? = null,
    onCategorySelected: (AccountCategoryEntity) -> Unit,
    onExpand: () -> Unit,
    onManageCategories: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AccountingSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 12.dp, bottom = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AccountEditorSectionTitle("分类")
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onManageCategories,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_grid),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = AccountingAccent,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "更多",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccountingAccent,
                    )
                }
            }
            if (categories.isEmpty()) {
                TextButton(onClick = onManageCategories) {
                    Text("暂无可用分类，点击添加或启用", color = AccountingAccent)
                }
                return@Column
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                categories.forEach { category ->
                    AccountCategoryChip(
                        category = category,
                        selected = category.id == selectedCategoryId,
                        onClick = { onCategorySelected(category) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat((3 - categories.size).coerceAtLeast(0)) {
                    Spacer(Modifier.weight(1f))
                }
                AccountExpandCategoryChip(
                    enabled = hasMoreCategories,
                    selection = expandedSelection,
                    onClick = onExpand,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AccountCategoryChip(
    category: AccountCategoryEntity,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(68.dp),
        shape = RoundedCornerShape(15.dp),
        color = if (selected) AccountingAccentSoft else Color(0xF2FFFFFF),
        border = BorderStroke(
            1.dp,
            if (selected) AccountingAccent.copy(alpha = 0.36f) else AccountingBorder.copy(alpha = 0.55f),
        ),
        shadowElevation = if (selected) 1.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tag),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) AccountingAccent else AccountingMuted,
            )
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) AccountingAccent else AccountingText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AccountExpandCategoryChip(
    selection: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(68.dp),
        shape = RoundedCornerShape(15.dp),
        color = if (enabled) AccountingAccentSoft.copy(alpha = 0.65f) else Color(0xFFF4F6F8),
        border = BorderStroke(1.dp, AccountingBorder.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_down),
                contentDescription = "展开其他分类",
                modifier = Modifier.size(18.dp),
                tint = if (enabled) AccountingAccent else AccountingMuted.copy(alpha = 0.42f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                selection ?: "展开",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) AccountingAccent else AccountingMuted.copy(alpha = 0.42f),
            )
        }
    }
}

@Composable
private fun AccountCategoryPickerDialog(
    categories: List<AccountCategoryEntity>,
    selectedCategoryId: String,
    onCategorySelected: (AccountCategoryEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = AccountingSurface,
            shadowElevation = 16.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.86f)),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(CircleShape).background(AccountingAccentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_grid),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = AccountingAccent,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "选择其他分类",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = AccountingText,
                        )
                        Text(
                            "选择后将自动返回账目表单",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccountingMuted,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("取消", color = AccountingMuted)
                    }
                }
                Spacer(Modifier.height(16.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(categories, key = { it.id }) { category ->
                        val selected = category.id == selectedCategoryId
                        Surface(
                            onClick = { onCategorySelected(category) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) AccountingAccentSoft else Color(0xFFF7F9FB),
                            border = BorderStroke(
                                1.dp,
                                if (selected) {
                                    AccountingAccent.copy(alpha = 0.36f)
                                } else {
                                    AccountingBorder.copy(alpha = 0.7f)
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_tag),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (selected) AccountingAccent else AccountingMuted,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    category.name,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) AccountingAccent else AccountingText,
                                )
                                if (selected) {
                                    Text(
                                        "已选择",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AccountingAccent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountEditorSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = AccountingText,
    )
}

@Composable
private fun AccountAmountField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().height(72.dp),
        placeholder = {
            Text(
                "输入金额",
                style = MaterialTheme.typography.titleLarge,
                color = AccountingMuted.copy(alpha = 0.62f),
            )
        },
        prefix = {
            Text(
                "¥",
                modifier = Modifier.padding(end = 10.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = AccountingAccent,
            )
        },
        trailingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_calculator),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = AccountingMuted,
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(20.dp),
        textStyle = MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.SemiBold,
            color = AccountingText,
        ),
        colors = accountEditorTextFieldColors(),
    )
}

@Composable
private fun AccountEditorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIconRes: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(72.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFF7F9FC),
        border = BorderStroke(1.dp, Color(0xFFDDE6ED).copy(alpha = 0.82f)),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = AccountingMuted,
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    color = AccountingText,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(AccountingAccent),
                decorationBox = { innerTextField ->
                    Box {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.titleLarge,
                                color = AccountingMuted.copy(alpha = 0.62f),
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }
    }
}

@Composable
private fun accountEditorTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color(0xFFF5F8FC),
    unfocusedContainerColor = Color(0xFFF7F9FC),
    focusedBorderColor = AccountingAccent.copy(alpha = 0.46f),
    unfocusedBorderColor = Color(0xFFDDE6ED).copy(alpha = 0.82f),
    focusedLabelColor = AccountingAccent,
    unfocusedLabelColor = AccountingMuted,
    cursorColor = AccountingAccent,
)

@Composable
private fun AccountTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = AccountingText),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color(0xFFFCFCFE),
            unfocusedContainerColor = Color(0xFFFCFCFE),
            focusedBorderColor = AccountingAccent.copy(alpha = 0.62f),
            unfocusedBorderColor = Color(0xFFE3E9EE),
            focusedLabelColor = AccountingAccent,
            unfocusedLabelColor = AccountingMuted,
            cursorColor = AccountingAccent,
        ),
    )
}

@Composable
private fun AccountCategoryCard(
    category: AccountCategoryEntity,
    onActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AccountingSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(AccountingAccentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    category.name.take(1),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AccountingAccent,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    category.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = AccountingText,
                )
                Text(
                    when {
                        !category.isActive -> "已停用"
                        category.isDefault -> "系统默认分类"
                        else -> "自定义分类"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountingMuted,
                )
            }
            if (category.isDefault && category.id !in retiredExpenseIds && onDelete == null) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF0F4F7)) {
                    Text(
                        "默认",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = AccountingMuted,
                    )
                }
            } else if (!category.isDefault || category.id in retiredExpenseIds) {
                Switch(
                    checked = category.isActive,
                    onCheckedChange = onActiveChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccountingAccent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFD9E1E7),
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
            if (onDelete != null) {
                TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("删除", color = AccountingExpense)
                }
            }
        }
    }
}

@Composable
private fun AccountSaveBar(saving: Boolean, onSave: () -> Unit) {
    Surface(color = Color.Transparent) {
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 14.dp)
                .fillMaxWidth()
                .height(54.dp)
                .shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = AccountingAccent.copy(alpha = 0.10f),
                    spotColor = AccountingAccent.copy(alpha = 0.14f),
                )
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF5F91E8), AccountingAccent),
                    ),
                )
                .clickable(enabled = !saving, onClick = onSave),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (saving) "正在保存…" else "保存账目",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountEditorTopBar(title: String, onBack: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AccountingText,
                textAlign = TextAlign.Center,
            )
        },
        navigationIcon = {
            Box(modifier = Modifier.padding(start = 12.dp), contentAlignment = Alignment.Center) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    color = Color(0xF5FFFFFF),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.82f)),
                    shadowElevation = 1.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "返回",
                            modifier = Modifier.size(18.dp),
                            tint = AccountingText,
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = AccountingBackground,
            scrolledContainerColor = AccountingBackground,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountTopBar(title: String, onBack: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = AccountingText,
                textAlign = TextAlign.Center,
            )
        },
        navigationIcon = { AppBackButton(onClick = onBack) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = AccountingBackground,
            scrolledContainerColor = AccountingBackground,
        ),
    )
}

@Preview(
    name = "记账 · 月份 · 设计",
    group = "记账月份",
    showBackground = true,
    widthDp = 390,
    heightDp = 790,
)
@Preview(
    name = "记账 · 月份 · 手机",
    group = "记账月份",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
)
@Preview(name = "记账 · 月份 · 窄屏", group = "记账月份", showBackground = true, showSystemUi = true, widthDp = 320, heightDp = 800)
@Preview(name = "记账 · 月份 · 大字体", group = "记账月份", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 1000, fontScale = 1.5f)
@Composable
private fun AccountingMonthScreenPreview() {
    val entries = accountingMonthPreviewEntries()

    BlueTheme(darkTheme = false, dynamicColor = false) {
        AccountingMonthContent(
            yearMonth = YearMonth.of(2026, 10),
            today = LocalDate.of(2026, 10, 6),
            entries = entries,
            monthSummary = AccountPeriodSummary(
                incomeInCents = 0L,
                expenseInCents = entries.sumOf { it.entry.amountInCents },
                entryCount = entries.size,
                recordDays = entries.map { it.entry.entryDate }.distinct().size,
                largestExpenseInCents = entries.maxOf { it.entry.amountInCents },
            ),
            onOpenDay = {},
            onCreateEntry = {},
            onBack = {},
        )
    }
}

@Preview(name = "记账 · 月份 · 每日卡片", group = "记账月份", showBackground = true, widthDp = 390, heightDp = 450)
@Preview(name = "记账 · 月份 · 每日卡片窄屏大字体", group = "记账月份", showBackground = true, widthDp = 320, heightDp = 600, fontScale = 1.3f)
@Composable
private fun AccountingMonthDayCardsPreview() {
    val entriesByDate = accountingMonthPreviewEntries().groupBy { it.entry.entryDate }
    BlueTheme(darkTheme = false, dynamicColor = false) {
        Surface(color = ArchiveBackground) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(listOf(5, 4, 3), key = { it }) { day ->
                    val date = LocalDate.of(2026, 10, day)
                    val daily = entriesByDate[date].orEmpty()
                    AccountDayCard(
                        date = date,
                        isToday = false,
                        entryCount = daily.size,
                        summary = daily.map { it.entry }.toAccountSummary(),
                        onClick = {},
                    )
                }
            }
        }
    }
}

private fun accountingMonthPreviewEntries(): List<AccountEntryWithCategory> {
    val category = accountingPreviewCategory("日常消费", AccountType.EXPENSE, 0)
    val dailyAmounts = listOf(
        1 to listOf(5_990L, 1_500L, 410L),
        2 to listOf(1_500L, 1_300L, 1_200L, 800L, 600L, 260L),
        3 to listOf(1_800L, 1_000L, 900L, 470L),
        4 to listOf(2_500L, 1_200L, 1_000L, 800L, 500L, 180L),
        5 to listOf(1_200L, 800L, 490L),
    )
    return dailyAmounts.flatMap { (day, amounts) ->
        amounts.mapIndexed { index, amount ->
            accountingPreviewEntry(
                name = "日常消费",
                amountInCents = amount,
                date = LocalDate.of(2026, 10, day),
                time = LocalTime.of(8 + index * 2, 15),
                category = category,
                id = "month-preview-$day-$index",
            )
        }
    }
}

@Preview(
    name = "记账 · 年月 · 设计",
    showBackground = true,
    widthDp = 390,
    heightDp = 780,
)
@Preview(
    name = "记账 · 年月 · 手机",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
)
@Preview(name = "记账 · 年月 · 窄屏", showBackground = true, showSystemUi = true, widthDp = 320, heightDp = 800)
@Preview(
    name = "记账 · 年月 · 大字体",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 1000,
    fontScale = 1.5f,
)
@Composable
private fun AccountingYearScreenPreview() {
    val aggregates = listOf(
        AccountMonthlyAggregate(10, 0L, 26_400L, 22, 5),
        AccountMonthlyAggregate(9, 0L, 295_729L, 111, 24),
        AccountMonthlyAggregate(8, 706_695L, 488_650L, 141, 28),
        AccountMonthlyAggregate(7, 415_636L, 393_778L, 122, 26),
        AccountMonthlyAggregate(6, 200_000L, 152_032L, 98, 23),
    )

    BlueTheme(darkTheme = false, dynamicColor = false) {
        FeatureHubScreen(
            tabs = listOf(
                FeatureHubTab("archive", "年月"),
                FeatureHubTab("browse", "浏览"),
                FeatureHubTab("summary", "总结"),
            ),
            accentColor = AccountingArchiveAccent,
            tabStyle = AccountingArchiveTabStyle,
        ) {
            AccountingYearContent(
                year = 2026,
                currentYear = 2026,
                displayedMonths = accountingMonthsForYear(2026, LocalDate.of(2026, 10, 5)),
                monthlyAggregates = aggregates,
                onYearChange = {},
                onOpenMonth = { _, _ -> },
                onBack = {},
                showTopBar = false,
            )
        }
    }
}

@Preview(
    name = "记账 · 新增编辑账目",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun AccountEditorScreenPreview() {
    var type by remember { mutableStateOf(AccountType.EXPENSE) }
    val categories = remember(type) { accountingPreviewCategories(type) }
    var selectedCategoryId by remember(type) { mutableStateOf(categories.first().id) }
    var amount by remember { mutableStateOf("28.60") }
    var name by remember { mutableStateOf("午餐") }
    var note by remember { mutableStateOf("和朋友一起吃饭") }
    var showOtherCategories by remember { mutableStateOf(false) }

    BlueTheme(dynamicColor = false) {
        Scaffold(
            containerColor = AccountingBackground,
            topBar = { AccountEditorTopBar(title = "新增账目", onBack = {}) },
            bottomBar = { AccountSaveBar(saving = false, onSave = {}) },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    AccountTypeSelector(selected = type, onSelected = { type = it })
                }
                item {
                    AccountEditorFormCard {
                        AccountAmountField(value = amount, onValueChange = { amount = it })
                        AccountEditorTextField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "账目名称",
                            leadingIconRes = R.drawable.ic_tag,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AppDateTimeSelectorRow(
                            date = "2026-07-17",
                            time = "12:30",
                            onSelectDate = {},
                            onSelectTime = {},
                        )
                    }
                }
                item {
                    AccountCategorySelectionCard(
                        categories = categories.take(3),
                        selectedCategoryId = selectedCategoryId,
                        hasMoreCategories = categories.size > 3,
                        onCategorySelected = { selectedCategoryId = it.id },
                        onExpand = { showOtherCategories = true },
                        onManageCategories = {},
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountEditorSectionTitle("备注")
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it.take(100) },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 3,
                            supportingText = {
                                Text(
                                    "${note.length}/100",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End,
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = accountEditorTextFieldColors(),
                        )
                    }
                }
            }
        }
        if (showOtherCategories) {
            AccountCategoryPickerDialog(
                categories = categories.drop(3),
                selectedCategoryId = selectedCategoryId,
                onCategorySelected = {
                    selectedCategoryId = it.id
                    showOtherCategories = false
                },
                onDismiss = { showOtherCategories = false },
            )
        }
    }
}

@Preview(
    name = "记账 · 其他分类弹窗",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun AccountCategoryPickerDialogPreview() {
    val categories = accountingPreviewCategories(AccountType.EXPENSE).drop(3)
    BlueTheme(dynamicColor = false) {
        Box(Modifier.fillMaxSize().background(AccountingBackground))
        AccountCategoryPickerDialog(
            categories = categories,
            selectedCategoryId = categories.first().id,
            onCategorySelected = {},
            onDismiss = {},
        )
    }
}

@Preview(
    name = "记账 · 分类管理",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun CategoryScreenPreview() {
    val categories = accountingPreviewCategories(AccountType.EXPENSE) +
        accountingPreviewCategory(
            name = "宠物",
            type = AccountType.EXPENSE,
            index = 10,
            isDefault = false,
            isActive = false,
        )

    BlueTheme(dynamicColor = false) {
        Scaffold(
            containerColor = AccountingBackground,
            topBar = { AccountTopBar(title = "支出分类", onBack = {}) },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    AccountSectionCard {
                        AccountSectionTitle(title = "新增分类", supportingText = "创建适合自己的记账分类")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AccountTextField(
                                value = "",
                                onValueChange = {},
                                label = "分类名称",
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = {},
                                enabled = false,
                                modifier = Modifier.height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text("添加")
                            }
                        }
                    }
                }
                items(categories, key = { it.id }) { category ->
                    AccountCategoryCard(category = category, onActiveChange = {}, onDelete = {})
                }
            }
        }
    }
}

private fun accountingPreviewCategories(type: AccountType): List<AccountCategoryEntity> {
    val names = if (type == AccountType.INCOME) {
        listOf("工资", "奖金", "兼职", "理财", "报销", "礼金", "其他")
    } else {
        listOf("餐饮", "交通", "娱乐", "医疗健康", "生活用品", "学习办公", "其他支出")
    }
    return names.mapIndexed { index, name -> accountingPreviewCategory(name, type, index) }
}

private fun accountingPreviewCategory(
    name: String,
    type: AccountType,
    index: Int,
    isDefault: Boolean = true,
    isActive: Boolean = true,
): AccountCategoryEntity = AccountCategoryEntity(
    id = "preview-${type.name.lowercase()}-$index",
    name = name,
    type = type,
    isDefault = isDefault,
    isActive = isActive,
    createdAt = index.toLong(),
    updatedAt = 0L,
)

private fun accountingPreviewEntry(
    name: String,
    amountInCents: Long,
    date: LocalDate,
    time: LocalTime,
    category: AccountCategoryEntity,
    id: String,
): AccountEntryWithCategory = AccountEntryWithCategory(
    entry = AccountEntryEntity(
        id = id,
        entryDate = date,
        entryTime = time,
        type = category.type,
        amountInCents = amountInCents,
        name = name,
        categoryId = category.id,
        note = null,
        createdAt = 0L,
        updatedAt = 0L,
    ),
    category = category,
)

internal fun accountingMonthsForYear(
    year: Int,
    today: LocalDate = LocalDate.now(),
): List<Int> = when {
    year == today.year -> (today.monthValue downTo 1).toList()
    year < today.year -> (1..12).toList()
    else -> emptyList()
}

internal fun accountingDaysForMonth(
    yearMonth: YearMonth,
    today: LocalDate = LocalDate.now(),
): List<Int> {
    val currentMonth = YearMonth.from(today)
    return when {
        yearMonth == currentMonth -> (today.dayOfMonth downTo 1).toList()
        yearMonth.isBefore(currentMonth) -> (1..yearMonth.lengthOfMonth()).toList()
        else -> emptyList()
    }
}

internal fun defaultAccountEntryDate(
    selectedDate: LocalDate?,
    today: LocalDate = LocalDate.now(),
): LocalDate = selectedDate ?: today

internal fun accountAmountForEditing(amountInCents: Long): String =
    AmountUtils.formatCents(amountInCents).replace(",", "")

private fun emptyAccountPeriodSummary(): AccountPeriodSummary = AccountPeriodSummary(
    incomeInCents = 0L,
    expenseInCents = 0L,
    entryCount = 0,
    recordDays = 0,
    largestExpenseInCents = 0L,
)

private fun LocalDate.accountingWeekday(): String = when (dayOfWeek.value) {
    1 -> "星期一"
    2 -> "星期二"
    3 -> "星期三"
    4 -> "星期四"
    5 -> "星期五"
    6 -> "星期六"
    else -> "星期日"
}

private fun LocalDate.accountingWeekdayShort(): String = when (dayOfWeek.value) {
    1 -> "周一"
    2 -> "周二"
    3 -> "周三"
    4 -> "周四"
    5 -> "周五"
    6 -> "周六"
    else -> "周日"
}

private fun String.asDate(): LocalDate? = try {
    LocalDate.parse(this, accountDateFormatter)
} catch (_: DateTimeParseException) {
    null
}

private fun String.asTime(): LocalTime? = try {
    LocalTime.parse(this, accountTimeFormatter)
} catch (_: DateTimeParseException) {
    null
}
