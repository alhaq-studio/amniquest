package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.alhaq.amniquest.app.screens.theme_animations.MatrixRain
import com.alhaq.amniquest.app.theme.data.CustomColor

class HackerTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme {
        return darkColorScheme(
            primary = Color(0xFF00FF9F),
            onPrimary = Color(0xFF04140D),
            primaryContainer = Color(0xFF0A3826),
            onPrimaryContainer = Color(0xFFB3FFE0),

            secondary = Color(0xFF00C2FF),
            onSecondary = Color(0xFF041218),
            secondaryContainer = Color(0xFF0A3040),
            onSecondaryContainer = Color(0xFFBCEBFF),

            tertiary = Color(0xFF6EE7B7),
            onTertiary = Color(0xFF052016),
            tertiaryContainer = Color(0xFF103628),
            onTertiaryContainer = Color(0xFFD1FAE5),

            background = Color(0xFF070A08),
            onBackground = Color(0xFFD6FFE9),

            surface = Color(0xFF0E1411),
            onSurface = Color(0xFFD2F5E3),
            surfaceVariant = Color(0xFF19241E),
            onSurfaceVariant = Color(0xFF7CA691),

            surfaceContainerLowest = Color(0xFF050806),
            surfaceContainerLow = Color(0xFF0F1612),
            surfaceContainer = Color(0xFF141D18),
            surfaceContainerHigh = Color(0xFF1B2720),
            surfaceContainerHighest = Color(0xFF233229),

            outline = Color(0xFF3D5E4D),
            outlineVariant = Color(0xFF1F3027),

            error = Color(0xFFFF3358),
            onError = Color(0xFF180308),
            errorContainer = Color(0xFF4A101E),
            onErrorContainer = Color(0xFFFFCCD6)
        )
    }

    override fun getExtraColorScheme(): CustomColor {
        return CustomColor(
            toolBoxContainer = Color(0xFF1B2720),
            heatMapCells = Color(0xFF00FF9F),
            dialogText = Color(0xFFD2F5E3)
        )
    }

    @Composable
    override fun ThemeObjects(innerPaddingValues: PaddingValues) {
        MatrixRain(
            textSizeDp = 16.dp,
            densityFactor = 0.7f,
            fps = 20,
            maxTrail = 22,
        )
    }

    override val name: String
        get() = "Hacker"

    override val description: String
        get() = "root@amniquest:~#"

    override val expandQuestsText: String
        get() = "> > > > > > >"
}
