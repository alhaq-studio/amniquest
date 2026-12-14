package com.alhaq.amniquest.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Local offline cache of the user's accountability groups.
 */
@Entity(tableName = "AccountabilityGroupCache")
data class AccountabilityGroupCache(
    @PrimaryKey val id: String,
    val name: String,
    val myRole: String,
    val memberCount: Int,
    val nudgesMuted: Boolean,
    val updatedAtMs: Long
)

/**
 * Links a local quest to an accountability group when opt-in sharing is enabled.
 */
@Entity(
    tableName = "QuestGroupLink",
    primaryKeys = ["questId", "groupId"]
)
data class QuestGroupLink(
    val questId: String,
    val groupId: String,
    val sharedLabel: String,
    val shareEnabled: Boolean,
    val updatedAtMs: Long
)

/**
 * Idempotent offline-first queue for quest completion metadata check-ins.
 */
@Entity(tableName = "PendingCheckinOutbox")
data class PendingCheckinOutbox(
    @PrimaryKey val clientEventId: String,
    val groupId: String,
    val questId: String,
    val questLabel: String,
    val status: String,
    val streak: Int,
    val checkinDate: String,
    val attemptCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface CommunityDao {
    @Query("SELECT * FROM AccountabilityGroupCache ORDER BY name ASC")
    fun observeCachedGroups(): Flow<List<AccountabilityGroupCache>>

    @Query("SELECT * FROM AccountabilityGroupCache ORDER BY name ASC")
    suspend fun getCachedGroups(): List<AccountabilityGroupCache>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedGroups(groups: List<AccountabilityGroupCache>)

    @Query("DELETE FROM AccountabilityGroupCache")
    suspend fun clearCachedGroups()

    @Query("DELETE FROM AccountabilityGroupCache WHERE myRole != 'official_circle'")
    suspend fun clearPrivateCachedGroups()

    @Query("DELETE FROM AccountabilityGroupCache WHERE myRole = 'official_circle'")
    suspend fun clearOfficialCachedGroups()

    @Query("SELECT * FROM QuestGroupLink WHERE questId = :questId")
    suspend fun getLinksForQuest(questId: String): List<QuestGroupLink>

    @Query("SELECT * FROM QuestGroupLink WHERE questId = :questId AND shareEnabled = 1")
    suspend fun getEnabledLinksForQuest(questId: String): List<QuestGroupLink>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestGroupLink(link: QuestGroupLink)

    @Query("DELETE FROM QuestGroupLink WHERE questId = :questId AND groupId = :groupId")
    suspend fun deleteQuestGroupLink(questId: String, groupId: String)

    @Query("DELETE FROM QuestGroupLink WHERE groupId = :groupId")
    suspend fun deleteLinksForGroup(groupId: String)

    @Query("DELETE FROM QuestGroupLink")
    suspend fun clearQuestGroupLinks()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOutbox(item: PendingCheckinOutbox)

    @Query("SELECT * FROM PendingCheckinOutbox ORDER BY createdAtMs ASC LIMIT 50")
    suspend fun getPendingOutbox(): List<PendingCheckinOutbox>

    @Query("UPDATE PendingCheckinOutbox SET attemptCount = attemptCount + 1 WHERE clientEventId = :clientEventId")
    suspend fun incrementOutboxAttempt(clientEventId: String)

    @Query("DELETE FROM PendingCheckinOutbox WHERE clientEventId = :clientEventId")
    suspend fun deleteOutboxItem(clientEventId: String)

    @Query("DELETE FROM PendingCheckinOutbox WHERE attemptCount >= :maxAttempts")
    suspend fun pruneFailedOutbox(maxAttempts: Int = 10)

    @Query("DELETE FROM PendingCheckinOutbox")
    suspend fun clearOutbox()
}
