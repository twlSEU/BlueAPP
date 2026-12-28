package com.example.blue

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.example.blue.feature.payment.PAYMENT_ACTION
import com.example.blue.feature.payment.TEST_ID
import com.example.blue.feature.payment.reconnectWalletListener
import com.example.blue.feature.payment.resumeWalletForeground
import com.example.blue.feature.reminder.NightlyAction
import com.example.blue.feature.reminder.nightlyPrefs
import com.example.blue.feature.reminder.syncNightlyReminder
import com.example.blue.feature.sleep.autoSleep
import com.example.blue.ui.theme.BlueTheme
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val nightlyRequests = Channel<NightlyAction>(Channel.BUFFERED)
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) syncNightlyReminder()
    }
    private val paymentRequests = Channel<String>(Channel.BUFFERED)
    private val recordRequests = Channel<String>(Channel.BUFFERED)

    private fun handleReminder(intent: Intent) {
        NightlyAction.entries.firstOrNull { it.action == intent.action }?.let {
            nightlyRequests.trySend(it)
            return
        }
        if (intent.action == com.example.blue.feature.reminder.RECORD_ACTION) {
            intent.data?.lastPathSegment?.takeIf { it.matches(Regex("[a-zA-Z0-9_-]{1,128}")) }?.let { recordRequests.trySend(it) }
            return
        }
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

    override fun onResume() {
        super.onResume()
        reconnectWalletListener()
        resumeWalletForeground()
        syncNightlyReminder()
        lifecycleScope.launch { autoSleep.sync() }
        lifecycleScope.launch { (application as LifeRecordApplication).container.recordRepository.syncReminders() }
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
        if (savedInstanceState == null) {
            handleReminder(intent)
            (application as LifeRecordApplication).container.diaryPhotoAnalysis.request()
        }
        val requests = paymentRequests.receiveAsFlow()
        val nightly = nightlyRequests.receiveAsFlow()
        val projects = recordRequests.receiveAsFlow()
        setContent {
            BlueTheme {
                LifeRecordApp(paymentRequests = requests, nightlyRequests = nightly, recordRequests = projects)
            }
        }
        if (Build.VERSION.SDK_INT >= 33 && intent.action == Intent.ACTION_MAIN &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !nightlyPrefs().getBoolean("requestedNotifications", false)
        ) {
            nightlyPrefs().edit { putBoolean("requestedNotifications", true) }
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
