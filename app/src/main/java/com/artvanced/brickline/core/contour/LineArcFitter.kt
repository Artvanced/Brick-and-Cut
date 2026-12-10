package com.artvanced.brickline.core.contour

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/** Ramer–Douglas–Peucker on an index range of a polyline, returning kept indices. */
object Rdp {

    /** Indices to keep for a closed polyline (first point always kept). */
    fun simplifyClosed(points: List<Vec2>, epsilon: Float): List<Int> {
        val n = points.size
        if (n < 4) return points.indices.toList()
        // Split at the point farthest from the first one, simplify both halves.
        var far = 0
        var farD = -1f
        for (i in 1 until n) {
            val d = points[0].dist(points[i])
            if (d > farD) { farD = d; far = i }
        }
        val keep = BooleanArray(n)
        keep[0] = true
        keep[far] = true
        simplify(points, 0, far, epsilon, keep)
        simplifyWrapped(points, far, n, epsilon, keep)
        return (0 until n).filter { keep[it] }
    }

    private fun simplify(p: List<Vec2>, from: Int, to: Int, eps: Float, keep: BooleanArray) {
        if (to <= from + 1) return
        var idx = -1
        var maxD = eps
        for (i in from + 1 until to) {
            val d = distanceToSegment(p[i], p[from], p[to])
            if (d > maxD) { maxD = d; idx = i }
        }
        if (idx >= 0) {
            keep[idx] = true
            simplify(p, from, idx, eps, keep)
            simplify(p, idx, to, eps, keep)
        }
    }

    /** Second half: from [from] to [n] where index n is point 0 again. */
    private fun simplifyWrapped(p: List<Vec2>, from: Int, n: Int, eps: Float, keep: BooleanArray) {
        if (n <= from + 1) return
        val endPt = p[0]
        var idx = -1
        var maxD = eps
        for (i in from + 1 until n) {
            val d = distanceToSegment(p[i], p[from], endPt)
            if (d > maxD) { maxD = d; idx = i }
        }
        if (idx >= 0) {
            keep[idx] = true
            simplify(p, from, idx, eps, keep)
            simplifyWrapped(p, idx, n, eps, keep)
        }
    }
}

/** Least-squares circle (Kåsa fit on centred coordinates). */
data class Circle(val cx: Double, val cy: Double, val r: Double) {
    fun residual(p: Vec2): Double = abs(hypot(p.x - cx, p.y - cy) - r)

    companion object {
        fun fit(points: List<Vec2>, from: Int, to: Int): Circle? {
            val n = to - from + 1
            if (n < 3) return null
            var mx = 0.0; var my = 0.0
            for (i in from..to) { mx += points[i].x; my += points[i].y }
            mx /= n; my /= n
            var suu = 0.0; var suv = 0.0; var svv = 0.0; var suuu = 0.0; var svvv = 0.0; var suvv = 0.0; var svuu = 0.0
            for (i in from..to) {
                val u = points[i].x - mx
                val v = points[i].y - my
                suu += u * u; suv += u * v; svv += v * v
                suuu += u * u * u; svvv += v * v * v; suvv += u * v * v; svuu += v * u * u
            }
            val det = suu * svv - suv * suv
            if (abs(det) < 1e-9) return null // collinear
            val b1 = 0.5 * (suuu + suvv)
            val b2 = 0.5 * (svvv + svuu)
            val uc = (b1 * svv - b2 * suv) / det
            val vc = (suu * b2 - suv * b1) / det
            val r = sqrt(uc * uc + vc * vc + (suu + svv) / n)
            return Circle(uc + mx, vc + my, r)
        }
    }
}

/**
 * Replaces a dense closed contour by ideal straight lines and circular arcs.
 *
 * 1. RDP breakpoints with tolerance ε.
 * 2. Starting at a breakpoint, greedily extend over following breakpoints as long as all dense
 *    points in between lie within ε of one fitted circle (monotonic angle, sweep < 300°). Spans
 *    covering at least two RDP pieces become arcs, everything else stays a line.
 * 3. A contour that is a circle as a whole becomes two half arcs.
 */
object LineArcFitter {

