package com.artvanced.brickline

import android.app.Application
import android.content.Context
import com.artvanced.brickline.core.color.PaletteRepository
import com.artvanced.brickline.core.image.ImageLoader
import com.artvanced.brickline.export.ExportFiles
import com.artvanced.brickline.export.PdfExporter

/** Manual dependency container (no DI framework). */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val imageLoader = ImageLoader(appContext)
    val paletteRepository = PaletteRepository { name ->
        appContext.assets.open(name).bufferedReader().use { it.readText() }
    }
    val exportFiles = ExportFiles(appContext)
    val pdfExporter by lazy { PdfExporter(appContext) }
}

class BrickLineApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as BrickLineApp).container
