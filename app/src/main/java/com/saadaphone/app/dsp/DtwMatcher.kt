package com.saadaphone.app.dsp

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Dynamic Time Warping (DTW) sequence matcher with Sakoe-Chiba band constraint
 * and symmetric path-length normalization.
 */
class DtwMatcher(
    private val maxLengthRatio: Float = 2.6f
) {

    /**
     * Computes normalized distance between two MFCC frame sequences.
     * Lower values indicate closer acoustic match; 0f means identical.
     * Returns [Float.POSITIVE_INFINITY] if inputs are empty or length ratio exceeds [maxLengthRatio].
     */
    fun computeDistance(query: List<FloatArray>, template: List<FloatArray>): Float {
        val m = query.size
        val n = template.size
        if (m == 0 || n == 0) return Float.POSITIVE_INFINITY

        val dim = query[0].size
        if (dim == 0 || template[0].size != dim) return Float.POSITIVE_INFINITY

        val ratio = max(m, n).toFloat() / min(m, n).toFloat()
        if (ratio > maxLengthRatio) return Float.POSITIVE_INFINITY

        // Sakoe-Chiba band radius
        val radius = max(abs(m - n) + 4, max(m, n) / 4)
        val dimNorm = sqrt(dim.toFloat())

        val inf = Float.POSITIVE_INFINITY
        var prev = FloatArray(n + 1) { inf }
        var curr = FloatArray(n + 1) { inf }
        prev[0] = 0f

        for (i in 1..m) {
            curr.fill(inf)
            val expectedJ = (i.toFloat() * n / m).toInt()
            val jStart = max(1, expectedJ - radius)
            val jEnd = min(n, expectedJ + radius)

            val qFrame = query[i - 1]
            for (j in jStart..jEnd) {
                val localCost = frameDistance(qFrame, template[j - 1], dimNorm)

                val diag = prev[j - 1]
                val up = prev[j]
                val left = curr[j - 1]

                // Symmetric slope weighting: diagonal step counts 2*localCost, axis steps count 1*localCost
                // Divided by (m + n) at the end so identical sequences = 0 and constant distance d = d.
                val bestDiag = if (diag.isFinite()) diag + 2f * localCost else inf
                val bestUp = if (up.isFinite()) up + localCost else inf
                val bestLeft = if (left.isFinite()) left + localCost else inf

                curr[j] = min(bestDiag, min(bestUp, bestLeft))
            }

            val swap = prev
            prev = curr
            curr = swap
        }

        val totalCost = prev[n]
        return if (totalCost.isFinite()) totalCost / (m + n).toFloat() else inf
    }

    private fun frameDistance(a: FloatArray, b: FloatArray, dimNorm: Float): Float {
        var sumSq = 0f
        for (k in a.indices) {
            val diff = a[k] - b[k]
            sumSq += diff * diff
        }
        return sqrt(sumSq) / dimNorm
    }
}
