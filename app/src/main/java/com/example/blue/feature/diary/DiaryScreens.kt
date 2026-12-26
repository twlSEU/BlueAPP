package com.example.blue.feature.diary

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.blue.R
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.entity.DiaryEntity
import com.example.blue.data.local.entity.DiaryImageEntity
import com.example.blue.data.local.entity.DiaryMoodEntity
import com.example.blue.data.local.entity.DiaryMoodIds
import com.example.blue.data.local.entity.DiaryWithImages
import com.example.blue.data.local.entity.selectedMoodIds
import com.example.blue.data.repository.DiaryMoodAggregate
import com.example.blue.data.repository.DiaryPeriodSummary
import com.example.blue.data.repository.DiaryRepository
import com.example.blue.feature.common.AppAnimatedFloatingAction
import com.example.blue.feature.common.AppBackButton
import com.example.blue.feature.common.AppDatePickerDialog
import com.example.blue.feature.common.AppTimePickerDialog
import com.example.blue.feature.common.DeleteConfirmationDialog
import com.example.blue.feature.common.appScaffoldContentWindowInsets
import com.example.blue.ui.theme.BlueTheme
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DiaryMonthBackground = Color(0xFFF5F9FE)
private val DiaryMonthSurface = Color(0xFFFEFFFF)
private val DiaryMonthTitle = Color(0xFF0D2146)
private val DiaryMonthMuted = Color(0xFF7C90AE)
private val DiaryMonthTile = Color(0xFFF1F7FE)
private val DiaryMonthBlue = Color(0xFF4B9BFF)
private val DiaryMonthDivider = Color(0xFFE8EFF8)
private val DiaryMonthShadow = Color(0xFF7D9FC4).copy(alpha = 0.09f)
private val DiaryMonthShape = RoundedCornerShape(24.dp)
internal val moodIdSetSaver = listSaver<Set<Int>, Int>(
    save = { selected -> selected.toList() },
    restore = { saved -> saved.toSet() },
)
internal data class MoodOption(
    val value: Int,
    val label: String,
    val imageRes: Int,
)
internal val moodOptions = listOf(
    MoodOption(DiaryMoodIds.SAD, "伤心", R.drawable.mood_shangxin),
    MoodOption(DiaryMoodIds.LOW, "低落", R.drawable.mood_diluo),
    MoodOption(DiaryMoodIds.ANGRY, "愤怒", R.drawable.mood_fennv),
    MoodOption(DiaryMoodIds.CALM, "平静", R.drawable.mood_pingjing),
    MoodOption(DiaryMoodIds.PLEASANT, "愉快", R.drawable.mood_yukuai),
    MoodOption(DiaryMoodIds.TIRED, "疲惫", R.drawable.mood_pibei),
    MoodOption(DiaryMoodIds.UNWELL, "不适", R.drawable.mood_bushi),
    MoodOption(DiaryMoodIds.ANXIOUS, "焦虑", R.drawable.mood_jiaolv),
    MoodOption(DiaryMoodIds.BORED, "无聊", R.drawable.mood_wuliao),
    MoodOption(DiaryMoodIds.ROMANTIC, "恋爱", R.drawable.mood_lianai),
)

internal fun diaryMoodLabel(value: Int): String =
    moodOptions.firstOrNull { it.value == value }?.label ?: "未记录心情"

internal fun diaryMoodLabels(values: Collection<Int>): String {
    val labels = moodOptions
        .filter { option -> option.value in values }
        .map(MoodOption::label)
    return labels.takeIf { it.isNotEmpty() }?.joinToString("、") ?: "未记录心情"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryYearScreen(
    repository: DiaryRepository,
    imageStorage: DiaryImageStorage,
    onNewDiary: (Int, Int) -> Unit,
    onOpenMonth: (Int, Int) -> Unit,
    onBack: () -> Unit,
    showTopBar: Boolean = true,
) {
    val today = remember { LocalDate.now() }
    val currentYear = today.year
    var year by rememberSaveable { mutableIntStateOf(currentYear) }
    val monthAggregateFlow = remember(repository, year) { repository.observeMonthAggregates(year) }
    val monthAggregates by monthAggregateFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val byMonth = remember(monthAggregates) { monthAggregates.associateBy { it.month } }
    val displayedMonths = remember(year, today) { diaryMonthsForYear(year, today) }
    Scaffold(
        containerColor = if (showTopBar) DiaryWash else Color.Transparent,
        topBar = { if (showTopBar) DiaryYearTopBar(onBack = onBack) },
        contentWindowInsets = appScaffoldContentWindowInsets(showTopBar),
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 17.dp, vertical = 5.dp),
        ) {
            item(key = "year-selector") {
                DiaryYearBar(year, "${monthAggregates.sumOf { it.diaryCount }} 篇") { year = it }
            }
            items(displayedMonths, key = { "$year-$it" }) { month ->
                val aggregate = byMonth[month]
                DiaryArchiveMonth(
                    month = month,
                    current = year == currentYear && month == today.monthValue,
                    count = aggregate?.diaryCount ?: 0,
                    lastDate = aggregate?.lastDiaryDate,
                    thumbnail = aggregate?.thumbnailPath?.let(imageStorage::fileFor),
                    onOpen = { onOpenMonth(year, month) },
                    onAdd = { onNewDiary(year, month) },
                )
            }
        }
    }
}

