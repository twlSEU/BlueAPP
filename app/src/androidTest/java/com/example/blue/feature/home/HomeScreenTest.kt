package com.example.blue.feature.home

import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.blue.core.navigation.AppDestination
import com.example.blue.feature.backup.BackupAction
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

        compose.onNodeWithContentDescription("设置").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf(AppDestination.Settings), pages)
        pages.clear()

        fun reveal(text: String): SemanticsNodeInteraction {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
            return compose.onNodeWithText(text).assertIsDisplayed()
        }
        listOf("日记", "记账", "睡眠", "时光", "记录").forEach { reveal(it).performClick() }
        assertEquals(listOf(AppDestination.Diary, AppDestination.Accounting, AppDestination.Sleep, AppDestination.Records), pages)
        assertEquals(listOf(HomeActionDestination.TIME_EVENTS), actions)
        actions.clear()

        listOf("写日记", "记一笔", "记一晚", "去看看", "记数据").forEach { reveal(it).performClick() }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
        for (title in listOf("每晚记录提醒", "自动记录睡眠", "导出备份", "恢复数据", "自动记账设置")) {
            compose.onNodeWithText(title, substring = true).assertDoesNotExist()
        }
        assertEquals(
            listOf(
                HomeActionDestination.DIARY_QUICK_ADD,
                HomeActionDestination.ACCOUNTING_QUICK_ENTRY,
                HomeActionDestination.SLEEP_QUICK_RECORD,
                HomeActionDestination.TIME_LIFE_TRACE,
                HomeActionDestination.RECORDS_OPEN,
            ),
            actions,
        )
        assertEquals(4, pages.size)
    }

    @Test
    fun sleepCardIsOneAccessibleSwitchAndCanBeDisabled() {
        val enabled = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            BlueTheme(darkTheme = false) {
                SettingsContent(
                    "已开启", "已连接", 0, {}, {}, {}, {},
                    sleep = AutoSleepStatus(enabled = enabled.value, exact = false),
                    onToggleSleep = { enabled.value = !enabled.value },
                )
            }
        }
        val toggle = compose.onNodeWithText("自动记录睡眠")
        toggle.performScrollTo().assertIsDisplayed().assertIsOff().assertHeightIsAtLeast(48.dp).performClick()
        toggle.assertIsOn()
        compose.onNodeWithText("允许准时记录").assertHasClickAction()
        compose.onAllNodes(isToggleable()).assertCountEquals(1)
        toggle.performClick().assertIsOff()
        compose.onNodeWithText("允许准时记录").assertDoesNotExist()
    }

    @Test
    fun settingsShowStatusAndDispatchEachActionOnce() {
        val events = mutableListOf<String>()
        compose.setContent {
            BlueTheme(darkTheme = false) {
                SettingsContent(
                    reminderStatus = "允许准时提醒", paymentStatus = "已连接", pendingCount = 2,
                    onBack = { events.add("back") },
                    onOpenReminder = { events.add("reminder") },
                    onOpenPayments = { events.add("payments") },
                    onBackup = { events.add(it.name) },
                )
            }
        }
        compose.onNodeWithText("允许准时提醒").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("待记账 2 笔", substring = true).performScrollTo().assertIsDisplayed()
        for (title in listOf("每晚记录提醒", "自动记账设置", "导出备份", "恢复数据")) {
            compose.onNodeWithText(title).performScrollTo().assertIsDisplayed().performClick()
        }
        compose.onNodeWithContentDescription("返回").performClick()
        assertEquals(listOf("reminder", "payments", BackupAction.EXPORT.name, BackupAction.RESTORE.name, "back"), events)
    }
}
