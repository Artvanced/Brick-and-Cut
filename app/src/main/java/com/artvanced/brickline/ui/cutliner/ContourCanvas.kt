package com.artvanced.brickline.ui.cutliner

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.artvanced.brickline.core.contour.Vec2
import com.artvanced.brickline.core.contour.VectorContour
import com.artvanced.brickline.ui.common.ImageFit
import com.artvanced.brickline.ui.common.ZoomState
import com.artvanced.brickline.ui.glass.GlassTheme
import kotlin.math.roundToInt

/** What the canvas overlays on top of the image (selection lasso, reference points). */
data class CanvasOverlay(
    val lasso: List<Vec2> = emptyList(),
    val scalePoints: List<Vec2> = emptyList(),
)

private fun List<Vec2>.toPath(close: Boolean): Path = Path().also { p ->
    if (isEmpty()) return@also
    p.moveTo(first().x, first().y)
    for (i in 1 until size) p.lineTo(this[i].x, this[i].y)
    if (close) p.close()
}

/**
 * Draws the working image (original / monochrome / none) and all contours, in image
 * coordinates mapped through [zoom]. Gesture handling is attached by the caller via [modifier].
 */
@Composable
fun ContourCanvas(
    image: ImageBitmap,
    mono: ImageBitmap?,
    view: CutView,
    contours: List<VectorContour>,
    selected: Set<Int>,
    zoom: ZoomState,
    overlay: CanvasOverlay,
    modifier: Modifier = Modifier,
) {
    val colors = GlassTheme.colors
    val paths = remember(contours) { contours.map { it.id to it.polyline.toPath(close = true) } }
    val paper = if (colors.isDark) Color(0xFF15171C) else Color.White
    val lineColor = if (view == CutView.Contours) colors.content else colors.contour
    Canvas(modifier) {
        val fit = ImageFit(Size(image.width.toFloat(), image.height.toFloat()), size, zoom.zoom, zoom.pan)
        val o = fit.origin
        val dstSize = IntSize((image.width * fit.scale).roundToInt(), (image.height * fit.scale).roundToInt())
        val dstOffset = IntOffset(o.x.roundToInt(), o.y.roundToInt())
        when (view) {
            CutView.Original -> drawImage(image, dstOffset = dstOffset, dstSize = dstSize, filterQuality = FilterQuality.Low)
            CutView.Mono -> drawImage(mono ?: image, dstOffset = dstOffset, dstSize = dstSize, filterQuality = FilterQuality.Low)
            CutView.Contours -> drawRect(paper, Offset(o.x, o.y), Size(dstSize.width.toFloat(), dstSize.height.toFloat()))
        }
        withTransform({
            translate(o.x, o.y)
            scale(fit.scale, fit.scale, pivot = Offset.Zero)
        }) {
            val px = 1f / fit.scale
            val thin = Stroke(width = 1.6.dp.toPx() * px, join = StrokeJoin.Round)
            val thick = Stroke(width = 3.2.dp.toPx() * px, join = StrokeJoin.Round)
            val halo = Stroke(width = 6.dp.toPx() * px, join = StrokeJoin.Round)
            for ((id, path) in paths) {
                if (id in selected) {
                    drawPath(path, colors.selection.copy(alpha = 0.35f), style = halo)
                    drawPath(path, colors.selection, style = thick)
                } else {
                    drawPath(path, lineColor, style = thin)
                }
            }
            if (overlay.lasso.size > 1) {
                val lp = overlay.lasso.toPath(close = false)
                drawPath(lp, colors.accent.copy(alpha = 0.12f))
                drawPath(
                    lp, colors.accent,
                    style = Stroke(
                        width = 2.dp.toPx() * px, cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx() * px, 6.dp.toPx() * px)),
                    ),
                )
            }
            val sp = overlay.scalePoints
            if (sp.size == 2) {
                drawLine(Color.White, Offset(sp[0].x, sp[0].y), Offset(sp[1].x, sp[1].y), 5.dp.toPx() * px, StrokeCap.Round)
                drawLine(colors.selection, Offset(sp[0].x, sp[0].y), Offset(sp[1].x, sp[1].y), 2.5.dp.toPx() * px, StrokeCap.Round)
            }
            for (p in sp) {
                drawCircle(Color.White, 9.dp.toPx() * px, Offset(p.x, p.y))
                drawCircle(colors.selection, 6.dp.toPx() * px, Offset(p.x, p.y))
            }
        }
    }
}
