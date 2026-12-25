package com.example.blue.feature.payment

import com.example.blue.core.util.AmountUtils

internal const val WECHAT = "com.tencent.mm"
internal const val ALIPAY = "com.eg.android.AlipayGphone"
internal const val TAOBAO = "com.taobao.taobao"
internal val paymentSources = listOf(WECHAT, ALIPAY, TAOBAO)

internal fun sourceLabel(source: String) = when (source) {
    WECHAT -> "微信支付"
    TAOBAO -> "淘宝"
    else -> "支付宝"
}

internal data class PaymentMatch(val cents: Long, val merchant: String)

internal object PaymentParser {
    private val unsafeOutcome = Regex("验证码|校验码|动态码|密码|退款|退回|收款成功|已收款|到账|转账|还款|充值|提现|失败|取消|撤销|待支付|待付款|未支付|未付款|支付请求|付款请求|支付中|付款中|未扣款|未成功|不成功|待扣款|即将|将于|请向|请付款|请支付|请求付款|发起收款|代付请求|https?://")
    private val ignored = Regex("领取|优惠券|广告")
    private val sentPacket = Regex("红包(?:发送成功|发出成功|已发出|已发送)|(?:你|您)?(?:已发出|已发送|成功发出|成功发送|发出了|发送了).{0,16}红包|微信红包[：:\\s]*(?:支付成功|付款成功)")
    private val result = Regex("支付成功|付款成功|扣款成功|消费成功|成功支付|成功付款|订单已付款|订单已支付")
    private val success = Regex("支付成功|付款成功|扣款成功|消费成功|成功支付|成功付款|已支付|已付款|已扣款|微信支付凭证|支付金额|付款金额|实付金额|支出金额")
    private val directed = Regex("""(?:你|您)?(?:已)?向([^，,。；;\n]{1,40}?)(?:成功)?(?:支付|付款|消费|支出)""")
    private val merchantLabel = Regex("""(?:商户名称|商家名称|收款方|收款商户|收款人|商户|商家|付款给)[：:\s]+([^，。；;\n|]{1,40})""")
    private const val NUMBER = """(?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,2})?"""
    private val currency = Regex("""(?<![\d.,])(?:[¥￥]\s*($NUMBER)(?![\d.,])|($NUMBER)\s*元)""")
    private val explicit = Regex("""(?:实付金额|实际支付|支付金额|付款金额|支出金额|扣款金额|红包金额|实付款|实付)[：:\s]*[¥￥]?\s*($NUMBER)(?![\d.,])""")
    private val spend = Regex("""(?:支付宝|您|你)支出\s*[¥￥\d]""")
    private val promotion = Regex("优惠券|领券|领取红包|领红包|红包奖励|广告|猜你喜欢|推荐商品")
    private val splitDecimal = Regex("""(?<=\d)[ \t\n]*[.．][ \t\n]*(?=\d)""")
    private val categoryRules = listOf(
        "0" to Regex("餐厅|餐饮|饭店|麦当劳|肯德基|瑞幸|星巴克|美团外卖|饿了么|咖啡|奶茶|小吃|面馆|火锅"),
        "1" to Regex("滴滴|公交|地铁|铁路|12306|停车场|加油站|出租车"),
        "4" to Regex("影院|影城|KTV|游乐园|电影院", RegexOption.IGNORE_CASE),
        "5" to Regex("医院|药房|药店|诊所|门诊"),
        "2" to Regex("超市|便利店|生活馆|日用品"),
        "6" to Regex("书店|文具|打印店|培训"),
    )

    fun category(merchant: String): String {
        val suffix = categoryRules.firstOrNull { it.second.containsMatchIn(merchant) }?.first ?: "9"
        return "default-expense-$suffix"
    }

    fun parse(source: String, title: String, body: String, allowPackets: Boolean = false): PaymentMatch? {
        if (source !in paymentSources) return null
        if (source == WECHAT && title.trim() !in setOf("微信支付", "微信支付凭证", "微信支付服务") &&
            !(allowPackets && title.trim() == "微信红包")) return null
        val text = title.take(80) + "\n" + body.take(2001)
        if (source == TAOBAO && !result.containsMatchIn(text)) return null
        return extract(source, text, allowPackets)
    }

    // Payment pages require an explicit outcome. An amount on a checkout screen isn't enough.
    fun parsePage(source: String, lines: List<String>, allowPackets: Boolean): PaymentMatch? {
        if (source !in paymentSources) return null
        // Exclude separate promotional rows before looking for amounts. Keep negative
        // outcomes even on a row that also advertises a coupon.
        val text = lines.asSequence().flatMap { it.lineSequence() }.map { it.trim() }
            .takeWhile { !it.startsWith("猜你喜欢") && !it.startsWith("推荐商品") }
            .filterNot { promotion.containsMatchIn(it) && !unsafeOutcome.containsMatchIn(it) }
            .joinToString("\n").replace(splitDecimal, ".")
        if (!result.containsMatchIn(text) && !(source == WECHAT && sentPacket.containsMatchIn(text))) return null
        return extract(source, text, allowPackets)
    }

    private fun extract(source: String, text: String, allowPackets: Boolean): PaymentMatch? {
        if (unsafeOutcome.containsMatchIn(text) || ignored.containsMatchIn(text)) return null
        val packet = "红包" in text
        if (packet && (!allowPackets || source != WECHAT || !sentPacket.containsMatchIn(text))) return null
        val to = directed.find(text)
        if (!packet && to == null && !success.containsMatchIn(text) &&
            !(source == ALIPAY && spend.containsMatchIn(text))) return null

        val labeled = explicit.findAll(text).map { it.groupValues[1] }.toList()
        val amounts = labeled.ifEmpty {
            currency.findAll(text).map { it.groupValues[1].ifEmpty { it.groupValues[2] } }.toList()
        }
        val cents = amounts.map { AmountUtils.parseToCents(it.replace(",", "")) ?: return null }
            .distinct().singleOrNull() ?: return null
        if (packet) return PaymentMatch(cents, "微信红包")
        val raw = to?.groupValues?.get(1) ?: merchantLabel.find(text)?.groupValues?.get(1).orEmpty()
        val merchant = raw.substringBefore("支付金额").substringBefore("付款金额")
            .substringBefore("交易时间").substringBefore("支付时间").substringBefore("实付")
            .substringBefore("￥").substringBefore("¥").trim().take(40)
        return PaymentMatch(cents, merchant.ifBlank { if (source == TAOBAO) "淘宝购物" else "" })
    }
}
