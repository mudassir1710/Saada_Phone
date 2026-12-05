package com.saadaphone.app.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure Kotlin Radix-2 Cooley-Tukey Fast Fourier Transform for offline audio DSP.
 */
object Fft {

    /**
     * In-place radix-2 FFT. [real] and [imag] must have equal power-of-two length.
     */
    fun transform(real: FloatArray, imag: FloatArray) {
        val n = real.size
        require(n == imag.size) { "Real and imaginary arrays must have the same length" }
        require(n > 0 && (n and (n - 1)) == 0) { "FFT size must be a power of 2, was $n" }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr

                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        // Iterative butterfly stages
        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val angleStep = (-2.0 * PI / len)
            val wLenReal = cos(angleStep).toFloat()
            val wLenImag = sin(angleStep).toFloat()

            var start = 0
            while (start < n) {
                var wReal = 1f
                var wImag = 0f
                for (k in 0 until halfLen) {
                    val evenIdx = start + k
                    val oddIdx = evenIdx + halfLen

                    val oddReal = real[oddIdx] * wReal - imag[oddIdx] * wImag
                    val oddImag = real[oddIdx] * wImag + imag[oddIdx] * wReal

                    real[oddIdx] = real[evenIdx] - oddReal
                    imag[oddIdx] = imag[evenIdx] - oddImag
                    real[evenIdx] += oddReal
                    imag[evenIdx] += oddImag

                    val nextWReal = wReal * wLenReal - wImag * wLenImag
                    wImag = wReal * wLenImag + wImag * wLenReal
                    wReal = nextWReal
                }
                start += len
            }
            len = len shl 1
        }
    }

    /**
     * Computes single-sided power spectrum of length (fftSize / 2 + 1) for a windowed frame.
     */
    fun powerSpectrum(windowedFrame: FloatArray, fftSize: Int): FloatArray {
        require(windowedFrame.size <= fftSize) { "Frame size exceeds FFT size" }
        val real = FloatArray(fftSize)
        val imag = FloatArray(fftSize)
        windowedFrame.copyInto(real, endIndex = windowedFrame.size)

        transform(real, imag)

        val bins = fftSize / 2 + 1
        val power = FloatArray(bins)
        val norm = fftSize.toFloat()
        for (k in 0 until bins) {
            val r = real[k]
            val im = imag[k]
            power[k] = (r * r + im * im) / norm
        }
        return power
    }
}
