package com.artvanced.brickline.screenshots

import android.graphics.Bitmap
import android.graphics.Color
import com.artvanced.brickline.core.contour.ContourEngine
import com.artvanced.brickline.core.contour.CutParams
import com.artvanced.brickline.core.contour.CutResult
import com.artvanced.brickline.core.contour.LineArcFitter
import com.artvanced.brickline.core.contour.LineSegment
import com.artvanced.brickline.core.contour.Rdp
import com.artvanced.brickline.core.contour.VectorContour
import com.artvanced.brickline.core.contour.polygonArea
import kotlin.math.abs

/**
 * JVM stand-in for the OpenCV engine (the OpenCV AAR only ships Android binaries): thresholds
 * the picture in Kotlin and returns the known outlines of the synthetic stencil, simplified with
 * the app's own RDP / line-and-arc fitter.
 */
class ShapeContourEngine(private val shapes: List<SampleImages.Outline>) : ContourEngine {
    override fun prepare() = true

    override fun run(bitmap: Bitmap, p: CutParams, checkCancelled: () -> Unit): CutResult {
        val w = bitmap.width; val h = bitmap.height
        val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
        val t = p.threshold ?: 128
        for (i in px.indices) {
            val c = px[i]
            val y = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
            val fg = if (p.invert) y > t else y <= t
            px[i] = if (fg) Color.BLACK else Color.WHITE
        }
        val mono = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        val contours = shapes.mapIndexed { id, o ->
            val (start, segs) = if (p.linesAndArcs) {
                LineArcFitter.fit(o.points, p.epsilon).let { it.start to it.segments }
            } else {
                val keep = Rdp.simplifyClosed(o.points, p.epsilon).map { o.points[it] }
                keep.first() to (keep.drop(1).map { LineSegment(it) } + LineSegment(keep.first()))
            }
            VectorContour(id, start, segs, o.hole, abs(polygonArea(o.points)))
        }
        return CutResult(128, t, mono, contours, false)
    }

    override fun release() = Unit
}
