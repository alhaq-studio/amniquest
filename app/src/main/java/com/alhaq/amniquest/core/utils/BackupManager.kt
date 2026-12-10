package com.alhaq.amniquest.core.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.edit
import com.alhaq.amniquest.app.screens.launcher.HomeCustomizationBounds
import com.alhaq.amniquest.backed.repositories.AppWidgetConfig
import com.alhaq.amniquest.backed.repositories.AppWidgetConfigDao
import com.alhaq.amniquest.backed.repositories.ProfileAvatarManager
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.CustomizationInfo
import com.alhaq.amniquest.data.DefaultUnlockedAssets
import com.alhaq.amniquest.data.LocalDateSerializer
import com.alhaq.amniquest.data.SkipReason
import com.alhaq.amniquest.data.StatsInfo
import com.alhaq.amniquest.data.UserInfo
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

@Serializable
data class AppWidgetConfigBackup(
    val id: String,
    val widgetId: Int,
    val height: Int,
    val width: Int? = null,
    val borderless: Boolean = false,
    val background: Boolean = true,
    val themeColors: Boolean = true,
    val order: Int
)

@Serializable
data class BackupStatEntry(
    val id: String,
    val quest_id: String,
    val user_id: String,
    @Serializable(with = LocalDateSerializer::class)
    val date: LocalDate,
    val isSkipped: Boolean = false,
    val skipReason: String? = null
)

@Serializable
data class BackupData(
    val version: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val userInfo: UserInfo? = null,
    val quests: List<CommonQuestInfo> = emptyList(),
    val stats: List<StatsInfo> = emptyList(),
    val statEntries: List<BackupStatEntry> = emptyList(),
    val widgets: List<AppWidgetConfigBackup> = emptyList(),
    val shortcuts: List<String> = emptyList(),
    val distractingApps: Set<String> = emptySet(),
    val ignoredUsagePackages: Set<String> = emptySet(),
    val reflectionEntries: Map<String, String> = emptyMap(),
    val profileAvatarBase64: String? = null
)

data class ParsedBackupResult(
    val data: BackupData,
    val warnings: List<String> = emptyList(),
    val validSections: Set<String> = emptySet()
)

sealed class RestoreResult {
    data object Success : RestoreResult()
    data class PartialSuccess(val warnings: List<String>, val summary: String) : RestoreResult()
    data class Failure(val reason: String) : RestoreResult()
}

object BackupManager {
    private const val TAG = "BackupManager"
    private const val CURRENT_BACKUP_VERSION = 2
    private val EXPECTED_BACKUP_KEYS = setOf(
        "version", "exportedAtMillis", "userInfo", "quests", "stats", "statEntries",
        "widgets", "shortcuts", "distractingApps", "ignoredUsagePackages", "reflectionEntries",
        "profileAvatarBase64"
    )
    private val VALID_SKIP_REASONS = SkipReason.entries.map { it.label }.toSet()

