package com.rrpro.eq.ui.virtualizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.components.LabeledSliderRow
import com.rrpro.eq.ui.components.ModuleRackCard
import com.rrpro.eq.ui.theme.RackPalette

/** Virtualizer: mid-side width + depth, dengan visualisasi bidang stereo. */
@Composable
fun VirtualizerScreen(state: RackUiState, vm: RackViewModel) {
    val v = state.current.virtualizer
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ModuleRackCard(
            title = "Virtualizer",
            subtitle = "Stereo width · depth",
            bypassed = v.bypass,
            accent = RackPalette.Cyan,
            onToggleBypass = { vm.toggleModuleBypass(ModuleId.VIRTUALIZER) },
            onMoveUp = { vm.moveModule(ModuleId.VIRTUALIZER, true) },
            onMoveDown = { vm.moveModule(ModuleId.VIRTUALIZER, false) }
        ) {
            StereoField(width = v.width, depth = v.depth)
            LabeledSliderRow(
                "Stereo Width", v.width, 0f, 1f,
                "%.0f%%".format(v.width * 100f)
            ) { vm.updateVirtualizer { copy(width = it) } }
            LabeledSliderRow(
                "Depth / Ambience", v.depth, 0f, 1f,
                "%.0f%%".format(v.depth * 100f)
            ) { vm.updateVirtualizer { copy(depth = it) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mode headphone (bypass speaker mono fold)", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = RackPalette.TextDim)
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Switch(checked = v.headphoneMode, onCheckedChange = { vm.updateVirtualizer { copy(headphoneMode = it) } })
            }
        }
    }
}

@Composable
private fun StereoField(width: Float, depth: Float) {
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        val cx = size.width / 2; val cy = size.height / 2
        drawLine(RackPalette.Line, Offset(0f, cy), Offset(size.width, cy), 1f)
        val spread = (size.width * 0.34f) * width
        val glow = 0.25f + depth * 0.5f
        drawCircle(RackPalette.Cyan.copy(alpha = glow * 0.25f), radius = 26f + depth * 22f, center = Offset(cx - spread, cy))
        drawCircle(RackPalette.Cyan.copy(alpha = glow * 0.25f), radius = 26f + depth * 22f, center = Offset(cx + spread, cy))
        drawCircle(RackPalette.Cyan, radius = 10f, center = Offset(cx - spread, cy))
        drawCircle(RackPalette.Cyan, radius = 10f, center = Offset(cx + spread, cy))
        drawCircle(RackPalette.TextDim, radius = 5f, center = Offset(cx, cy))
    }
}
