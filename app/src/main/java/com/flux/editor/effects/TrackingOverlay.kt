package com.flux.editor.effects

import android.content.Context
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import androidx.media3.effect.BitmapOverlay
import androidx.media3.common.util.UnstableApi
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

@UnstableApi
class TrackingOverlay(private val frames: List<TrackingBoxesTracker.OverlayFrame>, private val width: Int, private val height: Int) : BitmapOverlay() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 2f; textSize = 14f }
    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frame = frames.getOrNull((presentationTimeUs.coerceAtLeast(0) / 100000L).toInt()) ?: return bitmap
        val canvas = Canvas(bitmap)
        frame.connectors.forEach { (a,b) -> canvas.drawLine(a.x.toFloat(), a.y.toFloat(), b.x.toFloat(), b.y.toFloat(), paint) }
        frame.boxes.forEach { box ->
            val r = box.rect
            paint.style = Paint.Style.STROKE
            canvas.drawRect(r.x.toFloat(), r.y.toFloat(), (r.x+r.width).toFloat(), (r.y+r.height).toFloat(), paint)
            paint.style = Paint.Style.FILL
            canvas.drawText(box.label, r.x.toFloat(), (r.y-4).coerceAtLeast(14).toFloat(), paint)
        }
        return bitmap
    }
    companion object {
        fun analyze(context: Context, uri: Uri): TrackingOverlay {
            check(OpenCVLoader.initLocal()) { "OpenCV initialization failed" }
            val retriever = MediaMetadataRetriever()
            val tracker = TrackingBoxesTracker(redetectEveryFrames = 10, boxSizePx = 25)
            val rgba = Mat()
            val gray = Mat()
            try {
                retriever.setDataSource(context, uri)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
                val first = retriever.getFrameAtTime(0) ?: error("No video frame")
                val scale = 480f / maxOf(first.width, first.height)
                val w = (first.width * scale).toInt().coerceAtLeast(1)
                val h = (first.height * scale).toInt().coerceAtLeast(1)
                first.recycle()
                val frames = ArrayList<TrackingBoxesTracker.OverlayFrame>()
                for (ms in 0L until duration step 100L) {
                    val frame = retriever.getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST) ?: continue
                    val scaled = Bitmap.createScaledBitmap(frame, w, h, true)
                    Utils.bitmapToMat(scaled, rgba)
                    Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
                    frames.add(tracker.process(gray, 10f))
                    if (scaled !== frame) scaled.recycle()
                    frame.recycle()
                }
                return TrackingOverlay(frames, w, h)
            } finally { tracker.close(); rgba.release(); gray.release(); retriever.release() }
        }
    }
}
