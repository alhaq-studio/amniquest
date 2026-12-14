package com.alhaq.amniquest.app.screens.launcher

import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import kotlin.math.abs
import com.alhaq.amniquest.app.theme.backgrounds.HomeBackgroundRenderer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.navigation.LauncherDialogRoutes
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.components.TopBarActions
import com.alhaq.amniquest.app.screens.launcher.dialogs.DonationsDialog
import com.alhaq.amniquest.app.screens.launcher.dialogs.LauncherDialog
import com.alhaq.amniquest.app.screens.quest.setup.deep_focus.SelectAppsDialog
import com.alhaq.amniquest.app.theme.LocalCustomTheme
import com.alhaq.amniquest.app.theme.smoothRed
import com.alhaq.amniquest.core.core.utils.VibrationHelper
import com.alhaq.amniquest.core.services.LockScreenService
import com.alhaq.amniquest.core.services.performLockScreenAction
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.core.core.utils.managers.isAccessibilityServiceEnabled
import com.alhaq.amniquest.core.core.utils.managers.isSetToDefaultLauncher
import com.alhaq.amniquest.core.core.utils.managers.openAccessibilityServiceScreen
import com.alhaq.amniquest.core.core.utils.managers.openDefaultLauncherSettings
import java.lang.reflect.Method

