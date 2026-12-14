package com.alhaq.amniquest.app.screens.community

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alhaq.amniquest.backed.repositories.AccountabilityGroupDto
import com.alhaq.amniquest.backed.repositories.AccountabilityMemberDto
import com.alhaq.amniquest.backed.repositories.CommunityDashboardSnapshot
import com.alhaq.amniquest.backed.repositories.CommunityRepository
import com.alhaq.amniquest.backed.repositories.OfficialCircleDto
import com.alhaq.amniquest.backed.repositories.PresetNudgeCode
import com.alhaq.amniquest.backed.repositories.ProfileAvatarManager
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.billing.BillingManager
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.utils.PinVerifyResult
import com.alhaq.amniquest.core.utils.SupervisionManager
import com.alhaq.amniquest.core.utils.SupervisionState
import com.alhaq.amniquest.data.AccountabilityGroupCache
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.CommonQuestInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CommunityHubUiState(
    val isLoading: Boolean = false,
    val isAccountSignedIn: Boolean = false,
    val hasCloudAccess: Boolean = false,
    val entitlementLoading: Boolean = false,
    val isSignedInAndSynced: Boolean = false,
    val isOnlineAndReady: Boolean = false,
    val isOfficialCirclesReady: Boolean = false,
    val supervision: SupervisionState = SupervisionState(
        ageGateCompleted = false,
        isUnderConsentAge = false,
        isSupervised = false,
        allowUsernameInvites = false,
        communityGuidelinesAccepted = false,
        hasPinConfigured = false,
        isLockedOut = false,
        lockoutRemainingSeconds = 0L,
        globalCommunityNotificationsMuted = false,
        allowOfficialCircles = true
    ),
    val cachedGroups: List<AccountabilityGroupCache> = emptyList(),
    val localQuests: List<CommonQuestInfo> = emptyList(),
    val dashboard: CommunityDashboardSnapshot? = null,
    val officialCircles: List<OfficialCircleDto> = emptyList(),
    val generatedInviteCodeByGroup: Map<String, String> = emptyMap(),
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class CommunityHubViewModel @Inject constructor(
    application: Application,
    private val communityRepository: CommunityRepository,
    private val userRepository: UserRepository,
    private val questRepository: QuestRepository,
    private val billingManager: BillingManager
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        CommunityHubUiState(
            supervision = SupervisionManager.getState(application)
        )
    )
    val uiState: StateFlow<CommunityHubUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            var lastAccess = billingManager.entitlementState.value.hasCloudAccess
            billingManager.entitlementState.collect { ent ->
                val changed = ent.hasCloudAccess != lastAccess
                lastAccess = ent.hasCloudAccess
                _uiState.value = _uiState.value.copy(
                    hasCloudAccess = ent.hasCloudAccess,
                    entitlementLoading = ent.isLoading
                )
                if (changed && ent.hasCloudAccess) {
                    refreshAll()
                }
            }
        }
        refreshAll()
    }

    fun refreshEntitlementStatus() {
        billingManager.refreshPurchases()
    }

    fun refreshAll() {
        val ctx = getApplication<Application>()
        val sup = SupervisionManager.getState(ctx)
        val accountSignedIn = !userRepository.userInfo.isAnonymous
        val ent = billingManager.entitlementState.value
        val signedInAndSynced = accountSignedIn && userRepository.isCloudSyncEnabled()
        val ready = ent.hasCloudAccess && communityRepository.isCloudCommunityReady(ctx)
        val officialReady = ent.hasCloudAccess && communityRepository.isOfficialCirclesCloudReady(ctx)

        viewModelScope.launch {
            val cached = communityRepository.getCachedGroups()
            val quests = runCatching {
                questRepository.getAllQuests().first()
                    .filter { !it.is_destroyed && it.integration_id != BaseIntegrationId.EXTERNAL_INTEGRATION }
            }.getOrDefault(emptyList())

            _uiState.value = _uiState.value.copy(
                supervision = sup,
                isAccountSignedIn = accountSignedIn,
                hasCloudAccess = ent.hasCloudAccess,
                entitlementLoading = ent.isLoading,
                isSignedInAndSynced = signedInAndSynced,
                isOnlineAndReady = ready,
                isOfficialCirclesReady = officialReady,
                cachedGroups = cached,
                localQuests = quests,
                officialCircles = if (sup.allowOfficialCircles) _uiState.value.officialCircles else emptyList()
            )
            if (!ent.hasCloudAccess || (!ready && !officialReady) || !sup.communityGuidelinesAccepted) {
                return@launch
            }
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            communityRepository.flushPendingOutbox(ctx)

            var latestError: Throwable? = null
            val officialResult = if (officialReady) {
                communityRepository.fetchOfficialCircles(ctx)
            } else {
                Result.success(emptyList())
            }
            officialResult.onFailure { latestError = it }

            val snapshotResult = if (ready) {
                communityRepository.fetchDashboard(ctx)
            } else {
                null
            }
            snapshotResult?.onFailure { latestError = it }

            val updatedCache = communityRepository.getCachedGroups()
            val nextOfficial = officialResult.getOrNull()
                ?: if (sup.allowOfficialCircles) _uiState.value.officialCircles else emptyList()
            val nextDashboard = if (ready) {
                snapshotResult?.getOrNull() ?: _uiState.value.dashboard
            } else {
                null
            }

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                dashboard = nextDashboard,
                officialCircles = nextOfficial,
                cachedGroups = updatedCache,
                errorMessage = latestError?.let { err ->
                    ProfileAvatarManager.sanitizeProfileError(err)
                        .ifBlank { "Unable to refresh Community Hub" }
                }
            )
        }
    }

    fun acceptCommunityGuidelines() {
        val ctx = getApplication<Application>()
        SupervisionManager.store(ctx).setCommunityGuidelinesAccepted(true)
        refreshAll()
    }

    fun enableSupervisedMode(pin: String): Boolean {
        val ctx = getApplication<Application>()
        val clean = pin.trim()
        if (clean.length != 6 || !clean.all { it.isDigit() }) {
            _uiState.value = _uiState.value.copy(errorMessage = "Supervision PIN must be 6 digits.")
            return false
        }
        val store = SupervisionManager.store(ctx)
        store.setSupervised(true, newPin = clean)
        viewModelScope.launch {
            val userId = Supabase.awaitSession()
            if (!userId.isNullOrBlank() && !userRepository.userInfo.isAnonymous && userRepository.isCloudSyncEnabled()) {
                runCatching {
                    Supabase.supabase.postgrest["profiles"].update({
                        set("is_supervised", true)
                        set("allow_username_invites", false)
                    }) { filter { eq("id", userId) } }
                }
            }
            _uiState.value = _uiState.value.copy(
                feedbackMessage = "Supervised Mode enabled.",
                errorMessage = null
            )
            refreshAll()
        }
        return true
    }

    fun unlockSupervisedMode(pin: String): Boolean {
        val ctx = getApplication<Application>()
        val store = SupervisionManager.store(ctx)
        return when (val res = store.verifyPin(pin)) {
            PinVerifyResult.Verified -> {
                if (store.getState().isUnderConsentAge) {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Cloud Community Hub remains disabled under age 16."
                    )
                    false
                } else {
                    store.setSupervised(false)
                    viewModelScope.launch {
                        val userId = Supabase.awaitSession()
                        if (!userId.isNullOrBlank()) {
                            runCatching {
                                Supabase.supabase.postgrest["profiles"].update({
                                    set("is_supervised", false)
                                }) { filter { eq("id", userId) } }
                            }
                        }
                        _uiState.value = _uiState.value.copy(
                            feedbackMessage = "Supervision lock lifted for this device.",
                            errorMessage = null
                        )
                        refreshAll()
                    }
                    true
                }
            }
            is PinVerifyResult.InvalidPin -> {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Incorrect PIN (${res.remainingAttempts} attempt(s) remaining)."
                )
                false
            }
            is PinVerifyResult.LockedOut -> {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Too many PIN attempts. Locked for ${res.remainingSeconds}s."
                )
                false
            }
            PinVerifyResult.NotConfigured -> {
                store.setSupervised(false)
                refreshAll()
                true
            }
        }
    }

    fun setGlobalNotificationsMuted(muted: Boolean) {
        val ctx = getApplication<Application>()
        SupervisionManager.store(ctx).setGlobalCommunityNotificationsMuted(muted)
        _uiState.value = _uiState.value.copy(
            supervision = SupervisionManager.getState(ctx),
            feedbackMessage = if (muted) {
                "Phone notifications muted globally. Nudges still appear inside Community Hub."
            } else {
                "Global Community Hub notifications enabled."
            }
        )
    }

    fun setAllowOfficialCircles(allowed: Boolean, pin: String? = null): Boolean {
        val ctx = getApplication<Application>()
        val store = SupervisionManager.store(ctx)
        val current = store.getState()
        if ((current.isSupervised || current.isUnderConsentAge) && current.hasPinConfigured) {
            when (val res = store.verifyPin(pin.orEmpty())) {
                PinVerifyResult.Verified, PinVerifyResult.NotConfigured -> Unit
                is PinVerifyResult.InvalidPin -> {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Incorrect PIN (${res.remainingAttempts} attempt(s) remaining)."
                    )
                    return false
                }
                is PinVerifyResult.LockedOut -> {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Too many PIN attempts. Locked for ${res.remainingSeconds}s."
                    )
                    return false
                }
            }
        }

        store.setAllowOfficialCircles(allowed)
        viewModelScope.launch {
            if (!allowed) {
                communityRepository.clearOfficialCachedGroups()
            }
            _uiState.value = _uiState.value.copy(
                supervision = store.getState(),
                feedbackMessage = if (allowed) {
                    "Official Topic Circles enabled."
                } else {
                    "Official Topic Circles hidden on this device."
                },
                errorMessage = null
            )
            refreshAll()
        }
        return true
    }

    fun joinOfficialCircle(circleId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.joinOfficialCircle(circleId)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = "Joined Official Topic Circle. Link a quest during setup to count daily check-ins."
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not join official circle" }
                    )
                }
        }
    }

    fun leaveOfficialCircle(circleId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.leaveOfficialCircle(circleId)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = "Left Official Topic Circle."
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not leave official circle" }
                    )
                }
        }
    }

    fun setAllowUsernameInvites(allowed: Boolean) {
        val ctx = getApplication<Application>()
        val store = SupervisionManager.store(ctx)
        store.setAllowUsernameInvites(allowed)
        val updatedState = store.getState()
        _uiState.value = _uiState.value.copy(supervision = updatedState)
        if (communityRepository.isCloudCommunityReady(ctx)) {
            viewModelScope.launch {
                communityRepository.syncAllowUsernameInvitesRemote(updatedState.allowUsernameInvites)
                    .onSuccess {
                        _uiState.value = _uiState.value.copy(
                            feedbackMessage = if (updatedState.allowUsernameInvites) {
                                "Partners can now invite you by @username."
                            } else {
                                "Username invites disabled."
                            }
                        )
                    }
                    .onFailure { err ->
                        _uiState.value = _uiState.value.copy(
                            errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                                .ifBlank { "Saved locally; cloud update failed." }
                        )
                    }
            }
        }
    }

    fun createGroup(name: String, maxMembers: Int = 12) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.createGroup(name, maxMembers)
                .onSuccess { (groupId, code) ->
                    val codes = _uiState.value.generatedInviteCodeByGroup.toMutableMap()
                    if (code.isNotBlank()) codes[groupId] = code
                    _uiState.value = _uiState.value.copy(
                        generatedInviteCodeByGroup = codes,
                        feedbackMessage = "Group created. One-time invite code: $code"
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Failed to create group" }
                    )
                }
        }
    }

    fun renameGroup(groupId: String, newName: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.renameGroup(groupId, newName)
                .onSuccess { clean ->
                    _uiState.value = _uiState.value.copy(feedbackMessage = "Group renamed to $clean.")
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not rename group" }
                    )
                }
        }
    }

    fun rotateInviteCode(groupId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.rotateInviteCode(groupId)
                .onSuccess { code ->
                    val codes = _uiState.value.generatedInviteCodeByGroup.toMutableMap()
                    codes[groupId] = code
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        generatedInviteCodeByGroup = codes,
                        feedbackMessage = "New 7-day invite code: $code"
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Failed to generate invite code" }
                    )
                }
        }
    }

    fun joinByInviteCode(code: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.requestJoinByInviteCode(code)
                .onSuccess { msg ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        feedbackMessage = msg
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not request to join group" }
                    )
                }
        }
    }

    fun inviteByUsername(groupId: String, username: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.inviteByUsername(groupId, username)
                .onSuccess { msg ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        feedbackMessage = msg
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not invite user" }
                    )
                }
        }
    }

    fun reviewRequest(requestId: String, approved: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            communityRepository.reviewRequest(requestId, approved)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = if (approved) "Approved." else "Declined."
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Failed to process request" }
                    )
                }
        }
    }

    fun recommendQuest(groupId: String, quest: CommonQuestInfo, note: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, feedbackMessage = null)
            val startMin = quest.startMinuteOfDay ?: (quest.time_range.getOrElse(0) { 0 } * 60)
            val endMin = quest.endMinuteOfDay ?: (quest.time_range.getOrElse(1) { 24 } * 60)
            communityRepository.recommendQuestToGroup(
                groupId = groupId,
                title = quest.title,
                integrationId = quest.integration_id.name,
                daysOfWeek = quest.selected_days.map { it.name },
                startMinute = startMin.takeIf { it in 0..1439 },
                endMinute = endMin.takeIf { it in 1..1440 },
                focusMinutes = quest.focusDurationMinutes,
                note = note
            ).onSuccess {
                _uiState.value = _uiState.value.copy(
                    feedbackMessage = "Recommended \"${quest.title}\" to the group."
                )
                refreshAll()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                        .ifBlank { "Could not recommend quest" }
                )
            }
        }
    }

    fun ignoreRecommendation(recId: String) {
        val currentUserId = _uiState.value.dashboard?.currentUserId ?: return
        viewModelScope.launch {
            communityRepository.setRecommendationDecision(recId, currentUserId, "ignored")
                .onSuccess {
                    _uiState.value = _uiState.value.copy(feedbackMessage = "Recommendation ignored.")
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not ignore recommendation" }
                    )
                }
        }
    }

    fun markRecommendationAdded(recId: String) {
        val currentUserId = _uiState.value.dashboard?.currentUserId ?: return
        viewModelScope.launch {
            communityRepository.setRecommendationDecision(recId, currentUserId, "added")
            refreshAll()
        }
    }

    fun sendPresetNudge(groupId: String, recipientId: String, nudge: PresetNudgeCode) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(errorMessage = null, feedbackMessage = null)
            communityRepository.sendPresetNudge(groupId, recipientId, nudge)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = "Sent nudge: ${nudge.label}"
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not send nudge" }
                    )
                }
        }
    }

    fun toggleMuteNudges(groupId: String, muted: Boolean) {
        val currentUserId = _uiState.value.dashboard?.currentUserId ?: return
        viewModelScope.launch {
            communityRepository.setGroupNudgesMuted(groupId, currentUserId, muted)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = if (muted) {
                            "Group phone notifications muted. Nudges still appear inside Community Hub."
                        } else {
                            "Group notifications unmuted."
                        }
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Failed to update mute preference" }
                    )
                }
        }
    }

    fun leaveGroup(groupId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            communityRepository.leaveGroup(groupId)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = "Left accountability group."
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Could not leave group" }
                    )
                }
        }
    }

    fun blockUser(targetUserId: String) {
        val currentUserId = _uiState.value.dashboard?.currentUserId ?: return
        viewModelScope.launch {
            communityRepository.blockUser(currentUserId, targetUserId)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = "User blocked. Their nudges and recommendations are now hidden."
                    )
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Failed to block user" }
                    )
                }
        }
    }

    fun unblockUser(targetUserId: String) {
        val currentUserId = _uiState.value.dashboard?.currentUserId ?: return
        viewModelScope.launch {
            communityRepository.unblockUser(currentUserId, targetUserId)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(feedbackMessage = "User unblocked.")
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Failed to unblock user" }
                    )
                }
        }
    }

    fun submitReport(
        groupId: String?,
        reportedUserId: String?,
        targetType: String,
        reason: String
    ) {
        val currentUserId = _uiState.value.dashboard?.currentUserId ?: return
        viewModelScope.launch {
            communityRepository.submitReport(currentUserId, groupId, reportedUserId, targetType, reason)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(feedbackMessage = "Report submitted for review.")
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = ProfileAvatarManager.sanitizeProfileError(err)
                            .ifBlank { "Failed to submit report" }
                    )
                }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(feedbackMessage = null, errorMessage = null)
    }

    fun resolveMemberName(group: AccountabilityGroupDto?, userId: String): String {
        val members: List<AccountabilityMemberDto> =
            if (group != null) _uiState.value.dashboard?.membersByGroup?.get(group.id).orEmpty()
            else _uiState.value.dashboard?.membersByGroup?.values?.flatten().orEmpty()
        return members.firstOrNull { it.user_id == userId }?.display_username?.let { "@$it" }
            ?: "Partner"
    }
}
