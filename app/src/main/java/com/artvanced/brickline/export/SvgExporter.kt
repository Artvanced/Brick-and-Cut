package com.artvanced.brickline.export

import com.artvanced.brickline.core.contour.ArcSegment
import com.artvanced.brickline.core.contour.LineSegment
import com.artvanced.brickline.core.contour.VectorContour
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Writes outlines as SVG for Inkscape, plotters and lasers.
 *
 * * With a scale (mm per pixel): `width`/`height` in mm and a viewBox in mm, so one user unit is
 *   exactly one millimetre and every program opens the file true to size.
 * * Without a scale: plain pixel units (`width`/`height` without unit = px).
 *
 * Only outlines: `fill="none"`, thin stroke, one `<path>` per contour. Lines/arcs mode uses
 * `L` and `A` commands; otherwise each contour is a closed polyline path.
 */
object SvgExporter {

    /** Stroke width in mm when a scale is set (hairline-ish, visible in every viewer). */
    const val STROKE_MM = 0.1

    data class Document(val width: Double, val height: Double, val unit: String, val scale: Double)

    fun document(widthPx: Int, heightPx: Int, mmPerPx: Double?): Document =
        if (mmPerPx != null && mmPerPx > 0) {
            Document(widthPx * mmPerPx, heightPx * mmPerPx, "mm", mmPerPx)
        } else {
            Document(widthPx.toDouble(), heightPx.toDouble(), "", 1.0)
        }

    fun export(contours: List<VectorContour>, widthPx: Int, heightPx: Int, mmPerPx: Double?): String {
        val doc = document(widthPx, heightPx, mmPerPx)
        val k = doc.scale
        val stroke = if (doc.unit == "mm") STROKE_MM else 1.0
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="no"?>""").append('\n')
        sb.append("<!-- BrickLine Cutliner: ${contours.size} Konturen")
        if (doc.unit == "mm") sb.append(", Maßstab ${fmt(k, 6)} mm/px") else sb.append(", ohne Maßstab (Pixel)")
        sb.append(" -->\n")
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" version=\"1.1\"")
        sb.append(" width=\"${fmt(doc.width)}${doc.unit}\" height=\"${fmt(doc.height)}${doc.unit}\"")
        sb.append(" viewBox=\"0 0 ${fmt(doc.width)} ${fmt(doc.height)}\">\n")
        sb.append("  <g id=\"contours\" fill=\"none\" stroke=\"#000000\" stroke-width=\"${fmt(stroke)}\"")
        sb.append(" stroke-linejoin=\"round\" stroke-linecap=\"round\">\n")
        for (c in contours) {
            sb.append("    <path id=\"c${c.id}\" fill=\"none\" d=\"")
            sb.append("M").append(fmt(c.start.x * k)).append(' ').append(fmt(c.start.y * k))
            c.segments.forEachIndexed { idx, s ->
                val isClosingLine = idx == c.segments.lastIndex && s is LineSegment && s.end == c.start
                when {
                    isClosingLine -> Unit // Z closes it
                    s is LineSegment -> sb.append(" L").append(fmt(s.end.x * k)).append(' ').append(fmt(s.end.y * k))
                    s is ArcSegment -> {
                        val r = fmt(s.radius * k)
                        sb.append(" A").append(r).append(' ').append(r).append(" 0 ")
                            .append(if (s.largeArc) '1' else '0').append(' ')
                            .append(if (s.sweep) '1' else '0').append(' ')
                            .append(fmt(s.end.x * k)).append(' ').append(fmt(s.end.y * k))
                    }
                }
            }
            sb.append(" Z\"/>\n")
        }
        sb.append("  </g>\n</svg>\n")
        return sb.toString()
    }

    /** Locale-independent number, at most [decimals] places, no trailing zeros. */
    fun fmt(v: Double, decimals: Int = 3): String {
        val bd = BigDecimal(v).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros()
        val s = bd.toPlainString()
        return if (s == "-0") "0" else s
    }

    private fun fmt(v: Float): String = fmt(v.toDouble())
}
