package com.artvanced.brickline.core.contour

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** 2D point in image pixel coordinates (y down). */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(f: Float) = Vec2(x * f, y * f)
    fun dist(o: Vec2): Float = hypot(x - o.x, y - o.y)
}

data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val area: Float get() = max(0f, width) * max(0f, height)

    fun contains(p: Vec2, pad: Float = 0f) =
        p.x >= left - pad && p.x <= right + pad && p.y >= top - pad && p.y <= bottom + pad

    fun intersectionOverUnion(o: Bounds): Float {
        val ix = max(0f, min(right, o.right) - max(left, o.left))
        val iy = max(0f, min(bottom, o.bottom) - max(top, o.top))
        val inter = ix * iy
        val union = area + o.area - inter
        return if (union <= 0f) 0f else inter / union
    }

    companion object {
        fun of(points: List<Vec2>): Bounds {
            var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
            for (p in points) { l = min(l, p.x); t = min(t, p.y); r = max(r, p.x); b = max(b, p.y) }
            return Bounds(l, t, r, b)
        }
    }
}

/** A drawing command of a closed outline. Every outline starts with an implicit move-to. */
sealed interface PathSegment {
    val end: Vec2
}

data class LineSegment(override val end: Vec2) : PathSegment

/**
 * SVG-style elliptical arc with equal radii. [sweep] = SVG sweep-flag (true = positive angle
 * direction, i.e. clockwise on screen because y points down).
 */
data class ArcSegment(
    override val end: Vec2,
    val radius: Float,
    val largeArc: Boolean,
    val sweep: Boolean,
) : PathSegment {

    /** Centre and angles exactly as an SVG renderer computes them (SVG spec F.6.5). */
    fun resolve(start: Vec2): ResolvedArc {
        val dx2 = (start.x - end.x) / 2.0
        val dy2 = (start.y - end.y) / 2.0
        var r = radius.toDouble()
        val lambda = (dx2 * dx2 + dy2 * dy2) / (r * r)
        if (lambda > 1) r *= sqrt(lambda)
        val sign = if (largeArc == sweep) -1.0 else 1.0
        val num = max(0.0, r * r * r * r - r * r * (dy2 * dy2) - r * r * (dx2 * dx2))
        val den = r * r * (dy2 * dy2) + r * r * (dx2 * dx2)
        val coef = if (den == 0.0) 0.0 else sign * sqrt(num / den)
        val cxp = coef * (r * dy2 / r)
        val cyp = coef * -(r * dx2 / r)
        val cx = cxp + (start.x + end.x) / 2.0
        val cy = cyp + (start.y + end.y) / 2.0
        val theta1 = atan2(start.y - cy, start.x - cx)
        var delta = atan2(end.y - cy, end.x - cx) - theta1
        if (sweep && delta < 0) delta += 2 * PI
        if (!sweep && delta > 0) delta -= 2 * PI
        return ResolvedArc(Vec2(cx.toFloat(), cy.toFloat()), r.toFloat(), theta1, delta)
    }
}

data class ResolvedArc(val center: Vec2, val radius: Float, val startAngle: Double, val sweepAngle: Double) {
    fun pointAt(t: Double): Vec2 {
        val a = startAngle + sweepAngle * t
        return Vec2((center.x + radius * cos(a)).toFloat(), (center.y + radius * sin(a)).toFloat())
    }
}

/** Flattens segments into a polyline (arcs sampled with at most [maxStepPx] chord length). */
fun flatten(start: Vec2, segments: List<PathSegment>, maxStepPx: Float = 2f): List<Vec2> {
    val out = ArrayList<Vec2>(segments.size * 4 + 1)
    out.add(start)
    var cur = start
    for (s in segments) {
        when (s) {
            is LineSegment -> out.add(s.end)
            is ArcSegment -> {
                val arc = s.resolve(cur)
                val len = abs(arc.sweepAngle) * arc.radius
                val n = max(2, min(720, ceil(len / maxStepPx).toInt()))
                for (i in 1 until n) out.add(arc.pointAt(i.toDouble() / n))
                out.add(s.end)
            }
        }
        cur = s.end
    }
    return out
}

/** Shoelace area of a closed polygon (absolute). */
fun polygonArea(points: List<Vec2>): Float {
    var a = 0.0
    for (i in points.indices) {
        val p = points[i]
        val q = points[(i + 1) % points.size]
        a += p.x.toDouble() * q.y - q.x.toDouble() * p.y
    }
    return abs(a / 2).toFloat()
}

/** Distance from [p] to segment ab. */
fun distanceToSegment(p: Vec2, a: Vec2, b: Vec2): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len2 = dx * dx + dy * dy
    if (len2 == 0f) return p.dist(a)
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
}

/** Even–odd point-in-polygon test. */
fun pointInPolygon(p: Vec2, poly: List<Vec2>): Boolean {
    var inside = false
    var j = poly.size - 1
    for (i in poly.indices) {
        val pi = poly[i]
        val pj = poly[j]
        if ((pi.y > p.y) != (pj.y > p.y)) {
            val xCross = (pj.x - pi.x) * (p.y - pi.y) / (pj.y - pi.y) + pi.x
            if (p.x < xCross) inside = !inside
        }
        j = i
    }
    return inside
}

/** Angle in degrees between two directions, 0..180. */
fun angleBetween(a: Vec2, b: Vec2): Double {
    val la = hypot(a.x, a.y)
    val lb = hypot(b.x, b.y)
    if (la == 0f || lb == 0f) return 0.0
    val c = ((a.x * b.x + a.y * b.y) / (la * lb)).toDouble().coerceIn(-1.0, 1.0)
    return acos(c) * 180.0 / PI
}
