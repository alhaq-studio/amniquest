package com.alhaq.amniquest.core.utils

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Outcome of an app-level Supervision PIN verification attempt.
 */
sealed class PinVerifyResult {
    data object Verified : PinVerifyResult()
    data class InvalidPin(val remainingAttempts: Int) : PinVerifyResult()
    data class LockedOut(val remainingSeconds: Long) : PinVerifyResult()
    data object NotConfigured : PinVerifyResult()
}

/**
 * Snapshot of current age-gate, supervision, and privacy preferences.
 */
data class SupervisionState(
    val ageGateCompleted: Boolean,
    val isUnderConsentAge: Boolean,
    val isSupervised: Boolean,
    val allowUsernameInvites: Boolean,
    val communityGuidelinesAccepted: Boolean,
    val hasPinConfigured: Boolean,
    val isLockedOut: Boolean,
    val lockoutRemainingSeconds: Long,
    val globalCommunityNotificationsMuted: Boolean = false,
    val allowOfficialCircles: Boolean = true
) {
    /**
     * Under-consent-age or supervised users stay in 100% local offline mode
     * with zero cloud Community Hub access or network calls.
     */
    val isCloudCommunityBlocked: Boolean
        get() = isUnderConsentAge || isSupervised
}

/**
 * Pure JVM + SharedPreferences store for neutral age-gate status, privacy defaults,
 * and PBKDF2-HMAC-SHA256 (600,000 iterations) app-level Supervision PIN verification.
 */
