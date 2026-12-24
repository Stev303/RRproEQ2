package com.rrpro.eq.audio

import com.rrpro.eq.domain.model.AudioCharacter
import com.rrpro.eq.domain.model.BandType
import com.rrpro.eq.domain.model.CompressorConfig
import com.rrpro.eq.domain.model.EqBand
import com.rrpro.eq.domain.model.EqBandCount
import com.rrpro.eq.domain.model.EqConfig
import com.rrpro.eq.domain.model.ClarityConfig
import com.rrpro.eq.domain.model.LimiterConfig
import com.rrpro.eq.domain.model.PresetConfig
import com.rrpro.eq.domain.model.Resonance
import com.rrpro.eq.domain.model.SpatialConfig
import com.rrpro.eq.domain.model.SurroundMode
import com.rrpro.eq.domain.model.VirtualizerConfig
import java.util.UUID

/**
 * Resep pendeteksi->preset: menerjemahkan fitur Listen AI menjadi parameter
 * studio yang konservatif (koreksi lembut, bukan keputusan keras) agar tetap
 * aman di semua genre. Semua angka dapat di-overload manual setelahnya.
 */
object ListenAiRecipe {

    fun build(
        character: AudioCharacter,
        bandDb: FloatArray,
        ratios: Map<String, Float>,
        resonances: List<Resonance>,
        crestDb: Float
    ): PresetConfig {
        val count = EqBandCount.TEN
        val bands = count.defaultFreqs.mapIndexed { i, f ->
            var gain = 0f
            val q = 1.2f
            // Koreksi berbasis karakter
            when (character) {
                AudioCharacter.VOCAL -> when {
                    f in 900f..1600f -> gain += 1.5f
                    f in 2500f..4500f -> gain += 1.0f
                    f <= 63f -> gain -= 2.0f
                }
                AudioCharacter.ACOUSTIC -> when {
                    f >= 8000f -> gain += 1.5f
                    f in 200f..315f -> gain -= 1.5f
                }
                AudioCharacter.EDM_BASS -> when {
                    f <= 63f -> gain += 2.5f
                    f in 100f..160f -> gain += 1.0f
                    f in 200f..315f -> gain -= 2.0f
                    f >= 8000f -> gain += 1.0f
                }
                AudioCharacter.PODCAST -> when {
                    f <= 125f -> gain -= 3.0f
                    f in 1600f..2800f -> gain += 2.0f
                    f in 4000f..6300f -> gain += 1.5f
                }
                AudioCharacter.LIVE -> when {
                    f in 1600f..2500f -> gain += 1.0f
                }
                AudioCharacter.UNKNOWN -> Unit
            }
            // Tindak lanjut resonansi terdeteksi
            resonances.firstOrNull { Math.abs(it.hz - f) < f * 0.35f }?.let { r ->
                gain -= (r.gainExcessDb * 0.5f).coerceIn(1.5f, 4f)
            }
            EqBand(index = i, frequencyHz = f, gainDb = gain, q = q, type = BandType.PEAKING)
        }

        val comp = when (character) {
            AudioCharacter.VOCAL -> CompressorConfig(thresholdDb = -18f, ratio = 3f, attackMs = 25f, releaseMs = 220f, makeupGainDb = 4f)
            AudioCharacter.ACOUSTIC -> CompressorConfig(thresholdDb = -22f, ratio = 2.5f, attackMs = 30f, releaseMs = 280f, makeupGainDb = 3f)
            AudioCharacter.EDM_BASS -> CompressorConfig(thresholdDb = -11f, ratio = 5f, attackMs = 12f, releaseMs = 180f, makeupGainDb = 6f)
            AudioCharacter.PODCAST -> CompressorConfig(thresholdDb = -20f, ratio = 2f, attackMs = 15f, releaseMs = 200f, makeupGainDb = 5f)
            AudioCharacter.LIVE -> CompressorConfig(thresholdDb = -14f, ratio = 4f, attackMs = 18f, releaseMs = 300f, makeupGainDb = 4f)
            AudioCharacter.UNKNOWN -> CompressorConfig()
        }.let { if (crestDb > 14f) it.copy(ratio = it.ratio + 1f) else it }

        val limiter = LimiterConfig(ceilingDb = -1.0f, releaseMs = 60f, lookaheadMs = 2.5f)

        val clarity = when (character) {
            AudioCharacter.VOCAL -> ClarityConfig(presenceDb = 2.5f, harmonicAmount = 0.30f)
            AudioCharacter.PODCAST -> ClarityConfig(presenceDb = 3.0f, harmonicAmount = 0.22f)
            AudioCharacter.EDM_BASS -> ClarityConfig(presenceDb = 1.0f, harmonicAmount = 0.35f)
            else -> ClarityConfig(presenceDb = 1.5f, harmonicAmount = 0.25f)
        }.let { c -> if ((ratios["high"] ?: 0f) < -2f) c.copy(presenceDb = c.presenceDb + 1.5f) else c }

        val virtualizer = when (character) {
            AudioCharacter.VOCAL -> VirtualizerConfig(width = 0.5f, depth = 0.35f)
            AudioCharacter.EDM_BASS -> VirtualizerConfig(width = 0.75f, depth = 0.55f)
            AudioCharacter.PODCAST -> VirtualizerConfig(width = 0.35f, depth = 0.2f)
            AudioCharacter.LIVE -> VirtualizerConfig(width = 0.65f, depth = 0.6f)
            else -> VirtualizerConfig(width = 0.55f, depth = 0.4f)
        }

        val spatial = when (character) {
            AudioCharacter.LIVE -> SpatialConfig(mode = SurroundMode.HALL, blend = 0.45f, decaySec = 2.4f)
            AudioCharacter.EDM_BASS -> SpatialConfig(mode = SurroundMode.STAGE, blend = 0.35f)
            AudioCharacter.VOCAL -> SpatialConfig(mode = SurroundMode.ROOM, blend = 0.25f)
            AudioCharacter.PODCAST -> SpatialConfig(mode = SurroundMode.OFF, blend = 0f)
            else -> SpatialConfig(mode = SurroundMode.ROOM, blend = 0.3f)
        }

        return PresetConfig(
            id = UUID.randomUUID().toString(),
            name = "AI · ${character.label()} · ${System.currentTimeMillis()}",
            builtin = false,
            createdAtMs = System.currentTimeMillis(),
            eq = EqConfig(bandCount = count, bands = bands),
            compressor = comp,
            limiter = limiter,
            clarity = clarity,
            virtualizer = virtualizer,
            spatial = spatial,
            note = "Hasil Listen AI otomatis. Cek A/B sebelum menyimpan."
        )
    }

    private fun AudioCharacter.label() = when (this) {
        AudioCharacter.VOCAL -> "Vocal"
        AudioCharacter.ACOUSTIC -> "Akustik"
        AudioCharacter.EDM_BASS -> "EDM/Bass"
        AudioCharacter.PODCAST -> "Podcast"
        AudioCharacter.LIVE -> "Live"
        AudioCharacter.UNKNOWN -> "Campuran"
    }
}
