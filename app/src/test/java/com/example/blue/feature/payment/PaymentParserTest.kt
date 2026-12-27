package com.example.blue.feature.payment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentParserTest {
    private val title = "来自微信的账单已自动记账"
    private val body = "金额3.25元，分类至【消费】，点击修改"

    @Test
    fun oneNotificationProducesAtMostOneUnambiguousBill() {
        val expected = PaymentMatch(325, "微信", "消费")
        assertEquals(expected, PaymentParser.parseNotice(VIVO_WALLET, title, body, body))
        assertEquals(expected, PaymentParser.parseNotice(VIVO_WALLET, title, null, body))
        assertEquals(expected, PaymentParser.parseNotice(VIVO_WALLET, title, body, null))
        assertNull(PaymentParser.parseNotice(VIVO_WALLET, title, body, body.replace("3.25", "4.25")))
        assertNull(PaymentParser.parseNotice(VIVO_WALLET, title, body, "退款已到账"))
        assertNull(PaymentParser.parseNotice(VIVO_WALLET, title, body.replace("消费", "收入"), body))
        assertNull(PaymentParser.parseNotice(VIVO_WALLET, title, body, body.replace("消费", "餐饮")))
        assertNull(PaymentParser.parseNotice(VIVO_WALLET, title, null, null))
        assertNull(PaymentParser.parseNotice("com.example.blue.release", title, body, null))
    }

    @Test
    fun recognizesBothObservedWalletNotifications() {
        assertTrue(PaymentParser.isWalletTitle(title))
        assertEquals(PaymentMatch(325, "微信", "消费"), PaymentParser.parse("com.vivo.wallet", title, body))
        assertEquals(PaymentMatch(10, "微信", "红包"), PaymentParser.parse(
            "com.vivo.wallet", title, "金额0.1元，分类至【红包】，点击修改"
        ))
    }

    @Test
    fun keepsOriginSeparateFromCategoryAndConvertsToExactCents() {
        assertEquals(PaymentMatch(123456, "支付宝", "餐饮美食"), PaymentParser.parse(
            VIVO_WALLET, "来自支付宝的账单已自动记账", "金额：￥1,234.56 元, 分类至【餐饮美食】, 点击修改"
        ))
        assertEquals(PaymentMatch(1, "云闪付", "交通"), PaymentParser.parse(
            VIVO_WALLET, "来自云闪付的账单已自动记账", "金额0.01元，分类至【交通】"
        ))
        assertEquals(PaymentMatch(500, "京东", "生活用品"), PaymentParser.parse(
            VIVO_WALLET, "来自京东的账单已自动记账", "金额5元，分类至【生活用品】，点击修改"
        ))
    }

    @Test
    fun requiresWalletPackageAndSingleBillTitle() {
        listOf("com.tencent.mm", "com.eg.android.AlipayGphone", "com.taobao.taobao", "com.vivo.wallet.fake", "")
            .forEach { assertNull(it, PaymentParser.parse(it, title, body)) }
        listOf("", "自动记账", "来自的账单已自动记账", "来自 的账单已自动记账", "来自123的账单已自动记账",
            "来自微信的账单已自动记账，点击领取", "来自验证码的账单已自动记账", "来自微信的账单已自动记账\n广告",
            "本月账单汇总", "微信支付", "一条新消息").forEach {
            assertFalse(it, PaymentParser.isWalletTitle(it))
            assertNull(it, PaymentParser.parse(VIVO_WALLET, it, body))
        }
    }

    @Test
    fun rejectsMalformedAmountsOrMultipleReceipts() {
        listOf("0", "0.00", "-3", "+3", "1.005", "1.2.3", ".5", "3.", "1,23", "1e3",
            "99999999999999999999999999", "1元，金额2", "", "**").forEach {
            assertNull(it, PaymentParser.parse(VIVO_WALLET, title, "金额${it}元，分类至【消费】，点击修改"))
        }
        listOf("", "金额3.25元", "账单已隐藏", "金额3.25元，分类至【】", "$body\n$body", "$body，验证码123456",
            "支付成功 3.25元", "付款失败，$body", "本月账单：$body", "领取红包，$body").forEach {
            assertNull(it, PaymentParser.parse(VIVO_WALLET, title, it))
        }
    }

    @Test
    fun ignoresIncomeRefundsAndNonExpenseMessages() {
        listOf("收入", "工资收入", "其他收入", "收款成功", "收到红包", "转账", "充值", "理财收益", "退款",
            "退款到账", "优惠券", "验证码", "广告", "红包奖励", "已撤销").forEach {
            assertNull(it, PaymentParser.parse(VIVO_WALLET, title, "金额3元，分类至【$it】，点击修改"))
        }
    }

    @Test
    fun mapsOnlyKnownWalletCategoriesToActiveExpenseIds() {
        mapOf("餐饮" to 0, "交通出行" to 1, "休闲娱乐" to 4, "医疗健康" to 5, "生活用品" to 2,
            "餐饮美食" to 0, "生活日用" to 2, "人情往来" to 8,
            "学习办公" to 6, "红包" to 9, "消费" to 9, "其他" to 9).forEach { (category, id) ->
            assertEquals("default-expense-$id", PaymentParser.category(category))
        }
        assertEquals("微信支付", sourceLabel("com.tencent.mm"))
        assertEquals("微信", sourceLabel("微信"))
    }
}
