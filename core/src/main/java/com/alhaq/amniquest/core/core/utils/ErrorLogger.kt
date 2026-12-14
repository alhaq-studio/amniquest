package com.alhaq.amniquest.core.core.utils

import android.content.Context
import android.os.Build
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DiagnosticLogLevel(val tag: String) {
    WARN("WARN"),
    ERROR("ERROR"),
    CRASH("CRASH")
}

data class DiagnosticLogEntry(
    val timestamp: String,
    val level: DiagnosticLogLevel,
    val source: String,
    val message: String,
    val details: String = ""
)

data class UnreviewedCrashInfo(
    val timestampMs: Long,
    val summary: String
)

/**
 * On-device rolling diagnostic logger that strictly records ONLY warnings, errors, and crashes.
 * Applies regex PII sanitization so emails, bearer tokens, JWTs, and secrets are never persisted.
 */
object AppDiagnosticLogger {
    private const val LOG_FILE_NAME = "crash_log.txt"
    private const val CRASH_STATE_PREFS = "diagnostic_crash_state"
    private const val KEY_CRASH_PENDING = "crash_pending"
    private const val KEY_CRASH_TIMESTAMP_MS = "crash_timestamp_ms"
    private const val KEY_CRASH_SUMMARY = "crash_summary"
    private const val MAX_LOG_BYTES = 512 * 1024 // 512 KB rolling cap
    private const val MAX_SUBMIT_LOG_CHARS = 32_000
    private val lock = Any()

    @Volatile
    private var appContext: Context? = null

    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val bearerRegex = Regex("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+")
    private val jwtRegex = Regex("eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}")
    private val secretParamRegex = Regex("(?i)(password|token|apikey|api_key|secret|license)\\s*[:=]\\s*[^\\s,;\"'}]+")

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun getLogFile(context: Context): File = File(context.filesDir, LOG_FILE_NAME)

    fun sanitizePii(input: String): String {
        var sanitized = emailRegex.replace(input, "[REDACTED_EMAIL]")
        sanitized = bearerRegex.replace(sanitized, "$1[REDACTED_TOKEN]")
        sanitized = jwtRegex.replace(sanitized, "[REDACTED_JWT]")
        sanitized = secretParamRegex.replace(sanitized, "$1=[REDACTED]")
        return sanitized
    }

