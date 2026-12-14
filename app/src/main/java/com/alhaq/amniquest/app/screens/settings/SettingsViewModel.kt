package com.alhaq.amniquest.app.screens.settings

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alhaq.amniquest.auth.GoogleAuthProvider
import com.alhaq.amniquest.auth.GoogleSupabaseAuthHelper
import com.alhaq.amniquest.backed.repositories.AppWidgetConfigDao
import com.alhaq.amniquest.backed.repositories.LogoutMode
import com.alhaq.amniquest.backed.repositories.ProfileAvatarManager
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.backed.triggerProfileSync
import com.alhaq.amniquest.backed.triggerQuestSync
import com.alhaq.amniquest.backed.triggerStatsSync
import com.alhaq.amniquest.billing.BillingManager
import com.alhaq.amniquest.billing.EntitlementRepository
import com.alhaq.amniquest.core.Supabase
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import com.alhaq.amniquest.core.utils.BackupManager
import com.alhaq.amniquest.core.utils.LocalBackupEntry
import com.alhaq.amniquest.core.utils.LocalBackupStatus
import com.alhaq.amniquest.core.utils.LocalBackupStorage
import com.alhaq.amniquest.core.utils.RestoreResult
import com.alhaq.amniquest.data.InventoryExecParams
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.data.game.InventoryItem
import com.alhaq.amniquest.core.utils.managers.executeItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    val userRepository: UserRepository,
    private val questRepository: QuestRepository,
    private val statsRepository: StatsRepository,
    private val widgetConfigDao: AppWidgetConfigDao,
    val googleAuthProvider: GoogleAuthProvider,
    private val billingManager: BillingManager,
    private val entitlementRepository: EntitlementRepository
) : AndroidViewModel(application) {

    val userInfo: UserInfo get() = userRepository.userInfo
    val userInfoState = userRepository.userInfoState
    val customizationInfo = userRepository.customizationInfoState
    val coins = userRepository.coinsState
    val inventory = userRepository.inventoryState
    val isCloudSyncEnabled = userRepository.cloudSyncEnabledState
    val linkedGoogleEmail = userRepository.linkedGoogleEmailState
    val isGoogleAuthSupported: Boolean get() = googleAuthProvider.isSupported
    val entitlementState = entitlementRepository.entitlementState

    fun refreshCloudEntitlement() {
        billingManager.refreshPurchases()
    }

    fun linkWithGoogle(activityContext: Context, onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = GoogleSupabaseAuthHelper.linkWithGoogle(
                activityContext = activityContext,
                provider = googleAuthProvider,
                userRepository = userRepository
            )
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean): Boolean {
        if (enabled && !entitlementRepository.entitlementState.value.hasCloudAccess) {
            return false
        }
        val updated = userRepository.setCloudSyncEnabled(enabled)
        if (!enabled) {
            com.alhaq.amniquest.backed.cancelAllCloudSyncWork(getApplication())
        }
        return updated
    }

    // Section 1: Profile & Account Controls
    fun getPrivacyModeEnabled(): Boolean {
        return userRepository.userInfo.customization_info.habitPrivacyMode
    }

    fun savePrivacyModeEnabled(enabled: Boolean) {
        userRepository.setHabitPrivacyMode(enabled)
    }

    fun setHabitPrivacyMode(enabled: Boolean) {
        savePrivacyModeEnabled(enabled)
    }

    fun exportBackupToUri(
        uri: android.net.Uri,
        password: String? = null,
        onComplete: (Result<Int>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = try {
                val payload = BackupManager.createBackup(
                    getApplication(),
                    userRepository,
                    questRepository,
                    statsRepository,
                    widgetConfigDao,
                    password
                )
                BackupManager.writeBackupToUri(getApplication(), uri, payload).also { writeRes ->
                    if (writeRes.isSuccess) {
                        LocalBackupStorage.mirrorManualExportMetadata(getApplication(), uri, payload)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Backup export failed: ${e.message}", e)
                runCatching {
                    android.provider.DocumentsContract.deleteDocument(
                        getApplication<Application>().contentResolver,
                        uri
                    )
                }
                Result.failure(e)
            }
            refreshLocalBackupStatus()
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    private val _localBackupStatus = MutableStateFlow(LocalBackupStorage.getStatus(application))
    val localBackupStatus: StateFlow<LocalBackupStatus> = _localBackupStatus.asStateFlow()

    fun refreshLocalBackupStatus() {
        _localBackupStatus.value = LocalBackupStorage.getStatus(getApplication())
    }

    fun setAutoBackupSettings(enabled: Boolean, intervalDays: Int) {
        val appCtx = getApplication<Application>()
        LocalBackupStorage.store(appCtx).setAutoBackupConfig(enabled, intervalDays)
        val wm = androidx.work.WorkManager.getInstance(appCtx)
        if (!enabled) {
            wm.cancelUniqueWork("weekly_backup")
        } else {
            val safeDays = if (intervalDays <= 1) 1L else 7L
            val req = androidx.work.PeriodicWorkRequestBuilder<com.alhaq.amniquest.core.workers.BackupWorker>(
                safeDays, TimeUnit.DAYS
            ).build()
            wm.enqueueUniquePeriodicWork(
                "weekly_backup",
                androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
        refreshLocalBackupStatus()
    }

    fun connectExternalBackupFolder(treeUri: android.net.Uri, onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = LocalBackupStorage.connectExternalFolder(getApplication(), treeUri)
            refreshLocalBackupStatus()
            withContext(Dispatchers.Main) {
                onComplete(res)
            }
        }
    }

    fun disconnectExternalBackupFolder() {
        LocalBackupStorage.disconnectExternalFolder(getApplication())
        refreshLocalBackupStatus()
    }

    fun runAutoBackupNow(password: String? = null, onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                val appCtx = getApplication<Application>()
                val effectivePassword = password?.ifEmpty { null }
                    ?: appCtx.getSharedPreferences("private_settings", Context.MODE_PRIVATE)
                        .getString("backup_password", null)
                val payload = BackupManager.createBackup(
                    appCtx,
                    userRepository,
                    questRepository,
                    statsRepository,
                    widgetConfigDao,
                    effectivePassword
                )
                val file = LocalBackupStorage.saveAutoBackup(appCtx, payload)
                file.name
            }
            refreshLocalBackupStatus()
            withContext(Dispatchers.Main) {
                onComplete(res)
            }
        }
    }

    fun readLocalEntryPayload(entry: LocalBackupEntry): String? {
        return runCatching {
            val raw = File(entry.filePath).takeIf { it.exists() }?.readText() ?: return null
            BackupManager.normalizeBackupInput(raw).ifEmpty { null }
        }.getOrNull()
    }

    fun buildWrongRestoreFileGuidance(reason: String?): String =
        LocalBackupStorage.store(getApplication()).buildWrongRestoreFileGuidance(reason)

    fun backupData(password: String? = null, onComplete: (String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = BackupManager.createBackup(
                    getApplication(),
                    userRepository,
                    questRepository,
                    statsRepository,
                    widgetConfigDao,
                    password
                )
                withContext(Dispatchers.Main) {
                    onComplete(json)
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    onComplete(null)
                }
            }
        }
    }

    fun restoreData(backupJson: String, password: String? = null, onComplete: (RestoreResult) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = BackupManager.restoreBackupDetailed(
                getApplication(),
                backupJson,
                userRepository,
                questRepository,
                statsRepository,
                widgetConfigDao,
                password
            )
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    fun syncCloudData(onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val sessionId = if (!userRepository.userInfo.isAnonymous) Supabase.awaitSession() else null
                if (!userRepository.userInfo.isAnonymous && !sessionId.isNullOrBlank()) {
                    val ent = if (entitlementRepository.entitlementState.value.hasCloudAccess) {
                        entitlementRepository.entitlementState.value
                    } else {
                        entitlementRepository.refreshFromServer()
                    }
                    if (!ent.hasCloudAccess) {
                        onComplete(false)
                        return@launch
                    }
                    userRepository.setCloudSyncEnabled(true)
                    triggerProfileSync(getApplication(), true)
                    triggerQuestSync(getApplication(), true)
                    triggerStatsSync(getApplication(), true)
                    onComplete(true)
                } else {
                    onComplete(false)
                }
            } catch (_: Exception) {
                onComplete(false)
            }
        }
    }

    fun forceOverwriteFromCloud(onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val appCtx = getApplication<Application>()
                val sessionId = if (!userRepository.userInfo.isAnonymous) Supabase.awaitSession() else null
                if (!userRepository.userInfo.isAnonymous && !sessionId.isNullOrBlank()) {
                    // Always create an internal + SAF pre-sync recovery snapshot before overwriting local state
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val password = appCtx.getSharedPreferences("private_settings", Context.MODE_PRIVATE)
                                .getString("backup_password", null)
                            val snapshotPayload = BackupManager.createBackup(
                                appCtx,
                                userRepository,
                                questRepository,
                                statsRepository,
                                widgetConfigDao,
                                password
                            )
                            LocalBackupStorage.savePreSyncSnapshot(appCtx, snapshotPayload)
                        }
                    }
                    refreshLocalBackupStatus()
                    userRepository.setCloudSyncEnabled(true)
                    triggerProfileSync(appCtx, isFirstLoginSync = true, forceOverwriteLocal = true)
                    triggerQuestSync(appCtx, isFirstSync = true, forceOverwriteLocal = true)
                    triggerStatsSync(appCtx, isFirstSync = true, forceOverwriteLocal = true)
                    onComplete(true)
                } else {
                    onComplete(false)
                }
            } catch (_: Exception) {
                onComplete(false)
            }
        }
    }

    fun logOut(mode: LogoutMode = LogoutMode.KEEP_LOCAL_DATA, onLoggedOut: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            userRepository.signOut(mode)
            entitlementRepository.clearForSignOut()
            googleAuthProvider.signOutGoogle(getApplication())
            withContext(Dispatchers.Main) {
                onLoggedOut()
            }
        }
    }

    /**
     * Deletes ONLY this user's AmniQuest cloud profile, quests, stats, and avatar while leaving
     * their shared Al-Haq Studio / AmniShield account intact.
     */
    fun deleteAmniQuestCloudProfile(
        clearLocalProfile: Boolean,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                if (!Supabase.isInitialized()) {
                    throw IllegalStateException("Cloud service is not initialized.")
                }
                val userId = Supabase.awaitSession()
                    ?: throw IllegalStateException("Please sign in while online to delete your AmniQuest cloud profile.")
                val rpcResult = Supabase.supabase.postgrest
                    .rpc("delete_my_amniquest_data")
                    .decodeAs<JsonObject>()
                val ok = rpcResult["ok"]?.jsonPrimitive?.booleanOrNull == true
                if (!ok) {
                    val errMsg = rpcResult["error"]?.jsonPrimitive?.content ?: "Unable to delete AmniQuest cloud profile."
                    throw IllegalStateException(errMsg)
                }
                ProfileAvatarManager.deleteRemoteAvatar(getApplication(), userId)
                val logoutMode = if (clearLocalProfile) {
                    LogoutMode.CLEAR_SYNCED_ACCOUNT_DATA
                } else {
                    LogoutMode.KEEP_LOCAL_DATA
                }
                userRepository.signOut(mode = logoutMode, flushBeforeSignOut = false)
                entitlementRepository.clearForSignOut()
                googleAuthProvider.signOutGoogle(getApplication())
            }
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    // Section 2: Launcher & App Drawer Controls
    fun setAppListLayout(layout: String) = userRepository.setAppListLayout(layout)
    fun setShowAppIcons(show: Boolean) = userRepository.setShowAppIcons(show)
    fun setAppIconSize(size: String) = userRepository.setAppIconSize(size)
    fun setAppSortOrder(order: String) = userRepository.setAppSortOrder(order)
    fun setAppGroupBy(groupBy: String) = userRepository.setAppGroupBy(groupBy)
    fun setAutoFocusSearch(autoFocus: Boolean) = userRepository.setAutoFocusSearch(autoFocus)
    fun setClockStyle(style: String) = userRepository.setClockStyle(style)
    fun setIs24Hr(is24Hr: Boolean) = userRepository.setIs24Hr(is24Hr)
    fun setClockSizeSp(sizeSp: Float) = userRepository.setClockSizeSp(sizeSp)

    // Section 3: Store & Inventory Controls
    fun isBoosterActive(item: InventoryItem): Boolean {
        return userRepository.isBoosterActive(item)
    }

    fun useInventoryItem(
        item: InventoryItem,
        navController: androidx.navigation.NavController
    ) {
        if (userRepository.getInventoryItemCount(item) <= 0) return
        userRepository.deductFromInventory(item)
        executeItem(
            item,
            InventoryExecParams(
                navController = navController,
                userRepository = userRepository,
                questRepository = questRepository,
                statsRepository = statsRepository
            )
        )
    }

    // Section 4: On-Device AI & Models
    fun getValidationEngine(): String {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        val raw = sp.getString("validation_engine", "local") ?: "local"
        return if (raw == "gemini_api") "gemini_api" else "local"
    }

    fun saveValidationEngine(engine: String) {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        sp.edit().putString("validation_engine", engine).apply()
    }

    fun getGeminiApiKey(): String {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        return sp.getString("gemini_api_key", "") ?: ""
    }

    fun saveGeminiApiKey(key: String) {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        sp.edit().putString("gemini_api_key", key).apply()
    }

    fun getLocalModelDiskUsage(): String {
        val app = getApplication<Application>()
        val filesBytes = app.filesDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".onnx", ignoreCase = true) || it.name == "tokenizer.model") }
            ?.sumOf { it.length() } ?: 0L
        val legacyBaseDir = app.getExternalFilesDir(null) ?: app.filesDir
        val legacyDir = File(legacyBaseDir, "siglip2")
        val legacyBytes = if (legacyDir.exists()) {
            legacyDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else {
            0L
        }
        val bytes = filesBytes + legacyBytes
        if (bytes <= 0L) return "Not downloaded (0 MB)"
        val mb = bytes / (1024 * 1024)
        return if (mb > 0) "$mb MB" else "Downloaded (< 1 MB)"
    }
}
