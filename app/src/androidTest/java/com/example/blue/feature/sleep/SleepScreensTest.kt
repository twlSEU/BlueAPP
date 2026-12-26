package com.example.blue.feature.sleep

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.repository.OfflineSleepRepository
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SleepScreensTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val repository = OfflineSleepRepository(db, db.sleepRecordDao())
    private val today = LocalDate.now()
    private val record = SleepRecordEntity(
        "test", today, today.atTime(LocalTime.of(23, 15)), null, SleepSource.MANUAL,
        false, "晚上散步", 0L, 0L,
    )

    @Before fun seed() = runBlocking { repository.saveRecord(record) }
    @After fun close() = db.close()

    @Test
    fun twoTabsAndSummaryCalendarConfirmDeletion() {
        compose.setContent {
            BlueTheme(darkTheme = false) {
                SleepPager { page ->
                    if (page == 0) SleepArchiveYearScreen(repository, { _, _ -> }, {}, showTopBar = false)
                    else SleepSummaryScreen(repository, {}, {}, showTopBar = false)
                }
            }
        }
        compose.onNodeWithText("年月").assertIsDisplayed()
        compose.onNodeWithText("浏览").assertDoesNotExist()
        compose.onNodeWithText("总结").performClick()
        awaitText("入睡日历")
        val date = "${today.year}年${today.monthValue}月${today.dayOfMonth}日"
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription(date))
        compose.onNodeWithContentDescription(date).performTouchInput { longClick() }
        compose.onNodeWithText("删除这条睡眠记录？").assertIsDisplayed()
        compose.onNodeWithText("删除").performClick()
        awaitText("这个月还没有记录，轻点日期即可补记。")
        assertNull(runBlocking { repository.getRecord(today) })
    }

    @Test
    fun monthListLongPressCanBeCancelledAndTapStillEdits() {
        var selected: LocalDate? = null
        compose.setContent {
            BlueTheme(darkTheme = false) {
                SleepArchiveMonthScreen(repository, today.year, today.monthValue, { selected = it }, {})
            }
        }
        awaitText("晚上散步")
        compose.onNodeWithText("晚上散步").performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("取消").performClick()
        assertNull(selected)
        assertEquals(record.id, runBlocking { repository.getRecord(today) }?.id)
        compose.onNodeWithText("晚上散步").performClick()
        assertEquals(today, selected)
    }

    @Test
    fun existingRecordOpensWithoutDeleteButton() {
        compose.setContent {
            BlueTheme(darkTheme = false) {
                SleepEditorScreen(repository, SleepTimeEstimator(context), today, {}, { _, _ -> }, {}, {})
            }
        }
        awaitText("编辑睡眠")
        compose.onNodeWithText("删除").assertDoesNotExist()
        compose.onNodeWithText("保存").assertIsDisplayed()
    }

    private fun awaitText(text: String) {
        compose.waitUntil(5000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
