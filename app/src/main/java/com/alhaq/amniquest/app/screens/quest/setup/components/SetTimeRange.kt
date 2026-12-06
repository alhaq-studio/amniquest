package com.alhaq.amniquest.app.screens.quest.setup.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.core.core.utils.formatHour
import com.alhaq.amniquest.core.core.utils.formatMinuteOfDay
import com.alhaq.amniquest.core.core.utils.readableMinuteRange
import com.alhaq.amniquest.core.core.utils.readableTimeRange
import com.alhaq.amniquest.data.QuestInfoState
import kotlin.math.roundToInt

@Composable
fun SetTimeRange(initialTimeRange: QuestInfoState) {
    val is24Hr = LocalIs24HrClock.current
    var showDialog by remember { mutableStateOf(false) }

    val startMin = initialTimeRange.effectiveStartMinute()
    val endMin = initialTimeRange.effectiveEndMinute()
    val isFullDay = startMin == 0 && endMin == 1440

    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showDialog = true
            }
        ) {
            Text("Perform Between: ${readableMinuteRange(startMin, endMin, is24Hr)}")
        }

        if (!isFullDay) {
            val shiftEnabled = initialTimeRange.dailyWindowShiftMinutes != 0
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Window Shift",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (shiftEnabled) {
                                    val sign = if (initialTimeRange.dailyWindowShiftMinutes > 0) "+" else ""
                                    "Shifts ${sign}${initialTimeRange.dailyWindowShiftMinutes} min every calendar day"
                                } else {
                                    "Optional: gradually move this window earlier or later each day"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = shiftEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    initialTimeRange.dailyWindowShiftMinutes = -5
                                } else {
                                    initialTimeRange.dailyWindowShiftMinutes = 0
                                    initialTimeRange.targetStartMinuteOfDay = null
                                }
                            }
                        )
                    }

                    if (shiftEnabled) {
                        val delta = initialTimeRange.dailyWindowShiftMinutes
                        val sign = if (delta > 0) "+" else ""
                        Text(
                            text = "Daily Shift: $sign$delta min/day",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Slider(
                            value = delta.toFloat(),
                            onValueChange = { raw ->
                                val snapped = (raw / 5f).roundToInt() * 5
                                initialTimeRange.dailyWindowShiftMinutes = if (snapped == 0) 5 else snapped
                            },
                            valueRange = -30f..30f,
                            steps = 11
                        )

                        var showTargetPicker by remember { mutableStateOf(false) }
                        val targetLabel = initialTimeRange.targetStartMinuteOfDay?.let {
                            formatMinuteOfDay(it, is24Hr, compactEndOfDay = true)
                        } ?: "No target cap"
                        OutlinedButton(
                            onClick = { showTargetPicker = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Target Start Time: $targetLabel")
                        }
                        if (showTargetPicker) {
                            SingleTimeOfDayDialog(
                                title = "Target Start Time",
                                initialMinuteOfDay = initialTimeRange.targetStartMinuteOfDay ?: startMin,
                                is24Hr = is24Hr,
                                onClear = {
                                    initialTimeRange.targetStartMinuteOfDay = null
                                    showTargetPicker = false
                                },
                                onDismiss = { showTargetPicker = false },
                                onConfirm = { targetMin ->
                                    initialTimeRange.targetStartMinuteOfDay = targetMin
                                    showTargetPicker = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        MinuteTimeRangeDialog(
            initialStartMinute = startMin,
            initialEndMinute = endMin,
            is24Hr = is24Hr,
            onDismiss = { showDialog = false },
            onConfirm = { newStartMin, newEndMin ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val normalizedEnd = if (newEndMin == 0) 1440 else newEndMin
                initialTimeRange.startMinuteOfDay = newStartMin
                initialTimeRange.endMinuteOfDay = normalizedEnd
                initialTimeRange.initialTimeRange = listOf(
                    (newStartMin / 60).coerceIn(0, 23),
                    ((normalizedEnd + 59) / 60).coerceIn(1, 24)
                )
                if (newStartMin == 0 && normalizedEnd == 1440) {
                    initialTimeRange.dailyWindowShiftMinutes = 0
                    initialTimeRange.targetStartMinuteOfDay = null
                }
                showDialog = false
            }
        )
    }
}

@Composable
fun MinuteTimeRangeDialog(
    initialStartMinute: Int,
    initialEndMinute: Int,
    is24Hr: Boolean = LocalIs24HrClock.current,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val startClamped = initialStartMinute.coerceIn(0, 1435)
    val endClamped = if (initialEndMinute == 0) 1440 else initialEndMinute.coerceIn(5, 1440)

    var startHour by remember { mutableIntStateOf(startClamped / 60) }
    var startMin by remember { mutableIntStateOf(((startClamped % 60) / 5) * 5) }
    var endHour by remember { mutableIntStateOf(endClamped / 60) }
    var endMin by remember { mutableIntStateOf(if (endClamped == 1440) 0 else ((endClamped % 60) / 5) * 5) }

    val haptic = LocalHapticFeedback.current
    val totalStart = startHour * 60 + startMin
    val totalEnd = if (endHour == 24) 1440 else endHour * 60 + endMin
    val isIdentical = totalStart == totalEnd

    val availableStartHours = remember { (0..23).toList() }
    val availableEndHours = remember { (0..24).toList() }
    val minuteSteps = remember { (0..55 step 5).toList() }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = !isIdentical,
                onClick = { onConfirm(totalStart, if (totalEnd == 0) 1440 else totalEnd) }
            ) {
                Text("OK", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        startHour = 0
                        startMin = 0
                        endHour = 24
                        endMin = 0
                    }
                ) {
                    Text("Full Day", color = MaterialTheme.colorScheme.secondary)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = readableMinuteRange(totalStart, if (totalEnd == 0) 1440 else totalEnd, is24Hr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text("Start Time", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HourPicker(
                        selectedHour = startHour,
                        availableHours = availableStartHours,
                        is24Hr = is24Hr,
                        onHourSelected = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            startHour = it
                        },
                        widthDp = 110
                    )
                    MinuteStepPicker(
                        selectedMinute = startMin,
                        steps = minuteSteps,
                        onMinuteSelected = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            startMin = it
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("End Time", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HourPicker(
                        selectedHour = endHour,
                        availableHours = availableEndHours,
                        is24Hr = is24Hr,
                        onHourSelected = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            endHour = it
                            if (it == 24) endMin = 0
                        },
                        widthDp = 110
                    )
                    MinuteStepPicker(
                        selectedMinute = if (endHour == 24) 0 else endMin,
                        steps = if (endHour == 24) listOf(0) else minuteSteps,
                        onMinuteSelected = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            endMin = it
                        }
                    )
                }

                if (isIdentical) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Start and end time cannot be identical",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                } else if (totalStart > totalEnd && totalEnd != 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Overnight schedule: ends the following day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 6.dp
    )
}

@Composable
private fun SingleTimeOfDayDialog(
    title: String,
    initialMinuteOfDay: Int,
    is24Hr: Boolean,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val clamped = initialMinuteOfDay.coerceIn(0, 1435)
    var hour by remember { mutableIntStateOf(clamped / 60) }
    var minute by remember { mutableIntStateOf(((clamped % 60) / 5) * 5) }
    val minuteSteps = remember { (0..55 step 5).toList() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        confirmButton = {
            TextButton(onClick = { onConfirm(hour * 60 + minute) }) {
                Text("Set", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onClear) {
                    Text("Clear", color = MaterialTheme.colorScheme.secondary)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatMinuteOfDay(hour * 60 + minute, is24Hr, compactEndOfDay = true),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HourPicker(
                        selectedHour = hour,
                        availableHours = (0..23).toList(),
                        is24Hr = is24Hr,
                        onHourSelected = { hour = it },
                        widthDp = 110
                    )
                    MinuteStepPicker(
                        selectedMinute = minute,
                        steps = minuteSteps,
                        onMinuteSelected = { minute = it }
                    )
                }
            }
        }
    )
}

@Composable
fun TimeRangeDialog(
    initialStartHour: Int,
    initialEndHour: Int,
    is24Hr: Boolean = LocalIs24HrClock.current,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var startHour by remember { mutableIntStateOf(initialStartHour.coerceIn(0, 23)) }
    var endHour by remember {
        mutableIntStateOf(
            if (initialEndHour == 0) 24 else initialEndHour.coerceIn(1, 24)
        )
    }
    val haptic = LocalHapticFeedback.current

    val dialogAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "dialogAlpha"
    )
    val dialogScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioLowBouncy),
        label = "dialogScale"
    )

    val availableStartHours = remember { (0..23).toList() }
    val availableEndHours = remember(startHour) {
        (1..24).filter { it != startHour }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onConfirm(startHour, endHour) },
                modifier = Modifier.scale(
                    animateFloatAsState(
                        targetValue = 1f,
                        animationSpec = tween(400, delayMillis = 200),
                        label = "confirmButtonScale"
                    ).value
                )
            ) {
                Text("OK", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        startHour = 0
                        endHour = 24
                    }
                ) {
                    Text("Full Day", color = MaterialTheme.colorScheme.secondary)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = dialogScale
                        scaleY = dialogScale
                        alpha = dialogAlpha
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = readableTimeRange(listOf(startHour, endHour), is24Hr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Start Time",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        HourPicker(
                            selectedHour = startHour,
                            availableHours = availableStartHours,
                            is24Hr = is24Hr,
                            onHourSelected = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                startHour = it
                                if (endHour == startHour) {
                                    endHour = if (startHour == 23) 24 else startHour + 1
                                }
                            }
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "End Time",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        HourPicker(
                            selectedHour = endHour,
                            availableHours = availableEndHours,
                            is24Hr = is24Hr,
                            onHourSelected = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                endHour = it
                            }
                        )
                    }
                }
                if (startHour > endHour) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Overnight schedule: ends the following day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 6.dp
    )
}

