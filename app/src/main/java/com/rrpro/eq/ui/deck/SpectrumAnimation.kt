package com.rrpro.eq.ui.deck

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.rrpro.eq.ui.theme.RackPalette

/** Animasi spektrum 24 bin saat rekam Listen AI; nilai dari Analyzer (dB relatif). */
@Composable
fun SpectrumBars(values: List<Float>, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(96.dp).padding(vertical = 4.dp)) {
        val n = values.size.coerceAtLeast(1)
        val barW = size.width / n
        values.forEachIndexed { i, v ->
            val norm = ((v + 55f) / 55f).coerceIn(0.05f, 1f)
            val h = norm * size.height
            val color = when {
                !active -> RackPalette.OffLed
                norm > 0.75f -> RackPalette.MeterRed
                norm > 0.55f -> RackPalette.MeterYellow
                else -> RackPalette.Accent
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * barW + 2f, size.height - h),
                size = Size(barW - 4f, h),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}
