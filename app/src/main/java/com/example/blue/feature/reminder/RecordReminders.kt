package com.example.blue.feature.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.blue.LifeRecordApplication
import com.example.blue.MainActivity
import com.example.blue.R
import com.example.blue.core.util.scheduleLocalAlarm
import com.example.blue.data.local.dao.RecordDao
import com.example.blue.data.local.entity.RecordTypeEntity
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val RECORD_ACTION = "com.example.blue.ADD_RECORD"
internal const val RECORD_CHANNEL = "record_projects"
private const val NOTICE = 6148

internal fun nextProjectReminder(now: ZonedDateTime, minute: Int, days: Int): ZonedDateTime {
    require(days in 1..127 && minute in 0..1439)
    for (offset in 0L..7L) {
        val date = now.toLocalDate().plusDays(offset)
        if (days and (1 shl (date.dayOfWeek.value - 1)) == 0) continue
        val target = date.atTime(minute / 60, minute % 60).atZone(now.zone)
        if (target > now) return target
    }
    error("无可用的提醒日期")
}

internal fun Context.recordNotificationsEnabled(): Boolean =
    NotificationManagerCompat.from(this).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 26 || getSystemService(NotificationManager::class.java)
            .getNotificationChannel(RECORD_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)

internal class RecordReminders(private val context: Context, private val dao: RecordDao) {
    // One alarm wakes all projects due at the same time. Recompute from local dates after each firing.
    suspend fun sync() = withContext(Dispatchers.IO) {
        lock.withLock {
            val prefs = context.getSharedPreferences(RECORD_CHANNEL, Context.MODE_PRIVATE)
            val types = dao.getAllTypes().filter { it.reminderMinute != null }
            val previous = prefs.getStringSet("ids", emptySet()).orEmpty()
            if (types.isEmpty() && previous.isEmpty()) return@withLock
            val manager = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(NotificationChannel(RECORD_CHANNEL, "记录项目提醒", NotificationManager.IMPORTANCE_HIGH))
            }
            val ids = types.mapTo(mutableSetOf()) { it.id }
            val editor = prefs.edit().clear().putStringSet("ids", ids)
            (previous - ids).forEach { manager.cancel(it, NOTICE) }
            val now = ZonedDateTime.now()
            val today = now.toLocalDate()
            fun start(day: LocalDate) = day.atStartOfDay(now.zone).toInstant().toEpochMilli()
            var earliest: ZonedDateTime? = null
            for (type in types) {
                val minute = requireNotNull(type.reminderMinute)
                val signature = "${type.id}:$minute:${type.reminderDays}:${now.zone}"
                val due = prefs.getLong("due:$signature", -1)
                val next = nextProjectReminder(now, minute, type.reminderDays)
                val skip = type.skipRecorded && dao.recordedBetween(type.id, start(today), start(today.plusDays(1)))
                val expired = due < start(today) || due < now.minusHours(2).toInstant().toEpochMilli()
                val sent = prefs.getLong("sent:${type.id}", -1)
                var shown = sent
                if (skip || sent != today.toEpochDay() || !prefs.contains("due:$signature")) manager.cancel(type.id, NOTICE)
                if (!skip && !expired && due <= now.toInstant().toEpochMilli() && sent != today.toEpochDay() &&
                    context.recordNotificationsEnabled()
                ) {
                    try {
                        show(manager, type)
                        shown = today.toEpochDay()
                    } catch (_: SecurityException) { /* Notification permission changed. */ }
                }
                editor.putLong("sent:${type.id}", shown)
                editor.putLong("due:$signature", next.toInstant().toEpochMilli())
                if (earliest == null || next < earliest) earliest = next
            }
            val alarm = PendingIntent.getBroadcast(context, NOTICE, Intent(context, RecordReminderReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (earliest != null) context.scheduleLocalAlarm(earliest, alarm)
            else context.getSystemService(AlarmManager::class.java).cancel(alarm)
            editor.commit()
            Unit
        }
    }

    private fun show(manager: NotificationManager, type: RecordTypeEntity) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val intent = Intent(context, MainActivity::class.java)
            .setAction(RECORD_ACTION).setData(Uri.Builder().scheme("blue").authority("record").appendPath(type.id).build())
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(context, NOTICE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, RECORD_CHANNEL)
            .setSmallIcon(R.drawable.ic_records).setContentTitle(type.name)
            .setContentText(if (type.skipRecorded) "今天还没有记录，点这里记录一下吧。" else "到记录时间了，点这里添加一条记录。")
            .setContentIntent(open).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "立即记录", open).build()
        manager.notify(type.id, NOTICE, notification)
    }

    private companion object { val lock = Mutex() }
}

class RecordReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                (context.applicationContext as LifeRecordApplication).container.recordRepository.syncReminders()
            } finally { pending.finish() }
        }
    }
}
