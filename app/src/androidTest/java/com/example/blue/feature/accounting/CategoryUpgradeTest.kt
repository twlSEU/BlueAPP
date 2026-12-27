package com.example.blue.feature.accounting

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.expenseDefaults
import com.example.blue.data.incomeDefaults
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.repository.OfflineAccountRepository
import com.example.blue.model.AccountType
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryUpgradeTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun freshInstallHasExactlyEightExpensesAndFiveIncomeCategories() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.INITIAL_CATEGORIES).build()
        try {
            val repo = OfflineAccountRepository(db.accountDao(), db.expenseTopicDao())
            assertEquals(expenseDefaults.values.toList(), repo.observeCategories(AccountType.EXPENSE).first().map { it.name })
            assertEquals(incomeDefaults.values.toList(), repo.observeCategories(AccountType.INCOME).first().map { it.name })
            assertTrue(repo.observeCategoryNotices().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test fun upgradeMovesOnlyDuplicatesAndPreservesEveryTransaction() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.accountDao()
            val repo = OfflineAccountRepository(dao, db.expenseTopicDao())
            val expense = AccountType.EXPENSE
            val income = AccountType.INCOME
            val categories = listOf(
                AccountCategoryEntity("default-expense-0", "餐饮", expense, true, true, 1, 1),
                AccountCategoryEntity("dining", "餐饮美食", expense, false, true, 2, 2),
                AccountCategoryEntity("default-expense-8", "人情", expense, true, false, 3, 3),
                AccountCategoryEntity("gift", "人情往来", expense, false, true, 4, 4),
                AccountCategoryEntity("packet", "红包", income, false, true, 5, 5),
                AccountCategoryEntity("default-income-1", "奖金", income, true, true, 6, 6),
                AccountCategoryEntity("default-income-4", "报销", income, true, true, 7, 7),
                AccountCategoryEntity("default-income-5", "礼金", income, true, true, 8, 8),
                AccountCategoryEntity("not-same-type", "红包", expense, false, true, 9, 9),
                AccountCategoryEntity("custom", "餐饮美食（自定义）", expense, false, true, 10, 10),
            )
            dao.insertCategories(categories)
            val entries = categories.filter { it.name != "报销" }.mapIndexed { index, category ->
                AccountEntryEntity("a$index", LocalDate.of(2026, 12, 18), LocalTime.NOON, category.type,
                    1500L + index, "测试$index", category.id, "备注", 1, 1)
            }
            entries.forEach { dao.upsertEntry(it) }
            // The v9 and v10 ledger tables have the same schema. Remove only v10's notice table.
            val sql = db.openHelper.writableDatabase
            sql.execSQL("DROP TABLE category_notices")
            sql.beginTransaction()
            try {
                AppDatabase.MIGRATIONS.single { it.startVersion == 9 }.migrate(sql)
                sql.setTransactionSuccessful()
            } finally {
                sql.endTransaction()
            }
            val redirects = mapOf("dining" to "default-expense-0", "gift" to "default-expense-8",
                "packet" to "default-income-7")
            assertEquals(entries.map { it.copy(categoryId = redirects[it.categoryId] ?: it.categoryId) }.toSet(),
                dao.getAllEntries().toSet())
            val rows = dao.getAllCategories()
            assertEquals(13, rows.count { it.isDefault })
            assertFalse(rows.any { it.name == "报销" })
            assertEquals(setOf("奖金", "礼金"), rows.filter { it.type == income && !it.isDefault }.map { it.name }.toSet())
            assertTrue(categories.last() in rows && categories[8] in rows)
            assertFalse(sql.query("PRAGMA foreign_key_check").use { it.moveToFirst() })
            val notices = repo.observeCategoryNotices().first()
            assertEquals(setOf("餐饮美食", "人情往来", "红包"), notices.toSet())
            repo.dismissCategoryNotices(notices)
            assertTrue(repo.observeCategoryNotices().first().isEmpty())
        } finally {
            db.close()
        }
    }
}
