package com.example.blue.feature.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.blue.MainActivity
import com.example.blue.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal const val NIGHTLY_CHANNEL = "nightly_records"
private const val NOTICE = 2330
private const val ALARM_ACTION = "com.example.blue.NIGHTLY_REMINDER"
private val reminderTime = LocalTime.of(23, 30)

internal enum class NightlyAction(val label: String) {
    DIARY("写日记"), ACCOUNT("记账"), SLEEP("记录睡眠");

    val action get() = "com.example.blue.NIGHTLY_$name"
}

internal fun nextReminder(now: ZonedDateTime, lastSent: LocalDate?): ZonedDateTime {
    val today = now.toLocalDate()
    val tonight = today.atTime(reminderTime).atZone(now.zone)
    // Construct each local evening separately so DST never shifts the wall clock time.
    return if (lastSent != today && tonight.isAfter(now)) tonight
    else today.plusDays(1).atTime(reminderTime).atZone(now.zone)
}

internal fun dueReminder(now: ZonedDateTime, scheduled: LocalDate?, lastSent: LocalDate?): LocalDate? {
    if (scheduled == null || scheduled == lastSent) return null
    val target = scheduled.atTime(reminderTime).atZone(now.zone)
    // Allow for an idle device delivering a little after midnight, but never wake the user in the morning.
    return scheduled.takeIf { !now.isBefore(target) && now.isBefore(target.plusHours(2)) }
}

internal fun Context.nightlyPrefs() = getSharedPreferences(NIGHTLY_CHANNEL, Context.MODE_PRIVATE)

internal fun Context.canScheduleNightlyExactly(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

internal fun Context.nightlyNotificationsEnabled(): Boolean {
    if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return false
    return Build.VERSION.SDK_INT < 26 ||
        getSystemService(NotificationManager::class.java).getNotificationChannel(NIGHTLY_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

internal fun Context.syncNightlyReminder() {
    if (Build.VERSION.SDK_INT >= 26) {
        val channel = NotificationChannel(NIGHTLY_CHANNEL, "每晚记录提醒", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "每天 23:30 提醒写日记、记账和记录睡眠"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
    val prefs = nightlyPrefs()
    val now = ZonedDateTime.now()
    val scheduled = prefs.getString("scheduled", null)?.let(LocalDate::parse)
    var lastSent = prefs.getString("sent", null)?.let(LocalDate::parse)
    val due = dueReminder(now, scheduled, lastSent)
    if (due != null && showNightlyReminder()) {
        lastSent = due
        prefs.edit { putString("sent", due.toString()) }
    }
    val next = nextReminder(now, lastSent)
    val alarm = getSystemService(AlarmManager::class.java)
    val operation = PendingIntent.getBroadcast(
        this, NOTICE, Intent(this, NightlyReminderReceiver::class.java).setAction(ALARM_ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val millis = next.toInstant().toEpochMilli()
    prefs.edit { putString("scheduled", next.toLocalDate().toString()) }
    if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) {
        try {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
            return
        } catch (_: SecurityException) {
            // Exact alarm access can change while the schedule is being updated.
        }
    }
    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
}

private fun Context.showNightlyReminder(): Boolean {
    if (!nightlyNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return false

    fun open(action: NightlyAction? = null): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(action?.action ?: Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, NOTICE, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    val notification = NotificationCompat.Builder(this, NIGHTLY_CHANNEL)
        .setSmallIcon(R.drawable.ic_diary)
        .setContentTitle("睡前记录")
        .setContentText("记得写日记、记账和记录睡眠。")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setContentIntent(open())
        .setAutoCancel(true)
    NightlyAction.entries.forEach { action ->
        notification.addAction(0, action.label, open(action))
    }
    getSystemService(NotificationManager::class.java).notify(NOTICE, notification.build())
    return true
}

class NightlyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= 31 &&
            intent.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) {
            context.syncNightlyReminder()
            return
        }
        when (intent.action) {
            ALARM_ACTION,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> context.syncNightlyReminder()
        }
    }
}
