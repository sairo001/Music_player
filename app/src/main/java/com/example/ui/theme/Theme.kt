package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = Color.White,
    primaryContainer = DeepVioletGlow,
    onPrimaryContainer = IceWhite,
    secondary = NeonCyan,
    onSecondary = ObsidianDark,
    tertiary = CrimsonFavorite,
    background = ObsidianDark,
    onBackground = IceWhite,
    surface = LayerSurface,
    onSurface = IceWhite,
    surfaceVariant = CardSlate,
    onSurfaceVariant = IceWhite,
    outline = MutedSlate
)

private val LightColorScheme = lightColorScheme(
    primary = NeonPurpleGlow,
    onPrimary = Color.White,
    primaryContainer = DeepVioletGlow,
    onPrimaryContainer = IceWhite,
    secondary = NeonCyan,
    onSecondary = ObsidianDark,
    tertiary = CrimsonFavorite,
    background = ObsidianDark, // We default light theme of this music app to premium dark as well for high-end audio console feel!
    onBackground = IceWhite,
    surface = LayerSurface,
    onSurface = IceWhite,
    surfaceVariant = CardSlate,
    onSurfaceVariant = IceWhite,
    outline = MutedSlate
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Force dark theme by default for elite dark music player aesthetic
    dynamicColor: Boolean = false, // Disable dynamic colors to ensure our carefully crafted neon purple & teal palette is always displayed
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