@Composable
private fun DiaryArchiveMonth(
    month: Int,
    current: Boolean,
    count: Int,
    lastDate: LocalDate?,
    thumbnail: File?,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().diaryTimeline(66.dp, 42.dp, count == 0)
            .clickable(onClick = onOpen).padding(start = 1.dp),
    ) {
        Text("${month}月", Modifier.width(85.dp).padding(top = 27.dp),
            fontSize = 22.sp, lineHeight = 29.sp, color = if (current) DiaryBlue else DiaryInk,
            fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (count == 0) "还没有日记" else "$count 篇日记",
                        color = DiaryInk, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(lastDate?.let { "最近记录  ${it.monthValue}月${it.dayOfMonth}日" }
                        ?: "等待这个月的第一段故事", color = DiaryMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
                if (count == 0) {
                    IconButton(onClick = onAdd) {
                        Icon(painterResource(R.drawable.ic_home_add), "为${month}月写日记",
                            Modifier.size(28.dp).border(1.3.dp, DiaryBlue, CircleShape).padding(5.dp), DiaryBlue)
                    }
                } else {
                    thumbnail?.let { DiaryMonthThumbnail(it, 74.dp, DiaryTint) }
                    Icon(painterResource(R.drawable.ic_home_chevron_right), null,
                        Modifier.padding(start = 4.dp).size(17.dp), DiaryMuted)
                }
            }
            androidx.compose.material3.HorizontalDivider(color = DiaryRule)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryYearTopBar(onBack: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                "日记",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = DiaryInk,
            )
        },
        navigationIcon = { AppBackButton(onClick = onBack) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = DiaryWash,
            scrolledContainerColor = DiaryWash,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryMonthScreen(
    repository: DiaryRepository,
    year: Int,
    month: Int,
    onOpenDiary: (String) -> Unit,
    onCreateDiary: () -> Unit,
    onBack: () -> Unit,
    onCreateDiaryForDate: (LocalDate) -> Unit = { onCreateDiary() },
) {
    val yearMonth = remember(year, month) { YearMonth.of(year, month) }
    // Keep the lazy list out of layout until Room has emitted real data. On a back
    // navigation the flow otherwise starts as an empty list, which clamps the restored
    // LazyListState to index 0 before the month's entries arrive.
    val diaryFlow = remember(repository, yearMonth) {
        repository.observeMonth(yearMonth)
            .map<List<DiaryWithImages>, List<DiaryWithImages>?> { it }
    }
    val summaryFlow = remember(repository, yearMonth) { repository.observeMonthSummary(yearMonth) }
    val moodFlow = remember(repository, yearMonth) { repository.observeMonthMoodCounts(yearMonth) }
    val diaries by diaryFlow.collectAsStateWithLifecycle(initialValue = null)
    val summary by summaryFlow.collectAsStateWithLifecycle(
        initialValue = DiaryPeriodSummary(
            recordDays = 0,
            diaryCount = 0,
            totalCharacterCount = 0L,
            averageCharacterCount = 0.0,
            longestCharacterCount = 0,
        ),
    )
    val moods by moodFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    DiaryMonthContent(
        yearMonth = yearMonth,
        diaries = diaries,
        summary = summary,
        moods = moods,
        onOpenDiary = onOpenDiary,
        onCreateDiary = onCreateDiary,
        onBack = onBack,
        onCreateDiaryForDate = onCreateDiaryForDate,
    )
}

@Composable
private fun DiaryMonthContent(
    yearMonth: YearMonth,
    diaries: List<DiaryWithImages>?,
    summary: DiaryPeriodSummary,
    moods: List<DiaryMoodAggregate>,
    onOpenDiary: (String) -> Unit,
    onCreateDiary: () -> Unit,
    onBack: () -> Unit,
    onCreateDiaryForDate: (LocalDate) -> Unit,
) {
    val diariesByDate = remember(diaries) { diaries?.groupBy { it.diary.diaryDate } }
    val recordedDates = remember(diariesByDate) { diariesByDate?.keys?.sortedDescending() }
    val listState = rememberLazyListState()
    Scaffold(
        containerColor = DiaryMonthBackground,
        topBar = { DiaryMonthTopBar(yearMonth = yearMonth, onBack = onBack) },
        floatingActionButton = { DiaryMonthFloatingAction(onClick = onCreateDiary) },
    ) { padding ->
        if (recordedDates == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = DiaryMonthBlue)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().align(Alignment.TopCenter),
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item(key = "month-summary-${yearMonth.year}-${yearMonth.monthValue}", contentType = "month-summary") {
                        DiaryMonthSummaryCard(summary = summary, moods = moods)
                    }
                    if (recordedDates.isEmpty()) {
                        item(key = "empty-month", contentType = "empty-state") {
                            EmptyDiaryMonth(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(180),
                                    placementSpec = tween(220),
                                    fadeOutSpec = tween(180),
                                ),
                                message = "这个月还没有日记。",
                            )
                        }
                    } else {
                        items(
                            items = recordedDates,
                            key = { it.toString() },
                            contentType = { "diary-day-section" },
                        ) { date ->
                            DiaryDaySection(
                                date = date,
                                diaries = diariesByDate?.get(date).orEmpty(),
                                onOpenDiary = onOpenDiary,
                                onCreateDiary = { onCreateDiaryForDate(date) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(180),
                                    placementSpec = tween(220),
                                    fadeOutSpec = tween(180),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "日记 · 月份 · 设计", showBackground = true, widthDp = 390, heightDp = 790)
@Preview(name = "日记 · 月份 · 手机", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844)
@Preview(name = "日记 · 月份 · 窄屏", showBackground = true, showSystemUi = true, widthDp = 320, heightDp = 800)
@Preview(name = "日记 · 月份 · 大字体", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 1000, fontScale = 1.5f)
@Composable
private fun DiaryMonthScreenPreview() {
    val diaries = listOf(
        diaryMonthPreviewEntry(27, "00:04", "昨晚熬夜到两点半 就是不想睡\n上午完成了几道练习题，下午和朋友出去散步。晚饭吃了喜欢的菜，记下这些普通的小事，也想提醒自己明天早点休息。", setOf(DiaryMoodIds.TIRED)),
        diaryMonthPreviewEntry(24, "21:59", "秋招\n好累", setOf(DiaryMoodIds.LOW, DiaryMoodIds.TIRED, DiaryMoodIds.ANXIOUS)),
        diaryMonthPreviewEntry(16, "22:18", "今天有些疲惫，事情比想象中多。整理了房间，也给自己泡了一杯热茶。希望慢慢找到合适的节奏，把生活过得更从容一点。", setOf(DiaryMoodIds.LOW, DiaryMoodIds.TIRED, DiaryMoodIds.ANXIOUS)),
        diaryMonthPreviewEntry(12, "20:36", "下午下了一场雨，出门的时候空气很清新。最近一直在准备面试，偶尔会担心自己的进度。今晚把想做的事情列下来，先从最小的一件开始。", setOf(DiaryMoodIds.LOW, DiaryMoodIds.ANXIOUS), withPhoto = false),
        diaryMonthPreviewEntry(9, "23:10", "认真准备了一整天，还是有一点紧张。路过常去的小店，买了喜欢的面包。生活里这些小小的片刻，让今天变得没有那么难。", setOf(DiaryMoodIds.LOW, DiaryMoodIds.ANXIOUS), withPhoto = false),
        diaryMonthPreviewEntry(5, "22:05", "今天忙到很晚，终于完成了计划中的练习。接下来还要继续复习，不过先好好睡一觉。希望醒来之后能有新的精神。", setOf(DiaryMoodIds.TIRED, DiaryMoodIds.ANXIOUS), withPhoto = false),
        diaryMonthPreviewEntry(2, "19:42", "新的一月开始了。给自己定了几个小目标，也留一些时间休息。面对不确定的事情会焦虑，但今天还是往前走了一点。", setOf(DiaryMoodIds.ANXIOUS), withPhoto = false),
    )
    val summary = DiaryPeriodSummary(
        recordDays = diaries.map { it.diary.diaryDate }.distinct().size,
        diaryCount = diaries.size,
        totalCharacterCount = diaries.sumOf { it.diary.content.count { character -> !character.isWhitespace() }.toLong() },
    )
    val moods = diaries.flatMap { it.selectedMoodIds }.groupingBy { it }.eachCount()
        .map { (mood, count) -> DiaryMoodAggregate(mood, count) }

    BlueTheme(darkTheme = false, dynamicColor = false) {
        DiaryMonthContent(
            yearMonth = YearMonth.of(2026, 9),
            diaries = diaries,
            summary = summary,
            moods = moods,
            onOpenDiary = {},
            onCreateDiary = {},
            onBack = {},
            onCreateDiaryForDate = {},
        )
    }
}

@Preview(name = "日记 · 月份 · 空状态", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844)
@Composable
private fun DiaryMonthEmptyPreview() {
    BlueTheme(darkTheme = false, dynamicColor = false) {
        DiaryMonthContent(
            yearMonth = YearMonth.of(2026, 9),
            diaries = emptyList(),
            summary = DiaryPeriodSummary(),
            moods = emptyList(),
            onOpenDiary = {},
            onCreateDiary = {},
            onBack = {},
            onCreateDiaryForDate = {},
        )
    }
}

private fun diaryMonthPreviewEntry(
    day: Int,
    time: String,
    content: String,
    moods: Set<Int>,
    withPhoto: Boolean = true,
): DiaryWithImages {
    val id = "month-preview-$day"
    return DiaryWithImages(
        diary = DiaryEntity(id, LocalDate.of(2026, 9, day), LocalTime.parse(time), content, createdAt = 0, updatedAt = 0),
        images = if (withPhoto) listOf(
            DiaryImageEntity("$id-photo", id, "diary_images/$id.jpg", sortOrder = 0, createdAt = 0),
        ) else emptyList(),
        moods = moods.map { DiaryMoodEntity(id, it) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryEditorScreen(
    repository: DiaryRepository,
    imageStorage: DiaryImageStorage,
    diaryId: String?,
    initialYearMonth: YearMonth? = null,
    initialDate: LocalDate? = null,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    onShowMessage: ((String, Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var loadedDiary by remember { mutableStateOf<DiaryWithImages?>(null) }
    var isLoading by remember { mutableStateOf(diaryId != null) }
    var dateText by rememberSaveable {
        mutableStateOf(
            (initialDate ?: defaultNewDiaryDate(initialYearMonth)).format(dateFormatter),
        )
    }
    var timeText by rememberSaveable { mutableStateOf(LocalTime.now().format(timeFormatter)) }
    var content by rememberSaveable { mutableStateOf("") }
    var selectedMoods by rememberSaveable(stateSaver = moodIdSetSaver) {
        mutableStateOf<Set<Int>>(emptySet())
    }
    var photos by rememberSaveable(stateSaver = photoReferenceListSaver) {
        mutableStateOf<List<PhotoReference>>(emptyList())
    }
    var initialized by rememberSaveable { mutableStateOf(diaryId == null) }
    var saving by remember { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var deleteConfirmation by remember { mutableStateOf(false) }
    var photoRemovalTarget by remember { mutableStateOf<PhotoReference?>(null) }
    var previewIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(diaryId) {
        if (diaryId != null) {
            isLoading = true
            loadedDiary = repository.observeDiary(diaryId).first()
            isLoading = false
        }
    }
    LaunchedEffect(loadedDiary, initialized) {
        val item = loadedDiary ?: return@LaunchedEffect
        if (!initialized) {
            dateText = item.diary.diaryDate.format(dateFormatter)
            timeText = item.diary.diaryTime.format(timeFormatter)
            content = item.diary.content
            selectedMoods = item.selectedMoodIds
            photos = item.images.sortedBy { it.sortOrder }.map { PhotoReference.Existing(it.localPath) }
            initialized = true
        }
    }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20),
    ) { uris ->
        photos = photos + uris.map { PhotoReference.New(it) }
    }

    fun saveDiary() {
        val diaryDate = dateText.toLocalDateOrNull()
        val diaryTime = timeText.toLocalTimeOrNull()
        val allowedMonth = loadedDiary?.diary?.diaryDate?.let(YearMonth::from)
            ?: initialDate?.let(YearMonth::from)
            ?: initialYearMonth
            ?: YearMonth.now()
        when {
            diaryDate == null -> scope.launch { snackbarHostState.showSnackbar("请输入正确的日期") }
            diaryTime == null -> scope.launch { snackbarHostState.showSnackbar("请输入正确的时间") }
            YearMonth.from(diaryDate) != allowedMonth -> scope.launch { snackbarHostState.showSnackbar("请选择当月日期") }
            diaryDate.isAfter(LocalDate.now()) -> scope.launch { snackbarHostState.showSnackbar("不能选择未来日期") }
            content.isBlank() && photos.isEmpty() -> scope.launch { snackbarHostState.showSnackbar("请填写正文或至少添加一张照片") }
            else -> {
                if (saving) return
                saving = true
                scope.launch {
                    val newlyCopiedPaths = mutableListOf<String>()
                    runCatching {
                    val id = diaryId ?: UUID.randomUUID().toString()
                    val oldPaths = loadedDiary?.images.orEmpty().map { it.localPath }.toSet()
                    val resolvedPaths = photos.map { photo ->
                        when (photo) {
                            is PhotoReference.Existing -> photo.localPath
                            is PhotoReference.New -> imageStorage.copyFromUri(context, photo.uri).also {
                                newlyCopiedPaths += it
                            }
                        }
                    }
                    repository.saveDiary(
                        diary = DiaryEntity(
                            id = id,
                            diaryDate = diaryDate,
                            diaryTime = diaryTime,
                            content = content.trim(),
                            createdAt = loadedDiary?.diary?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            mood = selectedMoods.minOrNull(),
                        ),
                        images = resolvedPaths.mapIndexed { index, path ->
                            DiaryImageEntity(
                                id = UUID.randomUUID().toString(),
                                diaryId = id,
                                localPath = path,
                                sortOrder = index,
                                createdAt = System.currentTimeMillis(),
                            )
                        },
                        moods = selectedMoods,
                    )
                    for (path in oldPaths - resolvedPaths.toSet()) {
                        imageStorage.delete(path)
                    }
                    }.onSuccess {
                        saving = false
                        onShowMessage?.invoke("日记已保存", false)
                        onSaved()
                    }.onFailure { error ->
                        newlyCopiedPaths.forEach { path -> runCatching { imageStorage.delete(path) } }
                        saving = false
                        val message = error.message ?: "保存失败，请重试"
                        onShowMessage?.invoke(message, true) ?: snackbarHostState.showSnackbar(message)
                    }
                }
            }
        }
    }

    DiaryEditorLayout(
        editing = diaryId != null,
        loading = isLoading,
        saving = saving,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onSave = ::saveDiary,
        onDelete = { deleteConfirmation = true },
        date = dateText.toLocalDateOrNull() ?: LocalDate.now(),
        time = timeText,
        onDate = { showDatePicker = true },
        onTime = { showTimePicker = true },
        selected = selectedMoods,
        onSelect = { selectedMoods = it },
        content = content,
        onContent = { content = it.take(DiaryContentCharacterLimit) },
        photos = photos,
        imageStorage = imageStorage,
        onAdd = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onPreview = { previewIndex = it },
        onRemove = { photoRemovalTarget = it },
    )
    if (showDatePicker) {
        val selectedDate = dateText.toLocalDateOrNull() ?: LocalDate.now()
        val allowedMonth = loadedDiary?.diary?.diaryDate?.let(YearMonth::from)
            ?: initialDate?.let(YearMonth::from)
            ?: initialYearMonth
            ?: YearMonth.now()
        AppDatePickerDialog(
            selectedDate = selectedDate,
            lockedMonth = allowedMonth,
            latestDate = LocalDate.now(),
            helperText = "${allowedMonth.year}年${allowedMonth.monthValue}月 · 仅过去的日期",
            onDismiss = { showDatePicker = false },
            onDateSelected = { selectedDate ->
                dateText = selectedDate.format(dateFormatter)
                showDatePicker = false
            },
        )
    }
    if (showTimePicker) {
        AppTimePickerDialog(
            selectedTime = timeText.toLocalTimeOrNull() ?: LocalTime.now(),
            onDismiss = { showTimePicker = false },
            onTimeSelected = { selectedTime ->
                timeText = selectedTime.format(timeFormatter)
                showTimePicker = false
            },
        )
    }
    if (deleteConfirmation) {
        DeleteConfirmationDialog(
            title = "删除这篇日记？",
            message = "删除后将无法恢复，请确认是否继续。",
            onDismiss = { deleteConfirmation = false },
            onConfirm = {
                scope.launch {
                    val paths = repository.deleteDiary(requireNotNull(diaryId))
                    for (path in paths) {
                        imageStorage.delete(path)
                    }
                    onSaved()
                }
            },
        )
    }
    photoRemovalTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { photoRemovalTarget = null },
            title = { Text("移除这张照片？") },
            text = { Text("确认后照片会从当前日记中移除，保存日记后生效。") },
            confirmButton = {
                TextButton(onClick = {
                    photos = photos - target
                    photoRemovalTarget = null
                }) { Text("移除") }
            },
            dismissButton = { TextButton(onClick = { photoRemovalTarget = null }) { Text("取消") } },
        )
    }
    previewIndex?.let { index ->
        ImagePreviewDialog(
            photos = photos,
            initialIndex = index,
            imageStorage = imageStorage,
            onDismiss = { previewIndex = null },
        )
    }
}

@Composable
private fun DiaryRow(diary: DiaryWithImages, onClick: () -> Unit) {
    val entry = diary.diary
    val wordCount = remember(entry.content) { entry.content.count { !it.isWhitespace() } }
    val firstImage = remember(diary.images) { diary.images.minByOrNull { it.sortOrder } }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().dropShadow(
            shape = DiaryMonthShape,
            shadow = Shadow(radius = 18.dp, color = DiaryMonthShadow, offset = DpOffset(0.dp, 7.dp)),
        ),
        shape = DiaryMonthShape,
        colors = CardDefaults.cardColors(containerColor = DiaryMonthSurface),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().heightIn(min = 138.dp).padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val thumbnailSize = (maxWidth * 0.32f).coerceIn(80.dp, 108.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (maxWidth < 280.dp) 10.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${entry.diaryDate.monthValue}月${entry.diaryDate.dayOfMonth}日",
                        fontSize = 26.sp,
                        lineHeight = 34.sp,
                        letterSpacing = 0.sp,
                        fontWeight = FontWeight.Bold,
                        color = DiaryMonthTitle,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 26.sp, stepSize = 0.5.sp),
                    )
                    Text(
                        text = "${entry.diaryDate.chineseWeekday()} · $wordCount 字 · ${diaryMoodLabels(diary.selectedMoodIds)}",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        letterSpacing = 0.sp,
                        color = DiaryMonthMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HorizontalDivider(thickness = 1.dp, color = DiaryMonthDivider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = entry.diaryTime.format(timeFormatter),
                            modifier = Modifier.width(46.dp),
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.Medium,
                            color = DiaryMonthTitle,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
                        )
                        Text(
                            text = entry.content.ifBlank { "这是一篇照片日记" },
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            letterSpacing = 0.sp,
                            color = DiaryMonthMuted,
                        )
                    }
                }
                if (firstImage != null) {
                    DiaryMonthThumbnail(
                        file = File(LocalContext.current.filesDir, firstImage.localPath),
                        size = thumbnailSize,
                        previewTint = listOf(Color(0xFFF2E2D3), Color(0xFFE0E9F0), Color(0xFFF1DFEB))[entry.diaryDate.dayOfMonth % 3],
                    )
                }
            }
        }
    }
}

@Composable
internal fun DiaryMonthThumbnail(file: File, size: Dp, previewTint: Color) {
    val modifier = Modifier.size(size).clip(RoundedCornerShape(18.dp))
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier.background(Brush.linearGradient(listOf(previewTint, DiaryMonthTile))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_image_placeholder),
                contentDescription = "日记照片",
                tint = DiaryMonthMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(34.dp),
            )
        }
    } else {
        DiaryFileThumbnail(
            file = file,
            contentDescription = "日记照片",
            size = size,
            modifier = modifier.background(DiaryMonthTile),
        )
    }
}

