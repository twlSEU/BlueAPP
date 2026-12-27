package com.example.blue.feature.payment

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.blue.MainActivity
import com.example.blue.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val FOREGROUND = "wallet_foreground"
internal const val STATUS_CHANNEL = "wallet_listening"
private const val STATUS_ID = 422
private const val END = "com.example.blue.END_WALLET_FOREGROUND"
private const val RETRY = "com.example.blue.RETRY_WALLET_LISTENER"

internal fun Context.statusVisible(): Boolean {
    if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT < 26) return true
    val manager = getSystemService(NotificationManager::class.java)
    if (manager.getNotificationChannel(STATUS_CHANNEL) == null) {
        manager.createNotificationChannel(
            NotificationChannel(STATUS_CHANNEL, "钱包监听状态", NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }
    return manager.getNotificationChannel(STATUS_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

// Only the visible app may start a new session, after explicit opt-in.
internal fun Context.resumeWalletForeground() {
    if (paymentPrefs().getBoolean(FOREGROUND, false)) setWalletForeground(true)
}

internal fun Context.setWalletForeground(enabled: Boolean) {
    val service = Intent(this, WalletListeningService::class.java)
    if (!enabled || !remindersEnabled() || !accessGranted()) {
        paymentPrefs().edit { remove(FOREGROUND) }
        stopService(service)
        return
    }
    try {
        if (!statusVisible()) {
            paymentPrefs().edit { remove(FOREGROUND) }
            PaymentDiagnostics.record("请先允许应用通知和「钱包监听状态」通知")
            stopService(service)
            return
        }
        if (WalletListeningService.active.value) return
        paymentPrefs().edit { putBoolean(FOREGROUND, true) }
        ContextCompat.startForegroundService(this, service)
    } catch (_: RuntimeException) {
        paymentPrefs().edit { remove(FOREGROUND) }
        PaymentDiagnostics.record("系统未允许持续监听，请在应用内重试")
    }
}

class WalletListeningService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    internal companion object {
        private val running = MutableStateFlow(false)
        val active = running.asStateFlow()
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == END || !paymentPrefs().getBoolean(FOREGROUND, false) ||
            !remindersEnabled() || !accessGranted() || !statusVisible()
        ) {
            finishSession()
            return START_NOT_STICKY
        }
        val states = PaymentListener.connection.state
        if (!running.value) {
            try {
                startForeground(STATUS_ID, notice(states.value))
            } catch (_: RuntimeException) {
                PaymentDiagnostics.record("未能开启持续监听，已保留普通监听")
                finishSession()
                return START_NOT_STICKY
            }
            running.value = true
            // No periodic tasks. Publish only actual transitions from the listener.
            scope.launch {
                var shown = states.value
                states.collect { state ->
                    if (shown == state) return@collect
                    if (!remindersEnabled() || !accessGranted() || !statusVisible()) {
                        finishSession()
                        return@collect
                    }
                    shown = state
                    try {
                        getSystemService(NotificationManager::class.java).notify(STATUS_ID, notice(state))
                    } catch (_: SecurityException) {
                        finishSession()
                    }
                }
            }
        }
        reconnectWalletListener(manual = intent?.action == RETRY)
        return START_STICKY
    }

    private fun notice(state: ListenerState): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).apply {
            action = PAYMENT_ACTION
            data = Uri.parse("blue-payment://listener/$TEST_ID")
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }, flags)
        fun actionIntent(action: String) = PendingIntent.getService(
            this, 0, Intent(this, WalletListeningService::class.java).setAction(action), flags,
        )
        val status = when (state) {
            ListenerState.CONNECTED -> "已连接，等待 vivo 钱包记账通知"
            ListenerState.CONNECTING -> "正在连接通知服务…"
            ListenerState.DISCONNECTED, ListenerState.FAILED -> "监听已断开，可能漏掉账单"
        }
        return NotificationCompat.Builder(this, STATUS_CHANNEL)
            .setSmallIcon(R.drawable.ic_accounting)
            .setContentTitle("${getString(R.string.app_name)} · 持续监听")
            .setContentText(status).setContentIntent(open)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOngoing(true).setShowWhen(false).setSilent(true).setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .apply {
                if (state == ListenerState.DISCONNECTED || state == ListenerState.FAILED) {
                    addAction(0, "重新连接", actionIntent(RETRY))
                }
            }
            .addAction(0, "切回普通监听", actionIntent(END))
            .build()
    }

    private fun finishSession() {
        paymentPrefs().edit { remove(FOREGROUND) }
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        running.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
