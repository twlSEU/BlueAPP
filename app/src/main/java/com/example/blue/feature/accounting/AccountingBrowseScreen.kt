package com.example.blue.feature.accounting

import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.local.entity.AccountEntryWithCategory
import com.example.blue.data.repository.AccountBrowseFilter
import com.example.blue.data.repository.AccountBrowseSortField
import com.example.blue.data.repository.AccountPeriodSummary
import com.example.blue.data.repository.AccountRepository
import com.example.blue.feature.common.appScaffoldContentWindowInsets
import com.example.blue.model.AccountType
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged

internal val BrowseBackground = Color(0xFFEBF3FD)
internal val BrowseSurface = Color(0xFFFCFDFF)
internal val BrowseText = Color(0xFF091932)
internal val BrowseMuted = Color(0xFF63738C)
internal val BrowseAccent = Color(0xFF0864FF)
internal val BrowseAccentSoft = Color(0xFFDFEDFF)
internal val BrowseBorder = Color(0xFFE0EAF7)
internal val BrowseTrack = Color(0xFFE5EDF7)
private val BrowseExpense = Color(0xFFC4414F)
private val BrowseIncome = Color(0xFF008341)

@Composable
fun AccountingBrowseScreen(
    repository: AccountRepository,
    onAddEntry: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean = true,
) {
    val factory = remember(repository) { AccountingBrowseViewModel.factory(repository) }
    val browseViewModel: AccountingBrowseViewModel = viewModel(
        factory = factory,
    )
    val uiState by browseViewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current

    LaunchedEffect(uiState.changeMessage) {
        uiState.changeMessage?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            browseViewModel.consumeChangeMessage()
        }
    }
    uiState.categoryChange?.takeIf { it.picking }?.let { selection ->
        ChangeCategoryDialog(
            selection = selection,
            targets = selection.targets(uiState.categories),
            saving = uiState.changingCategory,
            onConfirm = browseViewModel::changeCategory,
            onDismiss = { browseViewModel.showCategoryPicker(false) },
        )
    }

    LaunchedEffect(Unit) {
        browseViewModel.onScreenVisible()
    }
    LaunchedEffect(listState, uiState.items.size, uiState.canLoadPrevious, uiState.canLoadNext) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val first = layout.visibleItemsInfo.firstOrNull()?.index ?: 0
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            val nearTop = first <= 3
            val nearBottom = layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 3
            nearTop to nearBottom
        }
            .distinctUntilChanged()
            .collect { (nearTop, nearBottom) ->
                when {
                    nearTop && uiState.canLoadPrevious -> browseViewModel.loadPrevious()
                    nearBottom && uiState.canLoadNext -> browseViewModel.loadNext()
                }
            }
    }

    val period = uiState.repositoryFilter()
    val summary = key(repository, period.startDate, period.endDateExclusive) {
        val flow = remember { repository.observePeriodSummary(period.startDate, period.endDateExclusive) }
        flow.collectAsStateWithLifecycle(initialValue = null).value
    }
    AccountingBrowseContent(
        summary = summary,
        uiState = uiState, listState = listState,
        actions = BrowseUiActions(
            onAddEntry = onAddEntry,
            onApplyOptions = browseViewModel::applyOptions,
            countEntries = repository::countEntries,
            onSelectAll = browseViewModel::selectAll,
            onToggleEntry = browseViewModel::toggleEntry,
            onCancelSelection = browseViewModel::cancelCategoryChange,
            onChooseCategory = { browseViewModel.showCategoryPicker(true) },
            onSearchChanged = browseViewModel::updateSearchText,
            onRetry = browseViewModel::retry,
            onLoadPrevious = browseViewModel::loadPrevious,
            onLoadNext = browseViewModel::loadNext,
            onOpenEntry = onOpenEntry,
        ),
        onBack = onBack, showTopBar = showTopBar,
    )
}

