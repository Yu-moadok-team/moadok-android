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
    // 지정하지 않으면 Material 기본(보라 계열) 톤이 남으므로 함께 지정
    primaryContainer = MoadokColors.BrandSoft,
    onPrimaryContainer = MoadokPrimaryDark,
    secondaryContainer = MoadokColors.BrandSoft,
    onSecondaryContainer = MoadokPrimaryDark,
    tertiary = MoadokColors.BrandLogo,
    background = MoadokSurface,
    surface = androidx.compose.ui.graphics.Color.White,
    surfaceVariant = MoadokSurface,
    surfaceContainerLowest = androidx.compose.ui.graphics.Color.White,
    surfaceContainerLow = MoadokSurface,
    surfaceContainer = MoadokSurface,
    surfaceContainerHigh = MoadokSurface,
    surfaceContainerHighest = MoadokSurface,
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
