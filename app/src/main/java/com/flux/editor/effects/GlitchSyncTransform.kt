package com.flux.editor.effects

import android.graphics.Matrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MatrixTransformation
import kotlin.math.sin

/**
 * Time-locked geometric GlitchSync pass.
 *
 * Uses Media3's vertex transform stage, so the distortion is rendered by the
 * same GPU pipeline in ExoPlayer preview and Transformer export.
 */
@UnstableApi
class GlitchSyncTransform(
    private val analysis: GlitchSyncAnalyzer.Analysis
) : MatrixTransformation {
    override fun getMatrix(presentationTimeUs: Long): Matrix {
        val frame = (presentationTimeUs.coerceAtLeast(0L) *
            analysis.framesPerSecond / 1_000_000L).toInt()
        val plan = analysis.frames.getOrNull(frame)
        val matrix = Matrix()
        if (plan == null || plan.effects.isEmpty() || plan.strength <= 0f) return matrix

        val strength = plan.strength.coerceIn(0f, 1f)
        val shuffle = GlitchSyncAnalyzer.Distortion.FRAME_SHUFFLE in plan.effects
        val blocks = GlitchSyncAnalyzer.Distortion.BLOCK_GLITCH in plan.effects
        val pixelate = GlitchSyncAnalyzer.Distortion.PIXELATE in plan.effects

        // Deterministic per-frame impulses: preview and export always match.
        val seed = (frame * 1103515245L + 12345L).toInt()
        val noiseX = (((seed ushr 8) and 1023) / 511.5f - 1f)
        val noiseY = (((seed ushr 19) and 1023) / 511.5f - 1f)
        val pulse = if (shuffle) 1f else 0.35f
        val translateX = noiseX * strength * 0.075f * pulse
        val translateY = noiseY * strength * 0.025f * pulse
        val shear = if (blocks) sin(frame * 2.17f) * strength * 0.12f else 0f
        val scale = 1f + if (pixelate) strength * 0.035f else strength * 0.012f

        matrix.setValues(floatArrayOf(
            scale, shear, translateX,
            -shear * 0.18f, scale, translateY,
            0f, 0f, 1f
        ))
        return matrix
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        analysis.frames.none { it.effects.isNotEmpty() && it.strength > 0f }
}
