package com.example.blue.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.example.blue.data.availableCategoryName
import com.example.blue.data.defaultsFor
import com.example.blue.data.expensesV10
import com.example.blue.data.incomeV10
import com.example.blue.data.retiredIncomeV10
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.blue.data.local.dao.ExpenseTopicDao
import com.example.blue.data.local.entity.ExpenseTopic
import com.example.blue.data.local.entity.TopicExclusion
import com.example.blue.data.local.dao.AccountDao
import com.example.blue.data.local.dao.DiaryDao
import com.example.blue.data.local.dao.HomeDao
import com.example.blue.data.local.dao.SleepRecordDao
import com.example.blue.data.local.dao.TimeDao
import com.example.blue.data.local.dao.RecordDao
import com.example.blue.data.local.entity.RecordTypeEntity
import com.example.blue.data.local.entity.NumericRecordEntity
import com.example.blue.data.local.entity.AccountCategoryEntity
import com.example.blue.data.local.entity.CategoryNotice
import com.example.blue.data.local.entity.AccountEntryEntity
import com.example.blue.data.local.entity.DiaryEntity
import com.example.blue.data.local.entity.DiaryImageEntity
import com.example.blue.data.local.entity.DiaryMoodEntity
import com.example.blue.data.local.entity.SleepRecordEntity
import com.example.blue.data.local.entity.TimeEventEntity
import com.example.blue.data.local.entity.TimeProfileEntity
import com.example.blue.model.AccountType

