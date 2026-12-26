package com.example.blue.feature.accounting

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.local.dao.ExpenseTopicDao
import com.example.blue.data.local.dao.TOPIC_PAGE_SIZE
import com.example.blue.data.local.dao.TopicTotals
import com.example.blue.data.local.entity.ExpenseTopic
import com.example.blue.data.local.entity.TopicExclusion
import com.example.blue.feature.common.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val clock = DateTimeFormatter.ofPattern("HH:mm")
private fun money(value: Long) = "¥" + AmountUtils.formatCents(value)
private fun ExpenseTopic.interval() = "${startAt.format(stamp)} 至 ${endAt.format(stamp)}"

internal class TopicActions(val add: () -> Unit, val all: () -> Unit, val open: (String) -> Unit)

// Keep navigation outside the lazy summary item so recomposition of the year can't dismiss a topic.
@Composable
internal fun rememberTopicState(dao: ExpenseTopicDao): TopicActions {
    var showAll by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val actions = remember { TopicActions({ editing = true }, { showAll = true }, { selected = it }) }

    fun write(block: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(context, "专题账单更新失败，请重试", Toast.LENGTH_SHORT).show()
            } finally {
                saving = false
            }
        }
    }

    val id = selected
    val topic = if (id == null) null else key(id) {
        remember(dao, id) { dao.observeTopic(id) }.collectAsStateWithLifecycle(null).value
    }
    if (showAll || id != null) {
        val back: () -> Unit = { if (id != null) selected = null else showAll = false }
        Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                containerColor = RefinedBackground,
                topBar = {
                    RefinedTopBar(if (id == null) "全部专题" else "专题详情", back) {
                        TextButton(onClick = { editing = true }, enabled = id == null || topic != null) {
                            Text(if (id == null) "新增" else "编辑")
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                    if (id == null) {
                        val topics by remember(dao) { dao.observeTopics(-1) }.collectAsStateWithLifecycle(emptyList())
                        LazyColumn(
                            Modifier.widthIn(max = 600.dp).fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (topics.isEmpty()) item { Text("暂无专题，点击右上角新增", color = RefinedMuted) }
                            items(topics, key = { it.id }) { item ->
                                RefinedCard { TopicLink(dao, item, actions.open) }
                            }
                        }
                    } else if (topic != null) {
                        key(topic.id, topic.startAt, topic.endAt) {
                            TopicDetail(dao, topic, onDelete = { deleting = true }) { entryId, exclude ->
                                write { dao.setExcluded(TopicExclusion(topic.id, entryId), exclude) }
                            }
                        }
                    } else {
                        Text("正在读取专题…", color = RefinedMuted)
                    }
                }
            }
        }
    }
    if (editing && (id == null || topic != null)) {
        TopicEditor(topic, saving, { if (!saving) editing = false }) { value ->
            write {
                dao.save(value)
                editing = false
                selected = value.id
            }
        }
    }
    if (deleting && topic != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("删除专题账单？") },
            text = { Text("将删除「${topic.name}」和它的排除设置，原始账目会保留。") },
            confirmButton = {
                TextButton(enabled = !saving, onClick = {
                    write {
                        dao.delete(topic.id)
                        deleting = false
                        selected = null
                    }
                }) { Text("删除", color = RefinedCoral) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("取消") } },
        )
    }
    return actions
}

