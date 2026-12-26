package com.example.blue.feature.payment

import org.junit.Assert.*
import org.junit.Test

class PaymentPageTest {
    @Test
    fun staleConnectionNeverOverridesSystemSettings() {
        val active = PageServiceStatus.ACTIVE
        assertEquals("系统未开启", PageServiceCheck(false, false, active).label)
        assertEquals("系统状态不一致", PageServiceCheck(false, true, active).label)
        assertEquals("已开启，未运行", PageServiceCheck(true, false, active).label)
        assertEquals("等待服务连接", PageServiceCheck(true, true, PageServiceStatus.DISCONNECTED).label)
        val states = listOf(true, false, null)
        for (setting in states) for (listed in states) for (callback in PageServiceStatus.entries) {
            val check = PageServiceCheck(setting, listed, callback)
            val verified = setting == true && listed == true && callback == active
            assertEquals(verified, check.connected)
            assertEquals(verified, check.label == "已连接")
        }
    }

    @Test
    fun systemBindingAloneNeverEnablesPageReading() {
        assertEquals(PageServiceStatus.REMINDERS_OFF, pageServiceStatus(false, false, true))
        assertEquals(PageServiceStatus.REMINDERS_OFF, pageServiceStatus(false, true, true))
        assertEquals(PageServiceStatus.ENHANCED_OFF, pageServiceStatus(true, false, true))
        assertEquals(PageServiceStatus.NO_SOURCES, pageServiceStatus(true, true, false))
        assertEquals(PageServiceStatus.ACTIVE, pageServiceStatus(true, true, true))
    }

    @Test
    fun ignoresSeparatePromotionAmountsAndJoinsSplitDecimals() {
        assertEquals(PaymentMatch(2805, "淘宝购物"), PaymentParser.parsePage(
            TAOBAO, listOf("支付成功", "¥", "28", ".", "05", "领取5元优惠券", "猜你喜欢", "20元"), false,
        ))
        assertNull(PaymentParser.parsePage(ALIPAY, listOf("支付成功", "领取5元优惠券"), false))
        assertNull(PaymentParser.parsePage(ALIPAY, listOf("支付成功", "¥18", "退款后领取优惠券"), false))
        assertNull(PaymentParser.parsePage(ALIPAY, listOf("支付成功", "¥18", "可用余额 10元"), false))
    }

    @Test
    fun recognizesSplitAmountsAndExplicitOrderPayment() {
        assertEquals(PaymentMatch(2850, "麦当劳"), PaymentParser.parsePage(
            WECHAT, listOf("支付成功", "￥", "28.50", "收款方", "麦当劳", "完成"), false,
        ))
        assertEquals(PaymentMatch(11980, ""), PaymentParser.parsePage(
            ALIPAY, listOf("付款成功", "支付金额", "119.80元", "完成"), false,
        ))
        assertEquals(PaymentMatch(1980, "淘宝购物"), PaymentParser.parsePage(
            TAOBAO, listOf("订单已付款", "原价 22元", "实付款", "19.80元"), false,
        ))
        assertEquals(PaymentMatch(1980, "淘宝购物"),
            PaymentParser.parse(TAOBAO, "订单支付成功", "实付款19.80元"))
    }

    @Test
    fun neverUsesCheckoutPendingOrAmbiguousAmounts() {
        listOf("支付金额 20元", "待付款 20元", "支付成功 1元 2元", "支付成功 金额隐藏",
            "支付成功 退款 20元", "支付失败 10元", "转账支付成功 10元", "付款成功 验证码 10元")
            .forEach { assertNull(it, PaymentParser.parsePage(ALIPAY, listOf(it), false)) }
        assertNull(PaymentParser.parse(TAOBAO, "订单提醒", "支付金额 35元"))
        assertNull(PaymentParser.parsePage("other", listOf("付款成功 20元"), true))
    }

    @Test
    fun onlyExplicitlySentPacketsAreEligibleAfterOptIn() {
        val lines = listOf("红包发送成功", "红包金额", "8.88元")
        assertNull(PaymentParser.parsePage(WECHAT, lines, false))
        assertEquals(PaymentMatch(888, "微信红包"), PaymentParser.parsePage(WECHAT, lines, true))
        assertEquals(PaymentMatch(888, "微信红包"),
            PaymentParser.parse(WECHAT, "微信红包", "你已发出红包 8.88元", true))
        assertNull(PaymentParser.parse(WECHAT, "朋友", "你已发出红包 8.88元", true))
        assertNull(PaymentParser.parsePage(WECHAT, listOf("收到微信红包 8.88元"), true))
        assertNull(PaymentParser.parsePage(WECHAT, listOf("红包已退回 8.88元"), true))
        assertNull(PaymentParser.parsePage(WECHAT, listOf("红包发送成功 8.88元", "已领取"), true))
    }

    @Test
    fun limitedToPaymentWindowsAndShortBursts() {
        assertTrue(paymentWindow(WECHAT, "com.tencent.mm.wallet.WalletOrderInfoNewUI", false))
        assertTrue(paymentWindow(ALIPAY, "MspContainerActivity", false))
        assertTrue(paymentWindow(TAOBAO, "PaySuccessActivity", false))
        assertFalse(paymentWindow(WECHAT, "LuckyMoneySendUI", false))
        assertTrue(paymentWindow(WECHAT, "LuckyMoneySendUI", true))
        assertFalse(paymentWindow(WECHAT, "ChattingUI", true))
        assertFalse(paymentWindow(ALIPAY, "CashierPasswordActivity", true))
        assertFalse(paymentWindow(TAOBAO, "OrderDetailActivity", true))
        assertFalse(paymentWindow("unknown", "PayResultActivity", true))
        val burst = PaymentWindow(WECHAT, 7, 100)
        assertTrue(burst.canRead(100))
        assertFalse(burst.canRead(220))
        assertTrue(burst.canRead(410))
        assertTrue(burst.canRead(880))
        assertFalse(burst.canRead(1220))
        assertFalse(PaymentWindow(WECHAT, 8, 100).canRead(3100))
    }

    @Test
    fun differentChannelsMergeButIndependentPaymentsRemain() {
        val page = ReceiptSignal(ALIPAY, CaptureChannel.PAGE, 1000, 2500, "南京店")
        val notice = page.copy(channel = CaptureChannel.NOTICE, time = 1800)
        assertTrue(page.samePayment(notice))
        assertTrue(page.samePayment(page.copy(source = TAOBAO, merchant = "淘宝购物")))
        assertFalse(page.samePayment(page.copy(time = 2000)))
        assertFalse(page.samePayment(notice.copy(source = WECHAT)))
        assertFalse(page.samePayment(notice.copy(merchant = "其他店")))
        assertFalse(page.samePayment(notice.copy(time = 12000)))
        assertFalse(page.samePayment(notice.copy(cents = 100)))
    }
}
