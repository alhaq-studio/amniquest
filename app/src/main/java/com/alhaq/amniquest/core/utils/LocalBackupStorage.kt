package com.alhaq.amniquest.core.utils

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.edit
import androidx.core.net.toUri
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LocalBackupKind {
    AUTO,
    PRE_SYNC
}

data class LocalBackupEntry(
    val fileName: String,
    val filePath: String,
    val kind: LocalBackupKind,
    val timestampMs: Long,
    val sizeBytes: Long
)

data class LocalBackupStatus(
    val autoBackupEnabled: Boolean = true,
    val autoBackupIntervalDays: Int = 7,
    val entries: List<LocalBackupEntry> = emptyList(),
    val externalFolderLabel: String? = null,
    val externalFolderConnected: Boolean = false,
    val externalFolderError: String? = null,
    val lastAutoFileName: String? = null,
    val lastAutoTimestampMs: Long = 0L,
    val lastPreSyncFileName: String? = null,
    val lastPreSyncTimestampMs: Long = 0L,
    val lastExternalFileName: String? = null,
    val lastExternalFolderLabel: String? = null,
    val lastExternalTimestampMs: Long = 0L
) {
    val latestAutoEntry: LocalBackupEntry?
        get() = entries.firstOrNull { it.kind == LocalBackupKind.AUTO }

    val latestPreSyncEntry: LocalBackupEntry?
        get() = entries.firstOrNull { it.kind == LocalBackupKind.PRE_SYNC }
}

/**
 * Pure JVM + [SharedPreferences] store for two-layer local backups:
 * always-on internal safety snapshots (`auto_backup_*.json`, `pre_sync_*.json`)
 * plus metadata for optional external SAF mirror folders and recovery guidance.
 */
