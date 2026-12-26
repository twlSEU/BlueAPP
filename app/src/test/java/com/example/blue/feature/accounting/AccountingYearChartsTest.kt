package com.example.blue.feature.accounting

import com.example.blue.data.repository.AccountCategoryAggregate
import com.example.blue.data.repository.AccountMonthlyAggregate
import com.example.blue.model.AccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingYearChartsTest {
    private fun month(month: Int, income: Long, expense: Long) =
        AccountMonthlyAggregate(month, income, expense, 2, 1)

    @Test
    fun missingElapsedMonthsAreZeroAndFutureMonthsStayOffTheCurve() {
        val values = listOf(month(3, 800, 200), month(1, 0, 400))
        val trend = trendMonths(values, elapsedMonths = 4)
        assertEquals(listOf(1, 2, 3, 4), trend.map { it.month })
        assertEquals(listOf(400L, 0L, 200L, 0L), trend.map { it.expenseInCents })
        assertEquals(listOf(0L, 0L, 800L, 0L), trend.map { it.incomeInCents })
        val bars = calendarMonths(values)
        assertEquals(12, bars.size)
        assertEquals(-400L, bars.first().balanceInCents)
        assertEquals(600L, bars[2].balanceInCents)
        assertEquals(trend, bars.take(4))
    }

    @Test
    fun singleMonthAndLaterRecordedMonthsRemainVisible() {
        assertEquals(1, trendMonths(listOf(month(1, 100, 0)), 1).size)
        assertEquals(12, trendMonths(listOf(month(12, 0, 100)), 3).size)
    }

    @Test
    fun smoothedSegmentsStayBetweenRecordedAmounts() {
        assertEquals(0f, trendTangent(5f, -4f), 0f)
        assertEquals(0f, trendTangent(0f, 2f), 0f)
        for (a in listOf(-80f, -1f, 0f, 1f, 10f)) {
            for (b in listOf(-80f, -1f, 0f, 1f, 10f)) {
                val tangent = trendTangent(a, b)
                assertTrue(tangent / 3f in minOf(a, 0f)..maxOf(a, 0f))
                assertTrue(tangent / 3f in minOf(b, 0f)..maxOf(b, 0f))
            }
        }
    }

    @Test
    fun compactRingAndAllCategoriesUseTheSameTotal() {
        val categories = (1..9).map {
            AccountCategoryAggregate("id$it", "分类$it", AccountType.EXPENSE, it * 100L, 1)
        }
        val ring = categorySlices(categories, limit = 5, showRemainderCount = false)
        val all = categorySlices(categories, limit = Int.MAX_VALUE)
        assertEquals(5, ring.size)
        assertEquals(9, all.size)
        assertEquals("分类9", ring.first().label)
        assertEquals("其余", ring.last().label)
        assertEquals("其余5类", categorySlices(categories, limit = 5).last().label)
        assertEquals(all.drop(4).sumOf { it.amount }, ring.last().amount)
        assertEquals(all.sumOf { it.amount }, ring.sumOf { it.amount })
        assertEquals(360f, ring.last().start + ring.last().sweep, 0.001f)
    }
}
