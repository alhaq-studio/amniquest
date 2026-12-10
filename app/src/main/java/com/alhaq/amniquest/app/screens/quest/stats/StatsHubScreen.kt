package com.alhaq.amniquest.app.screens.quest.stats

import android.app.Application
import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.app.screens.etc.TopAppsSection
import com.alhaq.amniquest.app.screens.etc.TotalUsageCard
import com.alhaq.amniquest.app.screens.etc.formatTime
import com.alhaq.amniquest.app.screens.etc.getDefaultLauncherPackage
import com.alhaq.amniquest.app.screens.etc.hasUsageStatsPermission
import com.alhaq.amniquest.app.screens.etc.loadIgnoredPackages
import com.alhaq.amniquest.app.screens.etc.requestUsageStatsPermission
import com.alhaq.amniquest.app.screens.etc.showDatePicker
import com.alhaq.amniquest.app.screens.quest.stats.components.HeatMapChart
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.getCurrentDay
import com.alhaq.amniquest.core.utils.UsageStatsHelper
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.ScreentimeStat
import com.alhaq.amniquest.data.SkipReason
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.abs
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.toKotlinInstant

data class QuestStatSummaryItem(
    val id: String,
    val title: String,
    val totalCompletions: Int,
    val skippedCount: Int,
    val weeklyAverage: Float,
    val completedToday: Boolean
)

data class StatsHubUiState(
    val accountStartDate: LocalDate? = null,
    val currentStreak: Int = 0,
    val topStreak: Int = 0,
    val coins: Int = 0,
    val activeQuestsCount: Int = 0,
    val scheduledTodayCount: Int = 0,
    val completedTodayCount: Int = 0,
    val totalCompletions: Int = 0,
    val totalDone: Int = 0,
    val totalSkipped: Int = 0,
    val dailyAverage: Float = 0f,
    val weeklyAverage: Float = 0f,
    val skipReasonCounts: Map<String, Int> = emptyMap(),
    val rolling30DayConsistencyPct: Int = 0,
    val isPrivacyMode: Boolean = false,
    val questSummaries: List<QuestStatSummaryItem> = emptyList()
)

@OptIn(ExperimentalTime::class)
@HiltViewModel
class StatsHubViewModel @Inject constructor(
    application: Application,
    private val userRepository: UserRepository,
    private val questRepository: QuestRepository,
    private val statsRepository: StatsRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StatsHubUiState())
    val uiState: StateFlow<StatsHubUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                questRepository.getAllQuests(),
                statsRepository.getAllStatsForUser(),
                userRepository.coinsState,
                userRepository.currentStreakState,
                userRepository.customizationInfoState
            ) { quests, stats, coins, currentStreak, customInfo ->
                val userInfo = userRepository.userInfo
                val tz = TimeZone.currentSystemDefault()
                val startDate = runCatching {
                    userInfo.created_on.toKotlinInstant().toLocalDateTime(tz).date
                }.getOrNull()

                val activeQuests = quests.filter { !it.is_destroyed }
                val todayDate = getCurrentDate()
                val todayDay = getCurrentDay()
                val scheduledToday = activeQuests.filter { it.selected_days.contains(todayDay) }
                val completedToday = scheduledToday.count { it.last_completed_on == todayDate }

                val statsByQuest = stats.groupBy { it.quest_id }
                val todayKx = Clock.System.todayIn(tz)
                val thirtyDaysAgo = todayKx.minus(29, DateTimeUnit.DAY)
                val recentCompletions = stats.count { it.date >= thirtyDaysAgo && it.date <= todayKx }
                val expectedRecent = (activeQuests.size * 30).coerceAtLeast(1)
                val consistencyPct = ((recentCompletions.toFloat() / expectedRecent) * 100f)
                    .toInt()
                    .coerceIn(0, 100)

                val effectiveStart = startDate ?: stats.minOfOrNull { it.date } ?: todayKx
                val daysSinceStart = ((todayKx.toEpochDays() - effectiveStart.toEpochDays()).toInt() + 1)
                    .coerceAtLeast(1)
                val weeksSinceStart = (daysSinceStart / 7f).coerceAtLeast(1f)
                val totalDone = stats.count { !it.isSkipped }
                val totalSkipped = stats.count { it.isSkipped }
                val skipReasonCounts = SkipReason.entries.associate { reason ->
                    reason.label to stats.count { it.isSkipped && it.skipReason == reason.label }
                }

                val summaries = activeQuests.map { q: CommonQuestInfo ->
                    val qStats = statsByQuest[q.id].orEmpty()
                    val qCreated = runCatching { LocalDate.parse(q.created_on) }.getOrNull() ?: effectiveStart
                    val qDays = ((todayKx.toEpochDays() - qCreated.toEpochDays()).toInt() + 1).coerceAtLeast(1)
                    val qWeeks = (qDays / 7f).coerceAtLeast(1f)
                    QuestStatSummaryItem(
                        id = q.id,
                        title = q.title,
                        totalCompletions = qStats.count { !it.isSkipped },
                        skippedCount = qStats.count { it.isSkipped },
                        weeklyAverage = qStats.size.toFloat() / qWeeks,
                        completedToday = q.last_completed_on == todayDate
                    )
                }.sortedByDescending { it.totalCompletions }

                StatsHubUiState(
                    accountStartDate = startDate,
                    currentStreak = currentStreak,
                    topStreak = maxOf(userInfo.streak.longestStreak, currentStreak),
                    coins = coins,
                    activeQuestsCount = activeQuests.size,
                    scheduledTodayCount = scheduledToday.size,
                    completedTodayCount = completedToday,
                    totalCompletions = stats.size,
                    totalDone = totalDone,
                    totalSkipped = totalSkipped,
                    dailyAverage = stats.size.toFloat() / daysSinceStart,
                    weeklyAverage = stats.size.toFloat() / weeksSinceStart,
                    skipReasonCounts = skipReasonCounts,
                    rolling30DayConsistencyPct = consistencyPct,
                    isPrivacyMode = customInfo.habitPrivacyMode,
                    questSummaries = summaries
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }
}

