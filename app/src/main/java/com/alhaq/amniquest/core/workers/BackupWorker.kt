package com.alhaq.amniquest.core.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.alhaq.amniquest.backed.repositories.AppWidgetConfigDao
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.utils.BackupManager
import com.alhaq.amniquest.core.utils.LocalBackupStorage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BackupWorkerEntryPoint {
        fun userRepository(): UserRepository
        fun questRepository(): QuestRepository
        fun statsRepository(): StatsRepository
        fun widgetConfigDao(): AppWidgetConfigDao
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val backupStore = LocalBackupStorage.store(applicationContext)
            if (!backupStore.isAutoBackupEnabled()) {
                Log.d("BackupWorker", "Automatic local backup is disabled; skipping.")
                return@withContext Result.success()
            }

            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                BackupWorkerEntryPoint::class.java
            )

            val settingsSp = applicationContext.getSharedPreferences("private_settings", Context.MODE_PRIVATE)
            val password = settingsSp.getString("backup_password", null)

            val backupJson = BackupManager.createBackup(
                applicationContext,
                entryPoint.userRepository(),
                entryPoint.questRepository(),
                entryPoint.statsRepository(),
                entryPoint.widgetConfigDao(),
                password
            )

            val backupFile = LocalBackupStorage.saveAutoBackup(applicationContext, backupJson)
            Log.i("BackupWorker", "Automatic local backup created successfully: ${backupFile.name}")
            Result.success()
        } catch (e: Exception) {
            Log.e("BackupWorker", "Automatic backup worker execution failed", e)
            Result.failure()
        }
    }
}
