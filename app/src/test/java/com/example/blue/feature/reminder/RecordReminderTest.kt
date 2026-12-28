package com.example.blue.feature.reminder

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordReminderTest {
    private val friday = ZonedDateTime.parse("2026-12-25T21:29:10+08:00[Asia/Shanghai]")

    @Test fun weekdaysWeekendsAndOneSelectedDay() {
        val minute = 21 * 60 + 30
        val due = friday.withMinute(30).withSecond(0)
        assertEquals(due, nextProjectReminder(friday, minute, 127))
        assertEquals(due.plusDays(1), nextProjectReminder(friday, minute, 96))
        assertEquals(due.plusDays(3), nextProjectReminder(due, minute, 31))
        assertEquals(due.plusDays(7), nextProjectReminder(due, minute, 1 shl 4))
    }

    @Test fun timeStaysLocalAcrossDaylightSaving() {
        val evening = ZonedDateTime.parse("2026-03-07T22:00:00-05:00[America/New_York]")
        assertEquals(evening.plusDays(1).withHour(8), nextProjectReminder(evening, 480, 127))
    }
}
