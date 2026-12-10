@file:OptIn(ExperimentalMaterial3Api::class)

package com.alhaq.amniquest.app.screens.quest.templates

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.app.screens.quest.setup.ai_snap.model.ModelDownloadDialog
import com.alhaq.amniquest.app.screens.quest.setup.components.DateSelector
import com.alhaq.amniquest.app.screens.quest.setup.components.MinuteTimeRangeDialog
import com.alhaq.amniquest.app.screens.quest.setup.deep_focus.SelectAppsDialog
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.managers.QuestBlockScope
import com.alhaq.amniquest.core.core.utils.managers.formatAppList
import com.alhaq.amniquest.core.core.utils.readableMinuteRange
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.TemplateVariable
import com.alhaq.amniquest.data.VariableType
import com.alhaq.amniquest.data.json
import kotlin.math.roundToInt

private fun parseTimeRangeToMinutes(raw: String, fallbackStart: Int, fallbackEnd: Int): Pair<Int, Int> {
    val parsed = runCatching { json.decodeFromString<List<Int>>(raw) }.getOrNull()
    if (parsed == null || parsed.size < 2) return fallbackStart to fallbackEnd
    val a = parsed[0]
    val b = parsed[1]
    return if (a > 24 || b > 24) {
        a.coerceIn(0, 1435) to b.coerceIn(5, 1440)
    } else {
        (a.coerceIn(0, 23) * 60) to (b.coerceIn(1, 24) * 60)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("MutableCollectionMutableState")
@Composable
fun SetupTemplate(controller: NavController, viewModel: TemplatesViewModel) {
    val isLoading by viewModel.isLoading.collectAsState()
    val templateContent by viewModel.selectedTemplateContent.collectAsState()
    val variableValues by viewModel.variableValues.collectAsState()

    val selectedVerification by viewModel.selectedVerification.collectAsState()
    val writingPrompt by viewModel.writingPrompt.collectAsState()
    val writingMinWords by viewModel.writingMinWords.collectAsState()
    val aiSnapDescription by viewModel.aiSnapDescription.collectAsState()
    val startMinute by viewModel.startMinuteOfDay.collectAsState()
    val endMinute by viewModel.endMinuteOfDay.collectAsState()
    val dailyShift by viewModel.dailyWindowShiftMinutes.collectAsState()
    val isHardLock by viewModel.isHardLock.collectAsState()
    val blockScope by viewModel.blockScope.collectAsState()
    val customBlocked by viewModel.customBlockedPackages.collectAsState()
    val focusDuration by viewModel.focusDurationMinutes.collectAsState()
    val focusDelta by viewModel.focusDailyDeltaMinutes.collectAsState()

    var showSaveConfirmation by remember { mutableStateOf(false) }
    var currentVariable by remember { mutableStateOf<TemplateVariable?>(null) }
    var showCustomAppsDialog by remember { mutableStateOf(false) }
    val isModelDownloadDialogVisible = remember { mutableStateOf(false) }
    val is24Hr = LocalIs24HrClock.current

    val isSelectableVerification =
        templateContent?.selectableVerification == true ||
            viewModel.selectedTemplate?.selectableVerification == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = "Setup Template",
                onBack = { controller.popBackStack() },
                actions = {
                    if (selectedVerification == BaseIntegrationId.AI_SNAP) {
                        IconButton(
                            onClick = { isModelDownloadDialogVisible.value = true }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_quest_ai_snap),
                                contentDescription = "Select AI Model",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!isLoading && templateContent != null) {
                FloatingActionButton(
                    onClick = {
                        if (viewModel.areAllVariablesFilled()) {
                            viewModel.addToQuests {
                                controller.popBackStack()
                            }
                        } else {
                            showSaveConfirmation = true
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.baseline_check_24),
                        contentDescription = "Save"
                    )
                }
            }
        }
    ) { padding ->
        if (selectedVerification == BaseIntegrationId.AI_SNAP) {
            ModelDownloadDialog(modelDownloadDialogVisible = isModelDownloadDialogVisible)
        }
        if (showCustomAppsDialog) {
            val selectedAppsState = remember(customBlocked) {
                mutableStateListOf<String>().apply { addAll(customBlocked) }
            }
            SelectAppsDialog(
                selectedApps = selectedAppsState,
                onDismiss = { showCustomAppsDialog = false },
                onConfirm = {
                    viewModel.customBlockedPackages.value = selectedAppsState.toSet()
                    showCustomAppsDialog = false
                }
            )
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Loading template...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            templateContent?.let { data ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Info banner
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (getCurrentDate() == viewModel.userCreatedOn) {
                                    "Tap any highlighted item below to customize days, 5-minute windows, or details."
                                } else {
                                    "Tap highlighted items to adjust schedule and verification before saving."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Pledge / clickable variable text
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        ClickableTemplateText(
                            content = data.content.replace("#{userName}", viewModel.username),
                            variables = data.variableTypes,
                            variableValues = variableValues,
                            fallbackStartMin = startMinute,
                            fallbackEndMin = endMinute,
                            onVariableClick = { variable ->
                                currentVariable = variable
                            }
                        )
                    }

                    // Axis A: Selectable Verification Method (for Faith, Routine, and multi-mode templates)
                    if (isSelectableVerification) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Verification Method",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedVerification == BaseIntegrationId.SWIFT_MARK,
                                        onClick = { viewModel.selectedVerification.value = BaseIntegrationId.SWIFT_MARK },
                                        label = { Text("Swift Mark") }
                                    )
                                    FilterChip(
                                        selected = selectedVerification == BaseIntegrationId.WRITING_REFLECTION,
                                        onClick = { viewModel.selectedVerification.value = BaseIntegrationId.WRITING_REFLECTION },
                                        label = { Text("Writing Reflection") }
                                    )
                                    FilterChip(
                                        selected = selectedVerification == BaseIntegrationId.AI_SNAP,
                                        onClick = { viewModel.selectedVerification.value = BaseIntegrationId.AI_SNAP },
                                        label = { Text("AI Snap") }
                                    )
                                }

                                when (selectedVerification) {
                                    BaseIntegrationId.SWIFT_MARK -> {
                                        Text(
                                            text = "Honor-based manual completion — tap Complete once finished.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BaseIntegrationId.WRITING_REFLECTION -> {
                                        OutlinedTextField(
                                            value = writingPrompt,
                                            onValueChange = { viewModel.writingPrompt.value = it },
                                            label = { Text("Reflection Prompt") },
                                            modifier = Modifier.fillMaxWidth(),
                                            minLines = 2
                                        )
                                        Text(
                                            text = "Minimum words: $writingMinWords (stored 100% locally)",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Slider(
                                            value = writingMinWords.toFloat().coerceIn(5f, 100f),
                                            onValueChange = {
                                                viewModel.writingMinWords.value = ((it / 5f).roundToInt() * 5).coerceIn(5, 100)
                                            },
                                            valueRange = 5f..100f,
                                            steps = 18
                                        )
                                    }
                                    BaseIntegrationId.AI_SNAP -> {
                                        OutlinedTextField(
                                            value = aiSnapDescription,
                                            onValueChange = { viewModel.aiSnapDescription.value = it },
                                            label = { Text("Photo Target (Concrete Object)") },
                                            placeholder = { Text("e.g. a prayer mat on the floor, an open book") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )
                                        Text(
                                            text = "Verified 100% on-device via SigLIP 2 (or your personal Gemini key).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }

                    // Axis B: Locking / Blocking Enforcement & Daily Progression (composable on ALL templates)
                    var showAdvancedLocking by remember(isHardLock, focusDuration, dailyShift) {
                        mutableStateOf(isHardLock || focusDuration > 0 || dailyShift != 0)
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAdvancedLocking = !showAdvancedLocking },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Focus Lock & Progression (Optional)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (showAdvancedLocking) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (showAdvancedLocking) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Hard-Lock Window",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Block selected apps during this quest window until done",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = isHardLock,
                                    onCheckedChange = { viewModel.isHardLock.value = it }
                                )
                            }

                            if (isHardLock || focusDuration > 0) {
                                Text(
                                    text = "Blocking Scope",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = blockScope == QuestBlockScope.DISTRACTIONS_ONLY,
                                        onClick = { viewModel.blockScope.value = QuestBlockScope.DISTRACTIONS_ONLY },
                                        label = { Text("Distractions Only") }
                                    )
                                    FilterChip(
                                        selected = blockScope == QuestBlockScope.CUSTOM_LIST,
                                        onClick = { viewModel.blockScope.value = QuestBlockScope.CUSTOM_LIST },
                                        label = { Text("Custom Apps (${customBlocked.size})") }
                                    )
                                    FilterChip(
                                        selected = blockScope == QuestBlockScope.ALL_NON_ESSENTIAL,
                                        onClick = { viewModel.blockScope.value = QuestBlockScope.ALL_NON_ESSENTIAL },
                                        label = { Text("All Non-Essential") }
                                    )
                                }

                                if (blockScope == QuestBlockScope.CUSTOM_LIST) {
                                    OutlinedButton(
                                        onClick = { showCustomAppsDialog = true },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Select Blocked Apps (${customBlocked.size})")
                                    }
                                }

                                Text(
                                    text = "Safety guarantee: System apps, Phone, Messages, Emergency, Settings, Clock, Keyboard, and AmniQuest are never blocked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider()

                            // Daily Calendar Window Shift
                            val isFullDay = startMinute == 0 && endMinute >= 1440
                            if (!isFullDay) {
                                val shiftLabel = when {
                                    dailyShift > 0 -> "+$dailyShift min/day later"
                                    dailyShift < 0 -> "$dailyShift min/day earlier"
                                    else -> "Off (fixed window)"
                                }
                                Text(
                                    text = "Daily Window Shift: $shiftLabel",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Slider(
                                    value = dailyShift.toFloat().coerceIn(-30f, 30f),
                                    onValueChange = {
                                        viewModel.dailyWindowShiftMinutes.value = (it / 5f).roundToInt() * 5
                                    },
                                    valueRange = -30f..30f,
                                    steps = 11
                                )
                            }

                            // Optional Composable Timed Focus Lock
                            Text(
                                text = if (focusDuration == 0) "Timed Focus Lock: Off" else "Timed Focus Lock: $focusDuration min",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = focusDuration.toFloat().coerceIn(0f, 90f),
                                onValueChange = {
                                    viewModel.focusDurationMinutes.value = ((it / 5f).roundToInt() * 5).coerceIn(0, 90)
                                },
                                valueRange = 0f..90f,
                                steps = 17
                            )
                            if (focusDuration > 0) {
                                val deltaText = when {
                                    focusDelta > 0 -> "+$focusDelta min/day"
                                    focusDelta < 0 -> "$focusDelta min/day"
                                    else -> "Constant duration"
                                }
                                Text(
                                    text = "Daily Focus Progression: $deltaText",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Slider(
                                    value = focusDelta.toFloat().coerceIn(-15f, 15f),
                                    onValueChange = {
                                        viewModel.focusDailyDeltaMinutes.value = (it / 5f).roundToInt() * 5
                                    },
                                    valueRange = -15f..15f,
                                    steps = 5
                                )
                            }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(84.dp))
                }
            } ?: Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Template not available",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Unable to load template data",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    // Variable edit dialog
    if (currentVariable != null) {
        val activeVar = currentVariable!!
        if (activeVar.type == VariableType.timeRange) {
            MinuteTimeRangeDialog(
                initialStartMinute = startMinute,
                initialEndMinute = endMinute,
                is24Hr = is24Hr,
                onDismiss = { currentVariable = null },
                onConfirm = { s, e ->
                    viewModel.setTimeWindowMinutes(s, e)
                    currentVariable = null
                }
            )
        } else {
            VariableEditDialog(
                variable = activeVar,
                initialValue = variableValues[activeVar.name] ?: "",
                onDismiss = { currentVariable = null },
                onSave = { name, value ->
                    viewModel.setVariable(name, value)
                }
            )
        }
    }

    // Save confirmation dialog
    if (showSaveConfirmation) {
        SaveConfirmationDialog(
            allVariablesFilled = viewModel.areAllVariablesFilled(),
            unfilledCount = templateContent?.questExtraVariableDeclaration?.count { variable ->
                val value = variableValues[variable.name]
                value.isNullOrBlank() || value == "Not set"
            } ?: 0,
            onDismiss = { showSaveConfirmation = false },
            onConfirm = {
                showSaveConfirmation = false
                viewModel.addToQuests {
                    controller.popBackStack()
                    showSaveConfirmation = false
                }
            }
        )
    }
}

@Composable
private fun ClickableTemplateText(
    content: String,
    variables: List<TemplateVariable>,
    variableValues: Map<String, String>,
    fallbackStartMin: Int,
    fallbackEndMin: Int,
    onVariableClick: (TemplateVariable) -> Unit
) {
    val variableRegex = Regex("#\\{([^}]+)\\}")
    val is24Hr = LocalIs24HrClock.current
    val context = LocalContext.current

    val annotatedString = buildAnnotatedString {
        var lastIndex = 0
        for (match in variableRegex.findAll(content)) {
            if (match.range.first > lastIndex) {
                append(content.substring(lastIndex, match.range.first))
            }
            val varName = match.groupValues[1]
            val variable = variables.find { it.name == varName }
            val value = variableValues[varName]
            var displayText = if (!value.isNullOrBlank() && value != "Not set") {
                value
            } else {
                variable?.getDefaultValue() ?: ""
            }

            if (variable != null) {
                when (variable.type) {
                    VariableType.daysOfWeek -> {
                        val v = runCatching { json.decodeFromString<Set<DayOfWeek>>(displayText) }
                            .getOrDefault(DayOfWeek.entries.toSet())
                        displayText = if (v.size == 7) "Everyday" else v.joinToString(", ") { it.name }
                    }
                    VariableType.date -> {
                        if (displayText == "9999-06-21") {
                            displayText = "forever"
                        }
                    }
                    VariableType.timeRange -> {
                        val (s, e) = parseTimeRangeToMinutes(displayText, fallbackStartMin, fallbackEndMin)
                        displayText = readableMinuteRange(s, e, is24Hr)
                    }
                    VariableType.text -> {}
                    VariableType.number -> {}
                    VariableType.appSelector -> {
                        displayText = formatAppList(json.decodeFromString(displayText), context)
                    }
                }
                displayText = variable.label + ": " + displayText

                val linkStyle = SpanStyle(
                    color = if (!value.isNullOrBlank() && value != "Not set")
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline,
                    background = if (!value.isNullOrBlank() && value != "Not set")
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    else
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                )
                withLink(
                    LinkAnnotation.Clickable(
                        tag = varName,
                        styles = TextLinkStyles(style = linkStyle)
                    ) {
                        onVariableClick(variable)
                    }
                ) {
                    append(displayText)
                }
            } else {
                append(match.value)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < content.length) {
            append(content.substring(lastIndex))
        }
    }

    Text(
        text = annotatedString,
        style = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.3
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun VariableEditDialog(
    variable: TemplateVariable,
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var textValue by remember { mutableStateOf(initialValue) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Edit ${variable.label}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 20.dp)
                )

                when (variable.type) {
                    VariableType.daysOfWeek -> {
                        Text(
                            text = "Select days:",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        DaysOfWeekSelectorDialog(
                            initialSelected = if (textValue.isEmpty()) emptySet() else json.decodeFromString<Set<DayOfWeek>>(textValue),
                            onSelectionChanged = { selected ->
                                textValue = json.encodeToString(selected)
                            }
                        )
                    }
                    VariableType.date -> {
                        DateSelector("Date") {
                            textValue = it
                            onSave(variable.name, textValue.ifBlank { "9999-12-31" })
                        }
                    }
                    VariableType.timeRange -> {
                        // Handled directly by MinuteTimeRangeDialog in SetupTemplate
                    }
                    VariableType.text -> {
                        OutlinedTextField(
                            value = textValue,
                            onValueChange = { textValue = it },
                            label = { Text(variable.label) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false,
                            maxLines = 5,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    VariableType.number -> OutlinedTextField(
                        value = textValue,
                        onValueChange = {
                            if (it.isEmpty() || it == "-" || it.toIntOrNull() != null) {
                                textValue = it
                            }
                        },
                        label = { Text(variable.label) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = false,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp)
                    )
                    VariableType.appSelector -> {
                        val selectedApps = remember { mutableStateListOf<String>() }
                        SelectAppsDialog(selectedApps, onDismiss, onConfirm = {
                            textValue = json.encodeToString(selectedApps.toSet())
                            onSave(variable.name, textValue.ifBlank { variable.getDefaultValue() })
                            onDismiss()
                        })
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            onDismiss()
                            onSave(variable.name, textValue.ifBlank { "Not set" })
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun DaysOfWeekSelectorDialog(
    initialSelected: Set<DayOfWeek>,
    onSelectionChanged: (Set<DayOfWeek>) -> Unit
) {
    var selectedDays by remember { mutableStateOf(initialSelected) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        LazyColumn(
            modifier = Modifier
                .heightIn(max = 200.dp)
                .padding(8.dp)
        ) {
            items(DayOfWeek.entries) { day ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedDays =
                                if (selectedDays.contains(day)) selectedDays - day else selectedDays + day
                            onSelectionChanged(selectedDays)
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    Checkbox(
                        checked = selectedDays.contains(day),
                        onCheckedChange = null
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = day.name,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun SaveConfirmationDialog(
    allVariablesFilled: Boolean,
    unfilledCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painter = painterResource(R.drawable.baseline_check_24),
                contentDescription = null,
                tint = if (allVariablesFilled)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = if (allVariablesFilled) "Save Quest?" else "Incomplete Quest",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (allVariablesFilled) {
                    "All variables have been configured. Save this Quest configuration?"
                } else {
                    "You have $unfilledCount unfilled variable${if (unfilledCount != 1) "s" else ""}. "
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = allVariablesFilled,
                colors = if (allVariablesFilled) {
                    ButtonDefaults.buttonColors()
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp)
    )
}
