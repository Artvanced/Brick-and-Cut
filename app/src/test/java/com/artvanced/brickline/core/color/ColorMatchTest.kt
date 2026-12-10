package com.artvanced.brickline.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Known RGB inputs must map to the expected LEGO colour (by Rebrickable name). */
class ColorMatchTest {

    private val palette = TestPalette.palette
    private val squareAll = palette.forPart(PartType.TILE_SQUARE, includeDiscontinued = true).filter { it.isSolid }
    private val lut = ColorLut.build(squareAll)

    private val expectations = listOf(
        0xFFFFFF to "White",
        0x000000 to "Black",
        0xF9F9F4 to "White",
        0x0A0A0A to "Black",
        0xC91A09 to "Red",
        0xD02010 to "Red",
        0xF2CD37 to "Yellow",
        0x0055BF to "Blue",
        0xA0A5A9 to "Light Bluish Gray",
        0x6C6E68 to "Dark Bluish Gray",
        0xFE8A18 to "Orange",
        0x582A12 to "Reddish Brown",
        0x237841 to "Green",
        0x0A3463 to "Dark Blue",
        0xE4CD9E to "Tan",
        0x720E0F to "Dark Red",
    )

    @Test
    fun paletteLoadsWithBothParts() {
        assertTrue(palette.colors.size > 50)
        assertTrue(palette.forPart(PartType.TILE_SQUARE, true).size > 40)
        assertTrue(palette.forPart(PartType.TILE_ROUND, true).size > 40)
        val current = palette.forPart(PartType.TILE_SQUARE, includeDiscontinued = false)
        assertTrue(current.all { it.currentFor(PartType.TILE_SQUARE) })
        assertTrue("discontinued colours exist", palette.forPart(PartType.TILE_SQUARE, true).size > current.size)
        assertEquals(11, palette[0]?.bricklinkId) // Black
        assertEquals(86, palette[71]?.bricklinkId) // Light Bluish Gray
    }

    @Test
    fun directMatchingFindsExpectedColours() {
        val matcher = ColorMatcher(squareAll)
        for ((rgb, expected) in expectations) {
            val idx = matcher.nearestRgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
            assertEquals("RGB #%06X".format(rgb), expected, squareAll[idx].name)
        }
    }

    @Test
    fun lutMatchesExpectedColours() {
        for ((rgb, expected) in expectations) {
            assertEquals("LUT #%06X".format(rgb), expected, squareAll[lut.lookup(rgb)].name)
        }
    }

    @Test
    fun lutAgreesWithDirectSearchAtCellCentres() {
        val matcher = ColorMatcher(squareAll)
        for (r in 4 until 256 step 24) for (g in 4 until 256 step 24) for (b in 4 until 256 step 24) {
            // r,g,b are cell centres (8·k + 4) so LUT and direct search must agree exactly.
            assertEquals(matcher.nearestRgb(r, g, b), lut.lookup(r, g, b))
        }
    }
}
