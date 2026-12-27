package com.example.blue.feature.sleep

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.annotation.MainThread
import androidx.core.content.edit
import com.example.blue.LifeRecordApplication
import com.example.blue.core.util.scheduleLocalAlarm
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.repository.SleepRepository
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val NEXT_NOON = "next_noon"
private const val RECORD_SLEEP = "com.example.blue.RECORD_SLEEP"

internal val Context.autoSleep: AutoSleepRecorder
    get() = (applicationContext as LifeRecordApplication).autoSleep

/**
 * Store the next unprocessed local noon, not a repeating 24-hour interval.
 * Removing the date disables both the alarm and any late deliveries.
 */
internal class AutoSleepRecorder(
    private val app: Context,
    private val repository: () -> SleepRepository,
) {
    private val prefs = app.getSharedPreferences("auto_sleep", Context.MODE_PRIVATE)
    private val estimator = SleepTimeEstimator(app)
    private val mutex = Mutex()
    private val alarm get() = app.getSystemService(AlarmManager::class.java)
    private val operation get() = PendingIntent.getBroadcast(
        app, 1200, Intent(app, AutoSleepReceiver::class.java).setAction(RECORD_SLEEP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    val enabled get() = prefs.contains(NEXT_NOON)
    val supported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    val hasAccess get() = supported && estimator.hasUsageAccess()

    @MainThread
    fun setEnabled(value: Boolean, now: ZonedDateTime = ZonedDateTime.now()) {
        if (value == enabled) return
        if (value) {
            if (!hasAccess) return
            val next = nextSleepNoon(now)
            app.scheduleLocalAlarm(next, operation)
            prefs.edit { putLong(NEXT_NOON, next.toLocalDate().toEpochDay()) }
        } else {
            prefs.edit { remove(NEXT_NOON) }
            alarm.cancel(operation)
        }
    }

    // The alarm, boot/time changes and foreground recovery may overlap.
    @MainThread
    suspend fun sync(now: ZonedDateTime = ZonedDateTime.now()) {
        if (!enabled) return
        try {
            mutex.withLock {
                if (!enabled) return
                val pending = prefs.getLong(NEXT_NOON, 0L)
                val next = nextSleepNoon(now)
                // Schedule tomorrow even if access was revoked or today's estimate fails.
                app.scheduleLocalAlarm(next, operation)
                val date = dueSleepDate(now, LocalDate.ofEpochDay(pending)) ?: return
                if (!hasAccess) return
                val repo = repository()
                val saved = repo.getRecord(date)
                val time = if (saved == null) {
                    when (val result = estimator.estimate(date)) {
                        is SleepEstimateResult.Available -> result.dateTime
                        is SleepEstimateResult.Unavailable -> null
                        SleepEstimateResult.UsageAccessRequired -> return
                    }
                } else null

                // A toggle while reading events must invalidate this run.
                if (!isPending(pending)) return
                if (time != null || (saved?.source == SleepSource.SYSTEM_ESTIMATE && saved.isEstimated)) {
                    repo.confirmAutomatically(date, time)
                }
                // Also consume empty nights so a later edit or deletion won't trigger a second run.
                if (isPending(pending)) prefs.edit { putLong(NEXT_NOON, next.toLocalDate().toEpochDay()) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // Leave the date pending for the next foreground recovery.
            Log.w("AutoSleep", "Could not complete the noon check", failure)
        }
    }

    private fun isPending(day: Long) = prefs.getLong(NEXT_NOON, Long.MIN_VALUE) == day
}

class AutoSleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            RECORD_SLEEP, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            else -> return
        }
        val recorder = context.autoSleep
        if (!recorder.enabled) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                withTimeoutOrNull(8_000L) { recorder.sync() }
            } finally {
                pending.finish()
            }
        }
    }
}
