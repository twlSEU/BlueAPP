package com.example.blue.feature.diary

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.DiaryStopWordPreferences
import com.example.blue.data.local.entity.DiaryEntity
import com.example.blue.data.local.entity.DiaryMoodIds
import com.example.blue.data.local.entity.DiaryMoodEntity
import com.example.blue.data.local.entity.DiaryWithImages
import com.example.blue.data.local.entity.selectedMoodIds
import com.example.blue.data.repository.OfflineDiaryRepository
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DiaryScreensTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val repository = OfflineDiaryRepository(db, db.diaryDao())
    private val storage = DiaryImageStorage(context)
    private val today = LocalDate.now()

    @After
    fun tearDown() = db.close()

    @Test
    fun tenMoodsStayBetweenTheTimeAndTheBodyOnNarrowScreens() {
        val diary = DiaryWithImages(
            DiaryEntity("many", today, LocalTime.NOON, "散步", 1L, 1L), emptyList(),
            moodOptions.map { DiaryMoodEntity("many", it.value) },
        )
        compose.setContent {
            BlueTheme(darkTheme = false) {
                Column(Modifier.width(300.dp)) {
                    DiaryTimelineEntry(diary, storage, {}, { _, _ -> }, {}, {})
                }
            }
        }
        val time = compose.onNodeWithText("12:00", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val body = compose.onNodeWithText("散步", useUnmergedTree = true).getUnclippedBoundsInRoot()
        moodOptions.forEach { mood ->
            val chip = compose.onNodeWithText(mood.label, useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(chip.top >= time.bottom && chip.bottom <= body.top)
        }
    }

    @Test
    fun longPressCanBeCancelledInTimelineAndConfirmedInCardView() {
        runBlocking {
            repository.saveDiary(DiaryEntity("a", today, LocalTime.NOON, "午间散步", 1L, 1L), emptyList(), emptySet())
            repository.saveDiary(DiaryEntity("b", today, LocalTime.MIDNIGHT, "清晨日记", 1L, 1L), emptyList(), emptySet())
        }
        var opened: String? = null
        compose.setContent {
            BlueTheme(darkTheme = false) {
                DiaryBrowseScreen(repository, storage, { opened = it }, {})
            }
        }
        awaitText("午间散步")
        compose.onNodeWithText("午间散步", useUnmergedTree = true).performTouchInput { longClick() }
        compose.onNodeWithText("删除这篇日记？").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        assertEquals(2, runBlocking { repository.countDiaries() })
        compose.onNodeWithContentDescription("卡片视图").performClick()
        compose.onNodeWithText("午间散步", useUnmergedTree = true).performTouchInput { longClick() }
        compose.onNodeWithText("删除").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("午间散步").fetchSemanticsNodes().isEmpty() }
        assertEquals(null, opened)
        assertEquals(1, runBlocking { repository.countDiaries() })
        compose.onNodeWithText("清晨日记").performClick()
        assertEquals("b", opened)
    }

    @Test
    fun longPressInMonthDetailDeletesOnlyAfterConfirmation() {
        runBlocking {
            repository.saveDiary(DiaryEntity("a", today, LocalTime.NOON, "月末日记", 1L, 1L), emptyList(), emptySet())
        }
        compose.setContent {
            BlueTheme(darkTheme = false) {
                DiaryMonthScreen(repository, storage, today.year, today.monthValue, {}, {}, {})
            }
        }
        awaitText("月末日记")
        compose.onNodeWithText("月末日记").performScrollTo().performTouchInput { longClick() }
        assertEquals(1, runBlocking { repository.countDiaries() })
        compose.onNodeWithText("删除").performClick()
        awaitText("这个月还没有日记。")
        assertEquals(0, runBlocking { repository.countDiaries() })
    }

    @Test
    fun yearPickerHasOnlyOneControl() {
        var selected = 0
        compose.setContent { DiaryYearBar(today.year, "年度总结") { selected = it } }
        compose.onNodeWithContentDescription("上一年").assertDoesNotExist()
        compose.onNodeWithContentDescription("下一年").assertDoesNotExist()
        compose.onNodeWithContentDescription("选择年份").performClick()
        compose.onNodeWithText("${today.year - 1}年").performClick()
        assertEquals(today.year - 1, selected)
    }

    @Test
    fun moodSelectionOnlyAppliesOnDoneAndSavesBothMoods() {
        var saved = false
        compose.setContent {
            BlueTheme(darkTheme = false) {
                DiaryEditorScreen(repository, storage, null, onSaved = { saved = true }, onBack = {})
            }
        }
        compose.onNodeWithContentDescription("选择心情").performClick()
        compose.onNodeWithText("愉快").performClick()
        compose.onNodeWithContentDescription("关闭").performClick()
        compose.onNodeWithText("愉快").assertDoesNotExist()
        compose.onNodeWithContentDescription("选择心情").performClick()
        compose.onNodeWithText("平静").performClick()
        compose.onNodeWithText("愉快").performClick()
        compose.onNodeWithText("可多选 · 已选 2 项").assertIsDisplayed()
        compose.onNodeWithText("完成").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextInput("散步")
        compose.onNodeWithText("保存").performClick()
        compose.waitUntil(5000) { saved }
        val diary = runBlocking { repository.findLatestDiaryOnDate(today) }
        assertEquals(setOf(DiaryMoodIds.CALM, DiaryMoodIds.PLEASANT), diary?.selectedMoodIds)
    }

    @Test
    fun searchFromArchiveCombinesTextAndMoodBeyondFirstPage() {
        runBlocking {
            repeat(25) { index ->
                val content = if (index < 2) "散步$index" else "日记$index"
                val moods = if (index == 0) setOf(DiaryMoodIds.CALM, DiaryMoodIds.PLEASANT) else emptySet()
                repository.saveDiary(
                    DiaryEntity("$index", today.minusDays(24L - index),
                        LocalTime.NOON, content, 1L, 1L),
                    emptyList(), moods,
                )
            }
        }
        compose.setContent {
            BlueTheme(darkTheme = false) {
                DiaryPager(repository, onWrite = {}) { page, searching, close ->
                    if (page == 1) DiaryBrowseScreen(repository, storage, {}, {}, false, searching, close)
                }
            }
        }
        compose.onNodeWithContentDescription("搜索日记").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("散步")
        awaitText("散步1")
        compose.onNodeWithContentDescription("按心情筛选").performClick()
        compose.onNode(hasText("愉快") and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("散步1").fetchSemanticsNodes().isEmpty() }
        awaitText("散步0")
        compose.onNodeWithText("共 25 篇").assertIsDisplayed()
    }

    @Test
    fun yearReviewOpensMostActiveMonth() {
        runBlocking {
            repository.saveDiary(DiaryEntity("a", today, LocalTime.NOON, "日记", 1L, 1L), emptyList(), emptySet())
        }
        val prefs = DiaryStopWordPreferences(context)
        var opened: Pair<Int, Int>? = null
        compose.setContent {
            BlueTheme(darkTheme = false) {
                DiaryYearSummaryScreen(repository, prefs, storage, { year, month -> opened = year to month }, {})
            }
        }
        awaitText("每月记录")
        compose.onNodeWithText("字数").performClick()
        compose.onNodeWithText("回看").performScrollTo().performClick()
        assertEquals(today.year to today.monthValue, opened)
    }

    private fun awaitText(value: String) {
        compose.waitUntil(5000) { compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }
}
