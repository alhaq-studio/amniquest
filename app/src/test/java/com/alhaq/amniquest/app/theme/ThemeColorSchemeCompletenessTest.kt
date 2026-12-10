package com.alhaq.amniquest.app.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.alhaq.amniquest.themes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorSchemeCompletenessTest {

    // Default M3 dark/light purple fallbacks that must never leak into AmniQuest themes
    private val m3DefaultDarkPrimaryContainer = Color(0xFF4F378B)
    private val m3DefaultLightPrimaryContainer = Color(0xFFEADDFF)

    @Test
    fun allRegisteredThemes_defineCompleteNonDefaultM3TokensAndReadableContrast() {
        assertEquals(14, themes.size)

        themes.forEach { (themeKey, theme) ->
            val scheme = theme.getRootColorScheme()
            val extra = theme.getExtraColorScheme()

            assertNotEquals("$themeKey leaked default M3 dark primaryContainer", m3DefaultDarkPrimaryContainer, scheme.primaryContainer)
            assertNotEquals("$themeKey leaked default M3 light primaryContainer", m3DefaultLightPrimaryContainer, scheme.primaryContainer)

            // Ensure surfaceContainer is intentionally distinct from pure background for depth
            assertNotEquals("$themeKey surfaceContainer should differ from background", scheme.background, scheme.surfaceContainer)

            // Ensure isLightTheme flag aligns with actual background luminance
            val bgLuminance = scheme.background.luminance()
            if (theme.isLightTheme) {
                assertTrue("$themeKey marked light but background luminance=$bgLuminance", bgLuminance > 0.5f)
                assertTrue("$themeKey light theme dialogText must be dark", extra.dialogText.luminance() < 0.3f)
            } else {
                assertTrue("$themeKey marked dark but background luminance=$bgLuminance", bgLuminance < 0.3f)
                assertTrue("$themeKey dark theme dialogText must be light", extra.dialogText.luminance() > 0.5f)
            }

            // Ensure primary & onPrimary have distinct contrast
            val primaryContrast = kotlin.math.abs(scheme.primary.luminance() - scheme.onPrimary.luminance())
            assertTrue("$themeKey primary/onPrimary contrast too low ($primaryContrast)", primaryContrast > 0.25f)
        }
    }
}
