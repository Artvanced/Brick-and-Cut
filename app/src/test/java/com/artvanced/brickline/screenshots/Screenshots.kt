package com.artvanced.brickline.screenshots

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.contour.Vec2
import com.artvanced.brickline.export.SvgExporter
import com.artvanced.brickline.ui.cutliner.CutTool
import com.artvanced.brickline.ui.cutliner.CutView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.artvanced.brickline.BrickLineApp
import com.artvanced.brickline.MainActivity
import com.artvanced.brickline.core.image.CropRect
import com.artvanced.brickline.ui.brickifier.BrickifierViewModel
import com.artvanced.brickline.ui.cutliner.CutlinerViewModel
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/**
 * Renders README screenshots on the JVM (Robolectric, software rendering: no real blur). Opt-in:
 * `./gradlew testDebugUnitTest --tests '*Screenshot*' -Dbrickline.screenshotDir=$PWD/docs/screenshots`
 *
 * One class per screen: Compose keeps global state between Robolectric tests in the same JVM, so
 * the build forks a fresh JVM per test class in screenshot mode.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
abstract class ScreenshotBase {

    protected fun brickifierShots(dark: Boolean) {
        assumeTrue(outDir != null)
        val activity = launch(0)
        val vm = ViewModelProvider(activity)[BrickifierViewModel::class.java]
        val img = SampleImages.landscape()
        vm.loadImage(writeImage("landscape.png", img))
        pump(until = { vm.state.value.cropping })
        vm.applyCrop(CropRect.full(img.width, img.height))
        pump(until = { vm.state.value.preview != null && !vm.state.value.computing })
        if (dark) {
            vm.setPartType(PartType.TILE_ROUND)
            pump(until = { vm.state.value.mosaic?.partType == PartType.TILE_ROUND && !vm.state.value.computing })
        } else {
            capture(activity, "brickifier-settings")
        }
        tapCanvas(activity)
        capture(activity, if (dark) "brickifier-dark" else "brickifier")
    }

    protected val outDir: File? = System.getProperty("brickline.screenshotDir")?.let { File(it).apply { mkdirs() } }

    protected fun pump(ms: Long = 50, until: () -> Boolean = { false }, max: Long = 20_000) {
        val end = System.currentTimeMillis() + max
        do {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
            Thread.sleep(15)
        } while (!until() && System.currentTimeMillis() < end)
    }

    protected fun settle() = repeat(60) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32)) }

    protected fun capture(activity: MainActivity, name: String) {
        settle()
        val root = activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Taps the work area near the top (above any sheet) – collapses the settings sheet. */
    protected fun tapCanvas(activity: MainActivity) {
        val root = activity.window.decorView
        val x = root.width / 2f
        val y = root.height * 0.18f
        val t = SystemClock.uptimeMillis()
        root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
        root.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0))
        pump(max = 600)
    }

    protected fun launch(tab: Int): MainActivity {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_TAB, tab)
        val activity = Robolectric.buildActivity(MainActivity::class.java, intent).setup().get()
        pump(until = { false }, max = 300)
        return activity
    }

    protected fun writeImage(name: String, bmp: Bitmap): Uri {
        val f = File(ApplicationProvider.getApplicationContext<BrickLineApp>().cacheDir, name)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(f)
    }
}

class EmptyStateScreenshot : ScreenshotBase() {
    @Test
    fun emptyStates() {
        assumeTrue(outDir != null)
        capture(launch(0), "brickifier-empty")
    }
}

class BrickifierScreenshot : ScreenshotBase() {
    @Test
    fun brickifierLight() = brickifierShots(dark = false)
}

class BrickifierDarkScreenshot : ScreenshotBase() {
    @Test
    @Config(qualifiers = "+night")
    fun brickifierDark() = brickifierShots(dark = true)
}

class CutlinerScreenshot : ScreenshotBase() {
    @Test
    fun cutliner() {
        assumeTrue(outDir != null)
        val app = ApplicationProvider.getApplicationContext<BrickLineApp>()
        app.container.contourEngineFactory = { ShapeContourEngine(SampleImages.stencilShapes()) }
        val activity = launch(1)
        val vm = ViewModelProvider(activity)[CutlinerViewModel::class.java]
        val img = SampleImages.stencil()
        vm.loadImage(writeImage("stencil.png", img))
        pump(until = { vm.state.value.cropping })
        vm.cancelCrop()
        vm.setLinesAndArcs(true)
        pump(until = { vm.state.value.contours.isNotEmpty() && !vm.state.value.computing })
        capture(activity, "cutliner-settings")

        tapCanvas(activity)
        // Reference: rectangle width 430 px = 86 mm → 0.2 mm/px.
        vm.setTool(CutTool.Scale)
        vm.tapAt(Vec2(640f, 150f), 10f)
        vm.tapAt(Vec2(1070f, 150f), 10f)
        vm.confirmScale(86.0)
        vm.setView(CutView.Contours)
        vm.tapAt(Vec2(530f, 330f), 12f)  // outer ring
        vm.tapAt(Vec2(860f, 515f), 12f)  // star tip
        capture(activity, "cutliner")
        File(outDir, "cutliner-sample.svg").writeText(
            SvgExporter.export(vm.state.value.contours, img.width, img.height, vm.state.value.mmPerPx),
        )
    }
}
