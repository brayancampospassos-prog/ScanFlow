package com.scanflow.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Indigo = Color(0xFF6C63FF)
val Teal = Color(0xFF19C3A6)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B52F0), onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E2FF), onPrimaryContainer = Color(0xFF17116E),
    secondary = Color(0xFF0B8F79), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4F5EA), onSecondaryContainer = Color(0xFF00382D),
    background = Color(0xFFF5F6FB), onBackground = Color(0xFF14151F),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF14151F),
    surfaceVariant = Color(0xFFEAECF6), onSurfaceVariant = Color(0xFF50546B),
    outline = Color(0xFFB9BCD3),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9B4FF), onPrimary = Color(0xFF1D1580),
    primaryContainer = Color(0xFF3B33C5), onPrimaryContainer = Color(0xFFE5E2FF),
    secondary = Color(0xFF4FE3C6), onSecondary = Color(0xFF00382D),
    secondaryContainer = Color(0xFF0B5F51), onSecondaryContainer = Color(0xFFC4F5EA),
    background = Color(0xFF0D0F18), onBackground = Color(0xFFE7E8F3),
    surface = Color(0xFF151824), onSurface = Color(0xFFE7E8F3),
    surfaceVariant = Color(0xFF232739), onSurfaceVariant = Color(0xFFB4B7CE),
    outline = Color(0xFF6A6E88),
)

@Composable
fun ScanFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
