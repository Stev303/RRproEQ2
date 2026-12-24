package com.rrpro.eq.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Gauge
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rrpro.eq.ui.RackTab
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.clarity.ClarityScreen
import com.rrpro.eq.ui.comp.CompressorScreen
import com.rrpro.eq.ui.deck.DeckScreen
import com.rrpro.eq.ui.eq.EqScreen
import com.rrpro.eq.ui.limiter.LimiterScreen
import com.rrpro.eq.ui.preset.PresetScreen
import com.rrpro.eq.ui.surround.SurroundScreen
import com.rrpro.eq.ui.theme.RackPalette
import com.rrpro.eq.ui.virtualizer.VirtualizerScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RackRoot(
    state: RackUiState,
    viewModel: RackViewModel,
    hasRecordPermission: Boolean,
    onRequestRecordPermission: () -> Unit
) {
    val items = listOf(
        RackTab.DECK to (Icons.Default.Speed to "Deck"),
        RackTab.EQ to (Icons.Default.GraphicEq to "EQ"),
        RackTab.COMPRESSOR to (Icons.Default.BarChart to "Comp"),
        RackTab.LIMITER to (Icons.Default.Gauge to "Limit"),
        RackTab.CLARITY to (Icons.Default.AutoAwesome to "Clarity"),
        RackTab.VIRTUALIZER to (Icons.Default.Headphones to "Virtual"),
        RackTab.SURROUND to (Icons.Default.VolumeUp to "Space"),
        RackTab.PRESETS to (Icons.Default.Bookmark to "Presets")
    )

    Scaffold(
        containerColor = RackPalette.Background,
        topBar = {
            TopAppBar(
                title = {
                    androidx.compose.foundation.layout.Column {
                        Text("RR PRO EQ", color = RackPalette.TextPrimary, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.current.globalBypass) "Global Bypass · engine diam" else "Studio Rack · engine aktif",
                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                            color = if (state.current.globalBypass) RackPalette.MeterRed else RackPalette.MeterGreen
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RackPalette.Surface)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = RackPalette.Surface) {
                items.forEach { (tab, pair) ->
                    NavigationBarItem(
                        selected = state.tab == tab,
                        onClick = { viewModel.setTab(tab) },
                        icon = { Icon(pair.first, contentDescription = pair.second) },
                        label = { Text(pair.second, style = androidx.compose.material3.MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state.tab) {
                RackTab.DECK -> DeckScreen(state, viewModel, hasRecordPermission, onRequestRecordPermission)
                RackTab.EQ -> EqScreen(state, viewModel)
                RackTab.COMPRESSOR -> CompressorScreen(state, viewModel)
                RackTab.LIMITER -> LimiterScreen(state, viewModel)
                RackTab.CLARITY -> ClarityScreen(state, viewModel)
                RackTab.VIRTUALIZER -> VirtualizerScreen(state, viewModel)
                RackTab.SURROUND -> SurroundScreen(state, viewModel)
                RackTab.PRESETS -> PresetScreen(state, viewModel)
            }
        }
    }
}
