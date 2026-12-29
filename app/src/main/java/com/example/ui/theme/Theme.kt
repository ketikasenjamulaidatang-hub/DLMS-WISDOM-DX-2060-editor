package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val WisdomColorScheme = lightColorScheme(
    primary = TabBarMid,
    onPrimary = Color.White,
    secondary = ActiveTabGreen,
    onSecondary = TextDark,
    background = DeckBackground,
    onBackground = TextDark,
    surface = DeckPanelLight,
    onSurface = TextDark,
    surfaceVariant = DeckPanelMid,
    onSurfaceVariant = TextMuted,
    outline = DeckBorder
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WisdomColorScheme,
        typography = Typography,
        content = content
    )
}
