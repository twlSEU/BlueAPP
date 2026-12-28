package com.example.blue.feature.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.blue.R
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.dao.DiaryPhotoRow
import com.example.blue.data.local.entity.DiaryWithImages
import com.example.blue.data.repository.DiaryBrowseOrder
import com.example.blue.data.repository.DiaryRepository
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

internal data class PhotoGroup(val name: String, val cover: DiaryPhotoRow, val count: Int)
internal data class PhotoMatches(val groups: List<PhotoGroup>, val photos: List<DiaryPhotoRow>)

internal fun matchPhotos(rows: List<DiaryPhotoRow>, query: String, ascending: Boolean): PhotoMatches {
    val groups = linkedMapOf<String, PhotoGroup>()
    val found = rows.filter { row ->
        val tags = PhotoLabels.decode(row.labels)
        if (query.isBlank()) for (name in tags) {
            val old = groups[name]
            groups[name] = if (old == null) PhotoGroup(name, row, 1) else old.copy(count = old.count + 1)
        }
        PhotoLabels.matches(tags, query)
    }
    val preferred = setOf("自拍", "天空", "美食", "动物", "风景", "植物", "运动", "人物", "宠物", "旅行", "截图")
    val ranked = groups.values.sortedWith(compareByDescending<PhotoGroup> { it.name in preferred }.thenByDescending { it.count })
    return PhotoMatches(ranked, if (ascending) found.asReversed() else found)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DiarySearch(
    repository: DiaryRepository, storage: DiaryImageStorage, state: DiaryBrowseUiState,
    vm: DiaryBrowseViewModel, initialTag: String?, close: () -> Unit, onDiary: (String) -> Unit,
    onPreview: (List<String>, Int) -> Unit, onDelete: (DiaryWithImages) -> Unit,
) {
    val focus = LocalFocusManager.current
    val keyword = state.filter.keyword
    var mode by rememberSaveable(initialTag) { mutableIntStateOf(if (initialTag == null) 0 else 2) }
    var expanded by remember { mutableStateOf(false) }
    var initialized by rememberSaveable(initialTag) { mutableStateOf(false) }
    LaunchedEffect(initialTag) {
        if (!initialized && initialTag != null && keyword != initialTag) vm.updateSearch(initialTag)
        initialized = true
    }
    val query = keyword.trim()
    val showText = mode == 1 || (mode == 0 && query.isNotEmpty())
    val showPhotos = mode != 1
    val key = Triple(state.filter, state.order, mode)
    val results by remember(repository, key) {
        if (!showPhotos) flowOf(PhotoMatches(emptyList(), emptyList()))
        else repository.photoRows(state.filter).conflate().map {
            val matches = matchPhotos(it, query, state.order == DiaryBrowseOrder.ASCENDING)
            if (it.size > 200) delay(120)
            matches
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(initialValue = null)
    val list = rememberLazyListState()
    LaunchedEffect(key) { list.scrollToItem(0) }
    LaunchedEffect(list, showText, state.items, state.canLoadPrevious, state.canLoadNext) {
        if (!showText || state.items.isEmpty()) return@LaunchedEffect
        snapshotFlow { list.layoutInfo.visibleItemsInfo.map { it.key } }.distinctUntilChanged().collect { visible ->
            if (state.canLoadPrevious && state.items.take(2).any { "entry/${it.diary.id}" in visible }) vm.loadPrevious()
            if (state.canLoadNext && state.items.takeLast(3).any { "entry/${it.diary.id}" in visible }) vm.loadNext()
        }
    }
    fun choose(name: String) {
        focus.clearFocus()
        mode = 2
        expanded = false
        vm.updateSearch(name)
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(keyword, vm::updateSearch, modifier = Modifier.weight(1f), singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = DiaryInk), cursorBrush = SolidColor(DiaryBlue),
                decorationBox = { field ->
                    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Color.White.copy(.95f)).heightIn(min = 48.dp)
                        .padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(19.dp), tint = DiaryMuted)
                        Box(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                            if (keyword.isEmpty()) Text(listOf("搜索日记正文或照片", "搜索日记正文", "搜索照片，如自拍、天空")[mode],
                                color = DiaryMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            field()
                        }
                        if (keyword.isNotEmpty()) IconButton(onClick = { vm.updateSearch("") }) {
                            Icon(painterResource(R.drawable.ic_close), "清空关键词", Modifier.size(16.dp), tint = DiaryMuted)
                        }
                    }
                })
            TextButton(onClick = close, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("取消", color = DiaryBlue, fontSize = 15.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 3.dp).clip(CircleShape)
            .background(Color(0xFFDEE9F8)).padding(3.dp)) {
            listOf("全部", "正文", "照片").forEachIndexed { index, title ->
                val selected = mode == index
                Box(Modifier.weight(1f).then(if (selected) Modifier.shadow(2.dp, CircleShape)
                    .background(Color.White, CircleShape) else Modifier).clip(CircleShape)
                    .selectable(selected, role = Role.Tab) { focus.clearFocus(); mode = index }
                    .heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                    Text(title, color = if (selected) DiaryBlue else DiaryMuted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        DiaryBrowseControls(state, vm::applyDateFilter, vm::setOrder, vm::updateMood)
        val photos = results?.photos.orEmpty()
        val groups = results?.groups.orEmpty()
        val highlights = remember(groups) { groups.distinctBy { it.cover.localPath }.take(4) }
        if (expanded) ModalBottomSheet(onDismissRequest = { expanded = false }, containerColor = DiaryWash) {
            Text("全部分类", Modifier.padding(start = 20.dp, bottom = 18.dp), fontSize = 21.sp, fontWeight = FontWeight.Bold, color = DiaryInk)
            LazyVerticalGrid(GridCells.Adaptive(92.dp), Modifier.fillMaxWidth().weight(1f, false),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                items(groups, key = { it.name }) { group -> Cover(group, storage, Modifier, ::choose) }
            }
        }
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            if (showPhotos && results == null) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = DiaryBlue) }
            if (showPhotos && query.isEmpty() && groups.isNotEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
                    .clip(RoundedCornerShape(23.dp)).background(Color.White.copy(.92f)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    SearchHeading("智能分类", if (groups.size > highlights.size) "查看全部" else null) { expanded = true }
                    Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(4) { i ->
                            if (i < highlights.size) Cover(highlights[i], storage, Modifier.weight(1f), ::choose)
                            else Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            if (showPhotos && photos.isNotEmpty()) {
                val limited = showText && photos.size > 6
                item {
                    SearchHeading((if (query.isBlank()) "全部照片" else "相关照片") + "  ${photos.size} 张",
                        if (limited) "查看全部" else null) { mode = 2; focus.clearFocus() }
                }
                val sets = if (query.isEmpty()) photos.groupBy { YearMonth.from(it.diaryDate) } else mapOf(null to if (limited) photos.take(6) else photos)
                var start = 0
                for ((month, chunk) in sets) {
                    val offset = start
                    start += chunk.size
                    if (month != null) item {
                        Text("${month.year}年${month.monthValue}月", Modifier.padding(start = 2.dp, top = 4.dp, bottom = 10.dp),
                            fontSize = 14.sp, color = DiaryMuted, fontWeight = FontWeight.Medium)
                    }
                    items((chunk.size + 2) / 3, key = { "row/" + chunk[it * 3].id }) { row ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(3) { col ->
                                val index = row * 3 + col
                                val photo = chunk.getOrNull(index)
                                val tile = Modifier.weight(1f).aspectRatio(1f)
                                if (photo == null) Spacer(tile) else {
                                    AsyncImage(storage.fileFor(photo.localPath), "${photo.diaryDate} 的照片，${PhotoLabels.decode(photo.labels).joinToString("、")}",
                                        tile.clip(RoundedCornerShape(14.dp)).background(DiaryTint).clickable {
                                            focus.clearFocus()
                                            onPreview(photos.map { it.localPath }, offset + index)
                                        }, contentScale = ContentScale.Crop)
                                }
                            }
                        }
                    }
                }
            }
            if (showText) {
                if (state.isRefreshing) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = DiaryBlue) }
                else if (state.items.isNotEmpty()) {
                    item { SearchHeading("相关日记  ${state.totalCount} 篇") }
                    items(state.items, key = { "entry/" + it.diary.id }) { diary ->
                        DiaryBrowseCard(diary, storage, { onDiary(diary.diary.id) }, onPreview, { onDelete(diary) },
                            Modifier.padding(vertical = 6.dp))
                    }
                }
                state.errorMessage?.let { error -> item { TextButton(onClick = vm::retry) { Text("$error · 重试") } } }
            }
            if ((!showText || state.isEmpty) && (!showPhotos || (results != null && photos.isEmpty()))) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(when {
                        mode == 1 -> "没有匹配的日记"
                        query.isBlank() -> "当前范围内还没有日记照片"
                        mode == 2 -> "没有匹配的照片"
                        else -> "没有匹配的日记或照片"
                    }, color = DiaryInk, fontSize = 16.sp)
                    if (showPhotos && query.isNotBlank()) Text("可在设置的「智能照片分析」中查看识别进度",
                        Modifier.padding(top = 8.dp), color = DiaryMuted, fontSize = 13.sp)
                    TextButton(onClick = vm::clearFilters) { Text("清空筛选", color = DiaryBlue) }
                }
            }
        }
    }
}

