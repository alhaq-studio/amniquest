package com.alhaq.amniquest.app.screens.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTokens
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.app.screens.quest.setup.PendingRecommendationDraft
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.backed.repositories.AccountabilityGroupDto
import com.alhaq.amniquest.backed.repositories.AccountabilityMemberDto
import com.alhaq.amniquest.backed.repositories.AccountabilityRecommendationDto
import com.alhaq.amniquest.backed.repositories.CommunityRepository
import com.alhaq.amniquest.backed.repositories.OfficialCircleDto
import com.alhaq.amniquest.backed.repositories.OfficialCircleRecommendationDto
import com.alhaq.amniquest.backed.repositories.PresetNudgeCode
import com.alhaq.amniquest.core.core.utils.readableMinuteRange
import com.alhaq.amniquest.data.CommonQuestInfo
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs

@Composable
fun CommunityHubScreen(
    navController: NavController,
    viewModel: CommunityHubViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val is24Hr = LocalIs24HrClock.current

    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showJoinGroupDialog by remember { mutableStateOf(false) }
    var showCommunitySettingsDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) }
    var editDialogGroup by remember { mutableStateOf<AccountabilityGroupDto?>(null) }
    var recommendDialogGroup by remember { mutableStateOf<AccountabilityGroupDto?>(null) }
    var showInviteUsernameDialogForGroup by remember { mutableStateOf<AccountabilityGroupDto?>(null) }
    var showNudgePickerForTarget by remember { mutableStateOf<Pair<String, AccountabilityMemberDto>?>(null) }
    var showReportDialog by remember { mutableStateOf<Triple<String?, String?, String>?>(null) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showSetupPinDialog by remember { mutableStateOf(false) }
    var pendingOfficialCirclesToggle by remember { mutableStateOf<Boolean?>(null) }

    val navigateBackHome: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!navController.popBackStack()) {
            navController.navigate(RootRoute.HomeScreen.route) {
                launchSingleTop = true
            }
        }
    }

    BackHandler(onBack = navigateBackHome)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var dragX = 0f
                var dragY = 0f
                var handled = false
                detectDragGestures(
                    onDragStart = { dragX = 0f; dragY = 0f; handled = false },
                    onDragEnd = { dragX = 0f; dragY = 0f; handled = false },
                    onDragCancel = { dragX = 0f; dragY = 0f; handled = false },
                    onDrag = { change, amount ->
                        dragX += amount.x
                        dragY += amount.y
                        if (!handled && abs(dragX) > abs(dragY) && dragX < -28f) {
                            handled = true
                            change.consume()
                            navigateBackHome()
                        }
                    }
                )
            },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = "Community Hub",
                onBack = navigateBackHome,
                actions = {
                    if (uiState.isAccountSignedIn && uiState.hasCloudAccess && uiState.isSignedInAndSynced) {
                        IconButton(onClick = { showCommunitySettingsDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Community Settings")
                        }
                    }
                    if (uiState.hasCloudAccess &&
                        (uiState.isOnlineAndReady || uiState.isOfficialCirclesReady) &&
                        uiState.supervision.communityGuidelinesAccepted
                    ) {
                        IconButton(onClick = { viewModel.refreshAll() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Community Hub")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(AmniTokens.ScreenHorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(AmniTokens.SectionSpacing)
            ) {
                uiState.feedbackMessage?.let { msg ->
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = msg,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.clearMessages() }) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }

                uiState.errorMessage?.let { err ->
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (err.contains("username", ignoreCase = true) ||
                                        err.contains("Setup Profile", ignoreCase = true)
                                    ) {
                                        TextButton(onClick = {
                                            viewModel.clearMessages()
                                            navController.navigate(RootRoute.SetupProfile.route)
                                        }) {
                                            Text("Setup Profile")
                                        }
                                    }
                                    TextButton(onClick = { viewModel.clearMessages() }) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                }

                // Guard 1: Offline / Anonymous
                if (!uiState.isAccountSignedIn) {
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                    Text(
                                        text = "Invite-Only & Official Circles",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "AmniQuest stays offline-first by default. Sign in with your Al-Haq Studio account and activate Cloud & Community Pass to join official topic circles or private invite-only accountability groups.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AmniPrimaryButton(
                                        text = "Account / Sign In",
                                        onClick = { navController.navigate(RootRoute.UserInfo.route) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { navController.navigate(RootRoute.SettingsScreen.route) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Settings")
                                    }
                                }
                            }
                        }
                    }
                    return@LazyColumn
                }

                // Guard 1.5: AmniQuest Cloud & Community Subscription Gate
                if (!uiState.hasCloudAccess) {
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                    Text(
                                        text = "Cloud & Community Pass Required",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Private Accountability Circles, Official Topic Circles, check-in sharing, and Cloud Sync require an active AmniQuest Cloud & Community subscription ($2.99/mo or $24.99/yr). All offline launcher, blocker, quest, and local backup features remain free forever.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AmniPrimaryButton(
                                        text = "View Plans",
                                        onClick = { navController.navigate(RootRoute.Store.route) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        enabled = !uiState.entitlementLoading,
                                        onClick = { viewModel.refreshEntitlementStatus() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (uiState.entitlementLoading) "Refreshing..." else "Refresh Status")
                                    }
                                }
                            }
                        }
                    }
                    return@LazyColumn
                }

                // Guard 1.75: Cloud Sync Toggled Off in Settings
                if (!uiState.isSignedInAndSynced) {
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                    Text(
                                        text = "Cloud Sync is Turned Off",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Enable Cloud & Sync in Settings to participate in Official Topic Circles and Accountability Groups.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { navController.navigate(RootRoute.SettingsScreen.route) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open Settings")
                                }
                            }
                        }
                    }
                    return@LazyColumn
                }

                // Guard 2: First-use Community Guidelines
                if (!uiState.supervision.communityGuidelinesAccepted) {
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Accountability Guidelines",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Private groups are strictly invite-only with optional quest metadata, safe quest recommendations, and fixed encouragement nudges. Official Topic Circles show aggregate daily counts only with zero usernames or nudges. Live chat, DMs, photos, scripts, and personal journal reflections are never shared.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AmniPrimaryButton(
                                    text = "I Agree and Continue",
                                    icon = Icons.Default.Check,
                                    onClick = { viewModel.acceptCommunityGuidelines() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    return@LazyColumn
                }

                val showExploreTab = uiState.supervision.allowOfficialCircles
                val effectiveTab = if (showExploreTab) selectedTab.coerceIn(0, 1) else 0

                if (showExploreTab) {
                    item {
                        TabRow(selectedTabIndex = effectiveTab) {
                            Tab(
                                selected = effectiveTab == 0,
                                onClick = { selectedTab = 0 },
                                text = { Text("My Circles") }
                            )
                            Tab(
                                selected = effectiveTab == 1,
                                onClick = { selectedTab = 1 },
                                text = { Text("Explore") }
                            )
                        }
                    }
                }

                if (effectiveTab == 1) {
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Curated by Al-Haq Studio. Aggregate daily stats only - zero usernames, zero nudges, zero chat.",
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!uiState.isOfficialCirclesReady) {
                        item {
                            AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "You are offline. Reconnect to browse and join Official Topic Circles.",
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        return@LazyColumn
                    }
                    if (uiState.isLoading && uiState.officialCircles.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (uiState.officialCircles.isEmpty()) {
                        item {
                            AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No official topic circles are active right now.",
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(uiState.officialCircles, key = { "explore_${it.id}" }) { circle ->
                            OfficialCircleCard(
                                circle = circle,
                                is24Hr = is24Hr,
                                isBusy = uiState.isLoading,
                                onJoin = { viewModel.joinOfficialCircle(circle.id) },
                                onLeave = { viewModel.leaveOfficialCircle(circle.id) },
                                onAddRecommendedQuest = { rec ->
                                    val target = PendingRecommendationDraft.stage(rec.toRecommendationDto())
                                    if (target != null) {
                                        navController.navigate("${target.name}/ntg")
                                    }
                                }
                            )
                        }
                    }
                    return@LazyColumn
                }

                // My Circles Tab
                if (uiState.supervision.isCloudCommunityBlocked) {
                    item {
                        AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                    Text(
                                        text = if (uiState.supervision.isUnderConsentAge) {
                                            "Under-16 Private Groups Disabled"
                                        } else {
                                            "Supervised Mode Active"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (uiState.supervision.isUnderConsentAge) {
                                        "Private invite-only groups and usernames are disabled on this device. Curated Official Topic Circles remain available with aggregate stats only unless disabled in Community Settings."
                                    } else {
                                        "Private invite-only groups are locked by Supervision PIN. Official Topic Circles stay aggregate-only and can be toggled in Community Settings."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!uiState.supervision.isUnderConsentAge && uiState.supervision.hasPinConfigured) {
                                    OutlinedButton(onClick = { showUnlockDialog = true }) {
                                        Text("Unlock with Supervision PIN")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Action Row: Create / Join Private Group
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AmniPrimaryButton(
                                text = "Create Group",
                                icon = Icons.Default.Add,
                                onClick = { showCreateGroupDialog = true },
                                enabled = uiState.isOnlineAndReady && !uiState.isLoading,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { showJoinGroupDialog = true },
                                enabled = uiState.isOnlineAndReady && !uiState.isLoading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Join by Code")
                            }
                        }
                    }

                    if (!uiState.isOnlineAndReady) {
                        val cachedPrivate = uiState.cachedGroups.filter {
                            it.myRole != CommunityRepository.ROLE_OFFICIAL_CIRCLE
                        }
                        item {
                            AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "You are offline. Showing cached group summaries (${uiState.cachedGroups.size}). Check-ins queued on this device will sync automatically when online.",
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(cachedPrivate, key = { "cached_priv_${it.id}" }) { cached ->
                            AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(cached.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Role: ${cached.myRole} | Members: ${cached.memberCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        if (uiState.isLoading && uiState.dashboard == null) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        val snapshot = uiState.dashboard
                        if (snapshot != null) {
                            // 1. Pending Group Invitations (must accept before receiving nudges/reminders from that group)
                            if (snapshot.pendingInvitations.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Group Invitations",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(snapshot.pendingInvitations, key = { it.id }) { inv ->
                                    val groupName = snapshot.groupsById[inv.group_id]?.name ?: "Accountability Group"
                                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "You were invited to join $groupName",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Accept to join this group and receive nudges, reminders, and quest recommendations. Until you accept or decline, this invitation remains here.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(onClick = { viewModel.reviewRequest(inv.id, true) }) {
                                                    Text("Accept")
                                                }
                                                OutlinedButton(onClick = { viewModel.reviewRequest(inv.id, false) }) {
                                                    Text("Decline")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Owner Approvals & Status Notices
                            if (snapshot.pendingRequests.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Pending Approvals",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(snapshot.pendingRequests, key = { it.id }) { req ->
                                    val group = snapshot.groupsById[req.group_id]
                                    val isOwner = snapshot.membersByGroup[req.group_id]
                                        ?.firstOrNull { it.user_id == snapshot.currentUserId }
                                        ?.role == "owner"
                                    val oldName = req.payload["old_username"]?.jsonPrimitive?.content
                                    val newName = req.payload["new_username"]?.jsonPrimitive?.content
                                    val reqName = req.payload["username"]?.jsonPrimitive?.content
                                        ?: req.payload["display_username"]?.jsonPrimitive?.content
                                    val invitedByOwner = req.payload["invited_by_owner"]?.jsonPrimitive?.content == "true"
                                    val description = when (req.request_type) {
                                        "join_request" -> if (invitedByOwner) {
                                            "Waiting for @${reqName ?: "partner"} to accept your invitation to ${group?.name ?: "group"}."
                                        } else {
                                            "@${reqName ?: "user"} requested to join ${group?.name ?: "group"}."
                                        }
                                        "username_change" -> "@${oldName ?: "member"} changed username to @${newName ?: "new"}."
                                        "role_change" -> "Role change request in ${group?.name ?: "group"}."
                                        "member_remove" -> "Member removal request in ${group?.name ?: "group"}."
                                        else -> "Accountability group update."
                                    }
                                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(description, style = MaterialTheme.typography.bodyMedium)
                                            if (isOwner && !invitedByOwner) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(onClick = { viewModel.reviewRequest(req.id, true) }) {
                                                        Text("Approve")
                                                    }
                                                    OutlinedButton(onClick = { viewModel.reviewRequest(req.id, false) }) {
                                                        Text("Reject")
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    text = if (invitedByOwner) "Awaiting invitee response." else "Awaiting group owner approval.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Safe Group Quest Recommendations (plain-text only, Add Quest or Ignore)
                            if (snapshot.recommendations.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Recommended Quests",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(snapshot.recommendations, key = { it.id }) { rec ->
                                    val grp = snapshot.groupsById[rec.group_id]
                                    val senderLabel = viewModel.resolveMemberName(grp, rec.sender_id)
                                    val scheduleText = buildRecommendationSummary(rec, is24Hr)
                                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = rec.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Suggested by $senderLabel in ${grp?.name ?: "Group"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = scheduleText,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (rec.note.isNotBlank()) {
                                                Text(
                                                    text = rec.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (rec.sender_id != snapshot.currentUserId) {
                                                    Button(onClick = {
                                                        val target = PendingRecommendationDraft.stage(rec)
                                                        if (target != null) {
                                                            viewModel.markRecommendationAdded(rec.id)
                                                            navController.navigate("${target.name}/ntg")
                                                        }
                                                    }) {
                                                        Text("Add Quest")
                                                    }
                                                }
                                                OutlinedButton(onClick = { viewModel.ignoreRecommendation(rec.id) }) {
                                                    Text("Ignore")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. My Active Groups
                            item {
                                Text(
                                    text = "Accountability Groups (${snapshot.groups.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (snapshot.groups.isEmpty()) {
                                item {
                                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "No private accountability circles yet. Create a private group or enter a partner's invite code to stay consistent together.",
                                            modifier = Modifier.padding(16.dp),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            items(snapshot.groups, key = { it.id }) { group ->
                                val members = snapshot.membersByGroup[group.id].orEmpty()
                                val me = members.firstOrNull { it.user_id == snapshot.currentUserId }
                                val currentInviteCode = uiState.generatedInviteCodeByGroup[group.id]

                                AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.AccountCircle, contentDescription = null)
                                                Column {
                                                    Text(
                                                        text = group.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    if (me?.nudges_muted == true) {
                                                        Text(
                                                            text = "Phone alerts muted (in-app updates active)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "${members.size}/${group.max_members}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                IconButton(onClick = { editDialogGroup = group }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Group")
                                                }
                                            }
                                        }

                                        if (!currentInviteCode.isNullOrBlank()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Invite code: $currentInviteCode (expires in 7d)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                TextButton(onClick = {
                                                    clipboard.setText(AnnotatedString(currentInviteCode))
                                                }) {
                                                    Text("Copy")
                                                }
                                            }
                                        }

                                        HorizontalDivider()

                                        members.forEach { member ->
                                            val isMe = member.user_id == snapshot.currentUserId
                                            val pendingNote = member.pending_username?.let { " (pending: @$it)" }.orEmpty()
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "@${member.display_username}$pendingNote",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isMe) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = member.role.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (!isMe) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        TextButton(
                                                            onClick = { showNudgePickerForTarget = group.id to member }
                                                        ) {
                                                            Text("Nudge")
                                                        }
                                                        TextButton(
                                                            onClick = {
                                                                showReportDialog = Triple(group.id, member.user_id, member.display_username)
                                                            }
                                                        ) {
                                                            Text("Safety")
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = { recommendDialogGroup = group },
                                            enabled = uiState.localQuests.isNotEmpty(),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                if (uiState.localQuests.isNotEmpty()) {
                                                    "Recommend a Quest"
                                                } else {
                                                    "Create a Quest first to recommend"
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // 5. Received Encouragement Nudges (muted groups still appear here inside Community Hub!)
                            if (snapshot.receivedNudges.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Recent Encouragement Nudges",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(snapshot.receivedNudges, key = { it.id }) { nudge ->
                                    val grp = snapshot.groupsById[nudge.group_id]
                                    val senderLabel = viewModel.resolveMemberName(grp, nudge.sender_id)
                                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Notifications, contentDescription = null)
                                            Column {
                                                Text(
                                                    text = PresetNudgeCode.labelFor(nudge.nudge_code),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "From $senderLabel in ${grp?.name ?: "Group"}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 6. Recent Partner Quest Check-ins
                            if (snapshot.recentCheckins.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Partner Quest Check-Ins",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(snapshot.recentCheckins, key = { it.client_event_id }) { checkin ->
                                    val grp = snapshot.groupsById[checkin.group_id]
                                    val actor = viewModel.resolveMemberName(grp, checkin.user_id)
                                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "$actor completed ${checkin.quest_label}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${grp?.name ?: "Group"} | ${checkin.checkin_date} | ${checkin.status}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "${checkin.streak}d streak",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Joined Official Topic Circles section on My Circles tab
                if (uiState.supervision.allowOfficialCircles) {
                    val joinedOfficial = uiState.officialCircles.filter { it.is_joined }
                    val cachedOfficial = uiState.cachedGroups.filter {
                        it.myRole == CommunityRepository.ROLE_OFFICIAL_CIRCLE
                    }
                    item {
                        Text(
                            text = "Official Topic Circles (${if (uiState.isOfficialCirclesReady) joinedOfficial.size else cachedOfficial.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (uiState.isOfficialCirclesReady) {
                        if (joinedOfficial.isEmpty()) {
                            item {
                                AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "No joined Official Topic Circles yet. Browse curated circles like Digital Detox in the Explore tab for anonymous community momentum.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(onClick = { selectedTab = 1 }) {
                                            Text("Explore Official Circles")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(joinedOfficial, key = { "my_official_${it.id}" }) { circle ->
                                OfficialCircleCard(
                                    circle = circle,
                                    is24Hr = is24Hr,
                                    isBusy = uiState.isLoading,
                                    onJoin = { viewModel.joinOfficialCircle(circle.id) },
                                    onLeave = { viewModel.leaveOfficialCircle(circle.id) },
                                    onAddRecommendedQuest = { rec ->
                                        val target = PendingRecommendationDraft.stage(rec.toRecommendationDto())
                                        if (target != null) {
                                            navController.navigate("${target.name}/ntg")
                                        }
                                    }
                                )
                            }
                        }
                    } else if (cachedOfficial.isNotEmpty()) {
                        items(cachedOfficial, key = { "cached_official_${it.id}" }) { cached ->
                            AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(cached.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Official Circle (Offline Cache) | Members: ${cached.memberCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Reconnect to load Official Topic Circles.",
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Per-Group Edit Dialog
    editDialogGroup?.let { group ->
        val snapshot = uiState.dashboard
        val members = snapshot?.membersByGroup?.get(group.id).orEmpty()
        val me = members.firstOrNull { it.user_id == snapshot?.currentUserId }
        val isOwner = me?.role == "owner"
        var groupNameDraft by remember(group.id, group.name) { mutableStateOf(group.name) }

        AlertDialog(
            onDismissRequest = { editDialogGroup = null },
            title = { Text("Edit Group: ${group.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (me != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Mute phone alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "Muted groups still receive nudges and recommendations inside Community Hub.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = me.nudges_muted,
                                onCheckedChange = { muted ->
                                    viewModel.toggleMuteNudges(group.id, muted)
                                }
                            )
                        }
                    }

                    if (isOwner) {
                        HorizontalDivider()
                        OutlinedTextField(
                            value = groupNameDraft,
                            onValueChange = { groupNameDraft = it.take(48) },
                            label = { Text("Group Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                viewModel.renameGroup(group.id, groupNameDraft)
                                editDialogGroup = null
                            },
                            enabled = groupNameDraft.trim().length >= 2 && groupNameDraft.trim() != group.name,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Group Name")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.rotateInviteCode(group.id)
                                editDialogGroup = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("New 7-Day Invite Code")
                        }
                        OutlinedButton(
                            onClick = {
                                editDialogGroup = null
                                showInviteUsernameDialogForGroup = group
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Invite Partner by @username")
                        }
                    }

                    HorizontalDivider()
                    OutlinedButton(
                        onClick = {
                            viewModel.leaveGroup(group.id)
                            editDialogGroup = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Leave Group", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editDialogGroup = null }) { Text("Done") }
            }
        )
    }

    // Recommend a Quest Dialog
    recommendDialogGroup?.let { group ->
        val quests = uiState.localQuests
        var selectedQuestId by remember(group.id) { mutableStateOf(quests.firstOrNull()?.id ?: "") }
        var note by remember(group.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { recommendDialogGroup = null },
            title = { Text("Recommend Quest to ${group.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Shares title, schedule, and quest type only (zero personal notes, scripts, or photos).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quests.forEach { quest ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedQuestId = quest.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedQuestId == quest.id,
                                    onClick = { selectedQuestId = quest.id }
                                )
                                Text(
                                    text = "${quest.title} (${quest.integration_id.name.lowercase().replace('_', ' ')})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(120) },
                        label = { Text("Short plain-text note (optional, 120 max)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val chosen = quests.firstOrNull { it.id == selectedQuestId }
                Button(
                    enabled = chosen != null && chosen.title.trim().length >= 2,
                    onClick = {
                        if (chosen != null) {
                            viewModel.recommendQuest(group.id, chosen, note)
                        }
                        recommendDialogGroup = null
                    }
                ) { Text("Send Recommendation") }
            },
            dismissButton = {
                TextButton(onClick = { recommendDialogGroup = null }) { Text("Cancel") }
            }
        )
    }

    // Global Community Settings Dialog
    if (showCommunitySettingsDialog) {
        val sup = uiState.supervision
        val blockedList = uiState.dashboard?.blockedUsers.orEmpty()
        AlertDialog(
            onDismissRequest = { showCommunitySettingsDialog = false },
            title = { Text("Community Settings") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Global Mute Phone Alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Muted notifications still stay visible inside Community Hub.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sup.globalCommunityNotificationsMuted,
                            onCheckedChange = viewModel::setGlobalNotificationsMuted
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Allow @username Invites", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Allow partners to invite you by @username.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sup.allowUsernameInvites,
                            enabled = !sup.isCloudCommunityBlocked,
                            onCheckedChange = viewModel::setAllowUsernameInvites
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Allow Official Topic Circles", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Curated circles with aggregate counts only (zero usernames or nudges).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sup.allowOfficialCircles,
                            onCheckedChange = { enable ->
                                if ((sup.isSupervised || sup.isUnderConsentAge) && sup.hasPinConfigured) {
                                    showCommunitySettingsDialog = false
                                    pendingOfficialCirclesToggle = enable
                                } else {
                                    viewModel.setAllowOfficialCircles(enable)
                                }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Supervised Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Lock cloud Community Hub and discovery behind a 6-digit PIN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sup.isSupervised,
                            onCheckedChange = { enable ->
                                showCommunitySettingsDialog = false
                                if (enable) {
                                    showSetupPinDialog = true
                                } else {
                                    showUnlockDialog = true
                                }
                            }
                        )
                    }

                    HorizontalDivider()
                    Text("Blocked Users (${blockedList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (blockedList.isEmpty()) {
                        Text(
                            text = "No blocked users.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        blockedList.forEach { blocked ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("@${blocked.username}", style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { viewModel.unblockUser(blocked.user_id) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCommunitySettingsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showCreateGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateGroupDialog = false },
            title = { Text("Create Accountability Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Invite-only circle with metadata check-ins, safe quest recommendations, and preset nudges (no chat or photos).")
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it.take(48) },
                        label = { Text("Group Name (2-48 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = groupName.trim().length >= 2,
                    onClick = {
                        viewModel.createGroup(groupName)
                        showCreateGroupDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateGroupDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showJoinGroupDialog) {
        var inviteCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinGroupDialog = false },
            title = { Text("Join Accountability Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the invite code shared by your group owner.")
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { inviteCode = it.uppercase().take(16) },
                        label = { Text("Invite Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = inviteCode.trim().length >= 4,
                    onClick = {
                        viewModel.joinByInviteCode(inviteCode)
                        showJoinGroupDialog = false
                    }
                ) { Text("Request Join") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinGroupDialog = false }) { Text("Cancel") }
            }
        )
    }

    showInviteUsernameDialogForGroup?.let { group ->
        var username by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInviteUsernameDialogForGroup = null },
            title = { Text("Invite Partner to ${group.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Only users who opted into @username invites can be invited. They must accept before receiving group nudges.")
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.trim().lowercase().take(24) },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = username.length >= 3,
                    onClick = {
                        viewModel.inviteByUsername(group.id, username)
                        showInviteUsernameDialogForGroup = null
                    }
                ) { Text("Send Invite") }
            },
            dismissButton = {
                TextButton(onClick = { showInviteUsernameDialogForGroup = null }) { Text("Cancel") }
            }
        )
    }

    showNudgePickerForTarget?.let { (groupId, member) ->
        AlertDialog(
            onDismissRequest = { showNudgePickerForTarget = null },
            title = { Text("Encourage @${member.display_username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a preset nudge (max 3 per 24h):", style = MaterialTheme.typography.bodySmall)
                    PresetNudgeCode.entries.forEach { preset ->
                        OutlinedButton(
                            onClick = {
                                viewModel.sendPresetNudge(groupId, member.user_id, preset)
                                showNudgePickerForTarget = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(preset.label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNudgePickerForTarget = null }) { Text("Close") }
            }
        )
    }

    showReportDialog?.let { (groupId, targetUserId, targetUsername) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = null },
            title = { Text("Safety Actions: @$targetUsername") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Block this partner (hides all nudges, recommendations, and check-ins from them) or submit a report.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = { Text("Report reason (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (targetUserId != null) {
                        viewModel.submitReport(
                            groupId = groupId,
                            reportedUserId = targetUserId,
                            targetType = "member",
                            reason = reason.ifBlank { "Safety report" }
                        )
                    }
                    showReportDialog = null
                }) { Text("Submit Report") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (targetUserId != null) {
                        TextButton(onClick = {
                            viewModel.blockUser(targetUserId)
                            showReportDialog = null
                        }) {
                            Text("Block User", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showReportDialog = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showSetupPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSetupPinDialog = false },
            title = { Text("Enable Supervised Mode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Set a 6-digit Supervision PIN to lock cloud Community Hub access on this device.")
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("6-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pinInput.length == 6,
                    onClick = {
                        if (viewModel.enableSupervisedMode(pinInput)) {
                            showSetupPinDialog = false
                        }
                    }
                ) { Text("Enable") }
            },
            dismissButton = {
                TextButton(onClick = { showSetupPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showUnlockDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showUnlockDialog = false },
            title = { Text("Enter Supervision PIN") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("6-Digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.unlockSupervisedMode(pinInput)
                    showUnlockDialog = false
                }) { Text("Unlock") }
            },
            dismissButton = {
                TextButton(onClick = { showUnlockDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingOfficialCirclesToggle?.let { targetEnabled ->
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingOfficialCirclesToggle = null },
            title = { Text("Enter Supervision PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (targetEnabled) {
                            "Enter your Supervision PIN to enable Official Topic Circles."
                        } else {
                            "Enter your Supervision PIN to disable Official Topic Circles."
                        }
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("6-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.setAllowOfficialCircles(targetEnabled, pinInput)
                    pendingOfficialCirclesToggle = null
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { pendingOfficialCirclesToggle = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OfficialCircleCard(
    circle: OfficialCircleDto,
    is24Hr: Boolean,
    isBusy: Boolean,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onAddRecommendedQuest: (OfficialCircleRecommendationDto) -> Unit
) {
    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = circle.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${circle.category} | ${circle.member_count} members | ${circle.checkins_today} check-ins today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (circle.checked_in_today) {
                    Text(
                        text = "Checked in today",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (circle.description.isNotBlank()) {
                Text(
                    text = circle.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (circle.recommendations.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "Curated Quests",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                circle.recommendations.forEach { rec ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = rec.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = buildRecommendationSummary(rec.toRecommendationDto(), is24Hr),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.note.isNotBlank()) {
                            Text(
                                text = rec.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (circle.is_joined) {
                            OutlinedButton(
                                onClick = { onAddRecommendedQuest(rec) },
                                enabled = !isBusy
                            ) {
                                Text("Add Quest")
                            }
                        }
                    }
                }
            }

            if (circle.is_joined) {
                OutlinedButton(
                    onClick = onLeave,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Leave Circle")
                }
            } else {
                Button(
                    onClick = onJoin,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Join Circle")
                }
            }
        }
    }
}

private fun OfficialCircleRecommendationDto.toRecommendationDto(): AccountabilityRecommendationDto =
    AccountabilityRecommendationDto(
        id = id,
        group_id = "",
        sender_id = "",
        title = title,
        integration_id = integration_id,
        days_of_week = days_of_week,
        start_minute_of_day = start_minute_of_day,
        end_minute_of_day = end_minute_of_day,
        focus_duration_minutes = focus_duration_minutes,
        note = note
    )

private fun buildRecommendationSummary(
    rec: AccountabilityRecommendationDto,
    is24Hr: Boolean
): String {
    val typeLabel = rec.integration_id.lowercase().replace('_', ' ')
    val days = if (rec.days_of_week.size >= 7 || rec.days_of_week.isEmpty()) {
        "Daily"
    } else {
        rec.days_of_week.joinToString(", ")
    }
    val timeWindow = if (rec.start_minute_of_day != null && rec.end_minute_of_day != null) {
        " | ${readableMinuteRange(rec.start_minute_of_day, rec.end_minute_of_day, is24Hr)}"
    } else {
        ""
    }
    val focus = if (rec.focus_duration_minutes > 0) " | ${rec.focus_duration_minutes}m focus" else ""
    return "$typeLabel | $days$timeWindow$focus"
}
