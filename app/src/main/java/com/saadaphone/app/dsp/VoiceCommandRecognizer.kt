package com.saadaphone.app.dsp

import com.saadaphone.app.data.model.VoiceTemplate
import kotlin.math.max

enum class RejectionReason {
    NO_SPEECH,
    TOO_SHORT,
    TOO_NOISY,
    NO_TEMPLATES_ENROLLED,
    LOW_CONFIDENCE,
    AMBIGUOUS_MATCH
}

sealed interface MatchResult {
    data class Matched(
        val targetId: String,
        val distance: Float,
        val confidenceScore: Float,
        val secondBestDistance: Float?
    ) : MatchResult

    data class Rejected(
        val reason: RejectionReason,
        val bestDistance: Float? = null,
        val secondBestDistance: Float? = null,
        val bestTargetCandidate: String? = null
    ) : MatchResult
}

data class RecognitionConfig(
    val maxAllowedDistance: Float = 0.62f,
    val minAmbiguityMargin: Float = 0.035f,
    val maxAmbiguityRatio: Float = 0.94f
)

/**
 * Personalized offline acoustic command recognizer using VAD + MFCC + DTW.
 * Intentionally rejects uncertain or ambiguous matches instead of guessing.
 */
class VoiceCommandRecognizer(
    private val vad: VoiceActivityDetector = VoiceActivityDetector(),
    private val mfccExtractor: MfccExtractor = MfccExtractor(),
    private val dtwMatcher: DtwMatcher = DtwMatcher()
) {

    /**
     * Processes a raw PCM16 recording into an MFCC feature sequence if valid speech is present.
     */
    fun extractTemplateFeatures(pcm16: ShortArray): Pair<VadResult, List<FloatArray>> {
        val vadResult = vad.detectAndTrim(pcm16)
        if (!vadResult.isSpeechDetected) {
            return vadResult to emptyList()
        }
        val mfccs = mfccExtractor.extract(vadResult.trimmedSamples)
        return vadResult to mfccs
    }

    /**
     * Compares an incoming PCM16 command against all enrolled templates.
     */
    fun recognize(
        pcm16: ShortArray,
        enrolledTemplates: List<VoiceTemplate>,
        config: RecognitionConfig = RecognitionConfig()
    ): MatchResult {
        if (enrolledTemplates.isEmpty()) {
            return MatchResult.Rejected(reason = RejectionReason.NO_TEMPLATES_ENROLLED)
        }

        val (vadResult, queryFeatures) = extractTemplateFeatures(pcm16)
        if (!vadResult.isSpeechDetected || queryFeatures.isEmpty()) {
            val reason = when (vadResult.failureReason) {
                VadFailureReason.TOO_NOISY -> RejectionReason.TOO_NOISY
                VadFailureReason.TOO_SHORT -> RejectionReason.TOO_SHORT
                VadFailureReason.NO_SPEECH, null -> RejectionReason.NO_SPEECH
            }
            return MatchResult.Rejected(reason = reason)
        }

        return recognizeFeatures(queryFeatures, enrolledTemplates, config)
    }

    /**
     * Compares pre-extracted query MFCC features against enrolled templates.
     */
    fun recognizeFeatures(
        queryFeatures: List<FloatArray>,
        enrolledTemplates: List<VoiceTemplate>,
        config: RecognitionConfig = RecognitionConfig()
    ): MatchResult {
        if (enrolledTemplates.isEmpty()) {
            return MatchResult.Rejected(reason = RejectionReason.NO_TEMPLATES_ENROLLED)
        }
        if (queryFeatures.isEmpty()) {
            return MatchResult.Rejected(reason = RejectionReason.NO_SPEECH)
        }

        val grouped = enrolledTemplates.groupBy { it.targetId }
        val targetScores = mutableListOf<Pair<String, Float>>()

        for ((targetId, samples) in grouped) {
            val distances = samples.mapNotNull { template ->
                val d = dtwMatcher.computeDistance(queryFeatures, template.framesAsFloatArrays())
                if (d.isFinite()) d else null
            }.sorted()

            if (distances.isNotEmpty()) {
                val score = if (distances.size >= 2) {
                    distances[0] * 0.6f + ((distances[0] + distances[1]) / 2f) * 0.4f
                } else {
                    distances[0]
                }
                targetScores.add(targetId to score)
            }
        }

        if (targetScores.isEmpty()) {
            return MatchResult.Rejected(reason = RejectionReason.LOW_CONFIDENCE)
        }

        val sorted = targetScores.sortedBy { it.second }
        val (bestTarget, bestDist) = sorted[0]
        val secondBestDist = sorted.getOrNull(1)?.second

        if (bestDist > config.maxAllowedDistance) {
            return MatchResult.Rejected(
                reason = RejectionReason.LOW_CONFIDENCE,
                bestDistance = bestDist,
                secondBestDistance = secondBestDist,
                bestTargetCandidate = bestTarget
            )
        }

        if (secondBestDist != null) {
            val margin = secondBestDist - bestDist
            val ratio = if (secondBestDist > 0f) bestDist / secondBestDist else 1f
            if (margin < config.minAmbiguityMargin && ratio > config.maxAmbiguityRatio) {
                return MatchResult.Rejected(
                    reason = RejectionReason.AMBIGUOUS_MATCH,
                    bestDistance = bestDist,
                    secondBestDistance = secondBestDist,
                    bestTargetCandidate = bestTarget
                )
            }
        }

        val confidence = (1f - (bestDist / max(config.maxAllowedDistance * 1.25f, 0.01f)))
            .coerceIn(0.05f, 0.99f)

        return MatchResult.Matched(
            targetId = bestTarget,
            distance = bestDist,
            confidenceScore = confidence,
            secondBestDistance = secondBestDist
        )
    }
}
