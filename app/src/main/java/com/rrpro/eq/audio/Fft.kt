package com.rrpro.eq.audio

import kotlin.math.cos
import kotlin.math.sin

/** FFT radix-2 in-place untuk analisis spektrum Listen AI (ukuran harus pangkat 2). */
object Fft {

    fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * Math.PI / len
            val wr = cos(ang).toFloat()
            val wi = sin(ang).toFloat()
            for (start in 0 until n step len) {
                var curR = 1f; var curI = 0f
                for (k in 0 until len / 2) {
                    val ur = re[start + k + len / 2] * curR - im[start + k + len / 2] * curI
                    val ui = re[start + k + len / 2] * curI + im[start + k + len / 2] * curR
                    re[start + k + len / 2] = re[start + k] - ur
                    im[start + k + len / 2] = im[start + k] - ui
                    re[start + k] += ur
                    im[start + k] += ui
                    val newR = curR * wr - curI * wi
                    curI = curR * wi + curI * wr
                    curR = newR
                }
            }
            len *= 2
        }
    }

    fun magnitudeDb(re: FloatArray, im: FloatArray, bin: Int): Float {
        val mag = Math.hypot(re[bin].toDouble(), im[bin].toDouble())
        val db = 20.0 * Math.log10(mag + 1e-9)
        return db.toFloat()
    }
}
