package com.example.blue.feature.accounting

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.repository.AccountPeriodSummary
import com.example.blue.feature.common.OverviewCard
import com.example.blue.feature.common.RecordPeriodButton
import com.example.blue.feature.common.RecordPeriodHeader
import java.time.LocalDate

@Composable
internal fun BrowseOverview(
    options: BrowseOptions,
    summary: AccountPeriodSummary?,
    search: String,
    categories: List<AccountCategoryEntity>,
    onSearch: (String) -> Unit,
    onBack: (() -> Unit)?,
    onAdd: () -> Unit,
    onApply: (BrowseOptions) -> Unit,
    onFilter: () -> Unit,
) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    RecordPeriodHeader("新增账目", onAdd, onBack) { BrowsePeriodMenu(options, onApply, onFilter) }
    Column(Modifier.fillMaxWidth().padding(top = 7.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val label = when {
            options.custom != null -> "期间支出"
            options.year == null -> "总支出"
            options.month != null -> "月度支出"
            else -> "年度支出"
        }
        AccountingSummaryCard(summary, label, hidden, options.custom) { hidden = !hidden }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val focus = LocalFocusManager.current
            val searchStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, color = BrowseText)
            BasicTextField(
                value = search, onValueChange = onSearch, singleLine = true,
                modifier = Modifier.weight(1f).background(BrowseSurface, RoundedCornerShape(18.dp)),
                textStyle = searchStyle, cursorBrush = SolidColor(BrowseAccent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                decorationBox = { field ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 42.dp).padding(start = 13.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(21.dp), BrowseMuted)
                        Box(Modifier.weight(1f).padding(start = 9.dp)) {
                            if (search.isEmpty()) {
                                Text(
                                    "搜索账目名称或备注", style = searchStyle, color = BrowseMuted,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            field()
                        }
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { onSearch("") }, modifier = Modifier.size(36.dp)) {
                                Icon(painterResource(R.drawable.ic_close), "清除搜索", Modifier.size(16.dp), BrowseMuted)
                            }
                        }
                    }
                },
            )
            BrowseRoundButton(R.drawable.ic_browse_filter, "筛选", onFilter)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BrowseTypeSelector(options, categories, Modifier.weight(1f), onApply)
            Spacer(Modifier.width(12.dp))
            BrowseCategoryMenu(options, categories, onApply = onApply)
        }
    }
}

@Composable
private fun BrowsePeriodMenu(options: BrowseOptions, onApply: (BrowseOptions) -> Unit, onFilter: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val period = when {
        options.custom != null -> "自定义"
        options.year == null -> "全部时间"
        options.month != null -> "${options.year}年${options.month}月"
        else -> "${options.year}年"
    }
    val current = LocalDate.now().year
    Box {
        RecordPeriodButton(period) { expanded = true }
        DropdownMenu(expanded, { expanded = false }, shape = RoundedCornerShape(16.dp), containerColor = BrowseSurface) {
            val years = (current downTo current - 4).toList()
            (years + listOf(null)).forEach { year ->
                val label = year?.let { "${it}年" } ?: "全部时间"
                DropdownMenuItem(
                    text = { Text(label, color = if (label == period) BrowseAccent else BrowseText) },
                    onClick = {
                        expanded = false
                        onApply(options.copy(year = year, month = null, custom = null))
                    },
                )
            }
            HorizontalDivider(color = BrowseBorder)
            DropdownMenuItem(
                text = { Text("更多时间范围", color = BrowseAccent) },
                onClick = {
                    expanded = false
                    onFilter()
                },
            )
        }
    }
}

private fun Modifier.glassButton() = dropShadow(
    CircleShape, Shadow(9.dp, color = Color(0x16749AC7), offset = DpOffset(0.dp, 4.dp)),
).clip(CircleShape).background(BrowseSurface)

@Composable
private fun BrowseRoundButton(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).glassButton().clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon), label,
            Modifier.size(22.dp), BrowseAccent,
        )
    }
}

@Composable
internal fun AccountingSummaryCard(
    summary: AccountPeriodSummary?,
    label: String,
    hidden: Boolean,
    custom: ClosedRange<LocalDate>? = null,
    balanceFirst: Boolean = false,
    onToggle: () -> Unit,
) {
    fun money(value: Long?) = when {
        hidden -> "••••••"
        value == null -> "—"
        value < 0 -> "−¥" + AmountUtils.formatCents(value).removePrefix("-")
        else -> "¥" + AmountUtils.formatCents(value)
    }
    OverviewCard(
        title = label,
        value = money(if (balanceFirst) summary?.balanceInCents else summary?.expenseInCents),
        leftLabel = "收入",
        leftValue = money(summary?.incomeInCents),
        rightLabel = if (balanceFirst) "支出" else "结余",
        rightValue = money(if (balanceFirst) summary?.expenseInCents else summary?.balanceInCents),
        detail = custom?.let { "${it.start} 至 ${it.endInclusive}" },
        hidden = hidden,
        onToggle = onToggle,
    )
}
