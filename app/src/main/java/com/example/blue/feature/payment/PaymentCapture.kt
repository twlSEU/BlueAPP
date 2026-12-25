package com.example.blue.feature.payment

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val ENHANCED = "enhanced"
internal const val NOTIFICATIONS = "listen_notifications"
internal const val PACKETS = "wechat_sent_packets"

internal fun SharedPreferences.watches(source: String) =
    source in paymentSources && getBoolean(source, source != TAOBAO)

internal enum class CaptureChannel(val label: String, val key: String) {
    NOTICE("通知", NOTIFICATIONS), PAGE("页面", ENHANCED)
}

internal object PaymentDiagnostics {
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
    val recent = MutableStateFlow<List<String>>(emptyList())

    // Only fixed status messages and app labels. Do not retain receipts or node text here.
    fun record(source: String, channel: CaptureChannel, status: String) {
        val line = "${LocalTime.now().format(clock)}  ${sourceLabel(source)} · ${channel.label} · $status"
        recent.update { (listOf(line) + it).take(6) }
    }
}

internal data class ReceiptSignal(
    val source: String,
    val channel: CaptureChannel,
    val time: Long,
    val cents: Long,
    val merchant: String,
) {
    fun samePayment(other: ReceiptSignal): Boolean {
        if (cents != other.cents || kotlin.math.abs(time - other.time) > 10_000L) return false
        if (source == other.source && channel == other.channel) return false
        // Taobao can return from an Alipay checkout. Never combine WeChat with either.
        if ((source == WECHAT) != (other.source == WECHAT)) return false
        if ((merchant == "微信红包") != (other.merchant == "微信红包")) return false
        return merchant == other.merchant || merchant.isBlank() || other.merchant.isBlank() ||
            (source != other.source && (merchant == "淘宝购物" || other.merchant == "淘宝购物"))
    }
}

internal object PaymentCapture {
    private val lock = Mutex()
    private val recent = mutableListOf<ReceiptSignal>()

    suspend fun submit(
        context: Context,
        source: String,
        channel: CaptureChannel,
        eventKey: String,
        time: Long,
        match: PaymentMatch,
    ) {
        fun status(message: String) = PaymentDiagnostics.record(source, channel, message)
        val prefs = context.paymentPrefs()
        fun allowed() = context.remindersEnabled() && prefs.watches(source) &&
            prefs.getBoolean(channel.key, channel == CaptureChannel.NOTICE) &&
            (match.merchant != "微信红包" || prefs.getBoolean(PACKETS, false))
        try {
            lock.withLock {
                if (!allowed()) return
                if (match.cents < prefs.getLong("minimum", 1L)) return status("低于最低金额")
                val now = System.currentTimeMillis()
                val signal = ReceiptSignal(source, channel, time, match.cents, match.merchant)
                recent.removeAll { it.time < now - 10_000L }
                if (recent.any { it.samePayment(signal) }) return status("已合并重复付款")
                val dao = PaymentStore.dao(context)
                val category = if (prefs.getBoolean("smart", true)) {
                    dao.learned(match.merchant) ?: PaymentParser.category(match.merchant)
                } else "default-expense-9"
                val fingerprint = UUID.nameUUIDFromBytes(
                    "$source|$eventKey|${match.cents}|${match.merchant}".toByteArray(),
                ).toString()
                val draft = PendingPayment(
                    UUID.nameUUIDFromBytes("$fingerprint|$time".toByteArray()).toString(),
                    source, match.cents, match.merchant, time, fingerprint, category,
                )
                if (!allowed()) return
                if (!dao.enqueue(draft, now)) return status("已过滤重复或过期提醒")
                recent.add(signal)
                if (recent.size > 24) recent.removeAt(0)
                if (allowed() && context.showPayment(draft)) status("已发送提醒")
                else status("已加入待记账，请检查通知权限")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            status("处理失败，请检查待记账列表")
        }
    }
}
