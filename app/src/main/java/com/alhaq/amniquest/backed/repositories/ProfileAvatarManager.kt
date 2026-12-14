package com.alhaq.amniquest.backed.repositories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Base64
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Manages local-first storage, size/dimension clamping, sanitization, and Supabase Storage sync
 * for the user's profile avatar.
 */
object ProfileAvatarManager {
    private const val TAG = "ProfileAvatarManager"
    const val AVATAR_BUCKET = "amniquest-avatars"
    const val MAX_AVATAR_DIMENSION_PX = 512
    const val MAX_AVATAR_BYTES = 512 * 1024 // 512 KB

    private const val PROFILE_DIR_NAME = "profile"
    private const val AVATAR_FILE_NAME = "avatar.jpg"
    private const val LEGACY_PROFILE_FILE_NAME = "profile"

    private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")
    private val BEARER_REGEX = Regex("Bearer\\s+[A-Za-z0-9._-]+", RegexOption.IGNORE_CASE)

    fun getAvatarFile(context: Context): File {
        val dir = File(context.filesDir, PROFILE_DIR_NAME)
        return File(dir, AVATAR_FILE_NAME)
    }

    /**
     * Returns the canonical local avatar file (`filesDir/profile/avatar.jpg`) if present and non-empty.
     * Migrates any legacy `filesDir/profile` file automatically.
     */
    fun getLocalAvatarFile(context: Context): File? {
        val canonical = getAvatarFile(context)
        if (canonical.exists() && canonical.isFile && canonical.length() > 0L) {
            return canonical
        }

        val legacy = File(context.filesDir, LEGACY_PROFILE_FILE_NAME)
        if (legacy.exists() && legacy.isFile && legacy.length() > 0L) {
            runCatching {
                val bytes = legacy.readBytes()
                if (legacy.delete()) {
                    val saved = saveAvatarBytes(context, bytes)
                    if (saved != null) {
                        return saved
                    }
                    // Restore legacy file if directory creation / write failed
                    runCatching { legacy.writeBytes(bytes) }
                }
            }.onFailure {
                AppDiagnosticLogger.logWarning(TAG, "Failed migrating legacy profile avatar: ${it.message}", it, context)
            }
        }
        return null
    }

    /**
     * Decodes, resizes (max 512x512), and compresses the selected image URI to <= 512 KB JPEG,
     * then writes it atomically to `filesDir/profile/avatar.jpg`.
     */
    fun saveAvatarFromUri(context: Context, uri: Uri): Result<File> {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = context.contentResolver.openInputStream(uri)
                ?: return Result.failure(IllegalArgumentException("Could not open selected image."))
            boundsStream.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return Result.failure(IllegalArgumentException("Unsupported or unreadable image file."))
            }

            val sampleSize = calculateInSampleSize(
                boundsOpts.outWidth,
                boundsOpts.outHeight,
                MAX_AVATAR_DIMENSION_PX
            )
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            var decoded: Bitmap? = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
            if (decoded == null) {
                return Result.failure(IllegalArgumentException("Unsupported image format. Please choose a JPG, PNG, or WebP image."))
            }

