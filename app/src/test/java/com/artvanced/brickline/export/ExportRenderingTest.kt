package com.artvanced.brickline.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.color.TestPalette
import com.artvanced.brickline.core.mosaic.GridSpec
import com.artvanced.brickline.core.mosaic.ImageAdjustments
import com.artvanced.brickline.core.mosaic.MosaicEngine
import com.artvanced.brickline.core.mosaic.MosaicRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** Renders real PNG/PDF exports on the JVM (Robolectric native graphics). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExportRenderingTest {

    private fun mosaic(part: PartType) = runBlocking {
        val w = 120; val h = 80
        val px = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            val r = (x * 255 / w); val g = (y * 255 / h); val b = 128
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val colors = TestPalette.palette.forPart(part, false).filter { it.isSolid }
        MosaicEngine().compute(
            MosaicRequest(px, w, h, 0f, 0f, w.toFloat(), h.toFloat(), GridSpec(16, 3, 2), part, colors,
                maxColors = 12, dithering = false, adjustments = ImageAdjustments()),
        )
    }

    @Test
    fun pngExportsDecode() {
        val m = mosaic(PartType.TILE_ROUND)
        val flat = ByteArrayOutputStream().also { PngExporter.writePreview(m, it) }.toByteArray()
        val bmp = BitmapFactory.decodeByteArray(flat, 0, flat.size)
        assertEquals(48 * 10, bmp.width)
        assertEquals(32 * 10, bmp.height)
        val hi = ByteArrayOutputStream().also { PngExporter.writeHiRes(m, it) }.toByteArray()
        assertTrue(hi.size > flat.size)
        outDir()?.let { File(it, "mosaic-round-hires.png").writeBytes(hi) }
    }

    @Test
    fun buildingPlanHasCoverPlusOnePagePerPlate() {
        // PdfDocument has no native backend in Robolectric, so the very same page drawing code is
        // rendered into bitmaps instead.
        val m = mosaic(PartType.TILE_SQUARE)
        val exporter = PdfExporter(ApplicationProvider.getApplicationContext())
        val pages = exporter.pages(m)
        assertEquals(1 + 6, pages.size)
        val (w, h) = exporter.pageSize
        pages.forEachIndexed { i, draw ->
            val bmp = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            canvas.scale(2f, 2f)
            draw(canvas)
            if (i <= 1) outDir()?.let { dir ->
                File(dir, "bauplan-seite-${i + 1}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    /** Set -Dbrickline.exportDir=/path to keep the files for a manual look. */
    private fun outDir(): File? = System.getProperty("brickline.exportDir")?.let { File(it).apply { mkdirs() } }
}
