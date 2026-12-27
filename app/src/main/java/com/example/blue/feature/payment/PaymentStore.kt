package com.example.blue.feature.payment

import android.content.Context
import androidx.room.*
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow

internal val retention = TimeUnit.DAYS.toMillis(7)

@Entity(tableName = "pending_payments")
data class PendingPayment(
    @PrimaryKey val id: String,
    val source: String,
    val cents: Long,
    val merchant: String,
    val postedAt: Long,
    val fingerprint: String,
    val categoryId: String,
    @ColumnInfo(defaultValue = "''") val walletCategory: String = "",
) {
    fun localTime() = Instant.ofEpochMilli(postedAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
    fun label() = merchant.ifBlank {
        listOf(sourceLabel(source), walletCategory).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

@Entity(tableName = "merchant_categories")
internal data class MerchantCategory(@PrimaryKey val merchant: String, val categoryId: String)

@Dao
internal interface PaymentDao {
    @Query("SELECT COUNT(*) FROM pending_payments WHERE cents > 0 AND postedAt > :since")
    fun count(since: Long): Flow<Int>

    @Query("SELECT * FROM pending_payments WHERE cents > 0 AND postedAt > :since ORDER BY postedAt DESC, id")
    fun pending(since: Long): Flow<List<PendingPayment>>

    @Query("SELECT * FROM pending_payments WHERE id = :id AND cents > 0 AND postedAt > :since")
    suspend fun find(id: String, since: Long): PendingPayment?

    @Query("SELECT COUNT(*) FROM pending_payments WHERE fingerprint = :fingerprint AND postedAt BETWEEN :first AND :last")
    suspend fun recent(fingerprint: String, first: Long, last: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(payment: PendingPayment): Long

    @Query("DELETE FROM pending_payments WHERE postedAt <= :cutoff")
    suspend fun purge(cutoff: Long)

    // Keep only an opaque event key for deduplication after ignoring or confirming a receipt.
    @Query("UPDATE pending_payments SET cents = 0, merchant = '', source = '', categoryId = '', walletCategory = '' WHERE id = :id")
    suspend fun dismiss(id: String)

    @Query("DELETE FROM pending_payments")
    suspend fun clear()

    // Old installations can still erase their saved merchant rules. New drafts never use them.
    @Query("SELECT EXISTS(SELECT 1 FROM merchant_categories)")
    fun hasLegacyRules(): Flow<Boolean>

    @Query("DELETE FROM merchant_categories")
    suspend fun forget()

    @Transaction
    suspend fun enqueue(payment: PendingPayment, now: Long): Boolean {
        purge(now - retention)
        if (payment.postedAt <= now - retention) return false
        if (recent(payment.fingerprint, payment.postedAt - 10_000, payment.postedAt + 10_000) != 0) return false
        return insert(payment) != -1L
    }
}

// Separate from the ledger and excluded from both Android backup and exported ZIP files.
@Database(
    entities = [PendingPayment::class, MerchantCategory::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
internal abstract class PaymentStore : RoomDatabase() {
    abstract fun payments(): PaymentDao

    companion object {
        @Volatile private var instance: PaymentStore? = null

        fun dao(context: Context): PaymentDao = (instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, PaymentStore::class.java, "payment_inbox.db")
                .build().also { instance = it }
        }).payments()
    }
}
