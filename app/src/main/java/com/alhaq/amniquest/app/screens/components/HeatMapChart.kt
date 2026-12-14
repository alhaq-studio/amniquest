package com.alhaq.amniquest.app.screens.quest.stats.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toLowerCase
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import com.alhaq.amniquest.app.theme.LocalCustomTheme
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.StatsInfo
import javax.inject.Inject
import kotlin.time.ExperimentalTime

// --- Data class to hold daily quest information ---
data class DailyQuestInfo(
    val date: LocalDate,
    val quests: List<String>,
    val isPlaceholder: Boolean = false,
    val isFuture: Boolean = false
)

// --- Constants for easy adjustments ---
private val CELL_SIZE = 14.dp
private val CELL_SPACING = 4.dp
private val MONTH_SPACING = 8.dp // Space between months in the grid
private val DAY_LABEL_WIDTH = 36.dp
private val MONTH_LABEL_HEIGHT = 20.dp

@HiltViewModel
class HeatMapChartVM @Inject constructor(
    val questRepository: QuestRepository,
    val statsRepository: StatsRepository
): ViewModel() {
    var successfulDates: MutableStateFlow<Map<LocalDate, List<String>>> = MutableStateFlow<Map<LocalDate, List<String>>>(emptyMap())
    var allStatsByDate: MutableStateFlow<Map<LocalDate, List<StatsInfo>>> = MutableStateFlow(emptyMap())
    var allQuestTitles = MutableStateFlow<Map<String, String>>(emptyMap())
    var allQuests = MutableStateFlow<List<CommonQuestInfo>>(emptyList())


    init {
        viewModelScope.launch(Dispatchers.IO) {
            statsRepository.getAllStatsForUser().collect { allStats ->
                val result = mutableMapOf<LocalDate, MutableList<String>>()
                val fullMap = mutableMapOf<LocalDate, MutableList<StatsInfo>>()
                for (stat in allStats) {
                    result.getOrPut(stat.date) { mutableListOf() }.add(stat.quest_id)
                    fullMap.getOrPut(stat.date) { mutableListOf() }.add(stat)
                }
                successfulDates.value = result
                allStatsByDate.value = fullMap
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            questRepository.getAllQuests().collect { quests ->
                allQuestTitles.value = quests.associate { it.id to it.title }
                allQuests.value = quests
            }
        }
    }
}

@OptIn(ExperimentalTime::class)
@Composable
fun HeatMapChart(
    modifier: Modifier = Modifier,
    accountStartDate: LocalDate? = null,
    viewModel: HeatMapChartVM = hiltViewModel()
) {
    val statsMap by viewModel.successfulDates.collectAsState()
    val allStatsByDate by viewModel.allStatsByDate.collectAsState()
    val allQuestTitles by viewModel.allQuestTitles.collectAsState()
    val allQuests by viewModel.allQuests.collectAsState()


    val currentSystemTimeZone = remember { TimeZone.currentSystemDefault() }

    // Determine the continuous date range from account start (or earliest stat) through upcoming months / New Year
    val today = remember(statsMap) { kotlin.time.Clock.System.todayIn(currentSystemTimeZone) }
    val dateRange = remember(statsMap, accountStartDate, today) {
        val minDate = listOfNotNull(accountStartDate, statsMap.keys.minOrNull())
            .minOrNull()
            ?.let { if (it > today) today else it }
            ?: today
        val daysFromMondayStart = minDate.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber
        val startDate = minDate.minus(daysFromMondayStart, DateTimeUnit.DAY)

        val futureHorizon = today.plus(180, DateTimeUnit.DAY)
        val maxDate = maxOf(futureHorizon, statsMap.keys.maxOrNull() ?: today)
        val daysToSundayEnd = DayOfWeek.SUNDAY.isoDayNumber - maxDate.dayOfWeek.isoDayNumber
        val endDate = maxDate.plus(daysToSundayEnd, DateTimeUnit.DAY)

        startDate to endDate
    }

    val allDaysData = remember(dateRange, statsMap, today) {
        val (startDate, endDate) = dateRange
        val days = mutableListOf<DailyQuestInfo>()
        var currentDate = startDate
        while (currentDate <= endDate) {
            val questsForDate = statsMap[currentDate] ?: emptyList()
            days.add(
                DailyQuestInfo(
                    date = currentDate,
                    quests = questsForDate,
                    isFuture = currentDate > today && questsForDate.isEmpty()
                )
            )
            currentDate = currentDate.plus(1, DateTimeUnit.DAY)
        }
        days
    }

    // Group padded days by week (starting Monday)
    val weeksData = remember(allDaysData) {
        allDaysData.groupBy {
            val daysFromMonday = it.date.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber
            it.date.minus(daysFromMonday, DateTimeUnit.DAY)
        }
            .toSortedMap() // Ensure weeks are ordered
    }

    // Group weeks by (year, month) so multi-year data stays chronologically separated
    val monthLabelsData = remember(weeksData) {
        weeksData.keys.groupBy { it.year to it.month }
            .toList()
            .sortedWith(compareBy({ it.first.first }, { it.first.second }))
            .map { (yearMonth, weeks) -> Triple(yearMonth.first, yearMonth.second, weeks.size) }
    }

    val todayWeekStart = remember(today) {
        val daysFromMonday = today.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber
        today.minus(daysFromMonday, DateTimeUnit.DAY)
    }
    val todayWeekIndex = remember(weeksData, todayWeekStart) {
        weeksData.keys.indexOf(todayWeekStart).coerceAtLeast(0)
    }

    val horizontalScrollState = rememberScrollState()
    LaunchedEffect(weeksData.size, todayWeekIndex) {
        val total = weeksData.size.coerceAtLeast(1)
        if (horizontalScrollState.maxValue > 0) {
            val target = (horizontalScrollState.maxValue * (todayWeekIndex.toFloat() / total)).toInt()
            horizontalScrollState.scrollTo(target.coerceIn(0, horizontalScrollState.maxValue))
        }
    }
    var selectedDayInfo = remember { mutableStateOf<DailyQuestInfo?>(null) }

    Column(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ ->
                change.consume()
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            DayLabelsColumn()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState)
            ) {
                MonthLabelsRow(
                    monthLabelsData = monthLabelsData,
                    currentYear = today.year
                )
                Spacer(modifier = Modifier.height(4.dp))
                ContributionGrid(
                    weeksData = weeksData,
                    onCellClick = { selectedDayInfo.value = it }
                )
            }
        }
        if(selectedDayInfo.value!=null) {
            val day = selectedDayInfo.value!!
            QuestTooltip(
                dailyInfo = day,
                questTitleList = allQuestTitles,
                dayStats = allStatsByDate[day.date].orEmpty(),
                allQuests = allQuests,
                onDismiss = {
                    selectedDayInfo.value = null
                }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        ContributionLegend(modifier = Modifier.padding(horizontal = 16.dp))
    }
}


