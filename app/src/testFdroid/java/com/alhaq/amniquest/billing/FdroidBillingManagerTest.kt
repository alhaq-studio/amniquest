package com.alhaq.amniquest.billing

import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.licensing.LicensePayload
import com.alhaq.amniquest.core.licensing.LicenseValidator
import com.alhaq.amniquest.data.CustomizationInfo
import com.alhaq.amniquest.testutil.FakeApplication
import com.alhaq.amniquest.testutil.FakeQuestDao
import com.alhaq.amniquest.testutil.FakeStatsInfoDao
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.util.Base64

private class FakeEntitlementRemoteGateway : EntitlementRemoteGateway {
    var fetchCallCount = 0
    var nextEntitlements: Result<List<RemoteEntitlementDto>> = Result.success(emptyList())
    var nextCheckoutUrl: Result<String> = Result.success("https://checkout.stripe.com/pay/cs_test_123")
    var nextPortalUrl: Result<String> = Result.success("https://billing.stripe.com/session/bps_test_123")
    var nextVerifyResult: Result<CheckoutVerificationResult> = Result.success(
        CheckoutVerificationResult(success = true)
    )

    override suspend fun fetchEntitlements(
        userId: String,
        accessToken: String
    ): Result<List<RemoteEntitlementDto>> {
        fetchCallCount++
        return nextEntitlements
    }

    override suspend fun createStripeCheckoutUrl(
        accessToken: String,
        interval: String
    ): Result<String> = nextCheckoutUrl

    override suspend fun createStripePortalUrl(accessToken: String): Result<String> = nextPortalUrl

    override suspend fun verifyCheckoutSession(
        accessToken: String,
        sessionId: String
    ): Result<CheckoutVerificationResult> = nextVerifyResult

    override suspend fun verifyGooglePlayPurchase(
        accessToken: String,
        purchaseToken: String,
        productId: String,
        packageName: String
    ): Result<PlayVerificationResult> = Result.success(
        PlayVerificationResult(ok = true, productKey = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD, status = "active")
    )
}

class FdroidBillingManagerTest {

    private lateinit var tempDir: File
    private lateinit var app: FakeApplication
    private lateinit var userRepo: UserRepository
    private lateinit var fakeGateway: FakeEntitlementRemoteGateway
    private lateinit var entitlementRepo: EntitlementRepository
    private lateinit var testKeyPair: KeyPair
    private lateinit var testKeyring: Map<Int, String>
    private val json = Json { encodeDefaults = true }

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("fdroid_billing_test").toFile()
        app = FakeApplication(tempDir)
        userRepo = UserRepository(
            context = app,
            statsRepository = StatsRepository(FakeStatsInfoDao()),
            questRepository = QuestRepository(FakeQuestDao())
        )
        fakeGateway = FakeEntitlementRemoteGateway()
        entitlementRepo = EntitlementRepository(app, userRepo, fakeGateway)

        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        testKeyPair = kpg.generateKeyPair()
        testKeyring = mapOf(1 to Base64.getEncoder().encodeToString(testKeyPair.public.encoded))
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun mintSignedKey(appClaim: String?, expiresMs: Long = System.currentTimeMillis() + 86_400_000L): String {
        val payload = LicensePayload(
            email = "test@alhaq.studio",
            type = "premium",
            expires = expiresMs,
            user_id = "user-abc",
            app = appClaim,
            version = 1
        )
        val payloadBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val sigBytes = Signature.getInstance("SHA256withECDSA").apply {
            initSign(testKeyPair.private)
            update(payloadBytes)
        }.sign()
        return "${Base64.getEncoder().encodeToString(payloadBytes)}.${Base64.getEncoder().encodeToString(sigBytes)}"
    }

    @Test
    fun initialState_andRefresh_invalidateForgedLegacyKeys() {
        userRepo.userInfo.customization_info = CustomizationInfo(
            isSupporter = true,
            supporterTier = "annual",
            offlineLicenseKey = "invalid.key"
        )
        val manager = FdroidBillingManager(userRepo, entitlementRepo)

        assertTrue(manager.isReady.value)
        assertTrue(manager.isSupporter.value)
        assertEquals("annual", manager.supporterTier.value)

        manager.refreshPurchases()
        assertFalse(manager.isSupporter.value)
        assertNull(manager.supporterTier.value)
        assertFalse(manager.entitlementState.value.hasCloudAccess)
    }

    @Test
    fun activateOfflineLicense_rejectsMalformedWrongAppAndUnscopedKeys() {
        val manager = FdroidBillingManager(userRepo, entitlementRepo)

        // Malformed key
        var resultSuccess = true
        var resultMessage: String? = null
        manager.activateOfflineLicense("not-a-valid-ecdsa-license") { success, message ->
            resultSuccess = success
            resultMessage = message
        }
        assertFalse(resultSuccess)
        assertEquals("Invalid, expired, or wrong-app cryptographic license key.", resultMessage)
        assertFalse(manager.entitlementState.value.hasCloudAccess)

        // Validly signed for AmniShield Pro must be rejected for AmniQuest Cloud
        val shieldKey = mintSignedKey(appClaim = LicenseValidator.APP_AMNISHIELD_PRO)
        val shieldRes = entitlementRepo.activateOfflineLicenseKeyWithKeyring(shieldKey, testKeyring)
        assertTrue(shieldRes.isFailure)
        assertFalse(entitlementRepo.entitlementState.value.hasCloudAccess)

        // Legacy unscoped (app = null) must be rejected for AmniQuest Cloud
        val unscopedKey = mintSignedKey(appClaim = null)
        val unscopedRes = entitlementRepo.activateOfflineLicenseKeyWithKeyring(unscopedKey, testKeyring)
        assertTrue(unscopedRes.isFailure)
        assertFalse(entitlementRepo.entitlementState.value.hasCloudAccess)
    }

