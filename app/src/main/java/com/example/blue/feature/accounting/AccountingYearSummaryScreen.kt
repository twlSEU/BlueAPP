package com.example.blue.feature.accounting

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountCategoryAggregate
import com.example.blue.data.repository.AccountMonthlyAggregate
import com.example.blue.data.repository.AccountPeriodSummary
import com.example.blue.data.repository.AccountRepository
import com.example.blue.feature.common.RecordPeriodButton
import com.example.blue.feature.common.RecordPeriodHeader
import com.example.blue.feature.common.appScaffoldContentWindowInsets
import com.example.blue.model.AccountType
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.Year

internal val YearSummaryIncome = Color(0xFF00AD58)
internal val YearSummaryExpense = BrowseAccent
private val YearSummaryError = Color(0xFFB73D4D)

@Composable
fun AccountingYearSummaryScreen(
    repository: AccountRepository,
    onBack: () -> Unit,
    showTopBar: Boolean = true,
    onAddEntry: (() -> Unit)? = null,
) {
    val factory = remember(repository) { AccountingYearSummaryViewModel.factory(repository) }
    val summaryViewModel: AccountingYearSummaryViewModel = viewModel(
        factory = factory,
    )
    val uiState by summaryViewModel.uiState.collectAsStateWithLifecycle()

    val topicState = rememberTopicState(repository.topics)
    AccountingYearSummaryContent(
        topics = { TopicSummaryCard(repository.topics, topicState) },
        uiState = uiState,
        onYearChange = summaryViewModel::selectYear,
        onAddEntry = onAddEntry,
        onRetry = summaryViewModel::retry, onBack = onBack, showTopBar = showTopBar,
    )
}

