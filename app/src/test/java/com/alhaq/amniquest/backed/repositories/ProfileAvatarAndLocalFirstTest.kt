package com.alhaq.amniquest.backed.repositories

import com.alhaq.amniquest.core.utils.BackupData
import com.alhaq.amniquest.core.utils.BackupManager
import com.alhaq.amniquest.core.utils.RestoreResult
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.testutil.FakeApplication
import com.alhaq.amniquest.testutil.FakeQuestDao
import com.alhaq.amniquest.testutil.FakeStatsInfoDao
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Base64

class ProfileAvatarAndLocalFirstTest {

    private lateinit var tempDir: File
    private lateinit var app: FakeApplication
    private lateinit var questRepo: QuestRepository
    private lateinit var statsRepo: StatsRepository
    private lateinit var repo: UserRepository

    private val fakeWidgetDao = object : AppWidgetConfigDao {
        private val items = mutableListOf<AppWidgetConfig>()
        override suspend fun getAllConfigs(): List<AppWidgetConfig> = items.toList()
        override suspend fun getConfigById(id: Int): AppWidgetConfig? = items.find { it.widgetId == id }
        override suspend fun insertConfig(config: AppWidgetConfig) {
            items.removeAll { it.widgetId == config.widgetId }
            items.add(config)
        }
        override suspend fun deleteConfig(config: AppWidgetConfig) {
            items.removeAll { it.widgetId == config.widgetId }
        }
        override suspend fun deleteAllConfigs() {
            items.clear()
        }
    }

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("profile_avatar_test").toFile()
        app = FakeApplication(tempDir)
        questRepo = QuestRepository(FakeQuestDao())
        statsRepo = StatsRepository(FakeStatsInfoDao())
        repo = UserRepository(app, statsRepo, questRepo)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun sanitizeProfileError_stripsAuthHeadersAndJwtSecrets() {
        val rawException = RuntimeException(
            "mime type application/octet-stream is not supported\n" +
                "URL: https://jrgpmcomvibgklmvnxud.supabase.co/storage/v1/object/amniquest-avatars/user-1/profile\n" +
                "Headers: [Authorization=[Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjMifQ.abc_123], " +
                "apikey=[eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJyb2xlIjoiYW5vbiJ9.xyz_456]]"
        )
        val sanitized = ProfileAvatarManager.sanitizeProfileError(rawException)
        assertFalse(sanitized.contains("Authorization"))
        assertFalse(sanitized.contains("Bearer"))
        assertFalse(sanitized.contains("eyJ"))
        assertFalse(sanitized.contains("apikey"))
        assertFalse(sanitized.contains("https://"))
        assertTrue(sanitized.contains("Unsupported image format"))

        val jwtInMessage = RuntimeException("Token eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig_123 rejected")
        val sanitizedJwt = ProfileAvatarManager.sanitizeProfileError(jwtInMessage)
        assertFalse(sanitizedJwt.contains("eyJ"))
        assertTrue(sanitizedJwt.contains("[redacted]"))

        assertTrue(
            ProfileAvatarManager.sanitizeProfileError(RuntimeException("Unable to resolve host"))
                .contains("saved locally")
        )
        assertTrue(
            ProfileAvatarManager.sanitizeProfileError(RuntimeException("duplicate key value violates unique constraint 23505"))
                .contains("already taken")
        )
    }

    @Test
    fun getRemoteObjectPath_usesJpgExtension() {
        assertEquals("user-123/profile.jpg", ProfileAvatarManager.getRemoteObjectPath("user-123"))
    }

    @Test
    fun avatarStorage_migratesLegacyFileAndRejectsOversizedOrInvalidBase64() {
        val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)
        val legacyFile = File(app.filesDir, "profile")
        legacyFile.writeBytes(jpegBytes)

        val migrated = ProfileAvatarManager.getLocalAvatarFile(app)
        assertNotNull(migrated)
        assertTrue(migrated!!.exists())
        assertEquals("avatar.jpg", migrated.name)
        assertFalse(legacyFile.isFile)

        val b64 = ProfileAvatarManager.readAvatarBase64(app)
        assertNotNull(b64)

        ProfileAvatarManager.deleteLocalAvatar(app)
        assertNull(ProfileAvatarManager.getLocalAvatarFile(app))

        assertFalse(ProfileAvatarManager.restoreAvatarFromBase64(app, "not-valid-base64!!!"))
        val textB64 = Base64.getEncoder().encodeToString("plain text".toByteArray())
        assertFalse(ProfileAvatarManager.restoreAvatarFromBase64(app, textB64))

