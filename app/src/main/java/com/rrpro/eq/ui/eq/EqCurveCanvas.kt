package com.rrpro.eq.ui.eq

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.EqBand
import com.rrpro.eq.ui.theme.RackPalette
import kotlin.math.log10
import kotlin.math.pow

/**
 * Kurva respons EQ interaktif: sumbu-X logaritmik 20 Hz – 20 kHz,
 * sumbu-Y -12 dB .. +12 dB. Node band ditarik vertikal untuk mengubah gain;
 * ketuk node untuk memilih band (Q diatur lewat slider di bawahnya).
 */
@Composable
fun EqCurveCanvas(
    bands: List<EqBand>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onGainChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val minDb = -12f; val maxDb = 12f
    val minHz = 20f; val maxHz = 20000f
    val majorFreqs = remember { listOf(31f, 63f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f) }

    Canvas(
        modifier = modifier
            .height(230.dp)
            .pointerInput(bands.size, selectedIndex) {
                val hitRadius = 30.dp.toPx()
                detectDragGestures(
                    onDragStart = { pos ->
                        val idx = bands.indices.minByOrNull { i ->
                            nodePos(bands[i].frequencyHz, bands[i].gainDb, size.width.toFloat(), size.height.toFloat(), minHz, maxHz, minDb, maxDb, log10(maxHz / minHz)).let {
                                kotlin.math.abs(it.x - pos.x) + kotlin.math.abs(it.y - pos.y)
                            }
                        } ?: return@detectDragGestures
                        if (idx >= 0) onSelect(idx)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        if (selectedIndex in bands.indices) {
                            val y = change.position.y
                            val h = size.height.toFloat()
                            val db = minDb + (1f - y / h) * (maxDb - minDb)
                            onGainChange(selectedIndex, db.coerceIn(minDb, maxDb))
                        }
                    }
                )
            }
    ) {
        val w = size.width; val h = size.height
        val xLogRange = log10(maxHz / minHz)
        fun x(freq: Float) = (log10(freq / minHz) / xLogRange) * w
        fun y(db: Float) = h - ((db - minDb) / (maxDb - minDb)) * h

        // Grid horizontal dB
        listOf(-12f, -6f, 0f, 6f, 12f).forEach { db ->
            drawLine(
                color = if (db == 0f) RackPalette.Line.copy(alpha = 0.9f) else RackPalette.Line.copy(alpha = 0.4f),
                start = Offset(0f, y(db)), end = Offset(w, y(db)),
                strokeWidth = 1f
            )
        }
        // Grid vertikal frekuensi utama
        majorFreqs.forEach { f ->
            drawLine(
                color = RackPalette.Line.copy(alpha = 0.25f),
                start = Offset(x(f), 0f), end = Offset(x(f), h), strokeWidth = 1f
            )
        }

        // Kurva halus (Catmull-Rom)
        val points = bands.map { Offset(x(it.frequencyHz), y(it.gainDb)) }
        val path = Path()
        if (points.size == 1) {
            path.moveTo(points[0].x, points[0].y)
        } else if (points.size > 1) {
            path.moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[(i - 1).coerceAtLeast(0)]
                val p1 = points[i]; val p2 = points[i + 1]
                val p3 = points[(i + 2).coerceAtMost(points.size - 1)]
                path.cubicTo(
                    p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
                    p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
                    p2.x, p2.y
                )
            }
        }
        drawPath(path, color = RackPalette.Accent, style = Stroke(width = 3f))

        // Node band
        bands.forEachIndexed { i, band ->
            val c = Offset(x(band.frequencyHz), y(band.gainDb))
            val selected = i == selectedIndex
            drawCircle(
                color = if (selected) RackPalette.Accent else RackPalette.PanelAlt,
                radius = if (selected) 9f else 6f, center = c
            )
            drawCircle(color = RackPalette.TextPrimary, radius = 2.5f, center = c)
        }
    }
}

private fun nodePos(
    freq: Float, gainDb: Float, w: Float, h: Float,
    minHz: Float, maxHz: Float, minDb: Float, maxDb: Float, xLogRange: Double
): Offset {
    val x = (log10(freq / minHz) / xLogRange).toFloat() * w
    val y = h - ((gainDb - minDb) / (maxDb - minDb)) * h
    return Offset(x, y)
}
