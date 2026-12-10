package com.artvanced.brickline.core.mosaic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.artvanced.brickline.core.color.PartType
import kotlin.math.max
import kotlin.math.min

/** Renders a [Mosaic] into a bitmap, either as flat colour cells or with the part look. */
object MosaicRenderer {

    /** Baseplate colour visible between round tiles / in the tile joints. */
    private const val BASEPLATE = 0xFF2E3134.toInt()
    private const val JOINT = 0xFF17181A.toInt()

    /** Cell size so that the long edge is about [targetEdge] px. */
    fun cellSizeFor(m: Mosaic, targetEdge: Int, min: Int = 2, max: Int = 48): Int =
        (targetEdge / max(m.width, m.height)).coerceIn(min, max)

    /** One solid square per stud, no part shapes. */
    fun renderFlat(m: Mosaic, cellPx: Int): Bitmap {
        val w = m.width * cellPx
        val h = m.height * cellPx
        val argb = IntArray(m.colors.size) { m.colors[it].argb }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val row = IntArray(w)
        for (y in 0 until m.height) {
            for (x in 0 until m.width) {
                val c = argb[m.indices[y * m.width + x]]
                row.fill(c, x * cellPx, x * cellPx + cellPx)
            }
            for (k in 0 until cellPx) bmp.setPixels(row, 0, w, 0, y * cellPx + k, w, 1)
        }
        return bmp
    }

    /** Studs rendered as square tiles or round dots on a baseplate, with light and shadow. */
    fun renderParts(m: Mosaic, cellPx: Int): Bitmap {
        if (cellPx < 5) return renderFlat(m, cellPx)
        val w = m.width * cellPx
        val h = m.height * cellPx
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = Color.argb(70, 255, 255, 255)
            strokeWidth = max(1f, cellPx * 0.07f); strokeCap = Paint.Cap.ROUND
        }
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = Color.argb(60, 0, 0, 0)
            strokeWidth = max(1f, cellPx * 0.07f); strokeCap = Paint.Cap.ROUND
        }
        val c = cellPx.toFloat()
        val rect = RectF()
        when (m.partType) {
            PartType.TILE_SQUARE -> {
                canvas.drawColor(JOINT)
                val gap = max(0.5f, c * 0.045f)
                val radius = c * 0.1f
                val inset = gap + light.strokeWidth / 2
                for (y in 0 until m.height) for (x in 0 until m.width) {
                    val col = m.colors[m.indices[y * m.width + x]]
                    val l = x * c; val t = y * c
                    rect.set(l + gap, t + gap, l + c - gap, t + c - gap)
                    fill.color = col.argb
                    canvas.drawRoundRect(rect, radius, radius, fill)
                    canvas.drawLine(l + inset + radius, t + inset, l + c - inset - radius, t + inset, light)
                    canvas.drawLine(l + inset, t + inset + radius, l + inset, t + c - inset - radius, light)
                    canvas.drawLine(l + inset + radius, t + c - inset, l + c - inset - radius, t + c - inset, shade)
                    canvas.drawLine(l + c - inset, t + inset + radius, l + c - inset, t + c - inset - radius, shade)
                }
            }
            PartType.TILE_ROUND -> {
                canvas.drawColor(BASEPLATE)
                val stud = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) }
                val r = c * 0.46f
                val arcInset = c / 2 - r + light.strokeWidth
                for (y in 0 until m.height) for (x in 0 until m.width) {
                    val col = m.colors[m.indices[y * m.width + x]]
                    val cx = x * c + c / 2; val cy = y * c + c / 2
                    // Hint of the baseplate stud grid in the corners
                    canvas.drawCircle(x * c, y * c, c * 0.06f, stud)
                    fill.color = col.argb
                    canvas.drawCircle(cx, cy, r, fill)
                    rect.set(x * c + arcInset, y * c + arcInset, x * c + c - arcInset, y * c + c - arcInset)
                    canvas.drawArc(rect, 190f, 80f, false, light)
                    canvas.drawArc(rect, 10f, 80f, false, shade)
                }
            }
        }
        return bmp
    }

    /** Long-edge pixel cap for high-resolution exports. */
    fun hiResCellSize(m: Mosaic, maxEdge: Int = 8192, preferred: Int = 40): Int =
        min(preferred, max(5, maxEdge / max(m.width, m.height)))
}
