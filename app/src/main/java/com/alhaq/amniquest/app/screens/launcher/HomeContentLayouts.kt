package com.alhaq.amniquest.app.screens.launcher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.widthIn
import com.alhaq.amniquest.app.screens.components.FormFactorPreviews
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.screens.components.TopBarActions
import com.alhaq.amniquest.app.theme.LocalCustomTheme
import com.alhaq.amniquest.app.theme.smoothRed
import com.alhaq.amniquest.data.CustomizationInfo
import com.alhaq.amniquest.homeWidgets

data class HomeQuestDisplayItem(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
    val isFailed: Boolean,
    val isHidden: Boolean,
    val canQuickComplete: Boolean,
    val onClick: () -> Unit,
    val onQuickComplete: () -> Unit
)

data class HomeShortcutDisplayItem(
    val label: String,
    val onClick: () -> Unit,
    val onLongClick: () -> Unit
)

fun clockStyleToFontWeight(clockStyle: String): FontWeight = when (clockStyle) {
    "Light" -> FontWeight.Light
    "Regular" -> FontWeight.Normal
    "Bold" -> FontWeight.Bold
    "Black" -> FontWeight.Black
    else -> FontWeight.Black
}

fun clockFontPackToFontFamily(textFont: String): FontFamily = when (textFont) {
    "Minimal Sans" -> FontFamily.SansSerif
    "Editorial Serif" -> FontFamily.Serif
    "Brutalist Mono" -> FontFamily.Monospace
    else -> FontFamily.Default
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeLayoutContent(
    customizationInfo: CustomizationInfo,
    timeText: String,
    coins: Int,
    streak: Int,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    sidePanelItems: List<SidePanelItem>,
    showDefaultLauncherBanner: Boolean,
    swipeIconOffsetDp: Float = 0f,
    onCoinsClick: () -> Unit,
    onStreakClick: () -> Unit,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit,
    onDefaultLauncherClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSwipeUpClick: () -> Unit,
    bottomHintContent: (@Composable () -> Unit)? = null
) {
    val layout = customizationInfo.homeLayout
    var frameCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isWideScreen = screenWidthDp >= 600

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(WindowInsets.statusBarsIgnoringVisibility.asPaddingValues())
            .padding(
                bottom = WindowInsets.navigationBars.asPaddingValues()
                    .calculateBottomPadding() + 8.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (customizationInfo.showCoins || customizationInfo.showStreak) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isWideScreen) Modifier.widthIn(max = 840.dp) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                TopBarActions(
                    coins = coins,
                    streak = streak,
                    isCoinsVisible = customizationInfo.showCoins,
                    isStreakVisible = customizationInfo.showStreak,
                    onCoinsClick = onCoinsClick,
                    onStreakClick = onStreakClick
                )
            }
        }

        // Bounded display frame for widget, clock, quests, and shortcuts
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (isWideScreen) Modifier.widthIn(max = 840.dp) else Modifier)
                .clipToBounds()
                .onGloballyPositioned { frameCoords = it },
            contentAlignment = Alignment.TopCenter
        ) {
            when (layout) {
                "Light Split" -> LightSplitLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
                "Bento Top" -> BentoTopLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
                "Focus Carousel" -> FocusCarouselLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
                "Mint Bento" -> MintBentoLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
                "Editorial" -> EditorialLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
                "Brutalist" -> BrutalistLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
                "Glass Aura" -> GlassAuraLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
                else -> ClassicLayout(
                    info = customizationInfo,
                    frameCoords = frameCoords,
                    timeText = timeText,
                    quests = quests,
                    remainingTodayCount = remainingTodayCount,
                    shortcuts = shortcuts,
                    onClockClick = onClockClick,
                    onClockLongClick = onClockLongClick,
                    onAddQuestsClick = onAddQuestsClick,
                    onExpandQuestsClick = onExpandQuestsClick,
                    onAddShortcutsClick = onAddShortcutsClick
                )
            }
        }

        if (showDefaultLauncherBanner) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isWideScreen) Modifier.widthIn(max = 840.dp) else Modifier)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable(onClick = onDefaultLauncherClick)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.baseline_info_24),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Set AmniQuest as your default launcher for the best experience",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (bottomHintContent != null) {
            bottomHintContent()
        }

        if (customizationInfo.showBottomDock) {
            HomeBottomDock(
                sidePanelItems = sidePanelItems,
                iconPack = customizationInfo.iconPack,
                onSettingsClick = onSettingsClick
            )
        }

        if (customizationInfo.showSwipeUpHint) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Swipe up for app drawer",
                    modifier = Modifier
                        .offset(y = swipeIconOffsetDp.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSwipeUpClick
                        )
                )
            }
        }
    }
}

