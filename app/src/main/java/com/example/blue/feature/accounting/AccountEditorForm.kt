package com.example.blue.feature.accounting

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.model.AccountType
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate

private val Ink = Color(0xFF101116)
private val SecondaryInk = Color(0xFF565A61)
private val Hint = Color(0xFF8D929B)
private val Blue = Color(0xFF0073FF)
private val Panel = RoundedCornerShape(19.dp)
private val InputStyle = TextStyle(color = Ink, fontSize = 16.sp, lineHeight = 23.sp)
private val EditorBackground = Brush.verticalGradient(
    0f to Color(0xFFE4EFFF), 0.38f to Color(0xFFF1F5FB), 1f to Color(0xFFF3F5FA),
)

@Composable
internal fun AccountEditorForm(
    title: String,
    type: AccountType,
    onTypeChange: (AccountType) -> Unit,
    amount: String,
    onAmountChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    date: LocalDate,
    time: String,
    onSelectDate: () -> Unit,
    onSelectTime: () -> Unit,
    categories: List<AccountCategoryEntity>,
    selectedCategoryId: String,
    onCategorySelected: (String) -> Unit,
    onManageCategories: () -> Unit,
    note: String,
    onNoteChange: (String) -> Unit,
    receiptHint: String?,
    possibleDuplicate: Boolean,
    saving: Boolean,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    val focus = LocalFocusManager.current
    Box(
        Modifier.fillMaxSize().background(EditorBackground).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
            val compact = maxHeight < 730.dp
            val gap = if (LocalDensity.current.fontScale > 1.1f) 12.dp
                else ((maxHeight - 610.dp) / 6).coerceIn(12.dp, 24.dp)
            val rowHeight = if (compact) 56.dp else 62.dp
            Column(Modifier.fillMaxSize().padding(horizontal = 15.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(top = 4.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    EditorHeader(title, onBack)
                    TypePicker(type, onTypeChange)
                    if (receiptHint != null) {
                        Text(
                            receiptHint,
                            Modifier.padding(horizontal = 7.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            color = if (possibleDuplicate) Color(0xFFB53924) else SecondaryInk,
                            fontSize = 14.sp, lineHeight = 20.sp,
                        )
                    }
                    AmountInput(amount, onAmountChange)
                    Column(Modifier.fillMaxWidth().clip(Panel).background(Color.White)) {
                        NameInput(name, onNameChange, rowHeight)
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), 0.7.dp, Color(0xFFE1E5EA))
                        DateAndTimeRow(
                            date, time, rowHeight,
                            onDate = { focus.clearFocus(); onSelectDate() },
                            onTime = { focus.clearFocus(); onSelectTime() },
                        )
                    }
                    CategoryPanel(
                        type, categories, selectedCategoryId,
                        onChoose = { focus.clearFocus(); onCategorySelected(it) },
                        onManage = { focus.clearFocus(); onManageCategories() },
                    )
                    NoteInput(note, onNoteChange, rowHeight)
                }
                Box(
                    Modifier.padding(top = 8.dp, bottom = if (compact) 10.dp else 20.dp)
                        .fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (saving) Color(0xFF5A9DF5) else Blue)
                        .clickable(enabled = !saving, role = Role.Button) {
                            focus.clearFocus()
                            onSave()
                        }
                        .heightIn(min = 54.dp).padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (saving) "正在保存…" else "保存账目",
                        color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorHeader(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.align(Alignment.CenterStart).offset(x = (-4).dp).size(48.dp)
                .clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(38.dp)
                    .dropShadow(CircleShape, Shadow(radius = 6.dp, color = Color(0x15516688), offset = DpOffset(0.dp, 2.dp)))
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_home_chevron_right), "返回",
                    Modifier.size(17.dp, 26.dp).rotate(180f), tint = Ink,
                )
            }
        }
        Text(
            title, Modifier.padding(horizontal = 46.dp).semantics { heading() },
            color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TypePicker(type: AccountType, onChange: (AccountType) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 2.dp).background(Color(0xFFE1E9F3), CircleShape)
            .selectableGroup().padding(3.dp),
    ) {
        listOf(AccountType.EXPENSE, AccountType.INCOME).forEach { option ->
            val active = type == option
            val surface = if (active) Modifier
                .dropShadow(CircleShape, Shadow(radius = 5.dp, color = Color(0x213D516A), offset = DpOffset(0.dp, 2.dp)))
                .background(Color.White, CircleShape) else Modifier
            Box(
                Modifier.weight(1f).then(surface).clip(CircleShape)
                    .selectable(active, role = Role.Tab, onClick = { onChange(option) })
                    .heightIn(min = 44.dp).padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (option == AccountType.EXPENSE) "支出" else "收入",
                    color = if (active) Ink else Color(0xFF666C74),
                    fontSize = 18.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun AmountInput(value: String, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        val scale = LocalDensity.current.fontScale
        val size = (maxWidth.value / (0.95f + 0.60f * value.length.coerceAtLeast(4)) / scale)
            .coerceIn(22f, 52f)
        val amountStyle = TextStyle(
            color = Ink, fontSize = size.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp,
            fontFeatureSettings = "tnum",
        )
        BasicTextField(
            value = value, onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = "金额，单位元" },
            singleLine = true, textStyle = amountStyle, cursorBrush = SolidColor(Blue),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            decorationBox = { input ->
                Column {
                    Text("金额", color = SecondaryInk, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("¥", Modifier.alignByBaseline(), color = Ink, fontSize = (size * 0.69f).sp,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(9.dp))
                        Box(Modifier.weight(1f).alignByBaseline()) {
                            if (value.isEmpty() && !focused) {
                                Text("0.00", style = amountStyle, modifier = Modifier.clearAndSetSemantics { })
                            }
                            input()
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun FieldIcon(icon: Int) {
    Icon(painterResource(icon), null, Modifier.size(23.dp), tint = SecondaryInk)
    Spacer(Modifier.width(13.dp))
}

@Composable
private fun NameInput(name: String, onChange: (String) -> Unit, height: Dp) {
    val focus = LocalFocusManager.current
    BasicTextField(
        value = name, onValueChange = onChange, singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "账目名称" },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        textStyle = InputStyle.copy(textAlign = TextAlign.Start), cursorBrush = SolidColor(Blue),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = height).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FieldIcon(R.drawable.ic_tag)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Text("请输入账目名称", style = InputStyle, color = Hint)
                    input()
                }
            }
        },
    )
}

@Composable
private fun DateAndTimeRow(
    date: LocalDate,
    time: String,
    height: Dp,
    onDate: () -> Unit,
    onTime: () -> Unit,
) {
    val dateText = "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth.value < 92 + 173 * LocalDensity.current.fontScale
        val lineHeight = if (stacked) 48.dp else height
        FlowRow(Modifier.fillMaxWidth()) {
            Row(
                Modifier.clickable(role = Role.Button, onClickLabel = "选择日期", onClick = onDate)
                    .heightIn(min = lineHeight).padding(start = 18.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FieldIcon(R.drawable.ic_calendar)
                Text(dateText, style = InputStyle, maxLines = 1,
                    autoSize = TextAutoSize.StepBased(12.sp, 16.sp, 0.5.sp))
            }
            Row(
                Modifier.then(if (stacked) Modifier.fillMaxWidth() else Modifier.weight(1f))
                    .clickable(role = Role.Button, onClickLabel = "选择时间", onClick = onTime)
                    .heightIn(min = lineHeight).padding(start = if (stacked) 54.dp else 5.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(time, style = InputStyle)
                Spacer(Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_home_chevron_right), null,
                    Modifier.size(13.dp, 19.dp), tint = Hint)
            }
        }
    }
}

@Composable
private fun CategoryPanel(
    type: AccountType,
    categories: List<AccountCategoryEntity>,
    selectedId: String,
    onChoose: (String) -> Unit,
    onManage: () -> Unit,
) {
    var open by remember(type) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val primary = categories.take(4)
    val extra = categories.drop(4).firstOrNull { it.id == selectedId }
    Column(
        Modifier.fillMaxWidth().clip(Panel).background(Color.White)
            .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("分类", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            if (extra != null) {
                Text(extra.name, Modifier.weight(1f).padding(horizontal = 10.dp)
                    .semantics { stateDescription = "已选分类" }, color = Blue, fontSize = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = "新建分类", onClick = onManage)
                    .heightIn(min = 48.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("新建", color = Blue, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(4.dp))
                Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(13.dp, 19.dp),
                    tint = Color(0xFF8296B5))
            }
        }
        if (categories.isEmpty()) {
            Text(
                "暂无可用分类，点击添加或启用",
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onManage).padding(12.dp),
                color = Blue, fontSize = 15.sp,
            )
            return@Column
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.Top) {
            primary.forEach { category ->
                val active = category.id == selectedId
                val color = categoryTint(category.name)
                CategoryTile(
                    label = category.name, icon = browseCategoryIconRes(category.name),
                    color = if (active) Color.White else color,
                    background = if (active) Blue else color.copy(alpha = 0.11f),
                    selected = active,
                    modifier = Modifier.weight(1f).clip(Panel).selectable(
                        selected = active, role = Role.RadioButton, onClick = { onChoose(category.id) },
                    ),
                )
            }
            repeat(4 - primary.size) { Spacer(Modifier.weight(1f)) }
            Box(Modifier.weight(1f)) {
                CategoryTile(
                    label = "展开", icon = R.drawable.ic_home_chevron_right,
                    color = if (extra == null) SecondaryInk else Blue,
                    background = if (extra == null) Color(0xFFEFF2F7) else Color(0xFFE8F2FF),
                    angle = if (open) -90f else 90f,
                    modifier = Modifier.fillMaxWidth().clip(Panel).clickable(
                        role = Role.Button, onClickLabel = "展开全部分类",
                    ) {
                        focus.clearFocus()
                        open = true
                    },
                )
                DropdownMenu(
                    expanded = open, onDismissRequest = { open = false },
                    modifier = Modifier.width(222.dp).heightIn(max = 396.dp),
                    shape = RoundedCornerShape(18.dp), containerColor = Color.White,
                ) {
                    categories.forEach { item ->
                        val active = item.id == selectedId
                        DropdownMenuItem(
                            modifier = Modifier.semantics { selected = active }
                                .background(if (active) Color(0xFFEEF5FF) else Color.Transparent),
                            text = { Text(item.name, color = if (active) Blue else Ink, fontSize = 16.sp) },
                            leadingIcon = {
                                Icon(painterResource(browseCategoryIconRes(item.name)), null,
                                    Modifier.size(23.dp), tint = categoryTint(item.name))
                            },
                            trailingIcon = if (active) {
                                { Icon(painterResource(R.drawable.ic_browse_check), null, Modifier.size(19.dp), tint = Blue) }
                            } else null,
                            onClick = {
                                open = false
                                onChoose(item.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun categoryTint(name: String): Color = when (name) {
    "交通出行", "交通", "奖金", "理财" -> Color(0xFF05B76F)
    "休闲娱乐", "娱乐", "订阅", "会员" -> Color(0xFF8F61F9)
    "购物", "生活日用", "生活用品", "兼职" -> Color(0xFFEB7B07)
    "医疗健康", "红包" -> Color(0xFFEF5058)
    "人情往来", "礼金" -> Color(0xFFDC538F)
    "学习办公", "报销" -> Color(0xFF119DA2)
    "餐饮美食", "餐饮", "工资" -> Blue
    else -> Color(0xFF6476A8)
}

@Composable
private fun CategoryTile(
    label: String,
    icon: Int,
    color: Color,
    background: Color,
    modifier: Modifier,
    selected: Boolean = false,
    angle: Float = 0f,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.padding(horizontal = 4.dp).sizeIn(maxWidth = 55.dp).fillMaxWidth()
                .aspectRatio(1f).background(background, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), null, Modifier.fillMaxSize(if (angle == 0f) 0.53f else 0.45f)
                .rotate(angle), tint = color)
        }
        Spacer(Modifier.height(6.dp))
        val density = LocalDensity.current
        // Keep a four-character label balanced on two lines without changing its spoken name.
        val labelWidth = if (label.length == 4 && density.fontScale > 1.1f) {
            Modifier.widthIn(max = with(density) { 32.sp.toDp() })
        } else Modifier
        Text(
            label, Modifier.padding(horizontal = 3.dp).then(labelWidth).fillMaxWidth(),
            color = if (selected) Blue else Color(0xFF34363B),
            textAlign = TextAlign.Center, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = if (label.length <= 4 && LocalDensity.current.fontScale <= 1.1f) 1 else 2,
            autoSize = TextAutoSize.StepBased(11.sp, 14.sp, 0.5.sp), overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NoteInput(note: String, onChange: (String) -> Unit, height: Dp) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = note, onValueChange = onChange, maxLines = 4,
        modifier = Modifier.fillMaxWidth().clip(Panel).background(Color.White)
            .onFocusChanged { focused = it.isFocused }.semantics { contentDescription = "备注，选填，最多100字" },
        textStyle = InputStyle, cursorBrush = SolidColor(Blue),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = height).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_entry_note), null, Modifier.size(23.dp), tint = SecondaryInk)
                Spacer(Modifier.width(13.dp))
                Box(Modifier.weight(1f)) {
                    if (note.isEmpty()) Text("添加备注（可选）", style = InputStyle, color = Hint)
                    input()
                }
                if (focused && note.isNotEmpty()) {
                    Text("${note.length}/100", Modifier.padding(start = 6.dp), color = SecondaryInk, fontSize = 12.sp)
                }
            }
        },
    )
}

@Preview(name = "新增账目", widthDp = 390, heightDp = 844, showSystemUi = true)
@Preview(name = "新增账目 · 窄屏", widthDp = 320, heightDp = 710, showSystemUi = true)
@Preview(name = "新增账目 · 大字体", widthDp = 390, heightDp = 844, fontScale = 1.4f)
@Composable
private fun AccountEditorPreview() {
    val categories = com.example.blue.data.expenseDefaults.values.map {
        AccountCategoryEntity(it, it, AccountType.EXPENSE, true, true, 0, 0)
    }
    BlueTheme(darkTheme = false) {
        AccountEditorForm(
            title = "新增账目", type = AccountType.EXPENSE, onTypeChange = {},
            amount = "", onAmountChange = {}, name = "", onNameChange = {},
            date = LocalDate.of(2026, 12, 27), time = "14:52", onSelectDate = {}, onSelectTime = {},
            categories = categories, selectedCategoryId = "餐饮美食", onCategorySelected = {}, onManageCategories = {},
            note = "", onNoteChange = {}, receiptHint = null, possibleDuplicate = false,
            saving = false, onSave = {}, onBack = {},
        )
    }
}
