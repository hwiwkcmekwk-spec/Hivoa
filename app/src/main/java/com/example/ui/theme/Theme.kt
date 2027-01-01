package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    palette: HivaPalette = HivaPalette.SAPPHIRE,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val paletteColors = remember(palette) { palette.toColors() }
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        remember(paletteColors) {
            darkColorScheme(
                primary = paletteColors.accent,
                onPrimary = paletteColors.onAccent,
                primaryContainer = paletteColors.surfaceElevated,
                onPrimaryContainer = paletteColors.accent,
                secondary = AppleGreen,
                onSecondary = Color.White,
                secondaryContainer = paletteColors.surfaceElevated,
                onSecondaryContainer = AppleGreen,
                tertiary = ApplePurple,
                onTertiary = Color.White,
                background = paletteColors.background,
                onBackground = AppleTextPrimary,
                surface = paletteColors.surface,
                onSurface = AppleTextPrimary,
                surfaceVariant = paletteColors.surfaceElevated,
                onSurfaceVariant = AppleTextSecondary,
                outline = paletteColors.separator,
                error = AppleRed,
                onError = Color.White
            )
        }
    }

    CompositionLocalProvider(LocalHivaPalette provides paletteColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
