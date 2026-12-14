package com.alhaq.amniquest.app.screens.launcher

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
import com.alhaq.amniquest.app.screens.components.FormFactorPreviews
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import com.alhaq.amniquest.ClockFontPacks
import com.alhaq.amniquest.ClockPack
import com.alhaq.amniquest.HomeIconPacks
import com.alhaq.amniquest.LayoutPack
import com.alhaq.amniquest.R
import com.alhaq.amniquest.ThemePreview
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.clockPacks
import com.alhaq.amniquest.layoutPacks
import com.alhaq.amniquest.themeBundles
import com.alhaq.amniquest.app.screens.components.AmniBadge
import com.alhaq.amniquest.app.screens.components.AmniDialogSurface
import com.alhaq.amniquest.app.screens.components.AmniFilterChip
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniSecondaryButton
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.app.theme.LauncherTheme
import com.alhaq.amniquest.app.theme.backgrounds.CUSTOM_WALLPAPER_NAME
import com.alhaq.amniquest.app.theme.backgrounds.HomeBackgroundRenderer
import com.alhaq.amniquest.app.theme.backgrounds.saveCustomWallpaperFromUri
import com.alhaq.amniquest.app.theme.customThemes.BaseTheme
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.getCurrentTime12Hr
import com.alhaq.amniquest.core.core.utils.getCurrentTime24Hr
import com.alhaq.amniquest.core.core.utils.toHex
import com.alhaq.amniquest.data.CustomizationInfo
import com.alhaq.amniquest.homeWidgets
import com.alhaq.amniquest.themes
import javax.inject.Inject

enum class CustomizeCategory(val simpleName: String) {
    THEME("Theme"),
    LAYOUT("Layout"),
    CLOCK("Clock"),
    HOME_WIDGET("Home Widget"),
    WALLPAPERS("Wallpapers"),
}

@HiltViewModel
class CustomizeViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {
    var selectedCategory by mutableStateOf(CustomizeCategory.THEME)
        private set

    var customizationInfo by mutableStateOf(userRepository.customizationInfoState.value.deepCopy())
        private set

    val purchasedThemes: List<String> get() = customizationInfo.purchasedThemes.toList()
    val purchasedWidgets: List<String> get() = customizationInfo.purchasedWidgets.toList()
    val purchasedBackgrounds: List<String> get() = customizationInfo.purchasedBackgrounds.toList()
    val equippedTheme: String get() = customizationInfo.equippedTheme
    val equippedWidget: String get() = customizationInfo.equippedWidget
    val equippedBackground: String get() = customizationInfo.equippedBackground
    val customWallpaperPath: String? get() = customizationInfo.customWallpaperPath

    fun selectCategory(category: CustomizeCategory) {
        selectedCategory = category
    }

    fun updateCustomization(transform: CustomizationInfo.() -> CustomizationInfo) {
        val updated = customizationInfo.deepCopy().transform()
        customizationInfo = updated
        userRepository.userInfo.customization_info = updated.deepCopy()
        userRepository.saveUserInfo()
    }

    fun equipTheme(theme: String) {
        val bundle = themeBundles[theme]
        updateCustomization {
            if (bundle != null) {
                purchasedBackgrounds.add(bundle.background)
                purchasedWidgets.add(bundle.widget)
                copy(
                    equippedTheme = theme,
                    homeLayout = bundle.homeLayout,
                    equippedBackground = bundle.background,
                    equippedWidget = bundle.widget,
                    clockStyle = bundle.clockStyle,
                    clockSizeSp = bundle.clockSizeSp,
                    textFont = bundle.textFont,
                    iconPack = bundle.iconPack
                )
            } else {
                copy(equippedTheme = theme)
            }
        }
    }

    fun applyLayoutPack(pack: LayoutPack) {
        updateCustomization {
            copy(
                homeLayout = pack.homeLayout,
                iconPack = pack.iconPack
            )
        }
    }

    fun applyClockPack(pack: ClockPack) {
        updateCustomization {
            copy(
                clockStyle = pack.clockStyle,
                clockSizeSp = pack.clockSizeSp,
                textFont = pack.textFont
            )
        }
    }

    fun equipWidget(key: String) {
        updateCustomization { copy(equippedWidget = key) }
    }

    fun equipBackground(bg: String) {
        updateCustomization { copy(equippedBackground = bg) }
    }

    fun setCustomWallpaper(path: String) {
        updateCustomization {
            copy(
                customWallpaperPath = path,
                equippedBackground = CUSTOM_WALLPAPER_NAME
            )
        }
    }

    fun resetThemeSettings() {
        equipTheme("Pitch Black")
    }

    fun resetWallpaperTransform() {
        updateCustomization {
            copy(
                equippedBackground = "Solid Minimal",
                bgScale = 1.0f,
                bgOffsetX = 0f,
                bgOffsetY = 0f,
                bgDim = 0.2f
            )
        }
    }

    fun resetWidgetTransform() {
        updateCustomization {
            copy(
                showWidget = true,
                equippedWidget = "Heat Map",
                widgetScale = 1.0f,
                widgetOffsetX = 0f,
                widgetOffsetY = 0f,
                widgetAlpha = 1.0f
            )
        }
    }

