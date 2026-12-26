package com.example.blue.feature.diary

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.blue.R
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.entity.DiaryMoodIds
import java.time.LocalDate

internal const val DiaryContentCharacterLimit = 5000
private val EditorBlue = Color(0xFF378CEF)

@Composable
internal fun DiaryEditorLayout(
    editing: Boolean,
    loading: Boolean,
    saving: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    date: LocalDate,
    time: String,
    onDate: () -> Unit,
    onTime: () -> Unit,
    selected: Set<Int>,
    onSelect: (Set<Int>) -> Unit,
    content: String,
    onContent: (String) -> Unit,
    photos: List<PhotoReference>,
    imageStorage: DiaryImageStorage,
    onAdd: () -> Unit,
    onPreview: (Int) -> Unit,
    onRemove: (PhotoReference) -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val enabled = !loading && !saving
    Scaffold(
        modifier = Modifier.background(Brush.verticalGradient(
            0f to Color(0xFFE7F1FF), .32f to Color.White,
        )).imePadding(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp)) {
                IconButton(onBack, Modifier.align(Alignment.CenterStart), enabled = !saving) {
                    Box(Modifier.size(38.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_home_chevron_right), "返回", Modifier.size(22.dp).rotate(180f), DiaryInk)
                    }
                }
                Text(if (editing) "编辑日记" else "写日记", Modifier.align(Alignment.Center),
                    fontSize = 20.sp, color = DiaryInk, fontWeight = FontWeight.Bold)
                Button(onSave, Modifier.align(Alignment.CenterEnd).heightIn(min = 38.dp), enabled = enabled,
                    colors = ButtonDefaults.buttonColors(containerColor = EditorBlue, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 17.dp, vertical = 7.dp)) {
                    Text(if (saving) "保存中…" else "保存", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        bottomBar = {
            if (!loading) {
                Box(Modifier.navigationBarsPadding().fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center) {
                    Surface(Modifier.widthIn(max = 620.dp).fillMaxWidth(), shape = CircleShape,
                        color = Color(0xFFFAFCFF), shadowElevation = 7.dp, border = BorderStroke(1.dp, Color.White)) {
                        Row(Modifier.padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onAdd, enabled = enabled) {
                                Icon(painterResource(R.drawable.ic_image_placeholder), null, Modifier.size(22.dp), DiaryBlue)
                                Spacer(Modifier.width(8.dp))
                                Text("添加照片", color = DiaryBlue, fontSize = 15.sp)
                            }
                            Spacer(Modifier.weight(1f))
                            Text("${content.length} / $DiaryContentCharacterLimit",
                                color = if (content.length >= DiaryContentCharacterLimit) EditorBlue else DiaryMuted,
                                fontSize = 14.sp)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            if (loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = EditorBlue)
            } else {
                LazyColumn(Modifier.widthIn(max = 650.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 19.dp, vertical = 15.dp)) {
                    item {
                        Row(Modifier.clickable(onClick = onDate).heightIn(min = 38.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("${date.year}年${date.monthValue}月${date.dayOfMonth}日", fontSize = 22.sp,
                                lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = DiaryInk)
                            Icon(painterResource(R.drawable.ic_arrow_down), "选择日期", Modifier.size(22.dp), DiaryInk)
                        }
                        Row(Modifier.clickable(onClick = onTime).heightIn(min = 32.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("${date.chineseWeekday()}   ·   ", color = DiaryMuted, fontSize = 15.sp)
                            Icon(painterResource(R.drawable.ic_clock), null, Modifier.size(16.dp), DiaryMuted)
                            Text("  $time", color = DiaryMuted, fontSize = 15.sp)
                            Icon(painterResource(R.drawable.ic_arrow_down), "选择时间", Modifier.size(18.dp), DiaryMuted)
                        }
                        Row(Modifier.fillMaxWidth().clickable { choosing = true }.padding(vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("心情", color = Color(0xFF4C637F), fontSize = 15.sp)
                            Spacer(Modifier.width(13.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                moodOptions.filter { it.value in selected }.forEach { DiaryMoodChip(it) }
                                Icon(painterResource(R.drawable.ic_home_add), "选择心情",
                                    Modifier.padding(2.dp).size(27.dp).border(1.dp, Color(0xFFAABCD2), CircleShape)
                                        .padding(5.dp), DiaryMuted)
                            }
                        }
                        HorizontalDivider(color = DiaryRule)
                    }
                    item {
                        BasicTextField(
                            value = content, onValueChange = onContent, enabled = enabled,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            minLines = 5,
                            textStyle = TextStyle(color = Color(0xFF203348), fontSize = 17.sp, lineHeight = 28.sp),
                            cursorBrush = SolidColor(EditorBlue),
                            decorationBox = { inner ->
                                Box {
                                    if (content.isEmpty()) Text("写下此刻的想法…", color = Color(0xFF92A4BE),
                                        fontSize = 17.sp, lineHeight = 28.sp)
                                    inner()
                                }
                            },
                        )
                    }
                    items((photos.size + 2) / 3) { row ->
                        Row(Modifier.padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(3) { column ->
                                val index = row * 3 + column
                                val photo = photos.getOrNull(index)
                                Box(Modifier.weight(1f).aspectRatio(.75f).clip(RoundedCornerShape(12.dp))) {
                                    if (photo != null) {
                                        AsyncImage(photo.model(imageStorage), "日记照片",
                                            Modifier.fillMaxSize().background(DiaryWash).clickable { onPreview(index) },
                                            contentScale = ContentScale.Crop)
                                        IconButton({ onRemove(photo) }, Modifier.align(Alignment.TopEnd).size(36.dp), enabled = enabled) {
                                            Icon(painterResource(R.drawable.ic_close), "移除照片",
                                                Modifier.size(22.dp).background(Color.Black.copy(.53f), CircleShape)
                                                    .padding(4.dp), Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (editing) item {
                        TextButton(onDelete, Modifier.padding(top = 18.dp), enabled = enabled) {
                            Text("删除日记", color = Color(0xFFD65362))
                        }
                    }
                }
            }
        }
    }
    if (choosing) {
        DiaryMoodSheet(selected, onDismiss = { choosing = false }) {
            onSelect(it)
            choosing = false
        }
    }
}

@Composable
internal fun DiaryMoodChip(option: MoodOption, small: Boolean = false) {
    val (background, ink) = when (option.value) {
        DiaryMoodIds.CALM -> Color(0xFFEAF8EB) to Color(0xFF336C42)
        DiaryMoodIds.PLEASANT, DiaryMoodIds.BORED -> Color(0xFFFFF6DE) to Color(0xFF9D620A)
        DiaryMoodIds.LOW, DiaryMoodIds.ANXIOUS -> Color(0xFFF2EDFD) to Color(0xFF70549E)
        DiaryMoodIds.ANGRY, DiaryMoodIds.ROMANTIC, DiaryMoodIds.UNWELL -> Color(0xFFFFECEE) to Color(0xFFAF4A60)
        else -> Color(0xFFEAF1FA) to Color(0xFF4A658A)
    }
    Row(Modifier.background(background, CircleShape).padding(horizontal = if (small) 7.dp else 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(option.imageRes), null, Modifier.size(if (small) 19.dp else 25.dp))
        Spacer(Modifier.width(5.dp))
        Text(option.label, fontSize = if (small) 12.sp else 14.sp, lineHeight = 18.sp, color = ink, maxLines = 1, softWrap = false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryMoodSheet(selected: Set<Int>, onDismiss: () -> Unit, onDone: (Set<Int>) -> Unit) {
    var draft by rememberSaveable(stateSaver = moodIdSetSaver) { mutableStateOf(selected) }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFFFBFCFF), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFC4CEDE)) },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("此刻的心情", color = DiaryInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("可多选 · 已选 ${draft.size} 项", Modifier.padding(top = 6.dp), fontSize = 14.sp, color = DiaryMuted)
                }
                IconButton(onDismiss) {
                    Icon(painterResource(R.drawable.ic_close), "关闭",
                        Modifier.size(30.dp).background(Color(0xFFEAF0FA), CircleShape).padding(7.dp), DiaryMuted)
                }
            }
            Spacer(Modifier.height(23.dp))
            moodOptions.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { mood ->
                        val active = mood.value in draft
                        val shape = RoundedCornerShape(14.dp)
                        Box(Modifier.weight(1f).clip(shape)
                            .background(if (active) DiaryTint else Color.Transparent)
                            .border(1.dp, if (active) Color(0xFF82B7FF) else Color.Transparent, shape)
                            .toggleable(active) { draft = if (it) draft + mood.value else draft - mood.value }) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(painterResource(mood.imageRes), null, Modifier.widthIn(max = 48.dp).fillMaxWidth(.9f).aspectRatio(1f))
                                Text(mood.label, fontSize = 14.sp, lineHeight = 21.sp, color = if (active) DiaryBlue else DiaryInk)
                            }
                            if (active) Icon(painterResource(R.drawable.ic_browse_check), null,
                                Modifier.align(Alignment.TopEnd).padding(2.dp).size(16.dp).background(EditorBlue, CircleShape)
                                    .padding(3.dp), Color.White)
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 13.dp), color = DiaryRule)
            Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ draft = emptySet() }) { Text("清空", color = DiaryMuted, fontSize = 16.sp) }
                Spacer(Modifier.width(8.dp))
                Button({ onDone(draft) }, Modifier.weight(1f).heightIn(min = 46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorBlue, contentColor = Color.White)) {
                    Text("完成", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 790)
@Composable
private fun DiaryEditorScreenPreview() {
    DiaryEditorLayout(
        false, false, false, remember { SnackbarHostState() }, {}, {}, {}, LocalDate.of(2026, 12, 26),
        "18:29", {}, {}, setOf(DiaryMoodIds.CALM, DiaryMoodIds.PLEASANT), {},
        "傍晚沿着湖走了一圈，天快黑了，湖面还留着一点橙色。", {}, emptyList(),
        DiaryImageStorage(LocalContext.current), {}, {}, {},
    )
}
