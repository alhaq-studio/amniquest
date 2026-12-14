package com.alhaq.amniquest.feedback

import com.alhaq.amniquest.core.Supabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

enum class FeedbackCategory(val wireValue: String, val label: String) {
    FEEDBACK("feedback", "General Feedback"),
    FEATURE_REQUEST("feature_request", "Recommend a Feature"),
    BUG_CRASH("bug_crash", "Bug / Crash Report");

    companion object {
        fun fromWireValue(raw: String?): FeedbackCategory {
            val normalized = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.wireValue == normalized } ?: FEEDBACK
        }
    }
}

data class FeedbackSubmission(
    val appId: String = "amniquest",
    val category: FeedbackCategory,
    val title: String,
    val description: String,
    val includeLogs: Boolean,
    val diagnosticLogs: String? = null,
    val appVersion: String,
    val buildFlavor: String,
    val platform: String = "android",
    val deviceModel: String,
    val osInfo: String,
    val contactEmail: String? = null
)

data class FeedbackSubmitResult(
    val id: String,
    val category: String,
    val createdAt: String? = null
)

interface FeedbackRemoteGateway {
    suspend fun submit(
        submission: FeedbackSubmission,
        accessToken: String?
    ): Result<FeedbackSubmitResult>
}

/**
 * 100% FOSS HTTP gateway over JDK HttpURLConnection targeting Supabase Edge Function
 * `submit-feedback`. Works for both signed-in accounts (attaching optional JWT) and
 * offline-first anonymous users (without requiring sign-in).
 */
@Singleton
class SupabaseFeedbackRemoteGateway @Inject constructor() : FeedbackRemoteGateway {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    override suspend fun submit(
        submission: FeedbackSubmission,
        accessToken: String?
    ): Result<FeedbackSubmitResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = Supabase.url.trimEnd('/')
            val payload = buildJsonObject {
                put("app_id", submission.appId)
                put("category", submission.category.wireValue)
                put("title", submission.title)
                put("description", submission.description)
                put("include_logs", submission.includeLogs && !submission.diagnosticLogs.isNullOrBlank())
                if (submission.includeLogs && !submission.diagnosticLogs.isNullOrBlank()) {
                    put("diagnostic_logs", submission.diagnosticLogs)
                }
                put("app_version", submission.appVersion)
                put("build_flavor", submission.buildFlavor)
                put("platform", submission.platform)
                put("device_model", submission.deviceModel)
                put("os_info", submission.osInfo)
                submission.contactEmail?.takeIf { it.isNotBlank() }?.let {
                    put("contact_email", it)
                }
            }.toString()

            val connection = (URL("$baseUrl/functions/v1/submit-feedback").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("apikey", Supabase.apiKey)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json")
                val bearer = accessToken?.trim()?.takeIf { it.isNotEmpty() } ?: Supabase.apiKey
                setRequestProperty("Authorization", "Bearer $bearer")
            }

            try {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }

                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val bodyText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

                if (code !in 200..299) {
                    val parsedErr = runCatching {
                        val obj = json.decodeFromString<JsonObject>(bodyText)
                        obj["error"]?.jsonPrimitive?.contentOrNull
                            ?: obj["message"]?.jsonPrimitive?.contentOrNull
                    }.getOrNull()
                    throw IllegalStateException(parsedErr ?: "HTTP $code submitting report")
                }

                val obj = json.decodeFromString<JsonObject>(bodyText)
                val id = obj["id"]?.jsonPrimitive?.contentOrNull
                    ?: throw IllegalStateException("Server did not return a report reference ID.")
                val cat = obj["category"]?.jsonPrimitive?.contentOrNull ?: submission.category.wireValue
                val createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull
                FeedbackSubmitResult(id = id, category = cat, createdAt = createdAt)
            } finally {
                connection.disconnect()
            }
        }
    }
}
