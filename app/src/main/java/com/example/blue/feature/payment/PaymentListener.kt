package com.example.blue.feature.payment

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class PaymentListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal companion object {
        val connected = MutableStateFlow(false)
    }

    override fun onListenerConnected() {
        if (!remindersEnabled()) {
            requestUnbind()
            return
        }
        connected.value = true
    }

    override fun onListenerDisconnected() {
        connected.value = false
    }

    override fun onDestroy() {
        connected.value = false
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val source = sbn.packageName
        if (source !in paymentSources || !connected.value) return
        val prefs = paymentPrefs()
        if (!prefs.getBoolean(NOTIFICATIONS, true) || !prefs.watches(source)) return
        val notice = sbn.notification
        if (notice.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) return
        val extras = notice.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val packets = prefs.getBoolean(PACKETS, false)
        if (source == WECHAT && !title.startsWith("微信支付") && !(packets && title == "微信红包")) return
        val body = listOfNotNull(extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            .map { it.take(1000).toString() }.distinct().joinToString("\n")
        val posted = sbn.postTime
        val key = sbn.key
        scope.launch {
            val match = PaymentParser.parse(source, title, body, packets)
            if (match != null) {
                PaymentCapture.submit(applicationContext, source, CaptureChannel.NOTICE, key, posted, match)
            } else {
                PaymentDiagnostics.record(source, CaptureChannel.NOTICE, "未匹配明确付款和金额")
            }
        }
    }
}
