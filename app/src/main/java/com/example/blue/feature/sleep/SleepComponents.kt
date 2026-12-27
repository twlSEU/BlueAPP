package com.example.blue.feature.sleep

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.repository.SleepRepository
import com.example.blue.feature.common.DeleteConfirmationDialog
import com.example.blue.feature.common.RecordTabs
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val SleepInk = Color(0xFF102544)
internal val SleepMuted = Color(0xFF687E9E)
internal val SleepBlue = Color(0xFF247BF1)
internal val SleepTint = Color(0xFFDEECFF)
internal val SleepRule = Color(0xFFE1EAF7)
internal val SleepSurface = Color(0xF8FFFFFF)
internal val SleepShape = RoundedCornerShape(19.dp)
internal val SleepBackground = Brush.verticalGradient(
    0f to Color(0xFFE6F1FF), .34f to Color(0xFFF2F6FE), 1f to Color(0xFFF8FAFF),
)
internal val SleepHeatColors = listOf(
    Color(0xFFE2F3FF), Color(0xFFC7E4FF), Color(0xFF9FCBFF),
    Color(0xFF7CB0F1), Color(0xFF4267BA), Color(0xFF394F9B),
)
internal val sleepTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
internal fun LocalTime?.displayTime() = this?.format(sleepTimeFormatter) ?: "—"
internal fun SleepRecordEntity.bedtime() = sleepDateTime.toLocalTime()
internal fun SleepSource.label(isEstimated: Boolean) = when (this) {
    SleepSource.MANUAL -> "手动记录"
    SleepSource.SYSTEM_ESTIMATE -> if (isEstimated) "系统推测" else "自动确认"
    SleepSource.MANUAL_CONFIRMED -> "手动确认"
}

@Composable
internal fun SleepPager(initialPage: Int = 0, content: @Composable (Int) -> Unit) {
    val pager = rememberPagerState(initialPage) { 2 }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().background(SleepBackground).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(pager, Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth()) { page ->
            content(page)
        }
        RecordTabs(pager.currentPage, SleepBlue, SleepMuted, SleepTint, showBrowse = false) { index ->
            scope.launch { pager.animateScrollToPage(index) }
        }
    }
}

@Composable
internal fun SleepPage(
    standalone: Boolean,
    onBack: () -> Unit,
    title: String,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val background = if (standalone) Modifier.background(SleepBackground).systemBarsPadding() else Modifier
    Box(Modifier.fillMaxSize().then(background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                if (standalone) SleepBackButton(onBack)
                Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = SleepInk, lineHeight = 43.sp,
                    maxLines = 1, autoSize = TextAutoSize.StepBased(16.sp, 32.sp, .5.sp))
                actions()
            }
            content()
        }
    }
}

@Composable
internal fun SleepBackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack, modifier = Modifier.size(40.dp).background(Color.White, CircleShape)) {
        Icon(painterResource(R.drawable.ic_home_chevron_right), "返回", Modifier.size(22.dp).rotate(180f), SleepInk)
    }
}

@Composable
internal fun SleepPill(label: String, onClick: () -> Unit) {
    Row(
        Modifier.widthIn(max = 176.dp).clip(CircleShape).background(SleepSurface).border(1.dp, Color.White, CircleShape)
            .clickable(onClick = onClick).heightIn(min = 40.dp).padding(start = 15.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, Modifier.weight(1f, fill = false), color = SleepInk, fontWeight = FontWeight.SemiBold,
            autoSize = TextAutoSize.StepBased(10.sp, 16.sp), maxLines = 1)
        Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(18.dp), SleepMuted)
    }
}

@Composable
internal fun SleepYearPicker(year: Int, onYearChange: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val current = LocalDate.now().year
    Box {
        SleepPill("${year}年") { expanded = true }
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 330.dp),
            containerColor = Color.White, shape = SleepShape) {
            for (option in current downTo minOf(year, 1970)) {
                DropdownMenuItem(
                    text = { Text("${option}年", color = if (option == year) SleepBlue else SleepInk) },
                    onClick = { expanded = false; onYearChange(option) },
                )
            }
        }
    }
}

@Composable
internal fun SleepTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, lineHeight = 25.sp, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SleepInk)
}

@Composable
internal fun SleepCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(SleepSurface, SleepShape)
        .border(1.dp, Color.White, SleepShape).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

