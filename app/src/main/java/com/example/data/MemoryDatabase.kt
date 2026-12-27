package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class MemoryCategory(val label: String) {
    PERSONAL("Personal"),
    PREFERENCES("Preferences"),
    CONTACTS("Contacts"),
    ROUTINE("Routine"),
    PROJECTS("Projects"),
    CONTEXT("Context")
}

@Entity(tableName = "memories")
data class MemoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val content: String,
    val category: String = MemoryCategory.PERSONAL.name,
    val agentTag: String = "MAYA",
    val approved: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_logs")
data class AutomationLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val modeName: String,
    val command: String,
    val actionSummary: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class CreatorVideoStage(val label: String) {
    IDEA("Idea"),
    RESEARCH("Research"),
    SCRIPT("Script"),
    RECORDING("Recording"),
    EDITING("Editing"),
    THUMBNAIL("Thumbnail"),
    SEO("SEO"),
    APPROVAL("Approval"),
    SCHEDULED("Scheduled"),
    PUBLISHED("Published"),
    ANALYSIS("Analysis");

    fun next(): CreatorVideoStage {
        val values = entries
        val idx = values.indexOf(this)
        return if (idx in 0 until values.lastIndex) values[idx + 1] else this
    }
}

@Entity(tableName = "creator_videos")
data class CreatorVideo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val stage: String = CreatorVideoStage.IDEA.name,
    val sponsor: String = "",
    val dueDate: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntry>>

    @Query("SELECT * FROM memories WHERE approved = 1 ORDER BY updatedAt DESC")
    fun observeApprovedMemories(): Flow<List<MemoryEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MemoryEntry): Long

    @Update
    suspend fun update(entry: MemoryEntry)

    @Delete
    suspend fun delete(entry: MemoryEntry)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AutomationLogDao {
    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeLogs(): Flow<List<AutomationLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AutomationLog): Long

    @Query("DELETE FROM automation_logs")
    suspend fun clearAll()
}

@Dao
interface CreatorVideoDao {
    @Query("SELECT * FROM creator_videos ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CreatorVideo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(video: CreatorVideo): Long

    @Update
    suspend fun update(video: CreatorVideo)

    @Delete
    suspend fun delete(video: CreatorVideo)
}

enum class ScheduledTaskType(val label: String) {
    BIRTHDAY("Birthday Greeting"),
    MUSIC_LAUNCH("Scheduled Music"),
    MESSAGE_QUEUE("Scheduled Message"),
    MORNING_BRIEFING("Morning Briefing")
}

@Entity(tableName = "scheduled_tasks")
data class ScheduledTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val taskType: String = ScheduledTaskType.BIRTHDAY.name,
    val target: String = "",
    val payload: String = "",
    val triggerAtMillis: Long,
    val repeatDaily: Boolean = false,
    val enabled: Boolean = true,
    val lastRunAt: Long = 0L
)

@Dao
interface ScheduledTaskDao {
    @Query("SELECT * FROM scheduled_tasks ORDER BY triggerAtMillis ASC")
    fun observeAll(): Flow<List<ScheduledTaskEntity>>

    @Query("SELECT * FROM scheduled_tasks WHERE enabled = 1 ORDER BY triggerAtMillis ASC")
    suspend fun getAllEnabled(): List<ScheduledTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: ScheduledTaskEntity): Long

    @Update
    suspend fun update(task: ScheduledTaskEntity)

    @Delete
    suspend fun delete(task: ScheduledTaskEntity)
}

@Database(
    entities = [
        MemoryEntry::class,
        AutomationLog::class,
        CreatorVideo::class,
        ScheduledTaskEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class MousomiDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun automationLogDao(): AutomationLogDao
    abstract fun creatorVideoDao(): CreatorVideoDao
    abstract fun scheduledTaskDao(): ScheduledTaskDao

    companion object {
        @Volatile
        private var instance: MousomiDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE memories ADD COLUMN agentTag TEXT NOT NULL DEFAULT 'MAYA'")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS call_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        callerName TEXT NOT NULL,
                        phoneNumber TEXT NOT NULL,
                        isSavedContact INTEGER NOT NULL DEFAULT 0,
                        direction TEXT NOT NULL DEFAULT 'INCOMING',
                        handledBy TEXT NOT NULL DEFAULT 'USER',
                        durationSec INTEGER NOT NULL DEFAULT 0,
                        transcriptSummary TEXT NOT NULL DEFAULT '',
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scheduled_tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        taskType TEXT NOT NULL DEFAULT 'BIRTHDAY',
                        target TEXT NOT NULL DEFAULT '',
                        payload TEXT NOT NULL DEFAULT '',
                        triggerAtMillis INTEGER NOT NULL,
                        repeatDaily INTEGER NOT NULL DEFAULT 0,
                        enabled INTEGER NOT NULL DEFAULT 1,
                        lastRunAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS call_records")
            }
        }

        fun getInstance(context: Context): MousomiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MousomiDatabase::class.java,
                    "mousomi_memory_core.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
