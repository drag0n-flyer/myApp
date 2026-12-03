package org.example.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The app's own light and dark schemes from the UI overhaul brief ("Design tokens"); no dynamic colour.
 * Every M3 role is written out: accent roles from the brief's accent tokens, surfaces and the surfaceContainer
 * ladder from its quiet neutral-green family, secondary/tertiary as muted neutral greens.
 * BaselineThemeTest fails if any role falls back to the stock scheme.
 */
internal val BaselineLight = lightColorScheme(
    primary = Color(0xFF0A7F5A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7F3E6),
    onPrimaryContainer = Color(0xFF064E38),
    secondary = Color(0xFF4F6359),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD7F3E6),
    onSecondaryContainer = Color(0xFF064E38),
    tertiary = Color(0xFF3E6373),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDEEF5),
    onTertiaryContainer = Color(0xFF0B3040),
    error = Color(0xFFD93025),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBDAD7),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111B17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111B17),
    surfaceVariant = Color(0xFFE6EAE8),
    onSurfaceVariant = Color(0xFF5F6B66),
    outline = Color(0xFF76827C),
    inversePrimary = Color(0xFF2BC48A),
    surfaceTint = Color(0xFF0A7F5A),
    inverseSurface = Color(0xFF26302C),
    inverseOnSurface = Color(0xFFEDF1EF),
    outlineVariant = Color(0xFFE6EAE8),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDFE4E2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F7F6),
    surfaceContainer = Color(0xFFF5F7F6),
    surfaceContainerHigh = Color(0xFFEEF2F0),
    surfaceContainerHighest = Color(0xFFE8ECEA),
    primaryFixed = Color(0xFFD7F3E6),
    primaryFixedDim = Color(0xFF8FD9B9),
    onPrimaryFixed = Color(0xFF032A1E),
    onPrimaryFixedVariant = Color(0xFF064E38),
    secondaryFixed = Color(0xFFD2E8DC),
    secondaryFixedDim = Color(0xFFB7CCC0),
    onSecondaryFixed = Color(0xFF0B1F17),
    onSecondaryFixedVariant = Color(0xFF384B41),
    tertiaryFixed = Color(0xFFC9E6F2),
    tertiaryFixedDim = Color(0xFFADCAD6),
    onTertiaryFixed = Color(0xFF021F2B),
    onTertiaryFixedVariant = Color(0xFF254B5B),
)

internal val BaselineDark = darkColorScheme(
    primary = Color(0xFF2BC48A),
    onPrimary = Color(0xFF06231A),
    primaryContainer = Color(0xFF124C3A),
    onPrimaryContainer = Color(0xFFBDF0D9),
    secondary = Color(0xFFB7CCC0),
    onSecondary = Color(0xFF22352B),
    secondaryContainer = Color(0xFF124C3A),
    onSecondaryContainer = Color(0xFFBDF0D9),
    tertiary = Color(0xFFADCAD6),
    onTertiary = Color(0xFF123743),
    tertiaryContainer = Color(0xFF254B5B),
    onTertiaryContainer = Color(0xFFC9E6F2),
    error = Color(0xFFF2706A),
    onError = Color(0xFF4A0907),
    errorContainer = Color(0xFF8C1F19),
    onErrorContainer = Color(0xFFFBDAD7),
    background = Color(0xFF0F1614),
    onBackground = Color(0xFFE7ECEA),
    surface = Color(0xFF0F1614),
    onSurface = Color(0xFFE7ECEA),
    surfaceVariant = Color(0xFF24302C),
    onSurfaceVariant = Color(0xFF93A19B),
    outline = Color(0xFF6E7C76),
    inversePrimary = Color(0xFF0A7F5A),
    surfaceTint = Color(0xFF2BC48A),
    inverseSurface = Color(0xFFE7ECEA),
    inverseOnSurface = Color(0xFF26302C),
    outlineVariant = Color(0xFF24302C),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2E3B37),
    surfaceDim = Color(0xFF0B1210),
    surfaceContainerLowest = Color(0xFF0F1614),
    surfaceContainerLow = Color(0xFF1C2623),
    surfaceContainer = Color(0xFF1C2623),
    surfaceContainerHigh = Color(0xFF26322E),
    surfaceContainerHighest = Color(0xFF303D39),
    primaryFixed = Color(0xFFD7F3E6),
    primaryFixedDim = Color(0xFF8FD9B9),
    onPrimaryFixed = Color(0xFF032A1E),
    onPrimaryFixedVariant = Color(0xFF064E38),
    secondaryFixed = Color(0xFFD2E8DC),
    secondaryFixedDim = Color(0xFFB7CCC0),
    onSecondaryFixed = Color(0xFF0B1F17),
    onSecondaryFixedVariant = Color(0xFF384B41),
    tertiaryFixed = Color(0xFFC9E6F2),
    tertiaryFixedDim = Color(0xFFADCAD6),
    onTertiaryFixed = Color(0xFF021F2B),
    onTertiaryFixedVariant = Color(0xFF254B5B),
)

