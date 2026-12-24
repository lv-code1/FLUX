package com.flux.editor.timeline

import java.util.UUID

enum class TrackKind { VIDEO, OVERLAY, TEXT, AUDIO }

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val sourceUri: String,
    val track: TrackKind,
    val timelineStartMs: Long,
    val sourceStartMs: Long = 0L,
    val durationMs: Long,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val opacity: Float = 1f,
    val rotationDegrees: Float = 0f,
    val scale: Float = 1f
) {
    init {
        require(sourceUri.isNotBlank())
        require(timelineStartMs >= 0L && sourceStartMs >= 0L && durationMs > 0L)
        require(speed in 0.1f..8f && volume in 0f..2f && opacity in 0f..1f && scale in 0.1f..8f)
    }

    val timelineEndMs: Long get() = timelineStartMs + durationMs
}

data class TimelineSnapshot(val clips: List<TimelineClip>, val playheadMs: Long)

enum class EditResult { APPLIED, NOTHING_TO_DO }

/**
 * Immutable timeline editing core with bounded undo/redo history.
 * All timeline positions are milliseconds and each track can overlap independently.
 */
class TimelineEditorState(
    initialClips: List<TimelineClip> = emptyList(),
    private val historyLimit: Int = 100
) {
    private val undoStack = ArrayDeque<TimelineSnapshot>()
    private val redoStack = ArrayDeque<TimelineSnapshot>()
    private var clips = initialClips.sortedWith(compareBy<TimelineClip> { it.timelineStartMs }.thenBy { it.track.ordinal })
    var playheadMs: Long = 0L
        private set

    fun clips(): List<TimelineClip> = clips.toList()
    fun snapshot() = TimelineSnapshot(clips(), playheadMs)
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val durationMs: Long get() = clips.maxOfOrNull { it.timelineEndMs } ?: 0L

    fun seek(positionMs: Long) {
        playheadMs = positionMs.coerceIn(0L, durationMs)
    }

    fun add(clip: TimelineClip): EditResult = mutate {
        require(clips.none { it.id == clip.id }) { "Clip id already exists" }
        clips = (clips + clip).sortedWith(compareBy<TimelineClip> { it.timelineStartMs }.thenBy { it.track.ordinal })
        playheadMs = clip.timelineStartMs
    }

    fun remove(clipId: String): EditResult = mutate {
        val next = clips.filterNot { it.id == clipId }
        if (next.size == clips.size) return EditResult.NOTHING_TO_DO
        clips = next
    }

    fun split(clipId: String, atTimelineMs: Long): EditResult = mutate {
        val clip = clips.firstOrNull { it.id == clipId } ?: return EditResult.NOTHING_TO_DO
        if (atTimelineMs <= clip.timelineStartMs || atTimelineMs >= clip.timelineEndMs) return EditResult.NOTHING_TO_DO
        val leftDuration = atTimelineMs - clip.timelineStartMs
        val rightDuration = clip.durationMs - leftDuration
        val left = clip.copy(durationMs = leftDuration)
        val right = clip.copy(
            id = UUID.randomUUID().toString(),
            timelineStartMs = atTimelineMs,
            sourceStartMs = clip.sourceStartMs + (leftDuration * clip.speed).toLong(),
            durationMs = rightDuration
        )
        clips = clips.filterNot { it.id == clipId } + left + right
        clips = clips.sortedWith(compareBy<TimelineClip> { it.timelineStartMs }.thenBy { it.track.ordinal })
        playheadMs = atTimelineMs
    }

    fun trimStart(clipId: String, newStartMs: Long): EditResult = mutate {
        val clip = clips.firstOrNull { it.id == clipId } ?: return EditResult.NOTHING_TO_DO
        val clamped = newStartMs.coerceIn(clip.timelineStartMs, clip.timelineEndMs - 1L)
        val delta = clamped - clip.timelineStartMs
        if (delta == 0L) return EditResult.NOTHING_TO_DO
        clips = clips.map {
            if (it.id == clipId) it.copy(
                timelineStartMs = clamped,
                sourceStartMs = it.sourceStartMs + (delta * it.speed).toLong(),
                durationMs = it.durationMs - delta
            ) else it
        }
    }

    fun trimEnd(clipId: String, newEndMs: Long): EditResult = mutate {
        val clip = clips.firstOrNull { it.id == clipId } ?: return EditResult.NOTHING_TO_DO
        val end = newEndMs.coerceIn(clip.timelineStartMs + 1L, clip.timelineEndMs)
        val duration = end - clip.timelineStartMs
        if (duration == clip.durationMs) return EditResult.NOTHING_TO_DO
        clips = clips.map { if (it.id == clipId) it.copy(durationMs = duration) else it }
    }

    fun move(clipId: String, newStartMs: Long, newTrack: TrackKind? = null): EditResult = mutate {
        val clip = clips.firstOrNull { it.id == clipId } ?: return EditResult.NOTHING_TO_DO
        val start = newStartMs.coerceAtLeast(0L)
        if (start == clip.timelineStartMs && (newTrack == null || newTrack == clip.track)) return EditResult.NOTHING_TO_DO
        clips = clips.map {
            if (it.id == clipId) it.copy(timelineStartMs = start, track = newTrack ?: it.track) else it
        }.sortedWith(compareBy<TimelineClip> { it.timelineStartMs }.thenBy { it.track.ordinal })
    }

    fun updateTransform(
        clipId: String,
        scale: Float? = null,
        rotationDegrees: Float? = null,
        opacity: Float? = null
    ): EditResult = mutate {
        val clip = clips.firstOrNull { it.id == clipId } ?: return EditResult.NOTHING_TO_DO
        clips = clips.map {
            if (it.id == clipId) it.copy(
                scale = scale?.coerceIn(0.1f, 8f) ?: it.scale,
                rotationDegrees = rotationDegrees ?: it.rotationDegrees,
                opacity = opacity?.coerceIn(0f, 1f) ?: it.opacity
            ) else it
        }
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        redoStack.addLast(snapshot())
        val previous = undoStack.removeLast()
        clips = previous.clips
        playheadMs = previous.playheadMs
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        undoStack.addLast(snapshot())
        val next = redoStack.removeLast()
        clips = next.clips
        playheadMs = next.playheadMs
        return true
    }

    private inline fun mutate(block: () -> Unit): EditResult {
        val before = snapshot()
        val beforeClips = clips
        val beforePlayhead = playheadMs
        val result = runCatching { block() }.getOrElse { throw it }
        if (clips == beforeClips && playheadMs == beforePlayhead) return EditResult.NOTHING_TO_DO
        undoStack.addLast(before)
        while (undoStack.size > historyLimit.coerceAtLeast(1)) undoStack.removeFirst()
        redoStack.clear()
        return EditResult.APPLIED
    }
}
