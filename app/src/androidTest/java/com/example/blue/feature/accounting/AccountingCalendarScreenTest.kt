package com.example.blue.feature.accounting

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.repository.OfflineAccountRepository
import com.example.blue.model.AccountType
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AccountingCalendarScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun tapEditsAndLongPressDeletesOnlyTheConfirmedEntry() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.INITIAL_CATEGORIES).build()
        val today = LocalDate.now()
        try {
            val repo = OfflineAccountRepository(db.accountDao(), db.expenseTopicDao())
            runBlocking {
                val food = repo.getAllCategories().first { it.name == "餐饮美食" }
                val meal = AccountEntryEntity(
                    "meal", today, LocalTime.NOON, AccountType.EXPENSE, 3800, "午餐", food.id, null, 1, 1,
                )
                db.accountDao().upsertEntry(meal)
                db.accountDao().upsertEntry(meal.copy(id = "tea", name = "下午茶", amountInCents = 1500))
            }
            val edits = mutableListOf<String>()
            compose.setContent {
                BlueTheme(darkTheme = false) {
                    AccountingCalendarScreen(repo, {}, { edits.add(it) }, {}, {})
                }
            }
            fun awaitText(text: String) = compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            }
            awaitText("¥53.00")
            val list = compose.onNode(hasScrollToIndexAction())
            list.performScrollToNode(hasText("午餐"))
            val meal = compose.onNodeWithText("午餐").performScrollTo()
            meal.performClick()
            meal.performTouchInput { longClick() }
            compose.onNodeWithText("删除账目？").assertIsDisplayed()
            compose.onNodeWithText("“午餐” · 支出 ¥38.00", substring = true).assertIsDisplayed()
            compose.onNodeWithText("取消").performClick()
            assertEquals(2, runBlocking { repo.observeEntriesForDate(today).first().size })

            meal.performTouchInput { longClick() }
            compose.onNodeWithText("删除").performClick()
            awaitText("支出 ¥15.00")
            assertEquals(listOf("meal"), edits)
            assertEquals("tea", runBlocking { repo.observeEntriesForDate(today).first().single().entry.id })
            list.performScrollToNode(hasText("¥15.00"))
            compose.onNodeWithText("¥15.00").assertIsDisplayed()

            list.performScrollToNode(hasText("下午茶"))
            compose.onNodeWithText("下午茶").performSemanticsAction(SemanticsActions.OnLongClick)
            compose.onNodeWithText("删除").performClick()
            awaitText("当天暂无账目")
            assertEquals(0, runBlocking { repo.observeEntriesForDate(today).first().size })
        } finally {
            db.close()
        }
    }

    @Test
    fun dateSelectionUpdatesDetailsAndNewEntryDate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val today = LocalDate.now()
        val day = LocalDate.of(today.year - 1, 12, 26)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.INITIAL_CATEGORIES).build()
        try {
            val repo = OfflineAccountRepository(db.accountDao(), db.expenseTopicDao())
            runBlocking {
                val food = repo.getAllCategories().first { it.name == "餐饮美食" }
                val lunch = AccountEntryEntity(
                    "lunch", day, LocalTime.NOON, AccountType.EXPENSE, 3800, "午餐", food.id, null, 1, 1,
                )
                db.accountDao().upsertEntry(lunch)
                db.accountDao().upsertEntry(lunch.copy(id = "tea", name = "下午茶", amountInCents = 1500))
            }
            var added: LocalDate? = null
            compose.setContent {
                BlueTheme(darkTheme = false) {
                    AccountingCalendarScreen(repo, { added = it }, {}, {}, {})
                }
            }
            compose.onNodeWithText("支出日历").assertIsDisplayed()
            compose.onNodeWithText("少").assertIsDisplayed()
            compose.onNodeWithText("多").assertIsDisplayed()
            compose.onNodeWithText("${today.year}年${today.monthValue}月").performClick()
            compose.onNodeWithText("按年查看").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("付款记账提醒").assertDoesNotExist()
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
