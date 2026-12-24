package com.rrpro.eq.audio

import android.content.Context
import android.media.AudioManager
import com.rrpro.eq.domain.model.AudioSessionInfo
import com.rrpro.eq.domain.model.EffectSupport
import com.rrpro.eq.domain.model.LiveMeters
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.domain.model.PresetConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * AudioEngine: orkestrasi dua jalur:
 *  1. Efek sistem Android (Equalizer/Virtualizer/Loudness/Dynamics) yang menempel
 *     ke audio session (0 = mix output pada perangkat yang mendukung; bila tidak,
 *     menempel ke session player internal).
 *  2. Graph DSP native ([NativeDspBridge]) yang memproses jalur app sendiri
 *     (Oboe/AudioTrack) dengan latensi rendah dan parameter penuh.
 */
class AudioEngine(context: Context) {

    private val appContext = context.applicationContext
    private val system = SystemEffectsController(appContext)
    private val dsp = NativeDspBridge()

    private val _sessionInfo = MutableStateFlow<AudioSessionInfo?>(null)
    val sessionInfo: StateFlow<AudioSessionInfo?> = _sessionInfo.asStateFlow()

    private val _meters = MutableStateFlow(LiveMeters.IDLE)
    val meters: StateFlow<LiveMeters> = _meters.asStateFlow()

    @Volatile var globalBypass: Boolean = false
        private set

    fun start(sessionId: Int = 0) {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val sampleRate = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        val frames = am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256
        val latency = runCatching { am.getOutputLatency(AudioManager.MODE_MUSIC) }.getOrDefault(0)
        val device = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.isActive }
            ?.let { "${it.productName} (type ${it.type})" } ?: "built-in speaker"

        system.attach(sessionId)
        dsp.open(sampleRate, 2)

        _sessionInfo.value = AudioSessionInfo(
            sessionId = sessionId,
            sampleRateHz = sampleRate,
            framesPerBuffer = frames,
            outputLatencyMs = latency,
            outputDevice = device,
            routingPath = routingPathLabel(am, sessionId),
            globalBypass = globalBypass,
            systemEffects = system.supportMap(),
            internalDspActive = true
        )
    }

    private fun routingPathLabel(am: AudioManager, sessionId: Int): String {
        val active = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.isActive }
        return when {
            sessionId == 0 -> "system-mix (session 0; dukungan vendor-dependent)"
            active == null -> "app-player"
            active.type == AudioManager.DEVICE_TYPE_BLUETOOTH_A2DP ||
                active.type == AudioManager.DEVICE_TYPE_BLE_HEADPHONES -> "bluetooth-a2dp (effects di host, bukan headset)"
            active.type == AudioManager.DEVICE_TYPE_USB_DEVICE ||
                active.type == AudioManager.DEVICE_TYPE_USB_HEADPHONES -> "usb-dac (graph internal paling relevan)"
            else -> "app-player / local output"
        }
    }

    /** Menerapkan preset ke kedua jalur. Bypass global menonaktifkan semua modul. */
    fun apply(preset: PresetConfig) {
        if (globalBypass) {
            system.setAllEnabled(false)
            ModuleId.entries.forEach { dsp.setBypass(it, true) }
            _sessionInfo.value = _sessionInfo.value?.copy(globalBypass = true)
            return
        }
        system.apply(preset)

        preset.order.forEach { module ->
            val bypass = when (module) {
                ModuleId.EQ -> preset.eq.bypass
                ModuleId.COMPRESSOR -> preset.compressor.bypass
                ModuleId.LIMITER -> preset.limiter.bypass
                ModuleId.CLARITY -> preset.clarity.bypass
                ModuleId.VIRTUALIZER -> preset.virtualizer.bypass
                ModuleId.SURROUND -> preset.spatial.bypass
            }
            dsp.setBypass(module, bypass)
        }

        dsp.clearEq(preset.eq.bandCount.count)
        preset.eq.bands.forEachIndexed { i, b -> dsp.configureEqBand(i, b.frequencyHz, b.gainDb, b.q, b.type) }
        dsp.applyCompressor(preset.compressor)
        dsp.applyLimiter(preset.limiter)
        dsp.applyClarity(preset.clarity)
    }

    fun setGlobalBypass(bypass: Boolean) {
        globalBypass = bypass
        if (bypass) system.setAllEnabled(false)
        _sessionInfo.value = _sessionInfo.value?.copy(globalBypass = bypass)
    }

    /** Dipanggil periodik dari UI (atau callback Oboe) untuk memperbarui meter. */
    fun pollMeters() {
        val m = dsp.readMeters() // [compReduction, limitReduction, peakL, peakR]
        _meters.value = LiveMeters(
            outputDbfsL = m[2],
            outputDbfsR = m[3],
            compReductionDb = abs(m[0]),
            limiterReductionDb = abs(m[1]),
            limiterClipping = m[2] > -0.3f || m[3] > -0.3f,
            limiterActive = abs(m[1]) > 0.1f
        )
    }

    fun stop() {
        system.release()
        dsp.close()
        _sessionInfo.value = null
        _meters.value = LiveMeters.IDLE
    }
}
