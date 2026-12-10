package com.artvanced.brickline.core.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** Longest edge used for all processing. */
const val MAX_PROCESSING_EDGE = 2048

/**
 * Decodes photos from the picker or camera, applies EXIF rotation and scales them so the long
 * edge is at most [MAX_PROCESSING_EDGE] pixels. Output is always mutable-safe ARGB_8888.
 */
class ImageLoader(private val context: Context) {

    suspend fun load(uri: Uri, maxEdge: Int = MAX_PROCESSING_EDGE): Bitmap = withContext(Dispatchers.IO) {
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeWithImageDecoder(uri, maxEdge)
        } else {
            decodeLegacy(uri, maxEdge)
        }
        withContext(Dispatchers.Default) { scaleToMaxEdge(decoded, maxEdge) }
    }

    private fun decodeWithImageDecoder(uri: Uri, maxEdge: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        // ImageDecoder honours EXIF orientation by itself.
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val w = info.size.width
            val h = info.size.height
            val long = max(w, h)
            if (long > maxEdge) {
                val f = maxEdge.toFloat() / long
                decoder.setTargetSize((w * f).roundToInt().coerceAtLeast(1), (h * f).roundToInt().coerceAtLeast(1))
            }
        }
    }

    private fun decodeLegacy(uri: Uri, maxEdge: Int): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Bild konnte nicht gelesen werden" }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("Bild konnte nicht dekodiert werden")
        val orientation = runCatching {
            resolver.openInputStream(uri).use { stream ->
                ExifInterface(requireNotNull(stream)).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        return applyExifOrientation(bitmap, orientation)
    }

    companion object {
        fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
            val m = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
                else -> return bitmap
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        }

        /** Scales down (never up) so that the long edge is at most [maxEdge]; forces ARGB_8888. */
        fun scaleToMaxEdge(src: Bitmap, maxEdge: Int): Bitmap {
            val argb = if (src.config != Bitmap.Config.ARGB_8888) src.copy(Bitmap.Config.ARGB_8888, false) else src
            val long = max(argb.width, argb.height)
            if (long <= maxEdge) return argb
            val f = maxEdge.toFloat() / long
            return Bitmap.createScaledBitmap(
                argb,
                (argb.width * f).roundToInt().coerceAtLeast(1),
                (argb.height * f).roundToInt().coerceAtLeast(1),
                true,
            )
        }
    }
}