@Composable
private fun SearchHeading(label: String, action: String? = null, onClick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = DiaryInk, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        if (action != null) TextButton(onClick = onClick) { Text("$action  ›", color = DiaryBlue) }
    }
}

@Composable
private fun Cover(group: PhotoGroup, storage: DiaryImageStorage, modifier: Modifier, choose: (String) -> Unit) {
    Column(modifier.clip(RoundedCornerShape(15.dp)).clickable { choose(group.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(.9f).clip(RoundedCornerShape(15.dp)).background(DiaryTint)) {
            AsyncImage(storage.fileFor(group.cover.localPath), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.48f)), startY = 48f)))
            Text("${group.count}", Modifier.align(Alignment.BottomEnd).padding(horizontal = 7.dp, vertical = 4.dp),
                fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
        }
        Text(group.name, Modifier.padding(top = 7.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, color = DiaryInk,
            fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
internal fun DiaryPhotoInfo(repository: DiaryRepository, path: String, onTag: (String) -> Unit, onDiary: (String) -> Unit) {
    key(path) {
        val row by remember(repository, path) { repository.photoRow(path) }.collectAsStateWithLifecycle(null)
        row?.let { PhotoDetails(it, onTag, onDiary) }
    }
}

@Composable
private fun PhotoDetails(photo: DiaryPhotoRow, onTag: (String) -> Unit, onDiary: (String) -> Unit) {
    val tags = PhotoLabels.decode(photo.labels)
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        val date = photo.diaryDate
        Text("${date.year}年${date.monthValue}月${date.dayOfMonth}日", Modifier.weight(1f), color = Color.White, fontSize = 14.sp)
        TextButton(onClick = { onDiary(photo.diaryId) }) { Text("查看原日记  ›", color = Color(0xFF8FC4FF)) }
    }
    if (tags.isNotEmpty()) LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        items(tags) { tag ->
            Box(Modifier.clip(CircleShape).background(Color.White.copy(.14f)).clickable { onTag(tag) }
                .padding(horizontal = 14.dp, vertical = 8.dp)) { Text(tag, color = Color.White, fontSize = 13.sp) }
        }
    }
}