data class SidePanelItem(
    val icon: Int,
    val onClick: () -> Unit,
    val contentDesc: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun HomeScreen(
    navController: NavController?,
    viewModel: HomeScreenViewModel,
) {
    val context = LocalContext.current

    val time by viewModel.time
    val customizationInfo by viewModel.customizationInfo
    val questList by viewModel.questList.collectAsState()

    val completedQuests by viewModel.completedQuests.collectAsState()
    val remainingTodayCount by viewModel.remainingTodayCount.collectAsState()
    val shortcuts = viewModel.shortcuts
    val tempShortcuts = viewModel.tempShortcuts
    val coins by viewModel.coins.collectAsState()
    val streak by viewModel.currentStreak.collectAsState()
    var isAppSelectorVisible by remember { mutableStateOf(false) }
    val openShortcutPicker = {
        tempShortcuts.clear()
        tempShortcuts.addAll(shortcuts)
        isAppSelectorVisible = true
    }

    val isPrivacyModeEnabled = customizationInfo.habitPrivacyMode
    var isPrivateQuestsUnlocked by remember { mutableStateOf(false) }

    val triggerBiometricUnlock = remember(context) {
        { onSuccess: () -> Unit ->
            val activity = context as? androidx.fragment.app.FragmentActivity
            if (activity != null) {
                val executor = androidx.core.content.ContextCompat.getMainExecutor(activity)
                val biometricPrompt = androidx.biometric.BiometricPrompt(
                    activity,
                    executor,
                    object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                            super.onAuthenticationSucceeded(result)
                            onSuccess()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            super.onAuthenticationError(errorCode, errString)
                        }
                    }
                )

                val promptInfo = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock Private Quests")
                    .setSubtitle("Authenticate to view and interact with your habits")
                    .setAllowedAuthenticators(
                        androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    .build()

                try {
                    biometricPrompt.authenticate(promptInfo)
                } catch (e: Exception) {
                    onSuccess()
                }
            } else {
                onSuccess()
            }
        }
    }


    val sidePanelItems = listOf<SidePanelItem>(
        SidePanelItem(
            R.drawable.ic_profile,
            { navController?.navigate(RootRoute.UserInfo.route) { launchSingleTop = true } },
            "Profile"
        ),
        SidePanelItem(
            R.drawable.ic_customize,
            { navController?.navigate(RootRoute.Customize.route) { launchSingleTop = true } },
            "Customize"
        ),
        SidePanelItem(
            R.drawable.ic_store,
            { navController?.navigate(RootRoute.Store.route) { launchSingleTop = true } },
            "Store"
        ),
        SidePanelItem(
            com.alhaq.amniquest.data.R.drawable.ic_analytics,
            { navController?.navigate(RootRoute.ListAllQuest.route) { launchSingleTop = true } },
            "Quest Analytics"
        ),
        SidePanelItem(
            com.alhaq.amniquest.data.R.drawable.ic_quest_add,
            { navController?.navigate(RootRoute.SelectTemplates.route) { launchSingleTop = true } },
            "Add Quest"
        )
    )

    var isAllQuestsDialogVisible by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "floating")
    val swipeIconAnimation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -10f, // move up 10 dp (negative is up in Compose)
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "offsetY"
    )

    val showDonationDialog by viewModel.showDonationsDialog.collectAsState()

    val hapticFeedback = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var isDoubleTapToSleepEnabled by remember { mutableStateOf(false) }
    var isDefaultLauncher by remember { mutableStateOf(isSetToDefaultLauncher(context)) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isDoubleTapToSleepEnabled = com.alhaq.amniquest.BuildConfig.IS_FDROID && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isAccessibilityServiceEnabled(
                    context,
                    LockScreenService::class.java
                )
                isDefaultLauncher = isSetToDefaultLauncher(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            isDefaultLauncher = isSetToDefaultLauncher(context)
        }
    }


    // duck tape fix, trying to figure out a different way to do it without problems
    LaunchedEffect(Unit) {
        viewModel.handleCheckStreakFailure()
        viewModel.filterQuests()
    }


    BackHandler(isAppSelectorVisible || isAllQuestsDialogVisible) {
        if (isAppSelectorVisible) isAppSelectorVisible = false
        if (isAllQuestsDialogVisible) isAllQuestsDialogVisible = false
    }

    if (showDonationDialog) {
        DonationsDialog {
            viewModel.hideDonationDialog()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }) { innerPadding ->

        if (isAppSelectorVisible) {
            SelectAppsDialog(
                tempShortcuts,
                onDismiss = { isAppSelectorVisible = false },
                onConfirm = {
                    viewModel.saveShortcuts()
                    isAppSelectorVisible = false
                })
        }
        if (isAllQuestsDialogVisible) {
            LauncherDialog(
                onDismiss = { isAllQuestsDialogVisible = false },
                rootNavController = navController,
                startDestination = LauncherDialogRoutes.ShowAllQuest.route
            )
        }


        val openAppList = {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            navController?.navigate(RootRoute.AppList.route) {
                launchSingleTop = true
            }
        }
        val openNotificationPanel = {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                context.getSystemService("statusbar")?.let { service ->
                    val statusbarManager = Class.forName("android.app.StatusBarManager")
                    val expand: Method = statusbarManager.getMethod("expandNotificationsPanel")
                    expand.invoke(service)
                }
            } catch (e: Exception) {
                Log.e("HomeScreen", "Error opening notification panel.", e)
            }
        }
        val openWidgetScreen = {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            navController?.navigate(RootRoute.WidgetScreen.route) {
                launchSingleTop = true
            }
        }
        val openCommunityHub = {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            navController?.navigate(RootRoute.CommunityHub.route) {
                launchSingleTop = true
            }
        }

        val homeNestedScrollConnection = remember(navController) {
            object : NestedScrollConnection {
                var accumY = 0f
                var accumX = 0f
                var triggered = false

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                    if (consumed.y != 0f) {
                        accumY = 0f
                    } else {
                        accumY += available.y
                    }
                    accumX += available.x

                    if (!triggered) {
                        if (abs(accumY) > abs(accumX)) {
                            if (accumY < -28f) {
                                triggered = true
                                openAppList()
                            } else if (accumY > 40f) {
                                triggered = true
                                openNotificationPanel()
                            }
                        } else if (accumX < -28f) {
                            triggered = true
                            openWidgetScreen()
                        } else if (accumX > 28f) {
                            triggered = true
                            openCommunityHub()
                        }
                    }
                    return Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    accumY = 0f
                    accumX = 0f
                    triggered = false
                    return Velocity.Zero
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(homeNestedScrollConnection)
                .pointerInput(Unit) {
                    var totalDragX = 0f
                    var totalDragY = 0f
                    var gestureHandled = false

                    detectDragGestures(
                        onDragStart = {
                            totalDragX = 0f
                            totalDragY = 0f
                            gestureHandled = false
                        },
                        onDragEnd = {
                            totalDragX = 0f
                            totalDragY = 0f
                            gestureHandled = false
                        },
                        onDragCancel = {
                            totalDragX = 0f
                            totalDragY = 0f
                            gestureHandled = false
                        },
                        onDrag = { change, dragAmount ->
                            totalDragX += dragAmount.x
                            totalDragY += dragAmount.y

                            if (!gestureHandled) {
                                val absX = abs(totalDragX)
                                val absY = abs(totalDragY)

                                if (absY > absX && absY > 28f) {
                                    if (totalDragY < -28f) {
                                        // Swipe UP -> App List
                                        gestureHandled = true
                                        change.consume()
                                        openAppList()
                                    } else if (totalDragY > 40f) {
                                        // Swipe DOWN -> Notification Panel
                                        gestureHandled = true
                                        change.consume()
                                        openNotificationPanel()
                                    }
                                } else if (absX > absY && absX > 28f) {
                                    if (totalDragX < -28f) {
                                        // Swipe LEFT -> Widget Screen
                                        gestureHandled = true
                                        change.consume()
                                        openWidgetScreen()
                                    } else if (totalDragX > 28f) {
                                        // Swipe RIGHT (Left Nav) -> Community Hub
                                        gestureHandled = true
                                        change.consume()
                                        openCommunityHub()
                                    }
                                }
                            }
                        }
                    )
                }
                .pointerInput(isDoubleTapToSleepEnabled) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isDoubleTapToSleepEnabled) {
                                performLockScreenAction()
                            } else if (com.alhaq.amniquest.BuildConfig.IS_FDROID) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Enable Accessibility Service to use double-tap to sleep.",
                                        actionLabel = "Open",
                                        duration = SnackbarDuration.Short
                                    ).also { result ->
                                        if (result == SnackbarResult.ActionPerformed) {
                                            openAccessibilityServiceScreen(
                                                context,
                                                LockScreenService::class.java
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        onLongPress = {
                            navController?.navigate(RootRoute.Customize.route) {
                                launchSingleTop = true
                            }
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    )
                }
        ) {
            HomeBackgroundRenderer(
                backgroundName = customizationInfo.equippedBackground,
                scale = customizationInfo.bgScale,
                offsetX = customizationInfo.bgOffsetX,
                offsetY = customizationInfo.bgOffsetY,
                dim = customizationInfo.bgDim,
                customWallpaperPath = customizationInfo.customWallpaperPath
            )
            LocalCustomTheme.current.ThemeObjects(innerPadding)

            val displayQuests = remember(questList, completedQuests, isPrivacyModeEnabled, isPrivateQuestsUnlocked) {
                questList.map { baseQuest ->
                    val isFailed = QuestHelper.isTimeOver(baseQuest)
                    val isCompleted = completedQuests.contains(baseQuest.id)
                    val isHidden = isPrivacyModeEnabled && !isPrivateQuestsUnlocked
                    val canQuickComplete = !isHidden &&
                        !isCompleted &&
                        baseQuest.integration_id == BaseIntegrationId.SWIFT_MARK &&
                        QuestHelper.isInTimeRange(baseQuest)

                    HomeQuestDisplayItem(
                        id = baseQuest.id,
                        title = baseQuest.title,
                        isCompleted = isCompleted,
                        isFailed = isFailed,
                        isHidden = isHidden,
                        canQuickComplete = canQuickComplete,
                        onClick = {
                            if (isHidden) {
                                triggerBiometricUnlock {
                                    isPrivateQuestsUnlocked = true
                                    navController?.navigate(RootRoute.ViewQuest.route + baseQuest.id) {
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                                navController?.navigate(RootRoute.ViewQuest.route + baseQuest.id) {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onQuickComplete = {
                            VibrationHelper.vibrate(50)
                            viewModel.quickCompleteSwiftMark(baseQuest)
                        }
                    )
                }
            }

            val displayShortcuts = remember(shortcuts.toList(), context) {
                buildList {
                    add(
                        HomeShortcutDisplayItem(
                            label = "Stats",
                            onClick = {
                                navController?.navigate(RootRoute.StatsHub.route) {
                                    launchSingleTop = true
                                }
                            },
                            onLongClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                openShortcutPicker()
                            }
                        )
                    )
                    shortcuts.forEach { pkg ->
                        val name = try {
                            val appInfo = context.packageManager.getApplicationInfo(pkg, 0)
                            appInfo.loadLabel(context.packageManager).toString()
                        } catch (_: Exception) {
                            pkg
                        }
                        add(
                            HomeShortcutDisplayItem(
                                label = name,
                                onClick = {
                                    val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                                    intent?.let { context.startActivity(it) }
                                },
                                onLongClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    openShortcutPicker()
                                }
                            )
                        )
                    }
                }
            }

            HomeLayoutContent(
                customizationInfo = customizationInfo,
                timeText = time,
                coins = coins,
                streak = streak,
                quests = displayQuests,
                remainingTodayCount = remainingTodayCount,
                shortcuts = displayShortcuts,
                sidePanelItems = sidePanelItems,
                showDefaultLauncherBanner = !isDefaultLauncher,
                swipeIconOffsetDp = swipeIconAnimation,
                onCoinsClick = { navController?.navigate(RootRoute.Store.route) { launchSingleTop = true } },
                onStreakClick = { navController?.navigate(RootRoute.ListAllQuest.route) { launchSingleTop = true } },
                onClockClick = {
                    try {
                        val intent = android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).apply {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        try {
                            val intent = android.content.Intent(android.provider.AlarmClock.ACTION_SET_ALARM).apply {
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (e2: Exception) {
                            navController?.navigate(RootRoute.Customize.route) {
                                launchSingleTop = true
                            }
                        }
                    }
                },
                onClockLongClick = {
                    navController?.navigate(RootRoute.Customize.route) {
                        launchSingleTop = true
                    }
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onAddQuestsClick = { navController?.navigate(RootRoute.SelectTemplates.route) },
                onExpandQuestsClick = { isAllQuestsDialogVisible = true },
                onAddShortcutsClick = { openShortcutPicker() },
                onDefaultLauncherClick = { openDefaultLauncherSettings(context) },
                onSettingsClick = {
                    navController?.navigate(RootRoute.SettingsScreen.route) {
                        launchSingleTop = true
                    }
                },
                onSwipeUpClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    navController?.navigate(RootRoute.AppList.route) {
                        launchSingleTop = true
                    }
                }
            )

        }
    }
}