package com.rrpro.eq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.rrpro.eq.ui.theme.MonoDbSmall
import com.rrpro.eq.ui.theme.RackPalette

/** Meter level vertikal bersegmen; dbfs dalam rentang kira-kira -60..0. */
@Composable
fun VerticalLevelMeter(
    dbfs: Float,
    modifier: Modifier = Modifier,
    clip: Boolean = false,
    height: androidx.compose.ui.unit.Dp = 72.dp,
    label: String? = null
) {
    val level = ((dbfs + 60f) / 60f).coerceIn(0f, 1f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (clip) {
            Text("CLIP", style = MonoDbSmall, color = RackPalette.MeterRed)
            Spacer(Modifier.height(2.dp))
        }
        Canvas(Modifier.height(height).width(12.dp).clip(RoundedCornerShape(4.dp))) {
            val segments = 14
            val segH = size.height / segments
            val segW = size.width
            val active = (level * segments).toInt()
            for (i in 0 until segments) {
                val top = size.height - (i + 1) * segH
                val on = i < active
                val color = when {
                    i >= segments - 3 -> RackPalette.MeterRed
                    i >= segments - 6 -> RackPalette.MeterYellow
                    else -> RackPalette.MeterGreen
                }
                drawRect(
                    color = if (on) color else RackPalette.OffLed,
                    topLeft = Offset(0f, top + 1.5f),
                    size = Size(segW, segH - 3f)
                )
            }
        }
        if (label != null) {
            Spacer(Modifier.height(3.dp))
            Text(label, style = MonoDbSmall, color = RackPalette.TextDim)
        }
    }
}

/** Strip pengurangan gain horizontal (Compressor / Limiter). */
@Composable
fun ReductionBar(
    label: String,
    reductionDb: Float,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MonoDbSmall, color = RackPalette.TextDim, modifier = Modifier.width(72.dp))
        Box(
            Modifier
                .height(10.dp)
                .weight(1f)
                .clip(RoundedCornerShape(5.dp))
                .background(RackPalette.OffLed)
        ) {
            val frac = (reductionDb / 24f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .height(10.dp)
                    .fillFractionWidth(frac)
                    .background(if (active) RackPalette.Accent else RackPalette.Aluminum)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text("${"%.1f".format(reductionDb)} dB", style = MonoDbSmall, color = RackPalette.TextPrimary)
    }
}

private fun Modifier.fillFractionWidth(frac: Float): Modifier = this.then(
    androidx.compose.foundation.layout.fillMaxWidth(frac.coerceIn(0f, 1f))
)

/** LED indikator kecil (aktif/bypass/clip). */
@Composable
fun StatusLed(on: Boolean, colorOn: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier, label: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier) {
        Box(
            Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(if (on) colorOn else RackPalette.OffLed)
        )
        if (label != null) Text(label, style = MonoDbSmall, color = if (on) RackPalette.TextPrimary else RackPalette.TextFaint)
    }
}
