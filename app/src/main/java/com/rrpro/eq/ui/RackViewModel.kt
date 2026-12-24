package com.rrpro.eq.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rrpro.eq.audio.AudioEngine
import com.rrpro.eq.audio.ListenAiAnalyzer
import com.rrpro.eq.data.PresetRepository
import com.rrpro.eq.domain.model.AbCompareState
import com.rrpro.eq.domain.model.AudioSessionInfo
import com.rrpro.eq.domain.model.ClarityConfig
import com.rrpro.eq.domain.model.CompressorConfig
import com.rrpro.eq.domain.model.EqBandCount
import com.rrpro.eq.domain.model.EqConfig
import com.rrpro.eq.domain.model.LimiterConfig
import com.rrpro.eq.domain.model.ListenAiPhase
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.domain.model.PresetConfig
import com.rrpro.eq.domain.model.SpatialConfig
import com.rrpro.eq.domain.model.VirtualizerConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State holder tunggal untuk seluruh rack. Mutasi selalu melalui fungsi aksi,
 * lalu dikirim ke [AudioEngine] agar UI (state) dan engine (audio) tidak
 * pernah berjalan sendiri-sendiri.
 */
class RackViewModel(
    private val app: Application,
    private val engine: AudioEngine,
    private val repo: PresetRepository,
    private val analyzer: ListenAiAnalyzer
) : AndroidViewModel(app) {

    private val _ui = MutableStateFlow(RackUiState())
    val ui: StateFlow<RackUiState> = _ui.asStateFlow()

    private var suggestedConfig: PresetConfig? = null

    init {
        viewModelScope.launch {
            engine.sessionInfo.collect { info -> _ui.update { it.copy(sessionInfo = info) } }
        }
        viewModelScope.launch {
            engine.meters.collect { m -> _ui.update { it.copy(meters = m) } }
        }
        viewModelScope.launch {
            while (true) { engine.pollMeters(); delay(200) }
        }
        viewModelScope.launch {
            repo.presets.collect { list ->
                _ui.update { it.copy(presets = repo.summaries(list)) }
            }
        }
        viewModelScope.launch {
            val builtin = repo.presets.value.firstOrNull { it.builtin }
            if (builtin != null) applyConfig(builtin, pushToEngine = true)
        }
    }

    // ---------- navigasi ----------
    fun setTab(tab: RackTab) = _ui.update { it.copy(tab = tab) }

    // ---------- global ----------
    fun toggleGlobalBypass() {
        val next = !_ui.value.current.globalBypass
        engine.setGlobalBypass(next)
        _ui.update { it.copy(current = it.current.copy(globalBypass = next)) }
    }

    fun toggleModuleBypass(id: ModuleId) = mutateCurrent { c ->
        when (id) {
            ModuleId.EQ -> c.copy(eq = c.eq.copy(bypass = !c.eq.bypass))
            ModuleId.COMPRESSOR -> c.copy(compressor = c.compressor.copy(bypass = !c.compressor.bypass))
            ModuleId.LIMITER -> c.copy(limiter = c.limiter.copy(bypass = !c.limiter.bypass))
            ModuleId.CLARITY -> c.copy(clarity = c.clarity.copy(bypass = !c.clarity.bypass))
            ModuleId.VIRTUALIZER -> c.copy(virtualizer = c.virtualizer.copy(bypass = !c.virtualizer.bypass))
            ModuleId.SURROUND -> c.copy(spatial = c.spatial.copy(bypass = !c.spatial.bypass))
        }
    }

    fun moveModule(id: ModuleId, up: Boolean) = mutateCurrent { c ->
        val order = c.order.toMutableList()
        val idx = order.indexOf(id)
        val target = if (up) idx - 1 else idx + 1
        if (idx < 0 || target !in order.indices) c else {
            order.add(target, order.removeAt(idx))
            c.copy(order = order)
        }
    }

    // ---------- EQ ----------
    fun setEqBandCount(count: EqBandCount) = mutateCurrent { c ->
        c.copy(eq = EqConfig.default(count))
    }

    fun setBandGain(index: Int, gainDb: Float) = mutateCurrent { c ->
        c.copy(eq = c.eq.copy(bands = c.eq.bands.mapIndexed { i, b -> if (i == index) b.copy(gainDb = gainDb) else b }))
    }

    fun setBandQ(index: Int, q: Float) = mutateCurrent { c ->
        c.copy(eq = c.eq.copy(bands = c.eq.bands.mapIndexed { i, b -> if (i == index) b.copy(q = q) else b }))
    }

    fun resetEqFlat() = mutateCurrent { c -> c.copy(eq = c.eq.flat()) }

    // ---------- Dynamics & efek ----------
    fun updateCompressor(block: CompressorConfig.() -> CompressorConfig) =
        mutateCurrent { c -> c.copy(compressor = c.compressor.block()) }

    fun updateLimiter(block: LimiterConfig.() -> LimiterConfig) =
        mutateCurrent { c -> c.copy(limiter = c.limiter.block()) }

    fun updateClarity(block: ClarityConfig.() -> ClarityConfig) =
        mutateCurrent { c -> c.copy(clarity = c.clarity.block()) }

    fun updateVirtualizer(block: VirtualizerConfig.() -> VirtualizerConfig) =
        mutateCurrent { c -> c.copy(virtualizer = c.virtualizer.block()) }

    fun updateSpatial(block: SpatialConfig.() -> SpatialConfig) =
        mutateCurrent { c -> c.copy(spatial = c.spatial.block()) }

    // ---------- Listen AI ----------
    fun startListenAnalysis(seconds: Int = 8) {
        if (_ui.value.listenPhase is ListenAiPhase.Capturing) return
        viewModelScope.launch {
            val result = analyzer.analyze(seconds) { phase ->
                _ui.update { it.copy(listenPhase = phase) }
            }
            if (result != null) {
                suggestedConfig = result.suggested
                _ui.update { state ->
                    state.copy(
                        suggested = result.suggested,
                        ab = AbCompareState(enabled = true, side = 'A', beforeSnapshot = state.current)
                    )
                }
                applyConfig(result.suggested)
            } else {
                _ui.update { it.copy(message = "Analisis gagal: periksa izin mikrofon.") }
            }
        }
    }

    fun discardSuggestion() {
        suggestedConfig = null
        _ui.update { it.copy(suggested = null, ab = AbCompareState(), listenPhase = ListenAiPhase.Idle) }
        applyConfig(_ui.value.current)
    }

    fun setAbSide(side: Char) {
        val before = _ui.value.ab.beforeSnapshot ?: return
        val target = if (side == 'B') before else (suggestedConfig ?: before)
        _ui.update { it.copy(ab = it.ab.copy(side = side)) }
        applyConfig(target)
    }

    fun commitSuggestion() = mutateCurrent { suggestedConfig ?: it }

    // ---------- Preset ----------
    fun loadPreset(id: String) {
        viewModelScope.launch {
            val preset = repo.presets.value.firstOrNull { it.id == id } ?: return@launch
            applyConfig(preset)
            repo.setActive(id)
            _ui.update { it.copy(activePresetId = id) }
        }
    }

    fun saveCurrentAs(name: String) {
        viewModelScope.launch {
            val preset = _ui.value.current.copy(name = name, builtin = false, createdAtMs = System.currentTimeMillis())
            repo.save(preset)
            _ui.update { it.copy(activePresetId = preset.id, message = "Preset \"$name\" disimpan.") }
        }
    }

    fun deleteCustomPreset(id: String) = viewModelScope.launch { repo.delete(id) }

    fun exportPresets(uri: Uri) = viewModelScope.launch {
        repo.exportAllTo(uri)
        _ui.update { it.copy(message = "Preset diekspor ke berkas JSON.") }
    }

    fun importPresets(uri: Uri) = viewModelScope.launch {
        val count = repo.importFrom(uri)
        _ui.update { it.copy(message = if (count > 0) "$count preset diimpor." else "Tidak ada preset yang valid.") }
    }

    fun clearMessage() = _ui.update { it.copy(message = null) }

    // ---------- internal ----------
    private fun mutateCurrent(block: (PresetConfig) -> PresetConfig) {
        _ui.update { it.copy(current = block(it.current)) }
        engine.apply(_ui.value.current)
    }

    private fun applyConfig(config: PresetConfig, pushToEngine: Boolean = true) {
        _ui.update { it.copy(current = config) }
        if (pushToEngine) engine.apply(config)
    }

    override fun onCleared() {
        engine.stop()
        super.onCleared()
    }
}