@Composable
private fun AccountingYearSummaryContent(
    uiState: AccountingYearSummaryUiState,
    onYearChange: (Int) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean,
    onAddEntry: (() -> Unit)?,
    topics: @Composable () -> Unit = {},
) {
    var showYears by rememberSaveable { mutableStateOf(false) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    if (showYears) {
        SummaryYearPicker(
            year = uiState.year, currentYear = today.year,
            onDismiss = { showYears = false },
            onSelected = {
                showYears = false
                onYearChange(it)
            },
        )
    }
    Scaffold(
        containerColor = BrowseBackground,
        contentWindowInsets = appScaffoldContentWindowInsets(showTopBar),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "year-selector") {
                    RecordPeriodHeader("新增账目", onAddEntry, if (showTopBar) onBack else null) {
                        RecordPeriodButton("${uiState.year}年") { showYears = true }
                    }
                    if (!uiState.isLoading && uiState.errorMessage == null && !uiState.isEmpty) {
                        Spacer(Modifier.height(7.dp))
                        AccountingSummaryCard(uiState.summary, "年度结余", hidden, balanceFirst = true) { hidden = !hidden }
                    }
                }
                when {
                    uiState.isLoading -> item(key = "year-loading") {
                        YearSummaryStateCard("正在生成年度总结", "正在统计${uiState.year}年的收支…", loading = true)
                    }
                    uiState.errorMessage != null -> item(key = "year-error") {
                        YearSummaryErrorCard(uiState.errorMessage, onRetry)
                    }
                    uiState.isEmpty -> item(key = "year-empty") {
                        YearSummaryStateCard("${uiState.year}年还没有账目", "记录第一笔收支后，这里会自动生成总结。")
                    }
                    else -> {
                        val summary = requireNotNull(uiState.summary)
                        val expenses = uiState.categories.filter { it.type == AccountType.EXPENSE }
                        val income = uiState.categories.filter { it.type == AccountType.INCOME }
                        val currentYear = uiState.year == today.year
                        val monthDivisor = if (currentYear) today.monthValue else 12
                        val dayDivisor = if (currentYear) today.dayOfYear else Year.of(uiState.year).length()
                        item(key = "year-trend") {
                            CashFlowTrendCard(uiState.year, uiState.months, monthDivisor)
                        }
                        item(key = "expense-categories") {
                            AnnualCategoryCard(AccountType.EXPENSE, expenses)
                        }
                        item(key = "income-categories") {
                            AnnualCategoryCard(AccountType.INCOME, income)
                        }
                        item(key = "year-month-chart") {
                            MonthlyCashFlowCard(uiState.months)
                        }
                        item(key = "year-highlights") {
                            YearHighlightsCard(
                                highestExpenseMonth = uiState.months.filter { it.expenseInCents > 0L }
                                    .maxByOrNull { it.expenseInCents },
                                largestExpenseCategory = expenses.filter { it.totalInCents > 0L }
                                    .maxByOrNull { it.totalInCents },
                                largestExpenseInCents = summary.largestExpenseInCents,
                            )
                        }
                        item(key = "year-record-stats") {
                            YearRecordStatsCard(
                                entryCount = summary.entryCount,
                                recordDays = summary.recordDays,
                                monthlyAverageInCents = roundedAverage(summary.expenseInCents, monthDivisor),
                                dailyAverageInCents = roundedAverage(summary.expenseInCents, dayDivisor),
                            )
                        }
                    }
                }
                item(key = "topics") { topics() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummaryYearPicker(year: Int, currentYear: Int, onDismiss: () -> Unit, onSelected: (Int) -> Unit) {
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = (currentYear - year).coerceAtLeast(0))
    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss, containerColor = Color(0xFFF7FAFE),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        scrimColor = Color(0x630B1C34),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("选择年份", Modifier.weight(1f), color = BrowseText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).background(BrowseTrack, CircleShape)) {
                Icon(painterResource(R.drawable.ic_close), "关闭年份选择", Modifier.size(19.dp), BrowseMuted)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(82.dp), state = grid,
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
            contentPadding = PaddingValues(18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(currentYear - MIN_SUPPORTED_YEAR + 1) { index ->
                val value = currentYear - index
                val active = year == value
                Box(
                    Modifier.clip(RoundedCornerShape(13.dp)).background(if (active) BrowseAccent else BrowseTrack)
                        .selectable(active) { onSelected(value) }.heightIn(min = 46.dp).padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${value}年", fontWeight = FontWeight.SemiBold, color = if (active) Color.White else BrowseText,
                        maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 15.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyCashFlowCard(months: List<AccountMonthlyAggregate>) {
    val allMonths = remember(months) { calendarMonths(months) }
    var entered by remember(months) { mutableStateOf(false) }
    LaunchedEffect(months) { entered = true }
    val reveal by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(280),
        label = "Annual accounting chart reveal",
    )
    val visibleReveal = if (LocalInspectionMode.current) 1f else reveal
    val maximum = allMonths.maxOfOrNull { maxOf(it.incomeInCents, it.expenseInCents) }?.coerceAtLeast(1L) ?: 1L

    YearSummaryCard(title = "每月收支", headerAction = { CashFlowLegend() }) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .semantics {
                    contentDescription = allMonths.joinToString(separator = "；") {
                        "${it.month}月收入${AmountUtils.formatCents(it.incomeInCents)}元，支出${AmountUtils.formatCents(it.expenseInCents)}元"
                    }
                },
        ) {
            val baselineY = size.height - 18.dp.toPx()
            val chartHeight = baselineY - 10.dp.toPx()
            val groupWidth = size.width / 12f
            val barWidth = (groupWidth * 0.24f).coerceAtLeast(3.dp.toPx())
            repeat(3) { level ->
                val y = baselineY - chartHeight * (level + 1) / 3f
                drawLine(BrowseBorder.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            drawLine(
                color = BrowseBorder,
                start = Offset(0f, baselineY),
                end = Offset(size.width, baselineY),
                strokeWidth = 1.dp.toPx(),
            )
            allMonths.forEachIndexed { index, item ->
                val center = groupWidth * index + groupWidth / 2f
                val incomeHeight = chartHeight * (item.incomeInCents.toDouble() / maximum.toDouble()).toFloat() * visibleReveal
                val expenseHeight = chartHeight * (item.expenseInCents.toDouble() / maximum.toDouble()).toFloat() * visibleReveal
                if (incomeHeight > 0f) {
                    drawRoundRect(
                        color = YearSummaryIncome.copy(alpha = 0.76f),
                        topLeft = Offset(center - barWidth - 1.dp.toPx(), baselineY - incomeHeight),
                        size = Size(barWidth, incomeHeight),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                }
                if (expenseHeight > 0f) {
                    drawRoundRect(
                        color = YearSummaryExpense.copy(alpha = 0.76f),
                        topLeft = Offset(center + 1.dp.toPx(), baselineY - expenseHeight),
                        size = Size(barWidth, expenseHeight),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            (1..12).forEach { month ->
                Text(
                    text = month.toString(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = BrowseMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(allMonths, key = { it.month }) { item ->
                Column(
                    modifier = Modifier
                        .background(Color(0xFFEEF5FF), RoundedCornerShape(13.dp))
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("${item.month}月结余", style = MaterialTheme.typography.labelSmall, color = BrowseMuted)
                    Text(
                        "¥${AmountUtils.formatCents(item.balanceInCents)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.balanceInCents < 0L) YearSummaryError else BrowseText,
                    )
                }
            }
        }
    }
}

@Composable
private fun YearHighlightsCard(
    highestExpenseMonth: AccountMonthlyAggregate?,
    largestExpenseCategory: AccountCategoryAggregate?,
    largestExpenseInCents: Long,
) {
    YearSummaryCard(title = "年度亮点") {
        YearDetailRow(
            label = "最高支出月份",
            value = highestExpenseMonth?.let {
                "${it.month}月 · ¥${AmountUtils.formatCents(it.expenseInCents)}"
            } ?: "—",
        )
        YearDetailRow(
            label = "最大支出类别",
            value = largestExpenseCategory?.let {
                "${it.categoryName} · ¥${AmountUtils.formatCents(it.totalInCents)}"
            } ?: "—",
        )
        YearDetailRow(
            label = "最大单笔支出",
            value = if (largestExpenseInCents > 0L) {
                "¥${AmountUtils.formatCents(largestExpenseInCents)}"
            } else {
                "—"
            },
            showDivider = false,
        )
    }
}

@Composable
private fun YearRecordStatsCard(
    entryCount: Int,
    recordDays: Int,
    monthlyAverageInCents: Long,
    dailyAverageInCents: Long,
) {
    YearSummaryCard(
        title = "记录概览",
        supportingText = "日均按自然日计算，今年统计至今天",
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YearMetricTile("记账笔数", "$entryCount 笔", Modifier.weight(1f))
            YearMetricTile("记账天数", "$recordDays 天", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YearMetricTile(
                "月均支出",
                "¥${AmountUtils.formatCents(monthlyAverageInCents)}",
                Modifier.weight(1f),
            )
            YearMetricTile(
                "日均支出",
                "¥${AmountUtils.formatCents(dailyAverageInCents)}",
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun YearMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.background(Color(0xFFEEF5FF), RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = BrowseMuted, fontSize = 13.sp)
        Text(
            value.replace(",", ",\u200B"), color = BrowseText, fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp, lineHeight = 25.sp, maxLines = if (value.length > 14) 2 else 1,
            autoSize = TextAutoSize.StepBased(8.sp, 20.sp),
        )
    }
}

@Composable
internal fun YearSummaryCard(
    title: String,
    supportingText: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BrowseSurface),
        border = BorderStroke(0.8.dp, Color.White),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, Modifier.weight(1f).semantics { heading() },
                    color = BrowseText, fontWeight = FontWeight.Bold, letterSpacing = 0.sp,
                    fontSize = 18.sp, maxLines = 1, autoSize = TextAutoSize.StepBased(13.sp, 18.sp),
                )
                headerAction?.invoke()
            }
            if (supportingText != null) {
                Text(supportingText, color = BrowseMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun YearDetailRow(label: String, value: String, showDivider: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = BrowseMuted)
        Text(
            value,
            modifier = Modifier.weight(1.15f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = BrowseText,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (showDivider) HorizontalDivider(color = BrowseBorder)
}

@Composable
private fun YearSummaryStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = BrowseSurface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(30.dp), color = BrowseAccent, strokeWidth = 2.5.dp)
            } else {
                Box(
                    modifier = Modifier.size(44.dp).background(BrowseAccent.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("¥", color = BrowseAccent, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = BrowseText)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = BrowseMuted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun YearSummaryErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4F3)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = YearSummaryError, textAlign = TextAlign.Center)
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = YearSummaryError.copy(alpha = 0.10f), contentColor = YearSummaryError),
            ) {
                Text("重新加载")
            }
        }
    }
}

internal fun roundedAverage(totalInCents: Long, divisor: Int): Long {
    if (totalInCents <= 0L || divisor <= 0) return 0L
    val quotient = totalInCents / divisor
    val remainder = totalInCents % divisor
    return quotient + if (remainder * 2L >= divisor) 1L else 0L
}

private fun accountingSummaryPreviewState(): AccountingYearSummaryUiState {
    val monthlyExpense = listOf(2600, 3100, 2800, 3500, 3200, 2400, 2700, 3400, 3200, 2900, 3750, 4200)
    val monthlyIncome = listOf(4600, 5600, 6000, 5600, 6300, 7100, 6000, 5600, 6200, 6400, 7600, 8100)
    val months = monthlyExpense.mapIndexed { index, expense ->
        AccountMonthlyAggregate(index + 1, monthlyIncome[index] * 100L, expense * 100L, 16 + index, 10 + index)
    }
    val income = months.sumOf { it.incomeInCents }
    val expense = months.sumOf { it.expenseInCents }
    val categories = listOf(
        AccountCategoryAggregate("dining", "餐饮", AccountType.EXPENSE, expense * 30 / 100, 68),
        AccountCategoryAggregate("housing", "居住", AccountType.EXPENSE, expense * 27 / 100, 9),
        AccountCategoryAggregate("shopping", "生活用品", AccountType.EXPENSE, expense * 18 / 100, 24),
        AccountCategoryAggregate("transport", "交通", AccountType.EXPENSE, expense * 12 / 100, 42),
        AccountCategoryAggregate("other", "其他支出", AccountType.EXPENSE, expense * 13 / 100, 18),
        AccountCategoryAggregate("salary", "工资", AccountType.INCOME, income * 95 / 100, 9),
        AccountCategoryAggregate("bonus", "奖金", AccountType.INCOME, income * 5 / 100, 2),
    )
    return AccountingYearSummaryUiState(
        year = 2026, isLoading = false,
        summary = AccountPeriodSummary(income, expense, months.sumOf { it.entryCount }, months.sumOf { it.recordDays }, 168_000L),
        months = months, categories = categories,
    )
}

@Preview(name = "记账总结 · 标准手机", widthDp = 390, heightDp = 1050, showBackground = true)
@Preview(name = "记账总结 · 窄屏", widthDp = 320, heightDp = 1050, showBackground = true)
@Preview(name = "记账总结 · 大字体", widthDp = 390, heightDp = 1300, fontScale = 1.5f, showBackground = true)
@Composable
private fun AccountingYearSummaryScreenPreview() {
    BlueTheme(darkTheme = false) {
        AccountingPager(initialPage = 2) {
            AccountingYearSummaryContent(accountingSummaryPreviewState(), {}, {}, {}, showTopBar = false, onAddEntry = {})
        }
    }
}

@Preview(name = "记账总结 · 分类与记录", widthDp = 390, heightDp = 1100, showBackground = true)
@Preview(name = "记账总结 · 分类大字体", widthDp = 320, heightDp = 1300, fontScale = 1.5f, showBackground = true)
@Composable
private fun AccountingSummaryCategoriesPreview() {
    val state = accountingSummaryPreviewState()
    val summary = requireNotNull(state.summary)
    BlueTheme(darkTheme = false) {
        LazyColumn(
            Modifier.fillMaxSize().background(BrowseBackground),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { YearHighlightsCard(state.months.maxByOrNull { it.expenseInCents }, state.categories.filter { it.type == AccountType.EXPENSE }.maxByOrNull { it.totalInCents }, summary.largestExpenseInCents) }
            item { YearRecordStatsCard(summary.entryCount, summary.recordDays, roundedAverage(summary.expenseInCents, 9), roundedAverage(summary.expenseInCents, 273)) }
            item { AnnualCategoryCard(AccountType.EXPENSE, state.categories.filter { it.type == AccountType.EXPENSE }) }
            item { AnnualCategoryCard(AccountType.INCOME, state.categories.filter { it.type == AccountType.INCOME }) }
        }
    }
}

@Preview(name = "记账总结 · 暂无记录", widthDp = 390, heightDp = 720, showBackground = true)
@Composable
private fun AccountingYearSummaryEmptyPreview() {
    BlueTheme(darkTheme = false) {
        AccountingYearSummaryContent(AccountingYearSummaryUiState(year = 2026, isLoading = false), {}, {}, {}, showTopBar = true, onAddEntry = {})
    }
}

private const val MIN_SUPPORTED_YEAR = 1900