@Composable
private fun DayLabelsColumn(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(DAY_LABEL_WIDTH)
            .padding(top = MONTH_LABEL_HEIGHT + 4.dp), // Align below month labels
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CELL_SPACING) // Match grid spacing
    ) {
        listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY
        ).forEach { day ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CELL_SIZE),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = day.name.take(3)
                        .toLowerCase(Locale.current)
                        .replaceFirstChar { it.titlecase() },
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun MonthLabelsRow(
    monthLabelsData: List<Triple<Int, Month, Int>>, // (Year, Month, numberOfWeeks)
    currentYear: Int
) {
    Row(
        modifier = Modifier.height(MONTH_LABEL_HEIGHT),
        verticalAlignment = Alignment.CenterVertically
    ) {
        monthLabelsData.forEachIndexed { index, (year, month, weekCount) ->
            val totalWidth = (CELL_SIZE * weekCount) + (CELL_SPACING * (weekCount - 1))
            if (index > 0) {
                Spacer(modifier = Modifier.width(MONTH_SPACING))
            }
            val monthShort = month.name.take(3)
                .toLowerCase(Locale.current)
                .replaceFirstChar { it.titlecase() }
            val labelText = if (year != currentYear) "$monthShort '${year % 100}" else monthShort
            val isFutureYear = year > currentYear
            Text(
                text = labelText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isFutureYear) 0.4f else 0.7f),
                modifier = Modifier
                    .width(totalWidth)
                    .then(if (isFutureYear) Modifier.blur(1.dp) else Modifier)
            )
        }
    }
}

@Composable
private fun ContributionGrid(
    weeksData: Map<LocalDate, List<DailyQuestInfo>>,
    onCellClick: (DailyQuestInfo) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(CELL_SPACING)
    ) {
        val sortedWeeks = weeksData.keys.toList()
        sortedWeeks.forEach { weekStartDate ->
            val weekDays = weeksData[weekStartDate] ?: emptyList()
            val daysInWeekMap = weekDays.associateBy { it.date.dayOfWeek }

            Column(
                verticalArrangement = Arrangement.spacedBy(CELL_SPACING)
            ) {
                // Iterate through Monday to Sunday
                listOf(
                    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
                ).forEach { dayOfWeek ->
                    // Use data if present, otherwise create a placeholder
                    val dayData = daysInWeekMap[dayOfWeek] ?: DailyQuestInfo(
                        // Calculate the correct date for the placeholder cell
                        date = weekStartDate.plus(dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY),
                        quests = emptyList(),
                        isPlaceholder = true // Mark as placeholder
                    )
                    ContributionCell(day = dayData, onClick = onCellClick)
                }
            }

        }
    }
}


