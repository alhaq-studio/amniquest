package com.alhaq.amniquest.app.screens.onboard

import android.Manifest
import android.app.Activity
import android.content.Context.MODE_PRIVATE
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat.startForegroundService
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.alhaq.amniquest.MainActivity
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTokens
import com.alhaq.amniquest.app.screens.onboard.subscreens.SelectApps
import com.alhaq.amniquest.app.screens.onboard.subscreens.TermsScreen
import com.alhaq.amniquest.core.core.utils.managers.checkNotificationPermission
import com.alhaq.amniquest.core.core.utils.managers.checkUsagePermission
import com.alhaq.amniquest.core.core.utils.managers.isSetToDefaultLauncher
import com.alhaq.amniquest.core.core.utils.managers.openDefaultLauncherSettings
import com.alhaq.amniquest.core.services.AppBlockerService
import com.alhaq.amniquest.core.utils.SupervisionManager
import com.alhaq.amniquest.core.utils.reminder.NotificationScheduler

private data class StarterQuestOption(
    val id: String,
    val title: String,
    val subtitle: String
)

private val starterQuestCatalog = listOf(
    StarterQuestOption("no-phone-morning", "No Phone First 30 Mins", "Protect your first 30 minutes awake"),
    StarterQuestOption("gratitude-journal", "Gratitude Journal", "Write 3 things you are grateful for (100% local)"),
    StarterQuestOption("read-book", "Read a Book", "Capture or log daily reading"),
    StarterQuestOption("drink-water", "Drink Water", "Quick daily hydration anchor"),
    StarterQuestOption("fajr-prayer", "Fajr Prayer", "Pre-dawn Islamic prayer with customizable window"),
    StarterQuestOption("quran-daily-anchor", "Qur'an Daily Anchor", "Morning & evening reflection anchor")
)

