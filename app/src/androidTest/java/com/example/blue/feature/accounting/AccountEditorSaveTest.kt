package com.example.blue.feature.accounting

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.repository.OfflineAccountRepository
import com.example.blue.feature.payment.PendingPayment
import com.example.blue.model.AccountType
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AccountEditorSaveTest {
    @get:Rule val compose = createComposeRule()
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java,
    ).addCallback(AppDatabase.INITIAL_CATEGORIES).build()
    private val repo = OfflineAccountRepository(db.accountDao(), db.expenseTopicDao())
    private val messages = CopyOnWriteArrayList<String>()
    private val saved = AtomicInteger()

    @After fun close() = db.close()

    private fun editor(entryId: String? = null, payment: PendingPayment? = null) {
        compose.setContent {
            BlueTheme(darkTheme = false) {
                AccountEditorScreen(
                    repository = repo, entryId = entryId, payment = payment,
                    confirmPayment = if (payment == null) null else { entry -> repo.insertPaymentEntry(entry) },
                    onManageCategories = {}, onBack = {},
                    onShowMessage = { text, error -> if (error) messages.add(text) },
                    onSaved = { saved.incrementAndGet() },
                )
            }
        }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun enterDetails() {
        compose.onNodeWithContentDescription("金额，单位元").performTextInput("28.60")
        compose.onNodeWithContentDescription("账目名称").performTextInput("测试账目")
    }

    private fun saveAndRead(): AccountEntryEntity {
        compose.onNodeWithText("保存账目").performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("保存账目").fetchSemanticsNodes()
            saved.get() > 0 || messages.isNotEmpty()
        }
        assertTrue("保存失败 $messages", messages.isEmpty())
        assertEquals(1, saved.get())
        return runBlocking { db.accountDao().getAllEntries().single() }
    }

    @Test fun selectedExpenseIsSavedAfterCategoriesLoad() {
        editor()
        waitForText("交通出行")
        enterDetails()
        compose.onNodeWithText("交通出行").performScrollTo().performClick().assertIsSelected()
        val entry = saveAndRead()
        assertEquals("default-expense-1", entry.categoryId)
        assertEquals(AccountType.EXPENSE, entry.type)
        assertEquals(2860L, entry.amountInCents)
        assertEquals("测试账目", entry.name)
    }

    @Test fun switchingToIncomeSavesTheSelectedIncomeCategory() {
        editor()
        waitForText("餐饮美食")
        enterDetails()
        compose.onNodeWithText("收入").performScrollTo().performClick()
        waitForText("红包")
        compose.onNodeWithText("红包").performScrollTo().performClick().assertIsSelected()
        val entry = saveAndRead()
        assertEquals(AccountType.INCOME, entry.type)
        assertEquals("default-income-7", entry.categoryId)
    }

    @Test fun newCustomCategoryFromTheDropdownIsSaved() {
        editor()
        waitForText("餐饮美食")
        runBlocking {
            repo.saveCategory(AccountCategoryEntity("trip", "旅行", AccountType.EXPENSE, false, true, 1, 1))
        }
        enterDetails()
        compose.onNodeWithText("展开").performScrollTo().performClick()
        waitForText("旅行")
        compose.onNodeWithText("旅行").performScrollTo().performClick()
        assertEquals("trip", saveAndRead().categoryId)
    }

    @Test fun unchangedDefaultCategoryCanBeSaved() {
        editor()
        waitForText("餐饮美食")
        enterDetails()
        compose.onNodeWithText("餐饮美食").assertIsSelected()
        assertEquals("default-expense-0", saveAndRead().categoryId)
    }

    @Test fun editKeepsTheEntryIdAndSavesTheNewSelection() {
        val original = AccountEntryEntity(
            "original", LocalDate.of(2026, 1, 2), LocalTime.NOON, AccountType.INCOME,
            1500L, "旧账", "default-income-0", null, 1L, 1L,
        )
        runBlocking { repo.saveEntry(original) }
        editor(entryId = original.id)
        waitForText("工资")
        compose.onNodeWithText("工资").assertIsSelected()
        compose.onNodeWithText("兼职").performScrollTo().performClick().assertIsSelected()
        val entry = saveAndRead()
        assertEquals(original.copy(categoryId = "default-income-2", updatedAt = entry.updatedAt), entry)
    }

    @Test fun walletConfirmationSavesShortNameAndFullNote() {
        val payment = PendingPayment(
            "wallet", "支付宝", 1230, "", System.currentTimeMillis(), "test", "default-expense-5", "医疗",
        )
        editor(payment = payment)
        waitForText("餐饮美食")
        val entry = saveAndRead()
        assertEquals("医疗", entry.name)
        assertEquals("vivo 钱包 · 支付宝 · 医疗", entry.note)
        assertEquals(payment.categoryId, entry.categoryId)
    }

    @Test fun walletConfirmationUsesTheChangedCategory() {
        val payment = PendingPayment(
            "wallet", "com.vivo.wallet", 1230, "测试", System.currentTimeMillis(), "test", "default-expense-9",
        )
        editor(payment = payment)
        waitForText("其他支出")
        compose.onNodeWithText("生活日用").performScrollTo().performClick().assertIsSelected()
        val entry = saveAndRead()
        assertEquals(payment.id, entry.id)
        assertEquals("测试", entry.name)
        assertEquals("vivo 钱包", entry.note)
        assertEquals("default-expense-2", entry.categoryId)
    }

    @Test fun missingCategoriesStillPreventSaving() {
        runBlocking { db.accountDao().clearAllCategories() }
        editor()
        enterDetails()
        compose.onNodeWithText("保存账目").performClick()
        compose.waitForIdle()
        assertEquals(listOf("请选择分类"), messages)
        assertEquals(0, saved.get())
        assertTrue(runBlocking { db.accountDao().getAllEntries().isEmpty() })
    }
}
