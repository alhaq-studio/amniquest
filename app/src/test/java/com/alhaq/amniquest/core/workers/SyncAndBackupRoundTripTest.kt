package com.alhaq.amniquest.core.workers

import com.alhaq.amniquest.core.utils.AppWidgetConfigBackup
import com.alhaq.amniquest.core.utils.BackupData
import com.alhaq.amniquest.core.utils.BackupManager
import com.alhaq.amniquest.core.utils.AiMismatchReport
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.CustomizationInfo
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.StatsInfo
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.data.game.Achievements
import com.alhaq.amniquest.data.game.InventoryItem
import com.alhaq.amniquest.data.game.StreakData
import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SyncAndBackupRoundTripTest {

    private val supabaseJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
        explicitNulls = false
        coerceInputValues = true
    }

    private fun sampleRemoteUser(userId: String) = UserInfo(
        id = userId,
        username = "amni_tester",
        full_name = "Amni Tester",
        has_profile = true,
        xp = 420,
        coins = 250,
        level = 4,
        inventory = hashMapOf(InventoryItem.STREAK_FREEZER to 3, InventoryItem.XP_BOOSTER to 1),
        customization_info = CustomizationInfo(
            equippedTheme = "Pitch Black",
            is24Hr = true,
            clockSizeSp = 48f,
            habitPrivacyMode = true
        ),
        achievements = listOf(Achievements.THE_EARLY_FEW),
        active_boosts = hashMapOf(),
        last_updated = 1_765_000_000_000L,
        created_on = Instant.parse("2026-10-01T08:00:00Z"),
        streak = StreakData(
            currentStreak = 12,
            longestStreak = 21,
            lastCompletedDate = "2026-12-06",
            streakFailureHistory = mapOf("2026-11-10" to 5)
        ),
        blockedAndroidPackages = setOf("com.instagram.android", "com.zhiliaoapp.musically"),
        unlockedAndroidPackages = mutableMapOf("com.instagram.android" to 0L),
        fcm_tokens = listOf("tok-1"),
        needsSync = false,
        isAnonymous = false
    )

    private fun sampleQuest(userId: String) = CommonQuestInfo(
        id = "quest-sync-1",
        user_id = userId,
        title = "Evening Deep Study",
        reward = 15,
        integration_id = BaseIntegrationId.DEEP_FOCUS,
        selected_days = setOf(DayOfWeek.MON, DayOfWeek.WED, DayOfWeek.FRI),
        auto_destruct = "2027-06-01",
        time_range = listOf(22, 6),
        created_on = "2026-10-01",
        last_completed_on = "2026-12-06",
        instructions = "Study 45 minutes without distractions",
        quest_json = "{\"focusMinutes\":45}",
        is_destroyed = false,
        synced = true,
        last_updated = 1_765_000_000_000L,
        isHardLock = true,
        startMinuteOfDay = 1320,
        endMinuteOfDay = 360,
        dailyWindowShiftMinutes = 5,
        targetStartMinuteOfDay = 1260,
        blockScope = "CUSTOM",
        customBlockedPackages = setOf("com.youtube.android"),
        focusDurationMinutes = 45,
        focusDailyDeltaMinutes = 5,
        focusTargetMinutes = 90
    )

    @Test
    fun forcePull_overwritesLocalEvenWhenLocalIsNewerOrHigher() {
        val userId = "00000000-0000-0000-0000-000000000010"
        val remote = sampleRemoteUser(userId)
        val localStaleButNewer = remote.copy(
            username = "local_override",
            xp = 9999,
            coins = 9999,
            level = 99,
            last_updated = remote.last_updated + 500_000L,
            needsSync = true
        )

        val resolution = resolveProfileSync(
            local = localStaleButNewer,
            remote = remote,
            userId = userId,
            isFirstTimeSync = true,
            forceOverwriteLocal = true
        )

        assertFalse(resolution.shouldPushToRemote)
        assertEquals("amni_tester", resolution.resolvedProfile.username)
        assertEquals(420, resolution.resolvedProfile.xp)
        assertEquals(250, resolution.resolvedProfile.coins)
        assertEquals(4, resolution.resolvedProfile.level)
        assertEquals(12, resolution.resolvedProfile.streak.currentStreak)
        assertTrue(resolution.resolvedProfile.customization_info.is24Hr)
    }

    @Test
    fun newDeviceSignIn_pullsCompleteRemoteProfileWithoutPushing() {
        val userId = "00000000-0000-0000-0000-000000000011"
        val remote = sampleRemoteUser(userId)
        val freshDeviceLocal = UserInfo(id = userId, isAnonymous = false)

        val resolution = resolveProfileSync(
            local = freshDeviceLocal,
            remote = remote,
            userId = userId,
            isFirstTimeSync = true,
            forceOverwriteLocal = false
        )

        assertFalse(resolution.shouldPushToRemote)
        assertEquals(remote.username, resolution.resolvedProfile.username)
        assertEquals(remote.xp, resolution.resolvedProfile.xp)
        assertEquals(remote.coins, resolution.resolvedProfile.coins)
        assertEquals(remote.streak.longestStreak, resolution.resolvedProfile.streak.longestStreak)
        assertEquals(remote.created_on, resolution.resolvedProfile.created_on)
        assertEquals(remote.blockedAndroidPackages, resolution.resolvedProfile.blockedAndroidPackages)
    }

    @Test
    fun offlineGuestConnect_mergesProgressAdditivelyAndPushes() {
        val userId = "00000000-0000-0000-0000-000000000012"
        val remote = sampleRemoteUser(userId).copy(xp = 200, coins = 150, level = 2)
        val offlineGuest = UserInfo(
            id = userId,
            xp = 500,
            coins = 300,
            level = 5,
            inventory = hashMapOf(InventoryItem.QUEST_SKIPPER to 2),
            streak = StreakData(currentStreak = 15, longestStreak = 30, lastCompletedDate = "2026-12-07"),
            last_updated = remote.last_updated + 10_000L,
            isAnonymous = false
        )

        val resolution = resolveProfileSync(
            local = offlineGuest,
            remote = remote,
            userId = userId,
            isFirstTimeSync = true,
            forceOverwriteLocal = false
        )

        assertTrue(resolution.shouldPushToRemote)
        assertEquals(500, resolution.resolvedProfile.xp)
        assertEquals(300, resolution.resolvedProfile.coins)
        assertEquals(5, resolution.resolvedProfile.level)
        assertEquals(15, resolution.resolvedProfile.streak.currentStreak)
        assertEquals(30, resolution.resolvedProfile.streak.longestStreak)
        assertEquals(3, resolution.resolvedProfile.inventory[InventoryItem.STREAK_FREEZER])
        assertEquals(2, resolution.resolvedProfile.inventory[InventoryItem.QUEST_SKIPPER])
    }

    @Test
    fun supabaseSerialization_matchesExactAmniquestSchemaColumns() {
        val userId = "00000000-0000-0000-0000-000000000013"
        val userJson = supabaseJson.parseToJsonElement(
            supabaseJson.encodeToString(sampleRemoteUser(userId))
        ).jsonObject
        val expectedProfileKeys = setOf(
            "id", "username", "full_name", "has_profile", "xp", "coins", "level",
            "inventory", "customization_info", "achievements", "active_boosts",
            "last_updated", "created_on", "streak", "blockedAndroidPackages",
            "unlockedAndroidPackages", "fcm_tokens"
        )
        assertEquals(expectedProfileKeys, userJson.keys)

        val questJson = supabaseJson.parseToJsonElement(
            supabaseJson.encodeToString(sampleQuest(userId))
        ).jsonObject
        val expectedQuestKeys = setOf(
            "id", "user_id", "title", "reward", "integration_id", "selected_days",
            "auto_destruct", "time_range", "created_on", "last_completed_on",
            "instructions", "quest_json", "is_destroyed", "last_updated", "isHardLock",
            "startMinuteOfDay", "endMinuteOfDay", "dailyWindowShiftMinutes",
            "targetStartMinuteOfDay", "blockScope", "customBlockedPackages",
            "focusDurationMinutes", "focusDailyDeltaMinutes", "focusTargetMinutes"
        )
        assertEquals(expectedQuestKeys, questJson.keys)

        val stats = StatsInfo(
            id = "stat-1",
            quest_id = "quest-sync-1",
            user_id = userId,
            date = LocalDate(2026, 11, 15)
        )
        val statsJson = supabaseJson.parseToJsonElement(
            supabaseJson.encodeToString(stats)
        ).jsonObject
        assertEquals(setOf("id", "quest_id", "user_id", "date"), statsJson.keys)

        val report = AiMismatchReport(
            quest_title = "Clean Desk",
            task_description = "Clean wooden desk",
            required_features = listOf("desk"),
            validation_engine = "local",
            model_id = "SIGLIP2_FP16",
            confidence_scores = "0.42",
            failure_reason = "Low score",
            user_note = "Well lit",
            photo_attached = true,
            photo_storage_path = "$userId/pic.jpg",
            device_model = "Pixel 9",
            android_api_level = 35,
            app_version = "1.0.0",
            user_id = userId
        )
        val reportJson = supabaseJson.parseToJsonElement(
            supabaseJson.encodeToString(report)
        ).jsonObject
        assertTrue(reportJson.containsKey("photo_storage_path"))
        assertTrue(reportJson.containsKey("required_features"))
    }

    @Test
    fun backupManager_plaintextAndEncryptedRoundTrip_preservesAllAppData() {
        val userId = "00000000-0000-0000-0000-000000000014"
        val backup = BackupData(
            version = 1,
            userInfo = sampleRemoteUser(userId),
            quests = listOf(sampleQuest(userId)),
            stats = listOf(
                StatsInfo("stat-old", "quest-sync-1", userId, LocalDate(2026, 11, 1)),
                StatsInfo("stat-today", "quest-sync-1", userId, LocalDate(2026, 12, 7))
            ),
            widgets = listOf(
                AppWidgetConfigBackup("w-1", 101, 200, 300, false, true, true, 0)
            )
        )

        val plainJson = BackupManager.jsonSerializer.encodeToString(backup)
        val parsedPlain = BackupManager.parseAndValidateBackupData(plainJson).getOrThrow()
        assertEquals(backup.userInfo?.username, parsedPlain.userInfo?.username)
        assertEquals(1, parsedPlain.quests.size)
        assertEquals(listOf(22, 6), parsedPlain.quests.first().time_range)
        assertEquals(45, parsedPlain.quests.first().focusDurationMinutes)
        assertEquals(2, parsedPlain.stats.size)
        assertEquals(1, parsedPlain.widgets.size)

        val encrypted = BackupManager.encrypt(plainJson, "StrongPass!2026".toCharArray())
        assertTrue(BackupManager.isEncryptedBackupPayload(encrypted))
        val decrypted = BackupManager.decrypt(encrypted, "StrongPass!2026".toCharArray())
        val parsedEncrypted = BackupManager.parseAndValidateBackupData(decrypted).getOrThrow()
        assertEquals(parsedPlain.quests.first().id, parsedEncrypted.quests.first().id)
        assertEquals(parsedPlain.stats.map { it.date }, parsedEncrypted.stats.map { it.date })
    }

    @Test
    fun postgrestTimestamptzOffsetFormat_deserializesIntoUserInfoCleanly() {
        val rawPostgrestJson = """
            {
              "id": "4ea922d9-9206-463c-94ac-881eafe7b0e6",
              "username": "amni_e2e_hero",
              "full_name": "Amni E2E Hero",
              "has_profile": true,
              "xp": 420,
              "coins": 275,
              "level": 3,
              "inventory": {"STREAK_FREEZER": 4},
              "customization_info": {"equippedTheme": "Pitch Black", "is24Hr": true},
              "achievements": ["THE_EARLY_FEW"],
              "active_boosts": {},
              "last_updated": 1765065600000,
              "created_on": "2026-10-01T08:00:00+00:00",
              "streak": {"currentStreak": 9, "longestStreak": 14, "lastCompletedDate": "2026-12-06"},
              "blockedAndroidPackages": ["com.instagram.android"],
              "unlockedAndroidPackages": {},
              "fcm_tokens": []
            }
        """.trimIndent()

        val decoded = supabaseJson.decodeFromString(UserInfo.serializer(), rawPostgrestJson)
        assertEquals("amni_e2e_hero", decoded.username)
        assertEquals(Instant.parse("2026-10-01T08:00:00Z"), decoded.created_on)
        assertEquals(420, decoded.xp)
        assertTrue(decoded.customization_info.is24Hr)

        val fractional = rawPostgrestJson.replace(
            "2026-10-01T08:00:00+00:00",
            "2026-10-01T08:00:00.654321+00:00"
        )
        val decodedMicros = supabaseJson.decodeFromString(UserInfo.serializer(), fractional)
        assertEquals(Instant.parse("2026-10-01T08:00:00.654321Z"), decodedMicros.created_on)
    }

    @Test
    fun mergePull_preservesBothLocalAndRemoteProfileAndQuestChanges() {
        val userId = "00000000-0000-0000-0000-000000000015"
        val remote = sampleRemoteUser(userId).copy(
            xp = 500,
            coins = 100,
            blockedAndroidPackages = setOf("com.instagram.android"),
            unlockedAndroidPackages = mutableMapOf("com.instagram.android" to 1000L),
            fcm_tokens = listOf("tok-remote"),
            last_updated = 1_765_000_000_000L
        )
        val localModified = remote.copy(
            xp = 300,
            coins = 450,
            has_profile = true,
            blockedAndroidPackages = setOf("com.zhiliaoapp.musically"),
            unlockedAndroidPackages = mutableMapOf("com.instagram.android" to 2500L),
            fcm_tokens = listOf("tok-local"),
            customization_info = remote.customization_info.copy(is24Hr = false),
            last_updated = 1_765_100_000_000L,
            needsSync = true
        )

        val profileMerge = resolveProfileSync(
            local = localModified,
            remote = remote,
            userId = userId,
            isFirstTimeSync = true,
            forceOverwriteLocal = false
        )

        assertTrue(profileMerge.shouldPushToRemote)
        assertEquals(500, profileMerge.resolvedProfile.xp)
        assertEquals(450, profileMerge.resolvedProfile.coins)
        assertEquals(
            setOf("com.instagram.android", "com.zhiliaoapp.musically"),
            profileMerge.resolvedProfile.blockedAndroidPackages
        )
        assertEquals(2500L, profileMerge.resolvedProfile.unlockedAndroidPackages?.get("com.instagram.android"))
        assertEquals(listOf("tok-remote", "tok-local"), profileMerge.resolvedProfile.fcm_tokens)
        assertFalse(profileMerge.resolvedProfile.customization_info.is24Hr)

        val remoteQuest = sampleQuest(userId).copy(
            title = "Cloud Title",
            last_updated = 1_765_000_000_000L,
            synced = true
        )
        val newerLocalUnsynced = remoteQuest.copy(
            title = "Edited Locally Title",
            last_updated = 1_765_100_000_000L,
            synced = false
        )
        val keptLocal = resolveMergeQuest(newerLocalUnsynced, remoteQuest, userId)
        assertEquals("Edited Locally Title", keptLocal.title)
        assertFalse(keptLocal.synced)

        val pulledNew = resolveMergeQuest(null, remoteQuest, userId)
        assertEquals("Cloud Title", pulledNew.title)
        assertTrue(pulledNew.synced)
    }

    @Test
    fun regularSync_preservesCoinSpendAndAppUnblockWhenLocalIsNewer() {
        val userId = "00000000-0000-0000-0000-000000000016"
        val remote = sampleRemoteUser(userId).copy(
            coins = 250,
            blockedAndroidPackages = setOf("com.instagram.android", "com.zhiliaoapp.musically"),
            last_updated = 1_765_000_000_000L
        )
        val localAfterSpendAndUnblock = remote.copy(
            coins = 180,
            blockedAndroidPackages = setOf("com.zhiliaoapp.musically"),
            last_updated = 1_765_050_000_000L,
            needsSync = true
        )

        val resolution = resolveProfileSync(
            local = localAfterSpendAndUnblock,
            remote = remote,
            userId = userId,
            isFirstTimeSync = false,
            forceOverwriteLocal = false
        )

        assertTrue(resolution.shouldPushToRemote)
        assertEquals(180, resolution.resolvedProfile.coins)
        assertEquals(setOf("com.zhiliaoapp.musically"), resolution.resolvedProfile.blockedAndroidPackages)
    }
}
