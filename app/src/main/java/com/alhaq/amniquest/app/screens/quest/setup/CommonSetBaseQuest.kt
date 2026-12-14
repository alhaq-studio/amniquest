package com.alhaq.amniquest.app.screens.quest.setup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.alhaq.amniquest.app.screens.quest.setup.components.AutoDestruct
import com.alhaq.amniquest.app.screens.quest.setup.components.SelectDaysOfWeek
import com.alhaq.amniquest.app.screens.quest.setup.components.SetTimeRange
import com.alhaq.amniquest.app.screens.quest.setup.deep_focus.SelectAppsDialog
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.backed.repositories.CommunityRepository
import com.alhaq.amniquest.backed.repositories.CommunityRepositoryEntryPoint
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.getCurrentDay
import com.alhaq.amniquest.core.core.utils.managers.QuestBlockScope
import com.alhaq.amniquest.core.core.utils.readableMinuteRange
import com.alhaq.amniquest.core.utils.SupervisionManager
import com.alhaq.amniquest.data.AccountabilityGroupCache
import com.alhaq.amniquest.data.QuestInfoState
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommonSetBaseQuest(
    createdOnDate: String,
    questInfoState: QuestInfoState,
    isTimeRangeSupported: Boolean = true,
    onAdvancedMdEditor: () -> Unit = {}
) {
    val is24Hr = LocalIs24HrClock.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCustomAppsDialog by remember { mutableStateOf(false) }

    val communityRepo = remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                CommunityRepositoryEntryPoint::class.java
            ).communityRepository()
        }.getOrNull()
    }
    val supervisionState = remember(context) { SupervisionManager.getState(context) }
    var cachedGroups by remember { mutableStateOf<List<AccountabilityGroupCache>>(emptyList()) }
    var linkedGroupIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sharedLabel by remember(questInfoState.id) { mutableStateOf("") }

    val canShowGroupLinks = !supervisionState.isCloudCommunityBlocked || supervisionState.allowOfficialCircles
    LaunchedEffect(questInfoState.id, communityRepo) {
        if (communityRepo != null && canShowGroupLinks) {
            runCatching {
                val allCached = communityRepo.getCachedGroups()
                cachedGroups = if (supervisionState.isCloudCommunityBlocked) {
                    allCached.filter { it.myRole == CommunityRepository.ROLE_OFFICIAL_CIRCLE }
                } else {
                    allCached
                }
                val links = communityRepo.getLinksForQuest(questInfoState.id)
                linkedGroupIds = links.filter { it.shareEnabled }.map { it.groupId }.toSet()
                sharedLabel = links.firstOrNull()?.sharedLabel
                    ?: questInfoState.title.take(48)
            }
        }
    }

    if (showCustomAppsDialog) {
        val selectedApps = remember(questInfoState.customBlockedPackages) {
            mutableStateListOf<String>().apply { addAll(questInfoState.customBlockedPackages) }
        }
        SelectAppsDialog(
            selectedApps = selectedApps,
            onDismiss = { showCustomAppsDialog = false },
            onConfirm = {
                questInfoState.customBlockedPackages = selectedApps.toSet()
                showCustomAppsDialog = false
            }
        )
    }

    OutlinedTextField(
        value = questInfoState.title,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        onValueChange = { questInfoState.title = it },
        label = { Text("Quest Title") },
        modifier = Modifier.fillMaxWidth(),
    )

    if (questInfoState.selectedDays.contains(getCurrentDay()) && createdOnDate != getCurrentDate()) {
        Text("Your quests stay private on this device. Choose an honest commitment that serves your goals.")
    }
    SelectDaysOfWeek(questInfoState)

    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = questInfoState.instructions,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            onValueChange = { questInfoState.instructions = it },
            label = { Text("Instructions") },
            modifier = Modifier
                .weight(1f)
                .height(200.dp)
        )
        Spacer(Modifier.size(8.dp))
        IconButton(
            modifier = Modifier.size(30.dp),
            onClick = { onAdvancedMdEditor() }
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Markdown Editor"
            )
        }
        Spacer(Modifier.size(4.dp))
    }

    AutoDestruct(questInfoState)

    if (isTimeRangeSupported) {
        SetTimeRange(questInfoState)
    }

    val windowLabel = readableMinuteRange(
        questInfoState.effectiveStartMinute(),
        questInfoState.effectiveEndMinute(),
        is24Hr
    )

    // Axis B: Composable Locking / Blocking Enforcement Card
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Locking & Blocking Enforcement",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { questInfoState.isHardLock = !questInfoState.isHardLock }
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hard-Lock During Window",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Locks apps strictly during ($windowLabel) until completed. Coins will not bypass Hard-Lock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = questInfoState.isHardLock,
                    onCheckedChange = { questInfoState.isHardLock = it }
                )
            }

            if (questInfoState.isHardLock) {
                val hasFiniteWindow = questInfoState.effectiveStartMinute() > 0 || questInfoState.effectiveEndMinute() < 1440
                val supportsAutoConfirm = questInfoState.integrationId == com.alhaq.amniquest.data.BaseIntegrationId.DEEP_FOCUS && hasFiniteWindow
                if (!supportsAutoConfirm && questInfoState.autoCompleteOnWindowEnd) {
                    questInfoState.autoCompleteOnWindowEnd = false
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = supportsAutoConfirm) {
                            questInfoState.autoCompleteOnWindowEnd = !questInfoState.autoCompleteOnWindowEnd
                        }
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-confirm when window ends",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (supportsAutoConfirm) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (supportsAutoConfirm) {
                                "Automatically marks this focus quest complete when ($windowLabel) finishes."
                            } else {
                                "This quest type does not support automatic verification (requires a time-windowed Hard-Lock focus quest)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = questInfoState.autoCompleteOnWindowEnd && supportsAutoConfirm,
                        enabled = supportsAutoConfirm,
                        onCheckedChange = { questInfoState.autoCompleteOnWindowEnd = it }
                    )
                }

                Text(
                    text = "Blocking Scope",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                val currentScope = QuestBlockScope.fromString(questInfoState.blockScope)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = currentScope == QuestBlockScope.DISTRACTIONS_ONLY,
                        onClick = { questInfoState.blockScope = QuestBlockScope.DISTRACTIONS_ONLY.name },
                        label = { Text("Distractions Only") }
                    )
                    FilterChip(
                        selected = currentScope == QuestBlockScope.CUSTOM_LIST,
                        onClick = { questInfoState.blockScope = QuestBlockScope.CUSTOM_LIST.name },
                        label = { Text("Custom Apps") }
                    )
                    FilterChip(
                        selected = currentScope == QuestBlockScope.ALL_NON_ESSENTIAL,
                        onClick = { questInfoState.blockScope = QuestBlockScope.ALL_NON_ESSENTIAL.name },
                        label = { Text("All Non-Essential") }
                    )
                }

                if (currentScope == QuestBlockScope.CUSTOM_LIST) {
                    OutlinedButton(
                        onClick = { showCustomAppsDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Select Apps to Block (${questInfoState.customBlockedPackages.size} selected)")
                    }
                }

                Text(
                    text = "Safety Guarantee: System apps, Phone, Messages, Emergency, Settings, Keyboards, Clock, Contacts, and Camera are never blocked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Optional Composable Focus Lock Duration with Increment/Decrement
            val focusEnabled = questInfoState.focusDurationMinutes > 0
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (focusEnabled) {
                            questInfoState.focusDurationMinutes = 0
                            questInfoState.focusDailyDeltaMinutes = 0
                            questInfoState.focusTargetMinutes = 0
                        } else {
                            questInfoState.focusDurationMinutes = 15
                        }
                    }
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Timed Focus Lock (Optional)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (focusEnabled) {
                            "Initial ${questInfoState.focusDurationMinutes} min" +
                                if (questInfoState.focusDailyDeltaMinutes != 0) {
                                    val sign = if (questInfoState.focusDailyDeltaMinutes > 0) "+" else ""
                                    " ($sign${questInfoState.focusDailyDeltaMinutes} min/day)"
                                } else ""
                        } else {
                            "Attach a timed Deep Focus countdown with daily increment or decrement"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = focusEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            questInfoState.focusDurationMinutes = 15
                        } else {
                            questInfoState.focusDurationMinutes = 0
                            questInfoState.focusDailyDeltaMinutes = 0
                            questInfoState.focusTargetMinutes = 0
                        }
                    }
                )
            }

            if (focusEnabled) {
                Text(
                    text = "Focus Duration: ${questInfoState.focusDurationMinutes} min",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = questInfoState.focusDurationMinutes.toFloat().coerceIn(5f, 120f),
                    onValueChange = { questInfoState.focusDurationMinutes = ((it / 5f).roundToInt() * 5).coerceAtLeast(5) },
                    valueRange = 5f..120f,
                    steps = 22
                )

                val sign = if (questInfoState.focusDailyDeltaMinutes > 0) "+" else ""
                Text(
                    text = "Daily Progression: $sign${questInfoState.focusDailyDeltaMinutes} min/day",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = questInfoState.focusDailyDeltaMinutes.toFloat().coerceIn(-15f, 15f),
                    onValueChange = { questInfoState.focusDailyDeltaMinutes = it.roundToInt() },
                    valueRange = -15f..15f,
                    steps = 29
                )

                if (questInfoState.focusDailyDeltaMinutes != 0) {
                    val targetVal = if (questInfoState.focusTargetMinutes > 0) questInfoState.focusTargetMinutes else questInfoState.focusDurationMinutes
                    Text(
                        text = "Target Duration Cap: $targetVal min",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = targetVal.toFloat().coerceIn(5f, 180f),
                        onValueChange = { questInfoState.focusTargetMinutes = ((it / 5f).roundToInt() * 5).coerceAtLeast(5) },
                        valueRange = 5f..180f,
                        steps = 34
                    )
                }
            }
        }
    }

    if (communityRepo != null && canShowGroupLinks && cachedGroups.isNotEmpty()) {
        val hasPrivateGroups = cachedGroups.any { it.myRole != CommunityRepository.ROLE_OFFICIAL_CIRCLE }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Share with Accountability Group (Opt-In)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Optional: private groups share completion status and streak only. Official circles count anonymous daily completions with zero usernames or titles. Photos and reflections always stay on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val effectiveLabel = if (supervisionState.isSupervised) {
                    questInfoState.integrationId.name.lowercase().replace('_', ' ')
                } else {
                    sharedLabel.ifBlank { questInfoState.title }.take(48).ifBlank { "Daily Quest" }
                }
                if (!supervisionState.isSupervised && hasPrivateGroups) {
                    OutlinedTextField(
                        value = sharedLabel,
                        onValueChange = { next ->
                            sharedLabel = next.take(48)
                            scope.launch {
                                linkedGroupIds.forEach { gid ->
                                    communityRepo.setQuestGroupLink(questInfoState.id, gid, sharedLabel, true)
                                }
                            }
                        },
                        label = { Text("Label Visible to Group") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cachedGroups.forEach { grp ->
                        val selected = grp.id in linkedGroupIds
                        val chipLabel = if (grp.myRole == CommunityRepository.ROLE_OFFICIAL_CIRCLE) {
                            "${grp.name} (Official)"
                        } else {
                            grp.name
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val nextSelected = !selected
                                linkedGroupIds = if (nextSelected) linkedGroupIds + grp.id else linkedGroupIds - grp.id
                                scope.launch {
                                    communityRepo.setQuestGroupLink(
                                        questId = questInfoState.id,
                                        groupId = grp.id,
                                        sharedLabel = effectiveLabel,
                                        enabled = nextSelected
                                    )
                                }
                            },
                            label = { Text(chipLabel) }
                        )
                    }
                }
            }
        }
    }
}
