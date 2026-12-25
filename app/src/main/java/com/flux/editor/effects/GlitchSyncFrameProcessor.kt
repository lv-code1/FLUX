package com.flux.editor.effects

import android.graphics.Bitmap
import kotlin.random.Random

/**
 * CPU reference renderer for GlitchSync. Apply to decoded video frames in
 * frame-index order using the precomputed GlitchSyncAnalyzer.FramePlan.
 * A production export path can move these same operations to the GPU.
 */
object GlitchSyncFrameProcessor {
    fun process(
        input: Bitmap,
        plan: GlitchSyncAnalyzer.FramePlan,
        recentFrames: List<Bitmap> = emptyList()
    ): Bitmap {
        if (plan.effects.isEmpty()) return input.copy(Bitmap.Config.ARGB_8888, true)

        val seed = plan.frameIndex.toLong() * 1103515245L + 12345L
        val random = Random(seed)
        var current = if (GlitchSyncAnalyzer.Distortion.FRAME_SHUFFLE in plan.effects &&
            recentFrames.isNotEmpty()
        ) {
            val sourceIndex = (recentFrames.lastIndex - plan.frameOffset.coerceAtMost(recentFrames.lastIndex))
                .coerceAtLeast(0)
            recentFrames[sourceIndex].copy(Bitmap.Config.ARGB_8888, true)
        } else input.copy(Bitmap.Config.ARGB_8888, true)

        if (GlitchSyncAnalyzer.Distortion.PIXELATE in plan.effects) {
            val block = plan.pixelBlockSize.coerceAtLeast(2)
            val smallW = (current.width / block).coerceAtLeast(1)
            val smallH = (current.height / block).coerceAtLeast(1)
            val small = Bitmap.createScaledBitmap(current, smallW, smallH, false)
            val enlarged = Bitmap.createScaledBitmap(small, current.width, current.height, false)
            if (small !== current) small.recycle()
            current.recycle()
            current = enlarged
        }

        val width = current.width
        val height = current.height
        val pixels = IntArray(width * height)
        current.getPixels(pixels, 0, width, 0, 0, width, height)

        if (GlitchSyncAnalyzer.Distortion.RGB_SHIFT in plan.effects) {
            val original = pixels.copyOf()
            val shift = (1 + plan.strength * 10f).toInt().coerceIn(1, 12)
            for (y in 0 until height) {
                val row = y * width
                for (x in 0 until width) {
                    val left = original[row + (x - shift).coerceAtLeast(0)]
                    val right = original[row + (x + shift).coerceAtMost(width - 1)]
                    val center = original[row + x]
                    pixels[row + x] = (center and 0xFF00FF00.toInt()) or
                        (right and 0x00FF0000) or (left and 0x000000FF)
                }
            }
        }

        if (GlitchSyncAnalyzer.Distortion.BLOCK_GLITCH in plan.effects) {
            val blockCount = (2 + plan.strength * 18f).toInt()
            repeat(blockCount) {
                if (width < 2 || height < 2) return@repeat
                val minBlockW = minOf(width, 4)
                val maxBlockW = minOf(width, maxOf(minBlockW, width / 3))
                val blockW = if (maxBlockW <= minBlockW) minBlockW else random.nextInt(minBlockW, maxBlockW + 1)
                val minBlockH = minOf(height, 2)
                val maxBlockH = minOf(height, maxOf(minBlockH, height / 12))
                val blockH = if (maxBlockH <= minBlockH) minBlockH else random.nextInt(minBlockH, maxBlockH + 1)
                val x = random.nextInt((width - blockW + 1).coerceAtLeast(1))
                val y = random.nextInt((height - blockH + 1).coerceAtLeast(1))
                val shiftLimit = (width / 8).coerceAtLeast(1)
                val shift = random.nextInt(-shiftLimit, shiftLimit + 1)
                val sourcePixels = pixels.copyOf()
                for (dy in 0 until blockH) {
                    val row = (y + dy) * width
                    for (dx in 0 until blockW) {
                        val targetX = x + dx
                        val sourceX = (targetX + shift).coerceIn(0, width - 1)
                        pixels[row + targetX] = sourcePixels[row + sourceX]
                    }
                }
            }
        }

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        current.recycle()
        return output
    }
}
