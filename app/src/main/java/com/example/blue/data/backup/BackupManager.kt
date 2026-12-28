package com.example.blue.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.blue.core.database.AppDatabase
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.RecordPhotos
import com.example.blue.data.local.entity.RecordKind
import com.example.blue.feature.reminder.RecordReminders
import com.example.blue.data.local.TimeImageStorage
import com.example.blue.data.local.entity.ExpenseTopic
import com.example.blue.data.local.entity.TopicExclusion
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.local.entity.DiaryEntity
import com.example.blue.data.local.entity.DiaryImageEntity
import com.example.blue.data.local.entity.DiaryMoodEntity
import com.example.blue.data.local.entity.DiaryMoodIds
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.SleepSource
import com.example.blue.data.local.entity.TimeEventEntity
import com.example.blue.data.local.entity.TimeEventType
import com.example.blue.data.local.entity.TimeProfileEntity
import com.example.blue.data.local.entity.RecordTypeEntity
import com.example.blue.data.local.entity.NumericRecordEntity
import com.example.blue.data.repository.validateRecordType
import com.example.blue.data.repository.validateNumericRecord
import com.example.blue.model.AccountType
import com.example.blue.data.categoriesForRestore
import com.example.blue.data.local.entity.CategoryNotice
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupInfo(
    val exportedAt: Long,
    val diaryCount: Int,
    val accountCount: Int,
    val imageCount: Int,
    val sleepCount: Int = 0,
    val timeEventCount: Int = 0,
    val recordTypeCount: Int = 0,
    val numericRecordCount: Int = 0,
)

enum class RestoreMode { MERGE, REPLACE }

class BackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val imageStorage: DiaryImageStorage,
    private val timeImageStorage: TimeImageStorage,
    private val onDiaryPhotosRestored: () -> Unit = {},
) {
    private val recordPhotos = RecordPhotos(context)

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val diaryDao = database.diaryDao()
        val accountDao = database.accountDao()
        val sleepRecordDao = database.sleepRecordDao()
        val diaries = diaryDao.getAllDiaries()
        val availableImages = diaryDao.getAllImages().filter { image ->
            imageStorage.fileFor(image.localPath).isFile
        }
        val moods = diaryDao.getAllMoods()
        val (accounts, categories, topics) = database.withTransaction {
            val dao = database.expenseTopicDao()
            Triple(accountDao.getAllEntries(), accountDao.getAllCategories(), dao.exportTopics() to dao.exportExclusions())
        }
        val sleeps = sleepRecordDao.getAllRecords()
        val timeDao = database.timeDao()
        val timeProfile = timeDao.getProfile()
        val timeEvents = timeDao.getAllEvents()
        val recordDao = database.recordDao()
        val (recordTypes, numericRecords) = database.withTransaction {
            recordDao.getAllTypes() to recordDao.getAllRecords()
        }
        val availableTimeImages = timeEvents.mapNotNull(TimeEventEntity::imagePath).distinct().mapNotNull { path ->
            timeImageStorage.fileFor(path).takeIf(File::isFile)
        }
        val recordImages = numericRecords.mapNotNull { it.photo }.distinct().map(recordPhotos::file)
        require(recordImages.all { it.isFile && it.length() in 1..MAX_IMAGE_BYTES }) { "有记录照片缺失或过大，无法完整备份" }
        require(recordImages.sumOf { it.length() } + availableTimeImages.sumOf { it.length() } +
            availableImages.sumOf { imageStorage.fileFor(it.localPath).length() } < MAX_BACKUP_BYTES) { "照片总量超过备份容量" }
        val manifest = JSONObject().apply {
            put("formatVersion", FORMAT_VERSION)
            put("categoryCatalog", 10)
            put(
                "appVersion",
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown",
            )
            put("exportedAt", System.currentTimeMillis())
            put("diaryCount", diaries.size)
            put("accountCount", accounts.size)
            put("sleepCount", sleeps.size)
            put("timeEventCount", timeEvents.size)
            put("recordTypeCount", recordTypes.size)
            put("numericRecordCount", numericRecords.size)
            put("imageCount", availableImages.size + availableTimeImages.size + recordImages.size)
        }
        context.contentResolver.openOutputStream(uri)?.use { output ->
            ZipOutputStream(output.buffered()).use { zip ->
                writeText(zip, "manifest.json", manifest.toString())
                writeText(zip, "diaries.json", diariesJson(diaries, availableImages, moods).toString())
                writeText(zip, "accounts.json", JSONArray().also { result ->
                    accounts.forEach { result.put(accountJson(it)) }
                }.toString())
                writeText(zip, "categories.json", JSONArray().also { result ->
                    categories.forEach { result.put(categoryJson(it)) }
                }.toString())
                writeText(zip, "sleeps.json", JSONArray().also { result ->
                    sleeps.forEach { result.put(sleepJson(it)) }
                }.toString())
                writeText(
                    zip,
                    "time.json",
                    timeJson(profile = timeProfile, events = timeEvents, availableImages = availableTimeImages).toString(),
                )
                writeText(zip, "topics.json", topicsJson(topics.first, topics.second).toString())
                writeText(zip, "accounts.csv", accountsCsv(accounts, categories.associateBy { it.id }))
                writeText(zip, "records.json", recordsJson(recordTypes, numericRecords).toString())
                recordImages.forEach { file ->
                    zip.putNextEntry(ZipEntry("record_images/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
                availableImages.forEach { image ->
                    val file = imageStorage.fileFor(image.localPath)
                    require(file.length() <= MAX_IMAGE_BYTES) { "图片文件过大，无法导出：${file.name}" }
                    zip.putNextEntry(ZipEntry("images/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
                availableTimeImages.forEach { file ->
                    require(file.length() <= MAX_IMAGE_BYTES) { "图片文件过大，无法导出：${file.name}" }
                    zip.putNextEntry(ZipEntry("time_images/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } ?: error("无法创建备份文件")
    }

    suspend fun inspect(uri: Uri): BackupInfo = withContext(Dispatchers.IO) {
        val file = copyToTemp(uri)
        try {
            ZipFile(file).use { zip -> parseManifest(readText(zip, "manifest.json")).info }
        } finally {
            file.delete()
        }
    }

    suspend fun restore(uri: Uri, mode: RestoreMode) = withContext(Dispatchers.IO) {
        val backup = copyToTemp(uri)
        val staging = File(context.cacheDir, "restore_${UUID.randomUUID()}").also(File::mkdirs)
        val diaryStaging = File(staging, "diaries").also(File::mkdirs)
        val timeStaging = File(staging, "time").also(File::mkdirs)
        val imageDirectory = imageStorage.fileFor(DiaryImageStorage.DIRECTORY_NAME)
        val timeImageDirectory = timeImageStorage.fileFor(TimeImageStorage.DIRECTORY_NAME)
        val filesPresentBeforeRestore = imageDirectory.listFiles().orEmpty().toSet()
        val timeFilesPresentBeforeRestore = timeImageDirectory.listFiles().orEmpty().toSet()
        val recordStaging = File(staging, "records").also(File::mkdirs)
        val installedFiles = mutableListOf<File>()
        var databaseCommitted = false
        try {
            ZipFile(backup).use { zip ->
                val manifest = parseManifest(readText(zip, "manifest.json"))
                val categories = parseCategories(JSONArray(readText(zip, "categories.json")))
                val topics = if (manifest.formatVersion >= TOPIC_BACKUP_VERSION) {
                    parseTopics(JSONArray(readText(zip, "topics.json")))
                } else emptyList()
                val accounts = parseAccounts(JSONArray(readText(zip, "accounts.json")))
                val diaries = parseDiaries(JSONArray(readText(zip, "diaries.json")), zip, diaryStaging)
                val sleeps = if (manifest.formatVersion >= SLEEP_BACKUP_VERSION) {
                    parseSleeps(JSONArray(readText(zip, "sleeps.json")))
                } else {
                    emptyList()
                }
                val timeData = if (manifest.formatVersion >= TIME_BACKUP_VERSION) {
                    parseTimeData(JSONObject(readText(zip, "time.json")), zip, timeStaging)
                } else {
                    TimeBackupData(profile = null, events = emptyList())
                }

                val recordData = if (manifest.formatVersion >= RECORD_BACKUP_VERSION) {
                    parseRecordData(JSONObject(readText(zip, "records.json")), zip, recordStaging, manifest.formatVersion)
                } else RecordBackupData(emptyList(), emptyList())

                diaryStaging.listFiles().orEmpty().forEach { source ->
                    val destination = imageStorage.fileFor(
                        "${DiaryImageStorage.DIRECTORY_NAME}/${source.name}",
                    )
                    destination.parentFile?.mkdirs()
                    source.copyTo(destination, overwrite = false)
                    installedFiles += destination
                }
                timeStaging.listFiles().orEmpty().forEach { source ->
                    val destination = timeImageStorage.fileFor(
                        "${TimeImageStorage.DIRECTORY_NAME}/${source.name}",
                    )
                    destination.parentFile?.mkdirs()
                    source.copyTo(destination, overwrite = false)
                    installedFiles += destination
                }

                recordStaging.listFiles().orEmpty().forEach { source ->
                    val target = recordPhotos.file(source.name)
                    recordPhotos.directory.mkdirs()
                    check(target.createNewFile()) { "无法恢复记录照片" }
                    installedFiles += target
                    source.inputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
                }
                val removableRecordPhotos = recordData.records.mapNotNullTo(mutableSetOf()) { it.photo }
                val obsoleteMergedImagePaths = mutableSetOf<String>()
                val obsoleteMergedTimeImagePaths = mutableSetOf<String>()
                database.withTransaction {
                    val accountDao = database.accountDao()
                    val diaryDao = database.diaryDao()
                    val sleepRecordDao = database.sleepRecordDao()
                    val timeDao = database.timeDao()
                    val recordDao = database.recordDao()
                    if (mode == RestoreMode.REPLACE) {
                        database.expenseTopicDao().clear()
                        accountDao.clearAllEntries()
                        accountDao.clearAllCategories()
                        accountDao.clearCategoryNotices()
                        diaryDao.clearAllDiaries()
                        sleepRecordDao.clearAllRecords()
                        timeDao.clearEvents()
                        timeDao.clearProfile()
                        recordDao.getAllRecords().mapNotNullTo(removableRecordPhotos) { it.photo }
                        recordDao.clearTypes()
                    }
                    val plan = categoriesForRestore(
                        categories, accountDao.getAllCategories(),
                        legacy = manifest.formatVersion < EXPENSE_CATEGORY_VERSION,
                        oldCatalog = manifest.categoryCatalog < 10,
                        usedIds = accounts.mapTo(mutableSetOf()) { it.categoryId },
                    )
                    plan.categories.forEach { accountDao.upsertCategory(it) }
                    accountDao.addCategoryNotices(plan.promotedNames.map(::CategoryNotice))
                    accounts.forEach { entry ->
                        val target = plan.redirects[entry.categoryId]
                        accountDao.upsertEntry(if (target == null) entry else entry.copy(categoryId = target))
                    }
                    val topicDao = database.expenseTopicDao()
                    val localTopics = topicDao.exportTopics().associateBy { it.id }
                    for ((topic, exclusions) in topics) {
                        if ((localTopics[topic.id]?.updatedAt ?: Long.MIN_VALUE) > topic.updatedAt) continue
                        topicDao.save(topic)
                        topicDao.clearExclusions(topic.id)
                        exclusions.forEach { topicDao.exclude(it) }
                    }
                    diaries.forEach { item ->
                        if (mode == RestoreMode.MERGE) {
                            obsoleteMergedImagePaths += diaryDao.getImages(item.diary.id)
                                .map(DiaryImageEntity::localPath)
                        }
                        diaryDao.upsertDiary(item.diary)
                        diaryDao.deleteImages(item.diary.id)
                        if (item.images.isNotEmpty()) diaryDao.upsertImages(item.images)
                        diaryDao.deleteMoods(item.diary.id)
                        if (item.moods.isNotEmpty()) diaryDao.upsertMoods(item.moods)
                    }
                    if (mode == RestoreMode.REPLACE) {
                        sleeps.forEach { sleepRecordDao.upsertRecord(it) }
                    } else {
                        sleeps.forEach { imported ->
                            val existingOnDate = sleepRecordDao.getRecord(imported.recordDate)
                            when {
                                existingOnDate == null -> {
                                    val idCollision = sleepRecordDao.getRecordById(imported.id)
                                    sleepRecordDao.upsertRecord(
                                        if (idCollision == null) imported else imported.copy(id = UUID.randomUUID().toString()),
                                    )
                                }
                                imported.updatedAt >= existingOnDate.updatedAt -> {
                                    sleepRecordDao.upsertRecord(
                                        imported.copy(
                                            id = existingOnDate.id,
                                            createdAt = existingOnDate.createdAt,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    recordData.types.forEach { imported ->
                        val existing = recordDao.getType(imported.id)
                        if (existing == null || imported.updatedAt >= existing.updatedAt) {
                            val kind = if (existing?.kind == RecordKind.BOTH && imported.kind == RecordKind.NUMBER)
                                RecordKind.BOTH else imported.kind
                            recordDao.upsertType(imported.copy(createdAt = existing?.createdAt ?: imported.createdAt, kind = kind))
                        }
                    }
                    recordData.records.forEach { imported ->
                        val existing = recordDao.getRecord(imported.id)
                        require(existing == null || existing.typeId == imported.typeId) { "备份中的数据与已有记录项目不匹配" }
                        if (existing == null || imported.updatedAt >= existing.updatedAt) {
                            existing?.photo?.let(removableRecordPhotos::add)
                            recordDao.upsertRecord(imported.copy(createdAt = existing?.createdAt ?: imported.createdAt))
                            imported.photo?.let(removableRecordPhotos::remove)
                        }
                    }
                    timeData.profile?.let { profile -> timeDao.upsertProfile(profile) }
                    timeData.events.forEach { imported ->
                        val existing = timeDao.getEvent(imported.id)
                        when {
                            existing == null -> timeDao.upsertEvent(imported)
                            mode == RestoreMode.REPLACE || imported.updatedAt >= existing.updatedAt -> {
                                existing.imagePath?.let(obsoleteMergedTimeImagePaths::add)
                                timeDao.upsertEvent(imported.copy(createdAt = existing.createdAt))
                            }
                        }
                    }
                }
                databaseCommitted = true
                onDiaryPhotosRestored()
                removableRecordPhotos.forEach { recordPhotos.file(it).delete() }
                RecordReminders(context, database.recordDao()).sync()

                if (mode == RestoreMode.REPLACE) {
                    filesPresentBeforeRestore.forEach { oldFile -> runCatching { oldFile.delete() } }
                    timeFilesPresentBeforeRestore.forEach { oldFile -> runCatching { oldFile.delete() } }
                } else {
                    val importedPaths = diaries.flatMap { item -> item.images.map(DiaryImageEntity::localPath) }.toSet()
                    (obsoleteMergedImagePaths - importedPaths).forEach { path ->
                        runCatching { imageStorage.fileFor(path).delete() }
                    }
                    val referencedTimePaths = database.timeDao().getAllEvents()
                        .mapNotNull(TimeEventEntity::imagePath)
                        .toSet()
                    val importedTimePaths = timeData.events.mapNotNull(TimeEventEntity::imagePath).toSet()
                    (obsoleteMergedTimeImagePaths + importedTimePaths - referencedTimePaths).forEach { path ->
                        runCatching { timeImageStorage.fileFor(path).delete() }
                    }
                }
            }
        } finally {
            if (!databaseCommitted) {
                installedFiles.forEach { file -> runCatching { file.delete() } }
            }
            backup.delete()
            staging.deleteRecursively()
        }
    }

    private fun diariesJson(
        diaries: List<DiaryEntity>,
        images: List<DiaryImageEntity>,
        moods: List<DiaryMoodEntity>,
    ): JSONArray {
        val byDiary = images.groupBy { it.diaryId }
        val moodsByDiary = moods.groupBy { it.diaryId }
        return JSONArray().also { result ->
            diaries.forEach { diary ->
                result.put(JSONObject().apply {
                    put("id", diary.id)
                    put("date", diary.diaryDate.toString())
                    put("time", diary.diaryTime.toString())
                    put("content", diary.content)
                    put("mood", diary.mood ?: JSONObject.NULL)
                    put("moods", JSONArray().also { moodArray ->
                        moodsByDiary[diary.id]
                            .orEmpty()
                            .map(DiaryMoodEntity::mood)
                            .filter(DiaryMoodIds::isValid)
                            .distinct()
                            .sorted()
                            .forEach(moodArray::put)
                    })
                    put("createdAt", diary.createdAt)
                    put("updatedAt", diary.updatedAt)
                    put("images", JSONArray().also { imageArray ->
                        byDiary[diary.id].orEmpty().forEach { image ->
                            imageArray.put(JSONObject().apply {
                                put("id", image.id)
                                put("path", "images/${File(image.localPath).name}")
                                put("sortOrder", image.sortOrder)
                                put("createdAt", image.createdAt)
                                image.labels?.takeUnless { it == "!" }?.let { put("localLabelsV1", it) }
                            })
                        }
                    })
                })
            }
        }
    }

    private fun parseDiaries(
        array: JSONArray,
        zip: ZipFile,
        staging: File,
    ): List<ImportedDiary> {
        val result = mutableListOf<ImportedDiary>()
        for (index in 0 until array.length()) {
            val json = array.getJSONObject(index)
            val diaryId = json.getString("id")
            val legacyMood = json.optInt("mood", 0).takeIf { it in LEGACY_MOOD_RANGE }
            val moodArray = json.optJSONArray("moods")
            val importedMoodValues = if (moodArray == null) {
                listOfNotNull(legacyMood)
            } else {
                buildList {
                    for (moodIndex in 0 until moodArray.length()) {
                        moodArray.optInt(moodIndex, 0)
                            .takeIf(DiaryMoodIds::isValid)
                            ?.let(::add)
                    }
                }.distinct()
            }
            val importedImages = mutableListOf<DiaryImageEntity>()
            val imageArray = json.optJSONArray("images") ?: JSONArray()
            for (imageIndex in 0 until imageArray.length()) {
                val image = imageArray.getJSONObject(imageIndex)
                val backupPath = image.getString("path")
                val sourceName = File(backupPath).name
                require(backupPath == "images/$sourceName" && sourceName.isNotBlank()) {
                    "备份包含不安全的图片路径"
                }
                val entry = zip.getEntry(backupPath) ?: continue
                require(!entry.isDirectory) { "图片条目无效" }
                require(entry.size < 0L || entry.size <= MAX_IMAGE_BYTES) { "图片文件过大" }
                val fileName = "${UUID.randomUUID()}_$sourceName"
                zip.getInputStream(entry).use { input ->
                    File(staging, fileName).outputStream().use { output ->
                        copyWithLimit(input, output, MAX_IMAGE_BYTES)
                    }
                }
                importedImages += DiaryImageEntity(
                    id = image.optString("id", UUID.randomUUID().toString()),
                    diaryId = diaryId,
                    localPath = "${DiaryImageStorage.DIRECTORY_NAME}/$fileName",
                    sortOrder = image.optInt("sortOrder", imageIndex),
                    createdAt = image.optLong("createdAt", System.currentTimeMillis()),
                    historical = true,
                    labels = image.optString("localLabelsV1", "!")
                        .takeIf { it.isEmpty() || it.matches(Regex("[0-9]{1,3}(,[0-9]{1,3}){0,7}")) },
                )
            }
            result += ImportedDiary(
                diary = DiaryEntity(
                    id = diaryId,
                    diaryDate = LocalDate.parse(json.getString("date")),
                    diaryTime = LocalTime.parse(json.getString("time")),
                    content = json.optString("content"),
                    createdAt = json.optLong("createdAt"),
                    updatedAt = json.optLong("updatedAt"),
                    mood = importedMoodValues.minOrNull(),
                ),
                images = importedImages,
                moods = importedMoodValues.map { mood ->
                    DiaryMoodEntity(diaryId = diaryId, mood = mood)
                },
            )
        }
        return result
    }

    private fun parseCategories(array: JSONArray): List<AccountCategoryEntity> =
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            AccountCategoryEntity(
                id = item.getString("id"),
                name = item.getString("name"),
                type = AccountType.valueOf(item.getString("type")),
                isDefault = item.optBoolean("isDefault"),
                isActive = item.optBoolean("isActive", true),
                createdAt = item.optLong("createdAt"),
                updatedAt = item.optLong("updatedAt"),
            )
        }

    private fun parseAccounts(array: JSONArray): List<AccountEntryEntity> =
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            AccountEntryEntity(
                id = item.getString("id"),
                entryDate = LocalDate.parse(item.getString("date")),
                entryTime = LocalTime.parse(item.getString("time")),
                type = AccountType.valueOf(item.getString("type")),
                amountInCents = item.getLong("amountInCents"),
                name = item.getString("name"),
                categoryId = item.getString("categoryId"),
                note = item.optString("note").ifBlank { null },
                createdAt = item.optLong("createdAt"),
                updatedAt = item.optLong("updatedAt"),
            )
        }

    private fun parseSleeps(array: JSONArray): List<SleepRecordEntity> {
        val records = List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val sleepDateTime = LocalDateTime.parse(item.getString("sleepDateTime"))
            val wakeDateTime = item.optString("wakeDateTime")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let(LocalDateTime::parse)
            require(wakeDateTime == null || wakeDateTime > sleepDateTime) {
                "睡眠记录的起床时间无效"
            }
            SleepRecordEntity(
                id = item.getString("id"),
                recordDate = LocalDate.parse(item.getString("recordDate")),
                sleepDateTime = sleepDateTime,
                wakeDateTime = wakeDateTime,
                source = SleepSource.valueOf(item.getString("source")),
                isEstimated = item.optBoolean("isEstimated"),
                note = item.optString("note").ifBlank { null },
                createdAt = item.optLong("createdAt"),
                updatedAt = item.optLong("updatedAt"),
            )
        }
        require(records.map(SleepRecordEntity::recordDate).distinct().size == records.size) {
            "备份包含重复日期的睡眠记录"
        }
        require(records.map(SleepRecordEntity::id).distinct().size == records.size) {
            "备份包含重复的睡眠记录 ID"
        }
        return records
    }

    private fun timeJson(
        profile: TimeProfileEntity?,
        events: List<TimeEventEntity>,
        availableImages: List<File>,
    ): JSONObject {
        val availableNames = availableImages.map(File::getName).toSet()
        return JSONObject().apply {
            put("age", profile?.age ?: JSONObject.NULL)
            put("birthday", profile?.birthday?.toString() ?: JSONObject.NULL)
            put(
                "events",
                JSONArray().also { result ->
                    events.forEach { event ->
                        val imageName = event.imagePath?.let(::File)?.name?.takeIf(availableNames::contains)
                        result.put(
                            JSONObject().apply {
                                put("id", event.id)
                                put("title", event.title)
                                put("date", event.eventDate.toString())
                                put("type", event.type.name)
                                put("imagePath", imageName?.let { "time_images/$it" } ?: JSONObject.NULL)
                                put("createdAt", event.createdAt)
                                put("updatedAt", event.updatedAt)
                            },
                        )
                    }
                },
            )
        }
    }

    private fun parseTimeData(
        json: JSONObject,
        zip: ZipFile,
        staging: File,
    ): TimeBackupData {
        val age = if (json.isNull("age")) null else json.getInt("age").also {
            require(it in 0..80) { "备份中的年龄无效" }
        }
        val birthday = json.optString("birthday")
            .takeIf { it.isNotBlank() && it != "null" }
            ?.let(LocalDate::parse)
            ?.also { require(!it.isAfter(LocalDate.now())) { "备份中的生日无效" } }
        val profile = if (age != null || birthday != null) {
            TimeProfileEntity(age = age ?: 0, birthday = birthday)
        } else {
            null
        }
        val array = json.optJSONArray("events") ?: JSONArray()
        val events = List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val imagePath = item.optString("imagePath")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { backupPath ->
                    val sourceName = File(backupPath).name
                    require(backupPath == "time_images/$sourceName" && sourceName.isNotBlank()) {
                        "备份包含不安全的时光图片路径"
                    }
                    val entry = zip.getEntry(backupPath) ?: return@let null
                    require(!entry.isDirectory) { "时光图片条目无效" }
                    require(entry.size < 0L || entry.size <= MAX_IMAGE_BYTES) { "时光图片文件过大" }
                    val fileName = "${UUID.randomUUID()}_$sourceName"
                    zip.getInputStream(entry).use { input ->
                        File(staging, fileName).outputStream().use { output ->
                            copyWithLimit(input, output, MAX_IMAGE_BYTES)
                        }
                    }
                    "${TimeImageStorage.DIRECTORY_NAME}/$fileName"
                }
            TimeEventEntity(
                id = item.getString("id"),
                title = item.getString("title").trim().also { require(it.isNotBlank()) { "时光事件名称不能为空" } },
                eventDate = LocalDate.parse(item.getString("date")),
                type = TimeEventType.valueOf(item.getString("type")),
                imagePath = imagePath,
                createdAt = item.optLong("createdAt"),
                updatedAt = item.optLong("updatedAt"),
            )
        }
        require(events.map(TimeEventEntity::id).distinct().size == events.size) {
            "备份包含重复的时光事件 ID"
        }
        return TimeBackupData(profile = profile, events = events)
    }

    private fun recordsJson(types: List<RecordTypeEntity>, records: List<NumericRecordEntity>) = JSONObject().apply {
        put("types", JSONArray().also { result ->
            types.forEach { type -> result.put(JSONObject().apply {
                put("id", type.id); put("name", type.name); put("unit", type.unit)
                put("kind", type.kind.name)
                put("reminderMinute", type.reminderMinute)
                put("reminderDays", type.reminderDays)
                put("skipRecorded", type.skipRecorded)
                put("cameraGuide", type.cameraGuide)
                put("createdAt", type.createdAt); put("updatedAt", type.updatedAt)
            }) }
        })
        put("records", JSONArray().also { result ->
            records.forEach { record -> result.put(JSONObject().apply {
                put("id", record.id); put("typeId", record.typeId); put("value", record.value ?: JSONObject.NULL)
                record.photo?.let { put("photo", "record_images/$it") }
                put("recordedAt", record.recordedAt); put("note", record.note)
                put("createdAt", record.createdAt); put("updatedAt", record.updatedAt)
            }) }
        })
    }

    private fun parseRecordData(json: JSONObject, zip: ZipFile, staging: File, version: Int): RecordBackupData {
        val withPhotos = version >= RECORD_PHOTO_VERSION
        val used = mutableSetOf<String>()
        var remaining = MAX_BACKUP_BYTES
        fun restorePhoto(path: String): String {
            val name = path.removePrefix("record_images/")
            require(path == "record_images/$name" && used.add(name)) { "记录照片路径无效或重复" }
            val ext = recordPhotos.file(name).extension
            val entry = zip.getEntry(path) ?: error("备份缺少记录照片")
            require(!entry.isDirectory && entry.size in 1..minOf(remaining, MAX_IMAGE_BYTES)) { "记录照片大小无效" }
            val image = File(staging, "${UUID.randomUUID()}.$ext")
            zip.getInputStream(entry).use { input ->
                image.outputStream().use { copyWithLimit(input, it, minOf(remaining, MAX_IMAGE_BYTES)) }
            }
            remaining -= image.length()
            RecordPhotos.verify(image)
            return image.name
        }
        val typesArray = json.getJSONArray("types")
        val types = (0 until typesArray.length()).map { index ->
            val item = typesArray.getJSONObject(index)
            RecordTypeEntity(item.getString("id"), item.getString("name"), item.getString("unit"), item.getLong("createdAt"), item.getLong("updatedAt"),
                kind = if (withPhotos) RecordKind.valueOf(item.getString("kind")) else RecordKind.NUMBER,
                reminderMinute = if (withPhotos && !item.isNull("reminderMinute")) item.getInt("reminderMinute") else null,
                reminderDays = item.optInt("reminderDays", 127), skipRecorded = item.optBoolean("skipRecorded", true),
                cameraGuide = item.optBoolean("cameraGuide", false))
                .also { require(it.id.isNotBlank()) { "备份中的记录项目 ID 为空" }; validateRecordType(it) }
        }
        val recordsArray = json.getJSONArray("records")
        val typeIds = types.associateBy { it.id }
        require(typeIds.size == types.size) { "备份包含重复的记录项目 ID" }
        val records = (0 until recordsArray.length()).map { index ->
            val item = recordsArray.getJSONObject(index)
            NumericRecordEntity(
                item.getString("id"), item.getString("typeId"), if (withPhotos && item.isNull("value")) null else item.getDouble("value"),
                item.getLong("recordedAt"), item.getString("note"), item.getLong("createdAt"), item.getLong("updatedAt"),
                photo = if (withPhotos && !item.isNull("photo")) restorePhoto(item.getString("photo")) else null,
            ).also {
                require(it.id.isNotBlank() && it.typeId in typeIds) { "备份中的数据缺少对应记录项目" }
                val kind = typeIds.getValue(it.typeId).kind
                require((kind == RecordKind.PHOTO) == (it.value == null) && (kind != RecordKind.NUMBER || it.photo == null)) {
                    "备份数据与项目类型不匹配"
                }
                validateNumericRecord(it)
            }
        }
        require(records.map { it.id }.toSet().size == records.size) { "备份包含重复的数据 ID" }
        return RecordBackupData(types, records)
    }

    private fun parseManifest(text: String): ParsedManifest {
        val json = JSONObject(text)
        val formatVersion = json.getInt("formatVersion")
        require(formatVersion in MIN_SUPPORTED_FORMAT_VERSION..FORMAT_VERSION) { "不支持的备份版本" }
        return ParsedManifest(
            formatVersion = formatVersion,
            categoryCatalog = json.optInt("categoryCatalog", 0),
            info = BackupInfo(
                exportedAt = json.getLong("exportedAt"),
                diaryCount = json.optInt("diaryCount"),
                accountCount = json.optInt("accountCount"),
                sleepCount = json.optInt("sleepCount"),
                timeEventCount = json.optInt("timeEventCount"),
                recordTypeCount = json.optInt("recordTypeCount"),
                numericRecordCount = json.optInt("numericRecordCount"),
                imageCount = json.optInt("imageCount"),
            ),
        )
    }

    private fun copyToTemp(uri: Uri): File {
        val target = File(context.cacheDir, "backup_${UUID.randomUUID()}.zip")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    copyWithLimit(input, output, MAX_BACKUP_BYTES)
                }
            } ?: error("无法读取备份文件")
            return target
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
    }

    private fun readText(zip: ZipFile, path: String): String {
        val entry = zip.getEntry(path) ?: error("备份缺少 $path")
        require(!entry.isDirectory) { "备份条目无效：$path" }
        require(entry.size < 0L || entry.size <= MAX_JSON_BYTES) { "备份数据过大" }
        val output = ByteArrayOutputStream()
        zip.getInputStream(entry).use { input -> copyWithLimit(input, output, MAX_JSON_BYTES) }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun writeText(zip: ZipOutputStream, path: String, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size.toLong() <= MAX_JSON_BYTES) { "导出数据过大：$path" }
        zip.putNextEntry(ZipEntry(path))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun accountJson(item: AccountEntryEntity) = JSONObject().apply {
        put("id", item.id)
        put("date", item.entryDate.toString())
        put("time", item.entryTime.toString())
        put("type", item.type.name)
        put("amountInCents", item.amountInCents)
        put("name", item.name)
        put("categoryId", item.categoryId)
        put("note", item.note)
        put("createdAt", item.createdAt)
        put("updatedAt", item.updatedAt)
    }

    private fun categoryJson(item: AccountCategoryEntity) = JSONObject().apply {
        put("id", item.id)
        put("name", item.name)
        put("type", item.type.name)
        put("isDefault", item.isDefault)
        put("isActive", item.isActive)
        put("createdAt", item.createdAt)
        put("updatedAt", item.updatedAt)
    }

    private fun sleepJson(item: SleepRecordEntity) = JSONObject().apply {
        put("id", item.id)
        put("recordDate", item.recordDate.toString())
        put("sleepDateTime", item.sleepDateTime.toString())
        put("wakeDateTime", item.wakeDateTime?.toString() ?: JSONObject.NULL)
        put("source", item.source.name)
        put("isEstimated", item.isEstimated)
        put("note", item.note)
        put("createdAt", item.createdAt)
        put("updatedAt", item.updatedAt)
    }

    private fun topicsJson(topics: List<ExpenseTopic>, exclusions: List<TopicExclusion>): JSONArray {
        val byTopic = exclusions.groupBy { it.topicId }
        return JSONArray().apply {
            topics.forEach { topic ->
                put(JSONObject().apply {
                    put("id", topic.id)
                    put("name", topic.name)
                    put("startAt", topic.startAt.toString())
                    put("endAt", topic.endAt.toString())
                    put("note", topic.note)
                    put("updatedAt", topic.updatedAt)
                    put("excluded", JSONArray(byTopic[topic.id].orEmpty().map { it.entryId }))
                })
            }
        }
    }

    private fun parseTopics(array: JSONArray): List<Pair<ExpenseTopic, List<TopicExclusion>>> =
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val topic = ExpenseTopic(
                item.getString("id"), item.getString("name"),
                LocalDateTime.parse(item.getString("startAt")), LocalDateTime.parse(item.getString("endAt")),
                item.getString("note"), item.getLong("updatedAt"),
            )
            val excluded = item.getJSONArray("excluded")
            topic to List(excluded.length()) { TopicExclusion(topic.id, excluded.getString(it)) }
        }

    private fun accountsCsv(
        accounts: List<AccountEntryEntity>,
        categories: Map<String, AccountCategoryEntity>,
    ) = buildString {
        append("日期,时间,类型,金额,名称,分类,备注\n")
        accounts.forEach { item ->
            append(
                listOf(
                    item.entryDate,
                    item.entryTime,
                    if (item.type == AccountType.INCOME) "收入" else "支出",
                    AmountUtils.formatCents(item.amountInCents),
                    item.name,
                    categories[item.categoryId]?.name.orEmpty(),
                    item.note.orEmpty(),
                ).joinToString(",") { value ->
                    "\"${value.toString().replace("\"", "\"\"")}\""
                },
            )
            append('\n')
        }
    }

    private data class ImportedDiary(
        val diary: DiaryEntity,
        val images: List<DiaryImageEntity>,
        val moods: List<DiaryMoodEntity>,
    )

    private data class ParsedManifest(
        val formatVersion: Int,
        val categoryCatalog: Int,
        val info: BackupInfo,
    )

    private data class TimeBackupData(
        val profile: TimeProfileEntity?,
        val events: List<TimeEventEntity>,
    )

    private data class RecordBackupData(val types: List<RecordTypeEntity>, val records: List<NumericRecordEntity>)

    private companion object {
        const val FORMAT_VERSION = 9
        const val RECORD_PHOTO_VERSION = 9
        const val TOPIC_BACKUP_VERSION = 8
        const val EXPENSE_CATEGORY_VERSION = 7
        const val MIN_SUPPORTED_FORMAT_VERSION = 1
        const val SLEEP_BACKUP_VERSION = 2
        const val TIME_BACKUP_VERSION = 3
        const val RECORD_BACKUP_VERSION = 6
        val LEGACY_MOOD_RANGE = 1..6
        const val MAX_JSON_BYTES = 64L * 1024 * 1024
        const val MAX_IMAGE_BYTES = 100L * 1024 * 1024
        const val MAX_BACKUP_BYTES = 2L * 1024 * 1024 * 1024

        fun copyWithLimit(
            input: InputStream,
            output: OutputStream,
            maxBytes: Long,
        ): Long {
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                require(total <= maxBytes) { "备份数据超过允许大小" }
                output.write(buffer, 0, read)
            }
            return total
        }
    }
}
