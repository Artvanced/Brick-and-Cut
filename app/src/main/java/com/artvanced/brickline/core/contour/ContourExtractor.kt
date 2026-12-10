package com.artvanced.brickline.core.contour

import android.graphics.Bitmap
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.roundToInt

/** Cutliner parameters. */
data class CutParams(
    /** Manual threshold 0..255; null = Otsu. */
    val threshold: Int? = null,
    val invert: Boolean = false,
    /** Pre-smoothing strength 0..7 (median + light Gaussian). */
    val smoothing: Int = 2,
    /** Ramer–Douglas–Peucker tolerance in image pixels. */
    val epsilon: Float = 1.5f,
    /** Contours (incl. holes) below this area in px² are discarded as specks. */
    val minArea: Float = 60f,
    val linesAndArcs: Boolean = false,
)

class CutResult(
    val otsuThreshold: Int,
    val usedThreshold: Int,
    /** Black foreground on white, same size as the input. */
    val mono: Bitmap,
    val contours: List<VectorContour>,
    val truncated: Boolean,
)

/**
 * OpenCV pipeline: grey → smoothing → threshold (Otsu or manual) → findContours with hierarchy
 * (holes are kept) → area filter → approxPolyDP or line/arc fitting.
 *
 * Not thread-safe; use from one coroutine at a time. Call [release] when done.
 */
/** Turns a photo into contours. The production implementation is [ContourExtractor] (OpenCV). */
interface ContourEngine {
    /** Loads native code if needed; false if image processing is unavailable. */
    fun prepare(): Boolean
    fun run(bitmap: Bitmap, p: CutParams, checkCancelled: () -> Unit = {}): CutResult
    fun release()
}

class ContourExtractor : ContourEngine {

    companion object {
        const val MAX_CONTOURS = 4000

        @Volatile private var initialized = false

        fun ensureOpenCv(): Boolean {
            if (!initialized) initialized = OpenCVLoader.initLocal()
            return initialized
        }
    }

    private var source: Bitmap? = null
    private var gray: Mat? = null
    private var smoothKey = -1
    private var smoothed: Mat? = null
    private var otsu = 128

    private fun prepare(bitmap: Bitmap, smoothing: Int) {
        if (bitmap !== source) {
            release()
            val rgba = Mat()
            Utils.bitmapToMat(bitmap, rgba)
            val g = Mat()
            Imgproc.cvtColor(rgba, g, Imgproc.COLOR_RGBA2GRAY)
            rgba.release()
            gray = g
            source = bitmap
        }
        if (smoothing != smoothKey || smoothed == null) {
            smoothed?.release()
            val g = gray!!
            val out = Mat()
            if (smoothing > 0) {
                Imgproc.medianBlur(g, out, 2 * smoothing + 1)
                Imgproc.GaussianBlur(out, out, Size(3.0, 3.0), 0.0)
            } else {
                g.copyTo(out)
            }
            smoothed = out
            smoothKey = smoothing
            val tmp = Mat()
            otsu = Imgproc.threshold(out, tmp, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU).roundToInt()
            tmp.release()
        }
    }

    override fun prepare(): Boolean = ensureOpenCv()

    override fun run(bitmap: Bitmap, p: CutParams, checkCancelled: () -> Unit): CutResult {
        prepare(bitmap, p.smoothing)
        val src = smoothed!!
        val t = p.threshold ?: otsu
        // Foreground (white in `bin`) = dark parts of the photo, unless inverted.
        val bin = Mat()
        Imgproc.threshold(src, bin, t.toDouble(), 255.0, if (p.invert) Imgproc.THRESH_BINARY else Imgproc.THRESH_BINARY_INV)
        checkCancelled()

        // Mono preview: foreground black on white.
        val display = Mat()
        Core.bitwise_not(bin, display)
        val rgba = Mat()
        Imgproc.cvtColor(display, rgba, Imgproc.COLOR_GRAY2RGBA)
        val mono = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(rgba, mono)
        display.release(); rgba.release()

        val raw = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(bin, raw, hierarchy, Imgproc.RETR_TREE, Imgproc.CHAIN_APPROX_NONE)
        bin.release()
        checkCancelled()

        val n = raw.size
        val h = IntArray(n * 4)
        if (n > 0) hierarchy.get(0, 0, h)
        hierarchy.release()
        val areas = FloatArray(n) { Imgproc.contourArea(raw[it]).toFloat() }
        // keep = big enough AND parent kept (holes of discarded specks go too)
        val state = IntArray(n) // 0 unknown, 1 keep, 2 drop
        fun keep(i: Int): Boolean {
            if (state[i] == 0) {
                val parent = h[i * 4 + 3]
                state[i] = if (areas[i] >= p.minArea && (parent < 0 || keep(parent))) 1 else 2
            }
            return state[i] == 1
        }
        fun depth(i: Int): Int { var d = 0; var q = h[i * 4 + 3]; while (q >= 0) { d++; q = h[q * 4 + 3] }; return d }

        var kept = (0 until n).filter { keep(it) }
        val truncated = kept.size > MAX_CONTOURS
        if (truncated) kept = kept.sortedByDescending { areas[it] }.take(MAX_CONTOURS)

        val out = ArrayList<VectorContour>(kept.size)
        val eps = p.epsilon.toDouble()
        for ((k, i) in kept.withIndex()) {
            if (k % 64 == 0) checkCancelled()
            val pts = raw[i].toArray()
            if (pts.size < 3) continue
            // +0.5: OpenCV traces pixel centres; shift to continuous image coordinates.
            val dense = pts.map { Vec2(it.x.toFloat() + 0.5f, it.y.toFloat() + 0.5f) }
            val (start, segments) = if (p.linesAndArcs) {
                val r = LineArcFitter.fit(dense, p.epsilon)
                r.start to r.segments
            } else {
                val m2f = MatOfPoint2f(*pts)
                val approx = MatOfPoint2f()
                Imgproc.approxPolyDP(m2f, approx, eps, true)
                val simple = approx.toArray().map { Vec2(it.x.toFloat() + 0.5f, it.y.toFloat() + 0.5f) }
                m2f.release(); approx.release()
                if (simple.size < 2) continue
                simple.first() to (simple.drop(1).map { LineSegment(it) } + LineSegment(simple.first()))
            }
            out += VectorContour(id = i, start = start, segments = segments, isHole = depth(i) % 2 == 1, area = areas[i])
        }
        raw.forEach { it.release() }
        return CutResult(otsu, t, mono, out, truncated)
    }

    override fun release() {
        gray?.release(); gray = null
        smoothed?.release(); smoothed = null
        source = null
        smoothKey = -1
    }
}
