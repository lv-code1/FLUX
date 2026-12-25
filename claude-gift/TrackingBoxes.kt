package flux.effects

import android.graphics.*
import org.opencv.core.*
import org.opencv.core.Point
import org.opencv.imgproc.Imgproc
import org.opencv.video.Video
import kotlin.random.Random

data class TrackingStyle(val color: Int = Color.WHITE, val stroke: Float = 1f, val corners: Boolean = false,
    val lines: Boolean = true, val textSize: Float = 14f, val telemetry: Boolean = true)
data class Box(val id: Int, val label: String, val x: Float, val y: Float)
data class TrackFrame(val boxes: List<Box>, val links: List<Pair<Int, Int>>)

/** Порт main5.py. Кадры подавать по порядку; sensitivity 0..1 (0.78 ≈ qualityLevel 0.3). */
class BoxTracker(private val fps: Int, private val sensitivity: Float = .78f) {
    private class Obj(var p: Point, val born: Int, val life: Int) {
        val id = Random.nextInt(1000, 10000)
        val label = listOf("HELP", "ME", "PLEASE", "HELP", "?").random()
    }
    private var objects = listOf<Obj>()
    private var prev: Mat? = null
    private var frame = 0

    fun process(bitmap: Bitmap): TrackFrame {
        val rgba = Mat(); val gray = Mat()
        org.opencv.android.Utils.bitmapToMat(bitmap, rgba)
        Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
        rgba.release()
        objects = objects.filter { frame - it.born < it.life }

        val last = prev
        if (last != null && objects.isNotEmpty()) {
            val old = MatOfPoint2f(*objects.map { it.p }.toTypedArray())
            val new = MatOfPoint2f(); val status = MatOfByte(); val err = MatOfFloat()
            Video.calcOpticalFlowPyrLK(last, gray, old, new, status, err, Size(15.0, 15.0), 2,
                TermCriteria(TermCriteria.EPS or TermCriteria.COUNT, 10, .03))
            val ok = status.toArray(); val pts = new.toArray()
            objects = objects.filterIndexed { i, o -> (ok[i].toInt() == 1).also { if (it) o.p = pts[i] } }
            listOf(old, new, status, err).forEach { it.release() }
        }

        if (objects.size < 15 / 2 || frame % 30 == 0) {
            val mask = Mat(gray.size(), CvType.CV_8UC1, Scalar(255.0))
            objects.forEach { Imgproc.circle(mask, it.p, 15, Scalar(0.0), -1) }
            val found = MatOfPoint()
            val quality = (1.0 - sensitivity * .9).coerceIn(.05, 1.0)
            Imgproc.goodFeaturesToTrack(gray, found, 15, quality, 8.0, mask, 7)
            if (!found.empty()) objects = objects + found.toArray().take(15 - objects.size).map {
                Obj(it, frame, ((1f + Random.nextFloat() * 2f) * fps).toInt())
            }
            mask.release(); found.release()
        }
        last?.release(); prev = gray; frame++

        val boxes = objects.map { Box(it.id, it.label, it.p.x.toFloat(), it.p.y.toFloat()) }
        // как в оригинале: пары перемешиваются каждый кадр
        val links = boxes.indices.shuffled().chunked(2).filter { it.size == 2 }.map { it[0] to it[1] }
        return TrackFrame(boxes, links)
    }
    fun release() { prev?.release(); prev = null }
}

fun Canvas.drawTracking(f: TrackFrame, s: TrackingStyle, boxSize: Float = 50f) {
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = s.color; strokeWidth = s.stroke; style = Paint.Style.STROKE
    }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.color; textSize = s.textSize }
    val h = boxSize / 2
    f.boxes.forEach { b ->
        if (s.corners) {
            val c = boxSize / 4
            for (sx in listOf(-1, 1)) for (sy in listOf(-1, 1)) {
                val x = b.x + sx * h; val y = b.y + sy * h
                drawLine(x, y, x - sx * c, y, line); drawLine(x, y, x, y - sy * c, line)
            }
        } else drawRect(b.x - h, b.y - h, b.x + h, b.y + h, line)
        drawText(b.label, b.x - h, b.y - h - 5, text)
        if (s.telemetry) drawText("#${b.id} ${b.x.toInt()},${b.y.toInt()}", b.x - h, b.y + h + s.textSize, text)
    }
    if (s.lines) f.links.forEach { (a, b) ->
        drawLine(f.boxes[a].x, f.boxes[a].y, f.boxes[b].x, f.boxes[b].y, line)
    }
}
