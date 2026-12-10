package com.artvanced.brickline.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Glass slider: soft pill track, accent fill, floating white knob that grows while dragged.
 * [steps] > 0 snaps to (steps + 1) discrete positions.
 */
@Composable
fun GlassSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    valueText: String? = null,
    enabled: Boolean = true,
) {
    val colors = GlassTheme.colors
    val haptics = LocalHapticFeedback.current
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    var dragging by remember { mutableStateOf(false) }
    val knobScale by animateFloatAsState(
        if (dragging) 1.25f else 1f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "knob",
    )
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun snap(raw: Float): Float {
        val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
        if (steps <= 0) return clamped
        val stepSize = span / (steps + 1)
        return valueRange.start + ((clamped - valueRange.start) / stepSize).roundToInt() * stepSize
    }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = GlassTheme.typography.label, color = colors.contentSecondary)
            Spacer(Modifier.weight(1f))
            if (valueText != null) Text(valueText, style = GlassTheme.typography.numeric, color = colors.content)
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(34.dp)
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps)
                    setProgress { target -> currentOnChange(snap(target)); true }
                }
                .pointerInput(enabled, valueRange, steps) {
                    if (!enabled) return@pointerInput
                    val knobPad = 14.dp.toPx()
                    fun toValue(x: Float): Float {
                        val f = ((x - knobPad) / (size.width - 2 * knobPad)).coerceIn(0f, 1f)
                        return snap(valueRange.start + f * span)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        dragging = true
                        var last = toValue(down.position.x)
                        if (last != currentValue) currentOnChange(last)
                        horizontalDrag(down.id) { change ->
                            change.consume()
                            val v = toValue(change.position.x)
                            if (v != last) {
                                if (steps > 0) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                last = v
                                currentOnChange(v)
                            }
                        }
                        dragging = false
                    }
                },
        ) {
            val knobR = 11.dp.toPx()
            val pad = 14.dp.toPx()
            val trackH = 6.dp.toPx()
            val cy = size.height / 2
            val trackW = size.width - 2 * pad
            val alpha = if (enabled) 1f else 0.4f
            drawRoundRect(
                colors.glassFill.copy(alpha = colors.glassFill.alpha * 1.6f * alpha),
                topLeft = Offset(pad, cy - trackH / 2), size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackH / 2),
            )
            drawRoundRect(
                colors.accent.copy(alpha = alpha),
                topLeft = Offset(pad, cy - trackH / 2), size = Size(trackW * fraction, trackH),
                cornerRadius = CornerRadius(trackH / 2),
            )
            if (steps in 1..24) {
                for (i in 0..steps + 1) {
                    val x = pad + trackW * i / (steps + 1)
                    drawCircle(colors.contentTertiary.copy(alpha = 0.35f * alpha), 1.5.dp.toPx(), Offset(x, cy + 9.dp.toPx()))
                }
            }
            val cx = pad + trackW * fraction
            val r = knobR * knobScale
            drawCircle(Color.Black.copy(alpha = 0.18f * alpha), r + 1.5f, Offset(cx, cy + 2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = alpha), r, Offset(cx, cy))
            drawCircle(Color.Black.copy(alpha = 0.06f), r, Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
        }
    }
}
