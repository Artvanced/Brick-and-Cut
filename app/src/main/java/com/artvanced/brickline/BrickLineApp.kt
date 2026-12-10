package com.artvanced.brickline

import android.app.Application
import android.content.Context
import com.artvanced.brickline.core.image.ImageLoader

/** Manual dependency container (no DI framework). */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val imageLoader = ImageLoader(appContext)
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