// The illustration scales with the card, leaving the left side clear for large time values.
internal fun Modifier.nightSky() = clip(RoundedCornerShape(22.dp)).drawWithCache {
    val w = size.width
    val h = size.height
    val wash = Brush.linearGradient(listOf(Color(0xFFFBFDFF), Color(0xFFD7EBFF), Color(0xFFB3D0FD)))
    val radius = minOf(w * .091f, h * .20f)
    val center = Offset(w * .818f, h * .343f)
    val moon = Path.combine(
        PathOperation.Difference,
        Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, radius)) },
        Path().apply { addOval(androidx.compose.ui.geometry.Rect(center + Offset(.48f, -.42f) * radius, radius * .89f)) },
    )
    val glow = Brush.radialGradient(listOf(Color.White.copy(.7f), Color.White.copy(0f)), center, radius * 1.9f)
    val lunar = Brush.linearGradient(listOf(Color.White, Color(0xFF76ACFF)), center - Offset(radius, radius), center + Offset(radius, radius))
    val waves = List(3) { i ->
        val start = w * (.42f + .09f * i)
        val end = h * (.43f + i * .18f)
        Path().apply {
            moveTo(start, h)
            cubicTo(w * .72f, h * (.84f - .08f * i), w * .80f, end, w, end)
            lineTo(w, h)
            close()
        }
    }
    val waveColors = listOf(Color(0x384086F8), Color(0x544E9EFF), Color(0x707CA8FF))
    onDrawBehind {
        drawRect(wash)
        drawCircle(glow, radius * 1.9f, center)
        drawPath(moon, lunar)
        drawPath(moon, Color.White.copy(.9f), style = Stroke(1.dp.toPx()))
        fun star(x: Float, y: Float, r: Float) {
            val c = Offset(x * w, y * h)
            val a = r * radius
            val path = Path().apply {
                moveTo(c.x, c.y - a)
                quadraticTo(c.x, c.y, c.x + a * .8f, c.y)
                quadraticTo(c.x, c.y, c.x, c.y + a)
                quadraticTo(c.x, c.y, c.x - a * .8f, c.y)
                quadraticTo(c.x, c.y, c.x, c.y - a)
            }
            drawPath(path, Color.White)
        }
        star(.683f, .28f, .17f)
        star(.893f, .14f, .21f)
        star(.935f, .32f, .105f)
        star(.72f, .53f, .13f)
        waves.forEachIndexed { i, wave ->
            drawPath(wave, waveColors[i])
            drawPath(wave, Color.White.copy(.75f), style = Stroke(.85.dp.toPx()))
        }
    }
}.border(1.dp, Color.White.copy(.86f), RoundedCornerShape(22.dp))

@Composable
internal fun SleepOverview(label: String, stats: SleepStatistics) {
    Column(Modifier.fillMaxWidth().nightSky().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(label, fontSize = 14.sp, color = Color(0xFF526987), fontWeight = FontWeight.Medium)
        Text(stats.averageBedtime.displayTime(), Modifier.fillMaxWidth(.62f).padding(top = 2.dp, bottom = 11.dp),
            color = SleepInk, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp,
            autoSize = TextAutoSize.StepBased(20.sp, 39.sp, .5.sp), lineHeight = 46.sp, maxLines = 1)
        Row(Modifier.fillMaxWidth(.76f), verticalAlignment = Alignment.CenterVertically) {
            SleepMetric("记录天数", "${stats.recordedDays} 天", Modifier.weight(1f))
            VerticalDivider(Modifier.height(31.dp), color = Color(0xFFB7D2F3))
            SleepMetric("熬夜天数", "${stats.lateNightDays} 天", Modifier.weight(1f).padding(start = 18.dp))
        }
    }
}

@Composable
internal fun SleepMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = Color(0xFF5C7290), fontSize = 12.sp, lineHeight = 17.sp)
        Text(value, Modifier.fillMaxWidth(), color = SleepInk, fontWeight = FontWeight.SemiBold,
            maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 17.sp), lineHeight = 22.sp)
    }
}

internal fun Modifier.sleepDayActions(
    date: LocalDate,
    record: SleepRecordEntity?,
    onOpen: (LocalDate) -> Unit,
    onDelete: (SleepRecordEntity) -> Unit,
): Modifier = combinedClickable(
    onClickLabel = if (record == null) "补记睡眠" else "编辑睡眠",
    onClick = { onOpen(date) },
    onLongClickLabel = if (record != null) "删除睡眠记录" else null,
    onLongClick = record?.let { { onDelete(it) } },
)

@Composable
internal fun SleepDeleteDialog(record: SleepRecordEntity, repository: SleepRepository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val date = record.recordDate
    DeleteConfirmationDialog(
        title = "删除这条睡眠记录？",
        message = "${date.year}年${date.monthValue}月${date.dayOfMonth}日 · ${record.bedtime().displayTime()} 入睡\n" +
            if (error) "删除失败，请重试。" else "删除后将无法恢复。",
        confirmLabel = if (deleting) "删除中…" else "删除",
        onDismiss = { if (!deleting) onDismiss() },
        onConfirm = {
            if (!deleting) {
                deleting = true
                scope.launch {
                    try {
                        repository.deleteRecord(record.id)
                        onDismiss()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        deleting = false
                        error = true
                    }
                }
            }
        },
    )
}
