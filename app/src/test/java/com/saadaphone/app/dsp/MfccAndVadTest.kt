package com.saadaphone.app.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class MfccAndVadTest {

    private fun generateSinePcm(freqHz: Double, durationMs: Int, amplitude: Double = 0.4, sampleRate: Int = 16_000): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        return ShortArray(count) { i ->
            val v = sin(2.0 * PI * freqHz * i / sampleRate) * amplitude
            (v * Short.MAX_VALUE).toInt().toShort()
        }
    }

    @Test
    fun `fft peaks at expected frequency bin for pure sine wave`() {
        val sampleRate = 16_000
        val fftSize = 512
        val targetFreq = 1_000.0
        val frame = FloatArray(400) { n ->
            sin(2.0 * PI * targetFreq * n / sampleRate).toFloat()
        }
        val power = Fft.powerSpectrum(frame, fftSize)
        val peakBin = power.indices.maxByOrNull { power[it] } ?: -1
        val expectedBin = ((targetFreq * fftSize) / sampleRate).toInt() // 32
        assertTrue("Expected peak near bin $expectedBin, got $peakBin", abs(peakBin - expectedBin) <= 1)
    }

    @Test
    fun `mfcc extractor returns 24 finite coefficients per frame and normalized cmvn`() {
        val extractor = MfccExtractor()
        val samples = FloatArray(16_000) { i ->
            // Multi-tone speech-like harmonic signal
            val t = i / 16_000.0
            (0.4 * sin(2.0 * PI * 220.0 * t) +
                0.3 * sin(2.0 * PI * 660.0 * t + 0.3 * sin(2.0 * PI * 4.0 * t)) +
                0.2 * sin(2.0 * PI * 1400.0 * t)).toFloat()
        }

        val features = extractor.extract(samples)
        assertTrue("Expected > 80 frames, got ${features.size}", features.size > 80)
        features.forEach { frame ->
            assertEquals(24, frame.size)
            frame.forEach { value ->
                assertTrue("MFCC value must be finite", value.isFinite())
            }
        }

        // Verify CMVN on first 12 static MFCC coefficients (zero mean)
        for (dim in 0 until 12) {
            val mean = features.map { it[dim] }.average()
            assertTrue("CMVN mean for dim $dim should be near 0, was $mean", abs(mean) < 1e-3)
        }
    }

    @Test
    fun `vad rejects pure silence`() {
        val vad = VoiceActivityDetector()
        val silence = ShortArray(16_000) { 0 }
        val result = vad.detectAndTrim(silence)
        assertFalse(result.isSpeechDetected)
        assertEquals(VadFailureReason.NO_SPEECH, result.failureReason)
    }

    @Test
    fun `vad rejects very short tap or impulse`() {
        val vad = VoiceActivityDetector()
        val full = ShortArray(16_000) { 0 }
        val burst = generateSinePcm(freqHz = 440.0, durationMs = 100)
        burst.copyInto(full, destinationOffset = 4_000)

        val result = vad.detectAndTrim(full)
        assertFalse(result.isSpeechDetected)
        assertEquals(VadFailureReason.TOO_SHORT, result.failureReason)
    }

    @Test
    fun `vad detects and trims speech segment surrounded by silence`() {
        val vad = VoiceActivityDetector()
        val full = ShortArray(32_000) { 0 } // 2s buffer
        val speech = generateSinePcm(freqHz = 380.0, durationMs = 700, amplitude = 0.35)
        speech.copyInto(full, destinationOffset = 8_000) // 0.5s .. 1.2s

        val result = vad.detectAndTrim(full)
        assertTrue(result.isSpeechDetected)
        assertTrue(result.speechDurationMs in 650..1100)
        assertTrue(result.trimmedSamples.size < full.size)
    }

    @Test
    fun `vad rejects constant loud background noise with low snr`() {
        val vad = VoiceActivityDetector()
        val noisy = ShortArray(16_000) { i ->
            // Constant loud 300Hz hum across entire buffer (no quiet noise floor contrast)
            val v = sin(2.0 * PI * 300.0 * i / 16_000.0) * 0.25
            (v * Short.MAX_VALUE).toInt().toShort()
        }
        val result = vad.detectAndTrim(noisy)
        assertFalse(result.isSpeechDetected)
        assertEquals(VadFailureReason.TOO_NOISY, result.failureReason)
    }
}
