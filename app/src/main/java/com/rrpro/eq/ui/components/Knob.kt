package com.rrpro.eq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.rrpro.eq.ui.theme.RackPalette
import com.rrpro.eq.ui.theme.MonoDb

/**
 * Knop presisi ala hardware: drag vertikal = putar, arc 270°, indikator amber.
 * value01 dalam 0..1; valueText sudah diformat (dB/%).
 */
@Composable
fun StudioKnob(
    label: String,
    value01: Float,
    valueText: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = RackPalette.Accent,
    enabled: Boolean = true
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            modifier = Modifier
                .size(76.dp)
                .pointerInput(enabled) {
                    if (enabled) detectVerticalDragGestures { _, dragAmount ->
                        onValueChange((value01 - dragAmount / 280f).coerceIn(0f, 1f))
                    }
                }
        ) {
            val stroke = 5.dp.toPx()
            val startAngle = 225f
            val sweep = 270f
            val r = size.minDimension / 2 - stroke
            val center = Offset(size.width / 2, size.height / 2)

            drawArc(
                color = RackPalette.Aluminum,
                startAngle = startAngle, sweepAngle = sweep,
                useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round)
            )
            val valueSweep = sweep * value01
            drawArc(
                color = if (enabled) accent else RackPalette.OffLed,
                startAngle = startAngle, sweepAngle = valueSweep,
                useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawCircle(color = RackPalette.PanelAlt, radius = r * 0.72f, center = center)
            drawCircle(color = RackPalette.Aluminum, radius = r * 0.72f, center = center,
                style = Stroke(1.dp.toPx()))

            val deg = Math.toRadians((startAngle + valueSweep - 90).toDouble())
            val inner = r * 0.30
            val outer = r * 0.66
            val p1 = Offset(center.x + (inner * Math.cos(deg)).toFloat(), center.y + (inner * Math.sin(deg)).toFloat())
            val p2 = Offset(center.x + (outer * Math.cos(deg)).toFloat(), center.y + (outer * Math.sin(deg)).toFloat())
            drawLine(color = RackPalette.TextPrimary, start = p1, end = p2,
                strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        }
        Spacer(Modifier.height(4.dp))
        androidx.compose.material3.Text(valueText, style = MonoDb)
        androidx.compose.material3.Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = RackPalette.TextDim)
    }
}