@Composable
private fun HomeBottomDock(
    sidePanelItems: List<SidePanelItem>,
    iconPack: String = "Default",
    onSettingsClick: () -> Unit
) {
    val dockShape = when (iconPack) {
        "Minimal Pill", "Minimal Outline" -> RoundedCornerShape(28.dp)
        "Brutalist" -> RoundedCornerShape(10.dp)
        else -> RoundedCornerShape(16.dp)
    }
    val dockColor = when (iconPack) {
        "Glass Gold", "Cyan Glow" -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f)
        "Minimal Pill" -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f)
        else -> LocalCustomTheme.current.getExtraColorScheme().toolBoxContainer
    }
    val dockBorder = when (iconPack) {
        "Glass Gold", "Cyan Glow" -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        "Minimal Pill", "Minimal Outline" -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        "Brutalist" -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        else -> null
    }
    val vibrantPalette = listOf(
        Color(0xFF3B82F6), // Profile
        Color(0xFFA855F7), // Customize
        Color(0xFFEC4899), // Store
        Color(0xFF38BDF8), // Analytics
        MaterialTheme.colorScheme.primary // Add Quest
    )

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isWideScreen) Modifier.widthIn(max = 600.dp) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = dockShape,
        color = dockColor,
        border = dockBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            sidePanelItems.forEachIndexed { index, item ->
                val isAddAction = item.contentDesc.equals("Add Quest", ignoreCase = true)
                val highlightAdd = isAddAction && iconPack in setOf("Vibrant Accent", "Cyan Glow", "Brutalist", "Glass Gold")
                val iconTint = when {
                    highlightAdd -> MaterialTheme.colorScheme.onPrimary
                    iconPack == "Vibrant Accent" -> vibrantPalette.getOrElse(index) { MaterialTheme.colorScheme.primary }
                    iconPack in setOf("Minimal Pill", "Minimal Outline") -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    iconPack == "Brutalist" -> MaterialTheme.colorScheme.onSurface
                    else -> LocalCustomTheme.current.getRootColorScheme().primary.copy(alpha = 0.85f)
                }
                val itemShape = if (iconPack == "Brutalist") RoundedCornerShape(8.dp) else RoundedCornerShape(14.dp)

                Box(
                    modifier = Modifier
                        .size(width = if (highlightAdd) 52.dp else 46.dp, height = 42.dp)
                        .clip(itemShape)
                        .then(
                            if (highlightAdd) Modifier.background(MaterialTheme.colorScheme.primary, itemShape)
                            else Modifier
                        )
                        .clickable(
                            onClick = { item.onClick() },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = false)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(item.icon),
                        contentDescription = item.contentDesc,
                        modifier = Modifier.size(24.dp),
                        colorFilter = ColorFilter.tint(
                            iconTint,
                            blendMode = BlendMode.SrcIn
                        )
                    )
                }
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = when (iconPack) {
                        "Minimal Pill", "Minimal Outline", "Brutalist", "Vibrant Accent" ->
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        else -> LocalCustomTheme.current.getRootColorScheme().primary.copy(alpha = 0.85f)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoundedClockText(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    fontFamily: FontFamily = FontFamily.Default,
    uppercase: Boolean = false,
    textAlign: TextAlign = TextAlign.Start,
    modifier: Modifier = Modifier,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit
) {
    if (!info.showClock) return
    val clampedSp = info.clockSizeSp.coerceIn(
        HomeCustomizationBounds.MIN_CLOCK_SIZE_SP,
        HomeCustomizationBounds.MAX_CLOCK_SIZE_SP
    )
    val resolvedFontFamily = if (info.textFont != "Default") {
        clockFontPackToFontFamily(info.textFont)
    } else {
        fontFamily
    }
    var slotCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = modifier
            .clipToBounds()
            .onGloballyPositioned { slotCoords = it }
    ) {
        Text(
            text = if (uppercase) timeText.uppercase() else timeText,
            fontSize = clampedSp.sp,
            fontWeight = clockStyleToFontWeight(info.clockStyle),
            fontFamily = resolvedFontFamily,
            textAlign = textAlign,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .boundedTransformInFrame(
                    frameCoordinates = slotCoords ?: frameCoords,
                    desiredScale = 1f,
                    desiredOffsetX = info.clockOffsetX,
                    desiredOffsetY = info.clockOffsetY
                )
                .combinedClickable(
                    onClick = onClockClick,
                    onLongClick = onClockLongClick
                )
        )
    }
}

