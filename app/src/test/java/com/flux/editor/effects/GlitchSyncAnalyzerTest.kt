package com.flux.editor.effects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class GlitchSyncAnalyzerTest {
    @Test
    fun silenceProducesNoDistortionAndKeepsFrameTiming() {
        val sampleRate = 48_000
        val samples = FloatArray(sampleRate * 2)
        val result = GlitchSyncAnalyzer(framesPerSecond = 30).analyze(samples, sampleRate)

        assertEquals(60, result.frames.size)
        assertTrue(result.frames.all { it.effects.isEmpty() && it.strength == 0f })
        assertEquals(30, result.framesPerSecond)
    }

    @Test
    fun analysisIsDeterministicAndStrengthIsBounded() {
        val sampleRate = 48_000
        val samples = FloatArray(sampleRate) { index ->
            (0.65 * sin(2.0 * PI * 90.0 * index / sampleRate) +
                0.18 * sin(2.0 * PI * 4200.0 * index / sampleRate)).toFloat()
        }
        val analyzer = GlitchSyncAnalyzer(framesPerSecond = 30, intensity = 0.8f)
        val first = analyzer.analyze(samples, sampleRate)
        val second = analyzer.analyze(samples, sampleRate)

        assertEquals(30, first.frames.size)
        assertEquals(first.frames, second.frames)
        assertTrue(first.frames.all { it.strength in 0f..1f })
        assertTrue(first.frames.all { it.frameIndex in 0 until 30 })
    }

    @Test
    fun emptyAudioReturnsEmptyPlan() {
        val result = GlitchSyncAnalyzer().analyze(floatArrayOf(), 44_100)
        assertTrue(result.frames.isEmpty())
    }
}
