package com.example.blue.feature.reminder

import com.example.blue.core.navigation.nightlyRoute
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NightlyReminderTest {
    private val day = LocalDate.of(2026, 12, 31)
    private val tonight = day.atTime(23, 30).atZone(ZoneId.of("Asia/Shanghai"))

    @Test fun firesAt2330AndSchedulesTomorrowAcrossNewYear() {
        assertEquals(tonight, nextReminder(tonight.minusSeconds(1), null))
        assertNull(dueReminder(tonight.minusSeconds(1), day, null))
        assertEquals(day, dueReminder(tonight, day, null))
        assertEquals(tonight.plusDays(1), nextReminder(tonight, day))
    }

    @Test fun repeatedBroadcastsAndClockRollbackDoNotDuplicateNotices() {
        assertNull(dueReminder(tonight.plusMinutes(1), day, day))
        assertEquals(tonight.plusDays(1), nextReminder(tonight.minusHours(1), day))
        assertNull(dueReminder(tonight, null, null))
    }

    @Test fun allowsADeferredAlarmButSkipsStaleMorningNotices() {
        assertEquals(day, dueReminder(tonight.plusMinutes(45), day, null))
        assertNull(dueReminder(tonight.plusHours(8), day, null))
        assertNull(dueReminder(tonight, day.plusDays(1), null))
    }

    @Test fun followsLocalTimeAcrossDstAndZoneChanges() {
        val beforeDst = LocalDate.of(2026, 3, 7).atTime(23, 30).atZone(ZoneId.of("America/New_York"))
        val next = nextReminder(beforeDst, beforeDst.toLocalDate())
        assertEquals(LocalTime.of(23, 30), next.toLocalTime())
        assertEquals(23L * 3600, next.toEpochSecond() - beforeDst.toEpochSecond())
        val london = tonight.withZoneSameInstant(ZoneId.of("Europe/London"))
        assertEquals(london.withHour(23), nextReminder(london, null))
    }

    @Test fun notificationActionsUseTheQuickEntryRoutes() {
        val now = tonight.toLocalDateTime()
        assertEquals("diary/quick", NightlyAction.DIARY.nightlyRoute(now))
        assertEquals("accounting/editor/new/2026/12/31", NightlyAction.ACCOUNT.nightlyRoute(now))
        assertEquals("sleep/editor/2026/12/31", NightlyAction.SLEEP.nightlyRoute(now))
        assertEquals("sleep/editor/2026/12/31", NightlyAction.SLEEP.nightlyRoute(now.plusHours(1)))
    }
}
