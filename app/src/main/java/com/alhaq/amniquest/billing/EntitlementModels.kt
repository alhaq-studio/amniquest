package com.alhaq.amniquest.billing

import com.alhaq.amniquest.core.Supabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

data class CloudEntitlementState(
    val hasCloudAccess: Boolean = false,
    val source: String = "none",
    val status: String = "none",
    val interval: String? = null,
    val currentPeriodEnd: String? = null,
    val cancelAtPeriodEnd: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val lastSyncedAtMs: Long = 0L
)

@Serializable
data class RemoteEntitlementDto(
    val product_key: String = BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD,
    val status: String = "none",
    val source: String = "none",
    val provider_price_id: String? = null,
    val current_period_end: String? = null,
    val cancel_at_period_end: Boolean = false,
    val license_key: String? = null
)

data class CheckoutVerificationResult(
    val success: Boolean,
    val licenseKey: String? = null,
    val currentPeriodEnd: String? = null,
    val message: String? = null
)

data class PlayVerificationResult(
    val ok: Boolean,
    val productKey: String? = null,
    val status: String? = null,
    val currentPeriodEnd: String? = null,
    val cancelAtPeriodEnd: Boolean = false,
    val licenseKey: String? = null,
    val message: String? = null
)

interface EntitlementRemoteGateway {
    suspend fun fetchEntitlements(userId: String, accessToken: String): Result<List<RemoteEntitlementDto>>
    suspend fun createStripeCheckoutUrl(accessToken: String, interval: String): Result<String>
    suspend fun createStripePortalUrl(accessToken: String): Result<String>
    suspend fun verifyCheckoutSession(accessToken: String, sessionId: String): Result<CheckoutVerificationResult>
    suspend fun verifyGooglePlayPurchase(
        accessToken: String,
        purchaseToken: String,
        productId: String,
        packageName: String
    ): Result<PlayVerificationResult>
}

/**
 * 100% FOSS HTTP gateway over JDK HttpURLConnection for reading public.user_entitlements
 * and invoking Supabase Stripe Edge Functions. Contains zero GMS or Play Billing dependencies.
 */
@Singleton
class SupabaseEntitlementRemoteGateway @Inject constructor() : EntitlementRemoteGateway {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    override suspend fun fetchEntitlements(
        userId: String,
        accessToken: String
    ): Result<List<RemoteEntitlementDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = Supabase.url.trimEnd('/')
            val encodedUserId = URLEncoder.encode(userId.trim(), Charsets.UTF_8.name())
            val endpoint =
                "$baseUrl/rest/v1/user_entitlements" +
                    "?user_id=eq.$encodedUserId" +
                    "&product_key=eq.${BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD}" +
                    "&select=product_key,status,source,provider_price_id,current_period_end,cancel_at_period_end,license_key"