@Composable
private fun DiaryFileThumbnail(
    file: File,
    contentDescription: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val request = remember(file.path, sizePx) {
        ImageRequest.Builder(context)
            .data(file)
            .size(sizePx, sizePx)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun DiaryMonthSummaryCard(
    summary: DiaryPeriodSummary,
    moods: List<DiaryMoodAggregate>,
) {
    val totalMoodCount = moods.sumOf { it.count }
    val primaryMood = moods.maxByOrNull { it.count }
    Card(
        modifier = Modifier.fillMaxWidth().dropShadow(
            shape = DiaryMonthShape,
            shadow = Shadow(radius = 18.dp, color = DiaryMonthShadow, offset = DpOffset(0.dp, 7.dp)),
        ),
        shape = DiaryMonthShape,
        colors = CardDefaults.cardColors(containerColor = DiaryMonthSurface),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "本月小结",
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                color = DiaryMonthTitle,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DiaryMonthMetric("记录天数", "${summary.recordDays} 天", R.drawable.ic_calendar, DiaryMonthBlue, Modifier.weight(1f))
                DiaryMonthMetric("日记篇数", "${summary.diaryCount} 篇", R.drawable.ic_home_diary, Color(0xFF687BFF), Modifier.weight(1f))
                DiaryMonthMetric("总字数", "${summary.totalCharacterCount} 字", R.drawable.ic_home_edit, Color(0xFF35B4A3), Modifier.weight(1f))
            }
            HorizontalDivider(color = DiaryMonthDivider)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DiaryMonthMoodBadge(mood = primaryMood?.mood)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.width(56.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "主要心情",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = DiaryMonthMuted,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                    )
                    Text(
                        primaryMood?.let { diaryMoodLabel(it.mood) } ?: "未记录",
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DiaryMonthTitle,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 18.sp, stepSize = 0.5.sp),
                    )
                }
                if (totalMoodCount > 0) {
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.width(1.dp).height(24.dp).background(DiaryMonthDivider))
                    Spacer(Modifier.width(12.dp))
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        moods.sortedByDescending { it.count }.forEach { mood ->
                            Text(
                                text = "${diaryMoodLabel(mood.mood)} ${mood.count * 100 / totalMoodCount}%",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                letterSpacing = 0.sp,
                                color = DiaryMonthMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryMonthMetric(
    label: String,
    value: String,
    iconRes: Int,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp), color = DiaryMonthTile) {
        Column(
            modifier = Modifier.background(Brush.linearGradient(listOf(DiaryMonthTile, Color(0xFFF5FAFF))))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier.size(22.dp).clip(CircleShape).background(iconTint.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp,
                color = DiaryMonthMuted,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
            )
            Text(
                text = value,
                fontSize = 19.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.SemiBold,
                color = DiaryMonthTitle,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 19.sp, stepSize = 0.5.sp),
            )
        }
    }
}

