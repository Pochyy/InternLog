package com.internlog.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val InternLogTeal = Color(0xFF0D9488)
val InternLogTealDark = Color(0xFF115E59)
val InternLogOrange = Color(0xFFEA580C)

private val InternLogColors = lightColorScheme(
    primary = InternLogTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = InternLogTealDark,
    secondary = InternLogOrange,
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF99F6E4),
    error = Color(0xFFB91C1C)
)

@Composable
fun InternLogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = InternLogColors, content = content)
}
