package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = BlueprintNavy,
    primaryContainer = BlueprintCobalt,
    onPrimaryContainer = Color.White,
    secondary = DarkSecondary,
    onSecondary = InkPrimary,
    secondaryContainer = WarmAmberDark,
    onSecondaryContainer = WarmAmberLight,
    tertiary = DarkTertiary,
    onTertiary = InkPrimary,
    background = DarkCanvas,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = DarkOutline,
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF7F1D1D)
)

private val LightColorScheme = lightColorScheme(
    primary = BlueprintCobalt,
    onPrimary = Color.White,
    primaryContainer = BlueprintSky,
    onPrimaryContainer = BlueprintNavy,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberLight,
    onSecondaryContainer = WarmAmberDark,
    tertiary = StructuralEmerald,
    onTertiary = Color.White,
    tertiaryContainer = StructuralEmeraldLight,
    onTertiaryContainer = Color(0xFF064E3B),
    background = DraftPaper,
    onBackground = InkPrimary,
    surface = DraftSurface,
    onSurface = InkPrimary,
    surfaceVariant = DraftSurfaceAlt,
    onSurfaceVariant = InkSecondary,
    outline = DraftBorder,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorCrimsonLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
fun HouseDesignerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
