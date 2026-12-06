package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alhaq.amniquest.app.screens.theme_animations.cherry_blossoms.FocusSakura
import com.alhaq.amniquest.app.screens.theme_animations.cherry_blossoms.SakuraTree
import com.alhaq.amniquest.app.theme.data.CustomColor

class CherryBlossomsTheme : BaseTheme {
    override val isLightTheme: Boolean
        get() = true

    override fun getRootColorScheme(): ColorScheme {
        return lightColorScheme(
            primary = Color(0xFFC2446E),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFD6E3),
            onPrimaryContainer = Color(0xFF4A0E22),

            secondary = Color(0xFF8F4A63),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFADCE7),
            onSecondaryContainer = Color(0xFF421928),

            tertiary = Color(0xFF7D5260),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFFFE5EE),
            onTertiaryContainer = Color(0xFF472531),

            background = Color(0xFFFFF8FA),
            onBackground = Color(0xFF3A1F2B),

            surface = Color(0xFFFDF0F4),
            onSurface = Color(0xFF3A1F2B),
            surfaceVariant = Color(0xFFF5DDE6),
            onSurfaceVariant = Color(0xFF734F5E),

            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFDF0F5),
            surfaceContainer = Color(0xFFFAE6EE),
            surfaceContainerHigh = Color(0xFFF5DAE5),
            surfaceContainerHighest = Color(0xFFEFCDD9),

            outline = Color(0xFF9E7786),
            outlineVariant = Color(0xFFE6C3D0),

            error = Color(0xFFD14B5A),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD9),
            onErrorContainer = Color(0xFF5A151E)
        )
    }

    override fun getExtraColorScheme(): CustomColor {
        return CustomColor(
            toolBoxContainer = Color(0xFFFFFFFF).copy(alpha = 0.55f),
            heatMapCells = Color(0xFFC2446E),
            dialogText = Color(0xFF3A1F2B)
        )
    }

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
        SakuraTree(innerPadding = innerPadding)
    }

    @Composable
    override fun DeepFocusThemeObjects(
        innerPadding: PaddingValues,
        progres: Float,
        uniqueIdentifier: String
    ) {
        FocusSakura(progres, innerPadding = innerPadding, seedKey = uniqueIdentifier)
    }

    override val name: String
        get() = "Cherry Blossoms"
    override val description: String
        get() = "Blossoms in quiet focus"
    override val expandQuestsText: String
        get() = "~ ~ ~ ~ ~ ~ ~"
    override val docLink: String?
        get() = "asset://docs/theme/cherryblossom.md"
}