@Composable
private fun DiaryMonthMoodBadge(mood: Int?) {
    val positive = mood == DiaryMoodIds.PLEASANT || mood == DiaryMoodIds.ROMANTIC
    val neutral = mood == null || mood == DiaryMoodIds.CALM || mood == DiaryMoodIds.BORED
    val background = when {
        positive -> Color(0xFFE1F5EF)
        neutral -> Color(0xFFEAF2FD)
        else -> Color(0xFFFFE7E6)
    }
    val ink = when {
        positive -> Color(0xFF399C88)
        neutral -> DiaryMonthMuted
        else -> Color(0xFFB25C59)
    }
    Canvas(modifier = Modifier.size(34.dp).clip(CircleShape).background(background)) {
        val stroke = size.width * 0.045f
        drawLine(ink, Offset(size.width * 0.29f, size.height * 0.43f), Offset(size.width * 0.38f, size.height * 0.36f), stroke, StrokeCap.Round)
        drawLine(ink, Offset(size.width * 0.62f, size.height * 0.36f), Offset(size.width * 0.71f, size.height * 0.43f), stroke, StrokeCap.Round)
        val mouth = Path().apply {
            moveTo(size.width * 0.37f, size.height * 0.65f)
            quadraticTo(
                size.width * 0.5f,
                size.height * when { positive -> 0.8f; neutral -> 0.65f; else -> 0.5f },
                size.width * 0.63f,
                size.height * 0.65f,
            )
        }
        drawPath(mouth, ink, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

@Composable
private fun DiaryDaySection(
    date: LocalDate,
    diaries: List<DiaryWithImages>,
    onOpenDiary: (String) -> Unit,
    onCreateDiary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.animateContentSize(tween(220)),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${date.monthValue}月${date.dayOfMonth}日",
                fontSize = 20.sp,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.SemiBold,
                color = DiaryMonthTitle,
            )
            Spacer(Modifier.width(8.dp))
            Text(date.chineseWeekday(), fontSize = 12.sp, color = DiaryMonthMuted)
            Spacer(Modifier.weight(1f))
            if (diaries.isEmpty()) Text("未记录", style = MaterialTheme.typography.labelMedium, color = Color(0xFFA4B1BA))
        }
        if (diaries.isEmpty()) {
            Surface(
                onClick = onCreateDiary,
                modifier = Modifier.fillMaxWidth().height(82.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFF9FBFC),
                border = BorderStroke(1.dp, Color(0xFFE2EAF0)),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("这一天还没有日记", modifier = Modifier.weight(1f), color = DiaryMuted)
                    Text("添加 ›", color = DiaryBlue, fontWeight = FontWeight.Medium)
                }
            }
        } else {
            diaries.forEach { diary ->
                key(diary.diary.id) {
                    DiaryRow(diary = diary, onClick = { onOpenDiary(diary.diary.id) })
                }
            }
        }
    }
}

