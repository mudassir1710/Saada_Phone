package com.saadaphone.app.dsp

import com.saadaphone.app.data.model.VoiceTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class DtwAndRecognizerTest {

    private fun synthesizeWord(
        baseFreqHz: Double,
        sweepHz: Double,
        durationMs: Int,
        leadingSilenceMs: Int = 250,
        trailingSilenceMs: Int = 250
    ): ShortArray {
        val sampleRate = 16_000
        val lead = (sampleRate * leadingSilenceMs) / 1000
        val active = (sampleRate * durationMs) / 1000
        val trail = (sampleRate * trailingSilenceMs) / 1000
        val total = lead + active + trail

        return ShortArray(total) { idx ->
            if (idx < lead || idx >= lead + active) {
                0
            } else {
                val n = idx - lead
                val progress = n.toDouble() / active
                val f = baseFreqHz + sweepHz * progress
                val t = n.toDouble() / sampleRate
                val env = sin(PI * progress)
                val sig = (0.45 * sin(2.0 * PI * f * t) + 0.25 * sin(2.0 * PI * (2.2 * f) * t)) * env
                (sig * Short.MAX_VALUE).toInt().toShort()
            }
        }
    }

    @Test
    fun `dtw returns zero for identical feature sequences`() {
        val matcher = DtwMatcher()
        val seq = List(20) { i -> FloatArray(24) { d -> (i * 0.1f) + (d * 0.01f) } }
        val dist = matcher.computeDistance(seq, seq)
        assertEquals(0f, dist, 1e-4f)
    }

    @Test
    fun `dtw handles time-warped sequences with low distance vs distinct sequences`() {
        val matcher = DtwMatcher()
        val template = List(30) { i ->
            val phase = i / 30f
            FloatArray(12) { d -> sin((phase * 2.0 * PI) + d * 0.3).toFloat() }
        }
        val stretchedSame = List(42) { i ->
            val phase = i / 42f
            FloatArray(12) { d -> sin((phase * 2.0 * PI) + d * 0.3).toFloat() }
        }
        val different = List(30) { i ->
            val phase = i / 30f
            FloatArray(12) { d -> -sin((phase * 4.0 * PI) + d * 0.9).toFloat() }
        }

        val sameDist = matcher.computeDistance(stretchedSame, template)
        val diffDist = matcher.computeDistance(different, template)
        assertTrue("Time-warped distance ($sameDist) must be much lower than distinct ($diffDist)", sameDist < diffDist * 0.5f)
    }

    @Test
    fun `dtw rejects extreme length ratio mismatch`() {
        val matcher = DtwMatcher(maxLengthRatio = 2.5f)
        val shortSeq = List(10) { FloatArray(12) { 0.5f } }
        val longSeq = List(40) { FloatArray(12) { 0.5f } }
        assertEquals(Float.POSITIVE_INFINITY, matcher.computeDistance(shortSeq, longSeq))
    }

    @Test
    fun `recognizer matches enrolled phrase and rejects unseen different phrase`() {
        val recognizer = VoiceCommandRecognizer()

        val templates = mutableListOf<VoiceTemplate>()
        // Enroll 3 samples for "Dhee" (falling-rising contour)
        listOf(720, 760, 740).forEachIndexed { idx, dur ->
            val pcm = synthesizeWord(baseFreqHz = 280.0, sweepHz = 180.0, durationMs = dur)
            val (_, feats) = recognizer.extractTemplateFeatures(pcm)
            templates.add(VoiceTemplate.fromFloatArrays("call_slot_0", idx, "Dhee nu phone laa", feats))
        }

        // Enroll 3 samples for "Puttar" (high-to-low contour)
        listOf(780, 810, 760).forEachIndexed { idx, dur ->
            val pcm = synthesizeWord(baseFreqHz = 950.0, sweepHz = -500.0, durationMs = dur)
            val (_, feats) = recognizer.extractTemplateFeatures(pcm)
            templates.add(VoiceTemplate.fromFloatArrays("call_slot_1", idx, "Puttar nu phone laa", feats))
        }

        // Query matching "Dhee" at slightly different speed
        val dheeQuery = synthesizeWord(baseFreqHz = 285.0, sweepHz = 175.0, durationMs = 790)
        val dheeResult = recognizer.recognize(
            dheeQuery,
            templates,
            RecognitionConfig(maxAllowedDistance = 0.62f)
        )
        assertTrue("Expected Matched for Dhee query, got $dheeResult", dheeResult is MatchResult.Matched)
        assertEquals("call_slot_0", (dheeResult as MatchResult.Matched).targetId)

        // Query completely unrelated sound -> must be REJECTED under strict threshold
        val unrelatedQuery = synthesizeWord(baseFreqHz = 2200.0, sweepHz = 600.0, durationMs = 750)
        val rejectedResult = recognizer.recognize(
            unrelatedQuery,
            templates,
            RecognitionConfig(maxAllowedDistance = 0.35f)
        )
        assertTrue("Expected Rejected for unrelated query, got $rejectedResult", rejectedResult is MatchResult.Rejected)
    }

    @Test
    fun `recognizer rejects when no templates are enrolled`() {
        val recognizer = VoiceCommandRecognizer()
        val query = synthesizeWord(baseFreqHz = 300.0, sweepHz = 100.0, durationMs = 700)
        val result = recognizer.recognize(query, emptyList())
        assertTrue(result is MatchResult.Rejected)
        assertEquals(RejectionReason.NO_TEMPLATES_ENROLLED, (result as MatchResult.Rejected).reason)
    }

    @Test
    fun `recognizer rejects ambiguous match when two targets are nearly identical`() {
        val recognizer = VoiceCommandRecognizer()
        val pcmA = synthesizeWord(baseFreqHz = 400.0, sweepHz = 120.0, durationMs = 700)
        val pcmB = synthesizeWord(baseFreqHz = 402.0, sweepHz = 120.0, durationMs = 700)
        val (_, featsA) = recognizer.extractTemplateFeatures(pcmA)
        val (_, featsB) = recognizer.extractTemplateFeatures(pcmB)

        val templates = listOf(
            VoiceTemplate.fromFloatArrays("call_slot_0", 0, "Dhee", featsA),
            VoiceTemplate.fromFloatArrays("call_slot_1", 0, "Puttar", featsB)
        )

        val query = synthesizeWord(baseFreqHz = 401.0, sweepHz = 120.0, durationMs = 700)
        val result = recognizer.recognize(
            query,
            templates,
            RecognitionConfig(
                maxAllowedDistance = 0.80f,
                minAmbiguityMargin = 0.05f,
                maxAmbiguityRatio = 0.85f
            )
        )
        assertTrue("Expected Ambiguous rejection, got $result", result is MatchResult.Rejected)
        assertEquals(RejectionReason.AMBIGUOUS_MATCH, (result as MatchResult.Rejected).reason)
    }
}
