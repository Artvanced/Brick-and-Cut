package com.artvanced.brickline.ui.cutliner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artvanced.brickline.R
import com.artvanced.brickline.ui.TabBarClearance
import com.artvanced.brickline.ui.common.CameraOverlay
import com.artvanced.brickline.ui.common.CropAspect
import com.artvanced.brickline.ui.common.CropScreen
import com.artvanced.brickline.ui.common.UiMessage
import com.artvanced.brickline.ui.common.ZoomState
import com.artvanced.brickline.ui.common.rememberImageSource
import com.artvanced.brickline.ui.common.text
import com.artvanced.brickline.ui.glass.GlassButton
import com.artvanced.brickline.ui.glass.GlassButtonStyle
import com.artvanced.brickline.ui.glass.GlassChip
import com.artvanced.brickline.ui.glass.GlassDisclosure
import com.artvanced.brickline.ui.glass.GlassEmptyState
import com.artvanced.brickline.ui.glass.GlassIconButton
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.GlassPill
import com.artvanced.brickline.ui.glass.GlassSegmented
import com.artvanced.brickline.ui.glass.GlassSheet
import com.artvanced.brickline.ui.glass.GlassSlider
import com.artvanced.brickline.ui.glass.GlassSwitch
import com.artvanced.brickline.ui.glass.GlassTheme
import com.artvanced.brickline.ui.glass.GlassToast
import com.artvanced.brickline.ui.glass.LocalHazeState
import com.artvanced.brickline.ui.glass.glass
import dev.chrisbanes.haze.hazeSource
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun CutlinerScreen(vm: CutlinerViewModel, onImmersiveChange: (Boolean) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val source = rememberImageSource(vm::loadImage)
    var sheetExpanded by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(state.cropping, source.cameraOpen) { onImmersiveChange(state.cropping || source.cameraOpen) }
    val haze = LocalHazeState.current
    val colors = GlassTheme.colors
    val zoom = remember { ZoomState() }

    Box(Modifier.fillMaxSize()) {
        // ---- Work area ----
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .then(if (haze != null) Modifier.hazeSource(haze) else Modifier),
        ) {
            val img = state.image
            if (img != null) {
                val imageBitmap = remember(img) { img.asImageBitmap() }
                val monoBitmap = remember(state.mono) { state.mono?.asImageBitmap() }
                LaunchedEffect(img) { zoom.reset() }
                ContourCanvas(
                    image = imageBitmap,
                    mono = monoBitmap,
                    view = state.view,
                    contours = state.contours,
                    selected = emptySet(),
                    zoom = zoom,
                    overlay = CanvasOverlay(),
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 56.dp, bottom = 120.dp)
                        .pointerInput(Unit) {
                            detectTransformGestures { centroid, pan, z, _ -> zoom.transform(centroid, pan, z) }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = { p ->
                                if (zoom.zoom > 1.01f) zoom.reset() else zoom.transform(p, androidx.compose.ui.geometry.Offset.Zero, 3f)
                            })
                        },
                )
            }
        }

        if (!state.hasImage) {
            GlassEmptyState(
                title = stringResource(R.string.cut_empty_title),
                message = stringResource(R.string.cut_empty_message),
                icon = GlassIcons.Cut,
                modifier = Modifier.align(Alignment.Center).padding(bottom = TabBarClearance),
            ) {
                GlassButton(stringResource(R.string.source_gallery), source::pickPhoto, icon = GlassIcons.Photo, style = GlassButtonStyle.Accent)
                GlassButton(stringResource(R.string.source_camera), source::openCamera, icon = GlassIcons.Camera)
            }
        } else {
            // ---- Top bar: view mode + image actions ----
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.weight(1f).widthIn(max = 340.dp).glass(GlassPill, elevation = 12.dp).padding(4.dp)) {
                    val labels = mapOf(
                        CutView.Original to stringResource(R.string.cut_view_original),
                        CutView.Mono to stringResource(R.string.cut_view_mono),
                        CutView.Contours to stringResource(R.string.cut_view_contours),
                    )
                    GlassSegmented(CutView.entries, state.view, { labels.getValue(it) }, vm::setView)
                }
                Row(Modifier.glass(GlassPill, elevation = 12.dp).padding(4.dp)) {
                    GlassIconButton(GlassIcons.Crop, stringResource(R.string.action_crop), vm::startCrop, style = GlassButtonStyle.Ghost, size = 44.dp)
                    GlassIconButton(GlassIcons.Photo, stringResource(R.string.action_new_image), source::pickPhoto, style = GlassButtonStyle.Ghost, size = 44.dp)
                    GlassIconButton(GlassIcons.Camera, stringResource(R.string.source_camera), source::openCamera, style = GlassButtonStyle.Ghost, size = 44.dp)
                }
            }

            AnimatedVisibility(
                state.computing || state.loadingImage,
                enter = fadeIn(), exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(start = 16.dp, top = 68.dp),
            ) {
                Row(
                    Modifier.glass(GlassPill, elevation = 8.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = colors.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.loading), style = GlassTheme.typography.label, color = colors.content)
                }
            }

            // ---- Settings sheet ----
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = TabBarClearance)
                    .widthIn(max = 560.dp),
            ) {
                GlassSheet(
                    title = stringResource(R.string.cut_sheet_title),
                    subtitle = stringResource(R.string.cut_summary, state.contours.size),
                    expanded = sheetExpanded,
                    onExpandedChange = { sheetExpanded = it },
                ) {
                    CutSettingsContent(state, vm)
                }
            }
        }

        val original = state.original
        if (state.cropping && original != null) {
            CropScreen(
                bitmap = original,
                initial = state.cropRect,
                aspects = listOf(CropAspect(stringResource(R.string.crop_free), null)),
                onCancel = vm::cancelCrop,
                onConfirm = vm::applyCrop,
            )
        }
        CameraOverlay(source, vm::loadImage, onError = { vm.showMessage(UiMessage(R.string.error_camera)) })

        GlassToast(
            message = state.message?.text(),
            onDismiss = vm::consumeMessage,
            modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 64.dp, start = 16.dp, end = 16.dp),
        )
    }
}