@Composable
private fun EmptyDiaryMonth(modifier: Modifier = Modifier, message: String = "这个月还没有日记。") {
    Box(modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
        Text(message, modifier = Modifier.padding(32.dp), color = DiaryMuted)
    }
}

@Composable
private fun DiaryMonthTopBar(yearMonth: YearMonth, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(DiaryMonthBackground)
            .statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            onClick = onBack,
            modifier = Modifier.size(44.dp).dropShadow(
                shape = CircleShape,
                shadow = Shadow(radius = 12.dp, color = DiaryMonthShadow, offset = DpOffset(0.dp, 5.dp)),
            ),
            shape = CircleShape,
            color = Color.White,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_home_chevron_right),
                    contentDescription = "返回",
                    tint = DiaryMonthTitle,
                    modifier = Modifier.size(width = 18.dp, height = 26.dp)
                        .graphicsLayer { rotationZ = 180f },
                )
            }
        }
        Text(
            text = "${yearMonth.year}年${yearMonth.monthValue}月日记",
            modifier = Modifier.weight(1f),
            fontSize = 26.sp,
            lineHeight = 34.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Bold,
            color = DiaryMonthTitle,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 17.sp, maxFontSize = 26.sp, stepSize = 0.5.sp),
        )
    }
}

@Composable
private fun DiaryMonthFloatingAction(onClick: () -> Unit) {
    val button: @Composable () -> Unit = {
        FloatingActionButton(
            onClick = onClick,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            containerColor = DiaryMonthBlue,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_home_add), contentDescription = "写日记", modifier = Modifier.size(28.dp))
        }
    }
    if (LocalInspectionMode.current) {
        button()
    } else {
        AppAnimatedFloatingAction(content = button)
    }
}

