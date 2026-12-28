package com.example.blue.feature.diary

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.R

@Composable
internal fun DiaryAnalysisSettings(analysis: DiaryPhotoAnalysis, back: () -> Unit) {
    val options by analysis.options.collectAsStateWithLifecycle()
    val stats by analysis.stats.collectAsStateWithLifecycle(com.example.blue.data.local.dao.DiaryPhotoStats())
    val active by analysis.analyzing.collectAsStateWithLifecycle()
    val failure by analysis.failure.collectAsStateWithLifecycle()
    val blocked = options.enabled && stats.pending > 0 && failure != null
    val processed = stats.complete + stats.failed
    val total = stats.total.coerceAtLeast(1)
    val progress by animateFloatAsState(processed.toFloat() / total, tween(220), label = "照片分析进度")
    var confirm by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFE6F0FF), DiaryWash, Color(0xFFF8F8FF))))
        .systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = back, modifier = Modifier.align(Alignment.CenterStart).background(Color.White, RoundedCornerShape(24.dp))) {
                Icon(painterResource(R.drawable.ic_arrow_back), "返回", Modifier.size(22.dp), tint = DiaryInk)
            }
            Text("智能照片分析", fontSize = 20.sp, color = DiaryInk, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(20.dp)) {
                Text(when {
                    !options.enabled -> "自动分析已关闭"
                    blocked -> failure.orEmpty()
                    active && stats.pending > 0 -> "正在本地分析"
                    stats.total == 0 -> "还没有日记照片"
                    stats.pending == 0 && stats.failed > 0 -> "部分照片未能识别"
                    stats.pending == 0 -> "已完成分析"
                    stats.history > 0 && options.charging && stats.recent == 0 -> "等待系统安排分析（仅充电时）"
                    else -> "等待系统安排分析"
                }, fontSize = 17.sp, color = DiaryInk, fontWeight = FontWeight.SemiBold)
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$processed / ${stats.total} 张", color = DiaryInk, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("${processed * 100L / total}%", color = DiaryBlue, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                }
                val track = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                if (active && processed == 0 && stats.pending > 0 && options.enabled && !blocked) {
                    LinearProgressIndicator(modifier = track, color = DiaryBlue, trackColor = DiaryTint)
                } else {
                    LinearProgressIndicator(progress = { progress }, modifier = track, color = DiaryBlue,
                        trackColor = DiaryTint, gapSize = 0.dp, drawStopIndicator = {})
                }
                Text("已分析 ${stats.complete} 张   ·   待分析 ${stats.pending} 张" +
                    if (stats.failed > 0) "   ·   失败 ${stats.failed} 张" else "",
                    Modifier.padding(top = 12.dp), color = DiaryMuted, fontSize = 14.sp)
                if (blocked) TextButton(onClick = { analysis.configure(options) }) {
                    Text("继续分析剩余照片", color = DiaryBlue)
                }
                if (stats.failed > 0) TextButton(onClick = { analysis.configure(options.copy(enabled = true), retry = true) }) {
                    Text("重试 ${stats.failed} 张未识别的照片", color = DiaryBlue)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(horizontal = 18.dp)) {
                AnalysisSwitch("自动分析日记照片", options.enabled) { analysis.configure(options.copy(enabled = it)) }
                HorizontalDivider(color = DiaryRule)
                AnalysisSwitch("历史照片仅充电时分析", options.charging) { analysis.configure(options.copy(charging = it)) }
            }
            Text("只分析保存在日记里的照片，识别过程无需联网。关闭后保留现有标签，仍可搜索。", Modifier.padding(horizontal = 6.dp),
                fontSize = 14.sp, lineHeight = 22.sp, color = DiaryMuted)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White)) {
                listOf("重新分析全部照片", "清除分析结果").forEachIndexed { i, title ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = DiaryRule)
                    Text(title, Modifier.fillMaxWidth().clickable(enabled = stats.total > 0) { confirm = title }.padding(18.dp),
                        color = if (stats.total == 0) DiaryMuted else if (i == 0) DiaryBlue else Color(0xFFDC454A), fontSize = 16.sp)
                }
            }
        }
    }
    confirm?.let { title ->
        val restart = title == "重新分析全部照片"
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text(title) },
            text = { Text(if (restart) "会清除旧标签并开启自动分析。全部日记照片将按历史照片的充电设置重新处理。"
                else "仅清除日记照片的标签并关闭自动分析。原照片和日记内容会保留。") },
            confirmButton = { TextButton(onClick = {
                analysis.configure(options.copy(enabled = restart), resetAll = true)
                confirm = null
            }) { Text(if (restart) "重新分析" else "清除") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } })
    }
}

@Composable
private fun AnalysisSwitch(title: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = change).heightIn(min = 62.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = DiaryInk, fontSize = 16.sp)
        Switch(checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = DiaryBlue))
    }
}
