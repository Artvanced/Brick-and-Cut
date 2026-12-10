package com.artvanced.brickline.core.mosaic

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Area-averaging downsampler ("box filter" with fractional pixel coverage): every output cell is
 * the exact mean of all source pixels it covers, partially covered pixels weighted by coverage.
 * This is what makes each stud represent its whole area instead of one sampled pixel.
 */
object GridSampler {

    /**
     * @param pixels ARGB source pixels, row-major, [srcW] × [srcH]
     * @param left/top/right/bottom source region in pixels (may be fractional)
     * @return interleaved R, G, B averages (0..255) for [outW] × [outH] cells
     */
    fun sample(
        pixels: IntArray, srcW: Int, srcH: Int,
        left: Float, top: Float, right: Float, bottom: Float,
        outW: Int, outH: Int,
    ): FloatArray {
        require(outW > 0 && outH > 0)
        val l = left.coerceIn(0f, srcW.toFloat())
        val t = top.coerceIn(0f, srcH.toFloat())
        val r = right.coerceIn(l + 1e-3f, srcW.toFloat())
        val b = bottom.coerceIn(t + 1e-3f, srcH.toFloat())
        val xs = spans(l, r, outW, srcW)
        val ys = spans(t, b, outH, srcH)

        // Pass 1: horizontal averaging of every needed source row into outW columns.
        val y0 = floor(t).toInt()
        val y1 = min(srcH, ceil(b).toInt())
        val rows = y1 - y0
        val tmp = FloatArray(rows * outW * 3)
        for (ry in 0 until rows) {
            val rowOff = (y0 + ry) * srcW
            val tmpOff = ry * outW * 3
            for (ox in 0 until outW) {
                var sr = 0f; var sg = 0f; var sb = 0f
                val start = xs.start[ox]
                val n = xs.count[ox]
                val wOff = xs.weightOffset[ox]
                for (k in 0 until n) {
                    val w = xs.weights[wOff + k]
                    val p = pixels[rowOff + start + k]
                    sr += w * ((p shr 16) and 0xFF)
                    sg += w * ((p shr 8) and 0xFF)
                    sb += w * (p and 0xFF)
                }
                val o = tmpOff + ox * 3
                tmp[o] = sr; tmp[o + 1] = sg; tmp[o + 2] = sb
            }
        }

        // Pass 2: vertical averaging.
        val out = FloatArray(outW * outH * 3)
        for (oy in 0 until outH) {
            val start = ys.start[oy] - y0
            val n = ys.count[oy]
            val wOff = ys.weightOffset[oy]
            val outOff = oy * outW * 3
            for (k in 0 until n) {
                val w = ys.weights[wOff + k]
                val rowOff = (start + k) * outW * 3
                for (i in 0 until outW * 3) out[outOff + i] += w * tmp[rowOff + i]
            }
        }
        return out
    }

    /** Coverage of source pixels for each output cell, weights normalised to sum 1. */
    private class Spans(val start: IntArray, val count: IntArray, val weightOffset: IntArray, val weights: FloatArray)

    private fun spans(from: Float, to: Float, n: Int, limit: Int): Spans {
        val step = (to - from) / n
        val start = IntArray(n)
        val count = IntArray(n)
        val offset = IntArray(n)
        val weights = ArrayList<Float>(n * (ceil(step).toInt() + 2))
        for (i in 0 until n) {
            val a = from + i * step
            val bEnd = from + (i + 1) * step
            val s = max(0, floor(a).toInt())
            val e = min(limit, max(s + 1, ceil(bEnd).toInt()))
            start[i] = s
            count[i] = e - s
            offset[i] = weights.size
            var total = 0f
            val local = FloatArray(e - s)
            for (p in s until e) {
                val cover = min(bEnd, p + 1f) - max(a, p.toFloat())
                val w = max(0f, cover)
                local[p - s] = w
                total += w
            }
            if (total <= 0f) { local.fill(1f / local.size); total = 1f }
            for (w in local) weights.add(w / total)
        }
        return Spans(start, count, offset, weights.toFloatArray())
    }
}

/** Simple pre-quantisation image adjustments, each in -1..1 (0 = neutral). */
data class ImageAdjustments(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
) {
    val isNeutral: Boolean get() = brightness == 0f && contrast == 0f && saturation == 0f

    /** Applies the adjustments in place to interleaved RGB (0..255). */
    fun applyTo(rgb: FloatArray) {
        if (isNeutral) return
        val add = brightness * 96f
        val c = if (contrast >= 0) 1f + contrast * 1.5f else 1f + contrast * 0.9f
        val s = 1f + saturation
        var i = 0
        while (i < rgb.size) {
            var r = (rgb[i] + add - 128f) * c + 128f
            var g = (rgb[i + 1] + add - 128f) * c + 128f
            var b = (rgb[i + 2] + add - 128f) * c + 128f
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            r = lum + (r - lum) * s
            g = lum + (g - lum) * s
            b = lum + (b - lum) * s
            rgb[i] = r.coerceIn(0f, 255f)
            rgb[i + 1] = g.coerceIn(0f, 255f)
            rgb[i + 2] = b.coerceIn(0f, 255f)
            i += 3
        }
    }
}
