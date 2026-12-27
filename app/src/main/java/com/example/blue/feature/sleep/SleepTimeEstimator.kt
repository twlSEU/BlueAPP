package com.example.blue.feature.sleep

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageEventsQuery
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.example.blue.core.util.SleepDateRules
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

sealed interface SleepEstimateResult {
    data class Available(val dateTime: LocalDateTime) : SleepEstimateResult
    data object UsageAccessRequired : SleepEstimateResult
    data class Unavailable(val message: String = "暂无系统推测数据，请选择入睡时间") : SleepEstimateResult
}

/** Called on demand by the editor and by the optional daily noon alarm. */
class SleepTimeEstimator(context: Context) {
    private val appContext = context.applicationContext

    fun hasUsageAccess(): Boolean {
        val appOps = appContext.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            appContext.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun estimate(recordDate: LocalDate): SleepEstimateResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@withContext SleepEstimateResult.Unavailable()
        if (!hasUsageAccess()) return@withContext SleepEstimateResult.UsageAccessRequired

        val zone = ZoneId.systemDefault()
        val start = recordDate.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val cutoff = recordDate.plusDays(1).atTime(SleepDateRules.dayBoundary).atZone(zone).toInstant().toEpochMilli()
        val end = minOf(cutoff, System.currentTimeMillis())
        if (end <= start) return@withContext SleepEstimateResult.Unavailable("当晚 18:00 后才有推测数据，可手动选择入睡时间。")

        val manager = appContext.getSystemService(UsageStatsManager::class.java)
            ?: return@withContext SleepEstimateResult.Unavailable()
        val events = try {
            if (Build.VERSION.SDK_INT >= 35) {
                val query = UsageEventsQuery.Builder(start, end).setEventTypes(
                    UsageEvents.Event.SCREEN_INTERACTIVE, UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_SHOWN, UsageEvents.Event.KEYGUARD_HIDDEN,
                    UsageEvents.Event.DEVICE_SHUTDOWN, UsageEvents.Event.DEVICE_STARTUP,
                ).build()
                manager.queryEvents(query)
            } else {
                manager.queryEvents(start, end)
            }
        } catch (_: SecurityException) {
            return@withContext SleepEstimateResult.UsageAccessRequired
        } ?: return@withContext SleepEstimateResult.Unavailable()

        val tracker = NightRestTracker(start, end)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            ensureActive()
            events.getNextEvent(event)
            val kind = when (event.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> NightEvent.SCREEN_ON
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> NightEvent.SCREEN_OFF
                UsageEvents.Event.KEYGUARD_SHOWN -> NightEvent.LOCKED
                UsageEvents.Event.KEYGUARD_HIDDEN -> NightEvent.UNLOCKED
                UsageEvents.Event.DEVICE_SHUTDOWN -> NightEvent.SHUTDOWN
                UsageEvents.Event.DEVICE_STARTUP -> NightEvent.STARTUP
                else -> continue
            }
            tracker.accept(kind, event.timeStamp)
        }
        val startOfRest = tracker.bedtimeMillis()
            ?: return@withContext SleepEstimateResult.Unavailable("未找到满 2 小时的夜间休息时段，可手动选择入睡时间。")
        SleepEstimateResult.Available(Instant.ofEpochMilli(startOfRest).atZone(zone).toLocalDateTime())
    }
}
