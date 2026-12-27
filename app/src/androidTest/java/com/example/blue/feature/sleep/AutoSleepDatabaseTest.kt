package com.example.blue.feature.sleep

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.repository.OfflineSleepRepository
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class AutoSleepDatabaseTest {
    private val date = LocalDate.of(2026, 12, 31)
    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java,
    ).build()
    private val repo = OfflineSleepRepository(database, database.sleepRecordDao())

    @After fun close() = database.close()

    @Test fun autoConfirmationUsesMinutesAndHasNoWakeTime() = runBlocking {
        val time = date.plusDays(1).atTime(0, 10)
        repo.confirmAutomatically(date, time.plusSeconds(15))
        val saved = requireNotNull(repo.getRecord(date))
        assertEquals(time, saved.sleepDateTime)
        assertNull(saved.wakeDateTime)
        assertEquals("自动确认", saved.source.label(saved.isEstimated))
        repo.confirmAutomatically(date, date.atTime(23, 0))
        assertEquals(saved, repo.getRecord(date))
    }

    @Test fun missingOrUnrelatedTimeIsNotStored() = runBlocking {
        repo.confirmAutomatically(date, null)
        repo.confirmAutomatically(date, date.plusDays(1).atTime(22, 15))
        assertNull(repo.getRecord(date))
    }

    @Test fun aPendingEstimateKeepsItsOriginalTimeAndNote() = runBlocking {
        val original = record(SleepSource.SYSTEM_ESTIMATE)
        repo.saveRecord(original)
        repo.confirmAutomatically(date, null)
        val confirmed = requireNotNull(repo.getRecord(date))
        assertEquals(original.copy(isEstimated = false, updatedAt = confirmed.updatedAt), confirmed)
    }

    @Test fun aConcurrentManualSaveWinsOverAnEarlierEstimate() = runBlocking {
        for (source in listOf(SleepSource.MANUAL, SleepSource.MANUAL_CONFIRMED)) {
            val manual = record(source)
            repo.saveRecord(manual)
            repo.confirmAutomatically(date, date.atTime(22, 0))
            assertEquals(manual, repo.getRecord(date))
        }
    }

    private fun record(source: SleepSource) = SleepRecordEntity(
        id = "night", recordDate = date, sleepDateTime = date.atTime(23, 40),
        wakeDateTime = date.plusDays(1).atTime(7, 10), source = source,
        isEstimated = source == SleepSource.SYSTEM_ESTIMATE, note = "保留备注", createdAt = 1, updatedAt = 2,
    )
}
