package com.flux.editor.effects

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect

/**
 * GPU GlitchSync pass driven by the editor's precomputed audio analysis.
 * Spatial RGB separation, scan slices, pixel blocks and macro-block corruption
 * are rendered in one shader pass. Temporal frame re-ordering remains separate.
 */
@UnstableApi
class GlitchSyncGlEffect(
    private val analysis: GlitchSyncAnalyzer.Analysis
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): BaseGlShaderProgram =
        Program(useHdr, analysis)

    private class Program(
        useHdr: Boolean,
        private val analysis: GlitchSyncAnalyzer.Analysis
    ) : BaseGlShaderProgram(useHdr, 1) {
        private val glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
            setBufferAttribute(
                "aPosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        }

        override fun configure(inputWidth: Int, inputHeight: Int): Size =
            Size(inputWidth, inputHeight)

        override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
            val frameIndex = (presentationTimeUs.coerceAtLeast(0L) *
                analysis.framesPerSecond / 1_000_000L).toInt()
            val plan = analysis.frames.getOrNull(frameIndex)
            val effects = plan?.effects.orEmpty()
            val strength = plan?.strength?.coerceIn(0f, 1f) ?: 0f

            val rgb = if (GlitchSyncAnalyzer.Distortion.RGB_SHIFT in effects) 1f else 0f
            val pixel = if (GlitchSyncAnalyzer.Distortion.PIXELATE in effects) 1f else 0f
            val blocks = if (GlitchSyncAnalyzer.Distortion.BLOCK_GLITCH in effects) 1f else 0f
            val slices = if (
                GlitchSyncAnalyzer.Distortion.FRAME_SHUFFLE in effects ||
                GlitchSyncAnalyzer.Distortion.BLOCK_GLITCH in effects
            ) 1f else 0f

            try {
                glProgram.use()
                glProgram.setSamplerTexIdUniform("uTexture", inputTexId, 0)
                glProgram.setFloatUniform("uStrength", strength)
                glProgram.setFloatUniform("uSeed", (frameIndex % 997).toFloat())
                glProgram.setFloatUniform("uSlices", slices)
                glProgram.setFloatUniform("uRgb", rgb)
                glProgram.setFloatUniform("uPixel", pixel)
                glProgram.setFloatUniform("uBlocks", blocks)
                glProgram.bindAttributesAndUniforms()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            } catch (e: GlUtil.GlException) {
                throw VideoFrameProcessingException(e, presentationTimeUs)
            }
        }

        override fun release() {
            super.release()
            glProgram.delete()
        }
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        analysis.frames.none { it.effects.isNotEmpty() && it.strength > 0f }

    private companion object {
        const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            varying vec2 vUv;
            void main() {
                gl_Position = aPosition;
                vUv = aPosition.xy * 0.5 + 0.5;
            }
        """

        const val FRAGMENT_SHADER = """
            precision highp float;
            varying vec2 vUv;
            uniform sampler2D uTexture;
            uniform float uStrength;
            uniform float uSeed;
            uniform float uSlices;
            uniform float uRgb;
            uniform float uPixel;
            uniform float uBlocks;

            float hash21(vec2 p) {
                return fract(sin(dot(p + uSeed * 0.137,
                    vec2(12.9898, 78.233))) * 43758.5453);
            }

            void main() {
                vec2 uv = vUv;
                float k = clamp(uStrength, 0.0, 1.0);
                if (k <= 0.001) {
                    gl_FragColor = texture2D(uTexture, uv);
                    return;
                }
                if (uSlices > 0.5) {
                    float band = floor(uv.y * mix(9.0, 34.0, hash21(vec2(3.0, 1.0))));
                    float offset = (hash21(vec2(band, 2.0)) - 0.5) *
                        0.12 * k * step(0.52, hash21(vec2(band, 7.0)));
                    uv.x += offset;
                }
                if (uPixel > 0.5 && hash21(vec2(4.0, 0.0)) < 0.72 * k) {
                    vec2 grid = vec2(mix(72.0, 18.0, k), mix(54.0, 14.0, k));
                    uv = (floor(uv * grid) + 0.5) / grid;
                }
                vec2 cell = floor(vUv * vec2(14.0, 10.0));
                if (uBlocks > 0.5 && hash21(cell) < 0.16 * k) {
                    uv += (vec2(hash21(cell + 3.0), hash21(cell + 5.0)) - 0.5) * 0.28 * k;
                }
                uv = clamp(uv, vec2(0.001), vec2(0.999));
                vec2 rgbOffset = vec2(0.035, 0.004) * k * uRgb;
                vec3 color = vec3(
                    texture2D(uTexture, clamp(uv + rgbOffset, 0.001, 0.999)).r,
                    texture2D(uTexture, uv).g,
                    texture2D(uTexture, clamp(uv - rgbOffset, 0.001, 0.999)).b
                );
                float flash = hash21(vec2(9.0, 4.0));
                if (flash < 0.08 * k) {
                    color = vec3(color.r * 1.8, color.g * 0.35, color.b * 1.7);
                }
                vec2 tile = floor(vUv * vec2(18.0, 20.0));
                if (uBlocks > 0.5 && hash21(tile + 11.0) < 0.035 * k) {
                    color = vec3(step(0.5, hash21(tile + 17.0)));
                }
                gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
            }
        """
    }
}
