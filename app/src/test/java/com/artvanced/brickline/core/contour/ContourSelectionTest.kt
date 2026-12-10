package com.artvanced.brickline.core.contour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContourSelectionTest {

    private fun square(id: Int, x: Float, y: Float, s: Float): VectorContour {
        val start = Vec2(x, y)
        val segs = listOf(LineSegment(Vec2(x + s, y)), LineSegment(Vec2(x + s, y + s)), LineSegment(Vec2(x, y + s)), LineSegment(start))
        return VectorContour(id, start, segs, isHole = false, area = s * s)
    }

    private val a = square(1, 0f, 0f, 100f)
    private val b = square(2, 200f, 0f, 50f)
    private val inner = square(3, 30f, 30f, 20f)

    @Test
    fun tapPicksNearestOutlineNotBoundingBox() {
        // Centre of the big square is 50 px from every edge -> nothing within 20 px.
        assertNull(ContourSelection.pick(listOf(a, b), Vec2(50f, 50f), 20f))
        // Near the right edge of a
        assertEquals(1, ContourSelection.pick(listOf(a, b), Vec2(104f, 60f), 20f)?.id)
        // Inner square edge is nearer than the outer one
        assertEquals(3, ContourSelection.pick(listOf(a, b, inner), Vec2(33f, 40f), 20f)?.id)
    }

    @Test
    fun lassoSelectsOnlyFullyEnclosedContours() {
        val lasso = listOf(Vec2(-10f, -10f), Vec2(120f, -10f), Vec2(120f, 120f), Vec2(-10f, 120f))
        assertEquals(setOf(1, 3), ContourSelection.lasso(listOf(a, b, inner), lasso).map { it.id }.toSet())
        val partial = listOf(Vec2(20f, 20f), Vec2(260f, 20f), Vec2(260f, 60f), Vec2(20f, 60f))
        assertEquals(emptyList<Int>(), ContourSelection.lasso(listOf(a, b), partial).map { it.id })
    }

    @Test
    fun signatureSurvivesSmallChanges() {
        val sig = a.signature()
        assertEquals(true, sig.matches(square(9, 1f, 1f, 99f)))
        assertEquals(false, sig.matches(b))
    }
}
