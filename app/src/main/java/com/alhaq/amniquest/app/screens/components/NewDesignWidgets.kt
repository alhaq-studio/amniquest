package com.alhaq.amniquest.app.screens.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alhaq.amniquest.app.screens.quest.stats.components.DailyQuestInfo
import com.alhaq.amniquest.app.screens.quest.stats.components.HeatMapChartVM
import com.alhaq.amniquest.app.screens.quest.stats.components.QuestTooltip
import com.alhaq.amniquest.app.theme.LocalCustomTheme
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.StatsInfo
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

private data class HeatmapWidgetState(
    val statsMap: Map<LocalDate, List<String>>,
    val questTitles: Map<String, String>,
    val allStatsByDate: Map<LocalDate, List<StatsInfo>>,
    val allQuests: List<CommonQuestInfo>
)

@Composable
private fun rememberHeatmapWidgetState(): HeatmapWidgetState {
    val vm: HeatMapChartVM = hiltViewModel()
    val successfulDates by vm.successfulDates.collectAsState()
    val titles by vm.allQuestTitles.collectAsState()
    val allStatsByDate by vm.allStatsByDate.collectAsState()
    val allQuests by vm.allQuests.collectAsState()
    return HeatmapWidgetState(successfulDates, titles, allStatsByDate, allQuests)
}

@OptIn(ExperimentalTime::class)
@Composable
fun WeeklyHabitBarWidget(
    modifier: Modifier = Modifier
) {
    val state = rememberHeatmapWidgetState()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val monday = remember(today) {
        today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
    }
    val days = remember(monday) {
        (0..6).map { offset -> monday.plus(offset, DateTimeUnit.DAY) }
    }
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
    val completedDays = days.count { (state.statsMap[it]?.size ?: 0) > 0 }
    val progress = (completedDays / 7f).coerceIn(0f, 1f)
    val accent = LocalCustomTheme.current.getExtraColorScheme().heatMapCells
    var selectedDay by remember { mutableStateOf<DailyQuestInfo?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(4.dp)
                .clip(CircleShape),
            color = accent,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
            strokeCap = StrokeCap.Round
        )

        Row(
            modifier = Modifier.fillMaxWidth(0.84f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            days.forEachIndexed { idx, date ->
                val quests = state.statsMap[date] ?: emptyList()
                val isToday = date == today
                val isFuture = date > today && quests.isEmpty()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = !isFuture) {
                            selectedDay = DailyQuestInfo(date = date, quests = quests)
                        }
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .then(if (isFuture) Modifier.alpha(0.32f).blur(1.dp) else Modifier)
                            .background(
                                when {
                                    quests.isNotEmpty() -> accent
                                    isToday -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                }
                            )
                    )
                    Text(
                        text = dayLetters[idx],
                        fontSize = 10.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (isToday) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    selectedDay?.let { dayInfo ->
        QuestTooltip(
            dailyInfo = dayInfo,
            questTitleList = state.questTitles,
            dayStats = state.allStatsByDate[dayInfo.date].orEmpty(),
            allQuests = state.allQuests,
            onDismiss = { selectedDay = null }
        )
    }
}

@OptIn(ExperimentalTime::class)
@Composable
fun DotMatrixHeatmapWidget(
    modifier: Modifier = Modifier
) {
    val state = rememberHeatmapWidgetState()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val accent = LocalCustomTheme.current.getExtraColorScheme().heatMapCells
    val rowLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    var selectedDay by remember { mutableStateOf<DailyQuestInfo?>(null) }

    val weekStarts = remember(state.statsMap, today) {
        buildContinuousWeekStarts(state.statsMap, today, minPastWeeks = 13, futureDays = 60)
    }
    val todayWeekStart = remember(today) {
        today.minus(today.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY)
    }
    val todayIdx = remember(weekStarts, todayWeekStart) {
        weekStarts.indexOf(todayWeekStart).coerceAtLeast(0)
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(weekStarts.size, todayIdx) {
        val total = weekStarts.size.coerceAtLeast(1)
        if (scrollState.maxValue > 0) {
            scrollState.scrollTo((scrollState.maxValue * (todayIdx.toFloat() / total)).toInt())
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                }
            }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rowLabels.forEach { label ->
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = label,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weekStarts.forEach { weekMonday ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (dayOffset in 0..6) {
                            val date = weekMonday.plus(dayOffset, DateTimeUnit.DAY)
                            val quests = state.statsMap[date] ?: emptyList()
                            val isFuture = date > today && quests.isEmpty()
                            HeatDot(
                                count = quests.size,
                                accent = accent,
                                dotSize = 12.dp,
                                isFuture = isFuture,
                                onClick = {
                                    selectedDay = DailyQuestInfo(date = date, quests = quests)
                                }
                            )
                        }
                    }
                }
            }
        }
        HeatmapLegendRow(accent = accent, modifier = Modifier.align(Alignment.End))
    }

    selectedDay?.let { dayInfo ->
        QuestTooltip(
            dailyInfo = dayInfo,
            questTitleList = state.questTitles,
            dayStats = state.allStatsByDate[dayInfo.date].orEmpty(),
            allQuests = state.allQuests,
            onDismiss = { selectedDay = null }
        )
    }
}

