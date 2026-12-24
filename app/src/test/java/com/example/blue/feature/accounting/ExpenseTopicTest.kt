package com.example.blue.feature.accounting

import com.example.blue.data.local.entity.ExpenseTopic
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseTopicTest {
    private val start = LocalDateTime.parse("2026-12-31T23:59")
    private val topic = ExpenseTopic("a", "南京旅游", start, start, "", 1)

    @Test
    fun averageIncludesBothCalendarDaysAndRoundsToCents() {
        assertEquals(1, topic.days())
        val crossYear = topic.copy(endAt = start.plusMinutes(1))
        assertEquals(2, crossYear.days())
        assertEquals(51L, roundedAverage(101, crossYear.days()))
    }

    @Test
    fun invalidTopicsAreRejected() {
        assertTrue(runCatching { topic.copy(endAt = start.minusMinutes(1)) }.isFailure)
        assertTrue(runCatching { topic.copy(endAt = start.plusSeconds(1)) }.isFailure)
        assertTrue(runCatching { topic.copy(name = " ") }.isFailure)
    }
}
