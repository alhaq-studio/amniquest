package com.alhaq.amniquest

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.data.json
import com.alhaq.amniquest.app.screens.components.BentoHeatmapCardWidget
import com.alhaq.amniquest.app.screens.components.CompactVerticalHeatmapWidget
import com.alhaq.amniquest.app.screens.components.DotMatrixHeatmapWidget
import com.alhaq.amniquest.app.screens.components.FocusZenPulsarWidget
import com.alhaq.amniquest.app.screens.components.HarmonicWaveWidget
import com.alhaq.amniquest.app.screens.components.NeuralMeshAsymmetrical
import com.alhaq.amniquest.app.screens.components.NeuralMeshSymmetrical
import com.alhaq.amniquest.app.screens.components.PixelCompanionWidget
import com.alhaq.amniquest.app.screens.components.PixelHourglassWidget
import com.alhaq.amniquest.app.screens.components.QuestOrbitWidget
import com.alhaq.amniquest.app.screens.components.WeeklyHabitBarWidget
import com.alhaq.amniquest.app.screens.quest.stats.components.HeatMapHomeScreenWrapper
import com.alhaq.amniquest.app.theme.customThemes.BaseTheme
import com.alhaq.amniquest.app.theme.customThemes.BonsaiTheme
import com.alhaq.amniquest.app.theme.customThemes.BrutalistGridTheme
import com.alhaq.amniquest.app.theme.customThemes.CherryBlossomsTheme
import com.alhaq.amniquest.app.theme.customThemes.CyberpunkTheme
import com.alhaq.amniquest.app.theme.customThemes.EmeraldGlassTheme
import com.alhaq.amniquest.app.theme.customThemes.HackerTheme
import com.alhaq.amniquest.app.theme.customThemes.MidnightGlowTheme
import com.alhaq.amniquest.app.theme.customThemes.MintFocusTheme
import com.alhaq.amniquest.app.theme.customThemes.NordicFrostTheme
import com.alhaq.amniquest.app.theme.customThemes.ObsidianBentoTheme
import com.alhaq.amniquest.app.theme.customThemes.PaperLightTheme
import com.alhaq.amniquest.app.theme.customThemes.PitchBlackTheme
import com.alhaq.amniquest.app.theme.customThemes.SolarizedSunsetTheme
import com.alhaq.amniquest.app.theme.customThemes.WarmEditorialTheme

val themes: Map<String, BaseTheme> = mapOf(
    "Cherry Blossoms" to CherryBlossomsTheme(),
    "Hacker" to HackerTheme(),
    "Pitch Black" to PitchBlackTheme(),
    "Bonsai" to BonsaiTheme(),
    "Cyberpunk" to CyberpunkTheme(),
    "Nordic Frost" to NordicFrostTheme(),
    "Solarized Sunset" to SolarizedSunsetTheme(),
    "Paper Light" to PaperLightTheme(),
    "Midnight Glow" to MidnightGlowTheme(),
    "Obsidian Bento" to ObsidianBentoTheme(),
    "Brutalist Grid" to BrutalistGridTheme(),
    "Warm Editorial" to WarmEditorialTheme(),
    "Emerald Glass" to EmeraldGlassTheme(),
    "Mint Focus" to MintFocusTheme()
)

fun resolveEquippedTheme(context: Context): BaseTheme {
    val raw = context.getSharedPreferences("user_info", Context.MODE_PRIVATE)
        .getString("user_info", null) ?: return PitchBlackTheme()
    val info = runCatching { json.decodeFromString<UserInfo>(raw) }.getOrNull()
    return themes[info?.customization_info?.equippedTheme] ?: PitchBlackTheme()
}

const val HOME_WIDGET_PRICE = 30
var homeWidgets: Map<String, @Composable (Modifier)-> Unit> = mapOf(
    "Heat Map" to { HeatMapHomeScreenWrapper(it) },
    "Pixel Familiar" to { PixelCompanionWidget(it) },
    "Pixel Hourglass" to { PixelHourglassWidget(it) },
    "Focus Zen Pulsar" to { FocusZenPulsarWidget(it) },
    "Quest Orbit" to { QuestOrbitWidget(it) },
    "Harmonic Wave" to { HarmonicWaveWidget(it) },
    "Neural Mesh Symmetrical" to { NeuralMeshSymmetrical(it) },
    "Neural Mesh ASymmetrical" to { NeuralMeshAsymmetrical(it) },
    "Weekly Habit Bar" to { WeeklyHabitBarWidget(it) },
    "Dot Matrix Heatmap" to { DotMatrixHeatmapWidget(it) },
    "Compact Vertical Heatmap" to { CompactVerticalHeatmapWidget(it) },
    "Bento Heatmap Card" to { BentoHeatmapCardWidget(it) },
)

object HomeIconPacks {
    val all: List<String> = listOf(
        "Default",
        "Minimal Pill",
        "Minimal Outline",
        "Vibrant Accent",
        "Cyan Glow",
        "Brutalist",
        "Glass Gold"
    )
}

object ClockFontPacks {
    val all: List<String> = listOf(
        "Default",
        "Minimal Sans",
        "Editorial Serif",
        "Brutalist Mono"
    )
}

data class LayoutPack(
    val name: String,
    val homeLayout: String,
    val iconPack: String
)

val layoutPacks: List<LayoutPack> = listOf(
    LayoutPack("Classic", "Classic", "Default"),
    LayoutPack("Daylight Split", "Light Split", "Minimal Pill"),
    LayoutPack("Obsidian Bento", "Bento Top", "Vibrant Accent"),
    LayoutPack("Cyber Carousel", "Focus Carousel", "Cyan Glow"),
    LayoutPack("Mint Bento", "Mint Bento", "Vibrant Accent"),
    LayoutPack("Editorial", "Editorial", "Minimal Outline"),
    LayoutPack("Brutalist", "Brutalist", "Brutalist"),
    LayoutPack("Jade Glass", "Glass Aura", "Glass Gold")
)