            val responseBody = executeHttp(
                url = endpoint,
                method = "GET",
                accessToken = accessToken,
                extraHeaders = mapOf("Accept-Profile" to "public")
            )
            json.decodeFromString<List<RemoteEntitlementDto>>(responseBody)
        }
    }

    override suspend fun createStripeCheckoutUrl(
        accessToken: String,
        interval: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = Supabase.url.trimEnd('/')
            val normalizedInterval = if (interval == BillingProducts.INTERVAL_YEAR) {
                BillingProducts.INTERVAL_YEAR
            } else {
                BillingProducts.INTERVAL_MONTH
            }
            val payload = buildJsonObject {
                put("product_key", BillingProducts.PRODUCT_KEY_AMNIQUEST_CLOUD)
                put("interval", normalizedInterval)
            }.toString()

            val responseBody = executeHttp(
                url = "$baseUrl/functions/v1/stripe-checkout",
                method = "POST",
                accessToken = accessToken,
                jsonBody = payload
            )
            val obj = json.decodeFromString<JsonObject>(responseBody)
            val checkoutUrl = obj["url"]?.jsonPrimitive?.contentOrNull?.trim()
            if (checkoutUrl.isNullOrBlank()) {
                val err = extractJsonError(obj) ?: "Stripe checkout session URL was not returned."
                throw IllegalStateException(err)
            }
            checkoutUrl
        }
    }

    override suspend fun createStripePortalUrl(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = Supabase.url.trimEnd('/')
            val payload = buildJsonObject {
                put("returnUrl", BillingProducts.WEB_PORTAL_RETURN_URL)
            }.toString()

            val responseBody = executeHttp(
                url = "$baseUrl/functions/v1/stripe-portal",
                method = "POST",
                accessToken = accessToken,
                jsonBody = payload
            )
            val obj = json.decodeFromString<JsonObject>(responseBody)
            val portalUrl = obj["url"]?.jsonPrimitive?.contentOrNull?.trim()
            if (portalUrl.isNullOrBlank()) {
                val err = extractJsonError(obj) ?: "Stripe customer portal URL was not returned."
                throw IllegalStateException(err)
            }
            portalUrl
        }
    }

    override suspend fun verifyCheckoutSession(
        accessToken: String,
        sessionId: String
    ): Result<CheckoutVerificationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = Supabase.url.trimEnd('/')
            val payload = buildJsonObject {
                put("action", "verify_session")
                put("sessionId", sessionId.trim())
            }.toString()

            val responseBody = executeHttp(
                url = "$baseUrl/functions/v1/stripe-checkout",
                method = "POST",
                accessToken = accessToken,
                jsonBody = payload
            )
            val obj = json.decodeFromString<JsonObject>(responseBody)
            val success = obj["success"]?.jsonPrimitive?.booleanOrNull == true
            val licenseKey = obj["licenseKey"]?.jsonPrimitive?.contentOrNull
            val currentPeriodEnd = obj["currentPeriodEnd"]?.jsonPrimitive?.contentOrNull
            val message = obj["message"]?.jsonPrimitive?.contentOrNull ?: extractJsonError(obj)
            CheckoutVerificationResult(
                success = success,
                licenseKey = licenseKey,
                currentPeriodEnd = currentPeriodEnd,
                message = message
            )
        }
    }

    override suspend fun verifyGooglePlayPurchase(
        accessToken: String,
        purchaseToken: String,
        productId: String,
        packageName: String
    ): Result<PlayVerificationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = Supabase.url.trimEnd('/')
            val payload = buildJsonObject {
                put("purchaseToken", purchaseToken.trim())
                put("productId", productId.trim())
                put("packageName", packageName.trim())
            }.toString()

            val responseBody = executeHttp(
                url = "$baseUrl/functions/v1/verify-google-play",
                method = "POST",
                accessToken = accessToken,
                jsonBody = payload
            )
            val obj = json.decodeFromString<JsonObject>(responseBody)
            PlayVerificationResult(
                ok = obj["ok"]?.jsonPrimitive?.booleanOrNull == true,
                productKey = obj["productKey"]?.jsonPrimitive?.contentOrNull,
                status = obj["status"]?.jsonPrimitive?.contentOrNull,
                currentPeriodEnd = obj["currentPeriodEnd"]?.jsonPrimitive?.contentOrNull,
                cancelAtPeriodEnd = obj["cancelAtPeriodEnd"]?.jsonPrimitive?.booleanOrNull == true,
                licenseKey = obj["licenseKey"]?.jsonPrimitive?.contentOrNull,
                message = extractJsonError(obj)
            )
        }
    }

    private fun executeHttp(
        url: String,
        method: String,
        accessToken: String,
        jsonBody: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("apikey", Supabase.apiKey)
            setRequestProperty("Authorization", "Bearer ${accessToken.trim()}")
            setRequestProperty("Accept", "application/json")
            for ((k, v) in extraHeaders) {
                setRequestProperty(k, v)
            }
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }

        try {
            if (jsonBody != null) {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(jsonBody)
                    writer.flush()
                }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bodyText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val parsedErr = runCatching {
                    val obj = json.decodeFromString<JsonObject>(bodyText)
                    extractJsonError(obj)
                }.getOrNull()
                throw IllegalStateException(parsedErr ?: "HTTP $code from billing service")
            }
            return bodyText
        } finally {
            connection.disconnect()
        }
    }

    private fun extractJsonError(obj: JsonObject): String? {
        return obj["error"]?.jsonPrimitive?.contentOrNull
            ?: obj["message"]?.jsonPrimitive?.contentOrNull
    }
}
