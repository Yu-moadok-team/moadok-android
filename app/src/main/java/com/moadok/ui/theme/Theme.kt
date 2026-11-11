package com.moadok.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = MoadokPrimary,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    secondary = MoadokPrimaryDark,
    background = MoadokSurface,
    error = MoadokError
)

private val DarkColors = darkColorScheme(
    primary = MoadokPrimary,
    secondary = MoadokPrimaryDark,
    error = MoadokError
)

@Composable
fun MoadokTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = MoadokTypography,
        content = content
    )
}