        assertTrue(ProfileAvatarManager.restoreAvatarFromBase64(app, b64!!))
        assertNotNull(ProfileAvatarManager.getLocalAvatarFile(app))
    }

    @Test
    fun saveLocalProfile_persistsForOfflineAndSignedInAndRespectsLogoutMode() = runBlocking {
        repo.signInAnonymously()
        repo.saveLocalProfile(
            fullName = "  Habib Local  ",
            username = "habib_local",
            hasProfile = true,
            avatarChanged = true
        )
        assertEquals("Habib Local", repo.userInfo.full_name)
        assertEquals("habib_local", repo.userInfo.username)
        assertTrue(repo.userInfo.has_profile)
        assertFalse(repo.userInfo.needsSync)
        assertFalse(repo.isAvatarPendingSync())

        repo.onAuthenticationSuccess("user-123", "habib@example.com")
        repo.saveLocalProfile(
            fullName = "Habib Cloud",
            username = "habib_cloud",
            hasProfile = true,
            avatarChanged = true
        )
        assertTrue(repo.userInfo.needsSync)
        assertTrue(repo.isAvatarPendingSync())

        val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 9, 8, 7)
        assertNotNull(ProfileAvatarManager.saveAvatarBytes(app, jpegBytes))

        repo.signOut(LogoutMode.KEEP_LOCAL_DATA)
        assertEquals("Habib Cloud", repo.userInfo.full_name)
        assertEquals("habib_cloud", repo.userInfo.username)
        assertTrue(repo.userInfo.has_profile)
        assertFalse(repo.isAvatarPendingSync())
        assertNotNull(ProfileAvatarManager.getLocalAvatarFile(app))

        repo.onAuthenticationSuccess("user-123", "habib@example.com")
        repo.signOut(LogoutMode.CLEAR_SYNCED_ACCOUNT_DATA)
        assertEquals("", repo.userInfo.full_name)
        assertEquals("", repo.userInfo.username)
        assertFalse(repo.userInfo.has_profile)
        assertNull(ProfileAvatarManager.getLocalAvatarFile(app))
    }

    @Test
    fun backupManager_roundTripsAvatarAndSkipsCorruptAvatarWithoutFailingRestore() = runBlocking {
        repo.signInAnonymously()
        repo.saveLocalProfile("Habib", "habib_01", hasProfile = true, avatarChanged = false)
        val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 5, 6, 7, 8)
        ProfileAvatarManager.saveAvatarBytes(app, jpegBytes)

        val backupJson = BackupManager.createBackup(
            context = app,
            userRepository = repo,
            questRepository = questRepo,
            statsRepository = statsRepo,
            widgetConfigDao = fakeWidgetDao
        )
        val parsed = BackupManager.parseBackupDataResilient(backupJson).getOrThrow()
        assertNotNull(parsed.data.profileAvatarBase64)
        assertTrue("profileAvatarBase64" in parsed.validSections)

        ProfileAvatarManager.deleteLocalAvatar(app)
        assertNull(ProfileAvatarManager.getLocalAvatarFile(app))

        val restoreOk = BackupManager.restoreBackupDetailed(
            context = app,
            backupJsonOrCiphertext = backupJson,
            userRepository = repo,
            questRepository = questRepo,
            statsRepository = statsRepo,
            widgetConfigDao = fakeWidgetDao
        )
        assertTrue(restoreOk is RestoreResult.Success)
        assertNotNull(ProfileAvatarManager.getLocalAvatarFile(app))

        ProfileAvatarManager.deleteLocalAvatar(app)
        val corruptJson = BackupManager.jsonSerializer.encodeToString(
            BackupData.serializer(),
            parsed.data.copy(userInfo = UserInfo(full_name = "Restored Name", username = "restored_user"), profileAvatarBase64 = "corrupt!!!")
        )
        val partial = BackupManager.restoreBackupDetailed(
            context = app,
            backupJsonOrCiphertext = corruptJson,
            userRepository = repo,
            questRepository = questRepo,
            statsRepository = statsRepo,
            widgetConfigDao = fakeWidgetDao
        )
        assertTrue(partial is RestoreResult.PartialSuccess)
        assertEquals("Restored Name", repo.userInfo.full_name)
        assertEquals("restored_user", repo.userInfo.username)
        assertNull(ProfileAvatarManager.getLocalAvatarFile(app))
    }
}
