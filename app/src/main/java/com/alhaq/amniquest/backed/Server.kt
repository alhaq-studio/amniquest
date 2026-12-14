package com.alhaq.amniquest.backed

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.alhaq.amniquest.core.workers.CommunitySyncWorker
import com.alhaq.amniquest.core.workers.ProfileSyncWorker
import com.alhaq.amniquest.core.workers.QuestSyncWorker
import com.alhaq.amniquest.core.workers.StatsSyncWorker
import okhttp3.OkHttpClient
import okhttp3.Request

suspend fun fetchUrlContent(url: String): String? {
    val okHttpClient = OkHttpClient()
    return withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .build()

            val response = okHttpClient.newCall(request).execute()
            response.body?.string()
        } catch (e: Exception) {
            Log.d("Error fetching url", e.toString())
            null
        }
    }
}

@RequiresPermission(Manifest.permission.ACCESS_NETWORK_STATE)
fun Context.isOnline(): Boolean {
    val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false

    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

fun triggerProfileSync(
    context: Context,
    isFirstLoginSync: Boolean = false,
    forceOverwriteLocal: Boolean = false
) {
    try {
        Log.d("Sync", "Syncing profile (first=$isFirstLoginSync, forceOverwrite=$forceOverwriteLocal)")
        val workRequest = OneTimeWorkRequestBuilder<ProfileSyncWorker>()
            .setInputData(
                ProfileSyncWorker.buildInputData(
                    isFirstLoginPull = isFirstLoginSync,
                    forceOverwriteLocal = forceOverwriteLocal
                )
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        val policy = if (isFirstLoginSync || forceOverwriteLocal) {
            ExistingWorkPolicy.APPEND_OR_REPLACE
        } else {
            ExistingWorkPolicy.KEEP
        }
        WorkManager.getInstance(context)
            .enqueueUniqueWork("profile_sync", policy, workRequest)
    } catch (e: Exception) {
        Log.e("Sync", "Error starting profile sync: ${e.message}", e)
    }
}

fun triggerStatsSync(
    context: Context,
    isFirstSync: Boolean = false,
    pullAllForToday: Boolean = false,
    forceOverwriteLocal: Boolean = false
) {
    try {
        Log.d("Sync", "Syncing stats (first=$isFirstSync, forceOverwrite=$forceOverwriteLocal)")

        val input = Data.Builder()
            .putBoolean(StatsSyncWorker.EXTRA_IS_FIRST_TIME, isFirstSync)
            .putBoolean(StatsSyncWorker.EXTRA_IS_PULL_FOR_TODAY, pullAllForToday)
            .putBoolean(StatsSyncWorker.EXTRA_FORCE_OVERWRITE_LOCAL, forceOverwriteLocal)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<StatsSyncWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(input)
            .build()

        val policy = if (isFirstSync || pullAllForToday || forceOverwriteLocal) {
            ExistingWorkPolicy.APPEND_OR_REPLACE
        } else {
            ExistingWorkPolicy.KEEP
        }
        WorkManager.getInstance(context)
            .enqueueUniqueWork("stat_sync", policy, workRequest)
    } catch (e: Exception) {
        Log.e("Sync", "Error starting stats sync: ${e.message}", e)
    }
}

fun triggerQuestSync(
    context: Context,
    isFirstSync: Boolean = false,
    pullForQuest: String? = null,
    forceOverwriteLocal: Boolean = false
) {
    try {
        Log.d("Sync", "Syncing quests (first=$isFirstSync, forceOverwrite=$forceOverwriteLocal)")

        val input = Data.Builder()
            .putBoolean(QuestSyncWorker.EXTRA_IS_FIRST_TIME, isFirstSync)
            .putBoolean(QuestSyncWorker.EXTRA_FORCE_OVERWRITE_LOCAL, forceOverwriteLocal)

        pullForQuest?.let { input.putString(QuestSyncWorker.EXTRA_IS_PULL_SPECIFIC_QUEST, it) }

        val workRequest = OneTimeWorkRequestBuilder<QuestSyncWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(input.build())
            .build()

        val policy = if (isFirstSync || pullForQuest != null || forceOverwriteLocal) {
            ExistingWorkPolicy.APPEND_OR_REPLACE
        } else {
            ExistingWorkPolicy.KEEP
        }
        WorkManager.getInstance(context)
            .enqueueUniqueWork("quest_sync", policy, workRequest)
    } catch (e: Exception) {
        Log.e("Sync", "Error starting quest sync: ${e.message}", e)
    }
}

fun triggerCommunitySync(context: Context) {
    try {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val workRequest = OneTimeWorkRequestBuilder<CommunitySyncWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("community_checkin_sync", ExistingWorkPolicy.APPEND_OR_REPLACE, workRequest)
    } catch (e: Exception) {
        Log.e("Sync", "Error starting community sync: ${e.message}", e)
    }
}

fun cancelAllCloudSyncWork(context: Context) {
    runCatching {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork("profile_sync")
        wm.cancelUniqueWork("stat_sync")
        wm.cancelUniqueWork("quest_sync")
        wm.cancelUniqueWork("community_checkin_sync")
    }.onFailure { err ->
        Log.w("Sync", "Failed to cancel cloud sync work: ${err.message}")
    }
}
