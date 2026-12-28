package com.example.blue.feature.records

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.blue.data.local.RecordPhotos
import com.example.blue.data.local.entity.NumericRecordEntity
import com.example.blue.data.local.entity.RecordTypeEntity
import com.example.blue.data.local.entity.RecordKind
import com.example.blue.feature.common.*
import com.example.blue.feature.diary.DiaryPhotoViewer
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs

private fun NumericRecordEntity.date() = Instant.ofEpochMilli(recordedAt).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
internal fun RecordImage(name: String, label: String, modifier: Modifier, scale: ContentScale = ContentScale.Crop, radius: Int = 15) {
    val context = LocalContext.current
    val file = remember(name, context) { RecordPhotos(context).file(name) }
    AsyncImage(file, label, modifier.clip(RoundedCornerShape(radius.dp)).background(RefinedBackground), contentScale = scale)
}

@Composable
internal fun PhotoHistory(
    type: RecordTypeEntity, records: List<NumericRecordEntity>, padding: PaddingValues,
    add: () -> Unit, edit: (String) -> Unit,
) {
    var tab by rememberSaveable(type.id) { mutableIntStateOf(0) }
    var day by rememberSaveable(type.id) { mutableLongStateOf((records.firstOrNull()?.date() ?: LocalDate.now()).toEpochDay()) }
    val selected = LocalDate.ofEpochDay(day)
    val photos = remember(records) { records.filter { it.photo != null } }
    val grouped = remember(records) { records.groupBy { it.date() } }
    var open by remember { mutableStateOf<String?>(null) }
    val view: (NumericRecordEntity) -> Unit = { open = it.id }
    open?.let { id ->
        val storage = RecordPhotos(LocalContext.current)
        val index = photos.indexOfFirst { it.id == id }
        if (index >= 0) DiaryPhotoViewer(photos.map { Uri.fromFile(storage.file(requireNotNull(it.photo))) }, index) { open = null }
    }
    key(tab) {
        LazyColumn(Modifier.widthIn(max = 600.dp).fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 106.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { RecordChoices(listOf("时间轴", "照片日历", "变化对比"), tab) { tab = it } }
            if (records.isEmpty()) {
                item { RecordEmptyState("留下第一张照片", "从今天开始，看看自己的变化。", "新增记录", add) }
                return@LazyColumn
            }
            if (tab == 2) {
                item {
                    if (photos.size < 2) RecordEmptyState(if (photos.size == 1) "再记录一张就能对比" else "还没有照片",
                        "添加至少两张照片，就可以并排对比。", "新增记录", add)
                    else PhotoComparison(photos, type.unit, view)
                }
                return@LazyColumn
            }
            if (tab == 1) item { PhotoCalendar(grouped, selected) { day = it.toEpochDay() } }
            if (tab == 0 && type.kind == RecordKind.BOTH) item {
                RefinedCard(title = "最近七次", subtitle = "共 ${records.size} 条记录 · ${photos.size} 张照片", accent = RefinedTeal) {
                    RecordLineChart(records, type.unit)
                }
            }
            val shown = if (tab == 1) grouped[selected].orEmpty() else records
            if (tab == 1) item {
                Text("${selected.monthValue}月${selected.dayOfMonth}日 · " +
                    if (shown.isEmpty()) "没有记录" else "${shown.size} 条记录",
                    Modifier.padding(horizontal = 6.dp), color = RefinedMuted, fontSize = 14.sp)
            }
            items(shown, key = { it.id }) { entry ->
                RefinedCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(recordDateLabel(entry.recordedAt, "yyyy年M月d日 HH:mm"), fontWeight = FontWeight.SemiBold, color = RefinedInk)
                            entry.value?.let { Text("${formatRecordValue(it)} ${type.unit}", color = RefinedTeal, fontSize = 20.sp) }
                        }
                        TextButton(onClick = { edit(entry.id) }) { Text("编辑", color = RefinedTeal) }
                    }
                    entry.photo?.let { name ->
                        RecordImage(name, "查看照片", Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 380.dp)
                            .clickable { view(entry) }, ContentScale.Fit)
                    }
                    if (entry.note.isNotBlank()) Text(entry.note, color = RefinedInk, fontSize = 15.sp, lineHeight = 23.sp)
                }
            }
        }
    }
}

