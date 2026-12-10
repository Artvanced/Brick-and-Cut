package com.artvanced.brickline.core.mosaic

import com.artvanced.brickline.core.color.ColorLut
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.color.TestPalette
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MosaicCoreTest {

    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun areaAveragingUsesWholeCellNotNearestNeighbour() {
        // 4×2 image: left half black/white checker, right half solid red -> 2×1 grid
        val px = intArrayOf(
            argb(0, 0, 0), argb(255, 255, 255), argb(200, 0, 0), argb(200, 0, 0),
            argb(255, 255, 255), argb(0, 0, 0), argb(200, 0, 0), argb(200, 0, 0),
        )
        val out = GridSampler.sample(px, 4, 2, 0f, 0f, 4f, 2f, 2, 1)
        assertArrayEquals(floatArrayOf(127.5f, 127.5f, 127.5f, 200f, 0f, 0f), out, 1e-3f)
    }

    @Test
    fun fractionalCoverageIsWeighted() {
        // 3 px wide row (0, 90, 180) into 2 cells: cell0 covers px0 + half px1
        val px = intArrayOf(argb(0, 0, 0), argb(90, 90, 90), argb(180, 180, 180))
        val out = GridSampler.sample(px, 3, 1, 0f, 0f, 3f, 1f, 2, 1)
        assertEquals((0f * 1f + 90f * 0.5f) / 1.5f, out[0], 1e-3f)
        assertEquals((90f * 0.5f + 180f * 1f) / 1.5f, out[3], 1e-3f)
    }

    @Test
    fun bomCodes() {
        assertEquals("A", BillOfMaterials.codeFor(0))
        assertEquals("Z", BillOfMaterials.codeFor(25))
        assertEquals("AA", BillOfMaterials.codeFor(26))
        assertEquals("AB", BillOfMaterials.codeFor(27))
        assertEquals("BA", BillOfMaterials.codeFor(52))
    }

    @Test
    fun gridSpecPresetsAndSize() {
        val g = GridSpec(plateSize = 32, platesX = 3, platesY = 2)
        assertEquals(96, g.width)
        assertEquals(64, g.height)
        assertEquals(76.8, g.widthCm, 1e-9)
        assertEquals(6144, g.partCount)
        val free = GridSpec(plateSize = null, freeWidth = 40, freeHeight = 20)
        assertEquals(3, free.sectionsX)
        assertEquals(2, free.sectionsY)
    }

    @Test
    fun colorReducerKeepsBestColours() {
        val palette = TestPalette.palette.forPart(PartType.TILE_SQUARE, false).filter { it.isSolid }
        // Image: half pure red, half pure blue, a few grey pixels.
        val rgb = FloatArray(100 * 3)
        for (i in 0 until 100) {
            val c = when {
                i < 48 -> floatArrayOf(201f, 26f, 9f)
                i < 96 -> floatArrayOf(0f, 85f, 191f)
                else -> floatArrayOf(160f, 165f, 169f)
            }
            c.copyInto(rgb, i * 3)
        }
        val reduced = ColorReducer.reduce(rgb, palette, 2)
        assertEquals(setOf("Red", "Blue"), reduced.map { it.name }.toSet())
        assertEquals(palette, ColorReducer.reduce(rgb, palette, 0))
    }

    @Test
    fun engineProducesMosaicAndBom() = runTest {
        val palette = TestPalette.palette.forPart(PartType.TILE_ROUND, false).filter { it.isSolid }
        val w = 64; val h = 32
        val px = IntArray(w * h) { i -> if (i % w < w / 2) argb(255, 255, 255) else argb(5, 19, 29) }
        val grid = GridSpec(plateSize = 16, platesX = 2, platesY = 1)
        val m = MosaicEngine().compute(
            MosaicRequest(px, w, h, 0f, 0f, w.toFloat(), h.toFloat(), grid, PartType.TILE_ROUND, palette,
                maxColors = 0, dithering = false, adjustments = ImageAdjustments()),
        )
        assertEquals(32, m.width)
        assertEquals(16, m.height)
        val bom = m.billOfMaterials
        assertEquals(512, bom.total)
        assertEquals(setOf("White", "Black"), bom.entries.map { it.color.name }.toSet())
        assertTrue(bom.entries.all { it.count == 256 })
    }

    @Test
    fun ditheringKeepsAverageColour() {
        val palette = TestPalette.palette.forPart(PartType.TILE_SQUARE, false).filter { it.name == "White" || it.name == "Black" }
        val lut = ColorLut.build(palette)
        val rgb = FloatArray(32 * 32 * 3) { 128f }
        val idx = Quantizer.quantizeDithered(rgb, 32, 32, lut, palette)
        val white = idx.count { palette[it].name == "White" }
        assertTrue("about half white: $white", white in 400..620)
    }
}
