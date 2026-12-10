package com.artvanced.brickline.core

import com.artvanced.brickline.core.color.ColorLut
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.color.TestPalette
import com.artvanced.brickline.core.contour.LineArcFitter
import com.artvanced.brickline.core.contour.Vec2
import com.artvanced.brickline.core.mosaic.GridSpec
import com.artvanced.brickline.core.mosaic.ImageAdjustments
import com.artvanced.brickline.core.mosaic.MosaicEngine
import com.artvanced.brickline.core.mosaic.MosaicRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rough timings of the hot paths on the JVM (desktop/CI CPU; phones are ~2–4× slower).
 * Bounds are generous so CI never flakes; the printed numbers are what matters.
 */
class PerformanceTest {

    private inline fun ms(block: () -> Unit): Double {
        val t = System.nanoTime(); block(); return (System.nanoTime() - t) / 1e6
    }

    @Test
    fun hotPaths() = runBlocking {
        val colors = TestPalette.palette.forPart(PartType.TILE_SQUARE, true)
        ColorLut.build(colors.take(8)) // JIT warm-up

        val lutSingle = ms { ColorLut.build(colors) }

        val w = 2048; val h = 1536
        val px = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            (0xFF shl 24) or ((x * 255 / w) shl 16) or ((y * 255 / h) shl 8) or ((x xor y) and 0xFF)
        }
        fun req(grid: GridSpec, max: Int, dither: Boolean, adj: ImageAdjustments = ImageAdjustments()) = MosaicRequest(
            px, w, h, 0f, 0f, w.toFloat(), h.toFloat(), grid, PartType.TILE_SQUARE, colors,
            maxColors = max, dithering = dither, adjustments = adj,
        )
        val engine = MosaicEngine()
        val first = ms { engine.compute(req(GridSpec(32, 3, 2), colors.size, false)) }
        val cached = ms { engine.compute(req(GridSpec(32, 3, 2), colors.size, false)) }
        val adjusted = ms { engine.compute(req(GridSpec(32, 3, 2), colors.size, false, ImageAdjustments(brightness = 0.1f))) }
        val reduced = ms { engine.compute(req(GridSpec(32, 3, 2), 12, false)) }
        val dithered = ms { engine.compute(req(GridSpec(32, 3, 2), colors.size, true)) }
        val big = ms { engine.compute(req(GridSpec(32, 8, 6), colors.size, false)) }

        // Noisy 2000-point outline → lines & arcs.
        val pts = List(2000) { i ->
            val a = 2 * PI * i / 2000
            val r = 300 + 40 * sin(a * 5)
            Vec2((r * cos(a)).toFloat(), (r * sin(a)).toFloat())
        }
        LineArcFitter.fit(pts, 1.5f)
        val fit = ms { LineArcFitter.fit(pts, 1.5f) }

        println("PERF LUT 32³, ${colors.size} Farben, CIEDE2000, 1 Thread: %.0f ms".format(lutSingle))
        println("PERF Mosaik 96×64 aus 2048×1536, erster Lauf (inkl. Abtastung + LUT): %.0f ms".format(first))
        println("PERF Mosaik 96×64, unverändert (Caches): %.0f ms".format(cached))
        println("PERF Mosaik 96×64, Helligkeit geändert: %.0f ms".format(adjusted))
        println("PERF Mosaik 96×64, max. 12 Farben: %.0f ms".format(reduced))
        println("PERF Mosaik 96×64, Floyd-Steinberg: %.0f ms".format(dithered))
        println("PERF Mosaik 256×192: %.0f ms".format(big))
        println("PERF Linien & Bögen, 2000 Punkte: %.1f ms".format(fit))
        assertTrue(first < 20_000 && fit < 5_000)
    }
}
