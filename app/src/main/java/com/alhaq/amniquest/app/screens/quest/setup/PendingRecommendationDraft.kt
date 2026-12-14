package com.alhaq.amniquest.app.screens.quest.setup

import com.alhaq.amniquest.backed.repositories.AccountabilityRecommendationDto
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.DayOfWeek

/**
 * In-memory single-use handoff for pre-filling Quest Setup from an accepted
 * Group Quest Recommendation without passing untrusted parameters through nav routes.
 */
object PendingRecommendationDraft {
    private val allowedIntegrations = setOf(
        BaseIntegrationId.DEEP_FOCUS,
        BaseIntegrationId.SWIFT_MARK,
        BaseIntegrationId.AI_SNAP,
        BaseIntegrationId.WRITING_REFLECTION,
        BaseIntegrationId.HEALTH_CONNECT,
        BaseIntegrationId.AMNI_SHIELD
    )

    @Volatile
    var draftQuest: CommonQuestInfo? = null
        private set

    @Volatile
    var recommendationId: String? = null
        private set

    fun stage(rec: AccountabilityRecommendationDto): BaseIntegrationId? {
        val integration = runCatching { BaseIntegrationId.valueOf(rec.integration_id) }.getOrNull()
        if (integration == null || integration !in allowedIntegrations) {
            return null
        }

        val cleanTitle = rec.title
            .filter { ch -> ch != '<' && ch != '>' && ch.code >= 0x20 && ch.code != 0x7F }
            .trim()
            .take(48)
        if (cleanTitle.length < 2) {
            return null
        }

        val days = rec.days_of_week
            .mapNotNull { runCatching { DayOfWeek.valueOf(it.trim().uppercase()) }.getOrNull() }
            .toSet()
            .ifEmpty { DayOfWeek.entries.toSet() }

        val startMin = rec.start_minute_of_day?.takeIf { it in 0..1439 }
        val endMin = rec.end_minute_of_day?.takeIf { it in 1..1440 }
        val focusMins = rec.focus_duration_minutes.coerceIn(0, 240)

        draftQuest = CommonQuestInfo(
            title = cleanTitle,
            integration_id = integration,
            selected_days = days,
            instructions = "",
            startMinuteOfDay = startMin,
            endMinuteOfDay = endMin,
            focusDurationMinutes = focusMins
        )
        recommendationId = rec.id
        return integration
    }

    fun consumeIfMatches(integrationId: BaseIntegrationId): Pair<CommonQuestInfo, String?>? {
        val staged = draftQuest ?: return null
        if (staged.integration_id != integrationId) return null
        val recId = recommendationId
        draftQuest = null
        recommendationId = null
        return staged to recId
    }

    fun clear() {
        draftQuest = null
        recommendationId = null
    }
}
