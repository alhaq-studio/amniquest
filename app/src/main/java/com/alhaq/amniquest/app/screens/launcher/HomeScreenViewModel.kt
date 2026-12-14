package com.alhaq.amniquest.app.screens.launcher

import android.app.Application
import android.content.Context.MODE_PRIVATE
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.until
import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.app.screens.game.handleStreakFreezers
import com.alhaq.amniquest.app.screens.game.rewardUserForQuestCompl
import com.alhaq.amniquest.app.screens.game.showStreakUpDialog
import com.alhaq.amniquest.backed.repositories.CommunityRepositoryEntryPoint
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.backed.triggerCommunitySync
import dagger.hilt.android.EntryPointAccessors
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.core.utils.scheduleDailyNotification
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.CustomizationInfo
import com.alhaq.amniquest.data.StatsInfo
import com.alhaq.amniquest.homeWidgets
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.getCurrentDay
import com.alhaq.amniquest.core.core.utils.getCurrentTime12Hr
import com.alhaq.amniquest.core.core.utils.getCurrentTime24Hr
import java.util.UUID
import javax.inject.Inject
import kotlin.time.ExperimentalTime
import kotlin.time.toKotlinInstant

@OptIn(ExperimentalTime::class)
@HiltViewModel
class HomeScreenViewModel @Inject constructor(
    application: Application,
    private val questRepository: QuestRepository,
    private val statsRepository: StatsRepository,
    private val userRepository: UserRepository,
) : AndroidViewModel(application) {

    val coins = userRepository.coinsState
    val currentStreak = userRepository.currentStreakState

    val questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    val completedQuests = MutableStateFlow<List<String>>(emptyList())
    val remainingTodayCount = MutableStateFlow(0)

    val shortcuts = mutableStateListOf<String>()
    val tempShortcuts = mutableStateListOf<String>()

    private val _time = mutableStateOf(
        if (userRepository.customizationInfoState.value.is24Hr) getCurrentTime24Hr() else getCurrentTime12Hr()
    )
    val time = _time

    private val shortcutsSp =
        application.applicationContext.getSharedPreferences("shortcuts", MODE_PRIVATE)


    val showDonationsDialog = MutableStateFlow(false)
    val donationSp = application.getSharedPreferences("shows", MODE_PRIVATE)

    val customizationInfo = mutableStateOf(userRepository.customizationInfoState.value)

    init {
        runCatching {
            scheduleDailyNotification(application, 9, 0)
        }.onFailure { e ->
            Log.e("HomeScreenViewModel", "Failed to schedule daily notification: ${e.message}", e)
        }
        viewModelScope.launch {
            questRepository.getAllQuests().collect { rawQuests ->
                applyTodayQuests(rawQuests)
            }
        }
        viewModelScope.launch {
            loadSavedConfigs()
            // Keep updating time every minute
            while (true) {
                reloadTime()
                val delayMillis = 60_000 - (System.currentTimeMillis() % 60_000)
                delay(delayMillis)
            }
        }
        viewModelScope.launch {
            userRepository.customizationInfoState.collect { info ->
                customizationInfo.value = info
                reloadTime()
            }
        }
        val daysBeforeDonation = 3

        val createdOn: kotlin.time.Instant = userRepository.userInfo.created_on.toKotlinInstant()
        val now = kotlin.time.Clock.System.now()

        val createdDate = createdOn.toLocalDateTime(TimeZone.UTC).date
        val today = now.toLocalDateTime(TimeZone.UTC).date

        val daysSinceCreation = createdDate.until(today, DateTimeUnit.DAY)

        if (daysSinceCreation >= daysBeforeDonation) {
            showDonationsDialog.value = !donationSp.contains("shown")
        }

    }

    init {
        getFCMToken {
            if (it != null && !userRepository.userInfo.fcm_tokens.contains(it)) {
                userRepository.saveFcmToken(it)
            }
        }
    }

    private fun loadSavedConfigs() {
        // Load shortcuts
        shortcuts.addAll(shortcutsSp.getStringSet("shortcuts", setOf())?.toList() ?: listOf())
        tempShortcuts.addAll(shortcuts)

    }

    fun toggleTimeCLock() {
        val nextIs24Hr = !userRepository.customizationInfoState.value.is24Hr
        userRepository.setIs24Hr(nextIs24Hr)
        customizationInfo.value = userRepository.customizationInfoState.value
        reloadTime()
    }

    private fun reloadTime() {
        val is24Hr = userRepository.customizationInfoState.value.is24Hr
        _time.value = if (is24Hr) {
            getCurrentTime24Hr()
        } else {
            getCurrentTime12Hr()
        }
    }

    fun getHomeWidget(): @Composable ((Modifier) -> Unit)? {
        return homeWidgets[customizationInfo.value.equippedWidget]
    }

    fun updateCustomizationInfo(info: CustomizationInfo) {
        val copied = info.deepCopy()
        userRepository.userInfo.customization_info = copied.deepCopy()
        userRepository.saveUserInfo()
        customizationInfo.value = copied
        reloadTime()
    }

    private fun applyTodayQuests(rawQuests: List<CommonQuestInfo>) {
        val today = getCurrentDay()
        val todayDate = getCurrentDate()

        val filtered = rawQuests.filter { quest ->
            !quest.is_destroyed &&
                    quest.selected_days.any { it == today }
        }

        val completedIds = filtered
            .filter { quest ->
                quest.last_completed_on == todayDate
            }
            .map { it.id }

        val merged = QuestHelper.sortQuestsBySchedule(filtered, completedIds.toSet())
        val completedCount = completedIds.size

        if (completedCount == filtered.size && filtered.isNotEmpty()) {
            if (userRepository.continueStreak()) {
                showStreakUpDialog()
            }
        }

        questList.value = merged.take(4)
        remainingTodayCount.value = (merged.size - 4).coerceAtLeast(0)
        completedQuests.value = completedIds

        Log.d("quests", questList.value.toString())
    }

    suspend fun filterQuests() {
        Log.d("HomeScreenViewModel", "quest list state changed")
        applyTodayQuests(questRepository.getAllQuests().first())
    }

    fun quickCompleteSwiftMark(quest: CommonQuestInfo) {
        val todayDate = getCurrentDate()
        if (quest.last_completed_on == todayDate) return
        val updated = quest.copy(
            last_completed_on = todayDate,
            synced = false,
            last_updated = System.currentTimeMillis()
        )
        viewModelScope.launch {
            questRepository.upsertQuest(updated)
            statsRepository.upsertStats(
                StatsInfo(
                    id = UUID.randomUUID().toString(),
                    quest_id = updated.id,
                    user_id = userRepository.getUserId()
                )
            )
            rewardUserForQuestCompl(updated)
            runCatching {
                val appCtx = getApplication<Application>()
                val communityRepo = EntryPointAccessors.fromApplication(
                    appCtx,
                    CommunityRepositoryEntryPoint::class.java
                ).communityRepository()
                val queued = communityRepo.enqueueCheckinsForQuest(
                    context = appCtx,
                    questId = updated.id,
                    fallbackLabel = updated.title,
                    status = "completed",
                    streak = userRepository.userInfo.streak.currentStreak,
                    checkinDate = todayDate
                )
                if (queued > 0) {
                    triggerCommunitySync(appCtx)
                }
            }
        }
    }

    fun handleCheckStreakFailure() {
        if (userRepository.userInfo.streak.currentStreak != 0) {
            val daysSince = userRepository.checkIfStreakFailed()
            if (daysSince != null) {
                handleStreakFreezers(userRepository.tryUsingStreakFreezers(daysSince))
            }

        }
    }

    fun saveShortcuts() {
        shortcutsSp.edit(commit = true) {
            putStringSet("shortcuts", tempShortcuts.toSet())
        }
        shortcuts.clear()
        shortcuts.addAll(tempShortcuts)
    }

    fun hideDonationDialog() {
        showDonationsDialog.value = false
        donationSp.edit(commit = true) { putBoolean("shown", true) }
    }

    fun getFCMToken(onTokenReceived: (String?) -> Unit) {
        val pushProvider: PushProvider =
            if (!BuildConfig.IS_FDROID) {
                com.alhaq.amniquest.push.PlayPushProvider()
            } else {
                com.alhaq.amniquest.push.FdroidPushProvider()
            }
        pushProvider.getFCMToken { onTokenReceived(it) }
    }
}
interface PushProvider {
    fun getFCMToken(onTokenReceived: (String?) -> Unit)
}
