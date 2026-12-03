package org.example.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** The app's own light/dark colours (no dynamic colour); extra brief colours come from [appColors]. */
@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalReduceMotion provides rememberReduceMotionSetting(),
        LocalAppColors provides if (darkTheme) AppColorsDefaults.Dark else AppColorsDefaults.Light,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) BaselineDark else BaselineLight,
            typography = AppTypography,
            content = content,
        )
    }
}

/** Extra app colours (chatWallpaper, bubbleIn/Out, onBubble, bubbleMeta, tickRead, danger) for the current theme. */
@Composable
@ReadOnlyComposable
fun appColors(): AppColors = LocalAppColors.current
