package com.artvanced.brickline.core.color

import org.junit.Assert.assertEquals
import org.junit.Test

/** Reference pairs from Sharma, Wu & Dalal (2005), "The CIEDE2000 Color-Difference Formula". */
class Ciede2000Test {

    private val cases = listOf(
        doubleArrayOf(50.0, 2.6772, -79.7751, 50.0, 0.0, -82.7485, 2.0425),
        doubleArrayOf(50.0, 3.1571, -77.2803, 50.0, 0.0, -82.7485, 2.8615),
        doubleArrayOf(50.0, 2.8361, -74.0200, 50.0, 0.0, -82.7485, 3.4412),
        doubleArrayOf(50.0, 0.0, 0.0, 50.0, -1.0, 2.0, 2.3669),
        doubleArrayOf(50.0, 2.5, 0.0, 73.0, 25.0, -18.0, 27.1492),
        doubleArrayOf(50.0, 2.5, 0.0, 61.0, -5.0, 29.0, 22.8977),
        doubleArrayOf(50.0, 2.5, 0.0, 56.0, -27.0, -3.0, 31.9030),
        doubleArrayOf(50.0, 2.5, 0.0, 58.0, 24.0, 15.0, 19.4535),
        doubleArrayOf(60.2574, -34.0099, 36.2677, 60.4626, -34.1751, 39.4387, 1.2644),
    )

    @Test
    fun matchesPublishedReferenceValues() {
        for (c in cases) {
            val e = Lab.deltaE2000(c[0], c[1], c[2], c[3], c[4], c[5])
            assertEquals("ΔE00 for ${c.toList()}", c[6], e, 1e-4)
            val swapped = Lab.deltaE2000(c[3], c[4], c[5], c[0], c[1], c[2])
            assertEquals("symmetry", e, swapped, 1e-9)
        }
    }

    @Test
    fun identicalColoursHaveZeroDistance() {
        assertEquals(0.0, Lab.deltaE2000(53.0, 80.0, 67.0, 53.0, 80.0, 67.0), 1e-12)
    }

    @Test
    fun srgbToLabKnownValues() {
        val white = Lab.fromRgb(0xFFFFFF)
        assertEquals(100f, white[0], 0.01f)
        assertEquals(0f, white[1], 0.01f)
        assertEquals(0f, white[2], 0.01f)
        val red = Lab.fromRgb(0xFF0000)
        assertEquals(53.24f, red[0], 0.05f)
        assertEquals(80.09f, red[1], 0.1f)
        assertEquals(67.20f, red[2], 0.1f)
    }
}
