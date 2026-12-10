package com.artvanced.brickline.core.image

import android.graphics.Bitmap
import kotlin.math.roundToInt

/** Crop rectangle in source-image pixels (left/top inclusive, right/bottom exclusive). */
data class CropRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    companion object {
        fun full(width: Int, height: Int) = CropRect(0f, 0f, width.toFloat(), height.toFloat())

        /** Largest rectangle of [aspect] (w/h) centred inside [outer]. */
        fun centeredWithAspect(outer: CropRect, aspect: Float): CropRect {
            val outerAspect = outer.width / outer.height
            return if (outerAspect > aspect) {
                val w = outer.height * aspect
                val l = outer.left + (outer.width - w) / 2
                CropRect(l, outer.top, l + w, outer.bottom)
            } else {
                val h = outer.width / aspect
                val t = outer.top + (outer.height - h) / 2
                CropRect(outer.left, t, outer.right, t + h)
            }
        }
    }
}

fun Bitmap.crop(rect: CropRect): Bitmap {
    val l = rect.left.roundToInt().coerceIn(0, width - 1)
    val t = rect.top.roundToInt().coerceIn(0, height - 1)
    val r = rect.right.roundToInt().coerceIn(l + 1, width)
    val b = rect.bottom.roundToInt().coerceIn(t + 1, height)
    if (l == 0 && t == 0 && r == width && b == height) return this
    return Bitmap.createBitmap(this, l, t, r - l, b - t)
}
