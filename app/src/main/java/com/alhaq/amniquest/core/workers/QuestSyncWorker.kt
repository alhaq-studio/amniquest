package com.alhaq.amniquest.core.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.QuestRepositoryEntryPoint
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.backed.repositories.UserRepositoryEntryPoint
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.SyncStatus

internal fun resolveMergeQuest(
    local: CommonQuestInfo?,
    remote: CommonQuestInfo,
    userId: String
): CommonQuestInfo {
    if (local != null && !local.synced && local.last_updated > remote.last_updated) {
        return if (local.user_id == userId) local else local.copy(user_id = userId)
    }
    return remote.copy(user_id = userId, synced = true)
}

class QuestSyncWorker(
    val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val userRepository: UserRepository by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            UserRepositoryEntryPoint::class.java
        ).userRepository()
    }

    private val questRepository: QuestRepository by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            QuestRepositoryEntryPoint::class.java
        ).questRepository()
    }

    companion object {
        const val EXTRA_IS_FIRST_TIME = "is_first_time"
        const val EXTRA_IS_PULL_SPECIFIC_QUEST = "is_for_specific_quest"
        const val EXTRA_FORCE_OVERWRITE_LOCAL = "force_overwrite_local"
    }

    override suspend fun doWork(): Result {
        if (userRepository.userInfo.isAnonymous || !userRepository.isCloudSyncEnabled()) {
            Log.d("QuestSyncWorker", "Skipping quest sync: offline mode or cloud sync disabled")
            sendSyncBroadcast(SyncStatus.OVER)
            return Result.success()
        }
        val sessionUserId = Supabase.awaitSession()
        val userId = sessionUserId ?: userRepository.getUserId()
        if (sessionUserId.isNullOrBlank() || userId.isBlank()) {
            AppDiagnosticLogger.logWarning("QuestSyncWorker", "Skipping quest sync: no active Supabase session")
            sendSyncBroadcast(SyncStatus.OVER)
            return Result.failure()
        }

        runCatching { setForegroundAsync(createForegroundInfo(context)) }
        val isFirstTime = inputData.getBoolean(EXTRA_IS_FIRST_TIME, false)
        val forceOverwriteLocal = inputData.getBoolean(EXTRA_FORCE_OVERWRITE_LOCAL, false)
        val specificQuestId = inputData.getString(EXTRA_IS_PULL_SPECIFIC_QUEST)

        sendSyncBroadcast(SyncStatus.ONGOING)

        try {
            performSync(isFirstTime, forceOverwriteLocal, specificQuestId)
        } catch (e: CancellationException) {
            sendSyncBroadcast(SyncStatus.OVER)
            throw e
        } catch (e: Exception) {
            Log.e("QuestSyncWorker", "Sync failed", e)
            AppDiagnosticLogger.logError("QuestSyncWorker", "Quest sync failed", e)
            sendSyncBroadcast(SyncStatus.OVER)
            return Result.failure()
        }

        sendSyncBroadcast(SyncStatus.OVER)
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo(context)
    }

    private suspend fun performSync(
        isFirstTime: Boolean,
        forceOverwriteLocal: Boolean,
        pullForSpecific: String?
    ) {
        val userId = userRepository.getUserId()
        Log.d("QuestSyncWorker", "Starting quest sync for $userId, firstTime=$isFirstTime, forceOverwrite=$forceOverwriteLocal")

        when {
            forceOverwriteLocal -> performForceOverwriteFromRemote(userId)
            isFirstTime -> performFirstTimeSync(userId)
            pullForSpecific != null -> pushAndPullForSpecific(userId, pullForSpecific)
            else -> performRegularSync()
        }

        Log.d("QuestSyncWorker", "Quest sync completed successfully")
    }

    private suspend fun performForceOverwriteFromRemote(userId: String) {
        val remoteQuests = Supabase.supabase
            .postgrest["quests"]
            .select {
                filter { eq("user_id", userId) }
            }
            .decodeList<CommonQuestInfo>()

        questRepository.clearAll()
        questRepository.upsertAll(remoteQuests.map { it.copy(user_id = userId, synced = true) })
        Log.d("QuestSyncWorker", "Force overwrite completed, replaced local with ${remoteQuests.size} remote quests")
    }

    private suspend fun performFirstTimeSync(userId: String) {
        val remoteQuests = Supabase.supabase
            .postgrest["quests"]
            .select {
                filter { eq("user_id", userId) }
            }
            .decodeList<CommonQuestInfo>()

        remoteQuests.forEach { remoteQuest ->
            try {
                val localQuest = questRepository.getQuestById(remoteQuest.id)
                val mergedQuest = resolveMergeQuest(localQuest, remoteQuest, userId)
                questRepository.upsertQuest(mergedQuest)
            } catch (e: Exception) {
                Log.e("QuestSyncWorker", "First-time sync failed $remoteQuest", e)
            }
        }

        // Push any local unSynced quests to cloud after pulling remote quests
        performRegularSync()

        Log.d("QuestSyncWorker", "First time sync completed, synced ${remoteQuests.size} remote quests")
    }

    private suspend fun performRegularSync() {
        val userId = userRepository.getUserId()
        val unSyncedQuests = questRepository.getUnSyncedQuests().first()

        unSyncedQuests.forEach { quest ->
            try {
                val questToSync = if (quest.user_id.isBlank() || quest.user_id == "null" || quest.user_id != userId) {
                    quest.copy(user_id = userId)
                } else quest
                Supabase.supabase.postgrest["quests"].upsert(questToSync)
                if (questToSync != quest) {
                    questRepository.upsertQuest(questToSync)
                }
                questRepository.markAsSynced(quest.id)
            } catch (e: Exception) {
                Log.e("QuestSyncWorker", "Regular sync failed $quest", e)
            }
        }

        Log.d("QuestSyncWorker", "Regular sync completed, synced ${unSyncedQuests.size} quests")
    }

    private suspend fun pushAndPullForSpecific(userId: String, questId: String) {
        val localQuest = questRepository.getQuestById(questId)
        val questToPush = localQuest?.let {
            if (it.user_id.isBlank() || it.user_id == "null" || it.user_id != userId) {
                it.copy(user_id = userId)
            } else it
        }
        val remoteQuest = Supabase.supabase
            .postgrest["quests"]
            .select {
                filter {
                    eq("user_id", userId)
                    eq("id", questId)
                }
            }
            .decodeSingleOrNull<CommonQuestInfo>()

        when {
            questToPush != null && remoteQuest == null -> {
                Supabase.supabase.postgrest["quests"].upsert(questToPush)
                if (questToPush != localQuest) {
                    questRepository.upsertQuest(questToPush)
                }
            }
            questToPush == null && remoteQuest != null -> questRepository.upsertQuest(remoteQuest)
            questToPush != null && remoteQuest != null -> {
                if (questToPush.last_updated > remoteQuest.last_updated) {
                    Supabase.supabase.postgrest["quests"].upsert(questToPush)
                    if (questToPush != localQuest) {
                        questRepository.upsertQuest(questToPush)
                    }
                } else {
                    questRepository.upsertQuest(remoteQuest)
                }
            }
        }

        if (localQuest != null) questRepository.markAsSynced(questId)
    }

    private fun sendSyncBroadcast(status: SyncStatus) {
        val intent = android.content.Intent("launcher.launcher.quest_sync")
        intent.putExtra("status", status.ordinal)
        applicationContext.sendBroadcast(intent)
    }
}

private fun createForegroundInfo(context: Context): ForegroundInfo {
    val channelId = "quest_sync_channel"
    val channelName = "Quest Sync"

    val channel = NotificationChannel(
        channelId,
        channelName,
        NotificationManager.IMPORTANCE_LOW
    )
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(channel)

    val notification = NotificationCompat.Builder(context, channelId)
        .setContentTitle("Syncing quests")
        .setContentText("Quest data is being synced with server…")
        .setSmallIcon(android.R.drawable.stat_notify_sync)
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ForegroundInfo(70, notification, FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    } else {
        ForegroundInfo(70, notification)
    }

}
