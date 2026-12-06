package com.alhaq.amniquest

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.data.json
import com.alhaq.amniquest.app.screens.components.FocusZenPulsarWidget
import com.alhaq.amniquest.app.screens.components.HarmonicWaveWidget
import com.alhaq.amniquest.app.screens.components.NeuralMeshAsymmetrical
import com.alhaq.amniquest.app.screens.components.NeuralMeshSymmetrical
import com.alhaq.amniquest.app.screens.components.PixelCompanionWidget
import com.alhaq.amniquest.app.screens.components.PixelHourglassWidget
import com.alhaq.amniquest.app.screens.components.QuestOrbitWidget
import com.alhaq.amniquest.app.screens.quest.stats.components.HeatMapHomeScreenWrapper
import com.alhaq.amniquest.app.theme.customThemes.BaseTheme
import com.alhaq.amniquest.app.theme.customThemes.BonsaiTheme
import com.alhaq.amniquest.app.theme.customThemes.CherryBlossomsTheme
import com.alhaq.amniquest.app.theme.customThemes.CyberpunkTheme
import com.alhaq.amniquest.app.theme.customThemes.HackerTheme
import com.alhaq.amniquest.app.theme.customThemes.NordicFrostTheme
import com.alhaq.amniquest.app.theme.customThemes.PitchBlackTheme
import com.alhaq.amniquest.app.theme.customThemes.SolarizedSunsetTheme

val themes: Map<String, BaseTheme> = mapOf(
    "Cherry Blossoms" to CherryBlossomsTheme(),
    "Hacker" to HackerTheme(),
    "Pitch Black" to PitchBlackTheme(),
    "Bonsai" to BonsaiTheme(),
    "Cyberpunk" to CyberpunkTheme(),
    "Nordic Frost" to NordicFrostTheme(),
    "Solarized Sunset" to SolarizedSunsetTheme()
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
)