package com.example.linkpad.ui.theme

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
    primary = LinkPadPrimaryDark,
    onPrimary = LinkPadOnPrimaryDark,
    primaryContainer = LinkPadPrimaryContainerDark,
    onPrimaryContainer = LinkPadOnPrimaryContainerDark,
    secondary = LinkPadSecondaryDark,
    onSecondary = LinkPadOnSecondaryDark,
    secondaryContainer = LinkPadSecondaryContainerDark,
    onSecondaryContainer = LinkPadOnSecondaryContainerDark,
    background = LinkPadBackgroundDark,
    onBackground = LinkPadOnBackgroundDark,
    surface = LinkPadSurfaceDark,
    onSurface = LinkPadOnSurfaceDark,
    surfaceVariant = LinkPadSurfaceVariantDark,
    onSurfaceVariant = LinkPadOnSurfaceVariantDark,
    outline = LinkPadOutlineDark,
    outlineVariant = LinkPadOutlineVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = LinkPadPrimaryLight,
    onPrimary = LinkPadOnPrimaryLight,
    primaryContainer = LinkPadPrimaryContainerLight,
    onPrimaryContainer = LinkPadOnPrimaryContainerLight,
    secondary = LinkPadSecondaryLight,
    onSecondary = LinkPadOnSecondaryLight,
    secondaryContainer = LinkPadSecondaryContainerLight,
    onSecondaryContainer = LinkPadOnSecondaryContainerLight,
    background = LinkPadBackgroundLight,
    onBackground = LinkPadOnBackgroundLight,
    surface = LinkPadSurfaceLight,
    onSurface = LinkPadOnSurfaceLight,
    surfaceVariant = LinkPadSurfaceVariantLight,
    onSurfaceVariant = LinkPadOnSurfaceVariantLight,
    outline = LinkPadOutlineLight,
    outlineVariant = LinkPadOutlineVariantLight
)

@Composable
fun LinkPadTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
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
        content = content
    )
}
