package com.alhaq.amniquest.app.screens.quest.setup.deep_focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alhaq.amniquest.data.quest.focus.FocusTimeConfig

@Composable
fun SetFocusTimeUI(
    focusTime: FocusTimeConfig, onUpdate: (FocusTimeConfig) -> Unit
) {
    TimeInputRow(
        label = "Initial Focus Time",
        description = "Starting duration for your focus sessions",
        time = focusTime.initialTime,
        unit = focusTime.initialUnit,
        onUpdate = { value, unit ->
            val initial = convertToMinutes(value, unit)
            if (initial >= 0) {
                onUpdate(focusTime.copy(initialTime = value, initialUnit = unit))
            }
        }
    )

    TimeInputRow(
        label = "Daily Change (+ or -)",
        description = "Increase (+) or decrease (-) duration each day (minutes)",
        time = focusTime.incrementTime,
        unit = focusTime.incrementUnit,
        availableUnits = listOf("m"),
        allowNegative = true,
        onUpdate = { value, unit ->
            onUpdate(focusTime.copy(incrementTime = value, incrementUnit = unit))
        }
    )

    TimeInputRow(
        label = "Goal Focus Time",
        description = "Target cap to build up to or taper down to",
        time = focusTime.finalTime,
        unit = focusTime.finalUnit,
        onUpdate = { value, unit ->
            val goal = convertToMinutes(value, unit)
            if (goal >= 0) {
                onUpdate(focusTime.copy(finalTime = value, finalUnit = unit))
            }
        }
    )
}

@Composable
fun TimeInputRow(
    label: String,
    description: String = "",
    time: String,
    unit: String,
    onUpdate: (String, String) -> Unit,
    availableUnits: List<String> = listOf("h", "m"),
    allowNegative: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )

        if (description.isNotEmpty()) {
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        TimeUnitSelector(
            selectedUnit = unit,
            onSelect = { onUpdate(time, it) },
            units = availableUnits,
            time = time,
            onUpdate = onUpdate,
            unit = unit,
            allowNegative = allowNegative,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun TimeUnitSelector(
    selectedUnit: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    time: String,
    unit: String,
    onUpdate: (String, String) -> Unit,
    units: List<String>,
    allowNegative: Boolean = false
) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedCard(
            modifier = Modifier.weight(0.4f)
        ) {
            BasicTextField(
                value = time,
                onValueChange = { newValue ->
                    val isValid = if (allowNegative) {
                        newValue.isEmpty() || newValue == "-" ||
                            (newValue.startsWith("-") && newValue.drop(1).all { it.isDigit() }) ||
                            newValue.all { it.isDigit() }
                    } else {
                        newValue.isEmpty() || newValue.all { it.isDigit() }
                    }
                    if (isValid) {
                        onUpdate(newValue, unit)
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowNegative) KeyboardType.Text else KeyboardType.Number
                ),
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 8.dp)
                    .background(MaterialTheme.colorScheme.surface),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (time.isEmpty()) {
                            Text(
                                text = "0",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                fontSize = 18.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }

        Row(
            modifier = Modifier
                .weight(0.6f)
                .padding(start = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            units.forEach { currentUnit ->
                val isSelected = selectedUnit == currentUnit
                Button(
                    onClick = { onSelect(currentUnit) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSelected)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (isSelected)
                            MaterialTheme.colorScheme.onPrimary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Text(
                        text = if (currentUnit == "h") "Hours" else "Minutes",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * Converts time to minutes based on the unit ("h" or "m").
 */
fun convertToMinutes(value: String, unit: String): Int {
    val time = value.toIntOrNull() ?: return 0
    return if (unit == "h") time * 60 else time
}