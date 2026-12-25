package com.example.blue.feature.accounting

import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.model.AccountType
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CategoryChangeTest {
    private val old = AccountCategoryEntity("old", "通讯", AccountType.EXPENSE, true, false, 0, 0)
    private val active = old.copy(id = "new", name = "话费", isDefault = false, isActive = true)
    private val income = active.copy(id = "income", name = "奖金", type = AccountType.INCOME)
    private val state = AccountingBrowseUiState(
        categories = listOf(old, active, income, old.copy(id = "retired")),
        selectedCategoryId = old.id, selectedYear = 2024, selectedMonth = 2,
        totalCount = 202, windowStartOffset = 60, initialized = true,
        searchText = " 28 ", appliedKeyword = "28",
    )

    @Test
    fun selectsFullFilteredCountAndOnlyActiveSameTypeTargets() {
        val change = requireNotNull(state.selectAllMatching())
        assertEquals(202, change.count)
        assertEquals("28", change.filter.keyword)
        assertEquals(old.id, change.filter.categoryId)
        assertEquals(LocalDate.of(2024, 2, 1), change.filter.startDate)
        assertEquals(LocalDate.of(2024, 3, 1), change.filter.endDateExclusive)
        assertEquals(listOf(active), change.targets(state.categories))
        assertTrue(change.copy(source = active).targets(state.categories).isEmpty())
    }

    @Test
    fun deselectionSurvivesPagingAndCanBeReversed() {
        val all = requireNotNull(state.selectAllMatching())
        val partial = all.toggle("early").toggle("later")
        val paged = state.copy(categoryChange = partial, windowStartOffset = 120)
        assertEquals(200, partial.count)
        assertEquals(setOf("early", "later"), paged.categoryChange?.excludedIds)
        assertEquals(201, partial.toggle("early").count)
        assertEquals(all, partial.toggle("early").toggle("later"))
        assertEquals(all, paged.selectAllMatching())
        assertEquals(0, all.copy(totalCount = 1).toggle("only").count)
    }

    @Test
    fun requiresConcreteCategoryAndSettledSearch() {
        assertNull(state.copy(selectedCategoryId = null).selectAllMatching())
        assertNull(state.copy(totalCount = 0).selectAllMatching())
        assertNull(state.copy(searchText = "29").selectAllMatching())
        assertNull(state.copy(isLoading = true).selectAllMatching())
        assertNull(state.copy(changingCategory = true).selectAllMatching())
        assertNull(state.copy(errorMessage = "失败").selectAllMatching())
    }

    @Test
    fun allYearsHasNoDateBounds() {
        val change = requireNotNull(state.copy(selectedYear = null, selectedMonth = null).selectAllMatching())
        assertNull(change.filter.startDate)
        assertNull(change.filter.endDateExclusive)
    }
}
