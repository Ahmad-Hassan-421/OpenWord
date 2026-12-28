package com.openword.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.openword.app.core.storage.ThemePreference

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

private val LightOpenWordColors = OpenWordColors(
    bgPrimary = Color(0xFFF4F6FB),
    bgElevated = Color(0xFFFFFFFF),
    bgInteractive = Color(0xFFE7ECF7),
    glassStroke = Color(0xFFCBD5E1),
    indigo = Color(0xFF2C3192),
    indigoBright = Color(0xFF3940B5),
    cyan = Color(0xFF0284C7),
    coral = Color(0xFFDC2626),
    amber = Color(0xFFD97706),
    emerald = Color(0xFF16A34A),
    violet = Color(0xFF7C3AED),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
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

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    error = Color(0xFFDC2626),
    onError = Color.White,
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE7ECF7),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
)

@Composable
fun OpenWordTheme(
    preference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (preference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val openWordColors = if (useDark) OpenWordColors() else LightOpenWordColors
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(LocalOpenWordColors provides openWordColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OpenWordTypography,
            content = content,
        )
    }
}
