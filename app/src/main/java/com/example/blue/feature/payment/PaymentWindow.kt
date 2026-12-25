package com.example.blue.feature.payment

internal enum class PageServiceStatus(val label: String) {
    DISCONNECTED("未连接"),
    CONNECTING("系统已连接，正在配置"),
    REMINDERS_OFF("付款记账提醒未开启"),
    ENHANCED_OFF("增强识别未开启"),
    NO_SOURCES("未选择支付应用"),
    ACTIVE("已连接"),
    CONFIG_FAILED("服务配置失败"),
}

internal fun pageServiceStatus(reminders: Boolean, enhanced: Boolean, hasSources: Boolean) = when {
    !reminders -> PageServiceStatus.REMINDERS_OFF
    !enhanced -> PageServiceStatus.ENHANCED_OFF
    !hasSources -> PageServiceStatus.NO_SOURCES
    else -> PageServiceStatus.ACTIVE
}

internal const val WINDOW_MS = 3_000L
internal const val NODE_LIMIT = 100

// Activity names vary between app versions. Unknown windows, chats and generic browsers are skipped.
internal fun paymentWindow(source: String, className: String, packets: Boolean): Boolean {
    val name = className.substringAfterLast('.').lowercase()
    if (listOf("chat", "password", "pwd", "keyboard", "history", "detail", "refund", "login", "verify")
            .any { it in name }) return false
    return when (source) {
        WECHAT -> "walletpay" in name || "walletorderinfo" in name || "payresult" in name ||
            (packets && "luckymoney" in name && ("result" in name || "send" in name))
        ALIPAY -> "payresult" in name || "paysuccess" in name || "cashier" in name || "mspcontainer" in name
        TAOBAO -> "payresult" in name || "paysuccess" in name || "orderpay" in name || "cashier" in name
        else -> false
    }
}

internal class PaymentWindow(val source: String, val id: Int, val started: Long) {
    var attempts = 0
        private set
    private var lastRead = started - 300L

    fun canRead(now: Long): Boolean {
        if (attempts >= 3 || now - started !in 0L until WINDOW_MS || now - lastRead < 300L) return false
        lastRead = now
        attempts++
        return true
    }
}
