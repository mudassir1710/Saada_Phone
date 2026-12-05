package com.saadaphone.app.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

data class MfccConfig(
    val sampleRateHz: Int = 16_000,
    val frameSizeSamples: Int = 400, // 25ms
    val hopSizeSamples: Int = 160,   // 10ms
    val fftSize: Int = 512,
    val numMelFilters: Int = 26,
    val numCepstralCoeffs: Int = 13, // c0..c12; c1..c12 kept
    val minFreqHz: Float = 80f,
    val maxFreqHz: Float = 7600f,
    val preEmphasisAlpha: Float = 0.97f,
    val includeDeltas: Boolean = true
)

/**
 * Extracts normalized Mel-Frequency Cepstral Coefficients (MFCC + optional delta features)
 * with per-utterance Cepstral Mean and Variance Normalization (CMVN).
 */
class MfccExtractor(
    private val config: MfccConfig = MfccConfig()
) {

    private val hammingWindow: FloatArray = FloatArray(config.frameSizeSamples) { n ->
        (0.54 - 0.46 * cos(2.0 * PI * n / (config.frameSizeSamples - 1))).toFloat()
    }

    private val melFilterbank: Array<FloatArray> = buildMelFilterbank()

    private val dctMatrix: Array<FloatArray> = buildDctMatrix()

    fun extract(samples: FloatArray): List<FloatArray> {
        if (samples.size < config.frameSizeSamples) return emptyList()

        // 1. Pre-emphasis
        val emphasized = FloatArray(samples.size)
        emphasized[0] = samples[0]
        for (i in 1 until samples.size) {
            emphasized[i] = samples[i] - config.preEmphasisAlpha * samples[i - 1]
        }

        // 2. Framing, windowing, FFT, Mel filterbank, log energy, DCT
        val frameCount = ((emphasized.size - config.frameSizeSamples) / config.hopSizeSamples) + 1
        val keptCoeffs = config.numCepstralCoeffs - 1 // Drop c0 (pure log energy)
        val rawMfccs = Array(frameCount) { FloatArray(keptCoeffs) }
        val windowedFrame = FloatArray(config.fftSize)

        for (f in 0 until frameCount) {
            val offset = f * config.hopSizeSamples
            windowedFrame.fill(0f)
            for (n in 0 until config.frameSizeSamples) {
                windowedFrame[n] = emphasized[offset + n] * hammingWindow[n]
            }

            val powerSpec = Fft.powerSpectrum(windowedFrame, config.fftSize)

            val logMel = FloatArray(config.numMelFilters)
            for (m in 0 until config.numMelFilters) {
                val filter = melFilterbank[m]
                var energy = 0f
                for (k in filter.indices) {
                    energy += powerSpec[k] * filter[k]
                }
                logMel[m] = ln(max(energy, 1e-10f))
            }

            // Compute c1..c12 via DCT-II
            for (c in 1 until config.numCepstralCoeffs) {
                val basis = dctMatrix[c]
                var sum = 0f
                for (m in 0 until config.numMelFilters) {
                    sum += logMel[m] * basis[m]
                }
                rawMfccs[f][c - 1] = sum
            }
        }

        // 3. Per-utterance Cepstral Mean & Variance Normalization (CMVN)
        applyCmvn(rawMfccs, keptCoeffs)

        if (!config.includeDeltas) {
            return rawMfccs.toList()
        }

        // 4. First-order Delta coefficients (window N = 2)
        val deltas = computeDeltas(rawMfccs, keptCoeffs)
        return List(frameCount) { f ->
            FloatArray(keptCoeffs * 2) { idx ->
                if (idx < keptCoeffs) rawMfccs[f][idx]
                else deltas[f][idx - keptCoeffs] * 0.5f
            }
        }
    }

    private fun applyCmvn(frames: Array<FloatArray>, dims: Int) {
        val count = frames.size
        if (count <= 1) return

        for (d in 0 until dims) {
            var sum = 0.0
            for (f in 0 until count) {
                sum += frames[f][d]
            }
            val mean = (sum / count).toFloat()

            var varSum = 0.0
            for (f in 0 until count) {
                val diff = frames[f][d] - mean
                varSum += diff * diff
            }
            val std = max(sqrt(varSum / count).toFloat(), 1e-4f)

            for (f in 0 until count) {
                frames[f][d] = (frames[f][d] - mean) / std
            }
        }
    }

    private fun computeDeltas(frames: Array<FloatArray>, dims: Int): Array<FloatArray> {
        val n = frames.size
        val deltas = Array(n) { FloatArray(dims) }
        val denom = 2f * (1f * 1f + 2f * 2f) // 2 * sum(t^2) for t=1..2 => 10

        for (t in 0 until n) {
            val tMinus1 = (t - 1).coerceAtLeast(0)
            val tMinus2 = (t - 2).coerceAtLeast(0)
            val tPlus1 = (t + 1).coerceAtMost(n - 1)
            val tPlus2 = (t + 2).coerceAtMost(n - 1)

            for (d in 0 until dims) {
                deltas[t][d] = ((frames[tPlus1][d] - frames[tMinus1][d]) +
                    2f * (frames[tPlus2][d] - frames[tMinus2][d])) / denom
            }
        }
        return deltas
    }

    private fun buildMelFilterbank(): Array<FloatArray> {
        val lowMel = hzToMel(config.minFreqHz)
        val highMel = hzToMel(config.maxFreqHz)
        val melPoints = FloatArray(config.numMelFilters + 2) { i ->
            lowMel + (highMel - lowMel) * i / (config.numMelFilters + 1)
        }
        val bins = config.fftSize / 2 + 1
        val binIndices = IntArray(melPoints.size) { i ->
            val hz = melToHz(melPoints[i])
            floor((config.fftSize + 1) * hz / config.sampleRateHz).toInt().coerceIn(0, bins - 1)
        }

        return Array(config.numMelFilters) { m ->
            val filter = FloatArray(bins)
            val left = binIndices[m]
            val center = binIndices[m + 1]
            val right = binIndices[m + 2]

            if (center > left) {
                for (k in left until center) {
                    filter[k] = (k - left).toFloat() / (center - left)
                }
            }
            if (right > center) {
                for (k in center..right) {
                    filter[k] = (right - k).toFloat() / (right - center)
                }
            } else if (center in 0 until bins) {
                filter[center] = 1f
            }
            filter
        }
    }

    private fun buildDctMatrix(): Array<FloatArray> {
        val numFilters = config.numMelFilters
        val scale = sqrt(2.0 / numFilters).toFloat()
        return Array(config.numCepstralCoeffs) { c ->
            FloatArray(numFilters) { m ->
                scale * cos(PI * c * (m + 0.5) / numFilters).toFloat()
            }
        }
    }

    private fun hzToMel(hz: Float): Float = (2595.0 * log10(1.0 + hz / 700.0)).toFloat()

    private fun melToHz(mel: Float): Float = (700.0 * (10.0.pow(mel / 2595.0) - 1.0)).toFloat()
}
