package com.artvanced.brickline.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.min
import kotlin.math.roundToInt

/** Zoom/pan state shared by the image viewers. Coordinates: view = fitOffset + image·scale·zoom + pan. */
@Stable
class ZoomState {
    var zoom by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)

    fun reset() { zoom = 1f; pan = Offset.Zero }

    fun transform(centroid: Offset, panDelta: Offset, zoomDelta: Float, minZoom: Float = 1f, maxZoom: Float = 12f) {
        val newZoom = (zoom * zoomDelta).coerceIn(minZoom, maxZoom)
        val f = newZoom / zoom
        // Keep the content under the centroid fixed while zooming.
        pan = (pan - centroid) * f + centroid + panDelta
        zoom = newZoom
        // At fit size there is nothing to pan to; snap back to centre.
        if (newZoom <= minZoom + 1e-3f) pan = Offset.Zero
    }
}

/** Geometry helper: maps image pixels to view coordinates for a given container size. */
data class ImageFit(val imageSize: Size, val viewSize: Size, val zoom: Float, val pan: Offset) {
    val baseScale: Float = if (imageSize.width > 0 && imageSize.height > 0) {
        min(viewSize.width / imageSize.width, viewSize.height / imageSize.height)
    } else 1f
    val scale: Float get() = baseScale * zoom
    /** Centre the fitted image; zoom happens around the view origin, then pan. */
    private val fitOffset = Offset(
        (viewSize.width - imageSize.width * baseScale) / 2f,
        (viewSize.height - imageSize.height * baseScale) / 2f,
    )
    val origin: Offset get() = fitOffset * zoom + pan

    fun toView(p: Offset): Offset = origin + p * scale
    fun toImage(v: Offset): Offset = (v - origin) / scale
}

/** Pinch-zoom / pan / double-tap-to-reset image viewer. */
@Composable
fun ZoomableImage(
    image: ImageBitmap,
    modifier: Modifier = Modifier,
    state: ZoomState = remember { ZoomState() },
    filterQuality: FilterQuality = FilterQuality.Low,
    onTap: () -> Unit = {},
) {
    val tap by rememberUpdatedState(onTap)
    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ -> state.transform(centroid, pan, zoom) }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = { p ->
                        if (state.zoom > 1.01f) state.reset() else state.transform(p, Offset.Zero, 3f)
                    },
                )
            },
    ) {
        val fit = ImageFit(Size(image.width.toFloat(), image.height.toFloat()), size, state.zoom, state.pan)
        val o = fit.origin
        drawImage(
            image,
            dstOffset = IntOffset(o.x.roundToInt(), o.y.roundToInt()),
            dstSize = IntSize((image.width * fit.scale).roundToInt(), (image.height * fit.scale).roundToInt()),
            filterQuality = filterQuality,
        )
    }
}
