package com.artvanced.brickline.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.artvanced.brickline.R
import com.artvanced.brickline.core.color.LegoColor
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.mosaic.BillOfMaterials
import com.artvanced.brickline.core.mosaic.Mosaic
import com.artvanced.brickline.core.mosaic.MosaicRenderer
import java.io.OutputStream
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.min
import kotlin.math.pow

/**
 * A4 building instructions:
 *  1. cover with preview, dimensions, plate layout and colour legend (continued if long)
 *  2. one page per baseplate: grid with colour code per stud, coordinates, position in the whole
 */
class PdfExporter(private val context: Context) {

    private companion object {
        const val PAGE_W = 595 // A4 in PostScript points
        const val PAGE_H = 842
        const val MARGIN = 40f
        const val INK = 0xFF15171C.toInt()
        const val MUTED = 0xFF6B7080.toInt()
        const val HAIR = 0xFFD5D8DF.toInt()
        const val ACCENT = 0xFF0A7CFF.toInt()
    }

    private val regular: Typeface = ResourcesCompat.getFont(context, R.font.inter_regular) ?: Typeface.DEFAULT
    private val medium: Typeface = ResourcesCompat.getFont(context, R.font.inter_medium) ?: Typeface.DEFAULT
    private val semibold: Typeface = ResourcesCompat.getFont(context, R.font.inter_semibold) ?: Typeface.DEFAULT_BOLD
    private val nf = NumberFormat.getIntegerInstance(Locale.GERMANY)
    private val df = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 1 }

    private fun s(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun paint(size: Float, face: Typeface = regular, color: Int = INK, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; this.color = color; textAlign = align }

    /** Writes the building plan as A4 PDF. */
    fun write(m: Mosaic, out: OutputStream) {
        val doc = PdfDocument()
        pages(m).forEachIndexed { i, draw ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, i + 1).create())
            draw(page.canvas)
            doc.finishPage(page)
        }
        doc.writeTo(out)
        doc.close()
    }

    /** Page size in points. */
    val pageSize: Pair<Int, Int> get() = PAGE_W to PAGE_H

    /** All pages as draw functions on a canvas in A4 point coordinates. */
    fun pages(m: Mosaic): List<(Canvas) -> Unit> {
        val bom = m.billOfMaterials
        val grid = m.grid
        val plates = grid.sectionsX * grid.sectionsY
        val legendRowsCover = 16
        val legendRowsPerPage = 34
        val legendChunks = bom.entries.drop(legendRowsCover).chunked(legendRowsPerPage)
        val totalPages = 1 + legendChunks.size + plates
        val pages = ArrayList<(Canvas) -> Unit>(totalPages)

        // ---- Cover ----
        pages += { c ->
            var y = MARGIN + 18f
            c.drawText(s(R.string.app_name) + " · " + s(R.string.pdf_title), MARGIN, y, paint(20f, semibold))
            y += 22f
            c.drawText(s(R.string.pdf_size, m.width, m.height, df.format(grid.widthCm), df.format(grid.heightCm)), MARGIN, y, paint(11f, medium))
            y += 15f
            c.drawText(s(R.string.pdf_plates, grid.sectionsX, grid.sectionsY, grid.sectionSize), MARGIN, y, paint(10f, color = MUTED))
            y += 14f
            val partLabel = "${m.partType.partName} (${m.partType.partNumber})"
            c.drawText(s(R.string.pdf_parts, nf.format(bom.total), partLabel, bom.entries.size), MARGIN, y, paint(10f, color = MUTED))
            y += 16f

            // Preview with plate grid
            val boxW = PAGE_W - 2 * MARGIN
            val boxH = 330f
            val scale = min(boxW / m.width, boxH / m.height)
            val pw = m.width * scale
            val ph = m.height * scale
            val left = MARGIN + (boxW - pw) / 2
            val top = y
            val flat = MosaicRenderer.renderFlat(m, cellPx = (600 / maxOf(m.width, m.height)).coerceIn(1, 12))
            c.drawBitmap(flat, Rect(0, 0, flat.width, flat.height), RectF(left, top, left + pw, top + ph), Paint())
            flat.recycle()
            drawPlateGrid(c, m, left, top, scale, highlight = null)
            y = top + ph + 26f

            // Legend
            c.drawText(s(R.string.pdf_legend), MARGIN, y, paint(13f, semibold))
            y += 10f
            y = drawLegendHeader(c, y)
            bom.entries.take(legendRowsCover).forEach { e -> y = drawLegendRow(c, e.color, e.code, e.count, m.partType, y) }
            drawFooter(c, 1, totalPages)
        }

        // ---- Legend continuation ----
        legendChunks.forEachIndexed { idx, chunk ->
            pages += { c ->
                var y = MARGIN + 18f
                c.drawText(s(R.string.pdf_legend), MARGIN, y, paint(13f, semibold))
                y += 10f
                y = drawLegendHeader(c, y)
                chunk.forEach { e -> y = drawLegendRow(c, e.color, e.code, e.count, m.partType, y) }
                drawFooter(c, 2 + idx, totalPages)
            }
        }

        // ---- One page per plate ----
        for (py in 0 until grid.sectionsY) for (px in 0 until grid.sectionsX) {
            val pageNo = pages.size + 1
            pages += { c ->
                drawPlatePage(c, m, bom, px, py)
                drawFooter(c, pageNo, totalPages)
            }
        }
        return pages
    }

    private fun plateName(px: Int, py: Int): String = BillOfMaterials.codeFor(px) + (py + 1)

    private fun drawPlateGrid(c: Canvas, m: Mosaic, left: Float, top: Float, scale: Float, highlight: Pair<Int, Int>?) {
        val g = m.grid
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE; strokeWidth = 1.2f }
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x66000000; strokeWidth = 2.4f }
        val label = paint(min(11f, g.sectionSize * scale * 0.3f).coerceAtLeast(5f), semibold, Color.WHITE, Paint.Align.CENTER)
        val labelShadow = paint(label.textSize, semibold, 0xAA000000.toInt(), Paint.Align.CENTER)
        for (py in 0 until g.sectionsY) for (px in 0 until g.sectionsX) {
            val x0 = left + px * g.sectionSize * scale
            val y0 = top + py * g.sectionSize * scale
            val x1 = left + min(m.width, (px + 1) * g.sectionSize) * scale
            val y1 = top + min(m.height, (py + 1) * g.sectionSize) * scale
            val r = RectF(x0, y0, x1, y1)
            if (highlight == null) {
                c.drawRect(r, shadow)
                c.drawRect(r, line)
                val name = plateName(px, py)
                c.drawText(name, r.centerX() + 0.6f, r.centerY() + label.textSize / 3 + 0.6f, labelShadow)
                c.drawText(name, r.centerX(), r.centerY() + label.textSize / 3, label)
            } else {
                val active = highlight.first == px && highlight.second == py
                val fill = Paint().apply { color = if (active) ACCENT else 0xFFECEEF2.toInt() }
                c.drawRect(r, fill)
                c.drawRect(r, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE; strokeWidth = 1f })
            }
        }
    }

    private fun drawLegendHeader(c: Canvas, yStart: Float): Float {
        val y = yStart + 12f
        val p = paint(8f, medium, MUTED)
        c.drawText(s(R.string.parts_col_color), MARGIN + 26f, y, p)
        c.drawText(s(R.string.parts_col_code), MARGIN + 210f, y, p)
        c.drawText(s(R.string.pdf_col_lego), MARGIN + 255f, y, p)
        c.drawText(s(R.string.pdf_col_bricklink), MARGIN + 395f, y, p)
        p.textAlign = Paint.Align.RIGHT
        c.drawText(s(R.string.parts_col_count), PAGE_W - MARGIN, y, p)
        c.drawLine(MARGIN, y + 5f, PAGE_W - MARGIN, y + 5f, Paint().apply { color = HAIR; strokeWidth = 0.6f })
        return y + 7f
    }

    private fun drawLegendRow(c: Canvas, color: LegoColor, code: String, count: Int, part: PartType, yTop: Float): Float {
        val rowH = 19f
        val cy = yTop + rowH / 2 + 1f
        val sw = RectF(MARGIN, cy - 7f, MARGIN + 18f, cy + 7f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.argb }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; this.color = 0x33000000; strokeWidth = 0.6f }
        if (part == PartType.TILE_ROUND) {
            c.drawOval(sw, fill); c.drawOval(sw, border)
        } else {
            c.drawRoundRect(sw, 2.5f, 2.5f, fill); c.drawRoundRect(sw, 2.5f, 2.5f, border)
        }
        // code inside the swatch, with contrast
        val inSwatch = paint(7f, semibold, contrastText(color.argb), Paint.Align.CENTER)
        c.drawText(code, sw.centerX(), cy + 2.5f, inSwatch)
        val base = cy + 3.5f
        c.drawText(color.name, MARGIN + 26f, base, paint(9.5f, medium))
        c.drawText(code, MARGIN + 210f, base, paint(9.5f, semibold))
        c.drawText(color.legoName?.let { n -> color.legoId?.let { "$n ($it)" } ?: n } ?: "–", MARGIN + 255f, base, paint(8.5f, color = MUTED))
        c.drawText(color.bricklinkId?.toString() ?: "–", MARGIN + 395f, base, paint(8.5f, color = MUTED))
        c.drawText(nf.format(count), PAGE_W - MARGIN, base, paint(9.5f, semibold, align = Paint.Align.RIGHT))
        c.drawLine(MARGIN, yTop + rowH, PAGE_W - MARGIN, yTop + rowH, Paint().apply { this.color = HAIR; strokeWidth = 0.4f })
        return yTop + rowH
    }

    private fun drawPlatePage(c: Canvas, m: Mosaic, bom: BillOfMaterials, px: Int, py: Int) {
        val g = m.grid
        val s0x = px * g.sectionSize
        val s0y = py * g.sectionSize
        val cols = min(g.sectionSize, m.width - s0x)
        val rows = min(g.sectionSize, m.height - s0y)

        // Header
        var y = MARGIN + 16f
        c.drawText(s(R.string.pdf_plate, plateName(px, py), px + 1, py + 1), MARGIN, y, paint(16f, semibold))
        y += 16f
        c.drawText(s(R.string.pdf_plate_range, s0x + 1, s0x + cols, s0y + 1, s0y + rows), MARGIN, y, paint(9f, color = MUTED))

        // Mini map: position of this plate in the whole mosaic
        val mapW = 90f
        val mapH = 60f
        val mapScale = min(mapW / m.width, mapH / m.height)
        val mapLeft = PAGE_W - MARGIN - m.width * mapScale
        val mapTop = MARGIN
        drawPlateGrid(c, m, mapLeft, mapTop, mapScale, highlight = px to py)

        // Grid
        val labelBand = 14f
        val areaTop = MARGIN + 78f
        val areaW = PAGE_W - 2 * MARGIN - labelBand
        val areaH = PAGE_H - areaTop - MARGIN - 40f - labelBand
        val cell = min(areaW / g.sectionSize, areaH / g.sectionSize)
        val gx = MARGIN + labelBand + (areaW - cell * g.sectionSize) / 2
        val gy = areaTop + labelBand
        val fill = Paint()
        val maxCodeLen = bom.entries.maxOfOrNull { it.code.length } ?: 1
        val codeSize = cell * (if (maxCodeLen > 1) 0.40f else 0.52f)
        val codePaint = paint(codeSize, semibold, align = Paint.Align.CENTER)
        val round = m.partType == PartType.TILE_ROUND
        val cellRect = RectF()
        for (row in 0 until rows) for (col in 0 until cols) {
            val color = m.colorAt(s0x + col, s0y + row)
            val l = gx + col * cell
            val t = gy + row * cell
            fill.color = color.argb
            fill.isAntiAlias = round
            if (round) {
                cellRect.set(l + cell * 0.06f, t + cell * 0.06f, l + cell * 0.94f, t + cell * 0.94f)
                c.drawRect(l, t, l + cell, t + cell, Paint().apply { this.color = 0xFFE9EBEF.toInt() })
                c.drawOval(cellRect, fill)
            } else {
                c.drawRect(l, t, l + cell, t + cell, fill)
            }
            codePaint.color = contrastText(color.argb)
            c.drawText(bom.codeOf(color), l + cell / 2, t + cell / 2 + codeSize * 0.36f, codePaint)
        }
        // Grid lines: thin per stud, stronger every 8 studs
        val thin = Paint().apply { color = 0x55000000; strokeWidth = 0.3f }
        val bold = Paint().apply { color = 0xCC000000.toInt(); strokeWidth = 0.9f }
        for (i in 0..cols) c.drawLine(gx + i * cell, gy, gx + i * cell, gy + rows * cell, if (i % 8 == 0 || i == cols) bold else thin)
        for (i in 0..rows) c.drawLine(gx, gy + i * cell, gx + cols * cell, gy + i * cell, if (i % 8 == 0 || i == rows) bold else thin)

        // Coordinates (local 1..n, every stud if space allows)
        val coord = paint(min(7f, cell * 0.55f), medium, MUTED, Paint.Align.CENTER)
        val every = if (cell >= 9f) 1 else 2
        for (i in 0 until cols) if ((i + 1) % every == 0 || i == 0) {
            c.drawText("${i + 1}", gx + i * cell + cell / 2, gy - 4f, coord)
        }
        coord.textAlign = Paint.Align.RIGHT
        for (i in 0 until rows) if ((i + 1) % every == 0 || i == 0) {
            c.drawText("${i + 1}", gx - 3f, gy + i * cell + cell / 2 + coord.textSize / 3, coord)
        }

        // Colour codes used on this plate
        val used = HashMap<Int, Int>()
        for (row in 0 until rows) for (col in 0 until cols) {
            val id = m.colorAt(s0x + col, s0y + row).rebrickableId
            used[id] = (used[id] ?: 0) + 1
        }
        var lx = MARGIN
        val ly = gy + rows * cell + 22f
        val chip = paint(7.5f, medium)
        bom.entries.filter { it.color.rebrickableId in used }.forEach { e ->
            val text = "${e.code} ${e.color.name} ×${used[e.color.rebrickableId]}"
            val w = 12f + chip.measureText(text) + 10f
            if (lx + w > PAGE_W - MARGIN) return@forEach
            val r = RectF(lx, ly - 7f, lx + 9f, ly + 2f)
            c.drawRect(r, Paint().apply { color = e.color.argb })
            c.drawRect(r, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x33000000; strokeWidth = 0.5f })
            c.drawText(text, lx + 12f, ly + 1f, chip)
            lx += w
        }
    }

    private fun drawFooter(c: Canvas, page: Int, total: Int) {
        val p = paint(7.5f, color = MUTED)
        c.drawText(s(R.string.pdf_rgb_note), MARGIN, PAGE_H - 24f, p)
        p.textAlign = Paint.Align.RIGHT
        c.drawText(s(R.string.pdf_page, page, total), PAGE_W - MARGIN, PAGE_H - 24f, p)
    }

    /** Black or white, whichever has the higher WCAG contrast against [argb]. */
    private fun contrastText(argb: Int): Int {
        fun ch(v: Int): Double { val c = v / 255.0; return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4) }
        val l = 0.2126 * ch(Color.red(argb)) + 0.7152 * ch(Color.green(argb)) + 0.0722 * ch(Color.blue(argb))
        val withBlack = (l + 0.05) / 0.05
        val withWhite = 1.05 / (l + 0.05)
        return if (withBlack >= withWhite) Color.BLACK else Color.WHITE
    }
}
