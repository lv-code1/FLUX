package app.flux.ui.editor

/**
 * Pure planning stage. Does not mutate projects or media.
 * Times are expressed in milliseconds; the editor adapter must snap to frames.
 */
internal object SmartTimelinePlanner {
    data class Placement(
        val layerId: String,
        val track: Int,
        val startMs: Long,
        val durationMs: Long
    )

    fun sequential(
        layerIds: List<String>,
        durationMs: Long,
        startMs: Long = 0L,
        firstTrack: Int = 0
    ): List<Placement> {
        require(durationMs > 0 && startMs >= 0 && firstTrack >= 0)
        require(layerIds.distinct().size == layerIds.size)
        require(layerIds.size.toLong() <= (Long.MAX_VALUE - startMs) / durationMs)
        require(layerIds.size.toLong() <= Int.MAX_VALUE.toLong() - firstTrack + 1)
        return layerIds.mapIndexed { index, id ->
            Placement(id, firstTrack + index, startMs + index.toLong() * durationMs, durationMs)
        }
    }
}
