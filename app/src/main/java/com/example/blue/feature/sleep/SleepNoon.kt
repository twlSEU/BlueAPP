package com.example.blue.feature.sleep

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal fun nextSleepNoon(now: ZonedDateTime): ZonedDateTime {
    val today = now.toLocalDate()
    val next = if (now.toLocalTime() < LocalTime.NOON) today else today.plusDays(1)
    return next.atTime(LocalTime.NOON).atZone(now.zone)
}

/** If Android delayed delivery, only recover the latest due night, never a partial night. */
internal fun dueSleepDate(now: ZonedDateTime, pendingNoon: LocalDate): LocalDate? {
    val latestNoon = nextSleepNoon(now).toLocalDate().minusDays(1)
    return if (pendingNoon <= latestNoon) latestNoon.minusDays(1) else null
}
