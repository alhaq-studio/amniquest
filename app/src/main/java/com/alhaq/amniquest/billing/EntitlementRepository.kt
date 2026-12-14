package com.alhaq.amniquest.billing

import android.content.Context
import androidx.core.content.edit
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.licensing.LicensePayload
import com.alhaq.amniquest.core.licensing.LicenseValidator
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Authoritative client-side store for AmniQuest Cloud & Community entitlement state.
 * Stores cached entitlement metadata in a dedicated SharedPreferences store separate from
 * client-writable customization_info, and strictly scopes offline ECDSA validation to
 * [LicenseValidator.APP_AMNIQUEST_CLOUD].
 */
@Singleton
class EntitlementRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userRepository: UserRepository,
    private val remoteGateway: EntitlementRemoteGateway
) {
    companion object {
        const val PREFS_NAME = "amni_entitlement_cache"
        private const val KEY_HAS_CLOUD_ACCESS = "has_cloud_access"
        private const val KEY_SOURCE = "source"
        private const val KEY_STATUS = "status"
        private const val KEY_INTERVAL = "interval"
        private const val KEY_CURRENT_PERIOD_END = "current_period_end"
        private const val KEY_CANCEL_AT_PERIOD_END = "cancel_at_period_end"
        private const val KEY_LAST_SYNCED_AT_MS = "last_synced_at_ms"
        private const val KEY_CACHED_USER_ID = "cached_user_id"
        private const val KEY_OFFLINE_LICENSE_KEY = "offline_license_key"
        private const val KEY_PLAY_SUB_ACTIVE = "play_sub_active"
        private const val KEY_PLAY_SUB_PRODUCT_ID = "play_sub_product_id"

        private const val ACTIVE_CLOCK_SKEW_GRACE_SECONDS = 24L * 3600L
        private const val PAST_DUE_GRACE_SECONDS = 3L * 24L * 3600L

        fun clearCachedPrefs(context: Context) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { clear() }
        }
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _entitlementState = MutableStateFlow(loadInitialState())
    val entitlementState: StateFlow<CloudEntitlementState> = _entitlementState.asStateFlow()

    private fun loadInitialState(): CloudEntitlementState {
        val playActive = prefs.getBoolean(KEY_PLAY_SUB_ACTIVE, false)
        if (playActive) {
            val playProductId = prefs.getString(KEY_PLAY_SUB_PRODUCT_ID, null)
            return CloudEntitlementState(
                hasCloudAccess = true,
                source = "google_play",
                status = "active",
                interval = playProductId?.let { BillingProducts.intervalForProductId(it) },
                currentPeriodEnd = prefs.getString(KEY_CURRENT_PERIOD_END, null),
                cancelAtPeriodEnd = prefs.getBoolean(KEY_CANCEL_AT_PERIOD_END, false),
                lastSyncedAtMs = prefs.getLong(KEY_LAST_SYNCED_AT_MS, 0L)
            )
        }

        val offlineKey = prefs.getString(KEY_OFFLINE_LICENSE_KEY, null)
        if (!offlineKey.isNullOrBlank()) {
            val payload = LicenseValidator.verifyLicense(
                offlineKey,
                expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD
            )
            if (payload != null) {
                return CloudEntitlementState(
                    hasCloudAccess = true,
                    source = prefs.getString(KEY_SOURCE, null) ?: "ecdsa_offline",
                    status = prefs.getString(KEY_STATUS, null) ?: "active",
                    interval = prefs.getString(KEY_INTERVAL, null),
                    currentPeriodEnd = prefs.getString(KEY_CURRENT_PERIOD_END, null),
                    cancelAtPeriodEnd = prefs.getBoolean(KEY_CANCEL_AT_PERIOD_END, false),
                    lastSyncedAtMs = prefs.getLong(KEY_LAST_SYNCED_AT_MS, 0L)
                )
            } else {
                // Invalidate expired, forged, or wrong-app cached keys immediately
                prefs.edit { remove(KEY_OFFLINE_LICENSE_KEY) }
            }
        }

        if (userRepository.userInfo.isAnonymous) {
            return CloudEntitlementState()
        }

        val cachedHasAccess = prefs.getBoolean(KEY_HAS_CLOUD_ACCESS, false)
        val cachedStatus = prefs.getString(KEY_STATUS, "none") ?: "none"
        val cachedPeriodEnd = prefs.getString(KEY_CURRENT_PERIOD_END, null)
        val stillValid = cachedHasAccess && isStatusWithinWindow(cachedStatus, cachedPeriodEnd)

        return if (stillValid) {
            CloudEntitlementState(
                hasCloudAccess = true,
                source = prefs.getString(KEY_SOURCE, "none") ?: "none",
                status = cachedStatus,
                interval = prefs.getString(KEY_INTERVAL, null),
                currentPeriodEnd = cachedPeriodEnd,
                cancelAtPeriodEnd = prefs.getBoolean(KEY_CANCEL_AT_PERIOD_END, false),
                lastSyncedAtMs = prefs.getLong(KEY_LAST_SYNCED_AT_MS, 0L)
            )
        } else {
            CloudEntitlementState(
                hasCloudAccess = false,
                source = prefs.getString(KEY_SOURCE, "none") ?: "none",
                status = if (cachedHasAccess) "expired" else cachedStatus,
                interval = prefs.getString(KEY_INTERVAL, null),
                currentPeriodEnd = cachedPeriodEnd,
                cancelAtPeriodEnd = prefs.getBoolean(KEY_CANCEL_AT_PERIOD_END, false),
                lastSyncedAtMs = prefs.getLong(KEY_LAST_SYNCED_AT_MS, 0L)
            )
        }
    }

    /**
     * Refreshes entitlement status from Supabase `public.user_entitlements` when signed in.
     * Enforces zero background network calls when the user is in local/anonymous mode.
     */
    suspend fun refreshFromServer(): CloudEntitlementState {
        if (userRepository.userInfo.isAnonymous) {
            return _entitlementState.value
        }
        if (!Supabase.isInitialized()) {
            return _entitlementState.value
        }
        val userId = Supabase.awaitSession()
        val accessToken = runCatching {
            Supabase.supabase.auth.currentAccessTokenOrNull()
        }.getOrNull()
        if (userId.isNullOrBlank() || accessToken.isNullOrBlank()) {
            return _entitlementState.value
        }
        return refreshFromServer(userId, accessToken)
    }

    /**
     * Directly testable overload accepting an explicit Supabase userId and JWT access token.
     */
    suspend fun refreshFromServer(userId: String, accessToken: String): CloudEntitlementState {
        if (userRepository.userInfo.isAnonymous || userId.isBlank() || accessToken.isBlank()) {
            return _entitlementState.value
        }

        _entitlementState.value = _entitlementState.value.copy(isLoading = true, errorMessage = null)
        val result = remoteGateway.fetchEntitlements(userId, accessToken)
        val nowMs = System.currentTimeMillis()

        return result.fold(
            onSuccess = { rows ->
                val targetRow = rows.firstOrNull {
                    it.product_key == BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD
                }
                val nextState = reconcileWithRemoteRow(userId, targetRow, nowMs)
                persistState(userId, nextState)
                _entitlementState.value = nextState
                nextState
            },
            onFailure = { err ->
                val failed = _entitlementState.value.copy(
                    isLoading = false,
                    errorMessage = err.message ?: "Unable to verify cloud subscription status."
                )
                _entitlementState.value = failed
                failed
            }
        )
    }

    suspend fun createStripeCheckoutUrl(interval: String): Result<String> {
        if (userRepository.userInfo.isAnonymous) {
            return Result.failure(
                IllegalStateException("Sign in with your Al-Haq Studio account before subscribing.")
            )
        }
        if (!Supabase.isInitialized()) {
            return Result.failure(IllegalStateException("Cloud service is not initialized."))
        }
        val userId = Supabase.awaitSession()
        val accessToken = runCatching { Supabase.supabase.auth.currentAccessTokenOrNull() }.getOrNull()
        if (userId.isNullOrBlank() || accessToken.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Sign in with your Al-Haq Studio account before subscribing.")
            )
        }
        return remoteGateway.createStripeCheckoutUrl(accessToken, interval)
    }

    suspend fun createStripePortalUrl(): Result<String> {
        if (userRepository.userInfo.isAnonymous) {
            return Result.failure(
                IllegalStateException("Sign in with your Al-Haq Studio account to manage billing.")
            )
        }
        if (!Supabase.isInitialized()) {
            return Result.failure(IllegalStateException("Cloud service is not initialized."))
        }
        val userId = Supabase.awaitSession()
        val accessToken = runCatching { Supabase.supabase.auth.currentAccessTokenOrNull() }.getOrNull()
        if (userId.isNullOrBlank() || accessToken.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Sign in with your Al-Haq Studio account to manage billing.")
            )
        }
        return remoteGateway.createStripePortalUrl(accessToken)
    }

    suspend fun verifyCheckoutSession(sessionId: String): Result<CheckoutVerificationResult> {
        if (userRepository.userInfo.isAnonymous) {
            return Result.failure(
                IllegalStateException("Sign in with your Al-Haq Studio account to verify checkout.")
            )
        }
        if (!Supabase.isInitialized()) {
            return Result.failure(IllegalStateException("Cloud service is not initialized."))
        }
        val userId = Supabase.awaitSession()
        val accessToken = runCatching { Supabase.supabase.auth.currentAccessTokenOrNull() }.getOrNull()
        if (userId.isNullOrBlank() || accessToken.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Sign in with your Al-Haq Studio account to verify checkout.")
            )
        }
        return verifyCheckoutSession(userId, accessToken, sessionId)
    }

    internal suspend fun verifyCheckoutSession(
        userId: String,
        accessToken: String,
        sessionId: String
    ): Result<CheckoutVerificationResult> {
        _entitlementState.value = _entitlementState.value.copy(isLoading = true, errorMessage = null)
        val res = remoteGateway.verifyCheckoutSession(accessToken, sessionId)
        res.onSuccess { verified ->
            if (verified.success) {
                if (!verified.licenseKey.isNullOrBlank()) {
                    activateOfflineLicenseKey(verified.licenseKey)
                }
                refreshFromServer(userId, accessToken)
            } else {
                _entitlementState.value = _entitlementState.value.copy(
                    isLoading = false,
                    errorMessage = verified.message ?: "Checkout payment not completed."
                )
            }
        }.onFailure { err ->
            _entitlementState.value = _entitlementState.value.copy(
                isLoading = false,
                errorMessage = err.message ?: "Failed to verify checkout session."
            )
        }
        return res
    }

    suspend fun verifyGooglePlayPurchase(
        purchaseToken: String,
        productId: String,
        packageName: String
    ): Result<PlayVerificationResult> {
        if (userRepository.userInfo.isAnonymous) {
            return Result.failure(
                IllegalStateException("Anonymous local mode: skipping remote Play purchase verification.")
            )
        }
        if (!Supabase.isInitialized()) {
            return Result.failure(IllegalStateException("Cloud service is not initialized."))
        }
        val userId = Supabase.awaitSession()
        val accessToken = runCatching { Supabase.supabase.auth.currentAccessTokenOrNull() }.getOrNull()
        if (userId.isNullOrBlank() || accessToken.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Sign in with your Al-Haq Studio account to sync Play purchase.")
            )
        }
        return verifyGooglePlayPurchase(userId, accessToken, purchaseToken, productId, packageName)
    }

    internal suspend fun verifyGooglePlayPurchase(
        userId: String,
        accessToken: String,
        purchaseToken: String,
        productId: String,
        packageName: String
    ): Result<PlayVerificationResult> {
        if (userRepository.userInfo.isAnonymous || userId.isBlank() || accessToken.isBlank()) {
            return Result.failure(IllegalStateException("Sign in required for remote Play verification."))
        }
        val res = remoteGateway.verifyGooglePlayPurchase(accessToken, purchaseToken, productId, packageName)
        res.onSuccess { verified ->
            if (verified.ok) {
                val mintedKey = verified.licenseKey
                if (!mintedKey.isNullOrBlank()) {
                    val payload = LicenseValidator.verifyLicense(
                        mintedKey,
                        expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD
                    )
                    if (payload != null) {
                        prefs.edit { putString(KEY_OFFLINE_LICENSE_KEY, mintedKey) }
                    }
                }
                refreshFromServer(userId, accessToken)
            }
        }
        return res
    }

    fun activateOfflineLicenseKey(rawKey: String): Result<LicensePayload> {
        return activateOfflineLicenseKeyInternal(rawKey, keyringOverride = null)
    }

    internal fun activateOfflineLicenseKeyWithKeyring(
        rawKey: String,
        keyring: Map<Int, String>
    ): Result<LicensePayload> {
        return activateOfflineLicenseKeyInternal(rawKey, keyringOverride = keyring)
    }

    private fun activateOfflineLicenseKeyInternal(
        rawKey: String,
        keyringOverride: Map<Int, String>?
    ): Result<LicensePayload> {
        val cleanKey = rawKey.trim()
        val payload = if (keyringOverride != null) {
            LicenseValidator.verifyLicense(
                licenseString = cleanKey,
                keyring = keyringOverride,
                expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD
            )
        } else {
            LicenseValidator.verifyLicense(
                licenseString = cleanKey,
                expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD
            )
        }

        if (payload == null) {
            return Result.failure(
                IllegalArgumentException("Invalid, expired, or wrong-app cryptographic license key.")
            )
        }

        val expiryIso = if (payload.expires > 0L) {
            runCatching { Instant.ofEpochMilli(payload.expires).toString() }.getOrNull()
        } else {
            null
        }
        val next = CloudEntitlementState(
            hasCloudAccess = true,
            source = "ecdsa_offline",
            status = "active",
            interval = _entitlementState.value.interval,
            currentPeriodEnd = expiryIso,
            cancelAtPeriodEnd = false,
            isLoading = false,
            errorMessage = null,
            lastSyncedAtMs = System.currentTimeMillis()
        )
        prefs.edit {
            putString(KEY_OFFLINE_LICENSE_KEY, cleanKey)
        }
        persistState(payload.user_id ?: userRepository.userInfo.id.ifBlank { null }, next)
        _entitlementState.value = next
        return Result.success(payload)
    }

    fun setLocalPlaySubscriptionActive(active: Boolean, productId: String? = null) {
        prefs.edit {
            putBoolean(KEY_PLAY_SUB_ACTIVE, active)
            if (productId != null) {
                putString(KEY_PLAY_SUB_PRODUCT_ID, productId)
            } else if (!active) {
                remove(KEY_PLAY_SUB_PRODUCT_ID)
            }
        }
        if (active) {
            val next = CloudEntitlementState(
                hasCloudAccess = true,
                source = "google_play",
                status = "active",
                interval = productId?.let { BillingProducts.intervalForProductId(it) }
                    ?: _entitlementState.value.interval,
                currentPeriodEnd = _entitlementState.value.currentPeriodEnd,
                cancelAtPeriodEnd = false,
                isLoading = false,
                errorMessage = null,
                lastSyncedAtMs = System.currentTimeMillis()
            )
            persistState(userRepository.userInfo.id.ifBlank { null }, next)
            _entitlementState.value = next
        } else if (_entitlementState.value.source == "google_play") {
            val offlineValid = hasValidCachedOfflineKey(keyringOverride = null)
            val next = if (offlineValid) {
                CloudEntitlementState(
                    hasCloudAccess = true,
                    source = "ecdsa_offline",
                    status = "active",
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            } else {
                CloudEntitlementState(
                    hasCloudAccess = false,
                    source = "none",
                    status = "none",
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
            persistState(userRepository.userInfo.id.ifBlank { null }, next)
            _entitlementState.value = next
        }
    }

    fun clearForSignOut() {
        prefs.edit { clear() }
        _entitlementState.value = CloudEntitlementState()
    }

    private fun reconcileWithRemoteRow(
        userId: String,
        row: RemoteEntitlementDto?,
        nowMs: Long
    ): CloudEntitlementState {
        val playActive = prefs.getBoolean(KEY_PLAY_SUB_ACTIVE, false)
        if (row != null) {
            val active = isStatusWithinWindow(row.status, row.current_period_end)
            if (active) {
                val remoteKey = row.license_key?.trim()
                if (!remoteKey.isNullOrBlank()) {
                    val verified = LicenseValidator.verifyLicense(
                        remoteKey,
                        expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD
                    )
                    if (verified != null) {
                        prefs.edit { putString(KEY_OFFLINE_LICENSE_KEY, remoteKey) }
                    }
                }
                return CloudEntitlementState(
                    hasCloudAccess = true,
                    source = row.source,
                    status = row.status,
                    interval = inferIntervalFromPriceId(row.provider_price_id),
                    currentPeriodEnd = row.current_period_end,
                    cancelAtPeriodEnd = row.cancel_at_period_end,
                    isLoading = false,
                    errorMessage = null,
                    lastSyncedAtMs = nowMs
                )
            }

            // Explicit canceled / expired server row revokes server-issued cached offline key
            if (!playActive) {
                prefs.edit { remove(KEY_OFFLINE_LICENSE_KEY) }
                return CloudEntitlementState(
                    hasCloudAccess = false,
                    source = row.source,
                    status = row.status,
                    interval = inferIntervalFromPriceId(row.provider_price_id),
                    currentPeriodEnd = row.current_period_end,
                    cancelAtPeriodEnd = row.cancel_at_period_end,
                    isLoading = false,
                    errorMessage = null,
                    lastSyncedAtMs = nowMs
                )
            }
        }

        if (playActive) {
            val playProductId = prefs.getString(KEY_PLAY_SUB_PRODUCT_ID, null)
            return CloudEntitlementState(
                hasCloudAccess = true,
                source = "google_play",
                status = "active",
                interval = playProductId?.let { BillingProducts.intervalForProductId(it) },
                currentPeriodEnd = row?.current_period_end,
                cancelAtPeriodEnd = false,
                isLoading = false,
                errorMessage = null,
                lastSyncedAtMs = nowMs
            )
        }

        // Preserve manually entered offline ECDSA license key if server has no record yet
        if (_entitlementState.value.source == "ecdsa_offline" && hasValidCachedOfflineKey(null, userId)) {
            return _entitlementState.value.copy(isLoading = false, errorMessage = null, lastSyncedAtMs = nowMs)
        }

        prefs.edit { remove(KEY_OFFLINE_LICENSE_KEY) }
        return CloudEntitlementState(
            hasCloudAccess = false,
            source = "none",
            status = "none",
            isLoading = false,
            errorMessage = null,
            lastSyncedAtMs = nowMs
        )
    }

    private fun hasValidCachedOfflineKey(
        keyringOverride: Map<Int, String>?,
        expectedUserId: String? = null
    ): Boolean {
        val key = prefs.getString(KEY_OFFLINE_LICENSE_KEY, null) ?: return false
        val payload = if (keyringOverride != null) {
            LicenseValidator.verifyLicense(key, keyringOverride, expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD)
        } else {
            LicenseValidator.verifyLicense(key, expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD)
        } ?: return false
        if (!expectedUserId.isNullOrBlank() && !payload.user_id.isNullOrBlank() && payload.user_id != expectedUserId) {
            return false
        }
        return true
    }

    private fun persistState(userId: String?, state: CloudEntitlementState) {
        prefs.edit {
            putBoolean(KEY_HAS_CLOUD_ACCESS, state.hasCloudAccess)
            putString(KEY_SOURCE, state.source)
            putString(KEY_STATUS, state.status)
            if (state.interval != null) putString(KEY_INTERVAL, state.interval) else remove(KEY_INTERVAL)
            if (state.currentPeriodEnd != null) putString(KEY_CURRENT_PERIOD_END, state.currentPeriodEnd) else remove(KEY_CURRENT_PERIOD_END)
            putBoolean(KEY_CANCEL_AT_PERIOD_END, state.cancelAtPeriodEnd)
            putLong(KEY_LAST_SYNCED_AT_MS, state.lastSyncedAtMs)
            if (!userId.isNullOrBlank()) putString(KEY_CACHED_USER_ID, userId)
        }
    }

    private fun inferIntervalFromPriceId(priceId: String?): String? {
        if (priceId.isNullOrBlank()) return null
        val lower = priceId.lowercase()
        return when {
            lower.contains("year") || lower == BillingProducts.PLAY_YEARLY_ID -> BillingProducts.INTERVAL_YEAR
            lower.contains("month") || lower == BillingProducts.PLAY_MONTHLY_ID -> BillingProducts.INTERVAL_MONTH
            else -> null
        }
    }

    private fun isStatusWithinWindow(status: String, currentPeriodEnd: String?): Boolean {
        val normalized = status.trim().lowercase()
        val endInstant = currentPeriodEnd?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            runCatching { Instant.parse(raw) }.getOrNull()
        }
        val now = Instant.now()
        return when (normalized) {
            "active", "trialing" -> {
                endInstant == null || now.isBefore(endInstant.plusSeconds(ACTIVE_CLOCK_SKEW_GRACE_SECONDS))
            }
            "past_due" -> {
                endInstant != null && now.isBefore(endInstant.plusSeconds(PAST_DUE_GRACE_SECONDS))
            }
            else -> false
        }
    }
}
