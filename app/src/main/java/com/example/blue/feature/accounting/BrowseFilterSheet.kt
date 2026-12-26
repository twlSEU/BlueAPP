package com.example.blue.feature.accounting

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.repository.AccountBrowseFilter
import com.example.blue.data.repository.AccountBrowseSortField
import com.example.blue.feature.common.AppDatePickerDialog
import com.example.blue.model.AccountType
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

private val draftSaver = listSaver<BrowseOptions, Any?>(
    save = {
        listOf(it.year, it.month, it.custom?.start, it.custom?.endInclusive, it.categoryId, it.type, it.sortField, it.ascending)
    },
    restore = {
        BrowseOptions(
            year = it[0] as Int?, month = it[1] as Int?,
            custom = (it[2] as LocalDate?)?.rangeTo(it[3] as LocalDate),
            categoryId = it[4] as String?, type = it[5] as AccountType?,
            sortField = it[6] as AccountBrowseSortField, ascending = it[7] as Boolean,
        )
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowseFilterSheet(
    initial: BrowseOptions,
    categories: List<AccountCategoryEntity>,
    keyword: String,
    countEntries: suspend (AccountBrowseFilter) -> Int,
    onDismiss: () -> Unit,
    onApply: (BrowseOptions) -> Unit,
) {
    var draft by rememberSaveable(stateSaver = draftSaver) { mutableStateOf(initial) }
    val filter = draft.filter(keyword)
    val count by key(filter) {
        produceState<Int?>(null) {
            value = try {
                countEntries(filter)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The main list has its own error and retry UI.
                null
            }
        }
    }
    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        containerColor = Color(0xFFF7FAFE),
        scrimColor = Color(0x630B1C34),
        dragHandle = {
            Box(Modifier.padding(vertical = 9.dp).size(44.dp, 5.dp).background(Color(0xFFBFCBDD), CircleShape))
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.align(Alignment.CenterStart).size(34.dp).clip(CircleShape)
                        .background(BrowseTrack).clickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_close), "关闭筛选", Modifier.size(19.dp), BrowseMuted)
                }
                Text("筛选", color = BrowseText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "重置", Modifier.align(Alignment.CenterEnd).clickable(role = Role.Button) {
                        draft = BrowseOptions()
                    }.padding(vertical = 9.dp, horizontal = 4.dp),
                    color = BrowseAccent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(top = 14.dp, bottom = 3.dp),
            ) {
                BrowseTimeFilter(draft) { draft = it }
                SectionDivider()
                SectionTitle("收支类型")
                Spacer(Modifier.height(12.dp))
                BrowseTypeSelector(draft, categories, Modifier.fillMaxWidth()) { draft = it }
                SectionDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("分类")
                    Spacer(Modifier.weight(1f))
                    BrowseCategoryMenu(draft, categories, more = true) { draft = it }
                }
                Spacer(Modifier.height(6.dp))
                CategoryShortcuts(draft, categories) { draft = it }
                HorizontalDivider(Modifier.padding(top = 17.dp, bottom = 6.dp), color = BrowseBorder)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("排序")
                    Spacer(Modifier.weight(1f))
                    BrowseSortMenu(draft) { draft = it }
                }
            }
            HorizontalDivider(color = BrowseBorder)
            Button(
                onClick = { onApply(draft) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp).heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrowseAccent, contentColor = Color.White),
                shape = RoundedCornerShape(17.dp),
            ) {
                Text(count?.let { "查看 $it 笔账目" } ?: "查看账目", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = BrowseText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(Modifier.padding(top = 18.dp, bottom = 14.dp), color = BrowseBorder)
}

@Composable
private fun BrowseTimeFilter(options: BrowseOptions, onChange: (BrowseOptions) -> Unit) {
    val today = LocalDate.now()
    val year = options.year
    val custom = options.custom
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle("时间范围")
        Spacer(Modifier.weight(1f))
        if (year != null && custom == null) {
            AccountingYearButton(previous = true, enabled = year > 1) { onChange(options.copy(year = year - 1)) }
            Text("${year}年", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = BrowseText)
            AccountingYearButton(previous = false, enabled = year < today.year) { onChange(options.copy(year = year + 1)) }
        }
    }
    Spacer(Modifier.height(10.dp))
    BrowseSegments(
        labels = listOf("全部时间", "今年", "自定义"),
        selected = when {
            custom != null -> 2
            year == null -> 0
            year == today.year && options.month == null -> 1
            else -> -1
        },
        modifier = Modifier.fillMaxWidth(),
    ) { index ->
        onChange(
            when (index) {
                0 -> options.copy(year = null, month = null, custom = null)
                1 -> options.copy(year = today.year, month = null, custom = null)
                else -> {
                    val start = LocalDate.of(year ?: today.year, options.month ?: 1, 1)
                    val end = if (options.month == null) start.plusYears(1).minusDays(1) else start.plusMonths(1).minusDays(1)
                    options.copy(year = null, month = null, custom = custom ?: start..end)
                }
            },
        )
    }
    if (custom != null) {
        Spacer(Modifier.height(14.dp))
        BrowseCustomDates(custom) { onChange(options.copy(custom = it)) }
    } else if (year != null) {
        Spacer(Modifier.height(16.dp))
        AccountingMonthGrid(options.month) { month ->
            onChange(options.copy(month = month.takeUnless { it == options.month }))
        }
    }
}

