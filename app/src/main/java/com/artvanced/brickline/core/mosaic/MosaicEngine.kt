package com.artvanced.brickline.core.mosaic

import com.artvanced.brickline.core.color.ColorLut
import com.artvanced.brickline.core.color.LegoColor
import com.artvanced.brickline.core.color.PartType
import java.util.concurrent.ForkJoinPool
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/** Everything needed to compute a mosaic. [pixels] is compared by identity for caching. */
class MosaicRequest(
    val pixels: IntArray,
    val srcWidth: Int,
    val srcHeight: Int,
    /** Source region (already matched to the grid's aspect ratio). */
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    val grid: GridSpec,
    val partType: PartType,
    /** Active palette (filtered + user selection). */
    val colors: List<LegoColor>,
    /** 0 = use all active colours. */
    val maxColors: Int,
    val dithering: Boolean,
    val adjustments: ImageAdjustments,
)

/**
 * Pipeline: area averaging → adjustments → best-N colour selection → LUT quantisation
 * (optionally dithered). Keeps small caches so that dragging a slider only redoes what changed.
 * Call from a background dispatcher; checks for cancellation between stages.
 */
class MosaicEngine {

    private data class SampleKey(
        val pixels: IntArray, val l: Float, val t: Float, val r: Float, val b: Float, val w: Int, val h: Int,
    ) {
        override fun equals(other: Any?) = other is SampleKey && other.pixels === pixels &&
            other.l == l && other.t == t && other.r == r && other.b == b && other.w == w && other.h == h
        override fun hashCode() = System.identityHashCode(pixels) * 31 + w * 17 + h
    }

    private var sampleKey: SampleKey? = null
    private var sampleValue: FloatArray? = null

    private val lutCache = object : LinkedHashMap<List<Int>, ColorLut>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Int>, ColorLut>?) = size > 6
    }

    private val pool = ForkJoinPool.commonPool()
    private val parallel: (List<() -> Unit>) -> Unit = { jobs ->
        jobs.map { job -> pool.submit { job() } }.forEach { it.get() }
    }

    suspend fun compute(req: MosaicRequest): Mosaic {
        val w = req.grid.width
        val h = req.grid.height
        val key = SampleKey(req.pixels, req.left, req.top, req.right, req.bottom, w, h)
        val sampled = synchronized(this) { if (sampleKey == key) sampleValue else null }
            ?: GridSampler.sample(req.pixels, req.srcWidth, req.srcHeight, req.left, req.top, req.right, req.bottom, w, h)
                .also { synchronized(this) { sampleKey = key; sampleValue = it } }
        coroutineContext.ensureActive()

        val rgb = sampled.copyOf()
        req.adjustments.applyTo(rgb)
        val colors = ColorReducer.reduce(rgb, req.colors, req.maxColors)
        coroutineContext.ensureActive()

        val lut = lutFor(colors)
        coroutineContext.ensureActive()
        val indices = if (req.dithering) {
            Quantizer.quantizeDithered(rgb, w, h, lut, colors)
        } else {
            Quantizer.quantize(rgb, w, h, lut)
        }
        return Mosaic(w, h, indices, colors, req.partType, req.grid)
    }

    fun lutFor(colors: List<LegoColor>): ColorLut {
        val key = colors.map { it.rebrickableId }
        synchronized(lutCache) { lutCache[key]?.let { return it } }
        val lut = ColorLut.build(colors, parallel)
        synchronized(lutCache) { lutCache[key] = lut }
        return lut
    }
}
