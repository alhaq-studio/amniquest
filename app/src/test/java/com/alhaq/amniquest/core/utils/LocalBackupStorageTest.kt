package com.alhaq.amniquest.core.utils

import com.alhaq.amniquest.testutil.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.path.createTempDirectory

class LocalBackupStorageTest {

    @Test
    fun `internal auto and pre-sync backups rotate independently and default enabled`() {
        val tempDir = createTempDirectory("backup_store_test").toFile()
        try {
            var nowMs = 1_765_000_000_000L
            val prefs = InMemorySharedPreferences()
            val store = LocalBackupDirectoryStore(tempDir, prefs, clockMs = { nowMs })

            assertTrue(store.isAutoBackupEnabled())
            assertEquals(7, store.getIntervalDays())

            repeat(7) { idx ->
                nowMs += 60_000L
                store.writeInternalBackup(LocalBackupKind.AUTO, "{\"seq\":$idx}")
            }
            repeat(4) { idx ->
                nowMs += 60_000L
                store.writeInternalBackup(LocalBackupKind.PRE_SYNC, "{\"presync\":$idx}")
            }

            val entries = store.listEntries()
            val autoEntries = entries.filter { it.kind == LocalBackupKind.AUTO }
            val preSyncEntries = entries.filter { it.kind == LocalBackupKind.PRE_SYNC }

            assertEquals(LocalBackupDirectoryStore.MAX_AUTO_FILES, autoEntries.size)
            assertEquals(LocalBackupDirectoryStore.MAX_PRESYNC_FILES, preSyncEntries.size)

            val status = store.getStatus()
            assertEquals(autoEntries.first().fileName, status.lastAutoFileName)
            assertEquals(preSyncEntries.first().fileName, status.lastPreSyncFileName)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `wrong restore file guidance names exact external folder file and internal safety copy`() {
        val tempDir = createTempDirectory("backup_guidance_test").toFile()
        try {
            var nowMs = 1_765_100_000_000L
            val prefs = InMemorySharedPreferences()
            val store = LocalBackupDirectoryStore(tempDir, prefs, clockMs = { nowMs })

            val autoFile = store.writeInternalBackup(LocalBackupKind.AUTO, "{}")
            store.saveExternalFolder("content://tree/primary%3ADocuments%2FAmniQuest", "Internal Storage / Documents/AmniQuest")
            store.recordExternalBackupSuccess("amniquest_manual.json", "Internal Storage / Documents/AmniQuest", nowMs)

            val guidance = store.buildWrongRestoreFileGuidance("Invalid backup header")
            assertTrue(guidance.contains("Invalid backup header"))
            assertTrue(guidance.contains("amniquest_manual.json"))
            assertTrue(guidance.contains("Internal Storage / Documents/AmniQuest"))
            assertTrue(guidance.contains(autoFile.name))

            store.clearExternalFolder()
            val afterDisconnect = store.getStatus()
            assertFalse(afterDisconnect.externalFolderConnected)
            assertNull(afterDisconnect.externalFolderLabel)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
