package com.alhaq.amniquest.core.utils

import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.core.core.utils.DiagnosticLogLevel
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.CustomizationInfo
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.SkipReason
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.testutil.FakeApplication
import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BackupResilienceAndLoggerTest {

    @Test
    fun v2Backup_plaintextAndEncryptedRoundTrip_preservesAllNewFieldsAndSkipLogs() {
        val customInfo = CustomizationInfo(
            equippedTheme = "Mint Focus",
            homeLayout = "Mint Bento",
            iconPack = "Vibrant Accent",
            showClock = true,
            clockStyle = "Bold",
            clockSizeSp = 36f,
            clockOffsetX = 12f,
            clockOffsetY = -8f,
            is24Hr = true,
            textFont = "Editorial Serif",
            showWidget = true,
            widgetScale = 1.25f,
            widgetOffsetX = -15f,
            widgetOffsetY = 10f,
            widgetAlpha = 0.85f,
            showTodayQuestsHeader = true,
            todayQuestsTitle = "Daily Focus",
            todayQuestsSizeSp = 24f,
            todayQuestsOffsetX = 5f,
            todayQuestsOffsetY = -5f,
            showQuestsSection = true,
            questItemSizeSp = 18f,
            showShortcuts = true,
            shortcutSizeSp = 16f,
            showCoins = false,
            showStreak = true,
            showBottomDock = true,
            showSwipeUpHint = false
        )

        val user = UserInfo(
            id = "user-123",
            username = "habib",
            coins = 250,
            customization_info = customInfo
        )

        val quest = CommonQuestInfo(
            id = "quest-1",
            user_id = "user-123",
            title = "Fajr Prayer",
            selected_days = setOf(DayOfWeek.MON, DayOfWeek.FRI)
        )

        val statDone = BackupStatEntry(
            id = "stat-done",
            quest_id = "quest-1",
            user_id = "user-123",
            date = LocalDate(2026, 12, 9),
            isSkipped = false,
            skipReason = null
        )
        val statSkipped = BackupStatEntry(
            id = "stat-skip",
            quest_id = "quest-1",
            user_id = "user-123",
            date = LocalDate(2026, 12, 10),
            isSkipped = true,
            skipReason = SkipReason.EMERGENCY.label
        )

        val backup = BackupData(
            version = 2,
            userInfo = user,
            quests = listOf(quest),
            statEntries = listOf(statDone, statSkipped),
            widgets = listOf(AppWidgetConfigBackup("w1", 42, 200, 150, true, false, true, 0)),
            shortcuts = listOf("com.example.app"),
            distractingApps = setOf("com.distract.app"),
            ignoredUsagePackages = setOf("com.system.launcher"),
            reflectionEntries = mapOf("quest-1_2026-12-10" to "Felt focused today")
        )

        val plainJson = BackupManager.jsonSerializer.encodeToString(backup)
        val parsedPlain = BackupManager.parseBackupDataResilient(plainJson).getOrThrow()
        assertTrue(parsedPlain.warnings.isEmpty())
        assertEquals("Mint Bento", parsedPlain.data.userInfo?.customization_info?.homeLayout)
        assertEquals("Vibrant Accent", parsedPlain.data.userInfo?.customization_info?.iconPack)
        assertEquals("Daily Focus", parsedPlain.data.userInfo?.customization_info?.todayQuestsTitle)
        assertFalse(parsedPlain.data.userInfo?.customization_info?.showCoins ?: true)
        assertEquals(2, parsedPlain.data.statEntries.size)
        assertTrue(parsedPlain.data.statEntries[1].isSkipped)
        assertEquals("Emergency", parsedPlain.data.statEntries[1].skipReason)
        assertEquals(listOf("com.example.app"), parsedPlain.data.shortcuts)
        assertEquals(setOf("com.distract.app"), parsedPlain.data.distractingApps)
        assertEquals(setOf("com.system.launcher"), parsedPlain.data.ignoredUsagePackages)
        assertEquals("Felt focused today", parsedPlain.data.reflectionEntries["quest-1_2026-12-10"])

        val encrypted = BackupManager.encrypt(plainJson, "SecretPass!1".toCharArray())
        val decrypted = BackupManager.decrypt(encrypted, "SecretPass!1".toCharArray())
        val parsedEncrypted = BackupManager.parseBackupDataResilient(decrypted).getOrThrow()
        assertEquals(parsedPlain.data.statEntries, parsedEncrypted.data.statEntries)
        assertEquals(parsedPlain.data.shortcuts, parsedEncrypted.data.shortcuts)
    }

    @Test
    fun v1BackupCompatibility_decodesLegacyStatsWithoutStatEntries() {
        val v1Json = """
            {
              "version": 1,
              "quests": [
                { "id": "q1", "user_id": "u1", "title": "Read 10 pages" }
              ],
              "stats": [
                { "id": "s1", "quest_id": "q1", "user_id": "u1", "date": "2026-11-01" }
              ]
            }
        """.trimIndent()

        val parsed = BackupManager.parseBackupDataResilient(v1Json).getOrThrow()
        assertEquals(1, parsed.data.version)
        assertEquals(1, parsed.data.quests.size)
        assertEquals(1, parsed.data.statEntries.size)
        assertEquals("q1", parsed.data.statEntries[0].quest_id)
        assertFalse(parsed.data.statEntries[0].isSkipped)
    }

    @Test
    fun partialCorruption_recoversValidSectionsAndValidArrayItems() {
        val partiallyCorruptJson = """
            {
              "version": 2,
              "userInfo": "CORRUPT_USER_OBJECT",
              "quests": [
                { "id": "q-valid-1", "user_id": "u1", "title": "Valid Quest 1" },
                { "broken_quest": true },
                { "id": "q-valid-2", "user_id": "u1", "title": "Valid Quest 2" }
              ],
              "statEntries": [
                { "id": "s1", "quest_id": "q-valid-1", "user_id": "u1", "date": "2026-12-08", "isSkipped": false },
                { "id": "s-bad", "quest_id": "q-valid-1", "date": "NOT-A-DATE" },
                { "id": "s2", "quest_id": "q-valid-2", "user_id": "u1", "date": "2026-12-09", "isSkipped": true, "skipReason": "Forgotten" }
              ],
              "shortcuts": ["com.good.app", 12345]
            }
        """.trimIndent()

        val parsed = BackupManager.parseBackupDataResilient(partiallyCorruptJson).getOrThrow()
        assertEquals(null, parsed.data.userInfo)
        assertFalse("userInfo" in parsed.validSections)
        assertTrue("quests" in parsed.validSections)
        assertTrue("stats" in parsed.validSections)
        assertEquals(2, parsed.data.quests.size)
        assertEquals(2, parsed.data.statEntries.size)
        assertEquals("Forgotten", parsed.data.statEntries[1].skipReason)
        assertEquals(listOf("com.good.app"), parsed.data.shortcuts)
        assertTrue("Expected warnings for corrupt entries", parsed.warnings.size >= 4)
    }

    @Test
    fun errorCorrection_clampsOutOfBoundsCustomizationValues() {
        val outOfBoundsJson = """
            {
              "version": 2,
              "userInfo": {
                "id": "u1",
                "customization_info": {
                  "widgetScale": 99.0,
                  "widgetAlpha": -1.0,
                  "widgetOffsetX": 9999.0,
                  "clockSizeSp": 500.0,
                  "bgScale": 0.05,
                  "bgDim": -5.0,
                  "todayQuestsSizeSp": 200.0
                }
              }
            }
        """.trimIndent()

        val parsed = BackupManager.parseBackupDataResilient(outOfBoundsJson).getOrThrow()
        val info = parsed.data.userInfo!!.customization_info
        assertEquals(1.6f, info.widgetScale, 0.001f)
        assertEquals(0.15f, info.widgetAlpha, 0.001f)
        assertEquals(140f, info.widgetOffsetX, 0.001f)
        assertEquals(60f, info.clockSizeSp, 0.001f)
        assertEquals(0.5f, info.bgScale, 0.001f)
        assertEquals(0.0f, info.bgDim, 0.001f)
        assertEquals(40f, info.todayQuestsSizeSp, 0.001f)
    }

    @Test
    fun diagnosticLogger_logsWarnErrorCrashWithPiiRedactionAndLegacyParsing() {
        val tempFile = File.createTempFile("diag_test", ".txt")
        tempFile.deleteOnExit()
        tempFile.writeText(
            """
            --- Crash at 2026-12-01 10:00:00 ---
            java.lang.IllegalStateException: Legacy crash
            """.trimIndent() + "\n"
        )

        AppDiagnosticLogger.appendToFile(
            logFile = tempFile,
            level = DiagnosticLogLevel.WARN,
            source = "BackupManager",
            message = "Skipped item for user@example.com with token=secret123"
        )
        AppDiagnosticLogger.appendToFile(
            logFile = tempFile,
            level = DiagnosticLogLevel.ERROR,
            source = "SyncWorker",
            message = "Auth failed Bearer abcdef123456",
            throwable = RuntimeException("Boom")
        )

        val entries = AppDiagnosticLogger.readEntriesFromFile(tempFile)
        assertEquals(3, entries.size)
        // Newest first
        assertEquals(DiagnosticLogLevel.ERROR, entries[0].level)
        assertTrue(entries[0].message.contains("[REDACTED_TOKEN]"))
        assertFalse(entries[0].message.contains("abcdef123456"))
        assertTrue(entries[0].details.contains("RuntimeException: Boom"))

        assertEquals(DiagnosticLogLevel.WARN, entries[1].level)
        assertTrue(entries[1].message.contains("[REDACTED_EMAIL]"))
        assertTrue(entries[1].message.contains("token=[REDACTED]"))
        assertFalse(entries[1].message.contains("user@example.com"))

        assertEquals(DiagnosticLogLevel.CRASH, entries[2].level)
        assertEquals("CrashLogger", entries[2].source)
    }

    @Test
    fun diagnosticLogger_formatGithubDiagnosticReport_redactsPiiAndHandlesEmptyAndOversizedLogs() {
        val emptyReport = AppDiagnosticLogger.formatGithubDiagnosticReport(
            rawLogs = "   ",
            appVersion = "0.0.1",
            buildFlavor = "fdroid",
            deviceInfo = "Pixel 9 (Android 15, API 35)"
        )
        assertTrue(emptyReport.contains("App Version: 0.0.1 (fdroid)"))
        assertTrue(emptyReport.contains("No warnings, errors, or crashes recorded."))

        val populatedReport = AppDiagnosticLogger.formatGithubDiagnosticReport(
            rawLogs = "=== [2026-12-10 05:00:00] [ERROR] [Auth] Failed for user@example.com Bearer secretJwt123 ===",
            appVersion = "0.0.1",
            buildFlavor = "play",
            deviceInfo = "Pixel 9 (Android 15, API 35)"
        )
        assertTrue(populatedReport.contains("[REDACTED_EMAIL]"))
        assertTrue(populatedReport.contains("[REDACTED_TOKEN]"))
        assertFalse(populatedReport.contains("user@example.com"))
        assertFalse(populatedReport.contains("secretJwt123"))
        assertTrue(populatedReport.contains("```text"))

        val hugeLogs = buildString {
            repeat(900) { idx ->
                append("=== [2026-12-10 05:00:00] [WARN] [Tag$idx] Entry number $idx padding-payload-01234567890123456789 ===\n")
            }
        }
        val truncatedReport = AppDiagnosticLogger.formatGithubDiagnosticReport(
            rawLogs = hugeLogs,
            appVersion = "0.0.1",
            buildFlavor = "fdroid",
            deviceInfo = "Pixel 9 (Android 15, API 35)"
        )
        assertTrue(truncatedReport.contains("[Truncated older entries to fit clipboard]"))
        assertTrue(truncatedReport.contains("[Tag899]"))
        assertTrue(truncatedReport.length < 34_000)
    }

    @Test
    fun diagnosticLogger_redactsJwtsAndTracksUnreviewedCrashState() {
        val sampleJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1c2VyMSJ9.abcDEF1234567890"
        val sanitized = AppDiagnosticLogger.sanitizePii(
            "User admin@alhaq.uk failed with token $sampleJwt"
        )
        assertTrue(sanitized.contains("[REDACTED_EMAIL]"))
        assertTrue(sanitized.contains("[REDACTED_JWT]"))
        assertFalse(sanitized.contains("admin@alhaq.uk"))
        assertFalse(sanitized.contains("abcDEF1234567890"))

        val tempDir = Files.createTempDirectory("crash_flag_test").toFile()
        val fakeApp = FakeApplication(tempDir)
        try {
            assertNull(AppDiagnosticLogger.getUnreviewedCrashSummary(fakeApp))

            AppDiagnosticLogger.recordUnreviewedCrash(
                fakeApp,
                IllegalStateException("Crash for tester@alhaq.uk jwt=$sampleJwt")
            )
            val recorded = AppDiagnosticLogger.getUnreviewedCrashSummary(fakeApp)
            assertNotNull(recorded)
            assertTrue(recorded!!.summary.contains("[REDACTED_EMAIL]"))
            assertTrue(recorded.summary.contains("[REDACTED_JWT]"))
            assertFalse(recorded.summary.contains("tester@alhaq.uk"))
            assertFalse(recorded.summary.contains("abcDEF1234567890"))

            AppDiagnosticLogger.clearUnreviewedCrash(fakeApp)
            assertNull(AppDiagnosticLogger.getUnreviewedCrashSummary(fakeApp))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
