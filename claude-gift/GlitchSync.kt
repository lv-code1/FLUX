package flux.effects

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import flux.audio.AudioTimeline

data class GlitchParams(val threshold: Float = .35f, val intensity: Float = .8f, val band: Int = 0,
    val slice: Float = 1f, val rgb: Float = 1f, val pixel: Float = 1f, val block: Float = 1f)

class GlitchEffect(private val audio: AudioTimeline, private val params: () -> GlitchParams) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean) = Program(useHdr, audio, params)

    class Program(hdr: Boolean, private val audio: AudioTimeline, private val params: () -> GlitchParams) :
        BaseGlShaderProgram(hdr, 1) {
        private val gl = GlProgram(VERTEX, FRAGMENT).apply {
            setBufferAttribute("aPos", GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        }
        override fun configure(inputWidth: Int, inputHeight: Int) = Size(inputWidth, inputHeight)

        override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
            try {
                val p = params()
                val level = audio.level(presentationTimeUs, p.band)
                val k = ((level - p.threshold) / (1f - p.threshold).coerceAtLeast(.01f))
                    .coerceIn(0f, 1f) * p.intensity
                gl.use()
                gl.setSamplerTexIdUniform("uTex", inputTexId, 0)
                gl.setFloatUniform("uK", k)
                // узор меняется раз в 2 кадра при 30 fps, как рывки в референсе
                gl.setFloatUniform("uSeed", (presentationTimeUs / 66_667 % 997).toFloat())
                gl.setFloatUniform("uSlice", p.slice)
                gl.setFloatUniform("uRgb", p.rgb)
                gl.setFloatUniform("uPixel", p.pixel)
                gl.setFloatUniform("uBlock", p.block)
                gl.bindAttributesAndUniforms()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            } catch (e: GlUtil.GlException) {
                throw VideoFrameProcessingException(e, presentationTimeUs)
            }
        }
        override fun release() { super.release(); gl.delete() }
    }
}

// GLSL ES 1.00: работает и в ES 2.0, и в ES 3.0 контексте Media3
private const val VERTEX = """
attribute vec4 aPos;
varying vec2 vUv;
void main() { gl_Position = aPos; vUv = aPos.xy * 0.5 + 0.5; }
"""
private const val FRAGMENT = """
precision highp float;
varying vec2 vUv;
uniform sampler2D uTex;
uniform float uK, uSeed, uSlice, uRgb, uPixel, uBlock;
float h(vec2 p) { return fract(sin(dot(p + uSeed * 0.137, vec2(12.9898, 78.233))) * 43758.5453); }
float on(float n, float p) { return step(h(vec2(n, 7.0)), p); }
void main() {
  vec2 uv = vUv;
  if (uK <= 0.0) { gl_FragColor = texture2D(uTex, uv); return; }
  // 1. горизонтальные или вертикальные полосы
  if (on(1.0, 0.6 * uSlice)) {
    bool vert = on(2.0, 0.25) > 0.5;
    float band = floor((vert ? uv.x : uv.y) * mix(8.0, 30.0, h(vec2(3.0))));
    float s = (h(vec2(band, 1.0)) - 0.5) * 0.5 * uK * uSlice * step(0.5, h(vec2(band, 2.0)));
    if (vert) uv.y += s; else uv.x += s;
  }
  // 2. крупная мозаика, на весь кадр или пятнами
  if (on(4.0, 0.45 * uPixel * uK)) {
    vec2 grid = vec2(mix(64.0, 18.0, uK));
    grid.y *= 0.75;
    uv = (floor(uv * grid) + 0.5) / grid;
  }
  // 3. смещение макроблоков
  vec2 cell = floor(vUv * vec2(12.0, 9.0));
  if (h(cell) < 0.12 * uK * uBlock) uv += (vec2(h(cell + 3.0), h(cell + 5.0)) - 0.5) * 0.3;
  uv = fract(uv);
  // 4. расслоение RGB
  vec2 d = vec2(0.045, 0.008) * uK * uRgb;
  vec3 c = vec3(texture2D(uTex, uv + d).r, texture2D(uTex, uv).g, texture2D(uTex, uv - d).b);
  // цветовые удары из референса: пурпур (без зелёного) и светлая инверсия
  float mode = h(vec2(9.0));
  if (uK > 0.5 && mode < 0.15) c = vec3(c.r * 2.5, c.g * 0.1, c.b * 2.5);
  else if (uK > 0.6 && mode > 0.92) c = 1.0 - c * vec3(0.5, 0.8, 1.2);
  // чёрные и белые прямоугольники
  vec2 r = floor(vUv * vec2(16.0, 18.0));
  vec2 big = floor((r + vec2(h(vec2(r.y, 4.0)) * 3.0)) / vec2(2.0, 2.0));
  float q = h(big + 11.0);
  if (q < 0.035 * uK * uBlock) c = vec3(step(0.5, h(big + 17.0)));
  gl_FragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
"""
