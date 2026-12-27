package com.example.blue.feature.payment

import com.example.blue.core.util.AmountUtils

internal const val VIVO_WALLET = "com.vivo.wallet"

// Older pending drafts stored package names. New ones store the source printed by Wallet.
internal fun sourceLabel(source: String) = when (source) {
    "com.tencent.mm" -> "微信支付"
    "com.eg.android.AlipayGphone" -> "支付宝"
    "com.taobao.taobao" -> "淘宝"
    VIVO_WALLET -> "vivo 钱包"
    else -> source
}

// Wallet's category is neither a merchant name nor proof of the direction of a payment.
internal data class PaymentMatch(val cents: Long, val source: String, val walletCategory: String)

internal object PaymentParser {
    private val titlePattern = Regex("""来自(\p{L}[\p{L}0-9 ]{0,19})的账单已自动记账""")
    private const val NUMBER = """(?:0|[1-9][0-9]*|[1-9][0-9]{0,2}(?:,[0-9]{3})+)(?:\.[0-9]{1,2})?"""
    private val billPattern = Regex(
        """金额\s*[:：]?\s*[￥¥]?\s*($NUMBER)\s*元\s*[,，]\s*分类至\s*【(\p{L}[\p{L} ]{0,19})】(?:\s*[,，]\s*点击修改)?"""
    )
    private val excluded = Regex(
        "验证码|校验码|动态码|密码|优惠|广告|营销|领券|领取|奖励|返现|返利|退款|退回|退货|退还|撤销|取消|失败|" +
            "收入|入账|到账|收款|收到|收钱|收红包|转账|转入|还款|借款|充值|提现|收益|工资|薪水|奖金|利息|报销|未知|隐藏"
    )

    private fun billSource(title: String): String? {
        if (title.length > 48) return null
        val label = titlePattern.matchEntire(title.trim())?.groupValues?.get(1)?.trim() ?: return null
        return label.takeUnless(excluded::containsMatchIn)
    }

    fun isWalletTitle(title: String): Boolean = billSource(title) != null

    // Both layouts describe one event. Never let a short preview override a refund or a different bill.
    fun parseNotice(source: String, title: String, text: String?, expanded: String?): PaymentMatch? {
        if (source != VIVO_WALLET) return null
        val bodies = listOfNotNull(text, expanded).filter { it.isNotBlank() }.distinct()
        if (bodies.any { it.length > 128 || excluded.containsMatchIn(it) }) return null
        return bodies.mapNotNull { parse(source, title, it) }.distinct().singleOrNull()
    }

    fun parse(source: String, title: String, body: String): PaymentMatch? {
        if (source != VIVO_WALLET || body.length > 128) return null
        val origin = billSource(title) ?: return null
        val (amount, category) = billPattern.matchEntire(body.trim())?.destructured ?: return null
        if (excluded.containsMatchIn(category)) return null
        val cents = AmountUtils.parseToCents(amount.replace(",", "")) ?: return null
        return PaymentMatch(cents, origin, category.trim())
    }

    fun category(walletCategory: String): String = when (walletCategory) {
        "餐饮", "餐饮美食", "美食", "外卖", "餐饮外卖" -> "default-expense-0"
        "交通", "交通出行", "出行", "公共交通" -> "default-expense-1"
        "生活日用", "生活用品", "日用品", "日用百货" -> "default-expense-2"
        "娱乐", "休闲娱乐", "文化娱乐" -> "default-expense-4"
        "医疗", "医疗健康", "医疗保健", "医药" -> "default-expense-5"
        "学习", "学习办公", "教育", "教育培训" -> "default-expense-6"
        "人情往来", "人情", "礼金" -> "default-expense-8"
        else -> "default-expense-9"
    }
}
