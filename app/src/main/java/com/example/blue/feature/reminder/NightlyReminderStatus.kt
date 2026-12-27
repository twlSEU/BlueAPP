package com.example.blue.feature.reminder

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.blue.R

@Composable
internal fun NightlyReminderStatus(surface: Color, body: Color, muted: Color) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(true) }
    var exact by remember { mutableStateOf(true) }
    if (!LocalInspectionMode.current) {
        LifecycleResumeEffect(context) {
            enabled = context.nightlyNotificationsEnabled()
            exact = context.canScheduleNightlyExactly()
            onPauseOrDispose { }
        }
    }
    Surface(
        onClick = { context.openReminderSettings(requestExact = enabled && !exact) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp), color = surface,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            val below = maxWidth < 68.dp + 230.dp * LocalDensity.current.fontScale
            val status = when {
                !enabled -> "开启通知"
                !exact -> "允许准时提醒"
                else -> "已开启"
            }
            val statusColor = if (enabled && exact) muted else MaterialTheme.colorScheme.primary
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.ic_clock), null, Modifier.size(21.dp), muted)
                Column(Modifier.weight(1f)) {
                    Text("每晚记录提醒 · 23:30", fontSize = 15.sp, color = body, fontWeight = FontWeight.SemiBold)
                    Text("写日记、记账、记录睡眠", color = muted, fontSize = 12.sp, lineHeight = 18.sp)
                    if (below) Text(status, color = statusColor, fontSize = 13.sp)
                }
                if (!below) Text(status, color = statusColor, fontSize = 13.sp)
                Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(16.dp), muted)
            }
        }
    }
}

private fun Context.openReminderSettings(requestExact: Boolean) {
    val app = "package:$packageName".toUri()
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
    val target = when {
        requestExact && Build.VERSION.SDK_INT >= 31 -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app)
        Build.VERSION.SDK_INT >= 26 && NotificationManagerCompat.from(this).areNotificationsEnabled() ->
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, NIGHTLY_CHANNEL)
        Build.VERSION.SDK_INT >= 26 -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        else -> details
    }
    runCatching { startActivity(target) }.onFailure { startActivity(details) }
}
