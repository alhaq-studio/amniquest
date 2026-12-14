package com.alhaq.amniquest.app.screens.launcher.dialogs

import android.app.Application
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.components.AmniEmptyState
import com.alhaq.amniquest.app.screens.components.AmniTokens
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.getCurrentDay
import javax.inject.Inject

@HiltViewModel
class AllQuestDialogViewModel @Inject constructor(
    questRepository: QuestRepository,
    application: Application
) : AndroidViewModel(application) {

    val completedQuests = SnapshotStateList<String>()

    private val allQuests = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    private var onlyHardLockedMode = false

    val questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    val isLoading = mutableStateOf(true)

    init {
        viewModelScope.launch {
            questRepository.getAllQuests().collectLatest { unfiltered ->
                val todayDay = getCurrentDay()
                val todayDate = getCurrentDate()
                val filtered = unfiltered.filter {
                    !it.is_destroyed && it.selected_days.contains(todayDay)
                }

                val completedIds = filtered
                    .filter { it.last_completed_on == todayDate }
                    .map { it.id }

                completedQuests.clear()
                completedQuests.addAll(completedIds)

                val sorted = QuestHelper.sortQuestsBySchedule(filtered, completedIds.toSet())
                allQuests.value = sorted
                applyFilter()
                isLoading.value = false
            }
        }
    }

    private fun applyFilter() {
        questList.value = if (onlyHardLockedMode) {
            allQuests.value.filter { QuestHelper.isHardLockActive(it) }
        } else {
            allQuests.value
        }
    }

    fun showOnlyHardLocked() {
        onlyHardLockedMode = true
        applyFilter()
    }

    fun showAll() {
        onlyHardLockedMode = false
        applyFilter()
    }
}

@Composable
fun AllQuestsDialog(
    rootNavController: NavController?,
    viewModel: AllQuestDialogViewModel = hiltViewModel(),
    onDismiss: () -> Unit,
    showOnlyHardLockedQuests: Boolean = false
) {
    val completedQuests = viewModel.completedQuests
    val questList by viewModel.questList.collectAsState()
    val isLoading = viewModel.isLoading
    val is24Hr = LocalIs24HrClock.current

    val completedInList = questList.count { completedQuests.contains(it.id) }
    val progress = if (questList.isEmpty()) {
        0f
    } else {
        (completedInList.toFloat() / questList.size.toFloat()).coerceIn(0f, 1f)
    }

    LaunchedEffect(showOnlyHardLockedQuests) {
        if (showOnlyHardLockedQuests) {
            viewModel.showOnlyHardLocked()
        } else {
            viewModel.showAll()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 560.dp)
            .wrapContentHeight(),
        shape = RoundedCornerShape(AmniTokens.DialogRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 24.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header with icon, title, and quick add action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_quest_deep_focus),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(24.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (showOnlyHardLockedQuests) "Complete Active Hard-Locked Quests" else "Today's Quests",
                        style = if (showOnlyHardLockedQuests) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isLoading.value && questList.isNotEmpty()) {
                        Text(
                            text = "$completedInList of ${questList.size} completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!showOnlyHardLockedQuests && rootNavController != null) {
                    IconButton(
                        onClick = {
                            onDismiss()
                            rootNavController.navigate(RootRoute.SelectTemplates.route)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Quest",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Content
            AnimatedContent(
                targetState = isLoading.value,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith
                            fadeOut(animationSpec = tween(300))
                },
                label = "loading_content"
            ) { loading ->
                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Loading your quests...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column {
                        // Progress indicator
                        if (questList.isNotEmpty()) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Progress",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        // Quest list
                        if (questList.isEmpty()) {
                            AmniEmptyState(
                                icon = Icons.Default.CheckCircle,
                                title = "No quests scheduled today",
                                subtitle = if (showOnlyHardLockedQuests) {
                                    "No active Hard-Locked quests right now."
                                } else {
                                    "Add a tiny daily anchor or check All Quests."
                                },
                                actionText = if (!showOnlyHardLockedQuests && rootNavController != null) "Add Quest" else null,
                                onAction = if (!showOnlyHardLockedQuests && rootNavController != null) {
                                    {
                                        onDismiss()
                                        rootNavController.navigate(RootRoute.SelectTemplates.route) {
                                            launchSingleTop = true
                                        }
                                    }
                                } else null
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 380.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = questList,
                                    key = { it.id }
                                ) { baseQuest ->
                                    val isCompleted = completedQuests.contains(baseQuest.id)
                                    val isInRange = QuestHelper.isInTimeRange(baseQuest)
                                    val isFailed = !isCompleted && QuestHelper.isTimeOver(baseQuest)
                                    val scheduleText = QuestHelper.formatQuestWindow(baseQuest, is24Hr)
                                    val statusLabel = when {
                                        isCompleted -> "Completed"
                                        isFailed -> "Missed"
                                        isInRange -> "Active"
                                        else -> "Upcoming"
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                onDismiss()
                                                rootNavController?.navigate(RootRoute.ViewQuest.route + baseQuest.id)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isCompleted -> Icons.Default.CheckCircle
                                                    isFailed -> Icons.Default.Warning
                                                    baseQuest.isHardLock -> Icons.Default.Lock
                                                    else -> Icons.Default.DateRange
                                                },
                                                contentDescription = statusLabel,
                                                tint = when {
                                                    isCompleted -> MaterialTheme.colorScheme.primary
                                                    isFailed -> MaterialTheme.colorScheme.error
                                                    isInRange -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = baseQuest.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                )
                                                Text(
                                                    text = "$scheduleText  |  $statusLabel",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (isFailed) MaterialTheme.colorScheme.error.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (rootNavController != null) {
                                                IconButton(
                                                    onClick = {
                                                        onDismiss()
                                                        rootNavController.navigate(RootRoute.QuestStats.route + baseQuest.id) {
                                                            launchSingleTop = true
                                                        }
                                                    },
                                                    modifier = Modifier.size(AmniTokens.MinTouchTarget)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Info,
                                                        contentDescription = "View quest stats",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!showOnlyHardLockedQuests && rootNavController != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            rootNavController.navigate(RootRoute.ListAllQuest.route) {
                                launchSingleTop = true
                            }
                        },
                        modifier = Modifier.heightIn(min = AmniTokens.ButtonMinHeight)
                    ) {
                        Text("All Quests")
                    }
                }
                FilledTonalButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = AmniTokens.ButtonMinHeight)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun EmptyQuestState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.size(80.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier
                    .padding(20.dp)
                    .size(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = "No quests for today",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "You're all caught up! Check back tomorrow.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
