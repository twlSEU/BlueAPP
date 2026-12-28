package com.example.blue.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.blue.core.database.AppDatabase
import com.example.blue.data.local.RecordPhotos
import com.example.blue.data.local.entity.RecordKind
import com.example.blue.feature.reminder.RecordReminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import com.example.blue.data.local.entity.NumericRecordEntity
import com.example.blue.data.local.entity.RecordTypeEntity
import com.example.blue.data.local.entity.RecordTypeOverview
import kotlinx.coroutines.flow.Flow

interface RecordRepository {
    fun observeTypes(): Flow<List<RecordTypeOverview>>
    fun observeType(id: String): Flow<RecordTypeEntity?>
    fun observeRecords(typeId: String): Flow<List<NumericRecordEntity>>
    suspend fun getType(id: String): RecordTypeEntity?
    suspend fun getRecord(id: String): NumericRecordEntity?
    suspend fun saveType(type: RecordTypeEntity)
    suspend fun saveRecord(record: NumericRecordEntity, source: Uri? = null)
    suspend fun previousPhoto(id: String, at: Long, exclude: String?): String?
    suspend fun syncReminders()
    suspend fun deleteType(id: String)
    suspend fun deleteRecord(id: String)
}

internal fun validateRecordType(type: RecordTypeEntity) {
    require(type.name.isNotBlank() && type.name.trim().length <= 24) { "项目名称请填写 1–24 个字" }
    require(type.unit.trim().length <= 12) { "单位最多填写 12 个字" }
    require(type.reminderMinute == null || type.reminderMinute in 0..1439) { "提醒时间无效" }
    require(type.reminderDays in 1..127) { "请至少选择一天" }
}

internal fun validateNumericRecord(record: NumericRecordEntity) {
    require(record.value != null || record.photo != null) { "请添加照片或数值" }
    record.value?.let { require(it.isFinite() && kotlin.math.abs(it) <= 1_000_000_000_000.0) { "请填写有效数值，绝对值不超过一万亿" } }
    require(record.note.length <= 200) { "备注最多填写 200 个字" }
}

class OfflineRecordRepository(private val database: AppDatabase, context: Context) : RecordRepository {
    private val dao = database.recordDao()
    private val photos = RecordPhotos(context)
    private val reminders = RecordReminders(context, dao)
    override suspend fun syncReminders() = reminders.sync()
    override suspend fun previousPhoto(id: String, at: Long, exclude: String?) = dao.previousPhoto(id, at, exclude)
    override fun observeTypes() = dao.observeTypes()
    override fun observeType(id: String) = dao.observeType(id)
    override fun observeRecords(typeId: String) = dao.observeRecords(typeId)
    override suspend fun getType(id: String) = dao.getType(id)
    override suspend fun getRecord(id: String) = dao.getRecord(id)

    override suspend fun saveType(type: RecordTypeEntity) {
        validateRecordType(type)
        withContext(NonCancellable + Dispatchers.IO) {
            dao.upsertType(type.copy(name = type.name.trim(), unit = type.unit.trim()))
            reminders.sync()
        }
    }

    override suspend fun saveRecord(record: NumericRecordEntity, source: Uri?) {
        withContext(Dispatchers.IO + NonCancellable) {
            val imported = source?.let(photos::import)
            val next = record.copy(note = record.note.trim(), photo = imported ?: record.photo)
            val previous = try {
                database.withTransaction {
                    val type = requireNotNull(dao.getType(record.typeId)) { "记录项目已不存在" }
                    val old = dao.getRecord(record.id)
                    require(old == null || old.typeId == type.id)
                    require(imported != null || next.photo == null || next.photo == old?.photo)
                    validateNumericRecord(next)
                    require((type.kind == RecordKind.PHOTO) == (next.value == null)) { "请检查记录类型" }
                    require(type.kind != RecordKind.NUMBER || next.photo == null)
                    dao.upsertRecord(next)
                    old?.photo
                }
            } catch (e: Throwable) {
                imported?.let { photos.file(it).delete() }
                throw e
            }
            if (previous != null && previous != next.photo) photos.file(previous).delete()
            reminders.sync()
        }
    }

    override suspend fun deleteType(id: String) {
        withContext(Dispatchers.IO + NonCancellable) {
            database.withTransaction { dao.photos(id).also { dao.deleteType(id) } }
                .forEach { photos.file(it).delete() }
            reminders.sync()
        }
    }

    override suspend fun deleteRecord(id: String) {
        withContext(Dispatchers.IO + NonCancellable) {
            database.withTransaction { dao.getRecord(id)?.photo.also { dao.deleteRecord(id) } }
                ?.let { photos.file(it).delete() }
            reminders.sync()
        }
    }
}
