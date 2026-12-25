package app.flux.bugs1212

import app.flux.media.MAX_MODEL_BYTES
import app.flux.media.MODEL_WORK_LIMIT
import app.flux.media.modelByteLimit
import app.flux.media.modelWorkLimit
import org.junit.Assert.assertEquals
import org.junit.Test

class AS3Test {
    @Test fun modelLimitsFollowFreeMemory() {
        assertEquals(MODEL_WORK_LIMIT, modelWorkLimit(64L shl 30))
        assertEquals(MAX_MODEL_BYTES, modelByteLimit(64L shl 30))
        assertEquals((960L shl 20) / 96, modelWorkLimit(960L shl 20))
        assertEquals(240L shl 20, modelByteLimit(960L shl 20))
    }

    @Test fun modelLimitsKeepAFloorWhenMemoryReadsLow() {
        assertEquals(1_000_000L, modelWorkLimit(0))
        assertEquals(16L shl 20, modelByteLimit(-1))
    }
}
