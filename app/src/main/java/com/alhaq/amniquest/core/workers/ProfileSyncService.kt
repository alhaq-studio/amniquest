package com.alhaq.amniquest.core.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.backed.repositories.ProfileAvatarManager
import com.alhaq.amniquest.backed.repositories.UserRepositoryEntryPoint
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.data.SyncStatus
import com.alhaq.amniquest.data.UserInfo
import kotlinx.coroutines.CancellationException
import java.time.Instant

internal data class ProfileSyncResolution(
    val resolvedProfile: UserInfo,
    val shouldPushToRemote: Boolean
)

internal fun resolveProfileSync(
    local: UserInfo,
    remote: UserInfo?,
    userId: String,
    isFirstTimeSync: Boolean,
    forceOverwriteLocal: Boolean
): ProfileSyncResolution {
    if (remote == null) {
        return ProfileSyncResolution(
            resolvedProfile = local.copy(id = userId, isAnonymous = false, needsSync = false),
            shouldPushToRemote = true
        )
    }

    if (forceOverwriteLocal) {
        return ProfileSyncResolution(
            resolvedProfile = remote.copy(id = userId, isAnonymous = false, needsSync = false),
            shouldPushToRemote = false
        )
    }

    if (!isFirstTimeSync) {
        // Regular sync: most recent mutation wins so intentional coin spends or app unblocks are preserved
        val localIsNewerOrEqual = local.last_updated >= remote.last_updated
        return if (localIsNewerOrEqual) {
            ProfileSyncResolution(
                resolvedProfile = local.copy(id = userId, isAnonymous = false, needsSync = false),
                shouldPushToRemote = true
            )
        } else {
            ProfileSyncResolution(
                resolvedProfile = remote.copy(id = userId, isAnonymous = false, needsSync = false),
                shouldPushToRemote = false
            )
        }
    }

    val localIsFreshDefault = local.xp == 0 &&
            local.level == 1 &&
            local.coins == 90 &&
            !local.has_profile &&
            local.streak.currentStreak == 0 &&
            local.streak.longestStreak == 0

    if (localIsFreshDefault) {
        // Brand-new device connecting to an existing cloud account: pull full remote state cleanly
        return ProfileSyncResolution(
            resolvedProfile = remote.copy(id = userId, isAnonymous = false, needsSync = false),
            shouldPushToRemote = false
        )
    }

    val mergedInventory = HashMap(remote.inventory).apply {
        local.inventory.forEach { (item, count) ->
            this[item] = maxOf(this[item] ?: 0, count)
        }
    }
    val mergedAchievements = (remote.achievements + local.achievements).distinct()
    val mergedStreak = remote.streak.copy(
        currentStreak = maxOf(remote.streak.currentStreak, local.streak.currentStreak),
        longestStreak = maxOf(remote.streak.longestStreak, local.streak.longestStreak),
        lastCompletedDate = maxOf(remote.streak.lastCompletedDate, local.streak.lastCompletedDate),
        streakFailureHistory = remote.streak.streakFailureHistory + local.streak.streakFailureHistory
    )
    val mergedBlockedPackages = remote.blockedAndroidPackages.orEmpty() + local.blockedAndroidPackages.orEmpty()
    val mergedUnlockedPackages = HashMap<String, Long>(remote.unlockedAndroidPackages.orEmpty()).apply {
        local.unlockedAndroidPackages.orEmpty().forEach { (pkg, expiresAt) ->
            this[pkg] = maxOf(this[pkg] ?: 0L, expiresAt)
        }
    }
    val mergedFcmTokens = (remote.fcm_tokens + local.fcm_tokens).distinct()
    val earliestCreatedOn = if (remote.created_on.isBefore(local.created_on)) remote.created_on else local.created_on

    val preferRemoteBase = remote.last_updated >= local.last_updated ||
            (!local.has_profile && remote.has_profile)
    val base = if (preferRemoteBase) remote else local

    val merged = base.copy(
        id = userId,
        username = base.username.ifBlank { remote.username.ifBlank { local.username } },
        full_name = base.full_name.ifBlank { remote.full_name.ifBlank { local.full_name } },
        has_profile = remote.has_profile || local.has_profile,
        isAnonymous = false,
        needsSync = false,
        xp = maxOf(remote.xp, local.xp),
        level = maxOf(remote.level, local.level),
        coins = maxOf(remote.coins, local.coins),
        inventory = mergedInventory,
        achievements = mergedAchievements,
        streak = mergedStreak,
        blockedAndroidPackages = mergedBlockedPackages,
        unlockedAndroidPackages = mergedUnlockedPackages,
        fcm_tokens = mergedFcmTokens,
        created_on = earliestCreatedOn,
        last_updated = maxOf(remote.last_updated, local.last_updated)
    )

    val localContributedNewData = merged.xp != remote.xp ||
            merged.level != remote.level ||
            merged.coins != remote.coins ||
            merged.streak != remote.streak ||
            merged.inventory != remote.inventory ||
            merged.achievements.size != remote.achievements.size ||
            mergedBlockedPackages != remote.blockedAndroidPackages.orEmpty() ||
            mergedUnlockedPackages != remote.unlockedAndroidPackages.orEmpty() ||
            mergedFcmTokens.size != remote.fcm_tokens.size ||
            merged.has_profile != remote.has_profile ||
            merged.username != remote.username ||
            merged.full_name != remote.full_name ||
            !preferRemoteBase

    return ProfileSyncResolution(
        resolvedProfile = merged,
        shouldPushToRemote = localContributedNewData
    )
}

