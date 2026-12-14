package com.alhaq.amniquest.backed.repositories

import android.content.Context
import android.util.Log
import com.alhaq.amniquest.auth.UsernameValidator
import com.alhaq.amniquest.backed.isOnline
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.utils.SupervisionManager
import com.alhaq.amniquest.data.AccountabilityGroupCache
import com.alhaq.amniquest.data.CommunityDao
import com.alhaq.amniquest.data.PendingCheckinOutbox
import com.alhaq.amniquest.data.QuestGroupLink
import com.alhaq.amniquest.data.UserInfo
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fixed encouragement nudge codes allowed by Supabase accountability_nudges constraint.
 * No free-text messages or live chat are permitted.
 */
enum class PresetNudgeCode(val code: String, val label: String) {
    KEEP_GOING("KEEP_GOING", "Keep going today!"),
    GREAT_STREAK("GREAT_STREAK", "Great streak!"),
    REMINDER_TODAY("REMINDER_TODAY", "Friendly check-in reminder"),
    PROUD_OF_YOU("PROUD_OF_YOU", "Proud of your consistency!"),
    LETS_FINISH_STRONG("LETS_FINISH_STRONG", "Let's finish strong today!");

    companion object {
        fun labelFor(code: String): String =
            entries.firstOrNull { it.code == code }?.label ?: "Encouragement nudge"
    }
}

@Serializable
data class AccountabilityGroupDto(
    val id: String,
    val name: String,
    val max_members: Int = 12,
    val created_by: String = "",
    val invite_expires_at: String = ""
)

@Serializable
data class AccountabilityMemberDto(
    val group_id: String,
    val user_id: String,
    val role: String,
    val status: String,
    val display_username: String,
    val pending_username: String? = null,
    val nudges_muted: Boolean = false
)

@Serializable
data class AccountabilityCheckinDto(
    val id: String = "",
    val client_event_id: String,
    val group_id: String,
    val user_id: String,
    val quest_id: String,
    val quest_label: String,
    val status: String,
    val streak: Int,
    val checkin_date: String,
    val completed_at: String = ""
)

@Serializable
data class AccountabilityNudgeDto(
    val id: String = "",
    val group_id: String,
    val sender_id: String,
    val recipient_id: String,
    val nudge_code: String,
    val created_at: String = ""
)

@Serializable
data class AccountabilityRequestDto(
    val id: String,
    val group_id: String,
    val requester_user_id: String,
    val target_user_id: String,
    val request_type: String,
    val payload: JsonObject = buildJsonObject {},
    val status: String,
    val created_at: String = ""
)

@Serializable
data class AccountabilityBlockDto(
    val blocker_id: String,
    val blocked_id: String
)

@Serializable
data class AccountabilityRecommendationDto(
    val id: String = "",
    val group_id: String,
    val sender_id: String,
    val title: String,
    val integration_id: String,
    val days_of_week: List<String> = emptyList(),
    val start_minute_of_day: Int? = null,
    val end_minute_of_day: Int? = null,
    val focus_duration_minutes: Int = 0,
    val note: String = "",
    val created_at: String = ""
)

@Serializable
data class AccountabilityRecommendationStateDto(
    val recommendation_id: String,
    val user_id: String,
    val decision: String
)

@Serializable
data class BlockedUserDto(
    val user_id: String,
    val username: String
)

@Serializable
data class OfficialCircleRecommendationDto(
    val id: String = "",
    val title: String = "",
    val integration_id: String = "DEEP_FOCUS",
    val days_of_week: List<String> = emptyList(),
    val start_minute_of_day: Int? = null,
    val end_minute_of_day: Int? = null,
    val focus_duration_minutes: Int = 0,
    val note: String = ""
)

@Serializable
data class OfficialCircleDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "Focus",
    val is_joined: Boolean = false,
    val member_count: Int = 0,
    val checkins_today: Int = 0,
    val checked_in_today: Boolean = false,
    val recommendations: List<OfficialCircleRecommendationDto> = emptyList()
)

data class CommunityNotificationSummary(
    val unseenNudgeCount: Int,
    val unseenRecommendationCount: Int,
    val pendingInvitationCount: Int,
    val latestNudgeAt: String?,
    val latestRecAt: String?
)

