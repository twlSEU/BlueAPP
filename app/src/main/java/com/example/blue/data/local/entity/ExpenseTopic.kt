package com.example.blue.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Entity(tableName = "expense_topics")
data class ExpenseTopic(
    @PrimaryKey val id: String,
    val name: String,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    val note: String,
    val updatedAt: Long,
) {
    init {
        require(id.isNotBlank() && name.isNotBlank() && startAt <= endAt)
        require(listOf(startAt, endAt).all { it.second == 0 && it.nano == 0 && it.year in 1..9999 })
    }

    fun days() = ChronoUnit.DAYS.between(startAt.toLocalDate(), endAt.toLocalDate()).toInt() + 1
}

@Entity(
    tableName = "expense_topic_exclusions",
    primaryKeys = ["topicId", "entryId"],
    indices = [Index("entryId")],
    foreignKeys = [
        ForeignKey(ExpenseTopic::class, ["id"], ["topicId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AccountEntryEntity::class, ["id"], ["entryId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class TopicExclusion(val topicId: String, val entryId: String)
