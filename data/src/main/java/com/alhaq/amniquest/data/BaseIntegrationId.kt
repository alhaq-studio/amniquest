package com.alhaq.amniquest.data

import kotlinx.serialization.Serializable

/**
IMPORTANT: MAKE SURE TO CHANGE VALUES at [com.alhaq.amniquest.data.IntegrationId] AS WEll
 */
@Serializable
enum class BaseIntegrationId(
) {
    DEEP_FOCUS,
    HEALTH_CONNECT,
    SWIFT_MARK,
    WRITING_REFLECTION,
    AI_SNAP,
    EXTERNAL_INTEGRATION,
    AMNI_SHIELD
}