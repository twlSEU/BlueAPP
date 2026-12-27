package com.example.blue.feature.payment

import android.content.Context
import androidx.core.content.edit
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object PaymentDiagnostics {
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
    val recent = MutableStateFlow<List<String>>(emptyList())

    // Keep only status and time in memory, never notification contents.
    fun record(status: String) {
        val line = "${LocalTime.now().format(clock)}  $status"
        recent.update { (listOf(line) + it).take(6) }
    }
}

internal fun walletDraft(key: String, postedAt: Long, match: PaymentMatch, smart: Boolean): PendingPayment {
    // A notification may be reposted with an expanded view. Different keys remain distinct bills.
    val fingerprint = UUID.nameUUIDFromBytes(
        "$VIVO_WALLET|$key|${match.source}|${match.cents}".toByteArray(),
    ).toString()
    return PendingPayment(
        id = UUID.nameUUIDFromBytes("$fingerprint|$postedAt".toByteArray()).toString(),
        source = match.source,
        cents = match.cents,
        merchant = "",
        postedAt = postedAt,
        fingerprint = fingerprint,
        categoryId = if (smart) PaymentParser.category(match.walletCategory) else "default-expense-9",
        walletCategory = match.walletCategory,
    )
}

internal fun eligibleWalletPost(postedAt: Long, enabledSince: Long, recoveryFrom: Long, now: Long) =
    enabledSince > 0 && postedAt >= enabledSince && postedAt >= recoveryFrom && postedAt > now - retention

internal object PaymentCapture {
    // Finish accepted bills even if the service instance is replaced while Room is writing.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inbox = Mutex()

    fun submit(context: Context, key: String, postedAt: Long, match: PaymentMatch, recovered: Boolean) {
        scope.launch {
            inbox.withLock { save(context, key, postedAt, match, recovered) }
        }
    }

    suspend fun clearInbox(context: Context) = inbox.withLock {
        // Move the cutoff before deleting deduplication keys. Clearing must not enable capture.
        val prefs = context.paymentPrefs()
        if (prefs.getLong(WALLET_ENABLED_SINCE, 0L) > 0L) {
            prefs.edit { putLong(WALLET_ENABLED_SINCE, System.currentTimeMillis() + 1) }
        }
        PaymentStore.dao(context).clear()
        context.cancelPaymentNotices()
    }

    private suspend fun save(context: Context, key: String, postedAt: Long, match: PaymentMatch, recovered: Boolean) {
        val prefs = context.paymentPrefs()
        fun allowed() = prefs.getLong(WALLET_ENABLED_SINCE, 0L) in 1L..postedAt
        if (!allowed()) return
        if (match.cents < prefs.getLong("minimum", 1L)) return PaymentDiagnostics.record("低于最低金额")

        try {
            val draft = walletDraft(key, postedAt, match, prefs.getBoolean("smart", true))
            // The DAO checks duplicates and inserts the draft in one transaction.
            val inserted = PaymentStore.dao(context).enqueue(draft, System.currentTimeMillis())
            if (!allowed()) return
            if (!inserted) {
                if (!recovered) PaymentDiagnostics.record("已过滤重复或过期提醒")
                return
            }
            val origin = if (recovered) "重连补查，" else ""
            if (context.showPayment(draft)) PaymentDiagnostics.record(origin + "已发送待记账提醒")
            else PaymentDiagnostics.record(origin + "已加入待记账，请检查通知权限")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            PaymentDiagnostics.record("处理失败，请检查待记账列表")
        }
    }
}
