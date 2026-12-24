package com.rrpro.eq.audio

import android.content.Context
import android.media.audiofx.DynamicsEffect
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import com.rrpro.eq.domain.model.EffectSupport
import com.rrpro.eq.domain.model.PresetConfig

/**
 * Pembungkus efek sistem Android. Efek sistem menempel ke audio session tertentu;
 * dukungan per-perangkat bervariasi, jadi setiap efek dibuat dengan runCatching dan
 * dilaporkan ke UI sebagai [EffectSupport] agar UI bisa menampilkan fallback.
 *
 * Catatan: Equalizer sistem adalah equalizer grafis (band ditentukan vendor),
 * bukan parametric penuh; detail parametric dijalankan oleh graph native.
 */
class SystemEffectsController(private val context: Context) {

    private var equalizer: Equalizer? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var dynamics: DynamicsEffect? = null

    fun attach(sessionId: Int) {
        equalizer = runCatching { Equalizer(0, sessionId).apply { enabled = true } }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, sessionId).apply { enabled = true } }.getOrNull()
        loudness = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        dynamics = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { DynamicsEffect(sessionId, DynamicsEffect.PRESET_GENERIC).apply { enabled = true } }.getOrNull()
        } else null
    }

    fun apply(preset: PresetConfig) {
        applyEqualizer(preset)
        applyVirtualizer(preset)
        applyLoudness(preset)
    }

    private fun applyEqualizer(preset: PresetConfig) {
        val eq = equalizer ?: return
        runCatching {
            if (preset.eq.bypass || preset.globalBypass) { eq.enabled = false; return@runCatching }
            eq.enabled = true
            val bands = eq.numberOfBands
            val levels = IntArray(bands)
            preset.eq.bands.forEach { band ->
                val targetBand = (band.index.toFloat() / maxOf(1, preset.eq.bands.size - 1) * (bands - 1)).toInt()
                levels[targetBand] = (band.gainDb * 100).toInt() // dB * 100 = millibel
            }
            val range = eq.bandLevelRange
            for (i in 0 until bands) {
                val clamped = levels[i].coerceIn(range[0], range[1])
                eq.setBandLevel(i, clamped.toShort().toInt())
            }
        }
    }

    private fun applyVirtualizer(preset: PresetConfig) {
        val v = virtualizer ?: return
        runCatching {
            v.enabled = !(preset.virtualizer.bypass || preset.globalBypass)
            v.setStrength((preset.virtualizer.width * 1000).toInt().toShort())
        }
    }

    private fun applyLoudness(preset: PresetConfig) {
        val l = loudness ?: return
        runCatching {
            // Makeup ringan dari compressor + clarity tilt, dibatasi +12 dB agar aman di speaker kecil.
            val gainMb = ((preset.compressor.makeupGainDb + preset.clarity.tiltDb).coerceIn(-6f, 12f) * 100).toInt()
            l.setTargetGain(gainMb)
            l.enabled = !preset.globalBypass
        }
    }

    fun setAllEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        runCatching { loudness?.enabled = enabled }
        runCatching { dynamics?.enabled = enabled }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudness?.release() }
        runCatching { dynamics?.release() }
        equalizer = null; virtualizer = null; loudness = null; dynamics = null
    }

    fun supportMap(): Map<String, EffectSupport> = mapOf(
        "Equalizer" to if (equalizer != null) EffectSupport.IN_USE else EffectSupport.UNSUPPORTED,
        "Virtualizer" to if (virtualizer != null) EffectSupport.IN_USE else EffectSupport.UNSUPPORTED,
        "Loudness" to if (loudness != null) EffectSupport.IN_USE else EffectSupport.UNSUPPORTED,
        "DynamicsEffect" to when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.P -> EffectSupport.UNSUPPORTED
            dynamics != null -> EffectSupport.IN_USE
            else -> EffectSupport.ERROR
        }
    )
}
