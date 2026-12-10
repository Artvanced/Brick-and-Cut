package com.artvanced.brickline.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/** Whether real backdrop blur is available (RenderEffect, API 31+). */
val BlurSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

val GlassShapeLarge = RoundedCornerShape(28.dp)
val GlassShapeMedium = RoundedCornerShape(22.dp)
val GlassPill = RoundedCornerShape(percent = 50)

/**
 * Applies the "liquid glass" material: soft shadow, blurred + tinted backdrop (Haze), a fine
 * 1 px bright inner edge. Below API 31 the backdrop is not blurred; a stronger tint is used instead.
 */
@Composable
fun Modifier.glass(
    shape: Shape = GlassShapeLarge,
    elevation: Dp = 18.dp,
    tintBoost: Float = 0f,
): Modifier {
    val colors = GlassTheme.colors
    val hazeState = LocalHazeState.current
    val style = remember(colors, tintBoost) {
        val tint = colors.glassTint.copy(alpha = (colors.glassTint.alpha + tintBoost).coerceAtMost(1f))
        HazeBlurStyle {
            blurEnabled(BlurSupported)
            blurRadius(30.dp)
            noiseFactor(0.06f)
            backgroundColor(colors.canvas)
            colorEffects(listOf(HazeColorEffect.tint(tint)))
            fallbackColorEffect(HazeColorEffect.tint(colors.glassTintFallback))
        }
    }
    val edge = remember(colors) {
        Brush.verticalGradient(listOf(colors.edgeHighlight, colors.edgeShade, colors.edgeShade))
    }
    val base = this
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow) else Modifier)
        .clip(shape)
    val surface = if (hazeState != null && BlurSupported) {
        base.hazeBlur(HazeInput.Sources(hazeState), style)
    } else {
        // Fallback: same look, no blur, stronger tint.
        base.background(colors.glassTintFallback)
    }
    return surface.border(1.dp, edge, shape)
}

/** A floating glass surface. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = GlassShapeLarge,
    elevation: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.glass(shape, elevation), content = content)
}
