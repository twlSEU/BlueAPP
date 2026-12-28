package com.example.blue.feature.sleep

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.blue.R
import com.example.blue.core.util.SleepDateRules
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.repository.SleepRepository
import com.example.blue.feature.common.AppDatePickerDialog
import com.example.blue.feature.common.AppTimePickerDialog
import com.example.blue.feature.common.overviewSurface
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@Composable
fun SleepEditorScreen(
    repository: SleepRepository,
    estimator: SleepTimeEstimator,
    initialDate: LocalDate,
    onOpenUsageAccessSettings: () -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val factory = remember(repository, estimator, initialDate) {
        SleepEditorViewModel.factory(repository, estimator, initialDate)
    }
    val editorViewModel: SleepEditorViewModel = viewModel(
        key = "sleep-editor-$initialDate",
        factory = factory,
    )
    val state by editorViewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(editorViewModel) {
        editorViewModel.events.collect { event ->
            when (event) {
                is SleepEditorEvent.Message -> onShowMessage(event.text, event.isError)
                SleepEditorEvent.Saved -> onSaved()
            }
        }
    }

    SleepEditorContent(
        state = state,
        onBack = onBack,
        onSelectDate = { showDatePicker = true },
        onSelectSleepTime = { showTimePicker = true },
        onRetryEstimate = editorViewModel::attemptEstimate,
        onConfirmEstimate = editorViewModel::confirmEstimate,
        onOpenUsageAccessSettings = onOpenUsageAccessSettings,
        onNoteChange = editorViewModel::updateNote,
        onSave = editorViewModel::save,
        modifier = modifier,
    )

    if (showDatePicker) {
        val allowedMonth = YearMonth.from(state.recordDate)
        AppDatePickerDialog(
            selectedDate = state.recordDate,
            lockedMonth = allowedMonth,
            latestDate = LocalDate.now(),
            helperText = "${allowedMonth.year}年${allowedMonth.monthValue}月 · 仅过去的日期",
            onDismiss = { showDatePicker = false },
            onDateSelected = { selectedDate ->
                editorViewModel.selectDate(selectedDate)
                showDatePicker = false
            },
        )
    }
    if (showTimePicker) {
        AppTimePickerDialog(
            selectedTime = state.sleepTimeText.toLocalTimeOrNull() ?: LocalTime.now(),
            onDismiss = { showTimePicker = false },
            onTimeSelected = { selectedTime ->
                editorViewModel.selectSleepTime(selectedTime)
                showTimePicker = false
            },
        )
    }
}

