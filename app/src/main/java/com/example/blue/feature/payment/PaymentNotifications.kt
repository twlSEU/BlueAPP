package com.example.blue.feature.payment

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.edit
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.blue.MainActivity
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import kotlinx.coroutines.*

internal const val PAYMENT_ACTION = "com.example.blue.OPEN_PAYMENT"
internal const val CHANNEL = "payment_reminders"
private const val NOTICE = 421
internal const val TEST_ID = "test"
internal const val WALLET_ENABLED_SINCE = "wallet_enabled_since"
internal const val WALLET_CONNECTED_SINCE = "wallet_connected_since"
internal fun Context.paymentPrefs() = getSharedPreferences("payment_settings", Context.MODE_PRIVATE)
internal fun Context.listenerName() = ComponentName(this, PaymentListener::class.java)
internal fun Context.remindersEnabled() =
    paymentPrefs().getLong(WALLET_ENABLED_SINCE, 0L) > 0L &&
    packageManager.getComponentEnabledSetting(listenerName()) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

internal fun Context.setRemindersEnabled(enabled: Boolean) {
    // The old listener grant did not include vivo Wallet. Require a new in-app opt-in.
    paymentPrefs().edit {
        remove(WALLET_CONNECTED_SINCE)
        if (enabled) putLong(WALLET_ENABLED_SINCE, System.currentTimeMillis())
        else remove(WALLET_ENABLED_SINCE)
    }
    packageManager.setComponentEnabledSetting(
        listenerName(),
        if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )
    if (enabled) {
        reconnectWalletListener(manual = true)
    } else {
        setWalletForeground(false)
        PaymentListener.connection.stop()
        cancelPaymentNotices()
    }
}

internal fun Context.createPaymentChannel() {
    if (Build.VERSION.SDK_INT >= 26) {
        val channel = NotificationChannel(CHANNEL, "付款记账提醒", NotificationManager.IMPORTANCE_LOW).apply {
            description = "根据 vivo 钱包的单笔自动记账通知生成待确认提醒"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

internal fun Context.canNotify(): Boolean {
    if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return false
    return Build.VERSION.SDK_INT < 26 ||
        getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

internal fun Context.cancelPayment(id: String) = getSystemService(NotificationManager::class.java).cancel(id, NOTICE)

internal fun Context.cancelPaymentNotices() {
    getSystemService(NotificationManager::class.java).activeNotifications
        .filter { it.id == NOTICE }.forEach { cancelPayment(it.tag) }
}

internal fun Context.showPayment(payment: PendingPayment? = null): Boolean {
    createPaymentChannel()
    if (!canNotify() || (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
    ) return false
    val id = payment?.id ?: TEST_ID
    val uri = Uri.Builder().scheme("blue-payment").authority("draft").appendPath(id).build()
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).apply {
        action = PAYMENT_ACTION
        data = uri
        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }, flags)
    val prefs = paymentPrefs()
    val title = if (payment == null) "付款记账提醒 · 测试" else sourceLabel(payment.source) + " · 待记账"
    val body = when {
        payment == null -> "通知可以正常显示，测试不会生成账目"
        !prefs.getBoolean("details", true) -> "收到钱包账单，点此核对记账"
        else -> listOf("¥" + AmountUtils.formatCents(payment.cents), payment.walletCategory)
            .filter { it.isNotBlank() }.joinToString("  ")
    }
    val builder = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_accounting).setContentTitle(title).setContentText(body)
        .setAutoCancel(true).setContentIntent(open).setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setVisibility(if (prefs.getBoolean("private", true)) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PUBLIC)
        .setTimeoutAfter(retention)
    if (payment != null) {
        val ignore = PendingIntent.getBroadcast(this, 0,
            Intent(this, IgnorePaymentReceiver::class.java).setData(uri), flags)
        builder.addAction(0, "核对记账", open).addAction(0, "忽略", ignore)
    }
    getSystemService(NotificationManager::class.java).notify(id, NOTICE, builder.build())
    return true
}

class IgnorePaymentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.lastPathSegment ?: return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PaymentStore.dao(context).dismiss(id)
                context.cancelPayment(id)
            } catch (_: Exception) {
                // Leave the reminder available for retry if local storage is unavailable.
            } finally {
                result.finish()
            }
        }
    }
}
