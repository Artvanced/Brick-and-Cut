package com.artvanced.brickline.core.contour

import kotlin.math.max
import kotlin.math.min

/**
 * One closed outline in image pixel coordinates. [segments] start at [start]; [polyline] is a
 * flattened version used for drawing and hit-testing.
 */
class VectorContour(
    val id: Int,
    val start: Vec2,
    val segments: List<PathSegment>,
    val isHole: Boolean,
    val area: Float,
) {
    val polyline: List<Vec2> = flatten(start, segments)
    val bounds: Bounds = Bounds.of(polyline)
    val hasArcs: Boolean get() = segments.any { it is ArcSegment }

    /** Smallest distance from [p] to the outline (segments, not just bounding box). */
    fun distanceTo(p: Vec2): Float {
        var best = Float.MAX_VALUE
        for (i in 0 until polyline.size - 1) {
            best = min(best, distanceToSegment(p, polyline[i], polyline[i + 1]))
        }
        return best
    }

    fun signature() = ContourSignature(bounds, area)
}

/** Identifies a deleted contour across recomputations (parameters change, ids do not survive). */
data class ContourSignature(val bounds: Bounds, val area: Float) {
    fun matches(c: VectorContour): Boolean {
        if (bounds.intersectionOverUnion(c.bounds) < 0.75f) return false
        val ratio = if (area <= 0f || c.area <= 0f) 1f else c.area / area
        return ratio in 0.6f..1.65f
    }
}

object ContourSelection {

    /** The contour nearest to [p] within [tolerance] (image px), or null. */
    fun pick(contours: List<VectorContour>, p: Vec2, tolerance: Float): VectorContour? {
        var best: VectorContour? = null
        var bestD = tolerance
        for (c in contours) {
            if (!c.bounds.contains(p, tolerance)) continue
            val d = c.distanceTo(p)
            // Prefer the smaller contour if two are equally close (e.g. hole inside a shape).
            if (d < bestD || (d == bestD && best != null && c.area < best.area)) {
                bestD = d; best = c
            }
        }
        return best
    }

    /** All contours lying completely inside the lasso polygon. */
    fun lasso(contours: List<VectorContour>, lasso: List<Vec2>): List<VectorContour> {
        if (lasso.size < 3) return emptyList()
        val lb = Bounds.of(lasso)
        return contours.filter { c ->
            c.bounds.left >= lb.left && c.bounds.right <= lb.right &&
                c.bounds.top >= lb.top && c.bounds.bottom <= lb.bottom &&
                c.polyline.all { pointInPolygon(it, lasso) }
        }
    }

    /** Simplifies a finger lasso path to keep the test fast. */
    fun thinLasso(points: List<Vec2>, minStep: Float): List<Vec2> {
        if (points.isEmpty()) return points
        val out = ArrayList<Vec2>()
        out.add(points.first())
        for (p in points) if (p.dist(out.last()) >= max(0.5f, minStep)) out.add(p)
        return out
    }
}
