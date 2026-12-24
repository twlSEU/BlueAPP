package com.example.blue.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Transaction
import androidx.room.Query
import androidx.room.Upsert
import com.example.blue.data.local.entity.ExpenseTopic
import com.example.blue.data.local.entity.TopicExclusion
import com.example.blue.data.repository.AccountCategoryAggregate
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

data class TopicTotals(val total: Long, val highest: Long, val included: Int, val matched: Int)
data class TopicDay(val entryDate: LocalDate, val total: Long)
data class TopicRow(
    val id: String,
    val name: String,
    val category: String,
    val entryDate: LocalDate,
    val entryTime: LocalTime,
    val amountInCents: Long,
    val excluded: Boolean,
)

// Room stores ISO dates and times. Compare HH:mm so the whole final minute is included.
private const val TOPIC_RANGE = """
    FROM expense_topics t JOIN account_entries e
      ON e.entryDate BETWEEN substr(t.startAt, 1, 10) AND substr(t.endAt, 1, 10)
      AND (e.entryDate > substr(t.startAt, 1, 10) OR substr(e.entryTime, 1, 5) >= substr(t.startAt, 12, 5))
      AND (e.entryDate < substr(t.endAt, 1, 10) OR substr(e.entryTime, 1, 5) <= substr(t.endAt, 12, 5))
    LEFT JOIN expense_topic_exclusions x ON x.topicId = t.id AND x.entryId = e.id
"""
private const val TOPIC_FILTER = " WHERE t.id = :topicId AND e.type = 'EXPENSE' "
const val TOPIC_PAGE_SIZE = 20

@Dao
interface ExpenseTopicDao {
    @Query("SELECT * FROM expense_topics ORDER BY updatedAt DESC, id LIMIT :limit")
    fun observeTopics(limit: Int): Flow<List<ExpenseTopic>>

    @Query("SELECT * FROM expense_topics WHERE id = :topicId")
    fun observeTopic(topicId: String): Flow<ExpenseTopic?>

    @Upsert
    suspend fun save(topic: ExpenseTopic)

    @Query("DELETE FROM expense_topics WHERE id = :topicId")
    suspend fun delete(topicId: String)

    @Upsert
    suspend fun exclude(exclusion: TopicExclusion)

    @Delete
    suspend fun include(exclusion: TopicExclusion)

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN x.entryId IS NULL THEN e.amountInCents END), 0) AS total,
               COALESCE(MAX(CASE WHEN x.entryId IS NULL THEN e.amountInCents END), 0) AS highest,
               COUNT(*) - COUNT(x.entryId) AS included, COUNT(*) AS matched
        $TOPIC_RANGE $TOPIC_FILTER
    """)
    fun totals(topicId: String): Flow<TopicTotals>

    @Query("""
        SELECT e.categoryId, c.name AS categoryName, e.type, SUM(e.amountInCents) AS totalInCents,
               COUNT(*) AS entryCount
        $TOPIC_RANGE JOIN account_categories c ON c.id = e.categoryId
        $TOPIC_FILTER AND x.entryId IS NULL GROUP BY e.categoryId ORDER BY totalInCents DESC, e.categoryId
    """)
    fun categories(topicId: String): Flow<List<AccountCategoryAggregate>>

    @Query("""
        SELECT e.entryDate, SUM(e.amountInCents) AS total
        $TOPIC_RANGE $TOPIC_FILTER AND x.entryId IS NULL AND e.entryDate BETWEEN :first AND :last
        GROUP BY e.entryDate ORDER BY e.entryDate
    """)
    fun daily(topicId: String, first: LocalDate, last: LocalDate): Flow<List<TopicDay>>

    @Query("""
        SELECT e.id, e.name, c.name AS category, e.entryDate, e.entryTime, e.amountInCents,
               x.entryId IS NOT NULL AS excluded
        $TOPIC_RANGE JOIN account_categories c ON c.id = e.categoryId
        $TOPIC_FILTER ORDER BY e.entryDate DESC, e.entryTime DESC, e.id DESC
        LIMIT $TOPIC_PAGE_SIZE OFFSET :offset
    """)
    fun page(topicId: String, offset: Int): Flow<List<TopicRow>>

    @Query("UPDATE expense_topics SET updatedAt = :now WHERE id = :topicId")
    suspend fun touch(topicId: String, now: Long)

    @Transaction
    suspend fun setExcluded(link: TopicExclusion, excluded: Boolean) {
        if (excluded) exclude(link) else include(link)
        touch(link.topicId, System.currentTimeMillis())
    }

    @Query("SELECT * FROM expense_topics")
    suspend fun exportTopics(): List<ExpenseTopic>

    @Query("SELECT * FROM expense_topic_exclusions")
    suspend fun exportExclusions(): List<TopicExclusion>

    @Query("DELETE FROM expense_topics")
    suspend fun clear()

    @Query("DELETE FROM expense_topic_exclusions WHERE topicId = :topicId")
    suspend fun clearExclusions(topicId: String)
}
