package com.artvanced.brickline.core.color

/**
 * Finds the perceptually closest palette colour by exhaustive CIEDE2000 search.
 * Used to fill [ColorLut]; per-pixel work always goes through the LUT.
 */
class ColorMatcher(colors: List<LegoColor>) {

    val size: Int = colors.size
    /** Interleaved L, a, b of every palette entry. */
    val paletteLab: FloatArray = FloatArray(size * 3).also { arr ->
        colors.forEachIndexed { i, c -> c.lab.copyInto(arr, i * 3) }
    }

    init {
        require(size > 0) { "Palette must not be empty" }
    }

    /** Index of the closest palette colour for a Lab value. */
    fun nearest(l: Float, a: Float, b: Float): Int = nearestExhaustive(l, a, b)

    fun nearestExhaustive(l: Float, a: Float, b: Float): Int {
        var best = 0
        var bestE = Double.MAX_VALUE
        val pal = paletteLab
        for (i in 0 until size) {
            val e = Lab.deltaE2000(l.toDouble(), a.toDouble(), b.toDouble(),
                pal[i * 3].toDouble(), pal[i * 3 + 1].toDouble(), pal[i * 3 + 2].toDouble())
            if (e < bestE) { bestE = e; best = i }
        }
        return best
    }

    fun nearestRgb(r: Int, g: Int, b: Int): Int {
        val lab = FloatArray(3)
        Lab.fromRgb(r, g, b, lab)
        return nearest(lab[0], lab[1], lab[2])
    }
}

/**
 * Pre-computed lookup table: 32×32×32 RGB cube → palette index. Rebuilt whenever the active
 * palette changes. Cells are evaluated at their centre.
 */
class ColorLut private constructor(val matcher: ColorMatcher, private val table: ByteArray) {

    /** Palette index for an 8-bit RGB triple. */
    fun lookup(r: Int, g: Int, b: Int): Int =
        table[((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)].toInt() and 0xFF

    fun lookup(rgb: Int): Int = lookup((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)

    companion object {
        const val BITS = 5
        const val SIDE = 1 shl BITS
        const val CELLS = SIDE * SIDE * SIDE

        /** Lab values of all cell centres; independent of the palette, computed once. */
        val cellLab: FloatArray by lazy {
            val arr = FloatArray(CELLS * 3)
            for (r in 0 until SIDE) for (g in 0 until SIDE) for (b in 0 until SIDE) {
                val idx = (r shl 10) or (g shl 5) or b
                Lab.fromRgb(r * 8 + 4, g * 8 + 4, b * 8 + 4, arr, idx * 3)
            }
            arr
        }

        /**
         * Builds the table for [colors] (max. 255). [parallelism] > 1 splits the cube across
         * worker threads; [runParallel] receives the chunk jobs.
         */
        fun build(colors: List<LegoColor>, runParallel: ((List<() -> Unit>) -> Unit)? = null): ColorLut {
            require(colors.size in 1..255) { "1..255 colours supported" }
            val matcher = ColorMatcher(colors)
            val table = ByteArray(CELLS)
            val lab = cellLab
            fun fill(from: Int, to: Int) {
                for (i in from until to) {
                    table[i] = matcher.nearest(lab[i * 3], lab[i * 3 + 1], lab[i * 3 + 2]).toByte()
                }
            }
            if (runParallel == null) {
                fill(0, CELLS)
            } else {
                val chunks = 8
                val step = CELLS / chunks
                runParallel(List(chunks) { c -> { fill(c * step, if (c == chunks - 1) CELLS else (c + 1) * step) } })
            }
            return ColorLut(matcher, table)
        }
    }
}
