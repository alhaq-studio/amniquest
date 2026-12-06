package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alhaq.amniquest.app.theme.data.CustomColor

class PitchBlackTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme {
        return darkColorScheme(
            primary = Color(0xFFFFFFFF),
            onPrimary = Color(0xFF0A0A0C),
            primaryContainer = Color(0xFF27272E),
            onPrimaryContainer = Color(0xFFF4F4F6),

            secondary = Color(0xFFA1A1AA),
            onSecondary = Color(0xFF09090B),
            secondaryContainer = Color(0xFF1F1F25),
            onSecondaryContainer = Color(0xFFE4E4E7),

            tertiary = Color(0xFFD4D4D8),
            onTertiary = Color(0xFF09090B),
            tertiaryContainer = Color(0xFF24242B),
            onTertiaryContainer = Color(0xFFE4E4E7),

            background = Color(0xFF000000),
            onBackground = Color(0xFFF8F8FA),

            surface = Color(0xFF0D0D10),
            onSurface = Color(0xFFF4F4F6),
            surfaceVariant = Color(0xFF1E1E24),
            onSurfaceVariant = Color(0xFFA1A1AA),

            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF101014),
            surfaceContainer = Color(0xFF15151A),
            surfaceContainerHigh = Color(0xFF1C1C22),
            surfaceContainerHighest = Color(0xFF25252D),

            outline = Color(0xFF52525B),
            outlineVariant = Color(0xFF27272E),

            error = Color(0xFFEF4444),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFF3F1518),
            onErrorContainer = Color(0xFFFECACA)
        )
    }

    override fun getExtraColorScheme(): CustomColor {
        return CustomColor(
            toolBoxContainer = Color(0xFF1C1C22),
            heatMapCells = Color(0xFFFFFFFF),
            dialogText = Color(0xFFF4F4F6)
        )
    }

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
    }

    override val name: String
        get() = "Pitch Black"
    override val description: String
        get() = "Into Nothingness"
    override val expandQuestsText: String
        get() = "+ + + + + + +"
}
