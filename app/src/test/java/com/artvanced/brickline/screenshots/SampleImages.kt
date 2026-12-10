package com.artvanced.brickline.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.artvanced.brickline.core.contour.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** Synthetic demo pictures (no third-party photos in the repository). */
object SampleImages {

    /** A closed outline; [hole] outlines are cut out of the shape before them. */
    class Outline(val points: List<Vec2>, val hole: Boolean)

    fun landscape(): Bitmap {
        val w = 1600; val h = 1200
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val horizon = 760f
        p.shader = LinearGradient(0f, 0f, 0f, horizon,
            intArrayOf(Color.rgb(28, 42, 102), Color.rgb(116, 72, 150), Color.rgb(236, 112, 92), Color.rgb(252, 196, 110)),
            floatArrayOf(0f, 0.45f, 0.8f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), horizon, p)
        p.shader = RadialGradient(1040f, 600f, 260f, Color.argb(160, 255, 236, 170), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(1040f, 600f, 260f, p)
        p.shader = null
        p.color = Color.rgb(255, 238, 180)
        c.drawCircle(1040f, 600f, 130f, p)

        fun ridge(base: Float, amp: Float, phase: Float, freq: Float, color: Int) {
            val path = Path().apply {
                moveTo(0f, h.toFloat())
                var x = 0f
                while (x <= w) {
                    val y = base - amp * (0.6f * sin(x * freq + phase) + 0.4f * sin(x * freq * 2.3f + phase * 1.7f)).toFloat()
                    lineTo(x, y); x += 8f
                }
                lineTo(w.toFloat(), h.toFloat()); close()
            }
            p.color = color
            c.drawPath(path, p)
        }
        ridge(600f, 140f, 0.4f, 0.0042f, Color.rgb(92, 64, 128))
        ridge(680f, 110f, 2.1f, 0.0061f, Color.rgb(58, 44, 96))
        // Lake with reflection
        p.shader = LinearGradient(0f, horizon, 0f, h.toFloat(),
            intArrayOf(Color.rgb(240, 150, 110), Color.rgb(64, 70, 130), Color.rgb(24, 36, 80)),
            floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, horizon, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = Color.argb(150, 255, 230, 170)
        for (i in 0 until 7) {
            val y = horizon + 30 + i * 34f
            val half = 120f - i * 12f
            c.drawRoundRect(1040 - half, y, 1040 + half, y + 10f, 5f, 5f, p)
        }
        // Foreground hill and trees
        ridge(1060f, 70f, 5.0f, 0.0035f, Color.rgb(30, 70, 54))
        p.color = Color.rgb(18, 46, 38)
        for ((x, s) in listOf(180f to 1.0f, 300f to 0.8f, 1380f to 1.1f, 1480f to 0.75f)) {
            val top = 1000f - 260f * s
            c.drawPath(Path().apply { moveTo(x, top); lineTo(x - 70 * s, 1060f); lineTo(x + 70 * s, 1060f); close() }, p)
        }
        return bmp
    }

    // ---- Stencil for the Cutliner -------------------------------------------------------------

    private fun circle(cx: Float, cy: Float, r: Float, hole: Boolean): Outline {
        val n = max(32, (2 * PI * r).toInt())
        return Outline(List(n) { i ->
            val a = 2 * PI * i / n
            Vec2(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat())
        }, hole)
    }

    private fun polygon(corners: List<Vec2>, hole: Boolean = false): Outline {
        val pts = ArrayList<Vec2>()
        for (i in corners.indices) {
            val a = corners[i]; val b = corners[(i + 1) % corners.size]
            val n = max(1, hypot(b.x - a.x, b.y - a.y).toInt())
            for (k in 0 until n) pts += Vec2(a.x + (b.x - a.x) * k / n, a.y + (b.y - a.y) * k / n)
        }
        return Outline(pts, hole)
    }

    private fun star(cx: Float, cy: Float, ro: Float, ri: Float) = polygon(List(10) { i ->
        val r = if (i % 2 == 0) ro else ri
        val a = -PI / 2 + PI * i / 5
        Vec2(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat())
    })

    fun stencilShapes(): List<Outline> = listOf(
        circle(330f, 330f, 200f, false), circle(330f, 330f, 115f, true),
        polygon(listOf(Vec2(640f, 150f), Vec2(1070f, 150f), Vec2(1070f, 430f), Vec2(640f, 430f))),
        circle(855f, 290f, 85f, true),
        polygon(listOf(Vec2(110f, 820f), Vec2(330f, 590f), Vec2(550f, 820f))),
        star(860f, 690f, 175f, 75f),
    )

    fun stencil(): Bitmap {
        val w = 1200; val h = 900
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.rgb(244, 240, 232), Color.rgb(222, 216, 204), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = Color.rgb(34, 32, 38)
        val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
        for (o in stencilShapes()) {
            path.moveTo(o.points[0].x, o.points[0].y)
            for (i in 1 until o.points.size) path.lineTo(o.points[i].x, o.points[i].y)
            path.close()
        }
        c.drawPath(path, p)
        return bmp
    }
}