    fun formatDeviceModel(): String {
        val manufacturer = (Build.MANUFACTURER ?: "").trim()
        val model = (Build.MODEL ?: "").trim()
        val combined = listOf(manufacturer, model)
            .filter { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .joinToString(" ")
            .ifBlank { "Android Device" }
        return combined.take(120)
    }

    fun formatOsInfo(): String {
        val release = (Build.VERSION.RELEASE ?: "").trim().ifBlank { "Unknown" }
        val sdk = Build.VERSION.SDK_INT
        val device = formatDeviceModel()
        return "$device (Android $release, API $sdk)".take(160)
    }

    fun recordUnreviewedCrash(context: Context, throwable: Throwable) {
        runCatching {
            val typeName = throwable::class.java.simpleName.ifBlank { "Exception" }
            val rawMsg = throwable.message?.trim().orEmpty()
            val summary = sanitizePii(
                if (rawMsg.isNotEmpty()) "$typeName: $rawMsg" else typeName
            ).replace("\n", " ").take(220)
            context.getSharedPreferences(CRASH_STATE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CRASH_PENDING, true)
                .putLong(KEY_CRASH_TIMESTAMP_MS, System.currentTimeMillis())
                .putString(KEY_CRASH_SUMMARY, summary)
                .apply()
        }
    }

    fun getUnreviewedCrashSummary(context: Context): UnreviewedCrashInfo? {
        return runCatching {
            val sp = context.getSharedPreferences(CRASH_STATE_PREFS, Context.MODE_PRIVATE)
            if (!sp.getBoolean(KEY_CRASH_PENDING, false)) return null
            val ts = sp.getLong(KEY_CRASH_TIMESTAMP_MS, 0L)
            val summary = sp.getString(KEY_CRASH_SUMMARY, null)?.takeIf { it.isNotBlank() }
                ?: "Unexpected application closure"
            UnreviewedCrashInfo(timestampMs = ts, summary = summary)
        }.getOrNull()
    }

    fun clearUnreviewedCrash(context: Context) {
        runCatching {
            context.getSharedPreferences(CRASH_STATE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_CRASH_PENDING)
                .remove(KEY_CRASH_TIMESTAMP_MS)
                .remove(KEY_CRASH_SUMMARY)
                .apply()
        }
    }

    fun logWarning(source: String, message: String, throwable: Throwable? = null, context: Context? = null) {
        appendEntry(DiagnosticLogLevel.WARN, source, message, throwable, context)
    }

    fun logError(source: String, message: String, throwable: Throwable? = null, context: Context? = null) {
        appendEntry(DiagnosticLogLevel.ERROR, source, message, throwable, context)
    }

    fun logCrash(context: Context, throwable: Throwable) {
        val deviceInfo = "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
        appendEntry(DiagnosticLogLevel.CRASH, "UncaughtException", deviceInfo, throwable, context)
    }

    fun appendToFile(
        logFile: File,
        level: DiagnosticLogLevel,
        source: String,
        message: String,
        throwable: Throwable? = null
    ) {
        synchronized(lock) {
            try {
                logFile.parentFile?.mkdirs()
                trimIfOversized(logFile)
                val timeStamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val cleanSource = sanitizePii(source).replace("\n", " ").trim()
                val cleanMessage = sanitizePii(message).replace("\n", " ").trim()
                val stackTrace = if (throwable != null) {
                    val sw = StringWriter()
                    throwable.printStackTrace(PrintWriter(sw))
                    sanitizePii(sw.toString()).trim()
                } else {
                    ""
                }

                FileWriter(logFile, true).use { writer ->
                    writer.append("=== [$timeStamp] [${level.tag}] [$cleanSource] $cleanMessage ===\n")
                    if (stackTrace.isNotEmpty()) {
                        writer.append(stackTrace)
                        writer.append("\n")
                    }
                    writer.flush()
                }
            } catch (_: Exception) {
                // Never crash the app from diagnostic logging
            }
        }
    }

    private fun appendEntry(
        level: DiagnosticLogLevel,
        source: String,
        message: String,
        throwable: Throwable?,
        context: Context?
    ) {
        val ctx = context ?: appContext ?: return
        appendToFile(getLogFile(ctx), level, source, message, throwable)
    }

    private fun trimIfOversized(logFile: File) {
        if (!logFile.exists() || logFile.length() <= MAX_LOG_BYTES) return
        runCatching {
            val content = logFile.readText(Charsets.UTF_8)
            val keepFrom = (content.length - (MAX_LOG_BYTES / 2)).coerceAtLeast(0)
            val nextHeader = content.indexOf("=== [", keepFrom)
            val trimmed = if (nextHeader >= 0) content.substring(nextHeader) else content.substring(keepFrom)
            logFile.writeText(trimmed, Charsets.UTF_8)
        }
    }

    fun readEntries(context: Context): List<DiagnosticLogEntry> {
        return readEntriesFromFile(getLogFile(context))
    }

    fun readEntriesFromFile(logFile: File): List<DiagnosticLogEntry> {
        if (!logFile.exists()) return emptyList()
        val raw = synchronized(lock) {
            runCatching { logFile.readText(Charsets.UTF_8) }.getOrDefault("")
        }
        return parseLogText(raw)
    }

    fun parseLogText(raw: String): List<DiagnosticLogEntry> {
        if (raw.isBlank()) return emptyList()
        val entries = mutableListOf<DiagnosticLogEntry>()
        val structuredHeader = Regex("^=== \\[(.+?)] \\[(WARN|ERROR|CRASH)] \\[(.+?)] (.*?) ===$")
        val legacyCrashHeader = Regex("^--- Crash at (.+?) ---$")

        var curTimestamp = ""
        var curLevel: DiagnosticLogLevel? = null
        var curSource = ""
        var curMessage = ""
        val curDetails = StringBuilder()

        fun flushCurrent() {
            val lvl = curLevel ?: return
            entries.add(
                DiagnosticLogEntry(
                    timestamp = curTimestamp,
                    level = lvl,
                    source = curSource,
                    message = curMessage,
                    details = curDetails.toString().trim()
                )
            )
            curDetails.clear()
        }

        raw.lineSequence().forEach { line ->
            val mStructured = structuredHeader.matchEntire(line)
            val mLegacy = if (mStructured == null) legacyCrashHeader.matchEntire(line) else null
            when {
                mStructured != null -> {
                    flushCurrent()
                    curTimestamp = mStructured.groupValues[1]
                    curLevel = DiagnosticLogLevel.valueOf(mStructured.groupValues[2])
                    curSource = mStructured.groupValues[3]
                    curMessage = mStructured.groupValues[4]
                }
                mLegacy != null -> {
                    flushCurrent()
                    curTimestamp = mLegacy.groupValues[1]
                    curLevel = DiagnosticLogLevel.CRASH
                    curSource = "CrashLogger"
                    curMessage = "Uncaught crash"
                }
                curLevel != null -> {
                    if (line.isNotBlank() || curDetails.isNotEmpty()) {
                        curDetails.append(line).append("\n")
                    }
                }
            }
        }
        flushCurrent()
        return entries.reversed()
    }

    fun buildShareableLogReport(
        context: Context,
        appVersion: String,
        buildFlavor: String
    ): String {
        val logFile = getLogFile(context)
        val raw = if (logFile.exists()) {
            synchronized(lock) {
                runCatching { logFile.readText(Charsets.UTF_8) }.getOrDefault("")
            }
        } else {
            ""
        }
        return formatGithubDiagnosticReport(
            rawLogs = raw,
            appVersion = appVersion,
            buildFlavor = buildFlavor
        )
    }

    fun formatGithubDiagnosticReport(
        rawLogs: String,
        appVersion: String,
        buildFlavor: String,
        deviceInfo: String = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})".trim()
    ): String {
        val maxPayloadChars = 32_000
        val cleanLogs = sanitizePii(rawLogs).trim()
        val boundedLogs = if (cleanLogs.length > maxPayloadChars) {
            val startIdx = cleanLogs.length - maxPayloadChars
            val nextEntry = cleanLogs.indexOf("=== [", startIdx)
            val tail = if (nextEntry >= 0) cleanLogs.substring(nextEntry) else cleanLogs.substring(startIdx)
            "[Truncated older entries to fit clipboard]\n$tail"
        } else {
            cleanLogs
        }

        return buildString {
            appendLine("## AmniQuest Diagnostic Report")
            appendLine("- App Version: $appVersion ($buildFlavor)")
            appendLine("- Device: $deviceInfo")
            appendLine()
            if (boundedLogs.isEmpty()) {
                append("Logs: No warnings, errors, or crashes recorded.")
            } else {
                appendLine("### Sanitized Logs")
                appendLine("```text")
                appendLine(boundedLogs)
                append("```")
            }
        }
    }

    fun buildSubmittableDiagnosticLogs(
        context: Context,
        appVersion: String,
        buildFlavor: String
    ): String {
        val logFile = getLogFile(context)
        val raw = if (logFile.exists()) {
            synchronized(lock) {
                runCatching { logFile.readText(Charsets.UTF_8) }.getOrDefault("")
            }
        } else {
            ""
        }
        val clean = sanitizePii(raw).trim()
        if (clean.isEmpty()) return ""

        val header = "App: AmniQuest $appVersion ($buildFlavor)\nDevice: ${formatOsInfo()}\n\n"
        val budget = (MAX_SUBMIT_LOG_CHARS - header.length).coerceAtLeast(1000)
        val body = if (clean.length > budget) {
            val startIdx = clean.length - budget
            val nextEntry = clean.indexOf("=== [", startIdx)
            val tail = if (nextEntry >= 0) clean.substring(nextEntry) else clean.substring(startIdx)
            "[Truncated older entries]\n$tail"
        } else {
            clean
        }
        return (header + body).take(MAX_SUBMIT_LOG_CHARS)
    }

    fun clearLogs(context: Context) {
        synchronized(lock) {
            runCatching {
                val file = getLogFile(context)
                if (file.exists()) file.writeText("", Charsets.UTF_8)
            }
        }
    }
}

class CrashLogger(private val context: Context) : Thread.UncaughtExceptionHandler {
    private val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        AppDiagnosticLogger.logCrash(context, throwable)
        AppDiagnosticLogger.recordUnreviewedCrash(context, throwable)
        defaultHandler?.uncaughtException(thread, throwable)
    }
}
