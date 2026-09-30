package com.example.swarajlibrary.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = NavyBlue,
    onPrimary = White,
    primaryContainer = NavyBlueLight,
    onPrimaryContainer = White,
    secondary = Gold,
    onSecondary = White,
    secondaryContainer = GoldLight,
    onSecondaryContainer = NavyBlueDark,
    background = White,
    onBackground = DarkGray,
    surface = White,
    onSurface = DarkGray,
    surfaceVariant = OffWhite,
    onSurfaceVariant = DarkGray,
    outline = LightGray,
    error = StatusRed,
    onError = White,
)

@Composable
fun SwarajLibraryTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        content = content
    )
}
