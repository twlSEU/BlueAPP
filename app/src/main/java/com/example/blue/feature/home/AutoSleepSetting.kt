package com.example.blue.feature.home

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.blue.core.util.canScheduleExactly
import com.example.blue.feature.reminder.NightlyReminderStatus
import com.example.blue.feature.reminder.openReminderSettings
import com.example.blue.feature.sleep.autoSleep

internal data class AutoSleepStatus(
    val enabled: Boolean = false,
    val supported: Boolean = true,
    val hasAccess: Boolean = true,
    val exact: Boolean = true,
) {
    val detail get() = when {
        !supported -> "需要 Android 9 或更高版本"
        enabled && !hasAccess -> "已暂停，请允许使用情况访问"
        enabled && !exact -> "每天 12:00 确认昨晚入睡时间，可能延迟"
        else -> "每天 12:00 确认昨晚入睡时间"
    }
    val action get() = when {
        !enabled -> null
        !hasAccess -> "允许使用情况访问"
        !exact -> "允许准时记录"
        else -> null
    }
}

private fun Context.sleepStatus() = AutoSleepStatus(
    enabled = autoSleep.enabled,
    supported = autoSleep.supported,
    hasAccess = autoSleep.hasAccess,
    exact = canScheduleExactly(),
)

@Composable
internal fun AutoSleepSetting(
    content: @Composable (AutoSleepStatus, onToggle: () -> Unit, onPermission: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val recorder = context.autoSleep
    var status by remember(context) { mutableStateOf(context.sleepStatus()) }
    var showAccessDialog by rememberSaveable { mutableStateOf(false) }
    var waitingForAccess by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(context) {
        if (waitingForAccess) {
            waitingForAccess = false
            if (recorder.hasAccess) recorder.setEnabled(true)
        }
        status = context.sleepStatus()
        onPauseOrDispose { }
    }
    content(
        status,
        {
            if (!recorder.enabled && !recorder.hasAccess) {
                showAccessDialog = true
            } else {
                recorder.setEnabled(!recorder.enabled)
                status = context.sleepStatus()
            }
        },
        {
            if (!recorder.hasAccess) showAccessDialog = true
            else context.openReminderSettings(NightlyReminderStatus.NEEDS_EXACT_ALARM)
        },
    )
    if (showAccessDialog) {
        AlertDialog(
            onDismissRequest = { showAccessDialog = false },
            title = { Text("允许使用情况访问") },
            text = { Text("请在系统设置中允许「刘小宝」访问使用情况。应用会根据夜间亮屏、熄屏和解锁记录推测入睡时间，每天中午自动确认，保留手动记录。") },
            confirmButton = {
                TextButton(onClick = {
                    showAccessDialog = false
                    waitingForAccess = true
                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                    runCatching {
                        context.startActivity(Intent(intent).setData("package:${context.packageName}".toUri()))
                    }.recoverCatching {
                        context.startActivity(intent)
                    }.onFailure {
                        waitingForAccess = false
                        Toast.makeText(context, "请在系统设置中搜索「使用情况访问」", Toast.LENGTH_LONG).show()
                    }
                }) { Text("前往设置") }
            },
            dismissButton = {
                TextButton(onClick = { showAccessDialog = false }) { Text("取消") }
            },
        )
    }
}
