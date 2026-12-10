package com.alhaq.amniquest.app.screens.quest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import com.alhaq.amniquest.app.screens.components.AmniFilterChip
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.getCurrentDay
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.CommonQuestInfo
import javax.inject.Inject

enum class QuestListCategory(val label: String) {
    ALL("All"),
    SCHEDULED("Scheduled"),
    FULL_DAY("Full Day"),
    HARD_LOCKED("Hard-Locked"),
    ARCHIVED("Archived")
}

@HiltViewModel
class ListAllQuestsViewModel @Inject constructor(
    private val questRepository: QuestRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _selectedCategory = MutableStateFlow(QuestListCategory.ALL)
    val selectedCategory: StateFlow<QuestListCategory> = _selectedCategory

    private val _allQuests = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    val questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())

    init {
        viewModelScope.launch {
            questRepository.getAllQuests().collectLatest { raw ->
                val todayDate = getCurrentDate()
                val completedIds = raw.filter { it.last_completed_on == todayDate }.map { it.id }.toSet()
                _allQuests.value = QuestHelper.sortQuestsBySchedule(raw, completedIds)
                applyFilters()
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
        applyFilters()
    }

    fun onCategorySelected(category: QuestListCategory) {
        _selectedCategory.value = category
        applyFilters()
    }

    private fun applyFilters() {
        val query = _searchQuery.value
        val category = _selectedCategory.value

        questList.value = _allQuests.value.filter { item ->
            val matchesCategory = when (category) {
                QuestListCategory.ALL -> !item.is_destroyed
                QuestListCategory.SCHEDULED -> !item.is_destroyed && !QuestHelper.isFullDay(item)
                QuestListCategory.FULL_DAY -> !item.is_destroyed && QuestHelper.isFullDay(item)
                QuestListCategory.HARD_LOCKED -> !item.is_destroyed && item.isHardLock
                QuestListCategory.ARCHIVED -> item.is_destroyed
            }
            val matchesQuery = query.isBlank() ||
                    item.title.contains(query, ignoreCase = true) ||
                    item.instructions.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }
}

@Composable
fun ListAllQuests(navHostController: NavHostController, viewModel: ListAllQuestsViewModel = hiltViewModel()) {

    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val questList by viewModel.questList.collectAsState()
    val is24Hr = LocalIs24HrClock.current
    val todayDay = getCurrentDay()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = "All Quests",
                onBack = { navHostController.popBackStack() }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navHostController.navigate(RootRoute.SelectTemplates.route) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(14.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(text = "Add Quest", fontWeight = FontWeight.SemiBold) }
            )
        },
        floatingActionButtonPosition = FabPosition.End
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.Start
        ) {

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.onSearchQueryChange(it) },
                        placeholder = { Text("Search quests...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(QuestListCategory.entries) { category ->
                            AmniFilterChip(
                                label = category.label,
                                selected = selectedCategory == category,
                                onClick = { viewModel.onCategorySelected(category) }
                            )
                        }
                    }
                }
                items(questList, key = { it.id }) { questBase: CommonQuestInfo ->
                    val isScheduledToday = !questBase.is_destroyed && questBase.selected_days.contains(todayDay)
                    QuestItem(
                        quest = questBase,
                        is24Hr = is24Hr,
                        isScheduledToday = isScheduledToday,
                        onClick = {
                            if (isScheduledToday) {
                                navHostController.navigate(RootRoute.ViewQuest.route + questBase.id) {
                                    launchSingleTop = true
                                }
                            } else {
                                navHostController.navigate(RootRoute.QuestStats.route + questBase.id) {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onViewStats = {
                            navHostController.navigate(RootRoute.QuestStats.route + questBase.id) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                item {
                    Spacer(Modifier.size(80.dp))
                }
            }

        }
    }

}

@Composable
private fun QuestItem(
    quest: CommonQuestInfo,
    is24Hr: Boolean,
    isScheduledToday: Boolean,
    onClick: () -> Unit,
    onViewStats: () -> Unit
) {
    AmniSectionCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = quest.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (quest.isHardLock) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Hard-Locked Quest",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = QuestHelper.formatQuestWindow(quest, is24Hr),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = if (quest.is_destroyed) {
                        "Archived"
                    } else if (quest.selected_days.size == 7) {
                        "Everyday"
                    } else {
                        quest.selected_days.joinToString(", ") { it.name }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onViewStats) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Quest Stats",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