@Composable
private fun BoundedHomeWidget(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    widgetModifier: Modifier = Modifier.size(180.dp)
) {
    if (!info.showWidget) return
    val clampedScale = info.widgetScale.coerceIn(
        HomeCustomizationBounds.MIN_WIDGET_SCALE,
        HomeCustomizationBounds.MAX_WIDGET_SCALE
    )
    val isFullWidthWidget = info.equippedWidget in setOf(
        "Weekly Habit Bar",
        "Dot Matrix Heatmap",
        "Bento Heatmap Card"
    )
    val sizedModifier = if (isFullWidthWidget) {
        Modifier.fillMaxWidth()
    } else {
        val scaledDp = (180f * clampedScale).coerceIn(90f, 260f).dp
        Modifier.size(scaledDp)
    }
    var slotCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .onGloballyPositioned { slotCoords = it }
    ) {
        Box(
            modifier = Modifier.boundedTransformInFrame(
                frameCoordinates = slotCoords ?: frameCoords,
                desiredScale = if (isFullWidthWidget) clampedScale.coerceAtMost(1.0f) else 1f,
                desiredOffsetX = info.widgetOffsetX,
                desiredOffsetY = info.widgetOffsetY,
                alpha = info.widgetAlpha.coerceIn(
                    HomeCustomizationBounds.MIN_WIDGET_ALPHA,
                    HomeCustomizationBounds.MAX_WIDGET_ALPHA
                )
            )
        ) {
            homeWidgets[info.equippedWidget]?.invoke(sizedModifier)
        }
    }
}

@Composable
private fun BoundedTodayQuestsHeader(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    fontFamily: FontFamily = FontFamily.Default,
    uppercase: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!info.showTodayQuestsHeader) return
    val title = info.todayQuestsTitle.ifBlank { "Today's Quests" }
    val clampedSp = info.todayQuestsSizeSp.coerceIn(
        HomeCustomizationBounds.MIN_TODAY_QUESTS_SIZE_SP,
        HomeCustomizationBounds.MAX_TODAY_QUESTS_SIZE_SP
    )
    var slotCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .onGloballyPositioned { slotCoords = it }
    ) {
        Text(
            text = if (uppercase) title.uppercase() else title,
            fontSize = clampedSp.sp,
            lineHeight = (clampedSp * 1.12f).sp,
            fontWeight = FontWeight.Black,
            fontFamily = fontFamily,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.boundedTransformInFrame(
                frameCoordinates = slotCoords ?: frameCoords,
                desiredScale = 1f,
                desiredOffsetX = info.todayQuestsOffsetX,
                desiredOffsetY = info.todayQuestsOffsetY
            )
        )
    }
}

