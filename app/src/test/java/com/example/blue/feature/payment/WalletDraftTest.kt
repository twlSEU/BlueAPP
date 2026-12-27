package com.example.blue.feature.payment

import org.junit.Assert.*
import org.junit.Test

class WalletDraftTest {
    private val match = PaymentMatch(325, "微信", "餐饮")

    @Test fun recoveryExcludesEarlierNoticesAndHonoursClearAndOptOut() {
        assertFalse(eligibleWalletPost(100, 50, 120, 200))
        assertTrue(eligibleWalletPost(120, 50, 120, 200))
        assertFalse(eligibleWalletPost(120, 150, 100, 200))
        assertFalse(eligibleWalletPost(120, 0, 100, 200))
        assertTrue(eligibleWalletPost(152, 150, 100, 200))
        assertFalse(eligibleWalletPost(120, 50, 100, retention + 120))
    }

    @Test fun liveAndRecoveredVersionsShareTheSameEventId() {
        assertTrue(eligibleWalletPost(150, 100, 0, 155))
        assertTrue(eligibleWalletPost(150, 100, 120, 250))
        val live = walletDraft("wallet", 150, match, smart = true)
        val recovered = walletDraft("wallet", 150, match, smart = false)
        assertEquals(live.id, recovered.id)
        assertEquals(live.fingerprint, recovered.fingerprint)
    }

    @Test
    fun walletDataIsNotMisrepresentedAsAMerchant() {
        val draft = walletDraft("event", 1000, match, smart = true)
        assertEquals(325L, draft.cents)
        assertEquals("微信 · 餐饮", draft.label())
        assertEquals("", draft.merchant)
        assertEquals("default-expense-0", draft.categoryId)
        assertEquals("default-expense-9", walletDraft("event", 1000, match, smart = false).categoryId)
        assertEquals("便利店", draft.copy(merchant = "便利店", walletCategory = "").label())
        assertEquals("微信支付", draft.copy(source = "com.tencent.mm", walletCategory = "").label())
    }

    @Test
    fun repostsMatchButSeparateBillsWithTheSameAmountRemainDistinct() {
        val draft = walletDraft("event", 1000, match, true)
        assertEquals(draft, walletDraft("event", 1000, match, true))
        assertEquals(draft.fingerprint, walletDraft("event", 1200, match, true).fingerprint)
        assertNotEquals(draft.fingerprint, walletDraft("second", 1000, match, true).fingerprint)
        assertNotEquals(draft.fingerprint, walletDraft("event", 1000, match.copy(source = "支付宝"), true).fingerprint)
        assertNotEquals(draft.fingerprint, walletDraft("event", 1000, match.copy(cents = 5), true).fingerprint)
    }
}
