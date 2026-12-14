package com.alhaq.amniquest.data

import kotlinx.serialization.Serializable

object DefaultUnlockedAssets {
    val themes: Set<String> = setOf(
        "Pitch Black",
        "Paper Light",
        "Midnight Glow",
        "Obsidian Bento",
        "Brutalist Grid",
        "Warm Editorial",
        "Emerald Glass",
        "Mint Focus"
    )

    val widgets: Set<String> = setOf(
        "Heat Map",
        "Pixel Familiar",
        "Weekly Habit Bar",
        "Dot Matrix Heatmap",
        "Compact Vertical Heatmap",
        "Bento Heatmap Card"
    )

    val backgrounds: Set<String> = setOf(
        "Solid Minimal",
        "Pixel Grid",
        "Paper Grain",
        "Starfield Dust",
        "Bento Dark",
        "Architectural Grid",
        "Emerald Aura"
    )
}

@Serializable
data class CustomizationInfo(
    var purchasedThemes: HashSet<String> = HashSet(DefaultUnlockedAssets.themes),
    var equippedTheme: String = "Paper Light",
    var themeData: MutableMap<String, String> = mutableMapOf(),

    var purchasedWidgets: HashSet<String> = HashSet(DefaultUnlockedAssets.widgets),
    var equippedWidget: String = "Heat Map",

    var purchasedBackgrounds: HashSet<String> = HashSet(DefaultUnlockedAssets.backgrounds),
    var equippedBackground: String = "Paper Grain",
    var bgScale: Float = 1.0f,
    var bgOffsetX: Float = 0f,
    var bgOffsetY: Float = 0f,
    var bgDim: Float = 0.2f,

    var homeLayout: String = "Light Split",
    var iconPack: String = "Minimal Pill",
    var showClock: Boolean = true,
    var clockStyle: String = "Light",
    var clockSizeSp: Float = 44f,
    var clockOffsetX: Float = 0f,
    var clockOffsetY: Float = 0f,
    var is24Hr: Boolean = false,
    var textFont: String = "Minimal Sans",

    var showWidget: Boolean = true,
    var widgetScale: Float = 1.0f,
    var widgetOffsetX: Float = 0f,
    var widgetOffsetY: Float = 0f,
    var widgetAlpha: Float = 1.0f,

    var showTodayQuestsHeader: Boolean = true,
    var todayQuestsTitle: String = "Today's Quests",
    var todayQuestsSizeSp: Float = 28f,
    var todayQuestsOffsetX: Float = 0f,
    var todayQuestsOffsetY: Float = 0f,
    var showQuestsSection: Boolean = true,
    var questItemSizeSp: Float = 22f,

    var showShortcuts: Boolean = true,
    var shortcutSizeSp: Float = 20f,
    var showCoins: Boolean = true,
    var showStreak: Boolean = true,
    var showBottomDock: Boolean = true,
    var showSwipeUpHint: Boolean = true,

    var hasUnlockedCustomWallpaper: Boolean = false,
    var customWallpaperPath: String? = null,
    var isSupporter: Boolean = false,
    var supporterTier: String? = null,
    var supporterExpiry: Long = 0L,
    var offlineLicenseKey: String? = null,

    var showAppIcons: Boolean = false,
    var appListLayout: String = "List",
    var appSortOrder: String = "Alphabetical",
    var appGroupBy: String = "None",
    var appIconSize: String = "Medium",
    var autoFocusSearch: Boolean = false,
    var habitPrivacyMode: Boolean = false,
) {
    fun deepCopy(): CustomizationInfo = copy(
        purchasedThemes = HashSet(purchasedThemes),
        purchasedWidgets = HashSet(purchasedWidgets),
        purchasedBackgrounds = HashSet(purchasedBackgrounds),
        themeData = HashMap(themeData)
    )
}