data class CommunityDashboardSnapshot(
    val currentUserId: String,
    val groups: List<AccountabilityGroupDto>,
    val groupsById: Map<String, AccountabilityGroupDto>,
    val membersByGroup: Map<String, List<AccountabilityMemberDto>>,
    val recentCheckins: List<AccountabilityCheckinDto>,
    val receivedNudges: List<AccountabilityNudgeDto>,
    val pendingInvitations: List<AccountabilityRequestDto>,
    val pendingRequests: List<AccountabilityRequestDto>,
    val recommendations: List<AccountabilityRecommendationDto>,
    val blockedUserIds: Set<String>,
    val blockedUsers: List<BlockedUserDto>
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CommunityRepositoryEntryPoint {
    fun communityRepository(): CommunityRepository
}

@Singleton
class CommunityRepository @Inject constructor(
    private val communityDao: CommunityDao,
    private val userRepository: UserRepository
) {
    companion object {
        const val OFFICIAL_CIRCLE_ID_PREFIX = "official:"
        const val ROLE_OFFICIAL_CIRCLE = "official_circle"
        private val jsonParser = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }

    fun observeCachedGroups(): Flow<List<AccountabilityGroupCache>> =
        communityDao.observeCachedGroups()

    suspend fun getCachedGroups(): List<AccountabilityGroupCache> =
        communityDao.getCachedGroups()

    suspend fun getLinksForQuest(questId: String): List<QuestGroupLink> =
        communityDao.getLinksForQuest(questId)

    suspend fun setQuestGroupLink(
        questId: String,
        groupId: String,
        sharedLabel: String,
        enabled: Boolean
    ) {
        val cleanLabel = sharedLabel.trim().take(48).ifBlank { "Daily Quest" }
        if (enabled) {
            communityDao.upsertQuestGroupLink(
                QuestGroupLink(
                    questId = questId,
                    groupId = groupId,
                    sharedLabel = cleanLabel,
                    shareEnabled = true,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        } else {
            communityDao.deleteQuestGroupLink(questId, groupId)
        }
    }

    /**
     * Strict offline-first & supervision gate: returns true only when signed in,
     * cloud sync is enabled, device is not under-age/supervised, and network is up.
     */
    fun isCloudCommunityReady(context: Context): Boolean {
        if (userRepository.userInfo.isAnonymous) return false
        if (!userRepository.isCloudSyncEnabled()) return false
        if (SupervisionManager.isCloudCommunityBlocked(context)) return false
        return context.isOnline()
    }

    fun isAccountSignedInAndSynced(context: Context): Boolean {
        if (userRepository.userInfo.isAnonymous) return false
        if (!userRepository.isCloudSyncEnabled()) return false
        if (SupervisionManager.isCloudCommunityBlocked(context)) return false
        return true
    }

    fun isOfficialCirclesAccountReady(context: Context): Boolean {
        if (userRepository.userInfo.isAnonymous) return false
        if (!userRepository.isCloudSyncEnabled()) return false
        return SupervisionManager.getState(context).allowOfficialCircles
    }

    fun isOfficialCirclesCloudReady(context: Context): Boolean {
        return isOfficialCirclesAccountReady(context) && context.isOnline()
    }

    suspend fun enqueueCheckinsForQuest(
        context: Context,
        questId: String,
        fallbackLabel: String,
        status: String,
        streak: Int,
        checkinDate: String
    ): Int {
        val privateAllowed = isAccountSignedInAndSynced(context)
        val officialAllowed = isOfficialCirclesAccountReady(context)
        if (!privateAllowed && !officialAllowed) return 0
        val links = communityDao.getEnabledLinksForQuest(questId)
        if (links.isEmpty()) return 0

        val isSupervised = SupervisionManager.getState(context).isSupervised
        var enqueued = 0
        links.forEach { link ->
            val isOfficial = link.groupId.startsWith(OFFICIAL_CIRCLE_ID_PREFIX)
            if (isOfficial) {
                if (officialAllowed && status == "completed") {
                    communityDao.enqueueOutbox(
                        PendingCheckinOutbox(
                            clientEventId = UUID.randomUUID().toString(),
                            groupId = link.groupId,
                            questId = questId,
                            questLabel = "Official Circle",
                            status = status,
                            streak = 0,
                            checkinDate = checkinDate
                        )
                    )
                    enqueued++
                }
            } else if (privateAllowed) {
                val safeLabel = (if (isSupervised) link.sharedLabel else fallbackLabel.ifBlank { link.sharedLabel })
                    .trim()
                    .take(48)
                    .ifBlank { "Daily Habit" }
                communityDao.enqueueOutbox(
                    PendingCheckinOutbox(
                        clientEventId = UUID.randomUUID().toString(),
                        groupId = link.groupId,
                        questId = questId,
                        questLabel = safeLabel,
                        status = status,
                        streak = streak.coerceAtLeast(0),
                        checkinDate = checkinDate
                    )
                )
                enqueued++
            }
        }
        return enqueued
    }

    suspend fun flushPendingOutbox(context: Context): Int {
        val privateReady = isCloudCommunityReady(context)
        val officialReady = isOfficialCirclesCloudReady(context)
        if (!privateReady && !officialReady) return 0
        val userId = Supabase.awaitSession() ?: return 0
        communityDao.pruneFailedOutbox()
        val pending = communityDao.getPendingOutbox()
        if (pending.isEmpty()) return 0

        var uploaded = 0
        for (item in pending) {
            val isOfficial = item.groupId.startsWith(OFFICIAL_CIRCLE_ID_PREFIX)
            if (isOfficial && !officialReady) continue
            if (!isOfficial && !privateReady) continue
            try {
                if (isOfficial) {
                    val circleId = item.groupId.removePrefix(OFFICIAL_CIRCLE_ID_PREFIX)
                    val res = Supabase.supabase.postgrest.rpc(
                        function = "record_official_circle_checkin",
                        parameters = buildJsonObject {
                            put("p_circle_id", circleId)
                            put("p_checkin_date", item.checkinDate)
                        }
                    ).decodeAs<JsonObject>()
                    if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
                        val errMsg = res["error"]?.jsonPrimitive?.content ?: "Official circle check-in failed"
                        if (errMsg.contains("Join", ignoreCase = true) ||
                            errMsg.contains("outside allowed window", ignoreCase = true)
                        ) {
                            communityDao.deleteOutboxItem(item.clientEventId)
                            continue
                        }
                        throw IllegalStateException(errMsg)
                    }
                    communityDao.deleteOutboxItem(item.clientEventId)
                    uploaded++
                } else {
                    val payload = AccountabilityCheckinDto(
                        client_event_id = item.clientEventId,
                        group_id = item.groupId,
                        user_id = userId,
                        quest_id = item.questId,
                        quest_label = item.questLabel.take(48),
                        status = item.status,
                        streak = item.streak.coerceAtLeast(0),
                        checkin_date = item.checkinDate
                    )
                    Supabase.supabase.from("accountability_checkins").upsert(
                        payload
                    ) {
                        onConflict = "user_id,quest_id,group_id,checkin_date"
                    }
                    communityDao.deleteOutboxItem(item.clientEventId)
                    uploaded++
                }
            } catch (e: Exception) {
                Log.w("CommunityRepository", "Outbox upload failed for ${item.clientEventId}: ${e.message}")
                communityDao.incrementOutboxAttempt(item.clientEventId)
            }
        }
        return uploaded
    }

    suspend fun fetchDashboard(context: Context): Result<CommunityDashboardSnapshot> {
        if (!isCloudCommunityReady(context)) {
            return Result.failure(IllegalStateException("Cloud Community Hub is unavailable offline or in supervised mode."))
        }
        return runCatching {
            val userId = Supabase.awaitSession()
                ?: Supabase.supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("Please sign in to sync your Community Hub.")

            val allGroups = Supabase.supabase.from("accountability_groups")
                .select()
                .decodeList<AccountabilityGroupDto>()
            val groupsById = allGroups.associateBy { it.id }

            val members = if (allGroups.isEmpty()) emptyList() else {
                Supabase.supabase.from("accountability_members")
                    .select()
                    .decodeList<AccountabilityMemberDto>()
            }

            val myActiveGroupIds = members
                .filter { it.user_id == userId && it.status == "active" }
                .map { it.group_id }
                .toSet()
            val activeGroups = allGroups.filter { it.id in myActiveGroupIds }

            val blocks = Supabase.supabase.from("accountability_blocks")
                .select {
                    filter { eq("blocker_id", userId) }
                }
                .decodeList<AccountabilityBlockDto>()
            val blockedIds = blocks.map { it.blocked_id }.toSet()

            val blockedUsers = runCatching {
                Supabase.supabase.postgrest.rpc("list_my_blocked_users")
                    .decodeAs<JsonArray>()
                    .mapNotNull { el ->
                        val obj = el as? JsonObject ?: return@mapNotNull null
                        val uid = obj["user_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val uname = obj["username"]?.jsonPrimitive?.content ?: "user"
                        BlockedUserDto(user_id = uid, username = uname)
                    }
            }.getOrDefault(emptyList())

            val checkins = if (activeGroups.isEmpty()) emptyList() else {
                Supabase.supabase.from("accountability_checkins")
                    .select {
                        order("completed_at", Order.DESCENDING)
                        limit(40)
                    }
                    .decodeList<AccountabilityCheckinDto>()
                    .filter { it.group_id in myActiveGroupIds && it.user_id !in blockedIds }
            }

            val nudges = if (activeGroups.isEmpty()) emptyList() else {
                Supabase.supabase.from("accountability_nudges")
                    .select {
                        filter { eq("recipient_id", userId) }
                        order("created_at", Order.DESCENDING)
                        limit(25)
                    }
                    .decodeList<AccountabilityNudgeDto>()
                    .filter { it.group_id in myActiveGroupIds && it.sender_id !in blockedIds }
            }

            val allRequests = if (allGroups.isEmpty()) emptyList() else {
                Supabase.supabase.from("accountability_requests")
                    .select {
                        filter { eq("status", "pending") }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<AccountabilityRequestDto>()
                    .filter { it.requester_user_id !in blockedIds && it.target_user_id !in blockedIds }
            }

            val pendingInvitations = allRequests.filter { req ->
                req.request_type == "join_request" &&
                    req.target_user_id == userId &&
                    req.payload["invited_by_owner"]?.jsonPrimitive?.booleanOrNull == true
            }
            val pendingInvitationIds = pendingInvitations.map { it.id }.toSet()
            val pendingRequests = allRequests.filter { it.id !in pendingInvitationIds }

            val recommendations = if (activeGroups.isEmpty()) emptyList() else {
                val rawRecs = Supabase.supabase.from("accountability_recommendations")
                    .select {
                        order("created_at", Order.DESCENDING)
                        limit(30)
                    }
                    .decodeList<AccountabilityRecommendationDto>()
                    .filter { it.group_id in myActiveGroupIds && it.sender_id !in blockedIds }

                val handledIds = Supabase.supabase.from("accountability_recommendation_states")
                    .select {
                        filter { eq("user_id", userId) }
                    }
                    .decodeList<AccountabilityRecommendationStateDto>()
                    .filter { it.decision == "added" || it.decision == "ignored" }
                    .map { it.recommendation_id }
                    .toSet()

                rawRecs.filterNot { it.id in handledIds }
            }

            val membersByGroup = members
                .filter { it.status == "active" && it.group_id in myActiveGroupIds }
                .groupBy { it.group_id }

            // Refresh Room offline cache with active groups only
            val now = System.currentTimeMillis()
            val cacheRows = activeGroups.mapNotNull { g ->
                val activeMembers = membersByGroup[g.id].orEmpty()
                val me = activeMembers.firstOrNull { it.user_id == userId } ?: return@mapNotNull null
                AccountabilityGroupCache(
                    id = g.id,
                    name = g.name,
                    myRole = me.role,
                    memberCount = activeMembers.size,
                    nudgesMuted = me.nudges_muted,
                    updatedAtMs = now
                )
            }
            communityDao.clearPrivateCachedGroups()
            if (cacheRows.isNotEmpty()) {
                communityDao.upsertCachedGroups(cacheRows)
            }

            CommunityDashboardSnapshot(
                currentUserId = userId,
                groups = activeGroups,
                groupsById = groupsById,
                membersByGroup = membersByGroup,
                recentCheckins = checkins,
                receivedNudges = nudges,
                pendingInvitations = pendingInvitations,
                pendingRequests = pendingRequests,
                recommendations = recommendations,
                blockedUserIds = blockedIds,
                blockedUsers = blockedUsers
            )
        }
    }

    suspend fun createGroup(name: String, maxMembers: Int = 12): Result<Pair<String, String>> =
        runCatching {
            ensureCloudProfileExists()
            val res = Supabase.supabase.postgrest.rpc(
                function = "create_accountability_group",
                parameters = buildJsonObject {
                    put("p_name", name.trim())
                    put("p_max_members", maxMembers)
                }
            ).decodeAs<JsonObject>()
            val ok = res["ok"]?.jsonPrimitive?.booleanOrNull == true
            if (!ok) throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not create group")
            val groupId = res["group_id"]?.jsonPrimitive?.content.orEmpty()
            val inviteCode = res["invite_code"]?.jsonPrimitive?.content.orEmpty()
            groupId to inviteCode
        }

    suspend fun rotateInviteCode(groupId: String): Result<String> =
        runCatching {
            val res = Supabase.supabase.postgrest.rpc(
                function = "rotate_group_invite_code",
                parameters = buildJsonObject { put("p_group_id", groupId) }
            ).decodeAs<JsonObject>()
            if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
                throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not rotate invite code")
            }
            res["invite_code"]?.jsonPrimitive?.content.orEmpty()
        }

    suspend fun requestJoinByInviteCode(code: String): Result<String> =
        runCatching {
            ensureCloudProfileExists()
            val res = Supabase.supabase.postgrest.rpc(
                function = "request_join_by_invite_code",
                parameters = buildJsonObject { put("p_invite_code", code.trim()) }
            ).decodeAs<JsonObject>()
            if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
                throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not request to join group")
            }
            res["message"]?.jsonPrimitive?.content ?: "Join request submitted for owner approval."
        }

    suspend fun inviteByUsername(groupId: String, username: String): Result<String> =
        runCatching {
            val clean = username.trim().removePrefix("@").lowercase()
            val lookup = Supabase.supabase.postgrest.rpc(
                function = "lookup_invitable_username",
                parameters = buildJsonObject { put("p_username", clean) }
            ).decodeAs<JsonObject>()
            if (lookup["invitable"]?.jsonPrimitive?.booleanOrNull != true) {
                throw IllegalStateException("No opt-in partner found for @$clean.")
            }
            val res = Supabase.supabase.postgrest.rpc(
                function = "invite_by_username",
                parameters = buildJsonObject {
                    put("p_group_id", groupId)
                    put("p_username", clean)
                }
            ).decodeAs<JsonObject>()
            if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
                throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not invite @$clean")
            }
            "Joined group or invite applied for @$clean."
        }

    suspend fun reviewRequest(requestId: String, approved: Boolean): Result<Unit> =
        runCatching {
            val res = Supabase.supabase.postgrest.rpc(
                function = "review_accountability_request",
                parameters = buildJsonObject {
                    put("p_request_id", requestId)
                    put("p_decision", if (approved) "approved" else "rejected")
                }
            ).decodeAs<JsonObject>()
            if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
                throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not review request")
            }
        }

    suspend fun sendPresetNudge(
        groupId: String,
        recipientId: String,
        nudge: PresetNudgeCode
    ): Result<Unit> = runCatching {
        val res = Supabase.supabase.postgrest.rpc(
            function = "send_preset_nudge",
            parameters = buildJsonObject {
                put("p_group_id", groupId)
                put("p_recipient_id", recipientId)
                put("p_nudge_code", nudge.code)
            }
        ).decodeAs<JsonObject>()
        if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
            throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not send nudge")
        }
    }

    suspend fun setGroupNudgesMuted(groupId: String, userId: String, muted: Boolean): Result<Unit> =
        runCatching {
            Supabase.supabase.from("accountability_members").update({
                set("nudges_muted", muted)
            }) {
                filter {
                    eq("group_id", groupId)
                    eq("user_id", userId)
                }
            }
        }

    suspend fun leaveGroup(groupId: String): Result<Unit> = runCatching {
        val res = Supabase.supabase.postgrest.rpc(
            function = "leave_accountability_group",
            parameters = buildJsonObject { put("p_group_id", groupId) }
        ).decodeAs<JsonObject>()
        if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
            throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not leave group")
        }
        communityDao.deleteLinksForGroup(groupId)
    }

    suspend fun blockUser(currentUserId: String, targetUserId: String): Result<Unit> = runCatching {
        Supabase.supabase.from("accountability_blocks").upsert(
            AccountabilityBlockDto(
                blocker_id = currentUserId,
                blocked_id = targetUserId
            )
        )
    }

    suspend fun unblockUser(currentUserId: String, targetUserId: String): Result<Unit> = runCatching {
        Supabase.supabase.from("accountability_blocks").delete {
            filter {
                eq("blocker_id", currentUserId)
                eq("blocked_id", targetUserId)
            }
        }
    }

    suspend fun submitReport(
        reporterId: String,
        groupId: String?,
        reportedUserId: String?,
        targetType: String,
        reason: String
    ): Result<Unit> = runCatching {
        Supabase.supabase.from("accountability_reports").insert(
            buildJsonObject {
                put("reporter_id", reporterId)
                if (groupId != null) put("group_id", groupId)
                if (reportedUserId != null) put("reported_user_id", reportedUserId)
                put("target_type", targetType)
                put("reason", reason.trim().take(240))
            }
        )
    }

    suspend fun fetchOfficialCircles(context: Context): Result<List<OfficialCircleDto>> {
        if (!isOfficialCirclesCloudReady(context)) {
            return Result.failure(IllegalStateException("Official Topic Circles are unavailable offline or disabled."))
        }
        return runCatching {
            Supabase.awaitSession()
                ?: Supabase.supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("Please sign in to view Official Topic Circles.")

            val raw = Supabase.supabase.postgrest.rpc(
                function = "list_official_circles",
                parameters = buildJsonObject {
                    put("p_local_date", LocalDate.now().toString())
                }
            ).decodeAs<JsonArray>()

            val circles = jsonParser.decodeFromJsonElement<List<OfficialCircleDto>>(raw)
            val now = System.currentTimeMillis()
            val joinedRows = circles
                .filter { it.is_joined }
                .map { circle ->
                    AccountabilityGroupCache(
                        id = "$OFFICIAL_CIRCLE_ID_PREFIX${circle.id}",
                        name = circle.name,
                        myRole = ROLE_OFFICIAL_CIRCLE,
                        memberCount = circle.member_count,
                        nudgesMuted = true,
                        updatedAtMs = now
                    )
                }
            communityDao.clearOfficialCachedGroups()
            if (joinedRows.isNotEmpty()) {
                communityDao.upsertCachedGroups(joinedRows)
            }
            circles
        }
    }

    suspend fun joinOfficialCircle(circleId: String): Result<Unit> = runCatching {
        val res = Supabase.supabase.postgrest.rpc(
            function = "join_official_circle",
            parameters = buildJsonObject { put("p_circle_id", circleId) }
        ).decodeAs<JsonObject>()
        if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
            throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not join official circle")
        }
    }

    suspend fun leaveOfficialCircle(circleId: String): Result<Unit> = runCatching {
        val res = Supabase.supabase.postgrest.rpc(
            function = "leave_official_circle",
            parameters = buildJsonObject { put("p_circle_id", circleId) }
        ).decodeAs<JsonObject>()
        if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
            throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not leave official circle")
        }
        communityDao.deleteLinksForGroup("$OFFICIAL_CIRCLE_ID_PREFIX$circleId")
    }

    suspend fun clearOfficialCachedGroups() {
        communityDao.clearOfficialCachedGroups()
    }

    suspend fun clearLocalCache() {
        communityDao.clearOutbox()
        communityDao.clearQuestGroupLinks()
        communityDao.clearCachedGroups()
    }

    suspend fun recommendQuestToGroup(
        groupId: String,
        title: String,
        integrationId: String,
        daysOfWeek: List<String>,
        startMinute: Int?,
        endMinute: Int?,
        focusMinutes: Int,
        note: String
    ): Result<String> = runCatching {
        val cleanTitle = sanitizePlainText(title, maxLen = 48)
        require(cleanTitle.length >= 2) { "Quest title must be at least 2 characters." }
        val cleanNote = sanitizePlainText(note, maxLen = 120)

        val res = Supabase.supabase.postgrest.rpc(
            function = "recommend_quest_to_group",
            parameters = buildJsonObject {
                put("p_group_id", groupId)
                put("p_title", cleanTitle)
                put("p_integration_id", integrationId)
                put("p_days_of_week", buildJsonArray { daysOfWeek.forEach { add(it) } })
                if (startMinute != null) put("p_start_minute", startMinute) else put("p_start_minute", null as Int?)
                if (endMinute != null) put("p_end_minute", endMinute) else put("p_end_minute", null as Int?)
                put("p_focus_minutes", focusMinutes.coerceIn(0, 240))
                put("p_note", cleanNote)
            }
        ).decodeAs<JsonObject>()
        if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
            throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not recommend quest")
        }
        res["recommendation_id"]?.jsonPrimitive?.content.orEmpty()
    }

    suspend fun setRecommendationDecision(
        recommendationId: String,
        currentUserId: String,
        decision: String
    ): Result<Unit> = runCatching {
        require(decision == "added" || decision == "ignored") { "Invalid recommendation decision" }
        Supabase.supabase.from("accountability_recommendation_states").upsert(
            AccountabilityRecommendationStateDto(
                recommendation_id = recommendationId,
                user_id = currentUserId,
                decision = decision
            )
        )
    }

    suspend fun renameGroup(groupId: String, newName: String): Result<String> = runCatching {
        val cleanName = sanitizePlainText(newName, maxLen = 48)
        require(cleanName.length >= 2) { "Group name must be 2 to 48 characters." }
        val res = Supabase.supabase.postgrest.rpc(
            function = "rename_accountability_group",
            parameters = buildJsonObject {
                put("p_group_id", groupId)
                put("p_name", cleanName)
            }
        ).decodeAs<JsonObject>()
        if (res["ok"]?.jsonPrimitive?.booleanOrNull != true) {
            throw IllegalStateException(res["error"]?.jsonPrimitive?.content ?: "Could not rename group")
        }
        res["name"]?.jsonPrimitive?.content ?: cleanName
    }

    suspend fun syncAllowUsernameInvitesRemote(allowed: Boolean): Result<Unit> = runCatching {
        val userId = Supabase.awaitSession()
            ?: Supabase.supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in first.")
        Supabase.supabase.postgrest["profiles"].update({
            set("allow_username_invites", allowed)
        }) {
            filter { eq("id", userId) }
        }
    }

    suspend fun pollUnseenNotifications(
        context: Context,
        lastSeenNudgeIso: String?,
        lastSeenRecIso: String?
    ): Result<CommunityNotificationSummary> {
        if (!isCloudCommunityReady(context)) {
            return Result.failure(IllegalStateException("Cloud Community Hub unavailable"))
        }
        return runCatching {
            val userId = Supabase.awaitSession()
                ?: Supabase.supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("No active session")

            val myMemberships = Supabase.supabase.from("accountability_members")
                .select { filter { eq("user_id", userId) } }
                .decodeList<AccountabilityMemberDto>()

            val unmutedActiveGroupIds = myMemberships
                .filter { it.status == "active" && !it.nudges_muted }
                .map { it.group_id }
                .toSet()

            val blockedIds = Supabase.supabase.from("accountability_blocks")
                .select { filter { eq("blocker_id", userId) } }
                .decodeList<AccountabilityBlockDto>()
                .map { it.blocked_id }
                .toSet()

            val nudges = if (unmutedActiveGroupIds.isEmpty()) emptyList() else {
                Supabase.supabase.from("accountability_nudges")
                    .select {
                        filter { eq("recipient_id", userId) }
                        order("created_at", Order.DESCENDING)
                        limit(25)
                    }
                    .decodeList<AccountabilityNudgeDto>()
                    .filter { it.group_id in unmutedActiveGroupIds && it.sender_id !in blockedIds }
            }

            val recs = if (unmutedActiveGroupIds.isEmpty()) emptyList() else {
                val handledIds = Supabase.supabase.from("accountability_recommendation_states")
                    .select { filter { eq("user_id", userId) } }
                    .decodeList<AccountabilityRecommendationStateDto>()
                    .filter { it.decision == "added" || it.decision == "ignored" }
                    .map { it.recommendation_id }
                    .toSet()

                Supabase.supabase.from("accountability_recommendations")
                    .select {
                        order("created_at", Order.DESCENDING)
                        limit(25)
                    }
                    .decodeList<AccountabilityRecommendationDto>()
                    .filter {
                        it.group_id in unmutedActiveGroupIds &&
                            it.sender_id != userId &&
                            it.sender_id !in blockedIds &&
                            it.id !in handledIds
                    }
            }

            val pendingInvites = Supabase.supabase.from("accountability_requests")
                .select {
                    filter {
                        eq("target_user_id", userId)
                        eq("status", "pending")
                    }
                }
                .decodeList<AccountabilityRequestDto>()
                .filter {
                    it.request_type == "join_request" &&
                        it.payload["invited_by_owner"]?.jsonPrimitive?.booleanOrNull == true &&
                        it.requester_user_id !in blockedIds
                }

            val unseenNudges = nudges.count { isNewerIso(it.created_at, lastSeenNudgeIso) }
            val unseenRecs = recs.count { isNewerIso(it.created_at, lastSeenRecIso) }

            CommunityNotificationSummary(
                unseenNudgeCount = unseenNudges,
                unseenRecommendationCount = unseenRecs,
                pendingInvitationCount = pendingInvites.size,
                latestNudgeAt = nudges.firstOrNull()?.created_at?.ifBlank { null },
                latestRecAt = recs.firstOrNull()?.created_at?.ifBlank { null }
            )
        }
    }

    private fun isNewerIso(candidate: String, baseline: String?): Boolean {
        if (candidate.isBlank()) return false
        if (baseline.isNullOrBlank()) return true
        return runCatching {
            Instant.parse(candidate).isAfter(Instant.parse(baseline))
        }.getOrDefault(candidate > baseline)
    }

    private fun sanitizePlainText(input: String, maxLen: Int): String {
        val sb = StringBuilder(minOf(input.length, maxLen))
        for (ch in input) {
            if (ch == '<' || ch == '>' || ch.code < 0x20 || ch.code == 0x7F) continue
            sb.append(ch)
            if (sb.length >= maxLen) break
        }
        return sb.toString().trim()
    }

    /**
     * Ensures the currently signed-in Supabase user has a valid row in `amniquest.profiles`
     * before invoking group RPCs. Prevents false "Please set a valid username" errors when a
     * signed-in account has a valid local profile not yet synced to the server.
     */
    private suspend fun ensureCloudProfileExists() {
        val userId = Supabase.awaitSession()
            ?: Supabase.supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in to your cloud account first.")

        val remote = Supabase.supabase.from("profiles")
            .select {
                filter { eq("id", userId) }
            }
            .decodeSingleOrNull<UserInfo>()

        if (remote != null) {
            val normalizedRemote = UsernameValidator.normalize(remote.username)
            if (UsernameValidator.validate(normalizedRemote) == null) {
                if (userRepository.userInfo.id != userId || userRepository.userInfo.username != normalizedRemote) {
                    userRepository.setUserInfoFromRemote(
                        remote.copy(id = userId, isAnonymous = false, needsSync = false)
                    )
                }
                return
            }
        }

        val local = userRepository.userInfo
        val candidateUsername = UsernameValidator.normalize(local.username)
        if (UsernameValidator.validate(candidateUsername) != null) {
            throw IllegalStateException("Please set a valid username in Profile -> Setup Profile before using groups.")
        }

        val payload = local.copy(
            id = userId,
            username = candidateUsername,
            isAnonymous = false,
            needsSync = false,
            last_updated = System.currentTimeMillis()
        )

        try {
            Supabase.supabase.postgrest["profiles"].upsert(payload)
            userRepository.setUserInfoFromRemote(payload)
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            if (msg.contains("23505") || msg.contains("duplicate") || msg.contains("unique")) {
                throw IllegalStateException(
                    "Username '@$candidateUsername' is already claimed by another account. Open Setup Profile to choose a unique username for this signed-in account."
                )
            }
            throw IllegalStateException(ProfileAvatarManager.sanitizeProfileError(e), e)
        }
    }
}