class LocalBackupDirectoryStore(
    private val backupDir: File,
    private val prefs: SharedPreferences,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        const val PREFS_NAME = "local_backup_prefs"
        const val AUTO_PREFIX = "auto_backup_"
        const val PRESYNC_PREFIX = "pre_sync_"
        const val MAX_AUTO_FILES = 5
        const val MAX_PRESYNC_FILES = 2
        const val DEFAULT_INTERVAL_DAYS = 7

        private const val KEY_AUTO_ENABLED = "auto_backup_enabled"
        private const val KEY_INTERVAL_DAYS = "auto_backup_interval_days"
        private const val KEY_TREE_URI = "external_tree_uri"
        private const val KEY_FOLDER_LABEL = "external_folder_label"
        private const val KEY_EXTERNAL_ERROR = "external_folder_error"

        private const val KEY_LAST_AUTO_FILE = "last_auto_file"
        private const val KEY_LAST_AUTO_TS = "last_auto_ts"
        private const val KEY_LAST_PRESYNC_FILE = "last_presync_file"
        private const val KEY_LAST_PRESYNC_TS = "last_presync_ts"
        private const val KEY_LAST_EXT_FILE = "last_ext_file"
        private const val KEY_LAST_EXT_FOLDER = "last_ext_folder"
        private const val KEY_LAST_EXT_TS = "last_ext_ts"
    }

    fun isAutoBackupEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_ENABLED, true)

    fun getIntervalDays(): Int = prefs.getInt(KEY_INTERVAL_DAYS, DEFAULT_INTERVAL_DAYS)
        .let { if (it <= 1) 1 else 7 }

    fun setAutoBackupConfig(enabled: Boolean, intervalDays: Int) {
        val safeDays = if (intervalDays <= 1) 1 else 7
        prefs.edit {
            putBoolean(KEY_AUTO_ENABLED, enabled)
            putInt(KEY_INTERVAL_DAYS, safeDays)
        }
    }

    fun getExternalTreeUriString(): String? = prefs.getString(KEY_TREE_URI, null)

    fun saveExternalFolder(treeUriString: String, friendlyLabel: String) {
        prefs.edit {
            putString(KEY_TREE_URI, treeUriString)
            putString(KEY_FOLDER_LABEL, friendlyLabel)
            remove(KEY_EXTERNAL_ERROR)
        }
    }

    fun clearExternalFolder() {
        prefs.edit {
            remove(KEY_TREE_URI)
            remove(KEY_FOLDER_LABEL)
            remove(KEY_EXTERNAL_ERROR)
        }
    }

    fun setExternalFolderError(message: String?) {
        prefs.edit {
            if (message.isNullOrBlank()) remove(KEY_EXTERNAL_ERROR)
            else putString(KEY_EXTERNAL_ERROR, message)
        }
    }

    fun recordExternalBackupSuccess(fileName: String, folderLabel: String, timestampMs: Long = clockMs()) {
        prefs.edit {
            putString(KEY_LAST_EXT_FILE, fileName)
            putString(KEY_LAST_EXT_FOLDER, folderLabel)
            putLong(KEY_LAST_EXT_TS, timestampMs)
            remove(KEY_EXTERNAL_ERROR)
        }
    }

    fun writeInternalBackup(kind: LocalBackupKind, payload: String): File {
        if (!backupDir.exists()) {
            backupDir.mkdirs()
        }
        val now = clockMs()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
        val prefix = when (kind) {
            LocalBackupKind.AUTO -> AUTO_PREFIX
            LocalBackupKind.PRE_SYNC -> PRESYNC_PREFIX
        }
        var target = File(backupDir, "${prefix}$stamp.json")
        var suffix = 1
        while (target.exists()) {
            target = File(backupDir, "${prefix}${stamp}_$suffix.json")
            suffix++
        }

        val temp = File(backupDir, ".tmp_${target.name}")
        temp.writeText(payload)
        if (!temp.renameTo(target)) {
            target.writeText(payload)
            temp.delete()
        }
        target.setLastModified(now)

        pruneKind(kind)
        prefs.edit {
            when (kind) {
                LocalBackupKind.AUTO -> {
                    putString(KEY_LAST_AUTO_FILE, target.name)
                    putLong(KEY_LAST_AUTO_TS, now)
                }
                LocalBackupKind.PRE_SYNC -> {
                    putString(KEY_LAST_PRESYNC_FILE, target.name)
                    putLong(KEY_LAST_PRESYNC_TS, now)
                }
            }
        }
        return target
    }

    private fun pruneKind(kind: LocalBackupKind) {
        val prefix = if (kind == LocalBackupKind.AUTO) AUTO_PREFIX else PRESYNC_PREFIX
        val keepCount = if (kind == LocalBackupKind.AUTO) MAX_AUTO_FILES else MAX_PRESYNC_FILES
        val matching = backupDir.listFiles { f ->
            f.isFile && f.name.startsWith(prefix) && f.name.endsWith(".json")
        }?.sortedBy { it.lastModified() }.orEmpty()

        if (matching.size > keepCount) {
            val toRemove = matching.size - keepCount
            for (i in 0 until toRemove) {
                matching[i].delete()
            }
        }
    }

    fun listEntries(): List<LocalBackupEntry> {
        if (!backupDir.exists()) return emptyList()
        return backupDir.listFiles { f ->
            f.isFile &&
                f.name.endsWith(".json") &&
                (f.name.startsWith(AUTO_PREFIX) || f.name.startsWith(PRESYNC_PREFIX))
        }?.map { file ->
            val kind = if (file.name.startsWith(PRESYNC_PREFIX)) {
                LocalBackupKind.PRE_SYNC
            } else {
                LocalBackupKind.AUTO
            }
            LocalBackupEntry(
                fileName = file.name,
                filePath = file.absolutePath,
                kind = kind,
                timestampMs = file.lastModified(),
                sizeBytes = file.length()
            )
        }?.sortedByDescending { it.timestampMs }.orEmpty()
    }

    fun getStatus(): LocalBackupStatus {
        val entries = listEntries()
        val treeUri = prefs.getString(KEY_TREE_URI, null)
        return LocalBackupStatus(
            autoBackupEnabled = isAutoBackupEnabled(),
            autoBackupIntervalDays = getIntervalDays(),
            entries = entries,
            externalFolderLabel = prefs.getString(KEY_FOLDER_LABEL, null),
            externalFolderConnected = !treeUri.isNullOrBlank(),
            externalFolderError = prefs.getString(KEY_EXTERNAL_ERROR, null),
            lastAutoFileName = prefs.getString(KEY_LAST_AUTO_FILE, null)
                ?: entries.firstOrNull { it.kind == LocalBackupKind.AUTO }?.fileName,
            lastAutoTimestampMs = prefs.getLong(KEY_LAST_AUTO_TS, 0L)
                .takeIf { it > 0L }
                ?: (entries.firstOrNull { it.kind == LocalBackupKind.AUTO }?.timestampMs ?: 0L),
            lastPreSyncFileName = prefs.getString(KEY_LAST_PRESYNC_FILE, null)
                ?: entries.firstOrNull { it.kind == LocalBackupKind.PRE_SYNC }?.fileName,
            lastPreSyncTimestampMs = prefs.getLong(KEY_LAST_PRESYNC_TS, 0L)
                .takeIf { it > 0L }
                ?: (entries.firstOrNull { it.kind == LocalBackupKind.PRE_SYNC }?.timestampMs ?: 0L),
            lastExternalFileName = prefs.getString(KEY_LAST_EXT_FILE, null),
            lastExternalFolderLabel = prefs.getString(KEY_LAST_EXT_FOLDER, null),
            lastExternalTimestampMs = prefs.getLong(KEY_LAST_EXT_TS, 0L)
        )
    }

    fun buildWrongRestoreFileGuidance(reason: String? = null): String {
        val status = getStatus()
        val sb = StringBuilder()
        if (!reason.isNullOrBlank()) {
            sb.append(reason.trim().trimEnd('.')).append(". ")
        } else {
            sb.append("That file is not a valid AmniQuest backup. ")
        }
        val extFile = status.lastExternalFileName
        val extFolder = status.lastExternalFolderLabel ?: status.externalFolderLabel
        val extTs = status.lastExternalTimestampMs
        if (!extFile.isNullOrBlank() && !extFolder.isNullOrBlank() && extTs > 0L) {
            sb.append("Last external backup: '$extFile' in folder '$extFolder' (${formatTimestamp(extTs)}). ")
        }
        val latestAuto = status.latestAutoEntry
        if (latestAuto != null) {
            sb.append("Your internal auto-backup '${latestAuto.fileName}' (${formatTimestamp(latestAuto.timestampMs)}) is safe on this device.")
        } else if (status.latestPreSyncEntry != null) {
            val pre = status.latestPreSyncEntry!!
            sb.append("Your internal pre-sync snapshot '${pre.fileName}' (${formatTimestamp(pre.timestampMs)}) is safe on this device.")
        } else {
            sb.append("Choose a .json or .amni file exported from AmniQuest, or enable Automatic Local Backup.")
        }
        return sb.toString().trim()
    }

    fun formatTimestamp(tsMs: Long): String {
        if (tsMs <= 0L) return "Never"
        return SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(Date(tsMs))
    }
}

