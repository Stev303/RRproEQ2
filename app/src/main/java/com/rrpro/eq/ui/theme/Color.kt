package com.rrpro.eq.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Palet estetika studio hardware: matte charcoal / dark aluminum,
 * meteran hijau-amber-merah, aksen amber console, aksen cyan untuk visual spatial.
 */
object RackPalette {
    val Background = Color(0xFF111316)
    val Surface = Color(0xFF1A1C21)
    val Panel = Color(0xFF22252C)
    val PanelAlt = Color(0xFF2B2F37)
    val Aluminum = Color(0xFF383D46)
    val Line = Color(0xFF333740)
    val TextPrimary = Color(0xFFE9ECF1)
    val TextDim = Color(0xFF9AA2AD)
    val TextFaint = Color(0xFF666E79)
    val Accent = Color(0xFFF2A33C)
    val AccentSoft = Color(0xFFB9741F)
    val Cyan = Color(0xFF57C7E8)
    val MeterGreen = Color(0xFF4CD97A)
    val MeterYellow = Color(0xFFF2C14E)
    val MeterRed = Color(0xFFE4574F)
    val OffLed = Color(0xFF2E323A)
}

data class RackColors(
    val background: Color,
    val surface: Color,
    val panel: Color,
    val panelAlt: Color,
    val aluminum: Color,
    val line: Color,
    val textPrimary: Color,
    val textDim: Color,
    val textFaint: Color,
    val accent: Color,
    val accentSoft: Color,
    val cyan: Color,
    val meterGreen: Color,
    val meterYellow: Color,
    val meterRed: Color
)

val LocalRackColors = compositionLocalOf {
    RackColors(
        background = RackPalette.Background,
        surface = RackPalette.Surface,
        panel = RackPalette.Panel,
        panelAlt = RackPalette.PanelAlt,
        aluminum = RackPalette.Aluminum,
        line = RackPalette.Line,
        textPrimary = RackPalette.TextPrimary,
        textDim = RackPalette.TextDim,
        textFaint = RackPalette.TextFaint,
        accent = RackPalette.Accent,
        accentSoft = RackPalette.AccentSoft,
        cyan = RackPalette.Cyan,
        meterGreen = RackPalette.MeterGreen,
        meterYellow = RackPalette.MeterYellow,
        meterRed = RackPalette.MeterRed
    )
}

/** Akses warna rack dari composable: `val colors = rackColors`. */
val rackColors: RackColors
    @Composable @ReadOnlyComposable get() = LocalRackColors.current
