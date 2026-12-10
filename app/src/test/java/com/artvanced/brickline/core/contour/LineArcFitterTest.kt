package com.artvanced.brickline.core.contour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class LineArcFitterTest {

    /** Pixel-traced outline: points rounded to the pixel grid like findContours output (+0.5). */
    private fun pixelate(points: List<Vec2>): List<Vec2> =
        points.map { Vec2(it.x.roundToInt() + 0.5f, it.y.roundToInt() + 0.5f) }.distinct()

    private fun circle(cx: Float, cy: Float, r: Float, n: Int = 400) =
        pixelate(List(n) { i -> val a = 2 * PI * i / n; Vec2((cx + r * cos(a)).toFloat(), (cy + r * sin(a)).toFloat()) })

    private fun roundedRect(l: Float, t: Float, w: Float, h: Float, r: Float): List<Vec2> {
        val pts = ArrayList<Vec2>()
        fun line(x0: Float, y0: Float, x1: Float, y1: Float) {
            val n = (kotlin.math.hypot(x1 - x0, y1 - y0)).toInt().coerceAtLeast(1)
            for (i in 0 until n) pts += Vec2(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n)
        }
        fun arc(cx: Float, cy: Float, from: Double) {
            val n = 60
            for (i in 0 until n) { val a = from + (PI / 2) * i / n; pts += Vec2((cx + r * cos(a)).toFloat(), (cy + r * sin(a)).toFloat()) }
        }
        line(l + r, t, l + w - r, t); arc(l + w - r, t + r, -PI / 2)
        line(l + w, t + r, l + w, t + h - r); arc(l + w - r, t + h - r, 0.0)
        line(l + w - r, t + h, l + r, t + h); arc(l + r, t + h - r, PI / 2)
        line(l, t + h - r, l, t + r); arc(l + r, t + r, PI)
        return pixelate(pts)
    }

    @Test
    fun fullCircleBecomesTwoArcs() {
        val r = LineArcFitter.fit(circle(100f, 80f, 40f), epsilon = 1.5f)
        assertEquals(2, r.segments.size)
        r.segments.forEach { s ->
            assertTrue(s is ArcSegment)
            assertEquals(40f, (s as ArcSegment).radius, 1.0f)
        }
        assertEquals(r.start, r.segments.last().end)
    }

    @Test
    fun roundedRectangleGivesLinesAndQuarterArcs() {
        val r = LineArcFitter.fit(roundedRect(10f, 10f, 200f, 120f, 30f), epsilon = 1.5f)
        val arcs = r.segments.filterIsInstance<ArcSegment>()
        val lines = r.segments.filterIsInstance<LineSegment>()
        assertTrue("arcs: ${arcs.size} ${r.segments}", arcs.size in 4..6)
        assertTrue("lines: ${lines.size}", lines.size in 4..8)
        arcs.forEach { assertEquals(30f, it.radius, 3f) }
        // All flattened points stay close to the original outline.
        val flat = flatten(r.start, r.segments)
        val original = roundedRect(10f, 10f, 200f, 120f, 30f)
        for (p in flat) {
            val d = (original.indices).minOf { i -> distanceToSegment(p, original[i], original[(i + 1) % original.size]) }
            assertTrue("deviation $d at $p", d < 2.5f)
        }
    }

    @Test
    fun squareStaysStraight() {
        val pts = ArrayList<Vec2>()
        for (i in 0 until 100) pts += Vec2(i.toFloat(), 0f)
        for (i in 0 until 100) pts += Vec2(100f, i.toFloat())
        for (i in 0 until 100) pts += Vec2(100f - i, 100f)
        for (i in 0 until 100) pts += Vec2(0f, 100f - i)
        val r = LineArcFitter.fit(pts, epsilon = 1f)
        assertTrue(r.segments.all { it is LineSegment })
        assertEquals(4, r.segments.size)
    }

    @Test
    fun arcResolveMatchesSvgSemantics() {
        // Half circle from (0,0) to (10,0), r = 5: centre at (5,0).
        val arc = ArcSegment(Vec2(10f, 0f), 5f, largeArc = false, sweep = true).resolve(Vec2(0f, 0f))
        assertEquals(5f, arc.center.x, 1e-4f)
        assertEquals(0f, arc.center.y, 1e-4f)
        assertEquals(PI, kotlin.math.abs(arc.sweepAngle), 1e-6)
        // sweep = true -> positive angles -> goes through y < 0? atan2: start angle PI, +PI -> passes 3PI/2 => y = -5
        val mid = arc.pointAt(0.5)
        assertEquals(-5f, mid.y, 1e-3f)
    }

    @Test
    fun rdpKeepsCorners() {
        val pts = ArrayList<Vec2>()
        for (i in 0..50) pts += Vec2(i.toFloat(), 0f)
        for (i in 1..50) pts += Vec2(50f, i.toFloat())
        for (i in 1..49) pts += Vec2(50f - i, 50f - i)
        val keep = Rdp.simplifyClosed(pts, 0.5f)
        assertEquals(3, keep.size)
    }
}
