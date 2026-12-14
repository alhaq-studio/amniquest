package com.alhaq.amniquest.core.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.alhaq.amniquest.backed.repositories.CommunityRepositoryEntryPoint
import dagger.hilt.android.EntryPointAccessors

/**
 * FOSS-compliant WorkManager worker (no GMS/Play dependency) that flushes queued
 * opt-in accountability check-ins when network connectivity is available.
 */
class CommunitySyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val repo = EntryPointAccessors.fromApplication(
                applicationContext,
                CommunityRepositoryEntryPoint::class.java
            ).communityRepository()

            if (!repo.isCloudCommunityReady(applicationContext) &&
                !repo.isOfficialCirclesCloudReady(applicationContext)
            ) {
                return Result.success()
            }

            val uploaded = repo.flushPendingOutbox(applicationContext)
            Log.d("CommunitySyncWorker", "Flushed $uploaded accountability check-in(s)")
            Result.success()
        } catch (e: Exception) {
            Log.w("CommunitySyncWorker", "Community outbox sync failed; will retry: ${e.message}")
            Result.retry()
        }
    }
}
