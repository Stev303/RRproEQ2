package com.rrpro.eq.ui.clarity

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.components.LabeledSliderRow
import com.rrpro.eq.ui.components.ModuleRackCard
import com.rrpro.eq.ui.theme.RackPalette

/**
 * Clarity = exciter presence enhancer. Panel menampilkan preview pita
 * presence (1.5 kHz – 8 kHz) yang didorong harmonik, bukan boost treble mentah.
 */
@Composable
fun ClarityScreen(state: RackUiState, vm: RackViewModel) {
    val c = state.current.clarity
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ModuleRackCard(
            title = "Clarity",
            subtitle = "Harmonic exciter · presence",
            bypassed = c.bypass,
            accent = RackPalette.MeterYellow,
            onToggleBypass = { vm.toggleModuleBypass(ModuleId.CLARITY) },
            onMoveUp = { vm.moveModule(ModuleId.CLARITY, true) },
            onMoveDown = { vm.moveModule(ModuleId.CLARITY, false) }
        ) {
            PresencePreview(presenceDb = c.presenceDb, harmonic = c.harmonicAmount)
            LabeledSliderRow(
                "Presence", c.presenceDb, 0f, 6f,
                "${"%+.1f".format(c.presenceDb)} dB @ ${c.targetKhz.toInt()} kHz"
            ) { vm.updateClarity { copy(presenceDb = it) } }
            LabeledSliderRow(
                "Harmonic Amount", c.harmonicAmount, 0f, 1f,
                "%.0f%%".format(c.harmonicAmount * 100f)
            ) { vm.updateClarity { copy(harmonicAmount = it) } }
            LabeledSliderRow(
                "Tilt", c.tiltDb, -6f, 6f,
                "${"%+.1f".format(c.tiltDb)} dB"
            ) { vm.updateClarity { copy(tiltDb = it) } }
        }
    }
}

@Composable
private fun PresencePreview(presenceDb: Float, harmonic: Float) {
    Canvas(Modifier.fillMaxWidth().height(80.dp)) {
        val w = size.width; val h = size.height
        drawLine(RackPalette.Line, Offset(0f, h * 0.7f), Offset(w, h * 0.7f), 1f)
        // Lengkungan lembut di pita presence (kanan-tengah)
        val startX = w * 0.35f
        val peakX = w * 0.62f
        val peakY = h * (0.7f - (presenceDb / 6f) * 0.45f - harmonic * 0.12f)
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(startX, h * 0.7f)
            cubicTo(w * 0.5f, h * 0.7f, peakX - w * 0.05f, peakY, peakX, peakY)
            cubicTo(peakX + w * 0.05f, peakY, w * 0.8f, h * 0.7f, w * 0.9f, h * 0.7f)
        }
        drawPath(path, color = RackPalette.MeterYellow, style = Stroke(2.5f))
    }
}