@Composable
private fun SleepEditorContent(
    state: SleepEditorUiState,
    onBack: () -> Unit,
    onSelectDate: () -> Unit,
    onSelectSleepTime: () -> Unit,
    onRetryEstimate: () -> Unit,
    onConfirmEstimate: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = !state.isLoading && !state.isSaving
    Box(modifier.fillMaxSize().background(SleepBackground).systemBarsPadding().imePadding(),
        contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SleepBackButton(onBack) }
                Text(if (state.existingRecord == null) "记录睡眠" else "编辑睡眠",
                    Modifier.fillMaxWidth(.4f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 20.sp), fontWeight = FontWeight.Bold, color = SleepInk)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Button(onSave, enabled = enabled,
                        colors = ButtonDefaults.buttonColors(containerColor = SleepBlue, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp)) {
                        if (!state.isSaving) {
                            Icon(painterResource(R.drawable.ic_save), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(if (state.isSaving) "保存中…" else "保存", fontWeight = FontWeight.SemiBold,
                            maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 15.sp))
                    }
                }
            }
            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = SleepBlue) }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        val date = state.recordDate
                        Column(Modifier.fillMaxWidth().clickable(enabled = enabled, onClickLabel = "选择记录日期",
                            onClick = onSelectDate).padding(start = 3.dp, bottom = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${date.year}年${date.monthValue}月${date.dayOfMonth}日", color = SleepInk,
                                    fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 31.sp)
                                Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(21.dp), SleepInk)
                            }
                            Text("星期" + "一二三四五六日"[date.dayOfWeek.value - 1], color = SleepMuted, fontSize = 14.sp)
                        }
                    }
                    item {
                        val nextDay = state.sleepTimeText.toLocalTimeOrNull()?.isBefore(SleepDateRules.dayBoundary) == true
                        Column(Modifier.fillMaxWidth().overviewSurface()
                            .clickable(enabled = enabled, onClickLabel = "选择入睡时间", onClick = onSelectSleepTime)
                            .padding(horizontal = 20.dp, vertical = 16.dp)) {
                            Text("入睡时间", Modifier.heightIn(min = 26.dp), fontSize = 14.sp, lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium, color = Color(0xFF555F70))
                            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(state.sleepTimeText.ifBlank { "--:--" }, Modifier.weight(1f, fill = false),
                                    autoSize = TextAutoSize.StepBased(20.sp, 43.sp, .5.sp), maxLines = 1,
                                    lineHeight = 51.sp, letterSpacing = (-.9).sp, fontWeight = FontWeight.Bold,
                                    color = Color(0xFF080D16))
                                Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(22.dp), SleepMuted)
                            }
                            val hint = when {
                                state.sleepTimeText.isBlank() -> "轻点选择时间"
                                nextDay -> "次日凌晨 · ${state.source.label(state.isEstimated)}"
                                else -> state.source.label(state.isEstimated)
                            }
                            Text(hint, color = Color(0xFF355D92), fontSize = 13.sp, lineHeight = 19.sp)
                        }
                    }
                    val estimated = state.source == SleepSource.SYSTEM_ESTIMATE && state.isEstimated
                    if (estimated || state.sleepTimeText.isBlank() || state.usageAccessRequired) {
                        item {
                            SleepCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_browse_spark), null, Modifier.size(20.dp), SleepBlue)
                                    Spacer(Modifier.width(7.dp))
                                    SleepTitle("系统推测")
                                }
                                Text(state.estimateMessage ?: "根据夜间满 2 小时的最长休息时段推测入睡时间。",
                                    color = SleepMuted, fontSize = 14.sp, lineHeight = 21.sp)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (estimated) {
                                        Button(onConfirmEstimate, enabled = enabled, colors = ButtonDefaults.buttonColors(
                                            containerColor = SleepBlue, contentColor = Color.White)) { Text("确认时间") }
                                    }
                                    if (state.sleepTimeText.isBlank() || state.usageAccessRequired) {
                                        FilledTonalButton(onRetryEstimate, enabled = enabled, colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = SleepTint, contentColor = SleepBlue)) { Text("尝试系统推测") }
                                    }
                                    if (state.usageAccessRequired) {
                                        TextButton(onOpenUsageAccessSettings) { Text("打开使用情况访问", color = SleepBlue) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SleepCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SleepTitle("备注", Modifier.weight(1f))
                                Text("${state.note.length} / ${SleepEditorViewModel.MAX_NOTE_LENGTH}",
                                    fontSize = 12.sp, color = SleepMuted)
                            }
                            HorizontalDivider(color = SleepRule)
                            BasicTextField(
                                value = state.note, onValueChange = onNoteChange, enabled = enabled,
                                modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 10,
                                textStyle = TextStyle(color = SleepInk, fontSize = 16.sp, lineHeight = 25.sp),
                                cursorBrush = SolidColor(SleepBlue),
                                decorationBox = { field ->
                                    Box {
                                        if (state.note.isEmpty()) Text("记下睡前的感受…", color = SleepMuted,
                                            fontSize = 16.sp, lineHeight = 25.sp)
                                        field()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "记录睡眠 · 系统推测",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun SleepEditorScreenPreview() {
    BlueTheme(dynamicColor = false) {
        SleepEditorContent(
            state = SleepEditorUiState(
                recordDate = LocalDate.of(2026, 7, 16),
                sleepTimeText = "23:42",
                note = "睡前阅读，入睡状态平稳",
                source = SleepSource.SYSTEM_ESTIMATE,
                isEstimated = true,
                isLoading = false,
                estimateMessage = "根据夜间最长的休息时段推测。仅亮屏未解锁，或使用手机不超过 10 分钟，都不会打断这段休息。",
            ),
            onBack = {},
            onSelectDate = {},
            onSelectSleepTime = {},
            onRetryEstimate = {},
            onConfirmEstimate = {},
            onOpenUsageAccessSettings = {},
            onNoteChange = {},
            onSave = {},
        )
    }
}

private fun String.toLocalTimeOrNull(): LocalTime? = runCatching {
    LocalTime.parse(this)
}.getOrNull()