@Composable
private fun QuestRowStandard(
    quest: HomeQuestDisplayItem,
    fontSizeSp: Float,
    showCircleOnRight: Boolean = false,
    showCircleOnLeft: Boolean = false,
    showDivider: Boolean = false
) {
    val clampedSize = fontSizeSp.coerceIn(
        HomeCustomizationBounds.MIN_QUEST_ITEM_SIZE_SP,
        HomeCustomizationBounds.MAX_QUEST_ITEM_SIZE_SP
    )
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp)
                .clickable(
                    onClick = quest.onClick,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true)
                )
                .padding(vertical = 4.dp)
        ) {
            if (showCircleOnLeft) {
                if (quest.isCompleted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                    )
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = if (quest.isHidden) "Hidden Quest" else quest.title,
                fontWeight = FontWeight.Light,
                fontSize = clampedSize.sp,
                color = if (quest.isFailed && !quest.isCompleted) smoothRed else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (quest.isCompleted && !quest.isHidden) TextDecoration.LineThrough else TextDecoration.None,
                modifier = Modifier.weight(1f)
            )
            if (quest.canQuickComplete) {
                IconButton(onClick = quest.onQuickComplete) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Complete ${quest.title}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (showCircleOnRight) {
                if (quest.isCompleted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutListColumn(
    info: CustomizationInfo,
    shortcuts: List<HomeShortcutDisplayItem>,
    horizontalAlignment: Alignment.Horizontal,
    uppercase: Boolean = false,
    pillStyle: Boolean = false,
    outlinedPill: Boolean = false,
    onAddShortcutsClick: () -> Unit
) {
    if (!info.showShortcuts) return
    val clampedSp = info.shortcutSizeSp.coerceIn(
        HomeCustomizationBounds.MIN_SHORTCUT_SIZE_SP,
        HomeCustomizationBounds.MAX_SHORTCUT_SIZE_SP
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = horizontalAlignment
    ) {
        shortcuts.forEach { item ->
            val label = if (uppercase) item.label.uppercase() else item.label
            if (pillStyle || outlinedPill) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (outlinedPill) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                    border = if (outlinedPill) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)) else null,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 104.dp)
                        .combinedClickable(
                            onClick = item.onClick,
                            onLongClick = item.onLongClick
                        )
                ) {
                    Text(
                        text = label,
                        fontSize = (clampedSp * 0.82f).sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            } else {
                Text(
                    text = label,
                    fontWeight = FontWeight.Light,
                    fontSize = clampedSp.sp,
                    textAlign = if (horizontalAlignment == Alignment.End) TextAlign.End else TextAlign.Start,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .wrapContentWidth()
                        .combinedClickable(
                            onClick = item.onClick,
                            onLongClick = item.onLongClick
                        )
                )
            }
        }
        // The built-in Stats entry is always present, so treat <= 1 as "no user shortcuts yet".
        if (shortcuts.size <= 1) {
            TextButton(onClick = onAddShortcutsClick) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Shortcuts",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = "Add Shortcuts",
                        fontWeight = FontWeight.Light,
                        fontSize = clampedSp.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestsEmptyOrExpandFooter(
    questsEmpty: Boolean,
    remainingTodayCount: Int,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    uppercase: Boolean = false
) {
    if (questsEmpty) {
        TextButton(onClick = onAddQuestsClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Quests")
                Spacer(Modifier.size(4.dp))
                Text(text = if (uppercase) "ADD QUESTS" else "Add Quests", fontWeight = FontWeight.Light, fontSize = 20.sp)
            }
        }
    } else {
        val label = if (remainingTodayCount > 0) "+$remainingTodayCount more quests"
        else LocalCustomTheme.current.expandQuestsText
        Text(
            text = if (uppercase) label.uppercase() else label,
            fontWeight = FontWeight.Light,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clickable(onClick = onExpandQuestsClick)
                .padding(vertical = 8.dp)
        )
    }
}

@Composable
private fun ClassicLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            BoundedHomeWidget(info, frameCoords, Modifier.size(200.dp))
            if (info.showWidget) Spacer(Modifier.size(12.dp))
            BoundedClockText(
                info = info,
                frameCoords = frameCoords,
                timeText = timeText,
                onClockClick = onClockClick,
                onClockLongClick = onClockLongClick
            )
            if (info.showQuestsSection) {
                BoundedTodayQuestsHeader(info, frameCoords)
                Spacer(Modifier.height(10.dp))
                if (quests.isEmpty()) {
                    QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                } else {
                    quests.forEach { quest ->
                        QuestRowStandard(quest = quest, fontSizeSp = info.questItemSizeSp)
                    }
                    QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                }
            }
        }
        if (info.showShortcuts) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.End
            ) {
                ShortcutListColumn(
                    info = info,
                    shortcuts = shortcuts,
                    horizontalAlignment = Alignment.End,
                    onAddShortcutsClick = onAddShortcutsClick
                )
            }
        }
    }
}

