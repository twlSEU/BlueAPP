package com.example.blue.data

import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.model.AccountType

// Stable IDs, independent of display order. Migration 9 -> 10 uses this frozen catalog.
internal val expensesV10 = mapOf(
    "default-expense-0" to "餐饮美食",
    "default-expense-1" to "交通出行",
    "default-expense-4" to "休闲娱乐",
    "default-expense-2" to "生活日用",
    "default-expense-5" to "医疗健康",
    "default-expense-6" to "学习办公",
    "default-expense-8" to "人情往来",
    "default-expense-9" to "其他支出",
)

internal val incomeV10 = mapOf(
    "default-income-0" to "工资",
    "default-income-2" to "兼职",
    "default-income-7" to "红包",
    "default-income-3" to "理财",
    "default-income-6" to "其他",
)

internal val expenseDefaults = expensesV10
internal val incomeDefaults = incomeV10
internal fun defaultsFor(type: AccountType) = if (type == AccountType.EXPENSE) expenseDefaults else incomeDefaults
internal val retiredExpenseIds = setOf("default-expense-3", "default-expense-7")
internal val retiredIncomeV10 = setOf("default-income-1", "default-income-4", "default-income-5")

// Reserve existing names too, so even a pre-existing “（自定义）” stays distinct.
internal fun availableCategoryName(name: String, occupied: Set<String>): String {
    if (name !in occupied) return name
    var candidate = "$name（自定义）"
    var index = 2
    while (candidate in occupied) candidate = "$name（自定义${index++}）"
    return candidate
}

internal data class CategoryRestorePlan(
    val categories: List<AccountCategoryEntity>,
    val redirects: Map<String, String>,
    val promotedNames: Set<String>,
)

// Normalize names before writing a backup. References in the imported ledger must follow a
// promoted custom category even if the system category already exists on the device.
internal fun categoriesForRestore(
    incoming: List<AccountCategoryEntity>,
    existing: List<AccountCategoryEntity>,
    legacy: Boolean,
    oldCatalog: Boolean,
    usedIds: Set<String>,
): CategoryRestorePlan {
    val local = existing.associateBy { it.id }
    val result = linkedMapOf<String, AccountCategoryEntity>()
    val redirects = mutableMapOf<String, String>()
    val promoted = mutableSetOf<String>()
    for (type in AccountType.entries) {
        val defaults = defaultsFor(type)
        val byName = defaults.entries.associate { it.value to it.key }
        val rows = incoming.filter { it.type == type }
        val occupied = existing.filter { it.type == type }.associate { it.name to it.id }.toMutableMap()
        occupied.putAll(byName)
        val reserved = occupied.keys.toMutableSet()
        rows.mapTo(reserved) { it.name }
        for (row in rows) {
            val id = row.id
            if (row.isDefault && id in defaults) {
                result[id] = row.copy(name = defaults.getValue(id), isActive = true)
                continue
            }
            if (row.isDefault && type == AccountType.INCOME && id in retiredIncomeV10 && id !in usedIds) {
                continue
            }
            val target = byName[row.name.trim()]
            if (target != null && !row.isDefault) {
                if (target != id) redirects[id] = target
                promoted.add(defaults.getValue(target))
                result.putIfAbsent(target, local[target] ?: row.copy(
                    id = target, name = defaults.getValue(target), isDefault = true, isActive = true,
                ))
                continue
            }
            val adjusted = when {
                row.isDefault && type == AccountType.INCOME && id in retiredIncomeV10 ->
                    row.copy(isDefault = false)
                row.isDefault && legacy && id in retiredExpenseIds -> local[id] ?: row.copy(isActive = false)
                else -> row
            }
            val name = if (adjusted.name in occupied && occupied[adjusted.name] != id) {
                local[id]?.name ?: availableCategoryName(adjusted.name, reserved)
            } else adjusted.name
            reserved.add(name)
            occupied[name] = id
            result[id] = adjusted.copy(name = name)
        }
        if (oldCatalog && incoming.isNotEmpty()) {
            // Old backups predate 红包 and often lack 人情往来. Respect later explicit deletions.
            for ((id, name) in defaults) {
                if (id !in result && id !in local) {
                    result[id] = AccountCategoryEntity(id, name, type, true, true, 0, 0)
                }
            }
        }
    }
    return CategoryRestorePlan(result.values.toList(), redirects, promoted)
}