/**
 * Brief colours that Material has no role for. Read inside AppTheme with `appColors()`
 * (e.g. `appColors().bubbleOut`); provided through [LocalAppColors].
 */
data class AppColors(
    val chatWallpaper: Color,
    val bubbleIn: Color,
    val bubbleOut: Color,
    val onBubble: Color,
    val bubbleMeta: Color,
    val tickRead: Color,
    val danger: Color,
    /** Page behind grouped cards (settings and info pages) and the card fill on it. Dark keeps the page colour. */
    val groupedBackground: Color = Color(0xFFF2F5F3),
    val groupedCard: Color = Color(0xFFFFFFFF),
    val tiles: SettingsTileColors = SettingsTileColors.Light,
)

/**
 * Fill colours of the rounded icon tiles on the Settings list, one per iPhone row colour. Each is dark enough for a
 * white icon (at least 3:1) in its theme; the dark set is a little deeper and calmer so the tiles do not glare.
 */
data class SettingsTileColors(
    val blue: Color,
    val green: Color,
    val indigo: Color,
    val orange: Color,
    val purple: Color,
    val red: Color,
    val teal: Color,
    val pink: Color,
    val gray: Color,
) {
    companion object {
        val Light = SettingsTileColors(
            blue = Color(0xFF0A6EE8), green = Color(0xFF248A3D), indigo = Color(0xFF5856D6), orange = Color(0xFFC96A00),
            purple = Color(0xFFA24BD3), red = Color(0xFFE5342B), teal = Color(0xFF17808F), pink = Color(0xFFD82350),
            gray = Color(0xFF7A7A80),
        )
        val Dark = SettingsTileColors(
            blue = Color(0xFF2B6FCF), green = Color(0xFF2E8A47), indigo = Color(0xFF5654C4), orange = Color(0xFFB8680F),
            purple = Color(0xFF9150BD), red = Color(0xFFC9423A), teal = Color(0xFF1C7F8C), pink = Color(0xFFC0325A),
            gray = Color(0xFF6B6B72),
        )
    }
}

object AppColorsDefaults {
    val Light = AppColors(
        chatWallpaper = Color(0xFFEFEBE4),
        bubbleIn = Color(0xFFFFFFFF),
        bubbleOut = Color(0xFFD9F7E3),
        onBubble = Color(0xFF111B17),
        bubbleMeta = Color(0xFF5F6B66),
        tickRead = Color(0xFF1E9BE0),
        danger = Color(0xFFD93025),
    )
    val Dark = AppColors(
        chatWallpaper = Color(0xFF0A100E),
        bubbleIn = Color(0xFF1C2623),
        bubbleOut = Color(0xFF135C45),
        onBubble = Color(0xFFE7ECEA),
        bubbleMeta = Color(0xFF93A19B),
        tickRead = Color(0xFF53BDEB),
        danger = Color(0xFFF2706A),
        groupedBackground = Color(0xFF0F1614),
        groupedCard = Color(0xFF1C2623),
        tiles = SettingsTileColors.Dark,
    )
}

val LocalAppColors = staticCompositionLocalOf { AppColorsDefaults.Light }
