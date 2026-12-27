package com.example.blue.feature.payment

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.blue.ui.theme.BlueTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WalletConnectionStatusTest {
    @get:Rule val compose = createComposeRule()

    @Test fun retryShowsProgressAndOffersSettingsOnlyAfterFailure() {
        val status = mutableStateOf(ListenerState.DISCONNECTED)
        var retries = 0
        var settings = 0
        compose.setContent {
            BlueTheme {
                Column {
                    WalletConnectionStatus(
                        status.value,
                        retry = { retries++; status.value = ListenerState.CONNECTING },
                        settings = { settings++ },
                    )
                }
            }
        }
        compose.onNodeWithText("重新连接").assertIsDisplayed().assertIsEnabled().performClick()
        compose.onNodeWithText("正在连接", substring = true).assertIsDisplayed()
        compose.onNodeWithText("重新连接").assertDoesNotExist()
        compose.runOnIdle { status.value = ListenerState.FAILED }
        compose.onNodeWithText("打开通知使用权设置").assertIsEnabled().performClick()
        compose.onNodeWithText("重新连接").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(2, retries)
            assertEquals(1, settings)
            status.value = ListenerState.CONNECTED
        }
        compose.onNodeWithText("已连接", substring = true).assertIsDisplayed()
        compose.onNodeWithText("重新连接").assertDoesNotExist()
        compose.onNodeWithText("打开通知使用权设置").assertDoesNotExist()
    }
}
