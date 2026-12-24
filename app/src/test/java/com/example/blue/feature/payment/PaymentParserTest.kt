package com.example.blue.feature.payment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentParserTest {
    @Test
    fun wechatVoucherPrefersActualAmountAndExtractsMerchant() {
        assertEquals(PaymentMatch(2850, "麦当劳（南京店）"), PaymentParser.parse(
            WECHAT, "微信支付", "微信支付凭证\n订单金额 30.00元\n支付金额：￥28.50\n收款方：麦当劳（南京店）",
        ))
    }

    @Test
    fun alipayDirectedPaymentAndThousandsSeparators() {
        assertEquals(PaymentMatch(123456, "南京铁路"), PaymentParser.parse(
            ALIPAY, "支付宝", "你已向南京铁路成功付款1,234.56元",
        ))
        assertEquals(PaymentMatch(1, ""), PaymentParser.parse(ALIPAY, "支付成功", "¥0.01"))
        assertEquals(PaymentMatch(2000, ""), PaymentParser.parse(WECHAT, "微信支付", "支付成功 20元"))
    }

    @Test
    fun excludesUnrelatedMessagesEvenIfTheyMentionPayment() {
        assertNull(PaymentParser.parse("other", "微信支付", "付款成功 5元"))
        assertNull(PaymentParser.parse(WECHAT, "同事", "付款成功 5元"))
        listOf("退款到账", "红包", "转账", "收款成功", "信用卡还款", "支付失败", "验证码", "优惠券", "未付款")
            .forEach { assertNull(PaymentParser.parse(ALIPAY, it, "支付成功 5元")) }
    }

    @Test
    fun futureOrRequestedPaymentsAreNotExpenses() {
        assertNull(PaymentParser.parse(ALIPAY, "付款提示", "请向某商户付款100元"))
        assertNull(PaymentParser.parse(WECHAT, "微信支付", "将于明天扣款，支付金额：10元"))
        assertNull(PaymentParser.parse(ALIPAY, "商家通知", "支付未成功，支付金额 99元"))
    }

    @Test
    fun skipsAmbiguousOrInvalidAmounts() {
        listOf("支付成功", "支付成功 28.001元", "支付成功 0元", "支付成功 1,23元", "支付成功 1元 2元",
            "支付成功 99999999999999999999元", "本月消费 35元", "消息已隐藏")
            .forEach { assertNull(it, PaymentParser.parse(WECHAT, "微信支付", it)) }
    }

    @Test
    fun categorySuggestionsUseStableIds() {
        mapOf("麦当劳" to 0, "滴滴" to 1, "电影院" to 4, "中心医院" to 5, "便利店" to 2,
            "书店" to 6, "陌生商家" to 9).forEach { (name, id) ->
            assertEquals("default-expense-$id", PaymentParser.category(name))
        }
    }
}
