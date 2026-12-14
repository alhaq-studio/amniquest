package com.alhaq.amniquest.billing

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.licensing.LicenseValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 100% FOSS F-Droid & Universal billing manager.
 * Zero Google Mobile Services, zero Google Play Billing, zero Firebase.
 * Launches external Stripe Checkout / Portal for signed-in accounts, verifies server
 * entitlements from Supabase, and supports offline APP_AMNIQUEST_CLOUD ECDSA activation.
 */
@Singleton
class FdroidBillingManager @Inject constructor(
    private val userRepository: UserRepository,
    private val entitlementRepository: EntitlementRepository
) : BillingManager {

    private val scope = CoroutineScope(Dispatchers.IO)

    override val entitlementState: StateFlow<CloudEntitlementState> = entitlementRepository.entitlementState
    override val supportsExternalStripeManagement: Boolean = true

    private val _isSupporter = MutableStateFlow(
        userRepository.userInfo.customization_info.isSupporter ||
            entitlementRepository.entitlementState.value.hasCloudAccess
    )
    override val isSupporter: StateFlow<Boolean> = _isSupporter.asStateFlow()

    private val _supporterTier = MutableStateFlow(
        userRepository.userInfo.customization_info.supporterTier
            ?: entitlementRepository.entitlementState.value.interval
    )
    override val supporterTier: StateFlow<String?> = _supporterTier.asStateFlow()

    private val _isReady = MutableStateFlow(true)
    override val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    override fun launchBillingFlow(
        activity: Activity,
        productId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (userRepository.userInfo.isAnonymous) {
            openBrowserUrl(
                activity = activity,
                url = BillingProducts.WEB_STOREFRONT_URL,
                successMsg = "Opened alhaq.uk/amniquest. Sign in with your account to sync cloud access.",
                onComplete = onComplete
            )
            return
        }

        val interval = BillingProducts.intervalForProductId(productId)
        scope.launch {
            val checkoutResult = entitlementRepository.createStripeCheckoutUrl(interval)
            withContext(Dispatchers.Main) {
                checkoutResult.onSuccess { url ->
                    openBrowserUrl(
                        activity = activity,
                        url = url,
                        successMsg = "Opened Stripe Checkout in browser.",
                        onComplete = onComplete
                    )
                }.onFailure { err ->
                    onComplete(false, err.message ?: "Unable to start Stripe checkout.")
                }
            }
        }
    }

    override fun activateOfflineLicense(
        licenseKey: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val activationResult = entitlementRepository.activateOfflineLicenseKey(licenseKey)
        activationResult.onSuccess { payload ->
            _isSupporter.value = true
            _supporterTier.value = payload.type
            onComplete(true, "Offline ECDSA License Activated (" + payload.type + ")")
        }.onFailure {
            onComplete(false, "Invalid, expired, or wrong-app cryptographic license key.")
        }
    }

    override fun refreshPurchases() {
        val legacyKey = userRepository.userInfo.customization_info.offlineLicenseKey
        if (!legacyKey.isNullOrBlank()) {
            val payload = LicenseValidator.verifyLicense(
                legacyKey,
                expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD
            )
            if (payload != null) {
                entitlementRepository.activateOfflineLicenseKey(legacyKey)
            } else {
                syncSupporterMirrors(entitlementRepository.entitlementState.value)
            }
        }

        scope.launch {
            val state = entitlementRepository.refreshFromServer()
            syncSupporterMirrors(state)
        }
    }

    override suspend fun openSubscriptionManagement(activity: Activity): Result<Unit> {
        val portalResult = entitlementRepository.createStripePortalUrl()
        return portalResult.mapCatching { url ->
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                activity.startActivity(intent)
            }
        }
    }

    override suspend fun handleActivationDeepLink(uri: Uri): Boolean {
        if (!uri.scheme.equals("amniquest", ignoreCase = true) ||
            !uri.host.equals("activate", ignoreCase = true)
        ) {
            return false
        }

        val key = uri.getQueryParameter("key")?.trim()
        if (!key.isNullOrBlank()) {
            val res = entitlementRepository.activateOfflineLicenseKey(key)
            if (res.isSuccess) {
                syncSupporterMirrors(entitlementRepository.entitlementState.value)
            }
            return true
        }

        val sessionId = uri.getQueryParameter("session_id")?.trim()
        if (!sessionId.isNullOrBlank()) {
            entitlementRepository.verifyCheckoutSession(sessionId)
            syncSupporterMirrors(entitlementRepository.entitlementState.value)
            return true
        }

        val state = entitlementRepository.refreshFromServer()
        syncSupporterMirrors(state)
        return true
    }

    private fun syncSupporterMirrors(state: CloudEntitlementState) {
        if (state.hasCloudAccess) {
            _isSupporter.value = true
            _supporterTier.value = state.interval ?: state.source
        } else {
            val key = userRepository.userInfo.customization_info.offlineLicenseKey
            val validLegacy = !key.isNullOrBlank() && LicenseValidator.verifyLicense(
                key,
                expectedApp = LicenseValidator.APP_AMNIQUEST_CLOUD
            ) != null
            if (!validLegacy) {
                _isSupporter.value = false
                _supporterTier.value = null
            }
        }
    }

    private fun openBrowserUrl(
        activity: Activity,
        url: String,
        successMsg: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            activity.startActivity(intent)
            onComplete(true, successMsg)
        } catch (_: Exception) {
            onComplete(false, "Could not open web browser.")
        }
    }
}
