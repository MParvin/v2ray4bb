package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = PassportPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = PassportSurfaceVariantDark,
    onPrimaryContainer = PassportTextPrimaryDark,
    secondary = PassportSecondaryDark,
    onSecondary = Color.White,
    secondaryContainer = PassportSurfaceVariantDark,
    onSecondaryContainer = PassportTextPrimaryDark,
    tertiary = PassportTertiaryDark,
    onTertiary = Color.Black,
    background = PassportBgDark,
    onBackground = PassportTextPrimaryDark,
    surface = PassportSurfaceDark,
    onSurface = PassportTextPrimaryDark,
    surfaceVariant = PassportSurfaceVariantDark,
    onSurfaceVariant = PassportTextSecondaryDark,
    outline = PassportBorderDark
)

private val LightColorScheme = lightColorScheme(
    primary = PassportPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = PassportSurfaceVariantLight,
    onPrimaryContainer = PassportTextPrimaryLight,
    secondary = PassportSecondaryLight,
    onSecondary = Color.White,
    tertiary = PassportTertiaryDark,
    background = PassportBgLight,
    onBackground = PassportTextPrimaryLight,
    surface = PassportSurfaceLight,
    onSurface = PassportTextPrimaryLight,
    surfaceVariant = PassportSurfaceVariantLight,
    onSurfaceVariant = PassportTextSecondaryLight,
    outline = PassportBorderLight
)

@Composable
fun V2RayPassportTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

