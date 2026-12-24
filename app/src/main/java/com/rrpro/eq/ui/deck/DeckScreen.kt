package com.rrpro.eq.ui.deck

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rrpro.eq.domain.model.EffectSupport
import com.rrpro.eq.domain.model.ListenAiPhase
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.components.ReductionBar
import com.rrpro.eq.ui.components.StatusLed
import com.rrpro.eq.ui.components.VerticalLevelMeter
import com.rrpro.eq.ui.theme.RackPalette

@Composable
fun DeckScreen(
    state: RackUiState,
    vm: RackViewModel,
    hasRecordPermission: Boolean,
    onRequestRecordPermission: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatusCard(state, vm)
        MetersRow(state)
        ListenAiCard(state, vm, hasRecordPermission, onRequestRecordPermission)
        AbCard(state, vm)
    }
}

@Composable
private fun StatusCard(state: RackUiState, vm: RackViewModel) {
    val info = state.sessionInfo
    Card(colors = CardDefaults.cardColors(containerColor = RackPalette.Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Audio Session", style = MaterialTheme.typography.titleMedium, color = RackPalette.TextPrimary)
                Spacer(Modifier.weight(1f))
                StatusLed(on = info?.internalDspActive == true, colorOn = RackPalette.MeterGreen, label = "DSP")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatItem("Sample Rate", "${info?.sampleRateHz ?: "—"} Hz")
                StatItem("Buffer", "${info?.framesPerBuffer ?: "—"} frames")
                StatItem("Latency", "${info?.outputLatencyMs ?: "—"} ms")
            }
            Text(info?.routingPath ?: "Menunggu engine…", style = MaterialTheme.typography.labelSmall, color = RackPalette.TextDim)
            Text(info?.outputDevice ?: "", style = MaterialTheme.typography.labelSmall, color = RackPalette.TextFaint)

            info?.systemEffects?.let { effects ->
                HorizontalDivider(color = RackPalette.Line, modifier = Modifier.padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    effects.forEach { (name, support) ->
                        StatusLed(
                            on = support == EffectSupport.IN_USE,
                            colorOn = if (support == EffectSupport.ERROR) RackPalette.MeterRed else RackPalette.Cyan,
                            label = name
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bypass Global", style = MaterialTheme.typography.labelSmall, color = RackPalette.TextDim)
                Spacer(Modifier.weight(1f))
                Switch(checked = state.current.globalBypass, onCheckedChange = { vm.toggleGlobalBypass() })
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = RackPalette.TextDim)
        Text(value, style = MaterialTheme.typography.titleMedium, color = RackPalette.TextPrimary)
    }
}

@Composable
private fun MetersRow(state: RackUiState) {
    Card(colors = CardDefaults.cardColors(containerColor = RackPalette.Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                VerticalLevelMeter(dbfs = state.meters.outputDbfsL, label = "L")
                VerticalLevelMeter(dbfs = state.meters.outputDbfsR, label = "R", clip = state.meters.limiterClipping)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReductionBar("Comp GR", state.meters.compReductionDb, state.meters.compReductionDb > 0.1f)
                    ReductionBar("Limit Att.", state.meters.limiterReductionDb, state.meters.limiterActive)
                    StatusLed(on = state.meters.limiterClipping, colorOn = RackPalette.MeterRed, label = "Output clipping")
                }
            }
        }
    }
}

@Composable
private fun ListenAiCard(
    state: RackUiState,
    vm: RackViewModel,
    hasRecordPermission: Boolean,
    onRequestPermission: () -> Unit
) {
    var duration by remember { mutableIntStateOf(8) }
    Card(colors = CardDefaults.cardColors(containerColor = RackPalette.Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Listen AI · Auto Music Tuning", style = MaterialTheme.typography.titleMedium, color = RackPalette.TextPrimary)
            Text(
                "Merekam sampel 5–10 detik, membaca keseimbangan spektrum, dinamika, dan karakter lagu, lalu menyusun preset otomatis.",
                style = MaterialTheme.typography.bodyMedium, color = RackPalette.TextDim
            )

            when (val phase = state.listenPhase) {
                ListenAiPhase.Idle -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 8, 10).forEach { sec ->
                            FilledTonalButton(
                                onClick = { duration = sec },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (duration == sec) RackPalette.AccentSoft else RackPalette.PanelAlt
                                )
                            ) { Text("$sec dtk") }
                        }
                    }
                    Button(
                        onClick = {
                            if (hasRecordPermission) vm.startListenAnalysis(duration) else onRequestPermission()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Mulai Listen AI")
                    }
                }

                is ListenAiPhase.Capturing -> {
                    Text("Merekam… ${phase.elapsedSec} / ${phase.targetSec} dtk", color = RackPalette.TextPrimary)
                    SpectrumBars(values = phase.liveSpectrum, active = true)
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { phase.progress }, modifier = Modifier.fillMaxWidth()
                    )
                }

                is ListenAiPhase.Analyzing -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                        Text(phase.stage, color = RackPalette.TextDim)
                    }
                }

                is ListenAiPhase.Ready -> {
                    val r = phase.result
                    Text("Karakter: ${r.character.name} · konf ${(r.confidence * 100).toInt()}%", color = RackPalette.Accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatItem("Crest", "${"%.1f".format(r.crestFactorDb)} dB")
                        StatItem("Dynamic", "${"%.1f".format(r.dynamicRangeDb)} dB")
                        StatItem("RMS", "${"%.1f".format(r.rmsDbfs)} dBFS")
                    }
                    if (r.resonances.isNotEmpty()) {
                        Text("Resonansi ditandai: " + r.resonances.joinToString { "${(it.hz).toInt()} Hz" },
                            style = MaterialTheme.typography.labelSmall, color = RackPalette.MeterYellow)
                    }
                    SpectrumBars(values = r.bandEnergies.map { it.energyDb }, active = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.commitSuggestion() }, modifier = Modifier.weight(1f)) {
                            Text("Pakai Saran")
                        }
                        OutlinedButton(onClick = { vm.discardSuggestion() }, modifier = Modifier.weight(1f)) {
                            Text("Buang")
                        }
                    }
                    Text("A/B bandingkan dengan pengaturan sebelumnya di panel bawah.",
                        style = MaterialTheme.typography.labelSmall, color = RackPalette.TextFaint)
                }

                is ListenAiPhase.Failed -> {
                    Text(phase.reason, color = RackPalette.MeterRed)
                    OutlinedButton(onClick = { vm.startListenAnalysis(duration) }) { Text("Coba lagi") }
                }
            }
        }
    }
}

@Composable
private fun AbCard(state: RackUiState, vm: RackViewModel) {
    if (!state.ab.enabled) return
    Card(colors = CardDefaults.cardColors(containerColor = RackPalette.PanelAlt), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Compare A / B", style = MaterialTheme.typography.titleMedium, color = RackPalette.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { vm.setAbSide('A') },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (state.ab.side == 'A') RackPalette.AccentSoft else RackPalette.Panel
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("A · Saran baru") }
                FilledTonalButton(
                    onClick = { vm.setAbSide('B') },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (state.ab.side == 'B') RackPalette.AccentSoft else RackPalette.Panel
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("B · Sebelumnya") }
            }
            Text("Side ${state.ab.side} sedang diputar. Pindah A/B untuk membandingkan sebelum menyimpan.",
                style = MaterialTheme.typography.labelSmall, color = RackPalette.TextDim)
        }
    }
}
