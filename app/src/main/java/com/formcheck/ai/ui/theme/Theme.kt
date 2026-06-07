package com.formcheck.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = CoralPrimary,
    onPrimary = CreamCanvas,
    background = SurfaceDark,
    onBackground = CreamCanvas,
    surface = SurfaceDarkElevated,
    onSurface = CreamCanvas,
    outline = Hairline
)

private val LightColorScheme = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = CreamCanvas,
    background = CreamCanvas,
    onBackground = InkText,
    surface = SurfaceCard,
    onSurface = InkText,
    outline = Hairline
)

@Composable
fun FormCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
