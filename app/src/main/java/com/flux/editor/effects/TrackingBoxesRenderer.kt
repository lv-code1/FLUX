package com.flux.editor.effects

import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

/** Draws Tracking Boxes geometry into a BGR/RGB OpenCV frame before encoding. */
object TrackingBoxesRenderer {
    fun draw(frame: Mat, overlay: TrackingBoxesTracker.OverlayFrame): Mat {
        overlay.connectors.forEach { (a, b) ->
            Imgproc.line(frame, a, b, Scalar(255.0, 255.0, 255.0), 1, Imgproc.LINE_AA)
        }
        overlay.boxes.forEach { box ->
            val topLeft = Point(box.rect.x.toDouble(), box.rect.y.toDouble())
            val bottomRight = Point(
                (box.rect.x + box.rect.width).toDouble(),
                (box.rect.y + box.rect.height).toDouble()
            )
            Imgproc.rectangle(frame, topLeft, bottomRight, Scalar(255.0, 255.0, 255.0), 2, Imgproc.LINE_AA)
            Imgproc.putText(
                frame, box.label,
                Point(topLeft.x, (topLeft.y - 7.0).coerceAtLeast(14.0)),
                Imgproc.FONT_HERSHEY_SIMPLEX, 0.45,
                Scalar(255.0, 255.0, 255.0), 1, Imgproc.LINE_AA
            )
        }
        return frame
    }
}