@Composable
private fun LightSplitLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        BoundedClockText(
            info = info,
            frameCoords = frameCoords,
            timeText = timeText,
            textAlign = TextAlign.Center,
            onClockClick = onClockClick,
            onClockLongClick = onClockLongClick
        )
        if (info.showWidget) {
            Spacer(Modifier.height(10.dp))
            BoundedHomeWidget(info, frameCoords, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (info.showQuestsSection) {
                Column(modifier = Modifier.weight(1.15f).clipToBounds()) {
                    BoundedTodayQuestsHeader(info, frameCoords)
                    if (info.showTodayQuestsHeader) Spacer(Modifier.height(8.dp))
                    if (quests.isEmpty()) {
                        QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                    } else {
                        quests.forEach { quest ->
                            QuestRowStandard(
                                quest = quest,
                                fontSizeSp = info.questItemSizeSp.coerceAtMost(18f),
                                showCircleOnLeft = true
                            )
                        }
                        QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                    }
                }
            }
            if (info.showShortcuts) {
                Column(
                    modifier = Modifier.weight(0.85f).clipToBounds(),
                    horizontalAlignment = Alignment.End
                ) {
                    ShortcutListColumn(
                        info = info,
                        shortcuts = shortcuts,
                        horizontalAlignment = Alignment.End,
                        pillStyle = true,
                        onAddShortcutsClick = onAddShortcutsClick
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BentoTopLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BoundedClockText(
            info = info,
            frameCoords = frameCoords,
            timeText = timeText,
            onClockClick = onClockClick,
            onClockLongClick = onClockLongClick
        )
        BoundedHomeWidget(info, frameCoords, Modifier.fillMaxWidth())

        if (info.showQuestsSection) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    BoundedTodayQuestsHeader(info, frameCoords)
                    if (info.showTodayQuestsHeader) Spacer(Modifier.height(8.dp))
                    if (quests.isEmpty()) {
                        QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                    } else {
                        quests.forEach { quest ->
                            QuestRowStandard(
                                quest = quest,
                                fontSizeSp = info.questItemSizeSp.coerceAtMost(20f),
                                showCircleOnRight = true
                            )
                        }
                        QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                    }
                }
            }
        }

        if (info.showShortcuts) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                run {
                    shortcuts.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.combinedClickable(
                                onClick = item.onClick,
                                onLongClick = item.onLongClick
                            )
                        ) {
                            Text(
                                text = item.label,
                                fontSize = (info.shortcutSizeSp * 0.78f).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                    // The built-in Stats entry is always present, so treat <= 1 as "no user shortcuts yet".
                    if (shortcuts.size <= 1) {
                        TextButton(onClick = onAddShortcutsClick) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add Shortcuts",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text("Add Shortcuts")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusCarouselLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BoundedClockText(
            info = info,
            frameCoords = frameCoords,
            timeText = timeText,
            onClockClick = onClockClick,
            onClockLongClick = onClockLongClick
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (info.showShortcuts) {
                Box(modifier = Modifier.weight(1f).clipToBounds()) {
                    ShortcutListColumn(
                        info = info,
                        shortcuts = shortcuts,
                        horizontalAlignment = Alignment.Start,
                        onAddShortcutsClick = onAddShortcutsClick
                    )
                }
            }
            if (info.showWidget) {
                Box(modifier = Modifier.weight(1f).clipToBounds(), contentAlignment = Alignment.CenterEnd) {
                    BoundedHomeWidget(info, frameCoords, Modifier.wrapContentWidth())
                }
            }
        }

        if (info.showQuestsSection) {
            BoundedTodayQuestsHeader(info, frameCoords)
            if (quests.isEmpty()) {
                QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(quests) { quest ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .width(250.dp)
                                .clickable(onClick = quest.onClick)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (quest.isHidden) "Hidden Quest" else quest.title,
                                    fontSize = info.questItemSizeSp.coerceAtMost(20f).sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        .clickable(onClick = {
                                            if (quest.canQuickComplete) quest.onQuickComplete() else quest.onClick()
                                        }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
            }
        }
    }
}

@Composable
private fun MintBentoLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (info.showClock) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier.padding(14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BoundedClockText(
                            info = info.copy(clockSizeSp = info.clockSizeSp.coerceAtMost(32f)),
                            frameCoords = frameCoords,
                            timeText = timeText,
                            onClockClick = onClockClick,
                            onClockLongClick = onClockLongClick
                        )
                    }
                }
            }
            if (info.showWidget) {
                Box(modifier = Modifier.weight(1.1f).clipToBounds()) {
                    BoundedHomeWidget(info, frameCoords, Modifier.fillMaxWidth())
                }
            }
        }

        if (info.showQuestsSection) {
            BoundedTodayQuestsHeader(info, frameCoords)
            if (quests.isEmpty()) {
                QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
            } else {
                val featured = quests.first()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = featured.onClick),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (featured.isHidden) "Hidden Quest" else featured.title,
                            fontSize = info.questItemSizeSp.coerceAtMost(21f).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (featured.isCompleted) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            )
                        }
                    }
                }
                if (quests.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quests.drop(1).forEach { quest ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.clickable(onClick = quest.onClick)
                            ) {
                                Text(
                                    text = if (quest.isHidden) "Hidden" else quest.title,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
                QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
            }
        }

        if (info.showShortcuts) {
            ShortcutListColumn(
                info = info,
                shortcuts = shortcuts,
                horizontalAlignment = Alignment.Start,
                onAddShortcutsClick = onAddShortcutsClick
            )
        }
    }
}

