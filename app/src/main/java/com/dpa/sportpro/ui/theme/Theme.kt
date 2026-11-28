package com.dpa.sportpro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
    darkColorScheme(
        primary = NeonGreen,
        onPrimary = DarkBackground,
        primaryContainer = CardBackground,
        onPrimaryContainer = TextWhite,
        secondary = NeonGreen,
        onSecondary = DarkBackground,
        secondaryContainer = Color(0xFF11352F),
        onSecondaryContainer = NeonGreenLight,
        outline = InputBorder,
        background = DarkBackground,
        onBackground = TextWhite,
        surface = DarkBackground,
        onSurface = TextWhite,
        surfaceVariant = CardBackground,
        onSurfaceVariant = TextMuted,
        error = ErrorRed,
    )

@Composable
fun SportProAppTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColorScheme, typography = Typography, content = content)
}
