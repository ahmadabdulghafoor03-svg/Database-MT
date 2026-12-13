package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Navy800,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Navy900,
    secondary = Purple600,
    onSecondary = Color.White,
    secondaryContainer = Purple100,
    onSecondaryContainer = Purple700,
    tertiary = Cyan600,
    onTertiary = Color.White,
    tertiaryContainer = Cyan100,
    onTertiaryContainer = Cyan700,
    background = LightBg,
    onBackground = LightOnBg,
    surface = LightSurface,
    onSurface = LightOnBg,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnMuted,
    outline = LightOutline,
    outlineVariant = Color(0xFFE4EAF5),
    error = ExpenseRoseDark,
    onError = Color.White,
    errorContainer = ExpenseRoseSoft,
    onErrorContainer = Color(0xFF881337)
)

private val DarkColors = darkColorScheme(
    primary = Cyan400,
    onPrimary = Navy950,
    primaryContainer = Navy700,
    onPrimaryContainer = Color.White,
    secondary = Purple400,
    onSecondary = Navy950,
    secondaryContainer = Color(0xFF331B6B),
    onSecondaryContainer = Purple100,
    tertiary = Cyan500,
    onTertiary = Navy950,
    tertiaryContainer = Color(0xFF0A3A4A),
    onTertiaryContainer = Cyan100,
    background = DarkBg,
    onBackground = DarkOnBg,
    surface = DarkSurface,
    onSurface = DarkOnBg,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1D2C5E),
    error = Color(0xFFFB7185),
    onError = Navy950,
    errorContainer = Color(0xFF5A162B),
    onErrorContainer = ExpenseRoseSoft
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MasterPrintersTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