@Composable
private fun EditorialLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoundedClockText(
                info = info,
                frameCoords = frameCoords,
                timeText = timeText,
                fontFamily = FontFamily.Serif,
                onClockClick = onClockClick,
                onClockLongClick = onClockLongClick
            )
            BoundedHomeWidget(info, frameCoords, Modifier.fillMaxWidth())
            if (info.showQuestsSection) {
                BoundedTodayQuestsHeader(info, frameCoords, fontFamily = FontFamily.Serif)
                if (quests.isEmpty()) {
                    QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                } else {
                    quests.forEach { quest ->
                        QuestRowStandard(
                            quest = quest,
                            fontSizeSp = info.questItemSizeSp.coerceAtMost(20f),
                            showCircleOnLeft = true,
                            showDivider = true
                        )
                    }
                    QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                }
            }
        }
        if (info.showShortcuts) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.End
            ) {
                ShortcutListColumn(
                    info = info,
                    shortcuts = shortcuts,
                    horizontalAlignment = Alignment.End,
                    onAddShortcutsClick = onAddShortcutsClick
                )
            }
        }
    }
}

@Composable
private fun BrutalistLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoundedClockText(
                info = info,
                frameCoords = frameCoords,
                timeText = timeText,
                fontFamily = FontFamily.Monospace,
                uppercase = true,
                onClockClick = onClockClick,
                onClockLongClick = onClockLongClick
            )
            BoundedHomeWidget(info, frameCoords, Modifier.fillMaxWidth())
            if (info.showQuestsSection) {
                BoundedTodayQuestsHeader(info, frameCoords, uppercase = true)
                if (quests.isEmpty()) {
                    QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick, uppercase = true)
                } else {
                    quests.forEach { quest ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = quest.onClick)
                                .padding(vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (quest.isCompleted) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (quest.isHidden) "HIDDEN QUEST" else quest.title,
                                fontSize = info.questItemSizeSp.coerceAtMost(20f).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (quest.isCompleted && !quest.isHidden) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                    }
                    QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick, uppercase = true)
                }
            }
        }
        if (info.showShortcuts) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.End
            ) {
                ShortcutListColumn(
                    info = info,
                    shortcuts = shortcuts,
                    horizontalAlignment = Alignment.End,
                    uppercase = true,
                    onAddShortcutsClick = onAddShortcutsClick
                )
            }
        }
    }
}