    internal val jsonSerializer = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        explicitNulls = false
    }

    internal fun normalizeBackupInput(raw: String): String =
        raw.trimStart { it == '\uFEFF' || it.isWhitespace() }.trimEnd()

    internal fun isEncryptedBackupPayload(normalized: String): Boolean =
        !normalized.startsWith("{")

    internal fun sanitizeCustomizationInfo(info: CustomizationInfo): CustomizationInfo {
        val mergedThemes = HashSet(info.purchasedThemes).apply { addAll(DefaultUnlockedAssets.themes) }
        val mergedWidgets = HashSet(info.purchasedWidgets).apply { addAll(DefaultUnlockedAssets.widgets) }
        val mergedBackgrounds = HashSet(info.purchasedBackgrounds).apply { addAll(DefaultUnlockedAssets.backgrounds) }
        return info.copy(
            purchasedThemes = mergedThemes,
            purchasedWidgets = mergedWidgets,
            purchasedBackgrounds = mergedBackgrounds,
            themeData = HashMap(info.themeData),
            bgScale = info.bgScale.coerceIn(0.5f, 2.5f),
            bgOffsetX = info.bgOffsetX.coerceIn(-300f, 300f),
            bgOffsetY = info.bgOffsetY.coerceIn(-300f, 300f),
            bgDim = info.bgDim.coerceIn(0.0f, 0.8f),
            clockSizeSp = info.clockSizeSp.coerceIn(
                HomeCustomizationBounds.MIN_CLOCK_SIZE_SP,
                HomeCustomizationBounds.MAX_CLOCK_SIZE_SP
            ),
            clockOffsetX = info.clockOffsetX.coerceIn(
                HomeCustomizationBounds.SLIDER_OFFSET_MIN,
                HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ),
            clockOffsetY = info.clockOffsetY.coerceIn(
                HomeCustomizationBounds.SLIDER_OFFSET_MIN,
                HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ),
            widgetScale = info.widgetScale.coerceIn(
                HomeCustomizationBounds.MIN_WIDGET_SCALE,
                HomeCustomizationBounds.MAX_WIDGET_SCALE
            ),
            widgetOffsetX = info.widgetOffsetX.coerceIn(
                HomeCustomizationBounds.SLIDER_OFFSET_MIN,
                HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ),
            widgetOffsetY = info.widgetOffsetY.coerceIn(
                HomeCustomizationBounds.SLIDER_OFFSET_MIN,
                HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ),
            widgetAlpha = info.widgetAlpha.coerceIn(
                HomeCustomizationBounds.MIN_WIDGET_ALPHA,
                HomeCustomizationBounds.MAX_WIDGET_ALPHA
            ),
            todayQuestsSizeSp = info.todayQuestsSizeSp.coerceIn(
                HomeCustomizationBounds.MIN_TODAY_QUESTS_SIZE_SP,
                HomeCustomizationBounds.MAX_TODAY_QUESTS_SIZE_SP
            ),
            todayQuestsOffsetX = info.todayQuestsOffsetX.coerceIn(
                HomeCustomizationBounds.SLIDER_OFFSET_MIN,
                HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ),
            todayQuestsOffsetY = info.todayQuestsOffsetY.coerceIn(
                HomeCustomizationBounds.SLIDER_OFFSET_MIN,
                HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ),
            questItemSizeSp = info.questItemSizeSp.coerceIn(
                HomeCustomizationBounds.MIN_QUEST_ITEM_SIZE_SP,
                HomeCustomizationBounds.MAX_QUEST_ITEM_SIZE_SP
            ),
            shortcutSizeSp = info.shortcutSizeSp.coerceIn(
                HomeCustomizationBounds.MIN_SHORTCUT_SIZE_SP,
                HomeCustomizationBounds.MAX_SHORTCUT_SIZE_SP
            ),
            todayQuestsTitle = info.todayQuestsTitle.take(36)
        )
    }

    internal fun parseAndValidateBackupData(backupJson: String): Result<BackupData> {
        return parseBackupDataResilient(backupJson).map { it.data }
    }

    internal fun parseBackupDataResilient(backupJson: String): Result<ParsedBackupResult> {
        val normalized = normalizeBackupInput(backupJson)
        if (normalized.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup file is empty"))
        }
        return try {
            val element = jsonSerializer.parseToJsonElement(normalized)
            val jsonObject = element as? JsonObject
                ?: return Result.failure(IllegalArgumentException("Unsupported or invalid backup format"))
            if (jsonObject.keys.none { it in EXPECTED_BACKUP_KEYS }) {
                return Result.failure(IllegalArgumentException("Unsupported or invalid backup format"))
            }

            val version = if (jsonObject.containsKey("version")) {
                val prim = jsonObject["version"] as? JsonPrimitive
                if (prim == null || prim.isString || prim.intOrNull == null) {
                    return Result.failure(IllegalArgumentException("Invalid backup JSON format"))
                }
                prim.intOrNull!!
            } else {
                1
            }
            if (version !in 1..CURRENT_BACKUP_VERSION) {
                return Result.failure(IllegalArgumentException("Unsupported backup version: $version"))
            }
            val exportedAtMillis = (jsonObject["exportedAtMillis"] as? JsonPrimitive)?.longOrNull
                ?: System.currentTimeMillis()

            val warnings = mutableListOf<String>()
            val validSections = mutableSetOf<String>()

            // 1. userInfo
            var parsedUserInfo: UserInfo? = null
            if (jsonObject.containsKey("userInfo") && jsonObject["userInfo"] !is kotlinx.serialization.json.JsonNull) {
                runCatching {
                    val decodedUser = jsonSerializer.decodeFromJsonElement<UserInfo>(jsonObject["userInfo"]!!)
                    decodedUser.copy(
                        customization_info = sanitizeCustomizationInfo(decodedUser.customization_info)
                    )
                }.onSuccess {
                    parsedUserInfo = it
                    validSections.add("userInfo")
                }.onFailure { err ->
                    warnings.add("Skipped corrupt userInfo section: ${err.message ?: "invalid format"}")
                }
            }

            // 2. quests
            val parsedQuests = mutableListOf<CommonQuestInfo>()
            if (jsonObject.containsKey("quests")) {
                val arr = jsonObject["quests"] as? JsonArray
                if (arr != null) {
                    val seenIds = HashSet<String>()
                    arr.forEachIndexed { idx, item ->
                        val hasId = item is JsonObject &&
                            (item["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.isNotBlank() == true
                        if (!hasId) {
                            warnings.add("Skipped corrupt or missing-ID quest at index $idx")
                        } else {
                            runCatching {
                                jsonSerializer.decodeFromJsonElement<CommonQuestInfo>(item)
                            }.onSuccess { quest ->
                                if (seenIds.add(quest.id)) {
                                    parsedQuests.add(quest)
                                } else {
                                    warnings.add("Skipped duplicate quest at index $idx")
                                }
                            }.onFailure {
                                warnings.add("Skipped corrupt quest entry at index $idx")
                            }
                        }
                    }
                    validSections.add("quests")
                } else {
                    warnings.add("Skipped corrupt quests section (expected array)")
                }
            }

            // 3. statEntries (v2) and stats (v1 fallback)
            val parsedStatEntries = mutableListOf<BackupStatEntry>()
            val seenStatIds = HashSet<String>()
            if (jsonObject.containsKey("statEntries")) {
                val arr = jsonObject["statEntries"] as? JsonArray
                if (arr != null) {
                    arr.forEachIndexed { idx, item ->
                        runCatching {
                            jsonSerializer.decodeFromJsonElement<BackupStatEntry>(item)
                        }.onSuccess { entry ->
                            if (entry.id.isNotBlank() && entry.quest_id.isNotBlank() && seenStatIds.add(entry.id)) {
                                val normalizedReason = entry.skipReason?.trim()?.takeIf {
                                    it.isNotEmpty() && (it in VALID_SKIP_REASONS || entry.isSkipped)
                                }
                                parsedStatEntries.add(
                                    entry.copy(skipReason = if (entry.isSkipped) normalizedReason else null)
                                )
                            } else {
                                warnings.add("Skipped invalid or duplicate statEntry at index $idx")
                            }
                        }.onFailure {
                            warnings.add("Skipped corrupt statEntry at index $idx")
                        }
                    }
                    validSections.add("stats")
                } else {
                    warnings.add("Skipped corrupt statEntries section (expected array)")
                }
            }

            val parsedLegacyStats = mutableListOf<StatsInfo>()
            if (jsonObject.containsKey("stats")) {
                val arr = jsonObject["stats"] as? JsonArray
                if (arr != null) {
                    arr.forEachIndexed { idx, item ->
                        runCatching {
                            jsonSerializer.decodeFromJsonElement<StatsInfo>(item)
                        }.onSuccess { stat ->
                            if (stat.id.isNotBlank() && stat.quest_id.isNotBlank()) {
                                parsedLegacyStats.add(stat)
                                if (seenStatIds.add(stat.id)) {
                                    parsedStatEntries.add(
                                        BackupStatEntry(
                                            id = stat.id,
                                            quest_id = stat.quest_id,
                                            user_id = stat.user_id,
                                            date = stat.date,
                                            isSkipped = stat.isSkipped,
                                            skipReason = stat.skipReason
                                        )
                                    )
                                }
                            } else {
                                warnings.add("Skipped invalid stat at index $idx")
                            }
                        }.onFailure {
                            warnings.add("Skipped corrupt stat at index $idx")
                        }
                    }
                    validSections.add("stats")
                } else {
                    warnings.add("Skipped corrupt stats section (expected array)")
                }
            }

            // 4. widgets
            val parsedWidgets = mutableListOf<AppWidgetConfigBackup>()
            if (jsonObject.containsKey("widgets")) {
                val arr = jsonObject["widgets"] as? JsonArray
                if (arr != null) {
                    val seenWidgetIds = HashSet<String>()
                    arr.forEachIndexed { idx, item ->
                        runCatching {
                            jsonSerializer.decodeFromJsonElement<AppWidgetConfigBackup>(item)
                        }.onSuccess { w ->
                            if (w.id.isNotBlank() && seenWidgetIds.add(w.id)) {
                                parsedWidgets.add(w)
                            } else {
                                warnings.add("Skipped duplicate or blank-ID widget at index $idx")
                            }
                        }.onFailure {
                            warnings.add("Skipped corrupt widget entry at index $idx")
                        }
                    }
                    validSections.add("widgets")
                } else {
                    warnings.add("Skipped corrupt widgets section (expected array)")
                }
            }

            // 5. shortcuts
            val parsedShortcuts = decodeStringCollection(jsonObject, "shortcuts", warnings, validSections)

            // 6. distractingApps
            val parsedDistracting = decodeStringCollection(jsonObject, "distractingApps", warnings, validSections).toSet()

            // 7. ignoredUsagePackages
            val parsedIgnored = decodeStringCollection(jsonObject, "ignoredUsagePackages", warnings, validSections).toSet()

            // 8. reflectionEntries
            val parsedReflections = mutableMapOf<String, String>()
            if (jsonObject.containsKey("reflectionEntries")) {
                val obj = jsonObject["reflectionEntries"] as? JsonObject
                if (obj != null) {
                    obj.forEach { (k, v) ->
                        val str = (v as? JsonPrimitive)?.takeIf { it.isString }?.content
                        if (k.isNotBlank() && str != null) {
                            parsedReflections[k] = str
                        } else {
                            warnings.add("Skipped invalid reflection entry for key '$k'")
                        }
                    }
                    validSections.add("reflectionEntries")
                } else {
                    warnings.add("Skipped corrupt reflectionEntries section")
                }
            }

            // 11. profileAvatarBase64 (optional)
            var parsedAvatarBase64: String? = null
            if (jsonObject.containsKey("profileAvatarBase64") && jsonObject["profileAvatarBase64"] !is kotlinx.serialization.json.JsonNull) {
                val prim = jsonObject["profileAvatarBase64"] as? JsonPrimitive
                if (prim != null && prim.isString) {
                    parsedAvatarBase64 = prim.content
                    validSections.add("profileAvatarBase64")
                } else {
                    warnings.add("Skipped corrupt profileAvatarBase64 section")
                }
            }

            if (validSections.isEmpty() && warnings.isEmpty().not()) {
                return Result.failure(IllegalArgumentException("Invalid backup JSON format"))
            }

            val statsForV1Compat = parsedStatEntries.map {
                StatsInfo(
                    id = it.id,
                    quest_id = it.quest_id,
                    user_id = it.user_id,
                    date = it.date,
                    isSkipped = it.isSkipped,
                    skipReason = it.skipReason
                )
            }

            Result.success(
                ParsedBackupResult(
                    data = BackupData(
                        version = version,
                        exportedAtMillis = exportedAtMillis,
                        userInfo = parsedUserInfo,
                        quests = parsedQuests,
                        stats = statsForV1Compat,
                        statEntries = parsedStatEntries,
                        widgets = parsedWidgets,
                        shortcuts = parsedShortcuts,
                        distractingApps = parsedDistracting,
                        ignoredUsagePackages = parsedIgnored,
                        reflectionEntries = parsedReflections,
                        profileAvatarBase64 = parsedAvatarBase64
                    ),
                    warnings = warnings,
                    validSections = validSections
                )
            )
        } catch (e: SerializationException) {
            Result.failure(IllegalArgumentException("Invalid backup JSON format", e))
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
    }

    private fun decodeStringCollection(
        root: JsonObject,
        key: String,
        warnings: MutableList<String>,
        validSections: MutableSet<String>
    ): List<String> {
        if (!root.containsKey(key)) return emptyList()
        val arr = root[key] as? JsonArray
        if (arr == null) {
            warnings.add("Skipped corrupt $key section (expected array)")
            return emptyList()
        }
        val out = mutableListOf<String>()
        arr.forEachIndexed { idx, el: JsonElement ->
            val primitive = el as? JsonPrimitive
            if (primitive != null && primitive.isString && primitive.content.isNotBlank()) {
                out.add(primitive.content)
            } else {
                warnings.add("Skipped invalid $key item at index $idx")
            }
        }
        validSections.add(key)
        return out
    }

    internal fun encrypt(plainText: String, password: CharArray): String {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val iv = ByteArray(16).apply { SecureRandom().nextBytes(this) }

        val spec = PBEKeySpec(password, salt, 10000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val secretKey = factory.generateSecret(spec)
        val secretKeySpec = SecretKeySpec(secretKey.encoded, "AES")

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec, IvParameterSpec(iv))
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(salt.size + iv.size + cipherText.size)
        System.arraycopy(salt, 0, combined, 0, salt.size)
        System.arraycopy(iv, 0, combined, salt.size, iv.size)
        System.arraycopy(cipherText, 0, combined, salt.size + iv.size, cipherText.size)

        return Base64.getEncoder().encodeToString(combined)
    }

    internal fun decrypt(combinedBase64: String, password: CharArray): String {
        val compact = combinedBase64.replace(Regex("\\s+"), "")
        val combined = Base64.getDecoder().decode(compact)
        require(combined.size >= 48 && (combined.size - 32) % 16 == 0) {
            "Invalid encrypted backup payload"
        }
        val salt = ByteArray(16)
        val iv = ByteArray(16)
        val cipherText = ByteArray(combined.size - salt.size - iv.size)

        System.arraycopy(combined, 0, salt, 0, salt.size)
        System.arraycopy(combined, salt.size, iv, 0, iv.size)
        System.arraycopy(combined, salt.size + iv.size, cipherText, 0, cipherText.size)

        val spec = PBEKeySpec(password, salt, 10000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val secretKey = factory.generateSecret(spec)
        val secretKeySpec = SecretKeySpec(secretKey.encoded, "AES")

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, secretKeySpec, IvParameterSpec(iv))
        val decryptedBytes = cipher.doFinal(cipherText)

        return String(decryptedBytes, Charsets.UTF_8)
    }

    suspend fun createBackup(
        context: Context,
        userRepository: com.alhaq.amniquest.backed.repositories.UserRepository,
        questRepository: QuestRepository,
        statsRepository: StatsRepository,
        widgetConfigDao: AppWidgetConfigDao,
        password: String? = null
    ): String {
        val userInfo = runCatching {
            val u = userRepository.userInfo
            u.copy(customization_info = sanitizeCustomizationInfo(u.customization_info))
        }.onFailure {
            AppDiagnosticLogger.logWarning(TAG, "Export skipped corrupt userInfo: ${it.message}", it, context)
        }.getOrNull()

        val quests = runCatching { questRepository.getAllQuests().first() }
            .onFailure { AppDiagnosticLogger.logWarning(TAG, "Export skipped quests: ${it.message}", it, context) }
            .getOrDefault(emptyList())

        val rawStats = runCatching { statsRepository.getAllStatsForUser().first() }
            .onFailure { AppDiagnosticLogger.logWarning(TAG, "Export skipped stats: ${it.message}", it, context) }
            .getOrDefault(emptyList())

        val statEntries = rawStats.map {
            BackupStatEntry(
                id = it.id,
                quest_id = it.quest_id,
                user_id = it.user_id,
                date = it.date,
                isSkipped = it.isSkipped,
                skipReason = it.skipReason
            )
        }

        val widgets = runCatching {
            widgetConfigDao.getAllConfigs().map {
                AppWidgetConfigBackup(
                    id = it.id,
                    widgetId = it.widgetId,
                    height = it.height,
                    width = it.width,
                    borderless = it.borderless,
                    background = it.background,
                    themeColors = it.themeColors,
                    order = it.order
                )
            }
        }.onFailure {
            AppDiagnosticLogger.logWarning(TAG, "Export skipped widgets: ${it.message}", it, context)
        }.getOrDefault(emptyList())

        val shortcuts = runCatching {
            context.getSharedPreferences("shortcuts", Context.MODE_PRIVATE)
                .getStringSet("shortcuts", emptySet())?.toList() ?: emptyList()
        }.onFailure {
            AppDiagnosticLogger.logWarning(TAG, "Export skipped shortcuts: ${it.message}", it, context)
        }.getOrDefault(emptyList())

        val distractingApps = runCatching {
            context.getSharedPreferences("distractions", Context.MODE_PRIVATE)
                .getStringSet("distracting_apps", emptySet())?.toSet() ?: emptySet()
        }.onFailure {
            AppDiagnosticLogger.logWarning(TAG, "Export skipped distractingApps: ${it.message}", it, context)
        }.getOrDefault(emptySet())

        val ignoredPackages = runCatching {
            context.getSharedPreferences("digipaws_prefs", Context.MODE_PRIVATE)
                .getStringSet("ignored_packages", emptySet())?.toSet() ?: emptySet()
        }.onFailure {
            AppDiagnosticLogger.logWarning(TAG, "Export skipped ignoredUsagePackages: ${it.message}", it, context)
        }.getOrDefault(emptySet())

        val reflections = runCatching {
            val prefs = context.getSharedPreferences("local_reflections", Context.MODE_PRIVATE)
            prefs.all.mapNotNull { (k, v) ->
                (v as? String)?.let { k to it }
            }.toMap()
        }.onFailure {
            AppDiagnosticLogger.logWarning(TAG, "Export skipped reflectionEntries: ${it.message}", it, context)
        }.getOrDefault(emptyMap())

        val profileAvatarBase64 = runCatching {
            ProfileAvatarManager.readAvatarBase64(context)
        }.onFailure {
            AppDiagnosticLogger.logWarning(TAG, "Export skipped profileAvatarBase64: ${it.message}", it, context)
        }.getOrNull()

        val backupData = BackupData(
            version = CURRENT_BACKUP_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            userInfo = userInfo,
            quests = quests,
            stats = rawStats,
            statEntries = statEntries,
            widgets = widgets,
            shortcuts = shortcuts,
            distractingApps = distractingApps,
            ignoredUsagePackages = ignoredPackages,
            reflectionEntries = reflections,
            profileAvatarBase64 = profileAvatarBase64
        )

        val plainJson = jsonSerializer.encodeToString(backupData)
        return if (!password.isNullOrEmpty()) {
            encrypt(plainJson, password.toCharArray())
        } else {
            plainJson
        }
    }

    fun shareBackupFile(context: Context, payload: String, isEncrypted: Boolean): Boolean {
        return try {
            val ext = if (isEncrypted) "enc" else "json"
            val file = File(context.cacheDir, "amniquest_backup_${System.currentTimeMillis()}.$ext")
            file.writeText(payload, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (isEncrypted) "application/octet-stream" else "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "AmniQuest Backup")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Backup").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            AppDiagnosticLogger.logError(TAG, "Failed to share backup file", e, context)
            false
        }
    }

    fun writeBackupToUri(context: Context, uri: Uri, payload: String): Result<Int> {
        val bytes = payload.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) {
            return Result.failure(IllegalStateException("Generated backup payload is empty"))
        }
        return try {
            val pfd = try {
                context.contentResolver.openFileDescriptor(uri, "wt")
            } catch (_: Exception) {
                null
            } ?: try {
                context.contentResolver.openFileDescriptor(uri, "w")
            } catch (_: Exception) {
                null
            }

            if (pfd != null) {
                pfd.use { descriptor ->
                    FileOutputStream(descriptor.fileDescriptor).use { out ->
                        out.write(bytes)
                        out.flush()
                        runCatching { descriptor.fileDescriptor.sync() }
                    }
                }
            } else {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Unable to open output stream for selected file")
                out.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
            }
            Result.success(bytes.size)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write backup to URI: ${e.message}", e)
            AppDiagnosticLogger.logError(TAG, "Failed to write backup to URI", e, context)
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
            Result.failure(e)
        }
    }

    suspend fun restoreBackup(
        context: Context,
        backupJsonOrCiphertext: String,
        userRepository: com.alhaq.amniquest.backed.repositories.UserRepository,
        questRepository: QuestRepository,
        statsRepository: StatsRepository,
        widgetConfigDao: AppWidgetConfigDao,
        password: String? = null
    ): Boolean {
        val res = restoreBackupDetailed(
            context = context,
            backupJsonOrCiphertext = backupJsonOrCiphertext,
            userRepository = userRepository,
            questRepository = questRepository,
            statsRepository = statsRepository,
            widgetConfigDao = widgetConfigDao,
            password = password
        )
        return res is RestoreResult.Success || res is RestoreResult.PartialSuccess
    }

    suspend fun restoreBackupDetailed(
        context: Context,
        backupJsonOrCiphertext: String,
        userRepository: com.alhaq.amniquest.backed.repositories.UserRepository,
        questRepository: QuestRepository,
        statsRepository: StatsRepository,
        widgetConfigDao: AppWidgetConfigDao,
        password: String? = null
    ): RestoreResult {
        val normalized = normalizeBackupInput(backupJsonOrCiphertext)
        if (normalized.isEmpty()) {
            return RestoreResult.Failure("Backup file is empty")
        }

        val backupJson = if (isEncryptedBackupPayload(normalized)) {
            if (password.isNullOrEmpty()) {
                AppDiagnosticLogger.logWarning(TAG, "Encrypted backup missing password", context = context)
                return RestoreResult.Failure("Backup is encrypted; password is required")
            }
            try {
                normalizeBackupInput(decrypt(normalized, password.toCharArray()))
            } catch (e: BadPaddingException) {
                AppDiagnosticLogger.logError(TAG, "Wrong password or corrupted encrypted backup", e, context)
                return RestoreResult.Failure("Wrong password or corrupted encrypted backup")
            } catch (e: IllegalBlockSizeException) {
                AppDiagnosticLogger.logError(TAG, "Invalid encrypted backup block size", e, context)
                return RestoreResult.Failure("Invalid encrypted backup format")
            } catch (e: IllegalArgumentException) {
                AppDiagnosticLogger.logError(TAG, "Invalid encrypted backup payload", e, context)
                return RestoreResult.Failure("Invalid encrypted backup format")
            } catch (e: Exception) {
                AppDiagnosticLogger.logError(TAG, "Failed to decrypt backup", e, context)
                return RestoreResult.Failure("Failed to decrypt backup: ${e.message ?: "unknown error"}")
            }
        } else {
            normalized
        }

        val parsed = parseBackupDataResilient(backupJson).getOrElse { error ->
            AppDiagnosticLogger.logError(TAG, "Backup validation/parsing failed: ${error.message}", error, context)
            return RestoreResult.Failure(error.message ?: "Unsupported or invalid backup format")
        }

        val backupData = parsed.data
        val warnings = parsed.warnings.toMutableList()
        val validSections = parsed.validSections

        warnings.forEach { w ->
            AppDiagnosticLogger.logWarning(TAG, w, context = context)
        }

        return try {
            val wasAnonymous = userRepository.userInfo.isAnonymous
            val activeUserId = if (wasAnonymous) "" else userRepository.getUserId()

            // 1. Restore User Info only if valid in backup
            if ("userInfo" in validSections && backupData.userInfo != null) {
                runCatching {
                    val restoredUser = backupData.userInfo
                    val boundUser = restoredUser.copy(
                        id = if (activeUserId.isNotBlank()) activeUserId else restoredUser.id,
                        isAnonymous = wasAnonymous,
                        needsSync = !wasAnonymous
                    )
                    userRepository.setUserInfoFromRemote(boundUser)
                    if (!wasAnonymous) {
                        userRepository.userInfo.needsSync = true
                        userRepository.saveUserInfo(isSetLastUpdated = true)
                    }
                }.onFailure { e ->
                    warnings.add("Failed to apply userInfo: ${e.message}")
                    AppDiagnosticLogger.logError(TAG, "Failed to apply userInfo during restore", e, context)
                }
            }

            // 2. Restore Quests only if valid
            if ("quests" in validSections) {
                questRepository.clearAll()
                val boundQuests = if (activeUserId.isNotBlank()) {
                    backupData.quests.map { it.copy(user_id = activeUserId, synced = false) }
                } else {
                    backupData.quests
                }
                questRepository.upsertAll(boundQuests)
            }

            // 3. Restore Stats (preserving isSkipped and skipReason)
            if ("stats" in validSections) {
                statsRepository.deleteAll()
                backupData.statEntries.forEach { entry ->
                    val boundStat = StatsInfo(
                        id = entry.id,
                        quest_id = entry.quest_id,
                        user_id = if (activeUserId.isNotBlank()) activeUserId else entry.user_id,
                        date = entry.date,
                        isSkipped = entry.isSkipped,
                        skipReason = entry.skipReason,
                        isSynced = false
                    )
                    statsRepository.upsertStats(boundStat)
                }
            }

            // 4. Restore Widgets
            if ("widgets" in validSections) {
                widgetConfigDao.deleteAllConfigs()
                backupData.widgets.forEach { widget ->
                    widgetConfigDao.insertConfig(
                        AppWidgetConfig(
                            id = widget.id,
                            widgetId = widget.widgetId,
                            height = widget.height,
                            width = widget.width,
                            borderless = widget.borderless,
                            background = widget.background,
                            themeColors = widget.themeColors,
                            order = widget.order
                        )
                    )
                }
            }

            // 5. Restore SharedPreferences sections
            if ("shortcuts" in validSections) {
                runCatching {
                    context.getSharedPreferences("shortcuts", Context.MODE_PRIVATE).edit {
                        putStringSet("shortcuts", backupData.shortcuts.toSet())
                    }
                }.onFailure { warnings.add("Failed to restore shortcuts") }
            }
            if ("distractingApps" in validSections) {
                runCatching {
                    context.getSharedPreferences("distractions", Context.MODE_PRIVATE).edit {
                        putStringSet("distracting_apps", backupData.distractingApps)
                    }
                }.onFailure { warnings.add("Failed to restore distractingApps") }
            }
            if ("ignoredUsagePackages" in validSections) {
                runCatching {
                    context.getSharedPreferences("digipaws_prefs", Context.MODE_PRIVATE).edit {
                        putStringSet("ignored_packages", backupData.ignoredUsagePackages)
                    }
                }.onFailure { warnings.add("Failed to restore ignoredUsagePackages") }
            }
            if ("reflectionEntries" in validSections) {
                runCatching {
                    context.getSharedPreferences("local_reflections", Context.MODE_PRIVATE).edit {
                        backupData.reflectionEntries.forEach { (k, v) -> putString(k, v) }
                    }
                }.onFailure { warnings.add("Failed to restore reflectionEntries") }
            }
            if ("profileAvatarBase64" in validSections && !backupData.profileAvatarBase64.isNullOrBlank()) {
                val restored = ProfileAvatarManager.restoreAvatarFromBase64(context, backupData.profileAvatarBase64)
                if (restored) {
                    if (!wasAnonymous) {
                        userRepository.setAvatarPendingSync(true)
                    }
                } else {
                    warnings.add("Skipped corrupt profileAvatarBase64 data")
                }
            }

            if (warnings.isEmpty()) {
                RestoreResult.Success
            } else {
                RestoreResult.PartialSuccess(
                    warnings = warnings,
                    summary = "Restored valid data with ${warnings.size} skipped/corrected item(s)."
                )
            }
        } catch (e: Exception) {
            AppDiagnosticLogger.logError(TAG, "Database error while restoring backup", e, context)
            RestoreResult.Failure("Database error while restoring backup: ${e.message ?: "unknown error"}")
        }
    }
}
