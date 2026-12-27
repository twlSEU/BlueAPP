package com.example.blue.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.CategoryNotice
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.local.entity.AccountEntryWithCategory
import com.example.blue.model.AccountType
import com.example.blue.data.repository.AccountBrowseFilter
import com.example.blue.data.repository.AccountCategoryAggregate
import com.example.blue.data.repository.AccountMonthlyAggregate
import com.example.blue.data.repository.AccountPeriodSummary
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

private const val ACCOUNT_BROWSE_KEYWORD_FILTER =
    "(:keyword = '' OR INSTR(name, :keyword) > 0 OR INSTR(COALESCE(note, ''), :keyword) > 0 OR amountInCents = :keywordCents)"

private const val ACCOUNT_BROWSE_FILTER = """
    (:startDate IS NULL OR entryDate >= :startDate)
    AND (:endDateExclusive IS NULL OR entryDate < :endDateExclusive)
    AND (:categoryId IS NULL OR categoryId = :categoryId)
    AND (:type IS NULL OR type = :type)
    AND $ACCOUNT_BROWSE_KEYWORD_FILTER
"""

private const val ACCOUNT_SUMMARY = """
    SELECT
        COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountInCents ELSE 0 END), 0) AS incomeInCents,
        COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountInCents ELSE 0 END), 0) AS expenseInCents,
        COUNT(*) AS entryCount,
        COUNT(DISTINCT entryDate) AS recordDays,
        COALESCE(MAX(CASE WHEN type = 'EXPENSE' THEN amountInCents ELSE 0 END), 0) AS largestExpenseInCents
    FROM account_entries
"""

