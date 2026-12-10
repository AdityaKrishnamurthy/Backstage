package com.adityak.backstage.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF3DDC97),
    onPrimary = Color(0xFF00281A),
    primaryContainer = Color(0xFF113D2C),
    onPrimaryContainer = Color(0xFFB4F5D6),
    secondaryContainer = Color(0xFF243039),
    onSecondaryContainer = Color(0xFFDCE5EE),
    background = Color(0xFF0F1216),
    onBackground = Color(0xFFE8ECF1),
    surface = Color(0xFF0F1216),
    onSurface = Color(0xFFE8ECF1),
    surfaceVariant = Color(0xFF1C2128),
    onSurfaceVariant = Color(0xFF9AA4B2),
    surfaceContainer = Color(0xFF171B21),
    surfaceContainerHigh = Color(0xFF1E232A),
    outline = Color(0xFF3A424D),
    outlineVariant = Color(0xFF262C34),
    error = Color(0xFFFF8A80),
)

private val Light = lightColorScheme(
    primary = Color(0xFF0E8A5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC9F2DE),
    onPrimaryContainer = Color(0xFF00301F),
    secondaryContainer = Color(0xFFE2E8EE),
    onSecondaryContainer = Color(0xFF1B232B),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF14181D),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF14181D),
    surfaceVariant = Color(0xFFE9ECF0),
    onSurfaceVariant = Color(0xFF5A6370),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F2F5),
    outline = Color(0xFFC3C9D1),
    outlineVariant = Color(0xFFE1E5EA),
)

@Composable
fun BackstageTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
