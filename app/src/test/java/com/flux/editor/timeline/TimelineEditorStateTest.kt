package com.flux.editor.timeline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEditorStateTest {
    private fun clip() = TimelineClip(
        id = "clip-1",
        sourceUri = "content://video/1",
        track = TrackKind.VIDEO,
        timelineStartMs = 0L,
        durationMs = 10_000L
    )

    @Test
    fun splitCreatesTwoAdjacentClipsAndUndoRestoresOriginal() {
        val state = TimelineEditorState(listOf(clip()))
        assertEquals(EditResult.APPLIED, state.split("clip-1", 4_000L))
        assertEquals(2, state.clips().size)
        assertEquals(4_000L, state.clips()[0].durationMs)
        assertEquals(4_000L, state.clips()[1].timelineStartMs)
        assertEquals(6_000L, state.clips()[1].durationMs)
        assertTrue(state.undo())
        assertEquals(listOf(clip()), state.clips())
    }

    @Test
    fun trimStartAdvancesSourceAndPreservesTimelineEnd() {
        val state = TimelineEditorState(listOf(clip()))
        assertEquals(EditResult.APPLIED, state.trimStart("clip-1", 2_500L))
        val trimmed = state.clips().single()
        assertEquals(2_500L, trimmed.timelineStartMs)
        assertEquals(2_500L, trimmed.sourceStartMs)
        assertEquals(7_500L, trimmed.durationMs)
        assertEquals(10_000L, trimmed.timelineEndMs)
    }

    @Test
    fun undoRedoRestoresMove() {
        val state = TimelineEditorState(listOf(clip()))
        assertEquals(EditResult.APPLIED, state.move("clip-1", 3_000L, TrackKind.OVERLAY))
        assertEquals(3_000L, state.clips().single().timelineStartMs)
        assertTrue(state.undo())
        assertEquals(0L, state.clips().single().timelineStartMs)
        assertTrue(state.redo())
        assertEquals(TrackKind.OVERLAY, state.clips().single().track)
        assertEquals(3_000L, state.clips().single().timelineStartMs)
    }

    @Test
    fun splitOutsideClipDoesNothingAndDoesNotPolluteHistory() {
        val state = TimelineEditorState(listOf(clip()))
        assertEquals(EditResult.NOTHING_TO_DO, state.split("clip-1", 10_000L))
        assertFalse(state.canUndo)
    }
}