@Composable
internal fun TopicSummaryCard(dao: ExpenseTopicDao, actions: TopicActions) {
    val topics by remember(dao) { dao.observeTopics(4) }.collectAsStateWithLifecycle(emptyList())
    YearSummaryCard(
        title = "专题账单",
        supportingText = "按自选时段统计支出",
        headerAction = {
            TextButton(onClick = actions.add, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("＋ 新增", color = BrowseAccent, maxLines = 1, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        if (topics.isEmpty()) {
            Text("新建专题，单独查看一次旅行或出差的花费。", color = BrowseMuted,
                style = MaterialTheme.typography.bodyMedium)
        }
        topics.take(3).forEachIndexed { index, topic ->
            if (index > 0) HorizontalDivider(color = BrowseBorder)
            key(topic.id) { TopicLink(dao, topic, actions.open, amountColor = BrowseText) }
        }
        if (topics.size > 3) {
            TextButton(onClick = actions.all, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("查看全部专题 ›", color = BrowseAccent)
            }
        }
    }
}

@Composable
private fun TopicLink(dao: ExpenseTopicDao, topic: ExpenseTopic, open: (String) -> Unit, amountColor: androidx.compose.ui.graphics.Color = RefinedCoral) {
    val totals by remember(dao, topic.id) { dao.totals(topic.id) }.collectAsStateWithLifecycle(null)
    Column(Modifier.fillMaxWidth().clickable { open(topic.id) }.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(topic.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = RefinedInk, fontWeight = FontWeight.Medium)
            Text(totals?.let { money(it.total) } ?: "…", color = amountColor, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(5.dp))
        Text(topic.interval(), style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
    }
}

@Composable
private fun TopicEditor(topic: ExpenseTopic?, saving: Boolean, back: () -> Unit, save: (ExpenseTopic) -> Unit) {
    var name by rememberSaveable { mutableStateOf(topic?.name.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(topic?.note.orEmpty()) }
    val today = LocalDate.now()
    var start by rememberSaveable { mutableStateOf(topic?.startAt ?: today.atStartOfDay()) }
    var end by rememberSaveable { mutableStateOf(topic?.endAt ?: today.atTime(23, 59)) }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            containerColor = RefinedBackground,
            topBar = { RefinedTopBar(if (topic == null) "新增专题" else "编辑专题", back) },
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RefinedCard(Modifier.widthIn(max = 600.dp)) {
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("专题名称") }, placeholder = { Text("南京旅游支出") })
                    TopicTime("开始时间", start) { start = it }
                    TopicTime("结束时间", end) { end = it }
                    if (end < start) {
                        Text("结束时间不能早于开始时间", color = MaterialTheme.colorScheme.error)
                    } else {
                        Text("包含起止分钟内的全部支出，可在明细中排除个别账目。", color = RefinedMuted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), maxLines = 4,
                        label = { Text("备注（选填）") })
                    Button(
                        onClick = {
                            save(ExpenseTopic(topic?.id ?: UUID.randomUUID().toString(), name.trim(),
                                start, end, note.trim(), System.currentTimeMillis()))
                        },
                        enabled = !saving && name.isNotBlank() && end >= start,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("保存专题") }
                }
            }
        }
    }
}

@Composable
private fun TopicTime(label: String, value: LocalDateTime, update: (LocalDateTime) -> Unit) {
    var date by rememberSaveable { mutableStateOf(false) }
    var time by rememberSaveable { mutableStateOf(false) }
    Text(label, color = RefinedInk, fontWeight = FontWeight.Medium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 320.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppDateSelector(value.toLocalDate().toString(), { date = true }, Modifier.fillMaxWidth())
                AppTimeSelector(value.format(clock), { time = true }, Modifier.fillMaxWidth())
            }
        } else {
            AppDateTimeSelectorRow(value.toLocalDate().toString(), value.format(clock), { date = true }, { time = true })
        }
    }
    if (date) AppDatePickerDialog(
        earliestDate = LocalDate.of(1, 1, 1), latestDate = LocalDate.of(9999, 12, 31),
        selectedDate = value.toLocalDate(), onDismiss = { date = false },
        onDateSelected = { update(it.atTime(value.toLocalTime())); date = false },
    )
    if (time) AppTimePickerDialog(
        selectedTime = value.toLocalTime(), onDismiss = { time = false },
        onTimeSelected = { update(value.toLocalDate().atTime(it.hour, it.minute)); time = false },
    )
}

