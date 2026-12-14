package com.alhaq.amniquest.data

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
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.json
import java.util.UUID
import javax.inject.Singleton

/**
 * Stores information about quests which are common to all integration types
 *
 * @property title this should be unique as it also acts as a primary key
 * @property reward the coins rewarded for that quest
 * @property integration_id id
 * @property selected_days the days on which it can be performed
 * @property auto_destruct format yyyy-mm-dd
 * @property time_range format startHour,endHour, says when between what time range the quest is to be completed
 * @property created_on
 * @property quest_json stores additional integration specific information here
 */
@Entity
@Serializable
@TypeConverters(BaseQuestConverter::class)
data class CommonQuestInfo(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val user_id: String = Supabase.currentUserIdOrNull() ?: "",
    var title: String = "",
    var reward: Int = 5,
    var integration_id : BaseIntegrationId = BaseIntegrationId.DEEP_FOCUS,
    var selected_days: Set<DayOfWeek> = emptySet(),
    var auto_destruct: String = "9999-12-31",
    var time_range: List<Int> = listOf(0,24),
    var created_on : String = getCurrentDate(),
    var last_completed_on: String = "0001-01-01",
    var instructions: String = "",
    var quest_json: String = "",
    var is_destroyed : Boolean = false,
    @Transient
    var synced: Boolean = false,
    var last_updated: Long = System.currentTimeMillis(),  // Epoch millis
    var isHardLock: Boolean = false,
    var startMinuteOfDay: Int? = null,
    var endMinuteOfDay: Int? = null,
    var dailyWindowShiftMinutes: Int = 0,
    var targetStartMinuteOfDay: Int? = null,
    var blockScope: String = "DISTRACTIONS_ONLY",
    var customBlockedPackages: Set<String> = emptySet(),
    var focusDurationMinutes: Int = 0,
    var focusDailyDeltaMinutes: Int = 0,
    var focusTargetMinutes: Int = 0,
    @Transient
    var autoCompleteOnWindowEnd: Boolean = false
)


object BaseQuestConverter {

    @TypeConverter
    fun fromDayOfWeekSet(set: Set<DayOfWeek>): String = json.encodeToString(set.toList())

    @TypeConverter
    fun toDayOfWeekSet(jsonStr: String): Set<DayOfWeek> =
        json.decodeFromString<List<DayOfWeek>>(jsonStr).toSet()

    @TypeConverter
    fun fromTimeRange(range: List<Int>): String = json.encodeToString(range)

    @TypeConverter
    fun toTimeRange(jsonStr: String): List<Int> = json.decodeFromString(jsonStr)

    @TypeConverter
    fun fromIntegrationId(id: BaseIntegrationId): String = id.name

    @TypeConverter
    fun toIntegrationId(name: String): BaseIntegrationId = BaseIntegrationId.valueOf(name)

    @TypeConverter
    fun fromStringSet(set: Set<String>): String = json.encodeToString(set.toList())

    @TypeConverter
    fun toStringSet(jsonStr: String): Set<String> =
        if (jsonStr.isBlank()) emptySet() else runCatching { json.decodeFromString<List<String>>(jsonStr).toSet() }.getOrDefault(emptySet())
}

@Dao
interface QuestDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuest(quest: CommonQuestInfo)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(quests: List<CommonQuestInfo>)

    @Query("DELETE FROM CommonQuestInfo")
    suspend fun deleteAll()

    @Query("SELECT * FROM CommonQuestInfo WHERE title = :title")
    suspend fun getQuest(title: String): CommonQuestInfo?


    @Query("SELECT * FROM CommonQuestInfo WHERE id = :id")
    suspend fun getQuestById(id: String): CommonQuestInfo?

    @Query("SELECT * FROM CommonQuestInfo")
    fun getAllQuests(): Flow<List<CommonQuestInfo>>

    @Query("SELECT * FROM CommonQuestInfo WHERE synced = 0")
    fun getUnSyncedQuests(): Flow<List<CommonQuestInfo>>

    @Query("SELECT * FROM CommonQuestInfo WHERE isHardLock = 1")
    fun getHardLockQuests(): Flow<List<CommonQuestInfo>>

    @Delete
    suspend fun deleteQuest(quest: CommonQuestInfo)

    @Query("DELETE FROM CommonQuestInfo WHERE title = :title")
    suspend fun deleteQuestByTitle(title: String)

    @Query("UPDATE CommonQuestInfo SET synced = 1 WHERE id = :id")
    suspend fun markAsSynced(id: String)

    @Query("DELETE FROM CommonQuestInfo")
    suspend fun clearAll()


    @Query("SELECT COUNT(*) FROM CommonQuestInfo")
    suspend fun getRowCount(): Int

    @Query("UPDATE CommonQuestInfo SET user_id = :newUserId, synced = 0 WHERE user_id = '' OR user_id = 'null'")
    suspend fun rebindUserQuests(newUserId: String)

}

@Database(
    entities = [
        CommonQuestInfo::class,
        AccountabilityGroupCache::class,
        QuestGroupLink::class,
        PendingCheckinOutbox::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(BaseQuestConverter::class)
abstract class QuestDatabase : RoomDatabase() {
    abstract fun questDao(): QuestDao
    abstract fun communityDao(): CommunityDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN startMinuteOfDay INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN endMinuteOfDay INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN dailyWindowShiftMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN targetStartMinuteOfDay INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN blockScope TEXT NOT NULL DEFAULT 'DISTRACTIONS_ONLY'")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN customBlockedPackages TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN focusDurationMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN focusDailyDeltaMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN focusTargetMinutes INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `AccountabilityGroupCache` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `myRole` TEXT NOT NULL, `memberCount` INTEGER NOT NULL, `nudgesMuted` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `QuestGroupLink` (`questId` TEXT NOT NULL, `groupId` TEXT NOT NULL, `sharedLabel` TEXT NOT NULL, `shareEnabled` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`questId`, `groupId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `PendingCheckinOutbox` (`clientEventId` TEXT NOT NULL, `groupId` TEXT NOT NULL, `questId` TEXT NOT NULL, `questLabel` TEXT NOT NULL, `status` TEXT NOT NULL, `streak` INTEGER NOT NULL, `checkinDate` TEXT NOT NULL, `attemptCount` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, PRIMARY KEY(`clientEventId`))"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE CommonQuestInfo ADD COLUMN autoCompleteOnWindowEnd INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}


@Module
@InstallIn(SingletonComponent::class)
object QuestModule {

    @Provides
    @Singleton
    fun provideQuestDatabase(@ApplicationContext context: Context): QuestDatabase {
        return Room.databaseBuilder(
                context,
                QuestDatabase::class.java,
                "quest_database"
            )
            .addMigrations(QuestDatabase.MIGRATION_2_3, QuestDatabase.MIGRATION_3_4, QuestDatabase.MIGRATION_4_5)
            .fallbackToDestructiveMigration(true)
            .build()
    }

    @Singleton
    @Provides
    fun provideQuestDao(db: QuestDatabase): QuestDao {
        return db.questDao()
    }

    @Singleton
    @Provides
    fun provideCommunityDao(db: QuestDatabase): CommunityDao {
        return db.communityDao()
    }

    @Provides
    @Singleton
    fun provideQuestRepository(dao: QuestDao): QuestRepository {
        return QuestRepository(dao)
    }
}

