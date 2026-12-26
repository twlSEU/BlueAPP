package com.example.blue.feature.accounting

import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.repository.AccountBrowseSortField
import com.example.blue.model.AccountType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountingBrowseOptionsTest {
    private val start = LocalDate.of(2025, 12, 31)
    private val end = LocalDate.of(2026, 1, 2)
    private val dining = AccountCategoryEntity("food", "餐饮", AccountType.EXPENSE, true, true, 0, 0)

    @Test
    fun rangeIncludesBothDaysAcrossYearsAndRetainsSearchForBatchEdits() {
        val state = AccountingBrowseUiState(
            categories = listOf(dining), selectedCategoryId = dining.id,
            selectedYear = null, customRange = start..end, selectedType = AccountType.EXPENSE,
            searchText = "午餐", appliedKeyword = "午餐", initialized = true, totalCount = 1,
        )
        val filter = requireNotNull(state.selectAllMatching()).filter
        assertEquals(start, filter.startDate)
        assertEquals(end.plusDays(1), filter.endDateExclusive)
        assertEquals(dining.id, filter.categoryId)
        assertEquals(AccountType.EXPENSE, filter.type)
        assertEquals("午餐", filter.keyword)
    }

    @Test
    fun oneDaySelectionAndAllTimeUseDifferentBounds() {
        val single = BrowseOptions(year = null, custom = start..start).filter("")
        assertEquals(start, single.startDate)
        assertEquals(start.plusDays(1), single.endDateExclusive)
        val all = BrowseOptions(year = null).filter("")
        assertNull(all.startDate)
        assertNull(all.endDateExclusive)
    }

    @Test
    fun typeChangesOnlyClearIncompatibleCategoriesAndPreserveDatesAndSort() {
        val categories = listOf(dining)
        val options = BrowseOptions(
            year = 2024, month = 2, categoryId = dining.id, sortField = AccountBrowseSortField.AMOUNT,
        )
        val expense = options.withType(AccountType.EXPENSE, categories)
        assertEquals(options, expense.withType(null, categories))
        val income = expense.withType(AccountType.INCOME, categories)
        assertEquals(options.copy(type = AccountType.INCOME, categoryId = null), income)
        assertEquals(LocalDate.of(2024, 3, 1), income.filter("").endDateExclusive)
    }

    @Test
    fun relativeHeadingsIncludeYearWhenYesterdayCrossesNewYear() {
        val today = start.plusDays(1)
        assertEquals("今天   1月1日", browseDayLabel(today, today))
        assertEquals("昨天   2025年12月31日", browseDayLabel(start, today))
        assertEquals("2025年12月30日", browseDayLabel(start.minusDays(1), today))
    }
}