            var working: Bitmap = decoded
            var scaled: Bitmap? = null
            var fallbackScaled: Bitmap? = null
            try {
                if (working.config == Bitmap.Config.HARDWARE) {
                    val softCopy = working.copy(Bitmap.Config.ARGB_8888, false)
                        ?: return Result.failure(IllegalStateException("Could not process hardware bitmap."))
                    if (softCopy !== working) {
                        working.recycle()
                    }
                    working = softCopy
                    decoded = softCopy
                }

                scaled = scaleDownIfNeeded(working, MAX_AVATAR_DIMENSION_PX)
                val target = scaled ?: working

                var compressed = compressJpegWithinLimit(target, MAX_AVATAR_BYTES)
                if (compressed.size > MAX_AVATAR_BYTES) {
                    fallbackScaled = scaleDownIfNeeded(target, 320)
                    val smaller = fallbackScaled ?: target
                    compressed = compressJpegWithinLimit(smaller, MAX_AVATAR_BYTES, qualities = intArrayOf(75, 60, 45, 35))
                }

                if (compressed.isEmpty() || compressed.size > MAX_AVATAR_BYTES) {
                    return Result.failure(IllegalArgumentException("Profile picture is too large (max 512 KB after compression)."))
                }

                val savedFile = saveAvatarBytes(context, compressed)
                    ?: return Result.failure(IllegalStateException("Failed to write profile picture locally."))
                Result.success(savedFile)
            } finally {
                if (fallbackScaled != null && fallbackScaled !== scaled && fallbackScaled !== working) {
                    fallbackScaled.recycle()
                }
                if (scaled != null && scaled !== working) {
                    scaled.recycle()
                }
                if (!working.isRecycled) {
                    working.recycle()
                }
            }
        } catch (e: Throwable) {
            AppDiagnosticLogger.logError(TAG, "Failed saving avatar from URI", e, context)
            Result.failure(e)
        }
    }

    fun saveAvatarBytes(context: Context, bytes: ByteArray): File? {
        if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) {
            return null
        }
        return try {
            val target = getAvatarFile(context)
            val parent = target.parentFile ?: return null
            if (!parent.exists() && !parent.mkdirs()) {
                return null
            }
            val tmp = File(parent, "$AVATAR_FILE_NAME.tmp")
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            if (target.exists()) {
                target.delete()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            target
        } catch (e: Throwable) {
            AppDiagnosticLogger.logError(TAG, "Failed writing local avatar bytes", e, context)
            null
        }
    }

    fun readAvatarBase64(context: Context): String? {
        val file = getLocalAvatarFile(context) ?: return null
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) null
            else Base64.getEncoder().encodeToString(bytes)
        }.getOrNull()
    }

    fun restoreAvatarFromBase64(context: Context, base64: String): Boolean {
        if (base64.isBlank()) return false
        return runCatching {
            val bytes = Base64.getDecoder().decode(base64.trim())
            if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) return false
            if (!hasSupportedImageHeader(bytes)) return false
            saveAvatarBytes(context, bytes) != null
        }.getOrDefault(false)
    }

    fun deleteLocalAvatar(context: Context) {
        runCatching {
            val canonical = getAvatarFile(context)
            if (canonical.exists()) canonical.delete()
            val legacy = File(context.filesDir, LEGACY_PROFILE_FILE_NAME)
            if (legacy.exists() && legacy.isFile) legacy.delete()
        }
    }

    fun getRemoteObjectPath(userId: String): String = "$userId/profile.jpg"

    fun getRemotePublicUrl(userId: String): String =
        "${Supabase.url}/storage/v1/object/public/$AVATAR_BUCKET/${getRemoteObjectPath(userId)}"

    suspend fun uploadLocalAvatar(context: Context, userId: String): Result<String> {
        val file = getLocalAvatarFile(context)
            ?: return Result.failure(IllegalStateException("No local profile picture to upload."))
        return try {
            val bytes = file.readBytes()
            if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) {
                return Result.failure(IllegalArgumentException("Profile picture is too large (max 512 KB after compression)."))
            }
            val objectPath = getRemoteObjectPath(userId)
            Supabase.supabase.storage
                .from(AVATAR_BUCKET)
                .upload(
                    path = objectPath,
                    data = bytes
                ) {
                    upsert = true
                    contentType = ContentType.Image.JPEG
                }
            Result.success(getRemotePublicUrl(userId))
        } catch (e: Throwable) {
            AppDiagnosticLogger.logError(TAG, "Avatar upload failed: ${sanitizeProfileError(e)}", e, context)
            Result.failure(e)
        }
    }

    suspend fun downloadRemoteAvatar(context: Context, userId: String): Boolean {
        return try {
            val bytes = Supabase.supabase.storage
                .from(AVATAR_BUCKET)
                .downloadPublic(getRemoteObjectPath(userId))
            if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) {
                false
            } else {
                saveAvatarBytes(context, bytes) != null
            }
        } catch (e: Throwable) {
            AppDiagnosticLogger.logWarning(TAG, "Remote avatar download skipped: ${sanitizeProfileError(e)}", e, context)
            false
        }
    }

    suspend fun deleteRemoteAvatar(context: Context, userId: String): Boolean {
        return try {
            Supabase.supabase.storage
                .from(AVATAR_BUCKET)
                .delete(getRemoteObjectPath(userId))
            true
        } catch (e: Throwable) {
            AppDiagnosticLogger.logWarning(TAG, "Remote avatar delete skipped: ${sanitizeProfileError(e)}", e, context)
            false
        }
    }

    /**
     * Strips Supabase URL/Headers/JWT secrets and maps technical errors to user-safe messages.
     */
    fun sanitizeProfileError(error: Throwable?): String {
        val raw = error?.message.orEmpty()
        val stripped = raw
            .substringBefore("\nURL:")
            .substringBefore("URL:")
            .substringBefore("\nHeaders:")
            .substringBefore("Headers:")
            .replace(JWT_REGEX, "[redacted]")
            .replace(BEARER_REGEX, "Bearer [redacted]")
            .trim()

        val lower = stripped.lowercase()
        return when {
            lower.contains("mime type") || lower.contains("content-type") ->
                "Unsupported image format. Please choose a JPG, PNG, or WebP image."
            lower.contains("too large") || lower.contains("413") || lower.contains("payload") || lower.contains("512 kb") ->
                "Profile picture is too large (max 512 KB after compression)."
            lower.contains("23505") || lower.contains("already taken") || lower.contains("duplicate") ->
                "This username is already taken."
            lower.contains("unable to resolve host") || lower.contains("timeout") ||
                lower.contains("connect") || lower.contains("network") || lower.contains("unknownhost") ->
                "Could not reach server. Changes are saved locally and will sync when online."
            stripped.isNotBlank() -> {
                val firstLine = stripped.lineSequence().firstOrNull()?.trim().orEmpty()
                if (firstLine.length > 160) firstLine.take(157) + "..." else firstLine.ifBlank {
                    "Could not sync profile right now. Changes are saved locally."
                }
            }
            else -> "Could not sync profile right now. Changes are saved locally."
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while ((width / inSampleSize) > maxDim * 2 || (height / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap? {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return null
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = max(1, (bitmap.width * ratio).roundToInt())
        val targetH = max(1, (bitmap.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun compressJpegWithinLimit(
        bitmap: Bitmap,
        maxBytes: Int,
        qualities: IntArray = intArrayOf(85, 75, 65, 55, 45)
    ): ByteArray {
        var result = ByteArray(0)
        for (quality in qualities) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            result = baos.toByteArray()
            if (result.size <= maxBytes) {
                return result
            }
        }
        return result
    }

    internal fun hasSupportedImageHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isWebp = bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        return isJpeg || isPng || isWebp
    }
}
