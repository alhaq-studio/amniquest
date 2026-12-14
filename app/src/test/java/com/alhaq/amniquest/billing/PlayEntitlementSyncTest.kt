package com.alhaq.amniquest.billing

import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.testutil.FakeApplication
import com.alhaq.amniquest.testutil.FakeQuestDao
import com.alhaq.amniquest.testutil.FakeStatsInfoDao
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Instant

private class FakePlaySyncGateway : EntitlementRemoteGateway {
    var verifyPlayCalls = mutableListOf<Triple<String, String, String>>()
    var fetchCalls = 0
    var nextVerifyResult: Result<PlayVerificationResult> = Result.success(
        PlayVerificationResult(
            ok = true,
            productKey = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
            status = "active",
            currentPeriodEnd = Instant.now().plusSeconds(30L * 86400L).toString(),
            cancelAtPeriodEnd = false,
            licenseKey = null
        )
    )
    var nextFetchResult: Result<List<RemoteEntitlementDto>> = Result.success(emptyList())

    override suspend fun fetchEntitlements(
        userId: String,
        accessToken: String
    ): Result<List<RemoteEntitlementDto>> {
        fetchCalls++
        return nextFetchResult
    }

    override suspend fun createStripeCheckoutUrl(accessToken: String, interval: String): Result<String> =
        Result.failure(UnsupportedOperationException("Not used in Play flavor"))

    override suspend fun createStripePortalUrl(accessToken: String): Result<String> =
        Result.failure(UnsupportedOperationException("Not used in Play flavor"))

    override suspend fun verifyCheckoutSession(
        accessToken: String,
        sessionId: String
    ): Result<CheckoutVerificationResult> =
        Result.failure(UnsupportedOperationException("Not used in Play flavor"))

    override suspend fun verifyGooglePlayPurchase(
        accessToken: String,
        purchaseToken: String,
        productId: String,
        packageName: String
    ): Result<PlayVerificationResult> {
        verifyPlayCalls.add(Triple(purchaseToken, productId, packageName))
        return nextVerifyResult
    }
}

class PlayEntitlementSyncTest {

    private lateinit var tempDir: File
    private lateinit var app: FakeApplication
    private lateinit var userRepo: UserRepository
    private lateinit var fakeGateway: FakePlaySyncGateway
    private lateinit var entitlementRepo: EntitlementRepository

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("play_entitlement_sync_test").toFile()
        app = FakeApplication(tempDir)
        userRepo = UserRepository(
            context = app,
            statsRepository = StatsRepository(FakeStatsInfoDao()),
            questRepository = QuestRepository(FakeQuestDao())
        )
        fakeGateway = FakePlaySyncGateway()
        entitlementRepo = EntitlementRepository(app, userRepo, fakeGateway)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun verifyGooglePlayPurchase_whenAnonymous_performsZeroNetworkCalls() = runBlocking {
        userRepo.signInAnonymously()
        entitlementRepo.setLocalPlaySubscriptionActive(true, BillingProducts.PLAY_MONTHLY_ID)

        val result = entitlementRepo.verifyGooglePlayPurchase(
            purchaseToken = "tok-anon-123",
            productId = BillingProducts.PLAY_MONTHLY_ID,
            packageName = "com.alhaq.amniquest"
        )

        assertTrue(result.isFailure)
        assertEquals(0, fakeGateway.verifyPlayCalls.size)
        assertEquals(0, fakeGateway.fetchCalls)
        // Local Play purchase stays active offline
        assertTrue(entitlementRepo.entitlementState.value.hasCloudAccess)
        assertEquals("google_play", entitlementRepo.entitlementState.value.source)
    }

    @Test
    fun verifyGooglePlayPurchase_whenSignedIn_syncsReceiptAndRefreshesEntitlements() = runBlocking {
        userRepo.userInfo.id = "user-play-1"
        userRepo.userInfo.isAnonymous = false
        val expiry = Instant.now().plusSeconds(365L * 86400L).toString()

        fakeGateway.nextFetchResult = Result.success(
            listOf(
                RemoteEntitlementDto(
                    product_key = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
                    status = "active",
                    source = "google_play",
                    provider_price_id = BillingProducts.PLAY_YEARLY_ID,
                    current_period_end = expiry,
                    cancel_at_period_end = false
                )
            )
        )

        entitlementRepo.setLocalPlaySubscriptionActive(true, BillingProducts.PLAY_YEARLY_ID)
        val result = entitlementRepo.verifyGooglePlayPurchase(
            userId = "user-play-1",
            accessToken = "jwt-play-token",
            purchaseToken = "play-token-xyz",
            productId = BillingProducts.PLAY_YEARLY_ID,
            packageName = "com.alhaq.amniquest"
        )

        assertTrue(result.isSuccess)
        assertEquals(1, fakeGateway.verifyPlayCalls.size)
        assertEquals(
            Triple("play-token-xyz", BillingProducts.PLAY_YEARLY_ID, "com.alhaq.amniquest"),
            fakeGateway.verifyPlayCalls.first()
        )
        assertEquals(1, fakeGateway.fetchCalls)

        val state = entitlementRepo.entitlementState.value
        assertTrue(state.hasCloudAccess)
        assertEquals("google_play", state.source)
        assertEquals("active", state.status)
        assertEquals("year", state.interval)
        assertEquals(expiry, state.currentPeriodEnd)
        assertFalse(state.cancelAtPeriodEnd)
    }

    @Test
    fun verifyGooglePlayPurchase_whenServerUnavailable_preservesLocalPlayAccess() = runBlocking {
        userRepo.userInfo.id = "user-play-2"
        userRepo.userInfo.isAnonymous = false
        fakeGateway.nextVerifyResult = Result.failure(
            IllegalStateException("Google Play verification is not configured yet (503).")
        )

        entitlementRepo.setLocalPlaySubscriptionActive(true, BillingProducts.PLAY_MONTHLY_ID)
        val result = entitlementRepo.verifyGooglePlayPurchase(
            userId = "user-play-2",
            accessToken = "jwt-play-token",
            purchaseToken = "play-token-deferred",
            productId = BillingProducts.PLAY_MONTHLY_ID,
            packageName = "com.alhaq.amniquest"
        )

        assertTrue(result.isFailure)
        assertEquals(1, fakeGateway.verifyPlayCalls.size)
        // Subscriber must remain unlocked locally even while backend secret/config is pending
        assertTrue(entitlementRepo.entitlementState.value.hasCloudAccess)
        assertEquals("google_play", entitlementRepo.entitlementState.value.source)
    }
}