@Composable
private fun GlassAuraLayout(
    info: CustomizationInfo,
    frameCoords: LayoutCoordinates?,
    timeText: String,
    quests: List<HomeQuestDisplayItem>,
    remainingTodayCount: Int,
    shortcuts: List<HomeShortcutDisplayItem>,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onAddQuestsClick: () -> Unit,
    onExpandQuestsClick: () -> Unit,
    onAddShortcutsClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BoundedHomeWidget(info, frameCoords, Modifier.wrapContentWidth())
            BoundedClockText(
                info = info,
                frameCoords = frameCoords,
                timeText = timeText,
                onClockClick = onClockClick,
                onClockLongClick = onClockLongClick
            )
            if (info.showQuestsSection) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        BoundedTodayQuestsHeader(info, frameCoords)
                        if (info.showTodayQuestsHeader) Spacer(Modifier.height(8.dp))
                        if (quests.isEmpty()) {
                            QuestsEmptyOrExpandFooter(true, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                        } else {
                            quests.forEach { quest ->
                                QuestRowStandard(
                                    quest = quest,
                                    fontSizeSp = info.questItemSizeSp.coerceAtMost(20f)
                                )
                            }
                            QuestsEmptyOrExpandFooter(false, remainingTodayCount, onAddQuestsClick, onExpandQuestsClick)
                        }
                    }
                }
            }
        }
        if (info.showShortcuts) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.End
            ) {
                ShortcutListColumn(
                    info = info,
                    shortcuts = shortcuts,
                    horizontalAlignment = Alignment.End,
                    outlinedPill = true,
                    onAddShortcutsClick = onAddShortcutsClick
                )
            }
        }
    }
}

@FormFactorPreviews
@Composable
fun HomeLayoutContentPreview() {
    MaterialTheme {
        HomeLayoutContent(
            customizationInfo = CustomizationInfo(),
            timeText = "10:42 AM",
            coins = 120,
            streak = 5,
            quests = listOf(
                HomeQuestDisplayItem("1", "Morning Meditation", false, false, false, true, {}, {}),
                HomeQuestDisplayItem("2", "Read 20 Pages", true, false, false, false, {}, {})
            ),
            remainingTodayCount = 2,
            shortcuts = listOf(
                HomeShortcutDisplayItem("Camera", {}, {}),
                HomeShortcutDisplayItem("Notes", {}, {})
            ),
            sidePanelItems = emptyList(),
            showDefaultLauncherBanner = false,
            onCoinsClick = {},
            onStreakClick = {},
            onClockClick = {},
            onClockLongClick = {},
            onAddQuestsClick = {},
            onExpandQuestsClick = {},
            onAddShortcutsClick = {},
            onDefaultLauncherClick = {},
            onSettingsClick = {},
            onSwipeUpClick = {}
        )
    }
}

