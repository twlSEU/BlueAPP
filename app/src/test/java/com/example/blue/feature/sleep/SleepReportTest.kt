package com.example.blue.feature.sleep

import com.example.blue.core.util.SleepDateRules
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepReportTest {
    private fun record(date: String, time: String): SleepRecordEntity {
        val day = LocalDate.parse(date)
        return SleepRecordEntity(
            date, day, SleepDateRules.sleepDateTimeFor(day, LocalTime.parse(time)), null,
            SleepSource.MANUAL, false, null, 0L, 0L,
        )
    }

    @Test
    fun calendarStartsOnMondayAndPadsEveryWeekIncludingLeapDays() {
        val month = YearMonth.of(2024, 2)
        val cells = sleepCalendarCells(month)
        assertEquals(35, cells.size)
        assertTrue(cells.take(3).all { it == null })
        assertEquals(month.atDay(1), cells[3])
        assertEquals(month.atDay(29), cells[31])
        assertEquals(42, sleepCalendarCells(YearMonth.of(2026, 3)).size)
    }

    @Test
    fun yearEndSleepIsGroupedByNightAndMissingMonthsAreGaps() {
        val records = listOf(
            record("2025-01-05", "22:30"),
            record("2025-12-30", "23:40"),
            record("2025-12-31", "00:20"),
        )
        val stats = records.sleepStatistics()
        assertEquals(3, stats.recordedDays)
        assertEquals(1, stats.lateNightDays)
        assertEquals(LocalTime.of(22, 30), stats.earliestBedtime)
        assertEquals(LocalTime.of(0, 20), stats.latestBedtime)
        assertEquals(LocalTime.of(23, 30), stats.averageBedtime)
        val points = sleepTrendTimes(SleepSummaryUiState.Ready(
            SleepSummaryMode.YEAR, YearMonth.of(2025, 12), 2025, records, stats,
        ))
        assertEquals(12, points.size)
        assertNull(points[10])
        assertEquals(LocalTime.MIDNIGHT, points[11])
    }

    @Test
    fun dailyTrendNeverFillsMissingDaysOrMovesANightToTheNextMonth() {
        val records = listOf(record("2024-02-29", "01:42"))
        val state = SleepSummaryUiState.Ready(
            SleepSummaryMode.MONTH, YearMonth.of(2024, 2), 2024, records, records.sleepStatistics(),
        )
        val points = sleepTrendTimes(state)
        assertEquals(29, points.size)
        assertTrue(points.dropLast(1).all { it == null })
        assertEquals(LocalTime.of(1, 42), points.last())
        assertEquals(SleepStatistics(), emptyList<SleepRecordEntity>().sleepStatistics())
    }
}