private data class BrowseUiActions(
    val onAddEntry: () -> Unit = {},
    val onApplyOptions: (BrowseOptions) -> Unit = {},
    val countEntries: suspend (AccountBrowseFilter) -> Int = { 0 },
    val onSelectAll: () -> Unit = {},
    val onToggleEntry: (String) -> Unit = {},
    val onCancelSelection: () -> Unit = {},
    val onChooseCategory: () -> Unit = {},
    val onSearchChanged: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadPrevious: () -> Unit = {},
    val onLoadNext: () -> Unit = {},
    val onOpenEntry: (String) -> Unit = {},
)

@Composable
private fun AccountingBrowseContent(
    uiState: AccountingBrowseUiState,
    listState: LazyListState,
    actions: BrowseUiActions,
    onBack: () -> Unit,
    showTopBar: Boolean,
    summary: AccountPeriodSummary? = null,
) {
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val options = uiState.options
    if (showFilters) {
        BrowseFilterSheet(
            initial = options,
            categories = uiState.categories,
            keyword = uiState.searchText.trim(),
            countEntries = actions.countEntries,
            onDismiss = { showFilters = false },
            onApply = {
                actions.onApplyOptions(it)
                showFilters = false
            },
        )
    }
    val today = LocalDate.now()
    Scaffold(
        containerColor = BrowseBackground,
        bottomBar = {
            uiState.categoryChange?.let { selection ->
                Surface(color = BrowseSurface, shadowElevation = 6.dp) {
                    Row(
                        Modifier.fillMaxWidth()
                            .then(if (showTopBar) Modifier.navigationBarsPadding() else Modifier)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(onClick = actions.onCancelSelection) { Text("取消") }
                        Text(
                            "已选 ${selection.count} 笔", Modifier.weight(1f),
                            color = BrowseText, fontWeight = FontWeight.SemiBold,
                        )
                        Button(
                            onClick = actions.onChooseCategory,
                            enabled = selection.count > 0 && uiState.canSelectAll,
                            colors = ButtonDefaults.buttonColors(containerColor = BrowseAccent),
                        ) { Text("修改分类") }
                    }
                }
            }
        },
        contentWindowInsets = appScaffoldContentWindowInsets(showTopBar),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            ) {
                item(key = "browse-filters", contentType = "filters") {
                    BrowseOverview(
                        options = options, summary = summary,
                        search = uiState.searchText, categories = uiState.categories,
                        onSearch = actions.onSearchChanged,
                        onBack = if (showTopBar) onBack else null,
                        onAdd = actions.onAddEntry,
                        onApply = actions.onApplyOptions,
                        onFilter = {
                            focus.clearFocus()
                            showFilters = true
                        },
                    )
                }
                item(key = "browse-count", contentType = "result-header") {
                    BrowseResultHeader(uiState, actions.onSelectAll, actions.onApplyOptions)
                }

                if (uiState.isLoading && uiState.items.isEmpty()) {
                    item(key = "browse-initial-loading", contentType = "status") {
                        BrowseStatusCard(
                            title = "正在整理账目",
                            message = "稍等一下，记录很快就好。",
                            loading = true,
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                placementSpec = tween(220),
                                fadeOutSpec = tween(180),
                            ),
                        )
                    }
                } else if (uiState.errorMessage != null && uiState.items.isEmpty()) {
                    item(key = "browse-initial-error", contentType = "status") {
                        BrowseErrorCard(
                            message = uiState.errorMessage.orEmpty(),
                            onRetry = actions.onRetry,
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                placementSpec = tween(220),
                                fadeOutSpec = tween(180),
                            ),
                        )
                    }
                } else if (uiState.initialized && uiState.items.isEmpty()) {
                    item(key = "browse-empty", contentType = "status") {
                        BrowseStatusCard(
                            title = "没有找到账目",
                            message = "换一个年份、分类或搜索词试试。",
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                placementSpec = tween(220),
                                fadeOutSpec = tween(180),
                            ),
                        )
                    }
                } else {
                    if (uiState.canLoadPrevious) {
                        item(key = "browse-load-previous", contentType = "page-control") {
                            BrowsePageControl(
                                label = if (
                                    uiState.isLoading && uiState.loadDirection == BrowseLoadDirection.PREVIOUS
                                ) {
                                    "正在加载上一页…"
                                } else {
                                    "加载上一页"
                                },
                                enabled = !uiState.isLoading,
                                onClick = actions.onLoadPrevious,
                            )
                        }
                    }

                    itemsIndexed(
                        items = uiState.items,
                        key = { _, item -> item.entry.id },
                        contentType = { _, _ -> "account-entry" },
                    ) { index, item ->
                        val selection = uiState.categoryChange
                        val byTime = uiState.sortField == AccountBrowseSortField.TIME
                        val date = item.entry.entryDate
                        val first = index == 0 || byTime && uiState.items[index - 1].entry.entryDate != date
                        val last = index == uiState.items.lastIndex || byTime && uiState.items[index + 1].entry.entryDate != date
                        if (byTime && first) {
                            Text(
                                browseDayLabel(date, today), color = BrowseMuted,
                                fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 2.dp, top = if (index == 0) 2.dp else 16.dp, bottom = 8.dp),
                            )
                        }
                        AccountingEntryRow(
                            item = item, first = first, last = last, showDate = !byTime,
                            checked = selection?.let { item.entry.id !in it.excludedIds },
                            onClick = {
                                if (selection == null) actions.onOpenEntry(item.entry.id)
                                else actions.onToggleEntry(item.entry.id)
                            },
                        )
                    }

                    if (uiState.errorMessage != null) {
                        item(key = "browse-page-error", contentType = "status") {
                            BrowseErrorCard(message = uiState.errorMessage.orEmpty(), onRetry = actions.onRetry)
                        }
                    }

                    item(key = "browse-footer", contentType = "page-control") {
                        when {
                            uiState.isLoading && uiState.loadDirection != BrowseLoadDirection.REFRESH -> {
                                BrowsePageControl(label = "正在加载更多…", enabled = false, onClick = {})
                            }
                            uiState.canLoadNext -> {
                                BrowsePageControl(label = "加载下一页", onClick = actions.onLoadNext)
                            }
                            else -> {
                                Text(
                                    "已经到底了",
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrowseMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun browseCategoryIconRes(name: String): Int = when (name) {
    "餐饮美食", "餐饮" -> R.drawable.ic_entry_meal
    "交通出行", "交通" -> R.drawable.ic_entry_train
    "休闲娱乐", "娱乐" -> R.drawable.ic_browse_entertainment
    "生活日用", "生活用品", "购物" -> R.drawable.ic_shopping
    "医疗健康" -> R.drawable.ic_browse_health
    "学习办公" -> R.drawable.ic_browse_book
    "人情往来", "礼金" -> R.drawable.ic_entry_gift
    "其他支出", "其他" -> R.drawable.ic_entry_other
    "工资", "收入" -> R.drawable.ic_wallet
    "兼职" -> R.drawable.ic_entry_briefcase
    "红包" -> R.drawable.ic_entry_red_packet
    "理财" -> R.drawable.ic_browse_chart
    "报销" -> R.drawable.ic_browse_list
    "奖金" -> R.drawable.ic_browse_spark
    "订阅", "会员" -> R.drawable.ic_browse_spark
    else -> R.drawable.ic_tag
}

private fun categoryColor(item: AccountEntryWithCategory): Color = when {
    item.entry.type == AccountType.INCOME -> Color(0xFF008760)
    else -> when (item.category.name) {
        "餐饮美食", "餐饮" -> Color(0xFFE9710A)
        "交通出行", "交通" -> BrowseAccent
        "休闲娱乐", "娱乐", "订阅", "会员" -> Color(0xFF8052CD)
        "人情往来" -> Color(0xFFDA547B)
        "医疗健康" -> Color(0xFFE0516A)
        "学习办公" -> Color(0xFF097E9A)
        "生活日用", "生活用品", "购物" -> Color(0xFFAE6432)
        else -> Color(0xFF586CC9)
    }
}

internal fun browseDayLabel(date: LocalDate, today: LocalDate): String {
    val relative = when (date) {
        today -> "今天   "
        today.minusDays(1) -> "昨天   "
        else -> ""
    }
    val year = if (date.year == today.year) "" else "${date.year}年"
    return "$relative$year${date.monthValue}月${date.dayOfMonth}日"
}

private val browseTime = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun AccountingEntryRow(
    item: AccountEntryWithCategory,
    onClick: () -> Unit,
    first: Boolean = true,
    last: Boolean = true,
    showDate: Boolean = false,
    checked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val entry = item.entry
    val income = entry.type == AccountType.INCOME
    val top = if (first) 15.dp else 0.dp
    val bottom = if (last) 15.dp else 0.dp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(top, top, bottom, bottom),
        color = if (checked == true) Color(0xFFF4F9FF) else BrowseSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().semantics {
                if (checked != null) {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(checked)
                }
            }.combinedClickable(
                onClick = onClick,
                onClickLabel = if (checked == null) "编辑账目" else null,
                onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) "删除账目" else null,
            ),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (checked != null) {
                    Checkbox(
                        checked = checked, onCheckedChange = null, modifier = Modifier.size(38.dp),
                        colors = CheckboxDefaults.colors(checkedColor = BrowseAccent),
                    )
                } else {
                    val tint = categoryColor(item)
                    Box(
                        Modifier.size(38.dp).background(tint.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(browseCategoryIconRes(item.category.name)), null, Modifier.size(22.dp), tint)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        entry.name, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
                        color = BrowseText, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    val time = entry.entryTime.format(browseTime)
                    val detail = if (showDate) "${entry.entryDate} $time" else time
                    if (showDate) {
                        Text(item.category.name, color = BrowseMuted, fontSize = 13.sp, lineHeight = 17.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!showDate) {
                            Text(
                                item.category.name, Modifier.weight(1f, fill = false),
                                fontSize = 13.sp, lineHeight = 18.sp, color = BrowseMuted,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            if (showDate) detail else " · $time", color = BrowseMuted,
                            fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp,
                        )
                    }
                }
                val amount = (if (income) "+¥" else "−¥") + AmountUtils.formatCents(entry.amountInCents)
                Text(
                    if (amount.length > 14) amount.replace(",", ",\u200B") else amount,
                    Modifier.fillMaxWidth(0.42f),
                    fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                    color = if (income) BrowseIncome else BrowseText, textAlign = TextAlign.End,
                    maxLines = if (amount.length > 14) 2 else 1, softWrap = amount.length > 14,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 17.sp, stepSize = 0.5.sp),
                )
            }
            if (!last) HorizontalDivider(Modifier.padding(start = 38.dp, end = 13.dp), 0.6.dp, BrowseBorder)
        }
    }
}

@Composable
private fun BrowseResultHeader(
    uiState: AccountingBrowseUiState,
    onSelectAll: () -> Unit = {},
    onApply: (BrowseOptions) -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 2.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(
            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text("账目记录", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrowseText)
            Text("共 ${uiState.totalCount} 笔", color = BrowseMuted, fontSize = 13.sp, lineHeight = 17.sp)
        }
        if (uiState.isLoading && uiState.items.isNotEmpty()) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = BrowseAccent)
        }
        BrowseSortMenu(uiState.options, onApply)
    }
    if (uiState.selectedCategoryId != null && uiState.totalCount > 0) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = onSelectAll,
                enabled = uiState.canSelectAll && uiState.categoryChange?.excludedIds?.isEmpty() != true,
                colors = ButtonDefaults.textButtonColors(contentColor = BrowseAccent),
            ) {
                Text(if (uiState.categoryChange?.excludedIds?.isEmpty() == true) "已全选" else "全选", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ChangeCategoryDialog(
    selection: CategoryChange,
    targets: List<AccountCategoryEntity>,
    saving: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var targetId by rememberSaveable(selection.source.id) { mutableStateOf<String?>(null) }
    val target = targets.firstOrNull { it.id == targetId }
    val filter = selection.filter
    val period = when {
        filter.startDate == null -> "全部年份"
        filter.startDate.dayOfMonth == 1 && filter.endDateExclusive == filter.startDate.plusMonths(1) ->
            "${filter.startDate.year}年${filter.startDate.monthValue}月"
        filter.startDate.dayOfYear == 1 && filter.endDateExclusive == filter.startDate.plusYears(1) ->
            "${filter.startDate.year}年"
        else -> "${filter.startDate} 至 ${filter.endDateExclusive?.minusDays(1)}"
    }
    val kind = if (selection.source.type == AccountType.EXPENSE) "支出" else "收入"
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = BrowseSurface,
        title = { Text("批量修改分类", color = BrowseText, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("已选中「${selection.source.name}」的 ${selection.count} 笔${kind}", color = BrowseText)
                Text(
                    if (filter.keyword.isEmpty()) period else "$period · 搜索「${filter.keyword}」",
                    color = BrowseMuted, style = MaterialTheme.typography.bodySmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                HorizontalDivider(color = BrowseBorder)
                Text(if (targets.isEmpty()) "暂无其他可用分类" else "选择新分类", color = BrowseMuted)
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 280.dp)) {
                    items(targets, key = AccountCategoryEntity::id) { category ->
                        val selected = category.id == targetId
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (selected) BrowseAccentSoft else Color.Transparent, RoundedCornerShape(12.dp))
                                .selectable(selected, enabled = !saving, role = Role.RadioButton) { targetId = category.id }
                                .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(painterResource(browseCategoryIconRes(category.name)), null,
                                Modifier.size(18.dp), tint = if (selected) BrowseAccent else BrowseMuted)
                            Text(category.name, Modifier.weight(1f), color = BrowseText)
                            RadioButton(selected = selected, onClick = null)
                        }
                    }
                }
                if (target != null) {
                    Text("仅将勾选的账目改为「${target.name}」，未勾选的账目保持原分类。", color = BrowseText)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("取消") } },
        confirmButton = {
            Button(
                enabled = target != null && !saving,
                onClick = { target?.let { onConfirm(it.id) } },
                colors = ButtonDefaults.buttonColors(containerColor = BrowseAccent),
            ) { Text(if (saving) "修改中…" else "确认修改 ${selection.count} 笔") }
        },
    )
}