@Composable
private fun MinuteStepPicker(
    selectedMinute: Int,
    steps: List<Int>,
    onMinuteSelected: (Int) -> Unit
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedMinute, steps) {
        val index = steps.indexOf(selectedMinute)
        if (index >= 0) {
            listState.animateScrollToItem(index, scrollOffset = -40)
        }
    }

    Box(
        modifier = Modifier
            .height(130.dp)
            .width(76.dp)
    ) {
        LazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 44.dp)
        ) {
            items(steps, key = { it }) { minute ->
                val isSelected = minute == selectedMinute
                Text(
                    text = String.format(":%02d", minute),
                    fontSize = if (isSelected) 20.sp else 16.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onMinuteSelected(minute)
                            coroutineScope.launch {
                                val index = steps.indexOf(minute)
                                if (index >= 0) listState.animateScrollToItem(index, scrollOffset = -40)
                            }
                        }
                        .padding(vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun HourPicker(
    selectedHour: Int,
    availableHours: List<Int>,
    is24Hr: Boolean = LocalIs24HrClock.current,
    onHourSelected: (Int) -> Unit,
    widthDp: Int = 120
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedHour, availableHours) {
        val index = availableHours.indexOf(selectedHour)
        if (index >= 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(index, scrollOffset = -40)
            }
        }
    }

    Box(
        modifier = Modifier
            .height(130.dp)
            .width(widthDp.dp)
    ) {
        LazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 44.dp)
        ) {
            items(availableHours, key = { it }) { hour ->
                val isSelected = hour == selectedHour
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.12f else 1f,
                    animationSpec = spring(
                        stiffness = Spring.StiffnessMediumLow,
                        dampingRatio = Spring.DampingRatioLowBouncy
                    ),
                    label = "hourScale_$hour"
                )
                val alpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0.6f,
                    animationSpec = tween(200),
                    label = "hourAlpha_$hour"
                )

                Text(
                    text = formatHour(hour, is24Hr = is24Hr, compactEndOfDay = true),
                    fontSize = if (isSelected) 19.sp else 15.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                        .clickable {
                            onHourSelected(hour)
                            coroutineScope.launch {
                                val index = availableHours.indexOf(hour)
                                if (index >= 0) {
                                    listState.animateScrollToItem(index, scrollOffset = -40)
                                }
                            }
                        }
                        .padding(vertical = 5.dp)
                )
            }
        }
    }
}