@Composable
internal fun AccountingMonthGrid(selectedMonth: Int?, lastMonth: Int = 12, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { column ->
                    val month = row * 4 + column + 1
                    val selected = month == selectedMonth
                    val enabled = month <= lastMonth
                    Box(
                        Modifier.weight(1f).heightIn(min = 36.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (selected) BrowseAccent else BrowseTrack)
                            .selectable(selected, enabled = enabled) { onSelect(month) }
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val color = when {
                            selected -> Color.White
                            enabled -> BrowseMuted
                            else -> BrowseMuted.copy(alpha = 0.4f)
                        }
                        Text("${month}月", color = color, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AccountingYearButton(previous: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(40.dp)) {
        Icon(
            painterResource(R.drawable.ic_home_chevron_right), if (previous) "上一年" else "下一年",
            Modifier.size(17.dp, 26.dp).rotate(if (previous) 180f else 0f),
            if (enabled) BrowseAccent else Color(0xFFA5B2C5),
        )
    }
}

@Composable
private fun BrowseCustomDates(dates: ClosedRange<LocalDate>, onChange: (ClosedRange<LocalDate>) -> Unit) {
    var pickingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(true, false).forEach { start ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(BrowseTrack)
                    .clickable(role = Role.Button) { pickingStart = start }.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (start) "开始日期" else "结束日期", color = BrowseMuted, fontSize = 13.sp)
                Text(
                    (if (start) dates.start else dates.endInclusive).toString(),
                    color = BrowseText, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    autoSize = TextAutoSize.StepBased(10.sp, 16.sp),
                )
            }
        }
    }
    pickingStart?.let { start ->
        AppDatePickerDialog(
            selectedDate = if (start) dates.start else dates.endInclusive,
            onDismiss = { pickingStart = null },
            onDateSelected = { date ->
                onChange(if (start) date..maxOf(date, dates.endInclusive) else minOf(date, dates.start)..date)
                pickingStart = null
            },
        )
    }
}

@Composable
internal fun BrowseTypeSelector(
    options: BrowseOptions,
    categories: List<AccountCategoryEntity>,
    modifier: Modifier,
    onApply: (BrowseOptions) -> Unit,
) {
    val types = listOf(null, AccountType.EXPENSE, AccountType.INCOME)
    BrowseSegments(listOf("全部", "支出", "收入"), types.indexOf(options.type), modifier) {
        onApply(options.withType(types[it], categories))
    }
}

@Composable
private fun BrowseSegments(labels: List<String>, selected: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.background(BrowseTrack, RoundedCornerShape(15.dp)).padding(3.dp).selectableGroup()) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            val shape = RoundedCornerShape(13.dp)
            val background = if (active) Modifier
                .dropShadow(shape, Shadow(6.dp, color = Color(0x20607796), offset = DpOffset(0.dp, 2.dp)))
                .background(Color.White, shape) else Modifier
            Box(
                Modifier.weight(1f).then(background).clip(shape)
                    .selectable(active, role = Role.RadioButton) { onSelect(index) }
                    .heightIn(min = 32.dp).padding(horizontal = 3.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = if (active) BrowseText else BrowseMuted, fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, autoSize = TextAutoSize.StepBased(10.sp, 14.sp),
                )
            }
        }
    }
}

private fun List<AccountCategoryEntity>.visibleFor(options: BrowseOptions) =
    filter { options.type == null || it.type == options.type }

