package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alhaq.amniquest.app.theme.data.CustomColor

class NordicFrostTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme {
        return darkColorScheme(
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF082032),
            primaryContainer = Color(0xFF0C4A6E),
            onPrimaryContainer = Color(0xFFE0F2FE),

            secondary = Color(0xFF7DD3FC),
            onSecondary = Color(0xFF082032),
            secondaryContainer = Color(0xFF16324A),
            onSecondaryContainer = Color(0xFFBAE6FD),

            tertiary = Color(0xFFA5F3FC),
            onTertiary = Color(0xFF082F36),
            tertiaryContainer = Color(0xFF164E63),
            onTertiaryContainer = Color(0xFFCFFAFE),

            background = Color(0xFF0B1220),
            onBackground = Color(0xFFF8FAFC),

            surface = Color(0xFF111B2E),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF1E2D45),
            onSurfaceVariant = Color(0xFF94A3B8),

            surfaceContainerLowest = Color(0xFF080E1A),
            surfaceContainerLow = Color(0xFF131E33),
            surfaceContainer = Color(0xFF18253D),
            surfaceContainerHigh = Color(0xFF20304D),
            surfaceContainerHighest = Color(0xFF293B5C),

            outline = Color(0xFF475569),
            outlineVariant = Color(0xFF273752),

            error = Color(0xFFF87171),
            onError = Color(0xFF1F0909),
            errorContainer = Color(0xFF4C1D24),
            onErrorContainer = Color(0xFFFECACA)
        )
    }

    override fun getExtraColorScheme(): CustomColor {
        return CustomColor(
            toolBoxContainer = Color(0xFF20304D),
            heatMapCells = Color(0xFF38BDF8),
            dialogText = Color(0xFFF1F5F9)
        )
    }

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
    }

    override val name: String
        get() = "Nordic Frost"

    override val description: String
        get() = "Arctic Clarity & Focus"

    override val expandQuestsText: String
        get() = "* * * * * * *"
}