@Composable
private fun PhotoCalendar(grouped: Map<LocalDate, List<NumericRecordEntity>>, selected: LocalDate, select: (LocalDate) -> Unit) {
    val month = YearMonth.from(selected)
    val start = month.atDay(1).dayOfWeek.value - 1
    var pick by remember { mutableStateOf(false) }
    if (pick) AppDatePickerDialog(selectedDate = selected, onDismiss = { pick = false }, onDateSelected = { select(it); pick = false })
    fun shift(delta: Long) {
        val to = month.plusMonths(delta)
        select(grouped.keys.filter { YearMonth.from(it) == to }.maxOrNull() ?: to.atDay(1))
    }
    RefinedCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { pick = true }, modifier = Modifier.weight(1f)) {
                Text("${month.year}年${month.monthValue}月 ﹀", color = RefinedInk, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = { shift(-1) }) { Text("上月", color = RefinedTeal) }
            TextButton(onClick = { shift(1) }) { Text("下月", color = RefinedTeal) }
        }
        Row {
            "一二三四五六日".forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text("$it", color = RefinedMuted, fontSize = 13.sp) } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat((start + month.lengthOfMonth() + 6) / 7) { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(7) { column ->
                        val day = week * 7 + column + 1 - start
                        val cell = Modifier.weight(1f).aspectRatio(.8f)
                        if (day !in 1..month.lengthOfMonth()) Spacer(cell) else {
                            val date = month.atDay(day)
                            val list = grouped[date].orEmpty()
                            val photo = list.firstNotNullOfOrNull { it.photo }
                            val shape = RoundedCornerShape(10.dp)
                            Box(cell.clip(shape).background(if (list.isEmpty()) RefinedBackground else RefinedTeal.copy(.10f))
                                .then(if (date == selected) Modifier.border(2.dp, RefinedTeal, shape) else Modifier)
                                .clickable(onClickLabel = "查看${day}日的${list.size}条记录") { select(date) },
                                contentAlignment = if (photo == null) Alignment.Center else Alignment.BottomStart) {
                                if (photo != null) RecordImage(photo, "${day}日", Modifier.fillMaxSize(), radius = 10)
                                Text("$day", Modifier.background(if (photo != null) Color.Black.copy(.48f) else Color.Transparent, shape)
                                    .padding(horizontal = 4.dp), color = if (photo == null) RefinedInk else Color.White,
                                    fontSize = 12.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoComparison(photos: List<NumericRecordEntity>, unit: String, view: (NumericRecordEntity) -> Unit) {
    var leftId by rememberSaveable { mutableStateOf(photos.last().id) }
    var rightId by rememberSaveable { mutableStateOf(photos.first().id) }
    val left = photos.firstOrNull { it.id == leftId } ?: photos.last()
    val right = photos.firstOrNull { it.id == rightId && it.id != left.id } ?: photos.first { it.id != left.id }
    var side by remember { mutableIntStateOf(-1) }
    RefinedCard(title = "相隔 ${abs(left.date().toEpochDay() - right.date().toEpochDay())} 天", subtitle = "点日期更换照片，点图片查看大图") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(left, right).forEachIndexed { index, entry ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(onClick = { side = index }, shape = RoundedCornerShape(14.dp), color = RefinedTeal.copy(.08f)) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(recordDateLabel(entry.recordedAt, "yyyy.MM.dd") + "  ﹀", color = RefinedTeal, fontSize = 14.sp)
                            Text(recordDateLabel(entry.recordedAt, "HH:mm"), color = RefinedMuted, fontSize = 12.sp)
                        }
                    }
                    RecordImage(requireNotNull(entry.photo), "查看照片", Modifier.fillMaxWidth().aspectRatio(.75f)
                        .clickable { view(entry) }, ContentScale.Fit)
                    entry.value?.let { Text("${formatRecordValue(it)} $unit", color = RefinedTeal) }
                    if (entry.note.isNotBlank()) Text(entry.note, fontSize = 13.sp, color = RefinedMuted)
                }
            }
        }
    }
    if (side >= 0) AlertDialog(onDismissRequest = { side = -1 },
        title = { Text(if (side == 0) "更换左侧照片" else "更换右侧照片") },
        text = {
            LazyColumn(Modifier.heightIn(max = 410.dp)) {
                items(photos, key = { it.id }) { item ->
                    Row(Modifier.fillMaxWidth().clickable {
                        if (side == 0) {
                            rightId = if (item == right) left.id else right.id
                            leftId = item.id
                        } else {
                            leftId = if (item == left) right.id else left.id
                            rightId = item.id
                        }
                        side = -1
                    }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RecordImage(requireNotNull(item.photo), "选择照片", Modifier.size(56.dp))
                        Text(recordDateLabel(item.recordedAt, "yyyy.MM.dd HH:mm"), color = RefinedInk, fontSize = 14.sp)
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { side = -1 }) { Text("取消") } })
}
