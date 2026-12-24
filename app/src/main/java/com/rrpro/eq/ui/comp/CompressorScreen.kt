package com.rrpro.eq.ui.comp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.components.LabeledSliderRow
import com.rrpro.eq.ui.components.ModuleRackCard
import com.rrpro.eq.ui.components.ReductionBar
import com.rrpro.eq.ui.theme.RackPalette

@Composable
fun CompressorScreen(state: RackUiState, vm: RackViewModel) {
    val c = state.current.compressor
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ModuleRackCard(
            title = "Compressor",
            subtitle = "RMS envelope · soft knee",
            bypassed = c.bypass,
            accent = RackPalette.Cyan,
            onToggleBypass = { vm.toggleModuleBypass(ModuleId.COMPRESSOR) },
            onMoveUp = { vm.moveModule(ModuleId.COMPRESSOR, true) },
            onMoveDown = { vm.moveModule(ModuleId.COMPRESSOR, false) }
        ) {
            ReductionBar(
                label = "GR meter",
                reductionDb = state.meters.compReductionDb,
                active = state.meters.compReductionDb > 0.1f
            )
            LabeledSliderRow(
                "Threshold", c.thresholdDb, -60f, 0f,
                "${"%+.1f".format(c.thresholdDb)} dBFS"
            ) { vm.updateCompressor { copy(thresholdDb = it) } }
            LabeledSliderRow(
                "Ratio", c.ratio, 1f, 20f,
                "%.1f : 1".format(c.ratio)
            ) { vm.updateCompressor { copy(ratio = it) } }
            LabeledSliderRow(
                "Attack", c.attackMs, 0.5f, 300f,
                "%.0f ms".format(c.attackMs)
            ) { vm.updateCompressor { copy(attackMs = it) } }
            LabeledSliderRow(
                "Release", c.releaseMs, 20f, 800f,
                "%.0f ms".format(c.releaseMs)
            ) { vm.updateCompressor { copy(releaseMs = it) } }
            LabeledSliderRow(
                "Makeup Gain", c.makeupGainDb, -12f, 12f,
                "${"%+.1f".format(c.makeupGainDb)} dB"
            ) { vm.updateCompressor { copy(makeupGainDb = it) } }
        }
    }
}
