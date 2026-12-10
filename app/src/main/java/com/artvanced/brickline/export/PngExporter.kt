package com.artvanced.brickline.export

import android.graphics.Bitmap
import com.artvanced.brickline.core.mosaic.Mosaic
import com.artvanced.brickline.core.mosaic.MosaicRenderer
import java.io.OutputStream

object PngExporter {

    /** Flat preview: one solid square of 10 px per stud. */
    fun writePreview(m: Mosaic, out: OutputStream) {
        val bmp = MosaicRenderer.renderFlat(m, cellPx = 10)
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
    }

    /** High resolution with the part look (tiles / round dots), long edge ≤ 8192 px. */
    fun writeHiRes(m: Mosaic, out: OutputStream) {
        val bmp = MosaicRenderer.renderParts(m, MosaicRenderer.hiResCellSize(m))
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
    }
}
