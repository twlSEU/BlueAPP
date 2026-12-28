package com.example.blue.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class RecordKind(val label: String) {
    NUMBER("数值"), PHOTO("图片"), BOTH("数值＋图片")
}

@Entity(tableName = "record_types")
data class RecordTypeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val unit: String,
    val createdAt: Long,
    val updatedAt: Long,
    val kind: RecordKind = RecordKind.NUMBER,
    val reminderMinute: Int? = null,
    val reminderDays: Int = 127,
    val skipRecorded: Boolean = true,
    val cameraGuide: Boolean = false,
)

@Entity(
    tableName = "numeric_records",
    foreignKeys = [ForeignKey(
        entity = RecordTypeEntity::class,
        parentColumns = ["id"],
        childColumns = ["typeId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index(value = ["typeId", "recordedAt", "createdAt", "id"])],
)
data class NumericRecordEntity(
    @PrimaryKey val id: String,
    val typeId: String,
    val value: Double?,
    val recordedAt: Long,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
    val photo: String? = null,
)

data class RecordTypeOverview(
    val id: String,
    val name: String,
    val unit: String,
    val recordCount: Int,
    val latestValue: Double?,
    val latestRecordedAt: Long?,
    val latestPhoto: String? = null,
    val reminderMinute: Int? = null,
    val reminderDays: Int = 127,
    val kind: RecordKind = RecordKind.NUMBER,
    val dayCount: Int = 0,
)
