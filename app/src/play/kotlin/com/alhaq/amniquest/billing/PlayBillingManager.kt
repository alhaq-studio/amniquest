package com.alhaq.amniquest.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.core.licensing.LicenseValidator
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import dagger.hilt.android.qualifiers.ApplicationContext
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
 * Google Play Billing manager for AmniQuest Cloud & Community recurring subscriptions.
 * Uses Google Play Billing Library strictly for in-app subscriptions (never links out to Stripe),
 * while honoring existing Stripe/server entitlements fetched via EntitlementRepository.
 */
@Singleton
class PlayBillingManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userRepository: UserRepository,
    private val entitlementRepository: EntitlementRepository
) : BillingManager, PurchasesUpdatedListener {

    private val scope = CoroutineScope(Dispatchers.IO)

    override val entitlementState: StateFlow<CloudEntitlementState> = entitlementRepository.entitlementState
    override val supportsExternalStripeManagement: Boolean = false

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

    private val _isReady = MutableStateFlow(false)
    override val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private var pendingPurchaseCallback: ((Boolean, String?) -> Unit)? = null
    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    init {
        startConnection()
    }

    private fun startConnection() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _isReady.value = true
                    queryProducts()
                    refreshPurchases()
                }
            }

            override fun onBillingServiceDisconnected() {
                _isReady.value = false
            }
        })
    }

    private fun queryProducts() {
        val subProducts = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(BillingProducts.PLAY_MONTHLY_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(BillingProducts.PLAY_YEARLY_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )

        val subsParams = QueryProductDetailsParams.newBuilder().setProductList(subProducts).build()
        billingClient.queryProductDetailsAsync(subsParams) { _, productDetailsList ->
            productDetailsList.forEach { productDetailsMap[it.productId] = it }
        }
    }

    override fun launchBillingFlow(
        activity: Activity,
        productId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val productDetails = productDetailsMap[productId]
        if (productDetails == null) {
            onComplete(false, "Subscription details not loaded yet. Please try again.")
            return
        }

        val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (offerToken.isNullOrBlank()) {
            onComplete(false, "Subscription offer unavailable. Please try again later.")
            return
        }

        val productDetailsParamsList = listOf(
            BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(productDetails)
                .setOfferToken(offerToken)
                .build()
        )

        val flowBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(productDetailsParamsList)

        val accountId = userRepository.userInfo.id.takeIf {
            !userRepository.userInfo.isAnonymous && it.isNotBlank() && it.length <= 64
        }
        if (accountId != null) {
            flowBuilder.setObfuscatedAccountId(accountId)
        }

        pendingPurchaseCallback = onComplete
        val responseCode = billingClient.launchBillingFlow(activity, flowBuilder.build()).responseCode
        if (responseCode != BillingClient.BillingResponseCode.OK) {
            onComplete(false, "Failed to launch Google Play checkout.")
            pendingPurchaseCallback = null
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                handlePurchase(purchase)
            }
            pendingPurchaseCallback?.invoke(true, "Subscription active!")
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            pendingPurchaseCallback?.invoke(false, "Purchase cancelled.")
        } else {
            pendingPurchaseCallback?.invoke(false, billingResult.debugMessage.ifBlank { "Purchase failed." })
        }
        pendingPurchaseCallback = null
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return

        val matchedProduct = purchase.products.firstOrNull {
            it == BillingProducts.PLAY_MONTHLY_ID || it == BillingProducts.PLAY_YEARLY_ID
        } ?: return

        val wasUnacknowledged = !purchase.isAcknowledged
        if (wasUnacknowledged) {
            val acknowledgePurchaseParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(acknowledgePurchaseParams) { _ -> }
        }

        scope.launch {
            entitlementRepository.setLocalPlaySubscriptionActive(true, matchedProduct)
            _isSupporter.value = true
            _supporterTier.value = BillingProducts.intervalForProductId(matchedProduct)

            if (!userRepository.userInfo.isAnonymous) {
                val currentEnt = entitlementRepository.entitlementState.value
                val needsServerSync = wasUnacknowledged ||
                    currentEnt.source != "google_play" ||
                    currentEnt.currentPeriodEnd.isNullOrBlank()
                if (needsServerSync) {
                    entitlementRepository.verifyGooglePlayPurchase(
                        purchaseToken = purchase.purchaseToken,
                        productId = matchedProduct,
                        packageName = context.packageName
                    ).onFailure { err ->
                        AppDiagnosticLogger.logWarning(
                            source = "PlayBillingManager",
                            message = "Play server receipt sync deferred: ${err.message}",
                            context = context
                        )
                    }
                }
            }
        }
    }

    override fun activateOfflineLicense(
        licenseKey: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val result = entitlementRepository.activateOfflineLicenseKey(licenseKey)
        result.onSuccess { payload ->
            _isSupporter.value = true
            _supporterTier.value = payload.type
            onComplete(true, "Offline License Validated (" + payload.type + ")")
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
            }
        }

        scope.launch {
            val serverState = entitlementRepository.refreshFromServer()
            if (serverState.hasCloudAccess) {
                _isSupporter.value = true
                _supporterTier.value = serverState.interval ?: serverState.source
            }
        }

        if (!billingClient.isReady) return

        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { _, purchases ->
            val activeSubs = purchases.filter {
                it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                    it.products.any { sku ->
                        sku == BillingProducts.PLAY_MONTHLY_ID || sku == BillingProducts.PLAY_YEARLY_ID
                    }
            }
            if (activeSubs.isNotEmpty()) {
                activeSubs.forEach { handlePurchase(it) }
            } else {
                entitlementRepository.setLocalPlaySubscriptionActive(false)
            }
        }
    }

    override suspend fun openSubscriptionManagement(activity: Activity): Result<Unit> {
        return runCatching {
            val manageUrl =
                "https://play.google.com/store/account/subscriptions?sku=${BillingProducts.PLAY_MONTHLY_ID}&package=${context.packageName}"
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(manageUrl))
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
                _isSupporter.value = true
                _supporterTier.value = entitlementRepository.entitlementState.value.interval
            }
            return true
        }

        val state = entitlementRepository.refreshFromServer()
        if (state.hasCloudAccess) {
            _isSupporter.value = true
            _supporterTier.value = state.interval ?: state.source
        }
        return true
    }
}
