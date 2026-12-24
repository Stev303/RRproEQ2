package com.rrpro.eq.ui.eq

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.EqBandCount
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.components.ChipRow
import com.rrpro.eq.ui.components.LabeledSliderRow
import com.rrpro.eq.ui.components.ModuleRackCard
import com.rrpro.eq.ui.theme.RackPalette

@Composable
fun EqScreen(state: RackUiState, vm: RackViewModel) {
    val eq = state.current.eq
    var selected by remember { mutableIntStateOf(5.coerceAtMost(eq.bands.size - 1).coerceAtLeast(0)) }
    val selectedBand = eq.bands.getOrNull(selected)

    Column(
        Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ModuleRackCard(
            title = "Equalizer",
            subtitle = eq.bandCount.label,
            bypassed = eq.bypass,
            accent = RackPalette.Accent,
            onToggleBypass = { vm.toggleModuleBypass(ModuleId.EQ) },
            onMoveUp = { vm.moveModule(ModuleId.EQ, up = true) },
            onMoveDown = { vm.moveModule(ModuleId.EQ, up = false) }
        ) {
            val counts = EqBandCount.entries.toList()
            ChipRow(
                options = counts.map { it.label },
                selectedIndex = counts.indexOf(eq.bandCount),
                onSelect = { vm.setEqBandCount(counts[it]) }
            )
            EqCurveCanvas(
                bands = eq.bands,
                selectedIndex = selected,
                onSelect = { selected = it },
                onGainChange = { i, gain -> vm.setBandGain(i, gain) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
            )
            selectedBand?.let { band ->
                LabeledSliderRow(
                    label = "Gain · ${formatHz(band.frequencyHz)}",
                    value = band.gainDb, min = -12f, max = 12f,
                    valueText = "${"%+.1f".format(band.gainDb)} dB",
                    onValueChange = { vm.setBandGain(selected, it) }
                )
                LabeledSliderRow(
                    label = "Q / Bandwidth",
                    value = band.q, min = 0.4f, max = 4.0f,
                    valueText = "Q ${"%.2f".format(band.q)}",
                    onValueChange = { vm.setBandQ(selected, it) }
                )
            }
            OutlinedButton(onClick = { vm.resetEqFlat() }, modifier = Modifier.fillMaxWidth()) {
                Text("Reset / Flat (0 dB semua band)")
            }
        }
    }
}

private fun formatHz(hz: Float): String =
    if (hz >= 1000f) "${hz / 1000f} kHz" else "${hz.toInt()} Hz"
