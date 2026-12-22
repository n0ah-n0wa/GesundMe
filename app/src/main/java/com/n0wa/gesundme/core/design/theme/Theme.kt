package com.n0wa.gesundme.core.design.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = GesundMeColors.PrimaryRose,
    onPrimary = GesundMeColors.OnPrimary,
    primaryContainer = GesundMeColors.PrimaryRoseMuted,
    onPrimaryContainer = GesundMeColors.TextPrimary,
    secondary = GesundMeColors.PrimaryRoseMuted,
    onSecondary = GesundMeColors.TextPrimary,
    tertiary = GesundMeColors.Warning,
    background = GesundMeColors.Background,
    onBackground = GesundMeColors.TextPrimary,
    surface = GesundMeColors.Surface,
    onSurface = GesundMeColors.TextPrimary,
    surfaceVariant = GesundMeColors.SurfaceVariant,
    onSurfaceVariant = GesundMeColors.TextSecondary,
    outline = GesundMeColors.Outline,
    outlineVariant = GesundMeColors.Divider,
    error = GesundMeColors.Error,
    onError = GesundMeColors.OnError,
)

private val LightColorScheme = lightColorScheme(
    primary = GesundMeColors.PrimaryRoseMuted,
    onPrimary = GesundMeColors.LightSurface,
    secondary = GesundMeColors.PrimaryRose,
    background = GesundMeColors.LightBackground,
    onBackground = GesundMeColors.LightTextPrimary,
    surface = GesundMeColors.LightSurface,
    onSurface = GesundMeColors.LightTextPrimary,
    surfaceVariant = GesundMeColors.LightSurfaceVariant,
    onSurfaceVariant = GesundMeColors.LightTextSecondary,
    outline = GesundMeColors.LightOutline,
    error = GesundMeColors.Error,
    onError = GesundMeColors.OnError,
)

@Composable
fun GesundMeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = GesundMeThemeDefaults.DYNAMIC_COLOR,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = GesundMeShapes.Material,
        content = content,
    )
}
