package com.example.blue.feature.accounting

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.repository.AccountPeriodSummary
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
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AccountingHeader("账目", onAdd, onBack) { BrowsePeriodMenu(options, onApply, onFilter) }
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
internal fun AccountingHeader(
    title: String,
    onAdd: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    periodSelector: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), "返回", tint = BrowseText)
            }
        }
        Text(
            title, Modifier.weight(1f).padding(start = 4.dp),
            fontSize = 32.sp, fontWeight = FontWeight.Bold, color = BrowseText,
            autoSize = TextAutoSize.StepBased(18.sp, 32.sp), maxLines = 1,
        )
        periodSelector()
        if (onAdd != null) {
            Spacer(Modifier.width(12.dp))
            BrowseRoundButton(R.drawable.ic_home_add, "新增账目", onAdd)
        }
    }
}

@Composable
internal fun AccountingPeriodButton(period: String, onClick: () -> Unit) {
    Row(
        Modifier.glassButton().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 38.dp).padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            period, Modifier.widthIn(max = 104.dp), color = BrowseText, fontWeight = FontWeight.SemiBold,
            maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 16.sp),
        )
        Spacer(Modifier.width(4.dp))
        Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(19.dp), BrowseText)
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
        AccountingPeriodButton(period) { expanded = true }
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
            Modifier.size(if (icon == R.drawable.ic_home_add) 27.dp else 22.dp), BrowseAccent,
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
    val shape = RoundedCornerShape(21.dp)
    val divider = Color(0xFFA3C3E1)
    fun money(value: Long?) = when {
        hidden -> "••••••"
        value == null -> "—"
        value < 0 -> "−¥" + AmountUtils.formatCents(value).removePrefix("-")
        else -> "¥" + AmountUtils.formatCents(value)
    }
    Column(
        Modifier.fillMaxWidth()
            .dropShadow(shape, Shadow(14.dp, color = Color(0x1680B7FC), offset = DpOffset(0.dp, 6.dp)))
            .clip(shape)
            .drawWithCache {
                val gradient = Brush.linearGradient(
                    0f to Color(0xFFF5FAFE),
                    0.5f to Color(0xFFDEF0FE),
                    1f to Color(0xFFBADEFD),
                    end = Offset(size.width * 0.61f, size.height * 1.58f),
                )
                onDrawBehind { drawRect(gradient) }
            }
            .border(0.7.dp, Brush.verticalGradient(listOf(Color.White, Color.Transparent)), shape)
            .padding(horizontal = 19.dp, vertical = 15.dp),
    ) {
        Row(
            Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onToggle)
                .heightIn(min = 29.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = BrowseMuted, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
            Icon(
                painterResource(if (hidden) R.drawable.ic_browse_hidden else R.drawable.ic_browse_eye),
                if (hidden) "显示概览金额" else "隐藏概览金额", Modifier.size(20.dp), BrowseMuted,
            )
        }
        if (custom != null) {
            Text(
                "${custom.start} 至 ${custom.endInclusive}", Modifier.padding(start = 4.dp),
                color = BrowseMuted, fontSize = 13.sp, lineHeight = 18.sp,
            )
        }
        Text(
            money(if (balanceFirst) summary?.balanceInCents else summary?.expenseInCents),
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            color = BrowseText, fontWeight = FontWeight.Bold,
            fontSize = 42.sp, lineHeight = 50.sp, letterSpacing = (-0.8).sp, maxLines = 1,
            autoSize = TextAutoSize.StepBased(9.sp, 42.sp),
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = divider)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            SummaryValue("收入", money(summary?.incomeInCents), Modifier.weight(1f).padding(start = 4.dp, end = 12.dp))
            Spacer(Modifier.width(1.dp).height(38.dp).background(divider))
            SummaryValue(
                if (balanceFirst) "支出" else "结余",
                money(if (balanceFirst) summary?.expenseInCents else summary?.balanceInCents),
                Modifier.weight(1f).padding(start = 15.dp),
            )
        }
    }
}

@Composable
private fun SummaryValue(label: String, amount: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 13.5.sp, lineHeight = 19.sp, color = BrowseMuted)
        Text(
            if (amount.length > 14) amount.replace(",", ",\u200B") else amount,
            fontWeight = FontWeight.SemiBold, color = BrowseText,
            maxLines = if (amount.length > 14) 2 else 1, fontSize = 18.sp, lineHeight = 23.sp,
            autoSize = TextAutoSize.StepBased(8.sp, 18.sp), letterSpacing = 0.sp,
        )
    }
}