/**
 * Android Storage Access Framework (SAF) + internal safety-net wrapper over [LocalBackupDirectoryStore].
 */
object LocalBackupStorage {

    fun store(context: Context): LocalBackupDirectoryStore {
        val appCtx = context.applicationContext
        val dir = File(appCtx.filesDir, "backups")
        val prefs = appCtx.getSharedPreferences(LocalBackupDirectoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        return LocalBackupDirectoryStore(dir, prefs)
    }

    fun getStatus(context: Context): LocalBackupStatus {
        val localStore = store(context)
        val rawTree = localStore.getExternalTreeUriString()
        if (!rawTree.isNullOrBlank()) {
            val treeUri = rawTree.toUri()
            val label = localStore.getStatus().externalFolderLabel ?: extractFriendlyFolderName(treeUri)
            if (!isExternalFolderReachable(context, treeUri)) {
                localStore.setExternalFolderError(
                    "External folder '$label' is unavailable or permission was removed. Internal backups are still safe."
                )
            }
        }
        return localStore.getStatus()
    }

    fun saveAutoBackup(context: Context, payload: String): File {
        val localStore = store(context)
        val internalFile = localStore.writeInternalBackup(LocalBackupKind.AUTO, payload)
        mirrorToExternalIfConfigured(context, localStore, internalFile.name, payload)
        return internalFile
    }

    fun savePreSyncSnapshot(context: Context, payload: String): File {
        val localStore = store(context)
        val internalFile = localStore.writeInternalBackup(LocalBackupKind.PRE_SYNC, payload)
        mirrorToExternalIfConfigured(context, localStore, internalFile.name, payload)
        return internalFile
    }

    fun mirrorManualExportMetadata(context: Context, fileUri: Uri, payload: String? = null) {
        val localStore = store(context)
        val status = localStore.getStatus()
        val fileName = resolveDocumentDisplayName(context.contentResolver, fileUri) ?: "amniquest_backup.json"
        val folderLabel = status.externalFolderLabel ?: "Device / Downloads Picker"
        localStore.recordExternalBackupSuccess(fileName, folderLabel)
        // Also mirror to connected auto-backup SAF folder when user manually exported elsewhere if payload provided
        if (payload != null && !status.externalFolderLabel.isNullOrBlank()) {
            val tree = localStore.getExternalTreeUriString()
            if (!tree.isNullOrBlank()) {
                mirrorToExternalIfConfigured(context, localStore, fileName, payload)
            }
        }
    }

    fun connectExternalFolder(context: Context, treeUri: Uri): Result<String> {
        return runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
            val label = extractFriendlyFolderName(treeUri)
            check(isExternalFolderReachable(context, treeUri)) {
                "Selected folder '$label' cannot be written to. Please choose a writable folder."
            }
            store(context).saveExternalFolder(treeUri.toString(), label)
            label
        }
    }

