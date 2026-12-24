package com.example.blue.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowseKeywordTest {
    @Test
    fun acceptsExactYuanAmountsAndFormattedPrices() {
        for (keyword in listOf("28", "28.0", "28.00", " ¥28.00 ", "￥28元")) {
            assertEquals(keyword, 2800L, browseKeywordCents(keyword))
        }
        assertEquals(2860L, browseKeywordCents("28.6"))
        assertEquals(1L, browseKeywordCents(".01"))
        assertEquals(123456L, browseKeywordCents("1,234.56"))
    }

    @Test
    fun invalidAmountsRemainTextOnly() {
        for (keyword in listOf("", "午餐28", "28.001", "1,23", "1e3", "99999999999999999999")) {
            assertNull(keyword, browseKeywordCents(keyword))
        }
    }
}
