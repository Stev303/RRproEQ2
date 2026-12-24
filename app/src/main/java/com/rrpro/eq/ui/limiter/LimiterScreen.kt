package com.rrpro.eq.ui.limiter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.components.LabeledSliderRow
import com.rrpro.eq.ui.components.ModuleRackCard
import com.rrpro.eq.ui.components.ReductionBar
import com.rrpro.eq.ui.components.StatusLed
import com.rrpro.eq.ui.theme.RackPalette

@Composable
fun LimiterScreen(state: RackUiState, vm: RackViewModel) {
    val l = state.current.limiter
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ModuleRackCard(
            title = "Limiter",
            subtitle = "Brickwall · lookahead",
            bypassed = l.bypass,
            accent = RackPalette.MeterRed,
            onToggleBypass = { vm.toggleModuleBypass(ModuleId.LIMITER) },
            onMoveUp = { vm.moveModule(ModuleId.LIMITER, true) },
            onMoveDown = { vm.moveModule(ModuleId.LIMITER, false) }
        ) {
            ReductionBar(
                label = "Attenuation",
                reductionDb = state.meters.limiterReductionDb,
                active = state.meters.limiterActive
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusLed(on = state.meters.limiterClipping, colorOn = RackPalette.MeterRed, label = "Clip / oversample")
                StatusLed(on = state.meters.limiterActive, colorOn = RackPalette.Accent, label = "Limiting", modifier = Modifier.padding(start = 16.dp))
            }
            LabeledSliderRow(
                "Ceiling", l.ceilingDb, -12f, 0f,
                "${"%+.1f".format(l.ceilingDb)} dBFS"
            ) { vm.updateLimiter { copy(ceilingDb = it) } }
            LabeledSliderRow(
                "Release", l.releaseMs, 10f, 300f,
                "%.0f ms".format(l.releaseMs)
            ) { vm.updateLimiter { copy(releaseMs = it) } }
            LabeledSliderRow(
                "Lookahead", l.lookaheadMs, 0.5f, 10f,
                "%.1f ms".format(l.lookaheadMs)
            ) { vm.updateLimiter { copy(lookaheadMs = it) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("True Peak detection", color = RackPalette.TextDim, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Switch(checked = l.truePeak, onCheckedChange = { vm.updateLimiter { copy(truePeak = it) } })
            }
        }
    }
}
