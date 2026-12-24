package com.flux.editor.effects

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Offline music analysis for GlitchSync.
 *
 * Feed decoded mono PCM (Float samples in [-1, 1]) before rendering. The returned
 * immutable frame plan is indexed by output video frame, so playback speed does
 * not affect the audio-to-effect timing.
 */
class GlitchSyncAnalyzer(
    private val framesPerSecond: Int = 30,
    private val intensity: Float = 0.75f,
    private val sensitivity: Float = 1.0f,
    private val triggerFrequency: Float = 1.0f
) {
    enum class Distortion { FRAME_SHUFFLE, RGB_SHIFT, PIXELATE, BLOCK_GLITCH }

    data class FramePlan(
        val frameIndex: Int,
        val effects: Set<Distortion>,
        /** 0..1 normalized strength for the renderer. */
        val strength: Float,
        /** Suggested displacement in frames; zero when frame shuffle is inactive. */
        val frameOffset: Int,
        /** Suggested pixel block size; 1 means no pixelation. */
        val pixelBlockSize: Int
    )

    data class Analysis(
        val sampleRate: Int,
        val framesPerSecond: Int,
        val frames: List<FramePlan>
    )

    private data class Features(val rms: Float, val bass: Float, val high: Float)

    fun analyze(pcmMono: FloatArray, sampleRate: Int): Analysis {
        require(sampleRate > 0)
        require(framesPerSecond > 0)
        if (pcmMono.isEmpty()) return Analysis(sampleRate, framesPerSecond, emptyList())

        val samplesPerFrame = max(1, sampleRate / framesPerSecond)
        val featureList = ArrayList<Features>()
        var cursor = 0
        while (cursor < pcmMono.size) {
            val end = minOf(cursor + samplesPerFrame, pcmMono.size)
            val slice = pcmMono.copyOfRange(cursor, end)
            featureList += Features(
                rms = rms(slice),
                bass = goertzelBand(slice, sampleRate, 45f, 160f),
                high = goertzelBand(slice, sampleRate, 2500f, 9000f)
            )
            cursor = end
        }

        val rmsValues = featureList.map { it.rms }
        val baseline = percentile(rmsValues, 0.55f).coerceAtLeast(0.015f)
        val peak = percentile(rmsValues, 0.92f).coerceAtLeast(baseline)
        val plans = featureList.mapIndexed { index, f ->
            val level = ((f.rms / peak) * sensitivity).coerceIn(0f, 1.5f)
            val bassRatio = f.bass / (f.rms + 0.0001f)
            val highRatio = f.high / (f.rms + 0.0001f)
            val rise = if (index == 0) 0f else
                (f.rms - featureList[index - 1].rms).coerceAtLeast(0f) / peak
            val effects = linkedSetOf<Distortion>()

            // Quiet passages deliberately remain clean.
            if (f.rms > baseline * 0.72f && level > 0.10f) {
                if (bassRatio > 0.34f && level > 0.38f) effects += Distortion.FRAME_SHUFFLE
                if (highRatio > 0.20f && level > 0.22f) effects += Distortion.RGB_SHIFT
                if (level > 0.50f || rise > 0.18f) effects += Distortion.BLOCK_GLITCH
                if (level > 0.28f || rise > 0.10f) effects += Distortion.PIXELATE
            }

            val gate = triggerFrequency.coerceIn(0.25f, 2f)
            val strength = (level * intensity * gate).coerceIn(0f, 1f)
            val active = if (strength < 0.06f) emptySet() else effects
            FramePlan(
                frameIndex = index,
                effects = active,
                strength = if (active.isEmpty()) 0f else strength,
                frameOffset = if (Distortion.FRAME_SHUFFLE in active)
                    (1 + (strength * 5f).toInt()) else 0,
                pixelBlockSize = if (Distortion.PIXELATE in active)
                    (2 + (strength * 22f).toInt()).coerceIn(2, 24) else 1
            )
        }
        return Analysis(sampleRate, framesPerSecond, plans)
    }

    private fun rms(samples: FloatArray): Float {
        if (samples.isEmpty()) return 0f
        var sum = 0.0
        samples.forEach { sum += it.toDouble() * it.toDouble() }
        return sqrt(sum / samples.size).toFloat()
    }

    /** Root-mean-square Goertzel energy across logarithmically spaced bins in a band. */
    private fun goertzelBand(samples: FloatArray, sampleRate: Int, lowHz: Float, highHz: Float): Float {
        if (samples.size < 8) return 0f
        val nyquist = sampleRate / 2f
        val low = lowHz.coerceAtLeast(1f)
        val high = highHz.coerceAtMost(nyquist * 0.95f)
        if (high <= low) return 0f
        val bins = 6
        var energy = 0.0
        for (i in 0 until bins) {
            val fraction = i.toFloat() / (bins - 1)
            val frequency = low * (high / low).pow(fraction)
            val omega = 2.0 * PI * frequency / sampleRate
            val coeff = 2.0 * cos(omega)
            var q1 = 0.0
            var q2 = 0.0
            samples.forEach { sample ->
                val q0 = sample.toDouble() + coeff * q1 - q2
                q2 = q1
                q1 = q0
            }
            val power = (q1 * q1 + q2 * q2 - coeff * q1 * q2).coerceAtLeast(0.0)
            energy += power / (samples.size.toDouble() * samples.size)
        }
        return sqrt(energy / bins).toFloat()
    }

    private fun percentile(values: List<Float>, p: Float): Float {
        if (values.isEmpty()) return 0f
        val sorted = values.sorted()
        return sorted[((sorted.lastIndex * p).toInt()).coerceIn(0, sorted.lastIndex)]
    }

    private fun Float.pow(power: Float): Float =
        kotlin.math.exp(kotlin.math.ln(this) * power)
}
