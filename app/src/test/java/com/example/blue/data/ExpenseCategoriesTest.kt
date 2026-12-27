package com.example.blue.data

import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.model.AccountType
import org.junit.Assert.*
import org.junit.Test

class ExpenseCategoriesTest {
    private val old = listOf("餐饮", "交通", "购物", "居住", "娱乐", "医疗", "学习", "通讯", "人情", "其他")
        .mapIndexed { index, name ->
            AccountCategoryEntity("default-expense-$index", name, AccountType.EXPENSE, true, true, 0, 0)
        }
    private val income = listOf("工资", "奖金", "兼职", "理财", "报销", "礼金", "其他").mapIndexed { index, name ->
        AccountCategoryEntity("default-income-$index", name, AccountType.INCOME, true, true, 0, 0)
    }

    @Test fun freshCatalogOrderAndStableIds() {
        assertEquals(listOf("餐饮美食", "交通出行", "休闲娱乐", "生活日用", "医疗健康", "学习办公", "人情往来", "其他支出"),
            expenseDefaults.values.toList())
        assertEquals(listOf("工资", "兼职", "红包", "理财", "其他"), incomeDefaults.values.toList())
        assertEquals(listOf(0, 1, 4, 2, 5, 6, 8, 9).map { old[it].id }, expenseDefaults.keys.toList())
        assertEquals(listOf(0, 2, 7, 3, 6).map { "default-income-$it" }, incomeDefaults.keys.toList())
    }

    @Test fun legacyRestorePreservesLedgerIdsAndOnlyKeepsUsedFormerIncomeDefaults() {
        val plan = categoriesForRestore(old + income, emptyList(), legacy = true, oldCatalog = true,
            usedIds = setOf(income[1].id, income[5].id))
        val rows = plan.categories
        assertEquals(setOf("居住", "通讯"), rows.filterNot { it.isActive }.map { it.name }.toSet())
        assertEquals(expenseDefaults, rows.filter { it.type == AccountType.EXPENSE && it.isActive }.associate { it.id to it.name })
        assertEquals(incomeDefaults, rows.filter { it.type == AccountType.INCOME && it.isDefault }.associate { it.id to it.name })
        assertEquals(setOf("奖金", "礼金"), rows.filterNot { it.isDefault }.map { it.name }.toSet())
        assertFalse(rows.any { it.name == "报销" })
        assertTrue(plan.promotedNames.isEmpty())
    }

    @Test fun sameNameOnlyMergesWithinTheSameTypeAndDoesNotDuplicateOnRepeat() {
        val custom = old.first().copy(id = "custom", name = "餐饮美食", isDefault = false)
        val packet = income[1].copy(id = "custom-income", name = "红包", isDefault = false)
        val unrelated = packet.copy(id = "unrelated", name = "餐饮美食")
        val source = old + custom + packet + unrelated
        val plan = categoriesForRestore(source, emptyList(), true, true, emptySet())
        assertEquals(mapOf("custom" to old.first().id, "custom-income" to "default-income-7"), plan.redirects)
        assertEquals(setOf("餐饮美食", "红包"), plan.promotedNames)
        assertTrue(unrelated in plan.categories)
        assertEquals(1, plan.categories.count { it.name == "餐饮美食" && it.type == AccountType.EXPENSE })
        val restored = categoriesForRestore(source, plan.categories, true, true, emptySet())
        assertEquals(plan.redirects, restored.redirects)
        assertEquals(plan.categories.associateBy { it.id },
            (plan.categories + restored.categories).associateBy { it.id })
    }

    @Test fun newBackupsRespectDeletedCategoriesAndConvertedCustomIncome() {
        val custom = income[4].copy(isDefault = false)
        val plan = categoriesForRestore(listOf(custom), emptyList(), false, false, emptySet())
        assertEquals(listOf(custom), plan.categories)
        assertTrue(plan.promotedNames.isEmpty())
    }

    @Test fun legacyMergeKeepsReactivatedCategoriesAndNonmatchingCustomNames() {
        val custom = old.first().copy(id = "custom", name = "生活用品", isDefault = false)
        val active = old[3].copy(isActive = true)
        val restored = categoriesForRestore(old + custom, listOf(active), true, true, emptySet())
        assertTrue(active in restored.categories)
        assertTrue(custom in restored.categories)
    }
}
