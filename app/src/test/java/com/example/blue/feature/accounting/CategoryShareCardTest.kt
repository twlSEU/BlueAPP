package com.example.blue.feature.accounting

import com.example.blue.data.repository.AccountCategoryAggregate
import com.example.blue.model.AccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryShareCardTest {
    private fun slices(vararg cents: Long) = categorySlices(cents.mapIndexed { i, value ->
        AccountCategoryAggregate("id$i", "分类$i", AccountType.EXPENSE, value, 1)
    })

    @Test
    fun emptyAndSingleCategory() {
        assertTrue(slices(0, 0).isEmpty())
        assertEquals("100%", slices(123, 0).single().percentage)
        assertEquals("33.3%", slices(1, 2).last().percentage)
        assertEquals("<0.1%", slices(1, 10000).last().percentage)
        assertEquals(">99.9%", slices(1, 10000).first().percentage)
    }

    @Test
    fun groupingPreservesTotalAndFullCircle() {
        val result = slices(1, 2, 3, 4, 5, 6, 7, 8)
        assertEquals(6, result.size)
        assertEquals("分类7", result.first().label)
        assertEquals("其余3类", result.last().label)
        assertEquals(6L, result.last().amount)
        assertEquals(36L, result.sumOf { it.amount })
        assertEquals(360f, result.last().start + result.last().sweep, 0.001f)
    }

    @Test
    fun hitTestRunsClockwiseFromTwelve() {
        val parts = slices(25, 25, 25, 25)
        assertEquals(0, sliceAt(parts, 0.5f, -0.5f))
        assertEquals(1, sliceAt(parts, 0.5f, 0.5f))
        assertEquals(2, sliceAt(parts, -0.5f, 0.5f))
        assertEquals(3, sliceAt(parts, -0.5f, -0.5f))
        assertEquals(-1, sliceAt(parts, 0.9f, 0.9f))
    }
}
