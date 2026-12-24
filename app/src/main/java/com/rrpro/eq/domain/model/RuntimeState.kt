package com.rrpro.eq.domain.model

/** Status session audio dan kapabilitas efek sistem — dikumpulkan saat engine start. */
enum class EffectSupport { AVAILABLE, IN_USE, UNSUPPORTED, ERROR }

data class AudioSessionInfo(
    val sessionId: Int,
    val sampleRateHz: Int,
    val framesPerBuffer: Int,
    val outputLatencyMs: Int,
    val outputDevice: String,
    val routingPath: String,          // "system-mix" | "app-player" | "bluetooth-a2dp" | "usb-dac"
    val globalBypass: Boolean,
    val systemEffects: Map<String, EffectSupport>,
    val internalDspActive: Boolean
)

/** Meter real-time dari graph DSP internal. Nilai level dalam dBFS (negatif). */
data class LiveMeters(
    val outputDbfsL: Float = -60f,
    val outputDbfsR: Float = -60f,
    val compReductionDb: Float = 0f,
    val limiterReductionDb: Float = 0f,
    val limiterClipping: Boolean = false,
    val limiterActive: Boolean = false
) {
    companion object { val IDLE = LiveMeters() }
}

/** Fase state machine alur Listen AI (UI state, bukan domain serializable). */
sealed interface ListenAiPhase {
    data object Idle : ListenAiPhase
    data class Capturing(
        val progress: Float,            // 0..1
        val elapsedSec: Int,
        val targetSec: Int,
        val liveSpectrum: List<Float>   // 24 bin untuk animasi spektrum
    ) : ListenAiPhase
    data class Analyzing(val stage: String) : ListenAiPhase
    data class Ready(val result: ListenAiResult) : ListenAiPhase
    data class Failed(val reason: String) : ListenAiPhase
}

/** Status perbandingan A/B: sebelum (B) vs sesudah/sesaat ini (A). */
data class AbCompareState(
    val enabled: Boolean = false,
    val side: Char = 'A',               // A = current, B = snapshot "before"
    val beforeSnapshot: PresetConfig? = null
)
