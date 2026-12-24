package com.example.blue.data

import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.model.AccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseCategoriesTest {
    private val old = listOf("餐饮", "交通", "购物", "居住", "娱乐", "医疗", "学习", "通讯", "人情", "其他")
        .mapIndexed { index, name ->
            AccountCategoryEntity("default-expense-$index", name, AccountType.EXPENSE, true, true, 0, 0)
        }

    @Test
    fun legacyRestorePreservesIdsAndArchivesOnlyRetiredCategories() {
        val income = old.last().copy(id = "default-income-6", type = AccountType.INCOME)
        val restored = categoriesForRestore(old + income, emptyList(), legacy = true)
        assertEquals(old.map { it.id }, restored.dropLast(1).map { it.id })
        assertEquals(income, restored.last())
        assertEquals(listOf("居住", "通讯", "人情"), restored.filterNot { it.isActive }.map { it.name })
        assertEquals(listOf("餐饮", "交通", "娱乐", "医疗健康", "生活用品", "学习办公", "其他支出"),
            expenseDefaults.values.toList())
        assertEquals(listOf(0, 1, 4, 5, 2, 6, 9).map { old[it].id }, expenseDefaults.keys.toList())
        assertEquals(expenseDefaults, restored.dropLast(1).filter { it.isActive }.associate { it.id to it.name })
    }

    @Test
    fun repeatedMergeKeepsCustomIdsAndReactivatedCategories() {
        val custom = old.first().copy(id = "custom", name = "生活用品", isDefault = false)
        val incoming = old + custom + custom.copy(id = "second", name = "生活用品（自定义）")
        val restored = categoriesForRestore(incoming, emptyList(), legacy = true)
        assertEquals("生活用品（自定义2）", restored.single { it.id == "custom" }.name)
        val enabled = restored.map { if (it.id == old[3].id) it.copy(isActive = true) else it }
        assertTrue(enabled[3].isActive)
        assertEquals(enabled, categoriesForRestore(incoming, enabled, legacy = true))
        assertEquals(enabled, categoriesForRestore(enabled, emptyList(), legacy = false))
    }
}