class ProfileSyncWorker(val appContext: Context, params: WorkerParameters) : CoroutineWorker(
    appContext,
    params
) {
    override suspend fun doWork(): Result {
        val isFirstTimeSync = inputData.getBoolean(EXTRA_IS_FIRST_TIME, false)
        val forceOverwriteLocal = inputData.getBoolean(EXTRA_FORCE_OVERWRITE_LOCAL, false)

        val entryPoint = EntryPointAccessors.fromApplication(applicationContext, UserRepositoryEntryPoint::class.java)
        val userRepository = entryPoint.userRepository()
        if (userRepository.userInfo.isAnonymous || !userRepository.isCloudSyncEnabled()) {
            Log.d("ProfileSyncWorker", "Skipping remote sync: offline mode or cloud sync disabled")
            sendSyncBroadcast(SyncStatus.OVER)
            return Result.success()
        }
        val sessionUserId = Supabase.awaitSession()
        val userId = sessionUserId ?: userRepository.getUserId()

        if (sessionUserId.isNullOrBlank() || userId.isBlank()) {
            AppDiagnosticLogger.logWarning("ProfileSyncWorker", "Skipping sync: no active Supabase session")
            sendSyncBroadcast(SyncStatus.OVER)
            return Result.failure()
        }

        runCatching { setForegroundAsync(createForegroundInfo(appContext)) }

        return try {
            performSync(isFirstTimeSync, forceOverwriteLocal, userRepository, userId)
            Log.d("ProfileSyncWorker", "Sync completed successfully")
            Result.success()
        } catch (e: CancellationException) {
            sendSyncBroadcast(SyncStatus.OVER)
            throw e
        } catch (e: Exception) {
            Log.e("ProfileSyncWorker", "Sync failed", e)
            AppDiagnosticLogger.logError("ProfileSyncWorker", "Profile sync failed", e)
            sendSyncBroadcast(SyncStatus.OVER)
            Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo(appContext)
    }

    private suspend fun performSync(
        isFirstTimeSync: Boolean,
        forceOverwriteLocal: Boolean,
        userRepository: com.alhaq.amniquest.backed.repositories.UserRepository,
        userId: String
    ) {
        Log.d("ProfileSyncWorker", "Starting sync for $userId (first=$isFirstTimeSync, forceOverwrite=$forceOverwriteLocal)")

        sendSyncBroadcast(SyncStatus.ONGOING)

        if (userRepository.userInfo.needsSync || userRepository.isAvatarPendingSync() || isFirstTimeSync || forceOverwriteLocal) {
            val profileRemote = Supabase.supabase.from("profiles")
                .select {
                    filter {
                        eq("id", userId)
                    }
                }
                .decodeSingleOrNull<UserInfo>()

            val resolution = resolveProfileSync(
                local = userRepository.userInfo,
                remote = profileRemote,
                userId = userId,
                isFirstTimeSync = isFirstTimeSync,
                forceOverwriteLocal = forceOverwriteLocal
            )

            var finalProfile = if (resolution.resolvedProfile.username.isBlank()) {
                resolution.resolvedProfile.copy(username = "user_${userId.take(8)}")
            } else {
                resolution.resolvedProfile
            }

            if (userRepository.isAvatarPendingSync() &&
                ProfileAvatarManager.getLocalAvatarFile(applicationContext) != null
            ) {
                val uploadResult = ProfileAvatarManager.uploadLocalAvatar(applicationContext, userId)
                if (uploadResult.isSuccess) {
                    userRepository.setAvatarPendingSync(false)
                    finalProfile = finalProfile.copy(has_profile = true)
                } else {
                    val err = uploadResult.exceptionOrNull()
                    AppDiagnosticLogger.logWarning(
                        "ProfileSyncWorker",
                        "Deferred avatar upload failed; will retry on next sync: ${ProfileAvatarManager.sanitizeProfileError(err)}",
                        err,
                        applicationContext
                    )
                }
            } else if (finalProfile.has_profile &&
                (ProfileAvatarManager.getLocalAvatarFile(applicationContext) == null || !resolution.shouldPushToRemote)
            ) {
                ProfileAvatarManager.downloadRemoteAvatar(applicationContext, userId)
            }

            if (resolution.shouldPushToRemote || finalProfile.has_profile != resolution.resolvedProfile.has_profile) {
                try {
                    Supabase.supabase.postgrest["profiles"].upsert(finalProfile)
                } catch (e: Exception) {
                    val msg = e.message.orEmpty()
                    if (msg.contains("23505") || msg.contains("username", ignoreCase = true)) {
                        val fallbackUsername = "${finalProfile.username.take(15).ifBlank { "user" }}_${userId.take(6)}".lowercase()
                        finalProfile = finalProfile.copy(username = fallbackUsername)
                        Supabase.supabase.postgrest["profiles"].upsert(finalProfile)
                    } else {
                        throw e
                    }
                }
            }
            runCatching {
                Supabase.supabase.postgrest["profiles"].update(
                    {
                        set("app_flavor", BuildConfig.FLAVOR)
                        set("app_version", BuildConfig.VERSION_NAME)
                        set("last_seen_at", Instant.now().toString())
                    }
                ) {
                    filter { eq("id", userId) }
                }
            }
            userRepository.setUserInfoFromRemote(finalProfile)
        }

        sendSyncBroadcast(SyncStatus.OVER)
    }

    private fun sendSyncBroadcast(status: SyncStatus) {
        val intent = Intent("launcher.launcher.profile_sync")
        intent.putExtra("status", status.ordinal)
        applicationContext.sendBroadcast(intent)
    }

    companion object {
        const val EXTRA_IS_FIRST_TIME = "is_first_time"
        const val EXTRA_FORCE_OVERWRITE_LOCAL = "force_overwrite_local"

        fun buildInputData(
            isFirstLoginPull: Boolean,
            forceOverwriteLocal: Boolean = false
        ): Data {
            return Data.Builder()
                .putBoolean(EXTRA_IS_FIRST_TIME, isFirstLoginPull)
                .putBoolean(EXTRA_FORCE_OVERWRITE_LOCAL, forceOverwriteLocal)
                .build()
        }
    }
}

private fun createForegroundInfo(context: Context): ForegroundInfo {
    val channelId = "profile_sync_channel"
    val channelName = "Profile Sync"

    val channel = NotificationChannel(
        channelId,
        channelName,
        NotificationManager.IMPORTANCE_LOW
    )
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(channel)

    val notification = NotificationCompat.Builder(context, channelId)
        .setContentTitle("Syncing profile")
        .setContentText("Profile data is being synced with server")
        .setSmallIcon(android.R.drawable.stat_notify_sync)
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ForegroundInfo(69, notification, FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    } else {
        ForegroundInfo(69, notification)
    }
}
