package com.alhaq.amniquest.billing

/**
 * Canonical product, SKU, and storefront constants for AmniQuest Cloud & Community.
 * Core local features remain free forever; cloud sync and Community Hub are gated
 * strictly by recurring monthly/yearly subscriptions (no lifetime cloud tier).
 */
object BillingProducts {
    const val PRODUCT_KEY_AMNIQUEST_CLOUD = "amniquest_cloud"

    // Google Play Console subscription product IDs
    const val PLAY_MONTHLY_ID = "amniquest_cloud_monthly"
    const val PLAY_YEARLY_ID = "amniquest_cloud_yearly"

    // Canonical Stripe billing intervals
    const val INTERVAL_MONTH = "month"
    const val INTERVAL_YEAR = "year"

    // Display prices
    const val DISPLAY_PRICE_MONTHLY = "$2.99/mo"
    const val DISPLAY_PRICE_YEARLY = "$24.99/yr"

    // F-Droid and direct Web storefront only (never linked inside Google Play binary)
    const val WEB_STOREFRONT_URL = "https://alhaq.uk/amniquest"
    const val WEB_PORTAL_RETURN_URL = "https://alhaq.uk/amniquest"

    fun intervalForProductId(productId: String): String {
        val normalized = productId.trim().lowercase()
        return when {
            normalized == PLAY_YEARLY_ID ||
                normalized == INTERVAL_YEAR ||
                normalized == "yearly" ||
                normalized == "annual" -> INTERVAL_YEAR
            else -> INTERVAL_MONTH
        }
    }
}