    data class Result(val start: Vec2, val segments: List<PathSegment>)

    fun fit(points: List<Vec2>, epsilon: Float, maxRadius: Float = 1e5f): Result {
        val eps = max(0.5f, epsilon)
        if (points.size < 3) return Result(points.first(), points.drop(1).map { LineSegment(it) } + LineSegment(points.first()))

        fullCircle(points, eps, maxRadius)?.let { return it }

        // Rotate so the contour starts at a "corner" (a breakpoint), duplicate start at the end.
        val bpRaw = Rdp.simplifyClosed(points, eps)
        val ring = points + points.first()
        val bps = bpRaw + points.size // breakpoint indices into ring, last == first point again

        val segments = ArrayList<PathSegment>()
        var i = 0
        while (i < bps.size - 1) {
            var bestJ = -1
            var bestCircle: Circle? = null
            var bestSweep = 0.0
            var j = i + 2
            while (j < bps.size) {
                val c = Circle.fit(ring, bps[i], bps[j]) ?: break
                if (c.r > maxRadius) break
                val sweep = checkArc(ring, bps[i], bps[j], c, eps) ?: break
                bestJ = j; bestCircle = c; bestSweep = sweep
                j++
            }
            if (bestJ > 0 && bestCircle != null) {
                val start = ring[bps[i]]
                val end = ring[bps[bestJ]]
                val chordHalf = start.dist(end) / 2f
                segments.add(
                    ArcSegment(
                        end = end,
                        radius = max(bestCircle.r.toFloat(), chordHalf),
                        largeArc = abs(bestSweep) > PI,
                        sweep = bestSweep > 0,
                    ),
                )
                i = bestJ
            } else {
                segments.add(LineSegment(ring[bps[i + 1]]))
                i++
            }
        }
        return Result(ring[bps[0]], segments)
    }

    /** Returns the signed sweep (radians) if points from..to form a clean arc on [c], else null. */
    private fun checkArc(p: List<Vec2>, from: Int, to: Int, c: Circle, eps: Float): Double? {
        var total = 0.0
        var prev = atan2(p[from].y - c.cy, p[from].x - c.cx)
        var maxBack = 0.0
        for (k in from..to) {
            if (c.residual(p[k]) > eps) return null
            if (k == from) continue
            val a = atan2(p[k].y - c.cy, p[k].x - c.cx)
            var d = a - prev
            if (d > PI) d -= 2 * PI
            if (d < -PI) d += 2 * PI
            total += d
            prev = a
            maxBack = maxOf(maxBack, if (total >= 0) -d else d)
        }
        // Must turn consistently and noticeably, and not close up on itself.
        val tolAngle = eps / c.r
        if (maxBack > tolAngle * 2 + 0.05) return null
        if (abs(total) < 0.17) return null // < ~10°: effectively straight, keep as line
        if (abs(total) > 300.0 * PI / 180.0) return null
        return total
    }

    private fun fullCircle(points: List<Vec2>, eps: Float, maxRadius: Float): Result? {
        if (points.size < 8) return null
        val c = Circle.fit(points, 0, points.size - 1) ?: return null
        if (c.r > maxRadius || c.r < 1.5) return null
        if (points.any { c.residual(it) > eps }) return null
        val a = points.first()
        val ang = atan2(a.y - c.cy, a.x - c.cx)
        val start = Vec2((c.cx + c.r * kotlin.math.cos(ang)).toFloat(), (c.cy + c.r * kotlin.math.sin(ang)).toFloat())
        val opposite = Vec2((2 * c.cx - start.x).toFloat(), (2 * c.cy - start.y).toFloat())
        // Orientation of the original points decides the sweep direction.
        var signed = 0.0
        for (i in points.indices) {
            val p = points[i]; val q = points[(i + 1) % points.size]
            signed += p.x.toDouble() * q.y - q.x.toDouble() * p.y
        }
        val sweep = signed > 0 // positive shoelace in y-down coords = clockwise on screen
        val r = c.r.toFloat()
        return Result(start, listOf(ArcSegment(opposite, r, false, sweep), ArcSegment(start, r, false, sweep)))
    }
}
