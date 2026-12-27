package com.example.blue.feature.accounting

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.repository.OfflineAccountRepository
import com.example.blue.model.AccountType
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AccountingBrowseScreenTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var db: AppDatabase

    @Before
    fun openBrowse() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.INITIAL_CATEGORIES).build()
        val repository = OfflineAccountRepository(db.accountDao(), db.expenseTopicDao())
        val today = LocalDate.now()
        runBlocking {
            val categories = repository.getAllCategories()
            val expense = AccountEntryEntity(
                "lunch", today, LocalTime.NOON, AccountType.EXPENSE, 3800, "午餐",
                categories.first { it.name == "餐饮美食" }.id, null, 1, 1,
            )
            db.accountDao().upsertEntry(expense)
            db.accountDao().upsertEntry(
                expense.copy(id = "salary", type = AccountType.INCOME, categoryId = categories.first { it.name == "工资" }.id,
                    name = "本月工资", amountInCents = 850000),
            )
            db.accountDao().upsertEntry(expense.copy(id = "previous", entryDate = today.minusYears(1)))
        }
        compose.setContent {
            BlueTheme(darkTheme = false) {
                AccountingPager(initialPage = 1) {
                    AccountingBrowseScreen(repository, onAddEntry = {}, onOpenEntry = {}, onBack = {}, showTopBar = false)
                }
            }
        }
        awaitText("共 2 笔")
    }

    @After
    fun closeDatabase() {
        db.close()
    }

    @Test
    fun timePreviewIsDiscardedOnCloseAndAppliedOnConfirmation() {
        compose.onNodeWithContentDescription("筛选").performClick()
        compose.onNodeWithText("全部时间").performClick()
        awaitText("查看 3 笔账目")
        compose.onNodeWithContentDescription("关闭筛选").performClick()
        compose.onNodeWithText("共 2 笔").assertIsDisplayed()
        compose.onNodeWithContentDescription("筛选").performClick()
        compose.onNodeWithText("全部时间").performClick()
        awaitText("查看 3 笔账目")
        compose.onNodeWithText("查看 3 笔账目").performClick()
        awaitText("共 3 笔")
        awaitText("¥76.00")
    }

    @Test
    fun searchKeepsWholePeriodSummaryAndVisibilityToggle() {
        compose.onNode(hasSetTextAction()).performTextInput("工资")
        awaitText("共 1 笔")
        awaitText("¥38.00")
        compose.onNodeWithContentDescription("隐藏概览金额").performClick()
        compose.onNodeWithText("¥38.00").assertDoesNotExist()
        compose.onNodeWithContentDescription("显示概览金额").performClick()
        compose.onNodeWithText("¥38.00").assertIsDisplayed()
    }

    private fun awaitText(text: String) {
        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
