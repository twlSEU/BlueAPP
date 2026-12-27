package com.example.blue.feature.home

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.blue.core.navigation.AppDestination
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun cardsAndQuickActionsRemainIndependent() {
        val actions = mutableListOf<HomeActionDestination>()
        val pages = mutableListOf<AppDestination>()
        compose.setContent {
            BlueTheme(darkTheme = false) {
                HomeScreen(
                    date = LocalDate.of(2026, 12, 27),
                    metrics = HomeMetrics(1, 104, 26, 1, 1),
                    onActionClick = { actions.add(it) },
                    onFeatureClick = { pages.add(it) },
                )
            }
        }
        compose.onNodeWithText("12月27日", substring = true).assertIsDisplayed()

        fun reveal(text: String): SemanticsNodeInteraction {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
            return compose.onNodeWithText(text).assertIsDisplayed()
        }
        listOf("日记", "记账", "睡眠", "时光", "记录").forEach { reveal(it).performClick() }
        assertEquals(listOf(AppDestination.Diary, AppDestination.Accounting, AppDestination.Sleep, AppDestination.Records), pages)
        assertEquals(listOf(HomeActionDestination.TIME_EVENTS), actions)
        actions.clear()

        listOf("写日记", "记一笔", "记一晚", "去看看", "记数据").forEach { reveal(it).performClick() }
        reveal("每晚记录提醒 · 23:30").assertHasClickAction()
        reveal("导出备份").performClick()
        reveal("恢复数据").performClick()
        assertEquals(
            listOf(
                HomeActionDestination.DIARY_QUICK_ADD,
                HomeActionDestination.ACCOUNTING_QUICK_ENTRY,
                HomeActionDestination.SLEEP_QUICK_RECORD,
                HomeActionDestination.TIME_LIFE_TRACE,
                HomeActionDestination.RECORDS_OPEN,
                HomeActionDestination.BACKUP_EXPORT,
                HomeActionDestination.BACKUP_RESTORE,
            ),
            actions,
        )
        assertEquals(4, pages.size)
    }
}