@Composable
private fun TopicDetail(
    dao: ExpenseTopicDao,
    topic: ExpenseTopic,
    onDelete: () -> Unit,
    onExclude: (String, Boolean) -> Unit,
) {
    val totals by remember(dao, topic.id) { dao.totals(topic.id) }.collectAsStateWithLifecycle(null)
    val categories by remember(dao, topic.id) { dao.categories(topic.id) }.collectAsStateWithLifecycle(emptyList())
    val summary = totals ?: return
    LazyColumn(
        Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("summary") { TopicOverview(topic, summary, onDelete) }
        item("categories") { CategoryShareCard("支出分类占比", "暂无计入的支出", categories, RefinedCoral) }
        item("days") { TopicTrend(dao, topic) }
        item("heading") {
            Text("相关账目 · ${summary.matched} 笔", color = RefinedInk,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(if (summary.matched == 0) "这段时间没有支出" else
                "已排除 ${summary.matched - summary.included} 笔，仅影响本专题。",
                style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
        }
        // Each lazy item owns a bounded database subscription. Keep its height while loading
        // so an empty first frame cannot cause LazyColumn to request all subsequent pages.
        items((summary.matched + TOPIC_PAGE_SIZE - 1) / TOPIC_PAGE_SIZE, key = { "page-$it" }) { index ->
            val offset = index * TOPIC_PAGE_SIZE
            TopicPage(dao, topic.id, offset, minOf(TOPIC_PAGE_SIZE, summary.matched - offset), onExclude)
        }
    }
}

@Composable
private fun TopicOverview(topic: ExpenseTopic, stats: TopicTotals, onDelete: () -> Unit) {
    RefinedCard(title = topic.name, subtitle = topic.interval()) {
        if (topic.note.isNotEmpty()) Text(topic.note, color = RefinedMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RefinedMetric("总支出", money(stats.total), Modifier.weight(1f), RefinedCoral)
            RefinedMetric("日均支出 · ${topic.days()} 天",
                money(roundedAverage(stats.total, topic.days())), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RefinedMetric("支出笔数", "${stats.included} 笔", Modifier.weight(1f))
            RefinedMetric("单笔最高", money(stats.highest), Modifier.weight(1f))
        }
        TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.End)) {
            Text("删除专题", color = RefinedCoral)
        }
    }
}

@Composable
private fun TopicTrend(dao: ExpenseTopicDao, topic: ExpenseTopic) {
    var week by rememberSaveable { mutableIntStateOf(0) }
    val first = topic.startAt.toLocalDate().plusDays(week * 7L)
    val last = minOf(first.plusDays(6), topic.endAt.toLocalDate())
    val dates = remember(first, last) { generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.toList() }
    RefinedCard(title = "每日支出趋势") {
        RefinedPeriodSelector(
            label = when {
                first == last -> first.toString()
                first.year == last.year -> "$first 至 ${last.toString().takeLast(5)}"
                else -> "$first 至 $last"
            },
            onPrevious = { if (week > 0) week-- },
            onNext = { if (last < topic.endAt.toLocalDate()) week++ },
            canMoveBack = week > 0, canMoveForward = last < topic.endAt.toLocalDate(),
        )
        key(first, last) {
            val days by remember(dao, topic.id, first, last) {
                dao.daily(topic.id, first, last)
            }.collectAsStateWithLifecycle(emptyList())
            val peak = days.maxOfOrNull { it.total }?.coerceAtLeast(1L) ?: 1L
            dates.forEach { date ->
                val total = days.firstOrNull { it.entryDate == date }?.total ?: 0L
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(date.toString().takeLast(5), style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
                    Box(Modifier.weight(1f).height(7.dp).background(RefinedLine, CircleShape)) {
                        Box(Modifier.fillMaxWidth(total.toFloat() / peak).height(7.dp).background(RefinedBlue, CircleShape))
                    }
                    Text(money(total), style = MaterialTheme.typography.labelLarge, color = RefinedInk)
                }
            }
        }
    }
}

@Composable
private fun TopicPage(
    dao: ExpenseTopicDao,
    topicId: String,
    offset: Int,
    size: Int,
    onExclude: (String, Boolean) -> Unit,
) {
    val rows by remember(dao, topicId, offset) { dao.page(topicId, offset) }
        .collectAsStateWithLifecycle(emptyList())
    Surface(shape = MaterialTheme.shapes.large, color = androidx.compose.ui.graphics.Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            if (rows.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(78.dp * size), contentAlignment = Alignment.TopCenter) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            rows.forEachIndexed { index, row ->
                Row(Modifier.fillMaxWidth().heightIn(min = 78.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (row.excluded) RefinedMuted else RefinedInk)
                        Text("${row.entryDate} ${row.entryTime.format(clock)} · ${row.category}",
                            style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(money(row.amountInCents), color = if (row.excluded) RefinedMuted else RefinedCoral)
                        if (row.excluded) Text("已排除", style = MaterialTheme.typography.labelSmall, color = RefinedMuted)
                    }
                    TextButton(onClick = { onExclude(row.id, !row.excluded) }) {
                        Text(if (row.excluded) "恢复" else "排除")
                    }
                }
                if (index != rows.lastIndex) HorizontalDivider(color = RefinedLine)
            }
        }
    }
}