@Composable
fun ContributionCell(
    day: DailyQuestInfo,
    onClick: ((DailyQuestInfo) -> Unit)
) {
    // Determine contribution level based on the number of quests
    val contributionLevel = when (day.quests.size) {
        0 -> 0
        1 -> 1
        in 2..3 -> 2
        in 4..5 -> 3
        else -> 4 // 6 or more quests
    }

    // Placeholders that are not in the original map should be visually distinct
    val cellColor = if (day.isPlaceholder) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    } else {
        getContributionColor(contributionLevel)
    }

    Box(
        modifier = Modifier
            .size(CELL_SIZE)
            .clip(MaterialTheme.shapes.extraSmall)
            .then(if (day.isFuture) Modifier.alpha(0.32f).blur(1.2.dp) else Modifier)
            .background(cellColor)
            .clickable(enabled = !day.isPlaceholder && !day.isFuture) {
                onClick(day)
            }
    )
}

@Composable
fun getContributionColor(level: Int): Color {
    val cell = LocalCustomTheme.current.getExtraColorScheme().heatMapCells
    return when (level) {
        0 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) // No quests
        1 -> cell.copy(alpha = 0.3f)
        2 -> cell.copy(alpha = 0.5f)
        3 -> cell.copy(alpha = 0.7f)
        4 -> cell // Max contribution
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
}

@Composable
fun ContributionLegend(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Less",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.width(4.dp))
        (0..4).forEach { level ->
            Box(
                modifier = Modifier
                    .size(CELL_SIZE)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(getContributionColor(level))
            )
            Spacer(modifier = Modifier.width(CELL_SPACING))
        }
        Text(
            text = "More",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }
}


@Composable
fun QuestTooltip(
    dailyInfo: DailyQuestInfo,
    onDismiss: () -> Unit,
    questTitleList: Map<String, String>,
    dayStats: List<StatsInfo> = emptyList(),
    allQuests: List<CommonQuestInfo> = emptyList()
) {
    val doneEntries = remember(dailyInfo, dayStats, questTitleList) {
        if (dayStats.isNotEmpty()) {
            dayStats.filter { !it.isSkipped }.map { stat ->
                questTitleList[stat.quest_id] ?: "Archived Quest"
            }
        } else {
            dailyInfo.quests.map { id -> questTitleList[id] ?: "Archived Quest" }
        }
    }
    val skippedEntries = remember(dayStats, questTitleList) {
        dayStats.filter { it.isSkipped }.map { stat ->
            val title = questTitleList[stat.quest_id] ?: "Archived Quest"
            val reason = stat.skipReason?.takeIf { it.isNotBlank() }
            if (reason != null) "$title ($reason)" else title
        }
    }
    val notDoneEntries = remember(dailyInfo, dayStats, allQuests) {
        val attemptedIds = if (dayStats.isNotEmpty()) {
            dayStats.map { it.quest_id }.toSet()
        } else {
            dailyInfo.quests.toSet()
        }
        allQuests.filter { q ->
            val createdOk = runCatching { LocalDate.parse(q.created_on) }
                .getOrNull()?.let { it <= dailyInfo.date } ?: true
            val scheduledOnDay = q.selected_days.any { it.name == dailyInfo.date.dayOfWeek.name.take(3) }
            !q.is_destroyed && createdOk && scheduledOnDay && q.id !in attemptedIds
        }.map { it.title }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val dayName =
                    dailyInfo.date.dayOfWeek.name.toLowerCase(Locale.current)
                        .replaceFirstChar { it.titlecase() }
                val monthName =
                    dailyInfo.date.month.name.toLowerCase(Locale.current)
                        .replaceFirstChar { it.titlecase() }
                val dateText =
                    "$dayName, $monthName ${dailyInfo.date.dayOfMonth}, ${dailyInfo.date.year}"

                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Done (${doneEntries.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (doneEntries.isEmpty()) {
                    Text(
                        text = "None",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    doneEntries.forEach { title ->
                        Text(
                            text = "- $title",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "Skipped (${skippedEntries.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary
                )
                if (skippedEntries.isEmpty()) {
                    Text(
                        text = "None",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    skippedEntries.forEach { entry ->
                        Text(
                            text = "- $entry",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "Not Done (${notDoneEntries.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error
                )
                if (notDoneEntries.isEmpty()) {
                    Text(
                        text = "None",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    notDoneEntries.forEach { title ->
                        Text(
                            text = "- $title",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun HeatMapHomeScreenWrapper(modifier: Modifier){
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        HeatMapChart(Modifier.padding(8.dp))
    }
}