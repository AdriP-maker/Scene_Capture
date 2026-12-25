package io.scenecapture.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FieldDarkScheme = darkColorScheme(
    primary = Color(0xFFF5A623),
    onPrimary = Color(0xFF1A140A),
    secondary = Color(0xFF56B4E9),
    onSecondary = Color(0xFF0A1924),
    background = Color(0xFF111317),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF1A1E24),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF252A33),
    onSurfaceVariant = Color(0xFFC2C9D6),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF290A0A),
)

@Composable
fun SceneCaptureTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FieldDarkScheme,
        content = content,
    )
}
