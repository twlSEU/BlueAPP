package com.example.blue.feature.accounting

import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.local.entity.AccountEntryWithCategory
import com.example.blue.model.AccountType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingCalendarMonthTest {
    @Test
    fun removingLastEntryOfSelectedDayRecomputesMonthWithoutAffectingOtherDates() {
        val date = LocalDate.of(2026, 12, 26)
        val previous = date.minusDays(1)
        val rows = listOf(
            entry("午餐", date, 3800),
            entry("下午茶", date, 1500),
            entry("工资", previous, 20000, AccountType.INCOME),
        )
        val remaining = rows.filterNot { it.entry.id == "午餐" }
        val month = AccountingCalendarMonth(remaining)
        assertEquals(1500L, month.daily.getValue(date).expenseInCents)
        assertEquals(1500L, month.summary.expenseInCents)
        assertEquals(18500L, month.summary.balanceInCents)
        val afterLast = AccountingCalendarMonth(remaining.filterNot { it.entry.id == "下午茶" })
        assertNull(afterLast.entriesByDate[date])
        assertNull(afterLast.daily[date])
        assertEquals(1, afterLast.summary.recordDays)
        assertEquals(1, afterLast.summary.entryCount)
        assertEquals(0L, afterLast.summary.largestExpenseInCents)
        assertEquals(20000L, afterLast.summary.incomeInCents)
    }

    @Test
    fun incomeDoesNotReduceExpenseAndDailyRowsStayInOrder() {
        val date = LocalDate.of(2026, 12, 26)
        val data = AccountingCalendarMonth(
            listOf(
                entry("订阅", date, 37_800),
                entry("工资", date, 850_000, AccountType.INCOME),
                entry("午餐", date, 3_800),
                entry("地铁", date, 400),
                entry("拿铁", date.minusDays(1), 2_605),
                entry("奖金", date.minusDays(2), 20_000, AccountType.INCOME),
            ),
        )
        assertEquals(42_000L, data.daily.getValue(date).expenseInCents)
        assertEquals(850_000L, data.daily.getValue(date).incomeInCents)
        assertEquals(0L, data.daily.getValue(date.minusDays(2)).expenseInCents)
        assertEquals(listOf("订阅", "工资", "午餐", "地铁"), data.entriesByDate.getValue(date).map { it.entry.name })
        assertEquals(44_605L, data.summary.expenseInCents)
        assertEquals(870_000L, data.summary.incomeInCents)
        assertEquals(825_395L, data.summary.balanceInCents)
        assertEquals(3, data.summary.recordDays)
        assertEquals(6, data.summary.entryCount)
    }

    @Test
    fun fiveShadesUseInclusiveYuanThresholds() {
        assertNull(calendarExpenseLevel(0))
        assertEquals(0, calendarExpenseLevel(1))
        listOf(2_000L, 3_000L, 5_000L, 10_000L).forEachIndexed { level, cents ->
            assertEquals(level, calendarExpenseLevel(cents))
            assertEquals(level + 1, calendarExpenseLevel(cents + 1))
        }
        assertEquals(4, calendarExpenseLevel(Long.MAX_VALUE))
    }

    @Test
    fun labelsShowActualYuanAndDoNotFillEmptyDatesWithZeros() {
        assertEquals("", calendarExpenseLabel(0))
        assertEquals("0.01", calendarExpenseLabel(1))
        assertEquals("26.05", calendarExpenseLabel(2_605))
        assertEquals("7.50", calendarExpenseLabel(750))
        assertEquals("420.00", calendarExpenseLabel(42_000))
        assertEquals("1105.38", calendarExpenseLabel(110_538))
        assertEquals("9999.99", calendarExpenseLabel(999_999))
        assertEquals("1万", calendarExpenseLabel(1_000_000))
        assertEquals("1.23万", calendarExpenseLabel(1_234_567))
        assertEquals("1亿", calendarExpenseLabel(10_000_000_000))
        assertTrue(AccountingCalendarMonth(emptyList()).daily.isEmpty())
    }

    @Test
    fun decemberGridMatchesMondayFirstReferenceAndRollsOverToJanuary() {
        val weeks = calendarWeeks(YearMonth.of(2026, 12))
        assertEquals(5, weeks.size)
        assertEquals(LocalDate.of(2026, 11, 30), weeks.first().first())
        assertEquals(LocalDate.of(2026, 12, 26), weeks[3][5])
        assertEquals(LocalDate.of(2027, 1, 3), weeks.last().last())
    }

    @Test
    fun leapDaysAndFourToSixWeekMonthsHaveCompleteRows() {
        for (year in 2020..2030) for (number in 1..12) {
            val month = YearMonth.of(year, number)
            val weeks = calendarWeeks(month)
            assertTrue(weeks.size in 4..6)
            weeks.forEach {
                assertEquals(7, it.size)
                assertEquals(DayOfWeek.MONDAY, it.first().dayOfWeek)
                assertEquals(DayOfWeek.SUNDAY, it.last().dayOfWeek)
            }
            assertEquals((1..month.lengthOfMonth()).map(month::atDay), weeks.flatten().filter { YearMonth.from(it) == month })
        }
    }

    private fun entry(name: String, date: LocalDate, cents: Long, type: AccountType = AccountType.EXPENSE) =
        AccountEntryWithCategory(
            AccountEntryEntity(name, date, LocalTime.NOON, type, cents, name, type.name, null, 0, 0),
            AccountCategoryEntity(type.name, type.name, type, true, true, 0, 0),
        )
}