    @Test
    fun activateOfflineLicense_acceptsValidAmniQuestCloudEcdsaKey() {
        val validKey = mintSignedKey(appClaim = LicenseValidator.APP_AMNIQUEST_CLOUD)
        val activation = entitlementRepo.activateOfflineLicenseKeyWithKeyring(validKey, testKeyring)

        assertTrue(activation.isSuccess)
        assertTrue(entitlementRepo.entitlementState.value.hasCloudAccess)
        assertEquals("ecdsa_offline", entitlementRepo.entitlementState.value.source)
        assertEquals("active", entitlementRepo.entitlementState.value.status)
    }

    @Test
    fun refreshFromServer_autoUnlocksForStripeAndGooglePlayEntitlements() = runBlocking {
        userRepo.userInfo.id = "user-stripe"
        userRepo.userInfo.isAnonymous = false

        val futurePeriodEnd = Instant.now().plusSeconds(30L * 86400L).toString()
        fakeGateway.nextEntitlements = Result.success(
            listOf(
                RemoteEntitlementDto(
                    product_key = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
                    status = "active",
                    source = "stripe",
                    provider_price_id = "price_year_sandbox",
                    current_period_end = futurePeriodEnd
                )
            )
        )

        val stripeState = entitlementRepo.refreshFromServer("user-stripe", "jwt-token")
        assertTrue(stripeState.hasCloudAccess)
        assertEquals("stripe", stripeState.source)
        assertEquals("active", stripeState.status)
        assertEquals("year", stripeState.interval)

        // Google Play entitlement created on another device also auto-unlocks F-Droid
        fakeGateway.nextEntitlements = Result.success(
            listOf(
                RemoteEntitlementDto(
                    product_key = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
                    status = "active",
                    source = "google_play",
                    provider_price_id = BillingProducts.PLAY_MONTHLY_ID,
                    current_period_end = futurePeriodEnd
                )
            )
        )
        val playState = entitlementRepo.refreshFromServer("user-stripe", "jwt-token")
        assertTrue(playState.hasCloudAccess)
        assertEquals("google_play", playState.source)
        assertEquals("month", playState.interval)
    }

    @Test
    fun refreshFromServer_revokesAccessWhenSubscriptionCanceledOrExpired() = runBlocking {
        userRepo.userInfo.id = "user-cancel"
        userRepo.userInfo.isAnonymous = false
        val futurePeriodEnd = Instant.now().plusSeconds(86400L).toString()

        fakeGateway.nextEntitlements = Result.success(
            listOf(
                RemoteEntitlementDto(
                    product_key = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
                    status = "active",
                    source = "stripe",
                    current_period_end = futurePeriodEnd
                )
            )
        )
        assertTrue(entitlementRepo.refreshFromServer("user-cancel", "jwt").hasCloudAccess)

        // Now server marks it canceled
        fakeGateway.nextEntitlements = Result.success(
            listOf(
                RemoteEntitlementDto(
                    product_key = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
                    status = "canceled",
                    source = "stripe",
                    current_period_end = futurePeriodEnd
                )
            )
        )
        val revokedState = entitlementRepo.refreshFromServer("user-cancel", "jwt")
        assertFalse(revokedState.hasCloudAccess)
        assertEquals("canceled", revokedState.status)
    }

    @Test
    fun clearForSignOut_resetsEntitlementStateAndPersistedCache() = runBlocking {
        userRepo.userInfo.id = "user-signout"
        userRepo.userInfo.isAnonymous = false
        fakeGateway.nextEntitlements = Result.success(
            listOf(
                RemoteEntitlementDto(
                    product_key = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
                    status = "active",
                    source = "stripe",
                    current_period_end = Instant.now().plusSeconds(86400L).toString()
                )
            )
        )
        assertTrue(entitlementRepo.refreshFromServer("user-signout", "jwt").hasCloudAccess)

        entitlementRepo.clearForSignOut()
        assertFalse(entitlementRepo.entitlementState.value.hasCloudAccess)
        assertEquals("none", entitlementRepo.entitlementState.value.source)

        // Fresh repository reading SharedPreferences must also observe cleared state
        val reloaded = EntitlementRepository(app, userRepo, fakeGateway)
        assertFalse(reloaded.entitlementState.value.hasCloudAccess)
        assertEquals("none", reloaded.entitlementState.value.source)
    }

    @Test
    fun anonymousMode_performsZeroNetworkCallsOnRefresh() = runBlocking {
        userRepo.signInAnonymously()
        assertTrue(userRepo.userInfo.isAnonymous)

        val state1 = entitlementRepo.refreshFromServer()
        val state2 = entitlementRepo.refreshFromServer("ignored-id", "ignored-token")

        assertFalse(state1.hasCloudAccess)
        assertFalse(state2.hasCloudAccess)
        assertEquals(0, fakeGateway.fetchCallCount)
    }
}
