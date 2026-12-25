package com.example.blue.feature.accounting

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.repository.AccountBrowseFilter
import com.example.blue.data.repository.OfflineAccountRepository
import com.example.blue.model.AccountType
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryChangeDatabaseTest {
    @Test
    fun onlyUnusedExpensesCanBeDeletedAndDefaultsStayDeleted() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.accountDao()
            val repo = OfflineAccountRepository(dao, db.expenseTopicDao())
            repo.ensureDefaultCategories()
            val initial = dao.getAllCategories()
            val expenses = initial.filter { it.type == AccountType.EXPENSE }
            val income = initial.filter { it.type == AccountType.INCOME }
            assertFalse(repo.deleteUnusedExpenseCategory(income.first().id))
            val custom = AccountCategoryEntity("custom", "话费", AccountType.EXPENSE, false, false, 1, 1)
            repo.saveCategory(custom)
            assertEquals(0, repo.countCategoryUsage(custom.id))

            // A historical entry arrives between the initial check and final confirmation.
            val entry = AccountEntryEntity("old", LocalDate.of(2019, 1, 1), LocalTime.NOON,
                AccountType.EXPENSE, 2800, "充值", custom.id, null, 1, 1)
            dao.upsertEntry(entry)
            assertFalse(repo.deleteUnusedExpenseCategory(custom.id))
            assertEquals(1, repo.countCategoryUsage(custom.id))
            assertEquals(entry, dao.getAllEntries().single())

            val target = expenses.first().id
            dao.upsertEntry(entry.copy(categoryId = target))
            assertTrue(repo.deleteUnusedExpenseCategory(custom.id))
            assertFalse(repo.deleteUnusedExpenseCategory(custom.id))
            assertFalse(repo.deleteUnusedExpenseCategory(target))
            repo.deleteEntry(entry.id)
            expenses.forEach { assertTrue(repo.deleteUnusedExpenseCategory(it.id)) }
            repo.ensureDefaultCategories()
            assertEquals(income.toSet(), dao.getAllCategories().toSet())
        } finally {
            db.close()
        }
    }

    @Test
    fun reclassifiesAcrossPagesAndRollsBackOnStaleCount() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.accountDao()
            val repo = OfflineAccountRepository(dao, db.expenseTopicDao())
            val source = AccountCategoryEntity("old", "通讯", AccountType.EXPENSE, true, false, 0, 0)
            dao.upsertCategory(source)
            dao.upsertCategory(source.copy(id = "new", name = "话费", isActive = true))
            dao.upsertCategory(source.copy(id = "other", name = "人情"))
            dao.upsertCategory(source.copy(id = "income", name = "工资", type = AccountType.INCOME, isActive = true))
            val start = LocalDate.of(2026, 12, 1)
            val base = AccountEntryEntity("a", start, LocalTime.NOON, AccountType.EXPENSE,
                2800, "充值", "old", null, 1, 1)
            repeat(125) { dao.upsertEntry(base.copy(id = it.toString())) }
            dao.upsertEntry(base.copy(id = "text", amountInCents = 200, note = "28号"))
            dao.upsertEntry(base.copy(id = "otherAmount", amountInCents = 2900))
            dao.upsertEntry(base.copy(id = "next", entryDate = start.plusMonths(1)))
            val filter = AccountBrowseFilter(start, start.plusMonths(1), "old", keyword = "28")
            val original = dao.getAllEntries().associateBy { it.id }
            assertEquals(126, repo.countEntries(filter))
            for (target in listOf("other", "income", "old")) {
                assertTrue(runCatching { repo.reclassifyEntries(filter, target, 126) }.isFailure)
            }
            assertTrue(runCatching { repo.reclassifyEntries(filter, "new", 125) }.isFailure)
            assertEquals(original, dao.getAllEntries().associateBy { it.id })
            val excluded = setOf("0", "85", "124", "text")
            assertTrue(runCatching {
                repo.reclassifyEntries(filter, "new", 126, setOf("missing"))
            }.isFailure)
            assertEquals(original, dao.getAllEntries().associateBy { it.id })
            repo.reclassifyEntries(filter, "new", 122, excluded)
            assertEquals(4, repo.countEntries(filter))
            assertEquals(122, repo.countEntries(filter.copy(categoryId = "new")))
            dao.getAllEntries().filter { it.id in excluded }.forEach {
                assertEquals(original.getValue(it.id), it)
            }
            repo.reclassifyEntries(filter, "new", 4)
            assertEquals(0, repo.countEntries(filter))
            assertEquals(126, repo.countEntries(filter.copy(categoryId = "new")))
            for (row in dao.getAllEntries()) {
                val before = original.getValue(row.id)
                if (row.id in setOf("otherAmount", "next")) assertEquals(before, row)
                else assertEquals(before.copy(categoryId = "new", updatedAt = row.updatedAt), row)
            }
        } finally {
            db.close()
        }
    }
}
