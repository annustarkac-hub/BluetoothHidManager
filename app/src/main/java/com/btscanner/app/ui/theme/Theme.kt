package com.btscanner.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Semantic colours that Material's ColorScheme has no slot for. */
@Immutable
data class BtColors(
    val connected: Color,
    val connectedContainer: Color,
    val pending: Color,
    val pendingContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val idle: Color,
    /** 1dp hairline borders on cards and glass surfaces. */
    val hairline: Color,
    /** Brighter hairline for glass overlays on top of the camera feed. */
    val glassHairline: Color,
    /** Translucent fill for overlays on top of the camera feed. */
    val glass: Color,
    val glassStrong: Color,
    val scrim: Color,
    val laser: Color,
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Palette.Emerald400,
    onPrimary = Palette.Emerald950,
    primaryContainer = Palette.Emerald900,
    onPrimaryContainer = Palette.Emerald200,
    inversePrimary = Palette.Emerald600,
    secondary = Palette.Slate300,
    onSecondary = Palette.Obsidian900,
    secondaryContainer = Palette.Slate700,
    onSecondaryContainer = Palette.Slate100,
    tertiary = Palette.Sky300,
    onTertiary = Palette.Sky950,
    tertiaryContainer = Palette.Sky950,
    onTertiaryContainer = Palette.Sky300,
    error = Palette.Red400,
    onError = Palette.Red950,
    errorContainer = Palette.Red950,
    onErrorContainer = Palette.Red400,
    background = Palette.Obsidian900,
    onBackground = Palette.Slate100,
    surface = Palette.Obsidian900,
    onSurface = Palette.Slate100,
    surfaceVariant = Palette.Slate750,
    onSurfaceVariant = Palette.Slate400,
    surfaceTint = Color.Transparent, // flat, no purple-ish elevation tint
    inverseSurface = Palette.Slate100,
    inverseOnSurface = Palette.Obsidian900,
    outline = Palette.Slate600,
    outlineVariant = Palette.Slate700,
    scrim = Color.Black,
    surfaceBright = Palette.Slate700,
    surfaceDim = Palette.Obsidian950,
    surfaceContainerLowest = Palette.Obsidian950,
    surfaceContainerLow = Palette.Slate850,
    surfaceContainer = Palette.Slate800,
    surfaceContainerHigh = Palette.Slate750,
    surfaceContainerHighest = Palette.Slate650,
)

private val DarkBtColors = BtColors(
    connected = Palette.Emerald400,
    connectedContainer = Palette.Emerald900,
    pending = Palette.Amber400,
    pendingContainer = Palette.Amber950,
    danger = Palette.Red400,
    dangerContainer = Palette.Red950,
    idle = Palette.Slate500,
    hairline = Color.White.copy(alpha = 0.07f),
    glassHairline = Color.White.copy(alpha = 0.14f),
    glass = Color(0xB30A0E14),
    glassStrong = Color(0xD90A0E14),
    scrim = Color(0xCC000000),
    laser = Palette.Emerald400,
)

val LocalBtColors = staticCompositionLocalOf { DarkBtColors }

/**
 * Dark-first theme. A retail counter app is used for hours under mixed lighting next to a
 * camera preview, so the app always renders dark — consistent contrast, no purple defaults.
 */
@Composable
fun BtScannerTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBtColors provides DarkBtColors) {
        MaterialTheme(
            colorScheme = DarkScheme,
            typography = BtTypography,
            shapes = BtShapes
        ) {
            // Screens draw on plain Box/Column backgrounds rather than Surface, so set the
            // default content colour here; otherwise un-styled Text falls back to black.
            CompositionLocalProvider(LocalContentColor provides DarkScheme.onSurface, content = content)
        }
    }
}

/** Shorthand: `BtTheme.colors.connected`. */
object BtTheme {
    val colors: BtColors
        @Composable get() = LocalBtColors.current
}
