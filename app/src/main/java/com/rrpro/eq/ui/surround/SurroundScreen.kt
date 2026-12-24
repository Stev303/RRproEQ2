package com.rrpro.eq.ui.surround

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.domain.model.SurroundMode
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.components.ChipRow
import com.rrpro.eq.ui.components.LabeledSliderRow
import com.rrpro.eq.ui.components.ModuleRackCard
import com.rrpro.eq.ui.theme.RackPalette

/** Surround/spatial: Room / Stage / Hall / Plate dengan visualisasi arah sumber. */
@Composable
fun SurroundScreen(state: RackUiState, vm: RackViewModel) {
    val s = state.current.spatial
    val modes = SurroundMode.entries.toList()
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ModuleRackCard(
            title = "Surround",
            subtitle = "Spatial · ambience",
            bypassed = s.bypass,
            accent = RackPalette.MeterGreen,
            onToggleBypass = { vm.toggleModuleBypass(ModuleId.SURROUND) },
            onMoveUp = { vm.moveModule(ModuleId.SURROUND, true) },
            onMoveDown = { vm.moveModule(ModuleId.SURROUND, false) }
        ) {
            ChipRow(
                options = modes.map { it.name.lowercase().replaceFirstChar { ch -> ch.uppercase() } },
                selectedIndex = modes.indexOf(s.mode),
                onSelect = { vm.updateSpatial { copy(mode = modes[it]) } }
            )
            SpatialImage(mode = s.mode, blend = s.blend)
            LabeledSliderRow(
                "Blend Dry/Wet", s.blend, 0f, 1f,
                "%.0f%%".format(s.blend * 100f)
            ) { vm.updateSpatial { copy(blend = it) } }
            LabeledSliderRow(
                "Early Reflections", s.earlyLevel, 0f, 1f,
                "%.0f%%".format(s.earlyLevel * 100f)
            ) { vm.updateSpatial { copy(earlyLevel = it) } }
            LabeledSliderRow(
                "Decay", s.decaySec, 0.3f, 4.0f,
                "%.1f s".format(s.decaySec)
            ) { vm.updateSpatial { copy(decaySec = it) } }
        }
    }
}

@Composable
private fun SpatialImage(mode: SurroundMode, blend: Float) {
    val roomScale = when (mode) {
        SurroundMode.OFF -> 0.15f
        SurroundMode.ROOM -> 0.45f
        SurroundMode.STAGE -> 0.7f
        SurroundMode.HALL -> 1.0f
        SurroundMode.PLATE -> 0.55f
    }
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val cx = size.width / 2; val cy = size.height / 2
        val baseR = size.minDimension * 0.32f
        drawCircle(
            color = RackPalette.MeterGreen.copy(alpha = 0.08f + blend * 0.18f),
            radius = baseR * roomScale, center = Offset(cx, cy)
        )
        drawCircle(
            color = RackPalette.MeterGreen.copy(alpha = 0.35f),
            radius = baseR * roomScale, center = Offset(cx, cy), style = Stroke(1.5f)
        )
        // Speaker dots: L, C, R di depan (bawah), surround di belakang (atas)
        val frontY = cy + baseR * 0.55f
        val backY = cy - baseR * 0.55f
        listOf(
            Offset(cx - baseR * 0.5f, frontY),
            Offset(cx, frontY + baseR * 0.12f),
            Offset(cx + baseR * 0.5f, frontY),
            Offset(cx - baseR * 0.55f, backY),
            Offset(cx + baseR * 0.55f, backY)
        ).forEach { drawCircle(Color(0xFFBFE9C8), radius = 5f, center = it) }
        drawCircle(RackPalette.TextPrimary, radius = 7f, center = Offset(cx, cy))
    }
}
