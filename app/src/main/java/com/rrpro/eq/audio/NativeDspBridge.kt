package com.rrpro.eq.audio

import com.rrpro.eq.domain.model.BandType
import com.rrpro.eq.domain.model.CompressorConfig
import com.rrpro.eq.domain.model.LimiterConfig
import com.rrpro.eq.domain.model.ClarityConfig
import com.rrpro.eq.domain.model.ModuleId

/**
 * JNI bridge ke librrproeqdsp.so (graph C++ real-time).
 * Hanya pemetaan parameter; seluruh proses sample berjalan di native thread
 * (callback Oboe/AudioTrack), bukan di sini.
 */
class NativeDspBridge {

    private var handle: Long = 0L
    val isOpen: Boolean get() = handle != 0L

    fun open(sampleRate: Int, channels: Int) {
        if (handle == 0L) handle = nativeCreate(sampleRate, channels)
    }

    fun close() {
        if (handle != 0L) {
            nativeRelease(handle)
            handle = 0L
        }
    }

    /** Modul sesuai urutan native: EQ, COMP, LIMIT, CLARITY, VIRTUAL, SPATIAL. */
    fun setBypass(module: ModuleId, bypass: Boolean) {
        if (handle == 0L) return
        nativeSetBypass(handle, module.ordinal, bypass)
    }

    fun configureEqBand(index: Int, freqHz: Float, gainDb: Float, q: Float, type: BandType) {
        if (handle == 0L) return
        nativeConfigureEqBand(handle, index, freqHz.toDouble(), gainDb.toDouble(), q.toDouble(), type.ordinal)
    }

    fun clearEq(count: Int) { if (handle != 0L) nativeClearEq(handle, count) }

    fun applyCompressor(cfg: CompressorConfig) {
        if (handle == 0L) return
        nativeConfigureCompressor(handle, cfg.thresholdDb.toDouble(), cfg.ratio.toDouble(),
            cfg.attackMs.toDouble(), cfg.releaseMs.toDouble(), cfg.makeupGainDb.toDouble())
    }

    fun applyLimiter(cfg: LimiterConfig) {
        if (handle == 0L) return
        nativeConfigureLimiter(handle, cfg.ceilingDb.toDouble(), cfg.releaseMs.toDouble(), cfg.lookaheadMs.toDouble())
    }

    fun applyClarity(cfg: ClarityConfig) {
        if (handle == 0L) return
        nativeConfigureClarity(handle, cfg.presenceDb.toDouble(), cfg.harmonicAmount.toDouble(), cfg.tiltDb.toDouble())
    }

    /** Memproses dua buffer interleaved-free (L dan R terpisah). Mengembalikan meters. */
    fun renderStereo(left: FloatArray, right: FloatArray, frames: Int) {
        if (handle == 0L) return
        nativeRenderStereo(handle, left, right, frames)
    }

    /** [compReductionDb, limiterReductionDb, peakDbL, peakDbR] */
    fun readMeters(): FloatArray {
        val out = FloatArray(4)
        if (handle != 0L) nativeReadMeters(handle, out) else out.fill(-60f)
        return out
    }

    private external fun nativeCreate(sampleRate: Int, channels: Int): Long
    private external fun nativeRelease(handle: Long)
    private external fun nativeSetBypass(handle: Long, module: Int, bypass: Boolean)
    private external fun nativeConfigureEqBand(handle: Long, index: Int, freq: Double, gainDb: Double, q: Double, type: Int)
    private external fun nativeClearEq(handle: Long, count: Int)
    private external fun nativeConfigureCompressor(handle: Long, threshold: Double, ratio: Double, attackMs: Double, releaseMs: Double, makeup: Double)
    private external fun nativeConfigureLimiter(handle: Long, ceiling: Double, releaseMs: Double, lookaheadMs: Double)
    private external fun nativeConfigureClarity(handle: Long, presenceDb: Double, harmonicAmount: Double, tiltDb: Double)
    private external fun nativeRenderStereo(handle: Long, left: FloatArray, right: FloatArray, frames: Int)
    private external fun nativeReadMeters(handle: Long, out: FloatArray)

    companion object {
        init { System.loadLibrary("rrproeqdsp") }
    }
}
