package com.example.chs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = Color(0xFF24175E),
    secondary = Teal,
    onSecondary = Color.White,
    tertiary = Coral,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = Color(0xFF1B1830),
    surface = Color.White,
    onSurface = Color(0xFF1B1830),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outlineVariant = Color(0xFFDCD6F2),
    error = Color(0xFFD32F4F),
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandLight,
    onPrimary = Color(0xFF24175E),
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = Color(0xFFE6E0FF),
    secondary = TealLight,
    tertiary = CoralLight,
    background = DarkBackground,
    onBackground = Color(0xFFECE9F8),
    surface = DarkSurface,
    onSurface = Color(0xFFECE9F8),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outlineVariant = Color(0xFF3A3452),
    error = Color(0xFFFF8A9E),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun CHSTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Fara culori dinamice (Material You): aplicatia isi pastreaza paleta proprie
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