    fun resetLayoutSettings() {
        updateCustomization {
            copy(
                homeLayout = "Classic",
                iconPack = "Default",
                showClock = true,
                showWidget = true,
                showTodayQuestsHeader = true,
                todayQuestsTitle = "Today's Quests",
                todayQuestsSizeSp = 28f,
                todayQuestsOffsetX = 0f,
                todayQuestsOffsetY = 0f,
                showQuestsSection = true,
                questItemSizeSp = 22f,
                showShortcuts = true,
                shortcutSizeSp = 20f,
                showCoins = true,
                showStreak = true,
                showBottomDock = true,
                showSwipeUpHint = true
            )
        }
    }

    fun resetClockSettings() {
        updateCustomization {
            copy(
                showClock = true,
                clockStyle = "Bold",
                clockSizeSp = 42f,
                clockOffsetX = 0f,
                clockOffsetY = 0f,
                is24Hr = false,
                textFont = "Default"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeScreen(
    navController: NavController,
    viewModel: CustomizeViewModel = hiltViewModel(),
    currentTheme: MutableState<BaseTheme>
) {
    val context = LocalContext.current
    val info = viewModel.customizationInfo
    var selectedThemeItem by remember { mutableStateOf<BaseTheme?>(null) }
    var selectedWidgetItem by remember { mutableStateOf<String?>(null) }
    var selectedLayoutPackItem by remember { mutableStateOf<LayoutPack?>(null) }
    var previewOverrideInfo by remember { mutableStateOf<CustomizationInfo?>(null) }
    var showSuccessMessage by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    var isFullScreenPreview by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val path = saveCustomWallpaperFromUri(context, uri)
            if (path != null) {
                viewModel.setCustomWallpaper(path)
                showSuccessMessage = Triple("Custom Wallpaper updated", "Go Back") {
                    navController.popBackStack()
                }
            }
        }
    }

    BackHandler(isFullScreenPreview) {
        isFullScreenPreview = false
        previewOverrideInfo = null
    }

    LaunchedEffect(info.showClock, info.showWidget) {
        if (viewModel.selectedCategory == CustomizeCategory.CLOCK && !info.showClock) {
            viewModel.selectCategory(CustomizeCategory.LAYOUT)
        } else if (viewModel.selectedCategory == CustomizeCategory.HOME_WIDGET && !info.showWidget) {
            viewModel.selectCategory(CustomizeCategory.LAYOUT)
        }
    }

    showSuccessMessage?.let { message ->
        LaunchedEffect(message) {
            val result = snackbarHostState.showSnackbar(
                message = message.first,
                actionLabel = message.second,
            )
            if (result == SnackbarResult.ActionPerformed) {
                message.third.invoke()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                AmniTopBar(
                    title = "Customize",
                    onBack = { navController.navigateUp() },
                    actions = {
                        TextButton(onClick = { navController.navigate(RootRoute.Store.route) }) {
                            Text(
                                text = "Store",
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { isFullScreenPreview = true }) {
                            Text(
                                text = "Preview",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            },
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState)
            },
        ) { paddingValues ->
            val screenWidthDp = LocalConfiguration.current.screenWidthDp
            val isWideScreen = screenWidthDp >= 600

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isWideScreen) Modifier.widthIn(max = 960.dp) else Modifier)
                ) {
                    CategorySelector(
                        selectedCategory = viewModel.selectedCategory,
                        info = info,
                        onCategorySelected = { viewModel.selectCategory(it) }
                    )

                    // Pinned compact preview card (stays visible while scrolling controls below)
                    CategoryPreviewCard(
                        category = viewModel.selectedCategory,
                        customizationInfo = info,
                        fallbackTheme = currentTheme.value,
                        onShowWidget = { viewModel.updateCustomization { copy(showWidget = true) } },
                        onShowClock = { viewModel.updateCustomization { copy(showClock = true) } },
                        onFullScreenPreview = { isFullScreenPreview = true },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .then(if (isWideScreen) Modifier.widthIn(max = 540.dp).align(Alignment.CenterHorizontally) else Modifier)
                    )

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                    when (viewModel.selectedCategory) {
                        CustomizeCategory.THEME -> {
                            items(viewModel.purchasedThemes) { themeKey ->
                                themes[themeKey]?.let { themeObj ->
                                    ItemCard(
                                        isItemEquipped = themeKey == viewModel.equippedTheme,
                                        onClick = { selectedThemeItem = themeObj },
                                        name = themeObj.name,
                                        icon = R.drawable.ic_customize,
                                        description = themeObj.description,
                                    )
                                }
                            }
                            item {
                                ResetToDefaultButton(
                                    label = "Reset Theme to Default",
                                    onClick = {
                                        viewModel.resetThemeSettings()
                                        themes["Pitch Black"]?.let { currentTheme.value = it }
                                    }
                                )
                            }
                        }

                        CustomizeCategory.LAYOUT -> {
                            item {
                                LayoutControlsCard(
                                    info = info,
                                    onUpdate = { transform -> viewModel.updateCustomization(transform) },
                                    onApplyPack = { pack -> selectedLayoutPackItem = pack },
                                    onReset = { viewModel.resetLayoutSettings() }
                                )
                            }
                        }

                        CustomizeCategory.CLOCK -> {
                            item {
                                ClockControlsCard(
                                    info = info,
                                    onUpdate = { transform -> viewModel.updateCustomization(transform) },
                                    onApplyPack = { pack ->
                                        viewModel.applyClockPack(pack)
                                        showSuccessMessage = Triple("${pack.name} clock applied", "Go Back") {
                                            navController.popBackStack()
                                        }
                                    },
                                    onReset = { viewModel.resetClockSettings() }
                                )
                            }
                        }

                        CustomizeCategory.HOME_WIDGET -> {
                            items(viewModel.purchasedWidgets) { widgetKey ->
                                homeWidgets[widgetKey]?.let {
                                    ItemCard(
                                        isItemEquipped = widgetKey == viewModel.equippedWidget,
                                        onClick = { selectedWidgetItem = widgetKey },
                                        name = widgetKey,
                                        icon = R.drawable.ic_customize,
                                        description = "",
                                    )
                                }
                            }
                            item {
                                WidgetTransformCard(
                                    info = info,
                                    onUpdate = { transform -> viewModel.updateCustomization(transform) },
                                    onReset = { viewModel.resetWidgetTransform() }
                                )
                            }
                        }

                        CustomizeCategory.WALLPAPERS -> {
                            items(viewModel.purchasedBackgrounds) { bgName ->
                                ItemCard(
                                    isItemEquipped = bgName == viewModel.equippedBackground,
                                    onClick = {
                                        viewModel.equipBackground(bgName)
                                        if (bgName == CUSTOM_WALLPAPER_NAME && viewModel.customWallpaperPath.isNullOrBlank()) {
                                            photoPickerLauncher.launch("image/*")
                                        }
                                    },
                                    name = bgName,
                                    icon = R.drawable.ic_customize,
                                    description = if (bgName == CUSTOM_WALLPAPER_NAME) "Gallery photo" else "",
                                )
                            }
                            if (viewModel.equippedBackground == CUSTOM_WALLPAPER_NAME) {
                                item {
                                    AmniPrimaryButton(
                                        text = "Choose Photo from Gallery",
                                        onClick = { photoPickerLauncher.launch("image/*") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            item {
                                WallpaperTransformCard(
                                    info = info,
                                    onUpdate = { transform -> viewModel.updateCustomization(transform) },
                                    onReset = { viewModel.resetWallpaperTransform() }
                                )
                            }
                        }
                    }
                }
            }

            selectedThemeItem?.let { item ->
                val bundle = themeBundles[item.name]
                val bundleText = if (bundle != null) {
                    "${item.description}\n\nIncludes: ${bundle.homeLayout} layout, ${bundle.background} wallpaper, ${bundle.widget} widget, ${bundle.iconPack} icons."
                } else {
                    item.description
                }
                EquipThemeDialog(
                    onDismiss = { selectedThemeItem = null },
                    onEquip = {
                        viewModel.equipTheme(item.name)
                        showSuccessMessage = Triple("${item.name} full theme equipped", "Go Back") {
                            navController.popBackStack()
                        }
                        currentTheme.value = item
                    },
                    equippedItem = viewModel.equippedTheme,
                    title = item.name,
                    description = bundleText,
                    center = {
                        AmniSecondaryButton(
                            text = "Preview",
                            onClick = {
                                val intent = Intent(context, ThemePreview::class.java)
                                intent.putExtra("themeId", item.name)
                                context.startActivity(intent)
                            }
                        )
                        if (item.docLink != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            AmniSecondaryButton(
                                text = "Read Perks",
                                onClick = {
                                    navController.navigate("${RootRoute.DocViewer.route}${item.docLink!!.toHex()}")
                                }
                            )
                        }
                    },
                )
            }

            selectedWidgetItem?.let { widgetName ->
                EquipThemeDialog(
                    onDismiss = { selectedWidgetItem = null },
                    onEquip = {
                        viewModel.equipWidget(widgetName)
                        showSuccessMessage = Triple("$widgetName equipped", "Go Back") {
                            navController.popBackStack()
                        }
                    },
                    equippedItem = viewModel.equippedWidget,
                    title = widgetName,
                    description = "",
                    center = {
                        homeWidgets[widgetName]?.invoke(Modifier.size(200.dp))
                    },
                )
            }

            selectedLayoutPackItem?.let { pack ->
                val packPreviewInfo = info.copy(
                    homeLayout = pack.homeLayout,
                    iconPack = pack.iconPack
                )
                val isAlreadyEquipped = info.homeLayout == pack.homeLayout && info.iconPack == pack.iconPack
                EquipThemeDialog(
                    onDismiss = { selectedLayoutPackItem = null },
                    onEquip = {
                        viewModel.applyLayoutPack(pack)
                        showSuccessMessage = Triple("${pack.name} layout applied", "Go Back") {
                            navController.popBackStack()
                        }
                    },
                    equippedItem = if (isAlreadyEquipped) pack.name else "",
                    title = pack.name,
                    description = "${pack.homeLayout} layout · ${pack.iconPack} dock icons",
                    center = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LayoutPreviewCardBody(
                                customizationInfo = packPreviewInfo,
                                onClick = {
                                    previewOverrideInfo = packPreviewInfo
                                    isFullScreenPreview = true
                                }
                            )
                            AmniSecondaryButton(
                                text = "Full Screen Preview",
                                onClick = {
                                    previewOverrideInfo = packPreviewInfo
                                    isFullScreenPreview = true
                                }
                            )
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = isFullScreenPreview,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                FullScreenHomePreviewOverlay(
                    customizationInfo = previewOverrideInfo ?: info,
                    fallbackTheme = currentTheme.value,
                    onDismiss = {
                        isFullScreenPreview = false
                        previewOverrideInfo = null
                    }
                )
            }
        }
    }
}
}

@Composable
private fun CategoryPreviewCard(
    category: CustomizeCategory,
    customizationInfo: CustomizationInfo,
    fallbackTheme: BaseTheme,
    onShowWidget: () -> Unit,
    onShowClock: () -> Unit,
    onFullScreenPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTheme = themes[customizationInfo.equippedTheme] ?: fallbackTheme
    val previewTitle = when (category) {
        CustomizeCategory.THEME -> activeTheme.name
        CustomizeCategory.LAYOUT -> "${customizationInfo.homeLayout} · ${customizationInfo.iconPack}"
        CustomizeCategory.CLOCK -> "${customizationInfo.textFont} · ${customizationInfo.clockStyle}"
        CustomizeCategory.HOME_WIDGET -> customizationInfo.equippedWidget
        CustomizeCategory.WALLPAPERS -> customizationInfo.equippedBackground
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = previewTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Full Preview",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onFullScreenPreview)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            when (category) {
                CustomizeCategory.THEME -> {
                    val scheme = activeTheme.getRootColorScheme()
                    val extra = activeTheme.getExtraColorScheme()
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onFullScreenPreview),
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.background
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = activeTheme.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ThemeSwatchChip("Primary", scheme.primary, scheme.onSurfaceVariant, Modifier.weight(1f))
                                ThemeSwatchChip("Surface", scheme.surfaceContainerLow, scheme.onSurfaceVariant, Modifier.weight(1f))
                                ThemeSwatchChip("Dock", extra.toolBoxContainer, scheme.onSurfaceVariant, Modifier.weight(1f))
                                ThemeSwatchChip("Heatmap", extra.heatMapCells, scheme.onSurfaceVariant, Modifier.weight(1f))
                            }
                        }
                    }
                }

                CustomizeCategory.HOME_WIDGET -> {
                    var widgetFrameCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .clipToBounds()
                            .onGloballyPositioned { widgetFrameCoords = it }
                            .clickable(onClick = onFullScreenPreview),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!customizationInfo.showWidget) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Widget hidden",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AmniSecondaryButton(text = "Show", onClick = onShowWidget)
                            }
                        } else {
                            val isFullWidthWidget = customizationInfo.equippedWidget in setOf(
                                "Weekly Habit Bar",
                                "Dot Matrix Heatmap",
                                "Bento Heatmap Card"
                            )
                            Box(
                                modifier = Modifier.boundedTransformInFrame(
                                    frameCoordinates = widgetFrameCoords,
                                    desiredScale = if (isFullWidthWidget) {
                                        customizationInfo.widgetScale.coerceAtMost(1.0f) * 0.85f
                                    } else {
                                        customizationInfo.widgetScale * 0.58f
                                    },
                                    desiredOffsetX = customizationInfo.widgetOffsetX * 0.45f,
                                    desiredOffsetY = customizationInfo.widgetOffsetY * 0.45f,
                                    alpha = customizationInfo.widgetAlpha.coerceIn(
                                        HomeCustomizationBounds.MIN_WIDGET_ALPHA,
                                        HomeCustomizationBounds.MAX_WIDGET_ALPHA
                                    )
                                )
                            ) {
                                homeWidgets[customizationInfo.equippedWidget]?.invoke(
                                    if (isFullWidthWidget) Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                                    else Modifier.size(100.dp)
                                )
                            }
                        }
                    }
                }

                CustomizeCategory.WALLPAPERS -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clipToBounds()
                            .clickable(onClick = onFullScreenPreview)
                    ) {
                        HomeBackgroundRenderer(
                            backgroundName = customizationInfo.equippedBackground,
                            scale = customizationInfo.bgScale,
                            offsetX = customizationInfo.bgOffsetX,
                            offsetY = customizationInfo.bgOffsetY,
                            dim = customizationInfo.bgDim,
                            customWallpaperPath = customizationInfo.customWallpaperPath
                        )
                    }
                }

                CustomizeCategory.LAYOUT -> {
                    LayoutPreviewCardBody(
                        customizationInfo = customizationInfo,
                        onClick = onFullScreenPreview
                    )
                }

                CustomizeCategory.CLOCK -> {
                    val previewTime = remember(customizationInfo.is24Hr) {
                        if (customizationInfo.is24Hr) getCurrentTime24Hr() else getCurrentTime12Hr()
                    }
                    var clockFrameCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .clipToBounds()
                            .onGloballyPositioned { clockFrameCoords = it }
                            .clickable(onClick = onFullScreenPreview),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!customizationInfo.showClock) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Clock hidden",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AmniSecondaryButton(text = "Show", onClick = onShowClock)
                            }
                        } else {
                            Text(
                                text = previewTime,
                                fontSize = (customizationInfo.clockSizeSp * 0.85f).coerceIn(20f, 48f).sp,
                                fontWeight = clockStyleToWeight(customizationInfo.clockStyle),
                                fontFamily = clockFontPackToFontFamily(customizationInfo.textFont),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.boundedTransformInFrame(
                                    frameCoordinates = clockFrameCoords,
                                    desiredOffsetX = customizationInfo.clockOffsetX * 0.45f,
                                    desiredOffsetY = customizationInfo.clockOffsetY * 0.45f
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchChip(
    label: String,
    color: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(color)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = labelColor,
            maxLines = 1
        )
    }
}

@Composable
private fun LayoutPreviewCardBody(
    customizationInfo: CustomizationInfo,
    onClick: () -> Unit
) {
    val previewTime = remember(customizationInfo.is24Hr) {
        if (customizationInfo.is24Hr) getCurrentTime24Hr() else getCurrentTime12Hr()
    }
    val layout = customizationInfo.homeLayout
    val questTitle = customizationInfo.todayQuestsTitle.ifBlank { "Today's Quests" }
    val clockFont = when {
        customizationInfo.textFont != "Default" -> clockFontPackToFontFamily(customizationInfo.textFont)
        layout == "Editorial" -> androidx.compose.ui.text.font.FontFamily.Serif
        layout == "Brutalist" -> androidx.compose.ui.text.font.FontFamily.Monospace
        else -> androidx.compose.ui.text.font.FontFamily.Default
    }
    var previewFrameCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(154.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
            .onGloballyPositioned { previewFrameCoords = it }
            .clickable(onClick = onClick)
    ) {
        HomeBackgroundRenderer(
            backgroundName = customizationInfo.equippedBackground,
            scale = customizationInfo.bgScale,
            offsetX = customizationInfo.bgOffsetX,
            offsetY = customizationInfo.bgOffsetY,
            dim = customizationInfo.bgDim,
            customWallpaperPath = customizationInfo.customWallpaperPath
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (customizationInfo.showCoins || customizationInfo.showStreak) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (customizationInfo.showCoins) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = "115",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (customizationInfo.showCoins && customizationInfo.showStreak) {
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (customizationInfo.showStreak) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = "3d",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = if (layout == "Light Split") Alignment.CenterHorizontally else Alignment.Start
            ) {
                if (customizationInfo.showClock) {
                    Text(
                        text = if (layout == "Brutalist") previewTime.uppercase() else previewTime,
                        fontSize = (customizationInfo.clockSizeSp * 0.48f).coerceIn(13f, 26f).sp,
                        fontWeight = clockStyleToWeight(customizationInfo.clockStyle),
                        fontFamily = clockFont,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.boundedTransformInFrame(
                            frameCoordinates = previewFrameCoords,
                            desiredOffsetX = customizationInfo.clockOffsetX * 0.3f,
                            desiredOffsetY = customizationInfo.clockOffsetY * 0.3f
                        )
                    )
                }

                if (customizationInfo.showQuestsSection) {
                    if (layout == "Light Split" || layout == "Focus Carousel" || layout == "Mint Bento") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (customizationInfo.showTodayQuestsHeader) {
                                    Text(
                                        text = if (layout == "Brutalist") questTitle.uppercase() else questTitle,
                                        fontSize = (customizationInfo.todayQuestsSizeSp * 0.45f).coerceIn(10f, 18f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Morning Anchor",
                                    fontSize = (customizationInfo.questItemSizeSp * 0.5f).coerceIn(9f, 14f).sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = 1
                                )
                            }
                            if (customizationInfo.showShortcuts) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
                                ) {
                                    Text(
                                        text = "Stats",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        if (customizationInfo.showTodayQuestsHeader) {
                            Text(
                                text = if (layout == "Brutalist") questTitle.uppercase() else questTitle,
                                fontSize = (customizationInfo.todayQuestsSizeSp * 0.48f).coerceIn(10f, 19f).sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = clockFont,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.boundedTransformInFrame(
                                    frameCoordinates = previewFrameCoords,
                                    desiredOffsetX = customizationInfo.todayQuestsOffsetX * 0.3f,
                                    desiredOffsetY = customizationInfo.todayQuestsOffsetY * 0.3f
                                )
                            )
                        }
                        Text(
                            text = if (layout == "Brutalist") "MORNING ANCHOR" else "Morning Anchor",
                            fontSize = (customizationInfo.questItemSizeSp * 0.5f).coerceIn(9f, 14f).sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (customizationInfo.showBottomDock) "Dock: ${customizationInfo.iconPack}" else "Dock: Hidden",
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (customizationInfo.showWidget) {
                    Text(
                        text = customizationInfo.equippedWidget,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullScreenHomePreviewOverlay(
    customizationInfo: CustomizationInfo,
    fallbackTheme: BaseTheme,
    onDismiss: () -> Unit
) {
    val activeTheme = themes[customizationInfo.equippedTheme] ?: fallbackTheme
    val previewTime = remember(customizationInfo.is24Hr) {
        if (customizationInfo.is24Hr) getCurrentTime24Hr() else getCurrentTime12Hr()
    }
    val sampleQuests = remember {
        listOf(
            HomeQuestDisplayItem("1", "Morning Anchor", false, false, false, false, {}, {}),
            HomeQuestDisplayItem("2", "Daily Reading", true, false, false, false, {}, {}),
            HomeQuestDisplayItem("3", "Evening Walk", false, false, false, false, {}, {})
        )
    }
    val sampleShortcuts = remember {
        listOf(
            HomeShortcutDisplayItem("Stats", {}, {}),
            HomeShortcutDisplayItem("Gallery", {}, {})
        )
    }
    val sampleDockItems = remember(onDismiss) {
        listOf(
            SidePanelItem(R.drawable.ic_profile, onDismiss, "Profile"),
            SidePanelItem(R.drawable.ic_customize, onDismiss, "Customize"),
            SidePanelItem(R.drawable.ic_store, onDismiss, "Store")
        )
    }

    LauncherTheme(
        customTheme = activeTheme,
        is24HrClock = customizationInfo.is24Hr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            HomeBackgroundRenderer(
                backgroundName = customizationInfo.equippedBackground,
                scale = customizationInfo.bgScale,
                offsetX = customizationInfo.bgOffsetX,
                offsetY = customizationInfo.bgOffsetY,
                dim = customizationInfo.bgDim,
                customWallpaperPath = customizationInfo.customWallpaperPath
            )
            activeTheme.ThemeObjects(PaddingValues(0.dp))

            HomeLayoutContent(
                customizationInfo = customizationInfo,
                timeText = previewTime,
                coins = 115,
                streak = 3,
                quests = sampleQuests,
                remainingTodayCount = 2,
                shortcuts = sampleShortcuts,
                sidePanelItems = sampleDockItems,
                showDefaultLauncherBanner = false,
                onCoinsClick = onDismiss,
                onStreakClick = onDismiss,
                onClockClick = onDismiss,
                onClockLongClick = onDismiss,
                onAddQuestsClick = onDismiss,
                onExpandQuestsClick = onDismiss,
                onAddShortcutsClick = onDismiss,
                onDefaultLauncherClick = onDismiss,
                onSettingsClick = onDismiss,
                onSwipeUpClick = onDismiss,
                bottomHintContent = {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .padding(vertical = 6.dp)
                            .align(Alignment.Center)
                    ) {
                        Text(
                            text = "Tap anywhere to return to Customize",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun CompactSectionSurface(
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun WallpaperTransformCard(
    info: CustomizationInfo,
    onUpdate: (CustomizationInfo.() -> CustomizationInfo) -> Unit,
    onReset: () -> Unit
) {
    CompactSectionSurface {
        Text(
            text = "Adjust Wallpaper",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        CompactSliderRow("Zoom", "${(info.bgScale * 100).toInt()}%", info.bgScale, 0.5f..2.5f) {
            onUpdate { copy(bgScale = it) }
        }
        CompactSliderRow("Pan X", "${info.bgOffsetX.toInt()}px", info.bgOffsetX, -300f..300f) {
            onUpdate { copy(bgOffsetX = it) }
        }
        CompactSliderRow("Pan Y", "${info.bgOffsetY.toInt()}px", info.bgOffsetY, -300f..300f) {
            onUpdate { copy(bgOffsetY = it) }
        }
        CompactSliderRow("Dimming", "${(info.bgDim * 100).toInt()}%", info.bgDim, 0.0f..0.8f) {
            onUpdate { copy(bgDim = it) }
        }
        ResetToDefaultButton(label = "Reset Wallpaper to Default", onClick = onReset)
    }
}

@Composable
private fun WidgetTransformCard(
    info: CustomizationInfo,
    onUpdate: (CustomizationInfo.() -> CustomizationInfo) -> Unit,
    onReset: () -> Unit
) {
    CompactSectionSurface {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Show Widget",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = info.showWidget,
                onCheckedChange = { checked -> onUpdate { copy(showWidget = checked) } }
            )
        }

        if (info.showWidget) {
            CompactSliderRow(
                "Scale",
                "${(info.widgetScale * 100).toInt()}%",
                info.widgetScale,
                HomeCustomizationBounds.MIN_WIDGET_SCALE..HomeCustomizationBounds.MAX_WIDGET_SCALE
            ) { onUpdate { copy(widgetScale = it) } }
            CompactSliderRow(
                "Opacity",
                "${(info.widgetAlpha * 100).toInt()}%",
                info.widgetAlpha,
                HomeCustomizationBounds.MIN_WIDGET_ALPHA..HomeCustomizationBounds.MAX_WIDGET_ALPHA
            ) { onUpdate { copy(widgetAlpha = it) } }
            CompactSliderRow(
                "Pan X",
                "${info.widgetOffsetX.toInt()}px",
                info.widgetOffsetX,
                HomeCustomizationBounds.SLIDER_OFFSET_MIN..HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ) { onUpdate { copy(widgetOffsetX = it) } }
            CompactSliderRow(
                "Pan Y",
                "${info.widgetOffsetY.toInt()}px",
                info.widgetOffsetY,
                HomeCustomizationBounds.SLIDER_OFFSET_MIN..HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ) { onUpdate { copy(widgetOffsetY = it) } }
        }

        ResetToDefaultButton(label = "Reset Widget to Default", onClick = onReset)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayoutControlsCard(
    info: CustomizationInfo,
    onUpdate: (CustomizationInfo.() -> CustomizationInfo) -> Unit,
    onApplyPack: (LayoutPack) -> Unit,
    onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 1. Layout Packs (paired layout + home dock icons)
        CompactSectionSurface {
            Text(
                text = "Layout Packs",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(layoutPacks) { pack ->
                    val isSelected = info.homeLayout == pack.homeLayout &&
                        info.iconPack == pack.iconPack
                    Surface(
                        onClick = { onApplyPack(pack) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.width(148.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pack.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pack.homeLayout} · ${pack.iconPack}",
                                fontSize = 11.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Layout & Dock Icons
        CompactSectionSurface {
            Text(
                text = "Layout Preset",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(HomeLayoutPresets.all) { preset ->
                    AmniFilterChip(
                        label = preset,
                        selected = preset == info.homeLayout,
                        onClick = { onUpdate { copy(homeLayout = preset) } }
                    )
                }
            }

            if (info.showBottomDock) {
                Text(
                    text = "Home Icon Pack",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(HomeIconPacks.all) { packName ->
                        AmniFilterChip(
                            label = packName,
                            selected = packName == info.iconPack,
                            onClick = { onUpdate { copy(iconPack = packName) } }
                        )
                    }
                }
            }
        }

        // 3. Compact Home Elements Toggle Chips
        CompactSectionSurface {
            Text(
                text = "Home Elements",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AmniFilterChip("Clock", info.showClock, onClick = { onUpdate { copy(showClock = !info.showClock) } })
                AmniFilterChip("Widget", info.showWidget, onClick = { onUpdate { copy(showWidget = !info.showWidget) } })
                AmniFilterChip("Quests", info.showQuestsSection, onClick = { onUpdate { copy(showQuestsSection = !info.showQuestsSection) } })
                if (info.showQuestsSection) {
                    AmniFilterChip("Quests Title", info.showTodayQuestsHeader, onClick = {
                        onUpdate { copy(showTodayQuestsHeader = !info.showTodayQuestsHeader) }
                    })
                }
                AmniFilterChip("Shortcuts", info.showShortcuts, onClick = { onUpdate { copy(showShortcuts = !info.showShortcuts) } })
                AmniFilterChip("Coins", info.showCoins, onClick = { onUpdate { copy(showCoins = !info.showCoins) } })
                AmniFilterChip("Streak", info.showStreak, onClick = { onUpdate { copy(showStreak = !info.showStreak) } })
                AmniFilterChip("Dock", info.showBottomDock, onClick = { onUpdate { copy(showBottomDock = !info.showBottomDock) } })
                AmniFilterChip("Swipe Hint", info.showSwipeUpHint, onClick = { onUpdate { copy(showSwipeUpHint = !info.showSwipeUpHint) } })
            }
        }

        // 4. Quests & Shortcuts Text
        if (info.showQuestsSection || info.showShortcuts) {
            CompactSectionSurface {
                Text(
                    text = "Text & Sizes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (info.showQuestsSection && info.showTodayQuestsHeader) {
                    OutlinedTextField(
                        value = info.todayQuestsTitle,
                        onValueChange = { newText ->
                            onUpdate { copy(todayQuestsTitle = newText.take(36)) }
                        },
                        label = { Text("Quests Title") },
                        placeholder = { Text("Today's Quests") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    CompactSliderRow(
                        "Title Size",
                        "${info.todayQuestsSizeSp.toInt()}sp",
                        info.todayQuestsSizeSp,
                        HomeCustomizationBounds.MIN_TODAY_QUESTS_SIZE_SP..HomeCustomizationBounds.MAX_TODAY_QUESTS_SIZE_SP
                    ) { onUpdate { copy(todayQuestsSizeSp = it) } }

                    CompactSliderRow(
                        "Title Pan X",
                        "${info.todayQuestsOffsetX.toInt()}px",
                        info.todayQuestsOffsetX,
                        HomeCustomizationBounds.SLIDER_OFFSET_MIN..HomeCustomizationBounds.SLIDER_OFFSET_MAX
                    ) { onUpdate { copy(todayQuestsOffsetX = it) } }

                    CompactSliderRow(
                        "Title Pan Y",
                        "${info.todayQuestsOffsetY.toInt()}px",
                        info.todayQuestsOffsetY,
                        HomeCustomizationBounds.SLIDER_OFFSET_MIN..HomeCustomizationBounds.SLIDER_OFFSET_MAX
                    ) { onUpdate { copy(todayQuestsOffsetY = it) } }
                }

                if (info.showQuestsSection) {
                    CompactSliderRow(
                        "Quest Item Size",
                        "${info.questItemSizeSp.toInt()}sp",
                        info.questItemSizeSp,
                        HomeCustomizationBounds.MIN_QUEST_ITEM_SIZE_SP..HomeCustomizationBounds.MAX_QUEST_ITEM_SIZE_SP
                    ) { onUpdate { copy(questItemSizeSp = it) } }
                }

                if (info.showShortcuts) {
                    CompactSliderRow(
                        "Shortcut Size",
                        "${info.shortcutSizeSp.toInt()}sp",
                        info.shortcutSizeSp,
                        HomeCustomizationBounds.MIN_SHORTCUT_SIZE_SP..HomeCustomizationBounds.MAX_SHORTCUT_SIZE_SP
                    ) { onUpdate { copy(shortcutSizeSp = it) } }
                }
            }
        }

        ResetToDefaultButton(label = "Reset Layout to Default", onClick = onReset)
    }
}

@Composable
private fun ClockControlsCard(
    info: CustomizationInfo,
    onUpdate: (CustomizationInfo.() -> CustomizationInfo) -> Unit,
    onApplyPack: (ClockPack) -> Unit,
    onReset: () -> Unit
) {
    val styles = listOf("Light", "Regular", "Bold", "Black")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactSectionSurface {
            Text(
                text = "Clock Packs",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(clockPacks) { pack ->
                    val isSelected = info.clockStyle == pack.clockStyle &&
                        info.textFont == pack.textFont
                    Surface(
                        onClick = { onApplyPack(pack) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.width(142.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pack.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pack.textFont} · ${pack.clockStyle}",
                                fontSize = 11.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        CompactSectionSurface {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmniFilterChip(
                    label = "12-Hour",
                    selected = !info.is24Hr,
                    onClick = { onUpdate { copy(is24Hr = false) } }
                )
                AmniFilterChip(
                    label = "24-Hour",
                    selected = info.is24Hr,
                    onClick = { onUpdate { copy(is24Hr = true) } }
                )
            }

            Text(
                text = "Font Pack",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ClockFontPacks.all) { fontName ->
                    AmniFilterChip(
                        label = fontName,
                        selected = fontName == info.textFont,
                        onClick = { onUpdate { copy(textFont = fontName) } }
                    )
                }
            }

            Text(
                text = "Weight",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(styles) { style ->
                    AmniFilterChip(
                        label = style,
                        selected = style == info.clockStyle,
                        onClick = { onUpdate { copy(clockStyle = style) } }
                    )
                }
            }

            CompactSliderRow(
                "Clock Size",
                "${info.clockSizeSp.toInt()}sp",
                info.clockSizeSp,
                HomeCustomizationBounds.MIN_CLOCK_SIZE_SP..HomeCustomizationBounds.MAX_CLOCK_SIZE_SP
            ) { onUpdate { copy(clockSizeSp = it) } }

            CompactSliderRow(
                "Pan X",
                "${info.clockOffsetX.toInt()}px",
                info.clockOffsetX,
                HomeCustomizationBounds.SLIDER_OFFSET_MIN..HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ) { onUpdate { copy(clockOffsetX = it) } }

            CompactSliderRow(
                "Pan Y",
                "${info.clockOffsetY.toInt()}px",
                info.clockOffsetY,
                HomeCustomizationBounds.SLIDER_OFFSET_MIN..HomeCustomizationBounds.SLIDER_OFFSET_MAX
            ) { onUpdate { copy(clockOffsetY = it) } }

            ResetToDefaultButton(label = "Reset Clock to Default", onClick = onReset)
        }
    }
}

@Composable
private fun ResetToDefaultButton(
    label: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = label,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

private fun clockStyleToWeight(clockStyle: String): FontWeight = when (clockStyle) {
    "Light" -> FontWeight.Light
    "Regular" -> FontWeight.Normal
    "Bold" -> FontWeight.Bold
    "Black" -> FontWeight.Black
    else -> FontWeight.Black
}

@Composable
private fun CategorySelector(
    selectedCategory: CustomizeCategory,
    info: CustomizationInfo,
    onCategorySelected: (CustomizeCategory) -> Unit
) {
    val categories = CustomizeCategory.entries.filter { category ->
        when (category) {
            CustomizeCategory.CLOCK -> info.showClock
            CustomizeCategory.HOME_WIDGET -> info.showWidget
            else -> true
        }
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        items(categories) { category ->
            AmniFilterChip(
                label = category.simpleName,
                selected = category == selectedCategory,
                onClick = { onCategorySelected(category) }
            )
        }
    }
}

@Composable
private fun ItemCard(
    name: String,
    icon: Int,
    description: String,
    isItemEquipped: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isItemEquipped) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (isItemEquipped) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(icon),
                    contentDescription = name,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isItemEquipped) {
                Spacer(modifier = Modifier.width(8.dp))
                AmniBadge(
                    text = "Active",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun EquipThemeDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onEquip: () -> Unit,
    center: @Composable () -> Unit,
    equippedItem: String
) {
    Dialog(onDismissRequest = onDismiss) {
        AmniDialogSurface(modifier = Modifier.padding(8.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                center.invoke()

                Spacer(modifier = Modifier.height(12.dp))

                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AmniSecondaryButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    AmniPrimaryButton(
                        text = if (equippedItem == title) "Active" else "Equip",
                        enabled = equippedItem != title,
                        onClick = {
                            onEquip()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@FormFactorPreviews
@Composable
fun CategorySelectorPreview() {
    MaterialTheme {
        CategorySelector(
            selectedCategory = CustomizeCategory.THEME,
            info = CustomizationInfo(),
            onCategorySelected = {}
        )
    }
}

