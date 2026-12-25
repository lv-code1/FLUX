package com.flux.editor.effects

import androidx.media3.effect.RgbMatrix
import androidx.media3.common.util.UnstableApi

@UnstableApi
class GlitchColorEffect(private val analysis: GlitchSyncAnalyzer.Analysis) : RgbMatrix {
    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray {
        val matrix = FloatArray(16)
        for (i in 0..3) matrix[i * 5] = 1f
        val index = (presentationTimeUs.coerceAtLeast(0) * analysis.framesPerSecond / 1000000L).toInt()
        val plan = analysis.frames.getOrNull(index) ?: return matrix
        if (GlitchSyncAnalyzer.Distortion.RGB_SHIFT !in plan.effects) return matrix
        val amount = plan.strength * 0.65f
        matrix[0] = 1f - amount
        matrix[5] = 1f - amount
        matrix[10] = 1f - amount
        matrix[4] = amount
        matrix[9] = amount
        matrix[2] = amount
        return matrix
    }
}
