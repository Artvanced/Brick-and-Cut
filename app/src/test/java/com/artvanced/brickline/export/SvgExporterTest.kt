package com.artvanced.brickline.export

import com.artvanced.brickline.core.contour.ArcSegment
import com.artvanced.brickline.core.contour.LineSegment
import com.artvanced.brickline.core.contour.Vec2
import com.artvanced.brickline.core.contour.VectorContour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

class SvgExporterTest {

    /** 100 × 50 px rectangle at (10, 20). */
    private val rect = VectorContour(
        id = 1,
        start = Vec2(10f, 20f),
        segments = listOf(
            LineSegment(Vec2(110f, 20f)),
            LineSegment(Vec2(110f, 70f)),
            LineSegment(Vec2(10f, 70f)),
            LineSegment(Vec2(10f, 20f)),
        ),
        isHole = false,
        area = 5000f,
    )

    /** Full circle r = 40 px around (500, 250) as two half arcs. */
    private val circle = VectorContour(
        id = 2,
        start = Vec2(460f, 250f),
        segments = listOf(
            ArcSegment(Vec2(540f, 250f), 40f, largeArc = false, sweep = true),
            ArcSegment(Vec2(460f, 250f), 40f, largeArc = false, sweep = true),
        ),
        isHole = true,
        area = 5026f,
    )

    private fun parse(svg: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(svg.byteInputStream()).documentElement

    private fun paths(root: Element): List<Element> {
        val nl = root.getElementsByTagName("path")
        return (0 until nl.length).map { nl.item(it) as Element }
    }

    @Test
    fun millimetreDocumentMatchesScale() {
        // 1000 × 500 px at 0.2 mm/px → 200 × 100 mm.
        val root = parse(SvgExporter.export(listOf(rect, circle), 1000, 500, 0.2))
        assertEquals("svg", root.tagName)
        assertEquals("200mm", root.getAttribute("width"))
        assertEquals("100mm", root.getAttribute("height"))
        assertEquals("0 0 200 100", root.getAttribute("viewBox"))

        val ps = paths(root)
        assertEquals("one path per contour", 2, ps.size)
        ps.forEach { assertEquals("none", it.getAttribute("fill")) }

        // Rectangle: 100 px wide → 20 mm, starts at (2, 4) mm.
        assertEquals("M2 4 L22 4 L22 14 L2 14 Z", ps[0].getAttribute("d"))
        // Circle: radius 40 px → 8 mm, true arcs.
        assertEquals("M92 50 A8 8 0 0 1 108 50 A8 8 0 0 1 92 50 Z", ps[1].getAttribute("d"))
    }

    @Test
    fun userUnitIsExactlyOneMillimetre() {
        // A 254 px reference = 50.8 mm (2 inch) → mm/px = 0.2. viewBox/width ratio must be 1.
        val mmPerPx = 50.8 / 254.0
        val root = parse(SvgExporter.export(listOf(rect), 1234, 777, mmPerPx))
        val width = root.getAttribute("width").removeSuffix("mm").toDouble()
        val height = root.getAttribute("height").removeSuffix("mm").toDouble()
        val vb = root.getAttribute("viewBox").split(' ').map { it.toDouble() }
        assertEquals(1234 * mmPerPx, width, 0.001)
        assertEquals(777 * mmPerPx, height, 0.001)
        assertEquals(width, vb[2], 1e-9)
        assertEquals(height, vb[3], 1e-9)
        // Rectangle width in user units = 100 px · scale.
        val d = paths(root)[0].getAttribute("d").split(' ', 'M', 'L').filter { it.isNotBlank() && it != "Z" }.map { it.toDouble() }
        assertEquals(100 * mmPerPx, d[2] - d[0], 0.001)
    }

    @Test
    fun pixelDocumentWithoutScale() {
        val svg = SvgExporter.export(listOf(rect), 640, 480, null)
        val root = parse(svg)
        assertEquals("640", root.getAttribute("width"))
        assertEquals("480", root.getAttribute("height"))
        assertEquals("0 0 640 480", root.getAttribute("viewBox"))
        assertEquals("M10 20 L110 20 L110 70 L10 70 Z", paths(root)[0].getAttribute("d"))
        assertFalse(svg.contains("mm\""))
    }

    @Test
    fun numbersAreLocaleIndependent() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            val svg = SvgExporter.export(listOf(rect), 333, 333, 0.123456)
            assertFalse(svg.contains(Regex("\\d,\\d")))
            assertTrue(svg.contains("width=\"41.111mm\""))
        } finally {
            java.util.Locale.setDefault(old)
        }
    }
}
