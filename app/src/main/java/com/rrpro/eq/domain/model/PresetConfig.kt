package com.rrpro.eq.domain.model

import kotlinx.serialization.Serializable

/** Preset lengkap yang menyimpan seluruh state rack dan urutan modul. */
@Serializable
data class PresetConfig(
    val id: String,
    val name: String,
    val author: String? = null,
    val builtin: Boolean = false,
    val createdAtMs: Long = 0L,
    val globalBypass: Boolean = false,
    val order: List<ModuleId> = listOf(
        ModuleId.EQ, ModuleId.COMPRESSOR, ModuleId.LIMITER,
        ModuleId.CLARITY, ModuleId.VIRTUALIZER, ModuleId.SURROUND
    ),
    val eq: EqConfig = EqConfig.default(),
    val compressor: CompressorConfig = CompressorConfig(),
    val limiter: LimiterConfig = LimiterConfig(),
    val clarity: ClarityConfig = ClarityConfig(),
    val virtualizer: VirtualizerConfig = VirtualizerConfig(),
    val spatial: SpatialConfig = SpatialConfig(),
    val note: String? = null
)

/** Ringkasan untuk daftar preset (tanpa payload penuh). */
@Serializable
data class PresetSummary(
    val id: String,
    val name: String,
    val builtin: Boolean,
    val createdAtMs: Long,
    val character: String? = null
)
