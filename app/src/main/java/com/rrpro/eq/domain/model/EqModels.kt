package com.rrpro.eq.domain.model

import kotlinx.serialization.Serializable

/** Identitas modul di rack DSP. Urutan pemrosesan mengikuti [PresetConfig.order]. */
@Serializable
enum class ModuleId { EQ, COMPRESSOR, LIMITER, CLARITY, VIRTUALIZER, SURROUND }

@Serializable
enum class BandType { PEAKING, LOW_SHELF, HIGH_SHELF, LOW_PASS, HIGH_PASS, NOTCH }

@Serializable
enum class EqBandCount(val label: String, val count: Int, val defaultFreqs: List<Float>) {
    FIVE("5-Band", 5, listOf(63f, 250f, 1000f, 4000f, 16000f)),
    TEN("10-Band", 10, listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)),
    SIXTEEN("16-Band", 16, listOf(25f, 31f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f, 250f, 315f,
        500f, 1000f, 2500f, 10000f)),
    THIRTY_ONE("31-Band", 31, List(31) { idx -> 20f * Math.pow(10.0, idx / 30.0 * 3.0).toFloat() });
}

/** Satu band pada parametric/graphic equalizer. */
@Serializable
data class EqBand(
    val index: Int,
    val frequencyHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 1.0f,
    val type: BandType = BandType.PEAKING
)

@Serializable
data class EqConfig(
    val enabled: Boolean = true,
    val bypass: Boolean = false,
    val bandCount: EqBandCount = EqBandCount.TEN,
    val bands: List<EqBand> = emptyList()
) {
    fun flat(): EqConfig = copy(bands = bands.map { it.copy(gainDb = 0f) })

    companion object {
        fun default(count: EqBandCount = EqBandCount.TEN): EqConfig =
            EqConfig(
                bandCount = count,
                bands = count.defaultFreqs.mapIndexed { i, f -> EqBand(index = i, frequencyHz = f) }
            )
    }
}
