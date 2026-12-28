package com.example.blue.feature.records

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.blue.core.util.canScheduleExactly
import com.example.blue.data.local.entity.RecordKind
import com.example.blue.feature.common.*
import com.example.blue.feature.reminder.*
import java.time.LocalTime

internal data class RecordOptions(
    val kind: RecordKind = RecordKind.NUMBER,
    val enabled: Boolean = false,
    val minute: Int = 21 * 60 + 30,
    val days: Int = 127,
    val skip: Boolean = true,
    val guide: Boolean = false,
) {
    companion object {
        val saver = listSaver<RecordOptions, Any>(
            save = { listOf(it.kind.name, it.enabled, it.minute, it.days, it.skip, it.guide) },
            restore = { RecordOptions(RecordKind.valueOf(it[0] as String), it[1] as Boolean, it[2] as Int,
                it[3] as Int, it[4] as Boolean, it[5] as Boolean) },
        )
    }
}

internal fun daysLabel(mask: Int) = when (mask) {
    127 -> "每天"
    31 -> "工作日"
    96 -> "周末"
    else -> "周" + "一二三四五六日".filterIndexed { i, _ -> mask and (1 shl i) != 0 }
}

internal fun timeLabel(minute: Int) = LocalTime.of(minute / 60, minute % 60).toString()

@Composable
internal fun RecordChoices(labels: List<String>, selected: Int, choose: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(RefinedBackground).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            Surface(onClick = { choose(index) }, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(13.dp), color = if (active) androidx.compose.ui.graphics.Color.White else RefinedBackground) {
                Box(Modifier.heightIn(min = 42.dp).padding(3.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = if (active) RefinedTeal else RefinedMuted, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, changed: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = changed).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = RefinedInk, fontSize = 15.sp)
        Switch(checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = RefinedTeal))
    }
}

@Composable
internal fun ProjectSettings(original: RecordKind?, options: RecordOptions, change: (RecordOptions) -> Unit) {
    val kinds = when (original) {
        null -> RecordKind.entries.toList()
        RecordKind.NUMBER -> listOf(RecordKind.NUMBER, RecordKind.BOTH)
        else -> listOf(original)
    }
    RefinedCard(title = "记录类型") {
        if (kinds.size > 1) RecordChoices(kinds.map { it.label }, kinds.indexOf(options.kind)) { change(options.copy(kind = kinds[it])) }
        else Text(options.kind.label, color = RefinedTeal)
        if (options.kind != RecordKind.NUMBER) {
            SettingSwitch("拍照时对齐上次照片", options.guide) { change(options.copy(guide = it)) }
            Text("开启后，取景时会半透明显示上次照片。也可以在相机里临时切换。", color = RefinedMuted, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun ReminderSettings(options: RecordOptions, change: (RecordOptions) -> Unit) {
    var pickTime by remember { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf(options.days !in listOf(127, 31, 96)) }
    RefinedCard {
        SettingSwitch("记录提醒", options.enabled) { change(options.copy(enabled = it)) }
        if (options.enabled) {
            Row(Modifier.fillMaxWidth().clickable { pickTime = true }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("提醒时间", Modifier.weight(1f), color = RefinedInk)
                Text(timeLabel(options.minute) + "  ›", fontSize = 18.sp, color = RefinedTeal)
            }
            val masks = listOf(127, 31, 96)
            RecordChoices(listOf("每天", "工作日", "周末", "自定义"), if (custom) 3 else masks.indexOf(options.days)) {
                custom = it == 3
                if (!custom) change(options.copy(days = masks[it]))
            }
            if (custom) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                "一二三四五六日".forEachIndexed { index, name ->
                    val bit = 1 shl index
                    val selected = options.days and bit != 0
                    Box(Modifier.weight(1f).clip(CircleShape).background(if (selected) RefinedTeal.copy(.14f) else RefinedBackground)
                        .toggleable(selected) { change(options.copy(days = options.days xor bit)) }.height(44.dp),
                        contentAlignment = Alignment.Center) {
                        Text(name.toString(), color = if (selected) RefinedTeal else RefinedMuted)
                    }
                }
            }
            SettingSwitch("当天已记录则不提醒", options.skip) { change(options.copy(skip = it)) }
            val context = LocalContext.current
            var status by remember { mutableStateOf(NightlyReminderStatus.ENABLED) }
            LifecycleResumeEffect(context) {
                status = when {
                    !context.recordNotificationsEnabled() -> NightlyReminderStatus.NOTIFICATIONS_OFF
                    !context.canScheduleExactly() -> NightlyReminderStatus.NEEDS_EXACT_ALARM
                    else -> NightlyReminderStatus.ENABLED
                }
                onPauseOrDispose {}
            }
            if (status != NightlyReminderStatus.ENABLED) {
                TextButton(onClick = { context.openReminderSettings(status, RECORD_CHANNEL) }) {
                    Text(if (status == NightlyReminderStatus.NOTIFICATIONS_OFF) "通知未开启，去设置" else "提醒可能延迟，允许准时提醒")
                }
            }
        }
    }
    if (pickTime) AppTimePickerDialog(selectedTime = LocalTime.of(options.minute / 60, options.minute % 60),
        onDismiss = { pickTime = false }, onTimeSelected = {
            change(options.copy(minute = it.hour * 60 + it.minute))
            pickTime = false
        })
}
