package com.artvanced.brickline.ui.common

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.artvanced.brickline.R
import com.artvanced.brickline.core.image.CropRect
import com.artvanced.brickline.ui.glass.GlassButton
import com.artvanced.brickline.ui.glass.GlassButtonStyle
import com.artvanced.brickline.ui.glass.GlassIconButton
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.GlassSegmented
import com.artvanced.brickline.ui.glass.glass
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** An aspect option for the crop tool; [aspect] = width / height, null = free. */
data class CropAspect(val label: String, val aspect: Float?)

private enum class DragTarget { None, Move, TopLeft, TopRight, BottomLeft, BottomRight }

/**
 * Full-screen crop editor. Drag the corners to resize, drag inside to move.
 */
@Composable
fun CropScreen(
    bitmap: Bitmap,
    initial: CropRect?,
    aspects: List<CropAspect>,
    onCancel: () -> Unit,
    onConfirm: (CropRect) -> Unit,
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val iw = bitmap.width.toFloat()
    val ih = bitmap.height.toFloat()
    var aspect by remember { mutableStateOf(aspects.first()) }
    var crop by remember { mutableStateOf(initial ?: CropRect.full(bitmap.width, bitmap.height)) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    fun applyAspect(option: CropAspect) {
        aspect = option
        option.aspect?.let { a -> crop = CropRect.centeredWithAspect(crop, a) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(start = 20.dp, end = 20.dp, top = 84.dp, bottom = 150.dp)
                .onSizeChanged { viewSize = it },
        ) {
            if (viewSize.width > 0) {
                val scale = min(viewSize.width / iw, viewSize.height / ih)
                val ox = (viewSize.width - iw * scale) / 2
                val oy = (viewSize.height - ih * scale) / 2
                val handleRadiusPx = with(androidx.compose.ui.platform.LocalDensity.current) { 32.dp.toPx() }
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(scale, aspect) {
                            var target = DragTarget.None
                            detectDragGestures(
                                onDragStart = { p ->
                                    val r = Rect(ox + crop.left * scale, oy + crop.top * scale, ox + crop.right * scale, oy + crop.bottom * scale)
                                    val corners = listOf(
                                        DragTarget.TopLeft to r.topLeft, DragTarget.TopRight to r.topRight,
                                        DragTarget.BottomLeft to r.bottomLeft, DragTarget.BottomRight to r.bottomRight,
                                    )
                                    val nearest = corners.minBy { (_, c) -> hypot(c.x - p.x, c.y - p.y) }
                                    target = when {
                                        hypot(nearest.second.x - p.x, nearest.second.y - p.y) < handleRadiusPx -> nearest.first
                                        r.contains(p) -> DragTarget.Move
                                        else -> DragTarget.None
                                    }
                                },
                            ) { change, drag ->
                                change.consume()
                                crop = dragCrop(crop, target, drag.x / scale, drag.y / scale, iw, ih, aspect.aspect)
                            }
                        },
                ) {
                    drawImage(
                        imageBitmap,
                        dstOffset = IntOffset(ox.roundToInt(), oy.roundToInt()),
                        dstSize = IntSize((iw * scale).roundToInt(), (ih * scale).roundToInt()),
                    )
                    val r = Rect(ox + crop.left * scale, oy + crop.top * scale, ox + crop.right * scale, oy + crop.bottom * scale)
                    val hole = Path().apply { addRect(r) }
                    clipPath(hole, ClipOp.Difference) {
                        drawRect(Color.Black.copy(alpha = 0.6f), Offset(ox, oy), Size(iw * scale, ih * scale))
                    }
                    // Rule of thirds
                    for (i in 1..2) {
                        val x = r.left + r.width * i / 3
                        val y = r.top + r.height * i / 3
                        drawLine(Color.White.copy(alpha = 0.45f), Offset(x, r.top), Offset(x, r.bottom), 1f)
                        drawLine(Color.White.copy(alpha = 0.45f), Offset(r.left, y), Offset(r.right, y), 1f)
                    }
                    drawRect(Color.White, r.topLeft, r.size, style = Stroke(1.5.dp.toPx()))
                    val len = 22.dp.toPx()
                    val w = 4.dp.toPx()
                    listOf(
                        Triple(r.topLeft, 1f, 1f), Triple(r.topRight, -1f, 1f),
                        Triple(r.bottomLeft, 1f, -1f), Triple(r.bottomRight, -1f, -1f),
                    ).forEach { (c, sx, sy) ->
                        drawLine(Color.White, c, Offset(c.x + sx * len, c.y), w)
                        drawLine(Color.White, c, Offset(c.x, c.y + sy * len), w)
                    }
                }
            }
        }

        Row(
            Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(GlassIcons.Close, stringResource(R.string.action_cancel), onCancel)
            GlassButton(
                text = stringResource(R.string.crop_reset),
                onClick = {
                    val full = CropRect.full(bitmap.width, bitmap.height)
                    crop = aspect.aspect?.let { CropRect.centeredWithAspect(full, it) } ?: full
                },
            )
            GlassIconButton(GlassIcons.Check, stringResource(R.string.action_apply), { onConfirm(crop) }, style = GlassButtonStyle.Accent)
        }

        if (aspects.size > 1) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(start = 24.dp, end = 24.dp, bottom = 40.dp)
                    .widthIn(max = 420.dp)
                    .glass()
                    .padding(8.dp),
            ) {
                GlassSegmented(aspects, aspect, { it.label }, ::applyAspect)
            }
        }
    }
}

private fun dragCrop(
    c: CropRect,
    target: DragTarget,
    dx: Float,
    dy: Float,
    iw: Float,
    ih: Float,
    aspect: Float?,
): CropRect {
    val minSize = max(24f, min(iw, ih) * 0.04f)
    return when (target) {
        DragTarget.None -> c
        DragTarget.Move -> {
            val nx = (c.left + dx).coerceIn(0f, iw - c.width)
            val ny = (c.top + dy).coerceIn(0f, ih - c.height)
            CropRect(nx, ny, nx + c.width, ny + c.height)
        }
        else -> {
            // Anchor = opposite corner.
            val left = target == DragTarget.TopLeft || target == DragTarget.BottomLeft
            val top = target == DragTarget.TopLeft || target == DragTarget.TopRight
            val ax = if (left) c.right else c.left
            val ay = if (top) c.bottom else c.top
            var px = (if (left) c.left else c.right) + dx
            var py = (if (top) c.top else c.bottom) + dy
            px = px.coerceIn(0f, iw)
            py = py.coerceIn(0f, ih)
            var w = max(minSize, abs(px - ax))
            var h = max(minSize, abs(py - ay))
            if (aspect != null) {
                if (w / h > aspect) w = h * aspect else h = w / aspect
                val maxW = if (left) ax else iw - ax
                val maxH = if (top) ay else ih - ay
                if (w > maxW) { w = maxW; h = w / aspect }
                if (h > maxH) { h = maxH; w = h * aspect }
            }
            val l = if (left) ax - w else ax
            val t = if (top) ay - h else ay
            CropRect(l.coerceAtLeast(0f), t.coerceAtLeast(0f), min(l + w, iw), min(t + h, ih))
        }
    }
}
