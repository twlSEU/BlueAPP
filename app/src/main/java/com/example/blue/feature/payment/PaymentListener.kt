package com.example.blue.feature.payment

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import kotlinx.coroutines.*

internal fun Context.accessGranted(): Boolean = try {
    if (Build.VERSION.SDK_INT >= 27) {
        getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listenerName())
    } else packageName in NotificationManagerCompat.getEnabledListenerPackages(this)
} catch (_: SecurityException) {
    false
}

private class WalletListenerBinding(private val app: Context) : ListenerBinding {
    override fun allowed() = app.remindersEnabled() && app.accessGranted()
    override val supportsReset get() = Build.VERSION.SDK_INT >= 34

    override fun request(reset: Boolean) {
        val name = app.listenerName()
        // A granted but dead listener can already be marked enabled. Clear only our own
        // binding, then immediately request it again without changing notification access.
        if (reset && Build.VERSION.SDK_INT >= 34) NotificationListenerService.requestUnbind(name)
        NotificationListenerService.requestRebind(name)
    }
}

internal fun Context.reconnectWalletListener(manual: Boolean = false) {
    PaymentListener.connection.recover(WalletListenerBinding(applicationContext), manual)
}

class PaymentListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val token = Any()

    internal companion object {
        val connection = ListenerRecovery(
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            SystemClock::elapsedRealtime,
        )
    }

    override fun onListenerConnected() {
        if (!remindersEnabled()) {
            requestUnbind()
            return
        }
        connection.connected(token)
        val prefs = paymentPrefs()
        val from = prefs.getLong(WALLET_CONNECTED_SINCE, 0L)
        if (from == 0L) {
            // Establish the boundary on first connection. Never import pre-existing notices.
            prefs.edit { putLong(WALLET_CONNECTED_SINCE, System.currentTimeMillis()) }
            return
        }
        // One snapshot per reconnection. Discard unrelated apps before inspecting any content.
        scope.launch(Dispatchers.Main.immediate) {
            val wallet = withContext(Dispatchers.IO) {
                try {
                    activeNotifications.orEmpty().filter { it.packageName == VIVO_WALLET }
                } catch (_: RuntimeException) {
                    null
                }
            }
            if (!connection.isConnected(token)) return@launch
            if (wallet == null) {
                PaymentDiagnostics.record("未能补查通知栏，仍可接收新通知")
                return@launch
            }
            wallet.forEach { readBill(it, from) }
        }
    }

    override fun onListenerDisconnected() {
        connection.disconnected(token, WalletListenerBinding(applicationContext))
    }

    override fun onDestroy() {
        connection.disconnected(token, WalletListenerBinding(applicationContext))
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        readBill(sbn, 0L)
    }

    private fun readBill(sbn: StatusBarNotification, recoveryFrom: Long) {
        // Android delivers notifications for all apps. Reject other packages before reading extras.
        if (sbn.packageName != VIVO_WALLET || !connection.isConnected(token)) return
        val notification = sbn.notification
        if (notification.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) return
        val postedAt = sbn.postTime
        val since = paymentPrefs().getLong(WALLET_ENABLED_SINCE, 0L)
        if (!eligibleWalletPost(postedAt, since, recoveryFrom, System.currentTimeMillis())) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        if (!PaymentParser.isWalletTitle(title)) return
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val expanded = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val match = PaymentParser.parseNotice(sbn.packageName, title, text, expanded)
        if (match == null) {
            PaymentDiagnostics.record("钱包账单内容不完整或不支持")
            return
        }
        val key = sbn.key
        PaymentCapture.submit(applicationContext, key, postedAt, match, recovered = recoveryFrom > 0L)
    }
}
