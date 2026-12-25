package app.flux.ui.editor

import kotlin.math.roundToLong

internal object SmartTimelinePlanner {
    fun durationMs(command: String): Long? {
        val matches = Regex("""(?<![\\d.])[-+]?\\d+(?:[.,]\\d+)?(?![\\d.])""")
            .findAll(command.trim())
            .toList()
        if (matches.size != 1) return null
        val seconds = matches.single().value.replace(',', '.').toDoubleOrNull() ?: return null
        if (!seconds.isFinite() || seconds <= 0.0 || seconds > 60.0) return null
        return (seconds * 1000.0).roundToLong().coerceAtLeast(1L)
    }

    data class Placement(
        val layerId: Long,
        val laneIndex: Int,
        val startFrame: Int,
        val endFrame: Int,
    )

    data class Plan(
        val fps: Int,
        val framesPerLayer: Int,
        val placements: List<Placement>,
    ) {
        val totalFrames: Long get() = framesPerLayer.toLong() * placements.size
        val totalDurationMs: Long
            get() = if (fps <= 0) 0L else (totalFrames * 1000L + fps / 2L) / fps
    }

    fun sequential(
        layerIds: List<Long>,
        fps: Int,
        durationMs: Long,
        firstFrame: Int = 0,
    ): Plan {
        require(fps > 0) { "fps must be positive" }
        require(durationMs > 0L) { "duration must be positive" }
        require(firstFrame >= 0) { "firstFrame must not be negative" }
        require(layerIds.distinct().size == layerIds.size) { "layer ids must be unique" }
        require(durationMs <= (Long.MAX_VALUE - 500L) / fps) { "duration is too large" }

        val framesLong = ((durationMs * fps + 500L) / 1000L).coerceAtLeast(1L)
        require(framesLong <= Int.MAX_VALUE.toLong()) { "duration is too large" }
        require(
            layerIds.size.toLong() <=
                (Int.MAX_VALUE.toLong() - firstFrame.toLong() + 1L) / framesLong
        ) { "timeline is too long" }

        val frames = framesLong.toInt()
        val placements = layerIds.mapIndexed { index, id ->
            val start = firstFrame.toLong() + index.toLong() * frames
            val end = start + frames - 1L
            Placement(id, index, start.toInt(), end.toInt())
        }
        return Plan(fps, frames, placements)
    }
}
