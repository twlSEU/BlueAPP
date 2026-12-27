package com.example.blue.core.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import java.time.ZonedDateTime

internal fun Context.canScheduleExactly(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

internal fun Context.scheduleLocalAlarm(time: ZonedDateTime, operation: PendingIntent) {
    val alarm = getSystemService(AlarmManager::class.java)
    val millis = time.toInstant().toEpochMilli()
    if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) {
        try {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
            return
        } catch (_: SecurityException) {
            // Access may have changed between checking and setting the alarm.
        }
    }
    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
}
