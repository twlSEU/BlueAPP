package com.example.blue.data

import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.model.AccountType

// IDs are permanent. Only the order here controls the expense picker.
internal val expenseDefaults = linkedMapOf(
    "default-expense-0" to "餐饮",
    "default-expense-1" to "交通",
    "default-expense-4" to "娱乐",
    "default-expense-5" to "医疗健康",
    "default-expense-2" to "生活用品",
    "default-expense-6" to "学习办公",
    "default-expense-9" to "其他支出",
)

internal val retiredExpenseIds = setOf("default-expense-3", "default-expense-7", "default-expense-8")

// Reserve existing names too, so even a pre-existing “（自定义）” stays distinct.
internal fun availableCategoryName(name: String, occupied: Set<String>): String {
    if (name !in occupied) return name
    var candidate = "$name（自定义）"
    var index = 2
    while (candidate in occupied) candidate = "$name（自定义${index++}）"
    return candidate
}

internal fun categoriesForRestore(
    incoming: List<AccountCategoryEntity>,
    existing: List<AccountCategoryEntity>,
    legacy: Boolean,
): List<AccountCategoryEntity> {
    val local = existing.associateBy { it.id }
    val occupied = existing.filter { it.type == AccountType.EXPENSE }.associate { it.name to it.id }.toMutableMap()
    occupied.putAll(expenseDefaults.entries.associate { it.value to it.key })
    val reserved = occupied.keys.toMutableSet()
    incoming.filter { it.type == AccountType.EXPENSE }.mapTo(reserved) { it.name }
    return incoming.map { category ->
        val id = category.id
        when {
            category.type != AccountType.EXPENSE -> category
            category.isDefault && id in expenseDefaults -> category.copy(name = expenseDefaults.getValue(id))
            category.isDefault && legacy && id in retiredExpenseIds ->
                local[id] ?: category.copy(isActive = false)
            !category.isDefault && category.name in occupied && occupied[category.name] != id -> {
                val name = local[id]?.name ?: availableCategoryName(category.name, reserved)
                reserved.add(name)
                category.copy(name = name)
            }
            else -> category
        }
    }
}
