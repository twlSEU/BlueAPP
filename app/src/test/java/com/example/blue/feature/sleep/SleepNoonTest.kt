package com.example.blue.feature.sleep

import java.time.LocalDate
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepNoonTest {
    private val noon = ZonedDateTime.parse("2027-01-01T12:00:00+08:00[Asia/Shanghai]")
    private val today = noon.toLocalDate()

    @Test fun onlyConfirmOnceLocalNoonIsReached() {
        assertNull(dueSleepDate(noon.minusSeconds(1), today))
        assertEquals(LocalDate.of(2026, 12, 31), dueSleepDate(noon, today))
        assertNull(dueSleepDate(noon.plusMinutes(1), today.plusDays(1)))
    }

    @Test fun enablingAfterNoonDoesNotBackfill() {
        assertEquals(noon, nextSleepNoon(noon.minusMinutes(1)))
        assertEquals(noon.plusDays(1), nextSleepNoon(noon))
        assertEquals(noon.plusDays(1), nextSleepNoon(noon.plusHours(5)))
    }

    @Test fun deliveryAfterMidnightDoesNotUseTheUnfinishedNight() {
        assertEquals(today.minusDays(1), dueSleepDate(noon.plusHours(13), today))
        assertEquals(today.minusDays(1), dueSleepDate(noon.plusHours(23), today))
    }

    @Test fun afterSeveralMissedAlarmsOnlyTheLastCompletedNightIsDue() {
        assertEquals(today.minusDays(1), dueSleepDate(noon.plusHours(1), today.minusDays(7)))
    }

    @Test fun scheduleFollowsLocalNoonThroughDaylightSaving() {
        val before = ZonedDateTime.parse("2026-03-07T23:00:00-05:00[America/New_York]")
        assertEquals(ZonedDateTime.parse("2026-03-08T12:00:00-04:00[America/New_York]"), nextSleepNoon(before))
    }
}