@Dao
interface AccountDao {
    @Transaction
    @Query(
        """
        SELECT * FROM account_entries
        WHERE entryDate >= :startDate AND entryDate < :endDateExclusive
        ORDER BY entryDate DESC, entryTime DESC
        """,
    )
    fun observeEntries(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<List<AccountEntryWithCategory>>

    @Transaction
    @Query("SELECT * FROM account_entries WHERE id = :id")
    fun observeEntry(id: String): Flow<AccountEntryWithCategory?>

    @Transaction
    @Query(
        """
        SELECT * FROM account_entries
        WHERE entryDate = :date
        ORDER BY entryTime DESC, id DESC
        """,
    )
    fun observeEntriesForDate(date: LocalDate): Flow<List<AccountEntryWithCategory>>

    @Query(
        """
        SELECT COUNT(*) FROM account_entries
        WHERE $ACCOUNT_BROWSE_FILTER
        """,
    )
    suspend fun countEntries(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        categoryId: String?,
        type: AccountType?,
        keyword: String,
        keywordCents: Long?,
    ): Int

    @Query(
        """
        SELECT id FROM account_entries WHERE $ACCOUNT_BROWSE_FILTER
          AND categoryId = :categoryId AND (:afterId IS NULL OR id > :afterId)
        ORDER BY id LIMIT 500
        """,
    )
    suspend fun matchingIdPage(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        categoryId: String,
        type: AccountType?,
        keyword: String,
        keywordCents: Long?,
        afterId: String?,
    ): List<String>

    @Query(
        """
        UPDATE account_entries SET categoryId = :targetId, updatedAt = :updatedAt
        WHERE $ACCOUNT_BROWSE_FILTER
          AND categoryId = :categoryId AND categoryId != :targetId
          AND (:allMatching OR id IN (:selectedIds))
          AND type = (SELECT type FROM account_categories WHERE id = :categoryId)
          AND type = (SELECT type FROM account_categories WHERE id = :targetId AND isActive = 1)
        """,
    )
    suspend fun updateMatchingCategory(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        categoryId: String,
        type: AccountType?,
        keyword: String,
        keywordCents: Long?,
        targetId: String,
        updatedAt: Long,
        allMatching: Boolean,
        selectedIds: List<String>,
    ): Int

    @Transaction
    suspend fun reclassifyEntries(
        filter: AccountBrowseFilter,
        keywordCents: Long?,
        targetId: String,
        expectedCount: Int,
        excludedIds: Set<String>,
    ) {
        val sourceId = requireNotNull(filter.categoryId)
        require(expectedCount > 0 && sourceId != targetId)
        val now = System.currentTimeMillis()
        suspend fun applySelection(ids: List<String>) = updateMatchingCategory(
            filter.startDate, filter.endDateExclusive, sourceId, filter.type, filter.keyword,
            keywordCents, targetId, now, excludedIds.isEmpty(), ids,
        )
        var changed = 0
        var skipped = 0
        if (excludedIds.isEmpty()) {
            changed = applySelection(emptyList())
        } else {
            // Page by the immutable ID, not OFFSET: changed rows leave the source category.
            // Only bind a bounded page even if the user unchecked thousands of entries.
            var after: String? = null
            while (true) {
                val page = matchingIdPage(
                    filter.startDate, filter.endDateExclusive, sourceId, filter.type, filter.keyword,
                    keywordCents, after,
                )
                if (page.isEmpty()) break
                val selected = page.filterNot { it in excludedIds }
                skipped += page.size - selected.size
                if (selected.isNotEmpty()) changed += applySelection(selected)
                after = page.last()
            }
        }
        // A missing exclusion or a changed result count must roll back every page.
        check(changed == expectedCount && skipped == excludedIds.size) { "账目数量或分类已变化，请重新全选" }
    }

    @Transaction
    @Query(
        """
        SELECT * FROM account_entries
        WHERE $ACCOUNT_BROWSE_FILTER
        ORDER BY entryDate, entryTime, id
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getEntryPageByTimeAscending(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        categoryId: String?,
        type: AccountType?,
        keyword: String,
        keywordCents: Long?,
        limit: Int,
        offset: Int,
    ): List<AccountEntryWithCategory>

    @Transaction
    @Query(
        """
        SELECT * FROM account_entries
        WHERE $ACCOUNT_BROWSE_FILTER
        ORDER BY entryDate DESC, entryTime DESC, id DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getEntryPageByTimeDescending(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        categoryId: String?,
        type: AccountType?,
        keyword: String,
        keywordCents: Long?,
        limit: Int,
        offset: Int,
    ): List<AccountEntryWithCategory>

    @Transaction
    @Query(
        """
        SELECT * FROM account_entries
        WHERE $ACCOUNT_BROWSE_FILTER
        ORDER BY amountInCents, entryDate, entryTime, id
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getEntryPageByAmountAscending(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        categoryId: String?,
        type: AccountType?,
        keyword: String,
        keywordCents: Long?,
        limit: Int,
        offset: Int,
    ): List<AccountEntryWithCategory>

    @Transaction
    @Query(
        """
        SELECT * FROM account_entries
        WHERE $ACCOUNT_BROWSE_FILTER
        ORDER BY amountInCents DESC, entryDate DESC, entryTime DESC, id DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getEntryPageByAmountDescending(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        categoryId: String?,
        type: AccountType?,
        keyword: String,
        keywordCents: Long?,
        limit: Int,
        offset: Int,
    ): List<AccountEntryWithCategory>

    @Query(ACCOUNT_SUMMARY)
    fun observeAllTimeSummary(): Flow<AccountPeriodSummary>

    @Query(ACCOUNT_SUMMARY + " WHERE entryDate >= :startDate AND entryDate < :endDateExclusive")
    fun observePeriodSummary(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<AccountPeriodSummary>

    @Query(
        """
        SELECT
            CAST(SUBSTR(entryDate, 6, 2) AS INTEGER) AS month,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountInCents ELSE 0 END), 0) AS incomeInCents,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountInCents ELSE 0 END), 0) AS expenseInCents,
            COUNT(*) AS entryCount,
            COUNT(DISTINCT entryDate) AS recordDays
        FROM account_entries
        WHERE entryDate >= :startDate AND entryDate < :endDateExclusive
        GROUP BY SUBSTR(entryDate, 6, 2)
        ORDER BY month
        """,
    )
    fun observeMonthlyAggregates(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<List<AccountMonthlyAggregate>>

    @Query(
        """
        SELECT
            category.id AS categoryId,
            category.name AS categoryName,
            entry.type AS type,
            COALESCE(SUM(entry.amountInCents), 0) AS totalInCents,
            COUNT(*) AS entryCount
        FROM account_entries AS entry
        JOIN account_categories AS category ON category.id = entry.categoryId
        WHERE entry.entryDate >= :startDate AND entry.entryDate < :endDateExclusive
        GROUP BY entry.categoryId, entry.type
        ORDER BY entry.type, totalInCents DESC, category.name
        """,
    )
    fun observeCategoryAggregates(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<List<AccountCategoryAggregate>>

    @Query(
        """
        SELECT * FROM account_categories
        WHERE type = :type AND (:includeInactive OR isActive = 1)
        ORDER BY isDefault DESC, createdAt, name
        """,
    )
    fun observeCategories(
        type: AccountType,
        includeInactive: Boolean = false,
    ): Flow<List<AccountCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPaymentEntry(entry: AccountEntryEntity): Long

    @Query("""
        SELECT EXISTS(SELECT 1 FROM account_entries
        WHERE type = 'EXPENSE' AND amountInCents = :cents
        AND entryDate BETWEEN :firstDay AND :lastDay
        AND (entryDate || 'T' || substr(entryTime, 1, 5)) BETWEEN :start AND :end)
    """)
    suspend fun similarPayment(cents: Long, firstDay: LocalDate, lastDay: LocalDate, start: String, end: String): Boolean

    @Upsert
    suspend fun upsertEntry(entry: AccountEntryEntity)

    @Upsert
    suspend fun upsertCategory(category: AccountCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<AccountCategoryEntity>)

    @Query("UPDATE account_categories SET isActive = :isActive, updatedAt = :updatedAt WHERE id = :id " +
        "AND (isDefault = 0 OR id IN ('default-expense-3', 'default-expense-7'))")
    suspend fun setCategoryActive(
        id: String,
        isActive: Boolean,
        updatedAt: Long,
    ): Int

    @Query(
        """
        DELETE FROM account_categories
        WHERE id = :categoryId AND type = :type
          AND NOT EXISTS (SELECT 1 FROM account_entries WHERE categoryId = :categoryId)
        """,
    )
    suspend fun deleteUnusedCategory(categoryId: String, type: AccountType): Int

    @Query("SELECT COUNT(*) FROM account_entries WHERE categoryId = :categoryId")
    suspend fun countCategoryUsage(categoryId: String): Int

    @Query("DELETE FROM account_entries WHERE id = :id")
    suspend fun deleteEntry(id: String): Int

    @Query("SELECT * FROM account_entries ORDER BY entryDate, entryTime")
    suspend fun getAllEntries(): List<AccountEntryEntity>

    @Query("SELECT * FROM account_categories ORDER BY type, createdAt, name")
    suspend fun getAllCategories(): List<AccountCategoryEntity>

    @Query("DELETE FROM account_entries")
    suspend fun clearAllEntries()

    @Query("DELETE FROM account_categories")
    suspend fun clearAllCategories()

    @Query("SELECT name FROM category_notices ORDER BY name")
    fun observeCategoryNotices(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addCategoryNotices(notices: List<CategoryNotice>)

    @Query("DELETE FROM category_notices WHERE name IN (:names)")
    suspend fun dismissCategoryNotices(names: List<String>)

    @Query("DELETE FROM category_notices")
    suspend fun clearCategoryNotices()
}
