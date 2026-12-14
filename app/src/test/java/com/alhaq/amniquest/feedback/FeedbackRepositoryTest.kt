package com.alhaq.amniquest.feedback

import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.core.core.utils.DiagnosticLogLevel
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

private class FakeFeedbackRemoteGateway : FeedbackRemoteGateway {
    val calls = mutableListOf<Pair<FeedbackSubmission, String?>>()
    var nextResult: Result<FeedbackSubmitResult> = Result.success(
        FeedbackSubmitResult(id = "fb-test-123", category = "feedback", createdAt = "2026-12-14T12:00:00Z")
    )

    override suspend fun submit(
        submission: FeedbackSubmission,
        accessToken: String?
    ): Result<FeedbackSubmitResult> {
        calls.add(submission to accessToken)
        return nextResult
    }
}

class FeedbackRepositoryTest {

    private lateinit var tempDir: File
    private lateinit var app: FakeApplication
    private lateinit var userRepo: UserRepository
    private lateinit var fakeGateway: FakeFeedbackRemoteGateway
    private lateinit var feedbackRepo: FeedbackRepository

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("feedback_repo_test").toFile()
        app = FakeApplication(tempDir)
        userRepo = UserRepository(
            context = app,
            statsRepository = StatsRepository(FakeStatsInfoDao()),
            questRepository = QuestRepository(FakeQuestDao())
        )
        fakeGateway = FakeFeedbackRemoteGateway()
        feedbackRepo = FeedbackRepository(app, userRepo, fakeGateway)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun validateAndPrepare_enforcesTitleDescriptionAndEmailBounds() {
        val shortTitle = feedbackRepo.validateAndPrepare(
            category = FeedbackCategory.FEEDBACK,
            title = "Hi",
            description = "This description is long enough to pass.",
            includeLogs = false
        )
        assertTrue(shortTitle.isFailure)

        val shortDesc = feedbackRepo.validateAndPrepare(
            category = FeedbackCategory.FEATURE_REQUEST,
            title = "Add Qibla Widget",
            description = "Too short",
            includeLogs = false
        )
        assertTrue(shortDesc.isFailure)

        val badEmail = feedbackRepo.validateAndPrepare(
            category = FeedbackCategory.BUG_CRASH,
            title = "App crash on resume",
            description = "Detailed description of the crash on resume.",
            includeLogs = false,
            contactEmail = "not-an-email"
        )
        assertTrue(badEmail.isFailure)
    }

    @Test
    fun submitFeedback_whenIncludeLogsFalse_neverAttachesLocalCrashLogs() = runBlocking {
        AppDiagnosticLogger.appendToFile(
            logFile = AppDiagnosticLogger.getLogFile(app),
            level = DiagnosticLogLevel.CRASH,
            source = "UncaughtException",
            message = "Fatal crash for user@example.com with eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTYifQ.signaturepart"
        )

        userRepo.signInAnonymously()
        val result = feedbackRepo.submitFeedback(
            category = FeedbackCategory.FEEDBACK,
            title = "Love the clean launcher",
            description = "Minimal mode works smoothly on tablet and phone.",
            includeLogs = false,
            appVersion = "0.0.2-fdroid",
            buildFlavor = "fdroid"
        )

        assertTrue(result.isSuccess)
        assertEquals(1, fakeGateway.calls.size)
        val (sent, token) = fakeGateway.calls.first()
        assertEquals("amniquest", sent.appId)
        assertEquals(FeedbackCategory.FEEDBACK, sent.category)
        assertFalse(sent.includeLogs)
        assertNull(sent.diagnosticLogs)
        assertNull(token)
        assertTrue(sent.deviceModel.isNotBlank())
        assertTrue(sent.osInfo.isNotBlank())
    }

    @Test
    fun submitFeedback_whenIncludeLogsTrue_attachesRedactedLogsForAllCategories() = runBlocking {
        val sampleJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1c2VyMTIzIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c"
        AppDiagnosticLogger.appendToFile(
            logFile = AppDiagnosticLogger.getLogFile(app),
            level = DiagnosticLogLevel.ERROR,
            source = "SyncWorker",
            message = "Failed user@example.com Bearer supersecret123 jwt=$sampleJwt"
        )

        for (category in FeedbackCategory.entries) {
            fakeGateway.nextResult = Result.success(
                FeedbackSubmitResult(id = "id-${category.wireValue}", category = category.wireValue)
            )
            val res = feedbackRepo.submitFeedback(
                category = category,
                title = "Report for ${category.wireValue}",
                description = "Detailed report payload for ${category.label}.",
                includeLogs = true,
                appVersion = "0.0.2-play",
                buildFlavor = "play"
            )
            assertTrue(res.isSuccess)
        }

        assertEquals(3, fakeGateway.calls.size)
        fakeGateway.calls.forEach { (sent, _) ->
            assertEquals("amniquest", sent.appId)
            assertTrue(sent.includeLogs)
            assertNotNull(sent.diagnosticLogs)
            val logs = sent.diagnosticLogs!!
            assertTrue(logs.contains("[REDACTED_EMAIL]"))
            assertTrue(logs.contains("[REDACTED_TOKEN]"))
            assertTrue(logs.contains("[REDACTED_JWT]"))
            assertFalse(logs.contains("user@example.com"))
            assertFalse(logs.contains("supersecret123"))
            assertFalse(logs.contains("SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c"))
        }
    }
}
