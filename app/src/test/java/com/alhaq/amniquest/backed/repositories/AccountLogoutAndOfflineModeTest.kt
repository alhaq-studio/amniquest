package com.alhaq.amniquest.backed.repositories

import android.content.Context
import com.alhaq.amniquest.app.screens.account.formatAuthRestError
import com.alhaq.amniquest.auth.AppAccountTaggingHelper
import com.alhaq.amniquest.auth.GoogleSupabaseAuthHelper
import com.alhaq.amniquest.auth.UsernameValidator
import com.alhaq.amniquest.data.CommonQuestInfo
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import com.alhaq.amniquest.data.StatsInfo
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.testutil.FakeApplication
import com.alhaq.amniquest.testutil.FakeQuestDao
import com.alhaq.amniquest.testutil.FakeStatsInfoDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AccountLogoutAndOfflineModeTest {

    private lateinit var tempDir: File
    private lateinit var app: FakeApplication
    private lateinit var questRepo: QuestRepository
    private lateinit var statsRepo: StatsRepository
    private lateinit var repo: UserRepository

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("account_logout_test").toFile()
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
    fun signInAnonymously_persistsOfflineModeAcrossReload() {
        repo.signInAnonymously()

        assertTrue(repo.userInfo.isAnonymous)
        assertFalse(repo.isCloudSyncEnabled())
        assertFalse(repo.cloudSyncEnabledState.value)

        // Reload in a fresh UserRepository instance
        val reloaded = UserRepository(app, statsRepo, questRepo)
        assertTrue(reloaded.userInfo.isAnonymous)
        assertFalse(reloaded.isCloudSyncEnabled())
        assertFalse(reloaded.cloudSyncEnabledState.value)
    }

    @Test
    fun setCloudSyncEnabled_rejectedWhileAnonymous_allowedWhenSignedIn() {
        repo.signInAnonymously()
        assertFalse(repo.setCloudSyncEnabled(true))
        assertFalse(repo.isCloudSyncEnabled())

        // Simulate signed-in user
        repo.userInfo.id = "user-123"
        repo.userInfo.isAnonymous = false
        repo.saveUserInfo(isSetLastUpdated = false)

        assertTrue(repo.setCloudSyncEnabled(true))
        assertTrue(repo.isCloudSyncEnabled())
        assertTrue(repo.cloudSyncEnabledState.value)

        assertTrue(repo.setCloudSyncEnabled(false))
        assertFalse(repo.isCloudSyncEnabled())
        assertFalse(repo.cloudSyncEnabledState.value)
    }

    @Test
    fun signOut_keepLocalData_preservesQuestsStatsReflectionsOnboardingAndTurnsSyncOff() = runBlocking {
        // Seed signed-in user + local data
        app.getSharedPreferences("authtoken", Context.MODE_PRIVATE).edit().putString("key", "user-123").apply()
        app.getSharedPreferences("onboard", Context.MODE_PRIVATE).edit().putBoolean("onboard", true).apply()
        app.getSharedPreferences("local_reflections", Context.MODE_PRIVATE).edit().putString("entry_1", "Grateful").apply()

        repo.userInfo = UserInfo(
            id = "user-123",
            username = "habib",
            full_name = "Habib Rahman",
            has_profile = true,
            xp = 450,
            coins = 250,
            isAnonymous = false
        )
        repo.userInfo.customization_info.equippedTheme = "Paper Light"
        repo.setCloudSyncEnabled(true)
        repo.saveUserInfo(isSetLastUpdated = false)

        val quest = CommonQuestInfo(id = "q1", user_id = "user-123", title = "Read Book")
        questRepo.upsertQuest(quest)
        val stat = StatsInfo(id = "s1", quest_id = "q1", user_id = "user-123", date = LocalDate.parse("2026-12-10"))
        statsRepo.upsertStats(stat)

        repo.signOut(LogoutMode.KEEP_LOCAL_DATA)

        // Auth session cleared & sync disabled
        assertTrue(repo.userInfo.isAnonymous)
        assertEquals("", repo.userInfo.id)
        assertFalse(repo.isCloudSyncEnabled())
        assertNull(app.getSharedPreferences("authtoken", Context.MODE_PRIVATE).getString("key", null))

        // Local profile, quests, stats, reflections, customization, and onboarding preserved
        assertEquals("habib", repo.userInfo.username)
        assertEquals(450, repo.userInfo.xp)
        assertEquals(250, repo.userInfo.coins)
        assertEquals("Paper Light", repo.userInfo.customization_info.equippedTheme)
        assertEquals(1, questRepo.getAllQuests().first().size)
        assertEquals(1, statsRepo.getAllStatsForUser().first().size)
        assertTrue(app.getSharedPreferences("onboard", Context.MODE_PRIVATE).getBoolean("onboard", false))
        assertEquals("Grateful", app.getSharedPreferences("local_reflections", Context.MODE_PRIVATE).getString("entry_1", null))
    }

    @Test
    fun signOut_clearSyncedAccountData_clearsIdentityCacheButKeepsLocalQuestsStatsAndOnboarding() = runBlocking {
        app.getSharedPreferences("authtoken", Context.MODE_PRIVATE).edit().putString("key", "user-123").apply()
        app.getSharedPreferences("onboard", Context.MODE_PRIVATE).edit().putBoolean("onboard", true).apply()
        app.getSharedPreferences("local_reflections", Context.MODE_PRIVATE).edit().putString("entry_1", "Grateful").apply()

        repo.userInfo = UserInfo(
            id = "user-123",
            username = "habib",
            full_name = "Habib Rahman",
            has_profile = true,
            xp = 450,
            coins = 250,
            fcm_tokens = listOf("tok1"),
            isAnonymous = false
        )
        repo.userInfo.customization_info.equippedTheme = "Paper Light"
        repo.setCloudSyncEnabled(true)
        repo.saveUserInfo(isSetLastUpdated = false)

        val quest = CommonQuestInfo(id = "q1", user_id = "user-123", title = "Read Book")
        questRepo.upsertQuest(quest)
        val stat = StatsInfo(id = "s1", quest_id = "q1", user_id = "user-123", date = LocalDate.parse("2026-12-10"))
        statsRepo.upsertStats(stat)

        repo.signOut(LogoutMode.CLEAR_SYNCED_ACCOUNT_DATA)

        // Account identity & tokens cleared, cloud sync off
        assertTrue(repo.userInfo.isAnonymous)
        assertEquals("", repo.userInfo.id)
        assertEquals("", repo.userInfo.username)
        assertEquals("", repo.userInfo.full_name)
        assertFalse(repo.userInfo.has_profile)
        assertTrue(repo.userInfo.fcm_tokens.isEmpty())
        assertFalse(repo.isCloudSyncEnabled())
        assertNull(app.getSharedPreferences("authtoken", Context.MODE_PRIVATE).getString("key", null))

        // Local quests, stats, reflections, customization, and onboarding still intact
        assertEquals("Paper Light", repo.userInfo.customization_info.equippedTheme)
        assertEquals(1, questRepo.getAllQuests().first().size)
        assertEquals(1, statsRepo.getAllStatsForUser().first().size)
        assertTrue(app.getSharedPreferences("onboard", Context.MODE_PRIVATE).getBoolean("onboard", false))
        assertEquals("Grateful", app.getSharedPreferences("local_reflections", Context.MODE_PRIVATE).getString("entry_1", null))
    }

    @Test
    fun validateGoogleLinkEmailConsistency_enforcesMatchingEmailAndAllowsBlankSignedInEmail() {
        assertNull(GoogleSupabaseAuthHelper.validateGoogleLinkEmailConsistency("User@Example.com", "user@example.com"))
        assertNull(GoogleSupabaseAuthHelper.validateGoogleLinkEmailConsistency(null, "user@example.com"))
        assertNull(GoogleSupabaseAuthHelper.validateGoogleLinkEmailConsistency("   ", "user@example.com"))

        val mismatch = GoogleSupabaseAuthHelper.validateGoogleLinkEmailConsistency("one@example.com", "two@example.com")
        assertTrue(mismatch != null && mismatch.contains("one@example.com"))

        val blankGoogle = GoogleSupabaseAuthHelper.validateGoogleLinkEmailConsistency("one@example.com", "   ")
        assertTrue(blankGoogle != null)
    }

    @Test
    fun linkedGoogleEmail_persistsWhenSignedInAndClearsOnSignOut() = runBlocking {
        repo.userInfo = UserInfo(id = "user-123", isAnonymous = false)
        repo.saveUserInfo(isSetLastUpdated = false)

        repo.setLinkedGoogleEmail("habib@example.com")
        assertEquals("habib@example.com", repo.linkedGoogleEmailState.value)

        val reloaded = UserRepository(app, statsRepo, questRepo)
        assertEquals("habib@example.com", reloaded.linkedGoogleEmailState.value)

        repo.signOut(LogoutMode.KEEP_LOCAL_DATA)
        assertEquals("", repo.linkedGoogleEmailState.value)
    }

    @Test
    fun buildUpdatedAppMetadata_setsFreshSignupAndMergesExistingShieldUserWithoutDuplicates() {
        val fresh = AppAccountTaggingHelper.buildUpdatedAppMetadata(
            existingMetadata = null,
            flavor = "play",
            appVersion = "0.0.1-play"
        )
        assertEquals("amniquest", fresh["signup_app"]?.jsonPrimitive?.content)
        assertEquals("amniquest", fresh["last_app"]?.jsonPrimitive?.content)
        assertEquals("play", fresh["amniquest_flavor"]?.jsonPrimitive?.content)
        assertEquals("0.0.1-play", fresh["amniquest_version"]?.jsonPrimitive?.content)
        assertEquals(listOf("amniquest"), fresh["apps"]?.jsonArray?.map { it.jsonPrimitive.content })

        val existingShield = buildJsonObject {
            put("signup_app", "amnishield")
            put("last_app", "amnishield")
            put("apps", buildJsonArray { add(JsonPrimitive("amnishield")) })
            put("custom_flag", "keep-me")
        }
        val merged = AppAccountTaggingHelper.buildUpdatedAppMetadata(
            existingMetadata = existingShield,
            flavor = "fdroid",
            appVersion = "0.0.1-fdroid"
        )
        assertEquals("amnishield", merged["signup_app"]?.jsonPrimitive?.content)
        assertEquals("amniquest", merged["last_app"]?.jsonPrimitive?.content)
        assertEquals("keep-me", merged["custom_flag"]?.jsonPrimitive?.content)
        assertEquals(listOf("amnishield", "amniquest"), merged["apps"]?.jsonArray?.map { it.jsonPrimitive.content })

        val deduped = AppAccountTaggingHelper.buildUpdatedAppMetadata(
            existingMetadata = merged,
            flavor = "fdroid",
            appVersion = "0.0.1-fdroid"
        )
        assertEquals(listOf("amnishield", "amniquest"), deduped["apps"]?.jsonArray?.map { it.jsonPrimitive.content })
    }

    @Test
    fun usernameValidator_enforcesLengthCharsReservedAndNormalization() {
        assertEquals("habib_01", UsernameValidator.normalize("  Habib_01 "))
        assertNull(UsernameValidator.validate("habib_01"))
        assertNull(UsernameValidator.validate("abc"))

        assertTrue(UsernameValidator.validate("ab") != null)
        assertTrue(UsernameValidator.validate("a".repeat(25)) != null)
        assertTrue(UsernameValidator.validate("bad-name") != null)
        assertTrue(UsernameValidator.validate("admin") != null)
        assertTrue(UsernameValidator.validate("AmniQuest") != null)
    }

    @Test
    fun signOut_withoutPreFlush_clearsIdentityAndDisablesCloudSync() = runBlocking {
        app.getSharedPreferences("authtoken", Context.MODE_PRIVATE).edit().putString("key", "user-123").apply()
        repo.userInfo = UserInfo(
            id = "user-123",
            username = "habib",
            full_name = "Habib Rahman",
            has_profile = true,
            isAnonymous = false,
            needsSync = true
        )
        repo.setCloudSyncEnabled(true)
        repo.saveUserInfo(isSetLastUpdated = false)

        repo.signOut(mode = LogoutMode.CLEAR_SYNCED_ACCOUNT_DATA, flushBeforeSignOut = false)

        assertTrue(repo.userInfo.isAnonymous)
        assertEquals("", repo.userInfo.id)
        assertEquals("", repo.userInfo.username)
        assertFalse(repo.userInfo.has_profile)
        assertFalse(repo.userInfo.needsSync)
        assertFalse(repo.isCloudSyncEnabled())
        assertNull(app.getSharedPreferences("authtoken", Context.MODE_PRIVATE).getString("key", null))
    }

    @Test
    fun formatAuthRestError_guidesGoogleAndOtpUsersOnInvalidCredentials() {
        val msg = formatAuthRestError("invalid_credentials", "Invalid login credentials", null)
        assertTrue(msg.contains("Email Code (OTP)"))
        assertTrue(msg.contains("Google"))
        assertTrue(msg.contains("Forgot password"))
    }
}