@Composable
fun StatsHubScreen(
    navController: NavController,
    viewModel: StatsHubViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasUsagePerm by remember { mutableStateOf(hasUsageStatsPermission(context)) }
    var usageStats by remember { mutableStateOf<List<ScreentimeStat>>(emptyList()) }
    var totalUsage by remember { mutableStateOf("0m") }
    var selectedDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var currentDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var earliestDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var isUsageLoading by remember { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("digipaws_prefs", Context.MODE_PRIVATE) }

    fun loadUsage(date: java.time.LocalDate = java.time.LocalDate.now()) {
        if (!hasUsageStatsPermission(context)) {
            hasUsagePerm = false
            return
        }
        hasUsagePerm = true
        scope.launch(Dispatchers.IO) {
            isUsageLoading = true
            val ignored = mutableSetOf<String>()
            getDefaultLauncherPackage(context.packageManager)?.let { ignored.add(it) }
            ignored.addAll(loadIgnoredPackages(prefs))
            val list = UsageStatsHelper(context).getForegroundStatsByDay(date).filter {
                it.totalTime >= 180_000 && it.packageName !in ignored
            }
            val total = list.sumOf { it.totalTime }
            withContext(Dispatchers.Main) {
                usageStats = list
                totalUsage = formatTime(total)
                isUsageLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadUsage()
        withContext(Dispatchers.IO) {
            if (hasUsageStatsPermission(context)) {
                val usm = context.getSystemService(UsageStatsManager::class.java)
                val stats = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    0,
                    System.currentTimeMillis()
                )
                val minTs = stats.minOfOrNull { it.firstTimeStamp } ?: System.currentTimeMillis()
                withContext(Dispatchers.Main) {
                    earliestDate = minTs
                    currentDate = System.currentTimeMillis()
                    selectedDate = currentDate.coerceAtLeast(earliestDate)
                }
            }
        }
    }

    val navigateBackHome = {
        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!navController.popBackStack()) {
            navController.navigate(RootRoute.HomeScreen.route) {
                launchSingleTop = true
                popUpTo(RootRoute.HomeScreen.route) { inclusive = true }
            }
        }
    }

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
                title = "Stats & Progress",
                onBack = { navigateBackHome() }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Continuous Heatmap (Account Start -> Today)
            item {
                AmniSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Habit Heatmap",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.totalCompletions} logged",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (uiState.accountStartDate != null) {
                            Text(
                                text = "Continuous record since ${uiState.accountStartDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HeatMapChart(
                            modifier = Modifier.fillMaxWidth(),
                            accountStartDate = uiState.accountStartDate
                        )
                    }
                }
            }

            // 2. Streak, Coins, Top Streak
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTileCard(
                        label = "Streak",
                        value = "${uiState.currentStreak}d",
                        iconRes = R.drawable.ic_streak,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTileCard(
                        label = "Coins",
                        value = "${uiState.coins}",
                        iconRes = R.drawable.ic_coin,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Top Streak",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "${uiState.topStreak}d",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Top Streak",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Quest Overview & Stats
            item {
                AmniSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quests Overview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = {
                                    navController.navigate(RootRoute.ListAllQuest.route) {
                                        launchSingleTop = true
                                    }
                                }
                            ) {
                                Text("All Quests")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OverviewPill(
                                label = "30d Consistency",
                                value = "${uiState.rolling30DayConsistencyPct}%",
                                modifier = Modifier.weight(1f)
                            )
                            OverviewPill(
                                label = "Today",
                                value = "${uiState.completedTodayCount}/${uiState.scheduledTodayCount}",
                                modifier = Modifier.weight(1f)
                            )
                            OverviewPill(
                                label = "Active",
                                value = "${uiState.activeQuestsCount}",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OverviewPill(
                                label = "Daily Avg",
                                value = String.format(java.util.Locale.getDefault(), "%.1f/d", uiState.dailyAverage),
                                modifier = Modifier.weight(1f)
                            )
                            OverviewPill(
                                label = "Weekly Avg",
                                value = String.format(java.util.Locale.getDefault(), "%.1f/wk", uiState.weeklyAverage),
                                modifier = Modifier.weight(1f)
                            )
                            OverviewPill(
                                label = "Skipped",
                                value = "${uiState.totalSkipped}",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (uiState.totalSkipped > 0) {
                            val breakdownText = uiState.skipReasonCounts.entries
                                .joinToString(" · ") { "${it.key}: ${it.value}" }
                            Text(
                                text = "Skipper Reasons: $breakdownText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (uiState.questSummaries.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            uiState.questSummaries.take(5).forEach { q ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            navController.navigate("${RootRoute.QuestStats.route}${q.id}") {
                                                launchSingleTop = true
                                            }
                                        }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (uiState.isPrivacyMode) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = if (uiState.isPrivacyMode) "Private Quest" else q.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val avgLabel = String.format(
                                            java.util.Locale.getDefault(),
                                            "%.1f/wk",
                                            q.weeklyAverage
                                        )
                                        val countLabel = if (q.skippedCount > 0) {
                                            "${q.totalCompletions} done · ${q.skippedCount} skip · $avgLabel"
                                        } else {
                                            "${q.totalCompletions} done · $avgLabel"
                                        }
                                        Text(
                                            text = countLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (q.completedToday) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Screentime Stats Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Screen Time",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            navController.navigate(RootRoute.ShowScreentimeStats.route) {
                                launchSingleTop = true
                            }
                        }
                    ) {
                        Text("Detailed Breakdown")
                    }
                }
            }

            if (!hasUsagePerm) {
                item {
                    AmniSectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Usage access is required to display daily screen time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AmniPrimaryButton(
                                text = "Enable Usage Access",
                                onClick = { requestUsageStatsPermission(context) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            } else if (isUsageLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                item {
                    TotalUsageCard(
                        totalUsage = totalUsage,
                        selectedDate = selectedDate,
                        onDateClick = {
                            showDatePicker(context, selectedDate, earliestDate, currentDate) { newDate ->
                                selectedDate = newDate
                                val localDate = Instant.ofEpochMilli(newDate)
                                    .atZone(ZoneId.systemDefault())
                                    .toLocalDate()
                                loadUsage(localDate)
                            }
                        }
                    )
                }
                if (usageStats.isNotEmpty()) {
                    item {
                        TopAppsSection(
                            usageStats = usageStats.take(3),
                            onAppClick = {
                                navController.navigate(RootRoute.ShowScreentimeStats.route) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }

            // 5. Future Feed & Community Section
            item {
                AmniSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Community Feed",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Community & Feed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Friends, accountability circles, and community feed will live here.",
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

@Composable
private fun MetricTileCard(
    label: String,
    value: String,
    iconRes: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OverviewPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
