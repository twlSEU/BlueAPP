package com.example.blue.feature.payment

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class PaymentListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal companion object {
        val connected = MutableStateFlow(false)
        val diagnostic = MutableStateFlow("尚未检测到付款通知")
    }

    override fun onListenerConnected() {
        if (!remindersEnabled()) {
            requestUnbind()
            return
        }
        connected.value = true
        diagnostic.value = "监听已连接，等待付款通知"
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
        if (source != WECHAT && source != ALIPAY) return
        val notice = sbn.notification
        if (notice.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) return
        if (!connected.value || !paymentPrefs().getBoolean(source, true)) return
        val extras = notice.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        if (source == WECHAT && !title.startsWith("微信支付")) return
        val body = listOfNotNull(extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            .map { it.take(1000).toString() }.distinct().joinToString("\n")
        val posted = sbn.postTime
        val key = sbn.key
        scope.launch {
            val label = sourceLabel(source)
            try {
                val match = PaymentParser.parse(source, title, body)
                if (match == null) {
                    diagnostic.value = "$label · 未识别为明确的付款，已跳过"
                    return@launch
                }
                val prefs = paymentPrefs()
                if (match.cents < prefs.getLong("minimum", 1L)) {
                    diagnostic.value = "$label · 低于提醒金额"
                    return@launch
                }
                val dao = PaymentStore.dao(applicationContext)
                val category = if (prefs.getBoolean("smart", true)) {
                    dao.learned(match.merchant) ?: PaymentParser.category(match.merchant)
                } else "default-expense-9"
                // The notification key can contain a private tag. Persist only an opaque identifier.
                val fingerprint = UUID.nameUUIDFromBytes("$source|$key|${match.cents}|${match.merchant}".toByteArray()).toString()
                val draft = PendingPayment(
                    UUID.nameUUIDFromBytes("$fingerprint|$posted".toByteArray()).toString(),
                    source, match.cents, match.merchant, posted, fingerprint, category,
                )
                if (!remindersEnabled() || !prefs.getBoolean(source, true)) return@launch
                if (!dao.enqueue(draft, System.currentTimeMillis())) {
                    diagnostic.value = "$label · 已过滤重复或过期通知"
                    return@launch
                }
                diagnostic.value = if (remindersEnabled() && showPayment(draft)) {
                    "$label · 已加入待记账并发送提醒"
                } else "$label · 已加入待记账，请检查通知权限"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                diagnostic.value = "$label · 处理失败，请检查待记账列表"
            }
        }
    }
}
