package com.example.blue.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.blue.data.local.entity.DiaryEntity
import com.example.blue.data.local.entity.DiaryImageEntity
import com.example.blue.data.local.entity.DiaryMoodEntity
import com.example.blue.data.local.entity.DiaryWithImages
import com.example.blue.data.repository.DiaryContentBatchItem
import com.example.blue.data.repository.DiaryMonthAggregate
import com.example.blue.data.repository.DiaryMonthlyMoodAggregate
import com.example.blue.data.repository.DiaryMoodAggregate
import com.example.blue.data.repository.DiaryPeriodSummary
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

private const val DIARY_FILTER = """
    WHERE (:startDate IS NULL OR diaryDate >= :startDate)
      AND (:endDateExclusive IS NULL OR diaryDate < :endDateExclusive)
      AND (:keyword = '' OR instr(lower(content), lower(:keyword)) > 0)
      AND (:mood IS NULL OR EXISTS (
          SELECT 1 FROM diary_moods m WHERE m.diaryId = diaries.id AND m.mood = :mood
      ) OR (diaries.mood = :mood AND NOT EXISTS (
          SELECT 1 FROM diary_moods m WHERE m.diaryId = diaries.id
      )))
"""

data class DiaryPhotoRow(
    val id: String, val diaryId: String, val localPath: String, val diaryDate: LocalDate, val labels: String?,
)

data class DiaryPhotoStats(
    val total: Int = 0, val complete: Int = 0, val failed: Int = 0, val recent: Int = 0,
) {
    val pending get() = total - complete - failed
    val history get() = pending - recent
}

private const val PHOTO_ROWS = """
    SELECT i.id, i.diaryId, i.localPath, d.diaryDate, i.labels
    FROM diary_images i JOIN diaries d ON d.id = i.diaryId
"""

@Dao
interface DiaryDao {
    @Query(PHOTO_ROWS + """
        WHERE (:start IS NULL OR d.diaryDate >= :start) AND (:end IS NULL OR d.diaryDate < :end)
        AND (:mood IS NULL OR EXISTS (SELECT 1 FROM diary_moods m WHERE m.diaryId = d.id AND m.mood = :mood)
            OR (d.mood = :mood AND NOT EXISTS (SELECT 1 FROM diary_moods m WHERE m.diaryId = d.id)))
        ORDER BY d.diaryDate DESC, d.diaryTime DESC, d.id DESC, i.sortOrder, i.id
    """)
    fun photoRows(start: LocalDate?, end: LocalDate?, mood: Int?): Flow<List<DiaryPhotoRow>>

    @Query(PHOTO_ROWS + " WHERE i.localPath = :path LIMIT 1")
    fun photoRow(path: String): Flow<DiaryPhotoRow?>

    @Query("""SELECT COUNT(*) AS total, COUNT(CASE WHEN labels != '!' THEN 1 END) AS complete,
        COUNT(CASE WHEN labels = '!' THEN 1 END) AS failed,
        COUNT(CASE WHEN labels IS NULL AND historical = 0 THEN 1 END) AS recent FROM diary_images""")
    fun photoStats(): Flow<DiaryPhotoStats>

    @Query("""SELECT * FROM diary_images WHERE labels IS NULL AND historical = :history
        ORDER BY createdAt DESC, id LIMIT 16""")
    suspend fun pendingPhotos(history: Boolean): List<DiaryImageEntity>

    @Query("UPDATE diary_images SET labels = :labels WHERE id = :id AND localPath = :path AND labels IS NULL")
    suspend fun setLabels(id: String, path: String, labels: String)

    @Query("UPDATE diary_images SET labels = NULL, historical = 1 WHERE :all OR labels = '!'")
    suspend fun resetLabels(all: Boolean)

    @Query("SELECT COUNT(*) FROM diaries")
    fun observeDiaryCount(): Flow<Int>

