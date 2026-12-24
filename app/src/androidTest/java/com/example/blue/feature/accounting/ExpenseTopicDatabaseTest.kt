package com.example.blue.feature.accounting

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.backup.BackupManager
import com.example.blue.data.backup.RestoreMode
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.TimeImageStorage
import com.example.blue.data.local.dao.TOPIC_PAGE_SIZE
import com.example.blue.data.local.dao.TopicTotals
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.local.entity.ExpenseTopic
import com.example.blue.data.local.entity.TopicExclusion
import com.example.blue.model.AccountType
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseTopicDatabaseTest {
    @Test
    fun inclusiveMinutesPagingExclusionsAndBackup() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val file = File.createTempFile("topics-", ".zip", context.cacheDir)
        try {
            val accounts = database.accountDao()
            val topics = database.expenseTopicDao()
            val start = LocalDateTime.parse("2026-12-31T23:59")
            val end = start.plusMinutes(2)
            val trip = ExpenseTopic("trip", "南京旅游", start, end, "跨年", 1)
            topics.save(trip)
            topics.save(trip.copy(id = "other"))
            accounts.upsertCategory(AccountCategoryEntity("c", "餐饮", AccountType.EXPENSE, false, true, 0, 0))
            suspend fun add(id: String, at: LocalDateTime, type: AccountType = AccountType.EXPENSE) {
                accounts.upsertEntry(AccountEntryEntity(id, at.toLocalDate(), at.toLocalTime(), type,
                    100, "茶", "c", null, 0, 0))
            }
            add("early", start.minusSeconds(1))
            add("late", end.plusMinutes(1))
            add("income", start, AccountType.INCOME)
            repeat(TOPIC_PAGE_SIZE) { add(it.toString(), start) }
            add("last", end.plusSeconds(59))
            val first = topics.page("trip", 0).first()
            val next = topics.page("trip", TOPIC_PAGE_SIZE).first()
            assertEquals(TOPIC_PAGE_SIZE, first.size)
            assertEquals(1, next.size)
            assertEquals(TOPIC_PAGE_SIZE + 1, (first + next).distinctBy { it.id }.size)
            assertEquals("last", first.first().id)
            val link = TopicExclusion("trip", "last")
            topics.setExcluded(link, true)
            val expected = TopicTotals(100L * TOPIC_PAGE_SIZE, 100, TOPIC_PAGE_SIZE, TOPIC_PAGE_SIZE + 1)
            assertEquals(expected, topics.totals("trip").first())
            assertEquals(expected.total, topics.categories("trip").first().single().totalInCents)
            assertEquals(expected.total, topics.daily("trip", start.toLocalDate(), end.toLocalDate()).first().single().total)
            assertEquals(expected.total + 100, topics.totals("other").first().total)
            val manager = BackupManager(context, database, DiaryImageStorage(context), TimeImageStorage(context))
            val uri = Uri.fromFile(file)
            manager.exportTo(uri)
            topics.clear()
            manager.restore(uri, RestoreMode.REPLACE)
            manager.restore(uri, RestoreMode.MERGE)
            assertEquals(2, topics.exportTopics().size)
            assertEquals(expected, topics.totals("trip").first())
            assertTrue(topics.page("trip", 0).first().first().excluded)
            topics.setExcluded(link, false)
            assertEquals(expected.total + 100, topics.totals("trip").first().total)
            topics.setExcluded(link, true)
            topics.delete("trip")
            assertTrue(topics.exportExclusions().isEmpty())
            assertEquals(expected.total + 100, topics.totals("other").first().total)
        } finally {
            file.delete()
            database.close()
        }
    }
}