internal sealed interface PhotoReference {
    fun model(storage: DiaryImageStorage): Any

    data class Existing(val localPath: String) : PhotoReference {
            override fun model(storage: DiaryImageStorage): Any = storage.fileFor(localPath)
    }

    data class New(
        val uri: Uri,
        val selectionId: String = UUID.randomUUID().toString(),
    ) : PhotoReference {
            override fun model(storage: DiaryImageStorage): Any = uri
    }
}

private val photoReferenceListSaver = listSaver<List<PhotoReference>, String>(
    save = { photos ->
        photos.map { photo ->
            when (photo) {
                is PhotoReference.Existing -> "existing:${Uri.encode(photo.localPath)}"
                is PhotoReference.New -> "new:${photo.selectionId}:${Uri.encode(photo.uri.toString())}"
            }
        }
    },
    restore = { values ->
        values.mapNotNull { value ->
            when {
                value.startsWith("existing:") -> PhotoReference.Existing(
                    Uri.decode(value.removePrefix("existing:")),
                )
                value.startsWith("new:") -> {
                    val payload = value.removePrefix("new:")
                    val separator = payload.indexOf(':')
                    if (separator <= 0) null else PhotoReference.New(
                        uri = Uri.decode(payload.substring(separator + 1)).toUri(),
                        selectionId = payload.substring(0, separator),
                    )
                }
                else -> null
            }
        }
    },
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImagePreviewDialog(
    photos: List<PhotoReference>,
    initialIndex: Int,
    imageStorage: DiaryImageStorage,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(photos.indices),
        pageCount = { photos.size },
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 0,
            ) { page ->
                PreviewImage(model = photos[page].model(imageStorage))
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
            ) {
                Text("关闭", color = Color.White)
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${pagerState.currentPage + 1} / ${photos.size}", color = Color.White)
                    if (photos.size > 1) Text("左右滑动切换", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                }
            }
        }
    }
}

