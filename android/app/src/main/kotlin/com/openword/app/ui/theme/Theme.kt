package com.openword.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class OpenWordColors(
    val bgPrimary: Color = OpenWordPalette.BgPrimary,
    val bgElevated: Color = OpenWordPalette.BgElevated,
    val bgInteractive: Color = OpenWordPalette.BgInteractive,
    val glassStroke: Color = OpenWordPalette.GlassStroke,
    val indigo: Color = OpenWordPalette.Indigo,
    val indigoBright: Color = OpenWordPalette.IndigoBright,
    val cyan: Color = OpenWordPalette.Cyan,
    val coral: Color = OpenWordPalette.Coral,
    val amber: Color = OpenWordPalette.Amber,
    val emerald: Color = OpenWordPalette.Emerald,
    val violet: Color = OpenWordPalette.Violet,
    val textPrimary: Color = OpenWordPalette.TextPrimary,
    val textSecondary: Color = OpenWordPalette.TextSecondary,
    val textMuted: Color = OpenWordPalette.TextMuted,
)

val LocalOpenWordColors = staticCompositionLocalOf { OpenWordColors() }

private val DarkColorScheme = darkColorScheme(
    primary = OpenWordPalette.Cyan,
    onPrimary = OpenWordPalette.BgPrimary,
    primaryContainer = OpenWordPalette.Indigo,
    onPrimaryContainer = OpenWordPalette.TextPrimary,
    secondary = OpenWordPalette.Amber,
    onSecondary = OpenWordPalette.BgPrimary,
    tertiary = OpenWordPalette.Violet,
    onTertiary = OpenWordPalette.TextPrimary,
    error = OpenWordPalette.Coral,
    onError = OpenWordPalette.TextPrimary,
    background = OpenWordPalette.BgPrimary,
    onBackground = OpenWordPalette.TextPrimary,
    surface = OpenWordPalette.BgElevated,
    onSurface = OpenWordPalette.TextPrimary,
    surfaceVariant = OpenWordPalette.BgInteractive,
    onSurfaceVariant = OpenWordPalette.TextSecondary,
    outline = OpenWordPalette.GlassStroke,
)

@Composable
fun OpenWordTheme(
    content: @Composable () -> Unit,
) {
    val openWordColors = OpenWordColors()
    CompositionLocalProvider(LocalOpenWordColors provides openWordColors) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = OpenWordTypography,
            content = content,
        )
    }
}
