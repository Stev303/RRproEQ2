package com.rrpro.eq.domain.model

import kotlinx.serialization.Serializable

/** Karakter audio hasil analisis Listen AI. */
@Serializable
enum class AudioCharacter { VOCAL, ACOUSTIC, EDM_BASS, PODCAST, LIVE, UNKNOWN }

@Serializable
data class SpectralPoint(
    val bandIndex: Int,
    val hz: Float,
    val energyDb: Float        // -60..+10 relatif terhadap RMS rata-rata
)

/** Resonansi yang dianggap bermasalah (boomy / nasal / harsh). */
@Serializable
data class Resonance(
    val hz: Float,
    val gainExcessDb: Float,   // kelebihan energi terhadap tetangga band
    val q: Float,
    val kind: ResonanceKind
)

@Serializable
enum class ResonanceKind { BOOMY_LOW, MUDDY_LOW_MID, NASAL_MID, HARD_MID_HIGH, HARSH_HIGH }

/**
 * Hasil analisis Listen AI: fitur diekstrak dari sampel PCM 5–10 detik,
 * lalu [suggested] berisi preset lengkap yang siap diterapkan.
 */
@Serializable
data class ListenAiResult(
    val sampleMs: Long,
    val sampleRate: Int,
    val channels: Int,
    val character: AudioCharacter,
    val confidence: Float,            // 0..1
    val bandEnergies: List<SpectralPoint>,
    val crestFactorDb: Float,
    val dynamicRangeDb: Float,
    val rmsDbfs: Float,
    val resonances: List<Resonance>,
    val bandRatios: Map<String, Float>,   // "low" | "mid" | "high"
    val transientsPerSec: Float,
    val suggested: PresetConfig,
    val appliedAtMs: Long? = null
)