@Composable
private fun PreviewImage(model: Any) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            contentDescription = "照片原图",
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 56.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

private fun String.toLocalDateOrNull(): LocalDate? = try {
    LocalDate.parse(this, dateFormatter)
} catch (_: DateTimeParseException) {
    null
}

internal fun defaultNewDiaryDate(
    targetMonth: YearMonth?,
    today: LocalDate = LocalDate.now(),
): LocalDate = when {
    targetMonth == null -> today
    targetMonth == YearMonth.from(today) -> today
    else -> targetMonth.atDay(1)
}

internal fun diaryMonthsForYear(
    year: Int,
    today: LocalDate = LocalDate.now(),
): List<Int> = when {
    year == today.year -> (today.monthValue downTo 1).toList()
    year < today.year -> (1..12).toList()
    else -> emptyList()
}

private fun String.toLocalTimeOrNull(): LocalTime? = try {
    LocalTime.parse(this, timeFormatter)
} catch (_: DateTimeParseException) {
    null
}

internal fun LocalDate.chineseWeekday(): String = when (dayOfWeek.value) {
    1 -> "星期一"
    2 -> "星期二"
    3 -> "星期三"
    4 -> "星期四"
    5 -> "星期五"
    6 -> "星期六"
    else -> "星期日"
}
