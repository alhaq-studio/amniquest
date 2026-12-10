package com.alhaq.amniquest.app.theme.customThemes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.alhaq.amniquest.app.theme.data.CustomColor

class PaperLightTheme : BaseTheme {
    override val isLightTheme: Boolean = true

    override fun getRootColorScheme(): ColorScheme = lightColorScheme(
        primary = Color(0xFF5E8073),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCE7E2),
        onPrimaryContainer = Color(0xFF1D2E27),
        secondary = Color(0xFF6B7280),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE5E7EB),
        onSecondaryContainer = Color(0xFF1F2937),
        tertiary = Color(0xFF8AA399),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFF4F6F8),
        onBackground = Color(0xFF1F2937),
        surface = Color(0xFFF4F6F8),
        onSurface = Color(0xFF1F2937),
        surfaceVariant = Color(0xFFE5E7EB),
        onSurfaceVariant = Color(0xFF6B7280),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFEDF0F2),
        surfaceContainer = Color(0xFFE8ECEF),
        surfaceContainerHigh = Color(0xFFE2E6EA),
        surfaceContainerHighest = Color(0xFFD9DFE4),
        outline = Color(0xFFCBD5E1),
        outlineVariant = Color(0xFFD1D5DB),
        error = Color(0xFFDC2626),
        onError = Color(0xFFFFFFFF)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFFFFFFFF),
        heatMapCells = Color(0xFF5E8073),
        dialogText = Color(0xFF1F2937)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {}

    override val name: String = "Paper Light"
    override val price: Int = 0
    override val description: String = "Clean daylight minimalism with sage accents and soft pill surfaces"
    override val expandQuestsText: String = "View all quests"
}

class MidnightGlowTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme = darkColorScheme(
        primary = Color(0xFF67E8F9),
        onPrimary = Color(0xFF042029),
        primaryContainer = Color(0xFF123640),
        onPrimaryContainer = Color(0xFFCFFAFE),
        secondary = Color(0xFF22D3EE),
        onSecondary = Color(0xFF062028),
        secondaryContainer = Color(0xFF152028),
        onSecondaryContainer = Color(0xFFE0F2FE),
        background = Color(0xFF090B0E),
        onBackground = Color(0xFFF8FAFC),
        surface = Color(0xFF0D1117),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF171E26),
        onSurfaceVariant = Color(0xFF94A3B8),
        surfaceContainerLowest = Color(0xFF06080B),
        surfaceContainerLow = Color(0xFF11161D),
        surfaceContainer = Color(0xFF151B22),
        surfaceContainerHigh = Color(0xFF1B232C),
        surfaceContainerHighest = Color(0xFF232D38),
        outline = Color(0xFF334155),
        outlineVariant = Color(0xFF1E293B),
        error = Color(0xFFF87171),
        onError = Color(0xFF1F0909)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFF151B22),
        heatMapCells = Color(0xFF67E8F9),
        dialogText = Color(0xFFF1F5F9)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {}

    override val name: String = "Midnight Glow"
    override val price: Int = 0
    override val description: String = "Deep space obsidian with luminous cyan glass highlights"
    override val expandQuestsText: String = "View all quests"
}

class ObsidianBentoTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme = darkColorScheme(
        primary = Color(0xFF22C55E),
        onPrimary = Color(0xFF052E16),
        primaryContainer = Color(0xFF14532D),
        onPrimaryContainer = Color(0xFFDCFCE7),
        secondary = Color(0xFF4ADE80),
        onSecondary = Color(0xFF052E16),
        secondaryContainer = Color(0xFF1F2226),
        onSecondaryContainer = Color(0xFFE5E7EB),
        background = Color(0xFF111214),
        onBackground = Color(0xFFFAFAFA),
        surface = Color(0xFF16171A),
        onSurface = Color(0xFFF4F4F5),
        surfaceVariant = Color(0xFF222328),
        onSurfaceVariant = Color(0xFFA1A1AA),
        surfaceContainerLowest = Color(0xFF0B0C0E),
        surfaceContainerLow = Color(0xFF18191D),
        surfaceContainer = Color(0xFF1D1E23),
        surfaceContainerHigh = Color(0xFF25262C),
        surfaceContainerHighest = Color(0xFF2E3038),
        outline = Color(0xFF3F3F46),
        outlineVariant = Color(0xFF27272A),
        error = Color(0xFFF87171),
        onError = Color(0xFF1F0909)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFF1D1E23),
        heatMapCells = Color(0xFF22C55E),
        dialogText = Color(0xFFF4F4F5)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {}

    override val name: String = "Obsidian Bento"
    override val price: Int = 0
    override val description: String = "Structured dark bento cards with crisp emerald focus accents"
    override val expandQuestsText: String = "View all quests"
}

class BrutalistGridTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme = darkColorScheme(
        primary = Color(0xFFFF6B00),
        onPrimary = Color(0xFF1A0900),
        primaryContainer = Color(0xFF4D2000),
        onPrimaryContainer = Color(0xFFFFE4D1),
        secondary = Color(0xFFFB923C),
        onSecondary = Color(0xFF1A0900),
        secondaryContainer = Color(0xFF1E1E22),
        onSecondaryContainer = Color(0xFFF4F4F5),
        background = Color(0xFF121214),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF141416),
        onSurface = Color(0xFFF5F5F5),
        surfaceVariant = Color(0xFF202024),
        onSurfaceVariant = Color(0xFF9CA3AF),
        surfaceContainerLowest = Color(0xFF0C0C0E),
        surfaceContainerLow = Color(0xFF18181B),
        surfaceContainer = Color(0xFF1E1E22),
        surfaceContainerHigh = Color(0xFF27272A),
        surfaceContainerHighest = Color(0xFF323238),
        outline = Color(0xFF3F3F46),
        outlineVariant = Color(0xFF27272A),
        error = Color(0xFFEF4444),
        onError = Color(0xFFFFFFFF)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFF1E1E22),
        heatMapCells = Color(0xFFFF6B00),
        dialogText = Color(0xFFF5F5F5)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineColor = Color.White.copy(alpha = 0.045f)
            val cols = 4
            val rows = 6
            for (i in 1 until cols) {
                val x = size.width * (i.toFloat() / cols)
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (j in 1 until rows) {
                val y = size.height * (j.toFloat() / rows)
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
        }
    }

    override val name: String = "Brutalist Grid"
    override val price: Int = 0
    override val description: String = "Industrial architectural grid with high-contrast safety orange"
    override val expandQuestsText: String = "VIEW ALL"
}

class WarmEditorialTheme : BaseTheme {
    override val isLightTheme: Boolean = true

    override fun getRootColorScheme(): ColorScheme = lightColorScheme(
        primary = Color(0xFF5B7562),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDDE6DF),
        onPrimaryContainer = Color(0xFF1E2B22),
        secondary = Color(0xFF8C7A6B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE5D9CC),
        onSecondaryContainer = Color(0xFF26221E),
        background = Color(0xFFF8F3EC),
        onBackground = Color(0xFF26221E),
        surface = Color(0xFFF8F3EC),
        onSurface = Color(0xFF26221E),
        surfaceVariant = Color(0xFFEAE1D5),
        onSurfaceVariant = Color(0xFF786E65),
        surfaceContainerLowest = Color(0xFFFFFCF8),
        surfaceContainerLow = Color(0xFFF2EBE1),
        surfaceContainer = Color(0xFFEBE2D6),
        surfaceContainerHigh = Color(0xFFE5D9CC),
        surfaceContainerHighest = Color(0xFFD9CBB9),
        outline = Color(0xFFC8B9A6),
        outlineVariant = Color(0xFFDDD2C4),
        error = Color(0xFFB91C1C),
        onError = Color(0xFFFFFFFF)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFFE5D9CC),
        heatMapCells = Color(0xFF5B7562),
        dialogText = Color(0xFF26221E)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {}

    override val name: String = "Warm Editorial"
    override val price: Int = 0
    override val description: String = "Parchment paper palette with olive-sage ink and ruled lines"
    override val expandQuestsText: String = "View all quests"
}

class EmeraldGlassTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme = darkColorScheme(
        primary = Color(0xFFD4B483),
        onPrimary = Color(0xFF241B0B),
        primaryContainer = Color(0xFF183D3D),
        onPrimaryContainer = Color(0xFFF3E5AB),
        secondary = Color(0xFF86EFAC),
        onSecondary = Color(0xFF072217),
        secondaryContainer = Color(0xFF112E30),
        onSecondaryContainer = Color(0xFFE2F1EE),
        background = Color(0xFF081A1C),
        onBackground = Color(0xFFF3F4F6),
        surface = Color(0xFF0D2426),
        onSurface = Color(0xFFF1F5F4),
        surfaceVariant = Color(0xFF143134),
        onSurfaceVariant = Color(0xFF9FB3B5),
        surfaceContainerLowest = Color(0xFF051112),
        surfaceContainerLow = Color(0xFF0F282A),
        surfaceContainer = Color(0xFF132F32),
        surfaceContainerHigh = Color(0xFF193B3E),
        surfaceContainerHighest = Color(0xFF21484C),
        outline = Color(0xFF8F7B58),
        outlineVariant = Color(0xFF2A4A4C),
        error = Color(0xFFF87171),
        onError = Color(0xFF1F0909)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFF132F32),
        heatMapCells = Color(0xFFD4B483),
        dialogText = Color(0xFFF1F5F4)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {}

    override val name: String = "Emerald Glass"
    override val price: Int = 0
    override val description: String = "Deep jade frosted glass with warm gold borders"
    override val expandQuestsText: String = "View all quests"
}

class MintFocusTheme : BaseTheme {
    override fun getRootColorScheme(): ColorScheme = darkColorScheme(
        primary = Color(0xFF6EE7B7),
        onPrimary = Color(0xFF042619),
        primaryContainer = Color(0xFF0F3B2B),
        onPrimaryContainer = Color(0xFFD1FAE5),
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF042619),
        secondaryContainer = Color(0xFF151C22),
        onSecondaryContainer = Color(0xFFE2E8F0),
        background = Color(0xFF0B0D11),
        onBackground = Color(0xFFF8FAFC),
        surface = Color(0xFF10141A),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF182028),
        onSurfaceVariant = Color(0xFF94A3B8),
        surfaceContainerLowest = Color(0xFF07090C),
        surfaceContainerLow = Color(0xFF12171E),
        surfaceContainer = Color(0xFF161C24),
        surfaceContainerHigh = Color(0xFF1C242E),
        surfaceContainerHighest = Color(0xFF242E3B),
        outline = Color(0xFF34D399),
        outlineVariant = Color(0xFF1F2937),
        error = Color(0xFFF87171),
        onError = Color(0xFF1F0909)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFF161C24),
        heatMapCells = Color(0xFF6EE7B7),
        dialogText = Color(0xFFF1F5F9)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {}

    override val name: String = "Mint Focus"
    override val price: Int = 0
    override val description: String = "Dark bento dashboard with crisp mint-emerald focus cards"
    override val expandQuestsText: String = "View all quests"
}
