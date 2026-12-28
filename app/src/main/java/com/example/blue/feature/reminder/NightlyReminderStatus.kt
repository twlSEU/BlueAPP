package com.example.blue.feature.reminder

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.blue.core.util.canScheduleExactly

internal enum class NightlyReminderStatus(val label: String) {
    NOTIFICATIONS_OFF("开启通知"),
    NEEDS_EXACT_ALARM("允许准时提醒"),
    ENABLED("已开启"),
}

@Composable
internal fun rememberNightlyReminderStatus(): NightlyReminderStatus {
    val context = LocalContext.current
    var status by remember(context) { mutableStateOf(NightlyReminderStatus.ENABLED) }
    if (!LocalInspectionMode.current) {
        LifecycleResumeEffect(context) {
            status = when {
                !context.nightlyNotificationsEnabled() -> NightlyReminderStatus.NOTIFICATIONS_OFF
                !context.canScheduleExactly() -> NightlyReminderStatus.NEEDS_EXACT_ALARM
                else -> NightlyReminderStatus.ENABLED
            }
            onPauseOrDispose { }
        }
    }
    return status
}

internal fun Context.openReminderSettings(status: NightlyReminderStatus, channel: String = NIGHTLY_CHANNEL) {
    val requestExact = status == NightlyReminderStatus.NEEDS_EXACT_ALARM
    val app = "package:$packageName".toUri()
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
    val target = when {
        requestExact && Build.VERSION.SDK_INT >= 31 -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app)
        Build.VERSION.SDK_INT >= 26 && NotificationManagerCompat.from(this).areNotificationsEnabled() ->
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, channel)
        Build.VERSION.SDK_INT >= 26 -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        else -> details
    }
    runCatching { startActivity(target) }.onFailure { startActivity(details) }
}