@Composable
fun OnBoarderView(navController: NavHostController) {

    val viewModel: OnboarderViewModel = hiltViewModel()
    val context = LocalContext.current
    var isDefaultLauncher by remember { mutableStateOf(isSetToDefaultLauncher(context)) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isDefaultLauncher = isSetToDefaultLauncher(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            isDefaultLauncher = isSetToDefaultLauncher(context)
        }
    }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ -> }
    )
    val isTosAccepted = remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        isTosAccepted.value = context.getSharedPreferences("terms", MODE_PRIVATE).getBoolean("isAccepted", false)
    }

    val selectedStarterIds = remember {
        mutableStateListOf("no-phone-morning", "gratitude-journal")
    }
    val selectedThemeName = remember { mutableStateOf("Paper Light") }
    val isUnderConsentAge = remember { mutableStateOf<Boolean?>(null) }
    val supervisedModeEnabled = remember { mutableStateOf(false) }
    val supervisionPin = remember { mutableStateOf("") }
    val supervisionPinConfirm = remember { mutableStateOf("") }
    val supervisionPinError = remember { mutableStateOf<String?>(null) }
    val safetyPageNextEnabled = remember { mutableStateOf(true) }

    val onboardingPages = listOf(
        // Step 1: Offline-First Welcome & Distracting Apps
        OnboardingContent.CustomPage(
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = AmniTokens.ScreenHorizontalPadding)
                        .padding(top = AmniTokens.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(AmniTokens.SectionSpacing)
                ) {
                    Text(
                        text = "Calm Launcher, Real-Life Habits",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "100% offline-first and private on your device. Optionally select distracting apps to guard during focus windows.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SelectApps(
                        showHeader = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        ),
        // Step 2: Choose Light or Dark Theme Pack
        OnboardingContent.CustomPage(
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = AmniTokens.ScreenHorizontalPadding)
                        .padding(top = AmniTokens.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(AmniTokens.SectionSpacing)
                ) {
                    Text(
                        text = "Choose Your Look",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pick your starting theme pack. You can customize layouts, widgets, and colors anytime in Customize.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val options = listOf(
                        Triple(
                            "Paper Light",
                            "Light (Default)",
                            "Light Split layout, Heat Map widget, Minimal Pill icons, Paper Grain backdrop"
                        ),
                        Triple(
                            "Obsidian Bento",
                            "Dark",
                            "Bento Top layout, Bento Heatmap Card, Vibrant Accent icons, Bento Dark backdrop"
                        )
                    )
                    options.forEach { (themeKey, title, subtitle) ->
                        val isSelected = selectedThemeName.value == themeKey
                        AmniSectionCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedThemeName.value = themeKey
                                    viewModel.applyThemeBundle(themeKey)
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$title — $themeKey",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isSelected) "Selected" else "Select",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        ),
        // Step 2: Seed 1-3 Starter Quests
        OnboardingContent.CustomPage(
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(AmniTokens.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(AmniTokens.SectionSpacing)
                ) {
                    Text(
                        text = "Start With 1-3 Tiny Anchors",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Research shows starting with a small set of 2-minute habits beats tracking everything at once. You can customize or skip anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    starterQuestCatalog.forEach { option ->
                        val isSelected = option.id in selectedStarterIds
                        AmniSectionCard(
                            onClick = {
                                if (isSelected) {
                                    selectedStarterIds.remove(option.id)
                                } else {
                                    selectedStarterIds.add(option.id)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = null
                                )
                                Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ),
        // Step 3: Optional Permissions Checklist (Never Hard-Gated)
        OnboardingContent.CustomPage(
            content = {
                val hasNotif = checkNotificationPermission(context)
                val hasUsage = checkUsagePermission(context)
                val hasOverlay = Settings.canDrawOverlays(context)
                val hasExactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    NotificationScheduler(context).alarmManager.canScheduleExactAlarms()
                } else true

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(AmniTokens.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(AmniTokens.SectionSpacing)
                ) {
                    Text(
                        text = "Optional Permissions",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Grant only what you want to use now. You can skip any permission and enable it later in Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    PermissionChecklistRow(
                        title = "Quest Reminders",
                        subtitle = "Timely cue notifications for your scheduled windows",
                        granted = hasNotif,
                        onGrant = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                    PermissionChecklistRow(
                        title = "Usage Access",
                        subtitle = "Enables local screen-time insights and distraction blocking",
                        granted = hasUsage,
                        onGrant = {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                    )
                    PermissionChecklistRow(
                        title = "Display Over Other Apps",
                        subtitle = "Shows mindful pause overlays when a guarded app opens",
                        granted = hasOverlay,
                        onGrant = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    "package:${context.packageName}".toUri()
                                )
                            )
                        }
                    )
                    PermissionChecklistRow(
                        title = "Exact Alarms",
                        subtitle = "Keeps prayer and habit window reminders accurate",
                        granted = hasExactAlarm,
                        onGrant = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                            }
                        }
                    )
                }
            }
        ),
        // Step 4: Age Group & Optional Supervision Defaults
        OnboardingContent.CustomPage(
            isNextEnabled = safetyPageNextEnabled,
            onNextPressed = {
                val underAge = isUnderConsentAge.value ?: false
                if (supervisedModeEnabled.value) {
                    val pin = supervisionPin.value.trim()
                    if (pin.length != 6 || !pin.all { it.isDigit() }) {
                        supervisionPinError.value = "Enter a 6-digit Supervision PIN"
                        return@CustomPage false
                    }
                    if (pin != supervisionPinConfirm.value.trim()) {
                        supervisionPinError.value = "PIN confirmation does not match"
                        return@CustomPage false
                    }
                }
                supervisionPinError.value = null
                val store = SupervisionManager.store(context)
                store.recordAgeGate(isUnderConsentAge = underAge)
                store.setAllowUsernameInvites(false)
                if (supervisedModeEnabled.value) {
                    store.setSupervised(true, newPin = supervisionPin.value.trim())
                } else if (!underAge) {
                    store.setSupervised(false)
                }
                true
            },
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(AmniTokens.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(AmniTokens.SectionSpacing)
                ) {
                    Text(
                        text = "Safety & Privacy Defaults",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "AmniQuest works 100% offline by default. Select an age group to apply the right privacy protections.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Age Group (Optional)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = isUnderConsentAge.value == false,
                                    onClick = { isUnderConsentAge.value = false },
                                    label = { Text("16 or older") }
                                )
                                FilterChip(
                                    selected = isUnderConsentAge.value == true,
                                    onClick = {
                                        isUnderConsentAge.value = true
                                        supervisedModeEnabled.value = true
                                    },
                                    label = { Text("Under 16 (Offline Lock)") }
                                )
                            }
                            if (isUnderConsentAge.value == true) {
                                Text(
                                    text = "Under-16 mode keeps all quests, stats, and reflections 100% offline with cloud community features disabled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    AmniSectionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Supervised Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Lock cloud community access and username invites behind a parent PIN.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = supervisedModeEnabled.value,
                                    onCheckedChange = { checked ->
                                        supervisedModeEnabled.value = checked
                                        supervisionPinError.value = null
                                    }
                                )
                            }
                            if (supervisedModeEnabled.value) {
                                OutlinedTextField(
                                    value = supervisionPin.value,
                                    onValueChange = { raw ->
                                        supervisionPin.value = raw.filter { it.isDigit() }.take(6)
                                        supervisionPinError.value = null
                                    },
                                    label = { Text("6-Digit Supervision PIN") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = supervisionPinConfirm.value,
                                    onValueChange = { raw ->
                                        supervisionPinConfirm.value = raw.filter { it.isDigit() }.take(6)
                                        supervisionPinError.value = null
                                    },
                                    label = { Text("Confirm 6-Digit PIN") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                supervisionPinError.value?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ),
        // Step 5: Ready & Optional Default Launcher
        OnboardingContent.CustomPage(
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(AmniTokens.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "You Are Ready",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (selectedStarterIds.isNotEmpty()) {
                            "${selectedStarterIds.size} starter quest(s) will be added to your calm home screen. Cloud sync remains optional in Settings."
                        } else {
                            "You can add quests anytime from your calm home screen. Cloud sync remains optional in Settings."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    if (!isDefaultLauncher) {
                        AmniPrimaryButton(
                            text = "Set as Default Launcher (Optional)",
                            icon = Icons.Default.CheckCircle,
                            onClick = { openDefaultLauncherSettings(context) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        )
    )

    if (isTosAccepted.value) {
        OnBoarderView(
            viewModel,
            onFinishOnboarding = {
                viewModel.applyThemeBundle(selectedThemeName.value)
                viewModel.seedStarterQuests(selectedStarterIds.toSet())
                try {
                    startForegroundService(context, Intent(context, AppBlockerService::class.java))
                } catch (e: Exception) {
                    android.util.Log.e("OnboardingScreen", "Failed to start AppBlockerService: ${e.message}")
                }
                val data = context.getSharedPreferences("onboard", MODE_PRIVATE)
                data.edit { putBoolean("onboard", true) }
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                context.startActivity(intent)
                (context as? Activity)?.finish()
            },
            pages = onboardingPages
        )
    } else {
        TermsScreen(isTosAccepted)
    }
}

@Composable
private fun PermissionChecklistRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    AmniSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Text(
                    text = "Granted",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                OutlinedButton(onClick = onGrant) {
                    Text("Grant")
                }
            }
        }
    }
}
