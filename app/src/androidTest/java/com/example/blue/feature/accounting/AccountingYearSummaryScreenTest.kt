package com.example.blue.feature.accounting

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
import org.junit.Rule
import org.junit.Test

class AccountingYearSummaryScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun trendIsAdditionalAndExistingAnnualCardsRemainReachable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.INITIAL_CATEGORIES).build()
        try {
            val repo = OfflineAccountRepository(db.accountDao(), db.expenseTopicDao())
            val today = LocalDate.now()
            runBlocking {
                val categories = repo.getAllCategories()
                val lunch = AccountEntryEntity(
                    "expense", today, LocalTime.NOON, AccountType.EXPENSE, 3800, "午餐",
                    categories.first { it.name == "餐饮美食" }.id, null, 0, 0,
                )
                db.accountDao().upsertEntry(lunch)
                db.accountDao().upsertEntry(
                    lunch.copy(id = "income", type = AccountType.INCOME, name = "工资",
                        amountInCents = 10000, categoryId = categories.first { it.name == "工资" }.id),
                )
            }
            compose.setContent {
                BlueTheme(darkTheme = false) {
                    AccountingYearSummaryScreen(repo, onBack = {}, showTopBar = false)
                }
            }
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("年度结余").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("¥62.00").assertIsDisplayed()
            compose.onNodeWithContentDescription("隐藏概览金额").performClick()
            compose.onNodeWithContentDescription("显示概览金额").performClick()
            compose.onNodeWithText("收支趋势").assertIsDisplayed()
            compose.onAllNodesWithText("查看全部")[0].performScrollTo().performClick()
            compose.onNodeWithText("支出分类占比").assertIsDisplayed()
            compose.onNodeWithContentDescription("关闭分类明细").performClick()
            val list = compose.onAllNodes(hasScrollToIndexAction())[0]
            for (name in listOf("支出构成", "收入构成", "每月收支", "年度亮点", "记录概览", "专题账单")) {
                list.performScrollToNode(hasText(name))
                compose.onNodeWithText(name).assertIsDisplayed()
            }
            list.performScrollToIndex(0)
            compose.onNodeWithText("${today.year}年").performClick()
            compose.onNodeWithText("${today.year - 1}年").performClick()
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("${today.year - 1}年还没有账目").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("专题账单").assertExists()
        } finally {
            db.close()
        }
    }
}