@Composable
private fun BrowsePageControl(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = BrowseAccent),
    ) {
        Text(label, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BrowseStatusCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = BrowseSurface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp, color = BrowseAccent)
            } else {
                Box(
                    modifier = Modifier.size(42.dp).background(BrowseAccentSoft, CircleShape),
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
private fun BrowseErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF5F4)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = BrowseExpense,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrowseExpense.copy(alpha = 0.10f), contentColor = BrowseExpense),
            ) {
                Text("重试")
            }
        }
    }
}

internal fun accountingBrowsePreviewState(): AccountingBrowseUiState {
    val dining = AccountCategoryEntity(
        id = "preview-dining",
        name = "餐饮",
        type = AccountType.EXPENSE,
        isDefault = true,
        isActive = true,
        createdAt = 0L,
        updatedAt = 0L,
    )
    val transport = AccountCategoryEntity(
        id = "preview-transport",
        name = "交通",
        type = AccountType.EXPENSE,
        isDefault = true,
        isActive = true,
        createdAt = 1L,
        updatedAt = 0L,
    )
    val salary = AccountCategoryEntity(
        id = "preview-salary",
        name = "工资",
        type = AccountType.INCOME,
        isDefault = true,
        isActive = true,
        createdAt = 2L,
        updatedAt = 0L,
    )
    val previewDate = LocalDate.now()
    val entries = listOf(
        AccountEntryWithCategory(
            entry = AccountEntryEntity(
                id = "preview-entry-1",
                entryDate = previewDate,
                entryTime = LocalTime.of(12, 30),
                type = AccountType.EXPENSE,
                amountInCents = 2_860L,
                name = "午餐",
                categoryId = dining.id,
                note = "和朋友一起吃饭",
                createdAt = 0L,
                updatedAt = 0L,
            ),
            category = dining,
        ),
        AccountEntryWithCategory(
            entry = AccountEntryEntity(
                id = "preview-entry-2",
                entryDate = previewDate,
                entryTime = LocalTime.of(8, 20),
                type = AccountType.EXPENSE,
                amountInCents = 600L,
                name = "地铁",
                categoryId = transport.id,
                note = null,
                createdAt = 0L,
                updatedAt = 0L,
            ),
            category = transport,
        ),
        AccountEntryWithCategory(
            entry = AccountEntryEntity(
                id = "preview-entry-3",
                entryDate = previewDate.minusDays(1),
                entryTime = LocalTime.of(9, 0),
                type = AccountType.INCOME,
                amountInCents = 850_000L,
                name = "七月工资",
                categoryId = salary.id,
                note = null,
                createdAt = 0L,
                updatedAt = 0L,
            ),
            category = salary,
        ),
    )
    return AccountingBrowseUiState(
        items = entries, categories = listOf(dining, transport, salary),
        totalCount = entries.size, initialized = true,
    )
}