data class ClockPack(
    val name: String,
    val clockStyle: String,
    val clockSizeSp: Float,
    val textFont: String
)

val clockPacks: List<ClockPack> = listOf(
    ClockPack("Classic Bold", "Black", 42f, "Default"),
    ClockPack("Light Minimal", "Light", 44f, "Minimal Sans"),
    ClockPack("Editorial Serif", "Regular", 42f, "Editorial Serif"),
    ClockPack("Brutalist Mono", "Bold", 38f, "Brutalist Mono"),
    ClockPack("Compact Bento", "Bold", 34f, "Default")
)

data class ThemeBundleSpec(
    val homeLayout: String,
    val background: String,
    val widget: String,
    val clockStyle: String,
    val clockSizeSp: Float,
    val textFont: String,
    val iconPack: String
)

val themeBundles: Map<String, ThemeBundleSpec> = mapOf(
    "Paper Light" to ThemeBundleSpec(
        homeLayout = "Light Split",
        background = "Paper Grain",
        widget = "Weekly Habit Bar",
        clockStyle = "Light",
        clockSizeSp = 44f,
        textFont = "Minimal Sans",
        iconPack = "Minimal Pill"
    ),
    "Midnight Glow" to ThemeBundleSpec(
        homeLayout = "Focus Carousel",
        background = "Starfield Dust",
        widget = "Compact Vertical Heatmap",
        clockStyle = "Bold",
        clockSizeSp = 46f,
        textFont = "Default",
        iconPack = "Cyan Glow"
    ),
    "Obsidian Bento" to ThemeBundleSpec(
        homeLayout = "Bento Top",
        background = "Bento Dark",
        widget = "Bento Heatmap Card",
        clockStyle = "Bold",
        clockSizeSp = 36f,
        textFont = "Default",
        iconPack = "Vibrant Accent"
    ),
    "Brutalist Grid" to ThemeBundleSpec(
        homeLayout = "Brutalist",
        background = "Architectural Grid",
        widget = "Dot Matrix Heatmap",
        clockStyle = "Bold",
        clockSizeSp = 38f,
        textFont = "Brutalist Mono",
        iconPack = "Brutalist"
    ),
    "Warm Editorial" to ThemeBundleSpec(
        homeLayout = "Editorial",
        background = "Paper Grain",
        widget = "Dot Matrix Heatmap",
        clockStyle = "Regular",
        clockSizeSp = 42f,
        textFont = "Editorial Serif",
        iconPack = "Minimal Outline"
    ),
    "Emerald Glass" to ThemeBundleSpec(
        homeLayout = "Glass Aura",
        background = "Emerald Aura",
        widget = "Compact Vertical Heatmap",
        clockStyle = "Light",
        clockSizeSp = 42f,
        textFont = "Minimal Sans",
        iconPack = "Glass Gold"
    ),
    "Mint Focus" to ThemeBundleSpec(
        homeLayout = "Mint Bento",
        background = "Starfield Dust",
        widget = "Bento Heatmap Card",
        clockStyle = "Bold",
        clockSizeSp = 32f,
        textFont = "Default",
        iconPack = "Vibrant Accent"
    ),
    "Pitch Black" to ThemeBundleSpec(
        homeLayout = "Classic",
        background = "Solid Minimal",
        widget = "Heat Map",
        clockStyle = "Black",
        clockSizeSp = 42f,
        textFont = "Default",
        iconPack = "Default"
    ),
    "Cherry Blossoms" to ThemeBundleSpec(
        homeLayout = "Classic",
        background = "Sakura Mist",
        widget = "Heat Map",
        clockStyle = "Light",
        clockSizeSp = 42f,
        textFont = "Editorial Serif",
        iconPack = "Minimal Outline"
    ),
    "Hacker" to ThemeBundleSpec(
        homeLayout = "Brutalist",
        background = "Hacker Matrix",
        widget = "Dot Matrix Heatmap",
        clockStyle = "Bold",
        clockSizeSp = 38f,
        textFont = "Brutalist Mono",
        iconPack = "Brutalist"
    ),
    "Bonsai" to ThemeBundleSpec(
        homeLayout = "Editorial",
        background = "Zen Gradient",
        widget = "Heat Map",
        clockStyle = "Regular",
        clockSizeSp = 42f,
        textFont = "Editorial Serif",
        iconPack = "Minimal Outline"
    ),
    "Cyberpunk" to ThemeBundleSpec(
        homeLayout = "Focus Carousel",
        background = "Cyber Dune",
        widget = "Compact Vertical Heatmap",
        clockStyle = "Bold",
        clockSizeSp = 44f,
        textFont = "Default",
        iconPack = "Cyan Glow"
    ),
    "Nordic Frost" to ThemeBundleSpec(
        homeLayout = "Light Split",
        background = "Nordic Constellation",
        widget = "Weekly Habit Bar",
        clockStyle = "Light",
        clockSizeSp = 42f,
        textFont = "Minimal Sans",
        iconPack = "Minimal Pill"
    ),
    "Solarized Sunset" to ThemeBundleSpec(
        homeLayout = "Glass Aura",
        background = "Zen Gradient",
        widget = "Bento Heatmap Card",
        clockStyle = "Regular",
        clockSizeSp = 42f,
        textFont = "Default",
        iconPack = "Glass Gold"
    )
)