/** Min-area slider works on a log scale relative to the image area. */
internal object MinAreaScale {
    fun toArea(v: Float, imageArea: Float): Float = imageArea * 1e-6f * 10f.pow(v * 4f)
    fun toSlider(area: Float, imageArea: Float): Float =
        if (area <= 0f || imageArea <= 0f) 0f else (log10(area / (imageArea * 1e-6f)) / 4f).coerceIn(0f, 1f)
}

@Composable
private fun CutSettingsContent(state: CutlinerUiState, vm: CutlinerViewModel) {
    val p = state.params
    val nf = remember { NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 1 } }
    val img = state.image
    val imageArea = if (img != null) img.width.toFloat() * img.height else 1f

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            GlassSlider(
                stringResource(R.string.cut_threshold),
                state.usedThreshold.toFloat(),
                { vm.setThreshold(it.roundToInt()) },
                valueRange = 0f..255f,
                valueText = state.usedThreshold.toString(),
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassChip(
            stringResource(R.string.cut_threshold_auto) + " · ${state.otsuThreshold}",
            selected = p.threshold == null,
            onClick = vm::autoThreshold,
        )
    }
    GlassSwitch(stringResource(R.string.cut_invert), p.invert, vm::setInvert)
    GlassSlider(
        stringResource(R.string.cut_epsilon), p.epsilon, vm::setEpsilon,
        valueRange = 0.5f..12f,
        valueText = nf.format(p.epsilon) + " px",
    )
    GlassSwitch(
        stringResource(R.string.cut_lines_arcs), p.linesAndArcs, vm::setLinesAndArcs,
        description = stringResource(R.string.cut_lines_arcs_desc),
    )
    GlassDisclosure(stringResource(R.string.action_more)) {
        GlassSlider(
            stringResource(R.string.cut_smoothing), p.smoothing.toFloat(), { vm.setSmoothing(it.roundToInt()) },
            valueRange = 0f..7f, steps = 6, valueText = p.smoothing.toString(),
        )
        GlassSlider(
            stringResource(R.string.cut_min_area),
            MinAreaScale.toSlider(p.minArea, imageArea),
            { vm.setMinArea(MinAreaScale.toArea(it, imageArea)) },
            valueRange = 0f..1f,
            valueText = "${p.minArea.roundToInt()} px²",
        )
    }
}
