package com.rrpro.eq.audio

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.rrpro.eq.domain.model.AudioCharacter
import com.rrpro.eq.domain.model.ListenAiPhase
import com.rrpro.eq.domain.model.ListenAiResult
import com.rrpro.eq.domain.model.Resonance
import com.rrpro.eq.domain.model.ResonanceKind
import com.rrpro.eq.domain.model.SpectralPoint
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Listen AI: merekam 5–10 detik sampel (mikfon / perwakilan sinyal yang diputar),
 * mengekstrak fitur spektral & dinamika dengan FFT ringan, lalu menyerahkan
 * hasil ke [ListenAiRecipe] untuk disusun menjadi preset yang siap diterapkan.
 *
 * Catatan routing: loopback audio internal (REMOTE_SUBMIX) memerlukan izin sistem
 * khusus dan tidak tersedia di sebagian besar ROM; pada versi awal analyzer memakai
 * mikrofon. Untuk sinyal yang diputar sendiri, graph Oboe bisa menyadap buffer pra-DAC.
 */
class ListenAiAnalyzer(private val context: Context) {

    private val bandCenters = floatArrayOf(31f, 63f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

    suspend fun analyze(targetSec: Int = 8, onPhase: (ListenAiPhase) -> Unit): ListenAiResult? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            onPhase(ListenAiPhase.Failed("Izin mikrofon belum diberikan (RECORD_AUDIO)"))
            return null
        }