@Composable
internal fun BrowseCategoryMenu(
    options: BrowseOptions,
    categories: List<AccountCategoryEntity>,
    more: Boolean = false,
    onApply: (BrowseOptions) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val visible = categories.visibleFor(options)
    val selected = visible.firstOrNull { it.id == options.categoryId }
    val tint = if (more || selected != null) BrowseAccent else BrowseText
    Box {
        Row(
            Modifier.widthIn(max = 115.dp).clip(CircleShape).clickable(role = Role.Button) { expanded = true }
                .heightIn(min = if (more) 32.dp else 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (more) "更多" else selected?.name ?: "全部分类", Modifier.weight(1f, fill = false),
                fontSize = 14.sp, color = tint, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                painterResource(if (more) R.drawable.ic_home_chevron_right else R.drawable.ic_arrow_down),
                null, Modifier.size(18.dp), tint,
            )
        }
        DropdownMenu(
            expanded, { expanded = false }, shape = RoundedCornerShape(16.dp),
            containerColor = BrowseSurface, modifier = Modifier.heightIn(max = 360.dp),
        ) {
            (listOf(null) + visible).forEach { category ->
                val active = category?.id == options.categoryId
                val color = if (active) BrowseAccent else BrowseText
                DropdownMenuItem(
                    text = { Text(category?.name ?: "全部分类", color = color) },
                    leadingIcon = {
                        Icon(
                            painterResource(category?.let { browseCategoryIconRes(it.name) } ?: R.drawable.ic_grid),
                            null, Modifier.size(20.dp), color,
                        )
                    },
                    trailingIcon = {
                        if (active) Icon(painterResource(R.drawable.ic_browse_check), null, Modifier.size(18.dp), color)
                    },
                    onClick = {
                        onApply(options.copy(categoryId = category?.id))
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CategoryShortcuts(
    options: BrowseOptions,
    categories: List<AccountCategoryEntity>,
    onApply: (BrowseOptions) -> Unit,
) {
    val visible = categories.visibleFor(options)
    val selected = visible.firstOrNull { it.id == options.categoryId }
    val common = listOf("餐饮", "交通", "娱乐").mapNotNull { name -> visible.firstOrNull { it.name == name } }
    val shortcuts = (common + visible).distinctBy { it.id }.take(3)
    val choices = if (selected != null && selected !in shortcuts) listOf(selected) + shortcuts.take(2) else shortcuts
    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        item { CategoryChip(null, selected == null) { onApply(options.copy(categoryId = null)) } }
        choices.forEach { category ->
            item(key = category.id) {
                CategoryChip(category, category == selected) { onApply(options.copy(categoryId = category.id)) }
            }
        }
    }
}

@Composable
private fun CategoryChip(category: AccountCategoryEntity?, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) BrowseAccent else BrowseMuted
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(if (selected) BrowseAccentSoft else BrowseTrack)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 36.dp).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (category != null) Icon(painterResource(browseCategoryIconRes(category.name)), null, Modifier.size(18.dp), tint)
        Text(
            category?.name ?: "全部分类", Modifier.widthIn(max = 140.dp),
            color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (selected) Icon(painterResource(R.drawable.ic_browse_check), null, Modifier.size(16.dp), tint)
    }
}

private val sorts = listOf(
    Triple("最新优先", AccountBrowseSortField.TIME, false),
    Triple("最早优先", AccountBrowseSortField.TIME, true),
    Triple("金额从高到低", AccountBrowseSortField.AMOUNT, false),
    Triple("金额从低到高", AccountBrowseSortField.AMOUNT, true),
)

@Composable
internal fun BrowseSortMenu(options: BrowseOptions, onApply: (BrowseOptions) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = sorts.first { it.second == options.sortField && it.third == options.ascending }
    Box {
        Row(
            Modifier.clip(CircleShape).clickable(role = Role.Button) { expanded = true }
                .heightIn(min = 44.dp).padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_browse_sort), "排序方式", Modifier.size(17.dp), BrowseMuted)
            Text(selected.first, fontSize = 14.sp, color = BrowseMuted, fontWeight = FontWeight.Medium)
        }
        DropdownMenu(expanded, { expanded = false }, shape = RoundedCornerShape(16.dp), containerColor = BrowseSurface) {
            sorts.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(sort.first, color = if (selected == sort) BrowseAccent else BrowseText) },
                    trailingIcon = {
                        if (selected == sort) Icon(painterResource(R.drawable.ic_browse_check), null, Modifier.size(18.dp), BrowseAccent)
                    },
                    onClick = {
                        onApply(options.copy(sortField = sort.second, ascending = sort.third))
                        expanded = false
                    },
                )
            }
        }
    }
}
