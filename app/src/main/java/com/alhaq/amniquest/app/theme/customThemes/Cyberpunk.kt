package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alhaq.amniquest.app.theme.data.CustomColor

class CyberpunkTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme {
        return darkColorScheme(
            primary = Color(0xFF00F0FF),
            onPrimary = Color(0xFF0B0A14),
            primaryContainer = Color(0xFF083947),
            onPrimaryContainer = Color(0xFFB8FCFF),

            secondary = Color(0xFFFF2E93),
            onSecondary = Color(0xFF140812),
            secondaryContainer = Color(0xFF471230),
            onSecondaryContainer = Color(0xFFFFCEE5),

            tertiary = Color(0xFFA855F7),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFF341852),
            onTertiaryContainer = Color(0xFFEBD4FF),

            background = Color(0xFF0B0914),
            onBackground = Color(0xFFECE9FA),

            surface = Color(0xFF130F21),
            onSurface = Color(0xFFE6E3F4),
            surfaceVariant = Color(0xFF231C3A),
            onSurfaceVariant = Color(0xFFA39AC0),

            surfaceContainerLowest = Color(0xFF080610),
            surfaceContainerLow = Color(0xFF141024),
            surfaceContainer = Color(0xFF1B1530),
            surfaceContainerHigh = Color(0xFF241D3D),
            surfaceContainerHighest = Color(0xFF2E254D),

            outline = Color(0xFF5A4E7D),
            outlineVariant = Color(0xFF2F264A),

            error = Color(0xFFFF3864),
            onError = Color(0xFF18040A),
            errorContainer = Color(0xFF4F1324),
            onErrorContainer = Color(0xFFFFCCD8)
        )
    }

    override fun getExtraColorScheme(): CustomColor {
        return CustomColor(
            toolBoxContainer = Color(0xFF241D3D),
            heatMapCells = Color(0xFF00F0FF),
            dialogText = Color(0xFFE6E3F4)
        )
    }

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
    }

    override val name: String
        get() = "Cyberpunk"

    override val description: String
        get() = "Welcome to Night City"

    override val expandQuestsText: String
        get() = ">>>>>>>"
}