@OptIn(ExperimentalTime::class)
@Composable
fun CompactVerticalHeatmapWidget(
    modifier: Modifier = Modifier
) {
    val state = rememberHeatmapWidgetState()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val accent = LocalCustomTheme.current.getExtraColorScheme().heatMapCells
    val rowLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val weekStart = remember(today) {
        today.minus(today.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY)
    }
    var selectedDay by remember { mutableStateOf<DailyQuestInfo?>(null) }

    Surface(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ ->
                change.consume()
            }
        },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (dayOffset in 0..6) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = rowLabels[dayOffset],
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    for (col in 1 downTo 0) {
                        val date = weekStart.minus(col * 7, DateTimeUnit.DAY).plus(dayOffset, DateTimeUnit.DAY)
                        val quests = state.statsMap[date] ?: emptyList()
                        val isFuture = date > today && quests.isEmpty()
                        HeatDot(
                            count = quests.size,
                            accent = accent,
                            dotSize = 12.dp,
                            isFuture = isFuture,
                            onClick = {
                                selectedDay = DailyQuestInfo(date = date, quests = quests)
                            }
                        )
                    }
                }
            }
            HeatmapLegendRow(accent = accent, modifier = Modifier.align(Alignment.End))
        }
    }

    selectedDay?.let { dayInfo ->
        QuestTooltip(
            dailyInfo = dayInfo,
            questTitleList = state.questTitles,
            dayStats = state.allStatsByDate[dayInfo.date].orEmpty(),
            allQuests = state.allQuests,
            onDismiss = { selectedDay = null }
        )
    }
}

@OptIn(ExperimentalTime::class)
@Composable
fun BentoHeatmapCardWidget(
    modifier: Modifier = Modifier
) {
    val state = rememberHeatmapWidgetState()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val accent = LocalCustomTheme.current.getExtraColorScheme().heatMapCells
    val rowLabels = listOf("M", "T", "W", "T", "F", "S", "S")
    var selectedDay by remember { mutableStateOf<DailyQuestInfo?>(null) }

    val weekStarts = remember(state.statsMap, today) {
        buildContinuousWeekStarts(state.statsMap, today, minPastWeeks = 8, futureDays = 60)
    }
    val todayWeekStart = remember(today) {
        today.minus(today.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY)
    }
    val todayIdx = remember(weekStarts, todayWeekStart) {
        weekStarts.indexOf(todayWeekStart).coerceAtLeast(0)
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(weekStarts.size, todayIdx) {
        val total = weekStarts.size.coerceAtLeast(1)
        if (scrollState.maxValue > 0) {
            scrollState.scrollTo((scrollState.maxValue * (todayIdx.toFloat() / total)).toInt())
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                }
            },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rowLabels.forEach { label ->
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.width(5.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekStarts.forEach { weekMonday ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (dayOffset in 0..6) {
                                val date = weekMonday.plus(dayOffset, DateTimeUnit.DAY)
                                val quests = state.statsMap[date] ?: emptyList()
                                val isFuture = date > today && quests.isEmpty()
                                HeatDot(
                                    count = quests.size,
                                    accent = accent,
                                    dotSize = 11.dp,
                                    isFuture = isFuture,
                                    onClick = {
                                        selectedDay = DailyQuestInfo(date = date, quests = quests)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            HeatmapLegendRow(accent = accent, modifier = Modifier.align(Alignment.End))
        }
    }

    selectedDay?.let { dayInfo ->
        QuestTooltip(
            dailyInfo = dayInfo,
            questTitleList = state.questTitles,
            dayStats = state.allStatsByDate[dayInfo.date].orEmpty(),
            allQuests = state.allQuests,
            onDismiss = { selectedDay = null }
        )
    }
}

private fun buildContinuousWeekStarts(
    statsMap: Map<LocalDate, List<String>>,
    today: LocalDate,
    minPastWeeks: Int,
    futureDays: Int
): List<LocalDate> {
    val todayMonday = today.minus(today.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY)
    val defaultStart = todayMonday.minus(minPastWeeks, DateTimeUnit.WEEK)
    val earliestStatMonday = statsMap.keys.minOrNull()?.let {
        it.minus(it.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY)
    }
    val startMonday = if (earliestStatMonday != null && earliestStatMonday < defaultStart) {
        earliestStatMonday
    } else {
        defaultStart
    }
    val endTarget = maxOf(today.plus(futureDays, DateTimeUnit.DAY), statsMap.keys.maxOrNull() ?: today)
    val endMonday = endTarget.minus(endTarget.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY)

    val list = mutableListOf<LocalDate>()
    var cur = startMonday
    while (cur <= endMonday) {
        list.add(cur)
        cur = cur.plus(1, DateTimeUnit.WEEK)
    }
    return list
}

@Composable
private fun HeatDot(
    count: Int,
    accent: Color,
    dotSize: Dp,
    isFuture: Boolean = false,
    onClick: () -> Unit = {}
) {
    val color = when {
        count >= 4 -> accent
        count == 3 -> accent.copy(alpha = 0.82f)
        count == 2 -> accent.copy(alpha = 0.58f)
        count == 1 -> accent.copy(alpha = 0.30f)
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    }
    Box(
        modifier = Modifier
            .size(dotSize)
            .clip(CircleShape)
            .then(if (isFuture) Modifier.alpha(0.32f).blur(1.dp) else Modifier)
            .background(color)
            .clickable(enabled = !isFuture, onClick = onClick)
    )
}

@Composable
private fun HeatmapLegendRow(
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Less",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.30f))
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.58f))
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.82f))
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = "More",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
