package com.alhaq.amniquest.feedback

import android.content.Context
import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.auth.auth
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Privacy-first unified feedback repository for general feedback, feature requests,
 * and explicit opt-in bug/crash reports. Zero diagnostic logs leave the device unless
 * includeLogs == true and the user explicitly submits.
 */
@Singleton
class FeedbackRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userRepository: UserRepository,
    private val remoteGateway: FeedbackRemoteGateway
) {
    companion object {
        const val MIN_TITLE_LEN = 3
        const val MAX_TITLE_LEN = 160
        const val MIN_DESC_LEN = 10
        const val MAX_DESC_LEN = 4000
        private val simpleEmailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }

    fun validateAndPrepare(
        category: FeedbackCategory,
        title: String,
        description: String,
        includeLogs: Boolean,
        contactEmail: String? = null,
        appVersion: String = BuildConfig.VERSION_NAME,
        buildFlavor: String = BuildConfig.FLAVOR
    ): Result<FeedbackSubmission> {
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        val cleanEmail = contactEmail?.trim()?.takeIf { it.isNotEmpty() }

        if (cleanTitle.length !in MIN_TITLE_LEN..MAX_TITLE_LEN) {
            return Result.failure(
                IllegalArgumentException("Title must be between $MIN_TITLE_LEN and $MAX_TITLE_LEN characters.")
            )
        }
        if (cleanDescription.length !in MIN_DESC_LEN..MAX_DESC_LEN) {
            return Result.failure(
                IllegalArgumentException("Description must be between $MIN_DESC_LEN and $MAX_DESC_LEN characters.")
            )
        }
        if (cleanEmail != null && !simpleEmailRegex.matches(cleanEmail)) {
            return Result.failure(
                IllegalArgumentException("Please enter a valid contact email or leave it blank.")
            )
        }

        val attachedLogs = if (includeLogs) {
            AppDiagnosticLogger.buildSubmittableDiagnosticLogs(
                context = context,
                appVersion = appVersion,
                buildFlavor = buildFlavor
            ).takeIf { it.isNotBlank() }
        } else {
            null
        }

        return Result.success(
            FeedbackSubmission(
                appId = "amniquest",
                category = category,
                title = cleanTitle,
                description = cleanDescription,
                includeLogs = includeLogs && attachedLogs != null,
                diagnosticLogs = attachedLogs,
                appVersion = appVersion,
                buildFlavor = buildFlavor,
                platform = "android",
                deviceModel = AppDiagnosticLogger.formatDeviceModel(),
                osInfo = AppDiagnosticLogger.formatOsInfo(),
                contactEmail = cleanEmail
            )
        )
    }

    suspend fun submitFeedback(
        category: FeedbackCategory,
        title: String,
        description: String,
        includeLogs: Boolean,
        contactEmail: String? = null,
        appVersion: String = BuildConfig.VERSION_NAME,
        buildFlavor: String = BuildConfig.FLAVOR
    ): Result<FeedbackSubmitResult> {
        val prepared = validateAndPrepare(
            category = category,
            title = title,
            description = description,
            includeLogs = includeLogs,
            contactEmail = contactEmail,
            appVersion = appVersion,
            buildFlavor = buildFlavor
        ).getOrElse { return Result.failure(it) }

        val accessToken = if (!userRepository.userInfo.isAnonymous && Supabase.isInitialized()) {
            runCatching {
                Supabase.awaitSession()
                Supabase.supabase.auth.currentAccessTokenOrNull()
            }.getOrNull()
        } else {
            null
        }

        return submitPrepared(prepared, accessToken)
    }

    suspend fun submitPrepared(
        submission: FeedbackSubmission,
        accessToken: String?
    ): Result<FeedbackSubmitResult> {
        val normalized = if (!submission.includeLogs) {
            submission.copy(diagnosticLogs = null)
        } else {
            submission
        }
        return remoteGateway.submit(normalized, accessToken)
    }
}
