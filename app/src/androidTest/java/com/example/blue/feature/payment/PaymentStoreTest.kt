package com.example.blue.feature.payment

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.model.AccountType
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PaymentStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun pendingEntriesAreIndependentDeduplicatedAndExpire() = runBlocking {
        val store = Room.inMemoryDatabaseBuilder(context, PaymentStore::class.java).build()
        try {
            val dao = store.payments()
            val now = System.currentTimeMillis()
            val draft = PendingPayment("a", "微信", 900, "", now, "key", "default-expense-2", "生活用品")
            assertTrue(dao.enqueue(draft, now))
            assertEquals("微信 · 生活用品", dao.find("a", 0)?.label())
            assertFalse(dao.enqueue(draft.copy(id = "update", postedAt = now + 500), now + 500))
            assertTrue(dao.enqueue(draft.copy(id = "b", fingerprint = "different"), now))
            assertEquals(2, dao.pending(now - retention).first().size)
            dao.dismiss("a")
            assertFalse(dao.enqueue(draft, now))
            assertNull(dao.find("a", 0))
            assertEquals("b", dao.pending(0).first().single().id)
            dao.purge(now)
            assertTrue(dao.pending(0).first().isEmpty())
            assertFalse(dao.enqueue(draft, now + retention))
            assertFalse(dao.hasLegacyRules().first())
            dao.forget()
            assertFalse(dao.hasLegacyRules().first())
        } finally {
            store.close()
        }
    }

    @Test
    fun repeatedConfirmationNeverOverwritesAndSimilaritySpansMidnight() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.accountDao()
            val at = LocalDateTime.parse("2026-12-31T23:59")
            dao.upsertCategory(AccountCategoryEntity("c", "超市", AccountType.EXPENSE, false, true, 0, 0))
            val entry = AccountEntryEntity("a", at.toLocalDate(), at.toLocalTime(), AccountType.EXPENSE,
                900, "超市", "c", null, 0, 0)
            assertTrue(dao.insertPaymentEntry(entry) != -1L)
            assertEquals(-1L, dao.insertPaymentEntry(entry.copy(amountInCents = 100)))
            assertEquals(900L, dao.getAllEntries().single().amountInCents)
            assertTrue(dao.similarPayment(900, at.toLocalDate(), at.plusDays(1).toLocalDate(),
                at.toString(), at.plusMinutes(10).toString()))
        } finally {
            db.close()
        }
    }
}
