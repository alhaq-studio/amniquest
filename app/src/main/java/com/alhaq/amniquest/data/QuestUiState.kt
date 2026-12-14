package com.alhaq.amniquest.data

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/**
 * Holds [CommonQuestInfo] as a Compose state object during creation/editing.
 */
@Stable
class QuestInfoState(
    initialTitle: String = "",
    initialInstructions: String = "",
    initialReward: Int = 5,
    initialIntegrationId: BaseIntegrationId = BaseIntegrationId.DEEP_FOCUS,
    initialSelectedDays: Set<DayOfWeek> = emptySet(),
    initialAutoDestruct: String = "9999-12-31",
    initialTimeRange: List<Int> = listOf(0, 24),
    isHardLock: Boolean = false,
    initialStartMinuteOfDay: Int? = null,
    initialEndMinuteOfDay: Int? = null,
    initialDailyWindowShiftMinutes: Int = 0,
    initialTargetStartMinuteOfDay: Int? = null,
    initialBlockScope: String = "DISTRACTIONS_ONLY",
    initialCustomBlockedPackages: Set<String> = emptySet(),
    initialFocusDurationMinutes: Int = 0,
    initialFocusDailyDeltaMinutes: Int = 0,
    initialFocusTargetMinutes: Int = 0,
    initialAutoCompleteOnWindowEnd: Boolean = false
) {
    var id = UUID.randomUUID().toString()
    var title by mutableStateOf(initialTitle)
    var reward by mutableIntStateOf(initialReward)
    var integrationId by mutableStateOf(initialIntegrationId)
    var selectedDays by mutableStateOf(initialSelectedDays)
    var instructions by mutableStateOf(initialInstructions)
    var initialAutoDestruct by mutableStateOf(initialAutoDestruct)
    var initialTimeRange by mutableStateOf(initialTimeRange)
    var isHardLock by mutableStateOf(isHardLock)

    var startMinuteOfDay by mutableStateOf(initialStartMinuteOfDay)
    var endMinuteOfDay by mutableStateOf(initialEndMinuteOfDay)
    var dailyWindowShiftMinutes by mutableIntStateOf(initialDailyWindowShiftMinutes)
    var targetStartMinuteOfDay by mutableStateOf(initialTargetStartMinuteOfDay)
    var blockScope by mutableStateOf(initialBlockScope)
    var customBlockedPackages by mutableStateOf(initialCustomBlockedPackages)
    var focusDurationMinutes by mutableIntStateOf(initialFocusDurationMinutes)
    var focusDailyDeltaMinutes by mutableIntStateOf(initialFocusDailyDeltaMinutes)
    var focusTargetMinutes by mutableIntStateOf(initialFocusTargetMinutes)
    var autoCompleteOnWindowEnd by mutableStateOf(initialAutoCompleteOnWindowEnd)

    fun effectiveStartMinute(): Int = startMinuteOfDay ?: (initialTimeRange.getOrElse(0) { 0 } * 60)
    fun effectiveEndMinute(): Int = endMinuteOfDay ?: (initialTimeRange.getOrElse(1) { 24 } * 60)

    inline fun <reified T : Any> toBaseQuest(questInfo: T? = null) = CommonQuestInfo(
        id = id,
        title = title,
        reward = reward,
        integration_id = integrationId,
        selected_days = selectedDays,
        auto_destruct = initialAutoDestruct,
        time_range = listOf(
            (effectiveStartMinute() / 60).coerceIn(0, 23),
            ((effectiveEndMinute() + 59) / 60).coerceIn(1, 24)
        ),
        instructions = instructions,
        quest_json = if (questInfo != null) json.encodeToString(questInfo) else "",
        isHardLock = isHardLock,
        startMinuteOfDay = startMinuteOfDay,
        endMinuteOfDay = endMinuteOfDay,
        dailyWindowShiftMinutes = dailyWindowShiftMinutes,
        targetStartMinuteOfDay = targetStartMinuteOfDay,
        blockScope = blockScope,
        customBlockedPackages = customBlockedPackages,
        focusDurationMinutes = focusDurationMinutes,
        focusDailyDeltaMinutes = focusDailyDeltaMinutes,
        focusTargetMinutes = focusTargetMinutes,
        autoCompleteOnWindowEnd = autoCompleteOnWindowEnd
    )

    fun fromBaseQuest(commonQuestInfo: CommonQuestInfo) {
        id = commonQuestInfo.id
        title = commonQuestInfo.title
        reward = commonQuestInfo.reward
        integrationId = commonQuestInfo.integration_id
        selectedDays = commonQuestInfo.selected_days
        initialAutoDestruct = commonQuestInfo.auto_destruct
        instructions = commonQuestInfo.instructions
        initialTimeRange = commonQuestInfo.time_range
        isHardLock = commonQuestInfo.isHardLock
        startMinuteOfDay = commonQuestInfo.startMinuteOfDay
        endMinuteOfDay = commonQuestInfo.endMinuteOfDay
        dailyWindowShiftMinutes = commonQuestInfo.dailyWindowShiftMinutes
        targetStartMinuteOfDay = commonQuestInfo.targetStartMinuteOfDay
        blockScope = commonQuestInfo.blockScope
        customBlockedPackages = commonQuestInfo.customBlockedPackages
        focusDurationMinutes = commonQuestInfo.focusDurationMinutes
        focusDailyDeltaMinutes = commonQuestInfo.focusDailyDeltaMinutes
        focusTargetMinutes = commonQuestInfo.focusTargetMinutes
        autoCompleteOnWindowEnd = commonQuestInfo.autoCompleteOnWindowEnd
    }
}