    fun disconnectExternalFolder(context: Context) {
        val localStore = store(context)
        val prev = localStore.getExternalTreeUriString()
        if (!prev.isNullOrBlank()) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.releasePersistableUriPermission(prev.toUri(), flags)
            }
        }
        localStore.clearExternalFolder()
    }

    private fun mirrorToExternalIfConfigured(
        context: Context,
        localStore: LocalBackupDirectoryStore,
        fileName: String,
        payload: String
    ) {
        val treeStr = localStore.getExternalTreeUriString() ?: return
        val treeUri = treeStr.toUri()
        val label = localStore.getStatus().externalFolderLabel ?: extractFriendlyFolderName(treeUri)
        if (!isExternalFolderReachable(context, treeUri)) {
            localStore.setExternalFolderError(
                "Could not access '$label'. Reconnect the folder to resume external backups."
            )
            return
        }
        writeFileToExternalTree(context, treeUri, fileName, payload)
            .onSuccess {
                localStore.recordExternalBackupSuccess(fileName, label)
            }
            .onFailure { err ->
                localStore.setExternalFolderError(
                    "External copy to '$label' failed (${err.message ?: "write error"}). Internal backup is still safe."
                )
            }
    }

    fun isExternalFolderReachable(context: Context, treeUri: Uri): Boolean {
        val hasPersistedGrant = context.contentResolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isWritePermission
        }
        if (!hasPersistedGrant) return false

        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_FLAGS),
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@runCatching false
                val flagsCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)
                if (flagsCol < 0) return@runCatching true
                val docFlags = cursor.getInt(flagsCol)
                (docFlags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0
            } ?: false
        }.getOrDefault(false)
    }

    fun writeFileToExternalTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        payload: String
    ): Result<Uri> = runCatching {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val createdUri = DocumentsContract.createDocument(
            context.contentResolver,
            parentUri,
            "application/json",
            fileName
        ) ?: error("Could not create document in selected folder")

        val writeRes = BackupManager.writeBackupToUri(context, createdUri, payload)
        if (writeRes.isFailure) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, createdUri) }
            throw writeRes.exceptionOrNull() ?: IllegalStateException("Write failed")
        }
        createdUri
    }

    fun extractFriendlyFolderName(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (docId.isNullOrBlank()) return treeUri.lastPathSegment ?: "Selected Folder"
        val colonIdx = docId.indexOf(':')
        if (colonIdx < 0) return docId
        val volume = docId.substring(0, colonIdx)
        val relPath = docId.substring(colonIdx + 1).trim('/')
        val rootName = if (volume.equals("primary", ignoreCase = true)) {
            "Internal Storage"
        } else {
            "Storage ($volume)"
        }
        return if (relPath.isBlank()) rootName else "$rootName / $relPath"
    }

    private fun resolveDocumentDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}
