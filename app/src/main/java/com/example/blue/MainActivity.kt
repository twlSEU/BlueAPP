package com.example.blue

import android.content.Intent
import com.example.blue.feature.payment.PAYMENT_ACTION
import com.example.blue.feature.payment.TEST_ID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import java.util.UUID
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.blue.ui.theme.BlueTheme

class MainActivity : ComponentActivity() {
    private val paymentRequests = Channel<String>(Channel.BUFFERED)

    private fun handleReminder(intent: Intent) {
        if (intent.action != PAYMENT_ACTION) return
        val id = intent.data?.lastPathSegment ?: return
        if (id == TEST_ID || runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)) {
            paymentRequests.trySend(id)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleReminder(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.argb(0xE6, 0xE0, 0xEB, 0xF5),
                darkScrim = Color.argb(0xE6, 0x10, 0x18, 0x20),
            ),
        )
        if (savedInstanceState == null) handleReminder(intent)
        val requests = paymentRequests.receiveAsFlow()
        setContent {
            BlueTheme {
                LifeRecordApp(paymentRequests = requests)
            }
        }
    }
}