class SupervisionStore(
    private val prefs: SharedPreferences,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val iterations: Int = DEFAULT_PBKDF2_ITERATIONS
) {
    companion object {
        const val PREFS_NAME = "supervision_prefs"
        const val DEFAULT_CONSENT_AGE_THRESHOLD = 16
        const val DEFAULT_PBKDF2_ITERATIONS = 600_000
        const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
        private const val BASE_LOCKOUT_MS = 30_000L
        private const val MAX_LOCKOUT_SHIFT = 5
        private const val KEY_LENGTH_BITS = 256
        private const val SALT_BYTES = 16
        private const val HASH_VERSION = "v3"

        private const val KEY_AGE_GATE_COMPLETED = "age_gate_completed"
        private const val KEY_IS_UNDER_CONSENT_AGE = "is_under_consent_age"
        private const val KEY_IS_SUPERVISED = "is_supervised"
        private const val KEY_ALLOW_USERNAME_INVITES = "allow_username_invites"
        private const val KEY_COMMUNITY_GUIDELINES_ACCEPTED = "community_guidelines_accepted"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL_MS = "lockout_until_ms"
        private const val KEY_GLOBAL_COMMUNITY_MUTED = "global_community_muted"
        private const val KEY_ALLOW_OFFICIAL_CIRCLES = "allow_official_circles"

        private val secureRandom = SecureRandom()
    }

    fun getState(): SupervisionState {
        val now = clockMs()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        val remainingMs = (lockoutUntil - now).coerceAtLeast(0L)
        val underAge = prefs.getBoolean(KEY_IS_UNDER_CONSENT_AGE, false)
        val supervised = prefs.getBoolean(KEY_IS_SUPERVISED, false)
        val rawUsernameInvites = prefs.getBoolean(KEY_ALLOW_USERNAME_INVITES, false)
        return SupervisionState(
            ageGateCompleted = prefs.getBoolean(KEY_AGE_GATE_COMPLETED, false),
            isUnderConsentAge = underAge,
            isSupervised = supervised,
            allowUsernameInvites = if (underAge || supervised) false else rawUsernameInvites,
            communityGuidelinesAccepted = prefs.getBoolean(KEY_COMMUNITY_GUIDELINES_ACCEPTED, false),
            hasPinConfigured = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank(),
            isLockedOut = remainingMs > 0L,
            lockoutRemainingSeconds = if (remainingMs > 0L) (remainingMs + 999L) / 1000L else 0L,
            globalCommunityNotificationsMuted = prefs.getBoolean(KEY_GLOBAL_COMMUNITY_MUTED, false),
            allowOfficialCircles = prefs.getBoolean(KEY_ALLOW_OFFICIAL_CIRCLES, true)
        )
    }

    fun recordAgeGate(isUnderConsentAge: Boolean) {
        prefs.edit().apply {
            putBoolean(KEY_AGE_GATE_COMPLETED, true)
            putBoolean(KEY_IS_UNDER_CONSENT_AGE, isUnderConsentAge)
            if (isUnderConsentAge) {
                putBoolean(KEY_IS_SUPERVISED, true)
                putBoolean(KEY_ALLOW_USERNAME_INVITES, false)
            }
            apply()
        }
    }

    fun setSupervised(
        supervised: Boolean,
        newPin: String? = null
    ) {
        require(!supervised || newPin != null || !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()) {
            "A 6-digit Supervision PIN is required to enable Supervised Mode."
        }
        if (newPin != null) {
            setPin(newPin)
        }
        prefs.edit().apply {
            putBoolean(KEY_IS_SUPERVISED, supervised)
            if (supervised) {
                putBoolean(KEY_ALLOW_USERNAME_INVITES, false)
            }
            apply()
        }
    }

    fun setAllowUsernameInvites(allowed: Boolean) {
        val state = getState()
        val effective = if (state.isUnderConsentAge || state.isSupervised) false else allowed
        prefs.edit().putBoolean(KEY_ALLOW_USERNAME_INVITES, effective).apply()
    }

    fun setCommunityGuidelinesAccepted(accepted: Boolean) {
        prefs.edit().putBoolean(KEY_COMMUNITY_GUIDELINES_ACCEPTED, accepted).apply()
    }

    fun setGlobalCommunityNotificationsMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_GLOBAL_COMMUNITY_MUTED, muted).apply()
    }

    fun setAllowOfficialCircles(allowed: Boolean) {
        prefs.edit().putBoolean(KEY_ALLOW_OFFICIAL_CIRCLES, allowed).apply()
    }

    fun setPin(pin: String) {
        val normalized = pin.trim()
        require(normalized.length in 4..12 && normalized.all { it.isDigit() }) {
            "Supervision PIN must be 4 to 12 digits."
        }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val encoded = formatPinHash(normalized, salt, iterations)
        prefs.edit()
            .putString(KEY_PIN_HASH, encoded)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_IS_SUPERVISED, false)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .apply()
    }

    fun verifyPin(candidate: String): PinVerifyResult {
        val stored = prefs.getString(KEY_PIN_HASH, null)
        if (stored.isNullOrBlank()) {
            return PinVerifyResult.NotConfigured
        }
        val now = clockMs()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        if (now < lockoutUntil) {
            val remainingSeconds = ((lockoutUntil - now) + 999L) / 1000L
            return PinVerifyResult.LockedOut(remainingSeconds)
        }

        val matches = verifyEncodedHash(candidate.trim(), stored)
        if (matches) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            return PinVerifyResult.Verified
        }

        val failedCount = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        if (failedCount >= MAX_ATTEMPTS_BEFORE_LOCKOUT) {
            val shift = (failedCount - MAX_ATTEMPTS_BEFORE_LOCKOUT).coerceAtMost(MAX_LOCKOUT_SHIFT)
            val lockoutMs = BASE_LOCKOUT_MS shl shift
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, failedCount)
                .putLong(KEY_LOCKOUT_UNTIL_MS, now + lockoutMs)
                .apply()
            return PinVerifyResult.LockedOut((lockoutMs + 999L) / 1000L)
        }

        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, failedCount)
            .apply()
        return PinVerifyResult.InvalidPin(MAX_ATTEMPTS_BEFORE_LOCKOUT - failedCount)
    }

    fun isCloudCommunityBlocked(): Boolean = getState().isCloudCommunityBlocked

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    internal fun formatPinHash(pin: String, salt: ByteArray, iter: Int): String {
        val digest = pbkdf2(pin, salt, iter)
        val b64 = Base64.getUrlEncoder().withoutPadding()
        return "$HASH_VERSION\$$iter\$${b64.encodeToString(salt)}\$${b64.encodeToString(digest)}"
    }

    private fun verifyEncodedHash(pin: String, encoded: String): Boolean {
        val parts = encoded.split('$')
        if (parts.size != 4 || parts[0] != HASH_VERSION) return false
        val iter = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return false
        val b64 = Base64.getUrlDecoder()
        val salt = runCatching { b64.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { b64.decode(parts[3]) }.getOrNull() ?: return false
        val actual = pbkdf2(pin, salt, iter)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun pbkdf2(pin: String, salt: ByteArray, iter: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iter, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Android context wrapper around [SupervisionStore].
 */
object SupervisionManager {
    fun store(context: Context): SupervisionStore {
        val prefs = context.applicationContext.getSharedPreferences(
            SupervisionStore.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        return SupervisionStore(prefs)
    }

    fun getState(context: Context): SupervisionState = store(context).getState()

    fun isCloudCommunityBlocked(context: Context): Boolean = store(context).isCloudCommunityBlocked()
}