    @Transaction
    @Query(
        """
        SELECT * FROM diaries
        WHERE diaryDate >= :startDate AND diaryDate < :endDateExclusive
        ORDER BY diaryDate DESC, diaryTime DESC
        """,
    )
    fun observeDiaries(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<List<DiaryWithImages>>

    @Transaction
    @Query("SELECT * FROM diaries WHERE id = :id")
    fun observeDiary(id: String): Flow<DiaryWithImages?>

    @Transaction
    @Query(
        """
        SELECT * FROM diaries
        WHERE diaryDate = :date
        ORDER BY updatedAt DESC, diaryTime DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getLatestDiaryOnDate(date: LocalDate): DiaryWithImages?

    @Query(
        """
        SELECT COUNT(*) FROM diaries
        """ + DIARY_FILTER + """
        """,
    )
    suspend fun countDiaries(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        keyword: String,
        mood: Int?,
    ): Int

    @Transaction
    @Query(
        """
        SELECT * FROM diaries
        """ + DIARY_FILTER + """
        ORDER BY diaryDate, diaryTime, id
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getDiaryPageAscending(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        keyword: String,
        mood: Int?,
        limit: Int,
        offset: Int,
    ): List<DiaryWithImages>

    @Transaction
    @Query(
        """
        SELECT * FROM diaries
        """ + DIARY_FILTER + """
        ORDER BY diaryDate DESC, diaryTime DESC, id DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getDiaryPageDescending(
        startDate: LocalDate?,
        endDateExclusive: LocalDate?,
        keyword: String,
        mood: Int?,
        limit: Int,
        offset: Int,
    ): List<DiaryWithImages>

    @Query(
        """
        SELECT
            COUNT(DISTINCT diaryDate) AS recordDays,
            COUNT(*) AS diaryCount,
            COALESCE(SUM(
                LENGTH(REPLACE(REPLACE(REPLACE(REPLACE(content, ' ', ''), CHAR(10), ''), CHAR(13), ''), CHAR(9), ''))
            ), 0) AS totalCharacterCount,
            COALESCE(AVG(
                LENGTH(REPLACE(REPLACE(REPLACE(REPLACE(content, ' ', ''), CHAR(10), ''), CHAR(13), ''), CHAR(9), ''))
            ), 0.0) AS averageCharacterCount,
            COALESCE(MAX(
                LENGTH(REPLACE(REPLACE(REPLACE(REPLACE(content, ' ', ''), CHAR(10), ''), CHAR(13), ''), CHAR(9), ''))
            ), 0) AS longestCharacterCount
        FROM diaries
        WHERE diaryDate >= :startDate AND diaryDate < :endDateExclusive
        """,
    )
    fun observePeriodSummary(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<DiaryPeriodSummary>

    @Query(
        """
        SELECT
            CAST(SUBSTR(d.diaryDate, 6, 2) AS INTEGER) AS month,
            COUNT(DISTINCT d.diaryDate) AS recordDays,
            COUNT(*) AS diaryCount,
            COALESCE(SUM(
                LENGTH(REPLACE(REPLACE(REPLACE(REPLACE(d.content, ' ', ''), CHAR(10), ''), CHAR(13), ''), CHAR(9), ''))
            ), 0) AS totalCharacterCount,
            MAX(d.diaryDate) AS lastDiaryDate,
            (
                SELECT image.localPath
                FROM diaries AS latest
                JOIN diary_images AS image ON image.diaryId = latest.id
                WHERE latest.diaryDate >= :startDate
                  AND latest.diaryDate < :endDateExclusive
                  AND SUBSTR(latest.diaryDate, 6, 2) = SUBSTR(d.diaryDate, 6, 2)
                ORDER BY latest.diaryDate DESC, latest.diaryTime DESC, image.sortOrder, image.id
                LIMIT 1
            ) AS thumbnailPath
        FROM diaries AS d
        WHERE d.diaryDate >= :startDate AND d.diaryDate < :endDateExclusive
        GROUP BY SUBSTR(d.diaryDate, 6, 2)
        ORDER BY month
        """,
    )
    fun observeMonthAggregates(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<List<DiaryMonthAggregate>>

    @Query(
        """
        SELECT diary_moods.mood AS mood, COUNT(*) AS count
        FROM diary_moods
        INNER JOIN diaries ON diaries.id = diary_moods.diaryId
        WHERE diaries.diaryDate >= :startDate
          AND diaries.diaryDate < :endDateExclusive
        GROUP BY diary_moods.mood
        ORDER BY count DESC, diary_moods.mood
        """,
    )
    fun observeMoodCounts(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<List<DiaryMoodAggregate>>

    @Query(
        """
        SELECT
            CAST(SUBSTR(diaries.diaryDate, 6, 2) AS INTEGER) AS month,
            diary_moods.mood AS mood,
            COUNT(*) AS count
        FROM diary_moods
        INNER JOIN diaries ON diaries.id = diary_moods.diaryId
        WHERE diaries.diaryDate >= :startDate
          AND diaries.diaryDate < :endDateExclusive
        GROUP BY SUBSTR(diaries.diaryDate, 6, 2), diary_moods.mood
        ORDER BY month, diary_moods.mood
        """,
    )
    fun observeMonthlyMoodCounts(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): Flow<List<DiaryMonthlyMoodAggregate>>

    @Query(
        """
        SELECT DISTINCT diaryDate
        FROM diaries
        WHERE diaryDate >= :startDate AND diaryDate < :endDateExclusive
        ORDER BY diaryDate
        """,
    )
    suspend fun getDistinctDiaryDates(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
    ): List<LocalDate>

    @Query(
        """
        SELECT id, diaryDate, content
        FROM diaries
        WHERE diaryDate >= :startDate AND diaryDate < :endDateExclusive
        ORDER BY diaryDate, diaryTime, id
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getContentBatch(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
        limit: Int,
        offset: Int,
    ): List<DiaryContentBatchItem>

    @Upsert
    suspend fun upsertDiary(diary: DiaryEntity)

    @Upsert
    suspend fun upsertImages(images: List<DiaryImageEntity>)

    @Upsert
    suspend fun upsertMoods(moods: List<DiaryMoodEntity>)

    @Query("SELECT * FROM diary_images WHERE diaryId = :diaryId ORDER BY sortOrder")
    suspend fun getImages(diaryId: String): List<DiaryImageEntity>

    @Query("DELETE FROM diary_images WHERE diaryId = :diaryId")
    suspend fun deleteImages(diaryId: String)

    @Query("DELETE FROM diary_moods WHERE diaryId = :diaryId")
    suspend fun deleteMoods(diaryId: String)

    @Query("DELETE FROM diaries WHERE id = :id")
    suspend fun deleteDiary(id: String): Int

    @Query("SELECT * FROM diaries ORDER BY diaryDate, diaryTime")
    suspend fun getAllDiaries(): List<DiaryEntity>

    @Query("SELECT * FROM diary_images ORDER BY diaryId, sortOrder")
    suspend fun getAllImages(): List<DiaryImageEntity>

    @Query("SELECT * FROM diary_moods ORDER BY diaryId, mood")
    suspend fun getAllMoods(): List<DiaryMoodEntity>

    @Query("DELETE FROM diaries")
    suspend fun clearAllDiaries()
}
