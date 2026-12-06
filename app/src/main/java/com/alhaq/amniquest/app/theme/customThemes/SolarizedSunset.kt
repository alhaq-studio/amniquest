package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alhaq.amniquest.app.theme.data.CustomColor

class SolarizedSunsetTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme {
        return darkColorScheme(
            primary = Color(0xFFF59E0B),
            onPrimary = Color(0xFF1C1406),
            primaryContainer = Color(0xFF4D3208),
            onPrimaryContainer = Color(0xFFFEF3C7),

            secondary = Color(0xFFFB923C),
            onSecondary = Color(0xFF1F1105),
            secondaryContainer = Color(0xFF4A2711),
            onSecondaryContainer = Color(0xFFFFEDD5),

            tertiary = Color(0xFFFBBF24),
            onTertiary = Color(0xFF1C1504),
            tertiaryContainer = Color(0xFF45340B),
            onTertiaryContainer = Color(0xFFFEF9C3),

            background = Color(0xFF181513),
            onBackground = Color(0xFFFAF3E6),

            surface = Color(0xFF211D1A),
            onSurface = Color(0xFFF5EBDC),
            surfaceVariant = Color(0xFF332C27),
            onSurfaceVariant = Color(0xFFB8A99A),

            surfaceContainerLowest = Color(0xFF13100E),
            surfaceContainerLow = Color(0xFF231F1C),
            surfaceContainer = Color(0xFF2A2521),
            surfaceContainerHigh = Color(0xFF342E29),
            surfaceContainerHighest = Color(0xFF403832),

            outline = Color(0xFF6B5E53),
            outlineVariant = Color(0xFF3B342E),

            error = Color(0xFFEF4444),
            onError = Color(0xFF1A0505),
            errorContainer = Color(0xFF4D1616),
            onErrorContainer = Color(0xFFFECACA)
        )
    }

    override fun getExtraColorScheme(): CustomColor {
        return CustomColor(
            toolBoxContainer = Color(0xFF342E29),
            heatMapCells = Color(0xFFF59E0B),
            dialogText = Color(0xFFF5EBDC)
        )
    }

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
    }

    override val name: String
        get() = "Solarized Sunset"

    override val description: String
        get() = "Warm Amber Oasis"

    override val expandQuestsText: String
        get() = "= = = = = = ="
}