@Preview(name = "记账浏览 · 标准手机", widthDp = 390, heightDp = 1100, showBackground = true)
@Preview(name = "记账浏览 · 窄屏", widthDp = 320, heightDp = 1100, showBackground = true)
@Preview(name = "记账浏览 · 大字体", widthDp = 390, heightDp = 1300, fontScale = 1.5f, showBackground = true)
@Composable
private fun AccountingBrowseScreenPreview() {
    BlueTheme(darkTheme = false) {
        AccountingPager(initialPage = 1) {
            AccountingBrowseContent(
                accountingBrowsePreviewState(), rememberLazyListState(), BrowseUiActions(), {}, showTopBar = false,
                summary = AccountPeriodSummary(incomeInCents = 6_850_000, expenseInCents = 3_684_260),
            )
        }
    }
}

@Preview(name = "记账浏览 · 记录列表", widthDp = 390, heightDp = 500, showBackground = true)
@Preview(name = "记账浏览 · 四字分类", widthDp = 320, heightDp = 600, showBackground = true)
@Preview(name = "记账浏览 · 长金额大字体", widthDp = 320, heightDp = 650, fontScale = 1.5f, showBackground = true)
@Composable
private fun AccountingBrowseEntriesPreview() {
    val state = accountingBrowsePreviewState()
    BlueTheme(darkTheme = false) {
        LazyColumn(
            Modifier.fillMaxSize().background(BrowseBackground),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { BrowseResultHeader(state.copy(selectedCategoryId = state.categories.first().id)) }
            item {
                val entry = state.items.first()
                AccountingEntryRow(
                    entry.copy(
                        category = entry.category.copy(name = "学习办公"),
                        entry = entry.entry.copy(name = "购买教材", entryDate = LocalDate.of(2026, 12, 24)),
                    ),
                    onClick = {},
                )
            }
            items(state.items, key = { it.entry.id }) { AccountingEntryRow(it, {}) }
            item { AccountingEntryRow(state.items.last().let { it.copy(entry = it.entry.copy(amountInCents = 9_876_543_210_000L, name = "年度项目收入")) }, {}) }
        }
    }
}

@Preview(name = "记账浏览 · 暂无结果", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
private fun AccountingBrowseEmptyPreview() {
    BlueTheme(darkTheme = false) {
        AccountingBrowseContent(
            accountingBrowsePreviewState().copy(items = emptyList(), totalCount = 0, selectedYear = null),
            rememberLazyListState(), BrowseUiActions(), {}, showTopBar = true,
        )
    }
}
