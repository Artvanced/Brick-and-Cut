package com.artvanced.brickline.core.mosaic

import com.artvanced.brickline.core.color.ColorLut
import com.artvanced.brickline.core.color.LegoColor
import com.artvanced.brickline.core.color.Lab
import kotlin.math.roundToInt

/** Maps averaged cell colours to palette indices via the LUT, optionally with Floyd–Steinberg. */
object Quantizer {

    fun quantize(rgb: FloatArray, width: Int, height: Int, lut: ColorLut): IntArray {
        val out = IntArray(width * height)
        for (i in out.indices) {
            out[i] = lut.lookup(
                rgb[i * 3].roundToInt().coerceIn(0, 255),
                rgb[i * 3 + 1].roundToInt().coerceIn(0, 255),
                rgb[i * 3 + 2].roundToInt().coerceIn(0, 255),
            )
        }
        return out
    }

    /** Floyd–Steinberg error diffusion in RGB, serpentine scan. */
    fun quantizeDithered(
        rgb: FloatArray, width: Int, height: Int, lut: ColorLut, colors: List<LegoColor>,
    ): IntArray {
        val buf = rgb.copyOf()
        val pr = IntArray(colors.size) { (colors[it].rgb shr 16) and 0xFF }
        val pg = IntArray(colors.size) { (colors[it].rgb shr 8) and 0xFF }
        val pb = IntArray(colors.size) { colors[it].rgb and 0xFF }
        val out = IntArray(width * height)
        for (y in 0 until height) {
            val ltr = y % 2 == 0
            var x = if (ltr) 0 else width - 1
            val dir = if (ltr) 1 else -1
            repeat(width) {
                val i = y * width + x
                val r = buf[i * 3].coerceIn(0f, 255f)
                val g = buf[i * 3 + 1].coerceIn(0f, 255f)
                val b = buf[i * 3 + 2].coerceIn(0f, 255f)
                val idx = lut.lookup(r.roundToInt(), g.roundToInt(), b.roundToInt())
                out[i] = idx
                val er = r - pr[idx]
                val eg = g - pg[idx]
                val eb = b - pb[idx]
                fun spread(dx: Int, dy: Int, f: Float) {
                    val nx = x + dx * dir
                    val ny = y + dy
                    if (nx < 0 || nx >= width || ny >= height) return
                    val j = (ny * width + nx) * 3
                    buf[j] += er * f; buf[j + 1] += eg * f; buf[j + 2] += eb * f
                }
                spread(1, 0, 7f / 16f)
                spread(-1, 1, 3f / 16f)
                spread(0, 1, 5f / 16f)
                spread(1, 1, 1f / 16f)
                x += dir
            }
        }
        return out
    }
}

/**
 * Chooses the N palette colours that best represent an image ("max. Anzahl Farben").
 *
 * Greedy backward elimination: start with all active colours, repeatedly drop the colour whose
 * removal increases the total CIEDE2000 error (weighted by cell count) the least, until N remain.
 * Works on a 15-bit colour histogram of the cells, so it is independent of the grid size.
 */
object ColorReducer {

    fun reduce(rgb: FloatArray, colors: List<LegoColor>, maxColors: Int): List<LegoColor> {
        if (maxColors <= 0 || maxColors >= colors.size) return colors
        // Histogram of 5-bit-per-channel bins.
        val counts = HashMap<Int, Int>()
        for (i in 0 until rgb.size / 3) {
            val key = (rgb[i * 3].roundToInt().coerceIn(0, 255) shr 3 shl 10) or
                (rgb[i * 3 + 1].roundToInt().coerceIn(0, 255) shr 3 shl 5) or
                (rgb[i * 3 + 2].roundToInt().coerceIn(0, 255) shr 3)
            counts[key] = (counts[key] ?: 0) + 1
        }
        val keys = counts.keys.toIntArray()
        val weights = FloatArray(keys.size) { counts[keys[it]]!!.toFloat() }
        val u = keys.size
        val p = colors.size
        val cellLab = ColorLut.cellLab
        // Distance matrix bins × colours.
        val dist = FloatArray(u * p)
        for (bi in 0 until u) {
            val k = keys[bi] * 3
            for (ci in 0 until p) {
                val lab = colors[ci].lab
                dist[bi * p + ci] = Lab.deltaE2000(
                    cellLab[k].toDouble(), cellLab[k + 1].toDouble(), cellLab[k + 2].toDouble(),
                    lab[0].toDouble(), lab[1].toDouble(), lab[2].toDouble(),
                ).toFloat()
            }
        }
        val active = BooleanArray(p) { true }
        var remaining = p
        val best = IntArray(u)
        val second = IntArray(u)
        fun recompute(bi: Int) {
            var b1 = -1; var b2 = -1
            var d1 = Float.MAX_VALUE; var d2 = Float.MAX_VALUE
            val off = bi * p
            for (ci in 0 until p) {
                if (!active[ci]) continue
                val d = dist[off + ci]
                if (d < d1) { d2 = d1; b2 = b1; d1 = d; b1 = ci } else if (d < d2) { d2 = d; b2 = ci }
            }
            best[bi] = b1; second[bi] = b2
        }
        for (bi in 0 until u) recompute(bi)
        val cost = FloatArray(p)
        while (remaining > maxColors) {
            cost.fill(0f)
            for (bi in 0 until u) {
                val b1 = best[bi]
                val b2 = second[bi]
                if (b2 >= 0) cost[b1] += weights[bi] * (dist[bi * p + b2] - dist[bi * p + b1])
            }
            var victim = -1
            var minCost = Float.MAX_VALUE
            for (ci in 0 until p) if (active[ci] && cost[ci] < minCost) { minCost = cost[ci]; victim = ci }
            active[victim] = false
            remaining--
            for (bi in 0 until u) if (best[bi] == victim || second[bi] == victim) recompute(bi)
        }
        return colors.filterIndexed { i, _ -> active[i] }
    }
}
