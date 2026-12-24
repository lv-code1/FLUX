package com.flux.editor.effects

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import org.opencv.video.Video
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Stateful Lucas–Kanade point tracker for the FLUX Tracking Boxes overlay.
 * Pass consecutive single-channel 8-bit frames in display order.
 * Call close() when the clip/effect instance is discarded.
 */
class TrackingBoxesTracker(
    private val maxTrackers: Int = 15,
    private val boxSizePx: Int = 50,
    private val redetectEveryFrames: Int = 30,
    private val minLifeSeconds: Float = 1f,
    private val maxLifeSeconds: Float = 3f,
    private val randomSeed: Int = 7
) {
    data class Box(val id: Int, val rect: Rect, val label: String)
    data class OverlayFrame(val boxes: List<Box>, val connectors: List<Pair<Point, Point>>)

    private data class Track(
        val id: Int,
        var point: Point,
        val bornAt: Int,
        val lifeFrames: Int,
        val label: String
    )

    private val labels = listOf("HELP", "ME", "PLEASE", "HELP", "?")
    private val random = Random(randomSeed)
    private val tracks = mutableListOf<Track>()
    private var previousGray: Mat? = null
    private var frameIndex = 0
    private var nextId = 1

    @Synchronized
    fun process(gray8: Mat, fps: Float): OverlayFrame {
        require(!gray8.empty() && gray8.type() == CvType.CV_8UC1) {
            "TrackingBoxesTracker expects a non-empty CV_8UC1 grayscale frame"
        }
        val safeFps = fps.coerceAtLeast(1f)
        val old = previousGray
        if (old != null && tracks.isNotEmpty()) trackPoints(old, gray8)

        tracks.removeAll { frameIndex - it.bornAt >= it.lifeFrames }
        if (frameIndex % redetectEveryFrames.coerceAtLeast(1) == 0 || tracks.isEmpty()) {
            detectNewPoints(gray8, safeFps)
        }

        val boxes = tracks.map { track ->
            val half = boxSizePx / 2
            Box(
                track.id,
                Rect(
                    (track.point.x - half).roundToInt().coerceIn(0, (gray8.cols() - boxSizePx).coerceAtLeast(0)),
                    (track.point.y - half).roundToInt().coerceIn(0, (gray8.rows() - boxSizePx).coerceAtLeast(0)),
                    boxSizePx.coerceAtMost(gray8.cols()),
                    boxSizePx.coerceAtMost(gray8.rows())
                ),
                track.label
            )
        }
        val connectors = mutableListOf<Pair<Point, Point>>()
        if (boxes.size > 1) {
            val shuffled = boxes.shuffled(random)
            for (i in 0 until shuffled.size - 1 step 2) {
                val a = shuffled[i].rect
                val b = shuffled[i + 1].rect
                connectors += Point(a.x + a.width / 2.0, a.y + a.height / 2.0) to
                    Point(b.x + b.width / 2.0, b.y + b.height / 2.0)
            }
        }
        previousGray?.release()
        previousGray = gray8.clone()
        frameIndex++
        return OverlayFrame(boxes, connectors)
    }

    private fun trackPoints(previous: Mat, current: Mat) {
        if (tracks.isEmpty()) return
        val from = MatOfPoint2f(*tracks.map { it.point }.toTypedArray())
        val to = MatOfPoint2f()
        val status = Mat()
        val errors = Mat()
        try {
            Video.calcOpticalFlowPyrLK(previous, current, from, to, status, errors)
            val next = to.toArray()
            val flags = ByteArray(status.rows() * status.cols())
            if (flags.isNotEmpty()) status.get(0, 0, flags)
            val surviving = mutableListOf<Track>()
            tracks.forEachIndexed { index, track ->
                if (index < next.size && index < flags.size && flags[index].toInt() != 0) {
                    track.point = next[index]
                    if (track.point.x >= 0 && track.point.y >= 0 &&
                        track.point.x < current.cols() && track.point.y < current.rows()
                    ) surviving += track
                }
            }
            tracks.clear()
            tracks.addAll(surviving)
        } finally {
            from.release(); to.release(); status.release(); errors.release()
        }
    }

    private fun detectNewPoints(gray: Mat, fps: Float) {
        val slots = (maxTrackers - tracks.size).coerceAtLeast(0)
        if (slots == 0) return
        val mask = Mat(gray.rows(), gray.cols(), CvType.CV_8UC1, Scalar(255.0))
        try {
            tracks.forEach { track ->
                val x = track.point.x.roundToInt()
                val y = track.point.y.roundToInt()
                Imgproc.rectangle(
                    mask,
                    Point((x - boxSizePx).coerceAtLeast(0).toDouble(), (y - boxSizePx).coerceAtLeast(0).toDouble()),
                    Point((x + boxSizePx).coerceAtMost(gray.cols() - 1).toDouble(), (y + boxSizePx).coerceAtMost(gray.rows() - 1).toDouble()),
                    Scalar(0.0), -1
                )
            }
            val corners = MatOfPoint()
            try {
                Imgproc.goodFeaturesToTrack(gray, corners, slots, 0.3, 8.0, mask, 7)
                corners.toArray().forEach { p ->
                    if (tracks.size < maxTrackers) {
                        val life = (minLifeSeconds + random.nextFloat() *
                            (maxLifeSeconds - minLifeSeconds).coerceAtLeast(0f)) * fps
                        tracks += Track(nextId++, p, frameIndex, life.roundToInt().coerceAtLeast(1), labels.random(random))
                    }
                }
            } finally { corners.release() }
        } finally { mask.release() }
    }

    @Synchronized
    fun reset() {
        tracks.clear()
        previousGray?.release()
        previousGray = null
        frameIndex = 0
        nextId = 1
    }

    @Synchronized
    fun close() = reset()
}
