package com.rrpro.eq.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

@Composable
fun RackTheme(content: @Composable () -> Unit) {
    val materialScheme = darkColorScheme(
        background = RackPalette.Background,
        surface = RackPalette.Surface,
        surfaceVariant = RackPalette.Panel,
        primary = RackPalette.Accent,
        onPrimary = Color(0xFF1A1208),
        onBackground = RackPalette.TextPrimary,
        onSurface = RackPalette.TextPrimary,
        onSurfaceVariant = RackPalette.TextDim,
        outline = RackPalette.Line
    )
    CompositionLocalProvider(LocalRackColors provides LocalRackColors.current) {
        MaterialTheme(colorScheme = materialScheme, typography = RackTypography, content = content)
    }
}