        val sr = 44100
        val chunkFrames = 1024
        val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC, sr,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            max(minBuf, chunkFrames * 2 * 4)
        )

        return try {
            record.startRecording()
            val totalChunks = sr * targetSec / chunkFrames
            val rmsDb = FloatArray(totalChunks)
            val bandAccum = FloatArray(bandCenters.size)
            val peaks = FloatArray(totalChunks)

            for (c in 0 until totalChunks) {
                val buf = ShortArray(chunkFrames)
                val read = record.read(buf, 0, chunkFrames)
                if (read <= 0) continue
                val floats = FloatArray(read) { buf[it] / 32768f }

                var sumSq = 0.0
                var peak = 0f
                floats.forEach { sumSq += (it * it).toDouble(); peak = max(peak, abs(it)) }
                val rms = sqrt(sumSq / read)
                peaks[c] = peak
                rmsDb[c] = if (rms > 1e-6f) 20f * log10(rms) else -80f

                val bands = spectrumBands(floats, sr)
                bands.forEachIndexed { i, v -> bandAccum[i] += v }

                onPhase(
                    ListenAiPhase.Capturing(
                        progress = (c + 1f) / totalChunks,
                        elapsedSec = c * chunkFrames / sr,
                        targetSec = targetSec,
                        liveSpectrum = bands.toList()
                    )
                )
                delay(50)
            }

            record.stop()
            onPhase(ListenAiPhase.Analyzing("Menyusun profil spektrum & dinamika…"))
            delay(350)

            val bandAvg = bandAccum.map { it / totalChunks }.toFloatArray()
            val linearRms = sqrt(rmsDb.fold(0.0) { acc, db -> acc + 10.0.pow(db / 20.0) } / totalChunks)
            val crestDb = 20f * log10((peaks.maxOrNull() ?: 1f) / max(linearRms.toFloat(), 1e-6f))

            val sorted = rmsDb.sorted()
            val drDb = sorted[(0.95 * totalChunks).toInt().coerceAtMost(totalChunks - 1)] -
                sorted[(0.05 * totalChunks).toInt()]

            var jumps = 0
            for (i in 1 until totalChunks) if (rmsDb[i] - rmsDb[i - 1] > 4f) jumps++
            val transientsPerSec = jumps.toFloat() / targetSec

            val ratios = bandRatios(bandAvg)
            val character = classify(ratios, drDb, crestDb, transientsPerSec)
            val resonances = findResonances(bandAvg)

            val suggested = ListenAiRecipe.build(character, bandAvg, ratios, resonances, crestDb)
            onPhase(ListenAiPhase.Analyzing("Menulis rekomendasi preset…"))
            delay(250)

            val result = ListenAiResult(
                sampleMs = targetSec * 1000L,
                sampleRate = sr,
                channels = 1,
                character = character,
                confidence = 0.62f + (transientsPerSec.coerceAtMost(8f) / 8f) * 0.25f,
                bandEnergies = bandCenters.mapIndexed { i, hz -> SpectralPoint(i, hz, bandAvg[i]) },
                crestFactorDb = crestDb,
                dynamicRangeDb = drDb,
                rmsDbfs = 20f * log10(max(linearRms.toFloat(), 1e-6f)),
                resonances = resonances,
                bandRatios = ratios,
                transientsPerSec = transientsPerSec,
                suggested = suggested,
                appliedAtMs = null
            )
            onPhase(ListenAiPhase.Ready(result))
            result
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
        }
    }

    /** 10 band log-spasi dari FFT 1024 dengan window Hann. */
    private fun spectrumBands(floats: FloatArray, sr: Int): FloatArray {
        val n = floats.size
        val re = FloatArray(n)
        val im = FloatArray(n)
        for (i in 0 until n) {
            val w = 0.5 - 0.5 * cos(2.0 * Math.PI * i / n).toFloat() // Hann
            re[i] = floats[i] * w
        }
        Fft.fft(re, im)
        val out = FloatArray(bandCenters.size)
        bandCenters.forEachIndexed { bi, centerHz ->
            val loBin = max(1, (centerHz / 1.414f * n / sr).toInt())
            val hiBin = (centerHz * 1.414f * n / sr).toInt().coerceAtMost(n / 2)
            var acc = 0.0
            for (bin in loBin..hiBin) acc += Math.hypot(re[bin].toDouble(), im[bin].toDouble())
            out[bi] = 20f * log10((acc / (hiBin - loBin + 1) + 1e-9).toFloat())
        }
        return out
    }

    private fun bandRatios(bandDb: FloatArray): Map<String, Float> {
        val low = bandDb.slice(0..2).average().toFloat()
        val mid = bandDb.slice(3..6).average().toFloat()
        val high = bandDb.slice(7..9).average().toFloat()
        val ref = listOf(low, mid, high).average().toFloat()
        return mapOf("low" to low - ref, "mid" to mid - ref, "high" to high - ref)
    }

    private fun classify(
        ratios: Map<String, Float>, drDb: Float, crestDb: Float, transients: Float
    ): AudioCharacter {
        val low = ratios["low"] ?: 0f; val mid = ratios["mid"] ?: 0f; val high = ratios["high"] ?: 0f
        return when {
            drDb > 14f && transients > 4f -> AudioCharacter.LIVE
            low > 2.5f && transients > 3.5f -> AudioCharacter.EDM_BASS
            mid - low > 4f && mid - high > 3f && drDb < 10f -> AudioCharacter.PODCAST
            mid > 1f && high > -1f -> AudioCharacter.VOCAL
            abs(low) < 2f && abs(mid) < 2f && transients < 2.5f -> AudioCharacter.ACOUSTIC
            else -> AudioCharacter.UNKNOWN
        }
    }

    private fun findResonances(bandDb: FloatArray): List<Resonance> {
        val result = mutableListOf<Resonance>()
        for (i in 1 until bandDb.size - 1) {
            val neighborAvg = (bandDb[i - 1] + bandDb[i + 1]) / 2
            val excess = bandDb[i] - neighborAvg
            if (excess > 3f) {
                result += Resonance(
                    hz = bandCenters[i],
                    gainExcessDb = excess,
                    q = 1.8f,
                    kind = kindFor(bandCenters[i])
                )
            }
        }
        return result.sortedByDescending { it.gainExcessDb }.take(5)
    }

    private fun kindFor(hz: Float): ResonanceKind = when {
        hz < 80f -> ResonanceKind.BOOMY_LOW
        hz < 250f -> ResonanceKind.MUDDY_LOW_MID
        hz < 900f -> ResonanceKind.NASAL_MID
        hz < 3000f -> ResonanceKind.HARD_MID_HIGH
        else -> ResonanceKind.HARSH_HIGH
    }
}