@Database(
    entities = [
        DiaryEntity::class,
        DiaryImageEntity::class,
        DiaryMoodEntity::class,
        AccountEntryEntity::class,
        ExpenseTopic::class,
        TopicExclusion::class,
        AccountCategoryEntity::class,
        CategoryNotice::class,
        SleepRecordEntity::class,
        TimeProfileEntity::class,
        TimeEventEntity::class,
        RecordTypeEntity::class,
        NumericRecordEntity::class,
    ],
    version = 12,
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun homeDao(): HomeDao

    abstract fun diaryDao(): DiaryDao

    abstract fun expenseTopicDao(): ExpenseTopicDao

    abstract fun accountDao(): AccountDao

    abstract fun sleepRecordDao(): SleepRecordDao

    abstract fun timeDao(): TimeDao

    abstract fun recordDao(): RecordDao

    companion object {
        const val DATABASE_NAME = "life_record.db"

        // An empty category list can be intentional after users delete the last category.
        val INITIAL_CATEGORIES = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                for (type in AccountType.entries) {
                    defaultsFor(type).entries.forEachIndexed { index, (id, name) ->
                        db.execSQL(
                            """INSERT INTO account_categories(id,name,type,isDefault,isActive,createdAt,updatedAt)
                               VALUES (?,?,?,1,1,?,?)""",
                            arrayOf<Any>(id, name, type.name, now + index, now),
                        )
                    }
                }
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE diaries ADD COLUMN mood INTEGER")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sleep_records (
                        id TEXT NOT NULL,
                        recordDate TEXT NOT NULL,
                        sleepDateTime TEXT NOT NULL,
                        wakeDateTime TEXT,
                        source TEXT NOT NULL,
                        isEstimated INTEGER NOT NULL,
                        note TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_sleep_records_recordDate " +
                        "ON sleep_records(recordDate)",
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS time_profiles (
                        id INTEGER NOT NULL,
                        age INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS time_events (
                        id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        eventDate TEXT NOT NULL,
                        type TEXT NOT NULL,
                        imagePath TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_time_events_type ON time_events(type)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_time_events_eventDate ON time_events(eventDate)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE time_profiles ADD COLUMN birthday TEXT")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS diary_moods (
                        diaryId TEXT NOT NULL,
                        mood INTEGER NOT NULL,
                        PRIMARY KEY(diaryId, mood),
                        FOREIGN KEY(diaryId) REFERENCES diaries(id)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_diary_moods_mood ON diary_moods(mood)",
                )
                // Copy every legacy single mood into the new relation. The old
                // column stays in place so older backups remain compatible.
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO diary_moods(diaryId, mood)
                    SELECT id, mood FROM diaries
                    WHERE mood BETWEEN 1 AND 6
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS record_types (
                        id TEXT NOT NULL, name TEXT NOT NULL, unit TEXT NOT NULL,
                        createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS numeric_records (
                        id TEXT NOT NULL, typeId TEXT NOT NULL, value REAL NOT NULL,
                        recordedAt INTEGER NOT NULL, note TEXT NOT NULL,
                        createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(id),
                        FOREIGN KEY(typeId) REFERENCES record_types(id)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS index_numeric_records_typeId_recordedAt_createdAt_id
                    ON numeric_records(typeId, recordedAt, createdAt, id)
                """.trimIndent())
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Freeze v8 names here so later picker changes cannot alter this migration.
                val renamed = mapOf(
                    "default-expense-2" to "生活用品",
                    "default-expense-5" to "医疗健康",
                    "default-expense-6" to "学习办公",
                    "default-expense-9" to "其他支出",
                )
                val occupied = mutableSetOf<String>()
                db.query("SELECT name FROM account_categories WHERE type = 'EXPENSE'").use {
                    while (it.moveToNext()) occupied.add(it.getString(0))
                }
                for ((id, name) in renamed) {
                    if (name in occupied) {
                        val customName = availableCategoryName(name, occupied)
                        db.execSQL(
                            "UPDATE account_categories SET name = ? WHERE type = 'EXPENSE' AND isDefault = 0 AND name = ?",
                            arrayOf(customName, name),
                        )
                        occupied.add(customName)
                    }
                    db.execSQL(
                        "UPDATE account_categories SET name = ? WHERE id = ? AND isDefault = 1 AND type = 'EXPENSE'",
                        arrayOf(name, id),
                    )
                }
                db.execSQL(
                    """
                    UPDATE account_categories SET isActive = 0
                    WHERE type = 'EXPENSE' AND isDefault = 1
                    AND id IN ('default-expense-3', 'default-expense-7', 'default-expense-8')
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE expense_topics (
                        id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, startAt TEXT NOT NULL,
                        endAt TEXT NOT NULL, note TEXT NOT NULL, updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE expense_topic_exclusions (
                        topicId TEXT NOT NULL, entryId TEXT NOT NULL, PRIMARY KEY(topicId, entryId),
                        FOREIGN KEY(topicId) REFERENCES expense_topics(id) ON DELETE CASCADE,
                        FOREIGN KEY(entryId) REFERENCES account_entries(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX index_expense_topic_exclusions_entryId ON expense_topic_exclusions(entryId)")
                db.execSQL("DROP INDEX IF EXISTS index_account_entries_type")
                db.execSQL("CREATE INDEX index_account_entries_type_entryDate_entryTime_id ON account_entries(type, entryDate, entryTime, id)")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE category_notices (name TEXT NOT NULL PRIMARY KEY)")
                for (id in retiredIncomeV10) {
                    db.execSQL(
                        """DELETE FROM account_categories WHERE type='INCOME' AND id=? AND isDefault=1
                           AND NOT EXISTS (SELECT 1 FROM account_entries WHERE categoryId=?)""",
                        arrayOf(id, id),
                    )
                    db.execSQL(
                        "UPDATE account_categories SET isDefault=0 WHERE type='INCOME' AND id=? AND isDefault=1",
                        arrayOf(id),
                    )
                }
                promoteDefaults(db, "EXPENSE", expensesV10)
                promoteDefaults(db, "INCOME", incomeV10)
            }

            private fun promoteDefaults(db: SupportSQLiteDatabase, type: String, defaults: Map<String, String>) {
                val names = mutableMapOf<String, String>()
                db.query("SELECT id, name FROM account_categories WHERE type=?", arrayOf(type)).use { rows ->
                    while (rows.moveToNext()) names[rows.getString(1)] = rows.getString(0)
                }
                val now = System.currentTimeMillis()
                for ((id, name) in defaults) {
                    val previous = names[name]?.takeIf { it != id }
                    if (previous != null) {
                        // Free the unique (type, name) first, keeping the referenced category alive.
                        val temporary = availableCategoryName(name, names.keys)
                        db.execSQL("UPDATE account_categories SET name=? WHERE id=?", arrayOf(temporary, previous))
                        db.execSQL("INSERT OR IGNORE INTO category_notices(name) VALUES (?)", arrayOf(name))
                    }
                    db.execSQL(
                        """INSERT OR IGNORE INTO account_categories(id,name,type,isDefault,isActive,createdAt,updatedAt)
                           VALUES (?,?,?,1,1,?,?)""", arrayOf<Any>(id, name, type, now, now),
                    )
                    db.execSQL(
                        "UPDATE account_categories SET name=?, isDefault=1, isActive=1 WHERE id=? AND type=?",
                        arrayOf(name, id, type),
                    )
                    if (previous != null) {
                        // Do not replace account_entries: their IDs are referenced by expense topics.
                        db.execSQL("UPDATE account_entries SET categoryId=? WHERE categoryId=?", arrayOf(id, previous))
                        db.execSQL("DELETE FROM account_categories WHERE id=?", arrayOf(previous))
                    }
                }
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE record_types ADD COLUMN kind TEXT NOT NULL DEFAULT 'NUMBER'")
                db.execSQL("ALTER TABLE record_types ADD COLUMN reminderMinute INTEGER")
                db.execSQL("ALTER TABLE record_types ADD COLUMN reminderDays INTEGER NOT NULL DEFAULT 127")
                db.execSQL("ALTER TABLE record_types ADD COLUMN skipRecorded INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE record_types ADD COLUMN cameraGuide INTEGER NOT NULL DEFAULT 0")
                // An image-only entry has no measurement. Keep all historical values, including zero.
                db.execSQL("""CREATE TABLE record_entries_new (
                    id TEXT NOT NULL PRIMARY KEY, typeId TEXT NOT NULL, value REAL,
                    recordedAt INTEGER NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL, photo TEXT,
                    FOREIGN KEY(typeId) REFERENCES record_types(id) ON DELETE CASCADE)""")
                db.execSQL("""INSERT INTO record_entries_new
                    SELECT id, typeId, value, recordedAt, note, createdAt, updatedAt, NULL FROM numeric_records""")
                db.execSQL("DROP TABLE numeric_records")
                db.execSQL("ALTER TABLE record_entries_new RENAME TO numeric_records")
                db.execSQL("""CREATE INDEX index_numeric_records_typeId_recordedAt_createdAt_id
                    ON numeric_records(typeId, recordedAt, createdAt, id)""")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE diary_images ADD COLUMN labels TEXT")
                db.execSQL("ALTER TABLE diary_images ADD COLUMN historical INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
        )
    }
}
