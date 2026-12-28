package com.example.blue.feature.diary

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.R
import com.example.blue.feature.common.RefinedDropdown
import com.example.blue.feature.common.RefinedMenuItem
import com.example.blue.data.repository.DiaryRepository
import com.example.blue.feature.common.RecordTabs
import java.time.LocalDate
import kotlinx.coroutines.launch

internal val DiaryInk = Color(0xFF102749)
internal val DiaryMuted = Color(0xFF687E9E)
internal val DiaryBlue = Color(0xFF247FF1)
internal val DiaryRule = Color(0xFFDFE8F6)
internal val DiaryWash = Color(0xFFF5F8FE)
internal val DiaryTint = Color(0xFFE1EFFF)

@Composable
internal fun DiaryPager(
    repository: DiaryRepository,
    onWrite: () -> Unit,
    content: @Composable (Int, Boolean, () -> Unit) -> Unit,
) {
    val count by remember(repository) { repository.observeDiaryCount() }.collectAsStateWithLifecycle(0)
    DiaryPages(count, onWrite = onWrite, content = content)
}

@Composable
internal fun DiaryPages(
    count: Int,
    initialPage: Int = 0,
    onWrite: () -> Unit = {},
    content: @Composable (Int, Boolean, () -> Unit) -> Unit,
) {
    val pager = rememberPagerState(initialPage) { 3 }
    val scope = rememberCoroutineScope()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color(0xFFE6F0FF), 0.25f to DiaryWash, 1f to Color(0xFFFAFBFF),
        )).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("日记", fontSize = 32.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, color = DiaryInk)
            Text("共 $count 篇", Modifier.weight(1f).padding(start = 14.dp, top = 5.dp),
                fontSize = 14.sp, color = DiaryMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = {
                searchOpen = true
                scope.launch { pager.scrollToPage(1) }
            }) {
                Box(Modifier.size(38.dp).background(Color.White.copy(alpha = .78f), CircleShape)
                    .border(1.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_search), "搜索日记", Modifier.size(21.dp), DiaryMuted)
                }
            }
            IconButton(onClick = onWrite) {
                Box(Modifier.size(39.dp).background(Brush.linearGradient(listOf(Color(0xFF65B3FA), Color(0xFF3389EB))),
                    CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_diary_compose), "写日记", Modifier.size(22.dp), Color.White)
                }
            }
        }
        HorizontalPager(state = pager, modifier = Modifier.widthIn(max = 600.dp).weight(1f).fillMaxWidth()) { page ->
            content(page, searchOpen && pager.currentPage == 1) { searchOpen = false }
        }
        RecordTabs(pager.currentPage, DiaryBlue, DiaryMuted, Color(0xFFD9EAFF)) { index ->
            scope.launch { pager.animateScrollToPage(index) }
        }
    }
}

@Composable
internal fun RowScope.DiaryFadingLine() {
    Spacer(Modifier.weight(1f).padding(horizontal = 12.dp).height(1.dp).background(
        Brush.horizontalGradient(listOf(Color(0xFF79AEF9), Color(0xFFCCDEFB)))))
}

@Composable
internal fun DiaryYearBar(year: Int, caption: String, onYearChange: (Int) -> Unit) {
    val currentYear = LocalDate.now().year
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Row(Modifier.padding(vertical = 3.dp).background(Color.White.copy(.85f), CircleShape)
                .border(1.dp, Color.White, CircleShape).clip(CircleShape).clickable { expanded = true }
                .heightIn(min = 40.dp).padding(start = 15.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("${year}年", color = DiaryInk, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Icon(painterResource(R.drawable.ic_arrow_down), "选择年份", Modifier.size(19.dp), DiaryInk)
            }
            RefinedDropdown(expanded, { expanded = false }, Modifier.heightIn(max = 320.dp)) {
                for (option in currentYear downTo minOf(1970, year)) {
                    RefinedMenuItem("${option}年", option == year) {
                        expanded = false
                        onYearChange(option)
                    }
                }
            }
        }
        DiaryFadingLine()
        Text(caption, color = DiaryMuted, fontSize = 14.sp, maxLines = 1)
    }
}

internal fun Modifier.diaryTimeline(x: androidx.compose.ui.unit.Dp, y: androidx.compose.ui.unit.Dp, hollow: Boolean = false) =
    drawBehind {
        val center = Offset(x.toPx(), y.toPx())
        drawLine(Color(0xFFCCDEFB), Offset(center.x, 0f), Offset(center.x, size.height), 1.dp.toPx())
        drawCircle(if (hollow) DiaryBlue else Color.White, 5.dp.toPx(), center)
        drawCircle(if (hollow) Color.White else Color(0xFF459FFF), 3.8.dp.toPx(), center)
    }
