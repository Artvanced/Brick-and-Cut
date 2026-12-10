package com.artvanced.brickline.ui.glass

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

/**
 * Thin line icons drawn on a 24×24 grid (SF-Symbols-like, matching the glass look).
 * Hand-built so the app needs no icon library.
 */
object GlassIcons {

    private fun icon(name: String, stroke: Float = 1.8f, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, false, true, cx + r, cy)
        arcTo(r, r, 0f, false, true, cx - r, cy)
        close()
    }

    private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        moveTo(l + rad, t)
        lineTo(r - rad, t)
        arcTo(rad, rad, 0f, false, true, r, t + rad)
        lineTo(r, b - rad)
        arcTo(rad, rad, 0f, false, true, r - rad, b)
        lineTo(l + rad, b)
        arcTo(rad, rad, 0f, false, true, l, b - rad)
        lineTo(l, t + rad)
        arcTo(rad, rad, 0f, false, true, l + rad, t)
        close()
    }

    val Camera = icon("camera") {
        moveTo(3f, 8.5f)
        arcTo(2f, 2f, 0f, false, true, 5f, 6.5f)
        lineTo(7.5f, 6.5f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(16.5f, 6.5f); lineTo(19f, 6.5f)
        arcTo(2f, 2f, 0f, false, true, 21f, 8.5f)
        lineTo(21f, 17.5f)
        arcTo(2f, 2f, 0f, false, true, 19f, 19.5f)
        lineTo(5f, 19.5f)
        arcTo(2f, 2f, 0f, false, true, 3f, 17.5f)
        close()
        circle(12f, 13f, 3.6f)
    }

    val Photo = icon("photo") {
        roundRect(3f, 4.5f, 21f, 19.5f, 2.5f)
        moveTo(3.5f, 17f); lineTo(8.5f, 11.5f); lineTo(12.5f, 15.5f); lineTo(15f, 13f); lineTo(20.5f, 18f)
        circle(16f, 8.8f, 1.5f)
    }

    val Crop = icon("crop") {
        moveTo(6.5f, 2.5f); lineTo(6.5f, 17.5f); lineTo(21.5f, 17.5f)
        moveTo(2.5f, 6.5f); lineTo(17.5f, 6.5f); lineTo(17.5f, 21.5f)
    }

    val Palette = icon("palette") {
        moveTo(12f, 3f)
        arcTo(9f, 9f, 0f, true, false, 12f, 21f)
        curveTo(13.5f, 21f, 13.8f, 19.6f, 13f, 18.6f)
        curveTo(12.2f, 17.6f, 12.8f, 16f, 14.2f, 16f)
        lineTo(16.5f, 16f)
        arcTo(4.5f, 4.5f, 0f, false, false, 21f, 11.5f)
        curveTo(21f, 6.8f, 17f, 3f, 12f, 3f)
        close()
        circle(7.5f, 11f, 1.1f)
        circle(10f, 7.2f, 1.1f)
        circle(14.5f, 7.2f, 1.1f)
    }

    val Grid = icon("grid") {
        roundRect(3.5f, 3.5f, 20.5f, 20.5f, 3f)
        moveTo(9.17f, 3.5f); lineTo(9.17f, 20.5f)
        moveTo(14.83f, 3.5f); lineTo(14.83f, 20.5f)
        moveTo(3.5f, 9.17f); lineTo(20.5f, 9.17f)
        moveTo(3.5f, 14.83f); lineTo(20.5f, 14.83f)
    }

    val Sliders = icon("sliders") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 17f); lineTo(20f, 17f)
        circle(9f, 7f, 2.2f)
        circle(15f, 17f, 2.2f)
    }

    val Share = icon("share") {
        moveTo(12f, 14.5f); lineTo(12f, 3.5f)
        moveTo(8f, 7f); lineTo(12f, 3f); lineTo(16f, 7f)
        moveTo(8.5f, 10f); lineTo(6.5f, 10f)
        arcTo(1.5f, 1.5f, 0f, false, false, 5f, 11.5f)
        lineTo(5f, 19.5f)
        arcTo(1.5f, 1.5f, 0f, false, false, 6.5f, 21f)
        lineTo(17.5f, 21f)
        arcTo(1.5f, 1.5f, 0f, false, false, 19f, 19.5f)
        lineTo(19f, 11.5f)
        arcTo(1.5f, 1.5f, 0f, false, false, 17.5f, 10f)
        lineTo(15.5f, 10f)
    }

    val Close = icon("close", 2f) {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }

    val Check = icon("check", 2f) {
        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
    }

    val Delete = icon("delete") {
        moveTo(4f, 6.5f); lineTo(20f, 6.5f)
        moveTo(9f, 6.5f); lineTo(9f, 4.5f)
        arcTo(1f, 1f, 0f, false, true, 10f, 3.5f)
        lineTo(14f, 3.5f)
        arcTo(1f, 1f, 0f, false, true, 15f, 4.5f)
        lineTo(15f, 6.5f)
        moveTo(6f, 6.5f); lineTo(7f, 19f)
        arcTo(2f, 2f, 0f, false, false, 9f, 20.8f)
        lineTo(15f, 20.8f)
        arcTo(2f, 2f, 0f, false, false, 17f, 19f)
        lineTo(18f, 6.5f)
        moveTo(10.2f, 10.5f); lineTo(10.5f, 16.8f)
        moveTo(13.8f, 10.5f); lineTo(13.5f, 16.8f)
    }

    val Lasso = icon("lasso") {
        moveTo(8.5f, 16.8f)
        curveTo(4.8f, 15.8f, 3f, 13.5f, 3f, 11f)
        curveTo(3f, 6.8f, 7f, 4f, 12f, 4f)
        curveTo(17f, 4f, 21f, 6.8f, 21f, 11f)
        curveTo(21f, 14.8f, 17.5f, 17.5f, 13f, 17.8f)
        moveTo(10.5f, 15.5f)
        arcTo(1.8f, 1.8f, 0f, true, true, 10.5f, 19.1f)
        arcTo(1.8f, 1.8f, 0f, true, true, 10.5f, 15.5f)
        moveTo(9.5f, 19f); curveTo(9f, 20.5f, 9.5f, 21.5f, 11f, 22f)
    }

    val Pointer = icon("pointer") {
        moveTo(6f, 3.5f); lineTo(18.5f, 13f); lineTo(12.5f, 13.8f); lineTo(15.5f, 20f)
        lineTo(13.2f, 21f); lineTo(10.3f, 14.8f); lineTo(6f, 18.8f); close()
    }

    val Ruler = icon("ruler") {
        moveTo(3.2f, 15.6f); lineTo(15.6f, 3.2f); lineTo(20.8f, 8.4f); lineTo(8.4f, 20.8f); close()
        moveTo(7f, 11.8f); lineTo(9f, 13.8f)
        moveTo(9.6f, 9.2f); lineTo(11f, 10.6f)
        moveTo(12.2f, 6.6f); lineTo(14.2f, 8.6f)
    }

    val More = icon("more", 2.4f) {
        moveTo(6f, 12f); lineTo(6f, 12.01f)
        moveTo(12f, 12f); lineTo(12f, 12.01f)
        moveTo(18f, 12f); lineTo(18f, 12.01f)
    }

    val ChevronDown = icon("chevronDown", 2f) {
        moveTo(6f, 9.5f); lineTo(12f, 15.5f); lineTo(18f, 9.5f)
    }

    val ChevronUp = icon("chevronUp", 2f) {
        moveTo(6f, 14.5f); lineTo(12f, 8.5f); lineTo(18f, 14.5f)
    }

    val List = icon("list") {
        moveTo(9f, 6f); lineTo(20f, 6f)
        moveTo(9f, 12f); lineTo(20f, 12f)
        moveTo(9f, 18f); lineTo(20f, 18f)
        moveTo(4.5f, 6f); lineTo(4.5f, 6.01f)
        moveTo(4.5f, 12f); lineTo(4.5f, 12.01f)
        moveTo(4.5f, 18f); lineTo(4.5f, 18.01f)
    }

    val Layers = icon("layers") {
        moveTo(12f, 3.5f); lineTo(21f, 8.5f); lineTo(12f, 13.5f); lineTo(3f, 8.5f); close()
        moveTo(3f, 12.5f); lineTo(12f, 17.5f); lineTo(21f, 12.5f)
        moveTo(3f, 16.2f); lineTo(12f, 21.2f); lineTo(21f, 16.2f)
    }

    val Brick = icon("brick") {
        roundRect(3f, 9f, 21f, 19.5f, 2f)
        roundRect(5.5f, 5.5f, 10f, 9f, 1f)
        roundRect(14f, 5.5f, 18.5f, 9f, 1f)
    }

    val Cut = icon("cut") {
        circle(6.5f, 17.5f, 2.8f)
        circle(17.5f, 17.5f, 2.8f)
        moveTo(8.5f, 15.5f); lineTo(17f, 3.5f)
        moveTo(15.5f, 15.5f); lineTo(7f, 3.5f)
    }

    val Invert = icon("invert") {
        circle(12f, 12f, 8.5f)
        moveTo(12f, 3.5f); lineTo(12f, 20.5f)
    }

    val Selection = icon("selectNone") {
        moveTo(4f, 7f); lineTo(4f, 4f); lineTo(7f, 4f)
        moveTo(17f, 4f); lineTo(20f, 4f); lineTo(20f, 7f)
        moveTo(20f, 17f); lineTo(20f, 20f); lineTo(17f, 20f)
        moveTo(7f, 20f); lineTo(4f, 20f); lineTo(4f, 17f)
        moveTo(10.5f, 4f); lineTo(13.5f, 4f)
        moveTo(10.5f, 20f); lineTo(13.5f, 20f)
        moveTo(4f, 10.5f); lineTo(4f, 13.5f)
        moveTo(20f, 10.5f); lineTo(20f, 13.5f)
    }

    val Plus = icon("plus", 2f) {
        moveTo(12f, 5f); lineTo(12f, 19f)
        moveTo(5f, 12f); lineTo(19f, 12f)
    }

    val Minus = icon("minus", 2f) {
        moveTo(5f, 12f); lineTo(19f, 12f)
    }

    val Back = icon("back", 2f) {
        moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
    }

    val Download = icon("download") {
        moveTo(12f, 3.5f); lineTo(12f, 15f)
        moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
        moveTo(4f, 15.5f); lineTo(4f, 18.5f)
        arcTo(2f, 2f, 0f, false, false, 6f, 20.5f)
        lineTo(18f, 20.5f)
        arcTo(2f, 2f, 0f, false, false, 20f, 18.5f)
        lineTo(20f, 15.5f)
    }

    val Info = icon("info") {
        circle(12f, 12f, 9f)
        moveTo(12f, 11f); lineTo(12f, 16.5f)
        moveTo(12f, 7.8f); lineTo(12f, 7.81f)
    }

    val FlipCamera = icon("flipCamera") {
        moveTo(4f, 12f)
        arcTo(8f, 8f, 0f, false, true, 18.2f, 7f)
        moveTo(18.5f, 3.5f); lineTo(18.5f, 7.5f); lineTo(14.5f, 7.5f)
        moveTo(20f, 12f)
        arcTo(8f, 8f, 0f, false, true, 5.8f, 17f)
        moveTo(5.5f, 20.5f); lineTo(5.5f, 16.5f); lineTo(9.5f, 16.5f)
    }
}
