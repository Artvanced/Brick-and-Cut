package com.artvanced.brickline.export

import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.color.TestPalette
import com.artvanced.brickline.core.mosaic.GridSpec
import com.artvanced.brickline.core.mosaic.Mosaic
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExporterTest {

    @Test
    fun writesHeaderAndOneRowPerColour() {
        val p = TestPalette.palette
        val black = p[0]!!
        val white = p[15]!!
        val m = Mosaic(2, 2, intArrayOf(0, 1, 1, 1), listOf(black, white), PartType.TILE_SQUARE,
            GridSpec(plateSize = null, freeWidth = 2, freeHeight = 2))
        val lines = CsvExporter.toCsv(m.billOfMaterials).split("\r\n").filter { it.isNotEmpty() }
        assertEquals(
            "Teilenummer,Teilname,Farbname,BrickLink-Farb-ID,Rebrickable-Farb-ID,Anzahl",
            lines[0],
        )
        assertEquals("3070b,Tile 1 x 1 with Groove,White,1,15,3", lines[1])
        assertEquals("3070b,Tile 1 x 1 with Groove,Black,11,0,1", lines[2])
        assertEquals(3, lines.size)
    }

    @Test
    fun escapesSpecialCharacters() {
        assertEquals("plain", CsvExporter.escape("plain"))
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
    }
}
