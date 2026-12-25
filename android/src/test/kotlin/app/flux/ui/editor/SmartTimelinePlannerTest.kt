package app.flux.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartTimelinePlannerTest {
    @Test fun hundredMillisecondsSnapToThreeFramesAtThirtyFps() {
        val plan = SmartTimelinePlanner.sequential(listOf(11L, 22L, 33L), fps = 30, durationMs = 100L)

        assertEquals(3, plan.framesPerLayer)
        assertEquals(listOf(0 to 2, 3 to 5, 6 to 8), plan.placements.map { it.startFrame to it.endFrame })
        assertEquals(listOf(0, 1, 2), plan.placements.map { it.laneIndex })
        assertEquals(300L, plan.totalDurationMs)
    }

    @Test fun requestedDurationSnapsToNearestFrameAtTwentyFourFps() {
        val plan = SmartTimelinePlanner.sequential(listOf(5L), fps = 24, durationMs = 100L)

        assertEquals(2, plan.framesPerLayer)
        assertEquals(83L, plan.totalDurationMs)
    }

    @Test fun noLayersProducesAnEmptyPlan() {
        val plan = SmartTimelinePlanner.sequential(emptyList(), fps = 30, durationMs = 100L)

        assertEquals(emptyList<Any>(), plan.placements)
        assertEquals(0L, plan.totalDurationMs)
    }

    @Test fun invalidInputAndDuplicateIdsAreRejected() {
        assertIllegalArgument {
            SmartTimelinePlanner.sequential(listOf(1L), fps = 0, durationMs = 100L)
        }
        assertIllegalArgument {
            SmartTimelinePlanner.sequential(listOf(1L, 1L), fps = 30, durationMs = 100L)
        }
    }

    private fun assertIllegalArgument(block: () -> Unit) {
        var thrown = false
        try {
            block()
        } catch (_: IllegalArgumentException) {
            thrown = true
        }
        assertTrue("Expected IllegalArgumentException", thrown)
    }
}
