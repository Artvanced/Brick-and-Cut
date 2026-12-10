package com.artvanced.brickline.ui.cutliner

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.artvanced.brickline.ui.common.ZoomState

enum class CutTool { Select, Lasso, Scale }

private enum class GestureMode { Undecided, Transform, Pan, Lasso }

/**
 * One gesture detector for the work area so tools never fight with zoom:
 *  * two fingers → always pinch-zoom / pan (an unfinished lasso is discarded)
 *  * one finger, no movement → tap (select / set reference point)
 *  * one finger, moved → lasso in the lasso tool, otherwise pan
 * All positions are in canvas coordinates.
 */
@Composable
fun Modifier.cutlinerGestures(
    tool: CutTool,
    zoom: ZoomState,
    onTap: (Offset) -> Unit,
    onLasso: (List<Offset>) -> Unit,
    onLassoEnd: (List<Offset>) -> Unit,
): Modifier {
    val currentTool by rememberUpdatedState(tool)
    val tap by rememberUpdatedState(onTap)
    val lasso by rememberUpdatedState(onLasso)
    val lassoEnd by rememberUpdatedState(onLassoEnd)
    return pointerInput(zoom) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var mode = GestureMode.Undecided
            val path = arrayListOf(down.position)
            val slop = viewConfiguration.touchSlop
            do {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size >= 2) {
                    if (mode == GestureMode.Lasso) lasso(emptyList())
                    mode = GestureMode.Transform
                    zoom.transform(event.calculateCentroid(), event.calculatePan(), event.calculateZoom())
                    event.changes.forEach { it.consume() }
                } else if (pressed.size == 1 && mode != GestureMode.Transform) {
                    val ch = pressed[0]
                    if (mode == GestureMode.Undecided && (ch.position - down.position).getDistance() > slop) {
                        mode = if (currentTool == CutTool.Lasso) GestureMode.Lasso else GestureMode.Pan
                    }
                    when (mode) {
                        GestureMode.Lasso -> { path += ch.position; lasso(path.toList()) }
                        GestureMode.Pan -> zoom.transform(Offset.Zero, ch.positionChange(), 1f)
                        else -> Unit
                    }
                    if (mode != GestureMode.Undecided) ch.consume()
                }
            } while (event.changes.any { it.pressed })
            when (mode) {
                GestureMode.Undecided -> tap(down.position)
                GestureMode.Lasso -> lassoEnd(path.toList())
                else -> Unit
            }
        }
    }
}
