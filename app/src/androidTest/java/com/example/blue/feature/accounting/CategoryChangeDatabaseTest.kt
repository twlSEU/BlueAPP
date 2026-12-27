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
    fun onlyUnusedCategoriesCanBeDeletedAndDefaultsStayDeleted() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = "category-deletion-${java.util.UUID.randomUUID()}.db"
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, file)
            .addCallback(AppDatabase.INITIAL_CATEGORIES).build()
        try {
            val db = open()
            try {
                val dao = db.accountDao()
                val repo = OfflineAccountRepository(dao, db.expenseTopicDao())
                val initial = dao.getAllCategories()
                for (type in AccountType.entries) {
                    val defaults = initial.filter { it.type == type }
                    val target = defaults.first().id
                    val wrongType = AccountType.entries.first { it != type }
                    assertFalse(repo.deleteUnusedCategory(target, wrongType))
                    val custom = AccountCategoryEntity("custom", "测试", type, false, false, 1, 1)
                    repo.saveCategory(custom)
                    assertEquals(0, repo.countCategoryUsage(custom.id))

                    // An entry arrives between the initial check and final confirmation.
                    val entry = AccountEntryEntity("old", LocalDate.of(2019, 1, 1), LocalTime.NOON,
                        type, 2800, "测试", custom.id, null, 1, 1)
                    dao.upsertEntry(entry)
                    assertFalse(repo.deleteUnusedCategory(custom.id, type))
                    assertEquals(1, repo.countCategoryUsage(custom.id))
                    assertEquals(entry, dao.getAllEntries().single())

                    dao.upsertEntry(entry.copy(categoryId = target))
                    assertTrue(repo.deleteUnusedCategory(custom.id, type))
                    assertFalse(repo.deleteUnusedCategory(custom.id, type))
                    assertFalse(repo.deleteUnusedCategory(target, type))
                    repo.deleteEntry(entry.id)
                    defaults.forEach { assertTrue(repo.deleteUnusedCategory(it.id, type)) }
                    assertTrue(dao.getAllCategories().none { it.type == type })
                }
            } finally {
                db.close()
            }
            val reopened = open()
            try {
                assertTrue(reopened.accountDao().getAllCategories().isEmpty())
            } finally {
                reopened.close()
            }
        } finally {
            context.deleteDatabase(file)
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
