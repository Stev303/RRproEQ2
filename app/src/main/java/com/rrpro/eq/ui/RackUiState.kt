package com.rrpro.eq.ui

import com.rrpro.eq.domain.model.AbCompareState
import com.rrpro.eq.domain.model.AudioSessionInfo
import com.rrpro.eq.domain.model.LiveMeters
import com.rrpro.eq.domain.model.ListenAiPhase
import com.rrpro.eq.domain.model.PresetConfig
import com.rrpro.eq.domain.model.PresetSummary

/** Deck studio utama; tab lain adalah kartu kontrol modul. */
enum class RackTab { DECK, EQ, COMPRESSOR, LIMITER, CLARITY, VIRTUALIZER, SPATIAL, PRESETS }

data class RackUiState(
    val current: PresetConfig = PresetConfig(id = "local-current", name = "Current Chain"),
    val suggested: PresetConfig? = null,
    val presets: List<PresetSummary> = emptyList(),
    val activePresetId: String? = null,
    val sessionInfo: AudioSessionInfo? = null,
    val meters: LiveMeters = LiveMeters.IDLE,
    val listenPhase: ListenAiPhase = ListenAiPhase.Idle,
    val ab: AbCompareState = AbCompareState(),
    val tab: RackTab = RackTab.DECK,
    val message: String? = null
)
