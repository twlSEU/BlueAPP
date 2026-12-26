package com.example.blue.feature.accounting

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AccountingCalendarScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun dateSelectionUpdatesDetailsAndNewEntryDate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val today = LocalDate.now()
        val day = LocalDate.of(today.year - 1, 12, 26)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = OfflineAccountRepository(db.accountDao(), db.expenseTopicDao())
            runBlocking {
                repo.ensureDefaultCategories()
                val food = repo.getAllCategories().first { it.name == "餐饮" }
                val lunch = AccountEntryEntity(
                    "lunch", day, LocalTime.NOON, AccountType.EXPENSE, 3800, "午餐", food.id, null, 1, 1,
                )
                db.accountDao().upsertEntry(lunch)
                db.accountDao().upsertEntry(lunch.copy(id = "tea", name = "下午茶", amountInCents = 1500))
            }
            var added: LocalDate? = null
            compose.setContent {
                BlueTheme(darkTheme = false) {
                    AccountingCalendarScreen(repo, { added = it }, {}, {}, {}, {})
                }
            }
            compose.onNodeWithText("支出日历").assertIsDisplayed()
            compose.onNodeWithText("少").assertIsDisplayed()
            compose.onNodeWithText("多").assertIsDisplayed()
            compose.onNodeWithText("${today.year}年${today.monthValue}月").performClick()
            compose.onNodeWithText("付款记账提醒").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("上一年").performScrollTo().performClick()
            compose.onNodeWithText("12月").performScrollTo().performClick()
            compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodesWithText("53.00", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("${day.year}年12月26日，支出53.00元").performClick()
            compose.onNodeWithText("支出 ¥53.00").assertExists()
            compose.onNodeWithContentDescription("${day.year}年12月25日").performClick()
            compose.onNodeWithText("当天暂无账目").assertExists()
            compose.onNodeWithContentDescription("新增账目").performClick()
            assertEquals(day.minusDays(1), added)
        } finally {
            db.close()
        }
    }
}
