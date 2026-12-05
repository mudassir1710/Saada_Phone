package com.saadaphone.app.dsp

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class VadFailureReason {
    NO_SPEECH,
    TOO_SHORT,
    TOO_NOISY
}

data class VadConfig(
    val sampleRateHz: Int = 16_000,
    val frameSizeSamples: Int = 400, // 25ms
    val hopSizeSamples: Int = 160,   // 10ms
    val minSpeechRms: Float = 0.015f,
    val noiseMultiplier: Float = 2.5f,
    val hangoverFrames: Int = 15,    // 150ms bridge
    val padFrames: Int = 8,          // 80ms start/end pad
    val minSpeechDurationMs: Int = 250,
    val minSnrDb: Float = 4.5f
)

data class VadResult(
    val trimmedSamples: FloatArray,
    val speechDurationMs: Int,
    val peakRms: Float,
    val noiseFloorRms: Float,
    val snrDb: Float,
    val isSpeechDetected: Boolean,
    val failureReason: VadFailureReason? = null
)

/**
 * Energy-based Voice Activity Detector with adaptive noise-floor estimation,
 * hangover smoothing, and SNR/duration rejection guards.
 */
class VoiceActivityDetector(
    private val config: VadConfig = VadConfig()
) {

    fun detectAndTrim(pcm16: ShortArray): VadResult {
        if (pcm16.size < config.frameSizeSamples) {
            return VadResult(
                trimmedSamples = FloatArray(0),
                speechDurationMs = 0,
                peakRms = 0f,
                noiseFloorRms = 0f,
                snrDb = 0f,
                isSpeechDetected = false,
                failureReason = VadFailureReason.NO_SPEECH
            )
        }

        // Convert to normalized float and remove DC offset
        var sum = 0.0
        val normalized = FloatArray(pcm16.size)
        for (i in pcm16.indices) {
            val s = pcm16[i] / 32768f
            normalized[i] = s
            sum += s
        }
        val mean = (sum / pcm16.size).toFloat()
        for (i in normalized.indices) {
            normalized[i] -= mean
        }

        return detectAndTrimNormalized(normalized)
    }

    fun detectAndTrimNormalized(samples: FloatArray): VadResult {
        if (samples.size < config.frameSizeSamples) {
            return VadResult(
                trimmedSamples = FloatArray(0),
                speechDurationMs = 0,
                peakRms = 0f,
                noiseFloorRms = 0f,
                snrDb = 0f,
                isSpeechDetected = false,
                failureReason = VadFailureReason.NO_SPEECH
            )
        }

        val frameCount = ((samples.size - config.frameSizeSamples) / config.hopSizeSamples) + 1
        val frameRms = FloatArray(frameCount)
        var peakRms = 0f

        for (f in 0 until frameCount) {
            val start = f * config.hopSizeSamples
            var energySum = 0.0
            for (i in start until start + config.frameSizeSamples) {
                val v = samples[i]
                energySum += v * v
            }
            val rms = sqrt(energySum / config.frameSizeSamples).toFloat()
            frameRms[f] = rms
            if (rms > peakRms) peakRms = rms
        }

        val sortedRms = frameRms.sortedArray()
        val percentileIdx = ((frameCount - 1) * 0.15f).toInt().coerceIn(0, frameCount - 1)
        val noiseFloor = max(sortedRms[percentileIdx], 1e-5f)

        val snrDb = 20f * log10(max(peakRms, 1e-5f) / noiseFloor)

        if (peakRms < config.minSpeechRms) {
            return VadResult(
                trimmedSamples = FloatArray(0),
                speechDurationMs = 0,
                peakRms = peakRms,
                noiseFloorRms = noiseFloor,
                snrDb = snrDb,
                isSpeechDetected = false,
                failureReason = VadFailureReason.NO_SPEECH
            )
        }

        if (snrDb < config.minSnrDb && noiseFloor > config.minSpeechRms) {
            return VadResult(
                trimmedSamples = FloatArray(0),
                speechDurationMs = 0,
                peakRms = peakRms,
                noiseFloorRms = noiseFloor,
                snrDb = snrDb,
                isSpeechDetected = false,
                failureReason = VadFailureReason.TOO_NOISY
            )
        }

        val threshold = max(config.minSpeechRms, noiseFloor * config.noiseMultiplier)
        val rawActive = BooleanArray(frameCount) { idx -> frameRms[idx] >= threshold }

        // Bridge short pauses with hangover
        val smoothed = rawActive.copyOf()
        var lastActive = -1
        for (i in 0 until frameCount) {
            if (rawActive[i]) {
                if (lastActive >= 0 && i - lastActive <= config.hangoverFrames) {
                    for (k in lastActive + 1 until i) {
                        smoothed[k] = true
                    }
                }
                lastActive = i
            }
        }

        // Find active bounds (longest contiguous or outer active envelope)
        val firstActive = smoothed.indexOfFirst { it }
        val lastActiveFinal = smoothed.indexOfLast { it }
        if (firstActive < 0 || lastActiveFinal < firstActive) {
            return VadResult(
                trimmedSamples = FloatArray(0),
                speechDurationMs = 0,
                peakRms = peakRms,
                noiseFloorRms = noiseFloor,
                snrDb = snrDb,
                isSpeechDetected = false,
                failureReason = VadFailureReason.NO_SPEECH
            )
        }

        val paddedStartFrame = max(0, firstActive - config.padFrames)
        val paddedEndFrame = min(frameCount - 1, lastActiveFinal + config.padFrames)

        val startSample = paddedStartFrame * config.hopSizeSamples
        val endSample = min(
            samples.size,
            paddedEndFrame * config.hopSizeSamples + config.frameSizeSamples
        )

        val activeFramesCount = smoothed.count { it }
        val activeSpeechMs = (activeFramesCount * config.hopSizeSamples * 1000) / config.sampleRateHz

        if (activeSpeechMs < config.minSpeechDurationMs) {
            return VadResult(
                trimmedSamples = FloatArray(0),
                speechDurationMs = activeSpeechMs,
                peakRms = peakRms,
                noiseFloorRms = noiseFloor,
                snrDb = snrDb,
                isSpeechDetected = false,
                failureReason = VadFailureReason.TOO_SHORT
            )
        }

        val trimmed = samples.copyOfRange(startSample, endSample)
        val trimmedDurationMs = (trimmed.size * 1000) / config.sampleRateHz

        return VadResult(
            trimmedSamples = trimmed,
            speechDurationMs = trimmedDurationMs,
            peakRms = peakRms,
            noiseFloorRms = noiseFloor,
            snrDb = snrDb,
            isSpeechDetected = true,
            failureReason = null
        )
    }
}
