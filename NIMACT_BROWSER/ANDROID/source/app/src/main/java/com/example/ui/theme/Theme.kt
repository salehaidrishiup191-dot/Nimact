package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val NimactLightColorScheme = lightColorScheme(
    primary = NimactBluePrimary,
    onPrimary = NimactBlueOnPrimary,
    primaryContainer = NimactBluePrimaryContainer,
    onPrimaryContainer = NimactBlueOnPrimaryContainer,
    secondary = NimactVioletSecondary,
    onSecondary = NimactVioletOnSecondary,
    secondaryContainer = NimactVioletContainer,
    onSecondaryContainer = NimactVioletOnSecondaryContainer,
    tertiary = NimactCyanTertiary,
    onTertiary = NimactCyanOnTertiary,
    tertiaryContainer = NimactCyanContainer,
    onTertiaryContainer = NimactCyanOnTertiaryContainer,
    background = NimactLightBackground,
    onBackground = NimactLightOnSurface,
    surface = NimactLightSurface,
    onSurface = NimactLightOnSurface,
    surfaceVariant = NimactLightSurfaceVariant,
    onSurfaceVariant = NimactLightOnSurfaceVariant,
    outline = NimactLightOutline
)

private val NimactDarkColorScheme = darkColorScheme(
    primary = NimactDarkPrimary,
    onPrimary = NimactDarkOnPrimary,
    primaryContainer = NimactDarkPrimaryContainer,
    onPrimaryContainer = NimactDarkOnPrimaryContainer,
    secondary = NimactDarkSecondary,
    onSecondary = NimactDarkOnSecondary,
    secondaryContainer = NimactDarkSecondaryContainer,
    onSecondaryContainer = NimactDarkOnSecondaryContainer,
    tertiary = NimactDarkTertiary,
    onTertiary = NimactDarkOnTertiary,
    tertiaryContainer = NimactDarkTertiaryContainer,
    onTertiaryContainer = NimactDarkOnTertiaryContainer,
    background = NimactDarkBackground,
    onBackground = NimactDarkOnSurface,
    surface = NimactDarkSurface,
    onSurface = NimactDarkOnSurface,
    surfaceVariant = NimactDarkSurfaceVariant,
    onSurfaceVariant = NimactDarkOnSurfaceVariant,
    outline = NimactDarkOutline
)

private val NimactPrivateColorScheme = darkColorScheme(
    primary = NimactPrivateAccent,
    onPrimary = NimactDarkOnSecondary,
    primaryContainer = NimactPrivateChip,
    onPrimaryContainer = NimactDarkOnSecondaryContainer,
    secondary = NimactDarkPrimary,
    onSecondary = NimactDarkOnPrimary,
    secondaryContainer = NimactPrivateSurface,
    onSecondaryContainer = NimactDarkOnSurface,
    background = NimactPrivateBg,
    onBackground = NimactDarkOnSurface,
    surface = NimactPrivateSurface,
    onSurface = NimactDarkOnSurface,
    surfaceVariant = NimactPrivateChip,
    onSurfaceVariant = NimactDarkOnSurfaceVariant,
    outline = NimactDarkOutline
)

val NimactShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NimactBrowserTheme(
    themeMode: String = "system", // "light", "dark", "system"
    isPrivateMode: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    val colorScheme = when {
        isPrivateMode -> NimactPrivateColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> NimactDarkColorScheme
        else -> NimactLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NimactTypography,
        shapes = NimactShapes,
        content = content
    )
}
