package com.alhaq.amniquest.app.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.alhaq.amniquest.app.theme.customThemes.BaseTheme
import com.alhaq.amniquest.app.theme.customThemes.PitchBlackTheme

val pitchBlackTheme = PitchBlackTheme()
val LocalCustomTheme = staticCompositionLocalOf<BaseTheme> { pitchBlackTheme }
val LocalIs24HrClock = compositionLocalOf { false }

val AmniShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun LauncherTheme(
    customTheme: BaseTheme,
    darkTheme: Boolean = !customTheme.isLightTheme,
    dynamicColor: Boolean = false,
    is24HrClock: Boolean = LocalIs24HrClock.current,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = customTheme.isLightTheme
            controller.isAppearanceLightNavigationBars = customTheme.isLightTheme
        }
    }

    CompositionLocalProvider(
        LocalCustomTheme provides customTheme,
        LocalIs24HrClock provides is24HrClock,
    ) {
        MaterialTheme(
            colorScheme = customTheme.getRootColorScheme(),
            typography = customTypography,
            shapes = AmniShapes,
            content = content
        )
    }
}
