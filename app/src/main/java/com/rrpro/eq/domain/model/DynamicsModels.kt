package com.rrpro.eq.domain.model

import kotlinx.serialization.Serializable

/**
 * Dynamics chain: Compressor -> Limiter. Parameter mengikuti konvensi studio
 * (dBFS untuk level, ms untuk waktu, ratio sebagai S:1).
 */
@Serializable
data class CompressorConfig(
    val enabled: Boolean = true,
    val bypass: Boolean = false,
    val thresholdDb: Float = -24f,
    val ratio: Float = 4f,           // 1.0 .. 20.0  (S:1)
    val attackMs: Float = 20f,
    val releaseMs: Float = 250f,
    val kneeDb: Float = 6f,
    val makeupGainDb: Float = 0f
)

@Serializable
data class LimiterConfig(
    val enabled: Boolean = true,
    val bypass: Boolean = false,
    val ceilingDb: Float = -1.0f,   // output ceiling (true peak target)
    val releaseMs: Float = 60f,
    val lookaheadMs: Float = 2.5f,
    val truePeak: Boolean = true
)

/**
 * Clarity = harmonic exciter / presence enhancer. Menambah orde-2/3 harmonik
 * di pita presence (1.5 kHz – 8 kHz) + tilt ringan, tanpa mengangkat semua treble.
 */
@Serializable
data class ClarityConfig(
    val enabled: Boolean = true,
    val bypass: Boolean = false,
    val presenceDb: Float = 0f,          // pita presence boost
    val harmonicAmount: Float = 0.25f,   // 0..1 jumlah harmonic excitation
    val tiltDb: Float = 0f,              // tilt tinggi-rendah keseluruhan
    val targetKhz: Float = TARGET_KHZ_DEFAULT
) {
    companion object { const val TARGET_KHZ_DEFAULT = 5.0f }
}

@Serializable
data class VirtualizerConfig(
    val enabled: Boolean = true,
    val bypass: Boolean = false,
    val width: Float = 0.6f,         // 0 mono .. 1 super-wide (mid-side processing)
    val depth: Float = 0.4f,         // efek depth/ambience
    val headphoneMode: Boolean = true
)

@Serializable
enum class SurroundMode { OFF, ROOM, STAGE, HALL, PLATE }

@Serializable
data class SpatialConfig(
    val enabled: Boolean = true,
    val bypass: Boolean = false,
    val mode: SurroundMode = SurroundMode.ROOM,
    val blend: Float = 0.5f,         // dry/wet reverb/spatial blend 0..1
    val earlyLevel: Float = 0.6f,
    val decaySec: Float = 1.8f
)
