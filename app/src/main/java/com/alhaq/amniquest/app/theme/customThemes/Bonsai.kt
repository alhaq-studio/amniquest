package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alhaq.amniquest.app.screens.theme_animations.bonsai.BonsaiTree
import com.alhaq.amniquest.app.screens.theme_animations.bonsai.RandomBonsaiTree
import com.alhaq.amniquest.app.theme.data.CustomColor

class BonsaiTheme : BaseTheme {
    override val isLightTheme: Boolean
        get() = true

    override fun getRootColorScheme(): ColorScheme {
        return lightColorScheme(
            primary = Color(0xFF2F6F3A),
            onPrimary = Color(0xFFF5FBF2),
            primaryContainer = Color(0xFFCDE5C7),
            onPrimaryContainer = Color(0xFF16381C),

            secondary = Color(0xFF5D7A38),
            onSecondary = Color(0xFFF7FAF2),
            secondaryContainer = Color(0xFFDAE6C8),
            onSecondaryContainer = Color(0xFF253615),

            tertiary = Color(0xFF4A7260),
            onTertiary = Color(0xFFF2FAF6),
            tertiaryContainer = Color(0xFFCDE2D8),
            onTertiaryContainer = Color(0xFF17362A),

            background = Color(0xFFF8F8F4),
            onBackground = Color(0xFF232B21),

            surface = Color(0xFFF1F4EC),
            onSurface = Color(0xFF253123),
            surfaceVariant = Color(0xFFDFE7D6),
            onSurfaceVariant = Color(0xFF53634E),

            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF2F5ED),
            surfaceContainer = Color(0xFFEAF0E3),
            surfaceContainerHigh = Color(0xFFE0E8D7),
            surfaceContainerHighest = Color(0xFFD5E0CA),

            outline = Color(0xFF7D8C76),
            outlineVariant = Color(0xFFC5D2BC),

            error = Color(0xFFC64B4B),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFF9DADA),
            onErrorContainer = Color(0xFF5B1717)
        )
    }

    override fun getExtraColorScheme(): CustomColor {
        return CustomColor(
            toolBoxContainer = Color(0xFF2F3D1F).copy(alpha = 0.25f),
            heatMapCells = Color(0xFF2F6F3A),
            dialogText = Color(0xFF253123)
        )
    }

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
        BonsaiTree(innerPadding = innerPadding)
    }

    @Composable
    override fun DeepFocusThemeObjects(
        innerPadding: PaddingValues,
        progress: Float,
        uniqueIdentifier: String
    ) {
        RandomBonsaiTree(progress, innerPadding = innerPadding, seedKey = uniqueIdentifier)
    }

    override val name: String
        get() = "Bonsai"
    override val description: String
        get() = "A small tree, a vast universe"
    override val expandQuestsText: String
        get() = "^ ^ ^ ^ ^ ^ ^"
    override val docLink: String?
        get() = "asset://docs/theme/bonsai.md"
}
